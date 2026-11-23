package com.focusshield.app.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.focusshield.app.FocusShieldApp
import com.focusshield.app.data.FocusShieldRepository
import com.focusshield.app.data.ShieldState
import com.focusshield.app.data.entity.InterceptionEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

class TikTokDetectorService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var overlayManager: OverlayManager
    private lateinit var repository: FocusShieldRepository

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        overlayManager = OverlayManager(this)
        repository = (application as FocusShieldApp).repository

        // Resume active session timer if the device rebooted during SESSION_ALLOWED
        serviceScope.launch {
            val effective = repository.getEffectiveState()
            if (effective.state == ShieldState.SESSION_ALLOWED && effective.remainingMillis() > 0L) {
                SessionTimerService.start(applicationContext, effective.expiresAtMillis)
            } else if (effective.state == ShieldState.FRICTION_ACTIVE) {
                repository.setIdle()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return
        }

        val targetPackage = event.packageName?.toString() ?: return

        // Explicitly ignore own package and SystemUI to prevent any infinite loop
        if (targetPackage == packageName || targetPackage == SYSTEM_UI_PACKAGE) {
            return
        }

        if (targetPackage !in TIKTOK_PACKAGES) {
            return
        }

        if (overlayManager.isShowing()) {
            return
        }

        serviceScope.launch {
            handleTikTokDetected(targetPackage)
        }
    }

    private suspend fun handleTikTokDetected(detectedPackage: String) {
        val currentState = repository.getEffectiveState()
        val settings = repository.getSettings()

        when (currentState.state) {
            ShieldState.SESSION_ALLOWED -> {
                if (currentState.remainingMillis() > 0L) {
                    SessionTimerService.start(applicationContext, currentState.expiresAtMillis)
                }
            }

            ShieldState.COOLDOWN_LOCKED -> {
                val remaining = currentState.remainingMillis()
                if (remaining > 0L) {
                    overlayManager.showCooldownOverlay(
                        remainingMillis = remaining,
                        onRedirectReading = {
                            serviceScope.launch {
                                repository.recordInterceptionEvent(
                                    appPackage = detectedPackage,
                                    actionTaken = InterceptionEvent.ACTION_REDIRECTED_READING
                                )
                                ReadingRedirector.launchReadingApp(
                                    context = applicationContext,
                                    customPackageOverride = settings.customReadingPackage,
                                    onFallbackHome = { performGlobalAction(GLOBAL_ACTION_HOME) }
                                )
                            }
                        },
                        onCloseTikTok = {
                            serviceScope.launch {
                                repository.recordInterceptionEvent(
                                    appPackage = detectedPackage,
                                    actionTaken = InterceptionEvent.ACTION_CLOSED
                                )
                                performGlobalAction(GLOBAL_ACTION_HOME)
                            }
                        }
                    )
                } else {
                    repository.setIdle()
                    showFrictionForPackage(detectedPackage)
                }
            }

            ShieldState.IDLE, ShieldState.FRICTION_ACTIVE -> {
                showFrictionForPackage(detectedPackage)
            }
        }
    }

    private suspend fun showFrictionForPackage(detectedPackage: String) {
        val settings = repository.getSettings()
        repository.setFrictionActive()

        overlayManager.showFrictionOverlay(
            frictionSeconds = settings.frictionDurationSec,
            sessionMinutes = settings.sessionDurationMin,
            onRedirectReading = {
                serviceScope.launch {
                    repository.recordInterceptionEvent(
                        appPackage = detectedPackage,
                        actionTaken = InterceptionEvent.ACTION_REDIRECTED_READING
                    )
                    repository.setIdle()
                    ReadingRedirector.launchReadingApp(
                        context = applicationContext,
                        customPackageOverride = settings.customReadingPackage,
                        onFallbackHome = { performGlobalAction(GLOBAL_ACTION_HOME) }
                    )
                }
            },
            onCloseTikTok = {
                serviceScope.launch {
                    repository.recordInterceptionEvent(
                        appPackage = detectedPackage,
                        actionTaken = InterceptionEvent.ACTION_CLOSED
                    )
                    repository.setIdle()
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            },
            onBypass = {
                serviceScope.launch {
                    repository.recordInterceptionEvent(
                        appPackage = detectedPackage,
                        actionTaken = InterceptionEvent.ACTION_BYPASSED
                    )
                    val expiresAt = repository.startAllowedSession(settings.sessionDurationMin)
                    SessionTimerService.start(applicationContext, expiresAt)
                }
            }
        )
    }

    override fun onInterrupt() {
        if (::overlayManager.isInitialized) {
            overlayManager.dismiss()
        }
    }

    override fun onDestroy() {
        if (::overlayManager.isInitialized) {
            overlayManager.dismiss()
        }
        serviceScope.cancel()
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        super.onDestroy()
    }

    companion object {
        private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
        val TIKTOK_PACKAGES = setOf(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill"
        )

        @Volatile
        private var instanceRef: WeakReference<TikTokDetectorService>? = null

        fun requestGoHome(): Boolean {
            val service = instanceRef?.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }
}

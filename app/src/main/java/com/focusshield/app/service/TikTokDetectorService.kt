package com.focusshield.app.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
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

    @Volatile
    private var isInterceptionInFlight: Boolean = false
    @Volatile
    private var isTikTokInForeground: Boolean = false
    private var lastHandledAtMillis: Long = 0L

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    serviceScope.launch {
                        repository.pauseAllowedSession()
                        SessionTimerService.stop(applicationContext)
                    }
                }

                Intent.ACTION_USER_PRESENT -> {
                    if (isTikTokInForeground) {
                        serviceScope.launch {
                            val current = repository.getEffectiveState()
                            if (current.state == ShieldState.SESSION_ALLOWED && current.sessionPaused) {
                                val expiresAt = repository.resumeAllowedSession()
                                if (expiresAt != null && !SessionTimerService.isRunning) {
                                    SessionTimerService.start(applicationContext, expiresAt)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        overlayManager = OverlayManager(this)
        repository = (application as FocusShieldApp).repository

        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            screenStateReceiver,
            screenFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        // Pause any lingering running session on service restart until TikTok is actually opened again
        serviceScope.launch {
            val effective = repository.getEffectiveState()
            if (effective.state == ShieldState.SESSION_ALLOWED && !effective.sessionPaused) {
                repository.pauseAllowedSession()
                SessionTimerService.stop(applicationContext)
            } else if (effective.state == ShieldState.FRICTION_ACTIVE) {
                repository.setIdle()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return
        }

        val targetPackage = event.packageName?.toString()
        if (targetPackage.isNullOrBlank() || targetPackage == SYSTEM_UI_PACKAGE) {
            return
        }

        if (shouldInterceptPackage(targetPackage, packageName)) {
            isTikTokInForeground = true

            if (isInterceptionInFlight || overlayManager.isShowing()) {
                return
            }

            val now = System.currentTimeMillis()
            if (now - lastHandledAtMillis < EVENT_DEBOUNCE_MS) {
                return
            }
            lastHandledAtMillis = now
            isInterceptionInFlight = true

            serviceScope.launch {
                try {
                    handleTikTokDetected(targetPackage)
                } catch (_: Exception) {
                    isInterceptionInFlight = false
                }
            }
            return
        }

        // Ignore soft keyboards / IME windows so typing inside TikTok doesn't pause the session
        if (isInputMethodPackage(targetPackage)) {
            return
        }

        // Ignore our own overlay window events while overlay is active
        if (targetPackage == packageName && (overlayManager.isShowing() || isInterceptionInFlight)) {
            return
        }

        // User switched away from TikTok (Home screen, LNReader, FocusShield, or another app)
        if (isTikTokInForeground || SessionTimerService.isRunning) {
            isTikTokInForeground = false
            lastHandledAtMillis = 0L
            serviceScope.launch {
                repository.pauseAllowedSession()
                SessionTimerService.stop(applicationContext)
            }
        }

        // If user navigated away via Home gesture while overlay was displayed, dismiss it cleanly
        if (overlayManager.isShowing() && targetPackage != packageName) {
            overlayManager.dismiss()
            isInterceptionInFlight = false
            serviceScope.launch {
                val current = repository.getEffectiveState()
                if (current.state == ShieldState.FRICTION_ACTIVE) {
                    repository.setIdle()
                }
            }
        }
    }

    private fun isInputMethodPackage(pkg: String): Boolean {
        return try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList?.any { it.packageName == pkg } == true
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun handleTikTokDetected(detectedPackage: String) {
        val currentState = repository.getEffectiveState()
        val settings = repository.getSettings()

        when (currentState.state) {
            ShieldState.SESSION_ALLOWED -> {
                isInterceptionInFlight = false
                val activeExpiresAt = if (currentState.sessionPaused) {
                    repository.resumeAllowedSession()
                } else if (currentState.remainingMillis() > 0L) {
                    currentState.expiresAtMillis
                } else {
                    null
                }

                if (activeExpiresAt != null && !SessionTimerService.isRunning) {
                    SessionTimerService.start(applicationContext, activeExpiresAt)
                }
            }

            ShieldState.COOLDOWN_LOCKED -> {
                val remaining = currentState.remainingMillis()
                if (remaining > 0L) {
                    overlayManager.showCooldownOverlay(
                        remainingMillis = remaining,
                        onRedirectReading = {
                            isInterceptionInFlight = false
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
                            isInterceptionInFlight = false
                            serviceScope.launch {
                                repository.recordInterceptionEvent(
                                    appPackage = detectedPackage,
                                    actionTaken = InterceptionEvent.ACTION_CLOSED
                                )
                                performGlobalAction(GLOBAL_ACTION_HOME)
                            }
                        },
                        onCooldownFinished = {
                            isInterceptionInFlight = false
                            serviceScope.launch {
                                repository.setIdle()
                            }
                        },
                        onOverlayFailed = {
                            isInterceptionInFlight = false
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
                isInterceptionInFlight = false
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
                isInterceptionInFlight = false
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
                isInterceptionInFlight = false
                isTikTokInForeground = true
                serviceScope.launch {
                    repository.recordInterceptionEvent(
                        appPackage = detectedPackage,
                        actionTaken = InterceptionEvent.ACTION_BYPASSED
                    )
                    val expiresAt = repository.startAllowedSession(settings.sessionDurationMin)
                    SessionTimerService.start(applicationContext, expiresAt)
                }
            },
            onOverlayFailed = {
                isInterceptionInFlight = false
                serviceScope.launch {
                    repository.setIdle()
                }
            }
        )
    }

    override fun onInterrupt() {
        isInterceptionInFlight = false
        if (::overlayManager.isInitialized) {
            overlayManager.dismiss()
        }
    }

    override fun onDestroy() {
        isInterceptionInFlight = false
        try {
            unregisterReceiver(screenStateReceiver)
        } catch (_: Exception) {
            // Receiver may not have been registered
        }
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
        private const val EVENT_DEBOUNCE_MS = 400L

        val TIKTOK_PACKAGES = setOf(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill"
        )

        fun shouldInterceptPackage(targetPackage: String?, ownPackage: String): Boolean {
            if (targetPackage.isNullOrBlank()) return false
            if (targetPackage == ownPackage || targetPackage == SYSTEM_UI_PACKAGE) return false
            return targetPackage in TIKTOK_PACKAGES
        }

        @Volatile
        private var instanceRef: WeakReference<TikTokDetectorService>? = null

        fun requestGoHome(): Boolean {
            val service = instanceRef?.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }
}

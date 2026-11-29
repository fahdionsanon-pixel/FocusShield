package com.focusshield.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.focusshield.app.FocusShieldApp
import com.focusshield.app.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SessionTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                val repository = (application as FocusShieldApp).repository
                serviceScope.launch {
                    repository.pauseAllowedSession()
                    stopSessionTimer()
                }
            }
        }
    }

    private val notificationManager: NotificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SESSION -> {
                stopSessionTimer()
                return START_NOT_STICKY
            }

            ACTION_START_SESSION -> {
                isRunning = true
                val expiresAt = intent.getLongExtra(EXTRA_EXPIRES_AT, 0L)
                val remaining = (expiresAt - System.currentTimeMillis()).coerceAtLeast(1000L)
                startForegroundWithNotification(
                    "Session TikTok autorisée • ${OverlayManager.formatDuration(remaining)}"
                )
                startCountdown(expiresAt)
                return START_NOT_STICKY
            }

            else -> {
                stopSessionTimer()
                return START_NOT_STICKY
            }
        }
    }

    private fun startCountdown(initialExpiresAt: Long) {
        timerJob?.cancel()
        val repository = (application as FocusShieldApp).repository

        timerJob = serviceScope.launch {
            var expiresAt = initialExpiresAt
            if (expiresAt <= 0L) {
                val state = repository.getEffectiveState()
                if (state.state != com.focusshield.app.data.ShieldState.SESSION_ALLOWED || state.sessionPaused) {
                    stopSessionTimer()
                    return@launch
                }
                expiresAt = state.expiresAtMillis
            }

            while (isActive) {
                val remaining = expiresAt - System.currentTimeMillis()
                if (remaining <= 0L) {
                    val settings = repository.getSettings()
                    repository.startCooldown(settings.cooldownDurationMin)
                    val wentHome = TikTokDetectorService.requestGoHome()
                    if (!wentHome) {
                        ReadingRedirector.goHome(applicationContext)
                    }
                    stopSessionTimer()
                    break
                }

                updateNotification(
                    "Session TikTok autorisée • ${OverlayManager.formatDuration(remaining)}"
                )
                delay(1000L)
            }
        }
    }

    private fun startForegroundWithNotification(contentText: String) {
        val notification = buildNotification(contentText)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(contentText: String) {
        notificationManager.notify(NOTIFICATION_ID, buildNotification(contentText))
    }

    private fun buildNotification(contentText: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("FocusShield")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Minuteur de session FocusShield",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Affiche le temps restant lors d'une session TikTok autorisée."
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun stopSessionTimer() {
        isRunning = false
        timerJob?.cancel()
        timerJob = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        isRunning = false
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: Exception) {
            // Receiver may already be unregistered
        }
        timerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_SESSION = "com.focusshield.app.ACTION_START_SESSION"
        const val ACTION_STOP_SESSION = "com.focusshield.app.ACTION_STOP_SESSION"
        const val EXTRA_EXPIRES_AT = "extra_expires_at"

        private const val CHANNEL_ID = "focus_shield_session_channel"
        private const val NOTIFICATION_ID = 4102

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context, expiresAtMillis: Long) {
            val intent = Intent(context, SessionTimerService::class.java).apply {
                action = ACTION_START_SESSION
                putExtra(EXTRA_EXPIRES_AT, expiresAtMillis)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // Gracefully avoid crashing AccessibilityService if FGS start is blocked
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SessionTimerService::class.java))
        }
    }
}

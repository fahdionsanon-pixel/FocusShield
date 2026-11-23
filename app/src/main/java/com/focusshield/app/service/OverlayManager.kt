package com.focusshield.app.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

class OverlayManager(private val context: Context) {

    private val windowManager =
        context.applicationContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var overlayView: View? = null
    private var activeTimer: CountDownTimer? = null

    fun isShowing(): Boolean = overlayView != null

    fun showFrictionOverlay(
        frictionSeconds: Int,
        sessionMinutes: Int,
        onRedirectReading: () -> Unit,
        onCloseTikTok: () -> Unit,
        onBypass: () -> Unit,
        onOverlayFailed: () -> Unit = {}
    ) {
        mainHandler.post {
            if (!Settings.canDrawOverlays(context)) {
                onOverlayFailed()
                return@post
            }
            dismissInternal()

            val root = createRootContainer(onBackPressed = {
                dismissInternal()
                onCloseTikTok()
            })

            val badge = createTextView(
                text = "FOCUSSHIELD",
                sizeSp = 12f,
                color = Color.parseColor("#888888"),
                bold = true
            ).apply {
                letterSpacing = 0.2f
            }
            root.addView(badge, marginBottomParams(28))

            val title = createTextView(
                text = "Tu veux vraiment scroller maintenant ?",
                sizeSp = 26f,
                color = Color.WHITE,
                bold = true
            ).apply {
                gravity = Gravity.CENTER
            }
            root.addView(title, marginBottomParams(16))

            val countdownText = createTextView(
                text = "${frictionSeconds}s",
                sizeSp = 44f,
                color = Color.parseColor("#E0E0E0"),
                bold = true
            ).apply {
                typeface = Typeface.MONOSPACE
            }
            root.addView(countdownText, marginBottomParams(12))

            val subtitle = createTextView(
                text = "Prends une respiration. Reverend Insanity t'attend sur LNReader.",
                sizeSp = 14f,
                color = Color.parseColor("#A0A0A0"),
                bold = false
            ).apply {
                gravity = Gravity.CENTER
            }
            root.addView(subtitle, marginBottomParams(40))

            val readingButton = createPrimaryButton("Lire Reverend Insanity (LNReader)") {
                dismissInternal()
                onRedirectReading()
            }
            root.addView(readingButton, buttonLayoutParams(14))

            val closeButton = createSecondaryOutlineButton("Fermer TikTok") {
                dismissInternal()
                onCloseTikTok()
            }
            root.addView(closeButton, buttonLayoutParams(24))

            val bypassButton = createSubtleGrayButton(
                "Continuer $sessionMinutes min (${frictionSeconds}s)"
            ) {
                dismissInternal()
                onBypass()
            }.apply {
                isEnabled = false
                alpha = 0.45f
            }
            root.addView(bypassButton, buttonLayoutParams(0))

            if (!attachOverlay(root)) {
                onOverlayFailed()
                return@post
            }

            activeTimer = object : CountDownTimer(frictionSeconds * 1000L, 1000L) {
                override fun onTick(millisUntilFinished: Long) {
                    val secLeft = ((millisUntilFinished + 999L) / 1000L).toInt().coerceAtLeast(1)
                    countdownText.text = "${secLeft}s"
                    bypassButton.text = "Continuer $sessionMinutes min (${secLeft}s)"
                }

                override fun onFinish() {
                    countdownText.text = "0s"
                    bypassButton.text = "Continuer $sessionMinutes min"
                    bypassButton.isEnabled = true
                    bypassButton.alpha = 1f
                }
            }.start()
        }
    }

    fun showCooldownOverlay(
        remainingMillis: Long,
        onRedirectReading: () -> Unit,
        onCloseTikTok: () -> Unit,
        onCooldownFinished: () -> Unit = {},
        onOverlayFailed: () -> Unit = {}
    ) {
        mainHandler.post {
            if (!Settings.canDrawOverlays(context)) {
                onOverlayFailed()
                return@post
            }
            dismissInternal()

            val root = createRootContainer(onBackPressed = {
                dismissInternal()
                onCloseTikTok()
            })

            val badge = createTextView(
                text = "COOLDOWN ACTIF",
                sizeSp = 12f,
                color = Color.parseColor("#888888"),
                bold = true
            ).apply {
                letterSpacing = 0.2f
            }
            root.addView(badge, marginBottomParams(28))

            val title = createTextView(
                text = "TikTok est verrouillé",
                sizeSp = 26f,
                color = Color.WHITE,
                bold = true
            ).apply {
                gravity = Gravity.CENTER
            }
            root.addView(title, marginBottomParams(14))

            val remainingText = createTextView(
                text = formatDuration(remainingMillis),
                sizeSp = 44f,
                color = Color.WHITE,
                bold = true
            ).apply {
                typeface = Typeface.MONOSPACE
            }
            root.addView(remainingText, marginBottomParams(12))

            val subtitle = createTextView(
                text = "Temps restant avant le prochain déblocage.",
                sizeSp = 14f,
                color = Color.parseColor("#A0A0A0"),
                bold = false
            ).apply {
                gravity = Gravity.CENTER
            }
            root.addView(subtitle, marginBottomParams(40))

            val readingButton = createPrimaryButton("Lire Reverend Insanity (LNReader)") {
                dismissInternal()
                onRedirectReading()
            }
            root.addView(readingButton, buttonLayoutParams(14))

            val closeButton = createSecondaryOutlineButton("Fermer TikTok") {
                dismissInternal()
                onCloseTikTok()
            }
            root.addView(closeButton, buttonLayoutParams(0))

            if (!attachOverlay(root)) {
                onOverlayFailed()
                return@post
            }

            activeTimer = object : CountDownTimer(remainingMillis.coerceAtLeast(1000L), 1000L) {
                override fun onTick(millisUntilFinished: Long) {
                    remainingText.text = formatDuration(millisUntilFinished)
                }

                override fun onFinish() {
                    remainingText.text = "00:00"
                    dismissInternal()
                    onCooldownFinished()
                }
            }.start()
        }
    }

    fun dismiss() {
        mainHandler.post {
            dismissInternal()
        }
    }

    private fun dismissInternal() {
        activeTimer?.cancel()
        activeTimer = null
        overlayView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
                // View may already be detached
            }
        }
        overlayView = null
    }

    private fun attachOverlay(view: View): Boolean {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.CENTER
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        return try {
            windowManager.addView(view, params)
            overlayView = view
            view.requestFocus()
            true
        } catch (_: Exception) {
            overlayView = null
            false
        }
    }

    private fun createRootContainer(onBackPressed: () -> Unit): LinearLayout {
        val padH = dp(28)
        val padV = dp(40)
        return object : LinearLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    onBackPressed()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0F0F0F"))
            setPadding(padH, padV, padH, padV)
            isClickable = true
            isFocusable = true
            isFocusableInTouchMode = true
        }
    }

    private fun createTextView(
        text: String,
        sizeSp: Float,
        color: Int,
        bold: Boolean
    ): TextView {
        return TextView(context).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            setTextColor(color)
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }

    private fun createPrimaryButton(label: String, onClick: () -> Unit): Button {
        return Button(context).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.parseColor("#0F0F0F"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(20), dp(16), dp(20), dp(16))
            setOnClickListener { onClick() }
        }
    }

    private fun createSecondaryOutlineButton(label: String, onClick: () -> Unit): Button {
        return Button(context).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F0F0F"))
                setStroke(dp(1), Color.WHITE)
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(20), dp(15), dp(20), dp(15))
            setOnClickListener { onClick() }
        }
    }

    private fun createSubtleGrayButton(label: String, onClick: () -> Unit): Button {
        return Button(context).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.parseColor("#B0B0B0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1D1D1D"))
                setStroke(dp(1), Color.parseColor("#333333"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(20), dp(14), dp(20), dp(14))
            setOnClickListener { onClick() }
        }
    }

    private fun marginBottomParams(bottomDp: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(bottomDp)
        }
    }

    private fun buttonLayoutParams(bottomDp: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(bottomDp)
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    companion object {
        fun formatDuration(millis: Long): String {
            val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0) {
                String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }
    }
}

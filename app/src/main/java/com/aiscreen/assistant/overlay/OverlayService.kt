package com.aiscreen.assistant.overlay

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import com.aiscreen.assistant.capture.FrameBus
import com.aiscreen.assistant.domain.FlashAnimation
import com.aiscreen.assistant.domain.FlashPosition
import com.aiscreen.assistant.domain.FlashShape
import com.aiscreen.assistant.domain.OverlayMode

class OverlayService : Service() {
    private var windowManager: WindowManager? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    // Persistent Full Pill
    private var rootView: LinearLayout? = null
    private var dotView: View? = null
    private var titleView: TextView? = null
    private var answerRow: LinearLayout? = null
    private var answerBadge: TextView? = null
    private var metaText: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var isExpanded = false

    // Ephemeral Flash Badge (zero touch interception, 100% invisible when idle)
    private var flashView: TextView? = null
    private var flashDismissRunnable: Runnable? = null

    private var currentAccentColor: Int = Color.rgb(56, 189, 248)
    private var currentOpacity: Float = 0.90f

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_HIDE -> {
                removeFullOverlay()
                removeFlashBadge()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_FLASH -> {
                val keepFull = intent.getBooleanExtra(EXTRA_KEEP_FULL, false)
                if (!keepFull) removeFullOverlay()
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val answer = intent.getStringExtra(EXTRA_ANSWER).orEmpty().ifBlank { "?" }
                val confidence = intent.getIntExtra(EXTRA_CONFIDENCE, 94)
                val uncertain = intent.getBooleanExtra(EXTRA_UNCERTAIN, false)
                val durationMs = intent.getLongExtra(EXTRA_FLASH_DURATION_MS, 2_400L).coerceIn(600L, 6_000L)
                val colorHex = intent.getStringExtra(EXTRA_COLOR_HEX) ?: "#38BDF8"
                val opacity = intent.getFloatExtra(EXTRA_OPACITY, 0.90f).coerceIn(0.15f, 1.0f)
                val sizeDp = intent.getIntExtra(EXTRA_SIZE_DP, 64).coerceIn(40, 96)
                val shapeName = intent.getStringExtra(EXTRA_SHAPE) ?: FlashShape.CIRCLE.name
                val posName = intent.getStringExtra(EXTRA_POSITION) ?: FlashPosition.TOP_CENTER.name
                val offsetYDp = intent.getIntExtra(EXTRA_OFFSET_Y_DP, 88).coerceIn(12, 280)
                val animName = intent.getStringExtra(EXTRA_ANIMATION) ?: FlashAnimation.PULSE.name
                val showConf = intent.getBooleanExtra(EXTRA_SHOW_CONFIDENCE, false)
                val showGlow = intent.getBooleanExtra(EXTRA_SHOW_GLOW, true)

                val shape = runCatching { FlashShape.valueOf(shapeName) }.getOrDefault(FlashShape.CIRCLE)
                val position = runCatching { FlashPosition.valueOf(posName) }.getOrDefault(FlashPosition.TOP_CENTER)
                val anim = runCatching { FlashAnimation.valueOf(animName) }.getOrDefault(FlashAnimation.PULSE)

                showFlashBadge(
                    answer = answer.take(2),
                    confidence = confidence,
                    uncertain = uncertain,
                    durationMs = durationMs,
                    colorHex = colorHex,
                    opacity = opacity,
                    sizeDp = sizeDp,
                    shape = shape,
                    position = position,
                    offsetYDp = offsetYDp,
                    animation = anim,
                    showConfidence = showConf,
                    showGlow = showGlow,
                    stopAfter = !keepFull
                )
                return START_NOT_STICKY
            }
            ACTION_SHOW -> {
                removeFlashBadge()
                if (!Settings.canDrawOverlays(this)) {
                    FrameBus.setOverlayMode(OverlayMode.OFF)
                    stopSelf()
                    return START_NOT_STICKY
                }
                intent.getStringExtra(EXTRA_COLOR_HEX)?.let { currentAccentColor = parseColorSafe(it) }
                currentOpacity = intent.getFloatExtra(EXTRA_OPACITY, currentOpacity).coerceIn(0.15f, 1.0f)
                ensureOverlayAttached()
                applyFullOverlayStyle()
            }
            ACTION_UPDATE -> {
                if (FrameBus.overlayMode != OverlayMode.FULL) return START_NOT_STICKY
                if (!Settings.canDrawOverlays(this)) {
                    FrameBus.setOverlayMode(OverlayMode.OFF)
                    stopSelf()
                    return START_NOT_STICKY
                }
                removeFlashBadge()
                intent.getStringExtra(EXTRA_COLOR_HEX)?.let { currentAccentColor = parseColorSafe(it) }
                currentOpacity = intent.getFloatExtra(EXTRA_OPACITY, currentOpacity).coerceIn(0.15f, 1.0f)
                ensureOverlayAttached()
                applyFullOverlayStyle()

                val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_READY
                val answer = intent.getStringExtra(EXTRA_ANSWER).orEmpty()
                val confidence = intent.getIntExtra(EXTRA_CONFIDENCE, 0)
                val answerText = intent.getStringExtra(EXTRA_ANSWER_TEXT).orEmpty()
                val hasQuestion = intent.getBooleanExtra(EXTRA_HAS_QUESTION, false)
                val autoExpand = intent.getBooleanExtra(EXTRA_AUTO_EXPAND, true)

                applyStatus(mode, answer, confidence, answerText, hasQuestion, autoExpand)
            }
            else -> {
                if (FrameBus.overlayMode == OverlayMode.FULL && Settings.canDrawOverlays(this)) {
                    ensureOverlayAttached()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun parseColorSafe(hex: String): Int =
        runCatching { Color.parseColor(hex) }.getOrDefault(Color.rgb(56, 189, 248))

    private fun contrastingTextColor(color: Int): Int {
        val lum = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0
        return if (lum > 0.58) Color.rgb(7, 14, 24) else Color.WHITE
    }

    private fun withAlpha(color: Int, fraction: Float): Int =
        Color.argb((fraction.coerceIn(0f, 1f) * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))

    private fun overlayWindowType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
    }

    private fun gravityFor(pos: FlashPosition): Int = when (pos) {
        FlashPosition.TOP_LEFT -> Gravity.TOP or Gravity.START
        FlashPosition.TOP_CENTER -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
        FlashPosition.TOP_RIGHT -> Gravity.TOP or Gravity.END
        FlashPosition.CENTER -> Gravity.CENTER
        FlashPosition.BOTTOM_LEFT -> Gravity.BOTTOM or Gravity.START
        FlashPosition.BOTTOM_CENTER -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        FlashPosition.BOTTOM_RIGHT -> Gravity.BOTTOM or Gravity.END
    }

    private fun showFlashBadge(
        answer: String,
        confidence: Int,
        uncertain: Boolean,
        durationMs: Long,
        colorHex: String,
        opacity: Float,
        sizeDp: Int,
        shape: FlashShape,
        position: FlashPosition,
        offsetYDp: Int,
        animation: FlashAnimation,
        showConfidence: Boolean,
        showGlow: Boolean,
        stopAfter: Boolean
    ) {
        removeFlashBadge()

        val baseColor = if (uncertain) Color.rgb(245, 158, 11) else parseColorSafe(colorHex)
        val displayLabel = if (showConfidence && shape == FlashShape.PILL) "$answer · $confidence%"
        else if (showConfidence && shape != FlashShape.MINIMAL) "$answer\n$confidence%"
        else answer

        val textSizeSp = when (shape) {
            FlashShape.PILL -> (sizeDp * 0.28f).coerceIn(13f, 22f)
            FlashShape.MINIMAL -> (sizeDp * 0.56f).coerceIn(22f, 48f)
            else -> if (showConfidence) (sizeDp * 0.30f).coerceIn(14f, 26f) else (sizeDp * 0.44f).coerceIn(18f, 40f)
        }

        val widthPx = when (shape) {
            FlashShape.PILL -> dp((sizeDp * 1.9f).toInt().coerceAtLeast(if (showConfidence) 112 else 88))
            else -> dp(sizeDp)
        }
        val heightPx = when (shape) {
            FlashShape.PILL -> dp((sizeDp * 0.72f).toInt().coerceAtLeast(42))
            else -> dp(sizeDp)
        }

        val bgDrawable = when (shape) {
            FlashShape.MINIMAL -> GradientDrawable().apply { setColor(Color.TRANSPARENT) }
            FlashShape.CIRCLE -> GradientDrawable().apply {
                this.shape = GradientDrawable.OVAL
                setColor(baseColor)
                if (showGlow) setStroke(dp(3), Color.argb(200, 255, 255, 255))
            }
            FlashShape.SQUIRCLE -> GradientDrawable().apply {
                this.shape = GradientDrawable.RECTANGLE
                cornerRadius = dp((sizeDp * 0.28f).toInt()).toFloat()
                setColor(baseColor)
                if (showGlow) setStroke(dp(3), Color.argb(190, 255, 255, 255))
            }
            FlashShape.PILL -> GradientDrawable().apply {
                this.shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(baseColor)
                if (showGlow) setStroke(dp(2), Color.argb(190, 255, 255, 255))
            }
        }

        val badge = TextView(this).apply {
            text = displayLabel
            textSize = textSizeSp
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(if (shape == FlashShape.MINIMAL) baseColor else contrastingTextColor(baseColor))
            gravity = Gravity.CENTER
            background = bgDrawable
            elevation = if (shape == FlashShape.MINIMAL || !showGlow) 0f else dp(12).toFloat()
            if (shape == FlashShape.MINIMAL && showGlow) {
                setShadowLayer(dp(10).toFloat(), 0f, 0f, baseColor)
            }
            alpha = 0f
        }

        val lp = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = gravityFor(position)
            x = dp(18)
            y = if (position == FlashPosition.CENTER) 0 else dp(offsetYDp)
        }

        runCatching {
            windowManager?.addView(badge, lp)
            flashView = badge
        }.onFailure {
            flashView = null
            if (stopAfter) stopSelf()
            return
        }

        when (animation) {
            FlashAnimation.INSTANT -> {
                badge.alpha = opacity
            }
            FlashAnimation.FADE -> {
                ObjectAnimator.ofFloat(badge, View.ALPHA, 0f, opacity).setDuration(260L).start()
            }
            FlashAnimation.GLOW -> {
                badge.scaleX = 0.85f
                badge.scaleY = 0.85f
                val fadeIn = ObjectAnimator.ofFloat(badge, View.ALPHA, 0f, opacity, opacity * 0.65f, opacity).setDuration(680L)
                val sx = ObjectAnimator.ofFloat(badge, View.SCALE_X, 0.85f, 1.12f, 0.98f, 1.04f, 1f).setDuration(680L)
                val sy = ObjectAnimator.ofFloat(badge, View.SCALE_Y, 0.85f, 1.12f, 0.98f, 1.04f, 1f).setDuration(680L)
                AnimatorSet().apply { playTogether(fadeIn, sx, sy); start() }
            }
            FlashAnimation.PULSE -> {
                badge.scaleX = 0.58f
                badge.scaleY = 0.58f
                val fadeIn = ObjectAnimator.ofFloat(badge, View.ALPHA, 0f, opacity).setDuration(180L)
                val sxIn = ObjectAnimator.ofFloat(badge, View.SCALE_X, 0.58f, 1.10f, 1.0f).setDuration(280L)
                val syIn = ObjectAnimator.ofFloat(badge, View.SCALE_Y, 0.58f, 1.10f, 1.0f).setDuration(280L)
                AnimatorSet().apply {
                    interpolator = DecelerateInterpolator()
                    playTogether(fadeIn, sxIn, syIn)
                    start()
                }
            }
        }

        val dismiss = Runnable {
            val view = flashView ?: return@Runnable
            if (animation == FlashAnimation.INSTANT) {
                removeFlashBadge()
                if (stopAfter && rootView == null) stopSelf()
                return@Runnable
            }
            val fadeOut = ObjectAnimator.ofFloat(view, View.ALPHA, view.alpha, 0f).setDuration(240L)
            val sxOut = ObjectAnimator.ofFloat(view, View.SCALE_X, 1f, 0.78f).setDuration(240L)
            val syOut = ObjectAnimator.ofFloat(view, View.SCALE_Y, 1f, 0.78f).setDuration(240L)
            AnimatorSet().apply {
                playTogether(fadeOut, sxOut, syOut)
                start()
            }
            mainHandler.postDelayed({
                removeFlashBadge()
                if (stopAfter && rootView == null) stopSelf()
            }, 260L)
        }
        flashDismissRunnable = dismiss
        mainHandler.postDelayed(dismiss, durationMs)
    }

    private fun removeFlashBadge() {
        flashDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        flashDismissRunnable = null
        flashView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        flashView = null
    }

    private fun applyFullOverlayStyle() {
        rootView?.let { container ->
            container.alpha = currentOpacity
            container.background = GradientDrawable().apply {
                setColor(Color.argb(235, 10, 14, 22))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), withAlpha(currentAccentColor, 0.65f))
            }
        }
        answerBadge?.let { badge ->
            badge.background = GradientDrawable().apply {
                setColor(currentAccentColor)
                cornerRadius = dp(10).toFloat()
            }
            badge.setTextColor(contrastingTextColor(currentAccentColor))
        }
    }

    private fun applyStatus(
        mode: String,
        answer: String,
        confidence: Int,
        answerText: String,
        hasQuestion: Boolean,
        autoExpand: Boolean
    ) {
        val dotColor = when (mode) {
            MODE_ANALYZING -> Color.rgb(245, 158, 11)
            MODE_ANSWERED -> currentAccentColor
            MODE_ERROR -> Color.rgb(239, 68, 68)
            else -> Color.rgb(34, 197, 94)
        }
        dotView?.background = circleDrawable(dotColor)

        titleView?.text = when (mode) {
            MODE_ANALYZING -> "Scanning…"
            MODE_ERROR -> "Error"
            MODE_ANSWERED -> if (hasQuestion) "AI · $answer" else "AI Ready"
            else -> "AI Active"
        }

        if (hasQuestion && mode == MODE_ANSWERED) {
            answerBadge?.text = answer.ifBlank { "—" }
            val snippet = if (answerText.length > 26) answerText.take(26) + "…" else answerText
            metaText?.text = if (snippet.isNotBlank()) "$confidence% · $snippet" else "Confidence $confidence%"
            if (autoExpand) isExpanded = true
        } else if (mode == MODE_ERROR) {
            answerBadge?.text = "!"
            metaText?.text = answerText.ifBlank { "Check API key" }
            isExpanded = true
        } else if (mode == MODE_READY && autoExpand) {
            isExpanded = false
        }

        applyExpandState()
    }

    private fun ensureOverlayAttached() {
        if (rootView != null) return
        buildOverlay()
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun circleDrawable(color: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    private fun buildOverlay() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(10), dp(8))
            elevation = dp(8).toFloat()
            alpha = currentOpacity
            background = GradientDrawable().apply {
                setColor(Color.argb(235, 10, 14, 22))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), withAlpha(currentAccentColor, 0.65f))
            }
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        dotView = View(this).apply {
            background = circleDrawable(Color.rgb(34, 197, 94))
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply {
                marginEnd = dp(7)
            }
        }

        titleView = TextView(this).apply {
            text = "AI Active"
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(Color.rgb(232, 238, 247))
            maxLines = 1
        }

        val hideButton = TextView(this).apply {
            text = "✕"
            textSize = 12f
            setTextColor(Color.rgb(148, 163, 184))
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(2), dp(4), dp(2))
            contentDescription = "Hide overlay to Flash mode"
            setOnClickListener {
                removeFullOverlay()
                FrameBus.requestOverlayMode(OverlayMode.FLASH)
                stopSelf()
            }
        }

        headerRow.addView(dotView)
        headerRow.addView(titleView)
        headerRow.addView(hideButton)

        answerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(2))
            visibility = View.GONE
        }

        answerBadge = TextView(this).apply {
            text = "—"
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(contrastingTextColor(currentAccentColor))
            gravity = Gravity.CENTER
            minimumWidth = dp(32)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = GradientDrawable().apply {
                setColor(currentAccentColor)
                cornerRadius = dp(10).toFloat()
            }
        }

        metaText = TextView(this).apply {
            text = "Ready"
            textSize = 11.5f
            setTextColor(Color.rgb(186, 198, 214))
            setPadding(dp(9), 0, dp(2), 0)
            maxLines = 2
        }

        answerRow?.addView(answerBadge)
        answerRow?.addView(metaText)

        container.addView(headerRow)
        container.addView(answerRow)

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(14)
            y = dp(140)
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        container.setOnTouchListener { view, event ->
            val lp = params ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x; startY = lp.y
                    touchX = event.rawX; touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (kotlin.math.abs(dx) > 8 || kotlin.math.abs(dy) > 8) moved = true
                    val maxW = (resources.displayMetrics.widthPixels - view.width).coerceAtLeast(0)
                    val maxH = (resources.displayMetrics.heightPixels - view.height).coerceAtLeast(0)
                    lp.x = (startX + dx).coerceIn(0, maxW)
                    lp.y = (startY + dy).coerceIn(0, maxH)
                    runCatching { windowManager?.updateViewLayout(container, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        isExpanded = !isExpanded
                        applyExpandState()
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager?.addView(container, params)
            rootView = container
        }.onFailure {
            rootView = null
            FrameBus.setOverlayMode(OverlayMode.OFF)
            stopSelf()
        }
    }

    private fun applyExpandState() {
        answerRow?.visibility = if (isExpanded) View.VISIBLE else View.GONE
    }

    private fun removeFullOverlay() {
        rootView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        rootView = null
    }

    override fun onDestroy() {
        removeFullOverlay()
        removeFlashBadge()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_SHOW = "com.aiscreen.assistant.overlay.SHOW"
        const val ACTION_FLASH = "com.aiscreen.assistant.overlay.FLASH"
        const val ACTION_UPDATE = "com.aiscreen.assistant.overlay.UPDATE"
        const val ACTION_HIDE = "com.aiscreen.assistant.overlay.HIDE"

        const val EXTRA_MODE = "mode"
        const val EXTRA_ANSWER = "answer"
        const val EXTRA_ANSWER_TEXT = "answer_text"
        const val EXTRA_CONFIDENCE = "confidence"
        const val EXTRA_HAS_QUESTION = "has_question"
        const val EXTRA_AUTO_EXPAND = "auto_expand"
        const val EXTRA_UNCERTAIN = "uncertain"
        const val EXTRA_FLASH_DURATION_MS = "flash_duration_ms"
        const val EXTRA_COLOR_HEX = "color_hex"
        const val EXTRA_OPACITY = "opacity"
        const val EXTRA_SIZE_DP = "size_dp"
        const val EXTRA_SHAPE = "shape"
        const val EXTRA_POSITION = "position"
        const val EXTRA_OFFSET_Y_DP = "offset_y_dp"
        const val EXTRA_ANIMATION = "animation"
        const val EXTRA_SHOW_CONFIDENCE = "show_confidence"
        const val EXTRA_SHOW_GLOW = "show_glow"
        const val EXTRA_KEEP_FULL = "keep_full"

        const val MODE_READY = "ready"
        const val MODE_ANALYZING = "analyzing"
        const val MODE_ANSWERED = "answered"
        const val MODE_ERROR = "error"
    }
}
package com.brainguard.app.service

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.brainguard.app.R
import com.brainguard.app.data.BlockDecision
import com.brainguard.app.data.BrainMood
import com.brainguard.app.data.CounterSize
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Manages:
 * 1. The live floating reel-counter pill:
 *    - Drawn via TYPE_ACCESSIBILITY_OVERLAY so Android naturally keeps Notification Shade
 *      and Control Center ABOVE the pill (never interferes with system touches).
 *    - Larger, high-contrast pill with live CounterSize updates and limit-aware tinting.
 *    - 120Hz native dragging (direct updateViewLayout inside ACTION_MOVE, relative raw deltas,
 *      cutout-safe positioning, VelocityTracker fling & snap-to-edge).
 *    - Tap-to-expand morph card showing reels remaining + one-tap "Lock reels for 1 hour".
 *    - Messenger-style floating circular "×" drag-to-close target at bottom-center.
 * 2. Expanding daily-limit reminder card (reminder-only, zero blocking).
 * 3. Full-screen opaque block shield (flicker-free).
 */
class OverlayController(
    private val context: Context,
    private val useAccessibilityOverlayForPill: Boolean,
    private val onPillMoved: (x: Int, y: Int) -> Unit,
    private val onPillHideRequested: (untilMillis: Long?) -> Unit,
    private val onLockReelsOneHour: () -> Unit,
    private val onLeaveRequested: (isFullApp: Boolean) -> Unit,
    private val onSnoozeGranted: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.coerceAtLeast(dp(6f))

    // Live state always kept up-to-date (fixes stale lambda captures on tap/drag/cancel!)
    private var latestCount: Int = 0
    private var latestDailyLimit: Int = 10
    private var latestSize: CounterSize = CounterSize.MEDIUM
    private var latestSavedX: Int = 0
    private var latestSavedY: Int = 220
    private var sessionPillX: Int? = null
    private var sessionPillY: Int? = null

    // Pill state
    private var pillView: LinearLayout? = null
    private var pillParams: WindowManager.LayoutParams? = null
    private var pillCountContainer: FrameLayout? = null
    private var pillCountText: TextView? = null
    private var pillNextText: TextView? = null
    private var displayedCount: Int = -1
    private var pillBackground: GradientDrawable? = null
    private var currentPillSize: CounterSize? = null
    private var pillSnapAnimator: ValueAnimator? = null
    private var velocityTracker: VelocityTracker? = null
    private var isDraggingPill: Boolean = false
    private var hoveringDismiss: Boolean = false

    // Drag-to-close "×" target & hide duration dialog state (kept lazily attached during pill lifetime)
    private var dismissView: FrameLayout? = null
    private var dismissParams: WindowManager.LayoutParams? = null
    private var dismissCircle: FrameLayout? = null
    private var dismissCircleBg: GradientDrawable? = null
    private var dismissVisible: Boolean = false
    private var hideChoiceView: View? = null

    // Expanding pill morph card state (shared by daily-limit reminder & tap-to-expand info card)
    private var limitReminderView: FrameLayout? = null
    private var limitReminderAnimator: ValueAnimator? = null
    private var limitReminderDismissRunnable: Runnable? = null
    private var isLimitReminderActive: Boolean = false

    private enum class PillCardMode {
        LIMIT_REACHED,
        INFO_AND_LOCK
    }

    // Full-screen block shield state
    private var blockView: View? = null
    private var countdownText: TextView? = null
    private var motivationText: TextView? = null
    private var snoozeBtn: Button? = null
    private var activeDecision: BlockDecision? = null
    private var countdownRunnable: Runnable? = null
    private var cooldownLeft = 0
    private var cooldownRunnable: Runnable? = null
    private val audioManager by lazy { context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager }
    private var activeAudioFocusRequest: android.media.AudioFocusRequest? = null
    private val legacyAudioFocusListener = android.media.AudioManager.OnAudioFocusChangeListener { }

    private fun pillOverlayType(): Int =
        if (useAccessibilityOverlayForPill) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun shieldOverlayType(): Int =
        if (Settings.canDrawOverlays(context)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
        } else {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        }

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics).toInt()

    private fun screenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = context.resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
    }

    private fun performTickHaptic() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(18L)
            }
        }
    }

    private fun pillColorsFor(count: Int, dailyLimit: Int): Pair<Int, Int> {
        val ratio = count.toFloat() / dailyLimit.coerceAtLeast(1).toFloat()
        return when {
            ratio >= 1.0f -> Color.parseColor("#D71921") to Color.parseColor("#FFFFFF")
            ratio >= 0.75f -> Color.parseColor("#FFC700") to Color.parseColor("#000000")
            else -> Color.parseColor("#FFFFFF") to Color.parseColor("#000000")
        }
    }

    private fun pillStrokeFor(count: Int, dailyLimit: Int): Int {
        val ratio = count.toFloat() / dailyLimit.coerceAtLeast(1).toFloat()
        return when {
            ratio >= 1.0f -> Color.parseColor("#D71921")
            ratio >= 0.75f -> Color.parseColor("#E5B300")
            else -> Color.parseColor("#40FFFFFF")
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun showOrUpdatePill(
        count: Int,
        dailyLimit: Int,
        size: CounterSize,
        savedX: Int,
        savedY: Int
    ) {
        if (!size.visible) {
            hidePill()
            return
        }
        if (!useAccessibilityOverlayForPill && !Settings.canDrawOverlays(context)) {
            hidePill()
            return
        }

        handler.post {
            latestCount = count
            latestDailyLimit = dailyLimit
            latestSize = size
            latestSavedX = savedX
            latestSavedY = savedY

            if (isLimitReminderActive) {
                return@post
            }
            // Rebuild live only if CounterSize changed and user is NOT mid-drag
            if (pillView != null && currentPillSize != size && !isDraggingPill) {
                removePillInternal()
            }

            val (bgColor, textColor) = pillColorsFor(count, dailyLimit)
            val strokeColor = pillStrokeFor(count, dailyLimit)

            if (pillView == null) {
                currentPillSize = size
                val scale = size.scaleFactor
                val bg = GradientDrawable().apply {
                    setColor(bgColor)
                    cornerRadius = dp(999f).toFloat()
                    setStroke(dp(2f), strokeColor)
                }
                pillBackground = bg

                val container = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(11f * scale), dp(7f * scale), dp(16f * scale), dp(7f * scale))
                    background = bg
                    elevation = dp(10f).toFloat()
                }
                val icon = ImageView(context).apply {
                    setImageResource(R.drawable.brain_pill_icon)
                    layoutParams = LinearLayout.LayoutParams(dp(26f * scale), dp(26f * scale)).apply {
                        marginEnd = dp(7f * scale)
                    }
                }
                val countFrame = FrameLayout(context).apply {
                    clipChildren = true
                    clipToPadding = true
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        dp(28f * scale)
                    )
                }
                val createDigitView = {
                    TextView(context).apply {
                        text = count.toString()
                        setTextColor(textColor)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f * scale)
                        typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
                        fontFeatureSettings = "tnum"
                        includeFontPadding = false
                        gravity = Gravity.CENTER
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            Gravity.CENTER
                        )
                    }
                }
                val countTv = createDigitView()
                val nextTv = createDigitView().apply {
                    alpha = 0f
                    translationY = dp(28f * scale).toFloat()
                }
                countFrame.addView(countTv)
                countFrame.addView(nextTv)
                container.addView(icon)
                container.addView(countFrame)

                val (sw, sh) = screenSize()
                val estWidth = dp(86f * scale)
                val estHeight = dp(42f * scale)
                val minX = dp(10f)
                val maxX = (sw - estWidth - dp(10f)).coerceAtLeast(minX)
                val minY = dp(56f)
                val maxY = (sh - estHeight - dp(96f)).coerceAtLeast(minY)

                val defaultX = ((sw - estWidth) / 2).coerceIn(minX, maxX)
                val defaultY = dp(86f).coerceIn(minY, maxY)
                val startX = sessionPillX?.coerceIn(minX, maxX) ?: defaultX
                val startY = sessionPillY?.coerceIn(minY, maxY) ?: defaultY

                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    pillOverlayType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    setTitle("BrainGuardPill")
                    windowAnimations = 0
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                    x = startX
                    y = startY
                }

                var startParamsX = 0
                var startParamsY = 0
                var downRawX = 0f
                var downRawY = 0f
                var downTimeMs = 0L

                container.setOnTouchListener { v, event ->
                    val (curW, curH) = screenSize()
                    val vw = v.width.coerceAtLeast(estWidth)
                    val vh = v.height.coerceAtLeast(estHeight)
                    val clampMinX = dp(8f).toFloat()
                    val clampMaxX = (curW - vw - dp(8f)).coerceAtLeast(dp(8f)).toFloat()
                    val clampMinY = dp(40f).toFloat()
                    val clampMaxY = (curH - vh - dp(60f)).coerceAtLeast(dp(40f)).toFloat()

                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            pillSnapAnimator?.cancel()
                            pillSnapAnimator = null
                            v.animate().cancel()
                            downRawX = event.rawX
                            downRawY = event.rawY
                            downTimeMs = event.eventTime
                            startParamsX = params.x
                            startParamsY = params.y
                            isDraggingPill = false
                            hoveringDismiss = false
                            velocityTracker?.recycle()
                            velocityTracker = VelocityTracker.obtain()?.also { vt ->
                                vt.addMovement(event)
                            }
                            pillBackground?.let { bg ->
                                val restR = (vh / 2f).coerceAtLeast(dp(20f).toFloat())
                                bg.cornerRadius = (restR * 0.62f).coerceAtLeast(dp(12f).toFloat())
                            }
                            v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(70).start()
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            velocityTracker?.addMovement(event)
                            val dx = event.rawX - downRawX
                            val dy = event.rawY - downRawY
                            val moveDist = hypot(dx, dy)

                            if (!isDraggingPill && moveDist > touchSlop) {
                                isDraggingPill = true
                                pillBackground?.cornerRadius = dp(999f).toFloat()
                                v.animate().scaleX(1.06f).scaleY(1.06f).setDuration(80).start()
                                // Show dismiss target without stalling this touch frame
                                showDismissTarget()
                            }
                            if (isDraggingPill) {
                                var desiredX = (startParamsX + dx).coerceIn(clampMinX, clampMaxX)
                                var desiredY = (startParamsY + dy).coerceIn(clampMinY, clampMaxY)

                                val targetCx = curW / 2f
                                val targetCy = curH - dp(104f).toFloat()
                                val pillCx = desiredX + vw / 2f
                                val pillCy = desiredY + vh / 2f
                                val dist = hypot(pillCx - targetCx, pillCy - targetCy)
                                val insideMagnet = dist < dp(80f)

                                if (insideMagnet != hoveringDismiss) {
                                    hoveringDismiss = insideMagnet
                                    updateDismissTargetVisual(hoveringDismiss)
                                    if (hoveringDismiss) performTickHaptic()
                                }

                                if (insideMagnet) {
                                    desiredX = targetCx - vw / 2f
                                    desiredY = targetCy - vh / 2f
                                }

                                val nx = desiredX.toInt()
                                val ny = desiredY.toInt()
                                if (nx != params.x || ny != params.y) {
                                    params.x = nx
                                    params.y = ny
                                    runCatching { windowManager.updateViewLayout(v, params) }
                                }
                            }
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            velocityTracker?.addMovement(event)
                            velocityTracker?.computeCurrentVelocity(1000)
                            val vx = velocityTracker?.xVelocity ?: 0f
                            val vy = velocityTracker?.yVelocity ?: 0f
                            velocityTracker?.recycle()
                            velocityTracker = null

                            pillBackground?.cornerRadius = dp(999f).toFloat()
                            v.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                            val wasDragging = isDraggingPill
                            val droppedOnClose = wasDragging && hoveringDismiss
                            val isTap = !wasDragging &&
                                event.actionMasked == MotionEvent.ACTION_UP &&
                                (event.eventTime - downTimeMs) < 550L

                            hideDismissTarget()
                            isDraggingPill = false
                            hoveringDismiss = false

                            when {
                                droppedOnClose -> {
                                    val restoreCount = latestCount
                                    val restoreLimit = latestDailyLimit
                                    val restoreSize = latestSize
                                    val restoreX = latestSavedX
                                    val restoreY = latestSavedY
                                    removePillInternal()
                                    showHideDurationDialog(
                                        onChosen = { untilMillis ->
                                            sessionPillX = null
                                            sessionPillY = null
                                            hideChoiceDialogInternal()
                                            onPillHideRequested(untilMillis)
                                        },
                                        onCancel = {
                                            hideChoiceDialogInternal()
                                            onPillHideRequested(null)
                                            showOrUpdatePill(restoreCount, restoreLimit, restoreSize, restoreX, restoreY)
                                        }
                                    )
                                }
                                isTap -> {
                                    // Smooth morph from exact pill position to center info + 1h lock card!
                                    showMorphCard(
                                        mode = PillCardMode.INFO_AND_LOCK,
                                        count = latestCount,
                                        dailyLimit = latestDailyLimit,
                                        size = latestSize,
                                        savedX = params.x,
                                        savedY = params.y,
                                        showPillAfter = true
                                    )
                                }
                                else -> {
                                    // Free placement — keep the pill exactly where the user dropped it
                                    // (session-only; resets to top-center when leaving the app / next session).
                                    val finalX = params.x.coerceIn(
                                        dp(8f),
                                        (curW - vw - dp(8f)).coerceAtLeast(dp(8f))
                                    )
                                    val finalY = params.y.coerceIn(
                                        dp(50f),
                                        (curH - vh - dp(84f)).coerceAtLeast(dp(50f))
                                    )
                                    sessionPillX = finalX
                                    sessionPillY = finalY
                                    if (params.x != finalX || params.y != finalY) {
                                        animatePillTo(finalX, finalY) {}
                                    }
                                }
                            }
                            true
                        }
                        else -> false
                    }
                }

                val added = runCatching {
                    windowManager.addView(container, params)
                    true
                }.getOrElse {
                    if (Settings.canDrawOverlays(context)) {
                        params.type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        } else {
                            @Suppress("DEPRECATION")
                            WindowManager.LayoutParams.TYPE_PHONE
                        }
                        params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        runCatching {
                            windowManager.addView(container, params)
                            true
                        }.getOrDefault(false)
                    } else {
                        false
                    }
                }
                if (added) {
                    pillView = container
                    pillParams = params
                    pillCountContainer = countFrame
                    pillCountText = countTv
                    pillNextText = nextTv
                    displayedCount = count
                    // Pixel-exact horizontal centering when starting a fresh session at default position
                    if (sessionPillX == null) {
                        container.post {
                            if (pillView === container && sessionPillX == null && !isDraggingPill) {
                                val (curW, _) = screenSize()
                                val centeredX = ((curW - container.width) / 2).coerceAtLeast(dp(10f))
                                if (params.x != centeredX) {
                                    params.x = centeredX
                                    runCatching { windowManager.updateViewLayout(container, params) }
                                }
                            }
                        }
                    }
                    // Pre-attach hidden dismiss target after first layout so dragging has ZERO hitch
                    handler.post { ensureDismissTargetAttached() }
                }
            } else {
                pillBackground?.setColor(bgColor)
                pillBackground?.setStroke(dp(2f), strokeColor)
                if (displayedCount != count) {
                    animateCountSlideUp(count, textColor)
                } else {
                    pillCountText?.setTextColor(textColor)
                    pillNextText?.setTextColor(textColor)
                }
            }
        }
    }

    /**
     * Vertical slot-machine / odometer slide: previous number slides up & fades out while
     * the new number pops up smoothly from below, paired with a tiny playful pill bounce.
     */
    private fun animateCountSlideUp(newCount: Int, textColor: Int) {
        val currentTv = pillCountText ?: return
        val nextTv = pillNextText ?: return
        val frame = pillCountContainer ?: return
        val pill = pillView

        currentTv.animate().cancel()
        nextTv.animate().cancel()

        val slideDist = frame.height.takeIf { it > 0 }?.toFloat() ?: dp(28f).toFloat()
        val goingUp = newCount >= displayedCount
        displayedCount = newCount

        currentTv.translationY = 0f
        currentTv.alpha = 1f
        nextTv.text = newCount.toString()
        nextTv.setTextColor(textColor)
        nextTv.translationY = if (goingUp) slideDist else -slideDist
        nextTv.alpha = 0.25f

        currentTv.animate()
            .translationY(if (goingUp) -slideDist else slideDist)
            .alpha(0f)
            .setDuration(200L)
            .setInterpolator(DecelerateInterpolator(1.8f))
            .start()

        nextTv.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(220L)
            .setInterpolator(OvershootInterpolator(1.1f))
            .withEndAction {
                // Swap so pillCountText always holds the active resting digit
                currentTv.translationY = 0f
                currentTv.alpha = 0f
                pillCountText = nextTv
                pillNextText = currentTv
            }
            .start()

        // Gentle celebratory pop on the pill capsule itself
        pill?.let { p ->
            p.animate().cancel()
            p.scaleX = 1f
            p.scaleY = 1f
            p.animate()
                .scaleX(1.08f)
                .scaleY(1.08f)
                .setDuration(95L)
                .withEndAction {
                    p.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
                }
                .start()
        }
    }

    private fun animatePillTo(endX: Int, endY: Int, onEnd: () -> Unit) {
        val v = pillView ?: return
        val p = pillParams ?: return
        val startX = p.x
        val startY = p.y
        pillSnapAnimator?.cancel()
        pillSnapAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 210L
            interpolator = OvershootInterpolator(0.7f)
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                p.x = (startX + (endX - startX) * f).toInt()
                p.y = (startY + (endY - startY) * f).toInt()
                runCatching { windowManager.updateViewLayout(v, p) }
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    onEnd()
                }
            })
            start()
        }
    }

    private fun ensureDismissTargetAttached() {
        if (dismissView != null || pillView == null) return
        val (_, sh) = screenSize()

        val circleSize = dp(62f)
        val circleBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#EB141414"))
            setStroke(dp(2f), Color.parseColor("#FFFFFF"))
        }
        dismissCircleBg = circleBg

        val circle = FrameLayout(context).apply {
            background = circleBg
            elevation = dp(12f).toFloat()
        }
        val xText = TextView(context).apply {
            text = "×"
            setTextColor(Color.parseColor("#FFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
            typeface = Typeface.create("sans-serif-light", Typeface.BOLD)
            gravity = Gravity.CENTER
            includeFontPadding = false
        }
        circle.addView(
            xText,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        )
        dismissCircle = circle

        val wrapper = FrameLayout(context).apply {
            visibility = View.GONE
            alpha = 0f
            translationY = dp(48f).toFloat()
            addView(circle, FrameLayout.LayoutParams(circleSize, circleSize, Gravity.CENTER))
        }

        val params = WindowManager.LayoutParams(
            dp(96f),
            dp(96f),
            pillOverlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            setTitle("BrainGuardPillClose")
            windowAnimations = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            y = (sh - dp(152f)).coerceAtLeast(dp(120f))
        }

        runCatching {
            windowManager.addView(wrapper, params)
            dismissView = wrapper
            dismissParams = params
            dismissVisible = false
        }
    }

    private fun showDismissTarget() {
        ensureDismissTargetAttached()
        val wrapper = dismissView ?: return
        if (dismissVisible) return
        dismissVisible = true
        wrapper.animate().cancel()
        wrapper.visibility = View.VISIBLE
        wrapper.alpha = 0f
        wrapper.translationY = dp(42f).toFloat()
        wrapper.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(160L)
            .setInterpolator(OvershootInterpolator(1.25f))
            .start()
    }

    private fun updateDismissTargetVisual(hovered: Boolean) {
        val circle = dismissCircle ?: return
        val bg = dismissCircleBg ?: return
        if (hovered) {
            bg.setColor(Color.parseColor("#F2D71921"))
            bg.setStroke(dp(2.5f), Color.parseColor("#FFFFFF"))
            circle.animate().scaleX(1.20f).scaleY(1.20f).setDuration(110L).start()
        } else {
            bg.setColor(Color.parseColor("#EB141414"))
            bg.setStroke(dp(2f), Color.parseColor("#FFFFFF"))
            circle.animate().scaleX(1f).scaleY(1f).setDuration(110L).start()
        }
    }

    private fun hideDismissTarget() {
        val wrapper = dismissView ?: return
        if (!dismissVisible) return
        dismissVisible = false
        dismissCircle?.animate()?.cancel()
        dismissCircle?.scaleX = 1f
        dismissCircle?.scaleY = 1f
        dismissCircleBg?.setColor(Color.parseColor("#EB141414"))
        dismissCircleBg?.setStroke(dp(2f), Color.parseColor("#FFFFFF"))
        wrapper.animate().cancel()
        wrapper.animate()
            .alpha(0f)
            .translationY(dp(36f).toFloat())
            .setDuration(130L)
            .withEndAction {
                if (!dismissVisible) {
                    wrapper.visibility = View.GONE
                }
            }
            .start()
    }

    private fun removeDismissTargetWindow() {
        val v = dismissView ?: return
        v.animate().cancel()
        dismissCircle?.animate()?.cancel()
        dismissView = null
        dismissParams = null
        dismissCircle = null
        dismissCircleBg = null
        dismissVisible = false
        runCatching { windowManager.removeView(v) }
    }

    private fun showHideDurationDialog(
        onChosen: (untilMillis: Long) -> Unit,
        onCancel: () -> Unit
    ) {
        hideChoiceDialogInternal()

        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.parseColor("#EB000000"))
            isClickable = true
            isFocusable = true
            isFocusableInTouchMode = true
            setOnClickListener { onCancel() }
            setOnKeyListener { _, keyCode, event ->
                if (keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_UP) {
                    onCancel()
                    true
                } else {
                    false
                }
            }
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22f), dp(24f), dp(22f), dp(20f))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#141414"))
                cornerRadius = dp(26f).toFloat()
                setStroke(dp(1.2f), Color.parseColor("#29FFFFFF"))
            }
            elevation = dp(18f).toFloat()
            isClickable = true
        }

        val title = TextView(context).apply {
            text = "Hide reel counter?"
            setTextColor(Color.parseColor("#FFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6f) }
        }

        val subtitle = TextView(context).apply {
            text = "Counting keeps running quietly in the background."
            setTextColor(Color.parseColor("#B1B3B3"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(18f) }
        }

        fun makeOptionButton(
            label: String,
            primary: Boolean,
            onClick: () -> Unit
        ): Button = Button(context).apply {
            text = label
            isAllCaps = false
            setTextColor(if (primary) Color.parseColor("#000000") else Color.parseColor("#FFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            stateListAnimator = null
            background = GradientDrawable().apply {
                setColor(if (primary) Color.parseColor("#FFFFFF") else Color.parseColor("#1C1C1C"))
                cornerRadius = dp(999f).toFloat()
                setStroke(dp(1.5f), if (primary) Color.parseColor("#40FFFFFF") else Color.parseColor("#29FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            ).apply { bottomMargin = dp(10f) }
            setOnClickListener { onClick() }
        }

        val cancelBtn = TextView(context).apply {
            text = "Cancel"
            setTextColor(Color.parseColor("#8C8C8C"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(16f), dp(8f), dp(16f), dp(4f))
            setOnClickListener { onCancel() }
        }

        card.addView(title)
        card.addView(subtitle)
        card.addView(makeOptionButton("Hide for 1 hour", primary = true) {
            onChosen(System.currentTimeMillis() + 60 * 60_000L)
        })
        card.addView(makeOptionButton("Hide for 1 day", primary = false) {
            onChosen(System.currentTimeMillis() + 24 * 60 * 60_000L)
        })
        card.addView(makeOptionButton("Until I turn it on", primary = false) {
            onChosen(Long.MAX_VALUE)
        })
        card.addView(cancelBtn)

        root.addView(
            card,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply {
                leftMargin = dp(26f)
                rightMargin = dp(26f)
            }
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            pillOverlayType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            setTitle("BrainGuardHideChoice")
            windowAnimations = 0
        }

        val added = runCatching {
            windowManager.addView(root, params)
            true
        }.getOrElse {
            if (Settings.canDrawOverlays(context)) {
                params.type = shieldOverlayType()
                runCatching {
                    windowManager.addView(root, params)
                    true
                }.getOrDefault(false)
            } else {
                false
            }
        }
        if (added) {
            hideChoiceView = root
        } else {
            onChosen(System.currentTimeMillis() + 60 * 60_000L)
        }
    }

    fun hideChoiceDialog() {
        handler.post { hideChoiceDialogInternal() }
    }

    private fun hideChoiceDialogInternal() {
        val v = hideChoiceView ?: return
        hideChoiceView = null
        runCatching { windowManager.removeView(v) }
    }

    fun showDailyLimitReminder(
        count: Int,
        dailyLimit: Int,
        size: CounterSize,
        savedX: Int,
        savedY: Int,
        showPillAfter: Boolean
    ) {
        handler.post {
            showMorphCard(
                mode = PillCardMode.LIMIT_REACHED,
                count = count,
                dailyLimit = dailyLimit,
                size = size,
                savedX = savedX,
                savedY = savedY,
                showPillAfter = showPillAfter
            )
        }
    }

    /**
     * Smoothly morphs the floating reel counter pill from its exact on-screen position into a
     * centered card, then glides right back into the pill:
     * - LIMIT_REACHED: friendly crimson reminder only (no lock, no buttons, auto-retracts after 4.5s).
     * - INFO_AND_LOCK: opened when tapping the pill; shows reels left + "Lock reels for 1 hour" button.
     */
    private fun showMorphCard(
        mode: PillCardMode,
        count: Int,
        dailyLimit: Int,
        size: CounterSize,
        savedX: Int,
        savedY: Int,
        showPillAfter: Boolean
    ) {
        hideLimitReminderInternal()
        val (sw, sh) = screenSize()
        val scale = size.scaleFactor.coerceAtLeast(0.85f)
        val safeLimit = dailyLimit.coerceAtLeast(1)
        val remaining = (safeLimit - count).coerceAtLeast(0)
        val over = (count - safeLimit).coerceAtLeast(0)

        // Capture exact current pill geometry so expansion feels seamless & native
        val estW = dp(92f * scale)
        val estH = dp(44f * scale)
        val startX = pillParams?.x ?: if (savedX <= 0) (sw - estW) / 2
        else savedX.coerceIn(dp(10f), (sw - estW - dp(10f)).coerceAtLeast(dp(10f)))
        val startY = pillParams?.y ?: savedY.coerceIn(dp(56f), (sh - estH - dp(96f)).coerceAtLeast(dp(56f)))
        val startW = pillView?.width?.takeIf { it > 0 } ?: estW
        val startH = pillView?.height?.takeIf { it > 0 } ?: estH

        val targetW = (sw * 0.86f).toInt().coerceAtLeast(dp(280f)).coerceAtMost(dp(380f))
        val desiredH = if (mode == PillCardMode.INFO_AND_LOCK) dp(352f) else dp(288f)
        val targetH = desiredH.coerceAtMost((sh * 0.56f).toInt().coerceAtLeast(dp(260f)))
        val targetX = (sw - targetW) / 2
        val targetY = (sh - targetH) / 2

        removePillInternal()
        isLimitReminderActive = true

        val (pillBgColor, _) = pillColorsFor(count, safeLimit)
        val pillStrokeColor = pillStrokeFor(count, safeLimit)
        val startBgColor = if (mode == PillCardMode.LIMIT_REACHED) Color.parseColor("#D71921") else pillBgColor
        val endBgColor = if (mode == PillCardMode.LIMIT_REACHED) Color.parseColor("#FA141414") else Color.parseColor("#FA141414")
        val startStrokeColor = if (mode == PillCardMode.LIMIT_REACHED) Color.parseColor("#D71921") else pillStrokeColor
        val endStrokeColor = when {
            mode == PillCardMode.LIMIT_REACHED -> Color.parseColor("#D71921")
            over > 0 || remaining == 0 -> Color.parseColor("#D71921")
            count.toFloat() / safeLimit.toFloat() >= 0.75f -> Color.parseColor("#FFC700")
            else -> Color.parseColor("#FFFFFF")
        }
        val argb = ArgbEvaluator()

        val cardBg = GradientDrawable().apply {
            setColor(startBgColor)
            cornerRadius = startH / 2f
            setStroke(dp(2f), startStrokeColor)
        }

        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
            isClickable = true
            isFocusable = mode == PillCardMode.INFO_AND_LOCK
            isFocusableInTouchMode = mode == PillCardMode.INFO_AND_LOCK
        }

        val morphCard = FrameLayout(context).apply {
            background = cardBg
            elevation = dp(20f).toFloat()
            clipChildren = true
            clipToPadding = true
            isClickable = true
        }

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24f), dp(22f), dp(24f), dp(20f))
            alpha = 0f
            scaleX = 0.74f
            scaleY = 0.74f
        }

        val moodDrawable = when {
            mode == PillCardMode.LIMIT_REACHED -> R.drawable.brain_worried
            else -> when (BrainMood.forCount(count, safeLimit)) {
                BrainMood.HEALTHY -> R.drawable.brain_healthy
                BrainMood.WORRIED -> R.drawable.brain_worried
                BrainMood.TIRED -> R.drawable.brain_tired
                BrainMood.DROOPY -> R.drawable.brain_droopy
                BrainMood.ROTTED -> R.drawable.brain_rotted
            }
        }
        val mascot = ImageView(context).apply {
            setImageResource(moodDrawable)
            layoutParams = LinearLayout.LayoutParams(dp(86f), dp(86f)).apply {
                bottomMargin = dp(10f)
            }
        }

        val isAlertTone = mode == PillCardMode.LIMIT_REACHED || over > 0 || remaining == 0
        val badge = TextView(context).apply {
            text = "$count / $safeLimit reels"
            setTextColor(if (isAlertTone) Color.parseColor("#FFFFFF") else Color.parseColor("#FFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            setPadding(dp(14f), dp(5f), dp(14f), dp(5f))
            background = GradientDrawable().apply {
                setColor(if (isAlertTone) Color.parseColor("#33D71921") else Color.parseColor("#22FFFFFF"))
                cornerRadius = dp(999f).toFloat()
                setStroke(dp(1f), if (isAlertTone) Color.parseColor("#AAD71921") else Color.parseColor("#44FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12f) }
        }

        val headlineText = when {
            mode == PillCardMode.LIMIT_REACHED -> "Hey, you've already watched your reels"
            over > 0 -> "$over over your limit"
            remaining == 0 -> "Daily limit reached"
            remaining == 1 -> "1 reel left today"
            else -> "$remaining reels left today"
        }
        val headline = TextView(context).apply {
            text = headlineText
            setTextColor(Color.parseColor("#FFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (mode == PillCardMode.LIMIT_REACHED) 21f else 23f)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            gravity = Gravity.CENTER
            setLineSpacing(dp(2f).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8f) }
        }

        val subText = when {
            mode == PillCardMode.LIMIT_REACHED ->
                "You've crossed your daily limit for today. Just a heads-up — no lock, no block."
            over > 0 ->
                "Want to cut off Reels right now without leaving?"
            else ->
                "Need a break? Lock Reels right now from here."
        }
        val subMsg = TextView(context).apply {
            text = subText
            setTextColor(Color.parseColor("#D4D4D4"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            gravity = Gravity.CENTER
            setLineSpacing(dp(3f).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = if (mode == PillCardMode.INFO_AND_LOCK) dp(18f) else 0 }
        }

        content.addView(mascot)
        content.addView(badge)
        content.addView(headline)
        content.addView(subMsg)

        var retracting = false
        var startRetract: (() -> Unit)? = null

        if (mode == PillCardMode.INFO_AND_LOCK) {
            val buttonStack = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(54f)
                )
            }
            val lip = View(context).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#40FFFFFF"))
                    cornerRadius = dp(999f).toFloat()
                }
            }
            buttonStack.addView(
                lip,
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(49f), Gravity.BOTTOM)
            )
            val lockBtn = Button(context).apply {
                text = "Lock reels for 1 hour"
                isAllCaps = false
                setTextColor(Color.parseColor("#000000"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
                stateListAnimator = null
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#FFFFFF"), Color.parseColor("#FFFFFF"))
                ).apply { cornerRadius = dp(999f).toFloat() }
                setOnClickListener {
                    performTickHaptic()
                    hideLimitReminderInternal()
                    onLockReelsOneHour()
                }
            }
            buttonStack.addView(
                lockBtn,
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(49f), Gravity.TOP)
            )
            content.addView(buttonStack)

            val keepBtn = TextView(context).apply {
                text = "Keep watching"
                setTextColor(Color.parseColor("#8C8C8C"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(16f), dp(12f), dp(16f), dp(2f))
                setOnClickListener { startRetract?.invoke() }
            }
            content.addView(keepBtn)
        }

        morphCard.addView(
            content,
            FrameLayout.LayoutParams(targetW, targetH, Gravity.CENTER)
        )

        val pillProxy = ImageView(context).apply {
            setImageResource(R.drawable.brain_pill_icon)
            alpha = 1f
        }
        morphCard.addView(
            pillProxy,
            FrameLayout.LayoutParams(dp(28f * scale), dp(28f * scale), Gravity.CENTER)
        )

        val cardLp = FrameLayout.LayoutParams(startW, startH, Gravity.TOP or Gravity.START).apply {
            leftMargin = startX
            topMargin = startY
        }
        root.addView(morphCard, cardLp)

        val flags = if (mode == PillCardMode.INFO_AND_LOCK) {
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        }

        val overlayParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            pillOverlayType(),
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            setTitle("BrainGuardPillCard")
            windowAnimations = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val added = runCatching {
            windowManager.addView(root, overlayParams)
            true
        }.getOrElse {
            if (Settings.canDrawOverlays(context)) {
                overlayParams.type = shieldOverlayType()
                runCatching {
                    windowManager.addView(root, overlayParams)
                    true
                }.getOrDefault(false)
            } else {
                false
            }
        }

        if (!added) {
            isLimitReminderActive = false
            if (showPillAfter) {
                showOrUpdatePill(latestCount, latestDailyLimit, latestSize, startX, startY)
            }
            return
        }

        limitReminderView = root

        val retractAction = {
            if (!retracting && limitReminderView === root) {
                retracting = true
                limitReminderDismissRunnable?.let { handler.removeCallbacks(it) }
                limitReminderDismissRunnable = null
                limitReminderAnimator?.cancel()

                val curW = cardLp.width
                val curH = cardLp.height
                val curX = cardLp.leftMargin
                val curY = cardLp.topMargin
                val curRadius = cardBg.cornerRadius

                limitReminderAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 320L
                    interpolator = DecelerateInterpolator(2.0f)
                    addUpdateListener { anim ->
                        val f = anim.animatedValue as Float
                        cardLp.width = (curW + (startW - curW) * f).toInt().coerceAtLeast(startW)
                        cardLp.height = (curH + (startH - curH) * f).toInt().coerceAtLeast(startH)
                        cardLp.leftMargin = (curX + (startX - curX) * f).toInt()
                        cardLp.topMargin = (curY + (startY - curY) * f).toInt()
                        morphCard.layoutParams = cardLp
                        cardBg.cornerRadius = curRadius + ((startH / 2f) - curRadius) * f
                        cardBg.setColor(argb.evaluate(f, endBgColor, startBgColor) as Int)
                        cardBg.setStroke(dp(2f), argb.evaluate(f, endStrokeColor, startStrokeColor) as Int)
                        root.setBackgroundColor(argb.evaluate(f, Color.parseColor("#CC000000"), Color.TRANSPARENT) as Int)
                        content.alpha = (1f - f * 2.2f).coerceIn(0f, 1f)
                        content.scaleX = 1f - 0.25f * f
                        content.scaleY = 1f - 0.25f * f
                        pillProxy.alpha = ((f - 0.55f) / 0.45f).coerceIn(0f, 1f)
                    }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            hideLimitReminderInternal()
                            if (showPillAfter) {
                                showOrUpdatePill(latestCount, latestDailyLimit, latestSize, startX, startY)
                            }
                        }
                    })
                    start()
                }
            }
        }
        startRetract = retractAction

        root.setOnClickListener { retractAction() }
        if (mode == PillCardMode.LIMIT_REACHED) {
            morphCard.setOnClickListener { retractAction() }
        } else {
            root.setOnKeyListener { _, keyCode, event ->
                if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    retractAction()
                    true
                } else {
                    false
                }
            }
        }

        // Smooth overshoot morph from exact pill position -> center card!
        performTickHaptic()
        val endRadius = dp(32f).toFloat()
        val startRadius = startH / 2f
        limitReminderAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 430L
            interpolator = OvershootInterpolator(0.82f)
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                val cf = f.coerceIn(0f, 1f)
                cardLp.width = (startW + (targetW - startW) * f).toInt().coerceAtLeast(startW)
                cardLp.height = (startH + (targetH - startH) * f).toInt().coerceAtLeast(startH)
                cardLp.leftMargin = (startX + (targetX - startX) * f).toInt()
                cardLp.topMargin = (startY + (targetY - startY) * f).toInt()
                morphCard.layoutParams = cardLp
                cardBg.cornerRadius = startRadius + (endRadius - startRadius) * cf
                cardBg.setColor(argb.evaluate(cf, startBgColor, endBgColor) as Int)
                cardBg.setStroke(dp(2f), argb.evaluate(cf, startStrokeColor, endStrokeColor) as Int)
                root.setBackgroundColor(argb.evaluate(cf, Color.TRANSPARENT, Color.parseColor("#CC000000")) as Int)
                pillProxy.alpha = (1f - cf * 2.8f).coerceIn(0f, 1f)
                val contentProg = ((cf - 0.35f) / 0.65f).coerceIn(0f, 1f)
                content.alpha = contentProg
                content.scaleX = 0.78f + 0.22f * contentProg
                content.scaleY = 0.78f + 0.22f * contentProg
            }
            start()
        }

        if (mode == PillCardMode.LIMIT_REACHED) {
            val dismissTask = Runnable { retractAction() }
            limitReminderDismissRunnable = dismissTask
            handler.postDelayed(dismissTask, 4500L)
        }
    }

    fun hideLimitReminder() {
        handler.post { hideLimitReminderInternal() }
    }

    private fun hideLimitReminderInternal() {
        limitReminderDismissRunnable?.let { handler.removeCallbacks(it) }
        limitReminderDismissRunnable = null
        limitReminderAnimator?.cancel()
        limitReminderAnimator = null
        limitReminderView?.let { v -> runCatching { windowManager.removeView(v) } }
        limitReminderView = null
        isLimitReminderActive = false
    }

    fun hidePill() {
        handler.post {
            sessionPillX = null
            sessionPillY = null
            removePillInternal()
        }
    }

    private fun removePillInternal() {
        velocityTracker?.recycle()
        velocityTracker = null
        pillSnapAnimator?.cancel()
        pillSnapAnimator = null
        removeDismissTargetWindow()
        isDraggingPill = false
        hoveringDismiss = false
        pillCountText?.animate()?.cancel()
        pillNextText?.animate()?.cancel()
        pillView?.let { v -> runCatching { windowManager.removeView(v) } }
        pillView = null
        pillParams = null
        pillCountContainer = null
        pillCountText = null
        pillNextText = null
        displayedCount = -1
        pillBackground = null
        currentPillSize = null
    }

    fun showBlockShield(decision: BlockDecision, cooldownSeconds: Int) {
        if (!useAccessibilityOverlayForPill && !Settings.canDrawOverlays(context)) return
        handler.post {
            if (blockView != null && activeDecision?.reasonTitle == decision.reasonTitle &&
                activeDecision?.targetPackage == decision.targetPackage
            ) {
                return@post
            }
            hideBlockShieldInternal()
            activeDecision = decision
            requestTransientAudioPause()

            // Solid warm obsidian so the blocked app's loading screen cannot peek through
            val root = FrameLayout(context).apply {
                setBackgroundColor(Color.parseColor("#FF000000"))
                isClickable = true
                isFocusable = true
                isFocusableInTouchMode = true
                setOnKeyListener { _, keyCode, event ->
                    if (keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_UP) {
                        hideBlockShield()
                        onLeaveRequested(decision.isFullApp)
                        true
                    } else {
                        false
                    }
                }
            }

            val glow = View(context).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(
                        Color.parseColor("#22FFFFFF"),
                        Color.parseColor("#08FFFFFF"),
                        Color.TRANSPARENT
                    )
                )
            }
            root.addView(
                glow,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    dp(320f),
                    Gravity.TOP
                )
            )

            val shell = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(24f), dp(52f), dp(24f), dp(40f))
            }

            shell.addView(
                View(context),
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            )

            val mascot = ImageView(context).apply {
                setImageResource(if (decision.isStrictActive) R.drawable.brain_strict else R.drawable.brain_referee)
                layoutParams = LinearLayout.LayoutParams(dp(188f), dp(188f)).apply {
                    bottomMargin = dp(20f)
                }
            }

            val badge = TextView(context).apply {
                text = decision.reasonTitle
                setTextColor(Color.parseColor("#000000"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
                setPadding(dp(18f), dp(8f), dp(18f), dp(8f))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#FFFFFF"))
                    cornerRadius = dp(999f).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(18f) }
            }

            val headline = TextView(context).apply {
                text = if (decision.isFullApp) "This app is blocked" else "Reels are blocked"
                setTextColor(Color.parseColor("#FFFFFF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
                typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6f) }
            }

            val accessSub = TextView(context).apply {
                text = "You cannot access it right now."
                setTextColor(Color.parseColor("#8C8C8C"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(26f) }
            }

            val timerBox = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(22f), dp(16f), dp(22f), dp(16f))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#181510"))
                    cornerRadius = dp(22f).toFloat()
                    setStroke(dp(1f), Color.parseColor("#3A2E1E"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(16f) }
            }

            val timerLabel = TextView(context).apply {
                text = if (decision.isStrictActive) "MONK MODE TIMER" else "UNLOCKS IN"
                setTextColor(Color.parseColor("#9E988E"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                letterSpacing = 0.08f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(4f) }
            }

            val timerTv = TextView(context).apply {
                text = formatRemaining(decision.unlockAtEpochMillis)
                setTextColor(Color.parseColor("#FFC700"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
                typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
                fontFeatureSettings = "tnum"
                gravity = Gravity.CENTER
            }
            countdownText = timerTv
            timerBox.addView(timerLabel)
            timerBox.addView(timerTv)

            val motivTv = TextView(context).apply {
                text = formatMotivation(decision)
                setTextColor(Color.parseColor("#FFFFFF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                setLineSpacing(dp(4f).toFloat(), 1f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    leftMargin = dp(8f)
                    rightMargin = dp(8f)
                }
            }
            motivationText = motivTv

            shell.addView(mascot)
            shell.addView(badge)
            shell.addView(headline)
            shell.addView(accessSub)
            shell.addView(timerBox)
            shell.addView(motivTv)

            shell.addView(
                View(context),
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.25f)
            )

            if (decision.allowCooldownSnooze && !decision.isStrictActive) {
                cooldownLeft = cooldownSeconds
                val snooze = Button(context).apply {
                    isAllCaps = false
                    text = "Take a 5m break (wait ${cooldownLeft}s)"
                    setTextColor(Color.parseColor("#8C8C8C"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setBackgroundColor(Color.TRANSPARENT)
                    isEnabled = false
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(8f) }
                    setOnClickListener {
                        if (cooldownLeft <= 0) {
                            hideBlockShield()
                            onSnoozeGranted()
                        }
                    }
                }
                snoozeBtn = snooze
                shell.addView(snooze)
                startCooldownTick()
            } else if (decision.isStrictActive) {
                val strictNote = TextView(context).apply {
                    text = "Monk Mode is locked — no ending early."
                    setTextColor(Color.parseColor("#8A8378"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(12f) }
                }
                shell.addView(strictNote)
            }

            val buttonStack = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(61f)
                )
            }
            val lip = View(context).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#40FFFFFF"))
                    cornerRadius = dp(999f).toFloat()
                }
            }
            buttonStack.addView(
                lip,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    dp(56f),
                    Gravity.BOTTOM
                )
            )
            val closeBtn = Button(context).apply {
                text = if (decision.isFullApp) "Close app" else "Leave Reels"
                isAllCaps = false
                setTextColor(Color.parseColor("#000000"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#FFFFFF"), Color.parseColor("#FFFFFF"))
                ).apply {
                    cornerRadius = dp(999f).toFloat()
                }
                stateListAnimator = null
                setOnClickListener {
                    hideBlockShield()
                    onLeaveRequested(decision.isFullApp)
                }
            }
            buttonStack.addView(
                closeBtn,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    dp(56f),
                    Gravity.TOP
                )
            )
            shell.addView(buttonStack)

            root.addView(
                shell,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                shieldOverlayType(),
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                title = "BrainGuardBlockShield"
                windowAnimations = 0
            }

            runCatching {
                windowManager.addView(root, params)
                blockView = root
                startCountdownTick()
            }
        }
    }

    fun isShieldShowingFor(packageName: String): Boolean =
        blockView != null && activeDecision?.targetPackage == packageName

    fun hideBlockShield() {
        handler.post { hideBlockShieldInternal() }
    }

    private fun hideBlockShieldInternal() {
        countdownRunnable?.let { handler.removeCallbacks(it) }
        cooldownRunnable?.let { handler.removeCallbacks(it) }
        countdownRunnable = null
        cooldownRunnable = null
        abandonTransientAudioPause()
        blockView?.let { v -> runCatching { windowManager.removeView(v) } }
        blockView = null
        countdownText = null
        motivationText = null
        snoozeBtn = null
        activeDecision = null
    }

    private fun requestTransientAudioPause() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (activeAudioFocusRequest == null) {
                    val req = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                        .setAudioAttributes(
                            android.media.AudioAttributes.Builder()
                                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        .setOnAudioFocusChangeListener(legacyAudioFocusListener)
                        .build()
                    activeAudioFocusRequest = req
                    am.requestAudioFocus(req)
                }
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    legacyAudioFocusListener,
                    android.media.AudioManager.STREAM_MUSIC,
                    android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            }
        }
    }

    private fun abandonTransientAudioPause() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeAudioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                activeAudioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(legacyAudioFocusListener)
            }
        }
    }

    private fun startCountdownTick() {
        val r = object : Runnable {
            override fun run() {
                val dec = activeDecision ?: return
                val until = dec.unlockAtEpochMillis
                if (until != null && System.currentTimeMillis() >= until) {
                    hideBlockShieldInternal()
                    return
                }
                countdownText?.text = formatRemaining(until)
                if (dec.isStrictActive && until != null) {
                    val rem = (until - System.currentTimeMillis()).coerceAtLeast(0L)
                    motivationText?.text = BlockEvaluator.formatStudyMotivation(rem)
                }
                handler.postDelayed(this, 1000L)
            }
        }
        countdownRunnable = r
        handler.postDelayed(r, 1000L)
    }

    private fun startCooldownTick() {
        val r = object : Runnable {
            override fun run() {
                cooldownLeft -= 1
                val btn = snoozeBtn ?: return
                if (cooldownLeft <= 0) {
                    btn.isEnabled = true
                    btn.text = "Snooze 5 minutes"
                    btn.setTextColor(Color.parseColor("#FFFFFF"))
                } else {
                    btn.text = "Take a 5m break (wait ${cooldownLeft}s)"
                    handler.postDelayed(this, 1000L)
                }
            }
        }
        cooldownRunnable = r
        handler.postDelayed(r, 1000L)
    }

    private fun formatRemaining(untilMillis: Long?): String {
        if (untilMillis == null) return "Locked"
        val rem = (untilMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        return BlockEvaluator.formatUnlockCountdown(rem)
    }

    private fun formatMotivation(decision: BlockDecision): String {
        if (decision.isStrictActive && decision.unlockAtEpochMillis != null) {
            val rem = (decision.unlockAtEpochMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            return BlockEvaluator.formatStudyMotivation(rem)
        }
        return decision.motivationText ?: ""
    }

    fun release() {
        hideChoiceDialog()
        hideLimitReminder()
        hidePill()
        hideBlockShield()
    }
}

package com.brainguard.app.service

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Choreographer
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.brainguard.app.R
import com.brainguard.app.data.BlockDecision
import com.brainguard.app.data.CounterSize
import com.brainguard.app.data.OverlayBounds
import com.brainguard.app.data.PillPositionMath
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
    private val onPillMoved: (xRatio: Float, yRatio: Float) -> Unit,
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
    private var latestSavedXRatio: Float? = null
    private var latestSavedYRatio: Float? = null
    private var sessionPillXRatio: Float? = null
    private var sessionPillYRatio: Float? = null
    private var migratedLegacyCoords: Boolean = false
    private var lastDisplayGeometry: ScreenGeometry? = null
    private var configCallbacksRegistered: Boolean = false
    private val displayConfigCallbacks = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            handler.post { reclampPillForDisplayChange() }
        }

        @Deprecated("Deprecated in Java")
        override fun onLowMemory() = Unit
    }

    // Pill state
    private var pillView: LinearLayout? = null
    private var pillParams: WindowManager.LayoutParams? = null
    private var pillNumberView: CenteredDotNumberOdometerView? = null
    private var displayedCount: Int = -1
    private var pillBackground: GradientDrawable? = null
    private var currentPillSize: CounterSize? = null
    private var pillSnapAnimator: ValueAnimator? = null
    private var velocityTracker: VelocityTracker? = null
    private var isDraggingPill: Boolean = false
    private var hoveringDismiss: Boolean = false
    private var dragChoreographer: Choreographer? = null
    private var pendingDragFrameCallback: Choreographer.FrameCallback? = null
    private var pendingDragX: Int = 0
    private var pendingDragY: Int = 0
    private var hasPendingDragCoords: Boolean = false

    // Mechanical Nothing OS motion curves (zero bouncy overshoot)
    private val moveEasing = PathInterpolator(0.4f, 0f, 0.2f, 1f)
    private val enterEasing = PathInterpolator(0.2f, 0f, 0f, 1f)

    // Bundled SIL OFL Nothing OS fonts (Bitcount Prop Single round dot-matrix + Space Grotesk + Space Mono)
    private val dotoFont: Typeface by lazy {
        runCatching { ResourcesCompat.getFont(context, R.font.bitcount_prop_single) }.getOrNull()
            ?: Typeface.create("monospace", Typeface.BOLD)
    }
    private val sansFont: Typeface by lazy {
        runCatching { ResourcesCompat.getFont(context, R.font.space_grotesk_variable) }.getOrNull()
            ?: Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val sansBoldFont: Typeface by lazy {
        Typeface.create(sansFont, Typeface.BOLD)
    }
    private val monoRegularFont: Typeface by lazy {
        runCatching { ResourcesCompat.getFont(context, R.font.space_mono_regular) }.getOrNull()
            ?: Typeface.create("monospace", Typeface.NORMAL)
    }
    private val monoBoldFont: Typeface by lazy {
        runCatching { ResourcesCompat.getFont(context, R.font.space_mono_bold) }.getOrNull()
            ?: Typeface.create("monospace", Typeface.BOLD)
    }

    private fun TextView.applyDoto(weight: Int = 420) {
        typeface = dotoFont
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                fontVariationSettings = "'wght' ${weight.coerceIn(400, 450)}, 'ELSH' 0, 'ELXP' 0, 'slnt' 0, 'CRSV' 0"
            }
        }
        fontFeatureSettings = "tnum"
    }

    private fun TextView.applySansBold() {
        typeface = sansBoldFont
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { fontVariationSettings = "'wght' 700" }
        }
    }

    private fun TextView.applySansMedium() {
        typeface = sansFont
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { fontVariationSettings = "'wght' 500" }
        }
    }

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
    private var screenStateReceiverRegistered = false
    private var isScreenInteractive = true
    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    handler.post { pauseBlockShieldTimers() }
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenInteractive = true
                    handler.post { resumeBlockShieldTimers() }
                }
            }
        }
    }
    private val audioManager by lazy { context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager }
    private var activeAudioFocusRequest: android.media.AudioFocusRequest? = null
    private val legacyAudioFocusListener = android.media.AudioManager.OnAudioFocusChangeListener { }

    private fun pillOverlayType(): Int =
        if (useAccessibilityOverlayForPill || !Settings.canDrawOverlays(context)) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun applySafeOverlayOpacity(params: WindowManager.LayoutParams) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            params.type != WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY &&
            (params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0
        ) {
            val maxOpacity = (context.getSystemService(Context.INPUT_SERVICE) as? InputManager)
                ?.maximumObscuringOpacityForTouch
                ?: return
            if (params.alpha > maxOpacity) {
                params.alpha = maxOpacity.coerceIn(0f, 1f)
            }
        }
    }

    private fun cancelPendingDragFrame(flushToParams: Boolean = false): Boolean {
        pendingDragFrameCallback?.let { cb ->
            runCatching { dragChoreographer?.removeFrameCallback(cb) }
        }
        pendingDragFrameCallback = null
        val flushed = flushToParams && hasPendingDragCoords
        val targetX = pendingDragX
        val targetY = pendingDragY
        hasPendingDragCoords = false
        if (flushed) {
            val p = pillParams
            if (p != null && (p.x != targetX || p.y != targetY)) {
                p.x = targetX
                p.y = targetY
                return true
            }
        }
        return false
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

    private data class ScreenGeometry(
        val width: Int,
        val height: Int,
        val insetLeft: Int,
        val insetTop: Int,
        val insetRight: Int,
        val insetBottom: Int
    )

    private fun screenGeometry(): ScreenGeometry {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            val bounds = metrics.bounds
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            ScreenGeometry(
                width = bounds.width().coerceAtLeast(1),
                height = bounds.height().coerceAtLeast(1),
                insetLeft = insets.left,
                insetTop = insets.top,
                insetRight = insets.right,
                insetBottom = insets.bottom
            )
        } else {
            val dm = context.resources.displayMetrics
            val compatInsets = pillView?.let { v ->
                ViewCompat.getRootWindowInsets(v)?.getInsetsIgnoringVisibility(
                    WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
                )
            }
            val defaultTop = dp(24f)
            val defaultBottom = dp(48f)
            ScreenGeometry(
                width = dm.widthPixels.coerceAtLeast(1),
                height = dm.heightPixels.coerceAtLeast(1),
                insetLeft = compatInsets?.left ?: 0,
                insetTop = maxOf(defaultTop, compatInsets?.top ?: 0),
                insetRight = compatInsets?.right ?: 0,
                insetBottom = maxOf(defaultBottom, compatInsets?.bottom ?: 0)
            )
        }
    }

    private fun screenSize(): Pair<Int, Int> {
        val g = screenGeometry()
        return g.width to g.height
    }

    private fun pillBounds(
        pillWidth: Int,
        pillHeight: Int,
        edgeMarginPx: Int = dp(8f),
        geometry: ScreenGeometry = screenGeometry()
    ): OverlayBounds = PillPositionMath.computeUsableBounds(
        screenWidth = geometry.width,
        screenHeight = geometry.height,
        insetLeft = geometry.insetLeft,
        insetTop = geometry.insetTop,
        insetRight = geometry.insetRight,
        insetBottom = geometry.insetBottom,
        pillWidth = pillWidth,
        pillHeight = pillHeight,
        edgeMarginPx = edgeMarginPx
    )

    private fun defaultYRatioFor(bounds: OverlayBounds): Float =
        PillPositionMath.defaultYRatioForOffset(bounds, preferredTopOffsetPx = dp(24f))

    private fun registerDisplayConfigCallbacks() {
        if (configCallbacksRegistered) return
        runCatching {
            context.registerComponentCallbacks(displayConfigCallbacks)
            configCallbacksRegistered = true
        }
    }

    private fun unregisterDisplayConfigCallbacks() {
        if (!configCallbacksRegistered) return
        runCatching { context.unregisterComponentCallbacks(displayConfigCallbacks) }
        configCallbacksRegistered = false
    }

    private fun reclampPillForDisplayChange() {
        val v = pillView ?: return
        val params = pillParams ?: return
        if (isDraggingPill) return
        val geom = screenGeometry()
        lastDisplayGeometry = geom
        val scale = latestSize.scaleFactor.coerceAtLeast(0.85f)
        val vw = v.width.takeIf { it > 0 } ?: dp(48f * scale)
        val vh = v.height.takeIf { it > 0 } ?: dp(42f * scale)
        val bounds = pillBounds(vw, vh, geometry = geom)
        val (rx, ry) = PillPositionMath.resolveRatios(
            xRatio = sessionPillXRatio ?: latestSavedXRatio,
            yRatio = sessionPillYRatio ?: latestSavedYRatio,
            legacyX = latestSavedX,
            legacyY = latestSavedY,
            bounds = bounds,
            defaultYRatio = defaultYRatioFor(bounds)
        )
        val (nx, ny) = PillPositionMath.ratiosToPixels(rx, ry, bounds)
        if (params.x != nx || params.y != ny) {
            params.x = nx
            params.y = ny
            runCatching { windowManager.updateViewLayout(v, params) }
        }
        val dView = dismissView
        val dParams = dismissParams
        if (dView != null && dParams != null) {
            val newDismissY = (geom.height - geom.insetBottom - dp(128f)).coerceAtLeast(bounds.minY)
            if (dParams.y != newDismissY) {
                dParams.y = newDismissY
                runCatching { windowManager.updateViewLayout(dView, dParams) }
            }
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
            ratio >= 1.0f -> Color.parseColor("#F2D71921") to Color.parseColor("#FFFFFF")
            ratio >= 0.75f -> Color.parseColor("#F0000000") to Color.parseColor("#FFC700")
            else -> Color.parseColor("#F0000000") to Color.parseColor("#FFFFFF")
        }
    }

    private fun pillStrokeFor(count: Int, dailyLimit: Int): Int {
        val ratio = count.toFloat() / dailyLimit.coerceAtLeast(1).toFloat()
        return when {
            ratio >= 1.0f -> Color.parseColor("#4DFFFFFF")
            ratio >= 0.75f -> Color.parseColor("#FFC700")
            else -> Color.parseColor("#52FFFFFF")
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun showOrUpdatePill(
        count: Int,
        dailyLimit: Int,
        size: CounterSize,
        savedX: Int,
        savedY: Int,
        savedXRatio: Float? = null,
        savedYRatio: Float? = null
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
            if (savedXRatio != null && savedYRatio != null && savedXRatio.isFinite() && savedYRatio.isFinite()) {
                latestSavedXRatio = PillPositionMath.clampRatio(savedXRatio)
                latestSavedYRatio = PillPositionMath.clampRatio(savedYRatio)
                migratedLegacyCoords = true
            }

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
                    setStroke(dp(1.2f).coerceAtLeast(1), strokeColor)
                }
                pillBackground = bg

                val container = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    minimumWidth = dp(46f * scale)
                    setPadding(dp(14f * scale), dp(7f * scale), dp(14f * scale), dp(7f * scale))
                    background = bg
                    elevation = 0f
                }

                val numberView = CenteredDotNumberOdometerView(
                    context = context,
                    textSizePx = TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_SP,
                        17f * scale,
                        context.resources.displayMetrics
                    ),
                    font = dotoFont,
                    heightPx = dp(28f * scale),
                    initialCount = count,
                    initialColor = textColor
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        dp(28f * scale)
                    )
                }
                container.addView(numberView)

                val geom = screenGeometry()
                lastDisplayGeometry = geom
                val estWidth = dp(48f * scale)
                val estHeight = dp(42f * scale)
                val bounds = pillBounds(estWidth, estHeight, geometry = geom)
                val hasSavedRatios = (latestSavedXRatio != null && latestSavedYRatio != null)
                val (resolvedRx, resolvedRy) = PillPositionMath.resolveRatios(
                    xRatio = sessionPillXRatio ?: latestSavedXRatio,
                    yRatio = sessionPillYRatio ?: latestSavedYRatio,
                    legacyX = savedX,
                    legacyY = savedY,
                    bounds = bounds,
                    defaultYRatio = defaultYRatioFor(bounds)
                )
                if (!hasSavedRatios && !migratedLegacyCoords && savedX > 0) {
                    migratedLegacyCoords = true
                    latestSavedXRatio = resolvedRx
                    latestSavedYRatio = resolvedRy
                    onPillMoved(resolvedRx, resolvedRy)
                }
                val (startX, startY) = PillPositionMath.ratiosToPixels(resolvedRx, resolvedRy, bounds)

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
                    applySafeOverlayOpacity(this)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                    container.setOnApplyWindowInsetsListener { _, insets ->
                        handler.post { reclampPillForDisplayChange() }
                        insets
                    }
                }

                // Dynamically re-center the pill whenever width changes (e.g. 9 -> 10, 99 -> 100)
                // so 1-digit numbers stay dead-center and 2+ digit numbers shift left by half the delta.
                container.addOnLayoutChangeListener { v, left, _, right, _, oldLeft, _, oldRight, _ ->
                    if (pillView !== container || isDraggingPill) return@addOnLayoutChangeListener
                    val newW = right - left
                    val oldW = oldRight - oldLeft
                    if (newW <= 0 || newW == oldW) return@addOnLayoutChangeListener
                    val layoutBounds = pillBounds(newW, v.height.coerceAtLeast(estHeight))
                    val targetX = if (sessionPillXRatio == null && latestSavedXRatio == null && latestSavedX <= 0) {
                        PillPositionMath.ratiosToPixels(PillPositionMath.DEFAULT_X_RATIO, 0f, layoutBounds).first
                    } else if (oldW > 0) {
                        val centerX = params.x + oldW / 2
                        (centerX - newW / 2).coerceIn(layoutBounds.minX, layoutBounds.maxX).also { clampedX ->
                            val (rx, _) = PillPositionMath.pixelsToRatios(clampedX, params.y, layoutBounds)
                            sessionPillXRatio = rx
                        }
                    } else {
                        return@addOnLayoutChangeListener
                    }
                    if (params.x != targetX) {
                        params.x = targetX
                        v.post {
                            if (pillView === container && !isDraggingPill) {
                                runCatching { windowManager.updateViewLayout(v, params) }
                            }
                        }
                    }
                }

                var startParamsX = 0
                var startParamsY = 0
                var downRawX = 0f
                var downRawY = 0f
                var downTimeMs = 0L

                container.setOnTouchListener { v, event ->
                    val curGeom = screenGeometry()
                    val curW = curGeom.width
                    val curH = curGeom.height
                    val vw = v.width.coerceAtLeast(estWidth)
                    val vh = v.height.coerceAtLeast(estHeight)
                    val touchBounds = pillBounds(vw, vh, geometry = curGeom)
                    val clampMinX = touchBounds.minX.toFloat()
                    val clampMaxX = touchBounds.maxX.toFloat()
                    val clampMinY = touchBounds.minY.toFloat()
                    val clampMaxY = touchBounds.maxY.toFloat()

                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            cancelPendingDragFrame()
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
                                val curX = if (hasPendingDragCoords) pendingDragX else params.x
                                val curY = if (hasPendingDragCoords) pendingDragY else params.y
                                if (nx != curX || ny != curY) {
                                    pendingDragX = nx
                                    pendingDragY = ny
                                    hasPendingDragCoords = true
                                    if (pendingDragFrameCallback == null) {
                                        val c = dragChoreographer
                                            ?: Choreographer.getInstance().also { dragChoreographer = it }
                                        val cb = Choreographer.FrameCallback {
                                            pendingDragFrameCallback = null
                                            if (!isDraggingPill || !hasPendingDragCoords || pillView !== v) {
                                                hasPendingDragCoords = false
                                                return@FrameCallback
                                            }
                                            val targetX = pendingDragX
                                            val targetY = pendingDragY
                                            hasPendingDragCoords = false
                                            if (targetX != params.x || targetY != params.y) {
                                                params.x = targetX
                                                params.y = targetY
                                                runCatching { windowManager.updateViewLayout(v, params) }
                                            }
                                        }
                                        pendingDragFrameCallback = cb
                                        c.postFrameCallback(cb)
                                    }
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
                            val flushedCoords = cancelPendingDragFrame(flushToParams = wasDragging && !droppedOnClose)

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
                                    val restoreXRatio = latestSavedXRatio
                                    val restoreYRatio = latestSavedYRatio
                                    removePillInternal()
                                    showHideDurationDialog(
                                        onChosen = { untilMillis ->
                                            sessionPillXRatio = null
                                            sessionPillYRatio = null
                                            hideChoiceDialogInternal()
                                            onPillHideRequested(untilMillis)
                                        },
                                        onCancel = {
                                            hideChoiceDialogInternal()
                                            onPillHideRequested(null)
                                            showOrUpdatePill(
                                                restoreCount,
                                                restoreLimit,
                                                restoreSize,
                                                restoreX,
                                                restoreY,
                                                restoreXRatio,
                                                restoreYRatio
                                            )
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
                                        showPillAfter = true,
                                        savedXRatio = sessionPillXRatio ?: latestSavedXRatio,
                                        savedYRatio = sessionPillYRatio ?: latestSavedYRatio
                                    )
                                }
                                else -> {
                                    // Free placement — clamp to cutout-safe bounds and persist normalized ratios.
                                    val finalX = params.x.coerceIn(touchBounds.minX, touchBounds.maxX)
                                    val finalY = params.y.coerceIn(touchBounds.minY, touchBounds.maxY)
                                    val (newRx, newRy) = PillPositionMath.pixelsToRatios(finalX, finalY, touchBounds)
                                    sessionPillXRatio = newRx
                                    sessionPillYRatio = newRy
                                    if (wasDragging && (newRx != latestSavedXRatio || newRy != latestSavedYRatio)) {
                                        latestSavedXRatio = newRx
                                        latestSavedYRatio = newRy
                                        migratedLegacyCoords = true
                                        onPillMoved(newRx, newRy)
                                    }
                                    if (params.x != finalX || params.y != finalY) {
                                        animatePillTo(finalX, finalY) {}
                                    } else if (flushedCoords) {
                                        runCatching { windowManager.updateViewLayout(v, params) }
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
                        applySafeOverlayOpacity(params)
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
                    pillNumberView = numberView
                    displayedCount = count
                    registerDisplayConfigCallbacks()
                    // Pixel-exact horizontal centering when starting a fresh session at default position
                    if (sessionPillXRatio == null && latestSavedXRatio == null && savedX <= 0) {
                        container.post {
                            if (pillView === container &&
                                sessionPillXRatio == null &&
                                latestSavedXRatio == null &&
                                latestSavedX <= 0 &&
                                !isDraggingPill
                            ) {
                                val layoutBounds = pillBounds(
                                    container.width.coerceAtLeast(estWidth),
                                    container.height.coerceAtLeast(estHeight)
                                )
                                val centeredX = PillPositionMath.ratiosToPixels(
                                    PillPositionMath.DEFAULT_X_RATIO,
                                    0f,
                                    layoutBounds
                                ).first
                                if (params.x != centeredX) {
                                    params.x = centeredX
                                    runCatching { windowManager.updateViewLayout(container, params) }
                                }
                            }
                        }
                    } else {
                        container.post { reclampPillForDisplayChange() }
                    }
                    // Pre-attach hidden dismiss target after first layout so dragging has ZERO hitch
                    handler.post { ensureDismissTargetAttached() }
                }
            } else {
                pillBackground?.setColor(bgColor)
                pillBackground?.setStroke(dp(1.2f).coerceAtLeast(1), strokeColor)
                val currentGeom = screenGeometry()
                if (!isDraggingPill && lastDisplayGeometry != currentGeom) {
                    reclampPillForDisplayChange()
                }
                if (displayedCount != count) {
                    animateCountSlideUp(count, textColor)
                } else {
                    pillNumberView?.setColor(textColor)
                }
            }
        }
    }

    /**
     * Custom Canvas odometer view measuring exact ink bounds (Paint.getTextBounds) so Bitcount Prop
     * Single's +23/120 trailing blank bearing and vertical asymmetry never push digits off-center.
     */
    private inner class CenteredDotNumberOdometerView(
        context: Context,
        textSizePx: Float,
        font: Typeface,
        private val heightPx: Int,
        initialCount: Int,
        initialColor: Int
    ) : View(context) {
        private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font
            textSize = textSizePx
            color = initialColor
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching {
                    fontVariationSettings = "'wght' 500, 'ELSH' 0, 'ELXP' 0, 'slnt' 0, 'CRSV' 0"
                }
            }
            fontFeatureSettings = "tnum"
        }
        private val curBounds = android.graphics.Rect()
        private val nextBounds = android.graphics.Rect()
        private val aaPadPx = dp(2f).coerceAtLeast(2)

        private var curText: String = initialCount.toString()
        private var nextText: String = curText
        private var curColor: Int = initialColor
        private var nextColor: Int = initialColor
        private var goingUp: Boolean = true
        private var progress: Float = 1f
        private var fixedAnimMaxWidthPx: Int = 0
        private var animator: ValueAnimator? = null

        init {
            paint.getTextBounds(curText, 0, curText.length, curBounds)
            nextBounds.set(curBounds)
        }

        fun setColor(color: Int) {
            if (curColor != color || nextColor != color) {
                curColor = color
                nextColor = color
                invalidate()
            }
        }

        fun animateTo(newCount: Int, newColor: Int, up: Boolean) {
            animator?.cancel()
            if (progress < 1f) {
                curText = nextText
                curColor = nextColor
                curBounds.set(nextBounds)
            }
            nextText = newCount.toString()
            nextColor = newColor
            goingUp = up
            paint.getTextBounds(curText, 0, curText.length, curBounds)
            paint.getTextBounds(nextText, 0, nextText.length, nextBounds)
            val maxInkW = maxOf(curBounds.width(), nextBounds.width())
            val neededW = (kotlin.math.ceil(maxInkW.toDouble()).toInt() + aaPadPx * 2).coerceAtLeast(dp(10f))
            val widthChanged = neededW != fixedAnimMaxWidthPx
            fixedAnimMaxWidthPx = neededW
            progress = 0f
            if (widthChanged) {
                requestLayout()
            }
            invalidate()

            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 200L
                interpolator = enterEasing
                addUpdateListener { a ->
                    progress = a.animatedValue as Float
                    invalidate()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        if (progress >= 0.99f) {
                            curText = nextText
                            curColor = nextColor
                            curBounds.set(nextBounds)
                            progress = 1f
                            val settledW = (kotlin.math.ceil(curBounds.width().toDouble()).toInt() + aaPadPx * 2)
                                .coerceAtLeast(dp(10f))
                            val needsShrink = settledW != fixedAnimMaxWidthPx
                            fixedAnimMaxWidthPx = 0
                            if (needsShrink) {
                                requestLayout()
                            }
                            invalidate()
                        }
                    }
                })
                start()
            }
        }

        fun cancelAnimation() {
            animator?.cancel()
            animator = null
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val desiredW = if (progress < 1f && fixedAnimMaxWidthPx > 0) {
                fixedAnimMaxWidthPx
            } else {
                (kotlin.math.ceil(curBounds.width().toDouble()).toInt() + aaPadPx * 2).coerceAtLeast(dp(10f))
            }
            setMeasuredDimension(desiredW, heightPx)
        }

        override fun onDraw(canvas: android.graphics.Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val slideDist = h.coerceAtLeast(dp(24f).toFloat())

            if (progress >= 1f) {
                paint.color = curColor
                paint.alpha = 255
                val x = (w - curBounds.width()) / 2f - curBounds.left
                val y = (h - curBounds.height()) / 2f - curBounds.top
                canvas.drawText(curText, x, y, paint)
                return
            }

            // Outgoing digit
            canvas.save()
            canvas.clipRect(0f, 0f, w, h)
            val outOffset = if (goingUp) -slideDist * progress else slideDist * progress
            paint.color = curColor
            paint.alpha = ((1f - progress) * 255f).toInt().coerceIn(0, 255)
            val ox = (w - curBounds.width()) / 2f - curBounds.left
            val oy = (h - curBounds.height()) / 2f - curBounds.top + outOffset
            canvas.drawText(curText, ox, oy, paint)

            // Incoming digit
            val inOffset = if (goingUp) slideDist * (1f - progress) else -slideDist * (1f - progress)
            paint.color = nextColor
            paint.alpha = ((0.2f + 0.8f * progress) * 255f).toInt().coerceIn(0, 255)
            val nx = (w - nextBounds.width()) / 2f - nextBounds.left
            val ny = (h - nextBounds.height()) / 2f - nextBounds.top + inOffset
            canvas.drawText(nextText, nx, ny, paint)
            canvas.restore()
        }
    }

    /**
     * Mechanical vertical odometer slide matching Nothing OS zero-overshoot easing.
     */
    private fun animateCountSlideUp(newCount: Int, textColor: Int) {
        val numberView = pillNumberView ?: return
        val pill = pillView
        val goingUp = newCount >= displayedCount
        displayedCount = newCount
        numberView.animateTo(newCount, textColor, goingUp)

        // Subtle crisp pulse on increment (zero bouncy overshoot)
        pill?.let { p ->
            p.animate().cancel()
            p.scaleX = 1f
            p.scaleY = 1f
            p.animate()
                .scaleX(1.04f)
                .scaleY(1.04f)
                .setDuration(80L)
                .setInterpolator(enterEasing)
                .withEndAction {
                    p.animate().scaleX(1f).scaleY(1f).setDuration(110L).setInterpolator(moveEasing).start()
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
            duration = 240L
            interpolator = moveEasing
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

        val circleSize = dp(60f)
        val circleBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#F0000000"))
            setStroke(dp(1.2f).coerceAtLeast(1), Color.parseColor("#FFFFFF"))
        }
        dismissCircleBg = circleBg

        val circle = FrameLayout(context).apply {
            background = circleBg
            elevation = 0f
        }
        val xIcon = VectorCloseIconView(context, strokeColor = Color.WHITE, strokeWidthDp = 2f)
        circle.addView(
            xIcon,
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
            translationY = dp(40f).toFloat()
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
            applySafeOverlayOpacity(this)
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
        wrapper.translationY = dp(34f).toFloat()
        wrapper.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(180L)
            .setInterpolator(enterEasing)
            .start()
    }

    private fun updateDismissTargetVisual(hovered: Boolean) {
        val circle = dismissCircle ?: return
        val bg = dismissCircleBg ?: return
        if (hovered) {
            bg.setColor(Color.parseColor("#F2D71921"))
            bg.setStroke(dp(1.5f).coerceAtLeast(1), Color.parseColor("#FFFFFF"))
            circle.animate().scaleX(1.16f).scaleY(1.16f).setDuration(120L).setInterpolator(enterEasing).start()
        } else {
            bg.setColor(Color.parseColor("#F0000000"))
            bg.setStroke(dp(1.2f).coerceAtLeast(1), Color.parseColor("#FFFFFF"))
            circle.animate().scaleX(1f).scaleY(1f).setDuration(120L).setInterpolator(moveEasing).start()
        }
    }

    private fun hideDismissTarget() {
        val wrapper = dismissView ?: return
        if (!dismissVisible) return
        dismissVisible = false
        dismissCircle?.animate()?.cancel()
        dismissCircle?.scaleX = 1f
        dismissCircle?.scaleY = 1f
        dismissCircleBg?.setColor(Color.parseColor("#F0000000"))
        dismissCircleBg?.setStroke(dp(1.2f).coerceAtLeast(1), Color.parseColor("#FFFFFF"))
        wrapper.animate().cancel()
        wrapper.animate()
            .alpha(0f)
            .translationY(dp(28f).toFloat())
            .setDuration(140L)
            .setInterpolator(moveEasing)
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
                setStroke(dp(1f).coerceAtLeast(1), Color.parseColor("#29FFFFFF"))
            }
            elevation = 0f
            isClickable = true
        }

        val kicker = TextView(context).apply {
            text = "COUNTER"
            setTextColor(Color.parseColor("#80FFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = monoBoldFont
            letterSpacing = 0.16f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8f) }
        }

        val title = TextView(context).apply {
            text = "Hide reel counter?"
            setTextColor(Color.parseColor("#FFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
            applySansBold()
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
            applySansMedium()
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(20f) }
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
            applySansBold()
            stateListAnimator = null
            background = GradientDrawable().apply {
                setColor(if (primary) Color.parseColor("#FFFFFF") else Color.parseColor("#1C1C1C"))
                cornerRadius = dp(999f).toFloat()
                if (!primary) {
                    setStroke(dp(1f).coerceAtLeast(1), Color.parseColor("#29FFFFFF"))
                }
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48f)
            ).apply { bottomMargin = dp(10f) }
            setOnClickListener { onClick() }
        }

        val cancelBtn = TextView(context).apply {
            text = "CANCEL"
            setTextColor(Color.parseColor("#80FFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = monoBoldFont
            letterSpacing = 0.14f
            gravity = Gravity.CENTER
            setPadding(dp(16f), dp(10f), dp(16f), dp(4f))
            setOnClickListener { onCancel() }
        }

        card.addView(kicker)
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
            applySafeOverlayOpacity(this)
        }

        val added = runCatching {
            windowManager.addView(root, params)
            true
        }.getOrElse {
            if (Settings.canDrawOverlays(context)) {
                params.type = shieldOverlayType()
                applySafeOverlayOpacity(params)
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
        showPillAfter: Boolean,
        savedXRatio: Float? = null,
        savedYRatio: Float? = null
    ) {
        handler.post {
            showMorphCard(
                mode = PillCardMode.LIMIT_REACHED,
                count = count,
                dailyLimit = dailyLimit,
                size = size,
                savedX = savedX,
                savedY = savedY,
                showPillAfter = showPillAfter,
                savedXRatio = savedXRatio,
                savedYRatio = savedYRatio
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
        showPillAfter: Boolean,
        savedXRatio: Float? = null,
        savedYRatio: Float? = null
    ) {
        hideLimitReminderInternal()
        val geom = screenGeometry()
        val sw = geom.width
        val sh = geom.height
        val scale = size.scaleFactor.coerceAtLeast(0.85f)
        val safeLimit = dailyLimit.coerceAtLeast(1)
        val remaining = (safeLimit - count).coerceAtLeast(0)
        val over = (count - safeLimit).coerceAtLeast(0)

        // Capture exact current pill geometry so expansion feels seamless & native
        val estW = dp(92f * scale)
        val estH = dp(44f * scale)
        val startBounds = pillBounds(estW, estH, geometry = geom)
        val (morphRx, morphRy) = PillPositionMath.resolveRatios(
            xRatio = savedXRatio ?: sessionPillXRatio ?: latestSavedXRatio,
            yRatio = savedYRatio ?: sessionPillYRatio ?: latestSavedYRatio,
            legacyX = savedX,
            legacyY = savedY,
            bounds = startBounds,
            defaultYRatio = defaultYRatioFor(startBounds)
        )
        val (fallbackStartX, fallbackStartY) = PillPositionMath.ratiosToPixels(morphRx, morphRy, startBounds)
        val startX = pillParams?.x ?: fallbackStartX
        val startY = pillParams?.y ?: fallbackStartY
        val startW = pillView?.width?.takeIf { it > 0 } ?: estW
        val startH = pillView?.height?.takeIf { it > 0 } ?: estH

        val targetW = (sw * 0.86f).toInt().coerceAtLeast(dp(280f)).coerceAtMost(dp(380f))
        val desiredH = if (mode == PillCardMode.INFO_AND_LOCK) dp(390f) else dp(318f)
        val targetH = desiredH.coerceAtMost((sh * 0.58f).toInt().coerceAtLeast(dp(280f)))
        val targetX = (sw - targetW) / 2
        val targetY = (sh - targetH) / 2

        removePillInternal()
        isLimitReminderActive = true

        val (pillBgColor, _) = pillColorsFor(count, safeLimit)
        val pillStrokeColor = pillStrokeFor(count, safeLimit)
        val isAlertTone = mode == PillCardMode.LIMIT_REACHED || over > 0 || remaining == 0
        val isWarningTone = !isAlertTone && (count.toFloat() / safeLimit.toFloat() >= 0.75f)
        val startBgColor = if (mode == PillCardMode.LIMIT_REACHED) Color.parseColor("#F2D71921") else pillBgColor
        val endBgColor = Color.parseColor("#FA141414")
        val startStrokeColor = if (mode == PillCardMode.LIMIT_REACHED) Color.parseColor("#D71921") else pillStrokeColor
        val endStrokeColor = when {
            isAlertTone -> Color.parseColor("#D71921")
            isWarningTone -> Color.parseColor("#FFC700")
            else -> Color.parseColor("#29FFFFFF")
        }
        val argb = ArgbEvaluator()
        val strokePx = dp(1.2f).coerceAtLeast(1)

        val startScaleX = (startW.toFloat() / targetW.toFloat().coerceAtLeast(1f)).coerceAtLeast(0.01f)
        val startScaleY = (startH.toFloat() / targetH.toFloat().coerceAtLeast(1f)).coerceAtLeast(0.01f)
        val startTransX = (startX + startW / 2f) - (targetX + targetW / 2f)
        val startTransY = (startY + startH / 2f) - (targetY + targetH / 2f)
        val startRadius = startH / 2f
        val endRadius = dp(28f).toFloat()
        val maxOutlineRadius = minOf(targetW, targetH) / 2f
        var currentOutlineRadius = (startRadius / startScaleY).coerceIn(0f, maxOutlineRadius)
        var currentCardColor = startBgColor
        var currentStrokeColor = startStrokeColor

        val cardBg = GradientDrawable().apply {
            setColor(startBgColor)
            cornerRadius = currentOutlineRadius
            setStroke(strokePx, startStrokeColor)
        }

        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
            isClickable = true
            isFocusable = mode == PillCardMode.INFO_AND_LOCK
            isFocusableInTouchMode = mode == PillCardMode.INFO_AND_LOCK
        }

        val dimBackdrop = View(context).apply {
            setBackgroundColor(Color.parseColor("#D9000000"))
            alpha = 0f
            isClickable = false
        }
        root.addView(
            dimBackdrop,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val morphCard = FrameLayout(context).apply {
            background = cardBg
            elevation = 0f
            clipChildren = true
            clipToPadding = true
            isClickable = true
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    if (view.width > 0 && view.height > 0) {
                        val r = currentOutlineRadius.coerceIn(0f, minOf(view.width, view.height) / 2f)
                        outline.setRoundRect(0, 0, view.width, view.height, r)
                    }
                }
            }
            clipToOutline = true
            pivotX = targetW / 2f
            pivotY = targetH / 2f
            scaleX = startScaleX
            scaleY = startScaleY
            translationX = startTransX
            translationY = startTransY
            alpha = 1f
        }

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24f), dp(22f), dp(24f), dp(20f))
            alpha = 0f
            scaleX = 0.88f
            scaleY = 0.88f
        }

        // Non-interactive pixel-art NekoNap cat matching the main app
        val nekoDotView = NekoCatOverlayView(
            context = context,
            sleeping = false,
            sunglasses = isAlertTone,
            showBackgroundGrid = true,
            animated = true,
            alertMode = isAlertTone
        ).apply {
            layoutParams = LinearLayout.LayoutParams(dp(118f), dp(96f)).apply {
                bottomMargin = dp(10f)
            }
        }

        val badgeText = "[ $count / $safeLimit REELS ]"
        val badge = TextView(context).apply {
            text = badgeText
            setTextColor(
                when {
                    isAlertTone -> Color.parseColor("#FFFFFF")
                    isWarningTone -> Color.parseColor("#FFC700")
                    else -> Color.parseColor("#B1B3B3")
                }
            )
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = monoBoldFont
            letterSpacing = 0.12f
            fontFeatureSettings = "tnum"
            setPadding(dp(12f), dp(5f), dp(12f), dp(5f))
            background = GradientDrawable().apply {
                setColor(
                    when {
                        isAlertTone -> Color.parseColor("#26D71921")
                        isWarningTone -> Color.parseColor("#1AFFC700")
                        else -> Color.parseColor("#1C1C1C")
                    }
                )
                cornerRadius = dp(999f).toFloat()
                setStroke(
                    dp(1f).coerceAtLeast(1),
                    when {
                        isAlertTone -> Color.parseColor("#B3D71921")
                        isWarningTone -> Color.parseColor("#80FFC700")
                        else -> Color.parseColor("#29FFFFFF")
                    }
                )
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12f) }
        }

        val heroStatText = when {
            mode == PillCardMode.LIMIT_REACHED -> "$count / $safeLimit"
            over > 0 -> "+$over"
            remaining == 0 -> "0"
            else -> "$remaining"
        }
        val heroStat = TextView(context).apply {
            text = heroStatText
            setTextColor(
                when {
                    isAlertTone -> Color.parseColor("#D71921")
                    isWarningTone -> Color.parseColor("#FFC700")
                    else -> Color.parseColor("#FFFFFF")
                }
            )
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 36f)
            applyDoto(weight = 500)
            includeFontPadding = false
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(4f) }
        }

        val headlineText = when {
            mode == PillCardMode.LIMIT_REACHED -> "Daily limit reached"
            over > 0 -> "Over your limit today"
            remaining == 0 -> "Daily limit reached"
            remaining == 1 -> "Reel left today"
            else -> "Reels left today"
        }
        val headline = TextView(context).apply {
            text = headlineText
            setTextColor(Color.parseColor("#FFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            applySansBold()
            gravity = Gravity.CENTER
            setLineSpacing(dp(2f).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6f) }
        }

        val subText = when {
            mode == PillCardMode.LIMIT_REACHED ->
                "Heads-up — you crossed your daily goal. No lock, no block."
            over > 0 ->
                "Want to lock Reels right now without leaving?"
            else ->
                "Need a break? Lock Reels right now from here."
        }
        val subMsg = TextView(context).apply {
            text = subText
            setTextColor(Color.parseColor("#B1B3B3"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            applySansMedium()
            gravity = Gravity.CENTER
            setLineSpacing(dp(3f).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = if (mode == PillCardMode.INFO_AND_LOCK) dp(18f) else 0 }
        }

        content.addView(nekoDotView)
        content.addView(badge)
        content.addView(heroStat)
        content.addView(headline)
        content.addView(subMsg)

        var retracting = false
        var startRetract: (() -> Unit)? = null

        if (mode == PillCardMode.INFO_AND_LOCK) {
            val lockBtn = Button(context).apply {
                text = "Lock reels for 1 hour"
                isAllCaps = false
                setTextColor(Color.parseColor("#000000"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                applySansBold()
                stateListAnimator = null
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#FFC700"))
                    cornerRadius = dp(999f).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(48f)
                )
                setOnClickListener {
                    performTickHaptic()
                    hideLimitReminderInternal()
                    onLockReelsOneHour()
                }
            }
            content.addView(lockBtn)

            val keepBtn = TextView(context).apply {
                text = "KEEP WATCHING"
                setTextColor(Color.parseColor("#80FFFFFF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = monoBoldFont
                letterSpacing = 0.14f
                gravity = Gravity.CENTER
                setPadding(dp(16f), dp(14f), dp(16f), dp(2f))
                setOnClickListener { startRetract?.invoke() }
            }
            content.addView(keepBtn)
        }

        morphCard.addView(
            content,
            FrameLayout.LayoutParams(targetW, targetH, Gravity.CENTER)
        )

        // Laid out ONCE at targetW x targetH; animated purely via GPU transforms.
        val cardLp = FrameLayout.LayoutParams(targetW, targetH, Gravity.TOP or Gravity.START).apply {
            leftMargin = targetX
            topMargin = targetY
        }
        root.addView(morphCard, cardLp)

        // Kept as a sibling in root so the count stays crisp at native 1:1 font scale while morphCard scales.
        val (_, pillTextColor) = pillColorsFor(count, safeLimit)
        val pillProxy = TextView(context).apply {
            text = count.toString()
            setTextColor(if (mode == PillCardMode.LIMIT_REACHED) Color.WHITE else pillTextColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f * scale)
            applyDoto(weight = 500)
            includeFontPadding = false
            gravity = Gravity.CENTER
            alpha = 1f
        }
        root.addView(
            pillProxy,
            FrameLayout.LayoutParams(startW, startH, Gravity.TOP or Gravity.START).apply {
                leftMargin = startX
                topMargin = startY
            }
        )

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
            applySafeOverlayOpacity(this)
        }

        val added = runCatching {
            windowManager.addView(root, overlayParams)
            true
        }.getOrElse {
            if (Settings.canDrawOverlays(context)) {
                overlayParams.type = shieldOverlayType()
                applySafeOverlayOpacity(overlayParams)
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
                showOrUpdatePill(
                    latestCount,
                    latestDailyLimit,
                    latestSize,
                    latestSavedX,
                    latestSavedY,
                    latestSavedXRatio,
                    latestSavedYRatio
                )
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

                val curTransX = morphCard.translationX
                val curTransY = morphCard.translationY
                val curScaleX = morphCard.scaleX
                val curScaleY = morphCard.scaleY
                val curProxyTransX = pillProxy.translationX
                val curProxyTransY = pillProxy.translationY
                val curProxyAlpha = pillProxy.alpha
                val curContentAlpha = content.alpha
                val curContentScaleX = content.scaleX
                val curContentScaleY = content.scaleY
                val curDimAlpha = dimBackdrop.alpha
                val curBgColor = currentCardColor
                val curStrokeColor = currentStrokeColor
                val curVisualRadius = (currentOutlineRadius * curScaleY).coerceAtLeast(0f)
                var retractCancelled = false

                limitReminderAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 260L
                    interpolator = moveEasing
                    addUpdateListener { anim ->
                        val f = (anim.animatedValue as Float).coerceIn(0f, 1f)
                        val sx = (curScaleX + (startScaleX - curScaleX) * f).coerceAtLeast(0.01f)
                        val sy = (curScaleY + (startScaleY - curScaleY) * f).coerceAtLeast(0.01f)
                        morphCard.scaleX = sx
                        morphCard.scaleY = sy
                        morphCard.translationX = curTransX + (startTransX - curTransX) * f
                        morphCard.translationY = curTransY + (startTransY - curTransY) * f

                        val visualR = curVisualRadius + (startRadius - curVisualRadius) * f
                        currentOutlineRadius = (visualR / sy).coerceIn(0f, maxOutlineRadius)
                        cardBg.cornerRadius = currentOutlineRadius
                        currentCardColor = argb.evaluate(f, curBgColor, startBgColor) as Int
                        currentStrokeColor = argb.evaluate(f, curStrokeColor, startStrokeColor) as Int
                        cardBg.setColor(currentCardColor)
                        cardBg.setStroke(strokePx, currentStrokeColor)
                        morphCard.invalidateOutline()

                        dimBackdrop.alpha = curDimAlpha * (1f - f)
                        content.alpha = (curContentAlpha * (1f - f * 2.4f)).coerceIn(0f, 1f)
                        content.scaleX = curContentScaleX + (0.88f - curContentScaleX) * f
                        content.scaleY = curContentScaleY + (0.88f - curContentScaleY) * f
                        pillProxy.translationX = curProxyTransX * (1f - f)
                        pillProxy.translationY = curProxyTransY * (1f - f)
                        pillProxy.alpha = (curProxyAlpha + (1f - curProxyAlpha) * ((f - 0.55f) / 0.45f).coerceIn(0f, 1f))
                            .coerceIn(0f, 1f)
                    }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationCancel(animation: android.animation.Animator) {
                            retractCancelled = true
                        }

                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            if (retractCancelled || limitReminderView !== root) return
                            hideLimitReminderInternal()
                            if (showPillAfter) {
                                showOrUpdatePill(
                                    latestCount,
                                    latestDailyLimit,
                                    latestSize,
                                    latestSavedX,
                                    latestSavedY,
                                    latestSavedXRatio,
                                    latestSavedYRatio
                                )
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

        // Mechanical zero-overshoot GPU transform morph from exact pill position -> center card
        performTickHaptic()
        limitReminderAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 280L
            interpolator = enterEasing
            addUpdateListener { anim ->
                val cf = (anim.animatedValue as Float).coerceIn(0f, 1f)
                val sx = (startScaleX + (1f - startScaleX) * cf).coerceAtLeast(0.01f)
                val sy = (startScaleY + (1f - startScaleY) * cf).coerceAtLeast(0.01f)
                morphCard.scaleX = sx
                morphCard.scaleY = sy
                morphCard.translationX = startTransX * (1f - cf)
                morphCard.translationY = startTransY * (1f - cf)

                val visualR = startRadius + (endRadius - startRadius) * cf
                currentOutlineRadius = (visualR / sy).coerceIn(0f, maxOutlineRadius)
                cardBg.cornerRadius = currentOutlineRadius
                currentCardColor = argb.evaluate(cf, startBgColor, endBgColor) as Int
                currentStrokeColor = argb.evaluate(cf, startStrokeColor, endStrokeColor) as Int
                cardBg.setColor(currentCardColor)
                cardBg.setStroke(strokePx, currentStrokeColor)
                morphCard.invalidateOutline()

                dimBackdrop.alpha = cf
                pillProxy.translationX = -startTransX * cf
                pillProxy.translationY = -startTransY * cf
                pillProxy.alpha = (1f - cf * 2.8f).coerceIn(0f, 1f)
                val contentProg = ((cf - 0.35f) / 0.65f).coerceIn(0f, 1f)
                content.alpha = contentProg
                content.scaleX = 0.88f + 0.12f * contentProg
                content.scaleY = 0.88f + 0.12f * contentProg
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
            sessionPillXRatio = null
            sessionPillYRatio = null
            removePillInternal()
        }
    }

    private fun removePillInternal() {
        unregisterDisplayConfigCallbacks()
        cancelPendingDragFrame()
        velocityTracker?.recycle()
        velocityTracker = null
        pillSnapAnimator?.cancel()
        pillSnapAnimator = null
        removeDismissTargetWindow()
        isDraggingPill = false
        hoveringDismiss = false
        pillNumberView?.cancelAnimation()
        pillView?.let { v -> runCatching { windowManager.removeView(v) } }
        pillView = null
        pillParams = null
        pillNumberView = null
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

            // Pure AMOLED black — zero gradient, zero shadow, blocked app cannot peek through
            val root = FrameLayout(context).apply {
                setBackgroundColor(Color.parseColor("#FF000000"))
                isClickable = true
                isFocusable = true
                isFocusableInTouchMode = true
                setOnKeyListener { _, keyCode, event ->
                    if (keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_UP) {
                        val leavingFullApp = decision.isFullApp
                        hideBlockShieldInternal()
                        onLeaveRequested(leavingFullApp)
                        true
                    } else {
                        false
                    }
                }
            }

            val shell = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(24f), dp(52f), dp(24f), dp(40f))
            }

            shell.addView(
                View(context),
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            )

            // Non-interactive pixel-art NekoNap cat wearing cool shades on the blocking shield
            val nekoDotView = NekoCatOverlayView(
                context = context,
                sleeping = false,
                sunglasses = true,
                showBackgroundGrid = true,
                animated = true,
                alertMode = false
            ).apply {
                layoutParams = LinearLayout.LayoutParams(dp(236f), dp(192f)).apply {
                    bottomMargin = dp(20f)
                }
            }

            // Minimalist Nothing OS status kicker pill with live signal-red dot
            val badgeRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14f), dp(7f), dp(14f), dp(7f))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#141414"))
                    cornerRadius = dp(999f).toFloat()
                    setStroke(dp(1f).coerceAtLeast(1), Color.parseColor("#29FFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(18f) }
            }
            val ledDot = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#D71921"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(7f), dp(7f)).apply {
                    marginEnd = dp(8f)
                }
            }
            val badgeText = TextView(context).apply {
                text = decision.reasonTitle.uppercase()
                setTextColor(Color.parseColor("#FFFFFF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = monoBoldFont
                letterSpacing = 0.14f
                includeFontPadding = false
            }
            badgeRow.addView(ledDot)
            badgeRow.addView(badgeText)

            val headline = TextView(context).apply {
                text = if (decision.isFullApp) "This app is blocked" else "Reels are blocked"
                setTextColor(Color.parseColor("#FFFFFF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
                applySansBold()
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6f) }
            }

            val accessSub = TextView(context).apply {
                text = if (decision.isFullApp) {
                    "You cannot open it right now."
                } else {
                    "The rest of the app is still available."
                }
                setTextColor(Color.parseColor("#8C8C8C"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                applySansMedium()
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(26f) }
            }

            val timerBox = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(22f), dp(18f), dp(22f), dp(18f))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#141414"))
                    cornerRadius = dp(22f).toFloat()
                    setStroke(dp(1f).coerceAtLeast(1), Color.parseColor("#29FFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(18f) }
            }

            val timerLabel = TextView(context).apply {
                text = if (decision.isStrictActive) "NAP MODE TIMER" else "UNLOCKS IN"
                setTextColor(Color.parseColor("#80FFFFFF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = monoBoldFont
                letterSpacing = 0.16f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6f) }
            }

            val timerTv = TextView(context).apply {
                text = formatRemaining(decision.unlockAtEpochMillis)
                setTextColor(if (decision.isStrictActive) Color.parseColor("#FFC700") else Color.parseColor("#FFFFFF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
                applyDoto(weight = 500)
                gravity = Gravity.CENTER
            }
            countdownText = timerTv
            timerBox.addView(timerLabel)
            timerBox.addView(timerTv)

            val motivTv = TextView(context).apply {
                text = formatMotivation(decision)
                setTextColor(Color.parseColor("#B1B3B3"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                applySansMedium()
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

            shell.addView(nekoDotView)
            shell.addView(badgeRow)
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
                    setTextColor(Color.parseColor("#80FFFFFF"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    typeface = monoRegularFont
                    setBackgroundColor(Color.TRANSPARENT)
                    stateListAnimator = null
                    isEnabled = false
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(10f) }
                    setOnClickListener {
                        if (cooldownLeft <= 0) {
                            performTickHaptic()
                            hideBlockShieldInternal()
                            onSnoozeGranted()
                        }
                    }
                }
                snoozeBtn = snooze
                shell.addView(snooze)
            } else if (decision.isStrictActive) {
                val strictNote = TextView(context).apply {
                    text = "NAP MODE LOCKED — NO ENDING EARLY"
                    setTextColor(Color.parseColor("#737373"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    typeface = monoBoldFont
                    letterSpacing = 0.12f
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(14f) }
                }
                shell.addView(strictNote)
            }

            // Flat inverted Nothing OS pill CTA — no fake 3D bottom lip
            val closeBtn = Button(context).apply {
                text = if (decision.isFullApp) "Close app" else "Quit Reels"
                isAllCaps = false
                setTextColor(Color.parseColor("#000000"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                applySansBold()
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#FFFFFF"))
                    cornerRadius = dp(999f).toFloat()
                }
                stateListAnimator = null
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(54f)
                )
                setOnClickListener {
                    performTickHaptic()
                    val leavingFullApp = decision.isFullApp
                    // Remove overlay synchronously BEFORE performing global Back/Home so focus returns immediately
                    hideBlockShieldInternal()
                    onLeaveRequested(leavingFullApp)
                }
            }
            shell.addView(closeBtn)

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
                PixelFormat.OPAQUE
            ).apply {
                title = "BrainGuardBlockShield"
                windowAnimations = 0
            }

            runCatching {
                windowManager.addView(root, params)
                blockView = root
                requestTransientAudioPause()
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                isScreenInteractive = pm?.isInteractive ?: true
                registerScreenStateReceiver()
                if (isScreenInteractive) {
                    startCountdownTick()
                    if (snoozeBtn != null && decision.allowCooldownSnooze && !decision.isStrictActive) {
                        startCooldownTick()
                    }
                }
            }
        }
    }

    fun isShieldShowingFor(packageName: String): Boolean =
        blockView != null && activeDecision?.targetPackage == packageName

    fun hideBlockShield() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            hideBlockShieldInternal()
        } else {
            handler.post { hideBlockShieldInternal() }
        }
    }

    private fun hideBlockShieldInternal() {
        pauseBlockShieldTimers()
        unregisterScreenStateReceiver()
        abandonTransientAudioPause()
        blockView?.let { v -> runCatching { windowManager.removeView(v) } }
        blockView = null
        countdownText = null
        motivationText = null
        snoozeBtn = null
        activeDecision = null
    }

    private fun registerScreenStateReceiver() {
        if (screenStateReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                screenStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            screenStateReceiverRegistered = true
        }
    }

    private fun unregisterScreenStateReceiver() {
        if (!screenStateReceiverRegistered) return
        runCatching { context.unregisterReceiver(screenStateReceiver) }
        screenStateReceiverRegistered = false
    }

    private fun pauseBlockShieldTimers() {
        countdownRunnable?.let { handler.removeCallbacks(it) }
        cooldownRunnable?.let { handler.removeCallbacks(it) }
        countdownRunnable = null
        cooldownRunnable = null
    }

    private fun resumeBlockShieldTimers() {
        val dec = activeDecision ?: return
        if (blockView == null) return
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
        if (countdownRunnable == null) {
            startCountdownTick()
        }
        val btn = snoozeBtn
        if (btn != null && dec.allowCooldownSnooze && !dec.isStrictActive) {
            if (cooldownLeft <= 0) {
                btn.isEnabled = true
                btn.text = "Snooze 5 minutes"
                btn.setTextColor(Color.parseColor("#FFFFFF"))
            } else {
                btn.text = "Take a 5m break (wait ${cooldownLeft}s)"
                if (cooldownRunnable == null) {
                    startCooldownTick()
                }
            }
        }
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
                                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .setOnAudioFocusChangeListener(legacyAudioFocusListener)
                        .build()
                    val result = am.requestAudioFocus(req)
                    if (result != android.media.AudioManager.AUDIOFOCUS_REQUEST_FAILED) {
                        activeAudioFocusRequest = req
                    }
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
        countdownRunnable?.let { handler.removeCallbacks(it) }
        val r = object : Runnable {
            override fun run() {
                if (!isScreenInteractive || blockView == null) {
                    countdownRunnable = null
                    return
                }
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
        cooldownRunnable?.let { handler.removeCallbacks(it) }
        val r = object : Runnable {
            override fun run() {
                if (!isScreenInteractive || blockView == null) {
                    cooldownRunnable = null
                    return
                }
                cooldownLeft -= 1
                val btn = snoozeBtn ?: return
                if (cooldownLeft <= 0) {
                    cooldownRunnable = null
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
        if (Looper.myLooper() == Looper.getMainLooper()) {
            cancelPendingDragFrame()
        }
        hideChoiceDialog()
        hideLimitReminder()
        hidePill()
        hideBlockShield()
    }
}

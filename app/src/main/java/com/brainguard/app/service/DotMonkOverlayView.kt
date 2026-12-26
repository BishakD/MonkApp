package com.brainguard.app.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.TypedValue
import android.view.View
import android.view.animation.LinearInterpolator
import com.brainguard.app.ui.components.DotMonkData
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Canvas, NON-INTERACTIVE Nothing OS dot-matrix Monk view for system overlays
 * (floating reel pill, daily-limit expansion card, and full-screen block shield).
 *
 * Uses the exact same dot grids from [DotMonkData] as the in-app Compose [InteractiveDotMonk].
 */
class DotMonkOverlayView(
    context: Context,
    private val meditating: Boolean,
    private val portraitOnly: Boolean = false,
    private val showBackgroundGrid: Boolean = !portraitOnly,
    private val showAura: Boolean = meditating && !portraitOnly,
    private val animated: Boolean = !portraitOnly,
    private val alertMode: Boolean = false,
    private val monochromeWhite: Boolean = false,
    private val monochromeBlack: Boolean = false
) : View(context) {

    private data class Dot(val gx: Int, val gy: Int, val kind: Char)
    private data class AuraSpark(
        val startX: Float,
        val startY: Float,
        val dirX: Float,
        val dirY: Float,
        val speed: Float,
        val phaseOffset: Float,
        val baseSize: Float
    )

    private val cols: Int
    private val rows: Int
    private val dots: List<Dot>
    private val auraSparks: List<AuraSpark>

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(18, 255, 255, 255)
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val whiteColor = Color.parseColor("#FFFFFF")
    private val blackColor = Color.parseColor("#000000")
    private val redColor = Color.parseColor("#D71921")
    private val yellowColor = Color.parseColor("#FFC700")

    private var animator: ValueAnimator? = null
    private var auraCycle: Float = 0f
    private var lastGlowRadius: Float = -1f
    private var lastGlowCy: Float = -1f
    private var lastGlowAlpha: Int = -1

    init {
        isClickable = false
        isFocusable = false
        val rawLines = if (meditating) DotMonkData.MEDITATING else DotMonkData.PRAYING
        val gridLines = if (portraitOnly) {
            val slice = rawLines.subList(2, min(24, rawLines.size))
            val minX = slice.minOf { row -> row.indexOfFirst { it != '.' }.takeIf { it >= 0 } ?: row.length }
            val maxX = slice.maxOf { row -> row.indexOfLast { it != '.' }.takeIf { it >= 0 } ?: 0 }
            slice.map { it.substring(minX, (maxX + 1).coerceAtMost(it.length)) }
        } else {
            rawLines
        }

        rows = gridLines.size
        cols = gridLines.firstOrNull()?.length ?: DotMonkData.COLS

        val parsed = ArrayList<Dot>(if (portraitOnly) 220 else 540)
        for (y in gridLines.indices) {
            val row = gridLines[y]
            for (x in row.indices) {
                val ch = row[x]
                if (ch == 'w' || ch == 'r' || ch == 'y') {
                    parsed.add(Dot(x, y, ch))
                }
            }
        }
        dots = parsed

        auraSparks = if (!showAura) {
            emptyList()
        } else {
            val rng = Random(42)
            val cx = cols / 2f
            val cy = rows / 2f
            val edgePoints = mutableListOf<Pair<Int, Int>>()
            for (y in 1 until rows - 1) {
                for (x in 1 until cols - 1) {
                    if (gridLines[y][x] != '.') {
                        val isEdge = gridLines[y - 1][x] == '.' ||
                            gridLines[y + 1][x] == '.' ||
                            gridLines[y][x - 1] == '.' ||
                            gridLines[y][x + 1] == '.'
                        if (isEdge) edgePoints.add(x to y)
                    }
                }
            }
            if (edgePoints.isEmpty()) {
                emptyList()
            } else {
                List(34) { idx ->
                    val (ex, ey) = edgePoints[(idx * edgePoints.size) / 34]
                    val dx = ex - cx
                    val dy = ey - cy
                    val len = hypot(dx, dy).coerceAtLeast(1f)
                    val jitter = (rng.nextFloat() - 0.5f) * 0.25f
                    AuraSpark(
                        startX = ex.toFloat(),
                        startY = ey.toFloat(),
                        dirX = (dx / len) + jitter,
                        dirY = (dy / len) - 0.14f,
                        speed = 4.0f + rng.nextFloat() * 3.4f,
                        phaseOffset = rng.nextFloat(),
                        baseSize = 0.52f + rng.nextFloat() * 0.40f
                    )
                }
            }
        }
    }

    private fun dpToPx(dp: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics)

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (animated && animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = if (meditating) 2600L else 3200L
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.RESTART
                interpolator = LinearInterpolator()
                addUpdateListener { anim ->
                    auraCycle = anim.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val padFactor = if (showAura) 1.0f else 1.0f
        val cell = min(w / cols, h / rows) * padFactor
        val floatDp = if (!animated) 0f else if (meditating) {
            (sin(auraCycle * 2f * PI) * 4.2).toFloat()
        } else {
            (sin(auraCycle * 2f * PI) * 1.8).toFloat()
        }
        val offsetX = (w - cell * cols) / 2f
        val offsetY = (h - cell * rows) / 2f + dpToPx(floatDp)
        val dotRadius = cell * if (portraitOnly) 0.39f else 0.36f

        if (showBackgroundGrid) {
            val gridStep = cell * 2.0f
            val gridR = (cell * 0.11f).coerceAtLeast(1f)
            var gx = (w % gridStep) / 2f
            while (gx < w) {
                var gy = (h % gridStep) / 2f
                while (gy < h) {
                    canvas.drawCircle(gx, gy, gridR, gridPaint)
                    gy += gridStep
                }
                gx += gridStep
            }
        }

        if (showAura) {
            val cx = w / 2f
            val cy = h / 2f + dpToPx(floatDp * 0.5f)
            val glowRadius = min(w, h) * 0.48f
            val glowAlpha = ((0.14f + 0.04f * sin(auraCycle * 2f * PI).toFloat()) * 255f)
                .toInt().coerceIn(0, 255)
            if (glowRadius != lastGlowRadius || kotlin.math.abs(cy - lastGlowCy) > 0.5f || glowAlpha != lastGlowAlpha) {
                lastGlowRadius = glowRadius
                lastGlowCy = cy
                lastGlowAlpha = glowAlpha
                glowPaint.shader = RadialGradient(
                    cx, cy, glowRadius,
                    intArrayOf(
                        Color.argb(glowAlpha, 255, 199, 0),
                        Color.argb((glowAlpha * 0.35f).toInt(), 255, 199, 0),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, glowRadius, glowPaint)

            for (i in auraSparks.indices) {
                val s = auraSparks[i]
                val t = (auraCycle + s.phaseOffset) % 1f
                val travel = t * s.speed
                val sx = offsetX + (s.startX + s.dirX * travel + 0.5f) * cell
                val sy = offsetY + (s.startY + s.dirY * travel + 0.5f) * cell
                val fadeIn = (t / 0.14f).coerceIn(0f, 1f)
                val fadeOut = (1f - t).let { it * it }
                val alpha = (fadeIn * fadeOut * 0.88f * 255f).toInt().coerceIn(0, 255)
                val r = dotRadius * s.baseSize * (1f - t * 0.45f)
                if (alpha > 6 && r > 0.8f) {
                    dotPaint.color = Color.argb(alpha, 255, 199, 0)
                    canvas.drawCircle(sx, sy, r, dotPaint)
                }
            }
        }

        // Stepped mechanical yellow pulse on third-eye dot when meditating
        val pulseStepAlpha = if (meditating && animated) {
            val step = ((auraCycle * 4f).toInt() % 2)
            if (step == 0) 255 else 185
        } else {
            255
        }

        for (i in dots.indices) {
            val d = dots[i]
            val cx = offsetX + (d.gx + 0.5f) * cell
            val cy = offsetY + (d.gy + 0.5f) * cell
            dotPaint.color = when {
                monochromeWhite -> whiteColor
                monochromeBlack -> blackColor
                d.kind == 'r' -> redColor
                d.kind == 'y' -> if (alertMode) redColor else Color.argb(pulseStepAlpha, 255, 199, 0)
                alertMode && d.gy > rows / 2 -> redColor
                else -> whiteColor
            }
            canvas.drawCircle(cx, cy, dotRadius.coerceAtLeast(0.8f), dotPaint)
        }
    }
}

/**
 * Crisp vector "×" close glyph (never uses unicode symbols).
 */
class VectorCloseIconView(
    context: Context,
    private val strokeColor: Int = Color.WHITE,
    strokeWidthDp: Float = 2f
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            strokeWidthDp,
            resources.displayMetrics
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val half = min(width, height) * 0.22f
        canvas.drawLine(cx - half, cy - half, cx + half, cy + half, paint)
        canvas.drawLine(cx + half, cy - half, cx - half, cy + half, paint)
    }
}

package com.brainguard.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import com.brainguard.app.ui.components.NekoCatData
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure Canvas, NON-INTERACTIVE retro pixel-art cat view for system overlays
 * (daily-limit popup card and full-screen block shield).
 * Replaces the former Monk dot-matrix view across NekoNap.
 */
class NekoCatOverlayView(
    context: Context,
    private val sleeping: Boolean = false,
    private val sunglasses: Boolean = false,
    private val showBackgroundGrid: Boolean = true,
    private val animated: Boolean = true,
    private val alertMode: Boolean = false
) : View(context) {

    private class Sprite(val width: Int, val height: Int, val bitmap: Bitmap) {
        companion object {
            fun from(lines: List<String>): Sprite {
                val h = lines.size.coerceAtLeast(1)
                val w = (lines.maxOfOrNull { it.length } ?: 1).coerceAtLeast(1)
                val arr = IntArray(w * h)
                for (y in lines.indices) {
                    val row = lines[y]
                    for (x in row.indices) {
                        arr[y * w + x] = NekoCatData.argbFor(row[x])
                    }
                }
                val bmp = Bitmap.createBitmap(arr, w, h, Bitmap.Config.ARGB_8888)
                return Sprite(w, h, bmp)
            }
        }
    }

    companion object {
        private val idleFrames by lazy {
            listOf(
                Sprite.from(NekoCatData.IDLE_OPEN),
                Sprite.from(NekoCatData.IDLE_BREATHE),
                Sprite.from(NekoCatData.IDLE_BLINK),
                Sprite.from(NekoCatData.IDLE_EAR)
            )
        }
        private val shadesFrames by lazy {
            listOf(
                Sprite.from(NekoCatData.SHADES_0),
                Sprite.from(NekoCatData.SHADES_GLINT1),
                Sprite.from(NekoCatData.SHADES_GLINT2),
                Sprite.from(NekoCatData.SHADES_GLINT3),
                Sprite.from(NekoCatData.SHADES_0),
                Sprite.from(NekoCatData.SHADES_0)
            )
        }
        private val sleepFrames by lazy {
            listOf(
                Sprite.from(NekoCatData.SLEEP_0),
                Sprite.from(NekoCatData.SLEEP_1),
                Sprite.from(NekoCatData.SLEEP_2),
                Sprite.from(NekoCatData.SLEEP_1)
            )
        }
        private val zSprite by lazy { Sprite.from(NekoCatData.PIXEL_Z) }
    }

    private val powerManager = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val paint = Paint().apply { style = Paint.Style.FILL }
    private val bitmapPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
    }
    private val dstRect = RectF()
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(18, 255, 255, 255)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var tick = 0
    private var running = false
    private var screenReceiverRegistered = false

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> stopTicker()
                Intent.ACTION_SCREEN_ON -> startTickerIfEligible()
            }
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (!running) return
            if (powerManager?.isInteractive == false) {
                stopTicker()
                return
            }
            tick += 1
            invalidate()
            handler.postDelayed(this, 140L) // ~7 fps low-overhead overlay animation
        }
    }

    init {
        isClickable = false
        isFocusable = false
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (animated && !screenReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
            runCatching {
                ContextCompat.registerReceiver(
                    context,
                    screenStateReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                screenReceiverRegistered = true
            }
        }
        startTickerIfEligible()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == View.VISIBLE) {
            startTickerIfEligible()
        } else {
            stopTicker()
        }
    }

    override fun onDetachedFromWindow() {
        stopTicker()
        if (screenReceiverRegistered) {
            runCatching { context.unregisterReceiver(screenStateReceiver) }
            screenReceiverRegistered = false
        }
        super.onDetachedFromWindow()
    }

    private fun startTickerIfEligible() {
        if (animated &&
            isAttachedToWindow &&
            windowVisibility == View.VISIBLE &&
            powerManager?.isInteractive != false &&
            !running
        ) {
            running = true
            handler.post(ticker)
        }
    }

    private fun stopTicker() {
        running = false
        handler.removeCallbacks(ticker)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val sprite = when {
            sleeping -> sleepFrames[(tick / 2) % sleepFrames.size]
            sunglasses -> shadesFrames[tick % shadesFrames.size]
            else -> idleFrames[(tick / 3) % idleFrames.size]
        }

        val cell = min(w / sprite.width, h / (sprite.height + 4)).coerceAtLeast(1f)
        val sw = sprite.width * cell
        val sh = sprite.height * cell
        val left = (w - sw) / 2f
        val top = (h - sh) / 2f + cell * 1.2f

        if (showBackgroundGrid) {
            val step = cell * 3.0f
            val r = (cell * 0.22f).coerceAtLeast(1.2f)
            var gx = (w % step) / 2f
            while (gx < w) {
                var gy = (h % step) / 2f
                while (gy < h) {
                    canvas.drawCircle(gx, gy, r, gridPaint)
                    gy += step
                }
                gx += step
            }
        }

        drawSprite(canvas, sprite, left, top, cell, 1f)

        if (sleeping && animated) {
            val baseX = left + sw * 0.20f
            val baseY = top + sh * 0.24f
            for (i in 0 until 2) {
                val p = ((tick * 0.08f) + i * 0.5f) % 1f
                val alpha = (sin(p * PI).toFloat()).coerceIn(0f, 1f) * 0.9f
                val zCell = cell * (0.55f + p * 0.25f)
                drawSprite(
                    canvas,
                    zSprite,
                    baseX - p * cell * 2.5f,
                    baseY - p * cell * 6f,
                    zCell,
                    alpha
                )
            }
        }

        if (alertMode) {
            val redAlpha = if (!animated || (tick / 2) % 2 == 0) 255 else 110
            paint.color = Color.argb(redAlpha, 215, 25, 33)
            canvas.drawCircle(left + sw * 0.85f, top + cell * 2f, cell * 1.0f, paint)
        }
    }

    private fun drawSprite(
        canvas: Canvas,
        sprite: Sprite,
        left: Float,
        top: Float,
        cell: Float,
        alphaMul: Float
    ) {
        dstRect.set(left, top, left + sprite.width * cell, top + sprite.height * cell)
        bitmapPaint.alpha = (alphaMul * 255f).toInt().coerceIn(0, 255)
        canvas.drawBitmap(sprite.bitmap, null, dstRect, bitmapPaint)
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

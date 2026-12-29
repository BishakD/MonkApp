package com.brainguard.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.core.content.res.ResourcesCompat
import com.brainguard.app.BrainGuardApp
import com.brainguard.app.MainActivity
import com.brainguard.app.R
import com.brainguard.app.data.StreakCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Pure Nothing OS AMOLED Dot-Matrix Home Screen widget (zero monk).
 * Renders the Doto dot-matrix count/limit figure directly into a crisp Bitmap so EVERY
 * Android launcher displays authentic dot-matrix typography identically.
 */
object BrainGuardWidget {

    private const val BITMAP_SIZE_PX = 320
    private const val LOGICAL_CANVAS_PX = 560f
    private const val REFRESH_DEBOUNCE_MS = 1_500L

    @Volatile
    private var lastRenderedTriple: Triple<Int, Int, Int>? = null
    @Volatile
    private var cachedDotMatrixTypeface: Typeface? = null
    @Volatile
    private var cachedMonoTypeface: Typeface? = null
    @Volatile
    private var lastRefreshElapsedMs: Long = 0L
    @Volatile
    private var pendingRefreshJob: Job? = null
    private val refreshLock = Any()
    private val coalesceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val renderMutex = Mutex()

    fun invalidateCache() {
        synchronized(refreshLock) {
            pendingRefreshJob?.cancel()
            pendingRefreshJob = null
            lastRefreshElapsedMs = 0L
        }
        lastRenderedTriple = null
    }

    private fun getDotMatrixTypeface(context: Context): Typeface {
        cachedDotMatrixTypeface?.let { return it }
        val loaded = runCatching {
            ResourcesCompat.getFont(context, R.font.bitcount_prop_single)
        }.getOrNull()
        if (loaded != null) {
            cachedDotMatrixTypeface = loaded
            return loaded
        }
        return Typeface.MONOSPACE
    }

    private fun getMonoTypeface(context: Context): Typeface {
        cachedMonoTypeface?.let { return it }
        val loaded = runCatching {
            ResourcesCompat.getFont(context, R.font.space_mono_bold)
        }.getOrNull()
        if (loaded != null) {
            cachedMonoTypeface = loaded
            return loaded
        }
        return Typeface.MONOSPACE
    }

    suspend fun refreshAll(context: Context, force: Boolean = false) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val component = ComponentName(appContext, BrainGuardWidgetReceiver::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isEmpty()) {
            lastRenderedTriple = null
            return@withContext
        }

        if (force) {
            synchronized(refreshLock) {
                pendingRefreshJob?.cancel()
                pendingRefreshJob = null
                lastRefreshElapsedMs = SystemClock.elapsedRealtime()
            }
            performRefresh(appContext, manager, component, force = true)
            return@withContext
        }

        val shouldRunNow = synchronized(refreshLock) {
            val now = SystemClock.elapsedRealtime()
            val last = lastRefreshElapsedMs
            val elapsed = now - last
            if (last == 0L || elapsed >= REFRESH_DEBOUNCE_MS) {
                pendingRefreshJob?.cancel()
                pendingRefreshJob = null
                lastRefreshElapsedMs = now
                true
            } else {
                if (pendingRefreshJob?.isActive != true) {
                    val waitMs = (REFRESH_DEBOUNCE_MS - elapsed).coerceAtLeast(50L)
                    pendingRefreshJob = coalesceScope.launch {
                        delay(waitMs)
                        synchronized(refreshLock) {
                            lastRefreshElapsedMs = SystemClock.elapsedRealtime()
                            pendingRefreshJob = null
                        }
                        runCatching {
                            performRefresh(appContext, manager, component, force = false)
                        }
                    }
                }
                false
            }
        }

        if (shouldRunNow) {
            performRefresh(appContext, manager, component, force = false)
        }
    }

    private suspend fun performRefresh(
        appContext: Context,
        manager: AppWidgetManager,
        component: ComponentName,
        force: Boolean
    ) {
        renderMutex.withLock {
            val latestIds = manager.getAppWidgetIds(component)
            if (latestIds.isEmpty()) {
                lastRenderedTriple = null
                return@withLock
            }

            val app = appContext as BrainGuardApp
            val today = LocalDate.now()
            val settings = app.prefs.getSettings()
            val allDays = app.dao.getAllDays()
            val todayCount = allDays.firstOrNull { it.epochDay == today.toEpochDay() }?.totalReels ?: 0

            val streakSnap = StreakCalculator.calculate(
                allDays = allDays,
                currentDailyLimit = settings.dailyLimit,
                setupEpochDay = settings.setupEpochDay,
                freezesLeft = StreakCalculator.MAX_MONTHLY_FREEZES,
                lastRefillWeekEpochDay = StreakCalculator.monthStartOf(today).toEpochDay(),
                storedBestStreak = settings.bestStreak,
                today = today
            )

            val stateTriple = Triple(todayCount, settings.dailyLimit, streakSnap.currentStreak)
            if (!force && lastRenderedTriple == stateTriple) {
                return@withLock
            }

            val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_LAUNCHER)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                appContext,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val bmp = renderDotMatrixBitmap(
                context = appContext,
                count = todayCount,
                limit = settings.dailyLimit,
                streak = streakSnap.currentStreak
            )
            try {
                val views = RemoteViews(appContext.packageName, R.layout.widget_brainguard).apply {
                    setImageViewBitmap(R.id.widget_dot_canvas, bmp)
                    setOnClickPendingIntent(android.R.id.background, pendingIntent)
                }
                // Recycle only after updateAppWidget parcels the RemoteViews bitmap payload.
                manager.updateAppWidget(latestIds, views)
                lastRenderedTriple = stateTriple
            } finally {
                if (!bmp.isRecycled) {
                    bmp.recycle()
                }
            }
        }
    }

    private fun renderDotMatrixBitmap(
        context: Context,
        count: Int,
        limit: Int,
        streak: Int
    ): Bitmap {
        val width = LOGICAL_CANVAS_PX
        val height = LOGICAL_CANVAS_PX
        val bmp = Bitmap.createBitmap(BITMAP_SIZE_PX, BITMAP_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val scale = BITMAP_SIZE_PX / LOGICAL_CANVAS_PX
        canvas.scale(scale, scale)

        val overOrHit = count >= limit.coerceAtLeast(1)
        val dotMatrixTypeface = getDotMatrixTypeface(context)
        val monoTypeface = getMonoTypeface(context)

        // Subtle Nothing dot-matrix substrate across pure black background
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(18, 255, 255, 255)
            style = Paint.Style.FILL
        }
        val step = 36f
        var y = 34f
        while (y < height - 20f) {
            var x = 34f
            while (x < width - 20f) {
                canvas.drawCircle(x, y, 2.4f, dotPaint)
                x += step
            }
            y += step
        }

        // Top-left live status dot + MONK label
        val statusDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (overOrHit) Color.parseColor("#D71921") else Color.argb(110, 255, 255, 255)
        }
        canvas.drawCircle(54f, 58f, 10f, statusDotPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = monoTypeface
            color = Color.parseColor("#B1B3B3")
            textSize = 26f
            letterSpacing = 0.14f
        }
        canvas.drawText("NEKONAP", 76f, 67f, labelPaint)

        // Top-right yellow streak dot + count in dot-matrix font
        val streakDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (streak > 0) Color.parseColor("#FFC700") else Color.argb(90, 255, 255, 255)
        }
        val streakText = "${streak}D"
        val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dotMatrixTypeface
            color = Color.WHITE
            textSize = 32f
            textAlign = Paint.Align.RIGHT
        }
        val streakW = streakPaint.measureText(streakText)
        canvas.drawText(streakText, width - 48f, 68f, streakPaint)
        canvas.drawCircle(width - 48f - streakW - 18f, 58f, 8.5f, streakDotPaint)

        // Center HUGE dot-matrix count + /limit directly beneath
        val countStr = count.toString()
        val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dotMatrixTypeface
            color = if (overOrHit) Color.parseColor("#D71921") else Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = when {
                countStr.length >= 4 -> 148f
                countStr.length == 3 -> 178f
                else -> 212f
            }
        }
        val centerX = width / 2f
        val countBaseline = height / 2f + 42f
        canvas.drawText(countStr, centerX, countBaseline, countPaint)

        // Crisp /limit dot-matrix caption right underneath
        val limitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dotMatrixTypeface
            color = Color.parseColor("#B1B3B3")
            textAlign = Paint.Align.CENTER
            textSize = 54f
        }
        canvas.drawText("/ $limit", centerX, countBaseline + 74f, limitPaint)

        // Subtle progress bar along the bottom edge (white / red when over)
        val barLeft = 72f
        val barRight = width - 72f
        val barY = height - 86f
        val barH = 8f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(45, 255, 255, 255)
        }
        canvas.drawRoundRect(barLeft, barY, barRight, barY + barH, 4f, 4f, trackPaint)

        val ratio = (count.toFloat() / limit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        if (ratio > 0f) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (overOrHit) Color.parseColor("#D71921") else Color.WHITE
            }
            val fillRight = barLeft + (barRight - barLeft) * ratio
            canvas.drawRoundRect(barLeft, barY, fillRight.coerceAtLeast(barLeft + 8f), barY + barH, 4f, 4f, fillPaint)
        }

        // Bottom REELS kicker
        val bottomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = monoTypeface
            color = Color.argb(145, 255, 255, 255)
            textAlign = Paint.Align.CENTER
            textSize = 23f
            letterSpacing = 0.22f
        }
        canvas.drawText(if (overOrHit) "LIMIT HIT" else "REELS TODAY", centerX, height - 38f, bottomPaint)

        return bmp
    }
}

class BrainGuardWidgetReceiver : AppWidgetProvider() {
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        BrainGuardWidget.invalidateCache()
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        BrainGuardWidget.invalidateCache()
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                BrainGuardWidget.refreshAll(context.applicationContext, force = true)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

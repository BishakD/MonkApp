package com.brainguard.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.brainguard.app.BrainGuardApp
import com.brainguard.app.MainActivity
import com.brainguard.app.R
import com.brainguard.app.data.BrainMood
import com.brainguard.app.data.StreakCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Native RemoteViews Home Screen widget.
 * Uses direct PendingIntent.getActivity(...) + @android:id/background (instead of Glance's
 * trampoline receiver) so Android 12-16 launchers smoothly expand the widget into MainActivity
 * on tap and smoothly retract it back to the exact widget slot on close!
 */
object BrainGuardWidget {

    suspend fun refreshAll(context: Context) {
        val app = context.applicationContext as BrainGuardApp
        val today = LocalDate.now()
        val settings = app.prefs.getSettings()
        val allDays = app.dao.getAllDays()
        val todayCount = allDays.firstOrNull { it.epochDay == today.toEpochDay() }?.totalReels ?: 0

        val streakSnap = StreakCalculator.calculate(
            allDays = allDays,
            currentDailyLimit = settings.dailyLimit,
            setupEpochDay = settings.setupEpochDay,
            freezesLeft = settings.freezesLeft,
            lastRefillWeekEpochDay = settings.lastFreezeRefillWeekEpochDay,
            storedBestStreak = settings.bestStreak,
            today = today
        )

        val mood = BrainMood.forCount(todayCount, settings.dailyLimit)
        val mascotRes = when (mood) {
            BrainMood.HEALTHY -> R.drawable.brain_healthy
            BrainMood.WORRIED -> R.drawable.brain_worried
            BrainMood.TIRED -> R.drawable.brain_tired
            BrainMood.DROOPY -> R.drawable.brain_droopy
            BrainMood.ROTTED -> R.drawable.brain_rotted
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val views = RemoteViews(context.packageName, R.layout.widget_brainguard).apply {
            setImageViewResource(R.id.widget_mascot, mascotRes)
            setTextViewText(R.id.widget_count, todayCount.toString())
            setTextViewText(R.id.widget_streak_text, streakSnap.currentStreak.toString())
            setOnClickPendingIntent(android.R.id.background, pendingIntent)
        }

        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, BrainGuardWidgetReceiver::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isNotEmpty()) {
            manager.updateAppWidget(ids, views)
        }
    }
}

class BrainGuardWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                BrainGuardWidget.refreshAll(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

package com.brainguard.app.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.brainguard.app.BrainGuardApp
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Battery-friendly background sync for Friends.
 * Uploads ONLY derived daily reel counts (never screen content or accessibility events)
 * at most once every 15 minutes when connected and signed in.
 */
class FriendsSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? BrainGuardApp ?: return Result.success()
        val session = app.authStore.getSession() ?: return Result.success()
        if (!app.friendsClient.isConfigured) return Result.success()

        val settings = app.prefs.settingsFlow.first()
        val today = LocalDate.now()
        val allDays = app.dao.getAllDays()
        val fromEpoch = today.minusDays(6).toEpochDay()
        val toEpoch = today.toEpochDay()
        val weekPlatforms = app.dao.observePlatformCountsInRange(fromEpoch, toEpoch).first()
            .groupBy { it.epochDay }

        val shareBreakdown = session.profile.sharePlatformBreakdown
        val daysByEpoch = allDays.associateBy { it.epochDay }
        val rows = (0..6).map { offset ->
            val date = today.minusDays(offset.toLong())
            val epoch = date.toEpochDay()
            val stat = daysByEpoch[epoch]
            val plats = weekPlatforms[epoch].orEmpty().associate { it.platformKey to it.count }
            FriendDailyStat(
                userId = session.userId,
                statDate = date.toString(),
                totalReels = stat?.totalReels ?: 0,
                dailyLimit = stat?.dailyLimitSnapshot ?: settings.dailyLimit,
                igReels = if (shareBreakdown) plats[TrackedPlatform.INSTAGRAM.key] ?: 0 else null,
                ytReels = if (shareBreakdown) plats[TrackedPlatform.YOUTUBE.key] ?: 0 else null,
                fbReels = if (shareBreakdown) plats[TrackedPlatform.FACEBOOK.key] ?: 0 else null,
                snapReels = if (shareBreakdown) plats[TrackedPlatform.SNAPCHAT.key] ?: 0 else null,
                tiktokReels = if (shareBreakdown) plats[TrackedPlatform.TIKTOK.key] ?: 0 else null
            )
        }

        val todayReels = daysByEpoch[toEpoch]?.totalReels ?: 0
        val mood = BrainMood.forCount(todayReels, settings.dailyLimit)
        val streak = StreakCalculator.calculate(
            allDays = allDays,
            currentDailyLimit = settings.dailyLimit,
            setupEpochDay = settings.setupEpochDay,
            freezesLeft = settings.freezesLeft,
            lastRefillWeekEpochDay = settings.lastFreezeRefillWeekEpochDay,
            storedBestStreak = settings.bestStreak,
            today = today
        ).currentStreak

        return when (
            app.friendsClient.pushDerivedStats(
                todayReels = todayReels,
                dailyLimit = settings.dailyLimit,
                currentStreak = streak,
                mood = mood,
                todayIsoDate = today.toString(),
                rows = rows
            )
        ) {
            is ApiResult.Success -> Result.success()
            is ApiResult.Error -> Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "monk_friends_periodic_sync"
        private const val IMMEDIATE_WORK_NAME = "monk_friends_immediate_sync"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<FriendsSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        fun triggerImmediate(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<FriendsSyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                req
            )
        }

        fun cancel(context: Context) {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelUniqueWork(PERIODIC_WORK_NAME)
            wm.cancelUniqueWork(IMMEDIATE_WORK_NAME)
        }
    }
}

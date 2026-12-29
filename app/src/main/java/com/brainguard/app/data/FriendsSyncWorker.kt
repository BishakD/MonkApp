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
import java.util.concurrent.TimeUnit

/**
 * Battery-friendly background sync for Friends.
 * Uploads ONLY derived daily reel counts (never screen content or accessibility events)
 * at most once every 6 hours when connected, battery is not low, and signed in.
 */
class FriendsSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? BrainGuardApp ?: return Result.success()
        app.authStore.awaitLoaded()
        if (app.authStore.getSession() == null || !app.friendsClient.isConfigured) {
            return Result.success()
        }
        val pushOutcome = app.friendsSyncManager.pushLocalStatsResult(force = false)
        val pullOutcome = app.friendsSyncManager.pullDashboardResult()
        val outcomes = listOf(pushOutcome, pullOutcome)

        return when {
            outcomes.any { it is SyncOutcome.SignedOut } -> Result.success()
            outcomes.any { it is SyncOutcome.PermanentFailure } -> Result.failure()
            outcomes.all { it is SyncOutcome.Success } -> Result.success()
            else -> Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "monk_friends_periodic_sync"
        private const val IMMEDIATE_WORK_NAME = "monk_friends_immediate_sync"
        private const val PERIODIC_SYNC_INTERVAL_HOURS = 6L

        private fun syncConstraints(): Constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        fun schedulePeriodic(context: Context) {
            val req = PeriodicWorkRequestBuilder<FriendsSyncWorker>(
                PERIODIC_SYNC_INTERVAL_HOURS,
                TimeUnit.HOURS
            )
                .setConstraints(syncConstraints())
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }

        fun triggerImmediate(context: Context) {
            val req = OneTimeWorkRequestBuilder<FriendsSyncWorker>()
                .setConstraints(syncConstraints())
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

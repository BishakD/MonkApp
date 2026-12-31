package com.brainguard.app.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.brainguard.app.MainActivity
import com.brainguard.app.R
import com.brainguard.app.pomodoro.PomodoroActiveState
import com.brainguard.app.pomodoro.PomodoroManager
import com.brainguard.app.pomodoro.PomodoroPhase
import com.brainguard.app.pomodoro.PomodoroSchedule
import com.brainguard.app.pomodoro.PomodoroStatus
import java.util.Date
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Isolated foreground service for the standalone Pomodoro timer.
 * Runs ONLY while a Pomodoro timer is actively RUNNING, PAUSED, or RINGING,
 * displaying a persistent live notification and playing ~1 minute of serene
 * ambient chime music when each focus/break phase finishes.
 */
class PomodoroTimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var manager: PomodoroManager
    private lateinit var nm: NotificationManager

    private var completionJob: Job? = null
    private var ringJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var isForeground = false
    private var runningAnchorKey: Triple<String, Int, Long>? = null
    private var runningAnchorEndElapsedMillis: Long = 0L
    private var isScreenOnReceiverRegistered = false

    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_ON) {
                resyncRunningTimerOnScreenOn()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        manager = PomodoroManager.getInstance(this)
        nm = getSystemService(NotificationManager::class.java)
        ensureChannels(nm)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val mustSatisfyForeground = requiresForegroundSatisfaction(
            action = intent?.action,
            startedAsFg = intent?.getBooleanExtra(EXTRA_STARTED_AS_FG, false) == true
        )
        when (intent?.action) {
            ACTION_PAUSE -> {
                stopAlarmAudio()
                unregisterScreenOnReceiver()
                clearRunningElapsedAnchor()
                manager.pause()
            }
            ACTION_RESUME -> {
                stopAlarmAudio()
                manager.resume()
            }
            ACTION_ADD_MIN -> {
                manager.addOneMinute()
            }
            ACTION_SKIP -> {
                if (!PomodoroManager.isSkipBlocked(manager.store.getActiveState())) {
                    stopAlarmAudio()
                    manager.skipSegment()
                }
            }
            ACTION_RESET -> {
                if (!PomodoroManager.isStopOrResetBlocked(manager.store.getActiveState())) {
                    stopAlarmAudio()
                    cancelWakeAlarm()
                    unregisterScreenOnReceiver()
                    clearRunningElapsedAnchor()
                    manager.reset()
                }
            }
            ACTION_STOP_RING_ADVANCE -> {
                stopAlarmAudio()
                manager.stopRingAndAdvance()
            }
            ACTION_STOP -> {
                if (!PomodoroManager.isStopOrResetBlocked(manager.store.getActiveState())) {
                    stopAlarmAudio()
                    cancelWakeAlarm()
                    unregisterScreenOnReceiver()
                    clearRunningElapsedAnchor()
                    manager.clearArmedFocusStrict()
                    manager.store.saveActiveState(null)
                    if (mustSatisfyForeground && !isForeground) {
                        runCatching { startForegroundCompat(buildFallbackStopNotification()) }
                    }
                    stopSelfCleanly()
                    return START_NOT_STICKY
                }
            }
            ACTION_PHASE_ALARM -> {
                val cur = manager.store.getActiveState()
                if (cur != null && cur.status == PomodoroStatus.RUNNING) {
                    val now = System.currentTimeMillis()
                    if (isPhaseAlarmDue(cur, now)) {
                        manager.markCurrentSegmentFinished(now)
                    }
                }
            }
            ACTION_SYNC, null -> Unit
        }

        return applyCurrentState(mustSatisfyForeground)
    }

    private fun isPhaseAlarmDue(state: PomodoroActiveState, nowWallMillis: Long): Boolean {
        val key = Triple(state.presetId, state.segmentIndex, state.segmentEndTimeMillis)
        return if (runningAnchorKey == key && runningAnchorEndElapsedMillis > 0L) {
            SystemClock.elapsedRealtime() >= runningAnchorEndElapsedMillis - 1_500L
        } else {
            nowWallMillis >= state.segmentEndTimeMillis - 1_500L
        }
    }

    private fun ensureRunningElapsedAnchor(state: PomodoroActiveState, nowWallMillis: Long): Long {
        val key = Triple(state.presetId, state.segmentIndex, state.segmentEndTimeMillis)
        if (runningAnchorKey != key || runningAnchorEndElapsedMillis <= 0L) {
            runningAnchorKey = key
            runningAnchorEndElapsedMillis = computeTargetElapsedMillis(
                nowElapsedMillis = SystemClock.elapsedRealtime(),
                segmentEndTimeMillis = state.segmentEndTimeMillis,
                nowWallMillis = nowWallMillis
            )
        }
        return runningAnchorEndElapsedMillis
    }

    private fun clearRunningElapsedAnchor() {
        runningAnchorKey = null
        runningAnchorEndElapsedMillis = 0L
    }

    private fun registerScreenOnReceiver() {
        if (isScreenOnReceiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                this,
                screenOnReceiver,
                IntentFilter(Intent.ACTION_SCREEN_ON),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            isScreenOnReceiverRegistered = true
        }
    }

    private fun unregisterScreenOnReceiver() {
        if (!isScreenOnReceiverRegistered) return
        runCatching { unregisterReceiver(screenOnReceiver) }
        isScreenOnReceiverRegistered = false
    }

    private fun resyncRunningTimerOnScreenOn() {
        val state = manager.store.getActiveState()
        if (state == null || state.status != PomodoroStatus.RUNNING) {
            unregisterScreenOnReceiver()
            clearRunningElapsedAnchor()
            return
        }
        val nowWall = System.currentTimeMillis()
        val endElapsed = ensureRunningElapsedAnchor(state, nowWall)
        if (SystemClock.elapsedRealtime() >= endElapsed) {
            manager.markCurrentSegmentFinished(nowWall)
            applyCurrentState()
        } else {
            scheduleWakeAlarm(endElapsed)
            scheduleCompletionJob(endElapsed)
        }
    }

    private fun applyCurrentState(mustSatisfyForeground: Boolean = false): Int {
        var state = manager.store.getActiveState()
        if (state == null) {
            stopAlarmAudio()
            cancelWakeAlarm()
            unregisterScreenOnReceiver()
            clearRunningElapsedAnchor()
            if (mustSatisfyForeground && !isForeground) {
                runCatching { startForegroundCompat(buildFallbackStopNotification()) }
            }
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val now = System.currentTimeMillis()
        if (state.status == PomodoroStatus.RUNNING) {
            val endElapsed = ensureRunningElapsedAnchor(state, now)
            if (SystemClock.elapsedRealtime() >= endElapsed) {
                state = manager.markCurrentSegmentFinished(now) ?: run {
                    unregisterScreenOnReceiver()
                    clearRunningElapsedAnchor()
                    if (mustSatisfyForeground && !isForeground) {
                        runCatching { startForegroundCompat(buildFallbackStopNotification()) }
                    }
                    stopSelfCleanly()
                    return START_NOT_STICKY
                }
            }
        }

        return when (state.status) {
            PomodoroStatus.RUNNING -> {
                stopAlarmAudio()
                val endElapsed = ensureRunningElapsedAnchor(state, now)
                registerScreenOnReceiver()
                val notif = buildOngoingNotification(state, now)
                promoteOrUpdate(notif)
                scheduleWakeAlarm(endElapsed)
                scheduleCompletionJob(endElapsed)
                START_STICKY
            }
            PomodoroStatus.PAUSED -> {
                stopAlarmAudio()
                cancelWakeAlarm()
                cancelCompletionJob()
                unregisterScreenOnReceiver()
                clearRunningElapsedAnchor()
                val notif = buildOngoingNotification(state, now)
                if (mustSatisfyForeground && !isForeground) {
                    runCatching { startForegroundCompat(notif) }
                }
                detachForegroundAndNotify(notif)
                START_NOT_STICKY
            }
            PomodoroStatus.RINGING -> {
                cancelWakeAlarm()
                cancelCompletionJob()
                unregisterScreenOnReceiver()
                clearRunningElapsedAnchor()
                val notif = buildRingingNotification(state)
                promoteOrUpdate(notif)
                startOneMinuteAlarm(state)
                START_STICKY
            }
            PomodoroStatus.COMPLETED -> {
                stopAlarmAudio()
                cancelWakeAlarm()
                cancelCompletionJob()
                unregisterScreenOnReceiver()
                clearRunningElapsedAnchor()
                showCompletedNotification(state)
                if (mustSatisfyForeground && !isForeground) {
                    runCatching { startForegroundCompat(buildFallbackStopNotification()) }
                }
                stopSelfCleanly()
                START_NOT_STICKY
            }
        }
    }

    /**
     * Single one-shot coroutine that completes the active segment on time while awake,
     * anchored to [SystemClock.elapsedRealtime] so wall-clock shifts cannot skew completion.
     */
    private fun scheduleCompletionJob(triggerAtElapsedMillis: Long) {
        cancelCompletionJob()
        val delayMs = (triggerAtElapsedMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        if (delayMs == 0L) {
            // Segment is already due; avoid synchronous re-entrant assignment on Main.immediate.
            val latest = manager.store.getActiveState() ?: return
            if (latest.status != PomodoroStatus.RUNNING) return
            val latestEndElapsed = ensureRunningElapsedAnchor(latest, System.currentTimeMillis())
            if (SystemClock.elapsedRealtime() < latestEndElapsed) {
                scheduleCompletionJob(latestEndElapsed)
            } else {
                applyCurrentState()
            }
            return
        }
        completionJob = scope.launch {
            delay(delayMs)
            // Clear before applyCurrentState() so cancelCompletionJob() in RINGING/COMPLETED
            // or stopSelfCleanly() is a no-op and never self-cancels mid-transition.
            completionJob = null
            val latest = manager.store.getActiveState() ?: return@launch
            if (latest.status != PomodoroStatus.RUNNING) return@launch
            val latestEndElapsed = ensureRunningElapsedAnchor(latest, System.currentTimeMillis())
            if (SystemClock.elapsedRealtime() < latestEndElapsed) {
                scheduleCompletionJob(latestEndElapsed)
                return@launch
            }
            applyCurrentState()
        }
    }

    private fun cancelCompletionJob() {
        completionJob?.cancel()
        completionJob = null
    }

    private fun startOneMinuteAlarm(state: PomodoroActiveState) {
        if (ringJob?.isActive == true && mediaPlayer?.isPlaying == true) return
        stopAlarmAudio()

        val elapsed = (System.currentTimeMillis() - state.ringStartedAtMillis).coerceAtLeast(0L)
        val remainingRingMs = (PomodoroSchedule.RING_DURATION_MILLIS - elapsed).coerceAtLeast(0L)
        if (remainingRingMs <= 0L) {
            manager.stopRingAndAdvance()
            applyCurrentState()
            return
        }

        acquireWakeLock(remainingRingMs + 5_000L)
        triggerGentleVibration()

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                val afd = resources.openRawResourceFd(R.raw.pomodoro_chime)
                afd.use { fd ->
                    setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                }
                isLooping = true
                setVolume(0.06f, 0.06f)
                prepare()
                start()
            }
            mediaPlayer = mp
        }

        ringJob = scope.launch {
            val fadeInMs = 2_500L
            val fadeOutMs = 3_000L
            val fadeStepMs = 200L
            val startVol = 0.06f
            val targetVol = 0.85f
            val minFadeOutVol = 0.02f
            val effectiveFadeInMs = if (remainingRingMs >= fadeInMs + fadeOutMs) {
                fadeInMs
            } else {
                minOf(fadeInMs, remainingRingMs / 2L)
            }
            val effectiveFadeOutMs = if (remainingRingMs >= fadeInMs + fadeOutMs) {
                fadeOutMs
            } else {
                minOf(fadeOutMs, remainingRingMs - effectiveFadeInMs)
            }
            val fadeOutStartMs = (remainingRingMs - effectiveFadeOutMs).coerceAtLeast(effectiveFadeInMs)
            val startedAt = SystemClock.elapsedRealtime()

            // Fade in (200 ms steps only across the fade-in window).
            if (effectiveFadeInMs > 0L) {
                while (isActive) {
                    val active = manager.store.getActiveState()
                    if (active == null || active.status != PomodoroStatus.RINGING) return@launch
                    val played = SystemClock.elapsedRealtime() - startedAt
                    if (played >= effectiveFadeInMs) break
                    val vol = startVol + (targetVol - startVol) * (played.toFloat() / effectiveFadeInMs.toFloat())
                    runCatching { mediaPlayer?.setVolume(vol, vol) }
                    delay(minOf(fadeStepMs, effectiveFadeInMs - played))
                }
            }

            // Flat plateau (~54.5 s on a 60 s chime): single delay avoids ~270 wake-ups under wake lock.
            val activeBeforePlateau = manager.store.getActiveState()
            if (!isActive || activeBeforePlateau == null || activeBeforePlateau.status != PomodoroStatus.RINGING) {
                return@launch
            }
            runCatching { mediaPlayer?.setVolume(targetVol, targetVol) }
            val plateauMs = (fadeOutStartMs - (SystemClock.elapsedRealtime() - startedAt)).coerceAtLeast(0L)
            if (plateauMs > 0L) {
                delay(plateauMs)
            }

            // Fade out (200 ms steps only across the fade-out window).
            if (effectiveFadeOutMs > 0L) {
                while (isActive) {
                    val active = manager.store.getActiveState()
                    if (active == null || active.status != PomodoroStatus.RINGING) return@launch
                    val played = SystemClock.elapsedRealtime() - startedAt
                    val remaining = remainingRingMs - played
                    if (remaining <= 0L) break
                    val vol = (targetVol * (remaining.toFloat() / effectiveFadeOutMs.toFloat()))
                        .coerceAtLeast(minFadeOutVol)
                    runCatching { mediaPlayer?.setVolume(vol, vol) }
                    delay(minOf(fadeStepMs, remaining))
                }
            }

            val finalActive = manager.store.getActiveState()
            if (!isActive || finalActive == null || finalActive.status != PomodoroStatus.RINGING) return@launch
            // Clear before stopAlarmAudio() so this coroutine does not cancel itself mid-transition.
            ringJob = null
            stopAlarmAudio()
            manager.stopRingAndAdvance()
            applyCurrentState()
        }
    }

    private fun stopAlarmAudio() {
        ringJob?.cancel()
        ringJob = null
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
        releaseWakeLock()
    }

    private fun triggerGentleVibration() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            val pattern = longArrayOf(0L, 260L, 180L, 260L, 180L, 380L)
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        }
    }

    private fun acquireWakeLock(timeoutMs: Long) {
        releaseWakeLock()
        runCatching {
            val pm = getSystemService(PowerManager::class.java)
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NekoNap:PomodoroChime").apply {
                setReferenceCounted(false)
                acquire(timeoutMs)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun scheduleWakeAlarm(triggerAtElapsedMillis: Long) {
        val am = getSystemService(AlarmManager::class.java) ?: return
        val canExact = shouldUseExactAlarm(
            sdkInt = Build.VERSION.SDK_INT,
            canScheduleExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        )
        // Cancel the alternate PI mode so revoking/granting permission never leaves an orphan alarm.
        cancelWakeAlarms(this)
        if (canExact) {
            val exactPi = buildAlarmPendingIntent(this, useForegroundService = true)
            runCatching {
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAtElapsedMillis, exactPi)
            }.onFailure {
                val fallbackPi = buildAlarmPendingIntent(this, useForegroundService = false)
                runCatching {
                    am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAtElapsedMillis, fallbackPi)
                }
            }
        } else {
            val fallbackPi = buildAlarmPendingIntent(this, useForegroundService = false)
            runCatching {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAtElapsedMillis, fallbackPi)
            }
        }
    }

    private fun cancelWakeAlarm() {
        cancelWakeAlarms(this)
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
        isForeground = true
    }

    private fun promoteOrUpdate(notification: Notification) {
        if (!isForeground) {
            runCatching {
                startForegroundCompat(notification)
            }.onFailure {
                nm.notify(NOTIF_ID, notification)
            }
        } else {
            nm.notify(NOTIF_ID, notification)
        }
    }

    private fun detachForegroundAndNotify(notification: Notification) {
        if (isForeground) {
            runCatching { stopForeground(STOP_FOREGROUND_DETACH) }
            isForeground = false
        }
        nm.notify(NOTIF_ID, notification)
    }

    private fun stopSelfCleanly() {
        cancelCompletionJob()
        unregisterScreenOnReceiver()
        clearRunningElapsedAnchor()
        if (isForeground) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            isForeground = false
        } else {
            nm.cancel(NOTIF_ID)
        }
        stopSelf()
    }

    private fun buildOngoingNotification(state: PomodoroActiveState, nowMillis: Long): Notification {
        val seg = state.currentSegment
        val isFocus = seg?.phase != PomodoroPhase.BREAK
        val phaseWord = if (isFocus) "Focus" else "Break"
        val isRunning = state.status == PomodoroStatus.RUNNING
        val roundInfo = if (seg != null) "Round ${seg.roundNumber}/${seg.totalRounds}" else ""

        val title: String
        val body: String
        if (isRunning) {
            // Live countdown is rendered by the OS chronometer so text stays static & never goes stale.
            title = listOfNotNull(phaseWord, state.label.takeIf { it.isNotBlank() }).joinToString("  ·  ")
            val endTimeText = DateFormat.getTimeFormat(this)
                .format(Date(state.estimatedEndTimeMillis(nowMillis)))
            body = listOfNotNull(
                roundInfo.takeIf { it.isNotBlank() },
                "Ends $endTimeText"
            ).joinToString("  •  ")
        } else {
            val remText = PomodoroSchedule.formatClock(state.segmentRemainingAt(nowMillis))
            title = "$remText  ·  $phaseWord · Paused"
            body = listOfNotNull(
                state.label.takeIf { it.isNotBlank() },
                roundInfo.takeIf { it.isNotBlank() },
                "${PomodoroSchedule.formatRemainingMillisCompact(state.totalRemainingAt(nowMillis))} left"
            ).joinToString("  •  ")
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ONGOING_ID)
            .setSmallIcon(R.drawable.ic_stat_nekonap)
            .setContentTitle(title)
            .setContentText(body)
            .setSubText(phaseWord)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(buildOpenFocusPendingIntent(this))

        if (isRunning) {
            builder
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
                .setWhen(state.segmentEndTimeMillis)
            builder.addAction(0, "Pause", buildBroadcastActionPendingIntent(this, ACTION_PAUSE, REQ_PAUSE))
        } else {
            val progress = (state.segmentProgressAt(nowMillis) * 1000).toInt().coerceIn(0, 1000)
            builder
                .setUsesChronometer(false)
                .setChronometerCountDown(false)
                .setShowWhen(false)
                .setProgress(1000, progress, false)
            builder.addAction(0, "Resume", buildForegroundActionPendingIntent(this, ACTION_RESUME, REQ_RESUME))
        }
        builder.addAction(0, "+1 min", buildForegroundActionPendingIntent(this, ACTION_ADD_MIN, REQ_ADD_MIN))
        if (!PomodoroManager.isStopOrResetBlocked(state)) {
            builder.addAction(0, "Stop", buildBroadcastActionPendingIntent(this, ACTION_STOP, REQ_STOP))
        }
        return builder.build()
    }

    private fun buildRingingNotification(state: PomodoroActiveState): Notification =
        buildRingingNotificationCompat(this, state)

    private fun showCompletedNotification(state: PomodoroActiveState) {
        nm.notify(NOTIF_DONE_ID, buildCompletedNotificationCompat(this, state))
    }

    private fun buildFallbackStopNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ONGOING_ID)
            .setSmallIcon(R.drawable.ic_stat_nekonap)
            .setContentTitle("Pomodoro")
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        stopAlarmAudio()
        cancelWakeAlarm()
        cancelCompletionJob()
        unregisterScreenOnReceiver()
        clearRunningElapsedAnchor()
        scope.cancel()
        super.onDestroy()
    }

    class ActionReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val appCtx = context.applicationContext
            val manager = PomodoroManager.getInstance(appCtx)
            when (intent.action) {
                ACTION_STOP -> {
                    if (!PomodoroManager.isStopOrResetBlocked(manager.store.getActiveState())) {
                        cancelWakeAlarms(appCtx)
                        manager.clearArmedFocusStrict()
                        manager.store.saveActiveState(null)
                        appCtx.getSystemService(NotificationManager::class.java)?.let { nm ->
                            nm.cancel(NOTIF_ID)
                            nm.cancel(NOTIF_DONE_ID)
                        }
                        runCatching { appCtx.stopService(Intent(appCtx, PomodoroTimerService::class.java)) }
                    }
                }
                ACTION_PAUSE -> {
                    cancelWakeAlarms(appCtx)
                    manager.pause()
                }
                ACTION_RESET -> {
                    if (!PomodoroManager.isStopOrResetBlocked(manager.store.getActiveState())) {
                        cancelWakeAlarms(appCtx)
                        manager.reset()
                    }
                }
                ACTION_PHASE_ALARM -> {
                    val cur = manager.store.getActiveState()
                    if (cur != null && cur.status == PomodoroStatus.RUNNING) {
                        val now = System.currentTimeMillis()
                        if (now >= cur.segmentEndTimeMillis - 1_500L) {
                            val next = manager.markCurrentSegmentFinished(now)
                            if (next != null) {
                                val started = runCatching {
                                    appCtx.startService(
                                        Intent(appCtx, PomodoroTimerService::class.java).apply {
                                            action = ACTION_SYNC
                                        }
                                    ) != null
                                }.getOrDefault(false)
                                if (!started) {
                                    postFallbackPhaseNotification(appCtx, next)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_SYNC = "com.brainguard.app.pomodoro.SYNC"
        const val ACTION_PAUSE = "com.brainguard.app.pomodoro.PAUSE"
        const val ACTION_RESUME = "com.brainguard.app.pomodoro.RESUME"
        const val ACTION_ADD_MIN = "com.brainguard.app.pomodoro.ADD_MIN"
        const val ACTION_SKIP = "com.brainguard.app.pomodoro.SKIP"
        const val ACTION_RESET = "com.brainguard.app.pomodoro.RESET"
        const val ACTION_STOP_RING_ADVANCE = "com.brainguard.app.pomodoro.STOP_RING_ADVANCE"
        const val ACTION_STOP = "com.brainguard.app.pomodoro.STOP"
        const val ACTION_PHASE_ALARM = "com.brainguard.app.pomodoro.PHASE_ALARM"
        const val EXTRA_OPEN_FOCUS = "extra_open_focus"
        private const val EXTRA_STARTED_AS_FG = "extra_started_as_fg"

        private const val CHANNEL_ONGOING_ID = "pomodoro_timer_ongoing"
        private const val CHANNEL_ALERT_ID = "pomodoro_timer_alert"
        private const val NOTIF_ID = 4201
        private const val NOTIF_DONE_ID = 4202

        private const val REQ_OPEN = 4210
        private const val REQ_PAUSE = 4211
        private const val REQ_RESUME = 4212
        private const val REQ_ADD_MIN = 4213
        private const val REQ_STOP = 4214
        private const val REQ_NEXT = 4215
        private const val REQ_ALARM = 4216
        private const val REQ_ALARM_FALLBACK = 4217

        internal fun shouldUseExactAlarm(sdkInt: Int, canScheduleExact: Boolean): Boolean =
            sdkInt < Build.VERSION_CODES.S || canScheduleExact

        internal fun computeTargetElapsedMillis(
            nowElapsedMillis: Long,
            segmentEndTimeMillis: Long,
            nowWallMillis: Long
        ): Long {
            val remainingMs = (segmentEndTimeMillis - nowWallMillis).coerceAtLeast(0L)
            return nowElapsedMillis + remainingMs
        }

        internal fun requiresForegroundSatisfaction(action: String?, startedAsFg: Boolean): Boolean =
            startedAsFg || action == ACTION_PHASE_ALARM

        private fun buildOpenFocusPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_FOCUS, true)
            }
            return PendingIntent.getActivity(
                context,
                REQ_OPEN,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun buildForegroundActionPendingIntent(
            context: Context,
            action: String,
            reqCode: Int
        ): PendingIntent {
            val intent = Intent(context, PomodoroTimerService::class.java).apply {
                this.action = action
                putExtra(EXTRA_STARTED_AS_FG, true)
            }
            return PendingIntent.getForegroundService(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun buildBroadcastActionPendingIntent(
            context: Context,
            action: String,
            reqCode: Int
        ): PendingIntent {
            val intent = Intent(context, ActionReceiver::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun buildAlarmPendingIntent(
            context: Context,
            useForegroundService: Boolean
        ): PendingIntent = if (useForegroundService) {
            val intent = Intent(context, PomodoroTimerService::class.java).apply {
                action = ACTION_PHASE_ALARM
                putExtra(EXTRA_STARTED_AS_FG, true)
            }
            PendingIntent.getForegroundService(
                context,
                REQ_ALARM,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            val intent = Intent(context, ActionReceiver::class.java).apply {
                action = ACTION_PHASE_ALARM
            }
            PendingIntent.getBroadcast(
                context,
                REQ_ALARM_FALLBACK,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun cancelWakeAlarms(context: Context) {
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            runCatching { am.cancel(buildAlarmPendingIntent(context, useForegroundService = true)) }
            runCatching { am.cancel(buildAlarmPendingIntent(context, useForegroundService = false)) }
        }

        private fun buildRingingNotificationCompat(
            context: Context,
            state: PomodoroActiveState
        ): Notification {
            val nextActionLabel = if (state.finishSessionAfterRing) "Done" else "Stop & Next"
            val title = if (state.finishSessionAfterRing) {
                "Pomodoro complete!"
            } else {
                state.ringReason.ifBlank { "Phase complete" }
            }
            val body = "${state.label} · Playing calm chime (1 min) — tap to continue"

            val builder = NotificationCompat.Builder(context, CHANNEL_ALERT_ID)
                .setSmallIcon(R.drawable.ic_stat_nekonap)
                .setContentTitle(title)
                .setContentText(body)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setSound(null) // 1-minute ambient music is played smoothly by MediaPlayer
                .setContentIntent(buildOpenFocusPendingIntent(context))
                .addAction(
                    0,
                    nextActionLabel,
                    buildForegroundActionPendingIntent(context, ACTION_STOP_RING_ADVANCE, REQ_NEXT)
                )
            if (!PomodoroManager.isStopOrResetBlocked(state)) {
                builder.addAction(0, "End", buildBroadcastActionPendingIntent(context, ACTION_STOP, REQ_STOP))
            }
            return builder.build()
        }

        private fun buildCompletedNotificationCompat(
            context: Context,
            state: PomodoroActiveState
        ): Notification = NotificationCompat.Builder(context, CHANNEL_ALERT_ID)
            .setSmallIcon(R.drawable.ic_stat_nekonap)
            .setContentTitle("Session finished!")
            .setContentText("${state.label} (${PomodoroSchedule.formatCompactDuration(state.effectiveTotalMinutes)}) completed.")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setSound(null)
            .setContentIntent(buildOpenFocusPendingIntent(context))
            .build()

        private fun postFallbackPhaseNotification(context: Context, state: PomodoroActiveState) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            ensureChannels(nm)
            when (state.status) {
                PomodoroStatus.RINGING -> nm.notify(NOTIF_ID, buildRingingNotificationCompat(context, state))
                PomodoroStatus.COMPLETED -> nm.notify(NOTIF_DONE_ID, buildCompletedNotificationCompat(context, state))
                else -> Unit
            }
        }

        private fun ensureChannels(nm: NotificationManager) {
            val ongoing = NotificationChannel(
                CHANNEL_ONGOING_ID,
                "Pomodoro Countdown",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent live countdown while a Focus timer is running"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            val alert = NotificationChannel(
                CHANNEL_ALERT_ID,
                "Pomodoro Completion Chime",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a Focus or Break session ends"
                setSound(null, null)
                enableVibration(true)
            }
            nm.createNotificationChannel(ongoing)
            nm.createNotificationChannel(alert)
        }
    }
}

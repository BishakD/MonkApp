package com.brainguard.app.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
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

    override fun onCreate() {
        super.onCreate()
        manager = PomodoroManager.getInstance(this)
        nm = getSystemService(NotificationManager::class.java)
        ensureChannels()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                stopAlarmAudio()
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
                stopAlarmAudio()
                manager.skipSegment()
            }
            ACTION_STOP_RING_ADVANCE -> {
                stopAlarmAudio()
                manager.stopRingAndAdvance()
            }
            ACTION_STOP -> {
                stopAlarmAudio()
                cancelWakeAlarm()
                manager.store.saveActiveState(null)
                stopSelfCleanly()
                return START_NOT_STICKY
            }
            ACTION_PHASE_ALARM -> {
                val cur = manager.store.getActiveState()
                if (cur != null && cur.status == PomodoroStatus.RUNNING) {
                    val now = System.currentTimeMillis()
                    if (now >= cur.segmentEndTimeMillis - 1_500L) {
                        manager.markCurrentSegmentFinished(now)
                    }
                }
            }
            ACTION_SYNC, null -> Unit
        }

        applyCurrentState()
        return START_STICKY
    }

    private fun applyCurrentState() {
        var state = manager.store.getActiveState()
        if (state == null) {
            stopAlarmAudio()
            cancelWakeAlarm()
            stopSelfCleanly()
            return
        }

        val now = System.currentTimeMillis()
        if (state.status == PomodoroStatus.RUNNING && now >= state.segmentEndTimeMillis) {
            state = manager.markCurrentSegmentFinished(now) ?: run {
                stopSelfCleanly()
                return
            }
        }

        when (state.status) {
            PomodoroStatus.RUNNING -> {
                stopAlarmAudio()
                val notif = buildOngoingNotification(state, now)
                promoteOrUpdate(notif)
                scheduleWakeAlarm(state.segmentEndTimeMillis)
                scheduleCompletionJob(state.segmentEndTimeMillis)
            }
            PomodoroStatus.PAUSED -> {
                stopAlarmAudio()
                cancelWakeAlarm()
                cancelCompletionJob()
                val notif = buildOngoingNotification(state, now)
                promoteOrUpdate(notif)
            }
            PomodoroStatus.RINGING -> {
                cancelWakeAlarm()
                cancelCompletionJob()
                val notif = buildRingingNotification(state)
                promoteOrUpdate(notif)
                startOneMinuteAlarm(state)
            }
            PomodoroStatus.COMPLETED -> {
                stopAlarmAudio()
                cancelWakeAlarm()
                cancelCompletionJob()
                showCompletedNotification(state)
                stopSelfCleanly()
            }
        }
    }

    /**
     * Single one-shot coroutine that completes the active segment on time while awake,
     * complementing [scheduleWakeAlarm] (which falls back to inexact delivery without
     * exact-alarm permission on API 31-35) with zero periodic polling.
     */
    private fun scheduleCompletionJob(endTimeMillis: Long) {
        cancelCompletionJob()
        val delayMs = (endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        if (delayMs == 0L) {
            // Segment is already due; avoid synchronous re-entrant assignment on Main.immediate.
            val latest = manager.store.getActiveState() ?: return
            if (latest.status != PomodoroStatus.RUNNING) return
            if (System.currentTimeMillis() < latest.segmentEndTimeMillis) {
                scheduleCompletionJob(latest.segmentEndTimeMillis)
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
            if (System.currentTimeMillis() < latest.segmentEndTimeMillis) {
                scheduleCompletionJob(latest.segmentEndTimeMillis)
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
            val targetVol = 0.85f
            val startedAt = System.currentTimeMillis()
            while (isActive) {
                val active = manager.store.getActiveState()
                if (active == null || active.status != PomodoroStatus.RINGING) break
                val played = System.currentTimeMillis() - startedAt
                if (played >= remainingRingMs) {
                    stopAlarmAudio()
                    manager.stopRingAndAdvance()
                    applyCurrentState()
                    break
                }
                val vol = when {
                    played < fadeInMs -> 0.06f + (targetVol - 0.06f) * (played.toFloat() / fadeInMs)
                    remainingRingMs - played < fadeOutMs ->
                        (targetVol * ((remainingRingMs - played).toFloat() / fadeOutMs)).coerceAtLeast(0.02f)
                    else -> targetVol
                }
                runCatching { mediaPlayer?.setVolume(vol, vol) }
                delay(200L)
            }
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

    private fun scheduleWakeAlarm(triggerAtMillis: Long) {
        val am = getSystemService(AlarmManager::class.java) ?: return
        val pi = servicePendingIntent(ACTION_PHASE_ALARM, REQ_ALARM)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }.onFailure {
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi) }
        }
    }

    private fun cancelWakeAlarm() {
        val am = getSystemService(AlarmManager::class.java) ?: return
        runCatching { am.cancel(servicePendingIntent(ACTION_PHASE_ALARM, REQ_ALARM)) }
    }

    private fun promoteOrUpdate(notification: Notification) {
        if (!isForeground) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIF_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIF_ID, notification)
                }
                isForeground = true
            }.onFailure {
                nm.notify(NOTIF_ID, notification)
            }
        } else {
            nm.notify(NOTIF_ID, notification)
        }
    }

    private fun stopSelfCleanly() {
        cancelCompletionJob()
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
            .setSmallIcon(R.drawable.brain_pill_icon)
            .setContentTitle(title)
            .setContentText(body)
            .setSubText(phaseWord)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openFocusPendingIntent())

        if (isRunning) {
            builder
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
                .setWhen(state.segmentEndTimeMillis)
            builder.addAction(0, "Pause", servicePendingIntent(ACTION_PAUSE, REQ_PAUSE))
        } else {
            val progress = (state.segmentProgressAt(nowMillis) * 1000).toInt().coerceIn(0, 1000)
            builder
                .setUsesChronometer(false)
                .setChronometerCountDown(false)
                .setShowWhen(false)
                .setProgress(1000, progress, false)
            builder.addAction(0, "Resume", servicePendingIntent(ACTION_RESUME, REQ_RESUME))
        }
        builder.addAction(0, "+1 min", servicePendingIntent(ACTION_ADD_MIN, REQ_ADD_MIN))
        builder.addAction(0, "Stop", servicePendingIntent(ACTION_STOP, REQ_STOP))
        return builder.build()
    }

    private fun buildRingingNotification(state: PomodoroActiveState): Notification {
        val nextActionLabel = if (state.finishSessionAfterRing) "Done" else "Stop & Next"
        val title = if (state.finishSessionAfterRing) {
            "Pomodoro complete!"
        } else {
            state.ringReason.ifBlank { "Phase complete" }
        }
        val body = "${state.label} · Playing calm chime (1 min) — tap to continue"

        return NotificationCompat.Builder(this, CHANNEL_ALERT_ID)
            .setSmallIcon(R.drawable.brain_pill_icon)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSound(null) // 1-minute ambient music is played smoothly by MediaPlayer
            .setContentIntent(openFocusPendingIntent())
            .addAction(0, nextActionLabel, servicePendingIntent(ACTION_STOP_RING_ADVANCE, REQ_NEXT))
            .addAction(0, "End", servicePendingIntent(ACTION_STOP, REQ_STOP))
            .build()
    }

    private fun showCompletedNotification(state: PomodoroActiveState) {
        val notif = NotificationCompat.Builder(this, CHANNEL_ALERT_ID)
            .setSmallIcon(R.drawable.brain_pill_icon)
            .setContentTitle("Session finished!")
            .setContentText("${state.label} (${PomodoroSchedule.formatCompactDuration(state.totalMinutes)}) completed.")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setSound(null)
            .setContentIntent(openFocusPendingIntent())
            .build()
        nm.notify(NOTIF_DONE_ID, notif)
    }

    private fun openFocusPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_FOCUS, true)
        }
        return PendingIntent.getActivity(
            this,
            REQ_OPEN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun servicePendingIntent(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(this, PomodoroTimerService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureChannels() {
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

    override fun onDestroy() {
        stopAlarmAudio()
        cancelWakeAlarm()
        cancelCompletionJob()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_SYNC = "com.brainguard.app.pomodoro.SYNC"
        const val ACTION_PAUSE = "com.brainguard.app.pomodoro.PAUSE"
        const val ACTION_RESUME = "com.brainguard.app.pomodoro.RESUME"
        const val ACTION_ADD_MIN = "com.brainguard.app.pomodoro.ADD_MIN"
        const val ACTION_SKIP = "com.brainguard.app.pomodoro.SKIP"
        const val ACTION_STOP_RING_ADVANCE = "com.brainguard.app.pomodoro.STOP_RING_ADVANCE"
        const val ACTION_STOP = "com.brainguard.app.pomodoro.STOP"
        const val ACTION_PHASE_ALARM = "com.brainguard.app.pomodoro.PHASE_ALARM"
        const val EXTRA_OPEN_FOCUS = "extra_open_focus"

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
    }
}

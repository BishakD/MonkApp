package com.brainguard.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.brainguard.app.MainActivity
import com.brainguard.app.R
import com.brainguard.app.pomodoro.AmbientSoundManager
import com.brainguard.app.pomodoro.AmbientSoundState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground MediaStyle notification player for ambient soundtracks.
 * Uses Android's native [MediaSession] + [Notification.MediaStyle] with the hero artwork
 * so Android 13–15 renders the full-bleed lock-screen and notification shade media card.
 */
class AmbientPlaybackService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var manager: AmbientSoundManager
    private lateinit var nm: NotificationManager
    private var mediaSession: MediaSession? = null
    private var stateJob: Job? = null
    private var artworkJob: Job? = null
    private var artworkBitmap: Bitmap? = null
    private var isForeground = false
    private var isDestroyed = false

    override fun onCreate() {
        super.onCreate()
        manager = AmbientSoundManager.getInstance(this)
        nm = getSystemService(NotificationManager::class.java)
        ensureChannel()
        initMediaSession()
        observeAmbientState()
        loadArtworkAsync()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private var pendingForegroundSatisfaction = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.getBooleanExtra(EXTRA_STARTED_AS_FG, false) == true && !isForeground) {
            pendingForegroundSatisfaction = true
        }
        when (intent?.action) {
            ACTION_TOGGLE_PLAY -> manager.togglePlayPause()
            ACTION_PREV -> manager.cycleMix(-1)
            ACTION_NEXT -> manager.cycleMix(1)
            ACTION_STOP -> {
                manager.stopAllAndClear()
                if (pendingForegroundSatisfaction) {
                    val session = mediaSession
                    if (session != null) {
                        startAsForeground(buildNotification(session, "NekoNap Ambient", "Stopped", false))
                    }
                    pendingForegroundSatisfaction = false
                }
                stopSelfCleanly()
                return START_NOT_STICKY
            }
            ACTION_SYNC, null -> Unit
        }
        applyNotification(manager.state.value)
        return START_NOT_STICKY
    }

    private fun initMediaSession() {
        mediaSession = MediaSession(this, "NekoNapAmbient").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    if (!manager.state.value.isPlaying) manager.togglePlayPause()
                }

                override fun onPause() {
                    if (manager.state.value.isPlaying) manager.togglePlayPause()
                }

                override fun onSkipToPrevious() {
                    manager.cycleMix(-1)
                }

                override fun onSkipToNext() {
                    manager.cycleMix(1)
                }

                override fun onStop() {
                    manager.stopAllAndClear()
                    stopSelfCleanly()
                }
            })
            isActive = true
        }
    }

    private fun observeAmbientState() {
        stateJob?.cancel()
        stateJob = scope.launch {
            manager.state
                .distinctUntilChanged { old, new ->
                    old.isPlaying == new.isPlaying &&
                        old.activeMixId == new.activeMixId &&
                        old.selectedVolumes.keys == new.selectedVolumes.keys &&
                        old.sleepTimerEndMillis == new.sleepTimerEndMillis &&
                        (old.activeMixId == null || old.customPresets == new.customPresets)
                }
                .collectLatest { state ->
                    applyNotification(state)
                }
        }
    }

    private fun applyNotification(state: AmbientSoundState) {
        if (!state.hasActiveSound) {
            if (pendingForegroundSatisfaction) {
                val session = mediaSession
                if (session != null) {
                    startAsForeground(buildNotification(session, "NekoNap Ambient", "Stopped", false))
                }
                pendingForegroundSatisfaction = false
            }
            stopSelfCleanly()
            return
        }

        val session = mediaSession ?: return
        val title = manager.resolveActiveTitle(state)
        val subtitle = manager.resolveActiveSubtitle(state)

        val metaBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitle)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, "NekoNap Focus")
            .putLong(MediaMetadata.METADATA_KEY_DURATION, -1L)
        artworkBitmap?.let { bmp ->
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bmp)
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, bmp)
        }
        session.setMetadata(metaBuilder.build())

        val playbackState = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_STOP
            )
            .setState(
                if (state.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                if (state.isPlaying) 1f else 0f
            )
            .build()
        session.setPlaybackState(playbackState)

        val notification = buildNotification(session, title, subtitle, state.isPlaying)
        if (state.isPlaying || pendingForegroundSatisfaction) {
            startAsForeground(notification)
            pendingForegroundSatisfaction = false
            if (!state.isPlaying && isForeground) {
                stopForeground(STOP_FOREGROUND_DETACH)
                isForeground = false
                nm.notify(NOTIF_ID, notification)
            }
        } else {
            if (isForeground) {
                stopForeground(STOP_FOREGROUND_DETACH)
                isForeground = false
            }
            nm.notify(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(
        session: MediaSession,
        title: String,
        subtitle: String,
        isPlaying: Boolean
    ): Notification {
        val openFocusIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(PomodoroTimerService.EXTRA_OPEN_FOCUS, true)
        }
        val contentPi = PendingIntent.getActivity(
            this,
            100,
            openFocusIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_media_prev),
            "Previous",
            foregroundActionPi(ACTION_PREV, 101)
        ).build()

        val playPauseAction = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play
            ),
            if (isPlaying) "Pause" else "Play",
            foregroundActionPi(ACTION_TOGGLE_PLAY, 102)
        ).build()

        val nextAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_media_next),
            "Next",
            foregroundActionPi(ACTION_NEXT, 103)
        ).build()

        val closeAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_media_close),
            "Close",
            stopBroadcastPi(104)
        ).build()

        val style = Notification.MediaStyle()
            .setMediaSession(session.sessionToken)
            .setShowActionsInCompactView(0, 1, 2)

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ambient)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(contentPi)
            .setDeleteIntent(stopBroadcastPi(105))
            .setLargeIcon(artworkBitmap)
            .setStyle(style)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(closeAction)
            .build()
    }

    private fun foregroundActionPi(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(this, AmbientPlaybackService::class.java).apply {
            this.action = action
            putExtra(EXTRA_STARTED_AS_FG, true)
        }
        return PendingIntent.getForegroundService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun stopBroadcastPi(reqCode: Int): PendingIntent {
        val intent = Intent(this, ActionReceiver::class.java).apply {
            action = ACTION_STOP
        }
        return PendingIntent.getBroadcast(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun startAsForeground(notification: Notification) {
        try {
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
        } catch (_: Throwable) {
            nm.notify(NOTIF_ID, notification)
        }
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Ambient sound player",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Media controls for active ambient soundtracks"
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun loadArtworkAsync() {
        artworkJob?.cancel()
        artworkJob = scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                loadCroppedArtwork()
            } ?: return@launch
            if (isDestroyed || mediaSession == null) {
                decoded.recycle()
                return@launch
            }
            val old = artworkBitmap
            artworkBitmap = decoded
            if (old != null && old !== decoded && !old.isRecycled) {
                old.recycle()
            }
            val current = manager.state.value
            if (current.hasActiveSound) {
                applyNotification(current)
            }
        }
    }

    /** Decode a compact square crop of the Focus hero artwork for smooth Binder IPC. */
    private fun loadCroppedArtwork(): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(resources, R.drawable.focus_hero_bg, boundsOpts)
            val targetSize = 512
            var sampleSize = 1
            val minDim = minOf(boundsOpts.outWidth, boundsOpts.outHeight)
            while (minDim / (sampleSize * 2) >= targetSize) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeResource(resources, R.drawable.focus_hero_bg, opts) ?: return null
            val side = minOf(decoded.width, decoded.height)
            val x = ((decoded.width - side) * 0.56f).toInt().coerceIn(0, decoded.width - side)
            val y = ((decoded.height - side) / 2).coerceIn(0, decoded.height - side)
            val square = Bitmap.createBitmap(decoded, x, y, side, side)
            val scaled = Bitmap.createScaledBitmap(square, targetSize, targetSize, true)
            if (square !== decoded && square !== scaled) square.recycle()
            if (decoded !== scaled && !decoded.isRecycled) decoded.recycle()
            scaled
        } catch (_: Throwable) {
            null
        }
    }

    private fun stopSelfCleanly() {
        if (isForeground) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            isForeground = false
        }
        nm.cancel(NOTIF_ID)
        stopSelf()
    }

    override fun onDestroy() {
        isDestroyed = true
        artworkJob?.cancel()
        artworkJob = null
        stateJob?.cancel()
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        artworkBitmap?.recycle()
        artworkBitmap = null
        scope.cancel()
        super.onDestroy()
    }

    class ActionReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == ACTION_STOP) {
                val appCtx = context.applicationContext
                runCatching { AmbientSoundManager.getInstance(appCtx).stopAllAndClear() }
                runCatching { appCtx.stopService(Intent(appCtx, AmbientPlaybackService::class.java)) }
                runCatching {
                    appCtx.getSystemService(NotificationManager::class.java)?.cancel(NOTIF_ID)
                }
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "ambient_playback_channel"
        const val NOTIF_ID = 4207

        const val ACTION_SYNC = "com.brainguard.app.action.AMBIENT_SYNC"
        const val ACTION_TOGGLE_PLAY = "com.brainguard.app.action.AMBIENT_TOGGLE_PLAY"
        const val ACTION_PREV = "com.brainguard.app.action.AMBIENT_PREV"
        const val ACTION_NEXT = "com.brainguard.app.action.AMBIENT_NEXT"
        const val ACTION_STOP = "com.brainguard.app.action.AMBIENT_STOP"
        private const val EXTRA_STARTED_AS_FG = "extra_started_as_fg"

        fun sync(context: Context, startIfPlaying: Boolean) {
            val intent = Intent(context, AmbientPlaybackService::class.java).apply {
                action = ACTION_SYNC
                putExtra(EXTRA_STARTED_AS_FG, startIfPlaying)
            }
            try {
                if (startIfPlaying) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Throwable) {
                intent.putExtra(EXTRA_STARTED_AS_FG, false)
                runCatching { context.startService(intent) }
            }
        }
    }
}

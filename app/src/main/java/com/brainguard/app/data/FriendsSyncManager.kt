package com.brainguard.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.brainguard.app.BrainGuardApp
import com.brainguard.app.MainActivity
import com.brainguard.app.R
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Always-on sync coordinator for Friends.
 * - Subscribes to Supabase Realtime WebSocket for instant friend requests, acceptances, and reel count changes.
 * - Runs a lightweight foreground poll safety net (6s without Realtime, 30s with Realtime) while app is resumed.
 * - Debounces local Room count changes and auto-pushes them immediately so friends see live numbers.
 * - Posts local Android notifications for brand-new incoming friend requests.
 */
class FriendsSyncManager(
    private val context: Context,
    private val app: BrainGuardApp
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gson = Gson()
    private val notifPrefs = context.getSharedPreferences(NOTIF_PREFS, Context.MODE_PRIVATE)

    private val wsClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // Required for persistent WebSockets
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private val refCounter = AtomicInteger(1)
    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var foregroundPollJob: Job? = null
    private var autoPushJob: Job? = null
    private var realtimePullJob: Job? = null
    private var reconnectAttempt = 0

    @Volatile
    private var realtimeConnected = false

    @Volatile
    private var onFriendsScreen = false

    private val _incomingRequestCount = MutableStateFlow(
        app.authStore.cachedDashboardFlow.value?.incomingRequests?.size ?: 0
    )
    val incomingRequestCount: StateFlow<Int> = _incomingRequestCount.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    init {
        createNotificationChannel()
    }

    fun setOnFriendsScreen(visible: Boolean) {
        onFriendsScreen = visible
        if (visible && app.authStore.getSession() != null && app.friendsClient.isConfigured) {
            triggerImmediateRefresh()
        }
    }

    fun startIfSignedIn() {
        val session = app.authStore.getSession()
        if (session == null || !app.friendsClient.isConfigured) {
            stop()
            return
        }
        FriendsSyncWorker.schedulePeriodic(context)
        connectWebSocket()
        ensureForegroundPolling()
        triggerImmediateRefresh()
    }

    fun onAppResumed() {
        if (app.authStore.getSession() != null && app.friendsClient.isConfigured) {
            connectWebSocket()
            ensureForegroundPolling()
            scheduleAutoPush(delayMs = 500L)
            triggerImmediateRefresh()
        }
    }

    fun onAppPaused() {
        foregroundPollJob?.cancel()
        foregroundPollJob = null
    }

    fun stop() {
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        foregroundPollJob?.cancel()
        foregroundPollJob = null
        autoPushJob?.cancel()
        autoPushJob = null
        realtimePullJob?.cancel()
        realtimePullJob = null
        realtimeConnected = false
        webSocket?.close(1000, "Signed out")
        webSocket = null
        _incomingRequestCount.value = 0
        _lastError.value = null
        notifPrefs.edit().clear().apply()
        FriendsSyncWorker.cancel(context)
    }

    fun clearError() {
        _lastError.value = null
    }

    fun scheduleAutoPush(delayMs: Long = 1_500L) {
        if (app.authStore.getSession() == null || !app.friendsClient.isConfigured) return
        autoPushJob?.cancel()
        autoPushJob = scope.launch {
            delay(delayMs)
            pushLocalStatsNow()
        }
    }

    fun triggerImmediateRefresh(pushFirst: Boolean = false) {
        if (app.authStore.getSession() == null || !app.friendsClient.isConfigured) return
        scope.launch {
            if (pushFirst) pushLocalStatsNow()
            pullDashboardNow()
        }
    }

    suspend fun pushLocalStatsNow(): Boolean {
        val session = app.authStore.getSession() ?: return false
        if (!app.friendsClient.isConfigured) return false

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
            freezesLeft = StreakCalculator.MAX_MONTHLY_FREEZES,
            lastRefillWeekEpochDay = StreakCalculator.monthStartOf(today).toEpochDay(),
            storedBestStreak = settings.bestStreak,
            today = today
        ).currentStreak

        return when (
            val res = app.friendsClient.pushDerivedStats(
                todayReels = todayReels,
                dailyLimit = settings.dailyLimit,
                currentStreak = streak,
                mood = mood,
                todayIsoDate = today.toString(),
                rows = rows
            )
        ) {
            is ApiResult.Success -> {
                _lastError.value = null
                true
            }
            is ApiResult.Error -> {
                // Silent background retry — never flash confusing sync warnings in the main UI
                android.util.Log.w("FriendsSync", "Background push skipped: ${res.message}")
                false
            }
        }
    }

    suspend fun pullDashboardNow(): Boolean {
        val session = app.authStore.getSession() ?: return false
        if (!app.friendsClient.isConfigured) return false
        val todayEpoch = LocalDate.now().toEpochDay()
        val myTodayReels = app.dao.getDay(todayEpoch)?.totalReels ?: 0

        return when (val res = app.friendsClient.fetchDashboard(myTodayReels)) {
            is ApiResult.Success -> {
                _lastError.value = null
                handleIncomingNotifications(res.data.incomingRequests, session.userId)
                _incomingRequestCount.value = res.data.incomingRequests.size
                true
            }
            is ApiResult.Error -> {
                android.util.Log.w("FriendsSync", "Background pull skipped: ${res.message}")
                false
            }
        }
    }

    private fun handleIncomingNotifications(incoming: List<PendingRequestData>, myUserId: String) {
        val key = "seen_incoming_$myUserId"
        val prevSeen = notifPrefs.getStringSet(key, emptySet()) ?: emptySet()
        val currentIds = incoming.map { it.profile.id }.toSet()

        // Notify only for brand-new requests when the user isn't already staring at the Friends tab
        val brandNew = incoming.filter { it.profile.id !in prevSeen }
        if (brandNew.isNotEmpty() && !onFriendsScreen) {
            brandNew.take(3).forEach { req ->
                val who = req.profile.displayName.ifBlank { "@${req.profile.username}" }
                showFriendRequestNotification(
                    notifId = req.profile.id.hashCode(),
                    title = "New friend request",
                    body = "$who wants to compare daily reels with you"
                )
            }
        }
        notifPrefs.edit().putStringSet(key, currentIds).apply()
    }

    private fun ensureForegroundPolling() {
        if (foregroundPollJob?.isActive == true) return
        foregroundPollJob = scope.launch {
            while (BrainGuardApp.isMainActivityResumed && app.authStore.getSession() != null) {
                val intervalMs = when {
                    onFriendsScreen && !realtimeConnected -> 5_000L
                    onFriendsScreen -> 15_000L
                    !realtimeConnected -> 15_000L
                    else -> 30_000L
                }
                delay(intervalMs)
                if (BrainGuardApp.isMainActivityResumed && app.authStore.getSession() != null) {
                    pullDashboardNow()
                }
            }
        }
    }

    private fun connectWebSocket() {
        if (webSocket != null) return
        val session = app.authStore.getSession() ?: return
        val baseUrl = com.brainguard.app.BuildConfig.SUPABASE_URL.trim().trimEnd('/')
        val anonKey = com.brainguard.app.BuildConfig.SUPABASE_ANON_KEY.trim()
        if (!baseUrl.startsWith("https://") || anonKey.isBlank()) return

        val wsUrl = baseUrl.replaceFirst("https://", "wss://") +
            "/realtime/v1/websocket?apikey=$anonKey&vsn=1.0.0"

        val req = Request.Builder().url(wsUrl).build()
        webSocket = wsClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                reconnectAttempt = 0
                val freshToken = app.authStore.getSession()?.accessToken ?: session.accessToken
                sendJoin(ws, freshToken)
                startHeartbeat(ws)
            }

            override fun onMessage(ws: WebSocket, text: String) {
                val obj = runCatching { gson.fromJson(text, JsonObject::class.java) }.getOrNull() ?: return
                val event = obj.get("event")?.asString.orEmpty()
                when (event) {
                    "phx_reply" -> {
                        val status = obj.getAsJsonObject("payload")?.get("status")?.asString
                        val topic = obj.get("topic")?.asString.orEmpty()
                        if (topic == REALTIME_TOPIC && status == "ok") {
                            realtimeConnected = true
                        }
                    }
                    "postgres_changes" -> {
                        // Any insert/update/delete on friendships, profiles, or daily_stats_sync refreshes instantly!
                        realtimePullJob?.cancel()
                        realtimePullJob = scope.launch {
                            delay(250L)
                            pullDashboardNow()
                        }
                    }
                }
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                onSocketDropped(ws)
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                onSocketDropped(ws)
            }
        })
    }

    private fun onSocketDropped(ws: WebSocket) {
        if (webSocket === ws) {
            webSocket = null
        }
        realtimeConnected = false
        heartbeatJob?.cancel()
        heartbeatJob = null
        if (app.authStore.getSession() == null) return

        reconnectJob?.cancel()
        val backoffMs = (3_000L * (1L shl reconnectAttempt.coerceAtMost(4))).coerceAtMost(30_000L)
        reconnectAttempt++
        reconnectJob = scope.launch {
            delay(backoffMs)
            connectWebSocket()
        }
    }

    private fun sendJoin(ws: WebSocket, accessToken: String) {
        val joinJson = """
            {
              "topic": "$REALTIME_TOPIC",
              "event": "phx_join",
              "payload": {
                "config": {
                  "postgres_changes": [
                    { "event": "*", "schema": "public", "table": "friendships" },
                    { "event": "*", "schema": "public", "table": "profiles" },
                    { "event": "*", "schema": "public", "table": "daily_stats_sync" }
                  ]
                },
                "access_token": "$accessToken"
              },
              "ref": "${refCounter.getAndIncrement()}"
            }
        """.trimIndent()
        ws.send(joinJson)
    }

    private fun startHeartbeat(ws: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (webSocket === ws && app.authStore.getSession() != null) {
                delay(25_000L)
                val hb = """{"topic":"phoenix","event":"heartbeat","payload":{},"ref":"${refCounter.getAndIncrement()}"}"""
                ws.send(hb)
                // Keep Realtime channel JWT fresh after token auto-refreshes
                app.authStore.getSession()?.accessToken?.let { fresh ->
                    val tokenMsg = """{"topic":"$REALTIME_TOPIC","event":"access_token","payload":{"access_token":"$fresh"},"ref":"${refCounter.getAndIncrement()}"}"""
                    ws.send(tokenMsg)
                }
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            FRIENDS_CHANNEL_ID,
            "Friends & Requests",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts you when a friend sends a request on Monk App"
        }
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(channel)
    }

    private fun showFriendRequestNotification(notifId: Int, title: String, body: String) {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_FRIENDS, true)
        }
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif = NotificationCompat.Builder(context, FRIENDS_CHANNEL_ID)
            .setSmallIcon(R.drawable.brain_pill_icon)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.notify(notifId, notif)
    }

    companion object {
        const val EXTRA_OPEN_FRIENDS = "open_friends_tab"
        private const val FRIENDS_CHANNEL_ID = "monk_friends"
        private const val NOTIF_PREFS = "monk_friends_notif"
        private const val REALTIME_TOPIC = "realtime:public:friends_sync"
    }
}

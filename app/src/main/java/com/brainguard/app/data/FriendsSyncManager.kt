package com.brainguard.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.brainguard.app.BrainGuardApp
import com.brainguard.app.BuildConfig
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

internal sealed interface SyncOutcome {
    data object Success : SyncOutcome
    data object SignedOut : SyncOutcome
    data class PermanentFailure(val code: Int, val message: String) : SyncOutcome
    data class TransientFailure(val code: Int, val message: String) : SyncOutcome
}

/**
 * Battery-aware sync coordinator for Friends.
 * - Opens a private Realtime Broadcast WebSocket (`realtime:user:<uid>:friends`) ONLY while
 *   the app is foregrounded and the Friends tab is visible (with a 5s close debounce).
 * - Disables foreground REST polling while Realtime is connected and on non-Friends tabs;
 *   falls back to 30s polling only on the Friends tab when the WebSocket is disconnected.
 * - Uses 55s Phoenix heartbeats without overlapping OkHttp pings and sends access_token
 *   frames only when the JWT actually changes.
 * - Dirty-gates local stat pushes so unchanged zero-reel days incur zero network wakeups.
 */
class FriendsSyncManager(
    private val context: Context,
    private val app: BrainGuardApp
) {
    private data class SyncPayloadSignature(
        val userId: String,
        val todayDate: String,
        val todayReels: Int,
        val dailyLimit: Int,
        val currentStreak: Int,
        val mood: BrainMood,
        val sharePlatformBreakdown: Boolean,
        val platformCounts: Map<String, Int>
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gson = Gson()
    private val notifPrefs = context.getSharedPreferences(NOTIF_PREFS, Context.MODE_PRIVATE)

    // Share the app-wide OkHttp connection/thread pool and omit pingInterval so overlapping
    // pings never keep the cellular LTE modem trapped in RRC_CONNECTED.
    private val wsClient: OkHttpClient by lazy {
        app.baseHttpClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS) // Required for persistent WebSockets
            .build()
    }

    private val refCounter = AtomicInteger(1)
    private val wsLock = Any()
    private var webSocket: WebSocket? = null
    private var activeTopic: String? = null
    private var activeJoinRef: String? = null
    private var lastSentAccessToken: String? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var wsCloseDebounceJob: Job? = null
    private var foregroundPollJob: Job? = null
    private var autoPushJob: Job? = null
    private var realtimePullJob: Job? = null
    private var reconnectAttempt = 0

    @Volatile
    private var isAppInForeground = false

    @Volatile
    private var realtimeConnected = false

    @Volatile
    private var onFriendsScreen = false

    @Volatile
    private var lastPushSignature: SyncPayloadSignature? = null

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
        if (visible) {
            val shouldConnect = synchronized(wsLock) {
                onFriendsScreen = true
                wsCloseDebounceJob?.cancel()
                wsCloseDebounceJob = null
                isAppInForeground && BrainGuardApp.isMainActivityResumed
            }
            if (app.authStore.getSession() != null && app.friendsClient.isConfigured) {
                if (shouldConnect) {
                    connectWebSocket()
                    ensureForegroundPolling()
                }
                triggerImmediateRefresh()
            }
        } else {
            synchronized(wsLock) {
                onFriendsScreen = false
                foregroundPollJob?.cancel()
                foregroundPollJob = null
                wsCloseDebounceJob?.cancel()
                wsCloseDebounceJob = scope.launch {
                    delay(WS_CLOSE_DEBOUNCE_MS)
                    closeWebSocketIfOffFriendsTab()
                }
            }
        }
    }

    fun startIfSignedIn() {
        val session = app.authStore.getSession()
        if (session == null || !app.friendsClient.isConfigured) {
            stop()
            return
        }
        FriendsSyncWorker.schedulePeriodic(context)
        val shouldConnect = synchronized(wsLock) {
            if (BrainGuardApp.isMainActivityResumed) {
                isAppInForeground = true
            }
            isAppInForeground && BrainGuardApp.isMainActivityResumed && onFriendsScreen
        }
        if (shouldConnect) {
            connectWebSocket()
            ensureForegroundPolling()
        }
        triggerImmediateRefresh()
    }

    fun onAppResumed() {
        val shouldConnect = synchronized(wsLock) {
            isAppInForeground = true
            reconnectJob?.cancel()
            reconnectJob = null
            if (onFriendsScreen) {
                wsCloseDebounceJob?.cancel()
                wsCloseDebounceJob = null
            }
            onFriendsScreen
        }
        if (app.authStore.getSession() != null && app.friendsClient.isConfigured) {
            scheduleAutoPush(delayMs = 500L)
            if (shouldConnect) {
                connectWebSocket()
                ensureForegroundPolling()
                triggerImmediateRefresh()
            }
        }
    }

    fun onAppPaused() {
        val wsToClose = synchronized(wsLock) {
            isAppInForeground = false
            resetSocketStateLocked()
        }
        wsToClose?.close(1000, "App backgrounded")
    }

    fun stop() {
        val wsToClose = synchronized(wsLock) {
            autoPushJob?.cancel()
            autoPushJob = null
            resetSocketStateLocked()
        }
        wsToClose?.close(1000, "Signed out")
        lastPushSignature = null
        _incomingRequestCount.value = 0
        _lastError.value = null
        notifPrefs.edit().clear().apply()
        FriendsSyncWorker.cancel(context)
    }

    private fun closeWebSocketIfOffFriendsTab() {
        val wsToClose = synchronized(wsLock) {
            if (onFriendsScreen) return
            resetSocketStateLocked()
        }
        wsToClose?.close(1000, "Left Friends tab")
    }

    private fun resetSocketStateLocked(): WebSocket? {
        reconnectAttempt = 0
        wsCloseDebounceJob?.cancel()
        wsCloseDebounceJob = null
        foregroundPollJob?.cancel()
        foregroundPollJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        realtimePullJob?.cancel()
        realtimePullJob = null
        realtimeConnected = false
        activeTopic = null
        activeJoinRef = null
        lastSentAccessToken = null
        val current = webSocket
        webSocket = null
        return current
    }

    fun clearError() {
        _lastError.value = null
    }

    fun scheduleAutoPush(delayMs: Long = 1_500L) {
        if (app.authStore.getSession() == null || !app.friendsClient.isConfigured) return
        autoPushJob?.cancel()
        autoPushJob = scope.launch {
            delay(delayMs)
            pushLocalStatsNow(force = false)
        }
    }

    fun triggerImmediateRefresh(pushFirst: Boolean = false) {
        if (app.authStore.getSession() == null || !app.friendsClient.isConfigured) return
        scope.launch {
            if (pushFirst) pushLocalStatsNow(force = true)
            pullDashboardNow()
        }
    }

    suspend fun pushLocalStatsNow(force: Boolean = false): Boolean =
        pushLocalStatsResult(force = force) is SyncOutcome.Success

    internal suspend fun pushLocalStatsResult(force: Boolean = false): SyncOutcome {
        val session = app.authStore.getSession() ?: return SyncOutcome.SignedOut
        if (!app.friendsClient.isConfigured) return SyncOutcome.SignedOut

        val settings = app.prefs.settingsFlow.first()
        val today = LocalDate.now()
        val todayIso = today.toString()
        val allDays = app.dao.getAllDays()
        val fromEpoch = today.minusDays(6).toEpochDay()
        val toEpoch = today.toEpochDay()
        val weekPlatforms = app.dao.getPlatformCountsInRange(fromEpoch, toEpoch)
            .groupBy { it.epochDay }

        val shareBreakdown = session.profile.sharePlatformBreakdown
        val daysByEpoch = allDays.associateBy { it.epochDay }
        val todayPlats = weekPlatforms[toEpoch].orEmpty().associate { it.platformKey to it.count }
        val normalizedTodayPlats = if (shareBreakdown) {
            TrackedPlatform.entries.associate { platform ->
                platform.key to (todayPlats[platform.key] ?: 0)
            }
        } else {
            emptyMap()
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

        val signature = SyncPayloadSignature(
            userId = session.userId,
            todayDate = todayIso,
            todayReels = todayReels,
            dailyLimit = settings.dailyLimit,
            currentStreak = streak,
            mood = mood,
            sharePlatformBreakdown = shareBreakdown,
            platformCounts = normalizedTodayPlats
        )
        if (!force && signature == lastPushSignature) {
            return SyncOutcome.Success
        }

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

        return when (
            val res = app.friendsClient.pushDerivedStats(
                todayReels = todayReels,
                dailyLimit = settings.dailyLimit,
                currentStreak = streak,
                mood = mood,
                todayIsoDate = todayIso,
                rows = rows
            )
        ) {
            is ApiResult.Success -> {
                lastPushSignature = signature
                _lastError.value = null
                SyncOutcome.Success
            }
            is ApiResult.Error -> {
                android.util.Log.w("FriendsSync", "Background push skipped (${res.code}): ${res.message}")
                classifyError(res)
            }
        }
    }

    suspend fun pullDashboardNow(): Boolean = pullDashboardResult() is SyncOutcome.Success

    internal suspend fun pullDashboardResult(): SyncOutcome {
        val session = app.authStore.getSession() ?: return SyncOutcome.SignedOut
        if (!app.friendsClient.isConfigured) return SyncOutcome.SignedOut
        val todayEpoch = LocalDate.now().toEpochDay()
        val myTodayReels = app.dao.getDay(todayEpoch)?.totalReels ?: 0

        return when (val res = app.friendsClient.fetchDashboard(myTodayReels)) {
            is ApiResult.Success -> {
                _lastError.value = null
                handleIncomingNotifications(res.data.incomingRequests, session.userId)
                _incomingRequestCount.value = res.data.incomingRequests.size
                SyncOutcome.Success
            }
            is ApiResult.Error -> {
                android.util.Log.w("FriendsSync", "Background pull skipped (${res.code}): ${res.message}")
                classifyError(res)
            }
        }
    }

    private fun classifyError(err: ApiResult.Error): SyncOutcome = when (err.code) {
        401, 403, 404 -> SyncOutcome.PermanentFailure(err.code, err.message)
        else -> SyncOutcome.TransientFailure(err.code, err.message)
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
        synchronized(wsLock) {
            if (!shouldPollFallbackLocked()) {
                foregroundPollJob?.cancel()
                foregroundPollJob = null
                return
            }
            if (foregroundPollJob?.isActive == true) return
            foregroundPollJob = scope.launch {
                while (shouldPollFallback()) {
                    delay(FALLBACK_POLL_INTERVAL_MS)
                    if (shouldPollFallback()) {
                        pullDashboardNow()
                    }
                }
            }
        }
    }

    private fun shouldPollFallback(): Boolean = synchronized(wsLock) { shouldPollFallbackLocked() }

    private fun shouldPollFallbackLocked(): Boolean =
        isAppInForeground &&
            BrainGuardApp.isMainActivityResumed &&
            onFriendsScreen &&
            !realtimeConnected &&
            app.authStore.getSession() != null

    private fun shouldKeepSocketOpenLocked(): Boolean =
        isAppInForeground &&
            BrainGuardApp.isMainActivityResumed &&
            onFriendsScreen &&
            app.authStore.getSession() != null &&
            app.friendsClient.isConfigured

    private fun isActiveSocket(ws: WebSocket): Boolean = synchronized(wsLock) {
        webSocket === ws && isAppInForeground && BrainGuardApp.isMainActivityResumed
    }

    private fun privateTopicFor(userId: String): String =
        "realtime:user:${userId.lowercase()}:friends"

    private fun connectWebSocket() {
        val session = app.authStore.getSession() ?: return
        val baseUrl = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
        val anonKey = BuildConfig.SUPABASE_ANON_KEY.trim()
        if (!baseUrl.startsWith("https://") || anonKey.isBlank()) return

        val topic = privateTopicFor(session.userId)
        val wsUrl = baseUrl.replaceFirst("https://", "wss://") +
            "/realtime/v1/websocket?apikey=$anonKey&vsn=1.0.0"
        val req = Request.Builder().url(wsUrl).build()

        val staleSocketToClose: WebSocket?
        synchronized(wsLock) {
            if (!shouldKeepSocketOpenLocked()) return
            if (webSocket != null && activeTopic == topic) return
            staleSocketToClose = if (webSocket != null) {
                resetSocketStateLocked()
            } else {
                null
            }
            activeTopic = topic

            webSocket = wsClient.newWebSocket(req, object : WebSocketListener() {
                override fun onOpen(ws: WebSocket, response: Response) {
                    val token = synchronized(wsLock) {
                        if (webSocket !== ws || !isAppInForeground || !BrainGuardApp.isMainActivityResumed) {
                            return@synchronized null
                        }
                        reconnectAttempt = 0
                        app.authStore.getSession()?.accessToken ?: session.accessToken
                    }
                    if (token == null) {
                        ws.close(1000, "Stale socket")
                        return
                    }
                    sendJoin(ws, topic, token)
                    startHeartbeat(ws)
                }

                override fun onMessage(ws: WebSocket, text: String) {
                    if (!isActiveSocket(ws)) return
                    val obj = runCatching { gson.fromJson(text, JsonObject::class.java) }.getOrNull() ?: return
                    val event = obj.get("event")?.asString.orEmpty()
                    val msgTopic = obj.get("topic")?.asString.orEmpty()
                    when (event) {
                        "phx_reply" -> {
                            val status = obj.getAsJsonObject("payload")?.get("status")?.asString
                            synchronized(wsLock) {
                                if (webSocket === ws &&
                                    isAppInForeground &&
                                    BrainGuardApp.isMainActivityResumed &&
                                    msgTopic == activeTopic &&
                                    status == "ok"
                                ) {
                                    realtimeConnected = true
                                    foregroundPollJob?.cancel()
                                    foregroundPollJob = null
                                }
                            }
                        }
                        "broadcast" -> {
                            synchronized(wsLock) {
                                if (webSocket !== ws ||
                                    !isAppInForeground ||
                                    !BrainGuardApp.isMainActivityResumed ||
                                    msgTopic != activeTopic
                                ) {
                                    return
                                }
                                realtimePullJob?.cancel()
                                realtimePullJob = scope.launch {
                                    delay(250L)
                                    pullDashboardNow()
                                }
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
        staleSocketToClose?.close(1000, "Account switched")
    }

    private fun onSocketDropped(ws: WebSocket) {
        val shouldReconnect = synchronized(wsLock) {
            if (webSocket !== ws) return
            webSocket = null
            realtimeConnected = false
            activeTopic = null
            activeJoinRef = null
            lastSentAccessToken = null
            heartbeatJob?.cancel()
            heartbeatJob = null
            if (!shouldKeepSocketOpenLocked()) {
                reconnectJob?.cancel()
                reconnectJob = null
                return
            }

            reconnectJob?.cancel()
            val backoffMs = (3_000L * (1L shl reconnectAttempt.coerceAtMost(4))).coerceAtMost(30_000L)
            reconnectAttempt++
            reconnectJob = scope.launch {
                delay(backoffMs)
                connectWebSocket()
            }
            true
        }
        if (shouldReconnect) {
            ensureForegroundPolling()
        }
    }

    private fun sendJoin(ws: WebSocket, topic: String, accessToken: String) {
        val joinRef = refCounter.getAndIncrement().toString()
        val broadcastConfig = JsonObject().apply {
            addProperty("self", false)
            addProperty("ack", false)
        }
        val configObj = JsonObject().apply {
            add("broadcast", broadcastConfig)
            addProperty("private", true)
        }
        val payloadObj = JsonObject().apply {
            add("config", configObj)
            addProperty("access_token", accessToken)
        }
        val joinObj = JsonObject().apply {
            addProperty("topic", topic)
            addProperty("event", "phx_join")
            add("payload", payloadObj)
            addProperty("ref", joinRef)
            addProperty("join_ref", joinRef)
        }
        synchronized(wsLock) {
            if (webSocket === ws) {
                activeTopic = topic
                activeJoinRef = joinRef
                lastSentAccessToken = accessToken
            }
        }
        ws.send(gson.toJson(joinObj))
    }

    private fun startHeartbeat(ws: WebSocket) {
        synchronized(wsLock) {
            if (webSocket !== ws || !isAppInForeground || !BrainGuardApp.isMainActivityResumed) return
            heartbeatJob?.cancel()
            heartbeatJob = scope.launch {
                while (isActiveSocket(ws) && app.authStore.getSession() != null) {
                    delay(HEARTBEAT_INTERVAL_MS)
                    if (!isActiveSocket(ws) || app.authStore.getSession() == null) break
                    val hbObj = JsonObject().apply {
                        addProperty("topic", "phoenix")
                        addProperty("event", "heartbeat")
                        add("payload", JsonObject())
                        addProperty("ref", refCounter.getAndIncrement().toString())
                    }
                    if (!ws.send(gson.toJson(hbObj))) break

                    // Send access_token control frame ONLY when the JWT actually changed.
                    val freshToken = app.authStore.getSession()?.accessToken
                    val tokenFrame = synchronized(wsLock) {
                        val topic = activeTopic
                        val joinRef = activeJoinRef
                        if (webSocket === ws &&
                            topic != null &&
                            !freshToken.isNullOrBlank() &&
                            freshToken != lastSentAccessToken
                        ) {
                            lastSentAccessToken = freshToken
                            Triple(topic, joinRef, freshToken)
                        } else {
                            null
                        }
                    }
                    if (tokenFrame != null) {
                        val (topic, joinRef, token) = tokenFrame
                        val tokenObj = JsonObject().apply {
                            addProperty("topic", topic)
                            addProperty("event", "access_token")
                            add("payload", JsonObject().apply { addProperty("access_token", token) })
                            addProperty("ref", refCounter.getAndIncrement().toString())
                            if (joinRef != null) addProperty("join_ref", joinRef)
                        }
                        ws.send(gson.toJson(tokenObj))
                    }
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
            description = "Alerts you when a friend sends a request on NekoNap"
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
        private const val HEARTBEAT_INTERVAL_MS = 55_000L
        private const val FALLBACK_POLL_INTERVAL_MS = 30_000L
        private const val WS_CLOSE_DEBOUNCE_MS = 5_000L
    }
}

package com.brainguard.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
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
 * - Uses 25s Phoenix heartbeats without overlapping OkHttp pings, resolves a fresh JWT
 *   before phx_join, and sends access_token frames only when the JWT changes.
 * - Dirty-gates local stat pushes with a 12h keep-alive override and yesterday catch-up.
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
    private var wsConnectJob: Job? = null
    private var startJob: Job? = null
    private var resumeJob: Job? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var wsCloseDebounceJob: Job? = null
    private var foregroundPollJob: Job? = null
    private var autoPushJob: Job? = null
    private var realtimePullJob: Job? = null
    private var reconnectAttempt = 0

    private val connectivityManager: ConnectivityManager? by lazy {
        context.getSystemService(ConnectivityManager::class.java)
    }

    @Volatile
    private var hasValidatedNetwork = true

    // Guarded by wsLock to prevent double-unregister crashes
    private var networkCallbackRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            onNetworkValidatedChanged(checkCapabilitiesValidated(network))
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val validated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            onNetworkValidatedChanged(validated)
        }

        override fun onLost(network: Network) {
            onNetworkValidatedChanged(checkCurrentValidatedNetwork())
        }
    }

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
            synchronized(wsLock) {
                onFriendsScreen = true
                wsCloseDebounceJob?.cancel()
                wsCloseDebounceJob = null
            }
            if (app.friendsClient.isConfigured) {
                scope.launch {
                    app.authStore.awaitLoaded()
                    if (app.authStore.getSession() == null) return@launch
                    val (stillOnFriends, connectNow) = synchronized(wsLock) {
                        onFriendsScreen to (
                            onFriendsScreen && isAppInForeground && BrainGuardApp.isMainActivityResumed
                            )
                    }
                    if (!stillOnFriends) return@launch
                    if (connectNow) {
                        connectWebSocket()
                        ensureForegroundPolling()
                    }
                    pullDashboardNow()
                }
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
        synchronized(wsLock) {
            startJob?.cancel()
            startJob = scope.launch {
                app.authStore.awaitLoaded()
                val session = app.authStore.getSession()
                if (session == null || !app.friendsClient.isConfigured) {
                    stopInternal(cancelStartJob = false)
                    return@launch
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
                pullDashboardNow()
            }
        }
    }

    fun onAppResumed() {
        synchronized(wsLock) {
            isAppInForeground = true
            reconnectJob?.cancel()
            reconnectJob = null
            if (onFriendsScreen) {
                wsCloseDebounceJob?.cancel()
                wsCloseDebounceJob = null
            }
            resumeJob?.cancel()
            resumeJob = scope.launch {
                app.authStore.awaitLoaded()
                if (app.authStore.getSession() != null && app.friendsClient.isConfigured) {
                    scheduleAutoPush(delayMs = 500L)
                    val connectNow = synchronized(wsLock) {
                        isAppInForeground && BrainGuardApp.isMainActivityResumed && onFriendsScreen
                    }
                    if (connectNow) {
                        connectWebSocket()
                        ensureForegroundPolling()
                        pullDashboardNow()
                    }
                }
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
        stopInternal(cancelStartJob = true)
    }

    private fun stopInternal(cancelStartJob: Boolean) {
        val wsToClose = synchronized(wsLock) {
            if (cancelStartJob) {
                startJob?.cancel()
                startJob = null
            }
            resumeJob?.cancel()
            resumeJob = null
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

    private fun resetSocketStateLocked(cancelConnectJob: Boolean = true): WebSocket? {
        reconnectAttempt = 0
        unregisterNetworkCallbackLocked()
        if (cancelConnectJob) {
            wsConnectJob?.cancel()
            wsConnectJob = null
        }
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

    private fun checkCurrentValidatedNetwork(): Boolean {
        val cm = connectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        return checkCapabilitiesValidated(network)
    }

    private fun checkCapabilitiesValidated(network: Network): Boolean {
        val cm = connectivityManager ?: return true
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun registerNetworkCallbackLocked() {
        if (networkCallbackRegistered) return
        val cm = connectivityManager ?: return
        hasValidatedNetwork = checkCurrentValidatedNetwork()
        runCatching {
            cm.registerDefaultNetworkCallback(networkCallback)
            networkCallbackRegistered = true
        }.onFailure { err ->
            android.util.Log.w("FriendsSync", "Failed to register network callback: ${err.message}")
        }
    }

    private fun unregisterNetworkCallbackLocked() {
        if (!networkCallbackRegistered) return
        networkCallbackRegistered = false
        val cm = connectivityManager ?: return
        runCatching {
            cm.unregisterNetworkCallback(networkCallback)
        }.onFailure { err ->
            android.util.Log.w("FriendsSync", "Failed to unregister network callback: ${err.message}")
        }
    }

    private fun onNetworkValidatedChanged(validated: Boolean) {
        val shouldReconnectNow = synchronized(wsLock) {
            val wasValidated = hasValidatedNetwork
            hasValidatedNetwork = validated
            val activeOnFriends = isAppInForeground &&
                BrainGuardApp.isMainActivityResumed &&
                onFriendsScreen &&
                app.authStore.getSession() != null &&
                app.friendsClient.isConfigured
            if (validated) {
                if (!wasValidated && activeOnFriends) {
                    reconnectAttempt = 0
                    reconnectJob?.cancel()
                    reconnectJob = null
                    true
                } else {
                    false
                }
            } else {
                reconnectJob?.cancel()
                reconnectJob = null
                foregroundPollJob?.cancel()
                foregroundPollJob = null
                false
            }
        }
        if (shouldReconnectNow) {
            connectWebSocket()
            ensureForegroundPolling()
            scope.launch {
                pullDashboardNow()
            }
        }
    }

    fun clearError() {
        _lastError.value = null
    }

    fun scheduleAutoPush(delayMs: Long = 1_500L) {
        if (!app.friendsClient.isConfigured) return
        autoPushJob?.cancel()
        autoPushJob = scope.launch {
            app.authStore.awaitLoaded()
            if (app.authStore.getSession() == null) return@launch
            delay(delayMs)
            pushLocalStatsNow(force = false)
        }
    }

    fun triggerImmediateRefresh(pushFirst: Boolean = false) {
        if (!app.friendsClient.isConfigured) return
        scope.launch {
            app.authStore.awaitLoaded()
            if (app.authStore.getSession() == null) return@launch
            if (pushFirst) pushLocalStatsNow(force = true)
            pullDashboardNow()
        }
    }

    suspend fun pushLocalStatsNow(force: Boolean = false): Boolean =
        pushLocalStatsResult(force = force) is SyncOutcome.Success

    internal suspend fun pushLocalStatsResult(force: Boolean = false): SyncOutcome {
        app.authStore.awaitLoaded()
        val session = app.authStore.getSession() ?: return SyncOutcome.SignedOut
        if (!app.friendsClient.isConfigured) return SyncOutcome.SignedOut

        val settings = app.prefs.settingsFlow.first()
        val today = LocalDate.now()
        val todayIso = today.toString()
        val yesterday = today.minusDays(1)
        val yesterdayEpoch = yesterday.toEpochDay()
        val yesterdayIso = yesterday.toString()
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

        val nowMillis = System.currentTimeMillis()
        val lastSuccessfulPushMillis = readLastSuccessfulPushMillis(session.userId)
        val keepAliveDue = lastSuccessfulPushMillis <= 0L ||
            nowMillis - lastSuccessfulPushMillis >= KEEP_ALIVE_PUSH_INTERVAL_MS
        val shouldPushToday = force || keepAliveDue || signature != lastPushSignature

        val syncedDays = readSyncedDayCounts(session.userId)
        val yesterdayReels = daysByEpoch[yesterdayEpoch]?.totalReels ?: 0
        val needsYesterdayCatchUp = yesterdayReels > 0 && syncedDays[yesterdayEpoch] != yesterdayReels

        if (!needsYesterdayCatchUp && !shouldPushToday) {
            return SyncOutcome.Success
        }

        if (needsYesterdayCatchUp) {
            val yesterdayStat = daysByEpoch[yesterdayEpoch]
            val yesterdayLimit = yesterdayStat?.dailyLimitSnapshot ?: settings.dailyLimit
            val yesterdayMood = BrainMood.forCount(yesterdayReels, yesterdayLimit)
            val yesterdayPlats = weekPlatforms[yesterdayEpoch].orEmpty().associate { it.platformKey to it.count }
            val yesterdayRow = FriendDailyStat(
                userId = session.userId,
                statDate = yesterdayIso,
                totalReels = yesterdayReels,
                dailyLimit = yesterdayLimit,
                igReels = if (shareBreakdown) yesterdayPlats[TrackedPlatform.INSTAGRAM.key] ?: 0 else null,
                ytReels = if (shareBreakdown) yesterdayPlats[TrackedPlatform.YOUTUBE.key] ?: 0 else null,
                fbReels = if (shareBreakdown) yesterdayPlats[TrackedPlatform.FACEBOOK.key] ?: 0 else null,
                snapReels = if (shareBreakdown) yesterdayPlats[TrackedPlatform.SNAPCHAT.key] ?: 0 else null,
                tiktokReels = if (shareBreakdown) yesterdayPlats[TrackedPlatform.TIKTOK.key] ?: 0 else null
            )
            when (
                val ydayRes = app.friendsClient.pushDerivedStats(
                    todayReels = yesterdayReels,
                    dailyLimit = yesterdayLimit,
                    currentStreak = streak,
                    mood = yesterdayMood,
                    todayIsoDate = yesterdayIso,
                    rows = listOf(yesterdayRow)
                )
            ) {
                is ApiResult.Success -> {
                    syncedDays[yesterdayEpoch] = yesterdayReels
                    persistPushState(session.userId, syncedDays, toEpoch, pushMillis = null)
                    _lastError.value = null
                }
                is ApiResult.Error -> {
                    android.util.Log.w(
                        "FriendsSync",
                        "Yesterday catch-up push skipped (${ydayRes.code}): ${ydayRes.message}"
                    )
                    if (ydayRes.code == 401 || ydayRes.code == 403 || !shouldPushToday) {
                        return classifyError(ydayRes)
                    }
                    // Continue pushing today's row so server/local timezone offset on yesterday
                    // cannot block today's keep-alive update.
                }
            }
        }

        if (!shouldPushToday) {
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
                syncedDays[toEpoch] = todayReels
                persistPushState(
                    userId = session.userId,
                    syncedDays = syncedDays,
                    todayEpoch = toEpoch,
                    pushMillis = System.currentTimeMillis()
                )
                _lastError.value = null
                SyncOutcome.Success
            }
            is ApiResult.Error -> {
                android.util.Log.w("FriendsSync", "Background push skipped (${res.code}): ${res.message}")
                classifyError(res)
            }
        }
    }

    private fun readLastSuccessfulPushMillis(userId: String): Long {
        if (notifPrefs.getString(KEY_LAST_PUSH_USER_ID, null) != userId) {
            return 0L
        }
        return notifPrefs.getLong(KEY_LAST_PUSH_MS, 0L)
    }

    private fun readSyncedDayCounts(userId: String): MutableMap<Long, Int> {
        if (notifPrefs.getString(KEY_LAST_PUSH_USER_ID, null) != userId) {
            return mutableMapOf()
        }
        val raw = notifPrefs.getString(KEY_LAST_SYNCED_DAYS, null) ?: return mutableMapOf()
        val result = mutableMapOf<Long, Int>()
        runCatching {
            val obj = gson.fromJson(raw, JsonObject::class.java) ?: return@runCatching
            obj.entrySet().forEach { (key, value) ->
                val epoch = key.toLongOrNull() ?: return@forEach
                if (value.isJsonPrimitive && value.asJsonPrimitive.isNumber) {
                    result[epoch] = value.asInt
                }
            }
        }
        return result
    }

    private fun persistPushState(
        userId: String,
        syncedDays: Map<Long, Int>,
        todayEpoch: Long,
        pushMillis: Long?
    ) {
        val minEpoch = todayEpoch - SYNCED_DAYS_RETENTION
        val json = JsonObject()
        syncedDays.entries
            .filter { it.key >= minEpoch }
            .sortedBy { it.key }
            .forEach { (epoch, count) ->
                json.addProperty(epoch.toString(), count)
            }
        val editor = notifPrefs.edit()
        val previousUser = notifPrefs.getString(KEY_LAST_PUSH_USER_ID, null)
        editor.putString(KEY_LAST_PUSH_USER_ID, userId)
        editor.putString(KEY_LAST_SYNCED_DAYS, json.toString())
        if (pushMillis != null) {
            editor.putLong(KEY_LAST_PUSH_MS, pushMillis)
        } else if (previousUser != userId) {
            editor.putLong(KEY_LAST_PUSH_MS, 0L)
        }
        editor.apply()
    }

    suspend fun pullDashboardNow(): Boolean = pullDashboardResult() is SyncOutcome.Success

    internal suspend fun pullDashboardResult(): SyncOutcome {
        app.authStore.awaitLoaded()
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
                        val online = checkCurrentValidatedNetwork()
                        if (online) {
                            pullDashboardNow()
                        } else {
                            onNetworkValidatedChanged(false)
                        }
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
            hasValidatedNetwork &&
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
        val baseUrl = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
        val anonKey = BuildConfig.SUPABASE_ANON_KEY.trim()
        if (!baseUrl.startsWith("https://") || anonKey.isBlank()) return

        synchronized(wsLock) {
            if (!shouldKeepSocketOpenLocked()) return
            registerNetworkCallbackLocked()
            if (!hasValidatedNetwork) return
            if (webSocket != null || wsConnectJob?.isActive == true) return
            wsConnectJob = scope.launch {
                val selfJob = kotlin.coroutines.coroutineContext[Job]
                try {
                    val session = app.friendsClient.validSession() ?: return@launch
                    val topic = privateTopicFor(session.userId)
                    val wsUrl = baseUrl.replaceFirst("https://", "wss://") +
                        "/realtime/v1/websocket?apikey=$anonKey&vsn=1.0.0"
                    val req = Request.Builder().url(wsUrl).build()

                    val staleSocketToClose: WebSocket?
                    synchronized(wsLock) {
                        if (!shouldKeepSocketOpenLocked()) return@launch
                        if (webSocket != null && activeTopic == topic) return@launch
                        staleSocketToClose = if (webSocket != null) {
                            resetSocketStateLocked(cancelConnectJob = false)
                        } else {
                            null
                        }
                        registerNetworkCallbackLocked()
                        if (!hasValidatedNetwork) return@launch
                        activeTopic = topic

                        webSocket = wsClient.newWebSocket(req, object : WebSocketListener() {
                            override fun onOpen(ws: WebSocket, response: Response) {
                                val token = synchronized(wsLock) {
                                    if (webSocket !== ws || !isAppInForeground || !BrainGuardApp.isMainActivityResumed) {
                                        return@synchronized null
                                    }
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
                                        var handleAuthError = false
                                        synchronized(wsLock) {
                                            if (webSocket === ws &&
                                                isAppInForeground &&
                                                BrainGuardApp.isMainActivityResumed &&
                                                msgTopic == activeTopic
                                            ) {
                                                when (status) {
                                                    "ok" -> {
                                                        reconnectAttempt = 0
                                                        realtimeConnected = true
                                                        foregroundPollJob?.cancel()
                                                        foregroundPollJob = null
                                                    }
                                                    "error" -> {
                                                        handleAuthError = true
                                                    }
                                                }
                                            }
                                        }
                                        if (handleAuthError) {
                                            onChannelAuthError(ws)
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
                } finally {
                    synchronized(wsLock) {
                        if (wsConnectJob === selfJob) {
                            wsConnectJob = null
                        }
                    }
                }
            }
        }
    }

    private fun onChannelAuthError(ws: WebSocket) {
        val networkOnline = checkCurrentValidatedNetwork()
        var shouldClose = false
        var shouldPoll = false
        synchronized(wsLock) {
            if (webSocket !== ws || !isAppInForeground || !BrainGuardApp.isMainActivityResumed) {
                return
            }
            val usedRefresh = app.authStore.getSession()?.refreshToken
            webSocket = null
            realtimeConnected = false
            activeTopic = null
            activeJoinRef = null
            lastSentAccessToken = null
            heartbeatJob?.cancel()
            heartbeatJob = null
            shouldClose = true
            hasValidatedNetwork = networkOnline
            if (!shouldKeepSocketOpenLocked() || !networkOnline) {
                reconnectJob?.cancel()
                reconnectJob = null
                if (!networkOnline) {
                    foregroundPollJob?.cancel()
                    foregroundPollJob = null
                }
            } else {
                reconnectJob?.cancel()
                val backoffMs = (3_000L * (1L shl reconnectAttempt.coerceAtMost(4))).coerceAtMost(30_000L)
                reconnectAttempt++
                reconnectJob = scope.launch {
                    delay(backoffMs)
                    app.friendsClient.forceRefreshSession(usedRefresh)
                    connectWebSocket()
                }
                shouldPoll = true
            }
        }
        if (shouldClose) {
            ws.close(1000, "Channel auth error")
        }
        if (shouldPoll) {
            ensureForegroundPolling()
        }
    }

    private fun onSocketDropped(ws: WebSocket) {
        val networkOnline = checkCurrentValidatedNetwork()
        val shouldPoll = synchronized(wsLock) {
            if (webSocket !== ws) return
            webSocket = null
            realtimeConnected = false
            activeTopic = null
            activeJoinRef = null
            lastSentAccessToken = null
            heartbeatJob?.cancel()
            heartbeatJob = null
            hasValidatedNetwork = networkOnline
            if (!shouldKeepSocketOpenLocked() || !networkOnline) {
                reconnectJob?.cancel()
                reconnectJob = null
                if (!networkOnline) {
                    foregroundPollJob?.cancel()
                    foregroundPollJob = null
                }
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
        if (shouldPoll) {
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

                    // Proactively rotate the JWT before channel expiry so the in-band
                    // access_token frame updates the live channel without dropping it.
                    val currentSession = app.authStore.getSession() ?: break
                    val nowSec = System.currentTimeMillis() / 1000L
                    val freshToken = if (
                        currentSession.expiresAtSec > 0L &&
                        currentSession.expiresAtSec - SupabaseFriendsClient.EXPIRY_SKEW_SECONDS <= nowSec
                    ) {
                        app.friendsClient.validSession()?.accessToken
                            ?: app.authStore.getSession()?.accessToken
                    } else {
                        currentSession.accessToken
                    }

                    // Send access_token control frame ONLY when the JWT actually changed.
                    val tokenFrame = synchronized(wsLock) {
                        val topic = activeTopic
                        val joinRef = activeJoinRef
                        if (webSocket === ws &&
                            isAppInForeground &&
                            BrainGuardApp.isMainActivityResumed &&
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
            .setSmallIcon(R.drawable.ic_stat_nekonap)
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
        private const val KEY_LAST_PUSH_USER_ID = "last_push_user_id"
        private const val KEY_LAST_PUSH_MS = "last_successful_push_ms"
        private const val KEY_LAST_SYNCED_DAYS = "last_synced_day_counts"
        private const val SYNCED_DAYS_RETENTION = 14L
        internal const val KEEP_ALIVE_PUSH_INTERVAL_MS = 12L * 3_600_000L
        private const val HEARTBEAT_INTERVAL_MS = 25_000L
        private const val FALLBACK_POLL_INTERVAL_MS = 30_000L
        private const val WS_CLOSE_DEBOUNCE_MS = 5_000L
    }
}

package com.brainguard.app.data

import com.brainguard.app.BuildConfig
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Lightweight OkHttp + Gson client for NekoNap's Supabase Free Tier backend.
 * Uses ONLY SUPABASE_URL and the publishable/anon key (never service_role).
 * Derives its HTTP client from the process-wide shared OkHttpClient so all
 * network calls share one connection/thread pool and cache.
 */
class SupabaseFriendsClient(
    private val authStore: SessionStore,
    private val baseUrl: String = BuildConfig.SUPABASE_URL.trim().trimEnd('/'),
    private val anonKey: String = BuildConfig.SUPABASE_ANON_KEY.trim(),
    baseHttpClient: OkHttpClient = defaultHttpClient()
) {
    private val gson = Gson()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val refreshMutex = Mutex()

    private val http = baseHttpClient.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") && anonKey.isNotBlank()

    suspend fun checkUsername(username: String): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext notConfigured()
        val payload = JsonObject().apply { addProperty("username", username) }
        when (val res = callEdgeFunction("auth-check-username", payload, authenticated = false)) {
            is ApiResult.Success -> ApiResult.Success(res.data.get("available")?.asBoolean == true)
            is ApiResult.Error -> res
        }
    }

    suspend fun register(
        username: String,
        displayName: String,
        password: String
    ): ApiResult<AuthRegisterResult> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext notConfigured()
        val payload = JsonObject().apply {
            addProperty("username", FriendsRules.normalizeUsername(username))
            addProperty("display_name", displayName.trim().ifBlank { username.trim() })
            addProperty("password", password)
        }
        when (val res = callEdgeFunction("auth-register", payload, authenticated = false)) {
            is ApiResult.Success -> {
                val session = parseAuthSession(res.data)
                    ?: return@withContext ApiResult.Error("Account created — please sign in manually.")
                val recoveryKey = res.data.get("recovery_key")?.asString.orEmpty()
                authStore.saveSession(session)
                ApiResult.Success(AuthRegisterResult(session, recoveryKey))
            }
            is ApiResult.Error -> res
        }
    }

    suspend fun login(username: String, password: String): ApiResult<AuthSession> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext notConfigured()
        val payload = JsonObject().apply {
            addProperty("username", FriendsRules.normalizeUsername(username))
            addProperty("password", password)
        }
        when (val res = callEdgeFunction("auth-login", payload, authenticated = false)) {
            is ApiResult.Success -> {
                val session = parseAuthSession(res.data)
                    ?: return@withContext ApiResult.Error("Unexpected sign-in response.")
                authStore.saveSession(session)
                ApiResult.Success(session)
            }
            is ApiResult.Error -> res
        }
    }

    suspend fun resetPassword(
        username: String,
        recoveryKey: String,
        newPassword: String
    ): ApiResult<PasswordResetResult> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext notConfigured()
        val payload = JsonObject().apply {
            addProperty("username", FriendsRules.normalizeUsername(username))
            addProperty("recovery_key", FriendsRules.normalizeRecoveryKey(recoveryKey))
            addProperty("new_password", newPassword)
        }
        when (val res = callEdgeFunction("auth-reset-password", payload, authenticated = false)) {
            is ApiResult.Success -> {
                val msg = res.data.get("message")?.asString ?: "Password updated!"
                val nextKey = res.data.get("recovery_key")?.asString.orEmpty()
                ApiResult.Success(PasswordResetResult(msg, nextKey))
            }
            is ApiResult.Error -> res
        }
    }

    suspend fun deleteAccount(): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext notConfigured()
        when (val res = callEdgeFunction("auth-delete", JsonObject(), authenticated = true)) {
            is ApiResult.Success -> {
                authStore.clearSession()
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> res
        }
    }

    suspend fun inviteByCode(code: String): ApiResult<InviteResult> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext notConfigured()
        val normalized = FriendsRules.normalizeFriendCode(code)
        if (normalized.length != 8) {
            return@withContext ApiResult.Error("Enter an 8-character friend code.")
        }
        val payload = JsonObject().apply { addProperty("friend_code", normalized) }
        when (val res = callEdgeFunction("friend-invite", payload, authenticated = true)) {
            is ApiResult.Success -> ApiResult.Success(
                InviteResult(
                    status = res.data.get("status")?.asString ?: "pending",
                    username = res.data.get("username")?.asString.orEmpty(),
                    message = res.data.get("message")?.asString ?: "Request sent"
                )
            )
            is ApiResult.Error -> res
        }
    }

    suspend fun friendAction(targetUserId: String, action: String): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext notConfigured()
        val payload = JsonObject().apply {
            addProperty("target_user_id", targetUserId)
            addProperty("action", action)
        }
        when (val res = callEdgeFunction("friend-action", payload, authenticated = true)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> res
        }
    }

    suspend fun rotateFriendCode(): ApiResult<String> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext notConfigured()
        when (val res = callEdgeFunction("friend-rotate-code", JsonObject(), authenticated = true)) {
            is ApiResult.Success -> {
                val nextCode = res.data.get("friend_code")?.asString.orEmpty()
                val cur = authStore.getSession()
                if (cur != null && nextCode.isNotBlank()) {
                    authStore.updateProfile(cur.profile.copy(friendCode = nextCode))
                }
                ApiResult.Success(nextCode)
            }
            is ApiResult.Error -> res
        }
    }

    suspend fun updatePrivacySettings(
        displayName: String? = null,
        autoAcceptFriends: Boolean? = null,
        sharePlatformBreakdown: Boolean? = null
    ): ApiResult<FriendProfile> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext notConfigured()
        val body = JsonObject().apply {
            displayName?.let { addProperty("display_name", it.trim().take(28)) }
            autoAcceptFriends?.let { addProperty("auto_accept_friends", it) }
            sharePlatformBreakdown?.let { addProperty("share_platform_breakdown", it) }
        }
        val (_, raw) = executeAuthorized { session ->
            Request.Builder()
                .url("$baseUrl/rest/v1/profiles?id=eq.${session.userId}")
                .patch(body.toString().toRequestBody(jsonMedia))
                .header("apikey", anonKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .header("Prefer", "return=representation")
                .build()
        }

        when (raw) {
            is ApiResult.Success -> {
                val arr = runCatching { gson.fromJson(raw.data, JsonArray::class.java) }.getOrNull()
                val obj = arr?.firstOrNull()?.asJsonObject
                val updated = obj?.let { gson.fromJson(it, FriendProfile::class.java) }
                if (updated != null) {
                    authStore.updateProfile(updated)
                    if (sharePlatformBreakdown == false) {
                        clearPlatformBreakdownsNow(updated.id)
                    }
                    ApiResult.Success(updated)
                } else {
                    ApiResult.Error("Could not update profile.")
                }
            }
            is ApiResult.Error -> raw
        }
    }

    private suspend fun clearPlatformBreakdownsNow(userId: String) {
        val clearPayload = JsonObject().apply {
            add("ig_reels", JsonNull.INSTANCE)
            add("yt_reels", JsonNull.INSTANCE)
            add("fb_reels", JsonNull.INSTANCE)
            add("snap_reels", JsonNull.INSTANCE)
            add("tiktok_reels", JsonNull.INSTANCE)
        }
        val nonNullFilter =
            "or=(ig_reels.not.is.null,yt_reels.not.is.null,fb_reels.not.is.null,snap_reels.not.is.null,tiktok_reels.not.is.null)"
        // Matches 0 rows on DBs where the profiles opt-out trigger already scrubbed history,
        // and immediately clears platform columns on older schemas without the trigger.
        executeAuthorized { session ->
            Request.Builder()
                .url("$baseUrl/rest/v1/daily_stats_sync?user_id=eq.$userId&$nonNullFilter")
                .patch(clearPayload.toString().toRequestBody(jsonMedia))
                .header("apikey", anonKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .header("Prefer", "return=minimal")
                .build()
        }
    }

    suspend fun pushDerivedStats(
        todayReels: Int,
        dailyLimit: Int,
        currentStreak: Int,
        mood: BrainMood,
        todayIsoDate: String,
        rows: List<FriendDailyStat>
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext notConfigured()
        val todayRow = rows.firstOrNull { it.statDate == todayIsoDate }
        val clampedTotal = todayReels.coerceIn(0, MAX_REEL_COUNT)
        val clampedLimit = dailyLimit.coerceIn(1, MAX_REEL_COUNT)
        val clampedStreak = currentStreak.coerceIn(0, MAX_STREAK_DAYS)

        val (usedSession, rpcRes) = executeAuthorized { session ->
            val shareBreakdown = session.profile.sharePlatformBreakdown
            val rpcPayload = JsonObject().apply {
                addProperty("p_stat_date", todayIsoDate)
                addProperty("p_total_reels", clampedTotal)
                addProperty("p_daily_limit", clampedLimit)
                addProperty("p_current_streak", clampedStreak)
                addProperty("p_monk_mood", mood.name)
                addProperty("p_share_breakdown", shareBreakdown)
                addNullableInt(this, "p_ig", if (shareBreakdown) todayRow?.igReels else null)
                addNullableInt(this, "p_yt", if (shareBreakdown) todayRow?.ytReels else null)
                addNullableInt(this, "p_fb", if (shareBreakdown) todayRow?.fbReels else null)
                addNullableInt(this, "p_snap", if (shareBreakdown) todayRow?.snapReels else null)
                addNullableInt(this, "p_tiktok", if (shareBreakdown) todayRow?.tiktokReels else null)
            }
            Request.Builder()
                .url("$baseUrl/rest/v1/rpc/sync_today_stats")
                .post(rpcPayload.toString().toRequestBody(jsonMedia))
                .header("apikey", anonKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .build()
        }

        when (rpcRes) {
            is ApiResult.Success -> {
                if (usedSession != null) {
                    val cur = usedSession.profile
                    if (cur.todayDate.isBlank() || todayIsoDate >= cur.todayDate) {
                        authStore.updateProfile(
                            cur.copy(
                                monkMood = mood.name,
                                dailyLimit = clampedLimit,
                                currentStreak = clampedStreak,
                                todayReels = clampedTotal,
                                todayDate = todayIsoDate
                            )
                        )
                    }
                }
                authStore.saveLastSyncedAt(System.currentTimeMillis())
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> {
                if (rpcRes.code == 404) {
                    return@withContext pushDerivedStatsLegacyRest(
                        todayReels = clampedTotal,
                        dailyLimit = clampedLimit,
                        currentStreak = clampedStreak,
                        mood = mood,
                        todayIsoDate = todayIsoDate,
                        rows = rows
                    )
                }
                rpcRes
            }
        }
    }

    private suspend fun pushDerivedStatsLegacyRest(
        todayReels: Int,
        dailyLimit: Int,
        currentStreak: Int,
        mood: BrainMood,
        todayIsoDate: String,
        rows: List<FriendDailyStat>
    ): ApiResult<Unit> {
        val profilePatch = JsonObject().apply {
            addProperty("monk_mood", mood.name)
            addProperty("daily_limit", dailyLimit)
            addProperty("current_streak", currentStreak)
            addProperty("today_reels", todayReels)
            addProperty("today_date", todayIsoDate)
        }
        val (_, pRes) = executeAuthorized { session ->
            Request.Builder()
                .url("$baseUrl/rest/v1/profiles?id=eq.${session.userId}")
                .patch(profilePatch.toString().toRequestBody(jsonMedia))
                .header("apikey", anonKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .header("Prefer", "return=representation")
                .build()
        }
        when (pRes) {
            is ApiResult.Success -> {
                val arr = runCatching { gson.fromJson(pRes.data, JsonArray::class.java) }.getOrNull()
                val updated = arr?.firstOrNull()?.let { gson.fromJson(it, FriendProfile::class.java) }
                if (updated != null) authStore.updateProfile(updated)
            }
            is ApiResult.Error -> return pRes
        }

        if (rows.isNotEmpty()) {
            val nowIso = Instant.now().toString()
            val (_, sRes) = executeAuthorized { session ->
                val shareBreakdown = session.profile.sharePlatformBreakdown
                val payloadArray = JsonArray()
                rows.forEach { row ->
                    val obj = JsonObject().apply {
                        addProperty("user_id", session.userId)
                        addProperty("stat_date", row.statDate)
                        addProperty("total_reels", row.totalReels.coerceIn(0, MAX_REEL_COUNT))
                        addProperty("daily_limit", row.dailyLimit.coerceIn(1, MAX_REEL_COUNT))
                        // Serialize explicit JSON null for disabled platform columns so opt-out clears DB values.
                        addNullableInt(this, "ig_reels", if (shareBreakdown) row.igReels else null)
                        addNullableInt(this, "yt_reels", if (shareBreakdown) row.ytReels else null)
                        addNullableInt(this, "fb_reels", if (shareBreakdown) row.fbReels else null)
                        addNullableInt(this, "snap_reels", if (shareBreakdown) row.snapReels else null)
                        addNullableInt(this, "tiktok_reels", if (shareBreakdown) row.tiktokReels else null)
                        addProperty("synced_at", nowIso)
                    }
                    payloadArray.add(obj)
                }
                Request.Builder()
                    .url("$baseUrl/rest/v1/daily_stats_sync?on_conflict=user_id,stat_date")
                    .post(payloadArray.toString().toRequestBody(jsonMedia))
                    .header("apikey", anonKey)
                    .header("Authorization", "Bearer ${session.accessToken}")
                    .header("Prefer", "resolution=merge-duplicates,return=minimal")
                    .build()
            }
            if (sRes is ApiResult.Error) return sRes
        }

        authStore.saveLastSyncedAt(System.currentTimeMillis())
        return ApiResult.Success(Unit)
    }

    suspend fun fetchDashboard(myTodayReels: Int): ApiResult<FriendsDashboard> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext notConfigured()
        val today = LocalDate.now()
        val fromDate = today.minusDays(6).toString()
        val rpcBody = JsonObject().apply { addProperty("p_from_date", fromDate) }

        val (session, rpcRes) = executeAuthorized { activeSession ->
            Request.Builder()
                .url("$baseUrl/rest/v1/rpc/get_friends_dashboard")
                .post(rpcBody.toString().toRequestBody(jsonMedia))
                .header("apikey", anonKey)
                .header("Authorization", "Bearer ${activeSession.accessToken}")
                .build()
        }

        val rawJson = when (rpcRes) {
            is ApiResult.Success -> rpcRes.data
            is ApiResult.Error -> return@withContext rpcRes
        }
        val activeSession = session ?: return@withContext ApiResult.Error("Sign in required.", 401)
        val parsed = runCatching {
            gson.fromJson(rawJson, FriendsDashboardRpcResponse::class.java)
        }.getOrNull() ?: return@withContext ApiResult.Error("Could not parse friends dashboard.")

        val myProfile = parsed.myProfile ?: activeSession.profile
        authStore.updateProfile(myProfile)

        val todayStr = today.toString()
        val accepted = parsed.acceptedFriends.map { row ->
            val otherProfile = row.toFriendProfile()
            val hist = row.weekHistory
            val friendToday = resolveFriendTodayCount(
                profile = otherProfile,
                history = hist,
                localToday = today,
                localTodayStr = todayStr
            )
            FriendCardData(
                profile = otherProfile,
                todayCount = friendToday,
                weekHistory = hist,
                outcomeVsMe = FriendsRules.compareBattle(myTodayReels, friendToday)
            )
        }

        val incoming = parsed.incomingRequests
            .map { PendingRequestData(profile = it, incoming = true) }
            .sortedBy { it.profile.username }
        val outgoing = parsed.outgoingRequests
            .map { PendingRequestData(profile = it, incoming = false) }
            .sortedBy { it.profile.username }

        val dashboard = FriendsDashboard(
            myProfile = myProfile,
            acceptedFriends = FriendsRules.sortFriendsForBattle(accepted),
            incomingRequests = incoming,
            outgoingRequests = outgoing,
            fetchedAtMillis = System.currentTimeMillis()
        )
        authStore.saveDashboardCache(dashboard)
        authStore.saveLastSyncedAt(dashboard.fetchedAtMillis)
        ApiResult.Success(dashboard)
    }

    internal fun resolveFriendTodayCount(
        profile: FriendProfile,
        history: List<FriendDailyStat>,
        localToday: LocalDate,
        localTodayStr: String,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): Int {
        history.firstOrNull { it.statDate == localTodayStr }?.let { return it.totalReels }
        val reportedDate = profile.todayDate.takeIf { it.isNotBlank() } ?: return 0
        val reportedLocalDate = runCatching { LocalDate.parse(reportedDate) }.getOrNull()
        // Compare against the friend's own reported date so +/-1 day timezone offsets
        // don't display false 0s, while zeroing out multi-day stale or >24h inactive accounts.
        val yesterday = localToday.minusDays(1)
        val withinOffsetWindow = when {
            reportedLocalDate == null -> true
            reportedLocalDate == yesterday -> !FriendsRules.isLikelyUninstalled(profile.updatedAt, nowEpochMillis)
            else -> !reportedLocalDate.isBefore(yesterday)
        }
        if (withinOffsetWindow) {
            return history.firstOrNull { it.statDate == reportedDate }?.totalReels ?: profile.todayReels
        }
        return 0
    }

    internal suspend fun validSession(): AuthSession? {
        authStore.awaitLoaded()
        val current = authStore.getSession() ?: return null
        val nowSec = System.currentTimeMillis() / 1000L
        if (!isExpiring(current, nowSec)) {
            return current
        }
        return refreshToken(attemptedRefreshToken = current.refreshToken, forceRefresh = false)
    }

    internal suspend fun forceRefreshSession(attemptedRefreshToken: String? = null): AuthSession? {
        authStore.awaitLoaded()
        val current = authStore.getSession() ?: return null
        return refreshToken(
            attemptedRefreshToken = attemptedRefreshToken ?: current.refreshToken,
            forceRefresh = true
        )
    }

    private fun isExpiring(session: AuthSession, nowSec: Long): Boolean =
        session.expiresAtSec > 0L && session.expiresAtSec - EXPIRY_SKEW_SECONDS <= nowSec

    private suspend fun refreshToken(
        attemptedRefreshToken: String,
        forceRefresh: Boolean
    ): AuthSession? = refreshMutex.withLock {
        authStore.awaitLoaded()
        val latest = authStore.getSession() ?: return null
        val nowSec = System.currentTimeMillis() / 1000L

        // Another coroutine already refreshed the token while we waited on refreshMutex.
        if (latest.refreshToken != attemptedRefreshToken) {
            return latest
        }
        if (!forceRefresh && !isExpiring(latest, nowSec)) {
            return latest
        }

        val body = JsonObject().apply { addProperty("refresh_token", latest.refreshToken) }
        val req = Request.Builder()
            .url("$baseUrl/auth/v1/token?grant_type=refresh_token")
            .post(body.toString().toRequestBody(jsonMedia))
            .header("apikey", anonKey)
            .build()

        return runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    if ((resp.code == 400 || resp.code == 401) &&
                        authStore.getSession()?.refreshToken == attemptedRefreshToken
                    ) {
                        authStore.clearSession()
                    }
                    return null
                }
                val obj = gson.fromJson(resp.body?.string().orEmpty(), JsonObject::class.java)
                    ?: return null
                val nextAccess = obj.get("access_token")?.asString ?: return null
                val nextRefresh = obj.get("refresh_token")?.asString ?: latest.refreshToken
                val nextExpires = obj.get("expires_at")?.asLong
                    ?: (System.currentTimeMillis() / 1000L + 3600L)
                val next = latest.copy(
                    accessToken = nextAccess,
                    refreshToken = nextRefresh,
                    expiresAtSec = nextExpires
                )
                authStore.saveSession(next)
                next
            }
        }.getOrNull()
    }

    private suspend fun executeAuthorized(
        retried: Boolean = false,
        buildRequest: (AuthSession) -> Request
    ): Pair<AuthSession?, ApiResult<String>> {
        val session = validSession()
            ?: return null to ApiResult.Error("Sign in required.", 401)
        return when (val res = executeJson(buildRequest(session))) {
            is ApiResult.Success -> session to res
            is ApiResult.Error -> {
                if (!retried && res.code == 401) {
                    val refreshed = refreshToken(
                        attemptedRefreshToken = session.refreshToken,
                        forceRefresh = true
                    )
                    if (refreshed != null) {
                        return executeAuthorized(retried = true, buildRequest = buildRequest)
                    }
                }
                session to res
            }
        }
    }

    private suspend fun callEdgeFunction(
        name: String,
        payload: JsonObject,
        authenticated: Boolean,
        retried: Boolean = false
    ): ApiResult<JsonObject> {
        val attemptedSession = if (authenticated) {
            validSession() ?: return ApiResult.Error("Please sign in first.", 401)
        } else {
            null
        }
        val reqBuilder = Request.Builder()
            .url("$baseUrl/functions/v1/$name")
            .post(payload.toString().toRequestBody(jsonMedia))
            .header("apikey", anonKey)
        // Omit Authorization on unauthenticated Edge Function calls for compatibility
        // with Supabase opaque sb_publishable_... API keys.
        if (attemptedSession != null) {
            reqBuilder.header("Authorization", "Bearer ${attemptedSession.accessToken}")
        }
        val req = reqBuilder.build()

        return when (val res = executeJson(req)) {
            is ApiResult.Success -> {
                val obj = runCatching { gson.fromJson(res.data, JsonObject::class.java) }.getOrNull()
                    ?: JsonObject()
                ApiResult.Success(obj)
            }
            is ApiResult.Error -> {
                if (attemptedSession != null && !retried && res.code == 401) {
                    val refreshed = refreshToken(
                        attemptedRefreshToken = attemptedSession.refreshToken,
                        forceRefresh = true
                    )
                    if (refreshed != null) {
                        return callEdgeFunction(name, payload, authenticated = true, retried = true)
                    }
                }
                res
            }
        }
    }

    private fun executeJson(req: Request): ApiResult<String> = try {
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.isSuccessful) {
                ApiResult.Success(raw.ifBlank { "{}" })
            } else {
                val msg = extractErrorMessage(raw, resp.code)
                ApiResult.Error(msg, resp.code)
            }
        }
    } catch (_: IOException) {
        ApiResult.Error("No internet connection or server paused. Your local tracking still works!", 0)
    } catch (e: Exception) {
        ApiResult.Error(e.message ?: "Unexpected network error.", 0)
    }

    private fun extractErrorMessage(raw: String, code: Int): String {
        val parsed = runCatching { gson.fromJson(raw, JsonObject::class.java) }.getOrNull()
        val msg = parsed?.get("error")?.asString
            ?: parsed?.get("message")?.asString
            ?: parsed?.get("msg")?.asString
        if (!msg.isNullOrBlank()) return msg
        return when (code) {
            401 -> "Session expired. Please sign in again."
            402 -> "Free-tier quota temporarily reached."
            404 -> "Service endpoint not found. Check Supabase setup."
            429 -> "Too many requests. Please wait a minute."
            in 500..599 -> "Server unavailable (check if Supabase project is paused)."
            else -> "Request failed (HTTP $code)."
        }
    }

    private fun parseAuthSession(obj: JsonObject): AuthSession? {
        val access = obj.get("access_token")?.asString ?: return null
        val refresh = obj.get("refresh_token")?.asString ?: return null
        val userId = obj.get("user_id")?.asString ?: return null
        val profileObj = obj.getAsJsonObject("profile") ?: return null
        val profile = gson.fromJson(profileObj, FriendProfile::class.java)
        val expiresAt = obj.get("expires_at")?.asLong ?: (System.currentTimeMillis() / 1000L + 3600L)
        return AuthSession(access, refresh, expiresAt, userId, profile)
    }

    private fun addNullableInt(target: JsonObject, key: String, value: Int?) {
        if (value == null) {
            target.add(key, JsonNull.INSTANCE)
        } else {
            target.addProperty(key, value.coerceIn(0, MAX_REEL_COUNT))
        }
    }

    private fun notConfigured() = ApiResult.Error(
        "Supabase backend keys are not added to this build yet. See supabase/README.md to connect your free project.",
        0
    )

    companion object {
        internal const val EXPIRY_SKEW_SECONDS = 120L
        private const val MAX_REEL_COUNT = 5000
        private const val MAX_STREAK_DAYS = 3650

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder().build()
    }
}

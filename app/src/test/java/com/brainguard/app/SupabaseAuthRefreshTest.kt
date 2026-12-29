package com.brainguard.app

import com.brainguard.app.data.ApiResult
import com.brainguard.app.data.AuthSession
import com.brainguard.app.data.BrainMood
import com.brainguard.app.data.FriendDailyStat
import com.brainguard.app.data.FriendProfile
import com.brainguard.app.data.FriendsDashboard
import com.brainguard.app.data.SessionStore
import com.brainguard.app.data.SupabaseFriendsClient
import com.google.gson.JsonParser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class SupabaseAuthRefreshTest {

    private class FakeSessionStore(
        initial: AuthSession?,
        private val loadGate: CompletableDeferred<Unit>? = null
    ) : SessionStore {
        private val sessionRef = AtomicReference(initial)
        val clearCount = AtomicInteger(0)
        val saveCount = AtomicInteger(0)
        val lastDashboard = AtomicReference<FriendsDashboard?>(null)

        override suspend fun awaitLoaded() {
            loadGate?.await()
        }

        override fun getSession(): AuthSession? = sessionRef.get()

        override fun saveSession(session: AuthSession) {
            saveCount.incrementAndGet()
            sessionRef.set(session)
        }

        override fun updateProfile(profile: FriendProfile) {
            val cur = sessionRef.get() ?: return
            if (cur.profile == profile) return
            sessionRef.set(cur.copy(profile = profile))
        }

        override fun saveLastSyncedAt(epochMillis: Long) {}

        override fun saveDashboardCache(dashboard: FriendsDashboard) {
            lastDashboard.set(dashboard)
        }

        override fun clearSession() {
            clearCount.incrementAndGet()
            sessionRef.set(null)
        }
    }

    private fun testProfile(
        id: String = "u-1",
        username: String = "alice",
        shareBreakdown: Boolean = true,
        todayDate: String = LocalDate.now().toString()
    ) = FriendProfile(
        id = id,
        username = username,
        displayName = username.replaceFirstChar { it.uppercase() },
        friendCode = "ALICE111",
        autoAcceptFriends = false,
        sharePlatformBreakdown = shareBreakdown,
        monkMood = "HEALTHY",
        dailyLimit = 20,
        currentStreak = 3,
        todayReels = 4,
        todayDate = todayDate,
        updatedAt = "2026-12-29T06:00:00Z"
    )

    private fun jsonResponse(request: Request, code: Int, body: String): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "ERR")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()

    private fun requestBodyString(request: Request): String {
        val body = request.body ?: return ""
        val buffer = Buffer()
        body.writeTo(buffer)
        return buffer.readUtf8()
    }

    private fun clientWith(
        store: SessionStore,
        anonKey: String = "sb_publishable_test_key",
        handler: (Request) -> Response
    ): SupabaseFriendsClient {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain -> handler(chain.request()) })
            .build()
        return SupabaseFriendsClient(
            authStore = store,
            baseUrl = "https://mock.supabase.local",
            anonKey = anonKey,
            baseHttpClient = okHttp
        )
    }

    @Test
    fun concurrentValidSession_refreshesExactlyOnceAndKeepsRotatedSession() = runBlocking {
        val nowSec = System.currentTimeMillis() / 1000L
        val expiringSession = AuthSession(
            accessToken = "old_access",
            refreshToken = "old_refresh",
            expiresAtSec = nowSec - 10L,
            userId = "u-1",
            profile = testProfile()
        )
        val store = FakeSessionStore(expiringSession)
        val refreshCalls = AtomicInteger(0)

        val client = clientWith(store) { req ->
            if (req.url.encodedPath == "/auth/v1/token") {
                val n = refreshCalls.incrementAndGet()
                // Force overlap between concurrent callers before completing the single rotation.
                Thread.sleep(60)
                if (n == 1) {
                    jsonResponse(
                        req,
                        200,
                        """{"access_token":"new_access","refresh_token":"new_refresh","expires_at":${nowSec + 3600}}"""
                    )
                } else {
                    jsonResponse(req, 400, """{"error":"Refresh Token Already Used"}""")
                }
            } else {
                jsonResponse(req, 404, """{"error":"unexpected"}""")
            }
        }

        val results = (1..10).map {
            async(Dispatchers.IO) { client.validSession() }
        }.awaitAll()

        assertEquals("expected exactly one refresh HTTP call", 1, refreshCalls.get())
        assertEquals("rotated session must never be cleared", 0, store.clearCount.get())
        assertEquals(1, store.saveCount.get())
        results.forEach { s ->
            assertNotNull(s)
            assertEquals("new_access", s?.accessToken)
            assertEquals("new_refresh", s?.refreshToken)
        }
        assertEquals("new_access", store.getSession()?.accessToken)
        assertEquals("new_refresh", store.getSession()?.refreshToken)
    }

    @Test
    fun failedRefresh_doesNotClearSessionIfAnotherCallAlreadyRotatedToken() = runBlocking {
        val nowSec = System.currentTimeMillis() / 1000L
        val store = FakeSessionStore(
            AuthSession(
                accessToken = "stale_access",
                refreshToken = "stale_refresh",
                expiresAtSec = nowSec - 5L,
                userId = "u-1",
                profile = testProfile()
            )
        )
        val rotatedSession = AuthSession(
            accessToken = "fresh_access",
            refreshToken = "fresh_refresh",
            expiresAtSec = nowSec + 3600L,
            userId = "u-1",
            profile = testProfile()
        )
        val client = clientWith(store) { req ->
            // Simulate another login/rotation completing while the refresh request is in flight.
            store.saveSession(rotatedSession)
            jsonResponse(req, 401, """{"error":"invalid_grant"}""")
        }

        val res = client.validSession()
        assertNull(res)
        assertEquals(0, store.clearCount.get())
        assertEquals("fresh_refresh", store.getSession()?.refreshToken)
    }

    @Test
    fun failedRefresh_clearsSessionWhenTokenStillMatchesAttempted() = runBlocking {
        val nowSec = System.currentTimeMillis() / 1000L
        val store = FakeSessionStore(
            AuthSession(
                accessToken = "bad_access",
                refreshToken = "revoked_refresh",
                expiresAtSec = nowSec - 5L,
                userId = "u-1",
                profile = testProfile()
            )
        )
        val client = clientWith(store) { req ->
            jsonResponse(req, 400, """{"error":"invalid_grant"}""")
        }

        assertNull(client.validSession())
        assertEquals(1, store.clearCount.get())
        assertNull(store.getSession())
    }

    @Test
    fun unauthenticatedEdgeFunction_omitsAuthorizationHeader() = runBlocking {
        val store = FakeSessionStore(null)
        var capturedAuth: String? = "NOT_SET"
        var capturedApiKey: String? = null

        val client = clientWith(store, anonKey = "sb_publishable_opaque_123") { req ->
            capturedAuth = req.header("Authorization")
            capturedApiKey = req.header("apikey")
            jsonResponse(req, 200, """{"available":true}""")
        }

        val res = client.checkUsername("monk_42")
        assertTrue(res is ApiResult.Success && res.data)
        assertEquals("sb_publishable_opaque_123", capturedApiKey)
        assertNull("unauthenticated calls must omit Authorization header", capturedAuth)
    }

    @Test
    fun fetchDashboard_usesSingleRpcRetriesOn401AndHandlesTimezones() = runBlocking {
        val nowSec = System.currentTimeMillis() / 1000L
        val today = LocalDate.now()
        val yesterdayStr = today.minusDays(1).toString()
        val staleDateStr = today.minusDays(3).toString()
        val store = FakeSessionStore(
            AuthSession("expired_jwt", "rt_1", nowSec + 3600L, "u-1", testProfile())
        )
        val activeUpdatedAt = Instant.now().minusSeconds(2L * 3600L).toString()
        val staleYesterdayUpdatedAt = Instant.now().minusSeconds(26L * 3600L).toString()
        val staleOldUpdatedAt = Instant.now().minusSeconds(72L * 3600L).toString()
        val seenPaths = Collections.synchronizedList(mutableListOf<String>())
        val rpcAttempts = AtomicInteger(0)

        val client = clientWith(store) { req ->
            seenPaths.add(req.url.encodedPath)
            when (req.url.encodedPath) {
                "/rest/v1/rpc/get_friends_dashboard" -> {
                    val attempt = rpcAttempts.incrementAndGet()
                    if (attempt == 1) {
                        assertEquals("Bearer expired_jwt", req.header("Authorization"))
                        jsonResponse(req, 401, """{"message":"JWT expired"}""")
                    } else {
                        assertEquals("Bearer fresh_jwt", req.header("Authorization"))
                        val body = """
                            {
                              "my_profile": {
                                "id": "u-1", "username": "alice", "display_name": "Alice",
                                "friend_code": "ALICE111", "auto_accept_friends": false,
                                "share_platform_breakdown": true, "monk_mood": "HEALTHY",
                                "daily_limit": 20, "current_streak": 3, "today_reels": 4,
                                "today_date": "$today", "updated_at": "$activeUpdatedAt"
                              },
                              "accepted_friends": [
                                {
                                  "id": "u-2", "username": "bob_west", "display_name": "Bob",
                                  "share_platform_breakdown": false, "monk_mood": "WORRIED",
                                  "daily_limit": 15, "current_streak": 2, "today_reels": 11,
                                  "today_date": "$yesterdayStr", "updated_at": "$activeUpdatedAt",
                                  "week_history": [
                                    {"user_id":"u-2","stat_date":"$yesterdayStr","total_reels":11,"daily_limit":15}
                                  ]
                                },
                                {
                                  "id": "u-3", "username": "carol_stale", "display_name": "Carol",
                                  "share_platform_breakdown": false, "monk_mood": "HEALTHY",
                                  "daily_limit": 10, "current_streak": 1, "today_reels": 9,
                                  "today_date": "$staleDateStr", "updated_at": "$staleOldUpdatedAt",
                                  "week_history": [
                                    {"user_id":"u-3","stat_date":"$staleDateStr","total_reels":9,"daily_limit":10}
                                  ]
                                },
                                {
                                  "id": "u-5", "username": "elena_inactive_yday", "display_name": "Elena",
                                  "share_platform_breakdown": false, "monk_mood": "HEALTHY",
                                  "daily_limit": 10, "current_streak": 1, "today_reels": 14,
                                  "today_date": "$yesterdayStr", "updated_at": "$staleYesterdayUpdatedAt",
                                  "week_history": [
                                    {"user_id":"u-5","stat_date":"$yesterdayStr","total_reels":14,"daily_limit":10}
                                  ]
                                }
                              ],
                              "incoming_requests": [{"id":"u-4","username":"dave","display_name":"Dave"}],
                              "outgoing_requests": []
                            }
                        """.trimIndent()
                        jsonResponse(req, 200, body)
                    }
                }
                "/auth/v1/token" -> jsonResponse(
                    req,
                    200,
                    """{"access_token":"fresh_jwt","refresh_token":"rt_2","expires_at":${nowSec + 3600}}"""
                )
                else -> jsonResponse(req, 404, """{"error":"unexpected ${req.url.encodedPath}"}""")
            }
        }

        val res = client.fetchDashboard(myTodayReels = 4)
        assertTrue(res is ApiResult.Success)
        val dash = (res as ApiResult.Success).data
        assertEquals(2, rpcAttempts.get())
        assertFalse(seenPaths.any { it.contains("/rest/v1/profiles") || it.contains("/rest/v1/friendships") })

        val bob = dash.acceptedFriends.first { it.profile.id == "u-2" }
        val carol = dash.acceptedFriends.first { it.profile.id == "u-3" }
        val elena = dash.acceptedFriends.first { it.profile.id == "u-5" }
        assertEquals("active timezone-offset friend keeps reported today count", 11, bob.todayCount)
        assertEquals("stale >1d friend displays 0", 0, carol.todayCount)
        assertEquals("inactive >=24h friend on yesterday displays 0", 0, elena.todayCount)
        assertEquals(1, dash.incomingRequests.size)
        assertEquals("", dash.incomingRequests[0].profile.friendCode)
    }

    @Test
    fun pushDerivedStats_callsSyncTodayStatsWithExplicitNullsWhenSharingOffAndRetriesOn401() = runBlocking {
        val nowSec = System.currentTimeMillis() / 1000L
        val todayStr = LocalDate.now().toString()
        val store = FakeSessionStore(
            AuthSession(
                "expired_jwt",
                "rt_1",
                nowSec + 3600L,
                "u-1",
                testProfile(shareBreakdown = false, todayDate = todayStr)
            )
        )
        var capturedBody = ""
        val rpcAttempts = AtomicInteger(0)

        val client = clientWith(store) { req ->
            when (req.url.encodedPath) {
                "/rest/v1/rpc/sync_today_stats" -> {
                    val attempt = rpcAttempts.incrementAndGet()
                    if (attempt == 1) {
                        jsonResponse(req, 401, """{"message":"JWT expired"}""")
                    } else {
                        capturedBody = requestBodyString(req)
                        jsonResponse(req, 200, """{"ok":true}""")
                    }
                }
                "/auth/v1/token" -> jsonResponse(
                    req,
                    200,
                    """{"access_token":"fresh_jwt","refresh_token":"rt_2","expires_at":${nowSec + 3600}}"""
                )
                else -> jsonResponse(req, 500, """{"error":"unexpected"}""")
            }
        }

        val res = client.pushDerivedStats(
            todayReels = 7,
            dailyLimit = 20,
            currentStreak = 4,
            mood = BrainMood.WORRIED,
            todayIsoDate = todayStr,
            rows = listOf(
                FriendDailyStat(
                    userId = "u-1",
                    statDate = todayStr,
                    totalReels = 7,
                    dailyLimit = 20,
                    igReels = 5,
                    ytReels = 2
                )
            )
        )
        assertTrue(res is ApiResult.Success)
        assertEquals(2, rpcAttempts.get())

        val json = JsonParser.parseString(capturedBody).asJsonObject
        assertFalse(json.get("p_share_breakdown").asBoolean)
        listOf("p_ig", "p_yt", "p_fb", "p_snap", "p_tiktok").forEach { key ->
            assertTrue("$key must be explicitly present as JSON null", json.has(key) && json.get(key).isJsonNull)
        }
    }

    @Test
    fun updatePrivacySettings_retriesOn401AndClearsPlatformColumnsOnOptOut() = runBlocking {
        val nowSec = System.currentTimeMillis() / 1000L
        val store = FakeSessionStore(
            AuthSession("expired_jwt", "rt_1", nowSec + 3600L, "u-1", testProfile(shareBreakdown = true))
        )
        val profileAttempts = AtomicInteger(0)
        var clearPatchBody: String? = null

        val client = clientWith(store) { req ->
            when (req.url.encodedPath) {
                "/rest/v1/profiles" -> {
                    if (profileAttempts.incrementAndGet() == 1) {
                        jsonResponse(req, 401, """{"message":"JWT expired"}""")
                    } else {
                        jsonResponse(
                            req,
                            200,
                            """[{"id":"u-1","username":"alice","display_name":"Alice","friend_code":"ALICE111","auto_accept_friends":false,"share_platform_breakdown":false,"monk_mood":"HEALTHY","daily_limit":20,"current_streak":3,"today_reels":4,"today_date":"${LocalDate.now()}","updated_at":"2026-12-29T06:00:00Z"}]"""
                        )
                    }
                }
                "/rest/v1/daily_stats_sync" -> {
                    clearPatchBody = requestBodyString(req)
                    jsonResponse(req, 204, "")
                }
                "/auth/v1/token" -> jsonResponse(
                    req,
                    200,
                    """{"access_token":"fresh_jwt","refresh_token":"rt_2","expires_at":${nowSec + 3600}}"""
                )
                else -> jsonResponse(req, 404, """{"error":"unexpected"}""")
            }
        }

        val res = client.updatePrivacySettings(sharePlatformBreakdown = false)
        assertTrue(res is ApiResult.Success)
        assertEquals(2, profileAttempts.get())
        assertNotNull("opt-out must immediately clear daily_stats_sync platform columns", clearPatchBody)

        val json = JsonParser.parseString(clearPatchBody).asJsonObject
        listOf("ig_reels", "yt_reels", "fb_reels", "snap_reels", "tiktok_reels").forEach { key ->
            assertTrue("$key must be explicit JSON null", json.has(key) && json.get(key).isJsonNull)
        }
    }

    @Test
    fun resolveFriendTodayCount_respectsYesterdayTimezoneFallbackOnlyWhenActive() {
        val store = FakeSessionStore(null)
        val client = clientWith(store) { req -> jsonResponse(req, 404, "{}") }
        val localToday = LocalDate.of(2026, 12, 29)
        val localTodayStr = localToday.toString()
        val yesterdayStr = localToday.minusDays(1).toString()
        val twoDaysAgoStr = localToday.minusDays(2).toString()
        val tomorrowStr = localToday.plusDays(1).toString()
        val nowMillis = Instant.parse("2026-12-29T12:00:00Z").toEpochMilli()
        val activeTs = Instant.ofEpochMilli(nowMillis - 3L * 3_600_000L).toString()
        val exact24hTs = Instant.ofEpochMilli(nowMillis - 24L * 3_600_000L).toString()
        val stale28hTs = Instant.ofEpochMilli(nowMillis - 28L * 3_600_000L).toString()

        assertEquals(
            12,
            client.resolveFriendTodayCount(
                profile = testProfile(todayDate = yesterdayStr).copy(todayReels = 12, updatedAt = activeTs),
                history = listOf(FriendDailyStat(userId = "u-2", statDate = yesterdayStr, totalReels = 12)),
                localToday = localToday,
                localTodayStr = localTodayStr,
                nowEpochMillis = nowMillis
            )
        )
        assertEquals(
            0,
            client.resolveFriendTodayCount(
                profile = testProfile(todayDate = yesterdayStr).copy(todayReels = 12, updatedAt = exact24hTs),
                history = listOf(FriendDailyStat(userId = "u-2", statDate = yesterdayStr, totalReels = 12)),
                localToday = localToday,
                localTodayStr = localTodayStr,
                nowEpochMillis = nowMillis
            )
        )
        assertEquals(
            0,
            client.resolveFriendTodayCount(
                profile = testProfile(todayDate = yesterdayStr).copy(todayReels = 12, updatedAt = stale28hTs),
                history = emptyList(),
                localToday = localToday,
                localTodayStr = localTodayStr,
                nowEpochMillis = nowMillis
            )
        )
        assertEquals(
            0,
            client.resolveFriendTodayCount(
                profile = testProfile(todayDate = twoDaysAgoStr).copy(todayReels = 9, updatedAt = activeTs),
                history = listOf(FriendDailyStat(userId = "u-2", statDate = twoDaysAgoStr, totalReels = 9)),
                localToday = localToday,
                localTodayStr = localTodayStr,
                nowEpochMillis = nowMillis
            )
        )
        assertEquals(
            7,
            client.resolveFriendTodayCount(
                profile = testProfile(todayDate = tomorrowStr).copy(todayReels = 7, updatedAt = activeTs),
                history = emptyList(),
                localToday = localToday,
                localTodayStr = localTodayStr,
                nowEpochMillis = nowMillis
            )
        )
        assertEquals(
            5,
            client.resolveFriendTodayCount(
                profile = testProfile(todayDate = yesterdayStr).copy(todayReels = 12, updatedAt = stale28hTs),
                history = listOf(FriendDailyStat(userId = "u-2", statDate = localTodayStr, totalReels = 5)),
                localToday = localToday,
                localTodayStr = localTodayStr,
                nowEpochMillis = nowMillis
            )
        )
    }

    @Test
    fun validSession_refreshesWithin120SecondSkewAndWaitsForHydration() = runBlocking {
        val nowSec = System.currentTimeMillis() / 1000L
        val gate = CompletableDeferred<Unit>()
        val store = FakeSessionStore(initial = null, loadGate = gate)
        val refreshCalls = AtomicInteger(0)

        assertEquals(120L, SupabaseFriendsClient.EXPIRY_SKEW_SECONDS)

        val client = clientWith(store) { req ->
            if (req.url.encodedPath == "/auth/v1/token") {
                refreshCalls.incrementAndGet()
                jsonResponse(
                    req,
                    200,
                    """{"access_token":"rotated_access","refresh_token":"rotated_refresh","expires_at":${nowSec + 3600}}"""
                )
            } else {
                jsonResponse(req, 404, "{}")
            }
        }

        val deferred = async(Dispatchers.IO) { client.validSession() }
        delay(40)
        assertFalse("validSession must stay suspended until hydration completes", deferred.isCompleted)
        assertEquals(0, refreshCalls.get())

        store.saveSession(
            AuthSession(
                accessToken = "soon_expiring",
                refreshToken = "rt_hydrating",
                expiresAtSec = nowSec + 110L,
                userId = "u-1",
                profile = testProfile()
            )
        )
        gate.complete(Unit)

        val result = deferred.await()
        assertNotNull(result)
        assertEquals(1, refreshCalls.get())
        assertEquals("rotated_access", result?.accessToken)
        assertEquals("rotated_refresh", result?.refreshToken)
    }

    @Test
    fun forceRefreshSession_rotatesEvenWhenTokenIsNotExpired() = runBlocking {
        val nowSec = System.currentTimeMillis() / 1000L
        val store = FakeSessionStore(
            AuthSession(
                accessToken = "valid_but_rejected",
                refreshToken = "rt_1",
                expiresAtSec = nowSec + 3600L,
                userId = "u-1",
                profile = testProfile()
            )
        )
        val refreshCalls = AtomicInteger(0)

        val client = clientWith(store) { req ->
            if (req.url.encodedPath == "/auth/v1/token") {
                refreshCalls.incrementAndGet()
                jsonResponse(
                    req,
                    200,
                    """{"access_token":"forced_access","refresh_token":"rt_2","expires_at":${nowSec + 3600}}"""
                )
            } else {
                jsonResponse(req, 404, "{}")
            }
        }

        val unchanged = client.validSession()
        assertEquals("valid_but_rejected", unchanged?.accessToken)
        assertEquals(0, refreshCalls.get())

        val forced = client.forceRefreshSession(attemptedRefreshToken = "rt_1")
        assertEquals(1, refreshCalls.get())
        assertEquals("forced_access", forced?.accessToken)
        assertEquals("rt_2", forced?.refreshToken)
        assertEquals("rt_2", store.getSession()?.refreshToken)
    }
}

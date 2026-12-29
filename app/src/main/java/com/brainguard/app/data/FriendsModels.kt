package com.brainguard.app.data

import com.google.gson.annotations.SerializedName

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String, val code: Int = 0) : ApiResult<Nothing>()
}

data class FriendProfile(
    @SerializedName("id") val id: String = "",
    @SerializedName("username") val username: String = "",
    @SerializedName("display_name") val displayName: String = "",
    @SerializedName("friend_code") val friendCode: String = "",
    @SerializedName("auto_accept_friends") val autoAcceptFriends: Boolean = false,
    @SerializedName("share_platform_breakdown") val sharePlatformBreakdown: Boolean = false,
    @SerializedName("monk_mood") val monkMood: String = "HEALTHY",
    @SerializedName("daily_limit") val dailyLimit: Int = 10,
    @SerializedName("current_streak") val currentStreak: Int = 0,
    @SerializedName("today_reels") val todayReels: Int = 0,
    @SerializedName("today_date") val todayDate: String = "",
    @SerializedName("updated_at") val updatedAt: String = ""
) {
    fun brainMood(): BrainMood = runCatching { BrainMood.valueOf(monkMood) }.getOrDefault(BrainMood.HEALTHY)
}

data class FriendshipRow(
    @SerializedName("user_a") val userA: String = "",
    @SerializedName("user_b") val userB: String = "",
    @SerializedName("requester_id") val requesterId: String = "",
    @SerializedName("status") val status: String = "pending",
    @SerializedName("blocked_by") val blockedBy: String? = null
)

data class FriendDailyStat(
    @SerializedName("user_id") val userId: String = "",
    @SerializedName("stat_date") val statDate: String = "",
    @SerializedName("total_reels") val totalReels: Int = 0,
    @SerializedName("daily_limit") val dailyLimit: Int = 10,
    @SerializedName("ig_reels") val igReels: Int? = null,
    @SerializedName("yt_reels") val ytReels: Int? = null,
    @SerializedName("fb_reels") val fbReels: Int? = null,
    @SerializedName("snap_reels") val snapReels: Int? = null,
    @SerializedName("tiktok_reels") val tiktokReels: Int? = null,
    @SerializedName("synced_at") val syncedAt: String? = null
)

enum class BattleOutcome {
    WINNING,
    TIED,
    TRAILING
}

data class FriendCardData(
    val profile: FriendProfile,
    val todayCount: Int,
    val weekHistory: List<FriendDailyStat>,
    val outcomeVsMe: BattleOutcome
)

data class PendingRequestData(
    val profile: FriendProfile,
    val incoming: Boolean
)

data class FriendsDashboard(
    val myProfile: FriendProfile,
    val acceptedFriends: List<FriendCardData>,
    val incomingRequests: List<PendingRequestData>,
    val outgoingRequests: List<PendingRequestData>,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)

data class FriendsDashboardRpcResponse(
    @SerializedName("my_profile") val myProfile: FriendProfile? = null,
    @SerializedName("accepted_friends") val acceptedFriends: List<AcceptedFriendRpcRow> = emptyList(),
    @SerializedName("incoming_requests") val incomingRequests: List<FriendProfile> = emptyList(),
    @SerializedName("outgoing_requests") val outgoingRequests: List<FriendProfile> = emptyList()
)

data class AcceptedFriendRpcRow(
    @SerializedName("id") val id: String = "",
    @SerializedName("username") val username: String = "",
    @SerializedName("display_name") val displayName: String = "",
    @SerializedName("share_platform_breakdown") val sharePlatformBreakdown: Boolean = false,
    @SerializedName("monk_mood") val monkMood: String = "HEALTHY",
    @SerializedName("daily_limit") val dailyLimit: Int = 10,
    @SerializedName("current_streak") val currentStreak: Int = 0,
    @SerializedName("today_reels") val todayReels: Int = 0,
    @SerializedName("today_date") val todayDate: String = "",
    @SerializedName("updated_at") val updatedAt: String = "",
    @SerializedName("week_history") val weekHistory: List<FriendDailyStat> = emptyList()
) {
    fun toFriendProfile(): FriendProfile = FriendProfile(
        id = id,
        username = username,
        displayName = displayName,
        friendCode = "",
        autoAcceptFriends = false,
        sharePlatformBreakdown = sharePlatformBreakdown,
        monkMood = monkMood,
        dailyLimit = dailyLimit,
        currentStreak = currentStreak,
        todayReels = todayReels,
        todayDate = todayDate,
        updatedAt = updatedAt
    )
}

data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtSec: Long,
    val userId: String,
    val profile: FriendProfile
)

data class AuthRegisterResult(
    val session: AuthSession,
    val recoveryKey: String
)

data class PasswordResetResult(
    val message: String,
    val newRecoveryKey: String
)

data class InviteResult(
    val status: String,
    val username: String,
    val message: String
)

object FriendsRules {
    private val USERNAME_REGEX = Regex("^[a-z0-9_]{3,20}$")
    private val NON_ALNUM_REGEX = Regex("[^A-Z0-9]")

    fun normalizeUsername(raw: String): String = raw.trim().lowercase()

    fun validateUsername(raw: String): String? {
        val u = normalizeUsername(raw)
        return when {
            u.isEmpty() -> "Enter a username"
            u.length < 3 -> "At least 3 characters"
            u.length > 20 -> "Maximum 20 characters"
            !USERNAME_REGEX.matches(u) -> "Only lowercase letters, numbers, and _"
            else -> null
        }
    }

    fun validatePassword(password: String, usernameRaw: String): String? {
        val u = normalizeUsername(usernameRaw)
        return when {
            password.length < 10 -> "Use at least 10 characters"
            u.isNotEmpty() && password.lowercase() == u -> "Password cannot match your username"
            u.length >= 4 && password.lowercase().contains(u) -> "Avoid putting your username in your password"
            else -> null
        }
    }

    /** Returns 0 (weak) to 3 (strong) for visual strength feedback. */
    fun passwordStrength(password: String): Int {
        if (password.isEmpty()) return 0
        var score = 0
        if (password.length >= 10) score++
        if (password.any { it.isDigit() } && password.any { it.isLetter() }) score++
        if (password.length >= 14 || password.any { !it.isLetterOrDigit() }) score++
        return score.coerceIn(0, 3)
    }

    fun normalizeFriendCode(raw: String): String =
        raw.trim().uppercase().replace(NON_ALNUM_REGEX, "").take(8)

    fun formatFriendCode(raw: String): String {
        val clean = normalizeFriendCode(raw)
        return if (clean.length == 8) "${clean.substring(0, 4)}-${clean.substring(4, 8)}" else clean
    }

    fun normalizeRecoveryKey(raw: String): String {
        val clean = raw.trim().uppercase().replace(NON_ALNUM_REGEX, "")
        return if (clean.startsWith("MONK") && clean.length == 16) {
            "MONK-${clean.substring(4, 8)}-${clean.substring(8, 12)}-${clean.substring(12, 16)}"
        } else {
            raw.trim().uppercase()
        }
    }

    /** In Monk App (like BrainPal Scroll Battles), lower reel count wins! */
    fun compareBattle(myReels: Int, friendReels: Int): BattleOutcome = when {
        myReels < friendReels -> BattleOutcome.WINNING
        myReels > friendReels -> BattleOutcome.TRAILING
        else -> BattleOutcome.TIED
    }

    fun formatRelativeSync(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (epochMillis <= 0L) return "Not synced yet"
        val diffSec = ((nowMillis - epochMillis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "Synced just now"
            diffSec < 3600L -> "Synced ${diffSec / 60L}m ago"
            diffSec < 86400L -> "Synced ${diffSec / 3600L}h ago"
            else -> "Synced ${diffSec / 86400L}d ago"
        }
    }

    fun sortFriendsForBattle(cards: List<FriendCardData>): List<FriendCardData> =
        cards.sortedWith(compareBy<FriendCardData> { it.todayCount }.thenBy { it.profile.username })

    fun buildLeaderboardForDate(
        targetDate: String,
        todayDate: String,
        myProfile: FriendProfile,
        myReelsForDate: Int,
        myDailyLimit: Int,
        acceptedFriends: List<FriendCardData>,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): List<LeaderboardEntry> {
        val viewingToday = targetDate == todayDate
        val entries = mutableListOf<LeaderboardEntry>()
        entries.add(
            LeaderboardEntry(
                id = myProfile.id,
                isYou = true,
                displayName = "You",
                username = myProfile.username,
                count = myReelsForDate.coerceAtLeast(0),
                dailyLimit = myDailyLimit.coerceAtLeast(1),
                mood = BrainMood.forCount(myReelsForDate.coerceAtLeast(0), myDailyLimit.coerceAtLeast(1)),
                streak = myProfile.currentStreak,
                friendCard = null,
                isInactive = false
            )
        )
        acceptedFriends.forEach { card ->
            val inactive = viewingToday && isLikelyUninstalled(card.profile.updatedAt, nowEpochMillis)
            val count = when {
                viewingToday -> card.todayCount
                else -> card.weekHistory.firstOrNull { it.statDate == targetDate }?.totalReels ?: 0
            }.coerceAtLeast(0)
            val limit = (card.weekHistory.firstOrNull { it.statDate == targetDate }?.dailyLimit
                ?: card.profile.dailyLimit).coerceAtLeast(1)
            entries.add(
                LeaderboardEntry(
                    id = card.profile.id,
                    isYou = false,
                    displayName = card.profile.displayName.ifBlank { card.profile.username },
                    username = card.profile.username,
                    count = count,
                    dailyLimit = limit,
                    mood = BrainMood.forCount(count, limit),
                    streak = card.profile.currentStreak,
                    friendCard = card,
                    isInactive = inactive
                )
            )
        }
        return entries.sortedWith(
            compareBy<LeaderboardEntry> { if (it.isInactive) 1 else 0 }
                .thenBy { it.count }
                .thenBy { if (it.isYou) 0 else 1 }
                .thenBy { it.displayName.lowercase() }
        )
    }

    /**
     * Android does not notify apps about uninstalls. We flag accounts as inactive
     * via the server-maintained `profiles.updated_at` heartbeat (auto-refreshed on
     * syncs, app opens, and 12h keep-alive pushes). Zero false positives overnight;
     * flips back live immediately on reopen.
     */
    const val UNINSTALL_INACTIVE_HOURS = 24L

    fun isLikelyUninstalled(
        updatedAtIso: String,
        nowEpochMillis: Long = System.currentTimeMillis(),
        thresholdHours: Long = UNINSTALL_INACTIVE_HOURS
    ): Boolean {
        val lastSeenMillis = parseIsoMillis(updatedAtIso) ?: return false
        val elapsedMillis = (nowEpochMillis - lastSeenMillis).coerceAtLeast(0L)
        return elapsedMillis >= thresholdHours * 3_600_000L
    }

    fun formatLastSeen(
        updatedAtIso: String,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): String? {
        val lastSeenMillis = parseIsoMillis(updatedAtIso) ?: return null
        val diffSec = ((nowEpochMillis - lastSeenMillis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 3600L -> "${(diffSec / 60L).coerceAtLeast(1L)}m ago"
            diffSec < 86400L -> "${diffSec / 3600L}h ago"
            else -> "${diffSec / 86400L}d ago"
        }
    }

    private fun parseIsoMillis(iso: String): Long? {
        val trimmed = iso.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            java.time.OffsetDateTime.parse(trimmed).toInstant().toEpochMilli()
        }.getOrElse {
            runCatching { java.time.Instant.parse(trimmed).toEpochMilli() }.getOrNull()
        }
    }

    fun formatDayLabel(daysAgo: Int, formattedShortDate: String): String = when (daysAgo) {
        0 -> "Today"
        1 -> "Yesterday"
        else -> formattedShortDate
    }

    /** Deterministic non-negative palette index from a stable user ID or username. */
    fun avatarIndexFor(key: String, paletteSize: Int = 8): Int {
        if (paletteSize <= 1) return 0
        var hash = 17
        for (ch in key.lowercase()) {
            hash = (hash * 31) + ch.code
        }
        return ((hash % paletteSize) + paletteSize) % paletteSize
    }

    /**
     * Assigns distinct avatar palette indices so every person in the list looks unique
     * (guaranteed zero collisions for up to [paletteSize] users).
     * Anchors the current user first in a stable slot.
     */
    fun assignDistinctAvatarIndices(
        myId: String,
        friendIds: List<String>,
        paletteSize: Int = 8
    ): Map<String, Int> {
        val result = linkedMapOf<String, Int>()
        val used = mutableSetOf<Int>()
        val myIdx = avatarIndexFor(myId, paletteSize)
        result[myId] = myIdx
        used.add(myIdx)

        friendIds.distinct().sorted().forEach { fid ->
            var idx = avatarIndexFor(fid, paletteSize)
            if (used.size < paletteSize) {
                var attempts = 0
                while (idx in used && attempts < paletteSize) {
                    idx = (idx + 1) % paletteSize
                    attempts++
                }
            }
            result[fid] = idx
            used.add(idx)
        }
        return result
    }
}

data class LeaderboardEntry(
    val id: String,
    val isYou: Boolean,
    val displayName: String,
    val username: String,
    val count: Int,
    val dailyLimit: Int,
    val mood: BrainMood,
    val streak: Int,
    val friendCard: FriendCardData?,
    val isInactive: Boolean = false
)

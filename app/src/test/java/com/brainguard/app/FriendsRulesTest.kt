package com.brainguard.app

import com.brainguard.app.data.BattleOutcome
import com.brainguard.app.data.FriendCardData
import com.brainguard.app.data.FriendProfile
import com.brainguard.app.data.FriendsRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FriendsRulesTest {

    @Test
    fun usernameValidation_enforcesFormatAndLength() {
        assertNull(FriendsRules.validateUsername("monk_42"))
        assertNull(FriendsRules.validateUsername("  ZenBoy  "))
        assertNotNull(FriendsRules.validateUsername("ab"))
        assertNotNull(FriendsRules.validateUsername("bad-name!"))
        assertNotNull(FriendsRules.validateUsername("has spaces"))
        assertNotNull(FriendsRules.validateUsername("a".repeat(21)))
    }

    @Test
    fun passwordValidation_enforcesLengthAndDistinctFromUsername() {
        assertNull(FriendsRules.validatePassword("CalmFocus!99", "monk_42"))
        assertNotNull(FriendsRules.validatePassword("short9!", "monk_42"))
        assertNotNull(FriendsRules.validatePassword("monk_42_pass", "monk_42"))
        assertNotNull(FriendsRules.validatePassword("supermonk", "supermonk"))
    }

    @Test
    fun passwordStrength_scalesCorrectly() {
        assertEquals(0, FriendsRules.passwordStrength(""))
        assertEquals(0, FriendsRules.passwordStrength("abc"))
        assertEquals(1, FriendsRules.passwordStrength("abcdefghij"))
        assertEquals(2, FriendsRules.passwordStrength("abcdefghi1"))
        assertEquals(3, FriendsRules.passwordStrength("CalmFocus!2026"))
    }

    @Test
    fun friendCode_normalizesAndFormatsWithHyphen() {
        assertEquals("MNK48Q2X", FriendsRules.normalizeFriendCode(" mnk4-8q2x "))
        assertEquals("MNK4-8Q2X", FriendsRules.formatFriendCode("mnk48q2x"))
        assertEquals("AB12", FriendsRules.formatFriendCode("ab-12"))
    }

    @Test
    fun recoveryKey_normalizesHyphensAndCase() {
        assertEquals("MONK-7K2P-9X4Q-3M8V", FriendsRules.normalizeRecoveryKey("monk7k2p9x4q3m8v"))
        assertEquals("MONK-7K2P-9X4Q-3M8V", FriendsRules.normalizeRecoveryKey("  monk-7k2p-9x4q-3m8v "))
    }

    @Test
    fun battleComparison_lowerReelCountWins() {
        assertEquals(BattleOutcome.WINNING, FriendsRules.compareBattle(myReels = 12, friendReels = 25))
        assertEquals(BattleOutcome.TRAILING, FriendsRules.compareBattle(myReels = 40, friendReels = 10))
        assertEquals(BattleOutcome.TIED, FriendsRules.compareBattle(myReels = 15, friendReels = 15))
    }

    @Test
    fun sortFriendsForBattle_putsLowestCountFirst() {
        val cards = listOf(
            FriendCardData(FriendProfile(id = "1", username = "zoe"), todayCount = 30, emptyList(), BattleOutcome.WINNING),
            FriendCardData(FriendProfile(id = "2", username = "bob"), todayCount = 5, emptyList(), BattleOutcome.TRAILING),
            FriendCardData(FriendProfile(id = "3", username = "amy"), todayCount = 5, emptyList(), BattleOutcome.TRAILING)
        )
        val sorted = FriendsRules.sortFriendsForBattle(cards)
        assertEquals(listOf("amy", "bob", "zoe"), sorted.map { it.profile.username })
    }

    @Test
    fun relativeSync_formatsHumanReadableIntervals() {
        assertEquals("Not synced yet", FriendsRules.formatRelativeSync(0L, 10_000L))
        assertEquals("Synced just now", FriendsRules.formatRelativeSync(10_000L, 35_000L))
        assertEquals("Synced 5m ago", FriendsRules.formatRelativeSync(10_000L, 310_000L))
        assertEquals("Synced 2h ago", FriendsRules.formatRelativeSync(10_000L, 7_210_000L))
        assertEquals("Synced 3d ago", FriendsRules.formatRelativeSync(10_000L, 259_210_000L))
    }

    @Test
    fun buildLeaderboardForDate_ranksLowestReelsFirstAndIncludesYou() {
        val me = FriendProfile(id = "me", username = "bishak", displayName = "Bilai", currentStreak = 5)
        val yash = FriendCardData(
            profile = FriendProfile(id = "y1", username = "yash", displayName = "Yashmeet Das", dailyLimit = 50, currentStreak = 9),
            todayCount = 2,
            weekHistory = listOf(
                com.brainguard.app.data.FriendDailyStat(userId = "y1", statDate = "2026-12-23", totalReels = 40, dailyLimit = 50)
            ),
            outcomeVsMe = BattleOutcome.TRAILING
        )
        val todayBoard = FriendsRules.buildLeaderboardForDate(
            targetDate = "2026-12-24",
            todayDate = "2026-12-24",
            myProfile = me,
            myReelsForDate = 95,
            myDailyLimit = 50,
            acceptedFriends = listOf(yash)
        )
        assertEquals(listOf("Yashmeet Das", "You"), todayBoard.map { it.displayName })
        assertEquals(listOf(2, 95), todayBoard.map { it.count })

        val ydayBoard = FriendsRules.buildLeaderboardForDate(
            targetDate = "2026-12-23",
            todayDate = "2026-12-24",
            myProfile = me,
            myReelsForDate = 10,
            myDailyLimit = 50,
            acceptedFriends = listOf(yash)
        )
        assertEquals(listOf("You", "Yashmeet Das"), ydayBoard.map { it.displayName })
        assertEquals(listOf(10, 40), ydayBoard.map { it.count })
    }

    @Test
    fun formatDayLabel_handlesTodayYesterdayAndShortDate() {
        assertEquals("Today", FriendsRules.formatDayLabel(0, "Thu, Dec 24"))
        assertEquals("Yesterday", FriendsRules.formatDayLabel(1, "Wed, Dec 23"))
        assertEquals("Tue, Dec 22", FriendsRules.formatDayLabel(2, "Tue, Dec 22"))
    }

    @Test
    fun assignDistinctAvatarIndices_avoidsCollisionsUpToPaletteSize() {
        val ids = (1..7).map { "friend_$it" }
        val assigned = FriendsRules.assignDistinctAvatarIndices("me_id", ids, paletteSize = 8)
        assertEquals(8, assigned.size)
        assertEquals(8, assigned.values.toSet().size)
    }

    @Test
    fun friendDailyStat_syncedAtDefaultsToNullNeverEmptyString() {
        val row = com.brainguard.app.data.FriendDailyStat(
            userId = "u1",
            statDate = "2026-12-24",
            totalReels = 3,
            dailyLimit = 10
        )
        assertNull(row.syncedAt)
    }

    @Test
    fun inactiveDetection_flags24hStaleProfilesAndRanksThemLast() {
        val nowMillis = java.time.Instant.parse("2026-12-24T12:00:00Z").toEpochMilli()
        val activeTs = "2026-12-24T10:00:00+00:00"     // 2h ago
        val justUnder24hTs = "2026-12-23T12:00:01Z"    // 23h 59m 59s ago
        val exact24hTs = "2026-12-23T12:00:00Z"        // 24h ago
        val staleTs = "2026-12-23T08:00:00+00:00"      // 28h ago
        val twoDaysAgoTs = "2026-12-22T11:00:00Z"      // 49h ago

        assertEquals(24L, FriendsRules.UNINSTALL_INACTIVE_HOURS)
        assertEquals(false, FriendsRules.isLikelyUninstalled(activeTs, nowMillis))
        assertEquals(false, FriendsRules.isLikelyUninstalled(justUnder24hTs, nowMillis))
        assertEquals(true, FriendsRules.isLikelyUninstalled(exact24hTs, nowMillis))
        assertEquals(true, FriendsRules.isLikelyUninstalled(staleTs, nowMillis))
        assertEquals(false, FriendsRules.isLikelyUninstalled("", nowMillis))
        assertEquals("1d ago", FriendsRules.formatLastSeen(staleTs, nowMillis))
        assertEquals("2d ago", FriendsRules.formatLastSeen(twoDaysAgoTs, nowMillis))

        val me = FriendProfile(id = "me", username = "bishak", updatedAt = activeTs)
        val ghost = FriendCardData(
            profile = FriendProfile(id = "g1", username = "ghost", displayName = "Ghost", updatedAt = staleTs),
            todayCount = 0,
            weekHistory = emptyList(),
            outcomeVsMe = BattleOutcome.TRAILING
        )
        val activeFriend = FriendCardData(
            profile = FriendProfile(id = "a1", username = "satya", displayName = "Satya", updatedAt = activeTs),
            todayCount = 2,
            weekHistory = emptyList(),
            outcomeVsMe = BattleOutcome.TRAILING
        )
        val todayBoard = FriendsRules.buildLeaderboardForDate(
            targetDate = "2026-12-24",
            todayDate = "2026-12-24",
            myProfile = me,
            myReelsForDate = 10,
            myDailyLimit = 20,
            acceptedFriends = listOf(ghost, activeFriend),
            nowEpochMillis = nowMillis
        )
        // Active friends ranked first by lowest count; inactive friend pushed below with isInactive = true
        assertEquals(listOf("Satya", "You", "Ghost"), todayBoard.map { it.displayName })
        assertEquals(listOf(false, false, true), todayBoard.map { it.isInactive })

        // Historical dates should NOT flag as Inactive
        val ydayBoard = FriendsRules.buildLeaderboardForDate(
            targetDate = "2026-12-23",
            todayDate = "2026-12-24",
            myProfile = me,
            myReelsForDate = 10,
            myDailyLimit = 20,
            acceptedFriends = listOf(ghost),
            nowEpochMillis = nowMillis
        )
        assertEquals(false, ydayBoard.first { it.displayName == "Ghost" }.isInactive)
    }
}

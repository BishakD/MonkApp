package com.brainguard.app

import com.brainguard.app.data.GuardSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyLimitCooldownTest {

    @Test
    fun `never changed limit is unlocked`() {
        val s = GuardSettings(dailyLimit = 20, dailyLimitLastChangedMillis = 0L)
        assertFalse(s.isDailyLimitWeeklyLocked(nowMillis = 1_000_000L))
        assertEquals(0L, s.nextDailyLimitChangeMillis())
    }

    @Test
    fun `recently changed limit is locked for exactly 7 days`() {
        val changedAt = 1_700_000_000_000L
        val s = GuardSettings(dailyLimit = 20, dailyLimitLastChangedMillis = changedAt)
        val expectedUnlock = changedAt + GuardSettings.DAILY_LIMIT_COOLDOWN_MILLIS

        assertEquals(expectedUnlock, s.nextDailyLimitChangeMillis())
        assertTrue(s.isDailyLimitWeeklyLocked(nowMillis = changedAt))
        assertTrue(s.isDailyLimitWeeklyLocked(nowMillis = expectedUnlock - 1L))
        assertFalse(s.isDailyLimitWeeklyLocked(nowMillis = expectedUnlock))
    }

    @Test
    fun `daily limit cooldown remains locked after forward wall-clock jump in same boot`() {
        val changedAt = 1_700_000_000_000L
        val anchorElapsed = 5_000L
        val boot = 42
        val anchor = com.brainguard.app.data.MonotonicAnchor(
            anchorElapsedMillis = anchorElapsed,
            durationMillis = GuardSettings.DAILY_LIMIT_COOLDOWN_MILLIS,
            bootCount = boot
        )
        val s = GuardSettings(
            dailyLimit = 20,
            dailyLimitLastChangedMillis = changedAt,
            dailyLimitAnchor = anchor
        )

        // Jump wall clock forward 30 days while only 1 hour of monotonic time elapsed
        val jumpedWall = changedAt + 30L * 24L * 60L * 60_000L
        val oneHourElapsed = anchorElapsed + 60 * 60_000L
        assertTrue(
            s.isDailyLimitWeeklyLocked(
                nowMillis = jumpedWall,
                elapsedRealtimeMillis = oneHourElapsed,
                bootCount = boot
            )
        )
        assertEquals(
            GuardSettings.DAILY_LIMIT_COOLDOWN_MILLIS - 60 * 60_000L,
            s.dailyLimitCooldownRemainingMillis(
                nowMillis = jumpedWall,
                elapsedRealtimeMillis = oneHourElapsed,
                bootCount = boot
            )
        )

        // Unlocks once full 7 days of monotonic uptime actually elapse
        assertFalse(
            s.isDailyLimitWeeklyLocked(
                nowMillis = changedAt,
                elapsedRealtimeMillis = anchorElapsed + GuardSettings.DAILY_LIMIT_COOLDOWN_MILLIS,
                bootCount = boot
            )
        )
    }

    @Test
    fun `reanchorDeadline enforces monotonic remaining in same boot and clamps across reboot`() {
        val startWall = 1_700_000_000_000L
        val anchor = com.brainguard.app.data.MonotonicAnchor(
            anchorElapsedMillis = 1_000L,
            durationMillis = 60 * 60_000L,
            bootCount = 10
        )

        // Same boot forward jump (+2 days) after 5 min elapsed -> stays 55 min
        val jumpedWall = startWall + 2L * 24L * 60L * 60_000L
        val (newUntilFwd, newAnchorFwd) = anchor.reanchorDeadline(
            wallUntilMillis = startWall + 60 * 60_000L,
            nowMillis = jumpedWall,
            currentElapsedMillis = 1_000L + 5 * 60_000L,
            currentBootCount = 10
        )
        assertEquals(jumpedWall + 55 * 60_000L, newUntilFwd)
        assertEquals(55 * 60_000L, newAnchorFwd.durationMillis)
        assertEquals(10, newAnchorFwd.bootCount)

        // Same boot backward jump (-1 day) after 10 min elapsed -> stays 50 min (never extended!)
        val backWall = startWall - 24L * 60L * 60_000L
        val (newUntilBack, newAnchorBack) = anchor.reanchorDeadline(
            wallUntilMillis = startWall + 60 * 60_000L,
            nowMillis = backWall,
            currentElapsedMillis = 1_000L + 10 * 60_000L,
            currentBootCount = 10
        )
        assertEquals(backWall + 50 * 60_000L, newUntilBack)
        assertEquals(50 * 60_000L, newAnchorBack.durationMillis)

        // Reboot with backward clock jump -> clamped to prior durationMillis (60 min)
        val (newUntilReboot, newAnchorReboot) = anchor.reanchorDeadline(
            wallUntilMillis = startWall + 60 * 60_000L,
            nowMillis = backWall,
            currentElapsedMillis = 20_000L,
            currentBootCount = 11
        )
        assertEquals(backWall + 60 * 60_000L, newUntilReboot)
        assertEquals(60 * 60_000L, newAnchorReboot.durationMillis)
        assertEquals(11, newAnchorReboot.bootCount)

        // Legacy unset anchor seeds monotonic anchor from remaining wall time
        val legacy = com.brainguard.app.data.MonotonicAnchor()
        val (legacyUntil, legacyAnchor) = legacy.reanchorDeadline(
            wallUntilMillis = startWall + 30 * 60_000L,
            nowMillis = startWall,
            currentElapsedMillis = 5_000L,
            currentBootCount = 12
        )
        assertEquals(startWall + 30 * 60_000L, legacyUntil)
        assertEquals(30 * 60_000L, legacyAnchor.durationMillis)
        assertEquals(12, legacyAnchor.bootCount)
    }
}

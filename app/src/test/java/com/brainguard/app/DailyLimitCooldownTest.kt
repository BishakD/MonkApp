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
}

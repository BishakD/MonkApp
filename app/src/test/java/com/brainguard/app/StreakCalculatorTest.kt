package com.brainguard.app

import com.brainguard.app.data.DailyStatEntity
import com.brainguard.app.data.StreakCalculator
import com.brainguard.app.data.StreakDayStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {

    @Test
    fun streakCountsConsecutiveDaysUnderLimit() {
        val today = LocalDate.of(2026, 12, 23)
        val start = today.minusDays(4)
        val days = (0L..4L).map { offset ->
            DailyStatEntity(epochDay = start.plusDays(offset).toEpochDay(), totalReels = 6, dailyLimitSnapshot = 10)
        }
        val snap = StreakCalculator.calculate(
            allDays = days,
            currentDailyLimit = 10,
            setupEpochDay = start.toEpochDay(),
            freezesLeft = 2,
            lastRefillWeekEpochDay = StreakCalculator.mondayOf(today).toEpochDay(),
            storedBestStreak = 0,
            today = today
        )
        assertEquals(5, snap.currentStreak)
        assertEquals(5, snap.bestStreak)
        assertEquals(2, snap.freezesLeft)
        assertTrue(snap.todayQualifies)
    }

    @Test
    fun missedDaysConsumeFreezeTokensBeforeBreaking() {
        val today = LocalDate.of(2026, 12, 23)
        val start = today.minusDays(3)
        val days = listOf(
            DailyStatEntity(start.toEpochDay(), totalReels = 4, dailyLimitSnapshot = 10),
            DailyStatEntity(start.plusDays(1).toEpochDay(), totalReels = 25, dailyLimitSnapshot = 10), // freeze 1
            DailyStatEntity(start.plusDays(2).toEpochDay(), totalReels = 30, dailyLimitSnapshot = 10), // freeze 2
            DailyStatEntity(today.toEpochDay(), totalReels = 0, dailyLimitSnapshot = 10)
        )
        val snap = StreakCalculator.calculate(
            allDays = days,
            currentDailyLimit = 10,
            setupEpochDay = start.toEpochDay(),
            freezesLeft = 2,
            lastRefillWeekEpochDay = StreakCalculator.mondayOf(today).toEpochDay(),
            storedBestStreak = 0,
            today = today
        )
        assertEquals(4, snap.currentStreak)
        assertEquals(0, snap.freezesLeft)
        assertEquals(StreakDayStatus.FROZEN, snap.dayStatuses[start.plusDays(1)])
        assertEquals(StreakDayStatus.FROZEN, snap.dayStatuses[start.plusDays(2)])
    }

    @Test
    fun mondayRefillsFreezesBackToTwo() {
        val lastMonday = LocalDate.of(2026, 12, 14)
        val nextMonday = LocalDate.of(2026, 12, 21)
        val (freezes, weekEpoch) = StreakCalculator.effectiveFreezesLeft(
            storedFreezes = 0,
            lastRefillWeekEpochDay = lastMonday.toEpochDay(),
            today = nextMonday
        )
        assertEquals(2, freezes)
        assertEquals(nextMonday.toEpochDay(), weekEpoch)
    }

    @Test
    fun brokenStreakIsWonBackWithinThreeDaysAtHalfLimit() {
        val today = LocalDate.of(2026, 12, 23)
        val start = today.minusDays(3)
        val days = listOf(
            DailyStatEntity(start.toEpochDay(), totalReels = 2, dailyLimitSnapshot = 10),
            DailyStatEntity(start.plusDays(1).toEpochDay(), totalReels = 5, dailyLimitSnapshot = 10),
            DailyStatEntity(start.plusDays(2).toEpochDay(), totalReels = 40, dailyLimitSnapshot = 10), // broke!
            DailyStatEntity(today.toEpochDay(), totalReels = 3, dailyLimitSnapshot = 10)              // <=5 wins back!
        )
        val snap = StreakCalculator.calculate(
            allDays = days,
            currentDailyLimit = 10,
            setupEpochDay = start.toEpochDay(),
            freezesLeft = 0,
            lastRefillWeekEpochDay = StreakCalculator.mondayOf(today).toEpochDay(),
            storedBestStreak = 0,
            today = today
        )
        assertTrue(snap.winBackActive)
        assertEquals(5, snap.winBackTargetCount)
        assertEquals(3, snap.currentStreak)
        assertFalse(snap.dayStatuses[start.plusDays(2)] == StreakDayStatus.HIT)
    }
}

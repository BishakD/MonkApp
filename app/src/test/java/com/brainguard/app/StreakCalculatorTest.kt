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
    fun streakCountsConsecutiveDaysStrictlyUnderLimit() {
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
            lastRefillWeekEpochDay = StreakCalculator.monthStartOf(today).toEpochDay(),
            storedBestStreak = 0,
            today = today
        )
        assertEquals(5, snap.currentStreak)
        assertEquals(5, snap.bestStreak)
        assertEquals(2, snap.freezesLeft)
        assertTrue(snap.todayQualifies)
    }

    @Test
    fun hittingExactDailyLimitConsumesStreakSaverOrBreaks() {
        val today = LocalDate.of(2026, 12, 23)
        val start = today.minusDays(2)
        val days = listOf(
            DailyStatEntity(start.toEpochDay(), totalReels = 5, dailyLimitSnapshot = 20),
            DailyStatEntity(start.plusDays(1).toEpochDay(), totalReels = 20, dailyLimitSnapshot = 20), // hit limit -> saver 1
            DailyStatEntity(today.toEpochDay(), totalReels = 20, dailyLimitSnapshot = 20)              // hit limit today -> saver 2
        )
        val snap = StreakCalculator.calculate(
            allDays = days,
            currentDailyLimit = 20,
            setupEpochDay = start.toEpochDay(),
            freezesLeft = 2,
            lastRefillWeekEpochDay = StreakCalculator.monthStartOf(today).toEpochDay(),
            storedBestStreak = 0,
            today = today
        )
        assertEquals(3, snap.currentStreak)
        assertEquals(0, snap.freezesLeft)
        assertFalse(snap.todayQualifies)
        assertEquals(StreakDayStatus.FROZEN, snap.dayStatuses[start.plusDays(1)])
        assertEquals(StreakDayStatus.FROZEN, snap.dayStatuses[today])
    }

    @Test
    fun newMonthRefillsStreakSaversBackToTwo() {
        val dec = LocalDate.of(2026, 12, 1)
        val jan = LocalDate.of(2027, 1, 1)
        val (freezes, refillEpoch) = StreakCalculator.effectiveFreezesLeft(
            storedFreezes = 0,
            lastRefillEpochDay = dec.toEpochDay(),
            today = jan
        )
        assertEquals(2, freezes)
        assertEquals(jan.toEpochDay(), refillEpoch)
    }

    @Test
    fun missingBeyondTwoMonthlySaversResetsStreakToZeroWithNoWinBack() {
        val today = LocalDate.of(2026, 12, 25)
        val start = today.minusDays(5)
        val days = listOf(
            DailyStatEntity(start.toEpochDay(), totalReels = 2, dailyLimitSnapshot = 10),                // day 1
            DailyStatEntity(start.plusDays(1).toEpochDay(), totalReels = 5, dailyLimitSnapshot = 10),    // day 2
            DailyStatEntity(start.plusDays(2).toEpochDay(), totalReels = 40, dailyLimitSnapshot = 10),   // saver 1 -> day 3
            DailyStatEntity(start.plusDays(3).toEpochDay(), totalReels = 40, dailyLimitSnapshot = 10),   // saver 2 -> day 4
            DailyStatEntity(start.plusDays(4).toEpochDay(), totalReels = 40, dailyLimitSnapshot = 10),   // 3rd miss -> broke!
            DailyStatEntity(today.toEpochDay(), totalReels = 1, dailyLimitSnapshot = 10)                 // starts fresh at day 1 (no win-back!)
        )
        val snap = StreakCalculator.calculate(
            allDays = days,
            currentDailyLimit = 10,
            setupEpochDay = start.toEpochDay(),
            freezesLeft = 2,
            lastRefillWeekEpochDay = StreakCalculator.monthStartOf(today).toEpochDay(),
            storedBestStreak = 0,
            today = today
        )
        assertEquals(1, snap.currentStreak)
        assertEquals(4, snap.bestStreak)
        assertEquals(0, snap.freezesLeft)
        assertEquals(StreakDayStatus.MISSED, snap.dayStatuses[start.plusDays(4)])
    }

    @Test
    fun repeatedCalculationWithMissedDayIsConsistentAndCrossMonthResetsSavers() {
        val today = LocalDate.of(2026, 12, 26)
        val novDay = LocalDate.of(2026, 11, 28)
        val days = listOf(
            DailyStatEntity(novDay.toEpochDay(), totalReels = 5, dailyLimitSnapshot = 10),
            DailyStatEntity(novDay.plusDays(1).toEpochDay(), totalReels = 50, dailyLimitSnapshot = 10), // Nov saver 1
            DailyStatEntity(novDay.plusDays(2).toEpochDay(), totalReels = 50, dailyLimitSnapshot = 10), // Nov saver 2
            DailyStatEntity(LocalDate.of(2026, 12, 24).toEpochDay(), totalReels = 3, dailyLimitSnapshot = 10),
            DailyStatEntity(LocalDate.of(2026, 12, 25).toEpochDay(), totalReels = 40, dailyLimitSnapshot = 10), // Dec saver 1 (fresh month!)
            DailyStatEntity(today.toEpochDay(), totalReels = 0, dailyLimitSnapshot = 10)
        )
        val first = StreakCalculator.calculate(
            allDays = days,
            currentDailyLimit = 10,
            setupEpochDay = novDay.toEpochDay(),
            freezesLeft = StreakCalculator.MAX_MONTHLY_FREEZES,
            lastRefillWeekEpochDay = StreakCalculator.monthStartOf(today).toEpochDay(),
            storedBestStreak = 0,
            today = today
        )
        val second = StreakCalculator.calculate(
            allDays = days,
            currentDailyLimit = 10,
            setupEpochDay = novDay.toEpochDay(),
            freezesLeft = StreakCalculator.MAX_MONTHLY_FREEZES,
            lastRefillWeekEpochDay = StreakCalculator.monthStartOf(today).toEpochDay(),
            storedBestStreak = first.bestStreak,
            today = today
        )
        assertEquals(first.currentStreak, second.currentStreak)
        assertEquals(first.freezesLeft, second.freezesLeft)
        assertEquals(1, first.freezesLeft) // Dec had 2 fresh savers, used 1 on Dec 25 -> 1 left
        assertEquals(StreakDayStatus.FROZEN, first.dayStatuses[LocalDate.of(2026, 12, 25)])
    }

    @Test
    fun untrackedDaysAfterSetupCountAsHitWithZeroReels() {
        val today = LocalDate.of(2026, 12, 28)
        val start = today.minusDays(3)
        // Only setup day and today were logged; the 2 intervening days had 0 reels watched (no DB row).
        val days = listOf(
            DailyStatEntity(start.toEpochDay(), totalReels = 4, dailyLimitSnapshot = 10),
            DailyStatEntity(today.toEpochDay(), totalReels = 2, dailyLimitSnapshot = 10)
        )
        val snap = StreakCalculator.calculate(
            allDays = days,
            currentDailyLimit = 10,
            setupEpochDay = start.toEpochDay(),
            freezesLeft = StreakCalculator.MAX_MONTHLY_FREEZES,
            lastRefillWeekEpochDay = StreakCalculator.monthStartOf(today).toEpochDay(),
            storedBestStreak = 0,
            today = today
        )
        assertEquals(4, snap.currentStreak)
        assertEquals(4, snap.bestStreak)
        assertEquals(2, snap.freezesLeft)
        assertEquals(StreakDayStatus.HIT, snap.dayStatuses[start.plusDays(1)])
        assertEquals(StreakDayStatus.HIT, snap.dayStatuses[start.plusDays(2)])
    }
}

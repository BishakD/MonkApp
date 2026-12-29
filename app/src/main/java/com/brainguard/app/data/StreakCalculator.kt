package com.brainguard.app.data

import java.time.LocalDate
import java.time.YearMonth

/**
 * Pure Kotlin streak engine for NekoNap:
 * - Streak starts at 0 and climbs day 1, day 2, day 3... for each day strictly UNDER dailyLimit (totalReels < dailyLimit).
 * - Untracked days (`entry == null` on or after `setupEpochDay`) intentionally count as `HIT`:
 *   if no reels were logged, `totalReels` is 0 (< `dailyLimit`), so abstaining or staying off short-form feeds counts as a win.
 * - Hitting or exceeding dailyLimit consumes 1 of 2 monthly streak savers (freezes).
 * - 2 streak savers per calendar month, automatically refilled on the 1st of each month.
 * - Monthly saver balance is derived purely from Room history (never stored in DataStore, avoiding double-charges).
 * - If no streak savers remain, the whole streak resets to 0 immediately (no win-back).
 * - All-time bestStreak is always preserved.
 */
object StreakCalculator {
    const val MAX_MONTHLY_FREEZES = 2
    const val MAX_WEEKLY_FREEZES = MAX_MONTHLY_FREEZES

    fun monthStartOf(date: LocalDate): LocalDate = date.withDayOfMonth(1)

    // Backwards-compatible alias kept for existing callers/tests
    fun mondayOf(date: LocalDate): LocalDate = monthStartOf(date)

    fun effectiveFreezesLeft(
        storedFreezes: Int,
        lastRefillEpochDay: Long,
        today: LocalDate
    ): Pair<Int, Long> {
        val currentMonthStart = monthStartOf(today).toEpochDay()
        val lastMonth = runCatching { YearMonth.from(LocalDate.ofEpochDay(lastRefillEpochDay)) }.getOrNull()
        val currentMonth = YearMonth.from(today)
        return if (lastMonth == null || currentMonth.isAfter(lastMonth)) {
            MAX_MONTHLY_FREEZES to currentMonthStart
        } else {
            storedFreezes.coerceIn(0, MAX_MONTHLY_FREEZES) to currentMonthStart
        }
    }

    fun calculate(
        allDays: List<DailyStatEntity>,
        currentDailyLimit: Int,
        setupEpochDay: Long,
        freezesLeft: Int,
        lastRefillWeekEpochDay: Long,
        storedBestStreak: Int,
        today: LocalDate = LocalDate.now()
    ): StreakSnapshot {
        val safeLimit = currentDailyLimit.coerceAtLeast(1)
        val (availableFreezes, _) = effectiveFreezesLeft(freezesLeft, lastRefillWeekEpochDay, today)

        val statsByDay = allDays.associateBy { it.epochDay }
        val startEpoch = minOf(setupEpochDay, allDays.minOfOrNull { it.epochDay } ?: today.toEpochDay())
        val startDate = LocalDate.ofEpochDay(startEpoch)
        val statuses = mutableMapOf<LocalDate, StreakDayStatus>()

        var runningStreak = 0
        var best = storedBestStreak
        var activeMonth = YearMonth.from(startDate)
        var remainingFreezes = if (activeMonth == YearMonth.from(today)) availableFreezes else MAX_MONTHLY_FREEZES

        var cursor = startDate
        while (!cursor.isAfter(today)) {
            val cursorMonth = YearMonth.from(cursor)
            if (cursorMonth != activeMonth) {
                activeMonth = cursorMonth
                remainingFreezes = if (cursorMonth == YearMonth.from(today)) availableFreezes else MAX_MONTHLY_FREEZES
            }
            val epoch = cursor.toEpochDay()
            val entry = statsByDay[epoch]
            val isToday = cursor == today
            val limit = if (isToday) safeLimit else (entry?.dailyLimitSnapshot ?: safeLimit).coerceAtLeast(1)
            val count = entry?.totalReels ?: 0
            val underLimit = count < limit

            if (isToday) {
                if (underLimit) {
                    statuses[cursor] = StreakDayStatus.HIT
                    best = maxOf(best, runningStreak + 1)
                } else {
                    // Hit/exceeded daily limit today: auto-save with 1 monthly streak saver if available
                    if (remainingFreezes > 0 && runningStreak > 0) {
                        statuses[cursor] = StreakDayStatus.FROZEN
                        remainingFreezes -= 1
                    } else {
                        statuses[cursor] = StreakDayStatus.MISSED
                        runningStreak = 0
                    }
                }
            } else {
                when {
                    entry?.usedFreeze == true -> {
                        statuses[cursor] = StreakDayStatus.FROZEN
                        runningStreak += 1
                    }
                    underLimit -> {
                        statuses[cursor] = StreakDayStatus.HIT
                        runningStreak += 1
                    }
                    remainingFreezes > 0 && runningStreak > 0 -> {
                        statuses[cursor] = StreakDayStatus.FROZEN
                        remainingFreezes -= 1
                        runningStreak += 1
                    }
                    else -> {
                        statuses[cursor] = StreakDayStatus.MISSED
                        runningStreak = 0
                    }
                }
                best = maxOf(best, runningStreak)
            }
            cursor = cursor.plusDays(1)
        }

        val todayStat = statsByDay[today.toEpochDay()]
        val todayCount = todayStat?.totalReels ?: 0
        val todayQualifies = todayCount < safeLimit
        val todaySaved = statuses[today] == StreakDayStatus.FROZEN
        val displayStreak = when {
            todayQualifies -> runningStreak + 1
            todaySaved -> runningStreak + 1
            else -> runningStreak
        }

        return StreakSnapshot(
            currentStreak = displayStreak,
            bestStreak = maxOf(best, displayStreak),
            freezesLeft = remainingFreezes,
            todayQualifies = todayQualifies,
            dayStatuses = statuses
        )
    }
}

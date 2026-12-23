package com.brainguard.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Pure Kotlin streak engine implementing the exact mechanics seen in BrainPal:
 * - Streak stays lit each day totalReels <= dailyLimit
 * - 2 streak freezes available, refilled every Monday
 * - Automatic freeze applied on missed days while freezes remain
 * - Win-back rule: if streak breaks, a day at <= floor(limit / 2) within 3 days restores it!
 */
object StreakCalculator {
    const val MAX_WEEKLY_FREEZES = 2
    const val WIN_BACK_WINDOW_DAYS = 3

    fun mondayOf(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun effectiveFreezesLeft(
        storedFreezes: Int,
        lastRefillWeekEpochDay: Long,
        today: LocalDate
    ): Pair<Int, Long> {
        val currentMonday = mondayOf(today).toEpochDay()
        return if (currentMonday > lastRefillWeekEpochDay) {
            MAX_WEEKLY_FREEZES to currentMonday
        } else {
            storedFreezes.coerceIn(0, MAX_WEEKLY_FREEZES) to lastRefillWeekEpochDay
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
        val winBackTarget = (safeLimit / 2).coerceAtLeast(1)
        val (availableFreezes, _) = effectiveFreezesLeft(freezesLeft, lastRefillWeekEpochDay, today)

        val statsByDay = allDays.associateBy { it.epochDay }
        val startEpoch = minOf(setupEpochDay, allDays.minOfOrNull { it.epochDay } ?: today.toEpochDay())
        val startDate = LocalDate.ofEpochDay(startEpoch)
        val statuses = mutableMapOf<LocalDate, StreakDayStatus>()

        var runningStreak = 0
        var best = storedBestStreak
        var remainingFreezes = availableFreezes
        var brokenStreakValue = 0
        var daysSinceBreak = 0
        var winBackEligible = false

        var cursor = startDate
        while (!cursor.isAfter(today)) {
            val epoch = cursor.toEpochDay()
            val entry = statsByDay[epoch]
            val isToday = cursor == today
            val limit = entry?.dailyLimitSnapshot ?: safeLimit
            val count = entry?.totalReels ?: 0

            if (isToday) {
                if (count <= limit) {
                    statuses[cursor] = StreakDayStatus.HIT
                    if (winBackEligible && count <= winBackTarget) {
                        // Pending win-back keeps streak lit
                        best = maxOf(best, brokenStreakValue + 1)
                    } else {
                        best = maxOf(best, runningStreak + 1)
                    }
                } else {
                    statuses[cursor] = StreakDayStatus.MISSED
                }
            } else {
                when {
                    entry?.usedFreeze == true -> {
                        statuses[cursor] = StreakDayStatus.FROZEN
                        runningStreak += 1
                    }
                    count <= limit -> {
                        statuses[cursor] = StreakDayStatus.HIT
                        if (winBackEligible && daysSinceBreak <= WIN_BACK_WINDOW_DAYS && count <= winBackTarget) {
                            runningStreak = brokenStreakValue + 1
                            winBackEligible = false
                            brokenStreakValue = 0
                            daysSinceBreak = 0
                        } else {
                            if (winBackEligible) {
                                daysSinceBreak += 1
                                if (daysSinceBreak > WIN_BACK_WINDOW_DAYS) {
                                    winBackEligible = false
                                    brokenStreakValue = 0
                                }
                            }
                            runningStreak += 1
                        }
                    }
                    remainingFreezes > 0 && runningStreak > 0 -> {
                        statuses[cursor] = StreakDayStatus.FROZEN
                        remainingFreezes -= 1
                        runningStreak += 1
                    }
                    else -> {
                        statuses[cursor] = StreakDayStatus.MISSED
                        if (runningStreak > 0) {
                            brokenStreakValue = runningStreak
                            winBackEligible = true
                            daysSinceBreak = 1
                        } else if (winBackEligible) {
                            daysSinceBreak += 1
                            if (daysSinceBreak > WIN_BACK_WINDOW_DAYS) {
                                winBackEligible = false
                                brokenStreakValue = 0
                            }
                        }
                        runningStreak = 0
                    }
                }
                best = maxOf(best, runningStreak)
            }
            cursor = cursor.plusDays(1)
        }

        val todayStat = statsByDay[today.toEpochDay()]
        val todayCount = todayStat?.totalReels ?: 0
        val todayQualifies = todayCount <= safeLimit
        val displayStreak = when {
            todayQualifies && winBackEligible -> brokenStreakValue + 1
            todayQualifies -> runningStreak + 1
            else -> runningStreak
        }
        val winBackDaysLeft = if (winBackEligible) {
            (WIN_BACK_WINDOW_DAYS - daysSinceBreak + 1).coerceIn(1, WIN_BACK_WINDOW_DAYS)
        } else 0

        return StreakSnapshot(
            currentStreak = displayStreak,
            bestStreak = maxOf(best, displayStreak),
            freezesLeft = remainingFreezes,
            todayQualifies = todayQualifies,
            winBackActive = winBackEligible,
            winBackDaysLeft = winBackDaysLeft,
            winBackTargetCount = winBackTarget,
            dayStatuses = statuses
        )
    }
}

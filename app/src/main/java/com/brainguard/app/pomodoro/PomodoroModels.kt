package com.brainguard.app.pomodoro

import androidx.compose.runtime.Immutable
import java.util.UUID
import kotlin.math.ceil

enum class PomodoroPhase {
    FOCUS,
    BREAK
}

enum class PomodoroStatus {
    RUNNING,
    PAUSED,
    RINGING,
    COMPLETED
}

@Immutable
data class PomodoroSegment(
    val phase: PomodoroPhase,
    val roundNumber: Int,
    val totalRounds: Int,
    val durationMillis: Long
) {
    val durationMinutes: Int get() = (durationMillis / 60_000L).toInt()
}

@Immutable
data class PomodoroPreset(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val focusMinutes: Int,
    val breakMinutes: Int,
    val totalMinutes: Int,
    val isDefault: Boolean = false
) {
    val segments: List<PomodoroSegment>
        get() = PomodoroSchedule.buildSegments(focusMinutes, breakMinutes, totalMinutes)

    val roundCount: Int
        get() = segments.count { it.phase == PomodoroPhase.FOCUS }
}

@Immutable
data class PomodoroActiveState(
    val presetId: String,
    val label: String,
    val focusMinutes: Int,
    val breakMinutes: Int,
    val totalMinutes: Int,
    val status: PomodoroStatus,
    val segmentIndex: Int,
    val segmentRemainingMillis: Long,
    val segmentEndTimeMillis: Long,
    val ringStartedAtMillis: Long = 0L,
    val ringReason: String = "",
    val finishSessionAfterRing: Boolean = false,
    val extraSegmentMillis: Long = 0L,
    // Tracks cumulative +1 min extensions across segments so completion notifications stay accurate after extraSegmentMillis resets.
    val totalExtraMillis: Long = 0L,
    // Tracks credited FOCUS millis for the current segment and when the current RUNNING FOCUS stretch started.
    val focusSegmentCreditedMillis: Long = 0L,
    val focusRunStartedAtMillis: Long = 0L,
    // Focus-Synced Strict Mode flags (default false for Gson backward compatibility).
    val focusStrictEnabled: Boolean = false,
    val focusStrictDisableStop: Boolean = false
) {
    val segments: List<PomodoroSegment>
        get() = PomodoroSchedule.buildSegments(focusMinutes, breakMinutes, totalMinutes)

    val currentSegment: PomodoroSegment?
        get() = segments.getOrNull(segmentIndex)

    val nextSegment: PomodoroSegment?
        get() = segments.getOrNull(segmentIndex + 1)

    val effectiveTotalMinutes: Int
        get() = totalMinutes + (maxOf(totalExtraMillis, extraSegmentMillis).coerceAtLeast(0L) / 60_000L).toInt()

    /**
     * Returns true when Focus-Synced Strict Mode should actively block Nap Mode apps and Reels:
     * - false if disabled or COMPLETED
     * - true during any FOCUS segment (RUNNING, PAUSED, or RINGING) so pausing cannot unlock apps
     * - true during BREAK when RINGING so apps re-lock immediately at 0:00 before dismissing chime
     * - false during an active BREAK (RUNNING or PAUSED)
     */
    fun isFocusStrictBlockingNow(): Boolean {
        if (!focusStrictEnabled || status == PomodoroStatus.COMPLETED) return false
        val phase = currentSegment?.phase ?: return false
        return when (phase) {
            PomodoroPhase.FOCUS -> true
            PomodoroPhase.BREAK -> status == PomodoroStatus.RINGING
        }
    }

    fun segmentRemainingAt(nowMillis: Long): Long {
        return when (status) {
            PomodoroStatus.RUNNING -> (segmentEndTimeMillis - nowMillis).coerceAtLeast(0L)
            PomodoroStatus.PAUSED -> segmentRemainingMillis.coerceAtLeast(0L)
            PomodoroStatus.RINGING, PomodoroStatus.COMPLETED -> 0L
        }
    }

    fun segmentProgressAt(nowMillis: Long): Float {
        val seg = currentSegment ?: return 1f
        val dur = (seg.durationMillis + extraSegmentMillis.coerceAtLeast(0L)).coerceAtLeast(1L)
        val rem = segmentRemainingAt(nowMillis)
        return ((dur - rem).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    }

    fun totalRemainingAt(nowMillis: Long): Long {
        val segs = segments
        if (segmentIndex >= segs.size || status == PomodoroStatus.COMPLETED) return 0L
        val currentRem = segmentRemainingAt(nowMillis)
        var future = 0L
        for (i in (segmentIndex + 1) until segs.size) {
            future += segs[i].durationMillis
        }
        return (currentRem + future).coerceAtLeast(0L)
    }

    fun estimatedEndTimeMillis(nowMillis: Long): Long {
        return nowMillis + totalRemainingAt(nowMillis)
    }
}

object PomodoroSchedule {
    const val MIN_FOCUS_MINUTES = 1
    const val MAX_FOCUS_MINUTES = 180
    const val MIN_BREAK_MINUTES = 0
    const val MAX_BREAK_MINUTES = 60
    const val MIN_LAPS = 1
    const val MAX_LAPS = 12
    const val MIN_TOTAL_MINUTES = 5
    const val MAX_TOTAL_MINUTES = 2880 // 48 hours (covers 12 laps of 180m focus + 11 x 60m break = 2820m)
    const val RING_DURATION_MILLIS = 60_000L

    /**
     * Computes exact total duration for [laps] focus rounds:
     * - When [breakMinutes] > 0: returns `N * focus + (N - 1) * brk` so N focus segments
     *   are separated by N - 1 breaks, ending cleanly on Focus with `roundCount == N`.
     * - When [breakMinutes] == 0: returns `focus` (a single continuous focus segment).
     */
    fun totalMinutesForLaps(
        focusMinutes: Int,
        breakMinutes: Int,
        laps: Int
    ): Int {
        val focus = focusMinutes.coerceIn(MIN_FOCUS_MINUTES, MAX_FOCUS_MINUTES)
        val brk = breakMinutes.coerceIn(MIN_BREAK_MINUTES, MAX_BREAK_MINUTES)
        val safeLaps = laps.coerceIn(MIN_LAPS, MAX_LAPS)
        return if (brk > 0) {
            safeLaps * focus + (safeLaps - 1) * brk
        } else {
            focus
        }
    }

    /**
     * Builds an exact sequence of FOCUS and BREAK segments totaling [totalMinutes].
     * Example: 25m focus, 5m break, 180m total -> 6 cycles of (F25, B5) = 180m.
     * Example: 25m focus, 5m break, 75m total  -> F25, B5, F25, B5, F15 = 75m.
     * If a tiny leftover falls on a break at the end, it is converted to a focus cap or trimmed
     * cleanly so the session always totals exactly [totalMinutes] and feels purposeful.
     */
    fun buildSegments(
        focusMinutes: Int,
        breakMinutes: Int,
        totalMinutes: Int
    ): List<PomodoroSegment> {
        val focus = focusMinutes.coerceIn(MIN_FOCUS_MINUTES, MAX_FOCUS_MINUTES)
        val brk = breakMinutes.coerceIn(MIN_BREAK_MINUTES, MAX_BREAK_MINUTES)
        val total = totalMinutes.coerceIn(focus.coerceAtLeast(1), MAX_TOTAL_MINUTES)

        if (brk == 0) {
            return listOf(
                PomodoroSegment(
                    phase = PomodoroPhase.FOCUS,
                    roundNumber = 1,
                    totalRounds = 1,
                    durationMillis = total * 60_000L
                )
            )
        }

        val raw = mutableListOf<Pair<PomodoroPhase, Int>>()
        var remaining = total
        while (remaining > 0) {
            val fDur = minOf(focus, remaining)
            raw += PomodoroPhase.FOCUS to fDur
            remaining -= fDur
            if (remaining > 0) {
                val bDur = minOf(brk, remaining)
                // If only the break remains with less than a full break left, fold it into final focus
                // only when total remaining is strictly smaller than 1 break and > 0.
                if (remaining == bDur && bDur < brk) {
                    val last = raw.removeAt(raw.lastIndex)
                    raw += PomodoroPhase.FOCUS to (last.second + bDur)
                    remaining = 0
                } else {
                    raw += PomodoroPhase.BREAK to bDur
                    remaining -= bDur
                }
            }
        }

        val totalRounds = raw.count { it.first == PomodoroPhase.FOCUS }.coerceAtLeast(1)
        var round = 0
        return raw.map { (phase, mins) ->
            if (phase == PomodoroPhase.FOCUS) round += 1
            PomodoroSegment(
                phase = phase,
                roundNumber = round.coerceAtLeast(1),
                totalRounds = totalRounds,
                durationMillis = mins * 60_000L
            )
        }
    }

    fun defaultPresets(): List<PomodoroPreset> = listOf(
        PomodoroPreset(
            id = "preset_classic_25_5_3h",
            label = "Classic",
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 180,
            isDefault = true
        ),
        PomodoroPreset(
            id = "preset_deep_50_10_3h",
            label = "Deep Work",
            focusMinutes = 50,
            breakMinutes = 10,
            totalMinutes = 180,
            isDefault = true
        ),
        PomodoroPreset(
            id = "preset_sprint_15_3_1h",
            label = "Quick Sprint",
            focusMinutes = 15,
            breakMinutes = 3,
            totalMinutes = 60,
            isDefault = true
        )
    )

    fun formatClock(millis: Long): String {
        val safeSec = ceil(millis.coerceAtLeast(0L) / 1000.0).toLong()
        val hours = safeSec / 3600L
        val mins = (safeSec % 3600L) / 60L
        val secs = safeSec % 60L
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }

    fun formatCompactDuration(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatRemainingMillisCompact(millis: Long): String {
        val totalMins = ceil(millis.coerceAtLeast(0L) / 60_000.0).toInt()
        return formatCompactDuration(totalMins)
    }

    /**
     * Formats exclusive daily Focus Time floored to whole minutes:
     * `< 1m` -> `"0m"`, `30m` -> `"30m"`, `60m` -> `"1h"`, `90m` -> `"1h 30m"`.
     */
    fun formatFocusDuration(millis: Long): String {
        val totalMins = (millis.coerceAtLeast(0L) / 60_000L).toInt()
        return formatCompactDuration(totalMins)
    }

    /** Lazily resets persisted daily focus millis when the local epochDay rolls over. */
    fun rolloverFocusDay(
        storedEpochDay: Long,
        storedMillis: Long,
        todayEpochDay: Long
    ): Pair<Long, Long> {
        return if (storedEpochDay == todayEpochDay) {
            todayEpochDay to storedMillis.coerceAtLeast(0L)
        } else {
            todayEpochDay to 0L
        }
    }

    /** Applies a delta to today's focus total, resetting first if the stored epochDay changed. */
    fun applyFocusDelta(
        storedEpochDay: Long,
        storedMillis: Long,
        deltaMillis: Long,
        todayEpochDay: Long
    ): Pair<Long, Long> {
        val (day, base) = rolloverFocusDay(storedEpochDay, storedMillis, todayEpochDay)
        val safeDelta = deltaMillis.coerceAtLeast(0L)
        return day to (base + safeDelta)
    }

    fun summarizeTotals(segments: List<PomodoroSegment>): Pair<Int, Int> {
        var focusMins = 0
        var breakMins = 0
        for (seg in segments) {
            if (seg.phase == PomodoroPhase.FOCUS) focusMins += seg.durationMinutes
            else breakMins += seg.durationMinutes
        }
        return focusMins to breakMins
    }
}

/**
 * Computes creditable elapsed millis for the currently running FOCUS segment, strictly
 * excluding BREAK segments, non-RUNNING states, legacy states without a run timestamp,
 * and clamping against remaining creditable segment duration (including +1m extensions).
 */
fun computeFocusCreditDelta(
    state: PomodoroActiveState,
    nowMillis: Long
): Long {
    if (state.status != PomodoroStatus.RUNNING) return 0L
    val seg = state.currentSegment ?: return 0L
    if (seg.phase != PomodoroPhase.FOCUS) return 0L
    val runStart = state.focusRunStartedAtMillis
    if (runStart <= 0L) return 0L
    val totalSegmentMillis = (seg.durationMillis + state.extraSegmentMillis.coerceAtLeast(0L)).coerceAtLeast(0L)
    val remainingCreditable = (totalSegmentMillis - state.focusSegmentCreditedMillis.coerceAtLeast(0L)).coerceAtLeast(0L)
    return (nowMillis - runStart).coerceIn(0L, remainingCreditable)
}

/**
 * Pure helper combining persisted daily Focus Time with any live un-persisted elapsed millis
 * from the active RUNNING FOCUS segment (zero disk writes while the timer runs).
 */
fun liveTodayFocusMillis(
    storedTodayMillis: Long,
    activeState: PomodoroActiveState?,
    nowMillis: Long
): Long {
    val base = storedTodayMillis.coerceAtLeast(0L)
    if (activeState == null) return base
    return base + computeFocusCreditDelta(activeState, nowMillis)
}

package com.brainguard.app.pomodoro

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PomodoroModelsTest {

    @Test
    fun `classic 25-5 over 3 hours builds 6 exact cycles totaling 180 minutes`() {
        val segments = PomodoroSchedule.buildSegments(
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 180
        )
        assertEquals(12, segments.size)
        assertEquals(6, segments.count { it.phase == PomodoroPhase.FOCUS })
        assertEquals(6, segments.count { it.phase == PomodoroPhase.BREAK })
        assertEquals(180 * 60_000L, segments.sumOf { it.durationMillis })
        assertEquals(PomodoroPhase.FOCUS, segments.first().phase)
        assertEquals(1, segments.first().roundNumber)
        assertEquals(6, segments.first().totalRounds)
        assertEquals(PomodoroPhase.BREAK, segments.last().phase)
        assertEquals(6, segments.last().roundNumber)
    }

    @Test
    fun `uneven total fills exact minutes cleanly`() {
        val segments = PomodoroSchedule.buildSegments(
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 75
        )
        assertEquals(75 * 60_000L, segments.sumOf { it.durationMillis })
        assertEquals(listOf(25, 5, 25, 5, 15), segments.map { it.durationMinutes })
        assertEquals(PomodoroPhase.FOCUS, segments.last().phase)
    }

    @Test
    fun `zero break produces single continuous focus block`() {
        val segments = PomodoroSchedule.buildSegments(
            focusMinutes = 40,
            breakMinutes = 0,
            totalMinutes = 90
        )
        assertEquals(1, segments.size)
        assertEquals(PomodoroPhase.FOCUS, segments[0].phase)
        assertEquals(90, segments[0].durationMinutes)
    }

    @Test
    fun `formatClock displays mm-ss and h-mm-ss accurately`() {
        assertEquals("25:00", PomodoroSchedule.formatClock(25 * 60_000L))
        assertEquals("00:05", PomodoroSchedule.formatClock(4_200L))
        assertEquals("1:02:03", PomodoroSchedule.formatClock(((3600 + 120 + 3) * 1000L)))
        assertEquals("00:00", PomodoroSchedule.formatClock(0L))
    }

    @Test
    fun `formatCompactDuration formats hours and minutes`() {
        assertEquals("3h", PomodoroSchedule.formatCompactDuration(180))
        assertEquals("2h 30m", PomodoroSchedule.formatCompactDuration(150))
        assertEquals("45m", PomodoroSchedule.formatCompactDuration(45))
    }

    @Test
    fun `active state calculates remaining time and progress while running and paused`() {
        val start = 1_000_000L
        val dur = 25 * 60_000L
        val running = PomodoroActiveState(
            presetId = "p1",
            label = "Study",
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 180,
            status = PomodoroStatus.RUNNING,
            segmentIndex = 0,
            segmentRemainingMillis = dur,
            segmentEndTimeMillis = start + dur
        )
        val halfway = start + dur / 2
        assertEquals(dur / 2, running.segmentRemainingAt(halfway))
        assertTrue(running.segmentProgressAt(halfway) in 0.49f..0.51f)
        assertEquals(180 * 60_000L - dur / 2, running.totalRemainingAt(halfway))

        val paused = running.copy(
            status = PomodoroStatus.PAUSED,
            segmentRemainingMillis = 10 * 60_000L,
            segmentEndTimeMillis = 0L
        )
        assertEquals(10 * 60_000L, paused.segmentRemainingAt(halfway + 999_999L))
    }

    @Test
    fun `addOneMinute near segment start keeps progress non-zero with extraSegmentMillis`() {
        val start = 1_000_000L
        val baseDur = 25 * 60_000L
        val elapsed = 10_000L
        val now = start + elapsed
        val remAfterPlusOne = (baseDur - elapsed) + 60_000L

        val extendedOnce = PomodoroActiveState(
            presetId = "p1",
            label = "Study",
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 180,
            status = PomodoroStatus.RUNNING,
            segmentIndex = 0,
            segmentRemainingMillis = remAfterPlusOne,
            segmentEndTimeMillis = now + remAfterPlusOne,
            extraSegmentMillis = 60_000L,
            totalExtraMillis = 60_000L
        )
        val expectedOnce = elapsed.toFloat() / (baseDur + 60_000L).toFloat()
        assertTrue(extendedOnce.segmentProgressAt(now) > 0f)
        assertEquals(expectedOnce, extendedOnce.segmentProgressAt(now), 0.0001f)
        assertEquals(180 * 60_000L - elapsed + 60_000L, extendedOnce.totalRemainingAt(now))
        assertEquals(181, extendedOnce.effectiveTotalMinutes)

        val extendedTwice = extendedOnce.copy(
            segmentRemainingMillis = remAfterPlusOne + 60_000L,
            segmentEndTimeMillis = now + remAfterPlusOne + 60_000L,
            extraSegmentMillis = 120_000L,
            totalExtraMillis = 120_000L
        )
        val expectedTwice = elapsed.toFloat() / (baseDur + 120_000L).toFloat()
        assertEquals(expectedTwice, extendedTwice.segmentProgressAt(now), 0.0001f)
        assertEquals(182, extendedTwice.effectiveTotalMinutes)
    }

    @Test
    fun `addOneMinute while paused updates progress and effectiveTotalMinutes accurately`() {
        val baseDur = 25 * 60_000L
        val elapsed = 10_000L
        val pausedExtended = PomodoroActiveState(
            presetId = "p1",
            label = "Study",
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 180,
            status = PomodoroStatus.PAUSED,
            segmentIndex = 0,
            segmentRemainingMillis = (baseDur - elapsed) + 60_000L,
            segmentEndTimeMillis = 0L,
            extraSegmentMillis = 60_000L,
            totalExtraMillis = 60_000L
        )
        val expected = elapsed.toFloat() / (baseDur + 60_000L).toFloat()
        assertEquals(expected, pausedExtended.segmentProgressAt(9_999_999L), 0.0001f)
        assertEquals(181, pausedExtended.effectiveTotalMinutes)
    }

    @Test
    fun `resetting extraSegmentMillis on next segment preserves totalExtraMillis for completion`() {
        val start = 5_000_000L
        val breakDur = 5 * 60_000L
        val nextSegRunning = PomodoroActiveState(
            presetId = "p2",
            label = "Sprint",
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 30,
            status = PomodoroStatus.RUNNING,
            segmentIndex = 1,
            segmentRemainingMillis = breakDur,
            segmentEndTimeMillis = start + breakDur,
            extraSegmentMillis = 0L,
            totalExtraMillis = 120_000L
        )
        assertEquals(0.5f, nextSegRunning.segmentProgressAt(start + breakDur / 2), 0.0001f)
        assertEquals(32, nextSegRunning.effectiveTotalMinutes)

        val completed = nextSegRunning.copy(
            status = PomodoroStatus.COMPLETED,
            segmentRemainingMillis = 0L,
            segmentEndTimeMillis = 0L,
            extraSegmentMillis = 0L
        )
        assertEquals(32, completed.effectiveTotalMinutes)
        assertEquals("32m", PomodoroSchedule.formatCompactDuration(completed.effectiveTotalMinutes))
    }

    @Test
    fun `effectiveTotalMinutes falls back to extraSegmentMillis when totalExtraMillis is zero`() {
        val state = PomodoroActiveState(
            presetId = "p1",
            label = "Study",
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 25,
            status = PomodoroStatus.RUNNING,
            segmentIndex = 0,
            segmentRemainingMillis = 25 * 60_000L,
            segmentEndTimeMillis = 25 * 60_000L,
            extraSegmentMillis = 60_000L,
            totalExtraMillis = 0L
        )
        assertEquals(26, state.effectiveTotalMinutes)
    }

    @Test
    fun `legacy PomodoroActiveState json deserializes with zero extra millis`() {
        val legacyJson = """
            {
              "presetId": "preset_classic_25_5_3h",
              "label": "Classic",
              "focusMinutes": 25,
              "breakMinutes": 5,
              "totalMinutes": 180,
              "status": "RUNNING",
              "segmentIndex": 0,
              "segmentRemainingMillis": 1500000,
              "segmentEndTimeMillis": 2500000
            }
        """.trimIndent()
        val state = Gson().fromJson(legacyJson, PomodoroActiveState::class.java)
        assertEquals(0L, state.extraSegmentMillis)
        assertEquals(0L, state.totalExtraMillis)
        assertEquals(180, state.effectiveTotalMinutes)
        assertEquals(0.5f, state.segmentProgressAt(1_750_000L), 0.0001f)
    }

    @Test
    fun `default presets contain only Classic, Deep Work, and Quick Sprint`() {
        val defaults = PomodoroSchedule.defaultPresets()
        assertEquals(listOf("Classic", "Deep Work", "Quick Sprint"), defaults.map { it.label })
        assertTrue(defaults.all { it.isDefault })
    }

    @Test
    fun `exact alarm guard blocks exact alarms on API 31+ without permission`() {
        assertTrue(com.brainguard.app.service.PomodoroTimerService.shouldUseExactAlarm(sdkInt = 30, canScheduleExact = false))
        assertTrue(com.brainguard.app.service.PomodoroTimerService.shouldUseExactAlarm(sdkInt = 31, canScheduleExact = true))
        assertTrue(com.brainguard.app.service.PomodoroTimerService.shouldUseExactAlarm(sdkInt = 35, canScheduleExact = true))
        assertEquals(false, com.brainguard.app.service.PomodoroTimerService.shouldUseExactAlarm(sdkInt = 31, canScheduleExact = false))
        assertEquals(false, com.brainguard.app.service.PomodoroTimerService.shouldUseExactAlarm(sdkInt = 34, canScheduleExact = false))
        assertEquals(false, com.brainguard.app.service.PomodoroTimerService.shouldUseExactAlarm(sdkInt = 35, canScheduleExact = false))
    }

    @Test
    fun `foreground satisfaction guard covers EXTRA_STARTED_AS_FG and phase alarms`() {
        assertTrue(
            com.brainguard.app.service.PomodoroTimerService.requiresForegroundSatisfaction(
                action = com.brainguard.app.service.PomodoroTimerService.ACTION_RESUME,
                startedAsFg = true
            )
        )
        assertTrue(
            com.brainguard.app.service.PomodoroTimerService.requiresForegroundSatisfaction(
                action = com.brainguard.app.service.PomodoroTimerService.ACTION_STOP,
                startedAsFg = true
            )
        )
        assertTrue(
            com.brainguard.app.service.PomodoroTimerService.requiresForegroundSatisfaction(
                action = com.brainguard.app.service.PomodoroTimerService.ACTION_PHASE_ALARM,
                startedAsFg = false
            )
        )
        assertEquals(
            false,
            com.brainguard.app.service.PomodoroTimerService.requiresForegroundSatisfaction(
                action = com.brainguard.app.service.PomodoroTimerService.ACTION_SYNC,
                startedAsFg = false
            )
        )
    }
}

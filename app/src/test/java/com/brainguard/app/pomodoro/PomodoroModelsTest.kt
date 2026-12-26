package com.brainguard.app.pomodoro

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
    fun `default presets contain only Classic, Deep Work, and Quick Sprint`() {
        val defaults = PomodoroSchedule.defaultPresets()
        assertEquals(listOf("Classic", "Deep Work", "Quick Sprint"), defaults.map { it.label })
        assertTrue(defaults.all { it.isDefault })
    }
}

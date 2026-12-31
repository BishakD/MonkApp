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
    fun `monotonic target elapsed millis converts remaining wall time and clamps past end times`() {
        assertEquals(
            1_500_000L,
            com.brainguard.app.service.PomodoroTimerService.computeTargetElapsedMillis(
                nowElapsedMillis = 1_000_000L,
                segmentEndTimeMillis = 2_500_000L,
                nowWallMillis = 2_000_000L
            )
        )
        assertEquals(
            1_000_000L,
            com.brainguard.app.service.PomodoroTimerService.computeTargetElapsedMillis(
                nowElapsedMillis = 1_000_000L,
                segmentEndTimeMillis = 1_900_000L,
                nowWallMillis = 2_000_000L
            )
        )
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

    @Test
    fun `formatFocusDuration floors to minutes and formats cleanly`() {
        assertEquals("0m", PomodoroSchedule.formatFocusDuration(0L))
        assertEquals("0m", PomodoroSchedule.formatFocusDuration(59_999L))
        assertEquals("1m", PomodoroSchedule.formatFocusDuration(60_000L))
        assertEquals("30m", PomodoroSchedule.formatFocusDuration(30 * 60_000L))
        assertEquals("1h", PomodoroSchedule.formatFocusDuration(60 * 60_000L))
        assertEquals("1h 30m", PomodoroSchedule.formatFocusDuration(90 * 60_000L))
        assertEquals("0m", PomodoroSchedule.formatFocusDuration(-10_000L))
    }

    @Test
    fun `legacy PomodoroActiveState json deserializes focus credit fields as zero`() {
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
        assertEquals(0L, state.focusSegmentCreditedMillis)
        assertEquals(0L, state.focusRunStartedAtMillis)
        assertEquals(0L, computeFocusCreditDelta(state, 1_900_000L))
    }

    @Test
    fun `focus time credits accurately across pause, resume, skip, stop, and completion`() {
        val min = 60_000L
        var storedDay = 20_000L
        var storedFocus = 0L

        fun credit(state: PomodoroActiveState, now: Long): PomodoroActiveState {
            val delta = computeFocusCreditDelta(state, now)
            val (nextDay, nextMillis) = PomodoroSchedule.applyFocusDelta(storedDay, storedFocus, delta, 20_000L)
            storedDay = nextDay
            storedFocus = nextMillis
            return state.copy(
                focusSegmentCreditedMillis = state.focusSegmentCreditedMillis + delta,
                focusRunStartedAtMillis = 0L
            )
        }

        // Start 25m focus at t=0
        val started = PomodoroActiveState(
            presetId = "p1",
            label = "Classic",
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 180,
            status = PomodoroStatus.RUNNING,
            segmentIndex = 0,
            segmentRemainingMillis = 25 * min,
            segmentEndTimeMillis = 25 * min,
            focusSegmentCreditedMillis = 0L,
            focusRunStartedAtMillis = 0L + 1_000L
        )
        // Live check after 10m
        assertEquals(10 * min, liveTodayFocusMillis(storedFocus, started, 1_000L + 10 * min))

        // Pause at t = 1_000 + 10m
        val afterPause = credit(started, 1_000L + 10 * min).copy(
            status = PomodoroStatus.PAUSED,
            segmentRemainingMillis = 15 * min,
            segmentEndTimeMillis = 0L
        )
        assertEquals(10 * min, storedFocus)
        assertEquals(10 * min, afterPause.focusSegmentCreditedMillis)
        // Time passing while paused must credit 0ms
        assertEquals(10 * min, liveTodayFocusMillis(storedFocus, afterPause, 1_000L + 40 * min))

        // Resume at t = 50m, add +1m extension, complete segment 16m later (total 26m for segment 0)
        val resumed = afterPause.copy(
            status = PomodoroStatus.RUNNING,
            segmentRemainingMillis = 16 * min,
            segmentEndTimeMillis = 66 * min,
            extraSegmentMillis = min,
            totalExtraMillis = min,
            focusRunStartedAtMillis = 50 * min
        )
        // Clock jumping far ahead clamps cleanly to remaining creditable duration (16m)
        val afterComplete = credit(resumed, 120 * min)
        assertEquals(26 * min, storedFocus)
        assertEquals(26 * min, afterComplete.focusSegmentCreditedMillis)

        // Next FOCUS segment (segmentIndex = 2): run 7m and skip -> credits 7m
        val focusRound2 = afterComplete.copy(
            status = PomodoroStatus.RUNNING,
            segmentIndex = 2,
            segmentRemainingMillis = 25 * min,
            segmentEndTimeMillis = 145 * min,
            extraSegmentMillis = 0L,
            focusSegmentCreditedMillis = 0L,
            focusRunStartedAtMillis = 120 * min
        )
        val afterSkip = credit(focusRound2, 127 * min)
        assertEquals(33 * min, storedFocus)
        assertEquals(7 * min, afterSkip.focusSegmentCreditedMillis)

        // Next FOCUS segment (segmentIndex = 4): run 5m and stop -> credits 5m
        val focusRound3 = afterSkip.copy(
            status = PomodoroStatus.RUNNING,
            segmentIndex = 4,
            segmentRemainingMillis = 25 * min,
            segmentEndTimeMillis = 155 * min,
            extraSegmentMillis = 0L,
            focusSegmentCreditedMillis = 0L,
            focusRunStartedAtMillis = 130 * min
        )
        credit(focusRound3, 135 * min)
        assertEquals(38 * min, storedFocus)
        assertEquals("38m", PomodoroSchedule.formatFocusDuration(storedFocus))
    }

    @Test
    fun `break segments and non-running states credit zero millis`() {
        val min = 60_000L
        val runningBreak = PomodoroActiveState(
            presetId = "p1",
            label = "Classic",
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 180,
            status = PomodoroStatus.RUNNING,
            segmentIndex = 1, // BREAK segment
            segmentRemainingMillis = 5 * min,
            segmentEndTimeMillis = 10 * min,
            focusSegmentCreditedMillis = 0L,
            focusRunStartedAtMillis = 5 * min
        )
        assertEquals(PomodoroPhase.BREAK, runningBreak.currentSegment?.phase)
        assertEquals(0L, computeFocusCreditDelta(runningBreak, 8 * min))
        assertEquals(12 * min, liveTodayFocusMillis(12 * min, runningBreak, 8 * min))

        val ringingFocus = runningBreak.copy(
            segmentIndex = 0,
            status = PomodoroStatus.RINGING
        )
        assertEquals(0L, computeFocusCreditDelta(ringingFocus, 8 * min))
        assertEquals(12 * min, liveTodayFocusMillis(12 * min, ringingFocus, 8 * min))

        val completedFocus = runningBreak.copy(
            segmentIndex = 0,
            status = PomodoroStatus.COMPLETED
        )
        assertEquals(0L, computeFocusCreditDelta(completedFocus, 8 * min))
    }

    @Test
    fun `midnight epochDay rollover resets daily focus millis cleanly to zero`() {
        val min = 60_000L
        val sameDay = PomodoroSchedule.rolloverFocusDay(
            storedEpochDay = 20_100L,
            storedMillis = 45 * min,
            todayEpochDay = 20_100L
        )
        assertEquals(20_100L to 45 * min, sameDay)

        val nextDay = PomodoroSchedule.rolloverFocusDay(
            storedEpochDay = 20_100L,
            storedMillis = 45 * min,
            todayEpochDay = 20_101L
        )
        assertEquals(20_101L to 0L, nextDay)

        val deltaAfterRollover = PomodoroSchedule.applyFocusDelta(
            storedEpochDay = 20_100L,
            storedMillis = 45 * min,
            deltaMillis = 15 * min,
            todayEpochDay = 20_101L
        )
        assertEquals(20_101L to 15 * min, deltaAfterRollover)

        val zeroDeltaAfterRollover = PomodoroSchedule.applyFocusDelta(
            storedEpochDay = 20_100L,
            storedMillis = 45 * min,
            deltaMillis = 0L,
            todayEpochDay = 20_101L
        )
        assertEquals(20_101L to 0L, zeroDeltaAfterRollover)
    }

    @Test
    fun `first-ever focus credit with stored epoch day 0L persists delta instead of zero`() {
        val delta = 95_000L
        val todayEpochDay = 20_817L
        val (savedDay, savedMillis) = PomodoroSchedule.applyFocusDelta(
            storedEpochDay = 0L,
            storedMillis = 0L,
            deltaMillis = delta,
            todayEpochDay = todayEpochDay
        )
        assertEquals(todayEpochDay, savedDay)
        assertEquals(delta, savedMillis)
        assertEquals("1m", PomodoroSchedule.formatFocusDuration(savedMillis))
    }

    @Test
    fun `liveTodayFocusMillis shows at least 1m after 65s of running FOCUS and 0 during BREAK`() {
        val start = 10_000_000L
        val runningFocus = PomodoroActiveState(
            presetId = "p1",
            label = "Classic",
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 60,
            status = PomodoroStatus.RUNNING,
            segmentIndex = 0,
            segmentRemainingMillis = 25 * 60_000L,
            segmentEndTimeMillis = start + 25 * 60_000L,
            focusSegmentCreditedMillis = 0L,
            focusRunStartedAtMillis = start
        )
        val liveAfter65s = liveTodayFocusMillis(0L, runningFocus, start + 65_000L)
        assertTrue(liveAfter65s >= 60_000L)
        assertEquals("1m", PomodoroSchedule.formatFocusDuration(liveAfter65s))

        val runningBreak = runningFocus.copy(
            segmentIndex = 1,
            segmentRemainingMillis = 5 * 60_000L,
            segmentEndTimeMillis = start + 5 * 60_000L,
            focusRunStartedAtMillis = start
        )
        assertEquals(PomodoroPhase.BREAK, runningBreak.currentSegment?.phase)
        assertEquals(0L, liveTodayFocusMillis(0L, runningBreak, start + 65_000L))
    }

    @Test
    fun `start run 90s pause resume run 45s stop credits exact 135s total`() {
        var storedDay = 0L
        var storedMillis = 0L
        val today = 20_817L
        val t0 = 5_000_000L
        val segDur = 25 * 60_000L

        fun credit(state: PomodoroActiveState, now: Long): PomodoroActiveState {
            val delta = computeFocusCreditDelta(state, now)
            val (day, nextTotal) = PomodoroSchedule.applyFocusDelta(storedDay, storedMillis, delta, today)
            storedDay = day
            storedMillis = nextTotal
            return state.copy(
                focusSegmentCreditedMillis = state.focusSegmentCreditedMillis + delta,
                focusRunStartedAtMillis = 0L
            )
        }

        val started = PomodoroActiveState(
            presetId = "p1",
            label = "Classic",
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 60,
            status = PomodoroStatus.RUNNING,
            segmentIndex = 0,
            segmentRemainingMillis = segDur,
            segmentEndTimeMillis = t0 + segDur,
            focusSegmentCreditedMillis = 0L,
            focusRunStartedAtMillis = t0
        )

        val tPause = t0 + 90_000L
        val paused = credit(started, tPause).copy(
            status = PomodoroStatus.PAUSED,
            segmentRemainingMillis = segDur - 90_000L,
            segmentEndTimeMillis = 0L
        )
        assertEquals(90_000L, storedMillis)

        // Wait 5 minutes paused — must not credit anything
        val tResume = tPause + 300_000L
        val resumed = paused.copy(
            status = PomodoroStatus.RUNNING,
            segmentRemainingMillis = segDur - 90_000L,
            segmentEndTimeMillis = tResume + (segDur - 90_000L),
            focusRunStartedAtMillis = tResume
        )
        assertEquals(90_000L, liveTodayFocusMillis(storedMillis, paused, tResume))

        val tStop = tResume + 45_000L
        credit(resumed, tStop)
        assertEquals(135_000L, storedMillis)
        assertEquals("2m", PomodoroSchedule.formatFocusDuration(storedMillis))
    }

    @Test
    fun `legacy PomodoroActiveState json deserializes focusStrict flags as false`() {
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
        assertEquals(false, state.focusStrictEnabled)
        assertEquals(false, state.focusStrictDisableStop)
        assertEquals(false, state.isFocusStrictBlockingNow())
    }

    @Test
    fun `isFocusStrictBlockingNow enforces lock during focus, pause, and break ringing`() {
        val base = PomodoroActiveState(
            presetId = "p1",
            label = "Classic",
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 180,
            status = PomodoroStatus.RUNNING,
            segmentIndex = 0, // FOCUS
            segmentRemainingMillis = 25 * 60_000L,
            segmentEndTimeMillis = 25 * 60_000L,
            focusStrictEnabled = true,
            focusStrictDisableStop = false
        )

        // Disabled -> never blocks
        assertEquals(false, base.copy(focusStrictEnabled = false).isFocusStrictBlockingNow())

        // FOCUS segment -> stays locked for RUNNING, PAUSED, and RINGING
        assertEquals(PomodoroPhase.FOCUS, base.currentSegment?.phase)
        assertTrue(base.isFocusStrictBlockingNow())
        assertTrue(base.copy(status = PomodoroStatus.PAUSED).isFocusStrictBlockingNow())
        assertTrue(base.copy(status = PomodoroStatus.RINGING).isFocusStrictBlockingNow())
        assertEquals(false, base.copy(status = PomodoroStatus.COMPLETED).isFocusStrictBlockingNow())

        // BREAK segment -> unlocked during RUNNING and PAUSED, re-locked immediately on RINGING
        val breakState = base.copy(segmentIndex = 1)
        assertEquals(PomodoroPhase.BREAK, breakState.currentSegment?.phase)
        assertEquals(false, breakState.copy(status = PomodoroStatus.RUNNING).isFocusStrictBlockingNow())
        assertEquals(false, breakState.copy(status = PomodoroStatus.PAUSED).isFocusStrictBlockingNow())
        assertTrue(breakState.copy(status = PomodoroStatus.RINGING).isFocusStrictBlockingNow())
        assertEquals(false, breakState.copy(status = PomodoroStatus.COMPLETED).isFocusStrictBlockingNow())
    }

    @Test
    fun `anti-bypass guards prevent downgrade, overwrite, skip, stop, and reset and auto-clear on completion`() {
        val normalRunning = PomodoroActiveState(
            presetId = "p1",
            label = "Classic",
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 60,
            status = PomodoroStatus.RUNNING,
            segmentIndex = 0,
            segmentRemainingMillis = 25 * 60_000L,
            segmentEndTimeMillis = 25 * 60_000L,
            focusStrictEnabled = false,
            focusStrictDisableStop = false
        )

        // null or COMPLETED returns null so manager arms in-memory instead
        assertEquals(null, PomodoroManager.resolveEnableFocusStrict(null, disableStop = true))
        assertEquals(
            null,
            PomodoroManager.resolveEnableFocusStrict(
                normalRunning.copy(status = PomodoroStatus.COMPLETED),
                disableStop = true
            )
        )

        // Enabling on an active non-strict session sets both flags
        val enabledHard = PomodoroManager.resolveEnableFocusStrict(normalRunning, disableStop = true)!!
        assertTrue(enabledHard.focusStrictEnabled)
        assertTrue(enabledHard.focusStrictDisableStop)

        // Once enabled with disableStop=true, calling resolveEnableFocusStrict(false) MUST be a no-op
        val attemptedDowngrade = PomodoroManager.resolveEnableFocusStrict(enabledHard, disableStop = false)!!
        assertTrue(attemptedDowngrade === enabledHard)
        assertTrue(attemptedDowngrade.focusStrictEnabled)
        assertTrue(attemptedDowngrade.focusStrictDisableStop)

        // startPreset blocked when strict active; allowed when normal or completed
        assertEquals(false, PomodoroManager.isStartPresetBlocked(null))
        assertEquals(false, PomodoroManager.isStartPresetBlocked(normalRunning))
        assertTrue(PomodoroManager.isStartPresetBlocked(enabledHard))
        assertEquals(false, PomodoroManager.isStartPresetBlocked(enabledHard.copy(status = PomodoroStatus.COMPLETED)))

        // skipSegment blocked whenever strict is enabled (regardless of disableStop)
        val enabledSoft = normalRunning.copy(focusStrictEnabled = true, focusStrictDisableStop = false)
        assertEquals(false, PomodoroManager.isSkipBlocked(normalRunning))
        assertTrue(PomodoroManager.isSkipBlocked(enabledSoft))
        assertTrue(PomodoroManager.isSkipBlocked(enabledHard))
        assertEquals(false, PomodoroManager.isSkipBlocked(enabledHard.copy(status = PomodoroStatus.COMPLETED)))

        // reset blocked whenever strict is enabled (regardless of disableStop)
        assertEquals(false, PomodoroManager.isResetBlocked(null))
        assertEquals(false, PomodoroManager.isResetBlocked(normalRunning))
        assertTrue(PomodoroManager.isResetBlocked(enabledSoft))
        assertTrue(PomodoroManager.isResetBlocked(enabledHard))
        assertTrue(PomodoroManager.isResetBlocked(enabledSoft.copy(status = PomodoroStatus.PAUSED)))
        assertTrue(PomodoroManager.isResetBlocked(enabledHard.copy(status = PomodoroStatus.PAUSED)))
        assertTrue(PomodoroManager.isResetBlocked(enabledSoft.copy(status = PomodoroStatus.RINGING)))
        assertTrue(PomodoroManager.isResetBlocked(enabledHard.copy(status = PomodoroStatus.RINGING)))
        assertEquals(false, PomodoroManager.isResetBlocked(enabledSoft.copy(status = PomodoroStatus.COMPLETED)))
        assertEquals(false, PomodoroManager.isResetBlocked(enabledHard.copy(status = PomodoroStatus.COMPLETED)))

        // stopAndDismiss allowed when disableStop=false, blocked when disableStop=true
        assertEquals(false, PomodoroManager.isStopOrResetBlocked(normalRunning))
        assertEquals(false, PomodoroManager.isStopOrResetBlocked(enabledSoft))
        assertTrue(PomodoroManager.isStopOrResetBlocked(enabledHard))
        assertTrue(PomodoroManager.isStopOrResetBlocked(enabledHard.copy(status = PomodoroStatus.PAUSED)))
        assertTrue(PomodoroManager.isStopOrResetBlocked(enabledHard.copy(status = PomodoroStatus.RINGING)))
        assertEquals(false, PomodoroManager.isStopOrResetBlocked(enabledHard.copy(status = PomodoroStatus.COMPLETED)))

        // Completion auto-clears both focusStrict flags
        val completed = PomodoroManager.buildCompletedState(enabledHard)
        assertEquals(PomodoroStatus.COMPLETED, completed.status)
        assertEquals(false, completed.focusStrictEnabled)
        assertEquals(false, completed.focusStrictDisableStop)
        assertEquals(false, completed.isFocusStrictBlockingNow())
    }

    @Test
    fun `totalMinutesForLaps builds exact 1 to 12 focus rounds ending on focus without truncation`() {
        val configs = listOf(
            PomodoroSchedule.MIN_FOCUS_MINUTES to 1,
            25 to 5,
            50 to 10,
            PomodoroSchedule.MAX_FOCUS_MINUTES to PomodoroSchedule.MAX_BREAK_MINUTES
        )
        for ((focus, brk) in configs) {
            for (laps in PomodoroSchedule.MIN_LAPS..PomodoroSchedule.MAX_LAPS) {
                val total = PomodoroSchedule.totalMinutesForLaps(
                    focusMinutes = focus,
                    breakMinutes = brk,
                    laps = laps
                )
                assertTrue(
                    "total=$total exceeded MAX_TOTAL_MINUTES for ($focus/$brk x $laps)",
                    total <= PomodoroSchedule.MAX_TOTAL_MINUTES
                )
                assertEquals(laps * focus + (laps - 1) * brk, total)

                val preset = PomodoroPreset(
                    id = "lap_${focus}_${brk}_$laps",
                    label = "Test",
                    focusMinutes = focus,
                    breakMinutes = brk,
                    totalMinutes = total
                )
                val segments = preset.segments
                assertEquals(laps, preset.roundCount)
                assertEquals(laps, segments.count { it.phase == PomodoroPhase.FOCUS })
                assertEquals(laps - 1, segments.count { it.phase == PomodoroPhase.BREAK })
                assertEquals(PomodoroPhase.FOCUS, segments.last().phase)
                assertEquals(total * 60_000L, segments.sumOf { it.durationMillis })
                assertTrue(
                    segments.all { seg ->
                        val expected = if (seg.phase == PomodoroPhase.FOCUS) focus else brk
                        seg.durationMinutes == expected
                    }
                )
            }
        }
    }

    @Test
    fun `totalMinutesForLaps clamps out-of-range inputs and returns single block when break is zero`() {
        assertEquals(
            PomodoroSchedule.MIN_FOCUS_MINUTES,
            PomodoroSchedule.totalMinutesForLaps(focusMinutes = 0, breakMinutes = -3, laps = 0)
        )
        assertEquals(
            12 * PomodoroSchedule.MAX_FOCUS_MINUTES + 11 * PomodoroSchedule.MAX_BREAK_MINUTES,
            PomodoroSchedule.totalMinutesForLaps(focusMinutes = 999, breakMinutes = 999, laps = 99)
        )

        for (laps in PomodoroSchedule.MIN_LAPS..PomodoroSchedule.MAX_LAPS) {
            val total = PomodoroSchedule.totalMinutesForLaps(
                focusMinutes = 40,
                breakMinutes = 0,
                laps = laps
            )
            assertEquals(40, total)
            val segments = PomodoroSchedule.buildSegments(40, 0, total)
            assertEquals(1, segments.size)
            assertEquals(PomodoroPhase.FOCUS, segments[0].phase)
            assertEquals(40, segments[0].durationMinutes)
        }
    }
}

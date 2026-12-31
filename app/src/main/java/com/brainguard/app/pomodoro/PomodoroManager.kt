package com.brainguard.app.pomodoro

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.brainguard.app.service.PomodoroTimerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Coordinates the standalone Pomodoro timer state and its foreground service.
 * Enforces Focus-Synced Strict Mode flags and anti-bypass guards at the manager layer.
 */
class PomodoroManager private constructor(private val appContext: Context) {

    enum class PinToggleResult {
        PINNED,
        UNPINNED,
        LIMIT_REACHED
    }

    val store = PomodoroStore(appContext)
    val presets: StateFlow<List<PomodoroPreset>> = store.presets
    val activeState: StateFlow<PomodoroActiveState?> = store.activeState
    val pinnedPresetIds: StateFlow<List<String>> = store.pinnedPresetIds
    val todayFocusMillis: StateFlow<Long> = store.todayFocusMillis

    private val _armedFocusStrict = MutableStateFlow(false)
    val armedFocusStrict: StateFlow<Boolean> = _armedFocusStrict.asStateFlow()
    @Volatile
    private var armedDisableStop: Boolean = false

    fun refreshTodayFocusDay() {
        store.refreshTodayFocusDay()
    }

    fun enableFocusStrict(disableStop: Boolean) {
        val cur = store.getActiveState()
        val updated = resolveEnableFocusStrict(cur, disableStop)
        if (updated != null) {
            if (updated !== cur) {
                store.saveActiveState(updated)
                clearArmedFocusStrict()
                ensureServiceSynced()
            }
            // If cur.focusStrictEnabled was already true, updated === cur -> strict no-op (never downgrade or disable).
        } else {
            _armedFocusStrict.value = true
            armedDisableStop = disableStop
        }
    }

    fun clearArmedFocusStrict() {
        _armedFocusStrict.value = false
        armedDisableStop = false
    }

    private fun creditRunningFocus(state: PomodoroActiveState, nowMillis: Long): PomodoroActiveState {
        if (state.status != PomodoroStatus.RUNNING) return state
        val seg = state.currentSegment ?: return state
        if (seg.phase != PomodoroPhase.FOCUS) return state
        val segCap = (seg.durationMillis + state.extraSegmentMillis.coerceAtLeast(0L)).coerceAtLeast(0L)
        val creditedSoFar = state.focusSegmentCreditedMillis.coerceAtLeast(0L)
        val remainingCreditable = (segCap - creditedSoFar).coerceAtLeast(0L)
        val rawElapsed = if (state.focusRunStartedAtMillis > 0L) {
            (nowMillis - state.focusRunStartedAtMillis).coerceAtLeast(0L)
        } else {
            (segCap - state.segmentRemainingAt(nowMillis) - creditedSoFar).coerceAtLeast(0L)
        }
        val delta = rawElapsed.coerceIn(0L, remainingCreditable)
        if (delta > 0L) {
            store.addTodayFocusMillis(delta)
        } else {
            store.refreshTodayFocusDay()
        }
        return state.copy(
            focusSegmentCreditedMillis = creditedSoFar + delta,
            focusRunStartedAtMillis = 0L
        )
    }

    fun startPreset(preset: PomodoroPreset) {
        val prev = store.getActiveState()
        if (isStartPresetBlocked(prev)) return
        val segments = preset.segments
        val first = segments.firstOrNull() ?: return
        val now = System.currentTimeMillis()
        // Preserve any elapsed FOCUS time if another timer was running right before switching.
        prev?.let { creditRunningFocus(it, now) }
        val wasArmed = _armedFocusStrict.value
        val wasArmedDisableStop = armedDisableStop
        clearArmedFocusStrict()
        val state = PomodoroActiveState(
            presetId = preset.id,
            label = preset.label.ifBlank { "Pomodoro" },
            focusMinutes = preset.focusMinutes,
            breakMinutes = preset.breakMinutes,
            totalMinutes = preset.totalMinutes,
            status = PomodoroStatus.RUNNING,
            segmentIndex = 0,
            segmentRemainingMillis = first.durationMillis,
            segmentEndTimeMillis = now + first.durationMillis,
            focusSegmentCreditedMillis = 0L,
            focusRunStartedAtMillis = if (first.phase == PomodoroPhase.FOCUS) now else 0L,
            focusStrictEnabled = wasArmed,
            focusStrictDisableStop = if (wasArmed) wasArmedDisableStop else false
        )
        store.saveActiveState(state)
        sendServiceAction(PomodoroTimerService.ACTION_SYNC)
    }

    fun addPreset(
        label: String,
        focusMinutes: Int,
        breakMinutes: Int,
        totalMinutes: Int,
        startImmediately: Boolean
    ): PomodoroPreset {
        val safeFocus = focusMinutes.coerceIn(
            PomodoroSchedule.MIN_FOCUS_MINUTES,
            PomodoroSchedule.MAX_FOCUS_MINUTES
        )
        val safeBreak = breakMinutes.coerceIn(
            PomodoroSchedule.MIN_BREAK_MINUTES,
            PomodoroSchedule.MAX_BREAK_MINUTES
        )
        val safeTotal = totalMinutes.coerceIn(safeFocus, PomodoroSchedule.MAX_TOTAL_MINUTES)
        val cleanLabel = label.trim().ifBlank {
            if (safeBreak > 0) "${safeFocus}/${safeBreak} Focus"
            else "${safeFocus}m Focus"
        }
        val preset = PomodoroPreset(
            id = UUID.randomUUID().toString(),
            label = cleanLabel,
            focusMinutes = safeFocus,
            breakMinutes = safeBreak,
            totalMinutes = safeTotal,
            isDefault = false
        )
        store.savePresets(listOf(preset) + store.presets.value)
        if (startImmediately) {
            startPreset(preset)
        }
        return preset
    }

    fun updatePreset(
        presetId: String,
        label: String,
        focusMinutes: Int,
        breakMinutes: Int,
        totalMinutes: Int,
        startImmediately: Boolean
    ): PomodoroPreset? {
        val existing = store.presets.value.firstOrNull { it.id == presetId } ?: return null
        val safeFocus = focusMinutes.coerceIn(
            PomodoroSchedule.MIN_FOCUS_MINUTES,
            PomodoroSchedule.MAX_FOCUS_MINUTES
        )
        val safeBreak = breakMinutes.coerceIn(
            PomodoroSchedule.MIN_BREAK_MINUTES,
            PomodoroSchedule.MAX_BREAK_MINUTES
        )
        val safeTotal = totalMinutes.coerceIn(safeFocus, PomodoroSchedule.MAX_TOTAL_MINUTES)
        val cleanLabel = label.trim().ifBlank {
            if (safeBreak > 0) "${safeFocus}/${safeBreak} Focus"
            else "${safeFocus}m Focus"
        }
        val updatedPreset = existing.copy(
            label = cleanLabel,
            focusMinutes = safeFocus,
            breakMinutes = safeBreak,
            totalMinutes = safeTotal,
            isDefault = false
        )
        val updatedList = store.presets.value.map { if (it.id == presetId) updatedPreset else it }
        store.savePresets(updatedList)
        if (startImmediately) {
            startPreset(updatedPreset)
        }
        return updatedPreset
    }

    fun deletePreset(presetId: String) {
        val updated = store.presets.value.filterNot { it.id == presetId }
        store.savePresets(updated)
        unpinPreset(presetId)
    }

    fun isPinned(presetId: String): Boolean = presetId in store.pinnedPresetIds.value

    fun togglePin(presetId: String): PinToggleResult {
        val current = store.pinnedPresetIds.value
        return when {
            presetId in current -> {
                store.savePinnedPresetIds(current.filterNot { it == presetId })
                PinToggleResult.UNPINNED
            }
            current.size >= PomodoroStore.MAX_PINNED_TIMERS -> PinToggleResult.LIMIT_REACHED
            else -> {
                store.savePinnedPresetIds(current + presetId)
                PinToggleResult.PINNED
            }
        }
    }

    fun unpinPreset(presetId: String) {
        val current = store.pinnedPresetIds.value
        if (presetId in current) {
            store.savePinnedPresetIds(current.filterNot { it == presetId })
        }
    }

    fun pause() {
        val cur = store.getActiveState() ?: return
        if (cur.status != PomodoroStatus.RUNNING) return
        val now = System.currentTimeMillis()
        val credited = creditRunningFocus(cur, now)
        val remaining = cur.segmentRemainingAt(now)
        store.saveActiveState(
            credited.copy(
                status = PomodoroStatus.PAUSED,
                segmentRemainingMillis = remaining,
                segmentEndTimeMillis = 0L,
                focusRunStartedAtMillis = 0L
            )
        )
        sendServiceAction(PomodoroTimerService.ACTION_SYNC, requireForeground = false)
    }

    fun resume() {
        val cur = store.getActiveState() ?: return
        if (cur.status != PomodoroStatus.PAUSED) return
        val now = System.currentTimeMillis()
        val rem = cur.segmentRemainingMillis.coerceAtLeast(1_000L)
        val isFocus = cur.currentSegment?.phase == PomodoroPhase.FOCUS
        store.saveActiveState(
            cur.copy(
                status = PomodoroStatus.RUNNING,
                segmentRemainingMillis = rem,
                segmentEndTimeMillis = now + rem,
                focusSegmentCreditedMillis = cur.focusSegmentCreditedMillis.coerceAtLeast(0L),
                focusRunStartedAtMillis = if (isFocus) now else 0L
            )
        )
        sendServiceAction(PomodoroTimerService.ACTION_SYNC)
    }

    fun addOneMinute() {
        val cur = store.getActiveState() ?: return
        val addedExtraSeg = cur.extraSegmentMillis.coerceAtLeast(0L) + 60_000L
        val addedTotalExtra = cur.totalExtraMillis.coerceAtLeast(0L) + 60_000L
        when (cur.status) {
            PomodoroStatus.RUNNING -> {
                val now = System.currentTimeMillis()
                val newRem = cur.segmentRemainingAt(now) + 60_000L
                store.saveActiveState(
                    cur.copy(
                        segmentRemainingMillis = newRem,
                        segmentEndTimeMillis = now + newRem,
                        extraSegmentMillis = addedExtraSeg,
                        totalExtraMillis = addedTotalExtra
                    )
                )
                sendServiceAction(PomodoroTimerService.ACTION_SYNC)
            }
            PomodoroStatus.PAUSED -> {
                val newRem = cur.segmentRemainingMillis + 60_000L
                store.saveActiveState(
                    cur.copy(
                        segmentRemainingMillis = newRem,
                        extraSegmentMillis = addedExtraSeg,
                        totalExtraMillis = addedTotalExtra
                    )
                )
                sendServiceAction(PomodoroTimerService.ACTION_SYNC, requireForeground = false)
            }
            PomodoroStatus.RINGING, PomodoroStatus.COMPLETED -> Unit
        }
    }

    fun skipSegment() {
        val cur = store.getActiveState() ?: return
        if (isSkipBlocked(cur)) return
        val now = System.currentTimeMillis()
        val credited = creditRunningFocus(cur, now)
        val segs = cur.segments
        val nextIndex = cur.segmentIndex + 1
        if (nextIndex >= segs.size) {
            // Already credited above; persist null directly so we do not double-credit.
            clearArmedFocusStrict()
            store.saveActiveState(null)
            sendServiceAction(PomodoroTimerService.ACTION_STOP)
            return
        }
        val nextSeg = segs[nextIndex]
        store.saveActiveState(
            credited.copy(
                status = PomodoroStatus.RUNNING,
                segmentIndex = nextIndex,
                segmentRemainingMillis = nextSeg.durationMillis,
                segmentEndTimeMillis = now + nextSeg.durationMillis,
                ringStartedAtMillis = 0L,
                ringReason = "",
                finishSessionAfterRing = false,
                extraSegmentMillis = 0L,
                totalExtraMillis = (cur.totalExtraMillis - cur.extraSegmentMillis.coerceAtLeast(0L)).coerceAtLeast(0L),
                focusSegmentCreditedMillis = 0L,
                focusRunStartedAtMillis = if (nextSeg.phase == PomodoroPhase.FOCUS) now else 0L
            )
        )
        sendServiceAction(PomodoroTimerService.ACTION_SYNC)
    }

    fun reset() {
        val cur = store.getActiveState() ?: return
        if (isResetBlocked(cur)) return
        val first = cur.segments.firstOrNull() ?: return
        val now = System.currentTimeMillis()
        creditRunningFocus(cur, now)
        store.saveActiveState(
            cur.copy(
                status = PomodoroStatus.PAUSED,
                segmentIndex = 0,
                segmentRemainingMillis = first.durationMillis,
                segmentEndTimeMillis = 0L,
                ringStartedAtMillis = 0L,
                ringReason = "",
                finishSessionAfterRing = false,
                extraSegmentMillis = 0L,
                totalExtraMillis = 0L,
                focusSegmentCreditedMillis = 0L,
                focusRunStartedAtMillis = 0L
            )
        )
        sendServiceAction(PomodoroTimerService.ACTION_SYNC, requireForeground = false)
    }

    fun stopRingAndAdvance() {
        val cur = store.getActiveState() ?: return
        if (cur.status != PomodoroStatus.RINGING) {
            ensureServiceSynced()
            return
        }
        val segs = cur.segments
        val nextIndex = cur.segmentIndex + 1
        if (cur.finishSessionAfterRing || nextIndex >= segs.size) {
            clearArmedFocusStrict()
            store.saveActiveState(buildCompletedState(cur))
            sendServiceAction(PomodoroTimerService.ACTION_SYNC, requireForeground = false)
        } else {
            val nextSeg = segs[nextIndex]
            val now = System.currentTimeMillis()
            store.saveActiveState(
                cur.copy(
                    status = PomodoroStatus.RUNNING,
                    segmentIndex = nextIndex,
                    segmentRemainingMillis = nextSeg.durationMillis,
                    segmentEndTimeMillis = now + nextSeg.durationMillis,
                    ringStartedAtMillis = 0L,
                    ringReason = "",
                    finishSessionAfterRing = false,
                    extraSegmentMillis = 0L,
                    focusSegmentCreditedMillis = 0L,
                    focusRunStartedAtMillis = if (nextSeg.phase == PomodoroPhase.FOCUS) now else 0L
                )
            )
            sendServiceAction(PomodoroTimerService.ACTION_SYNC)
        }
    }

    fun stopAndDismiss() {
        val cur = store.getActiveState()
        if (isStopOrResetBlocked(cur)) return
        val now = System.currentTimeMillis()
        cur?.let { creditRunningFocus(it, now) }
        clearArmedFocusStrict()
        store.saveActiveState(null)
        sendServiceAction(PomodoroTimerService.ACTION_STOP)
    }

    /** Called by service when the current segment hits 0. */
    fun markCurrentSegmentFinished(nowMillis: Long): PomodoroActiveState? {
        val cur = store.getActiveState() ?: return null
        if (cur.status != PomodoroStatus.RUNNING) return cur
        val credited = creditRunningFocus(cur, nowMillis)
        val seg = cur.currentSegment
        val next = cur.nextSegment
        val isFinal = next == null
        val reason = when {
            isFinal -> "Session complete! Amazing focus."
            seg?.phase == PomodoroPhase.FOCUS -> "Focus complete · Time for a ${next.durationMinutes}m break"
            else -> "Break over · Back to ${next.durationMinutes}m focus"
        }
        val updated = credited.copy(
            status = PomodoroStatus.RINGING,
            segmentRemainingMillis = 0L,
            segmentEndTimeMillis = 0L,
            ringStartedAtMillis = nowMillis,
            ringReason = reason,
            finishSessionAfterRing = isFinal,
            focusRunStartedAtMillis = 0L
        )
        store.saveActiveState(updated)
        return updated
    }

    fun ensureServiceSynced() {
        val state = store.getActiveState() ?: return
        when (state.status) {
            PomodoroStatus.RUNNING, PomodoroStatus.RINGING ->
                sendServiceAction(PomodoroTimerService.ACTION_SYNC, requireForeground = true)
            PomodoroStatus.PAUSED ->
                sendServiceAction(PomodoroTimerService.ACTION_SYNC, requireForeground = false)
            PomodoroStatus.COMPLETED -> Unit
        }
    }

    private fun sendServiceAction(action: String, requireForeground: Boolean = true) {
        val intent = Intent(appContext, PomodoroTimerService::class.java).apply {
            this.action = action
        }
        runCatching {
            if (action == PomodoroTimerService.ACTION_STOP || !requireForeground) {
                appContext.startService(intent)
            } else {
                ContextCompat.startForegroundService(appContext, intent)
            }
        }.onFailure {
            if (requireForeground && action != PomodoroTimerService.ACTION_STOP) {
                runCatching { appContext.startService(intent) }
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: PomodoroManager? = null

        internal fun resolveEnableFocusStrict(
            cur: PomodoroActiveState?,
            disableStop: Boolean
        ): PomodoroActiveState? {
            if (cur == null || cur.status == PomodoroStatus.COMPLETED) return null
            if (cur.focusStrictEnabled) return cur
            return cur.copy(
                focusStrictEnabled = true,
                focusStrictDisableStop = disableStop
            )
        }

        internal fun isStartPresetBlocked(cur: PomodoroActiveState?): Boolean =
            cur != null && cur.focusStrictEnabled && cur.status != PomodoroStatus.COMPLETED

        internal fun isSkipBlocked(cur: PomodoroActiveState?): Boolean =
            cur != null && cur.focusStrictEnabled && cur.status != PomodoroStatus.COMPLETED

        internal fun isResetBlocked(cur: PomodoroActiveState?): Boolean =
            cur != null && cur.focusStrictEnabled && cur.status != PomodoroStatus.COMPLETED

        internal fun isStopOrResetBlocked(cur: PomodoroActiveState?): Boolean =
            cur != null && cur.focusStrictEnabled && cur.focusStrictDisableStop && cur.status != PomodoroStatus.COMPLETED

        internal fun buildCompletedState(cur: PomodoroActiveState): PomodoroActiveState =
            cur.copy(
                status = PomodoroStatus.COMPLETED,
                segmentRemainingMillis = 0L,
                segmentEndTimeMillis = 0L,
                ringStartedAtMillis = 0L,
                extraSegmentMillis = 0L,
                focusSegmentCreditedMillis = 0L,
                focusRunStartedAtMillis = 0L,
                focusStrictEnabled = false,
                focusStrictDisableStop = false
            )

        fun getInstance(context: Context): PomodoroManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PomodoroManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}

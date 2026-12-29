package com.brainguard.app.pomodoro

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.brainguard.app.service.PomodoroTimerService
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

/**
 * Coordinates the standalone Pomodoro timer state and its foreground service.
 * Completely independent from ReelDetector, BlockEvaluator, AccessibilityService, and Nap Mode.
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

    fun startPreset(preset: PomodoroPreset) {
        val segments = preset.segments
        val first = segments.firstOrNull() ?: return
        val now = System.currentTimeMillis()
        val state = PomodoroActiveState(
            presetId = preset.id,
            label = preset.label.ifBlank { "Pomodoro" },
            focusMinutes = preset.focusMinutes,
            breakMinutes = preset.breakMinutes,
            totalMinutes = preset.totalMinutes,
            status = PomodoroStatus.RUNNING,
            segmentIndex = 0,
            segmentRemainingMillis = first.durationMillis,
            segmentEndTimeMillis = now + first.durationMillis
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
        val remaining = cur.segmentRemainingAt(now)
        store.saveActiveState(
            cur.copy(
                status = PomodoroStatus.PAUSED,
                segmentRemainingMillis = remaining,
                segmentEndTimeMillis = 0L
            )
        )
        sendServiceAction(PomodoroTimerService.ACTION_SYNC, requireForeground = false)
    }

    fun resume() {
        val cur = store.getActiveState() ?: return
        if (cur.status != PomodoroStatus.PAUSED) return
        val now = System.currentTimeMillis()
        val rem = cur.segmentRemainingMillis.coerceAtLeast(1_000L)
        store.saveActiveState(
            cur.copy(
                status = PomodoroStatus.RUNNING,
                segmentRemainingMillis = rem,
                segmentEndTimeMillis = now + rem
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
        val segs = cur.segments
        val nextIndex = cur.segmentIndex + 1
        if (nextIndex >= segs.size) {
            stopAndDismiss()
            return
        }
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
                totalExtraMillis = (cur.totalExtraMillis - cur.extraSegmentMillis.coerceAtLeast(0L)).coerceAtLeast(0L)
            )
        )
        sendServiceAction(PomodoroTimerService.ACTION_SYNC)
    }

    fun reset() {
        val cur = store.getActiveState() ?: return
        val first = cur.segments.firstOrNull() ?: return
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
                totalExtraMillis = 0L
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
            store.saveActiveState(
                cur.copy(
                    status = PomodoroStatus.COMPLETED,
                    segmentRemainingMillis = 0L,
                    segmentEndTimeMillis = 0L,
                    ringStartedAtMillis = 0L,
                    extraSegmentMillis = 0L
                )
            )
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
                    extraSegmentMillis = 0L
                )
            )
            sendServiceAction(PomodoroTimerService.ACTION_SYNC)
        }
    }

    fun stopAndDismiss() {
        store.saveActiveState(null)
        sendServiceAction(PomodoroTimerService.ACTION_STOP)
    }

    /** Called by service when the current segment hits 0. */
    fun markCurrentSegmentFinished(nowMillis: Long): PomodoroActiveState? {
        val cur = store.getActiveState() ?: return null
        if (cur.status != PomodoroStatus.RUNNING) return cur
        val seg = cur.currentSegment
        val next = cur.nextSegment
        val isFinal = next == null
        val reason = when {
            isFinal -> "Session complete! Amazing focus."
            seg?.phase == PomodoroPhase.FOCUS -> "Focus complete · Time for a ${next.durationMinutes}m break"
            else -> "Break over · Back to ${next.durationMinutes}m focus"
        }
        val updated = cur.copy(
            status = PomodoroStatus.RINGING,
            segmentRemainingMillis = 0L,
            segmentEndTimeMillis = 0L,
            ringStartedAtMillis = nowMillis,
            ringReason = reason,
            finishSessionAfterRing = isFinal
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

        fun getInstance(context: Context): PomodoroManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PomodoroManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}

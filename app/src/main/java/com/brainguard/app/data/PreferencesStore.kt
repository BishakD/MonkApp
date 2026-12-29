package com.brainguard.app.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "brainguard_prefs")

class PreferencesStore(private val context: Context) {
    private object Keys {
        val DAILY_LIMIT = intPreferencesKey("daily_limit")
        val DAILY_LIMIT_LAST_CHANGED_MILLIS = longPreferencesKey("daily_limit_last_changed_millis")
        val DAILY_LIMIT_ANCHOR_ELAPSED = longPreferencesKey("daily_limit_anchor_elapsed")
        val DAILY_LIMIT_COOLDOWN_REMAINING = longPreferencesKey("daily_limit_cooldown_remaining")
        val DAILY_LIMIT_ANCHOR_BOOT_COUNT = intPreferencesKey("daily_limit_anchor_boot_count")
        val COUNTER_SIZE = stringPreferencesKey("counter_size")
        val BLOCK_STYLE = stringPreferencesKey("block_style")
        val COOLDOWN_SECONDS = intPreferencesKey("cooldown_seconds")
        val ENABLED_PLATFORMS = stringSetPreferencesKey("enabled_platforms")
        // Timed Strict Mode
        val STRICT_LOCK_UNTIL = longPreferencesKey("strict_lock_until")
        val STRICT_LOCK_BLOCK_REELS = booleanPreferencesKey("strict_lock_block_reels")
        val STRICT_LOCK_ANCHOR_ELAPSED = longPreferencesKey("strict_lock_anchor_elapsed")
        val STRICT_LOCK_DURATION = longPreferencesKey("strict_lock_duration")
        val STRICT_LOCK_ANCHOR_BOOT_COUNT = intPreferencesKey("strict_lock_anchor_boot_count")
        // Quick 1-hour Reels-only lock from the floating pill
        val REELS_LOCK_UNTIL = longPreferencesKey("reels_lock_until")
        val REELS_LOCK_ANCHOR_ELAPSED = longPreferencesKey("reels_lock_anchor_elapsed")
        val REELS_LOCK_DURATION = longPreferencesKey("reels_lock_duration")
        val REELS_LOCK_ANCHOR_BOOT_COUNT = intPreferencesKey("reels_lock_anchor_boot_count")
        // Daily recurring Sleep Window (default 12:30 am – 6:30 am)
        val SLEEP_WINDOW_ENABLED = booleanPreferencesKey("sleep_window_enabled")
        val SLEEP_WINDOW_START_MIN = intPreferencesKey("sleep_window_start_min")
        val SLEEP_WINDOW_END_MIN = intPreferencesKey("sleep_window_end_min")
        val SLEEP_WINDOW_BLOCK_REELS = booleanPreferencesKey("sleep_window_block_reels")
        // Onboarding & streak
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val SETUP_EPOCH_DAY = longPreferencesKey("setup_epoch_day")
        val FREEZES_LEFT = intPreferencesKey("freezes_left")
        val LAST_REFILL_WEEK = longPreferencesKey("last_refill_week")
        val BEST_STREAK = intPreferencesKey("best_streak")
        val OVERLAY_X = intPreferencesKey("overlay_x")
        val OVERLAY_Y = intPreferencesKey("overlay_y")
        val PILL_HIDDEN_UNTIL = longPreferencesKey("pill_hidden_until")
        val SNOOZED_UNTIL = longPreferencesKey("snoozed_until")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val CALMER_MOTION = booleanPreferencesKey("calmer_motion")
    }

    val settingsFlow: Flow<GuardSettings> = context.dataStore.data.map { prefs ->
        val today = LocalDate.now()
        val monthStartEpoch = StreakCalculator.monthStartOf(today).toEpochDay()
        val nowMillis = System.currentTimeMillis()
        val nowElapsed = readElapsedRealtime()
        val bootCount = readBootCount(context)

        val strictAnchor = MonotonicAnchor(
            anchorElapsedMillis = prefs[Keys.STRICT_LOCK_ANCHOR_ELAPSED] ?: -1L,
            durationMillis = prefs[Keys.STRICT_LOCK_DURATION] ?: 0L,
            bootCount = prefs[Keys.STRICT_LOCK_ANCHOR_BOOT_COUNT] ?: -1
        )
        val rawStrictUntil = prefs[Keys.STRICT_LOCK_UNTIL] ?: 0L
        val strictMonoRem = strictAnchor.remainingMillisOrNull(nowElapsed, bootCount)
        val effectiveStrictUntil = if (strictMonoRem != null) {
            if (strictMonoRem > 0L) nowMillis + strictMonoRem else 0L
        } else {
            rawStrictUntil
        }

        val reelsAnchor = MonotonicAnchor(
            anchorElapsedMillis = prefs[Keys.REELS_LOCK_ANCHOR_ELAPSED] ?: -1L,
            durationMillis = prefs[Keys.REELS_LOCK_DURATION] ?: 0L,
            bootCount = prefs[Keys.REELS_LOCK_ANCHOR_BOOT_COUNT] ?: -1
        )
        val rawReelsUntil = prefs[Keys.REELS_LOCK_UNTIL] ?: 0L
        val reelsMonoRem = reelsAnchor.remainingMillisOrNull(nowElapsed, bootCount)
        val effectiveReelsUntil = if (reelsMonoRem != null) {
            if (reelsMonoRem > 0L) nowMillis + reelsMonoRem else 0L
        } else {
            rawReelsUntil
        }

        val dailyAnchor = MonotonicAnchor(
            anchorElapsedMillis = prefs[Keys.DAILY_LIMIT_ANCHOR_ELAPSED] ?: -1L,
            durationMillis = prefs[Keys.DAILY_LIMIT_COOLDOWN_REMAINING] ?: 0L,
            bootCount = prefs[Keys.DAILY_LIMIT_ANCHOR_BOOT_COUNT] ?: -1
        )
        val rawDailyChanged = prefs[Keys.DAILY_LIMIT_LAST_CHANGED_MILLIS] ?: 0L
        val dailyMonoRem = dailyAnchor.remainingMillisOrNull(nowElapsed, bootCount)
        val effectiveDailyChanged = if (dailyMonoRem != null) {
            if (dailyMonoRem > 0L) {
                (nowMillis + dailyMonoRem - GuardSettings.DAILY_LIMIT_COOLDOWN_MILLIS).coerceAtLeast(1L)
            } else {
                0L
            }
        } else {
            rawDailyChanged
        }

        GuardSettings(
            dailyLimit = prefs[Keys.DAILY_LIMIT] ?: 10,
            dailyLimitLastChangedMillis = effectiveDailyChanged,
            counterSize = prefs[Keys.COUNTER_SIZE]?.let { runCatching { CounterSize.valueOf(it) }.getOrNull() } ?: CounterSize.MEDIUM,
            blockStyle = prefs[Keys.BLOCK_STYLE]?.let { runCatching { BlockStyle.valueOf(it) }.getOrNull() } ?: BlockStyle.OVERLAY_AND_BACK,
            cooldownSeconds = prefs[Keys.COOLDOWN_SECONDS] ?: 30,
            enabledPlatforms = prefs[Keys.ENABLED_PLATFORMS] ?: setOf("instagram", "youtube", "facebook", "snapchat"),
            strictLockUntilMillis = effectiveStrictUntil,
            strictLockBlockReels = prefs[Keys.STRICT_LOCK_BLOCK_REELS] ?: true,
            reelsLockUntilMillis = effectiveReelsUntil,
            sleepWindowEnabled = prefs[Keys.SLEEP_WINDOW_ENABLED] ?: false,
            sleepWindowStartMinute = prefs[Keys.SLEEP_WINDOW_START_MIN] ?: 30,   // 12:30 am
            sleepWindowEndMinute = prefs[Keys.SLEEP_WINDOW_END_MIN] ?: 390,      // 6:30 am
            sleepWindowBlockReels = prefs[Keys.SLEEP_WINDOW_BLOCK_REELS] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            setupEpochDay = prefs[Keys.SETUP_EPOCH_DAY] ?: today.toEpochDay(),
            freezesLeft = prefs[Keys.FREEZES_LEFT] ?: 2,
            lastFreezeRefillWeekEpochDay = prefs[Keys.LAST_REFILL_WEEK] ?: monthStartEpoch,
            bestStreak = prefs[Keys.BEST_STREAK] ?: 0,
            overlayX = prefs[Keys.OVERLAY_X] ?: 0,
            overlayY = prefs[Keys.OVERLAY_Y] ?: 220,
            pillHiddenUntilMillis = prefs[Keys.PILL_HIDDEN_UNTIL] ?: 0L,
            snoozedUntilMillis = prefs[Keys.SNOOZED_UNTIL] ?: 0L,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            calmerMotion = prefs[Keys.CALMER_MOTION] ?: false,
            strictLockAnchor = strictAnchor,
            reelsLockAnchor = reelsAnchor,
            dailyLimitAnchor = dailyAnchor
        )
    }

    suspend fun getSettings(): GuardSettings = settingsFlow.first()

    /**
     * Updates the daily cap if at least 7 days have passed since the previous change.
     * Uses monotonic uptime anchor when in the same boot session to resist wall-clock jumps.
     * Returns true if the limit was updated, false if blocked by cooldown or unchanged.
     */
    suspend fun setDailyLimit(
        limit: Int,
        nowMillis: Long = System.currentTimeMillis(),
        elapsedRealtimeMillis: Long = readElapsedRealtime(),
        bootCount: Int = readBootCount(context)
    ): Boolean {
        val coerced = limit.coerceIn(1, 500)
        var changed = false
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.DAILY_LIMIT] ?: 10
            val lastChanged = prefs[Keys.DAILY_LIMIT_LAST_CHANGED_MILLIS] ?: 0L
            val anchor = MonotonicAnchor(
                anchorElapsedMillis = prefs[Keys.DAILY_LIMIT_ANCHOR_ELAPSED] ?: -1L,
                durationMillis = prefs[Keys.DAILY_LIMIT_COOLDOWN_REMAINING] ?: 0L,
                bootCount = prefs[Keys.DAILY_LIMIT_ANCHOR_BOOT_COUNT] ?: -1
            )
            val monoRem = anchor.remainingMillisOrNull(elapsedRealtimeMillis, bootCount)
            val lockedByCooldown = if (monoRem != null) {
                monoRem > 0L
            } else {
                lastChanged > 0L && nowMillis < lastChanged + GuardSettings.DAILY_LIMIT_COOLDOWN_MILLIS
            }
            if (!lockedByCooldown && coerced != current) {
                prefs[Keys.DAILY_LIMIT] = coerced
                prefs[Keys.DAILY_LIMIT_LAST_CHANGED_MILLIS] = nowMillis
                prefs[Keys.DAILY_LIMIT_ANCHOR_ELAPSED] = elapsedRealtimeMillis
                prefs[Keys.DAILY_LIMIT_COOLDOWN_REMAINING] = GuardSettings.DAILY_LIMIT_COOLDOWN_MILLIS
                prefs[Keys.DAILY_LIMIT_ANCHOR_BOOT_COUNT] = bootCount
                changed = true
            }
        }
        return changed
    }

    suspend fun setCounterSize(size: CounterSize) {
        context.dataStore.edit {
            it[Keys.COUNTER_SIZE] = size.name
            if (size.visible) {
                // Switching back to Small/Medium/Large manually re-enables the pill
                it[Keys.PILL_HIDDEN_UNTIL] = 0L
            }
        }
    }

    suspend fun setPillHiddenUntil(untilMillis: Long) {
        context.dataStore.edit { it[Keys.PILL_HIDDEN_UNTIL] = untilMillis }
    }

    suspend fun showPillAgain() {
        context.dataStore.edit { prefs ->
            prefs[Keys.PILL_HIDDEN_UNTIL] = 0L
            val curSize = prefs[Keys.COUNTER_SIZE]?.let { runCatching { CounterSize.valueOf(it) }.getOrNull() }
            if (curSize == CounterSize.HIDDEN) {
                prefs[Keys.COUNTER_SIZE] = CounterSize.MEDIUM.name
            }
        }
    }

    suspend fun setBlockStyle(style: BlockStyle) {
        context.dataStore.edit { it[Keys.BLOCK_STYLE] = style.name }
    }

    suspend fun setCooldownSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.COOLDOWN_SECONDS] = seconds.coerceIn(0, 300) }
    }

    suspend fun togglePlatform(platformKey: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.ENABLED_PLATFORMS] ?: setOf("instagram", "youtube", "facebook", "snapchat")).toMutableSet()
            if (enabled) current.add(platformKey) else current.remove(platformKey)
            prefs[Keys.ENABLED_PLATFORMS] = current
        }
    }

    suspend fun startStrictLock(
        untilMillis: Long,
        blockReels: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        elapsedRealtimeMillis: Long = readElapsedRealtime(),
        bootCount: Int = readBootCount(context)
    ) {
        context.dataStore.edit { prefs ->
            val prevUntil = prefs[Keys.STRICT_LOCK_UNTIL] ?: 0L
            val prevAnchor = MonotonicAnchor(
                anchorElapsedMillis = prefs[Keys.STRICT_LOCK_ANCHOR_ELAPSED] ?: -1L,
                durationMillis = prefs[Keys.STRICT_LOCK_DURATION] ?: 0L,
                bootCount = prefs[Keys.STRICT_LOCK_ANCHOR_BOOT_COUNT] ?: -1
            )
            val prevMonoRem = prevAnchor.remainingMillisOrNull(elapsedRealtimeMillis, bootCount)
            val prevRemaining = prevMonoRem ?: (prevUntil - nowMillis).coerceAtLeast(0L)
            val prevActive = prevRemaining > 0L
            val newDuration = (untilMillis - nowMillis).coerceAtLeast(0L)
            // Never shorten an active Nap Mode timer!
            if (!prevActive || newDuration > prevRemaining) {
                prefs[Keys.STRICT_LOCK_UNTIL] = untilMillis
                prefs[Keys.STRICT_LOCK_BLOCK_REELS] = blockReels
                prefs[Keys.STRICT_LOCK_ANCHOR_ELAPSED] = elapsedRealtimeMillis
                prefs[Keys.STRICT_LOCK_DURATION] = newDuration
                prefs[Keys.STRICT_LOCK_ANCHOR_BOOT_COUNT] = bootCount
                // Clear any active snooze immediately
                prefs[Keys.SNOOZED_UNTIL] = 0L
            }
        }
    }

    suspend fun startReelsLock(
        untilMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        elapsedRealtimeMillis: Long = readElapsedRealtime(),
        bootCount: Int = readBootCount(context)
    ) {
        context.dataStore.edit { prefs ->
            val prevUntil = prefs[Keys.REELS_LOCK_UNTIL] ?: 0L
            val prevAnchor = MonotonicAnchor(
                anchorElapsedMillis = prefs[Keys.REELS_LOCK_ANCHOR_ELAPSED] ?: -1L,
                durationMillis = prefs[Keys.REELS_LOCK_DURATION] ?: 0L,
                bootCount = prefs[Keys.REELS_LOCK_ANCHOR_BOOT_COUNT] ?: -1
            )
            val prevMonoRem = prevAnchor.remainingMillisOrNull(elapsedRealtimeMillis, bootCount)
            val prevRemaining = prevMonoRem ?: (prevUntil - nowMillis).coerceAtLeast(0L)
            val prevActive = prevRemaining > 0L
            val newDuration = (untilMillis - nowMillis).coerceAtLeast(0L)
            if (!prevActive || newDuration > prevRemaining) {
                prefs[Keys.REELS_LOCK_UNTIL] = untilMillis
                prefs[Keys.REELS_LOCK_ANCHOR_ELAPSED] = elapsedRealtimeMillis
                prefs[Keys.REELS_LOCK_DURATION] = newDuration
                prefs[Keys.REELS_LOCK_ANCHOR_BOOT_COUNT] = bootCount
                prefs[Keys.SNOOZED_UNTIL] = 0L
            }
        }
    }

    suspend fun setStrictLockBlockReels(
        enabled: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        elapsedRealtimeMillis: Long = readElapsedRealtime(),
        bootCount: Int = readBootCount(context)
    ) {
        context.dataStore.edit { prefs ->
            val until = prefs[Keys.STRICT_LOCK_UNTIL] ?: 0L
            val anchor = MonotonicAnchor(
                anchorElapsedMillis = prefs[Keys.STRICT_LOCK_ANCHOR_ELAPSED] ?: -1L,
                durationMillis = prefs[Keys.STRICT_LOCK_DURATION] ?: 0L,
                bootCount = prefs[Keys.STRICT_LOCK_ANCHOR_BOOT_COUNT] ?: -1
            )
            val monoRem = anchor.remainingMillisOrNull(elapsedRealtimeMillis, bootCount)
            val active = if (monoRem != null) monoRem > 0L else until > nowMillis
            if (!active || enabled) {
                prefs[Keys.STRICT_LOCK_BLOCK_REELS] = enabled
            }
        }
    }

    /**
     * Re-anchors Nap Mode, quick 1-hour Reels lock, and the 7-day daily cap cooldown
     * on ACTION_TIME_CHANGED, ACTION_DATE_CHANGED, ACTION_BOOT_COMPLETED, or app update.
     */
    suspend fun reanchorTimers(
        nowMillis: Long = System.currentTimeMillis(),
        elapsedRealtimeMillis: Long = readElapsedRealtime(),
        bootCount: Int = readBootCount(context)
    ) {
        context.dataStore.edit { prefs ->
            val rawStrictUntil = prefs[Keys.STRICT_LOCK_UNTIL] ?: 0L
            val strictAnchor = MonotonicAnchor(
                anchorElapsedMillis = prefs[Keys.STRICT_LOCK_ANCHOR_ELAPSED] ?: -1L,
                durationMillis = prefs[Keys.STRICT_LOCK_DURATION] ?: 0L,
                bootCount = prefs[Keys.STRICT_LOCK_ANCHOR_BOOT_COUNT] ?: -1
            )
            if (rawStrictUntil > 0L || strictAnchor.isSet) {
                val (newUntil, newAnchor) = strictAnchor.reanchorDeadline(
                    wallUntilMillis = rawStrictUntil,
                    nowMillis = nowMillis,
                    currentElapsedMillis = elapsedRealtimeMillis,
                    currentBootCount = bootCount
                )
                prefs[Keys.STRICT_LOCK_UNTIL] = newUntil
                prefs[Keys.STRICT_LOCK_ANCHOR_ELAPSED] = newAnchor.anchorElapsedMillis
                prefs[Keys.STRICT_LOCK_DURATION] = newAnchor.durationMillis
                prefs[Keys.STRICT_LOCK_ANCHOR_BOOT_COUNT] = newAnchor.bootCount
            }

            val rawReelsUntil = prefs[Keys.REELS_LOCK_UNTIL] ?: 0L
            val reelsAnchor = MonotonicAnchor(
                anchorElapsedMillis = prefs[Keys.REELS_LOCK_ANCHOR_ELAPSED] ?: -1L,
                durationMillis = prefs[Keys.REELS_LOCK_DURATION] ?: 0L,
                bootCount = prefs[Keys.REELS_LOCK_ANCHOR_BOOT_COUNT] ?: -1
            )
            if (rawReelsUntil > 0L || reelsAnchor.isSet) {
                val (newUntil, newAnchor) = reelsAnchor.reanchorDeadline(
                    wallUntilMillis = rawReelsUntil,
                    nowMillis = nowMillis,
                    currentElapsedMillis = elapsedRealtimeMillis,
                    currentBootCount = bootCount
                )
                prefs[Keys.REELS_LOCK_UNTIL] = newUntil
                prefs[Keys.REELS_LOCK_ANCHOR_ELAPSED] = newAnchor.anchorElapsedMillis
                prefs[Keys.REELS_LOCK_DURATION] = newAnchor.durationMillis
                prefs[Keys.REELS_LOCK_ANCHOR_BOOT_COUNT] = newAnchor.bootCount
            }

            val rawDailyChanged = prefs[Keys.DAILY_LIMIT_LAST_CHANGED_MILLIS] ?: 0L
            val dailyAnchor = MonotonicAnchor(
                anchorElapsedMillis = prefs[Keys.DAILY_LIMIT_ANCHOR_ELAPSED] ?: -1L,
                durationMillis = prefs[Keys.DAILY_LIMIT_COOLDOWN_REMAINING] ?: 0L,
                bootCount = prefs[Keys.DAILY_LIMIT_ANCHOR_BOOT_COUNT] ?: -1
            )
            if (rawDailyChanged > 0L || dailyAnchor.isSet) {
                val rawDailyUnlock = if (rawDailyChanged > 0L) {
                    rawDailyChanged + GuardSettings.DAILY_LIMIT_COOLDOWN_MILLIS
                } else {
                    0L
                }
                val (newUnlock, newAnchor) = dailyAnchor.reanchorDeadline(
                    wallUntilMillis = rawDailyUnlock,
                    nowMillis = nowMillis,
                    currentElapsedMillis = elapsedRealtimeMillis,
                    currentBootCount = bootCount
                )
                prefs[Keys.DAILY_LIMIT_LAST_CHANGED_MILLIS] = if (newUnlock > 0L) {
                    (newUnlock - GuardSettings.DAILY_LIMIT_COOLDOWN_MILLIS).coerceAtLeast(1L)
                } else {
                    0L
                }
                prefs[Keys.DAILY_LIMIT_ANCHOR_ELAPSED] = newAnchor.anchorElapsedMillis
                prefs[Keys.DAILY_LIMIT_COOLDOWN_REMAINING] = newAnchor.durationMillis
                prefs[Keys.DAILY_LIMIT_ANCHOR_BOOT_COUNT] = newAnchor.bootCount
            }
        }
    }

    suspend fun setSleepWindowEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SLEEP_WINDOW_ENABLED] = enabled }
    }

    suspend fun setSleepWindowTimes(startMinute: Int, endMinute: Int, blockReels: Boolean) {
        context.dataStore.edit {
            it[Keys.SLEEP_WINDOW_START_MIN] = ((startMinute % 1440) + 1440) % 1440
            it[Keys.SLEEP_WINDOW_END_MIN] = ((endMinute % 1440) + 1440) % 1440
            it[Keys.SLEEP_WINDOW_BLOCK_REELS] = blockReels
        }
    }

    suspend fun setSnoozedUntil(untilMillis: Long) {
        context.dataStore.edit { it[Keys.SNOOZED_UNTIL] = untilMillis }
    }

    suspend fun markOnboardingCompleted() {
        val today = LocalDate.now()
        val monthStartEpoch = StreakCalculator.monthStartOf(today).toEpochDay()
        context.dataStore.edit {
            it[Keys.ONBOARDING_DONE] = true
            if (it[Keys.SETUP_EPOCH_DAY] == null) {
                it[Keys.SETUP_EPOCH_DAY] = today.toEpochDay()
            }
            if (it[Keys.LAST_REFILL_WEEK] == null) {
                it[Keys.LAST_REFILL_WEEK] = monthStartEpoch
            }
        }
    }

    suspend fun updateOverlayPosition(x: Int, y: Int) {
        context.dataStore.edit {
            it[Keys.OVERLAY_X] = x
            it[Keys.OVERLAY_Y] = y
        }
    }

    suspend fun updateFreezeState(freezesLeft: Int, refillWeekEpochDay: Long) {
        context.dataStore.edit {
            it[Keys.FREEZES_LEFT] = freezesLeft.coerceIn(0, 2)
            it[Keys.LAST_REFILL_WEEK] = refillWeekEpochDay
        }
    }

    suspend fun updateBestStreak(best: Int) {
        context.dataStore.edit { prefs ->
            val prev = prefs[Keys.BEST_STREAK] ?: 0
            if (best > prev) prefs[Keys.BEST_STREAK] = best
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setCalmerMotion(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CALMER_MOTION] = enabled }
    }

    companion object {
        fun readElapsedRealtime(): Long = try {
            SystemClock.elapsedRealtime()
        } catch (_: Throwable) {
            -1L
        }

        fun readBootCount(context: Context): Int = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        } catch (_: Throwable) {
            -1
        }
    }
}

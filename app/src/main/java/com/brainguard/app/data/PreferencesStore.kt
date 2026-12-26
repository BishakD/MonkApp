package com.brainguard.app.data

import android.content.Context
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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "brainguard_prefs")

class PreferencesStore(private val context: Context) {
    private object Keys {
        val DAILY_LIMIT = intPreferencesKey("daily_limit")
        val DAILY_LIMIT_LAST_CHANGED_MILLIS = longPreferencesKey("daily_limit_last_changed_millis")
        val COUNTER_SIZE = stringPreferencesKey("counter_size")
        val BLOCK_STYLE = stringPreferencesKey("block_style")
        val COOLDOWN_SECONDS = intPreferencesKey("cooldown_seconds")
        val ENABLED_PLATFORMS = stringSetPreferencesKey("enabled_platforms")
        // Timed Strict Mode
        val STRICT_LOCK_UNTIL = longPreferencesKey("strict_lock_until")
        val STRICT_LOCK_BLOCK_REELS = booleanPreferencesKey("strict_lock_block_reels")
        // Quick 1-hour Reels-only lock from the floating pill
        val REELS_LOCK_UNTIL = longPreferencesKey("reels_lock_until")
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
        val mondayEpoch = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        GuardSettings(
            dailyLimit = prefs[Keys.DAILY_LIMIT] ?: 10,
            dailyLimitLastChangedMillis = prefs[Keys.DAILY_LIMIT_LAST_CHANGED_MILLIS] ?: 0L,
            counterSize = prefs[Keys.COUNTER_SIZE]?.let { runCatching { CounterSize.valueOf(it) }.getOrNull() } ?: CounterSize.MEDIUM,
            blockStyle = prefs[Keys.BLOCK_STYLE]?.let { runCatching { BlockStyle.valueOf(it) }.getOrNull() } ?: BlockStyle.OVERLAY_AND_BACK,
            cooldownSeconds = prefs[Keys.COOLDOWN_SECONDS] ?: 30,
            enabledPlatforms = prefs[Keys.ENABLED_PLATFORMS] ?: setOf("instagram", "youtube", "facebook", "snapchat"),
            strictLockUntilMillis = prefs[Keys.STRICT_LOCK_UNTIL] ?: 0L,
            strictLockBlockReels = prefs[Keys.STRICT_LOCK_BLOCK_REELS] ?: true,
            reelsLockUntilMillis = prefs[Keys.REELS_LOCK_UNTIL] ?: 0L,
            sleepWindowEnabled = prefs[Keys.SLEEP_WINDOW_ENABLED] ?: false,
            sleepWindowStartMinute = prefs[Keys.SLEEP_WINDOW_START_MIN] ?: 30,   // 12:30 am
            sleepWindowEndMinute = prefs[Keys.SLEEP_WINDOW_END_MIN] ?: 390,      // 6:30 am
            sleepWindowBlockReels = prefs[Keys.SLEEP_WINDOW_BLOCK_REELS] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            setupEpochDay = prefs[Keys.SETUP_EPOCH_DAY] ?: today.toEpochDay(),
            freezesLeft = prefs[Keys.FREEZES_LEFT] ?: 2,
            lastFreezeRefillWeekEpochDay = prefs[Keys.LAST_REFILL_WEEK] ?: mondayEpoch,
            bestStreak = prefs[Keys.BEST_STREAK] ?: 0,
            overlayX = prefs[Keys.OVERLAY_X] ?: 0,
            overlayY = prefs[Keys.OVERLAY_Y] ?: 220,
            pillHiddenUntilMillis = prefs[Keys.PILL_HIDDEN_UNTIL] ?: 0L,
            snoozedUntilMillis = prefs[Keys.SNOOZED_UNTIL] ?: 0L,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            calmerMotion = prefs[Keys.CALMER_MOTION] ?: false
        )
    }

    suspend fun getSettings(): GuardSettings = settingsFlow.first()

    /**
     * Updates the daily cap if at least 7 days have passed since the previous change.
     * Returns true if the limit was updated, false if blocked by cooldown or unchanged.
     */
    suspend fun setDailyLimit(limit: Int, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val coerced = limit.coerceIn(1, 500)
        var changed = false
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.DAILY_LIMIT] ?: 10
            val lastChanged = prefs[Keys.DAILY_LIMIT_LAST_CHANGED_MILLIS] ?: 0L
            val lockedByCooldown = lastChanged > 0L && nowMillis < lastChanged + GuardSettings.DAILY_LIMIT_COOLDOWN_MILLIS
            if (!lockedByCooldown && coerced != current) {
                prefs[Keys.DAILY_LIMIT] = coerced
                prefs[Keys.DAILY_LIMIT_LAST_CHANGED_MILLIS] = nowMillis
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

    suspend fun startStrictLock(untilMillis: Long, blockReels: Boolean) {
        context.dataStore.edit {
            val prev = it[Keys.STRICT_LOCK_UNTIL] ?: 0L
            // Never shorten an active Strict Mode timer!
            if (untilMillis > prev || prev <= System.currentTimeMillis()) {
                it[Keys.STRICT_LOCK_UNTIL] = untilMillis
                it[Keys.STRICT_LOCK_BLOCK_REELS] = blockReels
                // Clear any active snooze immediately
                it[Keys.SNOOZED_UNTIL] = 0L
            }
        }
    }

    suspend fun startReelsLock(untilMillis: Long) {
        context.dataStore.edit {
            val prev = it[Keys.REELS_LOCK_UNTIL] ?: 0L
            if (untilMillis > prev || prev <= System.currentTimeMillis()) {
                it[Keys.REELS_LOCK_UNTIL] = untilMillis
                it[Keys.SNOOZED_UNTIL] = 0L
            }
        }
    }

    suspend fun setStrictLockBlockReels(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val until = prefs[Keys.STRICT_LOCK_UNTIL] ?: 0L
            if (until <= System.currentTimeMillis() || enabled) {
                prefs[Keys.STRICT_LOCK_BLOCK_REELS] = enabled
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
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        context.dataStore.edit {
            it[Keys.ONBOARDING_DONE] = true
            if (it[Keys.SETUP_EPOCH_DAY] == null) {
                it[Keys.SETUP_EPOCH_DAY] = today.toEpochDay()
            }
            if (it[Keys.LAST_REFILL_WEEK] == null) {
                it[Keys.LAST_REFILL_WEEK] = monday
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
}

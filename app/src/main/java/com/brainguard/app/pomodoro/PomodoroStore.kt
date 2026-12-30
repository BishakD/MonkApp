package com.brainguard.app.pomodoro

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

import java.time.LocalDate

/**
 * Fully isolated local persistence for the Pomodoro timer feature.
 * Uses its own SharedPreferences file so Reel tracking, Room DB, and Nap Mode remain untouched.
 */
class PomodoroStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val focusLock = Any()

    private val _presets = MutableStateFlow(loadPresets())
    val presets: StateFlow<List<PomodoroPreset>> = _presets.asStateFlow()

    private val _activeState = MutableStateFlow(loadActiveState())
    val activeState: StateFlow<PomodoroActiveState?> = _activeState.asStateFlow()

    private val _pinnedPresetIds = MutableStateFlow(loadPinnedPresetIds(_presets.value))
    val pinnedPresetIds: StateFlow<List<String>> = _pinnedPresetIds.asStateFlow()

    private val _todayFocusMillis = MutableStateFlow(loadTodayFocusMillis())
    val todayFocusMillis: StateFlow<Long> = _todayFocusMillis.asStateFlow()

    private fun loadTodayFocusMillis(todayEpochDay: Long = LocalDate.now().toEpochDay()): Long {
        val storedDay = prefs.getLong(KEY_TODAY_FOCUS_EPOCH_DAY, Long.MIN_VALUE)
        val storedMillis = prefs.getLong(KEY_TODAY_FOCUS_MILLIS, 0L)
        val (day, safeMillis) = PomodoroSchedule.rolloverFocusDay(storedDay, storedMillis, todayEpochDay)
        if (storedDay != day || storedMillis != safeMillis) {
            prefs.edit()
                .putLong(KEY_TODAY_FOCUS_EPOCH_DAY, day)
                .putLong(KEY_TODAY_FOCUS_MILLIS, safeMillis)
                .apply()
        }
        return safeMillis
    }

    fun refreshTodayFocusDay(todayEpochDay: Long = LocalDate.now().toEpochDay()) {
        synchronized(focusLock) {
            val storedDay = prefs.getLong(KEY_TODAY_FOCUS_EPOCH_DAY, Long.MIN_VALUE)
            val storedMillis = prefs.getLong(KEY_TODAY_FOCUS_MILLIS, 0L)
            val (day, safeMillis) = PomodoroSchedule.rolloverFocusDay(storedDay, storedMillis, todayEpochDay)
            if (storedDay != day || storedMillis != safeMillis) {
                prefs.edit()
                    .putLong(KEY_TODAY_FOCUS_EPOCH_DAY, day)
                    .putLong(KEY_TODAY_FOCUS_MILLIS, safeMillis)
                    .apply()
            }
            if (_todayFocusMillis.value != safeMillis) {
                _todayFocusMillis.value = safeMillis
            }
        }
    }

    fun addTodayFocusMillis(
        deltaMillis: Long,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ) {
        synchronized(focusLock) {
            val storedDay = prefs.getLong(KEY_TODAY_FOCUS_EPOCH_DAY, Long.MIN_VALUE)
            val storedMillis = prefs.getLong(KEY_TODAY_FOCUS_MILLIS, 0L)
            val (day, updatedMillis) = PomodoroSchedule.applyFocusDelta(
                storedEpochDay = storedDay,
                storedMillis = storedMillis,
                deltaMillis = deltaMillis,
                todayEpochDay = todayEpochDay
            )
            if (storedDay != day || storedMillis != updatedMillis) {
                prefs.edit()
                    .putLong(KEY_TODAY_FOCUS_EPOCH_DAY, day)
                    .putLong(KEY_TODAY_FOCUS_MILLIS, updatedMillis)
                    .apply()
            }
            if (_todayFocusMillis.value != updatedMillis) {
                _todayFocusMillis.value = updatedMillis
            }
        }
    }

    private fun loadPresets(): List<PomodoroPreset> {
        val initialized = prefs.getBoolean(KEY_PRESETS_INITIALIZED, false)
        val raw = prefs.getString(KEY_PRESETS_JSON, null)
        if (!initialized || raw.isNullOrBlank()) {
            val defaults = PomodoroSchedule.defaultPresets()
            prefs.edit()
                .putBoolean(KEY_PRESETS_INITIALIZED, true)
                .putBoolean(KEY_PRESETS_MIGRATION_V27, true)
                .putString(KEY_PRESETS_JSON, gson.toJson(defaults))
                .apply()
            return defaults
        }
        val loaded = runCatching {
            val type = object : TypeToken<List<PomodoroPreset>>() {}.type
            gson.fromJson<List<PomodoroPreset>>(raw, type) ?: emptyList()
        }.getOrElse {
            PomodoroSchedule.defaultPresets()
        }
        return if (!prefs.getBoolean(KEY_PRESETS_MIGRATION_V27, false)) {
            val migrated = loaded
                .filterNot {
                    it.id == "preset_exam_45_15_4h" &&
                        it.isDefault &&
                        it.label == "Marathon Study" &&
                        it.focusMinutes == 45 &&
                        it.breakMinutes == 15 &&
                        it.totalMinutes == 240
                }
                .map { preset ->
                    if (preset.id == "preset_classic_25_5_3h" && preset.label == "Classic Focus") {
                        preset.copy(label = "Classic")
                    } else {
                        preset
                    }
                }
            prefs.edit().apply {
                putBoolean(KEY_PRESETS_MIGRATION_V27, true)
                if (migrated != loaded) {
                    putString(KEY_PRESETS_JSON, gson.toJson(migrated))
                }
            }.apply()
            migrated
        } else {
            loaded
        }
    }

    private fun loadActiveState(): PomodoroActiveState? {
        val raw = prefs.getString(KEY_ACTIVE_JSON, null) ?: return null
        return runCatching {
            gson.fromJson(raw, PomodoroActiveState::class.java)
        }.getOrNull()
    }

    private fun loadPinnedPresetIds(availablePresets: List<PomodoroPreset>): List<String> {
        val availableIds = availablePresets.mapTo(HashSet()) { it.id }
        val initialized = prefs.getBoolean(KEY_PINNED_INITIALIZED, false)
        if (!initialized) {
            val defaults = availablePresets
                .filter { it.isDefault }
                .ifEmpty { availablePresets }
                .take(MAX_PINNED_TIMERS)
                .map { it.id }
            prefs.edit()
                .putBoolean(KEY_PINNED_INITIALIZED, true)
                .putString(KEY_PINNED_IDS_JSON, gson.toJson(defaults))
                .apply()
            return defaults
        }
        val raw = prefs.getString(KEY_PINNED_IDS_JSON, null) ?: return emptyList()
        val loaded = runCatching {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson<List<String>>(raw, type) ?: emptyList()
        }.getOrElse { emptyList() }
        val filtered = loaded
            .filter { it in availableIds }
            .distinct()
            .take(MAX_PINNED_TIMERS)
        if (filtered != loaded) {
            prefs.edit()
                .putString(KEY_PINNED_IDS_JSON, gson.toJson(filtered))
                .apply()
        }
        return filtered
    }

    fun savePinnedPresetIds(ids: List<String>) {
        val availableIds = _presets.value.mapTo(HashSet()) { it.id }
        val cleaned = ids
            .filter { it in availableIds }
            .distinct()
            .take(MAX_PINNED_TIMERS)
        _pinnedPresetIds.value = cleaned
        prefs.edit()
            .putBoolean(KEY_PINNED_INITIALIZED, true)
            .putString(KEY_PINNED_IDS_JSON, gson.toJson(cleaned))
            .apply()
    }

    fun savePresets(list: List<PomodoroPreset>) {
        _presets.value = list
        prefs.edit()
            .putBoolean(KEY_PRESETS_INITIALIZED, true)
            .putBoolean(KEY_PRESETS_MIGRATION_V27, true)
            .putString(KEY_PRESETS_JSON, gson.toJson(list))
            .apply()
    }

    fun saveActiveState(state: PomodoroActiveState?) {
        _activeState.value = state
        prefs.edit().apply {
            if (state == null) remove(KEY_ACTIVE_JSON)
            else putString(KEY_ACTIVE_JSON, gson.toJson(state))
        }.apply()
    }

    fun getActiveState(): PomodoroActiveState? = _activeState.value

    companion object {
        const val MAX_PINNED_TIMERS = 3
        private const val PREFS_NAME = "monk_pomodoro_prefs"
        private const val KEY_PRESETS_INITIALIZED = "presets_initialized"
        private const val KEY_PRESETS_MIGRATION_V27 = "presets_migration_v27"
        private const val KEY_PRESETS_JSON = "presets_json"
        private const val KEY_ACTIVE_JSON = "active_state_json"
        private const val KEY_PINNED_INITIALIZED = "pinned_initialized"
        private const val KEY_PINNED_IDS_JSON = "pinned_ids_json"
        private const val KEY_TODAY_FOCUS_EPOCH_DAY = "today_focus_epoch_day"
        private const val KEY_TODAY_FOCUS_MILLIS = "today_focus_millis"
    }
}

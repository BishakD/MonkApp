package com.brainguard.app.pomodoro

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fully isolated local persistence for the Pomodoro timer feature.
 * Uses its own SharedPreferences file so Reel tracking, Room DB, and Monk Mode remain untouched.
 */
class PomodoroStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    private val _presets = MutableStateFlow(loadPresets())
    val presets: StateFlow<List<PomodoroPreset>> = _presets.asStateFlow()

    private val _activeState = MutableStateFlow(loadActiveState())
    val activeState: StateFlow<PomodoroActiveState?> = _activeState.asStateFlow()

    private fun loadPresets(): List<PomodoroPreset> {
        val initialized = prefs.getBoolean(KEY_PRESETS_INITIALIZED, false)
        val raw = prefs.getString(KEY_PRESETS_JSON, null)
        if (!initialized || raw.isNullOrBlank()) {
            val defaults = PomodoroSchedule.defaultPresets()
            prefs.edit()
                .putBoolean(KEY_PRESETS_INITIALIZED, true)
                .putString(KEY_PRESETS_JSON, gson.toJson(defaults))
                .apply()
            return defaults
        }
        return runCatching {
            val type = object : TypeToken<List<PomodoroPreset>>() {}.type
            gson.fromJson<List<PomodoroPreset>>(raw, type) ?: emptyList()
        }.getOrElse {
            PomodoroSchedule.defaultPresets()
        }
    }

    private fun loadActiveState(): PomodoroActiveState? {
        val raw = prefs.getString(KEY_ACTIVE_JSON, null) ?: return null
        return runCatching {
            gson.fromJson(raw, PomodoroActiveState::class.java)
        }.getOrNull()
    }

    fun savePresets(list: List<PomodoroPreset>) {
        _presets.value = list
        prefs.edit()
            .putBoolean(KEY_PRESETS_INITIALIZED, true)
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
        private const val PREFS_NAME = "monk_pomodoro_prefs"
        private const val KEY_PRESETS_INITIALIZED = "presets_initialized"
        private const val KEY_PRESETS_JSON = "presets_json"
        private const val KEY_ACTIVE_JSON = "active_state_json"
    }
}

package com.brainguard.app.pomodoro

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate

private val Context.pomodoroDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "monk_pomodoro_prefs",
    produceMigrations = { ctx -> listOf(SharedPreferencesMigration(ctx, "monk_pomodoro_prefs")) }
)

/**
 * Fully isolated local persistence for the Pomodoro timer feature backed by Preferences DataStore.
 * Hydrates asynchronously on [ioDispatcher] with a synchronous [StateFlow] API, version-guarded
 * keys, a FIFO single-consumer write queue, and pre-hydration delta buffering for daily focus time.
 */
class PomodoroStore internal constructor(
    private val dataStore: DataStore<Preferences>,
    ioDispatcher: CoroutineDispatcher,
    private val todayEpochDayProvider: () -> Long
) {
    constructor(context: Context) : this(
        dataStore = context.applicationContext.pomodoroDataStore,
        ioDispatcher = Dispatchers.IO,
        todayEpochDayProvider = { LocalDate.now().toEpochDay() }
    )

    private object Keys {
        val PRESETS_INITIALIZED = booleanPreferencesKey(KEY_PRESETS_INITIALIZED)
        val PRESETS_MIGRATION_V27 = booleanPreferencesKey(KEY_PRESETS_MIGRATION_V27)
        val PRESETS_JSON = stringPreferencesKey(KEY_PRESETS_JSON)
        val ACTIVE_STATE_JSON = stringPreferencesKey(KEY_ACTIVE_JSON)
        val PINNED_INITIALIZED = booleanPreferencesKey(KEY_PINNED_INITIALIZED)
        val PINNED_IDS_JSON = stringPreferencesKey(KEY_PINNED_IDS_JSON)
        val TODAY_FOCUS_EPOCH_DAY = longPreferencesKey(KEY_TODAY_FOCUS_EPOCH_DAY)
        val TODAY_FOCUS_MILLIS = longPreferencesKey(KEY_TODAY_FOCUS_MILLIS)
    }

    private data class PendingFocusOp(
        val deltaMillis: Long,
        val epochDay: Long
    )

    private val gson = Gson()
    private val presetListType = object : TypeToken<List<PomodoroPreset>>() {}.type
    private val stringListType = object : TypeToken<List<String>>() {}.type

    private val ioScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val writeQueue = Channel<suspend () -> Unit>(capacity = Channel.UNLIMITED)

    private val stateLock = Any()
    private var hydrated = false
    private var presetsMutated = false
    private var presetsVersion = 0L
    private var activeStateMutated = false
    private var activeStateVersion = 0L
    private var pinnedMutated = false
    private var pinnedVersion = 0L

    private var todayFocusEpochDay = Long.MIN_VALUE
    private var todayFocusMillisValue = 0L
    private var todayFocusVersion = 0L
    private val pendingFocusOps = ArrayList<PendingFocusOp>()

    private val _presets = MutableStateFlow(PomodoroSchedule.defaultPresets())
    val presets: StateFlow<List<PomodoroPreset>> = _presets.asStateFlow()

    private val _activeState = MutableStateFlow<PomodoroActiveState?>(null)
    val activeState: StateFlow<PomodoroActiveState?> = _activeState.asStateFlow()

    private val _pinnedPresetIds = MutableStateFlow<List<String>>(emptyList())
    val pinnedPresetIds: StateFlow<List<String>> = _pinnedPresetIds.asStateFlow()

    private val _todayFocusMillis = MutableStateFlow(0L)
    val todayFocusMillis: StateFlow<Long> = _todayFocusMillis.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    private val writerJob: Job = ioScope.launch {
        for (op in writeQueue) {
            runCatching { op() }
        }
    }

    private val hydrateJob: Job = ioScope.launch {
        try {
            val snapshot = readSnapshot()

            // 1. Presets (including default seeding and v27 migration)
            val resolvedPresets = hydratePresets(snapshot)

            // 2. Active timer state
            val rawActive = snapshot[Keys.ACTIVE_STATE_JSON]
            val loadedActive = if (rawActive != null) {
                runCatching { gson.fromJson(rawActive, PomodoroActiveState::class.java) }.getOrNull()
            } else {
                null
            }
            synchronized(stateLock) {
                if (!activeStateMutated) {
                    _activeState.value = loadedActive
                }
            }

            // 3. Pinned preset IDs (uses latest presets if mutated before hydration completed)
            hydratePinnedPresetIds(snapshot, resolvedPresets)

            // 4. Today focus total (folds any pre-hydration refresh/delta ops in exact order)
            val storedDay = snapshot[Keys.TODAY_FOCUS_EPOCH_DAY] ?: Long.MIN_VALUE
            val storedMillis = snapshot[Keys.TODAY_FOCUS_MILLIS] ?: 0L
            val defaultToday = todayEpochDayProvider()
            synchronized(stateLock) {
                applyHydratedFocusLocked(storedDay, storedMillis, defaultToday)
                hydrated = true
            }
        } finally {
            synchronized(stateLock) {
                if (!hydrated) {
                    applyHydratedFocusLocked(Long.MIN_VALUE, 0L, todayEpochDayProvider())
                    hydrated = true
                }
            }
            _isLoaded.value = true
        }
    }

    suspend fun awaitLoaded() {
        hydrateJob.join()
    }

    internal suspend fun awaitPendingWrites() {
        hydrateJob.join()
        val barrier = CompletableDeferred<Unit>()
        writeQueue.trySend { barrier.complete(Unit) }
        barrier.await()
    }

    internal fun closeForTest() {
        hydrateJob.cancel()
        writerJob.cancel()
        writeQueue.close()
    }

    private suspend fun readSnapshot(): Preferences {
        return dataStore.data
            .catch { err ->
                if (err is IOException) emit(emptyPreferences()) else throw err
            }
            .first()
    }

    private fun enqueueWrite(block: suspend () -> Unit) {
        writeQueue.trySend(block)
    }

    private fun hydratePresets(snapshot: Preferences): List<PomodoroPreset> {
        val initialized = snapshot[Keys.PRESETS_INITIALIZED] ?: false
        val raw = snapshot[Keys.PRESETS_JSON]
        val migratedV27 = snapshot[Keys.PRESETS_MIGRATION_V27] ?: false

        val resolved: List<PomodoroPreset>
        val writeJson: String?
        val writeInitialized: Boolean
        val writeMigrationFlag: Boolean

        if (!initialized || raw.isNullOrBlank()) {
            val defaults = PomodoroSchedule.defaultPresets()
            resolved = defaults
            writeJson = gson.toJson(defaults)
            writeInitialized = true
            writeMigrationFlag = true
        } else {
            val loaded = runCatching {
                gson.fromJson<List<PomodoroPreset>>(raw, presetListType) ?: emptyList()
            }.getOrElse {
                PomodoroSchedule.defaultPresets()
            }
            if (!migratedV27) {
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
                resolved = migrated
                writeJson = if (migrated != loaded) gson.toJson(migrated) else null
                writeInitialized = false
                writeMigrationFlag = true
            } else {
                resolved = loaded
                writeJson = null
                writeInitialized = false
                writeMigrationFlag = false
            }
        }

        synchronized(stateLock) {
            if (!presetsMutated) {
                _presets.value = resolved
                if (writeInitialized || writeMigrationFlag || writeJson != null) {
                    val ver = presetsVersion
                    enqueueWrite {
                        val shouldWrite = synchronized(stateLock) { !presetsMutated && presetsVersion == ver }
                        if (shouldWrite) {
                            dataStore.edit { prefs ->
                                if (writeInitialized) prefs[Keys.PRESETS_INITIALIZED] = true
                                if (writeMigrationFlag) prefs[Keys.PRESETS_MIGRATION_V27] = true
                                if (writeJson != null) prefs[Keys.PRESETS_JSON] = writeJson
                            }
                        }
                    }
                }
            }
        }
        return resolved
    }

    private fun hydratePinnedPresetIds(
        snapshot: Preferences,
        hydratedPresets: List<PomodoroPreset>
    ) {
        val effectivePresets = synchronized(stateLock) {
            if (presetsMutated) _presets.value else hydratedPresets
        }
        val availableIds = effectivePresets.mapTo(HashSet()) { it.id }
        val initialized = snapshot[Keys.PINNED_INITIALIZED] ?: false

        val resolved: List<String>
        val writeInitialized: Boolean
        val writeJson: String?

        if (!initialized) {
            val defaults = effectivePresets
                .filter { it.isDefault }
                .ifEmpty { effectivePresets }
                .take(MAX_PINNED_TIMERS)
                .map { it.id }
            resolved = defaults
            writeInitialized = true
            writeJson = gson.toJson(defaults)
        } else {
            val raw = snapshot[Keys.PINNED_IDS_JSON]
            if (raw == null) {
                resolved = emptyList()
                writeInitialized = false
                writeJson = null
            } else {
                val loaded = runCatching {
                    gson.fromJson<List<String>>(raw, stringListType) ?: emptyList()
                }.getOrElse { emptyList() }
                val filtered = loaded
                    .filter { it in availableIds }
                    .distinct()
                    .take(MAX_PINNED_TIMERS)
                resolved = filtered
                writeInitialized = false
                writeJson = if (filtered != loaded) gson.toJson(filtered) else null
            }
        }

        synchronized(stateLock) {
            if (!pinnedMutated) {
                _pinnedPresetIds.value = resolved
                if (writeInitialized || writeJson != null) {
                    val ver = pinnedVersion
                    enqueueWrite {
                        val shouldWrite = synchronized(stateLock) { !pinnedMutated && pinnedVersion == ver }
                        if (shouldWrite) {
                            dataStore.edit { prefs ->
                                if (writeInitialized) prefs[Keys.PINNED_INITIALIZED] = true
                                if (writeJson != null) prefs[Keys.PINNED_IDS_JSON] = writeJson
                            }
                        }
                    }
                }
            }
        }
    }

    private fun applyHydratedFocusLocked(
        storedDay: Long,
        storedMillis: Long,
        defaultTodayEpochDay: Long
    ) {
        var day = storedDay
        var millis = storedMillis
        if (pendingFocusOps.isEmpty()) {
            val rolled = PomodoroSchedule.rolloverFocusDay(day, millis, defaultTodayEpochDay)
            day = rolled.first
            millis = rolled.second
        } else {
            for (op in pendingFocusOps) {
                val updated = PomodoroSchedule.applyFocusDelta(
                    storedEpochDay = day,
                    storedMillis = millis,
                    deltaMillis = op.deltaMillis,
                    todayEpochDay = op.epochDay
                )
                day = updated.first
                millis = updated.second
            }
            pendingFocusOps.clear()
        }

        todayFocusEpochDay = day
        todayFocusMillisValue = millis
        if (_todayFocusMillis.value != millis) {
            _todayFocusMillis.value = millis
        }

        if (storedDay != day || storedMillis != millis) {
            val ver = ++todayFocusVersion
            val targetDay = day
            val targetMillis = millis
            enqueueWrite {
                val shouldWrite = synchronized(stateLock) { todayFocusVersion == ver }
                if (shouldWrite) {
                    dataStore.edit { prefs ->
                        prefs[Keys.TODAY_FOCUS_EPOCH_DAY] = targetDay
                        prefs[Keys.TODAY_FOCUS_MILLIS] = targetMillis
                    }
                }
            }
        }
    }

    fun refreshTodayFocusDay(todayEpochDay: Long = todayEpochDayProvider()) {
        synchronized(stateLock) {
            if (!hydrated) {
                pendingFocusOps.add(PendingFocusOp(deltaMillis = 0L, epochDay = todayEpochDay))
                val (day, safeMillis) = PomodoroSchedule.rolloverFocusDay(
                    todayFocusEpochDay,
                    todayFocusMillisValue,
                    todayEpochDay
                )
                todayFocusEpochDay = day
                todayFocusMillisValue = safeMillis
                if (_todayFocusMillis.value != safeMillis) {
                    _todayFocusMillis.value = safeMillis
                }
                return
            }

            val prevDay = todayFocusEpochDay
            val prevMillis = todayFocusMillisValue
            val (day, safeMillis) = PomodoroSchedule.rolloverFocusDay(prevDay, prevMillis, todayEpochDay)
            todayFocusEpochDay = day
            todayFocusMillisValue = safeMillis
            if (_todayFocusMillis.value != safeMillis) {
                _todayFocusMillis.value = safeMillis
            }
            if (prevDay != day || prevMillis != safeMillis) {
                val ver = ++todayFocusVersion
                enqueueWrite {
                    val shouldWrite = synchronized(stateLock) { todayFocusVersion == ver }
                    if (shouldWrite) {
                        dataStore.edit { prefs ->
                            prefs[Keys.TODAY_FOCUS_EPOCH_DAY] = day
                            prefs[Keys.TODAY_FOCUS_MILLIS] = safeMillis
                        }
                    }
                }
            }
        }
    }

    fun addTodayFocusMillis(
        deltaMillis: Long,
        todayEpochDay: Long = todayEpochDayProvider()
    ) {
        synchronized(stateLock) {
            if (!hydrated) {
                // Buffer the delta with its epochDay so hydration folds it into the persisted total.
                pendingFocusOps.add(PendingFocusOp(deltaMillis = deltaMillis, epochDay = todayEpochDay))
                val (day, optimisticMillis) = PomodoroSchedule.applyFocusDelta(
                    storedEpochDay = todayFocusEpochDay,
                    storedMillis = todayFocusMillisValue,
                    deltaMillis = deltaMillis,
                    todayEpochDay = todayEpochDay
                )
                todayFocusEpochDay = day
                todayFocusMillisValue = optimisticMillis
                if (_todayFocusMillis.value != optimisticMillis) {
                    _todayFocusMillis.value = optimisticMillis
                }
                return
            }

            val prevDay = todayFocusEpochDay
            val prevMillis = todayFocusMillisValue
            val (day, updatedMillis) = PomodoroSchedule.applyFocusDelta(
                storedEpochDay = prevDay,
                storedMillis = prevMillis,
                deltaMillis = deltaMillis,
                todayEpochDay = todayEpochDay
            )
            todayFocusEpochDay = day
            todayFocusMillisValue = updatedMillis
            if (_todayFocusMillis.value != updatedMillis) {
                _todayFocusMillis.value = updatedMillis
            }
            if (prevDay != day || prevMillis != updatedMillis) {
                val ver = ++todayFocusVersion
                enqueueWrite {
                    val shouldWrite = synchronized(stateLock) { todayFocusVersion == ver }
                    if (shouldWrite) {
                        dataStore.edit { prefs ->
                            prefs[Keys.TODAY_FOCUS_EPOCH_DAY] = day
                            prefs[Keys.TODAY_FOCUS_MILLIS] = updatedMillis
                        }
                    }
                }
            }
        }
    }

    fun savePinnedPresetIds(ids: List<String>) {
        val cleaned: List<String>
        val ver: Long
        synchronized(stateLock) {
            val availableIds = _presets.value.mapTo(HashSet()) { it.id }
            cleaned = ids
                .filter { it in availableIds }
                .distinct()
                .take(MAX_PINNED_TIMERS)
            pinnedMutated = true
            _pinnedPresetIds.value = cleaned
            ver = ++pinnedVersion
        }
        val json = gson.toJson(cleaned)
        enqueueWrite {
            val shouldWrite = synchronized(stateLock) { pinnedVersion == ver }
            if (shouldWrite) {
                dataStore.edit { prefs ->
                    prefs[Keys.PINNED_INITIALIZED] = true
                    prefs[Keys.PINNED_IDS_JSON] = json
                }
            }
        }
    }

    fun savePresets(list: List<PomodoroPreset>) {
        val json = gson.toJson(list)
        val ver = synchronized(stateLock) {
            presetsMutated = true
            _presets.value = list
            ++presetsVersion
        }
        enqueueWrite {
            val shouldWrite = synchronized(stateLock) { presetsVersion == ver }
            if (shouldWrite) {
                dataStore.edit { prefs ->
                    prefs[Keys.PRESETS_INITIALIZED] = true
                    prefs[Keys.PRESETS_MIGRATION_V27] = true
                    prefs[Keys.PRESETS_JSON] = json
                }
            }
        }
    }

    fun saveActiveState(state: PomodoroActiveState?) {
        val json = state?.let { gson.toJson(it) }
        val ver = synchronized(stateLock) {
            activeStateMutated = true
            _activeState.value = state
            ++activeStateVersion
        }
        enqueueWrite {
            val shouldWrite = synchronized(stateLock) { activeStateVersion == ver }
            if (shouldWrite) {
                dataStore.edit { prefs ->
                    if (json == null) {
                        prefs.remove(Keys.ACTIVE_STATE_JSON)
                    } else {
                        prefs[Keys.ACTIVE_STATE_JSON] = json
                    }
                }
            }
        }
    }

    fun getActiveState(): PomodoroActiveState? = _activeState.value

    companion object {
        const val MAX_PINNED_TIMERS = 3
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

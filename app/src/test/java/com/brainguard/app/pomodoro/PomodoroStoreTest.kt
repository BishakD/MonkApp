package com.brainguard.app.pomodoro

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.Executors

class PomodoroStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val gson = Gson()

    private fun createDataStore(name: String, scope: CoroutineScope): DataStore<Preferences> {
        val file = File(tempFolder.newFolder(), "$name.preferences_pb")
        return PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file }
        )
    }

    private fun sampleActiveState(id: String = "preset_classic_25_5_3h"): PomodoroActiveState {
        return PomodoroActiveState(
            presetId = id,
            label = "Classic",
            focusMinutes = 25,
            breakMinutes = 5,
            totalMinutes = 180,
            status = PomodoroStatus.RUNNING,
            segmentIndex = 0,
            segmentRemainingMillis = 25 * 60_000L,
            segmentEndTimeMillis = 10_000_000L
        )
    }

    @Test
    fun `fresh store seeds defaults and persists initialization flags`() = runBlocking {
        val executor = Executors.newSingleThreadExecutor()
        val dispatcher = executor.asCoroutineDispatcher()
        val dsScope = CoroutineScope(SupervisorJob() + dispatcher)
        val ds = createDataStore("fresh", dsScope)
        val store = PomodoroStore(ds, dispatcher) { 20_500L }
        try {
            store.awaitPendingWrites()
            val prefs = ds.data.first()
            assertTrue(prefs[booleanPreferencesKey("presets_initialized")] == true)
            assertTrue(prefs[booleanPreferencesKey("presets_migration_v27")] == true)
            assertTrue(prefs[booleanPreferencesKey("pinned_initialized")] == true)
            assertEquals(PomodoroSchedule.defaultPresets(), store.presets.value)
            assertEquals(
                PomodoroSchedule.defaultPresets().take(PomodoroStore.MAX_PINNED_TIMERS).map { it.id },
                store.pinnedPresetIds.value
            )
            assertEquals(0L, store.todayFocusMillis.value)
            assertNull(store.getActiveState())
        } finally {
            store.closeForTest()
            dsScope.cancel()
            executor.shutdownNow()
        }
    }

    @Test
    fun `pre-hydration addTodayFocusMillis folds delta into persisted same-day total`() = runBlocking {
        val executor = Executors.newSingleThreadExecutor()
        val dispatcher = executor.asCoroutineDispatcher()
        val dsScope = CoroutineScope(SupervisorJob() + dispatcher)
        val ds = createDataStore("focus_delta", dsScope)

        ds.edit { prefs ->
            prefs[longPreferencesKey("today_focus_epoch_day")] = 20_500L
            prefs[longPreferencesKey("today_focus_millis")] = 120_000L
        }

        val store = PomodoroStore(ds, dispatcher) { 20_500L }
        try {
            store.addTodayFocusMillis(deltaMillis = 45_000L, todayEpochDay = 20_500L)
            store.addTodayFocusMillis(deltaMillis = 15_000L, todayEpochDay = 20_500L)
            store.awaitPendingWrites()

            assertEquals(180_000L, store.todayFocusMillis.value)
            val prefs = ds.data.first()
            assertEquals(20_500L, prefs[longPreferencesKey("today_focus_epoch_day")])
            assertEquals(180_000L, prefs[longPreferencesKey("today_focus_millis")])
        } finally {
            store.closeForTest()
            dsScope.cancel()
            executor.shutdownNow()
        }
    }

    @Test
    fun `pre-hydration addTodayFocusMillis rolls over previous day while preserving new delta`() = runBlocking {
        val executor = Executors.newSingleThreadExecutor()
        val dispatcher = executor.asCoroutineDispatcher()
        val dsScope = CoroutineScope(SupervisorJob() + dispatcher)
        val ds = createDataStore("focus_rollover", dsScope)

        ds.edit { prefs ->
            prefs[longPreferencesKey("today_focus_epoch_day")] = 20_499L
            prefs[longPreferencesKey("today_focus_millis")] = 600_000L
        }

        val store = PomodoroStore(ds, dispatcher) { 20_500L }
        try {
            store.addTodayFocusMillis(deltaMillis = 90_000L, todayEpochDay = 20_500L)
            store.awaitPendingWrites()

            assertEquals(90_000L, store.todayFocusMillis.value)
            val prefs = ds.data.first()
            assertEquals(20_500L, prefs[longPreferencesKey("today_focus_epoch_day")])
            assertEquals(90_000L, prefs[longPreferencesKey("today_focus_millis")])
        } finally {
            store.closeForTest()
            dsScope.cancel()
            executor.shutdownNow()
        }
    }

    @Test
    fun `pre-hydration saveActiveState null wins over stored state and removes key`() = runBlocking {
        val executor = Executors.newSingleThreadExecutor()
        val dispatcher = executor.asCoroutineDispatcher()
        val dsScope = CoroutineScope(SupervisorJob() + dispatcher)
        val ds = createDataStore("active_clear", dsScope)

        ds.edit { prefs ->
            prefs[stringPreferencesKey("active_state_json")] = gson.toJson(sampleActiveState())
        }

        val store = PomodoroStore(ds, dispatcher) { 20_500L }
        try {
            store.saveActiveState(sampleActiveState("temp"))
            store.saveActiveState(null)
            store.awaitPendingWrites()

            assertNull(store.getActiveState())
            val prefs = ds.data.first()
            assertFalse(prefs.contains(stringPreferencesKey("active_state_json")))
        } finally {
            store.closeForTest()
            dsScope.cancel()
            executor.shutdownNow()
        }
    }

    @Test
    fun `sequential saveActiveState writes preserve final state in FIFO order`() = runBlocking {
        val executor = Executors.newSingleThreadExecutor()
        val dispatcher = executor.asCoroutineDispatcher()
        val dsScope = CoroutineScope(SupervisorJob() + dispatcher)
        val ds = createDataStore("active_fifo", dsScope)

        val store = PomodoroStore(ds, dispatcher) { 20_500L }
        try {
            val s1 = sampleActiveState("p1")
            val s2 = sampleActiveState("p2")
            val s3 = sampleActiveState("p3").copy(status = PomodoroStatus.PAUSED, segmentEndTimeMillis = 0L)
            store.saveActiveState(s1)
            store.saveActiveState(s2)
            store.saveActiveState(s3)
            store.awaitPendingWrites()

            assertEquals(s3, store.getActiveState())
            val raw = ds.data.first()[stringPreferencesKey("active_state_json")]
            assertNotNull(raw)
            assertEquals(s3, gson.fromJson(raw, PomodoroActiveState::class.java))
        } finally {
            store.closeForTest()
            dsScope.cancel()
            executor.shutdownNow()
        }
    }

    @Test
    fun `v27 preset migration removes legacy Marathon Study and renames Classic Focus`() = runBlocking {
        val executor = Executors.newSingleThreadExecutor()
        val dispatcher = executor.asCoroutineDispatcher()
        val dsScope = CoroutineScope(SupervisorJob() + dispatcher)
        val ds = createDataStore("migration_v27", dsScope)

        val legacyPresets = listOf(
            PomodoroPreset(
                id = "preset_classic_25_5_3h",
                label = "Classic Focus",
                focusMinutes = 25,
                breakMinutes = 5,
                totalMinutes = 180,
                isDefault = true
            ),
            PomodoroPreset(
                id = "preset_exam_45_15_4h",
                label = "Marathon Study",
                focusMinutes = 45,
                breakMinutes = 15,
                totalMinutes = 240,
                isDefault = true
            ),
            PomodoroPreset(
                id = "custom_1",
                label = "Reading",
                focusMinutes = 30,
                breakMinutes = 5,
                totalMinutes = 60,
                isDefault = false
            )
        )
        ds.edit { prefs ->
            prefs[booleanPreferencesKey("presets_initialized")] = true
            prefs[booleanPreferencesKey("presets_migration_v27")] = false
            prefs[stringPreferencesKey("presets_json")] = gson.toJson(legacyPresets)
        }

        val store = PomodoroStore(ds, dispatcher) { 20_500L }
        try {
            store.awaitPendingWrites()
            assertEquals(listOf("Classic", "Reading"), store.presets.value.map { it.label })
            val prefs = ds.data.first()
            assertTrue(prefs[booleanPreferencesKey("presets_migration_v27")] == true)
        } finally {
            store.closeForTest()
            dsScope.cancel()
            executor.shutdownNow()
        }
    }
}

package com.brainguard.app.pomodoro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.brainguard.app.BrainGuardApp
import com.brainguard.app.service.AmbientPlaybackService
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.random.Random

@Immutable
data class AmbientStarterMix(
    val id: String,
    val name: String,
    val description: String,
    val volumes: Map<String, Float>,
    val isCustom: Boolean = false
)

@Immutable
data class FocusTodoItem(
    val id: String,
    val text: String,
    val done: Boolean = false
)

@Immutable
data class AmbientSoundState(
    val isPlaying: Boolean = false,
    val activeMixId: String? = null,
    val selectedVolumes: Map<String, Float> = emptyMap(),
    val loadingIds: Set<String> = emptySet(),
    val errorIds: Set<String> = emptySet(),
    val favoriteIds: Set<String> = emptySet(),
    val favoriteOrder: List<String> = emptyList(),
    val customPresets: List<AmbientStarterMix> = emptyList(),
    val deletedStarterIds: Set<String> = emptySet(),
    val todos: List<FocusTodoItem> = emptyList(),
    val sleepTimerEndMillis: Long? = null
) {
    val hasActiveSound: Boolean get() = selectedVolumes.isNotEmpty()
    val hasSleepTimer: Boolean get() = sleepTimerEndMillis != null
}

/**
 * App-scoped ambient sound mixer supporting the entire 84-sound Moodist catalog:
 * - 5 starter-mix tracks are bundled offline in res/raw for instant zero-latency playback.
 * - White, pink, and brown noise are synthesized continuously via [ProceduralNoisePlayer]
 *   (AudioTrack stream) for infinite, gapless, click-free offline playback.
 * - Remaining tracks download via OkHttp on first tap and cache in
 *   cacheDir/ambient_cache (60 MB bounded LRU cap) so subsequent plays are offline and instant.
 * - Manages AudioFocus, ACTION_AUDIO_BECOMING_NOISY pause protection, and idle player release.
 * - Persists favorites, custom presets, and Focus todo checklist in SharedPreferences.
 * - Runs a real countdown Sleep Timer that smoothly fades out and pauses playback on expiry.
 * - Syncs with [AmbientPlaybackService] for Android MediaStyle lock-screen/shade playback controls.
 */
class AmbientSoundManager private constructor(private val appContext: Context) {

    val starterMixes: List<AmbientStarterMix> = defaultStarterMixes

    private val gson = Gson()
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cacheLock = Any()
    private val cacheDir = File(appContext.cacheDir, CACHE_DIR_NAME)
    private val legacyCacheDir = File(appContext.filesDir, CACHE_DIR_NAME)
    @Volatile
    private var legacyCacheMigrated = prefs.getBoolean(KEY_CACHE_MIGRATED, false)
    private val httpClient: OkHttpClient = (
        (appContext as? BrainGuardApp)?.baseHttpClient?.newBuilder() ?: OkHttpClient.Builder()
        )
        .cache(null)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var isDucked = false
    private var resumeOnFocusGain = false
    private var noisyReceiverRegistered = false

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        handleAudioFocusChange(focusChange)
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && _state.value.isPlaying) {
                pauseAll(fadeDurationMs = 0L, abandonFocus = true, clearPendingResume = true)
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<AmbientSoundState> = _state.asStateFlow()

    private val players = mutableMapOf<String, MediaPlayer>()
    private val noisePlayers = mutableMapOf<String, ProceduralNoisePlayer>()
    private val pendingJobs = mutableMapOf<String, Job>()
    private val soundTokens = mutableMapOf<String, Long>()
    private var tokenCounter: Long = 0L
    private var shuffleJob: Job? = null
    private var shuffleToken: Long = 0L
    private var fadeJob: Job? = null
    private var duckJob: Job? = null
    private var idleReleaseJob: Job? = null
    private var sleepJob: Job? = null
    private var masterFactor: Float = 1f
    private var duckFactor: Float = 1f

    init {
        scope.launch(Dispatchers.IO) {
            ensureCacheReady()
        }
    }

    private fun beginSoundToken(soundId: String): Long {
        val tok = ++tokenCounter
        soundTokens[soundId] = tok
        return tok
    }

    private fun isTokenActive(soundId: String, token: Long): Boolean =
        soundTokens[soundId] == token

    private fun invalidateSound(soundId: String) {
        soundTokens[soundId] = ++tokenCounter
        pendingJobs.remove(soundId)?.cancel()
    }

    private fun cancelPendingShuffle() {
        shuffleToken += 1L
        shuffleJob?.cancel()
        shuffleJob = null
    }

    private fun loadInitialState(): AmbientSoundState {
        val rawFavs = prefs.getString(KEY_FAVORITES, "").orEmpty()
        val orderedFavs = rawFavs.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() && AmbientCatalog.byId.containsKey(it) }

        val presets = runCatching {
            val json = prefs.getString(KEY_CUSTOM_PRESETS, null)
            if (json.isNullOrBlank()) emptyList()
            else {
                val type = object : TypeToken<List<AmbientStarterMix>>() {}.type
                gson.fromJson<List<AmbientStarterMix>>(json, type).orEmpty()
                    .filter { it.volumes.isNotEmpty() }
                    .map { it.copy(volumes = capSoundVolumes(it.volumes), isCustom = true) }
            }
        }.getOrDefault(emptyList())

        val todos = runCatching {
            val json = prefs.getString(KEY_TODOS, null)
            if (json.isNullOrBlank()) emptyList()
            else {
                val type = object : TypeToken<List<FocusTodoItem>>() {}.type
                gson.fromJson<List<FocusTodoItem>>(json, type).orEmpty().take(MAX_TODOS)
            }
        }.getOrDefault(emptyList())

        val deletedStarterIds = prefs.getString(KEY_DELETED_STARTER_IDS, "").orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        return AmbientSoundState(
            favoriteIds = orderedFavs.toSet(),
            favoriteOrder = orderedFavs,
            customPresets = presets,
            deletedStarterIds = deletedStarterIds,
            todos = todos
        )
    }

    private fun persistFavorites(order: List<String>) {
        prefs.edit().putString(KEY_FAVORITES, order.joinToString(",")).apply()
    }

    private fun persistPresets(presets: List<AmbientStarterMix>) {
        prefs.edit().putString(KEY_CUSTOM_PRESETS, gson.toJson(presets)).apply()
    }

    private fun persistDeletedStarters(ids: Set<String>) {
        prefs.edit().putString(KEY_DELETED_STARTER_IDS, ids.joinToString(",")).apply()
    }

    private fun persistTodos(todos: List<FocusTodoItem>) {
        prefs.edit().putString(KEY_TODOS, gson.toJson(todos)).apply()
    }

    fun visibleStarterMixes(current: AmbientSoundState = _state.value): List<AmbientStarterMix> =
        starterMixes.filter { it.id !in current.deletedStarterIds }

    fun allMixes(current: AmbientSoundState = _state.value): List<AmbientStarterMix> =
        visibleStarterMixes(current) + current.customPresets

    fun resolveActiveTitle(current: AmbientSoundState = _state.value): String {
        val mixId = current.activeMixId
        if (mixId != null) {
            allMixes(current).firstOrNull { it.id == mixId }?.let { return it.name }
        }
        val names = current.selectedVolumes.keys.mapNotNull { AmbientCatalog.byId[it]?.label }
        return when {
            names.isEmpty() -> "Ambient Sounds"
            names.size == 1 -> names.first()
            names.size == 2 -> "${names[0]} · ${names[1]}"
            else -> "${names[0]} + ${names.size - 1} more"
        }
    }

    fun resolveActiveSubtitle(current: AmbientSoundState = _state.value): String {
        val sleepSuffix = current.sleepTimerEndMillis?.let { end ->
            val remSec = ((end - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L)
            val mins = ((remSec + 59L) / 60L).coerceAtLeast(1L)
            " · Sleep ${mins}m"
        }.orEmpty()
        val mixId = current.activeMixId
        if (mixId != null) {
            allMixes(current).firstOrNull { it.id == mixId }?.let { return it.description + sleepSuffix }
        }
        val count = current.selectedVolumes.size
        val base = if (count <= 1) "NekoNap Focus" else "NekoNap · $count sounds"
        return base + sleepSuffix
    }

    // ---- Favorites ----
    fun toggleFavorite(soundId: String) {
        if (!AmbientCatalog.byId.containsKey(soundId)) return
        val current = _state.value
        val nextOrder = if (soundId in current.favoriteIds) {
            current.favoriteOrder.filter { it != soundId }
        } else {
            listOf(soundId) + current.favoriteOrder
        }
        persistFavorites(nextOrder)
        _state.value = current.copy(
            favoriteIds = nextOrder.toSet(),
            favoriteOrder = nextOrder
        )
    }

    // ---- Custom Presets ----
    fun saveCurrentAsPreset(rawName: String): Boolean {
        val current = _state.value
        if (current.selectedVolumes.isEmpty()) return false
        val name = rawName.trim().ifEmpty { "My Mix ${current.customPresets.size + 1}" }
        val desc = current.selectedVolumes.keys
            .mapNotNull { AmbientCatalog.byId[it]?.label }
            .take(3)
            .joinToString(" · ")
            .ifEmpty { "${current.selectedVolumes.size} sounds" }
        val newPreset = AmbientStarterMix(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = name,
            description = desc,
            volumes = capSoundVolumes(current.selectedVolumes),
            isCustom = true
        )
        val next = listOf(newPreset) + current.customPresets
        persistPresets(next)
        _state.value = current.copy(
            customPresets = next,
            activeMixId = newPreset.id
        )
        notifyServiceIfNeeded()
        return true
    }

    fun deleteCustomPreset(presetId: String) {
        val current = _state.value
        val next = current.customPresets.filter { it.id != presetId }
        if (next.size == current.customPresets.size) return
        persistPresets(next)
        _state.value = current.copy(
            customPresets = next,
            activeMixId = if (current.activeMixId == presetId) null else current.activeMixId
        )
        notifyServiceIfNeeded()
    }

    fun deleteMix(mixId: String) {
        val current = _state.value
        if (current.customPresets.any { it.id == mixId }) {
            deleteCustomPreset(mixId)
            return
        }
        if (starterMixes.any { it.id == mixId } && mixId !in current.deletedStarterIds) {
            val nextDeleted = current.deletedStarterIds + mixId
            persistDeletedStarters(nextDeleted)
            _state.value = current.copy(
                deletedStarterIds = nextDeleted,
                activeMixId = if (current.activeMixId == mixId) null else current.activeMixId
            )
            notifyServiceIfNeeded()
        }
    }

    // ---- Todo Checklist ----
    fun addTodo(rawText: String) {
        val clean = rawText.trim()
        if (clean.isEmpty()) return
        val current = _state.value
        if (current.todos.size >= MAX_TODOS) return
        val item = FocusTodoItem(
            id = UUID.randomUUID().toString().take(8),
            text = clean,
            done = false
        )
        val next = listOf(item) + current.todos
        persistTodos(next)
        _state.value = current.copy(todos = next)
    }

    fun updateTodoText(id: String, rawText: String) {
        val current = _state.value
        val clean = rawText.trim()
        val existing = current.todos.firstOrNull { it.id == id } ?: return
        val next = if (clean.isEmpty()) {
            current.todos.filterNot { it.id == id }
        } else {
            if (existing.text == clean) return
            current.todos.map { if (it.id == id) it.copy(text = clean) else it }
        }
        persistTodos(next)
        _state.value = current.copy(todos = next)
    }

    /**
     * Atomically applies inline text edits (deleting any entry whose trimmed text is blank)
     * and optionally appends [newDraft] if non-blank and the list remains under [MAX_TODOS].
     */
    fun commitTodoEdits(edits: Map<String, String>, newDraft: String = "") {
        val current = _state.value
        val updated = current.todos.mapNotNull { item ->
            val edited = edits[item.id] ?: return@mapNotNull item
            val clean = edited.trim()
            if (clean.isEmpty()) null else item.copy(text = clean)
        }
        val cleanDraft = newDraft.trim()
        val next = if (cleanDraft.isNotEmpty() && updated.size < MAX_TODOS) {
            listOf(
                FocusTodoItem(
                    id = UUID.randomUUID().toString().take(8),
                    text = cleanDraft,
                    done = false
                )
            ) + updated
        } else {
            updated
        }
        if (next == current.todos) return
        persistTodos(next)
        _state.value = current.copy(todos = next)
    }

    fun toggleTodo(id: String) {
        val current = _state.value
        val next = current.todos.map { if (it.id == id) it.copy(done = !it.done) else it }
        persistTodos(next)
        _state.value = current.copy(todos = next)
    }

    fun deleteTodo(id: String) {
        val current = _state.value
        val next = current.todos.filter { it.id != id }
        persistTodos(next)
        _state.value = current.copy(todos = next)
    }

    fun clearCompletedTodos() {
        val current = _state.value
        val next = current.todos.filter { !it.done }
        if (next.size == current.todos.size) return
        persistTodos(next)
        _state.value = current.copy(todos = next)
    }

    // ---- Sleep Timer ----
    fun startSleepTimer(minutes: Int) {
        val clamped = minutes.coerceIn(1, 240)
        sleepJob?.cancel()
        val endMillis = System.currentTimeMillis() + clamped * 60_000L
        _state.value = _state.value.copy(sleepTimerEndMillis = endMillis)
        notifyServiceIfNeeded()
        sleepJob = scope.launch {
            while (true) {
                val rem = endMillis - System.currentTimeMillis()
                if (rem <= 0L) break
                delay(rem.coerceAtMost(15_000L))
                if (_state.value.sleepTimerEndMillis == endMillis) {
                    notifyServiceIfNeeded()
                }
            }
            if (_state.value.sleepTimerEndMillis == endMillis) {
                _state.value = _state.value.copy(sleepTimerEndMillis = null)
                if (_state.value.isPlaying) {
                    pauseAll(fadeDurationMs = 900L)
                } else {
                    notifyServiceIfNeeded()
                }
            }
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        _state.value = _state.value.copy(sleepTimerEndMillis = null)
        notifyServiceIfNeeded()
    }

    // ---- Sound Playback ----
    fun toggleSound(soundId: String): Boolean {
        val current = _state.value
        return if (soundId in current.selectedVolumes) {
            unselectSound(soundId)
            true
        } else {
            selectSound(soundId, defaultVolume = 0.50f, autoPlay = true)
        }
    }

    fun selectAndPlay(soundId: String): Boolean {
        val current = _state.value
        return if (soundId !in current.selectedVolumes) {
            selectSound(soundId, defaultVolume = 0.50f, autoPlay = true)
        } else {
            if (!current.isPlaying) resumeAll()
            true
        }
    }

    fun selectSound(soundId: String, defaultVolume: Float = 0.50f, autoPlay: Boolean = true): Boolean {
        if (!AmbientCatalog.byId.containsKey(soundId)) return false
        val current = _state.value
        if (!canAddSound(current.selectedVolumes.size, alreadySelected = soundId in current.selectedVolumes)) {
            return false
        }
        cancelPendingShuffle()
        val wasPlaying = current.isPlaying
        val nextVolumes = current.selectedVolumes.toMutableMap()
        val vol = nextVolumes[soundId] ?: defaultVolume.coerceIn(0.05f, 1f)
        nextVolumes[soundId] = vol
        var shouldPlay = autoPlay || wasPlaying
        if (shouldPlay) {
            if (!acquireFocusForPlayback()) {
                shouldPlay = false
                if (wasPlaying) {
                    unregisterNoisyReceiver()
                    pauseActivePlayersNow()
                    scheduleIdleRelease()
                }
            } else {
                cancelIdleRelease()
                registerNoisyReceiver()
            }
        }
        _state.value = current.copy(
            activeMixId = null,
            selectedVolumes = nextVolumes,
            isPlaying = shouldPlay,
            errorIds = current.errorIds - soundId
        )
        if (shouldPlay) {
            if (!wasPlaying) {
                fadeJob?.cancel()
                nextVolumes.forEach { (id, v) ->
                    ensurePlayerAndStart(id, v)
                }
                fadeMaster(from = masterFactor, to = 1f, durationMs = 300L)
            } else {
                ensurePlayerAndStart(soundId, vol)
            }
        }
        notifyServiceIfNeeded()
        return true
    }

    fun unselectSound(soundId: String) {
        cancelPendingShuffle()
        releasePlayer(soundId)
        val current = _state.value
        val nextVolumes = current.selectedVolumes - soundId
        val nextPlaying = if (nextVolumes.isEmpty()) false else current.isPlaying
        _state.value = current.copy(
            activeMixId = if (nextVolumes.isEmpty()) null else current.activeMixId,
            selectedVolumes = nextVolumes,
            isPlaying = nextPlaying,
            loadingIds = current.loadingIds - soundId,
            errorIds = current.errorIds - soundId
        )
        if (nextVolumes.isEmpty()) {
            cancelSleepTimer()
            cancelIdleRelease()
            fadeJob?.cancel()
            fadeJob = null
            duckJob?.cancel()
            duckJob = null
            duckFactor = 1f
            resumeOnFocusGain = false
            unregisterNoisyReceiver()
            abandonAudioFocus()
        }
        notifyServiceIfNeeded()
    }

    fun setSoundVolume(soundId: String, volume: Float) {
        val clamped = if (volume.isNaN()) 0f else volume.coerceIn(0f, 1f)
        val current = _state.value
        val prev = current.selectedVolumes[soundId] ?: return
        val effective = (clamped * masterFactor * duckFactor).coerceIn(0f, 1f)
        players[soundId]?.let { player ->
            runCatching { player.setVolume(effective, effective) }
        }
        noisePlayers[soundId]?.setVolume(effective)
        if (abs(prev - clamped) < 0.0005f) return
        val nextVolumes = current.selectedVolumes.toMutableMap()
        nextVolumes[soundId] = clamped
        _state.value = current.copy(selectedVolumes = nextVolumes)
    }

    fun playMix(mix: AmbientStarterMix) {
        cancelPendingShuffle()
        applyMix(mix)
    }

    private fun applyMix(mix: AmbientStarterMix) {
        fadeJob?.cancel()

        val safeVolumes = capSoundVolumes(mix.volumes)
        val targetIds = safeVolumes.keys
        val trackedIds = (players.keys + noisePlayers.keys + pendingJobs.keys).toSet()
        trackedIds.forEach { id ->
            if (id !in targetIds) {
                releasePlayer(id)
            } else {
                invalidateSound(id)
            }
        }

        val canPlay = acquireFocusForPlayback()
        if (canPlay) {
            cancelIdleRelease()
            registerNoisyReceiver()
        } else {
            unregisterNoisyReceiver()
        }
        masterFactor = 0f
        _state.value = _state.value.copy(
            activeMixId = mix.id,
            selectedVolumes = safeVolumes,
            isPlaying = canPlay,
            loadingIds = emptySet(),
            errorIds = emptySet()
        )
        if (canPlay) {
            safeVolumes.forEach { (id, vol) ->
                ensurePlayerAndStart(id, vol)
            }
            fadeMaster(from = 0f, to = 1f, durationMs = 450L)
        }
        notifyServiceIfNeeded()
    }

    fun cycleMix(direction: Int) {
        val current = _state.value
        val mixes = allMixes(current)
        if (mixes.isEmpty()) return
        val curIdx = mixes.indexOfFirst { it.id == current.activeMixId }
        val nextIdx = if (curIdx == -1) {
            if (direction >= 0) 0 else mixes.lastIndex
        } else {
            (curIdx + direction + mixes.size) % mixes.size
        }
        playMix(mixes[nextIdx])
    }

    fun togglePlayPause() {
        val current = _state.value
        when {
            current.isPlaying -> pauseAll()
            current.selectedVolumes.isNotEmpty() -> resumeAll()
            else -> allMixes(current).firstOrNull()?.let { playMix(it) }
        }
    }

    fun stopAllAndClear() {
        cancelPendingShuffle()
        cancelIdleRelease()
        fadeJob?.cancel()
        fadeJob = null
        duckJob?.cancel()
        duckJob = null
        resumeOnFocusGain = false
        unregisterNoisyReceiver()
        abandonAudioFocus()
        (players.keys + noisePlayers.keys + pendingJobs.keys).toSet().forEach { releasePlayer(it) }
        masterFactor = 1f
        duckFactor = 1f
        sleepJob?.cancel()
        sleepJob = null
        _state.value = _state.value.copy(
            isPlaying = false,
            activeMixId = null,
            selectedVolumes = emptyMap(),
            loadingIds = emptySet(),
            errorIds = emptySet(),
            sleepTimerEndMillis = null
        )
    }

    fun shuffleMix() {
        val requestToken = ++shuffleToken
        shuffleJob?.cancel()
        shuffleJob = scope.launch {
            // Scan offline-ready sounds (procedural + bundled + cached) off the main thread
            val readyIds = withContext(Dispatchers.IO) {
                ensureCacheReady()
                AmbientCatalog.allSounds.filter { item ->
                    ProceduralNoiseType.fromSoundId(item.id) != null ||
                        item.bundledRawRes != null ||
                        File(cacheDir, "${item.id}.${item.fileExtension}").let { it.exists() && it.length() > MIN_REMOTE_FILE_BYTES }
                }.map { it.id }
            }
            if (shuffleToken != requestToken) return@launch
            shuffleJob = null

            val current = _state.value
            val mixes = allMixes(current)
            val useRandomPair = readyIds.size >= 2 && Random.nextBoolean()
            if (useRandomPair) {
                val pick = readyIds.shuffled().take(2)
                val vols = mapOf(
                    pick[0] to Random.nextInt(35, 76) / 100f,
                    pick[1] to Random.nextInt(20, 60) / 100f
                )
                applyMix(
                    AmbientStarterMix(
                        id = "shuffle_${System.currentTimeMillis()}",
                        name = "Shuffled mix",
                        description = pick.mapNotNull { AmbientCatalog.byId[it]?.label }.joinToString(" · "),
                        volumes = vols
                    )
                )
            } else {
                val candidates = mixes.filter { it.id != current.activeMixId }.ifEmpty { mixes }
                if (candidates.isNotEmpty()) {
                    applyMix(candidates[Random.nextInt(candidates.size)])
                }
            }
        }
    }

    private fun resumeAll() {
        cancelPendingShuffle()
        if (!acquireFocusForPlayback()) {
            _state.value = _state.value.copy(isPlaying = false)
            notifyServiceIfNeeded()
            return
        }
        cancelIdleRelease()
        registerNoisyReceiver()
        fadeJob?.cancel()
        masterFactor = 0f
        _state.value = _state.value.copy(isPlaying = true)
        _state.value.selectedVolumes.forEach { (id, vol) ->
            ensurePlayerAndStart(id, vol)
        }
        fadeMaster(from = 0f, to = 1f, durationMs = 360L)
        notifyServiceIfNeeded()
    }

    private fun pauseAll(
        fadeDurationMs: Long = 280L,
        abandonFocus: Boolean = true,
        clearPendingResume: Boolean = true
    ) {
        cancelPendingShuffle()
        fadeJob?.cancel()
        fadeJob = null
        if (clearPendingResume) {
            resumeOnFocusGain = false
        }
        if (abandonFocus) {
            abandonAudioFocus()
            duckJob?.cancel()
            duckJob = null
            duckFactor = 1f
        }
        unregisterNoisyReceiver()
        _state.value = _state.value.copy(isPlaying = false)
        notifyServiceIfNeeded()
        if (fadeDurationMs <= 0L) {
            masterFactor = 0f
            applyCurrentVolumes()
            pauseActivePlayersNow()
            scheduleIdleRelease()
        } else {
            fadeMaster(
                from = masterFactor,
                to = 0f,
                durationMs = fadeDurationMs,
                onEnd = {
                    pauseActivePlayersNow()
                    scheduleIdleRelease()
                }
            )
        }
    }

    private fun pauseActivePlayersNow() {
        players.values.forEach { player ->
            runCatching {
                if (player.isPlaying) player.pause()
            }
        }
        noisePlayers.values.forEach { it.pause() }
    }

    private fun scheduleIdleRelease() {
        idleReleaseJob?.cancel()
        idleReleaseJob = scope.launch {
            delay(IDLE_RELEASE_TIMEOUT_MS)
            if (!_state.value.isPlaying) {
                (players.keys + noisePlayers.keys + pendingJobs.keys).toSet().forEach { releasePlayer(it) }
            }
        }
    }

    private fun cancelIdleRelease() {
        idleReleaseJob?.cancel()
        idleReleaseJob = null
    }

    private fun buildAudioFocusRequest(): AudioFocusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(buildAudioAttributes())
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusChangeListener, mainHandler)
            .build()

    private fun acquireFocusForPlayback(): Boolean {
        resumeOnFocusGain = false
        if (hasAudioFocus) return true
        val am = audioManager ?: return true
        val req = audioFocusRequest ?: buildAudioFocusRequest().also { audioFocusRequest = it }
        val result = runCatching { am.requestAudioFocus(req) }
            .getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        val granted = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (granted) {
            hasAudioFocus = true
            isDucked = false
            duckJob?.cancel()
            duckJob = null
            duckFactor = 1f
        }
        return granted
    }

    private fun abandonAudioFocus() {
        val req = audioFocusRequest
        if (req != null) {
            runCatching { audioManager?.abandonAudioFocusRequest(req) }
        }
        hasAudioFocus = false
        isDucked = false
    }

    private fun handleAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                if (isDucked) {
                    isDucked = false
                    fadeDuck(from = duckFactor, to = 1f, durationMs = 250L)
                }
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    if (!_state.value.isPlaying && _state.value.selectedVolumes.isNotEmpty()) {
                        resumeAll()
                    }
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                isDucked = false
                resumeOnFocusGain = false
                if (_state.value.isPlaying) {
                    pauseAll(fadeDurationMs = 0L, abandonFocus = true, clearPendingResume = true)
                } else {
                    abandonAudioFocus()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                isDucked = false
                if (_state.value.isPlaying) {
                    resumeOnFocusGain = true
                    duckJob?.cancel()
                    duckJob = null
                    duckFactor = 1f
                    pauseAll(fadeDurationMs = 0L, abandonFocus = false, clearPendingResume = false)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                hasAudioFocus = true
                isDucked = true
                fadeDuck(from = duckFactor, to = DUCK_FACTOR, durationMs = 180L)
            }
        }
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                noisyReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        }
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        runCatching {
            appContext.unregisterReceiver(noisyReceiver)
        }
        noisyReceiverRegistered = false
    }

    private fun notifyServiceIfNeeded() {
        val current = _state.value
        if (current.hasActiveSound) {
            AmbientPlaybackService.sync(appContext, startIfPlaying = current.isPlaying)
        }
    }

    private fun applyCurrentVolumes() {
        val vols = _state.value.selectedVolumes
        val scale = masterFactor * duckFactor
        players.forEach { (id, player) ->
            val v = ((vols[id] ?: 0.5f) * scale).coerceIn(0f, 1f)
            runCatching { player.setVolume(v, v) }
        }
        noisePlayers.forEach { (id, noisePlayer) ->
            val v = ((vols[id] ?: 0.5f) * scale).coerceIn(0f, 1f)
            noisePlayer.setVolume(v)
        }
    }

    private fun fadeDuck(from: Float, to: Float, durationMs: Long) {
        duckJob?.cancel()
        val steps = 8
        val stepDelay = (durationMs / steps).coerceAtLeast(16L)
        duckJob = scope.launch {
            for (i in 1..steps) {
                val t = i / steps.toFloat()
                duckFactor = (from + (to - from) * t).coerceIn(0f, 1f)
                applyCurrentVolumes()
                delay(stepDelay)
            }
            duckFactor = to
            applyCurrentVolumes()
        }
    }

    private fun fadeMaster(
        from: Float,
        to: Float,
        durationMs: Long,
        onEnd: (() -> Unit)? = null
    ) {
        val steps = 12
        val stepDelay = (durationMs / steps).coerceAtLeast(16L)
        fadeJob = scope.launch {
            for (i in 1..steps) {
                val t = i / steps.toFloat()
                masterFactor = (from + (to - from) * t).coerceIn(0f, 1f)
                applyCurrentVolumes()
                delay(stepDelay)
            }
            masterFactor = to
            applyCurrentVolumes()
            onEnd?.invoke()
        }
    }

    private fun ensurePlayerAndStart(soundId: String, targetVolume: Float) {
        // Synthesize white, pink, and brown noise continuously so they never hit a loop gap
        val noiseType = ProceduralNoiseType.fromSoundId(soundId)
        if (noiseType != null) {
            val effective = (targetVolume * masterFactor * duckFactor).coerceIn(0f, 1f)
            val existingNoise = noisePlayers[soundId]
            if (existingNoise != null) {
                if (existingNoise.isReady()) {
                    existingNoise.setVolume(effective)
                    if (_state.value.isPlaying && !existingNoise.isPlaying) existingNoise.start()
                    return
                } else {
                    noisePlayers.remove(soundId)?.release()
                }
            }
            if (pendingJobs.containsKey(soundId)) return
            val token = beginSoundToken(soundId)
            val noiseHolder = arrayOfNulls<ProceduralNoisePlayer>(1)
            val mediaHolder = arrayOfNulls<MediaPlayer>(1)
            var noiseAttached = false
            var mediaAttached = false
            val job = scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        noiseHolder[0] = ProceduralNoisePlayer(noiseType)
                    }
                    val created = noiseHolder[0]
                    val current = _state.value
                    if (!isTokenActive(soundId, token) || soundId !in current.selectedVolumes) {
                        return@launch
                    }
                    if (created != null && created.isReady()) {
                        noisePlayers.remove(soundId)?.release()
                        noisePlayers[soundId] = created
                        noiseAttached = true
                        val latestVol = current.selectedVolumes[soundId] ?: targetVolume
                        created.setVolume((latestVol * masterFactor * duckFactor).coerceIn(0f, 1f))
                        if (current.isPlaying) created.start()
                        return@launch
                    }
                    // Fall through to bundled/cached MediaPlayer only if AudioTrack init fails
                    mediaAttached = prepareMediaPlayerSuspend(soundId, token, mediaHolder)
                } finally {
                    if (isTokenActive(soundId, token)) {
                        pendingJobs.remove(soundId)
                    }
                    if (!noiseAttached) {
                        noiseHolder[0]?.release()
                    }
                    if (!mediaAttached) {
                        mediaHolder[0]?.let { p ->
                            runCatching {
                                p.reset()
                                p.release()
                            }
                        }
                    }
                }
            }
            if (job.isActive) {
                pendingJobs[soundId] = job
            }
            return
        }

        val existing = players[soundId]
        if (existing != null) {
            val v = (targetVolume * masterFactor * duckFactor).coerceIn(0f, 1f)
            runCatching {
                existing.setVolume(v, v)
                if (_state.value.isPlaying && !existing.isPlaying) existing.start()
            }
            return
        }

        if (pendingJobs.containsKey(soundId)) return
        if (!AmbientCatalog.byId.containsKey(soundId)) return
        val token = beginSoundToken(soundId)
        val mediaHolder = arrayOfNulls<MediaPlayer>(1)
        var mediaAttached = false
        val job = scope.launch {
            try {
                mediaAttached = prepareMediaPlayerSuspend(soundId, token, mediaHolder)
            } finally {
                if (isTokenActive(soundId, token)) {
                    pendingJobs.remove(soundId)
                }
                if (!mediaAttached) {
                    mediaHolder[0]?.let { p ->
                        runCatching {
                            p.reset()
                            p.release()
                        }
                    }
                }
            }
        }
        if (job.isActive) {
            pendingJobs[soundId] = job
        }
    }

    private suspend fun prepareMediaPlayerSuspend(
        soundId: String,
        token: Long,
        mediaHolder: Array<MediaPlayer?>
    ): Boolean {
        val item = AmbientCatalog.byId[soundId] ?: return false
        if (item.bundledRawRes != null) {
            withContext(Dispatchers.IO) {
                mediaHolder[0] = createPlayerFromRaw(item.bundledRawRes)
            }
            if (!isTokenActive(soundId, token) || soundId !in _state.value.selectedVolumes) {
                return false
            }
            val player = mediaHolder[0]
            return if (player != null) {
                attachAndStart(soundId, player)
                true
            } else {
                markError(soundId)
                false
            }
        }

        val cachedFile = File(cacheDir, "${item.id}.${item.fileExtension}")
        withContext(Dispatchers.IO) {
            ensureCacheReady()
            if (cachedFile.exists() && cachedFile.length() > MIN_REMOTE_FILE_BYTES) {
                val p = createPlayerFromFile(cachedFile)
                if (p != null) {
                    runCatching { cachedFile.setLastModified(System.currentTimeMillis()) }
                    mediaHolder[0] = p
                } else {
                    synchronized(cacheLock) { cachedFile.delete() }
                }
            }
        }
        if (!isTokenActive(soundId, token) || soundId !in _state.value.selectedVolumes) {
            return false
        }
        mediaHolder[0]?.let { cachedPlayer ->
            attachAndStart(soundId, cachedPlayer)
            return true
        }

        _state.value = _state.value.copy(
            loadingIds = _state.value.loadingIds + soundId,
            errorIds = _state.value.errorIds - soundId
        )
        withContext(Dispatchers.IO) {
            val downloaded = downloadToCache(item, cachedFile)
            if (downloaded != null) {
                mediaHolder[0] = createPlayerFromFile(downloaded)
            }
        }
        val current = _state.value
        if (!isTokenActive(soundId, token)) return false
        if (soundId !in current.selectedVolumes) {
            _state.value = current.copy(loadingIds = current.loadingIds - soundId)
            return false
        }
        val player = mediaHolder[0]
        if (player != null) {
            _state.value = current.copy(
                loadingIds = current.loadingIds - soundId,
                errorIds = current.errorIds - soundId
            )
            attachAndStart(soundId, player)
            return true
        }
        markError(soundId)
        return false
    }

    private fun attachAndStart(soundId: String, player: MediaPlayer) {
        val currentVol = _state.value.selectedVolumes[soundId] ?: 0.5f
        val effective = (currentVol * masterFactor * duckFactor).coerceIn(0f, 1f)
        players.remove(soundId)?.let { old ->
            runCatching {
                if (old.isPlaying) old.stop()
                old.reset()
                old.release()
            }
        }
        players[soundId] = player
        runCatching {
            player.setVolume(effective, effective)
            if (_state.value.isPlaying && !player.isPlaying) {
                player.start()
            }
        }
    }

    private fun markError(soundId: String) {
        val current = _state.value
        _state.value = current.copy(
            loadingIds = current.loadingIds - soundId,
            errorIds = current.errorIds + soundId,
            selectedVolumes = current.selectedVolumes - soundId
        )
    }

    /** Deletes cached remote ambient audio files (and any legacy folder) and returns bytes freed. */
    fun clearAudioCache(): Long = synchronized(cacheLock) {
        var freed = 0L
        listOf(cacheDir, legacyCacheDir).forEach { dir ->
            if (!dir.exists() || !dir.isDirectory) return@forEach
            dir.listFiles()?.forEach { file ->
                if (file.isFile) {
                    val len = file.length()
                    if (file.delete()) {
                        freed += len
                    }
                }
            }
            if (dir === legacyCacheDir) {
                dir.deleteRecursively()
            }
        }
        freed
    }

    private fun ensureCacheReady() {
        synchronized(cacheLock) {
            if (!cacheDir.exists()) cacheDir.mkdirs()
            if (legacyCacheMigrated) return
            if (legacyCacheDir.exists() && legacyCacheDir.isDirectory) {
                legacyCacheDir.listFiles()?.forEach { file ->
                    if (!file.isFile) return@forEach
                    if (file.name.endsWith(".tmp") || file.length() <= MIN_REMOTE_FILE_BYTES) {
                        file.delete()
                        return@forEach
                    }
                    val target = File(cacheDir, file.name)
                    if (!target.exists()) {
                        val moved = file.renameTo(target)
                        if (!moved) {
                            runCatching {
                                file.copyTo(target, overwrite = false)
                                file.delete()
                            }
                        }
                    } else {
                        file.delete()
                    }
                }
                legacyCacheDir.deleteRecursively()
            }
            evictLruCacheIfNeeded(cacheDir, MAX_CACHE_BYTES)
            legacyCacheMigrated = true
            prefs.edit().putBoolean(KEY_CACHE_MIGRATED, true).apply()
        }
    }

    private suspend fun Call.awaitResponse(): Response =
        suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { cancel() }
            enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    if (cont.isActive) {
                        cont.resume(response) { _, value, _ ->
                            value.close()
                        }
                    } else {
                        response.close()
                    }
                }
            })
        }

    private suspend fun downloadToCache(item: AmbientSoundItem, destination: File): File? {
        for (url in item.candidateUrls) {
            currentCoroutineContext().ensureActive()
            val tempFile = File(cacheDir, "${item.id}.${UUID.randomUUID()}.tmp")
            val call = httpClient.newCall(Request.Builder().url(url).build())
            val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                if (cause != null) call.cancel()
            }
            try {
                val resp = call.awaitResponse()
                val committed = resp.use { r ->
                    if (!r.isSuccessful) return@use false
                    if (!isAllowedAudioContentType(r.header("Content-Type"))) return@use false
                    val body = r.body ?: return@use false
                    if (body.contentLength() > MAX_REMOTE_FILE_BYTES) return@use false

                    synchronized(cacheLock) {
                        if (!cacheDir.exists()) cacheDir.mkdirs()
                    }
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    var totalBytes = 0L
                    var exceeded = false
                    body.byteStream().use { input ->
                        tempFile.outputStream().use { output ->
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                totalBytes += read
                                if (totalBytes > MAX_REMOTE_FILE_BYTES) {
                                    exceeded = true
                                    break
                                }
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                    if (exceeded) return@use false
                    val finalLen = tempFile.length()
                    if (finalLen <= MIN_REMOTE_FILE_BYTES || finalLen > MAX_REMOTE_FILE_BYTES) {
                        return@use false
                    }
                    currentCoroutineContext().ensureActive()
                    synchronized(cacheLock) {
                        if (!cacheDir.exists()) cacheDir.mkdirs()
                        if (destination.exists()) destination.delete()
                        if (tempFile.renameTo(destination)) {
                            runCatching { destination.setLastModified(System.currentTimeMillis()) }
                            evictLruCacheIfNeeded(cacheDir, MAX_CACHE_BYTES, protectedFile = destination)
                            true
                        } else {
                            false
                        }
                    }
                }
                if (committed) return destination
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Try fallback URL
            } finally {
                cancelHandle?.dispose()
                if (tempFile.exists()) tempFile.delete()
            }
        }
        return null
    }

    private fun buildAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

    private fun createPlayerFromRaw(resId: Int): MediaPlayer? {
        var player: MediaPlayer? = null
        return try {
            val afd = appContext.resources.openRawResourceFd(resId) ?: return null
            player = MediaPlayer()
            player.setAudioAttributes(buildAudioAttributes())
            afd.use { d ->
                player.setDataSource(d.fileDescriptor, d.startOffset, d.length)
            }
            player.isLooping = true
            player.prepare()
            player
        } catch (_: Throwable) {
            runCatching { player?.release() }
            null
        }
    }

    private fun createPlayerFromFile(file: File): MediaPlayer? {
        var player: MediaPlayer? = null
        return try {
            player = MediaPlayer()
            player.setAudioAttributes(buildAudioAttributes())
            player.setDataSource(file.absolutePath)
            player.isLooping = true
            player.prepare()
            player
        } catch (_: Throwable) {
            runCatching { player?.release() }
            null
        }
    }

    private fun releasePlayer(soundId: String) {
        invalidateSound(soundId)
        noisePlayers.remove(soundId)?.release()
        players.remove(soundId)?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.reset()
                player.release()
            }
        }
    }

    companion object {
        const val MAX_TODOS = 5
        const val MAX_ACTIVE_SOUNDS = 6

        internal fun canAddSound(selectedCount: Int, alreadySelected: Boolean): Boolean =
            alreadySelected || selectedCount < MAX_ACTIVE_SOUNDS

        internal fun capSoundVolumes(volumes: Map<String, Float>): Map<String, Float> {
            if (volumes.size <= MAX_ACTIVE_SOUNDS) return volumes
            val capped = LinkedHashMap<String, Float>(MAX_ACTIVE_SOUNDS)
            for ((id, vol) in volumes) {
                if (capped.size >= MAX_ACTIVE_SOUNDS) break
                capped[id] = vol
            }
            return capped
        }

        internal const val CACHE_DIR_NAME = "ambient_cache"
        internal const val MAX_CACHE_BYTES = 60L * 1024L * 1024L
        internal const val MAX_REMOTE_FILE_BYTES = 15L * 1024L * 1024L
        internal const val MIN_REMOTE_FILE_BYTES = 1024L
        internal const val DUCK_FACTOR = 0.25f
        internal const val IDLE_RELEASE_TIMEOUT_MS = 2L * 60_000L
        private const val DOWNLOAD_BUFFER_BYTES = 16 * 1024
        private const val PREFS_NAME = "ambient_prefs"
        private const val KEY_FAVORITES = "favorite_sound_ids"
        private const val KEY_CUSTOM_PRESETS = "custom_presets_json"
        private const val KEY_DELETED_STARTER_IDS = "deleted_starter_mix_ids"
        private const val KEY_TODOS = "focus_todos_json"
        private const val KEY_CACHE_MIGRATED = "legacy_ambient_cache_migrated"

        internal fun isAllowedAudioContentType(rawContentType: String?): Boolean {
            val mime = rawContentType
                ?.substringBefore(';')
                ?.trim()
                ?.lowercase(Locale.ROOT)
                .orEmpty()
            return mime.startsWith("audio/") || mime == "application/octet-stream"
        }

        internal fun evictLruCacheIfNeeded(
            dir: File,
            maxBytes: Long,
            protectedFile: File? = null
        ): Long {
            if (!dir.exists() || !dir.isDirectory) return 0L
            val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") }.orEmpty()
            var total = files.sumOf { it.length() }
            if (total <= maxBytes) return 0L
            val protectedPath = protectedFile?.absolutePath
            var freed = 0L
            val ordered = files.sortedWith(compareBy<File> { it.lastModified() }.thenBy { it.name })
            for (file in ordered) {
                if (total <= maxBytes) break
                if (protectedPath != null && file.absolutePath == protectedPath) continue
                val len = file.length()
                if (file.delete()) {
                    total -= len
                    freed += len
                }
            }
            return freed
        }

        internal val defaultStarterMixes: List<AmbientStarterMix> = listOf(
            AmbientStarterMix(
                id = "deep_focus",
                name = "Deep focus",
                description = "Brown noise · Light rain",
                volumes = mapOf("brown-noise" to 0.50f, "light-rain" to 0.35f)
            ),
            AmbientStarterMix(
                id = "rainy_cafe",
                name = "Rainy café",
                description = "Café · Rain on window",
                volumes = mapOf("cafe" to 0.75f, "rain-on-window" to 0.15f)
            ),
            AmbientStarterMix(
                id = "slow_evening",
                name = "Slow evening",
                description = "Waves · Campfire",
                volumes = mapOf("waves" to 0.50f, "campfire" to 0.35f)
            )
        )

        @Volatile
        private var instance: AmbientSoundManager? = null

        fun getInstance(context: Context): AmbientSoundManager {
            return instance ?: synchronized(this) {
                instance ?: AmbientSoundManager(context.applicationContext).also { instance = it }
            }
        }
    }
}

package com.brainguard.app.pomodoro

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.Immutable
import com.brainguard.app.service.AmbientPlaybackService
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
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
 * - 6 starter-mix tracks are bundled offline in res/raw for instant zero-latency playback.
 * - White, pink, and brown noise are synthesized continuously via [ProceduralNoisePlayer]
 *   (AudioTrack stream) for infinite, gapless, click-free offline playback.
 * - Remaining tracks download via OkHttp on first tap and cache permanently in
 *   filesDir/ambient_cache so every subsequent play is offline and instant.
 * - Persists favorites, custom presets, and Focus todo checklist in SharedPreferences.
 * - Runs a real countdown Sleep Timer that smoothly fades out and pauses playback on expiry.
 * - Syncs with [AmbientPlaybackService] for Android MediaStyle lock-screen/shade playback controls.
 */
class AmbientSoundManager private constructor(private val appContext: Context) {

    val starterMixes: List<AmbientStarterMix> = defaultStarterMixes

    private val gson = Gson()
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cacheDir = File(appContext.filesDir, "ambient_cache").apply { mkdirs() }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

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
    private var sleepJob: Job? = null
    private var masterFactor: Float = 1f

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
                    .map { it.copy(isCustom = true) }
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
            volumes = current.selectedVolumes.toMap(),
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
    fun toggleSound(soundId: String) {
        val current = _state.value
        if (soundId in current.selectedVolumes) {
            unselectSound(soundId)
        } else {
            selectSound(soundId, defaultVolume = 0.50f, autoPlay = true)
        }
    }

    fun selectAndPlay(soundId: String) {
        val current = _state.value
        if (soundId !in current.selectedVolumes) {
            selectSound(soundId, defaultVolume = 0.50f, autoPlay = true)
        } else if (!current.isPlaying) {
            resumeAll()
        }
    }

    fun selectSound(soundId: String, defaultVolume: Float = 0.50f, autoPlay: Boolean = true) {
        if (!AmbientCatalog.byId.containsKey(soundId)) return
        cancelPendingShuffle()
        val current = _state.value
        val wasPlaying = current.isPlaying
        val nextVolumes = current.selectedVolumes.toMutableMap()
        val vol = nextVolumes[soundId] ?: defaultVolume.coerceIn(0.05f, 1f)
        nextVolumes[soundId] = vol
        val shouldPlay = autoPlay || wasPlaying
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
        if (nextVolumes.isEmpty()) cancelSleepTimer()
        notifyServiceIfNeeded()
    }

    fun setSoundVolume(soundId: String, volume: Float) {
        val clamped = if (volume.isNaN()) 0f else volume.coerceIn(0f, 1f)
        val current = _state.value
        val prev = current.selectedVolumes[soundId] ?: return
        val effective = (clamped * masterFactor).coerceIn(0f, 1f)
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

        val targetIds = mix.volumes.keys
        val trackedIds = (players.keys + noisePlayers.keys + pendingJobs.keys).toSet()
        trackedIds.forEach { id ->
            if (id !in targetIds) {
                releasePlayer(id)
            } else {
                invalidateSound(id)
            }
        }

        masterFactor = 0f
        _state.value = _state.value.copy(
            activeMixId = mix.id,
            selectedVolumes = mix.volumes,
            isPlaying = true,
            loadingIds = emptySet(),
            errorIds = emptySet()
        )
        mix.volumes.forEach { (id, vol) ->
            ensurePlayerAndStart(id, vol)
        }
        fadeMaster(from = 0f, to = 1f, durationMs = 450L)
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
        fadeJob?.cancel()
        (players.keys + noisePlayers.keys + pendingJobs.keys).toSet().forEach { releasePlayer(it) }
        masterFactor = 1f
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
                AmbientCatalog.allSounds.filter { item ->
                    ProceduralNoiseType.fromSoundId(item.id) != null ||
                        item.bundledRawRes != null ||
                        File(cacheDir, "${item.id}.${item.fileExtension}").let { it.exists() && it.length() > 1024L }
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
        fadeJob?.cancel()
        masterFactor = 0f
        _state.value = _state.value.copy(isPlaying = true)
        _state.value.selectedVolumes.forEach { (id, vol) ->
            ensurePlayerAndStart(id, vol)
        }
        fadeMaster(from = 0f, to = 1f, durationMs = 360L)
        notifyServiceIfNeeded()
    }

    private fun pauseAll(fadeDurationMs: Long = 280L) {
        cancelPendingShuffle()
        fadeJob?.cancel()
        _state.value = _state.value.copy(isPlaying = false)
        notifyServiceIfNeeded()
        fadeMaster(
            from = masterFactor,
            to = 0f,
            durationMs = fadeDurationMs,
            onEnd = {
                players.values.forEach { player ->
                    runCatching {
                        if (player.isPlaying) player.pause()
                    }
                }
                noisePlayers.values.forEach { it.pause() }
            }
        )
    }

    private fun notifyServiceIfNeeded() {
        val current = _state.value
        if (current.hasActiveSound) {
            AmbientPlaybackService.sync(appContext, startIfPlaying = current.isPlaying)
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
                val vols = _state.value.selectedVolumes
                players.forEach { (id, player) ->
                    val target = (vols[id] ?: 0.5f) * masterFactor
                    val v = target.coerceIn(0f, 1f)
                    runCatching { player.setVolume(v, v) }
                }
                noisePlayers.forEach { (id, noisePlayer) ->
                    val target = (vols[id] ?: 0.5f) * masterFactor
                    noisePlayer.setVolume(target.coerceIn(0f, 1f))
                }
                delay(stepDelay)
            }
            masterFactor = to
            onEnd?.invoke()
        }
    }

    private fun ensurePlayerAndStart(soundId: String, targetVolume: Float) {
        // Synthesize white, pink, and brown noise continuously so they never hit a loop gap
        val noiseType = ProceduralNoiseType.fromSoundId(soundId)
        if (noiseType != null) {
            val effective = (targetVolume * masterFactor).coerceIn(0f, 1f)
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
                        created.setVolume((latestVol * masterFactor).coerceIn(0f, 1f))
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
            val v = (targetVolume * masterFactor).coerceIn(0f, 1f)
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
            if (cachedFile.exists() && cachedFile.length() > 1024L) {
                val p = createPlayerFromFile(cachedFile)
                if (p != null) {
                    mediaHolder[0] = p
                } else {
                    cachedFile.delete()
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
        val effective = (currentVol * masterFactor).coerceIn(0f, 1f)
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

    private fun downloadToCache(item: AmbientSoundItem, destination: File): File? {
        val tempFile = File(cacheDir, "${item.id}.tmp")
        for (url in item.candidateUrls) {
            try {
                val req = Request.Builder().url(url).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body ?: return@use
                    tempFile.outputStream().use { out ->
                        body.byteStream().copyTo(out)
                    }
                    if (tempFile.length() > 1024L) {
                        if (destination.exists()) destination.delete()
                        if (tempFile.renameTo(destination)) return destination
                    }
                }
            } catch (_: Throwable) {
                // Try fallback URL
            } finally {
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
        private const val PREFS_NAME = "ambient_prefs"
        private const val KEY_FAVORITES = "favorite_sound_ids"
        private const val KEY_CUSTOM_PRESETS = "custom_presets_json"
        private const val KEY_DELETED_STARTER_IDS = "deleted_starter_mix_ids"
        private const val KEY_TODOS = "focus_todos_json"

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

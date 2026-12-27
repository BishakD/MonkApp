package com.brainguard.app.pomodoro

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.brainguard.app.R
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
import java.util.concurrent.TimeUnit
import kotlin.random.Random

data class AmbientStarterMix(
    val id: String,
    val name: String,
    val description: String,
    val volumes: Map<String, Float>
)

data class AmbientSoundState(
    val isPlaying: Boolean = false,
    val activeMixId: String? = null,
    val selectedVolumes: Map<String, Float> = emptyMap(),
    val loadingIds: Set<String> = emptySet(),
    val errorIds: Set<String> = emptySet(),
    val favoriteIds: Set<String> = emptySet(),
    val favoriteOrder: List<String> = emptyList()
) {
    val hasActiveSound: Boolean get() = selectedVolumes.isNotEmpty()
}

/**
 * App-scoped ambient sound mixer supporting the entire 84-sound Moodist catalog.
 * - Starter-mix tracks (6) are bundled offline in res/raw for instant zero-latency playback.
 * - Remaining 78 tracks download via OkHttp on first tap and cache permanently in internal
 *   filesDir/ambient_cache so every subsequent play is offline and instant.
 * - Favorites persist locally in SharedPreferences("ambient_prefs").
 */
class AmbientSoundManager private constructor(private val appContext: Context) {

    val starterMixes: List<AmbientStarterMix> = listOf(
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
    private val downloadJobs = mutableMapOf<String, Job>()
    private var fadeJob: Job? = null
    private var masterFactor: Float = 1f

    private fun loadInitialState(): AmbientSoundState {
        val raw = prefs.getString(KEY_FAVORITES, "").orEmpty()
        val ordered = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() && AmbientCatalog.byId.containsKey(it) }
        return AmbientSoundState(
            favoriteIds = ordered.toSet(),
            favoriteOrder = ordered
        )
    }

    private fun persistFavorites(order: List<String>) {
        prefs.edit().putString(KEY_FAVORITES, order.joinToString(",")).apply()
    }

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
    }

    fun unselectSound(soundId: String) {
        downloadJobs.remove(soundId)?.cancel()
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
    }

    fun setSoundVolume(soundId: String, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        val current = _state.value
        if (soundId !in current.selectedVolumes) return
        val nextVolumes = current.selectedVolumes.toMutableMap()
        nextVolumes[soundId] = clamped
        _state.value = current.copy(selectedVolumes = nextVolumes)
        val effective = (clamped * masterFactor).coerceIn(0f, 1f)
        players[soundId]?.let { player ->
            runCatching { player.setVolume(effective, effective) }
        }
    }

    fun playMix(mix: AmbientStarterMix) {
        fadeJob?.cancel()
        downloadJobs.values.forEach { it.cancel() }
        downloadJobs.clear()

        // Release any player not in the new mix
        val targetIds = mix.volumes.keys
        players.keys.toList().filter { it !in targetIds }.forEach { releasePlayer(it) }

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
    }

    fun togglePlayPause() {
        val current = _state.value
        when {
            current.isPlaying -> pauseAll()
            current.selectedVolumes.isNotEmpty() -> resumeAll()
            else -> playMix(starterMixes.first())
        }
    }

    fun shuffleMix() {
        val currentId = _state.value.activeMixId
        val candidates = starterMixes.filter { it.id != currentId }.ifEmpty { starterMixes }
        playMix(candidates[Random.nextInt(candidates.size)])
    }

    private fun resumeAll() {
        fadeJob?.cancel()
        masterFactor = 0f
        _state.value = _state.value.copy(isPlaying = true)
        _state.value.selectedVolumes.forEach { (id, vol) ->
            ensurePlayerAndStart(id, vol)
        }
        fadeMaster(from = 0f, to = 1f, durationMs = 360L)
    }

    private fun pauseAll() {
        fadeJob?.cancel()
        _state.value = _state.value.copy(isPlaying = false)
        fadeMaster(
            from = masterFactor,
            to = 0f,
            durationMs = 280L,
            onEnd = {
                players.values.forEach { player ->
                    runCatching {
                        if (player.isPlaying) player.pause()
                    }
                }
            }
        )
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
                delay(stepDelay)
            }
            masterFactor = to
            onEnd?.invoke()
        }
    }

    private fun ensurePlayerAndStart(soundId: String, targetVolume: Float) {
        val existing = players[soundId]
        if (existing != null) {
            val v = (targetVolume * masterFactor).coerceIn(0f, 1f)
            runCatching {
                existing.setVolume(v, v)
                if (!existing.isPlaying) existing.start()
            }
            return
        }

        val item = AmbientCatalog.byId[soundId] ?: return
        if (item.bundledRawRes != null) {
            val player = createPlayerFromRaw(item.bundledRawRes)
            if (player != null) {
                attachAndStart(soundId, player)
            } else {
                markError(soundId)
            }
            return
        }

        val cachedFile = File(cacheDir, "${item.id}.${item.fileExtension}")
        if (cachedFile.exists() && cachedFile.length() > 1024L) {
            val player = createPlayerFromFile(cachedFile)
            if (player != null) {
                attachAndStart(soundId, player)
                return
            } else {
                cachedFile.delete()
            }
        }

        // Download & cache once via OkHttp on IO dispatcher
        if (downloadJobs.containsKey(soundId)) return
        _state.value = _state.value.copy(
            loadingIds = _state.value.loadingIds + soundId,
            errorIds = _state.value.errorIds - soundId
        )
        val job = scope.launch {
            val downloaded = withContext(Dispatchers.IO) {
                downloadToCache(item, cachedFile)
            }
            downloadJobs.remove(soundId)
            val current = _state.value
            val stillSelected = soundId in current.selectedVolumes
            if (!stillSelected) {
                _state.value = current.copy(loadingIds = current.loadingIds - soundId)
                return@launch
            }
            if (downloaded != null) {
                val player = createPlayerFromFile(downloaded)
                if (player != null) {
                    _state.value = _state.value.copy(
                        loadingIds = _state.value.loadingIds - soundId,
                        errorIds = _state.value.errorIds - soundId
                    )
                    if (_state.value.isPlaying) {
                        attachAndStart(soundId, player)
                    } else {
                        players[soundId] = player
                    }
                    return@launch
                }
            }
            markError(soundId)
        }
        downloadJobs[soundId] = job
    }

    private fun attachAndStart(soundId: String, player: MediaPlayer) {
        val currentVol = _state.value.selectedVolumes[soundId] ?: 0.5f
        val effective = (currentVol * masterFactor).coerceIn(0f, 1f)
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
        return try {
            val afd = appContext.resources.openRawResourceFd(resId) ?: return null
            MediaPlayer().apply {
                setAudioAttributes(buildAudioAttributes())
                afd.use { d ->
                    setDataSource(d.fileDescriptor, d.startOffset, d.length)
                }
                isLooping = true
                prepare()
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun createPlayerFromFile(file: File): MediaPlayer? {
        return try {
            MediaPlayer().apply {
                setAudioAttributes(buildAudioAttributes())
                setDataSource(file.absolutePath)
                isLooping = true
                prepare()
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun releasePlayer(soundId: String) {
        players.remove(soundId)?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.reset()
                player.release()
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "ambient_prefs"
        private const val KEY_FAVORITES = "favorite_sound_ids"

        @Volatile
        private var instance: AmbientSoundManager? = null

        fun getInstance(context: Context): AmbientSoundManager {
            return instance ?: synchronized(this) {
                instance ?: AmbientSoundManager(context.applicationContext).also { instance = it }
            }
        }
    }
}

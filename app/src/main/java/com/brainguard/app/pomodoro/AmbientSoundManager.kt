package com.brainguard.app.pomodoro

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.annotation.RawRes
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
import kotlin.random.Random

data class AmbientTrack(
    @RawRes val resId: Int,
    val targetVolume: Float
)

data class AmbientStarterMix(
    val id: String,
    val name: String,
    val description: String,
    val tracks: List<AmbientTrack>
)

data class AmbientSoundState(
    val activeMixId: String? = null,
    val isPlaying: Boolean = false
) {
    val hasActiveSound: Boolean get() = activeMixId != null
}

/**
 * Local offline ambient sound mixer for Focus starter mixes (Moodist MIT assets).
 * Plays dual looping tracks via [MediaPlayer] with smooth fade-in/fade-out transitions.
 */
class AmbientSoundManager private constructor(private val appContext: Context) {

    val starterMixes: List<AmbientStarterMix> = listOf(
        AmbientStarterMix(
            id = "deep_focus",
            name = "Deep focus",
            description = "Brown noise · Light rain",
            tracks = listOf(
                AmbientTrack(R.raw.moodist_brown_noise, 0.50f),
                AmbientTrack(R.raw.moodist_light_rain, 0.35f)
            )
        ),
        AmbientStarterMix(
            id = "rainy_cafe",
            name = "Rainy café",
            description = "Café · Rain on window",
            tracks = listOf(
                AmbientTrack(R.raw.moodist_cafe, 0.75f),
                AmbientTrack(R.raw.moodist_rain_on_window, 0.15f)
            )
        ),
        AmbientStarterMix(
            id = "slow_evening",
            name = "Slow evening",
            description = "Waves · Campfire",
            tracks = listOf(
                AmbientTrack(R.raw.moodist_waves, 0.50f),
                AmbientTrack(R.raw.moodist_campfire, 0.35f)
            )
        )
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(AmbientSoundState())
    val state: StateFlow<AmbientSoundState> = _state.asStateFlow()

    private val activePlayers = mutableListOf<Pair<MediaPlayer, Float>>()
    private var fadeJob: Job? = null

    fun playMix(mix: AmbientStarterMix) {
        if (_state.value.activeMixId == mix.id) {
            if (!_state.value.isPlaying) resumeActive()
            return
        }
        fadeJob?.cancel()
        releasePlayers()

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        mix.tracks.forEach { track ->
            val player = createLoopingPlayer(track.resId, attrs)
            if (player != null) {
                try {
                    player.setVolume(0f, 0f)
                    player.start()
                    activePlayers.add(player to track.targetVolume.coerceIn(0f, 1f))
                } catch (_: Throwable) {
                    runCatching { player.release() }
                }
            }
        }

        if (activePlayers.isNotEmpty()) {
            _state.value = AmbientSoundState(activeMixId = mix.id, isPlaying = true)
            fadePlayers(fromFactor = 0f, toFactor = 1f, durationMs = 450L)
        } else {
            _state.value = AmbientSoundState(activeMixId = null, isPlaying = false)
        }
    }

    fun togglePlayPause() {
        val current = _state.value
        when {
            current.isPlaying -> pauseActive()
            current.activeMixId != null && activePlayers.isNotEmpty() -> resumeActive()
            else -> playMix(starterMixes.first())
        }
    }

    fun shuffleMix() {
        val currentId = _state.value.activeMixId
        val candidates = starterMixes.filter { it.id != currentId }.ifEmpty { starterMixes }
        val chosen = candidates[Random.nextInt(candidates.size)]
        playMix(chosen)
    }

    private fun resumeActive() {
        fadeJob?.cancel()
        activePlayers.forEach { (player, _) ->
            runCatching {
                if (!player.isPlaying) {
                    player.setVolume(0f, 0f)
                    player.start()
                }
            }
        }
        _state.value = _state.value.copy(isPlaying = true)
        fadePlayers(fromFactor = 0f, toFactor = 1f, durationMs = 360L)
    }

    private fun pauseActive() {
        fadeJob?.cancel()
        _state.value = _state.value.copy(isPlaying = false)
        fadePlayers(
            fromFactor = 1f,
            toFactor = 0f,
            durationMs = 280L,
            onEnd = {
                activePlayers.forEach { (player, _) ->
                    runCatching {
                        if (player.isPlaying) player.pause()
                    }
                }
            }
        )
    }

    private fun fadePlayers(
        fromFactor: Float,
        toFactor: Float,
        durationMs: Long,
        onEnd: (() -> Unit)? = null
    ) {
        val steps = 12
        val stepDelay = (durationMs / steps).coerceAtLeast(16L)
        fadeJob = scope.launch {
            for (i in 1..steps) {
                val t = i / steps.toFloat()
                val factor = fromFactor + (toFactor - fromFactor) * t
                activePlayers.forEach { (player, target) ->
                    val v = (target * factor).coerceIn(0f, 1f)
                    runCatching { player.setVolume(v, v) }
                }
                delay(stepDelay)
            }
            onEnd?.invoke()
        }
    }

    private fun createLoopingPlayer(@RawRes resId: Int, attrs: AudioAttributes): MediaPlayer? {
        return try {
            val afd = appContext.resources.openRawResourceFd(resId) ?: return null
            MediaPlayer().apply {
                setAudioAttributes(attrs)
                afd.use { descriptor ->
                    setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
                }
                isLooping = true
                prepare()
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun releasePlayers() {
        activePlayers.forEach { (player, _) ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.reset()
                player.release()
            }
        }
        activePlayers.clear()
    }

    companion object {
        @Volatile
        private var instance: AmbientSoundManager? = null

        fun getInstance(context: Context): AmbientSoundManager {
            return instance ?: synchronized(this) {
                instance ?: AmbientSoundManager(context.applicationContext).also { instance = it }
            }
        }
    }
}

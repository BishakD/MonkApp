package com.brainguard.app.pomodoro

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import kotlin.math.tanh

/**
 * Ambient noise colors synthesized continuously in real time so they never hit a file boundary,
 * seek gap, or WAV loop click.
 */
enum class ProceduralNoiseType(val soundId: String) {
    WHITE("white-noise"),
    PINK("pink-noise"),
    BROWN("brown-noise");

    companion object {
        fun fromSoundId(id: String): ProceduralNoiseType? =
            entries.firstOrNull { it.soundId == id }
    }
}

/**
 * Allocation-free, pure-Kotlin sample generator producing infinite unbroken noise streams.
 * - WHITE: Uniform flat-spectrum noise scaled for ear-friendly listening loudness.
 * - PINK:  Paul Kellet's refined 7-stage -3 dB/oct filter.
 * - BROWN: Leaky-integrator Brownian motion (-6 dB/oct) gently low-passed to match
 *          Moodist's warm velvety brown noise without DC drift or clipping.
 */
class NoiseSampleGenerator(
    val type: ProceduralNoiseType,
    seed: Long = System.nanoTime() xor 0x5DEECE66DL
) {
    private var rngState: Long = if (seed == 0L) 0x9E3779B97F4A7C15UL.toLong() else seed

    // Paul Kellet pink-noise filter state
    private var b0 = 0.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var b3 = 0.0
    private var b4 = 0.0
    private var b5 = 0.0
    private var b6 = 0.0

    // Leaky-integrator brown-noise + smoothing low-pass state
    private var brown = 0.0
    private var brownLp = 0.0

    /** Returns a uniform pseudo-random double in [-1.0, 1.0]. */
    private fun nextUniform(): Double {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 7)
        x = x xor (x shl 17)
        rngState = x
        val normalized = ((x ushr 11) and 0x1FFFFFFFFFFFFFL).toDouble() / 0x20000000000000L.toDouble()
        return normalized * 2.0 - 1.0
    }

    /** Generates the next continuous PCM sample clamped within [-1.0f, 1.0f]. */
    fun nextSample(): Float {
        val w = nextUniform()
        val raw = when (type) {
            ProceduralNoiseType.WHITE -> w * 0.165
            ProceduralNoiseType.PINK -> {
                b0 = 0.99886 * b0 + w * 0.0555179
                b1 = 0.99332 * b1 + w * 0.0750759
                b2 = 0.96900 * b2 + w * 0.1538520
                b3 = 0.86650 * b3 + w * 0.3104856
                b4 = 0.55000 * b4 + w * 0.5329522
                b5 = -0.7616 * b5 - w * 0.0168980
                val p = b0 + b1 + b2 + b3 + b4 + b5 + b6 + w * 0.5362
                b6 = w * 0.115926
                tanh(p * 0.095) * 0.88
            }
            ProceduralNoiseType.BROWN -> {
                brown = (brown + 0.02 * w) / 1.006
                brownLp += (brown - brownLp) * 0.08
                tanh(brownLp * 2.9) * 0.88
            }
        }
        return raw.toFloat().coerceIn(-1f, 1f)
    }
}

/**
 * Streaming AudioTrack player backed by [NoiseSampleGenerator].
 * Eliminates every loop seam, decode gap, and download requirement for white, pink, and brown noise.
 */
class ProceduralNoisePlayer(val type: ProceduralNoiseType) {
    private val generator = NoiseSampleGenerator(type)
    private val lock = Object()

    @Volatile
    private var targetVolume: Float = 0f

    @Volatile
    private var playing: Boolean = false

    @Volatile
    private var released: Boolean = false

    private val audioTrack: AudioTrack?
    private val workerThread: Thread?

    val isPlaying: Boolean
        get() = playing && !released

    init {
        val sampleRate = SAMPLE_RATE_HZ
        val minBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(CHUNK_SAMPLES * 2)
        val bufferBytes = maxOf(minBytes * 4, CHUNK_SAMPLES * 4 * 2)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
                .build()
        }.getOrNull()

        audioTrack = track
        workerThread = if (track != null && track.state == AudioTrack.STATE_INITIALIZED) {
            Thread({ runLoop(track) }, "NoiseGen-${type.soundId}").apply {
                isDaemon = true
                start()
            }
        } else {
            runCatching { track?.release() }
            null
        }
    }

    fun isReady(): Boolean = workerThread != null

    fun setVolume(volume: Float) {
        targetVolume = volume.coerceIn(0f, 1f)
    }

    fun start() {
        if (released || audioTrack == null) return
        synchronized(lock) {
            playing = true
            lock.notifyAll()
        }
    }

    fun pause() {
        synchronized(lock) {
            playing = false
            lock.notifyAll()
        }
        runCatching {
            audioTrack?.let { track ->
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
            }
        }
    }

    fun release() {
        synchronized(lock) {
            if (released) return
            released = true
            playing = false
            lock.notifyAll()
        }
        runCatching {
            audioTrack?.let { track ->
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
                track.flush()
            }
        }
        runCatching { workerThread?.join(250L) }
        runCatching { audioTrack?.release() }
    }

    private fun runLoop(track: AudioTrack) {
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
        val pcm = ShortArray(CHUNK_SAMPLES)
        var currentGain = 0f

        while (!released) {
            if (!playing) {
                currentGain = 0f
                synchronized(lock) {
                    while (!playing && !released) {
                        runCatching { lock.wait() }
                    }
                }
                if (released) break
                runCatching {
                    if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                        track.play()
                    }
                }
            }

            val goal = if (playing) targetVolume else 0f
            for (i in 0 until CHUNK_SAMPLES) {
                currentGain += (goal - currentGain) * GAIN_SLEW_ALPHA
                val scaled = (generator.nextSample() * currentGain * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                pcm[i] = scaled.toShort()
            }

            if (released || !playing) continue
            val written = runCatching {
                track.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
            }.getOrDefault(-1)
            if (written < 0 && !released) {
                // Back off briefly if the HAL reports an error or teardown is racing
                runCatching { Thread.sleep(20L) }
            }
        }
    }

    companion object {
        const val SAMPLE_RATE_HZ = 48_000
        private const val CHUNK_SAMPLES = 2_048
        private const val GAIN_SLEW_ALPHA = 0.002f
    }
}

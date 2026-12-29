package com.brainguard.app.pomodoro

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process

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

    /** Branchless Padé [3/2] rational soft-clipper replacing per-sample transcendental tanh(). */
    private fun fastTanh(x: Double): Double {
        val c = x.coerceIn(-3.0, 3.0)
        val x2 = c * c
        return c * (27.0 + x2) / (27.0 + 9.0 * x2)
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
                fastTanh(p * 0.095) * 0.88
            }
            ProceduralNoiseType.BROWN -> {
                brown = (brown + 0.02 * w) / 1.006
                brownLp += (brown - brownLp) * 0.08
                fastTanh(brownLp * 2.9) * 0.88
            }
        }
        return raw.toFloat().coerceIn(-1f, 1f)
    }
}

internal interface NoiseAudioSink {
    fun isInitialized(): Boolean
    fun isPlayingState(): Boolean
    fun play()
    fun pause()
    fun flush()
    fun stop()
    fun release()
    fun setMaxGain(gain: Float)
    fun writeBlocking(pcm: ShortArray, offset: Int, size: Int): Int
}

private class AndroidAudioTrackSink(private val track: AudioTrack) : NoiseAudioSink {
    override fun isInitialized(): Boolean = track.state == AudioTrack.STATE_INITIALIZED
    override fun isPlayingState(): Boolean = track.playState == AudioTrack.PLAYSTATE_PLAYING
    override fun play() {
        track.play()
    }

    override fun pause() {
        track.pause()
    }

    override fun flush() {
        track.flush()
    }

    override fun stop() {
        track.stop()
    }

    override fun release() {
        track.release()
    }

    override fun setMaxGain(gain: Float) {
        track.setVolume(gain)
    }

    override fun writeBlocking(pcm: ShortArray, offset: Int, size: Int): Int =
        track.write(pcm, offset, size, AudioTrack.WRITE_BLOCKING)
}

/**
 * Streaming AudioTrack player backed by [NoiseSampleGenerator].
 * Eliminates every loop seam, decode gap, and download requirement for white, pink, and brown noise.
 */
class ProceduralNoisePlayer internal constructor(
    val type: ProceduralNoiseType,
    private val sink: NoiseAudioSink?,
    private val generator: NoiseSampleGenerator = NoiseSampleGenerator(type),
    startWorkerImmediately: Boolean = true
) {
    constructor(type: ProceduralNoiseType) : this(
        type = type,
        sink = createAndroidSink(),
        generator = NoiseSampleGenerator(type),
        startWorkerImmediately = true
    )

    private val lock = Object()

    @Volatile
    private var targetVolume: Float = 0f

    @Volatile
    private var playing: Boolean = false

    @Volatile
    private var released: Boolean = false

    @Volatile
    private var failed: Boolean = false

    @Volatile
    private var pauseEpoch: Long = 0L

    private var trackStarted: Boolean = false
    private var threadStarted: Boolean = false
    private var sinkReleased: Boolean = false

    private val workerThread: Thread?

    val isPlaying: Boolean
        get() = playing && !released && !failed

    init {
        if (sink != null && sink.isInitialized()) {
            val initSink = sink
            runCatching { initSink.setMaxGain(targetVolume) }
            val thread = Thread({ runLoop(initSink) }, "NoiseGen-${type.soundId}").apply {
                isDaemon = true
            }
            workerThread = thread
            if (startWorkerImmediately) {
                try {
                    threadStarted = true
                    thread.start()
                } catch (t: Throwable) {
                    threadStarted = false
                    sinkReleased = true
                    failed = true
                    runCatching { initSink.release() }
                    throw t
                }
            }
        } else {
            sinkReleased = true
            runCatching { sink?.release() }
            workerThread = null
        }
    }

    /** Starts the worker thread when constructed with `startWorkerImmediately = false` in tests. */
    internal fun startWorker() {
        var toStart: Thread? = null
        var releaseNow = false
        synchronized(lock) {
            if (threadStarted) return
            if (released) {
                if (!sinkReleased) {
                    sinkReleased = true
                    releaseNow = true
                }
            } else {
                threadStarted = true
                toStart = workerThread
            }
        }
        val thread = toStart
        if (thread != null) {
            try {
                thread.start()
            } catch (t: Throwable) {
                val releaseOnFail: Boolean
                synchronized(lock) {
                    threadStarted = false
                    failed = true
                    if (!sinkReleased) {
                        sinkReleased = true
                        releaseOnFail = true
                    } else {
                        releaseOnFail = false
                    }
                }
                if (releaseOnFail) {
                    runCatching { sink?.release() }
                }
                throw t
            }
        } else if (releaseNow) {
            runCatching { sink?.release() }
        }
    }

    fun isReady(): Boolean = workerThread != null && !released && !failed

    fun setVolume(volume: Float) {
        val clamped = if (volume.isNaN()) 0f else volume.coerceIn(0f, 1f)
        targetVolume = clamped
        synchronized(lock) {
            if (!released && !sinkReleased) {
                runCatching { sink?.setMaxGain(clamped) }
            }
        }
    }

    fun start() {
        synchronized(lock) {
            if (released || failed || workerThread == null) return
            playing = true
            lock.notifyAll()
        }
    }

    fun pause() {
        synchronized(lock) {
            playing = false
            pauseEpoch += 1L
            if (trackStarted) {
                runCatching { sink?.pause() }
                runCatching { sink?.flush() }
                runCatching { sink?.stop() }
                trackStarted = false
            }
            lock.notifyAll()
        }
    }

    fun release() {
        var releaseNow = false
        synchronized(lock) {
            if (released) return
            released = true
            playing = false
            pauseEpoch += 1L
            if (trackStarted) {
                runCatching { sink?.pause() }
                runCatching { sink?.flush() }
                runCatching { sink?.stop() }
                trackStarted = false
            }
            lock.notifyAll()
            if (workerThread == null || !threadStarted) {
                if (!sinkReleased) {
                    sinkReleased = true
                    releaseNow = true
                }
            }
        }
        if (releaseNow) {
            runCatching { sink?.release() }
        }
    }

    private fun runLoop(activeSink: NoiseAudioSink) {
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
        val pcm = ShortArray(CHUNK_SAMPLES)
        var currentGain = 0f
        var observedPauseEpoch = pauseEpoch
        var consecutiveErrors = 0

        try {
            while (!released) {
                var localPauseEpoch = 0L
                var becameStarted = false
                val shouldContinue = synchronized(lock) {
                    while (!playing && !released) {
                        currentGain = 0f
                        observedPauseEpoch = pauseEpoch
                        if (trackStarted) {
                            runCatching { activeSink.pause() }
                            runCatching { activeSink.flush() }
                            runCatching { activeSink.stop() }
                            trackStarted = false
                        }
                        runCatching { lock.wait() }
                    }
                    if (released) return@synchronized false
                    if (observedPauseEpoch != pauseEpoch) {
                        currentGain = 0f
                        observedPauseEpoch = pauseEpoch
                    }
                    localPauseEpoch = observedPauseEpoch
                    val alreadyPlaying = runCatching { activeSink.isPlayingState() }.getOrDefault(false)
                    if (!trackStarted || !alreadyPlaying) {
                        runCatching { activeSink.play() }
                        val nowStarted = runCatching { activeSink.isPlayingState() }.getOrDefault(false)
                        if (nowStarted && !trackStarted) {
                            becameStarted = true
                        }
                        trackStarted = nowStarted
                    }
                    true
                }
                if (!shouldContinue) break
                if (becameStarted) {
                    consecutiveErrors = 0
                }

                if (!trackStarted) {
                    consecutiveErrors += 1
                    if (consecutiveErrors >= MAX_CONSECUTIVE_ERRORS) {
                        failed = true
                        break
                    }
                    synchronized(lock) {
                        if (playing && !released && pauseEpoch == localPauseEpoch) {
                            runCatching { lock.wait(ERROR_BACKOFF_MS) }
                        }
                    }
                    continue
                }

                val goal = if (playing && pauseEpoch == localPauseEpoch) 1f else 0f
                for (i in 0 until CHUNK_SAMPLES) {
                    currentGain += (goal - currentGain) * GAIN_SLEW_ALPHA
                    val scaled = (generator.nextSample() * currentGain * Short.MAX_VALUE)
                        .toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    pcm[i] = scaled.toShort()
                }

                var offset = 0
                var encounteredError = false
                while (offset < pcm.size && playing && !released && pauseEpoch == localPauseEpoch) {
                    val written = runCatching {
                        activeSink.writeBlocking(pcm, offset, pcm.size - offset)
                    }.getOrDefault(-1)
                    when {
                        written > 0 -> {
                            offset += written
                            consecutiveErrors = 0
                        }
                        written == 0 -> {
                            synchronized(lock) {
                                if (playing && !released && pauseEpoch == localPauseEpoch) {
                                    runCatching { lock.wait(ERROR_BACKOFF_MS) }
                                }
                            }
                        }
                        else -> {
                            if (!playing || released || pauseEpoch != localPauseEpoch) {
                                break
                            }
                            encounteredError = true
                            if (written == AudioTrack.ERROR_DEAD_OBJECT) {
                                failed = true
                            } else {
                                consecutiveErrors += 1
                                if (consecutiveErrors >= MAX_CONSECUTIVE_ERRORS) {
                                    failed = true
                                }
                            }
                            break
                        }
                    }
                }

                if (failed) break
                if (encounteredError) {
                    synchronized(lock) {
                        if (playing && !released && pauseEpoch == localPauseEpoch) {
                            runCatching { lock.wait(ERROR_BACKOFF_MS) }
                        }
                    }
                }
            }
        } finally {
            val shouldRelease: Boolean
            synchronized(lock) {
                playing = false
                trackStarted = false
                if (!sinkReleased) {
                    sinkReleased = true
                    shouldRelease = true
                } else {
                    shouldRelease = false
                }
            }
            if (shouldRelease) {
                runCatching { activeSink.pause() }
                runCatching { activeSink.flush() }
                runCatching { activeSink.stop() }
                runCatching { activeSink.release() }
            }
        }
    }

    companion object {
        const val SAMPLE_RATE_HZ = 48_000
        internal const val CHUNK_SAMPLES = 4_096
        internal const val GAIN_SLEW_ALPHA = 0.002f
        private const val ERROR_BACKOFF_MS = 20L
        private const val MAX_CONSECUTIVE_ERRORS = 10

        private fun createAndroidSink(): NoiseAudioSink? {
            val sampleRate = SAMPLE_RATE_HZ
            val minBytes = runCatching {
                AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
            }.getOrDefault(CHUNK_SAMPLES * 2).coerceAtLeast(CHUNK_SAMPLES * 2)
            val bufferBytes = maxOf(minBytes * 2, CHUNK_SAMPLES * 2 * 2)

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
                    .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_POWER_SAVING)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(bufferBytes)
                    .build()
            }.getOrNull() ?: return null

            return AndroidAudioTrackSink(track)
        }
    }
}

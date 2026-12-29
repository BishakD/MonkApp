package com.brainguard.app

import com.brainguard.app.pomodoro.AmbientCatalog
import com.brainguard.app.pomodoro.AmbientSoundManager
import com.brainguard.app.pomodoro.NoiseAudioSink
import com.brainguard.app.pomodoro.NoiseSampleGenerator
import com.brainguard.app.pomodoro.ProceduralNoisePlayer
import com.brainguard.app.pomodoro.ProceduralNoiseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.system.measureTimeMillis

class ProceduralNoisePlayerTest {

    private class FakeNoiseAudioSink(
        private val initialized: Boolean = true
    ) : NoiseAudioSink {
        private val captureLock = Object()
        private val captured = ArrayList<Short>(CHUNK * 8)

        @Volatile
        var playingState: Boolean = false
            private set

        @Volatile
        var released: Boolean = false
            private set

        @Volatile
        var maxGain: Float = Float.NaN
            private set

        @Volatile
        var releasedByThread: String? = null
            private set

        val playCalls = AtomicInteger(0)
        val pauseCalls = AtomicInteger(0)
        val flushCalls = AtomicInteger(0)
        val stopCalls = AtomicInteger(0)
        val releaseCalls = AtomicInteger(0)
        val writesAfterRelease = AtomicInteger(0)
        val firstWriteSawPlaying = AtomicReference<Boolean?>(null)
        val anyWriteWhileStopped = AtomicBoolean(false)
        val releasedLatch = CountDownLatch(1)

        @Volatile
        var writeOverride: ((pcm: ShortArray, offset: Int, size: Int) -> Int)? = null

        @Volatile
        var onInterruptSignal: (() -> Unit)? = null

        @Volatile
        var onSamplesCommitted: ((totalSamples: Int) -> Unit)? = null

        override fun isInitialized(): Boolean = initialized

        override fun isPlayingState(): Boolean = playingState

        override fun play() {
            playCalls.incrementAndGet()
            playingState = true
        }

        override fun pause() {
            pauseCalls.incrementAndGet()
            playingState = false
            onInterruptSignal?.invoke()
        }

        override fun flush() {
            flushCalls.incrementAndGet()
            onInterruptSignal?.invoke()
        }

        override fun stop() {
            stopCalls.incrementAndGet()
            playingState = false
            onInterruptSignal?.invoke()
        }

        override fun release() {
            releaseCalls.incrementAndGet()
            releasedByThread = Thread.currentThread().name
            released = true
            playingState = false
            onInterruptSignal?.invoke()
            releasedLatch.countDown()
        }

        override fun setMaxGain(gain: Float) {
            maxGain = gain
        }

        override fun writeBlocking(pcm: ShortArray, offset: Int, size: Int): Int {
            if (released) {
                writesAfterRelease.incrementAndGet()
                return -1
            }
            val sawPlaying = playingState
            firstWriteSawPlaying.compareAndSet(null, sawPlaying)
            if (!sawPlaying) {
                anyWriteWhileStopped.set(true)
            }

            val override = writeOverride
            val written = if (override != null) override(pcm, offset, size) else size
            if (written > 0) {
                val total: Int
                synchronized(captureLock) {
                    val end = (offset + written).coerceAtMost(pcm.size)
                    for (i in offset until end) {
                        captured.add(pcm[i])
                    }
                    total = captured.size
                    captureLock.notifyAll()
                }
                onSamplesCommitted?.invoke(total)
            }
            return written
        }

        fun awaitSamples(minSamples: Int, timeoutMs: Long = 3_000L): Boolean {
            val deadline = System.currentTimeMillis() + timeoutMs
            synchronized(captureLock) {
                while (captured.size < minSamples) {
                    val rem = deadline - System.currentTimeMillis()
                    if (rem <= 0L) return false
                    captureLock.wait(rem)
                }
                return true
            }
        }

        fun snapshotSamples(): ShortArray = synchronized(captureLock) {
            captured.toShortArray()
        }

        fun resetCaptured() {
            synchronized(captureLock) {
                captured.clear()
                captureLock.notifyAll()
            }
        }

        fun awaitReleased(timeoutMs: Long = 2_000L): Boolean =
            releasedLatch.await(timeoutMs, TimeUnit.MILLISECONDS)
    }

    private fun rmsNormalized(samples: ShortArray, start: Int = 0, end: Int = samples.size): Double {
        var sumSq = 0.0
        val count = end - start
        require(count > 0)
        for (i in start until end) {
            val v = samples[i].toDouble() / Short.MAX_VALUE.toDouble()
            sumSq += v * v
        }
        return sqrt(sumSq / count)
    }

    private fun maxAbsSample(samples: ShortArray, start: Int = 0, end: Int = samples.size): Int {
        var max = 0
        for (i in start until end) {
            val a = abs(samples[i].toInt())
            if (a > max) max = a
        }
        return max
    }

    @Test
    fun scenario1_startupRaceCallsPlayAndWritesNonZeroPcmForAllTypes() {
        for (type in ProceduralNoiseType.entries) {
            val sink = FakeNoiseAudioSink()
            val player = ProceduralNoisePlayer(
                type = type,
                sink = sink,
                generator = NoiseSampleGenerator(type, seed = 42L),
                startWorkerImmediately = false
            )
            try {
                assertTrue("$type should be ready before worker starts", player.isReady())
                assertEquals("$type should initialize mixer gain to 0f", 0f, sink.maxGain, 0f)

                // Reproduce exact AmbientSoundManager startup race: start() + setVolume() before worker enters runLoop
                player.setVolume(0.5f)
                assertEquals("$type setVolume() must update mixer gain immediately", 0.5f, sink.maxGain, 0f)
                player.start()
                assertEquals("$type play() must not have fired yet", 0, sink.playCalls.get())

                player.startWorker()
                assertTrue("$type timed out waiting for PCM", sink.awaitSamples(CHUNK * 2))

                val samples = sink.snapshotSamples()
                assertTrue("$type must call sink.play()", sink.playCalls.get() >= 1)
                assertEquals("$type first write must observe playing state", true, sink.firstWriteSawPlaying.get())
                assertFalse("$type must never write while stopped", sink.anyWriteWhileStopped.get())
                assertTrue("$type must emit non-zero PCM", maxAbsSample(samples) > 0)
            } finally {
                player.release()
                assertTrue("$type sink must be released", sink.awaitReleased())
            }
        }
    }

    @Test
    fun scenario2_rapidPauseResumeCyclesNeverStallAndAlwaysResumePlay() {
        val sink = FakeNoiseAudioSink()
        val player = ProceduralNoisePlayer(
            type = ProceduralNoiseType.BROWN,
            sink = sink,
            generator = NoiseSampleGenerator(ProceduralNoiseType.BROWN, seed = 42L)
        )
        try {
            player.setVolume(0.6f)
            player.start()
            assertTrue("Initial chunk timed out", sink.awaitSamples(CHUNK))
            val playsBefore = sink.playCalls.get()

            repeat(50) {
                player.pause()
                player.start()
            }

            sink.resetCaptured()
            assertTrue("Timed out writing PCM after 50 pause/start cycles", sink.awaitSamples(CHUNK * 2))

            val samples = sink.snapshotSamples()
            assertTrue("player must remain ready", player.isReady())
            assertTrue("player must remain playing", player.isPlaying)
            assertTrue("sink.play() must be called on resume", sink.playCalls.get() > playsBefore)
            assertTrue("sink.pause() must have been called", sink.pauseCalls.get() >= 1)
            assertTrue("PCM after rapid cycles must be non-zero", maxAbsSample(samples) > 0)
        } finally {
            player.release()
            assertTrue("Sink must release cleanly", sink.awaitReleased())
        }
    }

    @Test
    fun scenario3_pcmAmplitudeQualityAndSpectralOrderingAtHalfVolume() {
        val metrics = mutableMapOf<ProceduralNoiseType, Pair<Double, Double>>()
        for (type in ProceduralNoiseType.entries) {
            val sink = FakeNoiseAudioSink()
            val player = ProceduralNoisePlayer(
                type = type,
                sink = sink,
                generator = NoiseSampleGenerator(type, seed = 42L)
            )
            try {
                player.setVolume(0.5f)
                player.start()
                // Capture 6 chunks and measure steady-state chunks 2..5 (de-click envelope already >= 99.9%)
                assertEquals("$type mixer gain should be 0.5f", 0.5f, sink.maxGain, 0f)
                assertTrue("$type timed out", sink.awaitSamples(CHUNK * 6))
                val all = sink.snapshotSamples()
                val start = CHUNK * 2
                val end = CHUNK * 6

                assertTrue("$type peak must be non-zero", maxAbsSample(all, start, end) > 0)
                val rms = rmsNormalized(all, start, end)
                var diffSq = 0.0
                for (i in (start + 1) until end) {
                    val s = all[i].toDouble() / Short.MAX_VALUE.toDouble()
                    val p = all[i - 1].toDouble() / Short.MAX_VALUE.toDouble()
                    assertTrue("$type sample finite", s.isFinite())
                    val d = s - p
                    diffSq += d * d
                }
                val diffRatio = sqrt(diffSq / (end - start - 1)) / rms
                metrics[type] = rms to diffRatio
            } finally {
                player.release()
                assertTrue(sink.awaitReleased())
            }
        }

        val (whiteRms, whiteRatio) = metrics.getValue(ProceduralNoiseType.WHITE)
        val (pinkRms, pinkRatio) = metrics.getValue(ProceduralNoiseType.PINK)
        val (brownRms, brownRatio) = metrics.getValue(ProceduralNoiseType.BROWN)

        // PCM stays normalized at full-scale 1f de-click envelope while AudioTrack.setVolume() applies 0.5f
        assertTrue("White full-scale RMS out of range: $whiteRms", whiteRms in 0.06..0.15)
        assertTrue("Pink full-scale RMS out of range: $pinkRms", pinkRms in 0.08..0.23)
        assertTrue("Brown full-scale RMS out of range: $brownRms", brownRms in 0.12..0.38)
        assertTrue(
            "Expected brown ($brownRatio) < pink ($pinkRatio) < white ($whiteRatio)",
            brownRatio < pinkRatio && pinkRatio < whiteRatio
        )
    }

    @Test
    fun scenario4_brownNoiseChunkBoundaryContinuityAcrossTenChunks() {
        val sink = FakeNoiseAudioSink()
        val player = ProceduralNoisePlayer(
            type = ProceduralNoiseType.BROWN,
            sink = sink,
            generator = NoiseSampleGenerator(ProceduralNoiseType.BROWN, seed = 42L)
        )
        try {
            player.setVolume(1.0f)
            player.start()
            assertTrue("Timed out capturing 10 chunks", sink.awaitSamples(CHUNK * 10))
            val samples = sink.snapshotSamples()
            var maxNormStep = 0f
            for (i in 1 until (CHUNK * 10)) {
                val step = abs(samples[i].toInt() - samples[i - 1].toInt()).toFloat() / Short.MAX_VALUE.toFloat()
                if (step > maxNormStep) maxNormStep = step
            }
            assertTrue("Brown noise jump across 10 chunks too large: $maxNormStep", maxNormStep < 0.08f)
        } finally {
            player.release()
            assertTrue(sink.awaitReleased())
        }
    }

    @Test
    fun scenario5_mixerGainUpdatesImmediatelyWhilePcmUsesDeClickStartupEnvelope() {
        val sink = FakeNoiseAudioSink()
        val player = ProceduralNoisePlayer(
            type = ProceduralNoiseType.WHITE,
            sink = sink,
            generator = NoiseSampleGenerator(ProceduralNoiseType.WHITE, seed = 42L)
        )
        val observedGains = java.util.Collections.synchronizedList(mutableListOf<Float>())
        sink.onSamplesCommitted = { total ->
            when (total) {
                CHUNK * 2 -> {
                    player.setVolume(0.4f)
                    observedGains.add(sink.maxGain)
                }
                CHUNK * 3 -> {
                    player.setVolume(1.5f) // clamp to 1f
                    observedGains.add(sink.maxGain)
                }
                CHUNK * 4 -> {
                    player.setVolume(Float.NaN) // coerce NaN to 0f
                    observedGains.add(sink.maxGain)
                }
                CHUNK * 5 -> {
                    player.setVolume(-0.2f) // clamp to 0f
                    observedGains.add(sink.maxGain)
                }
            }
        }
        try {
            player.setVolume(0.25f)
            assertEquals("setVolume must immediately update AudioTrack mixer gain", 0.25f, sink.maxGain, 0f)
            player.start()
            assertTrue("Timed out capturing startup + gain chunks", sink.awaitSamples(CHUNK * 6))
            val s = sink.snapshotSamples()

            assertEquals(listOf(0.4f, 1.0f, 0.0f, 0.0f), observedGains)

            // Startup de-click envelope ramps smoothly 0 -> 1 without jumping on sample 0
            val firstSampleNorm = abs(s[0].toFloat()) / Short.MAX_VALUE.toFloat()
            assertTrue("Sample 0 must not jump on startup de-click: $firstSampleNorm", firstSampleNorm < 0.01f)
            val upQ1 = rmsNormalized(s, 0, 512)
            val upQ4 = rmsNormalized(s, 1536, CHUNK)
            assertTrue("Startup de-click RMS must increase ($upQ1 -> $upQ4)", upQ4 > upQ1 * 2.0)

            // PCM remains at steady full-scale 1f even after mixer gain changes to 0f
            val settledWhileMixerZero = rmsNormalized(s, CHUNK * 5, CHUNK * 6)
            assertTrue("PCM should remain normalized independently of mixer gain: $settledWhileMixerZero", settledWhileMixerZero > 0.06)
        } finally {
            player.release()
            assertTrue(sink.awaitReleased())
        }
    }

    @Test
    fun scenario6_pauseResetsGainToZeroForClickFreeResume() {
        val sink = FakeNoiseAudioSink()
        val pausedGateReached = CountDownLatch(1)
        val blockAfterThreeChunks = AtomicBoolean(true)

        sink.writeOverride = { _, _, size ->
            if (blockAfterThreeChunks.get() && sink.snapshotSamples().size >= CHUNK * 3) {
                pausedGateReached.countDown()
                0 // Backpressure so no extra chunk sneaks in before pause()
            } else {
                size
            }
        }

        val player = ProceduralNoisePlayer(
            type = ProceduralNoiseType.WHITE,
            sink = sink,
            generator = NoiseSampleGenerator(ProceduralNoiseType.WHITE, seed = 42L)
        )
        try {
            player.setVolume(1.0f)
            assertEquals(1.0f, sink.maxGain, 0f)
            player.start()
            assertTrue("Timed out reaching steady-state pause point", pausedGateReached.await(3, TimeUnit.SECONDS))
            val prePauseRms = rmsNormalized(sink.snapshotSamples(), CHUNK * 2, CHUNK * 3)
            assertTrue("Pre-pause RMS should be loud: $prePauseRms", prePauseRms > 0.06)

            player.pause()
            assertTrue("pause() should invoke sink.pause()", sink.pauseCalls.get() >= 1)
            assertTrue("pause() should invoke sink.flush()", sink.flushCalls.get() >= 1)
            assertTrue("pause() should invoke sink.stop()", sink.stopCalls.get() >= 1)

            // Reset capture and resume cleanly
            sink.resetCaptured()
            blockAfterThreeChunks.set(false)
            player.start()
            assertTrue("Timed out capturing resumed chunk", sink.awaitSamples(CHUNK))

            val resumed = sink.snapshotSamples()
            val sample0Norm = abs(resumed[0].toFloat()) / Short.MAX_VALUE.toFloat()
            assertTrue("Resume sample 0 must start near zero (gain reset), got $sample0Norm", sample0Norm < 0.002f)

            val headRms = rmsNormalized(resumed, 0, 64)
            val tailRms = rmsNormalized(resumed, CHUNK - 64, CHUNK)
            assertTrue("Resume must ramp from near-zero ($headRms -> $tailRms)", headRms < tailRms * 0.25)
        } finally {
            player.release()
            assertTrue(sink.awaitReleased())
        }
    }

    @Test
    fun scenario7_blockingPartialWritesAndInstantPauseReleaseInterruption() {
        val sink = FakeNoiseAudioSink()
        val callIndex = AtomicInteger(0)
        val blockMode = AtomicBoolean(false)
        val enteredBlockingWrite = CountDownLatch(1)
        val unblockLatch = CountDownLatch(1)
        val returnErrorOnInterrupt = AtomicBoolean(false)

        sink.onInterruptSignal = {
            if (blockMode.get()) {
                unblockLatch.countDown()
            }
        }

        sink.writeOverride = { _, _, size ->
            if (blockMode.get()) {
                enteredBlockingWrite.countDown()
                unblockLatch.await(2, TimeUnit.SECONDS)
                if (returnErrorOnInterrupt.get()) -3 else 0 // AudioTrack.ERROR_INVALID_OPERATION or 0
            } else {
                when (callIndex.getAndIncrement() % 4) {
                    0 -> minOf(300, size)
                    1 -> minOf(700, size)
                    2 -> minOf(1024, size)
                    else -> size
                }
            }
        }

        val player = ProceduralNoisePlayer(
            type = ProceduralNoiseType.WHITE,
            sink = sink,
            generator = NoiseSampleGenerator(ProceduralNoiseType.WHITE, seed = 123L)
        )
        try {
            player.setVolume(0.75f)
            assertEquals(0.75f, sink.maxGain, 0f)
            player.start()
            assertTrue("Timed out capturing partial-written chunks", sink.awaitSamples(CHUNK * 2))

            // Build exact expected stream (0f -> 1f de-click envelope) to verify zero dropped/duplicated samples across partial writes
            val expectedGen = NoiseSampleGenerator(ProceduralNoiseType.WHITE, seed = 123L)
            var expectedGain = 0f
            val actual = sink.snapshotSamples()
            for (i in 0 until (CHUNK * 2)) {
                expectedGain += (1.0f - expectedGain) * ProceduralNoisePlayer.GAIN_SLEW_ALPHA
                val expectedSample = (expectedGen.nextSample() * expectedGain * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
                assertEquals("Sample mismatch at index $i", expectedSample, actual[i])
            }

            // Hold sink inside a true blocking write and confirm pause() interrupts cleanly via pause+flush+stop
            // without poisoning player readiness even if writeBlocking returns a negative error code.
            returnErrorOnInterrupt.set(true)
            blockMode.set(true)
            assertTrue("Worker should enter blocking write", enteredBlockingWrite.await(3, TimeUnit.SECONDS))

            val pausesBefore = sink.pauseCalls.get()
            val flushesBefore = sink.flushCalls.get()
            val stopsBefore = sink.stopCalls.get()
            val pauseMs = measureTimeMillis { player.pause() }
            assertTrue("pause() must interrupt blocking write immediately (<50ms), took ${pauseMs}ms", pauseMs < 50L)
            assertTrue("pause() must call sink.pause()", sink.pauseCalls.get() > pausesBefore)
            assertTrue("pause() must call sink.flush()", sink.flushCalls.get() > flushesBefore)
            assertTrue("pause() must call sink.stop()", sink.stopCalls.get() > stopsBefore)
            assertTrue("Player must stay ready when pause() interrupts writeBlocking with negative code", player.isReady())
            assertFalse("Player must report paused", player.isPlaying)

            // Resume into another blocking write and verify release() also interrupts cleanly without hanging
            val releaseWriteEntered = CountDownLatch(1)
            val releaseUnblockLatch = CountDownLatch(1)
            returnErrorOnInterrupt.set(false)
            sink.onInterruptSignal = { releaseUnblockLatch.countDown() }
            sink.writeOverride = { _, _, _ ->
                releaseWriteEntered.countDown()
                releaseUnblockLatch.await(2, TimeUnit.SECONDS)
                0
            }
            player.start()
            assertTrue("Worker should re-enter blocking write", releaseWriteEntered.await(3, TimeUnit.SECONDS))

            val releaseMs = measureTimeMillis { player.release() }
            assertTrue("release() must be non-blocking (<50ms), took ${releaseMs}ms", releaseMs < 50L)
            assertTrue("Worker must release sink", sink.awaitReleased(2_000L))
            assertTrue(
                "Sink must be released by NoiseGen worker thread, was ${sink.releasedByThread}",
                sink.releasedByThread?.startsWith("NoiseGen-") == true
            )
            assertTrue("Worker must flush sink before releasing", sink.flushCalls.get() >= 1)
            assertTrue("Worker must stop sink before releasing", sink.stopCalls.get() >= 1)
            assertEquals("Sink must be released exactly once", 1, sink.releaseCalls.get())
            assertEquals("No writes allowed after sink release", 0, sink.writesAfterRelease.get())
        } finally {
            unblockLatch.countDown()
            player.release()
            sink.awaitReleased()
        }
    }

    @Test
    fun scenario7b_releaseWithoutStartedWorkerStillReleasesSink() {
        val sink = FakeNoiseAudioSink()
        val player = ProceduralNoisePlayer(
            type = ProceduralNoiseType.PINK,
            sink = sink,
            startWorkerImmediately = false
        )
        val releaseMs = measureTimeMillis { player.release() }
        assertTrue("release() must be instant, took ${releaseMs}ms", releaseMs < 50L)
        assertTrue("Sink must be released even if worker never started", sink.released)
        assertEquals(1, sink.releaseCalls.get())
        assertFalse(player.isReady())
    }

    @Test
    fun scenario8_errorDeadObjectMarksPlayerNotReadyAndReleasesSink() {
        val sink = FakeNoiseAudioSink()
        sink.writeOverride = { _, _, _ -> -6 } // AudioTrack.ERROR_DEAD_OBJECT

        val player = ProceduralNoisePlayer(
            type = ProceduralNoiseType.WHITE,
            sink = sink,
            generator = NoiseSampleGenerator(ProceduralNoiseType.WHITE, seed = 7L)
        )
        try {
            player.setVolume(0.5f)
            player.start()
            assertTrue("Worker must exit and release sink on ERROR_DEAD_OBJECT", sink.awaitReleased(2_000L))
            assertFalse("Player must report isReady() == false after ERROR_DEAD_OBJECT", player.isReady())
            assertFalse("Player must report isPlaying == false after ERROR_DEAD_OBJECT", player.isPlaying)
            assertEquals(1, sink.releaseCalls.get())

            // Subsequent start() must remain a safe no-op
            player.start()
            assertFalse(player.isPlaying)
        } finally {
            player.release()
        }
    }

    @Test
    fun scenario9_multiSoundIsolationAcrossWhitePinkAndBrown() {
        val whiteSink = FakeNoiseAudioSink()
        val pinkSink = FakeNoiseAudioSink()
        val brownSink = FakeNoiseAudioSink()

        val white = ProceduralNoisePlayer(ProceduralNoiseType.WHITE, whiteSink, NoiseSampleGenerator(ProceduralNoiseType.WHITE, 1L))
        val pink = ProceduralNoisePlayer(ProceduralNoiseType.PINK, pinkSink, NoiseSampleGenerator(ProceduralNoiseType.PINK, 2L))
        val brown = ProceduralNoisePlayer(ProceduralNoiseType.BROWN, brownSink, NoiseSampleGenerator(ProceduralNoiseType.BROWN, 3L))
        try {
            white.setVolume(0.8f)
            pink.setVolume(0.4f)
            brown.setVolume(0.2f)
            white.start()
            pink.start()
            brown.start()

            assertTrue(whiteSink.awaitSamples(CHUNK * 3))
            assertTrue(pinkSink.awaitSamples(CHUNK * 3))
            assertTrue(brownSink.awaitSamples(CHUNK * 3))

            // Pause pink only; white and brown must keep playing undisturbed
            pink.pause()
            Thread.sleep(50L)
            pinkSink.resetCaptured()
            whiteSink.resetCaptured()
            brownSink.resetCaptured()

            assertTrue("White should continue playing", whiteSink.awaitSamples(CHUNK * 3))
            assertTrue("Brown should continue playing", brownSink.awaitSamples(CHUNK * 3))
            assertEquals("Paused pink must write zero samples", 0, pinkSink.snapshotSamples().size)
            assertTrue(white.isPlaying && white.isReady())
            assertTrue(brown.isPlaying && brown.isReady())
            assertFalse(pink.isPlaying)
            assertTrue(pink.isReady())
        } finally {
            white.release()
            pink.release()
            brown.release()
            assertTrue(whiteSink.awaitReleased())
            assertTrue(pinkSink.awaitReleased())
            assertTrue(brownSink.awaitReleased())
        }
    }

    @Test
    fun scenario10_routingMapsAllThreeNoiseIdsAndDeepFocusIncludesBrownNoise() {
        val expected = mapOf(
            "white-noise" to ProceduralNoiseType.WHITE,
            "pink-noise" to ProceduralNoiseType.PINK,
            "brown-noise" to ProceduralNoiseType.BROWN
        )
        expected.forEach { (id, type) ->
            assertEquals("ProceduralNoiseType mapping mismatch for $id", type, ProceduralNoiseType.fromSoundId(id))
            assertNotNull("AmbientCatalog.byId missing $id", AmbientCatalog.byId[id])
        }
        val deepFocus = AmbientSoundManager.defaultStarterMixes.firstOrNull { it.id == "deep_focus" }
        assertNotNull("Missing deep_focus starter mix", deepFocus)
        assertTrue(
            "deep_focus starter mix must include brown-noise",
            deepFocus!!.volumes.containsKey("brown-noise")
        )
    }

    @Test
    fun scenario11_chunkSizeAndAudioConstantsMatchPowerSavingDesign() {
        assertEquals(4_096, ProceduralNoisePlayer.CHUNK_SAMPLES)
        assertEquals(0.25f, AmbientSoundManager.DUCK_FACTOR, 0.0001f)
        assertEquals(60L * 1024L * 1024L, AmbientSoundManager.MAX_CACHE_BYTES)
        assertEquals(15L * 1024L * 1024L, AmbientSoundManager.MAX_REMOTE_FILE_BYTES)
        assertEquals(2L * 60_000L, AmbientSoundManager.IDLE_RELEASE_TIMEOUT_MS)
    }

    @Test
    fun scenario12_contentTypeValidationAndLruEviction() {
        assertTrue(AmbientSoundManager.isAllowedAudioContentType("audio/mpeg"))
        assertTrue(AmbientSoundManager.isAllowedAudioContentType("AUDIO/MPEG; charset=binary"))
        assertTrue(AmbientSoundManager.isAllowedAudioContentType("audio/wav"))
        assertTrue(AmbientSoundManager.isAllowedAudioContentType("application/octet-stream"))
        assertFalse(AmbientSoundManager.isAllowedAudioContentType("text/html; charset=utf-8"))
        assertFalse(AmbientSoundManager.isAllowedAudioContentType("text/plain"))
        assertFalse(AmbientSoundManager.isAllowedAudioContentType("application/json"))
        assertFalse(AmbientSoundManager.isAllowedAudioContentType(null))
        assertFalse(AmbientSoundManager.isAllowedAudioContentType(""))

        val tempDir = java.nio.file.Files.createTempDirectory("ambient_lru_test").toFile()
        try {
            val oldest = java.io.File(tempDir, "old.mp3").apply { writeBytes(ByteArray(40)) }
            val middle = java.io.File(tempDir, "mid.mp3").apply { writeBytes(ByteArray(40)) }
            val newest = java.io.File(tempDir, "new.mp3").apply { writeBytes(ByteArray(40)) }
            val activeTmp = java.io.File(tempDir, "dl.uuid.tmp").apply { writeBytes(ByteArray(50)) }
            oldest.setLastModified(1_000L)
            middle.setLastModified(2_000L)
            newest.setLastModified(3_000L)
            activeTmp.setLastModified(500L)

            val freed = AmbientSoundManager.evictLruCacheIfNeeded(
                dir = tempDir,
                maxBytes = 80L,
                protectedFile = oldest
            )
            assertEquals(40L, freed)
            assertTrue("Protected file must survive LRU eviction", oldest.exists())
            assertFalse("Oldest unprotected file must be evicted", middle.exists())
            assertTrue("Newest file must survive LRU eviction", newest.exists())
            assertTrue("In-flight .tmp file must not be evicted", activeTmp.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    companion object {
        private const val CHUNK = ProceduralNoisePlayer.CHUNK_SAMPLES
    }
}

package com.brainguard.app

import com.brainguard.app.pomodoro.NoiseSampleGenerator
import com.brainguard.app.pomodoro.ProceduralNoiseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class ProceduralNoiseGeneratorTest {

    @Test
    fun mapsAllThreeMoodistNoiseIds() {
        assertEquals(ProceduralNoiseType.WHITE, ProceduralNoiseType.fromSoundId("white-noise"))
        assertEquals(ProceduralNoiseType.PINK, ProceduralNoiseType.fromSoundId("pink-noise"))
        assertEquals(ProceduralNoiseType.BROWN, ProceduralNoiseType.fromSoundId("brown-noise"))
        assertNotNull(ProceduralNoiseType.fromSoundId("brown-noise"))
    }

    @Test
    fun streamsAreBoundedFiniteAndSpectrallyOrderedWithNoLoopSeam() {
        val sampleCount = 48_000 * 11 // Longer than the old 9.51s WAV loop
        val metrics = ProceduralNoiseType.entries.associateWith { type ->
            val gen = NoiseSampleGenerator(type, seed = 42L)
            var sumSq = 0.0
            var diffSq = 0.0
            var maxAbs = 0f
            var maxStep = 0f
            var prev = gen.nextSample()
            for (i in 1 until sampleCount) {
                val s = gen.nextSample()
                assertTrue("$type sample $i must be finite", s.isFinite())
                assertTrue("$type sample $i out of bounds: $s", s in -1f..1f)
                val a = abs(s)
                if (a > maxAbs) maxAbs = a
                val step = abs(s - prev)
                if (step > maxStep) maxStep = step
                sumSq += s * s
                diffSq += step * step
                prev = s
            }
            val rms = sqrt(sumSq / sampleCount)
            val diffRatio = sqrt(diffSq / (sampleCount - 1)) / rms
            Triple(rms, diffRatio, maxStep)
        }

        val (whiteRms, whiteRatio, _) = metrics.getValue(ProceduralNoiseType.WHITE)
        val (pinkRms, pinkRatio, _) = metrics.getValue(ProceduralNoiseType.PINK)
        val (brownRms, brownRatio, brownMaxStep) = metrics.getValue(ProceduralNoiseType.BROWN)

        // Balanced listening loudness without clipping
        assertTrue("White RMS unexpected: $whiteRms", whiteRms in 0.06..0.15)
        assertTrue("Pink RMS unexpected: $pinkRms", pinkRms in 0.08..0.22)
        assertTrue("Brown RMS unexpected: $brownRms", brownRms in 0.14..0.34)

        // Strict high-frequency rolloff order: brown < pink < white
        assertTrue("Expected brown ($brownRatio) < pink ($pinkRatio) < white ($whiteRatio)",
            brownRatio < pinkRatio && pinkRatio < whiteRatio)

        // Old moodist_brown_noise.wav jumped ~0.50 full-scale at 9.51s; continuous brown stays silky smooth
        assertTrue("Brown noise max sample jump too large: $brownMaxStep", brownMaxStep < 0.08f)
    }

    @Test
    fun zeroSeedStillProducesNonZeroFiniteNoise() {
        for (type in ProceduralNoiseType.entries) {
            val gen = NoiseSampleGenerator(type, seed = 0L)
            var nonZero = false
            repeat(512) {
                val s = gen.nextSample()
                assertTrue("$type sample must be finite", s.isFinite())
                assertTrue("$type sample out of range: $s", s in -1f..1f)
                if (s != 0f) nonZero = true
            }
            assertTrue("$type with seed=0 must not lock up at zero", nonZero)
        }
    }

    @Test
    fun unknownSoundIdReturnsNull() {
        assertEquals(null, ProceduralNoiseType.fromSoundId("light-rain"))
        assertEquals(null, ProceduralNoiseType.fromSoundId(""))
    }

    @Test
    fun padeSoftClipperRemainsSmoothAndBoundedOnLongStreams() {
        for (type in ProceduralNoiseType.entries) {
            val gen = NoiseSampleGenerator(type, seed = 99L)
            var peak = 0f
            repeat(200_000) {
                val s = gen.nextSample()
                assertTrue("$type sample must be finite", s.isFinite())
                assertTrue("$type sample out of range: $s", s in -1f..1f)
                val a = abs(s)
                if (a > peak) peak = a
            }
            assertTrue("$type peak should stay comfortably below hard clip 0.90f, got $peak", peak <= 0.90f)
        }
    }
}

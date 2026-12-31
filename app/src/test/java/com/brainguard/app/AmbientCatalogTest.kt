package com.brainguard.app

import com.brainguard.app.pomodoro.AmbientCatalog
import com.brainguard.app.pomodoro.ProceduralNoiseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientCatalogTest {

    @Test
    fun catalogMatchesFull84MoodistSoundsWithNoDuplicates() {
        assertEquals(8, AmbientCatalog.categories.size)
        assertEquals(
            listOf("nature", "rain", "animals", "urban", "places", "transport", "things", "noise"),
            AmbientCatalog.categories.map { it.id }
        )
        assertEquals(84, AmbientCatalog.allSounds.size)
        assertEquals(84, AmbientCatalog.allSounds.map { it.id }.toSet().size)
        assertEquals(84, AmbientCatalog.byId.size)

        // All 5 non-procedural starter mix sounds must be bundled offline
        val bundledIds = listOf(
            "light-rain",
            "cafe",
            "rain-on-window",
            "waves",
            "campfire"
        )
        bundledIds.forEach { id ->
            val item = AmbientCatalog.byId[id]
            assertNotNull("Missing starter sound $id", item)
            assertNotNull("Starter sound $id must be bundled offline", item?.bundledRawRes)
        }

        // Brown, white, and pink noise are synthesized procedurally offline with no redundant WAV resource
        listOf("white-noise", "pink-noise", "brown-noise").forEach { id ->
            val item = AmbientCatalog.byId[id]
            assertNotNull("Missing noise sound $id", item)
            assertNotNull("Noise sound $id must map to procedural generator", ProceduralNoiseType.fromSoundId(id))
            assertNull("Noise sound $id must not carry a bundled raw WAV", item?.bundledRawRes)
        }

        // All sounds have valid remote fallback URLs
        AmbientCatalog.allSounds.forEach { sound ->
            assertTrue("Expected fallback URLs for ${sound.id}", sound.candidateUrls.size >= 2)
            assertTrue("Expected public sounds path for ${sound.id}", sound.relativePath.startsWith("sounds/"))
        }
    }

    @Test
    fun maxActiveSoundsCapsAtSixWhileAllowingExistingOrRemoval() {
        assertEquals(6, com.brainguard.app.pomodoro.AmbientSoundManager.MAX_ACTIVE_SOUNDS)

        // Adding allowed below 6, rejected at 6 and above
        for (count in 0 until 6) {
            assertTrue(
                "Expected adding sound to be allowed when count=$count",
                com.brainguard.app.pomodoro.AmbientSoundManager.canAddSound(
                    selectedCount = count,
                    alreadySelected = false
                )
            )
        }
        assertEquals(
            false,
            com.brainguard.app.pomodoro.AmbientSoundManager.canAddSound(
                selectedCount = 6,
                alreadySelected = false
            )
        )
        assertEquals(
            false,
            com.brainguard.app.pomodoro.AmbientSoundManager.canAddSound(
                selectedCount = 8,
                alreadySelected = false
            )
        )

        // Re-selecting or toggling off an already active sound remains allowed at 6/6
        assertTrue(
            com.brainguard.app.pomodoro.AmbientSoundManager.canAddSound(
                selectedCount = 6,
                alreadySelected = true
            )
        )
        // After removing 1 active sound (6 -> 5), adding a new sound is allowed again
        assertTrue(
            com.brainguard.app.pomodoro.AmbientSoundManager.canAddSound(
                selectedCount = 5,
                alreadySelected = false
            )
        )
    }

    @Test
    fun capSoundVolumesPreservesSmallMixesAndCapsLargeMixesAtSix() {
        val small = linkedMapOf("brown-noise" to 0.5f, "light-rain" to 0.35f)
        assertEquals(small, com.brainguard.app.pomodoro.AmbientSoundManager.capSoundVolumes(small))

        val exactSix = linkedMapOf(
            "s1" to 0.1f,
            "s2" to 0.2f,
            "s3" to 0.3f,
            "s4" to 0.4f,
            "s5" to 0.5f,
            "s6" to 0.6f
        )
        assertEquals(exactSix, com.brainguard.app.pomodoro.AmbientSoundManager.capSoundVolumes(exactSix))

        val overCap = linkedMapOf(
            "s1" to 0.1f,
            "s2" to 0.2f,
            "s3" to 0.3f,
            "s4" to 0.4f,
            "s5" to 0.5f,
            "s6" to 0.6f,
            "s7" to 0.7f,
            "s8" to 0.8f
        )
        val capped = com.brainguard.app.pomodoro.AmbientSoundManager.capSoundVolumes(overCap)
        assertEquals(6, capped.size)
        assertEquals(listOf("s1", "s2", "s3", "s4", "s5", "s6"), capped.keys.toList())
        assertEquals(0.6f, capped["s6"]!!, 0.0001f)
    }
}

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
}

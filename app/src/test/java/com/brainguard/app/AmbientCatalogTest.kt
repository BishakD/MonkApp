package com.brainguard.app

import com.brainguard.app.pomodoro.AmbientCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

        // All 6 starter mix sounds must be bundled offline
        val bundledIds = listOf(
            "brown-noise",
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

        // All sounds have valid remote fallback URLs
        AmbientCatalog.allSounds.forEach { sound ->
            assertTrue("Expected fallback URLs for ${sound.id}", sound.candidateUrls.size >= 2)
            assertTrue("Expected public sounds path for ${sound.id}", sound.relativePath.startsWith("sounds/"))
        }
    }
}

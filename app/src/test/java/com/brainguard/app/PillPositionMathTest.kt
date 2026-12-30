package com.brainguard.app

import com.brainguard.app.data.OverlayBounds
import com.brainguard.app.data.PillPositionMath
import org.junit.Assert.assertEquals
import org.junit.Test

class PillPositionMathTest {

    private val portraitPhoneBounds = PillPositionMath.computeUsableBounds(
        screenWidth = 1080,
        screenHeight = 2400,
        insetLeft = 0,
        insetTop = 120,
        insetRight = 0,
        insetBottom = 96,
        pillWidth = 120,
        pillHeight = 100,
        edgeMarginPx = 20
    )

    @Test
    fun `computeUsableBounds accounts for cutouts, system bars, and margins`() {
        assertEquals(OverlayBounds(minX = 20, maxX = 940, minY = 140, maxY = 2184), portraitPhoneBounds)
        assertEquals(920, portraitPhoneBounds.spanX)
        assertEquals(2044, portraitPhoneBounds.spanY)

        // Landscape phone with left display cutout and gesture nav bar
        val landscape = PillPositionMath.computeUsableBounds(
            screenWidth = 2400,
            screenHeight = 1080,
            insetLeft = 110,
            insetTop = 64,
            insetRight = 0,
            insetBottom = 60,
            pillWidth = 120,
            pillHeight = 100,
            edgeMarginPx = 16
        )
        assertEquals(OverlayBounds(minX = 126, maxX = 2264, minY = 80, maxY = 904), landscape)
    }

    @Test
    fun `computeUsableBounds never produces inverted bounds on tiny displays`() {
        val tiny = PillPositionMath.computeUsableBounds(
            screenWidth = 80,
            screenHeight = 80,
            insetLeft = 40,
            insetTop = 40,
            insetRight = 40,
            insetBottom = 40,
            pillWidth = 120,
            pillHeight = 100,
            edgeMarginPx = 16
        )
        assertEquals(tiny.minX, tiny.maxX)
        assertEquals(tiny.minY, tiny.maxY)
        assertEquals(0, tiny.spanX)
        assertEquals(0, tiny.spanY)
    }

    @Test
    fun `pixelsToRatios and ratiosToPixels round-trip and clamp out-of-bounds values`() {
        val (rx, ry) = PillPositionMath.pixelsToRatios(480, 1162, portraitPhoneBounds)
        assertEquals(0.5f, rx, 0.001f)
        assertEquals(0.5f, ry, 0.001f)

        val (px, py) = PillPositionMath.ratiosToPixels(rx, ry, portraitPhoneBounds)
        assertEquals(480, px)
        assertEquals(1162, py)

        // Out-of-bounds pixels clamp cleanly to 0f..1f
        assertEquals(0f to 0f, PillPositionMath.pixelsToRatios(-500, -100, portraitPhoneBounds))
        assertEquals(1f to 1f, PillPositionMath.pixelsToRatios(9999, 9999, portraitPhoneBounds))

        // Out-of-bounds and non-finite ratios clamp safely into usable bounds
        assertEquals(
            portraitPhoneBounds.minX to portraitPhoneBounds.maxY,
            PillPositionMath.ratiosToPixels(-2f, 3.5f, portraitPhoneBounds)
        )
        assertEquals(0.5f, PillPositionMath.clampRatio(Float.NaN), 0f)
        assertEquals(1f, PillPositionMath.clampRatio(Float.POSITIVE_INFINITY), 0f)
        assertEquals(0f, PillPositionMath.clampRatio(Float.NEGATIVE_INFINITY), 0f)
    }

    @Test
    fun `resolveRatios migrates legacy pixel coordinates once and never treats them as ratios`() {
        val (rx, ry) = PillPositionMath.resolveRatios(
            xRatio = null,
            yRatio = null,
            legacyX = 940,
            legacyY = 651,
            bounds = portraitPhoneBounds
        )
        assertEquals(1f, rx, 0.001f)
        assertEquals(0.25f, ry, 0.001f)

        // Oversized legacy pixels from a larger screen/tablet clamp to 1f
        val (clampedRx, clampedRy) = PillPositionMath.resolveRatios(
            xRatio = null,
            yRatio = null,
            legacyX = 1800,
            legacyY = 3000,
            bounds = portraitPhoneBounds
        )
        assertEquals(1f, clampedRx, 0f)
        assertEquals(1f, clampedRy, 0f)
    }

    @Test
    fun `resolveRatios falls back to safe default edge ratios when unset or never dragged`() {
        val (rx, ry) = PillPositionMath.resolveRatios(
            xRatio = null,
            yRatio = null,
            legacyX = 0,
            legacyY = 220,
            bounds = portraitPhoneBounds,
            defaultYRatio = 0.05f
        )
        assertEquals(PillPositionMath.DEFAULT_X_RATIO, rx, 0f)
        assertEquals(0.05f, ry, 0f)

        // Saved X with unset Y keeps migrated X and safe default Y
        val (partialX, partialY) = PillPositionMath.resolveRatios(
            xRatio = null,
            yRatio = null,
            legacyX = 480,
            legacyY = 0,
            bounds = portraitPhoneBounds,
            defaultYRatio = 0.08f
        )
        assertEquals(0.5f, partialX, 0.001f)
        assertEquals(0.08f, partialY, 0f)
    }

    @Test
    fun `resolveRatios prefers saved finite ratios over legacy pixels and ignores NaN`() {
        val (rx, ry) = PillPositionMath.resolveRatios(
            xRatio = 0.25f,
            yRatio = 0.75f,
            legacyX = 999,
            legacyY = 123,
            bounds = portraitPhoneBounds
        )
        assertEquals(0.25f, rx, 0f)
        assertEquals(0.75f, ry, 0f)

        // Non-finite ratio falls back safely to legacy migration
        val (fallbackRx, fallbackRy) = PillPositionMath.resolveRatios(
            xRatio = Float.NaN,
            yRatio = 0.6f,
            legacyX = 480,
            legacyY = 500,
            bounds = portraitPhoneBounds
        )
        assertEquals(0.5f, fallbackRx, 0.001f)
        assertEquals(0.6f, fallbackRy, 0f)
    }

    @Test
    fun `rotation preserves relative position inside cutout-safe bounds`() {
        val (savedRx, savedRy) = PillPositionMath.pixelsToRatios(
            x = portraitPhoneBounds.maxX,
            y = portraitPhoneBounds.minY + portraitPhoneBounds.spanY / 2,
            bounds = portraitPhoneBounds
        )

        val landscapeBounds = PillPositionMath.computeUsableBounds(
            screenWidth = 2400,
            screenHeight = 1080,
            insetLeft = 110,
            insetTop = 64,
            insetRight = 0,
            insetBottom = 60,
            pillWidth = 120,
            pillHeight = 100,
            edgeMarginPx = 20
        )
        val (lx, ly) = PillPositionMath.ratiosToPixels(savedRx, savedRy, landscapeBounds)
        assertEquals(landscapeBounds.maxX, lx)
        assertEquals((landscapeBounds.minY + landscapeBounds.spanY / 2).toDouble(), ly.toDouble(), 1.0)
    }
}

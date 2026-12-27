package com.brainguard.app

import com.brainguard.app.service.DetectionConfidence
import com.brainguard.app.service.ReelDetector
import com.brainguard.app.service.ReelSnapshot
import com.brainguard.app.service.ReelViewTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelViewTrackerTest {

    private fun snap(
        vararg tokens: String,
        hash: String? = null,
        index: Int? = null,
        inViewer: Boolean = true,
        isSettled: Boolean = true,
        coverage: Float = 1f,
        fromPager: Boolean = index != null
    ) = ReelSnapshot(
        inViewer = inViewer,
        fingerprintHash = hash,
        pagerIndex = index,
        tokens = tokens.toSet(),
        confidence = if (inViewer) DetectionConfidence.HIGH else DetectionConfidence.NONE,
        isSettled = isSettled,
        pagerCoverage = coverage,
        pagerIndexFromPager = fromPager
    )

    private fun midSwipe(coverage: Float = 0.52f) = ReelSnapshot(
        inViewer = true,
        fingerprintHash = null,
        pagerIndex = null,
        tokens = emptySet(),
        confidence = DetectionConfidence.HIGH,
        isSettled = false,
        pagerCoverage = coverage
    )

    @Test
    fun reelCountsOnceOnlyAfterFullExposureDwell() {
        val tracker = ReelViewTracker(dwellMillis = 120L, flushExposedMillis = 60L)
        val reel1 = snap("@aternos", "art", "creeper", "minecraft", index = 0)

        assertEquals(0, tracker.onSnapshot("instagram", reel1, 0, nowMillis = 1000L))
        assertNull(tracker.onDwellTick(1080L)) // only 80ms elapsed
        assertEquals("instagram", tracker.onDwellTick(1120L)) // 120ms fully exposed -> +1!
        assertNull(tracker.onDwellTick(2000L)) // never double counts!
    }

    @Test
    fun halfSwipeAndBounceBackNeverCounts() {
        val tracker = ReelViewTracker(dwellMillis = 120L, flushExposedMillis = 60L)
        val reel1 = snap("@creator1", "first", "video", index = 0)

        assertEquals(0, tracker.onSnapshot("instagram", reel1, 0, nowMillis = 0L))
        assertEquals("instagram", tracker.onDwellTick(120L))

        // User drags 45% up (two reels split screen) -> midSwipe ignored!
        assertEquals(0, tracker.onSnapshot("instagram", midSwipe(0.55f), null, nowMillis = 500L))
        assertNull(tracker.onDwellTick(900L))
        assertEquals(0, tracker.onSnapshot("instagram", midSwipe(0.62f), null, nowMillis = 950L))

        // User releases and bounces right back to reel1 -> ZERO added!
        assertEquals(0, tracker.onSnapshot("instagram", reel1, 0, nowMillis = 1100L))
        assertNull(tracker.onDwellTick(1500L))
    }

    @Test
    fun briefAccidentalFlickerBeforeBounceBackNeverCounts() {
        val tracker = ReelViewTracker(dwellMillis = 120L, flushExposedMillis = 60L)
        val reel1 = snap("@creator1", "first", "video", index = 0)
        val reel2 = snap("@creator2", "second", "video", index = 1)

        assertEquals(0, tracker.onSnapshot("instagram", reel1, 0, nowMillis = 0L))
        assertEquals("instagram", tracker.onDwellTick(120L))

        // reel2 briefly flickers for 30ms then user bounces straight back to reel1
        assertEquals(0, tracker.onSnapshot("instagram", reel2, 1, nowMillis = 500L))
        assertEquals(0, tracker.onSnapshot("instagram", reel1, 0, nowMillis = 530L))
        assertNull(tracker.onDwellTick(900L))
    }

    @Test
    fun fastThreeReelSwipeCatchesEveryExposedReel() {
        val tracker = ReelViewTracker(dwellMillis = 120L, flushExposedMillis = 60L, historySize = 60)
        val reel1 = snap("@creator1", "one", "cat", index = 1)
        val reel2 = snap("@creator2", "two", "dog", index = 2)
        val reel3 = snap("@creator3", "three", "car", index = 3)
        val reel4 = snap("@creator4", "four", "cook", index = 4)

        var total = 0
        // Settle on reel1
        total += tracker.onSnapshot("instagram", reel1, 1, nowMillis = 0L)
        if (tracker.onDwellTick(120L) != null) total++
        assertEquals(1, total)

        // Fast swipe: reel2 exposed 80ms -> midSwipe -> reel3 exposed 90ms -> midSwipe -> reel4 stays!
        total += tracker.onSnapshot("instagram", midSwipe(0.50f), null, nowMillis = 300L)
        total += tracker.onSnapshot("instagram", reel2, 2, nowMillis = 380L)
        total += tracker.onSnapshot("instagram", midSwipe(0.48f), null, nowMillis = 460L)
        // reel3 settles 130ms after reel2 started (reel2 was exposed >= 60ms) -> flushes reel2!
        total += tracker.onSnapshot("instagram", reel3, 3, nowMillis = 510L)
        assertEquals(2, total)

        total += tracker.onSnapshot("instagram", midSwipe(0.51f), null, nowMillis = 600L)
        // reel4 settles 130ms after reel3 started -> flushes reel3!
        total += tracker.onSnapshot("instagram", reel4, 4, nowMillis = 640L)
        assertEquals(3, total)

        // User stops watching reel4 -> commits after 120ms!
        if (tracker.onDwellTick(760L) != null) total++
        assertEquals(4, total)

        // Rewatching reel1 afterwards adds 0!
        total += tracker.onSnapshot("instagram", reel1, 1, nowMillis = 1500L)
        if (tracker.onDwellTick(2000L) != null) total++
        assertEquals(4, total)
    }

    @Test
    fun captionExpansionAndVolatileCountersDoNotDoubleCount() {
        val tracker = ReelViewTracker(dwellMillis = 120L, flushExposedMillis = 60L)
        val base = snap("@toletol", "santa", "cat", "scarf", index = 2)
        val expanded = snap("@toletol", "santa", "cat", "scarf", "hollyland", "winter", index = 2)

        assertEquals(0, tracker.onSnapshot("instagram", base, 2, nowMillis = 0L))
        assertEquals("instagram", tracker.onDwellTick(140L))
        assertEquals(0, tracker.onSnapshot("instagram", expanded, 2, nowMillis = 1500L))
        assertNull(tracker.onDwellTick(3000L))
    }

    @Test
    fun scrollingBackToRewatchDoesNotRecount() {
        val tracker = ReelViewTracker(dwellMillis = 120L, flushExposedMillis = 60L, historySize = 60)
        val reelA = snap("@doobiepaint", "walter", "white", "husband", index = 5)
        val reelB = snap("@watchmeme", "children", "trade", "watch", index = 6)

        assertEquals(0, tracker.onSnapshot("instagram", reelA, 5, 0L))
        assertEquals("instagram", tracker.onDwellTick(120L))

        assertEquals(0, tracker.onSnapshot("instagram", reelB, 6, 1000L))
        assertEquals("instagram", tracker.onDwellTick(1120L))

        assertEquals(0, tracker.onSnapshot("instagram", reelA, 5, 2500L))
        assertNull(tracker.onDwellTick(3000L))
    }

    @Test
    fun blankLoadingFrameIsIgnored() {
        val tracker = ReelViewTracker(dwellMillis = 120L, flushExposedMillis = 60L)
        val blank = ReelSnapshot(inViewer = true, fingerprintHash = null, pagerIndex = null, tokens = emptySet())
        assertEquals(0, tracker.onSnapshot("instagram", blank, null, 0L))
        assertNull(tracker.onDwellTick(2000L))
    }

    @Test
    fun commentScrollWithSameCaptionDoesNotRecount() {
        val tracker = ReelViewTracker(dwellMillis = 120L, flushExposedMillis = 60L)
        val reel = snap("@creatorA", "minecraft", "creeper", "tutorial", index = 0)
        assertEquals(0, tracker.onSnapshot("instagram", reel, 0, nowMillis = 0L))
        assertEquals("instagram", tracker.onDwellTick(120L))

        val sameCaptionDiffIdx = snap("@creatorA", "minecraft", "creeper", "tutorial", index = 4)
        assertEquals(0, tracker.onSnapshot("instagram", sameCaptionDiffIdx, 4, nowMillis = 500L))
        assertNull(tracker.onDwellTick(900L))
    }

    @Test
    fun stableTokenExtractorStripsVolatileCountsAndCarousels() {
        val tokens = ReelDetector.extractStableTokens(
            listOf("53K", "1,035", "1/3", "0:12", "Like", "Comments", "@terrariaonly", "Leave my house")
        )
        assertFalse("like" in tokens)
        assertFalse("53k" in tokens)
        assertTrue("@terrariaonly" in tokens)
        assertTrue("leave" in tokens)
        assertTrue("house" in tokens)
    }

    @Test
    fun youtubeTrackerCountsFirstFourShortsEvenWithHeavySharedChrome() {
        val ytTracker = ReelViewTracker(
            dwellMillis = 100L,
            flushExposedMillis = 45L,
            historySize = 60,
            sameReelOverlapThreshold = 0.72,
            distinctIndexOverlapThreshold = 0.95,
            distinctTrustedIndexOverlapThreshold = 0.96,
            allowShortTitleDistinctIndex = true
        )
        // Simulate 4 Shorts sharing 5 boilerplate words + 1 unique title/creator token each (83% overlap!)
        val s1 = snap("shared1", "shared2", "shared3", "shared4", "shared5", "short_one", index = 0)
        val s2 = snap("shared1", "shared2", "shared3", "shared4", "shared5", "short_two", index = 1)
        val s3 = snap("shared1", "shared2", "shared3", "shared4", "shared5", "short_three", index = 2)
        val s4 = snap("shared1", "shared2", "shared3", "shared4", "shared5", "short_four", index = 3)

        var total = 0
        total += ytTracker.onSnapshot("youtube", s1, 0, 0L)
        if (ytTracker.onDwellTick(110L) != null) total++
        assertEquals(1, total)

        total += ytTracker.onSnapshot("youtube", s2, 1, 500L)
        if (ytTracker.onDwellTick(610L) != null) total++
        assertEquals(2, total)

        total += ytTracker.onSnapshot("youtube", s3, 2, 1000L)
        if (ytTracker.onDwellTick(1110L) != null) total++
        assertEquals(3, total)

        total += ytTracker.onSnapshot("youtube", s4, 3, 1500L)
        if (ytTracker.onDwellTick(1610L) != null) total++
        assertEquals(4, total)

        // Going back to Short #2 still adds 0!
        total += ytTracker.onSnapshot("youtube", s2, 1, 2200L)
        if (ytTracker.onDwellTick(2400L) != null) total++
        assertEquals(4, total)
    }

    @Test
    fun excludedInstagramAdNeverCountsAndPreservesHistoryAndFastSwipeFlush() {
        val tracker = ReelViewTracker(dwellMillis = 120L, flushExposedMillis = 60L, historySize = 60)
        val reel1 = snap("@creator1", "first", "video", index = 0)
        val reel2 = snap("@creator2", "second", "video", index = 1)
        val excludedAd = ReelSnapshot(
            inViewer = true,
            fingerprintHash = null,
            pagerIndex = null,
            tokens = emptySet(),
            confidence = DetectionConfidence.HIGH,
            isSettled = true,
            pagerCoverage = 1f,
            isExcludedItem = true
        )
        val reel3 = snap("@creator3", "third", "video", index = 3)

        var total = 0
        // Watch reel1 -> +1
        total += tracker.onSnapshot("instagram", reel1, 0, 0L)
        if (tracker.onDwellTick(120L) != null) total++
        assertEquals(1, total)

        // Sit on Sponsored Ad -> +0 (even after dwell tick)
        total += tracker.onSnapshot("instagram", excludedAd, 1, 500L)
        assertNull(tracker.onDwellTick(900L))
        assertEquals(1, total)

        // Bounce back to reel1 -> still +0 (history preserved!)
        total += tracker.onSnapshot("instagram", reel1, 0, 1200L)
        assertNull(tracker.onDwellTick(1600L))
        assertEquals(1, total)

        // Fast swipe: reel2 exposed 80ms -> straight into excluded follow-suggestion card -> reel2 flushes (+1), card is 0!
        total += tracker.onSnapshot("instagram", reel2, 2, 2000L)
        total += tracker.onSnapshot("instagram", excludedAd, 3, 2080L)
        assertNull(tracker.onDwellTick(2400L))
        assertEquals(2, total)

        // Swipe onward to real reel3 -> +1 (total 3, zero ads counted)
        total += tracker.onSnapshot("instagram", reel3, 4, 2600L)
        if (tracker.onDwellTick(2720L) != null) total++
        assertEquals(3, total)
    }

    @Test
    fun youtubeMorpheSingleShortUpdatesAndBackNavigationNeverDoubleCount() {
        val ytTracker = ReelViewTracker(
            dwellMillis = 260L,
            flushExposedMillis = 120L,
            historySize = 80,
            sameReelOverlapThreshold = 0.55,
            distinctIndexOverlapThreshold = 0.86,
            distinctTrustedIndexOverlapThreshold = 0.87,
            allowShortTitleDistinctIndex = true
        )
        // Exact production tuning: short #1 loads partial tokens, gets Litho/Morphe additions
        // and a bogus index jump, then user taps Profile (viewer closed) and presses Back -> MUST stay 1!
        val s1Initial = snap("@catstudio", "tabby", "sleeping", "sunny", "window", "cozy", "afternoon", "purr", "nap", index = 0)
        val s1AfterMorpheUpdate = snap("@catstudio", "tabby", "sleeping", "sunny", "window", "cozy", "afternoon", "purr", "extra", index = 1)
        val s1TransientFlicker = snap("loading", "preview", index = null)
        val s2 = snap("shared1", "shared2", "shared3", "shared4", "shared5", "distinct_second", index = 2)
        val s3 = snap("shared1", "shared2", "shared3", "shared4", "shared5", "distinct_third", index = 3)

        var total = 0
        // Short #1 settles -> +1
        total += ytTracker.onSnapshot("youtube", s1Initial, 0, 0L)
        assertNull(ytTracker.onDwellTick(150L)) // too early (< 260ms)
        if (ytTracker.onDwellTick(280L) != null) total++
        assertEquals(1, total)

        // Litho/Morphe updates 1 token + spurious index jump (8/9 = 0.889 >= 0.88) -> MUST NOT double-count!
        total += ytTracker.onSnapshot("youtube", s1AfterMorpheUpdate, 1, 600L)
        if (ytTracker.onDwellTick(950L) != null) total++
        assertEquals(1, total)

        // Brief 70ms transition flicker (< 120ms flush) before closing to Profile -> MUST NOT count!
        total += ytTracker.onSnapshot("youtube", s1TransientFlicker, null, 1200L)
        ytTracker.onViewerClosed()
        assertNull(ytTracker.onDwellTick(1600L))
        assertEquals(1, total)

        // User taps Back from Profile onto the exact same Short #1 -> STILL 1!
        total += ytTracker.onSnapshot("youtube", s1Initial, 0, 1800L)
        if (ytTracker.onDwellTick(2200L) != null) total++
        assertEquals(1, total)

        // Swiping to genuinely distinct Shorts with heavy shared chrome (5/6 = 0.833 < 0.88) still counts!
        total += ytTracker.onSnapshot("youtube", s2, 2, 2500L)
        if (ytTracker.onDwellTick(2800L) != null) total++
        total += ytTracker.onSnapshot("youtube", s3, 3, 3100L)
        if (ytTracker.onDwellTick(3400L) != null) total++
        assertEquals(3, total)
    }
}

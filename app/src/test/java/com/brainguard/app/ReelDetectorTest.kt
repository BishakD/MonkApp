package com.brainguard.app

import com.brainguard.app.service.ReelDetector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelDetectorTest {

    @Test
    fun instagramStoriesClassesAndIdsAreExcluded() {
        assertTrue(ReelDetector.isInstagramStoryClass("com.instagram.reels.viewer.reelviewerfragment"))
        assertTrue(ReelDetector.isInstagramStoryClass("com.instagram.stories.storyvieweractivity"))
        assertTrue(ReelDetector.isInstagramStoryClass("com.instagram.stories.storiesviewerfragment"))
        assertTrue(ReelDetector.isInstagramStoryClass("com.instagram.modal.reelviewactivity"))
        assertTrue(ReelDetector.isInstagramStoryClass("com.instagram.reels.highlightviewerfragment"))
        assertFalse(ReelDetector.isInstagramStoryClass("com.instagram.clips.viewer.clipsviewerfragment"))

        assertTrue(ReelDetector.isInstagramStoryViewId("com.instagram.android:id/reel_viewer_root"))
        assertTrue(ReelDetector.isInstagramStoryViewId("com.instagram.android:id/reel_viewer_media_container"))
        assertTrue(ReelDetector.isInstagramStoryViewId("com.instagram.android:id/reel_progress_bar"))
        assertTrue(ReelDetector.isInstagramStoryViewId("com.instagram.android:id/reel_item_toolbar"))
        assertTrue(ReelDetector.isInstagramStoryViewId("com.instagram.android:id/segmented_progress_bar"))
        assertTrue(ReelDetector.isInstagramStoryViewId("com.instagram.android:id/story_viewer_root"))
        assertTrue(ReelDetector.isInstagramStoryViewId("com.instagram.android:id/message_composer"))
        assertFalse(ReelDetector.isInstagramReelsViewerId("com.instagram.android:id/reel_viewer_root"))
    }

    @Test
    fun instagramStoryUiCuesCatchObfuscatedStoriesWithoutMatchingReels() {
        // Bottom "Send message" EditText / hintText
        assertTrue(
            ReelDetector.isInstagramStoryUiCue(
                textLower = "",
                descLower = "",
                hintLower = "send message",
                isEditText = true,
                isProgressLike = false,
                topPx = 2000,
                bottomPx = 2120,
                widthPx = 700,
                heightPx = 120,
                screenHeightPx = 2400,
                screenWidthPx = 1080
            )
        )
        // Top segmented horizontal progress bar
        assertTrue(
            ReelDetector.isInstagramStoryUiCue(
                textLower = "",
                descLower = "",
                hintLower = "",
                isEditText = false,
                isProgressLike = true,
                topPx = 90,
                bottomPx = 110,
                widthPx = 980,
                heightPx = 20,
                screenHeightPx = 2400,
                screenWidthPx = 1080
            )
        )
        // Bottom "Reply to alice"
        assertTrue(
            ReelDetector.isInstagramStoryUiCue(
                textLower = "reply to alice",
                descLower = "",
                hintLower = "",
                isEditText = false,
                isProgressLike = false,
                topPx = 2100,
                bottomPx = 2200,
                widthPx = 600,
                heightPx = 100,
                screenHeightPx = 2400,
                screenWidthPx = 1080
            )
        )
        // Real Reels bottom progress scrubber & DM share icon must NOT be blocked
        assertFalse(
            ReelDetector.isInstagramStoryUiCue(
                textLower = "",
                descLower = "",
                hintLower = "",
                isEditText = false,
                isProgressLike = true,
                topPx = 2280,
                bottomPx = 2300,
                widthPx = 1000,
                heightPx = 20,
                screenHeightPx = 2400,
                screenWidthPx = 1080
            )
        )
        assertFalse(
            ReelDetector.isInstagramStoryUiCue(
                textLower = "",
                descLower = "send reel",
                hintLower = "",
                isEditText = false,
                isProgressLike = false,
                topPx = 1850,
                bottomPx = 1950,
                widthPx = 100,
                heightPx = 100,
                screenHeightPx = 2400,
                screenWidthPx = 1080
            )
        )
    }

    @Test
    fun instagramReelsViewerIdsStillMatch() {
        assertTrue(ReelDetector.isInstagramReelsViewerId("com.instagram.android:id/clips_viewer_view_pager"))
        assertTrue(ReelDetector.isInstagramReelsViewerId("com.instagram.android:id/clips_viewer_pager"))
        assertTrue(ReelDetector.isInstagramReelsViewerId("com.instagram.android:id/clips_viewer_video_layout"))
        assertTrue(ReelDetector.isInstagramReelsViewerId("com.instagram.android:id/clips_viewer_media_info"))
    }

    @Test
    fun youtubeShortsDecisionCatchesFirstShortAndRejectsHomeAndWatchPage() {
        // Shorts tab selected -> counts immediately (even on Short #1 without container IDs!)
        assertTrue(
            ReelDetector.shouldCountAsYouTubeShort(
                isStandardWatchPage = false,
                hasStrongShortsContainer = false,
                selectedShortsTab = true,
                selectedNonShortsTab = false,
                hasShortsChromeId = false,
                rightRailActionCount = 0,
                foundFullScreenPager = false,
                classHintMatch = false
            )
        )
        // Right vertical action rail + full-screen pager (Litho stripped IDs)
        assertTrue(
            ReelDetector.shouldCountAsYouTubeShort(
                isStandardWatchPage = false,
                hasStrongShortsContainer = false,
                selectedShortsTab = false,
                selectedNonShortsTab = false,
                hasShortsChromeId = false,
                rightRailActionCount = 4,
                foundFullScreenPager = true,
                classHintMatch = false
            )
        )
        // Home feed with inline Shorts shelf -> rejected!
        assertFalse(
            ReelDetector.shouldCountAsYouTubeShort(
                isStandardWatchPage = false,
                hasStrongShortsContainer = false,
                selectedShortsTab = false,
                selectedNonShortsTab = true,
                hasShortsChromeId = false,
                rightRailActionCount = 2,
                foundFullScreenPager = true,
                classHintMatch = false
            )
        )
        // Standard 16:9 watch page -> rejected even if chrome words appear!
        assertFalse(
            ReelDetector.shouldCountAsYouTubeShort(
                isStandardWatchPage = true,
                hasStrongShortsContainer = false,
                selectedShortsTab = false,
                selectedNonShortsTab = false,
                hasShortsChromeId = true,
                rightRailActionCount = 4,
                foundFullScreenPager = true,
                classHintMatch = false
            )
        )
    }

    @Test
    fun youtubeStableTokensStripBoilerplateButKeepCreatorAndTitle() {
        val tokens = ReelDetector.extractYouTubeStableTokens(
            listOf(
                "Like this video along with 123,456 other people",
                "1.5M views",
                "Remix this Short",
                "Subscribe to @MKBHD",
                "Go to channel MKBHD",
                "Crazy folding phone test"
            )
        )
        assertFalse("like" in tokens)
        assertFalse("people" in tokens)
        assertFalse("remix" in tokens)
        assertFalse("subscribe" in tokens)
        assertTrue("@mkbhd" in tokens)
        assertTrue("mkbhd" in tokens)
        assertTrue("crazy" in tokens)
        assertTrue("folding" in tokens)
        assertTrue("phone" in tokens)
    }
}

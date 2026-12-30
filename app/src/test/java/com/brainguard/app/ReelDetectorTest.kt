package com.brainguard.app

import com.brainguard.app.service.ReelDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun instagramAdViewIdsMatchAdsWithoutFalsePositives() {
        assertTrue(ReelDetector.isInstagramAdViewId("com.instagram.android:id/clips_ad_cta_button"))
        assertTrue(ReelDetector.isInstagramAdViewId("com.instagram.android:id/clips_sponsored_label"))
        assertTrue(ReelDetector.isInstagramAdViewId("com.instagram.android:id/sponsored_label"))
        assertTrue(ReelDetector.isInstagramAdViewId("com.instagram.android:id/row_clips_ad_badge"))
        assertTrue(ReelDetector.isInstagramAdViewId("com.instagram.android:id/clips_viewer_ad_container"))

        // Substrings containing "ad_" must never falsely match
        assertFalse(ReelDetector.isInstagramAdViewId("com.instagram.android:id/load_more_button"))
        assertFalse(ReelDetector.isInstagramAdViewId("com.instagram.android:id/thread_header"))
        assertFalse(ReelDetector.isInstagramAdViewId("com.instagram.android:id/download_button"))
        assertFalse(ReelDetector.isInstagramAdViewId("com.instagram.android:id/shadow_overlay"))
        assertFalse(ReelDetector.isInstagramAdViewId("com.instagram.android:id/clips_author_username"))
    }

    @Test
    fun instagramSponsoredLabelsAndAdCtasExcludeAdsOnly() {
        assertTrue(ReelDetector.isInstagramSponsoredLabel("sponsored", "", "com.instagram.android:id/meta"))
        assertTrue(ReelDetector.isInstagramSponsoredLabel("", "nike, sponsored", "com.instagram.android:id/header"))
        assertTrue(ReelDetector.isInstagramSponsoredLabel("@brand · sponsored", "", ""))
        assertTrue(ReelDetector.isInstagramSponsoredLabel("sponsored • view shop", "", ""))
        assertTrue(ReelDetector.isInstagramSponsoredLabel("why you're seeing this ad", "", ""))

        // Organic captions, disclaimers, and Paid partnership creator reels must still count
        assertFalse(ReelDetector.isInstagramSponsoredLabel("sponsored", "", "com.instagram.android:id/clips_caption"))
        assertFalse(ReelDetector.isInstagramSponsoredLabel("not sponsored, honest review", "", ""))
        assertFalse(ReelDetector.isInstagramSponsoredLabel("this isn't sponsored", "", ""))
        assertFalse(ReelDetector.isInstagramSponsoredLabel("sponsored by my mom", "", ""))
        assertFalse(ReelDetector.isInstagramSponsoredLabel("paid partnership with nike", "", ""))

        // Wide/clickable lower-half Ad CTA button
        assertTrue(
            ReelDetector.isInstagramAdCtaCue(
                textLower = "shop now",
                descLower = "",
                viewIdLower = "",
                isButtonLike = true,
                topPx = 1820,
                bottomPx = 1940,
                widthPx = 920,
                screenHeightPx = 2400,
                screenWidthPx = 1080
            )
        )
        assertTrue(
            ReelDetector.isInstagramAdCtaCue(
                textLower = "",
                descLower = "learn more, button",
                viewIdLower = "",
                isButtonLike = false,
                topPx = 1800,
                bottomPx = 1920,
                widthPx = 880,
                screenHeightPx = 2400,
                screenWidthPx = 1080
            )
        )
        // Non-button short caption text or organic actions must not match
        assertFalse(
            ReelDetector.isInstagramAdCtaCue(
                textLower = "shop now",
                descLower = "",
                viewIdLower = "com.instagram.android:id/clips_caption",
                isButtonLike = true,
                topPx = 1820,
                bottomPx = 1940,
                widthPx = 920,
                screenHeightPx = 2400,
                screenWidthPx = 1080
            )
        )
        assertFalse(
            ReelDetector.isInstagramAdCtaCue(
                textLower = "shop now",
                descLower = "",
                viewIdLower = "",
                isButtonLike = false,
                topPx = 1820,
                bottomPx = 1940,
                widthPx = 200,
                screenHeightPx = 2400,
                screenWidthPx = 1080
            )
        )
        assertFalse(
            ReelDetector.isInstagramAdCtaCue(
                textLower = "follow",
                descLower = "",
                viewIdLower = "",
                isButtonLike = true,
                topPx = 1820,
                bottomPx = 1940,
                widthPx = 300,
                screenHeightPx = 2400,
                screenWidthPx = 1080
            )
        )
    }

    @Test
    fun instagramFollowSuggestionCardsExcludedWhileRecommendedOrganicReelsCount() {
        assertTrue(ReelDetector.isInstagramSuggestionViewId("com.instagram.android:id/clips_netego_container"))
        assertTrue(ReelDetector.isInstagramSuggestionViewId("com.instagram.android:id/suggested_users_card"))
        assertTrue(ReelDetector.isInstagramSuggestionHeader("people you may know"))
        assertTrue(ReelDetector.isInstagramSuggestionHeader("discover people"))
        assertTrue(ReelDetector.isInstagramFollowButtonCue("follow", "", ""))
        assertTrue(ReelDetector.isInstagramFollowButtonCue("", "follow alice_dev", ""))
        assertFalse(ReelDetector.isInstagramFollowButtonCue("follow me", "", ""))

        // Sponsored reel with full Like/Comment/Share UFI -> EXCLUDED
        assertTrue(
            ReelDetector.shouldExcludeInstagramPage(
                hasAdViewId = false,
                hasSponsoredLabel = true,
                hasAdCta = true,
                hasSuggestionViewId = false,
                hasSuggestionStrongHeader = false,
                hasSuggestedForYouCue = false,
                hasSeeAllCue = false,
                hasFollowSuggestionContext = false,
                distinctFollowButtonCount = 1,
                hasReelUfiAction = true
            )
        )
        // Multi-account "Suggested for you" card -> EXCLUDED
        assertTrue(
            ReelDetector.shouldExcludeInstagramPage(
                hasAdViewId = false,
                hasSponsoredLabel = false,
                hasAdCta = false,
                hasSuggestionViewId = false,
                hasSuggestionStrongHeader = false,
                hasSuggestedForYouCue = true,
                hasSeeAllCue = false,
                hasFollowSuggestionContext = true,
                distinctFollowButtonCount = 3,
                hasReelUfiAction = false
            )
        )
        // Single-card "Suggested for you" with "See all" -> EXCLUDED
        assertTrue(
            ReelDetector.shouldExcludeInstagramPage(
                hasAdViewId = false,
                hasSponsoredLabel = false,
                hasAdCta = false,
                hasSuggestionViewId = false,
                hasSuggestionStrongHeader = false,
                hasSuggestedForYouCue = true,
                hasSeeAllCue = true,
                hasFollowSuggestionContext = false,
                distinctFollowButtonCount = 1,
                hasReelUfiAction = false
            )
        )
        // Organic recommended Reel ("Suggested for you" + 1 Follow button + UFI) -> COUNTS!
        assertFalse(
            ReelDetector.shouldExcludeInstagramPage(
                hasAdViewId = false,
                hasSponsoredLabel = false,
                hasAdCta = false,
                hasSuggestionViewId = false,
                hasSuggestionStrongHeader = false,
                hasSuggestedForYouCue = true,
                hasSeeAllCue = false,
                hasFollowSuggestionContext = false,
                distinctFollowButtonCount = 1,
                hasReelUfiAction = true
            )
        )
    }

    @Test
    fun instagramNonReelPagesAndStaleViewerIdsNeverCount() {
        // Broad "clips_viewer" non-pager widgets must not match as full-screen Reels viewer IDs
        assertFalse(ReelDetector.isInstagramReelsViewerId("com.instagram.android:id/clips_viewer_entry_point"))
        assertTrue(ReelDetector.isInstagramReelsViewerId("com.instagram.android:id/clips_viewer_view_pager"))

        // Home feed inline reel / audio tap / profile page -> rejected
        assertFalse(
            ReelDetector.shouldCountAsInstagramReel(
                foundStoryViewerId = false,
                foundStrictPagerId = false,
                foundSecondaryViewerId = true,
                selectedReelsTab = false,
                selectedNonReelTab = false,
                foundNonReelPageMarker = true,
                foundFullScreenInlineReel = true,
                foundFullScreenPager = true,
                classHintMatch = true
            )
        )
        // Profile or Audio page pushed over selected Reels tab -> rejected
        assertFalse(
            ReelDetector.shouldCountAsInstagramReel(
                foundStoryViewerId = false,
                foundStrictPagerId = false,
                foundSecondaryViewerId = false,
                selectedReelsTab = true,
                selectedNonReelTab = false,
                foundNonReelPageMarker = true,
                foundFullScreenInlineReel = false,
                foundFullScreenPager = false,
                classHintMatch = false
            )
        )
        // Full-screen Reels pager opened from Home / Profile / Audio / DM -> counts!
        assertTrue(
            ReelDetector.shouldCountAsInstagramReel(
                foundStoryViewerId = false,
                foundStrictPagerId = true,
                foundSecondaryViewerId = false,
                selectedReelsTab = false,
                selectedNonReelTab = true,
                foundNonReelPageMarker = true,
                foundFullScreenInlineReel = false,
                foundFullScreenPager = true,
                classHintMatch = false
            )
        )
        // Stories still excluded even if pager exists
        assertFalse(
            ReelDetector.shouldCountAsInstagramReel(
                foundStoryViewerId = true,
                foundStrictPagerId = true,
                foundSecondaryViewerId = true,
                selectedReelsTab = true,
                selectedNonReelTab = false,
                foundNonReelPageMarker = false,
                foundFullScreenInlineReel = true,
                foundFullScreenPager = true,
                classHintMatch = true
            )
        )
    }

    @Test
    fun staleDayObserverEmissionAndInFlightWritesAreRejected() {
        val dec25 = 20812L
        val dec26 = 20813L
        // Exact bug from screenshot: Dec 25 DB emission arriving after midnight rollover to Dec 26
        assertFalse(
            com.brainguard.app.service.BrainGuardAccessibilityService.shouldAcceptObservedDayCount(
                emittedEpoch = dec25,
                activeEpoch = dec26,
                systemTodayEpoch = dec26,
                inFlightWrites = 0
            )
        )
        // Emission while DB write is in flight must not roll optimistic count back
        assertFalse(
            com.brainguard.app.service.BrainGuardAccessibilityService.shouldAcceptObservedDayCount(
                emittedEpoch = dec26,
                activeEpoch = dec26,
                systemTodayEpoch = dec26,
                inFlightWrites = 1
            )
        )
        // Current-day idle emission is accepted
        assertTrue(
            com.brainguard.app.service.BrainGuardAccessibilityService.shouldAcceptObservedDayCount(
                emittedEpoch = dec26,
                activeEpoch = dec26,
                systemTodayEpoch = dec26,
                inFlightWrites = 0
            )
        )
    }

    @Test
    fun messengerReelsDecisionCountsSharedReelsAndExcludesChatsAndStories() {
        assertTrue(ReelDetector.isMessengerPackage("com.facebook.orca"))
        assertTrue(ReelDetector.isMessengerPackage("com.facebook.mlite"))
        assertFalse(ReelDetector.isMessengerPackage("com.facebook.katana"))
        assertEquals(
            com.brainguard.app.data.TrackedPlatform.FACEBOOK,
            com.brainguard.app.data.TrackedPlatform.fromPackage("com.facebook.orca")
        )

        // Normal chat thread with a Reel link preview -> excluded
        assertFalse(
            ReelDetector.shouldCountAsMessengerReel(
                isChatOrStory = true,
                selectedMessengerTab = false,
                hasStrongViewerId = false,
                classHintMatch = false,
                hasFullScreenMediaSurface = true,
                hasExplicitReelCue = true,
                rightRailActionCount = 0,
                hasFollowOrAudioCue = false
            )
        )
        // Messenger Inbox / Chats tab -> excluded
        assertFalse(
            ReelDetector.shouldCountAsMessengerReel(
                isChatOrStory = false,
                selectedMessengerTab = true,
                hasStrongViewerId = false,
                classHintMatch = false,
                hasFullScreenMediaSurface = true,
                hasExplicitReelCue = false,
                rightRailActionCount = 0,
                hasFollowOrAudioCue = false
            )
        )
        // Single shared Reel opened inside Messenger WebView/overlay ("Open in Instagram" + Follow) -> counts!
        assertTrue(
            ReelDetector.shouldCountAsMessengerReel(
                isChatOrStory = false,
                selectedMessengerTab = false,
                hasStrongViewerId = false,
                classHintMatch = false,
                hasFullScreenMediaSurface = true,
                hasExplicitReelCue = true,
                rightRailActionCount = 1,
                hasFollowOrAudioCue = true
            )
        )
        // Native Meta Reels player with right-rail Like/Comment/Share -> counts!
        assertTrue(
            ReelDetector.shouldCountAsMessengerReel(
                isChatOrStory = false,
                selectedMessengerTab = false,
                hasStrongViewerId = false,
                classHintMatch = false,
                hasFullScreenMediaSurface = true,
                hasExplicitReelCue = false,
                rightRailActionCount = 3,
                hasFollowOrAudioCue = false
            )
        )
        // Plain shared video without Reel cues -> excluded
        assertFalse(
            ReelDetector.shouldCountAsMessengerReel(
                isChatOrStory = false,
                selectedMessengerTab = false,
                hasStrongViewerId = false,
                classHintMatch = false,
                hasFullScreenMediaSurface = true,
                hasExplicitReelCue = false,
                rightRailActionCount = 1,
                hasFollowOrAudioCue = false
            )
        )
    }

    @Test
    fun instagramDmReelsWithReplyBarCountWhileChatsAndStoriesStayExcluded() {
        assertFalse(ReelDetector.isInstagramHardStoryViewId("com.instagram.android:id/message_composer"))
        assertTrue(ReelDetector.isInstagramReplyComposerViewId("com.instagram.android:id/message_composer"))
        assertTrue(ReelDetector.isInstagramReplyComposerViewId("com.instagram.android:id/direct_reply_composer"))
        assertTrue(ReelDetector.isInstagramHardStoryViewId("com.instagram.android:id/reel_viewer_root"))
        assertTrue(ReelDetector.isInstagramReelsViewerId("com.instagram.android:id/direct_clips_viewer_container"))

        // DM Reel opened with bottom "Reply to friend" bar + clips_viewer_view_pager -> COUNTS!
        assertTrue(
            ReelDetector.shouldCountAsInstagramReel(
                foundStoryViewerId = false,
                foundStrictPagerId = true,
                foundSecondaryViewerId = false,
                selectedReelsTab = false,
                selectedNonReelTab = true,
                foundNonReelPageMarker = true,
                foundFullScreenInlineReel = false,
                foundFullScreenPager = true,
                classHintMatch = false,
                foundReplyBarCue = true
            )
        )
        // Single DM Reel opened with bottom "Send message" bar + clips_viewer_video_layout/direct_clips_viewer -> COUNTS!
        assertTrue(
            ReelDetector.shouldCountAsInstagramReel(
                foundStoryViewerId = false,
                foundStrictPagerId = false,
                foundSecondaryViewerId = true,
                selectedReelsTab = false,
                selectedNonReelTab = false,
                foundNonReelPageMarker = true,
                foundFullScreenInlineReel = false,
                foundFullScreenPager = false,
                classHintMatch = false,
                foundReplyBarCue = true
            )
        )
        // Plain Instagram DM chat thread (bottom reply bar, NO clips_viewer_*) -> EXCLUDED!
        assertFalse(
            ReelDetector.shouldCountAsInstagramReel(
                foundStoryViewerId = false,
                foundStrictPagerId = false,
                foundSecondaryViewerId = false,
                selectedReelsTab = false,
                selectedNonReelTab = false,
                foundNonReelPageMarker = false,
                foundFullScreenInlineReel = false,
                foundFullScreenPager = false,
                classHintMatch = false,
                foundReplyBarCue = true
            )
        )
        // Instagram Story with reshared Reel + top progress bar + reply bar -> EXCLUDED!
        assertFalse(
            ReelDetector.shouldCountAsInstagramReel(
                foundStoryViewerId = true,
                foundStrictPagerId = true,
                foundSecondaryViewerId = true,
                selectedReelsTab = false,
                selectedNonReelTab = false,
                foundNonReelPageMarker = false,
                foundFullScreenInlineReel = true,
                foundFullScreenPager = true,
                classHintMatch = true,
                foundReplyBarCue = true
            )
        )
    }

    @Test
    fun youtubeVariantsAndLingeringWatchPageAndHomeLaunchWork() {
        // YouTube, ReVanced, and RVX resolve to YOUTUBE; YouTube Morphe is excluded completely
        assertEquals(
            com.brainguard.app.data.TrackedPlatform.YOUTUBE,
            com.brainguard.app.data.TrackedPlatform.fromPackage("com.google.android.youtube")
        )
        assertEquals(
            com.brainguard.app.data.TrackedPlatform.YOUTUBE,
            com.brainguard.app.data.TrackedPlatform.fromPackage("app.revanced.android.youtube")
        )
        assertEquals(
            com.brainguard.app.data.TrackedPlatform.YOUTUBE,
            com.brainguard.app.data.TrackedPlatform.fromPackage("app.rvx.android.youtube")
        )
        assertNull(
            com.brainguard.app.data.TrackedPlatform.fromPackage("app.morphe.android.youtube")
        )

        // Minimized regular video lingering behind Shorts container or Shorts tab must NOT kill counting
        assertTrue(
            ReelDetector.shouldCountAsYouTubeShort(
                isStandardWatchPage = true,
                hasStrongShortsContainer = true,
                selectedShortsTab = false,
                selectedNonShortsTab = false,
                hasShortsChromeId = false,
                rightRailActionCount = 0,
                foundFullScreenPager = false,
                classHintMatch = false
            )
        )
        assertTrue(
            ReelDetector.shouldCountAsYouTubeShort(
                isStandardWatchPage = true,
                hasStrongShortsContainer = false,
                selectedShortsTab = true,
                selectedNonShortsTab = false,
                hasShortsChromeId = false,
                rightRailActionCount = 0,
                foundFullScreenPager = false,
                classHintMatch = false
            )
        )

        // Short launched from Home/Search while old tab stays selected -> counts via chrome ID or 4-action rail
        assertTrue(
            ReelDetector.shouldCountAsYouTubeShort(
                isStandardWatchPage = false,
                hasStrongShortsContainer = false,
                selectedShortsTab = false,
                selectedNonShortsTab = true,
                hasShortsChromeId = true,
                rightRailActionCount = 0,
                foundFullScreenPager = false,
                classHintMatch = false
            )
        )
        assertTrue(
            ReelDetector.shouldCountAsYouTubeShort(
                isStandardWatchPage = false,
                hasStrongShortsContainer = false,
                selectedShortsTab = false,
                selectedNonShortsTab = true,
                hasShortsChromeId = false,
                rightRailActionCount = 4,
                foundFullScreenPager = true,
                classHintMatch = false
            )
        )
    }

    @Test
    fun youtubeProfileChannelHomeCarouselNeverCountAsShorts() {
        // Profile / "You" / Account menu / Channel page -> rejected even if stale Shorts nodes exist
        assertTrue(ReelDetector.isYouTubeProfileOrAccountCue("view channel", "", ""))
        assertTrue(ReelDetector.isYouTubeProfileOrAccountCue("switch account", "", ""))
        assertTrue(ReelDetector.isYouTubeProfileOrAccountCue("", "manage your google account", ""))
        assertTrue(ReelDetector.isYouTubeProfileOrAccountCue("watch history", "", ""))
        assertTrue(ReelDetector.isYouTubeProfileOrAccountCue("liked videos", "", ""))
        assertTrue(ReelDetector.isYouTubeProfileOrAccountCue("", "", "app.morphe.android.youtube:id/account_menu"))
        assertTrue(ReelDetector.isYouTubeProfileOrAccountCue("", "", "app.morphe.android.youtube:id/channel_header"))
        assertFalse(ReelDetector.isYouTubeProfileOrAccountCue("funny cat video", "", "app.morphe.android.youtube:id/reel_main_title"))

        assertFalse(
            ReelDetector.shouldCountAsYouTubeShort(
                isStandardWatchPage = false,
                hasStrongShortsContainer = true,
                selectedShortsTab = true,
                selectedNonShortsTab = false,
                hasShortsChromeId = true,
                rightRailActionCount = 4,
                foundFullScreenPager = true,
                classHintMatch = true,
                isAccountOrProfileSurface = true,
                isNonShortsSurface = false
            )
        )

        // Home feed / Shorts carousel / shelf -> rejected even with stale container or non-Shorts tab
        assertTrue(ReelDetector.isYouTubeNonPlayerZoneViewId("app.morphe.android.youtube:id/pivot_bar"))
        assertTrue(ReelDetector.isYouTubeNonPlayerZoneViewId("app.morphe.android.youtube:id/reel_multiple_items_shelf"))
        assertTrue(ReelDetector.isYouTubeNonPlayerZoneViewId("app.morphe.android.youtube:id/shorts_shelf"))
        assertTrue(ReelDetector.isYouTubeNonPlayerZoneViewId("app.morphe.android.youtube:id/feed_filter_bar"))
        assertTrue(ReelDetector.isYouTubeNonShortsFeedViewId("app.morphe.android.youtube:id/chip_cloud"))
        assertTrue(ReelDetector.isYouTubeNonShortsFeedViewId("app.morphe.android.youtube:id/reel_shelf"))
        assertFalse(ReelDetector.isYouTubeNonPlayerZoneViewId("app.morphe.android.youtube:id/reel_player_page_container"))

        assertFalse(
            ReelDetector.shouldCountAsYouTubeShort(
                isStandardWatchPage = false,
                hasStrongShortsContainer = true,
                selectedShortsTab = false,
                selectedNonShortsTab = true,
                hasShortsChromeId = true,
                rightRailActionCount = 0,
                foundFullScreenPager = true,
                classHintMatch = true,
                isAccountOrProfileSurface = false,
                isNonShortsSurface = true
            )
        )

        // Stale empty strong container behind Home/You tab (no chrome ID, no right-rail) -> rejected!
        assertFalse(
            ReelDetector.shouldCountAsYouTubeShort(
                isStandardWatchPage = false,
                hasStrongShortsContainer = true,
                selectedShortsTab = false,
                selectedNonShortsTab = true,
                hasShortsChromeId = false,
                rightRailActionCount = 0,
                foundFullScreenPager = true,
                classHintMatch = true,
                isAccountOrProfileSurface = false,
                isNonShortsSurface = false
            )
        )

        // Sticky classHintMatch alone on Home/Profile RecyclerView must NOT count
        assertFalse(
            ReelDetector.shouldCountAsYouTubeShort(
                isStandardWatchPage = false,
                hasStrongShortsContainer = false,
                selectedShortsTab = false,
                selectedNonShortsTab = false,
                hasShortsChromeId = false,
                rightRailActionCount = 0,
                foundFullScreenPager = true,
                classHintMatch = true
            )
        )
    }

    @Test
    fun youtubeRightRailAndMorpheTokensRejectHomeCardNoise() {
        // Real Shorts right-rail buttons match
        assertEquals("like", ReelDetector.isYouTubeRightRailAction("like this video along with 123,456 other people"))
        assertEquals("like", ReelDetector.isYouTubeRightRailAction("42k likes"))
        assertEquals("dislike", ReelDetector.isYouTubeRightRailAction("dislike this video"))
        assertEquals("dislike", ReelDetector.isYouTubeRightRailAction("1.2k dislikes"))
        assertEquals("comment", ReelDetector.isYouTubeRightRailAction("view 845 comments"))
        assertEquals("share", ReelDetector.isYouTubeRightRailAction("share this video"))
        assertEquals("remix", ReelDetector.isYouTubeRightRailAction("remix this short"))
        assertEquals("sound", ReelDetector.isYouTubeRightRailAction("original sound"))

        // Home/Profile/Carousel noise must NEVER match
        assertEquals(null, ReelDetector.isYouTubeRightRailAction("more actions"))
        assertEquals(null, ReelDetector.isYouTubeRightRailAction("more actions for this video"))
        assertEquals(null, ReelDetector.isYouTubeRightRailAction("pivot to shorts"))
        assertEquals(null, ReelDetector.isYouTubeRightRailAction("liked videos"))
        assertEquals(null, ReelDetector.isYouTubeRightRailAction("likely the best phone of 2026"))
        assertEquals(null, ReelDetector.isYouTubeRightRailAction("read my comment on this movie"))
        assertEquals(null, ReelDetector.isYouTubeRightRailAction("share your thoughts below"))
        assertEquals(null, ReelDetector.isYouTubeRightRailAction("midnight remix official audio"))

        // Morphe / SponsorBlock / RYD volatile text is stripped from Short tokens
        val tokens = ReelDetector.extractYouTubeStableTokens(
            listOf(
                "Skip sponsor segment",
                "Playback speed 1.5x",
                "View 1,234 comments",
                "12K dislikes",
                "Copy link",
                "Morphe settings",
                "@creator_cat",
                "Sleeping tabby nap"
            )
        )
        assertFalse("sponsor" in tokens)
        assertFalse("morphe" in tokens)
        assertFalse("dislikes" in tokens)
        assertFalse("comments" in tokens)
        assertTrue("@creator_cat" in tokens)
        assertTrue("sleeping" in tokens)
        assertTrue("tabby" in tokens)
        assertTrue("nap" in tokens)
    }

    @Test
    fun youtubeChannelTabsStaleContainerAndClickGuardPreventFalseCounts() {
        // Normalized channel tabs handle TalkBack/Litho suffixes
        assertEquals("home", ReelDetector.normalizeYouTubeTabLabel("home, selected"))
        assertEquals("videos", ReelDetector.normalizeYouTubeTabLabel("videos, tab 2 of 5"))
        assertEquals("shorts", ReelDetector.normalizeYouTubeTabLabel("shorts tab"))
        assertEquals(null, ReelDetector.normalizeYouTubeTabLabel("shorts video title about cats"))

        // Same-row channel tabs trigger exclusion; vertically separated labels do not
        assertTrue(ReelDetector.hasSameRowChannelTabs(listOf("home" to 920, "videos" to 924), rowTolerancePx = 100))
        assertFalse(ReelDetector.hasSameRowChannelTabs(listOf("home" to 2200, "shorts" to 920), rowTolerancePx = 100))

        // Channel-specific phrases & resource IDs
        assertTrue(ReelDetector.isYouTubeProfileOrAccountCue("more about this channel", "", ""))
        assertTrue(ReelDetector.isYouTubeProfileOrAccountCue("youtube.com/@mkbhd", "", ""))
        assertTrue(ReelDetector.isYouTubeProfileOrAccountCue("no subscribers", "", ""))
        assertTrue(ReelDetector.isYouTubeProfileOrAccountCue("", "", "com.google.android.youtube:id/c4_tabbed_header"))
        assertTrue(ReelDetector.isYouTubeProfileOrAccountCue("", "", "app.morphe.android.youtube:id/channel_tab_layout"))

        // Non-Shorts surface (e.g. scrolled channel videos/Shorts grid) MUST reject even when
        // stale reel_player_page_container stays mounted behind it and selectedNonShortsTab == false!
        assertFalse(
            ReelDetector.shouldCountAsYouTubeShort(
                isStandardWatchPage = false,
                hasStrongShortsContainer = true,
                selectedShortsTab = true,
                selectedNonShortsTab = false,
                hasShortsChromeId = true,
                rightRailActionCount = 4,
                foundFullScreenPager = true,
                classHintMatch = true,
                isAccountOrProfileSurface = false,
                isNonShortsSurface = true
            )
        )

        // Click classifier keeps in-player controls unblocked while flagging channel/profile clicks
        val fn = com.brainguard.app.service.BrainGuardAccessibilityService::isLikelyYouTubeInPlayerControl
        assertTrue(fn("like this video along with 100 other people"))
        assertTrue(fn("subscribe"))
        assertTrue(fn("comments"))
        assertTrue(fn("share"))
        assertTrue(fn("pause"))
        assertFalse(fn("go to channel @mkbhd"))
        assertFalse(fn("@catstudio"))
        assertFalse(fn("mrbeast"))
        assertFalse(fn("like gaming @likegaming"))
        assertFalse(fn("you"))
        assertFalse(fn(""))
    }

    @Test
    fun reelCapToggleControlsDailyLimitReminders() {
        val svc = com.brainguard.app.service.BrainGuardAccessibilityService
        val enabledCap = com.brainguard.app.data.BlockRuleEntity(
            id = 1,
            label = "Daily reel limit",
            type = com.brainguard.app.data.RuleType.REEL_CAP,
            scope = com.brainguard.app.data.RuleScope.REELS_ONLY,
            enabled = true,
            reelLimit = 20
        )
        val disabledCap = enabledCap.copy(enabled = false)
        val schedule = com.brainguard.app.data.BlockRuleEntity(
            id = 2,
            label = "Focus",
            type = com.brainguard.app.data.RuleType.SCHEDULE,
            scope = com.brainguard.app.data.RuleScope.REELS_ONLY,
            enabled = true
        )

        assertTrue(svc.isDailyLimitReminderEnabled(emptyList()))
        assertTrue(svc.isDailyLimitReminderEnabled(listOf(enabledCap)))
        assertFalse(svc.isDailyLimitReminderEnabled(listOf(disabledCap)))
        assertFalse(svc.isDailyLimitReminderEnabled(listOf(schedule, disabledCap)))
        assertTrue(svc.isDailyLimitReminderEnabled(listOf(disabledCap, enabledCap.copy(id = 3))))
    }

    @Test
    fun accessibilityFastSkipLandscapeRetryAndIdleDebounceWork() {
        val svc = com.brainguard.app.service.BrainGuardAccessibilityService
        val enabled = setOf("instagram", "youtube")

        // Scroll/click events fast-skip non-tracked and disabled packages
        assertTrue(svc.shouldSkipScrollOrClickEvent("com.android.launcher3", enabled))
        assertTrue(svc.shouldSkipScrollOrClickEvent("com.android.settings", enabled))
        assertTrue(svc.shouldSkipScrollOrClickEvent("com.zhiliaoapp.musically", enabled))
        assertFalse(svc.shouldSkipScrollOrClickEvent("com.google.android.youtube", enabled))
        assertFalse(svc.shouldSkipScrollOrClickEvent("com.instagram.android", enabled))

        // YouTube landscape short-circuit
        assertTrue(svc.shouldShortCircuitYouTubeLandscape(screenWidthPx = 2400, screenHeightPx = 1080))
        assertFalse(svc.shouldShortCircuitYouTubeLandscape(screenWidthPx = 1080, screenHeightPx = 2400))
        assertFalse(svc.shouldShortCircuitYouTubeLandscape(screenWidthPx = 0, screenHeightPx = 0))

        // YouTube retry restricted to window state change or vertical pager scroll
        assertTrue(
            svc.shouldRetryYouTubeEntry(
                android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                isVerticalPagerScroll = false
            )
        )
        assertTrue(
            svc.shouldRetryYouTubeEntry(
                android.view.accessibility.AccessibilityEvent.TYPE_VIEW_SCROLLED,
                isVerticalPagerScroll = true
            )
        )
        assertFalse(
            svc.shouldRetryYouTubeEntry(
                android.view.accessibility.AccessibilityEvent.TYPE_VIEW_CLICKED,
                isVerticalPagerScroll = false
            )
        )
        assertFalse(
            svc.shouldRetryYouTubeEntry(
                android.view.accessibility.AccessibilityEvent.TYPE_VIEW_SCROLLED,
                isVerticalPagerScroll = false
            )
        )

        // Content-changed debounce increases to 250ms while settled outside a Reel/Short
        assertEquals(
            250L,
            svc.computeInspectDelayMs(
                android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                isVerticalScroll = false,
                inReelViewerNow = false,
                platform = com.brainguard.app.data.TrackedPlatform.YOUTUBE
            )
        )
        assertEquals(
            250L,
            svc.computeInspectDelayMs(
                android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                isVerticalScroll = false,
                inReelViewerNow = false,
                platform = com.brainguard.app.data.TrackedPlatform.INSTAGRAM
            )
        )
        assertEquals(
            35L,
            svc.computeInspectDelayMs(
                android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                isVerticalScroll = false,
                inReelViewerNow = true,
                platform = com.brainguard.app.data.TrackedPlatform.YOUTUBE
            )
        )
        assertEquals(
            55L,
            svc.computeInspectDelayMs(
                android.view.accessibility.AccessibilityEvent.TYPE_VIEW_CLICKED,
                isVerticalScroll = false,
                inReelViewerNow = false,
                platform = com.brainguard.app.data.TrackedPlatform.YOUTUBE
            )
        )
        assertEquals(
            0L,
            svc.computeInspectDelayMs(
                android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                isVerticalScroll = false,
                inReelViewerNow = false,
                platform = com.brainguard.app.data.TrackedPlatform.YOUTUBE
            )
        )
        assertEquals(
            0L,
            svc.computeInspectDelayMs(
                android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                isVerticalScroll = true,
                inReelViewerNow = true,
                platform = com.brainguard.app.data.TrackedPlatform.INSTAGRAM
            )
        )
        assertEquals(
            95L,
            svc.computeInspectDelayMs(
                android.view.accessibility.AccessibilityEvent.TYPE_VIEW_SCROLLED,
                isVerticalScroll = true,
                inReelViewerNow = false,
                platform = com.brainguard.app.data.TrackedPlatform.INSTAGRAM
            )
        )
        assertEquals(
            95L,
            svc.computeInspectDelayMs(
                android.view.accessibility.AccessibilityEvent.TYPE_VIEW_SCROLLED,
                isVerticalScroll = true,
                inReelViewerNow = true,
                platform = com.brainguard.app.data.TrackedPlatform.YOUTUBE
            )
        )

        // Hoisted token regexes behave identically across repeated calls
        val igTokens = ReelDetector.extractStableTokens(listOf("1/3", "0:12", "53K", "Golden retriever puppy"))
        assertEquals(setOf("golden", "retriever", "puppy"), igTokens)
    }

    @Test
    fun charSequenceHelpersMatchCaseInsensitively() {
        val sb: CharSequence = StringBuilder("com.Instagram.Android:id/Clips_Viewer_View_Pager")
        assertTrue(ReelDetector.containsIgnoreCase(sb, "clips_viewer_view_pager"))
        assertTrue(ReelDetector.containsIgnoreCase(sb, "clips_viewer", startIndex = 24))
        assertFalse(ReelDetector.containsIgnoreCase(sb, "instagram", startIndex = 24))
        assertFalse(ReelDetector.containsIgnoreCase(null, "a"))
        assertTrue(ReelDetector.containsIgnoreCase(sb, ""))

        assertTrue(ReelDetector.startsWithIgnoreCase(sb, "com.instagram"))
        assertFalse(ReelDetector.startsWithIgnoreCase(sb, "instagram"))
        assertFalse(ReelDetector.startsWithIgnoreCase(null, "com"))

        assertTrue(ReelDetector.endsWithIgnoreCase(sb, "view_pager"))
        assertFalse(ReelDetector.endsWithIgnoreCase(sb, "viewer"))
        assertFalse(ReelDetector.endsWithIgnoreCase(null, "pager"))

        assertTrue(ReelDetector.equalsIgnoreCase(StringBuilder("Shorts"), "shorts"))
        assertFalse(ReelDetector.equalsIgnoreCase(StringBuilder("Shorts "), "shorts"))
        assertFalse(ReelDetector.equalsIgnoreCase(null, "shorts"))

        // Mixed-case ad and suggestion viewIds still match with zero lowercasing allocation
        assertTrue(ReelDetector.isInstagramAdViewId("com.instagram.android:id/CLIPS_AD_CTA_BUTTON"))
        assertFalse(ReelDetector.isInstagramAdViewId("com.instagram.android:id/LOAD_MORE_BUTTON"))
        assertTrue(ReelDetector.isInstagramSuggestionViewId("com.instagram.android:id/Suggested_Users_Card"))
        assertTrue(ReelDetector.isMessengerPackage("COM.FACEBOOK.ORCA"))
    }
}

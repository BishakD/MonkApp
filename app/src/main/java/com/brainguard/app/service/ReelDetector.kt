package com.brainguard.app.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.brainguard.app.data.TrackedPlatform
import java.security.MessageDigest

/**
 * Snapshot of the currently visible short-form reel/short page.
 * Fingerprint is a SHA-256 hash computed in memory only — raw captions/usernames are never stored.
 */
data class ReelSnapshot(
    val inViewer: Boolean,
    val fingerprintHash: String? = null,
    val pagerIndex: Int? = null,
    val tokens: Set<String> = emptySet(),
    val confidence: DetectionConfidence = DetectionConfidence.NONE,
    val isSettled: Boolean = true,
    val pagerCoverage: Float = 1f,
    val pagerIndexFromPager: Boolean = false
)

enum class DetectionConfidence {
    NONE,
    MEDIUM,
    HIGH
}

/**
 * Platform-specific detector for short-form vertical video players.
 * Uses deeper bounded traversal, full-screen pager heuristics, and in-memory fingerprinting
 * to eliminate missed reels, Home-feed false positives, and double-counting.
 */
object ReelDetector {
    private const val MAX_NODES = 520
    private const val INSTAGRAM_MAX_NODES = 760
    private const val YOUTUBE_MAX_NODES = 900
    private const val PAGE_SUBTREE_MAX_NODES = 180
    private const val YOUTUBE_PAGE_SUBTREE_MAX_NODES = 260
    private const val SETTLED_COVERAGE_THRESHOLD = 0.85f
    private const val YOUTUBE_SETTLED_COVERAGE_THRESHOLD = 0.65f

    // Strict full-screen Reels viewer IDs on Instagram (never present as Home-feed chrome or Stories!)
    private val INSTAGRAM_VIEWER_IDS = listOf(
        "clips_viewer_view_pager",
        "clips_viewer_pager",
        "clips_viewer_video_layout",
        "clips_viewer_media_info",
        "clips_viewer"
    )

    // Instagram Stories viewer IDs ("reel_*" is Stories internally in Instagram Android, whereas Reels is "clips_*")
    private val INSTAGRAM_STORY_VIEWER_IDS = listOf(
        "reel_viewer",
        "reel_item_",
        "reel_progress",
        "reel_header",
        "reel_footer",
        "reel_toolbar",
        "reel_reply",
        "reel_message",
        "story_viewer",
        "stories_viewer",
        "story_progress",
        "stories_progress",
        "segmented_progress_bar",
        "story_header",
        "story_footer",
        "story_reply",
        "story_message",
        "message_composer",
        "direct_reply_composer",
        "reply_bar",
        "highlight_viewer",
        "story_highlight",
        "viewer_progress_bar"
    )

    // Secondary IDs that CAN appear on inline suggested reels in the Home feed unless full-screen
    private val INSTAGRAM_INLINE_REEL_IDS = listOf(
        "clips_video_container",
        "clips_author_username",
        "clips_ufi",
        "clips_caption",
        "clips_media_info"
    )

    // Strictly Home-feed / non-Reels-tab markers (used to eliminate background Home counting)
    private val INSTAGRAM_HOME_FEED_IDS = listOf(
        "row_feed_photo_profile_name",
        "row_feed_profile_header",
        "feed_action_bar",
        "refreshable_feed",
        "stories_tray",
        "reel_tray_container"
    )

    private val INSTAGRAM_FINGERPRINT_IDS = listOf(
        "clips_author_username",
        "clips_caption",
        "clips_media_info",
        "clips_music",
        "clips_audio"
    )

    private val YOUTUBE_STRONG_CONTAINER_IDS = listOf(
        "reel_player_page_container",
        "reel_watch_fragment_root",
        "shorts_player",
        "reel_watch_player",
        "reel_player_overlay",
        "shorts_watch"
    )

    private val YOUTUBE_SIZED_CONTAINER_IDS = listOf(
        "reel_recycler",
        "shorts_container",
        "reel_container"
    )

    private val YOUTUBE_SHORT_IDS = YOUTUBE_STRONG_CONTAINER_IDS + YOUTUBE_SIZED_CONTAINER_IDS + listOf(
        "reel_progress_bar",
        "reel_pivot_button",
        "reel_player_underlay",
        "reel_time_bar",
        "reel_right_action_bar",
        "reel_dyn_like",
        "reel_dyn_share",
        "reel_dyn_comment",
        "reel_dyn_remix",
        "reel_multi_format_link",
        "reel_main_title",
        "reel_channel_bar",
        "reel_sound_metadata",
        "reel_player_header",
        "reel_scrim"
    )

    private val YOUTUBE_FINGERPRINT_IDS = listOf(
        "reel_main_title",
        "reel_channel_bar",
        "reel_player_header",
        "reel_dyn_share",
        "reel_sound_metadata",
        "reel_title",
        "reel_subtitle",
        "reel_description",
        "reel_channel_name",
        "reel_audio"
    )

    private val YOUTUBE_WATCH_PAGE_IDS = listOf(
        "watch_while_time_bar",
        "fullscreen_button",
        "player_collapse_button",
        "floaty_bar_controls"
    )

    private val YOUTUBE_STOP_WORDS = setOf(
        "like", "likes", "dislike", "dislikes", "comment", "comments", "share", "shares",
        "remix", "sound", "sounds", "music", "original", "audio", "shorts", "short", "video",
        "videos", "youtube", "subscribe", "subscribed", "channel", "view", "views", "reply",
        "replies", "more", "actions", "action", "menu", "options", "close", "back", "pause",
        "play", "mute", "unmute", "captions", "caption", "transcript", "description", "save",
        "saved", "playlist", "copy", "link", "report", "interested", "not", "live", "chat",
        "shopping", "products", "product", "tagged", "download", "offline", "seek", "slider",
        "elapsed", "duration", "time", "total", "percent", "million", "thousand", "hundred",
        "hour", "hours", "minute", "minutes", "second", "seconds", "day", "days", "week",
        "weeks", "month", "months", "year", "years", "ago", "new", "tap", "player", "pivot",
        "people", "other", "along", "with", "this", "that", "from", "your", "about", "home",
        "subscriptions", "search", "explore", "library", "you", "create", "follow", "following",
        "sponsored", "suggested", "turn", "use", "button", "open", "full", "screen", "next",
        "previous", "reel", "reels"
    )

    private val FACEBOOK_REEL_IDS = listOf(
        "reels_viewer",
        "fb_shorts",
        "short_form_video",
        "reels_player"
    )

    private val SNAPCHAT_SPOTLIGHT_IDS = listOf(
        "spotlight",
        "opera_view",
        "spotlight_action_bar"
    )

    private val TIKTOK_FEED_IDS = listOf(
        "viewpager",
        "feed_view_pager",
        "video_view"
    )

    private val STOP_WORDS = setOf(
        "like", "likes", "comment", "comments", "share", "shares", "follow", "following",
        "reels", "reel", "shorts", "short", "more", "see", "audio", "original", "mute",
        "unmute", "pause", "play", "save", "saved", "remix", "send", "home", "search",
        "profile", "create", "camera", "menu", "options", "back", "close", "subscribe",
        "subscribed", "dislike", "reply", "view", "views", "sponsored", "suggested"
    )

    /**
     * Inspects the active window hierarchy once and returns both whether a full-screen short-form
     * viewer is open AND a privacy-safe hashed fingerprint identifying the visible reel.
     */
    fun inspect(
        platform: TrackedPlatform,
        root: AccessibilityNodeInfo?,
        className: String?,
        screenHeightPx: Int,
        screenWidthPx: Int = 0
    ): ReelSnapshot {
        if (platform == TrackedPlatform.YOUTUBE) {
            return inspectYouTubeShorts(root, className, screenHeightPx, screenWidthPx)
        }
        val cls = className.orEmpty().lowercase()
        if (platform == TrackedPlatform.INSTAGRAM && isInstagramStoryClass(cls)) {
            return ReelSnapshot(inViewer = false)
        }
        val classHintMatch = when (platform) {
            TrackedPlatform.INSTAGRAM -> cls.contains("clipsviewer")
            TrackedPlatform.YOUTUBE -> cls.contains("reelwatch") || cls.contains("shortsactivity")
            TrackedPlatform.FACEBOOK -> cls.contains("reelsviewer") || cls.contains("fbshorts")
            TrackedPlatform.SNAPCHAT -> cls.contains("spotlight")
            TrackedPlatform.TIKTOK -> cls.contains("detailactivity")
        }

        if (root == null) {
            return if (classHintMatch) {
                ReelSnapshot(inViewer = true, confidence = DetectionConfidence.MEDIUM)
            } else {
                ReelSnapshot(inViewer = false)
            }
        }

        val strictViewerIds = when (platform) {
            TrackedPlatform.INSTAGRAM -> INSTAGRAM_VIEWER_IDS
            TrackedPlatform.YOUTUBE -> YOUTUBE_SHORT_IDS
            TrackedPlatform.FACEBOOK -> FACEBOOK_REEL_IDS
            TrackedPlatform.SNAPCHAT -> SNAPCHAT_SPOTLIGHT_IDS
            TrackedPlatform.TIKTOK -> TIKTOK_FEED_IDS
        }

        val fingerprintIds = when (platform) {
            TrackedPlatform.INSTAGRAM -> INSTAGRAM_FINGERPRINT_IDS
            TrackedPlatform.YOUTUBE -> YOUTUBE_FINGERPRINT_IDS
            else -> emptyList()
        }

        val tabLabel = when (platform) {
            TrackedPlatform.INSTAGRAM, TrackedPlatform.FACEBOOK -> "reels"
            TrackedPlatform.SNAPCHAT -> "spotlight"
            else -> null
        }

        var foundStrictViewerId = false
        var foundStoryViewerId = false
        var foundFullScreenInlineReel = false
        var foundHomeFeedMarker = false
        var selectedReelsTab = false
        var selectedNonReelTab = false
        var foundFullScreenPager = false
        var pagerIndex: Int? = null
        var bestPagerNode: AccessibilityNodeInfo? = null
        val bestPagerRect = Rect()
        var bestPagerPriority = 0

        val priorityParts = LinkedHashSet<String>()
        val fallbackParts = LinkedHashSet<String>()
        val authorPositions = mutableListOf<Pair<Int, String>>()
        val rect = Rect()
        val minPagerHeight = (screenHeightPx * 0.65f).toInt().coerceAtLeast(420)
        val minPagerWidth = if (screenWidthPx > 0) (screenWidthPx * 0.75f).toInt() else 0
        val bottomChromeCutoff = (screenHeightPx * 0.90f).toInt()

        // Single bounded BFS walk skipping hidden/offscreen tab fragments so Reels nodes aren't starved
        val maxNodes = if (platform == TrackedPlatform.INSTAGRAM) INSTAGRAM_MAX_NODES else MAX_NODES
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++

            val isRoot = node === root
            if (!isRoot && !node.isVisibleToUser) {
                continue
            }

            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val nodeClass = node.className?.toString()?.lowercase().orEmpty()

            if (platform == TrackedPlatform.INSTAGRAM) {
                if (viewId.isNotEmpty() && isInstagramStoryViewId(viewId)) {
                    foundStoryViewerId = true
                    return ReelSnapshot(inViewer = false)
                }
                val nodeTextLower = node.text?.toString()?.trim()?.lowercase().orEmpty()
                val nodeDescLower = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
                val nodeHintLower = node.hintText?.toString()?.trim()?.lowercase().orEmpty()
                val isEditText = nodeClass.contains("edittext")
                val isProgressLike = nodeClass.contains("progressbar") || viewId.contains("progress")
                if (isEditText || nodeTextLower.isNotEmpty() || nodeDescLower.isNotEmpty() || nodeHintLower.isNotEmpty() || isProgressLike) {
                    node.getBoundsInScreen(rect)
                    if (isInstagramStoryUiCue(
                            textLower = nodeTextLower,
                            descLower = nodeDescLower,
                            hintLower = nodeHintLower,
                            isEditText = isEditText,
                            isProgressLike = isProgressLike,
                            topPx = rect.top,
                            bottomPx = rect.bottom,
                            widthPx = rect.width(),
                            heightPx = rect.height(),
                            screenHeightPx = screenHeightPx,
                            screenWidthPx = screenWidthPx
                        )
                    ) {
                        foundStoryViewerId = true
                        return ReelSnapshot(inViewer = false)
                    }
                }
                if (viewId.isNotEmpty()) {
                    if (!foundHomeFeedMarker && INSTAGRAM_HOME_FEED_IDS.any { viewId.contains(it) }) {
                        foundHomeFeedMarker = true
                    }
                    if (!foundFullScreenInlineReel && INSTAGRAM_INLINE_REEL_IDS.any { viewId.contains(it) }) {
                        node.getBoundsInScreen(rect)
                        if (rect.height() >= minPagerHeight && (minPagerWidth == 0 || rect.width() >= minPagerWidth)) {
                            foundFullScreenInlineReel = true
                        }
                    }
                }
            }

            if (!foundStrictViewerId && viewId.isNotEmpty() && strictViewerIds.any { viewId.contains(it) }) {
                node.getBoundsInScreen(rect)
                if (rect.height() >= (screenHeightPx * 0.55f).toInt().coerceAtLeast(350) ||
                    viewId.contains("clips_viewer_view_pager") ||
                    viewId.contains("clips_viewer_pager") ||
                    viewId.contains("reel_player_page_container")
                ) {
                    foundStrictViewerId = true
                }
            }

            if (node.isSelected) {
                val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
                val txt = node.text?.toString()?.lowercase().orEmpty()
                if (tabLabel != null && (desc == tabLabel || desc.startsWith("$tabLabel ") || txt == tabLabel || viewId.contains("clips_tab"))) {
                    selectedReelsTab = true
                } else if (
                    desc == "home" || txt == "home" ||
                    desc == "search and explore" || desc == "search" || txt == "search" ||
                    desc == "explore" || txt == "explore" ||
                    desc == "profile" || txt == "profile" ||
                    desc == "inbox" || txt == "inbox" ||
                    desc == "shop" || txt == "shop" ||
                    desc == "friends" || txt == "friends" ||
                    desc == "create" || txt == "create" ||
                    desc == "messages" || txt == "messages" ||
                    viewId.contains("feed_tab") ||
                    viewId.contains("search_tab") ||
                    viewId.contains("profile_tab") ||
                    viewId.contains("direct_tab")
                ) {
                    selectedNonReelTab = true
                }
            }

            // Detect full-screen vertical pager (ViewPager / RecyclerView >= 65% height & >= 75% width)
            val isExplicitPagerId = viewId.contains("clips_viewer_view_pager") ||
                viewId.contains("clips_viewer_pager") ||
                viewId.contains("reel_recycler") ||
                viewId.contains("feed_view_pager")
            if (isExplicitPagerId || nodeClass.contains("viewpager") || nodeClass.contains("recyclerview")) {
                node.getBoundsInScreen(rect)
                if (rect.height() >= minPagerHeight && rect.width() >= minPagerWidth && rect.width() > 0) {
                    foundFullScreenPager = true
                    val priority = when {
                        isExplicitPagerId -> 3
                        nodeClass.contains("viewpager") -> 2
                        else -> 1
                    }
                    if (priority > bestPagerPriority) {
                        bestPagerPriority = priority
                        bestPagerNode = node
                        bestPagerRect.set(rect)
                    }
                    if (pagerIndex == null) {
                        node.collectionItemInfo?.let { item ->
                            if (item.rowIndex >= 0) {
                                pagerIndex = item.rowIndex
                            }
                        }
                    }
                }
            } else if (pagerIndex == null && !foundHomeFeedMarker) {
                node.collectionItemInfo?.let { item ->
                    if (item.rowIndex >= 0) {
                        node.getBoundsInScreen(rect)
                        if (rect.height() >= minPagerHeight && (minPagerWidth == 0 || rect.width() >= minPagerWidth)) {
                            pagerIndex = item.rowIndex
                        }
                    }
                }
            }

            // Extract identifying tokens ONLY from visible non-nav content
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            if (text.isNotEmpty() || desc.isNotEmpty()) {
                val isAuthorId = viewId.contains("clips_author_username") ||
                    viewId.contains("reel_main_title") ||
                    viewId.contains("reel_channel_bar")
                val isPriorityNode = fingerprintIds.isNotEmpty() &&
                    viewId.isNotEmpty() &&
                    fingerprintIds.any { viewId.contains(it) }

                if (isAuthorId && text.length in 2..80) {
                    node.getBoundsInScreen(rect)
                    if (rect.bottom > 0 && rect.top < screenHeightPx) {
                        authorPositions.add(rect.centerY() to text.lowercase())
                    }
                }

                if (isPriorityNode) {
                    node.getBoundsInScreen(rect)
                    if (rect.bottom > 0 && rect.top < screenHeightPx) {
                        if (text.length in 2..160) priorityParts.add(text)
                        if (desc.length in 2..160) priorityParts.add(desc)
                    }
                } else {
                    node.getBoundsInScreen(rect)
                    if (rect.top >= 0 && rect.top < bottomChromeCutoff && rect.bottom <= screenHeightPx) {
                        if (text.length in 3..120) fallbackParts.add(text)
                        if (desc.length in 4..120) fallbackParts.add(desc)
                    }
                }
            }

            val count = node.childCount.coerceAtMost(24)
            for (i in 0 until count) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        val inViewer = when (platform) {
            TrackedPlatform.YOUTUBE -> {
                // Strict check so YouTube Home feed autoplay NEVER counts as a Short
                foundStrictViewerId || (classHintMatch && foundFullScreenPager)
            }
            TrackedPlatform.INSTAGRAM -> {
                when {
                    // Instagram Stories uses "reel_viewer_*" internally — never count or show pill on Stories!
                    foundStoryViewerId -> false
                    // Explicit full-screen Reels viewer (works when opened from Reels tab, DM, Home, or Explore!)
                    foundStrictViewerId -> true
                    // Unambiguously selected Reels bottom tab (never Home/Search/Profile!)
                    selectedReelsTab && !selectedNonReelTab -> true
                    // If user is explicitly on Home / Search / Profile / DM without a viewer root, NEVER count!
                    selectedNonReelTab || foundHomeFeedMarker -> false
                    // Otherwise require full-screen inline clips pager OR viewer Activity
                    foundFullScreenInlineReel && foundFullScreenPager -> true
                    classHintMatch -> true
                    else -> false
                }
            }
            TrackedPlatform.FACEBOOK, TrackedPlatform.SNAPCHAT -> {
                when {
                    foundStrictViewerId -> true
                    selectedNonReelTab -> false
                    selectedReelsTab && foundFullScreenPager -> true
                    classHintMatch && foundFullScreenPager -> true
                    else -> false
                }
            }
            TrackedPlatform.TIKTOK -> {
                when {
                    selectedNonReelTab -> false
                    foundStrictViewerId && foundFullScreenPager -> true
                    classHintMatch && foundFullScreenPager -> true
                    foundFullScreenPager -> true
                    else -> false
                }
            }
        }

        if (!inViewer) {
            return ReelSnapshot(inViewer = false)
        }

        val confidence = when {
            foundStrictViewerId -> DetectionConfidence.HIGH
            selectedReelsTab || foundFullScreenInlineReel || classHintMatch -> DetectionConfidence.MEDIUM
            else -> DetectionConfidence.MEDIUM
        }

        // Check dominant direct child inside the full-screen vertical pager (unwrapping ViewPager2 -> RecyclerView!)
        var resolvedIndex = pagerIndex
        var fromPager = false
        var resolvedPriority = priorityParts
        var resolvedFallback = fallbackParts
        var coverage = 1f

        val dominant = bestPagerNode?.let { pager ->
            findDominantPage(pager, bestPagerRect, screenHeightPx)
        }
        if (dominant != null) {
            coverage = dominant.coverage
            if (coverage < SETTLED_COVERAGE_THRESHOLD) {
                // Mid-swipe / half-swipe / peeking next reel — refuse to emit mixed tokens or count!
                return ReelSnapshot(
                    inViewer = true,
                    fingerprintHash = null,
                    pagerIndex = null,
                    tokens = emptySet(),
                    confidence = confidence,
                    isSettled = false,
                    pagerCoverage = coverage,
                    pagerIndexFromPager = false
                )
            }
            // Fully exposed dominant reel page! Isolate index & tokens strictly to this page.
            dominant.node.collectionItemInfo?.let { item ->
                if (item.rowIndex >= 0) {
                    resolvedIndex = item.rowIndex
                    fromPager = true
                }
            }
            val pagePriority = LinkedHashSet<String>()
            val pageFallback = LinkedHashSet<String>()
            collectPageTokens(
                pageRoot = dominant.node,
                fingerprintIds = fingerprintIds,
                screenHeightPx = screenHeightPx,
                bottomChromeCutoff = bottomChromeCutoff,
                priorityOut = pagePriority,
                fallbackOut = pageFallback
            )
            if (pagePriority.isNotEmpty() || pageFallback.isNotEmpty()) {
                resolvedPriority = pagePriority
                resolvedFallback = pageFallback
            }
        } else if (hasSplitAuthors(authorPositions, screenHeightPx)) {
            // Flattened tree fallback: two distinct creators/titles visible simultaneously -> mid-swipe!
            return ReelSnapshot(
                inViewer = true,
                fingerprintHash = null,
                pagerIndex = null,
                tokens = emptySet(),
                confidence = confidence,
                isSettled = false,
                pagerCoverage = 0.5f,
                pagerIndexFromPager = false
            )
        }

        val rawSource = if (resolvedPriority.isNotEmpty()) resolvedPriority else resolvedFallback
        val tokens = extractStableTokens(rawSource)

        val hashInput = buildString {
            if (tokens.isNotEmpty()) {
                append(tokens.sorted().joinToString("|"))
            }
            if (resolvedIndex != null) {
                append("#idx=").append(resolvedIndex)
            }
        }
        val hash = if (hashInput.isNotBlank()) sha256Short(hashInput) else null

        return ReelSnapshot(
            inViewer = true,
            fingerprintHash = hash,
            pagerIndex = resolvedIndex,
            tokens = tokens,
            confidence = confidence,
            isSettled = true,
            pagerCoverage = coverage,
            pagerIndexFromPager = fromPager
        )
    }

    /**
     * Dedicated YouTube Shorts detector tuned for modern YouTube Litho/Elements accessibility trees.
     * Kept strictly separate from Instagram so Instagram's accuracy is 100% untouched.
     */
    private fun inspectYouTubeShorts(
        root: AccessibilityNodeInfo?,
        className: String?,
        screenHeightPx: Int,
        screenWidthPx: Int
    ): ReelSnapshot {
        // Shorts are strictly vertical portrait — ignore landscape 16:9 videos.
        if (screenWidthPx > 0 && screenHeightPx > 0 && screenWidthPx > screenHeightPx) {
            return ReelSnapshot(inViewer = false)
        }

        val cls = className.orEmpty().lowercase()
        val classHintMatch = cls.contains("reelwatch") || cls.contains("shortsactivity") || cls.contains("shortswatch")

        if (root == null) {
            return if (classHintMatch) {
                ReelSnapshot(inViewer = true, confidence = DetectionConfidence.MEDIUM)
            } else {
                ReelSnapshot(inViewer = false)
            }
        }

        var hasStrongContainer = false
        var hasShortsChromeId = false
        var isStandardWatchPage = false
        var selectedShortsTab = false
        var selectedNonShortsTab = false
        var foundFullScreenPager = false
        var rightRailActionCount = 0
        var pagerIndex: Int? = null
        var bestPagerNode: AccessibilityNodeInfo? = null
        val bestPagerRect = Rect()
        var bestPagerPriority = 0

        val priorityParts = LinkedHashSet<String>()
        val fallbackParts = LinkedHashSet<String>()
        val rect = Rect()
        val minPagerHeight = (screenHeightPx * 0.55f).toInt().coerceAtLeast(380)
        val minPagerWidth = if (screenWidthPx > 0) (screenWidthPx * 0.72f).toInt() else 0
        val rightRailLeftCutoff = if (screenWidthPx > 0) (screenWidthPx * 0.65f).toInt() else 0
        val rightRailTopCutoff = (screenHeightPx * 0.25f).toInt()
        val bottomChromeCutoff = (screenHeightPx * 0.94f).toInt()

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < YOUTUBE_MAX_NODES) {
            val node = queue.removeFirst()
            visited++

            val isRoot = node === root
            if (!isRoot && !node.isVisibleToUser) {
                continue
            }

            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val nodeClass = node.className?.toString()?.lowercase().orEmpty()
            val rawText = node.text?.toString()?.trim().orEmpty()
            val rawDesc = node.contentDescription?.toString()?.trim().orEmpty()
            val textLower = rawText.lowercase()
            val descLower = rawDesc.lowercase()

            // Exclude standard 16:9 horizontal YouTube watch page
            if (!isStandardWatchPage) {
                val watchIdHit = viewId.isNotEmpty() && YOUTUBE_WATCH_PAGE_IDS.any { viewId.contains(it) }
                val watchLabelHit = textLower == "enter fullscreen" || descLower == "enter fullscreen" ||
                    descLower == "exit fullscreen" || descLower == "minimize player" ||
                    descLower == "collapse player" || descLower.startsWith("autoplay is ") ||
                    textLower == "up next"
                if (watchIdHit || watchLabelHit) {
                    isStandardWatchPage = true
                }
            }

            // Detect YouTube Shorts viewer containers & chrome IDs (no 55% height trap on chrome!)
            if (viewId.isNotEmpty()) {
                if (!hasStrongContainer) {
                    if (YOUTUBE_STRONG_CONTAINER_IDS.any { viewId.contains(it) }) {
                        hasStrongContainer = true
                    } else if (YOUTUBE_SIZED_CONTAINER_IDS.any { viewId.contains(it) }) {
                        node.getBoundsInScreen(rect)
                        if (rect.height() >= minPagerHeight && (minPagerWidth == 0 || rect.width() >= minPagerWidth)) {
                            hasStrongContainer = true
                        }
                    }
                }
                if (!hasShortsChromeId && YOUTUBE_SHORT_IDS.any { viewId.contains(it) }) {
                    hasShortsChromeId = true
                }
            }

            // Detect YouTube bottom navigation tab selection (was previously missing!)
            if (node.isSelected) {
                if (descLower == "shorts" || descLower.startsWith("shorts ") || textLower == "shorts" ||
                    viewId.contains("pivot_bar_shorts") || viewId.contains("shorts_tab")
                ) {
                    selectedShortsTab = true
                } else if (
                    descLower == "home" || textLower == "home" ||
                    descLower == "subscriptions" || textLower == "subscriptions" ||
                    descLower == "you" || textLower == "you" ||
                    descLower == "library" || textLower == "library" ||
                    descLower == "explore" || textLower == "explore"
                ) {
                    selectedNonShortsTab = true
                }
            }

            // Right vertical action rail detection (fallback when YouTube Litho hides resource IDs)
            if (rightRailLeftCutoff > 0 && (descLower.isNotEmpty() || textLower.isNotEmpty())) {
                val cue = descLower.ifEmpty { textLower }
                val isShortRailAction = cue.startsWith("like") ||
                    cue.startsWith("dislike") ||
                    cue.contains("comment") ||
                    cue.startsWith("share") ||
                    cue.contains("remix") ||
                    cue.contains("use this sound") ||
                    cue.contains("more actions") ||
                    cue.contains("pivot")
                if (isShortRailAction) {
                    node.getBoundsInScreen(rect)
                    if (rect.left >= rightRailLeftCutoff && rect.top >= rightRailTopCutoff && rect.bottom <= screenHeightPx) {
                        rightRailActionCount++
                    }
                }
            }

            // Skip comments RecyclerView so scrolling comments doesn't become the active Shorts pager
            val isCommentsContainer = viewId.contains("comment") || viewId.contains("engagement_panel") ||
                descLower.contains("comments")
            val isExplicitPagerId = viewId.contains("reel_recycler") || viewId.contains("shorts_pager")
            if (!isCommentsContainer && (isExplicitPagerId || nodeClass.contains("viewpager") || nodeClass.contains("recyclerview"))) {
                node.getBoundsInScreen(rect)
                if (rect.height() >= minPagerHeight && rect.width() >= minPagerWidth && rect.width() > 0) {
                    foundFullScreenPager = true
                    val priority = when {
                        isExplicitPagerId -> 3
                        nodeClass.contains("viewpager") -> 2
                        else -> 1
                    }
                    if (priority > bestPagerPriority) {
                        bestPagerPriority = priority
                        bestPagerNode = node
                        bestPagerRect.set(rect)
                    }
                    if (pagerIndex == null) {
                        node.collectionItemInfo?.let { item ->
                            if (item.rowIndex >= 0) {
                                pagerIndex = item.rowIndex
                            }
                        }
                    }
                }
            } else if (pagerIndex == null && !isCommentsContainer) {
                node.collectionItemInfo?.let { item ->
                    if (item.rowIndex >= 0) {
                        node.getBoundsInScreen(rect)
                        if (rect.height() >= minPagerHeight && (minPagerWidth == 0 || rect.width() >= minPagerWidth)) {
                            pagerIndex = item.rowIndex
                        }
                    }
                }
            }

            if (rawText.isNotEmpty() || rawDesc.isNotEmpty()) {
                val isPriorityNode = viewId.isNotEmpty() && YOUTUBE_FINGERPRINT_IDS.any { viewId.contains(it) }
                val hasAtHandle = rawText.contains("@") || rawDesc.contains("@")
                node.getBoundsInScreen(rect)
                if (rect.bottom > 0 && rect.top < screenHeightPx) {
                    if (isPriorityNode || hasAtHandle) {
                        if (rawText.length in 2..160) priorityParts.add(rawText)
                        if (rawDesc.length in 2..160) priorityParts.add(rawDesc)
                    } else if (rect.top >= 0 && rect.top < bottomChromeCutoff) {
                        if (rawText.length in 3..140) fallbackParts.add(rawText)
                        if (rawDesc.length in 4..140) fallbackParts.add(rawDesc)
                    }
                }
            }

            val count = node.childCount.coerceAtMost(40)
            for (i in 0 until count) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        val inViewer = shouldCountAsYouTubeShort(
            isStandardWatchPage = isStandardWatchPage,
            hasStrongShortsContainer = hasStrongContainer,
            selectedShortsTab = selectedShortsTab,
            selectedNonShortsTab = selectedNonShortsTab,
            hasShortsChromeId = hasShortsChromeId,
            rightRailActionCount = rightRailActionCount,
            foundFullScreenPager = foundFullScreenPager,
            classHintMatch = classHintMatch
        )
        if (!inViewer) {
            return ReelSnapshot(inViewer = false)
        }

        val confidence = if (hasStrongContainer || (selectedShortsTab && !selectedNonShortsTab)) {
            DetectionConfidence.HIGH
        } else {
            DetectionConfidence.MEDIUM
        }

        var resolvedIndex = pagerIndex
        var fromPager = false
        var resolvedPriority = priorityParts
        var resolvedFallback = fallbackParts
        var coverage = 1f

        val dominant = bestPagerNode?.let { pager ->
            findDominantPage(pager, bestPagerRect, screenHeightPx)
        }
        if (dominant != null) {
            coverage = dominant.coverage
            if (coverage < YOUTUBE_SETTLED_COVERAGE_THRESHOLD) {
                return ReelSnapshot(
                    inViewer = true,
                    fingerprintHash = null,
                    pagerIndex = null,
                    tokens = emptySet(),
                    confidence = confidence,
                    isSettled = false,
                    pagerCoverage = coverage,
                    pagerIndexFromPager = false
                )
            }
            dominant.node.collectionItemInfo?.let { item ->
                if (item.rowIndex >= 0) {
                    resolvedIndex = item.rowIndex
                    fromPager = true
                }
            }
            val pagePriority = LinkedHashSet<String>()
            val pageFallback = LinkedHashSet<String>()
            collectYouTubePageTokens(
                pageRoot = dominant.node,
                screenHeightPx = screenHeightPx,
                bottomChromeCutoff = bottomChromeCutoff,
                priorityOut = pagePriority,
                fallbackOut = pageFallback
            )
            if (pagePriority.isNotEmpty() || pageFallback.isNotEmpty()) {
                resolvedPriority = pagePriority
                resolvedFallback = pageFallback
            }
        }

        // Combine priority (@handle + Shorts title/channel IDs) with cleaned fallback so short-titled
        // Shorts still carry unique fingerprints even when Litho strips IDs.
        val combinedSource = if (resolvedPriority.isNotEmpty()) {
            val merged = LinkedHashSet<String>()
            merged.addAll(resolvedPriority)
            if (resolvedPriority.size < 3) merged.addAll(resolvedFallback)
            merged
        } else {
            resolvedFallback
        }
        val tokens = extractYouTubeStableTokens(combinedSource)

        val hashInput = buildString {
            if (tokens.isNotEmpty()) {
                append(tokens.sorted().joinToString("|"))
            }
            if (resolvedIndex != null) {
                append("#yt=").append(resolvedIndex)
            }
        }
        val hash = if (hashInput.isNotBlank()) sha256Short(hashInput) else null

        return ReelSnapshot(
            inViewer = true,
            fingerprintHash = hash,
            pagerIndex = resolvedIndex,
            tokens = tokens,
            confidence = confidence,
            isSettled = true,
            pagerCoverage = coverage,
            pagerIndexFromPager = fromPager
        )
    }

    internal fun shouldCountAsYouTubeShort(
        isStandardWatchPage: Boolean,
        hasStrongShortsContainer: Boolean,
        selectedShortsTab: Boolean,
        selectedNonShortsTab: Boolean,
        hasShortsChromeId: Boolean,
        rightRailActionCount: Int,
        foundFullScreenPager: Boolean,
        classHintMatch: Boolean
    ): Boolean = when {
        isStandardWatchPage -> false
        hasStrongShortsContainer -> true
        selectedShortsTab && !selectedNonShortsTab -> true
        selectedNonShortsTab -> false
        hasShortsChromeId -> true
        rightRailActionCount >= 3 && foundFullScreenPager -> true
        classHintMatch && (foundFullScreenPager || rightRailActionCount >= 2) -> true
        else -> false
    }

    private fun collectYouTubePageTokens(
        pageRoot: AccessibilityNodeInfo,
        screenHeightPx: Int,
        bottomChromeCutoff: Int,
        priorityOut: LinkedHashSet<String>,
        fallbackOut: LinkedHashSet<String>
    ) {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(pageRoot)
        var visited = 0
        val rect = Rect()
        while (queue.isNotEmpty() && visited < YOUTUBE_PAGE_SUBTREE_MAX_NODES) {
            val node = queue.removeFirst()
            visited++
            if (node !== pageRoot && !node.isVisibleToUser) continue

            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            if (text.isNotEmpty() || desc.isNotEmpty()) {
                val isPriority = (viewId.isNotEmpty() && YOUTUBE_FINGERPRINT_IDS.any { viewId.contains(it) }) ||
                    text.contains("@") || desc.contains("@")
                node.getBoundsInScreen(rect)
                if (isPriority) {
                    if (rect.bottom > 0 && rect.top < screenHeightPx) {
                        if (text.length in 2..160) priorityOut.add(text)
                        if (desc.length in 2..160) priorityOut.add(desc)
                    }
                } else if (rect.top >= 0 && rect.top < bottomChromeCutoff && rect.bottom <= screenHeightPx) {
                    if (text.length in 3..140) fallbackOut.add(text)
                    if (desc.length in 4..140) fallbackOut.add(desc)
                }
            }
            val n = node.childCount.coerceAtMost(32)
            for (i in 0 until n) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
    }

    /**
     * YouTube Shorts-specific token cleaner that removes noisy Litho accessibility boilerplate
     * (like "Like this video along with 123,456 other people") while keeping creator @handles,
     * channel names, and Short titles intact so consecutive Shorts never falsely dedup.
     */
    internal fun extractYouTubeStableTokens(parts: Collection<String>): Set<String> {
        val result = LinkedHashSet<String>()
        val tokenRegex = Regex("[a-zA-Z0-9_@]{3,}")
        val volatileNumberRegex = Regex("^\\d+[kmb]?$")
        val metricLineRegex = Regex("^[\\d.,]+\\s*[kmb]?\\s*(likes?|dislikes?|comments?|views?|replies?|subscribers?)\\b.*$")

        for (raw in parts) {
            var cleaned = raw.trim().lowercase()
            if (cleaned.isEmpty()) continue
            if (cleaned.matches(Regex("^\\d+\\s*/\\s*\\d+$")) || cleaned.matches(Regex("^\\d+:\\d+$"))) {
                continue
            }
            if (cleaned.startsWith("like this video") ||
                cleaned.startsWith("dislike this video") ||
                cleaned.startsWith("share this video") ||
                cleaned.startsWith("remix this") ||
                cleaned.startsWith("use this sound") ||
                cleaned.startsWith("view comments") ||
                cleaned.startsWith("turn on captions") ||
                cleaned.startsWith("save to playlist") ||
                cleaned.startsWith("tap to ") ||
                cleaned.startsWith("seek slider") ||
                cleaned.startsWith("not interested") ||
                cleaned == "original sound" ||
                cleaned == "more actions" ||
                cleaned == "shorts player" ||
                metricLineRegex.matches(cleaned)
            ) {
                continue
            }
            // Strip accessibility action prefixes while keeping the creator/channel identity!
            cleaned = cleaned
                .removePrefix("subscribe to ")
                .removePrefix("subscribed to ")
                .removePrefix("unsubscribe from ")
                .removePrefix("go to channel ")
                .removePrefix("open channel ")
                .removePrefix("original sound by ")
                .removePrefix("sound by ")

            for (match in tokenRegex.findAll(cleaned)) {
                val word = match.value
                if (word in YOUTUBE_STOP_WORDS) continue
                if (volatileNumberRegex.matches(word)) continue
                result.add(word)
                if (result.size >= 40) return result
            }
        }
        return result
    }

    private data class DominantPage(
        val node: AccessibilityNodeInfo,
        val coverage: Float
    )

    private fun findDominantPage(
        pager: AccessibilityNodeInfo,
        pagerRect: Rect,
        screenHeightPx: Int
    ): DominantPage? {
        var container = pager
        val containerRect = Rect(pagerRect)

        // Unwrap up to 2 nested full-screen pager wrappers (e.g. ViewPager2 -> internal RecyclerView -> pages)
        repeat(2) {
            val topBound = containerRect.top.coerceAtLeast(0)
            val bottomBound = containerRect.bottom.coerceAtMost(screenHeightPx)
            val contH = (bottomBound - topBound).coerceAtLeast(1)
            val minChildW = (containerRect.width() * 0.65f).toInt()

            var bestChild: AccessibilityNodeInfo? = null
            var bestCov = 0f
            var visibleFullWidthCount = 0
            val childRect = Rect()

            val n = container.childCount.coerceAtMost(12)
            for (i in 0 until n) {
                val child = container.getChild(i) ?: continue
                if (!child.isVisibleToUser) continue
                child.getBoundsInScreen(childRect)
                if (childRect.width() < minChildW) continue
                val visTop = childRect.top.coerceIn(topBound, bottomBound)
                val visBottom = childRect.bottom.coerceIn(topBound, bottomBound)
                val visH = (visBottom - visTop).coerceAtLeast(0)
                if (visH <= 0) continue
                visibleFullWidthCount++
                val cov = visH.toFloat() / contH.toFloat()
                if (cov > bestCov) {
                    bestCov = cov
                    bestChild = child
                }
            }

            if (bestChild == null) return null

            val cls = bestChild.className?.toString()?.lowercase().orEmpty()
            val isInnerPager = visibleFullWidthCount == 1 &&
                bestCov >= 0.90f &&
                (cls.contains("recyclerview") || cls.contains("viewpager"))
            if (isInnerPager) {
                container = bestChild
                bestChild.getBoundsInScreen(containerRect)
            } else {
                return DominantPage(bestChild, bestCov)
            }
        }
        return null
    }

    private fun collectPageTokens(
        pageRoot: AccessibilityNodeInfo,
        fingerprintIds: List<String>,
        screenHeightPx: Int,
        bottomChromeCutoff: Int,
        priorityOut: LinkedHashSet<String>,
        fallbackOut: LinkedHashSet<String>
    ) {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(pageRoot)
        var visited = 0
        val rect = Rect()
        while (queue.isNotEmpty() && visited < PAGE_SUBTREE_MAX_NODES) {
            val node = queue.removeFirst()
            visited++
            if (node !== pageRoot && !node.isVisibleToUser) continue

            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            if (text.isNotEmpty() || desc.isNotEmpty()) {
                val isPriority = fingerprintIds.isNotEmpty() &&
                    viewId.isNotEmpty() &&
                    fingerprintIds.any { viewId.contains(it) }
                node.getBoundsInScreen(rect)
                if (isPriority) {
                    if (rect.bottom > 0 && rect.top < screenHeightPx) {
                        if (text.length in 2..160) priorityOut.add(text)
                        if (desc.length in 2..160) priorityOut.add(desc)
                    }
                } else if (rect.top >= 0 && rect.top < bottomChromeCutoff && rect.bottom <= screenHeightPx) {
                    if (text.length in 3..120) fallbackOut.add(text)
                    if (desc.length in 4..120) fallbackOut.add(desc)
                }
            }
            val n = node.childCount.coerceAtMost(20)
            for (i in 0 until n) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
    }

    private fun hasSplitAuthors(
        authorPositions: List<Pair<Int, String>>,
        screenHeightPx: Int
    ): Boolean {
        if (authorPositions.size < 2) return false
        val minSeparation = (screenHeightPx * 0.22f).toInt().coerceAtLeast(250)
        for (i in 0 until authorPositions.size) {
            for (j in i + 1 until authorPositions.size) {
                val (y1, t1) = authorPositions[i]
                val (y2, t2) = authorPositions[j]
                if (t1 != t2 && kotlin.math.abs(y1 - y2) >= minSeparation) {
                    return true
                }
            }
        }
        return false
    }

    /**
     * Backwards-compatible quick helper for blocking checks.
     */
    fun isInShortFormPlayer(
        platform: TrackedPlatform,
        root: AccessibilityNodeInfo?,
        className: String?,
        screenHeightPx: Int = 2200,
        screenWidthPx: Int = 0
    ): Boolean = inspect(platform, root, className, screenHeightPx, screenWidthPx).inViewer

    internal fun isInstagramStoryClass(classNameLower: String): Boolean =
        classNameLower.contains("reelviewer") ||
            classNameLower.contains("reelviewactivity") ||
            classNameLower.contains("reelviewfragment") ||
            classNameLower.contains("storyviewer") ||
            classNameLower.contains("storiesviewer") ||
            classNameLower.contains("showreel") ||
            classNameLower.contains("storiesactivity") ||
            classNameLower.contains("storyactivity") ||
            classNameLower.contains("highlightviewer")

    /**
     * Semantic + geometry fallback so Instagram Stories are excluded even when Instagram
     * obfuscates or omits resource IDs (Litho/Compose/reshared Reels inside Stories).
     */
    internal fun isInstagramStoryUiCue(
        textLower: String,
        descLower: String,
        hintLower: String,
        isEditText: Boolean,
        isProgressLike: Boolean,
        topPx: Int,
        bottomPx: Int,
        widthPx: Int,
        heightPx: Int,
        screenHeightPx: Int,
        screenWidthPx: Int
    ): Boolean {
        if (screenHeightPx <= 0) return false
        val anyGlobalCue = listOf(textLower, descLower).any { s ->
            s.contains("pause story") ||
                s.contains("next story") ||
                s.contains("previous story") ||
                s.contains("mute story") ||
                s.contains("unmute story") ||
                s.contains("stop watching story")
        }
        if (anyGlobalCue) return true

        // Stories ALWAYS have a thin horizontal progress bar across the top; Reels puts it at the bottom.
        if (isProgressLike && screenWidthPx > 0 &&
            topPx >= 0 && bottomPx <= (screenHeightPx * 0.16f).toInt() &&
            widthPx >= (screenWidthPx * 0.55f).toInt() &&
            heightPx in 1..(screenHeightPx * 0.05f).toInt()
        ) {
            return true
        }

        // Bottom reply bar ("Send message", "Reply to ...") is exclusive to Stories/DMs, never Reels.
        if (topPx >= (screenHeightPx * 0.70f).toInt()) {
            val replyCandidates = listOf(textLower, descLower, hintLower)
            if (isEditText && replyCandidates.any { it.contains("send message") || it.contains("reply") }) {
                return true
            }
            if (replyCandidates.any {
                    it == "send message" ||
                        it.startsWith("send message ") ||
                        it.startsWith("reply to ") ||
                        it == "add to your story" ||
                        it == "share to story"
                }
            ) {
                return true
            }
        }

        // Top Story header markers
        if (topPx <= (screenHeightPx * 0.18f).toInt()) {
            val headerCandidates = listOf(textLower, descLower)
            if (headerCandidates.any {
                    it == "your story" ||
                        it == "close friends" ||
                        it.startsWith("story of ") ||
                        it == "sponsored story" ||
                        it == "add to highlight"
                }
            ) {
                return true
            }
        }

        return false
    }

    internal fun isInstagramStoryViewId(viewIdLower: String): Boolean =
        INSTAGRAM_STORY_VIEWER_IDS.any { viewIdLower.contains(it) }

    internal fun isInstagramReelsViewerId(viewIdLower: String): Boolean =
        !isInstagramStoryViewId(viewIdLower) && INSTAGRAM_VIEWER_IDS.any { viewIdLower.contains(it) }

    /**
     * Strips volatile counters ("53K", "1,035", "1/3", "2h ago") and UI chrome words
     * so ticking like/comment counters or caption expansion don't look like a new reel.
     */
    internal fun extractStableTokens(parts: Collection<String>): Set<String> {
        val result = LinkedHashSet<String>()
        val tokenRegex = Regex("[a-zA-Z0-9_@]{3,}")
        val volatileNumberRegex = Regex("^\\d+[kmb]?$")
        for (part in parts) {
            // Skip carousel indicators like "1/3" or pure timestamps like "0:12"
            if (part.matches(Regex("^\\d+\\s*/\\s*\\d+$")) || part.matches(Regex("^\\d+:\\d+$"))) {
                continue
            }
            for (match in tokenRegex.findAll(part.lowercase())) {
                val word = match.value
                if (word in STOP_WORDS) continue
                if (volatileNumberRegex.matches(word)) continue
                result.add(word)
                if (result.size >= 36) return result
            }
        }
        return result
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val hex = StringBuilder(16)
        for (i in 0 until 8) {
            hex.append(String.format("%02x", digest[i]))
        }
        return hex.toString()
    }
}

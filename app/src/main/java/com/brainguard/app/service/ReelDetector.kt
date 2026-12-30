package com.brainguard.app.service

import android.graphics.Rect
import android.os.Build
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
    val pagerIndexFromPager: Boolean = false,
    val isExcludedItem: Boolean = false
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
    private const val YOUTUBE_MAX_NODES = 1800
    private const val PAGE_SUBTREE_MAX_NODES = 180
    private const val YOUTUBE_PAGE_SUBTREE_MAX_NODES = 340
    private const val SETTLED_COVERAGE_THRESHOLD = 0.85f
    private const val YOUTUBE_SETTLED_COVERAGE_THRESHOLD = 0.78f

    // Hoisted token/counter regexes to avoid per-snapshot Regex compilation on hot paths
    private val TOKEN_REGEX = Regex("""[a-zA-Z0-9_@]{3,}""")
    private val VOLATILE_NUMBER_REGEX = Regex("""^\d+[kmb]?$""")
    private val RATIO_INDICATOR_REGEX = Regex("""^\d+\s*/\s*\d+$""")
    private val TIMESTAMP_REGEX = Regex("""^\d+:\d+$""")
    private val YOUTUBE_METRIC_LINE_REGEX = Regex(
        """^[\d.,]+\s*[kmb]?\s*(likes?|dislikes?|comments?|views?|replies?|subscribers?)\b.*$"""
    )

    @Suppress("DEPRECATION")
    internal fun recycleIfNeeded(node: AccessibilityNodeInfo?) {
        if (node != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            try {
                node.recycle()
            } catch (_: IllegalStateException) {
                // Already recycled
            }
        }
    }

    private fun recycleRemaining(
        queue: ArrayDeque<AccessibilityNodeInfo>,
        root: AccessibilityNodeInfo,
        keep: AccessibilityNodeInfo? = null
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            queue.clear()
            return
        }
        while (queue.isNotEmpty()) {
            val n = queue.removeFirst()
            if (n !== root && n !== keep) {
                recycleIfNeeded(n)
            }
        }
    }

    private fun recycleAllUnique(
        nodes: List<AccessibilityNodeInfo>,
        exclude: AccessibilityNodeInfo
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU || nodes.isEmpty()) return
        val seen = java.util.Collections.newSetFromMap(
            java.util.IdentityHashMap<AccessibilityNodeInfo, Boolean>(nodes.size)
        )
        for (i in 0 until nodes.size) {
            val n = nodes[i]
            if (n !== exclude && seen.add(n)) {
                recycleIfNeeded(n)
            }
        }
    }

    private fun findNodesByViewIdSafe(
        root: AccessibilityNodeInfo,
        fullId: String,
        acquiredOut: ArrayList<AccessibilityNodeInfo>?
    ): List<AccessibilityNodeInfo> {
        val found = try {
            root.findAccessibilityNodeInfosByViewId(fullId)
        } catch (_: IllegalStateException) {
            return emptyList()
        } ?: return emptyList()
        if (acquiredOut != null && found.isNotEmpty()) {
            acquiredOut.addAll(found)
        }
        return found
    }

    // Zero-allocation CharSequence case-insensitive helpers (needle/prefix/suffix/bLower must be lowercase).
    internal fun containsIgnoreCase(
        haystack: CharSequence?,
        needleLower: String,
        startIndex: Int = 0
    ): Boolean {
        if (haystack == null) return false
        val hLen = haystack.length
        val nLen = needleLower.length
        if (nLen == 0) return true
        if (startIndex < 0 || startIndex + nLen > hLen) return false
        outer@ for (i in startIndex..(hLen - nLen)) {
            for (j in 0 until nLen) {
                if (haystack[i + j].lowercaseChar() != needleLower[j]) continue@outer
            }
            return true
        }
        return false
    }

    internal fun startsWithIgnoreCase(haystack: CharSequence?, prefixLower: String): Boolean {
        if (haystack == null) return false
        val pLen = prefixLower.length
        if (pLen > haystack.length) return false
        for (i in 0 until pLen) {
            if (haystack[i].lowercaseChar() != prefixLower[i]) return false
        }
        return true
    }

    internal fun endsWithIgnoreCase(haystack: CharSequence?, suffixLower: String): Boolean {
        if (haystack == null) return false
        val hLen = haystack.length
        val sLen = suffixLower.length
        if (sLen > hLen) return false
        val offset = hLen - sLen
        for (i in 0 until sLen) {
            if (haystack[offset + i].lowercaseChar() != suffixLower[i]) return false
        }
        return true
    }

    internal fun equalsIgnoreCase(a: CharSequence?, bLower: String): Boolean {
        if (a == null) return false
        if (a.length != bLower.length) return false
        for (i in bLower.indices) {
            if (a[i].lowercaseChar() != bLower[i]) return false
        }
        return true
    }

    private fun containsAnyIgnoreCase(
        haystack: CharSequence?,
        needlesLower: List<String>,
        startIndex: Int = 0
    ): Boolean {
        if (haystack == null || haystack.isEmpty()) return false
        for (i in 0 until needlesLower.size) {
            if (containsIgnoreCase(haystack, needlesLower[i], startIndex)) return true
        }
        return false
    }

    private fun isNullOrBlankCharSeq(cs: CharSequence?): Boolean {
        if (cs == null || cs.isEmpty()) return true
        for (i in 0 until cs.length) {
            if (!cs[i].isWhitespace()) return false
        }
        return true
    }

    private fun trimmedLength(cs: CharSequence?): Int {
        if (cs == null) return 0
        var start = 0
        var end = cs.length
        while (start < end && cs[start].isWhitespace()) start++
        while (end > start && cs[end - 1].isWhitespace()) end--
        return end - start
    }

    private fun equalsTrimmedIgnoreCase(cs: CharSequence?, targetLower: String): Boolean {
        if (cs == null) return false
        val len = cs.length
        var start = 0
        while (start < len && cs[start].isWhitespace()) start++
        var end = len
        while (end > start && cs[end - 1].isWhitespace()) end--
        if (end - start != targetLower.length) return false
        for (i in targetLower.indices) {
            if (cs[start + i].lowercaseChar() != targetLower[i]) return false
        }
        return true
    }

    private fun startsWithTrimmedIgnoreCase(cs: CharSequence?, prefixLower: String): Boolean {
        if (cs == null) return false
        val len = cs.length
        var start = 0
        while (start < len && cs[start].isWhitespace()) start++
        var end = len
        while (end > start && cs[end - 1].isWhitespace()) end--
        if (end - start < prefixLower.length) return false
        for (i in prefixLower.indices) {
            if (cs[start + i].lowercaseChar() != prefixLower[i]) return false
        }
        return true
    }

    private fun idNameStartIndex(viewId: CharSequence): Int {
        val len = viewId.length
        if (len < 4) return 0
        for (i in 0..(len - 4)) {
            if (viewId[i] == ':' && viewId[i + 1] == 'i' && viewId[i + 2] == 'd' && viewId[i + 3] == '/') {
                return i + 4
            }
        }
        return 0
    }

    // Strict full-screen Reels pager IDs on Instagram (only these override non-reel page markers!)
    private val INSTAGRAM_STRICT_PAGER_IDS = listOf(
        "clips_viewer_view_pager",
        "clips_viewer_pager"
    )

    // Exact Story progress bar IDs already in INSTAGRAM_HARD_STORY_VIEWER_IDS for fast-path exclusion checks.
    private val INSTAGRAM_FAST_PATH_STORY_IDS = listOf(
        "segmented_progress_bar",
        "viewer_progress_bar"
    )

    // Secondary Reels viewer layout IDs (must be near-fullscreen and never override Home/Profile/Audio!)
    private val INSTAGRAM_SECONDARY_VIEWER_IDS = listOf(
        "clips_viewer_video_layout",
        "clips_viewer_media_info",
        "clips_viewer_root",
        "clips_viewer_container",
        "clips_viewer_clips_layout",
        "direct_clips_viewer"
    )

    private val INSTAGRAM_VIEWER_IDS = INSTAGRAM_STRICT_PAGER_IDS + INSTAGRAM_SECONDARY_VIEWER_IDS

    // Bottom reply composer IDs shared between Stories, DM chats, and full-screen Instagram DM Reels.
    // These must NOT abort inspection before checking for clips_viewer_*!
    private val INSTAGRAM_REPLY_COMPOSER_IDS = listOf(
        "message_composer",
        "direct_reply_composer",
        "reply_bar"
    )

    // Hard Instagram Stories viewer IDs ("reel_*" is Stories internally in Instagram Android, whereas Reels is "clips_*")
    private val INSTAGRAM_HARD_STORY_VIEWER_IDS = listOf(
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
        "highlight_viewer",
        "story_highlight",
        "viewer_progress_bar"
    )

    private val INSTAGRAM_STORY_VIEWER_IDS = INSTAGRAM_HARD_STORY_VIEWER_IDS + INSTAGRAM_REPLY_COMPOSER_IDS

    // Secondary IDs that CAN appear on inline suggested reels in the Home feed unless full-screen
    private val INSTAGRAM_INLINE_REEL_IDS = listOf(
        "clips_video_container",
        "clips_author_username",
        "clips_ufi",
        "clips_caption",
        "clips_media_info"
    )

    // Non-Reels-viewer Instagram surfaces (Home feed, Profile, Audio page, Search/Explore, DMs)
    private val INSTAGRAM_HOME_FEED_IDS = listOf(
        "row_feed_photo_profile_name",
        "row_feed_profile_header",
        "row_feed_",
        "feed_list",
        "feed_action_bar",
        "refreshable_feed",
        "stories_tray",
        "reel_tray_container",
        "profile_header",
        "row_profile_header",
        "profile_tabs",
        "profile_tab_layout",
        "profile_bio",
        "audio_page_",
        "clips_audio_page",
        "music_page_",
        "audio_browser",
        "action_bar_search_edit_text",
        "direct_thread",
        "row_thread_",
        "explore_grid",
        "clips_grid_item"
    )

    private val INSTAGRAM_FINGERPRINT_IDS = listOf(
        "clips_author_username",
        "clips_caption",
        "clips_media_info",
        "clips_music",
        "clips_audio"
    )

    private const val INSTAGRAM_PAGE_SUBTREE_MAX_NODES = 320

    // Ad / sponsored resource ID patterns inside Instagram Reels (never matches load_, read_, thread_, head_, etc.)
    private val INSTAGRAM_AD_VIEW_ID_REGEX = Regex(
        """(^|_)(clips_ad|clips_sponsored|clips_viewer_ad|clips_viewer_sponsored|reels_ad|reel_ad|video_ad|shopping_ad|igtv_ad|sponsored_(label|text|badge|indicator|tag|banner|attribution|header|footer|overlay|pill|chip|info|view|container|disclaimer)|(ad|ads)_(cta|badge|label|tag|pill|chip|disclosure|disclaimer|attribution|transparency|header|footer|overlay|banner|subtitle|media_info|carousel|ufi|sponsored))(_|$)""",
        RegexOption.IGNORE_CASE
    )

    private val INSTAGRAM_SUGGESTION_VIEW_IDS = listOf(
        "suggested_users",
        "suggested_user_",
        "clips_netego",
        "clips_su_",
        "in_feed_su",
        "su_card",
        "follow_chaining",
        "chaining_upsell",
        "pymk",
        "discover_people",
        "people_you_may_know",
        "follow_suggestion",
        "suggested_accounts",
        "account_recommendation",
        "netego_card",
        "netego_header",
        "netego_container",
        "netego_unit",
        "netego_carousel",
        "netego_reels",
        "netego_"
    )

    private val INSTAGRAM_AD_EXACT_LABELS = setOf(
        "sponsored",
        "sponsored post",
        "sponsored reel",
        "sponsored video",
        "sponsored ad",
        "paid ad",
        "about this ad",
        "why you're seeing this ad",
        "why am i seeing this ad",
        "hide ad",
        "report ad",
        "ad info",
        "advertisement"
    )

    private val INSTAGRAM_SPONSORED_PREFIX_REGEX = Regex("""^sponsored\s*[·•,\n\-—]\s*.*$""")
    private val INSTAGRAM_SPONSORED_SUFFIX_REGEX = Regex("""^[^,\n·•]{1,40}\s*[·•,\n]\s*sponsored$""")
    private val INSTAGRAM_AD_PREFIX_REGEX = Regex("""^ad\s*[·•]\s*.*$""")

    private val INSTAGRAM_AD_CTA_EXACT = setOf(
        "shop now",
        "install now",
        "learn more",
        "book now",
        "get quote",
        "apply now",
        "order now",
        "contact us",
        "play game",
        "use app",
        "open app",
        "visit website",
        "visit site",
        "get offer",
        "buy now",
        "sign up",
        "download now",
        "send whatsapp message",
        "get directions",
        "watch more"
    )

    private val INSTAGRAM_SUGGESTION_STRONG_HEADERS = setOf(
        "people you may know",
        "discover people",
        "suggested accounts",
        "suggested creators",
        "accounts to follow",
        "creators to follow",
        "follow suggestions",
        "find people to follow",
        "who to follow",
        "find friends on instagram",
        "connect with people",
        "connect with friends",
        "find facebook friends",
        "connect to facebook",
        "sync contacts",
        "connect your contacts",
        "popular creators",
        "suggested for you to follow",
        "more accounts to follow",
        "people to follow",
        "you're all caught up",
        "you are all caught up"
    )

    private val INSTAGRAM_FOLLOW_USER_REGEX = Regex("""^follow\s+@?[a-z0-9._]{2,30}$""")
    private val INSTAGRAM_FOLLOW_STOP_TARGETS = setOf(
        "me", "us", "for", "more", "along", "this", "the", "on", "my", "our",
        "to", "him", "her", "them", "you", "now", "if", "here", "there", "link",
        "links", "tip", "tips", "back"
    )

    private val YOUTUBE_STRONG_CONTAINER_IDS = listOf(
        "reel_player_page_container",
        "reel_watch_fragment_root",
        "reel_watch_fragment",
        "shorts_player",
        "shorts_player_view",
        "reel_watch_player",
        "reel_player_overlay",
        "reel_player_overlay_container",
        "reel_player_page",
        "shorts_watch",
        "shorts_watch_page",
        "reel_vod_player"
    )

    private val YOUTUBE_SIZED_CONTAINER_IDS = listOf(
        "reel_recycler",
        "shorts_container",
        "reel_container",
        "shorts_feed",
        "shorts_surface"
    )

    private val YOUTUBE_PROGRESS_BAR_IDS = listOf(
        "reel_progress_bar",
        "reel_time_bar"
    )

    // Strictly Shorts-player chrome IDs (excludes bottom-nav/shelf-ambiguous IDs like
    // reel_pivot_button, shorts_pivot_button, reel_navigation, reel_scrim, reel_channel_bar)
    private val YOUTUBE_SHORT_IDS = YOUTUBE_STRONG_CONTAINER_IDS + YOUTUBE_SIZED_CONTAINER_IDS + YOUTUBE_PROGRESS_BAR_IDS + listOf(
        "reel_player_underlay",
        "reel_right_action_bar",
        "reel_dyn_like",
        "reel_dyn_share",
        "reel_dyn_comment",
        "reel_dyn_remix",
        "reel_multi_format_link",
        "reel_main_title",
        "reel_sound_metadata",
        "reel_player_header"
    )

    // Non-player subtrees (bottom nav bar, Home/Profile Shorts carousels/shelves, account & channel headers).
    // Descendants inside these zones must never trigger Shorts container/chrome/right-rail signals or tokens.
    private val YOUTUBE_NON_PLAYER_ZONE_IDS = listOf(
        "pivot_bar",
        "bottom_navigation",
        "navigation_bar",
        "reel_shelf",
        "shorts_shelf",
        "reel_multiple_items_shelf",
        "reel_item_container",
        "shorts_grid",
        "shelf_header",
        "chip_cloud",
        "feed_filter_bar",
        "account_menu",
        "account_switcher",
        "account_header",
        "account_list",
        "channel_header",
        "channel_profile",
        "channel_tab",
        "channel_metadata",
        "channel_banner",
        "channel_sub_menu",
        "c4_tabbed_header",
        "browse_header",
        "profile_header",
        "library_page",
        "you_tab_content",
        "settings_container",
        "manage_account"
    )

    private val YOUTUBE_PROFILE_ACCOUNT_IDS = listOf(
        "account_menu",
        "account_switcher",
        "account_header",
        "account_list",
        "channel_header",
        "channel_profile",
        "channel_tab",
        "channel_metadata",
        "channel_banner",
        "channel_sub_menu",
        "c4_tabbed_header",
        "browse_header",
        "profile_header",
        "library_page",
        "you_tab_content",
        "settings_container",
        "manage_account"
    )

    private val YOUTUBE_NON_SHORTS_FEED_IDS = listOf(
        "feed_filter_bar",
        "chip_cloud",
        "reel_multiple_items_shelf",
        "shorts_shelf",
        "reel_shelf",
        "shorts_grid",
        "search_edit_text",
        "search_box",
        "browse_tab_layout"
    )

    // Subset of existing YOUTUBE_NON_SHORTS_FEED_IDS / YOUTUBE_PROFILE_ACCOUNT_IDS for early-exit ViewId fast-path.
    private val YOUTUBE_FAST_PATH_NEGATIVE_IDS = listOf(
        "feed_filter_bar",
        "chip_cloud",
        "reel_multiple_items_shelf",
        "shorts_shelf",
        "c4_tabbed_header",
        "account_menu"
    )

    private val YOUTUBE_PROFILE_ACCOUNT_PHRASES = setOf(
        "view channel",
        "switch account",
        "google account",
        "manage your google account",
        "turn on incognito",
        "your data in youtube",
        "help & feedback",
        "watch history",
        "your videos",
        "your movies",
        "movies & tv",
        "your clips",
        "your downloads",
        "create a channel",
        "liked videos",
        "watch later",
        "get youtube premium",
        "time watched",
        "paid memberships",
        "purchases and memberships",
        "manage subscriptions",
        "edit channel",
        "customize channel",
        "manage videos",
        "more about this channel",
        "about this channel",
        "join this channel",
        "become a member",
        "no subscribers"
    )

    private val YOUTUBE_CHANNEL_TAB_LABELS = setOf(
        "home", "videos", "shorts", "live", "playlists", "podcasts", "posts",
        "community", "releases", "store", "featured", "about", "channels",
        "streams", "mixes", "membership", "memberships"
    )

    private val YOUTUBE_CHANNEL_SORT_LABELS = setOf(
        "latest", "popular", "oldest", "recently uploaded"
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

    // Exclude floaty_bar_controls so a minimized regular video behind Shorts never disables Shorts detection.
    private val YOUTUBE_WATCH_PAGE_IDS = listOf(
        "watch_while_time_bar",
        "fullscreen_button",
        "player_collapse_button"
    )

    private val YOUTUBE_STOP_WORDS = setOf(
        "like", "likes", "liked", "unlike", "dislike", "dislikes", "disliked",
        "comment", "comments", "share", "shares",
        "remix", "sound", "sounds", "music", "original", "audio", "shorts", "short", "video",
        "videos", "youtube", "subscribe", "subscribed", "channel", "view", "views", "reply",
        "replies", "more", "actions", "action", "menu", "options", "close", "back", "pause",
        "play", "mute", "unmute", "captions", "caption", "transcript", "description", "save",
        "saved", "playlist", "playlists", "copy", "link", "report", "interested", "not", "live", "chat",
        "shopping", "products", "product", "tagged", "download", "downloads", "offline", "seek", "slider",
        "elapsed", "duration", "time", "total", "percent", "million", "thousand", "hundred",
        "hour", "hours", "minute", "minutes", "second", "seconds", "day", "days", "week",
        "weeks", "month", "months", "year", "years", "ago", "new", "tap", "player", "pivot",
        "people", "other", "along", "with", "this", "that", "from", "your", "about", "home",
        "subscriptions", "search", "explore", "library", "you", "create", "follow", "following",
        "sponsored", "suggested", "turn", "use", "button", "open", "full", "screen", "next",
        "previous", "reel", "reels", "account", "profile", "history", "settings", "notifications",
        "morphe", "revanced", "sponsorblock", "sponsor", "segment", "skip", "intro", "outro",
        "interaction", "reminder", "quality", "speed", "playback", "loop", "autodub", "translated"
    )

    private val FACEBOOK_REEL_IDS = listOf(
        "reels_viewer",
        "fb_shorts",
        "short_form_video",
        "reels_player"
    )

    private val MESSENGER_PACKAGES = setOf(
        "com.facebook.orca",
        "com.facebook.mlite"
    )

    private val MESSENGER_REEL_IDS = FACEBOOK_REEL_IDS + listOf(
        "fb_reels",
        "reel_player_page_container",
        "reels_video_container",
        "clips_viewer_view_pager",
        "clips_viewer_pager",
        "clips_viewer_video_layout"
    )

    private val MESSENGER_CHAT_OR_STORY_IDS = listOf(
        "montage",
        "story_viewer",
        "stories_viewer",
        "thread_list",
        "inbox_",
        "rtc_",
        "call_controls",
        "message_composer",
        "composer_edit_text",
        "row_thread_"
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
        screenWidthPx: Int = 0,
        packageName: String? = null
    ): ReelSnapshot {
        if (platform == TrackedPlatform.YOUTUBE) {
            return inspectYouTubeShorts(root, className, screenHeightPx, screenWidthPx)
        }
        if (platform == TrackedPlatform.FACEBOOK && packageName != null && isMessengerPackage(packageName)) {
            return inspectMessengerReel(root, className, screenHeightPx, screenWidthPx)
        }
        if (platform == TrackedPlatform.INSTAGRAM && isInstagramStoryClassCharSeq(className)) {
            return ReelSnapshot(inViewer = false)
        }
        val classHintMatch = when (platform) {
            TrackedPlatform.INSTAGRAM -> containsIgnoreCase(className, "clipsviewer")
            TrackedPlatform.YOUTUBE -> containsIgnoreCase(className, "reelwatch") || containsIgnoreCase(className, "shortsactivity")
            TrackedPlatform.FACEBOOK -> containsIgnoreCase(className, "reelsviewer") || containsIgnoreCase(className, "fbshorts")
            TrackedPlatform.SNAPCHAT -> containsIgnoreCase(className, "spotlight")
            TrackedPlatform.TIKTOK -> containsIgnoreCase(className, "detailactivity")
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

        val minPagerHeight = (screenHeightPx * 0.65f).toInt().coerceAtLeast(420)
        val minInlineReelHeight = (screenHeightPx * 0.80f).toInt().coerceAtLeast(520)
        val minSecondaryViewerHeight = (screenHeightPx * 0.72f).toInt().coerceAtLeast(460)
        val minPagerWidth = if (screenWidthPx > 0) (screenWidthPx * 0.75f).toInt() else 0
        val bottomChromeCutoff = (screenHeightPx * 0.90f).toInt()
        val bottomReplyCutoff = (screenHeightPx * 0.70f).toInt()

        // Targeted ViewId fast-path for Instagram Reels before running the full bounded BFS walk.
        if (platform == TrackedPlatform.INSTAGRAM) {
            tryInstagramFastPath(
                root = root,
                packageName = packageName,
                screenHeightPx = screenHeightPx,
                screenWidthPx = screenWidthPx,
                minPagerHeight = minPagerHeight,
                minPagerWidth = minPagerWidth,
                bottomChromeCutoff = bottomChromeCutoff
            )?.let { return it }
        }

        var foundStrictViewerId = false
        var foundStrictIgPagerId = false
        var foundStoryViewerId = false
        var foundReplyBarCue = false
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
        val igFallbackExclusion = if (platform == TrackedPlatform.INSTAGRAM) InstagramExclusionState() else null
        val rect = Rect()

        // Single bounded BFS walk skipping hidden/offscreen tab fragments so Reels nodes aren't starved
        val maxNodes = if (platform == TrackedPlatform.INSTAGRAM) INSTAGRAM_MAX_NODES else MAX_NODES
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val acquiredNodes = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            ArrayList<AccessibilityNodeInfo>(128)
        } else {
            null
        }
        val igAncestorFlagsQueue = if (igFallbackExclusion != null) ArrayDeque<Int>() else null
        queue.add(root)
        igAncestorFlagsQueue?.add(0)
        var visited = 0
        try {
            while (queue.isNotEmpty() && visited < maxNodes) {
                val node = queue.removeFirst()
                val igAncestorFlags = igAncestorFlagsQueue?.removeFirst() ?: 0
                try {
                    visited++

                    val isRoot = node === root
                    if (!isRoot && !node.isVisibleToUser) {
                        continue
                    }

                    val viewId: String? = node.viewIdResourceName
                    val hasViewId = !viewId.isNullOrEmpty()
                    val nodeClass: CharSequence? = node.className
                    val textCs: CharSequence? = node.text
                    val descCs: CharSequence? = node.contentDescription
                    val hasText = !isNullOrBlankCharSeq(textCs)
                    val hasDesc = !isNullOrBlankCharSeq(descCs)
                    var rawText: String? = null
                    var rawDesc: String? = null
                    var textLower: String? = null
                    var descLower: String? = null
                    var boundsLoaded = false
                    var igChildFlags = igAncestorFlags

                    if (platform == TrackedPlatform.INSTAGRAM) {
                        if (hasViewId) {
                            if (isInstagramHardStoryViewIdCharSeq(viewId)) {
                                foundStoryViewerId = true
                                return ReelSnapshot(inViewer = false)
                            }
                            if (!foundReplyBarCue && isInstagramReplyComposerViewIdCharSeq(viewId)) {
                                foundReplyBarCue = true
                            }
                        }
                        val isEditText = containsIgnoreCase(nodeClass, "edittext")
                        val isProgressLike = containsIgnoreCase(nodeClass, "progressbar") || containsIgnoreCase(viewId, "progress")
                        node.getBoundsInScreen(rect)
                        boundsLoaded = true
                        val hintCs: CharSequence? = if (!foundReplyBarCue && rect.top >= bottomReplyCutoff) {
                            node.hintText
                        } else {
                            null
                        }
                        val hasHint = !isNullOrBlankCharSeq(hintCs)
                        if (isEditText || hasText || hasDesc || hasHint || isProgressLike) {
                            if (isInstagramHardStoryUiCueCharSeq(
                                    textCs = textCs,
                                    descCs = descCs,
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
                            if (!foundReplyBarCue && isInstagramBottomReplyUiCueCharSeq(
                                    textCs = textCs,
                                    descCs = descCs,
                                    hintCs = hintCs,
                                    isEditText = isEditText,
                                    topPx = rect.top,
                                    screenHeightPx = screenHeightPx
                                )
                            ) {
                                foundReplyBarCue = true
                            }
                        }
                        if (igFallbackExclusion != null) {
                            val visibleInY = screenHeightPx <= 0 || (rect.bottom > 0 && rect.top < screenHeightPx)
                            val visibleInX = screenWidthPx <= 0 || (rect.right > 0 && rect.left < screenWidthPx)
                            if (visibleInY && visibleInX && (hasText || hasDesc)) {
                                if (hasText && textLower == null) {
                                    rawText = textCs!!.toString().trim()
                                    textLower = rawText.lowercase()
                                }
                                if (hasDesc && descLower == null) {
                                    rawDesc = descCs!!.toString().trim()
                                    descLower = rawDesc.lowercase()
                                }
                            }
                            igChildFlags = updateInstagramExclusionState(
                                state = igFallbackExclusion,
                                node = node,
                                viewId = viewId,
                                nodeClass = nodeClass,
                                textLower = textLower.orEmpty(),
                                descLower = descLower.orEmpty(),
                                rect = rect,
                                screenHeightPx = screenHeightPx,
                                screenWidthPx = screenWidthPx,
                                ancestorFlags = igAncestorFlags
                            )
                        }
                        if (hasViewId) {
                            if (!foundHomeFeedMarker && containsAnyIgnoreCase(viewId, INSTAGRAM_HOME_FEED_IDS)) {
                                foundHomeFeedMarker = true
                            }
                            if (!foundFullScreenInlineReel && containsAnyIgnoreCase(viewId, INSTAGRAM_INLINE_REEL_IDS)) {
                                if (rect.height() >= minInlineReelHeight && (minPagerWidth == 0 || rect.width() >= minPagerWidth)) {
                                    foundFullScreenInlineReel = true
                                }
                            }
                            if (!foundStrictIgPagerId && containsAnyIgnoreCase(viewId, INSTAGRAM_STRICT_PAGER_IDS)) {
                                foundStrictIgPagerId = true
                            }
                        }
                    }

                    if (platform == TrackedPlatform.INSTAGRAM) {
                        if (!foundStrictViewerId && hasViewId &&
                            containsAnyIgnoreCase(viewId, INSTAGRAM_SECONDARY_VIEWER_IDS) &&
                            rect.height() >= minSecondaryViewerHeight
                        ) {
                            foundStrictViewerId = true
                        }
                    } else if (!foundStrictViewerId && hasViewId && containsAnyIgnoreCase(viewId, strictViewerIds)) {
                        if (!boundsLoaded) {
                            node.getBoundsInScreen(rect)
                            boundsLoaded = true
                        }
                        if (rect.height() >= (screenHeightPx * 0.55f).toInt().coerceAtLeast(350) ||
                            containsIgnoreCase(viewId, "reel_player_page_container")
                        ) {
                            foundStrictViewerId = true
                        }
                    }

                    if (node.isSelected) {
                        val isReelsTabMatch = tabLabel != null && (
                            equalsIgnoreCase(descCs, tabLabel) ||
                                (startsWithIgnoreCase(descCs, tabLabel) && descCs != null && descCs.length > tabLabel.length && descCs[tabLabel.length] == ' ') ||
                                equalsIgnoreCase(textCs, tabLabel) ||
                                containsIgnoreCase(viewId, "clips_tab")
                            )
                        if (isReelsTabMatch) {
                            selectedReelsTab = true
                        } else if (
                            equalsIgnoreCase(descCs, "home") || equalsIgnoreCase(textCs, "home") ||
                            equalsIgnoreCase(descCs, "search and explore") || equalsIgnoreCase(descCs, "search") || equalsIgnoreCase(textCs, "search") ||
                            equalsIgnoreCase(descCs, "explore") || equalsIgnoreCase(textCs, "explore") ||
                            equalsIgnoreCase(descCs, "profile") || equalsIgnoreCase(textCs, "profile") ||
                            equalsIgnoreCase(descCs, "inbox") || equalsIgnoreCase(textCs, "inbox") ||
                            equalsIgnoreCase(descCs, "shop") || equalsIgnoreCase(textCs, "shop") ||
                            equalsIgnoreCase(descCs, "friends") || equalsIgnoreCase(textCs, "friends") ||
                            equalsIgnoreCase(descCs, "create") || equalsIgnoreCase(textCs, "create") ||
                            equalsIgnoreCase(descCs, "messages") || equalsIgnoreCase(textCs, "messages") ||
                            containsIgnoreCase(viewId, "feed_tab") ||
                            containsIgnoreCase(viewId, "search_tab") ||
                            containsIgnoreCase(viewId, "profile_tab") ||
                            containsIgnoreCase(viewId, "direct_tab")
                        ) {
                            selectedNonReelTab = true
                        }
                    }

                    // Detect full-screen vertical pager (ViewPager / RecyclerView >= 65% height & >= 75% width)
                    val isExplicitPagerId = hasViewId && (
                        containsIgnoreCase(viewId, "clips_viewer_view_pager") ||
                            containsIgnoreCase(viewId, "clips_viewer_pager") ||
                            containsIgnoreCase(viewId, "reel_recycler") ||
                            containsIgnoreCase(viewId, "feed_view_pager")
                        )
                    val isViewPagerClass = containsIgnoreCase(nodeClass, "viewpager")
                    if (isExplicitPagerId || isViewPagerClass || containsIgnoreCase(nodeClass, "recyclerview")) {
                        if (!boundsLoaded) {
                            node.getBoundsInScreen(rect)
                            boundsLoaded = true
                        }
                        if (rect.height() >= minPagerHeight && rect.width() >= minPagerWidth && rect.width() > 0) {
                            foundFullScreenPager = true
                            val priority = when {
                                isExplicitPagerId -> 3
                                isViewPagerClass -> 2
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
                                if (!boundsLoaded) {
                                    node.getBoundsInScreen(rect)
                                    boundsLoaded = true
                                }
                                if (rect.height() >= minPagerHeight && (minPagerWidth == 0 || rect.width() >= minPagerWidth)) {
                                    pagerIndex = item.rowIndex
                                }
                            }
                        }
                    }

                    // Extract identifying tokens ONLY from visible non-nav content
                    if (hasText || hasDesc) {
                        val isAuthorId = hasViewId && (
                            containsIgnoreCase(viewId, "clips_author_username") ||
                                containsIgnoreCase(viewId, "reel_main_title") ||
                                containsIgnoreCase(viewId, "reel_channel_bar")
                            )
                        val isPriorityNode = fingerprintIds.isNotEmpty() &&
                            hasViewId &&
                            containsAnyIgnoreCase(viewId, fingerprintIds)

                        if (!boundsLoaded) {
                            node.getBoundsInScreen(rect)
                        }
                        if (isAuthorId && hasText && trimmedLength(textCs) in 2..80) {
                            if (rect.bottom > 0 && rect.top < screenHeightPx) {
                                val t = rawText ?: textCs!!.toString().trim().also { rawText = it }
                                val tl = textLower ?: t.lowercase().also { textLower = it }
                                authorPositions.add(rect.centerY() to tl)
                            }
                        }

                        if (isPriorityNode) {
                            if (rect.bottom > 0 && rect.top < screenHeightPx) {
                                if (hasText && trimmedLength(textCs) in 2..160) {
                                    priorityParts.add(rawText ?: textCs!!.toString().trim().also { rawText = it })
                                }
                                if (hasDesc && trimmedLength(descCs) in 2..160) {
                                    priorityParts.add(rawDesc ?: descCs!!.toString().trim().also { rawDesc = it })
                                }
                            }
                        } else {
                            if (rect.top >= 0 && rect.top < bottomChromeCutoff && rect.bottom <= screenHeightPx) {
                                if (hasText && trimmedLength(textCs) in 3..120) {
                                    fallbackParts.add(rawText ?: textCs!!.toString().trim().also { rawText = it })
                                }
                                if (hasDesc && trimmedLength(descCs) in 4..120) {
                                    fallbackParts.add(rawDesc ?: descCs!!.toString().trim().also { rawDesc = it })
                                }
                            }
                        }
                    }

                    val count = node.childCount.coerceAtMost(24)
                    for (i in 0 until count) {
                        node.getChild(i)?.let {
                            acquiredNodes?.add(it)
                            queue.add(it)
                            igAncestorFlagsQueue?.add(igChildFlags)
                        }
                    }
                } finally {
                    // Deferred to outer finally so bestPagerNode and children stay valid for helpers.
                }
            }

            val inViewer = when (platform) {
                TrackedPlatform.YOUTUBE -> {
                    // Strict check so YouTube Home feed autoplay NEVER counts as a Short
                    foundStrictViewerId || (classHintMatch && foundFullScreenPager)
                }
                TrackedPlatform.INSTAGRAM -> {
                    shouldCountAsInstagramReel(
                        foundStoryViewerId = foundStoryViewerId,
                        foundStrictPagerId = foundStrictIgPagerId,
                        foundSecondaryViewerId = foundStrictViewerId,
                        selectedReelsTab = selectedReelsTab,
                        selectedNonReelTab = selectedNonReelTab,
                        foundNonReelPageMarker = foundHomeFeedMarker,
                        foundFullScreenInlineReel = foundFullScreenInlineReel,
                        foundFullScreenPager = foundFullScreenPager,
                        classHintMatch = classHintMatch,
                        foundReplyBarCue = foundReplyBarCue
                    )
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
                foundStrictIgPagerId || foundStrictViewerId -> DetectionConfidence.HIGH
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
            try {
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
                    if (platform == TrackedPlatform.INSTAGRAM) {
                        val pageExclusion = collectInstagramPageTokensAndExclusion(
                            pageRoot = dominant.node,
                            fingerprintIds = fingerprintIds,
                            screenHeightPx = screenHeightPx,
                            screenWidthPx = screenWidthPx,
                            bottomChromeCutoff = bottomChromeCutoff,
                            priorityOut = pagePriority,
                            fallbackOut = pageFallback
                        )
                        if (pageExclusion.isExcluded()) {
                            return ReelSnapshot(
                                inViewer = true,
                                fingerprintHash = null,
                                pagerIndex = null,
                                tokens = emptySet(),
                                confidence = confidence,
                                isSettled = true,
                                pagerCoverage = coverage,
                                pagerIndexFromPager = false,
                                isExcludedItem = true
                            )
                        }
                    } else {
                        collectPageTokens(
                            pageRoot = dominant.node,
                            fingerprintIds = fingerprintIds,
                            screenHeightPx = screenHeightPx,
                            bottomChromeCutoff = bottomChromeCutoff,
                            priorityOut = pagePriority,
                            fallbackOut = pageFallback
                        )
                    }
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
                } else if (platform == TrackedPlatform.INSTAGRAM && igFallbackExclusion?.isExcluded() == true) {
                    return ReelSnapshot(
                        inViewer = true,
                        fingerprintHash = null,
                        pagerIndex = null,
                        tokens = emptySet(),
                        confidence = confidence,
                        isSettled = true,
                        pagerCoverage = coverage,
                        pagerIndexFromPager = false,
                        isExcludedItem = true
                    )
                }
            } finally {
                val domNode = dominant?.node
                if (domNode != null && domNode !== root && domNode !== bestPagerNode) {
                    recycleIfNeeded(domNode)
                }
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
        } finally {
            queue.clear()
            if (acquiredNodes != null) {
                recycleAllUnique(acquiredNodes, root)
            }
            bestPagerNode = null
        }
    }

    /**
     * Targeted ViewId fast-path for Instagram Reels using ONLY existing IDs in ReelDetector:
     * - INSTAGRAM_STRICT_PAGER_IDS: clips_viewer_view_pager, clips_viewer_pager
     * - INSTAGRAM_FAST_PATH_STORY_IDS: segmented_progress_bar, viewer_progress_bar
     * Returns null when inconclusive or empty so inspect() falls back cleanly to the bounded BFS.
     */
    private fun tryInstagramFastPath(
        root: AccessibilityNodeInfo,
        packageName: String?,
        screenHeightPx: Int,
        screenWidthPx: Int,
        minPagerHeight: Int,
        minPagerWidth: Int,
        bottomChromeCutoff: Int
    ): ReelSnapshot? {
        val pkg = packageName?.takeIf { it.isNotBlank() }
            ?: root.packageName?.toString()?.takeIf { it.isNotBlank() }
            ?: return null
        val acquired = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            ArrayList<AccessibilityNodeInfo>(8)
        } else {
            null
        }
        val rect = Rect()
        var dominant: DominantPage? = null
        var bestPager: AccessibilityNodeInfo? = null
        val bestPagerRect = Rect()
        try {
            // Query strict full-screen Reels pager IDs first (2 lookups).
            for (i in 0 until INSTAGRAM_STRICT_PAGER_IDS.size) {
                val found = findNodesByViewIdSafe(root, "$pkg:id/${INSTAGRAM_STRICT_PAGER_IDS[i]}", acquired)
                for (j in 0 until found.size) {
                    val candidate = found[j]
                    if (candidate !== root && !candidate.isVisibleToUser) continue
                    candidate.getBoundsInScreen(rect)
                    if (rect.height() >= minPagerHeight && rect.width() >= minPagerWidth && rect.width() > 0) {
                        bestPager = candidate
                        bestPagerRect.set(rect)
                        break
                    }
                }
                if (bestPager != null) break
            }
            val pager = bestPager ?: return null

            // Check exact Story progress bar IDs already in INSTAGRAM_HARD_STORY_VIEWER_IDS before accepting.
            for (i in 0 until INSTAGRAM_FAST_PATH_STORY_IDS.size) {
                val storyNodes = findNodesByViewIdSafe(root, "$pkg:id/${INSTAGRAM_FAST_PATH_STORY_IDS[i]}", acquired)
                for (j in 0 until storyNodes.size) {
                    val sNode = storyNodes[j]
                    if (sNode === root || sNode.isVisibleToUser) {
                        return ReelSnapshot(inViewer = false)
                    }
                }
            }

            dominant = findDominantPage(pager, bestPagerRect, screenHeightPx) ?: return null
            val coverage = dominant.coverage
            if (coverage < SETTLED_COVERAGE_THRESHOLD) {
                return ReelSnapshot(
                    inViewer = true,
                    fingerprintHash = null,
                    pagerIndex = null,
                    tokens = emptySet(),
                    confidence = DetectionConfidence.HIGH,
                    isSettled = false,
                    pagerCoverage = coverage,
                    pagerIndexFromPager = false
                )
            }

            var resolvedIndex = pager.collectionItemInfo?.rowIndex?.takeIf { it >= 0 }
            var fromPager = false
            dominant.node.collectionItemInfo?.let { item ->
                if (item.rowIndex >= 0) {
                    resolvedIndex = item.rowIndex
                    fromPager = true
                }
            }

            val pagePriority = LinkedHashSet<String>()
            val pageFallback = LinkedHashSet<String>()
            val pageExclusion = collectInstagramPageTokensAndExclusion(
                pageRoot = dominant.node,
                fingerprintIds = INSTAGRAM_FINGERPRINT_IDS,
                screenHeightPx = screenHeightPx,
                screenWidthPx = screenWidthPx,
                bottomChromeCutoff = bottomChromeCutoff,
                priorityOut = pagePriority,
                fallbackOut = pageFallback,
                checkHardStory = true
            )
            if (pageExclusion.hasHardStoryCue) {
                return ReelSnapshot(inViewer = false)
            }
            if (pageExclusion.isExcluded()) {
                return ReelSnapshot(
                    inViewer = true,
                    fingerprintHash = null,
                    pagerIndex = null,
                    tokens = emptySet(),
                    confidence = DetectionConfidence.HIGH,
                    isSettled = true,
                    pagerCoverage = coverage,
                    pagerIndexFromPager = false,
                    isExcludedItem = true
                )
            }
            if (pagePriority.isEmpty() && pageFallback.isEmpty()) {
                return null
            }

            val rawSource = if (pagePriority.isNotEmpty()) pagePriority else pageFallback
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
                confidence = DetectionConfidence.HIGH,
                isSettled = true,
                pagerCoverage = coverage,
                pagerIndexFromPager = fromPager
            )
        } finally {
            val domNode = dominant?.node
            if (domNode != null && domNode !== root && domNode !== bestPager) {
                if (acquired == null || acquired.none { it === domNode }) {
                    recycleIfNeeded(domNode)
                }
            }
            if (acquired != null) {
                recycleAllUnique(acquired, root)
            }
        }
    }

    /**
     * Targeted early-exit ViewId fast-path for YouTube non-Shorts/profile surfaces using ONLY
     * existing IDs from YOUTUBE_NON_SHORTS_FEED_IDS / YOUTUBE_PROFILE_ACCOUNT_IDS.
     * Returns true ONLY when a visible onscreen non-Shorts or account/profile node is found.
     * We intentionally do NOT positive-fast-path YouTube Shorts because a foreground Channel/Account/Home
     * sheet must always beat a stale backgrounded Shorts container.
     */
    private fun tryYouTubeNegativeFastPath(
        root: AccessibilityNodeInfo,
        screenWidthPx: Int,
        screenHeightPx: Int
    ): Boolean {
        val pkg = root.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return false
        val acquired = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            ArrayList<AccessibilityNodeInfo>(8)
        } else {
            null
        }
        val rect = Rect()
        try {
            for (i in 0 until YOUTUBE_FAST_PATH_NEGATIVE_IDS.size) {
                val found = findNodesByViewIdSafe(root, "$pkg:id/${YOUTUBE_FAST_PATH_NEGATIVE_IDS[i]}", acquired)
                for (j in 0 until found.size) {
                    val node = found[j]
                    if (node !== root && !node.isVisibleToUser) continue
                    node.getBoundsInScreen(rect)
                    if (isOnscreenRect(rect, screenWidthPx, screenHeightPx)) {
                        return true
                    }
                }
            }
            return false
        } finally {
            if (acquired != null) {
                recycleAllUnique(acquired, root)
            }
        }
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

        val classHintMatch = containsIgnoreCase(className, "reelwatch") ||
            containsIgnoreCase(className, "shortsactivity") ||
            containsIgnoreCase(className, "shortswatch")

        if (root == null) {
            return if (classHintMatch) {
                ReelSnapshot(inViewer = true, confidence = DetectionConfidence.MEDIUM)
            } else {
                ReelSnapshot(inViewer = false)
            }
        }

        if (tryYouTubeNegativeFastPath(root, screenWidthPx, screenHeightPx)) {
            return ReelSnapshot(inViewer = false)
        }

        var hasStrongContainer = false
        var hasShortsChromeId = false
        var isStandardWatchPage = false
        var isAccountOrProfileSurface = false
        var isNonShortsSurface = false
        var hasChannelSubscriberCue = false
        var hasChannelVideosCue = false
        var hasUpperAtHandle = false
        var hasUpperSubscribeBtn = false
        val channelTabRows = ArrayList<Pair<String, Int>>() // (normalizedTab, centerY)
        val channelTabSeen = HashSet<String>()
        val channelSortHits = HashSet<String>()
        val playShortRowBuckets = HashSet<Int>()
        val feedAgeRowBuckets = HashSet<Int>()
        var selectedShortsTab = false
        var selectedNonShortsTab = false
        var foundFullScreenPager = false
        var rightRailActionCount = 0
        val rightRailSeen = HashSet<String>()
        var bestPagerNode: AccessibilityNodeInfo? = null
        val bestPagerRect = Rect()
        var bestPagerPriority = 0

        val priorityParts = LinkedHashSet<String>()
        val fallbackParts = LinkedHashSet<String>()
        val rect = Rect()
        val minPagerHeight = (screenHeightPx * 0.55f).toInt().coerceAtLeast(380)
        val minPagerWidth = if (screenWidthPx > 0) (screenWidthPx * 0.72f).toInt() else 0
        val rightRailLeftCutoff = if (screenWidthPx > 0) (screenWidthPx * 0.72f).toInt() else 0
        val rightRailMaxWidth = if (screenWidthPx > 0) (screenWidthPx * 0.30f).toInt() else Int.MAX_VALUE
        val rightRailMaxHeight = (screenHeightPx * 0.16f).toInt().coerceAtLeast(180)
        val rightRailTopCutoff = (screenHeightPx * 0.25f).toInt()
        val rightRailBottomCutoff = (screenHeightPx * 0.95f).toInt()
        val bottomChromeCutoff = (screenHeightPx * 0.90f).toInt()
        val screenBottomLimit = screenHeightPx + 120
        val watchUpperBottomLimit = (screenHeightPx * 0.65f).toInt()
        val channelHeaderBottomLimit = (screenHeightPx * 0.65f).toInt()
        val channelSubscribeBottomLimit = (screenHeightPx * 0.52f).toInt()
        val channelSubscribeLeftLimit = if (screenWidthPx > 0) (screenWidthPx * 0.70f).toInt() else Int.MAX_VALUE
        val channelTabTopLimit = (screenHeightPx * 0.82f).toInt()
        val channelTabBottomLimit = (screenHeightPx * 0.88f).toInt()
        val channelTabRowTolerance = (screenHeightPx * 0.06f).toInt().coerceAtLeast(60)
        val cardBucketPx = (screenHeightPx * 0.06f).toInt().coerceAtLeast(80)

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val acquiredNodes = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            ArrayList<AccessibilityNodeInfo>(256)
        } else {
            null
        }
        val zoneQueue = ArrayDeque<Boolean>()
        queue.add(root)
        zoneQueue.add(false)
        var visited = 0
        try {
            while (queue.isNotEmpty() && visited < YOUTUBE_MAX_NODES) {
                val node = queue.removeFirst()
                val parentInNonPlayerZone = zoneQueue.removeFirst()
                try {
                    visited++

                    val isRoot = node === root
                    if (!isRoot && !node.isVisibleToUser) {
                        continue
                    }

                    val viewId: String? = node.viewIdResourceName
                    val hasViewId = !viewId.isNullOrEmpty()
                    val nodeClass: CharSequence? = node.className
                    val textCs: CharSequence? = node.text
                    val descCs: CharSequence? = node.contentDescription
                    val hasText = !isNullOrBlankCharSeq(textCs)
                    val hasDesc = !isNullOrBlankCharSeq(descCs)

                    val inNonPlayerZone = parentInNonPlayerZone ||
                        (hasViewId && containsAnyIgnoreCase(viewId, YOUTUBE_NON_PLAYER_ZONE_IDS))

                    // Detect YouTube bottom navigation tab selection even inside pivot_bar (zero-alloc)
                    if (node.isSelected) {
                        if (equalsTrimmedIgnoreCase(descCs, "shorts") ||
                            startsWithTrimmedIgnoreCase(descCs, "shorts ") ||
                            equalsTrimmedIgnoreCase(textCs, "shorts") ||
                            containsIgnoreCase(viewId, "pivot_bar_shorts") ||
                            containsIgnoreCase(viewId, "shorts_tab")
                        ) {
                            selectedShortsTab = true
                        } else if (
                            equalsTrimmedIgnoreCase(descCs, "home") || equalsTrimmedIgnoreCase(textCs, "home") ||
                            equalsTrimmedIgnoreCase(descCs, "subscriptions") || equalsTrimmedIgnoreCase(textCs, "subscriptions") ||
                            equalsTrimmedIgnoreCase(descCs, "you") || equalsTrimmedIgnoreCase(textCs, "you") ||
                            equalsTrimmedIgnoreCase(descCs, "library") || equalsTrimmedIgnoreCase(textCs, "library") ||
                            equalsTrimmedIgnoreCase(descCs, "explore") || equalsTrimmedIgnoreCase(textCs, "explore") ||
                            equalsTrimmedIgnoreCase(descCs, "account") || equalsTrimmedIgnoreCase(textCs, "account") ||
                            equalsTrimmedIgnoreCase(descCs, "profile") || equalsTrimmedIgnoreCase(textCs, "profile") ||
                            equalsTrimmedIgnoreCase(descCs, "notifications") || equalsTrimmedIgnoreCase(textCs, "notifications") ||
                            equalsTrimmedIgnoreCase(descCs, "downloads") || equalsTrimmedIgnoreCase(textCs, "downloads")
                        ) {
                            selectedNonShortsTab = true
                        }
                    }

                    val isViewPagerClass = containsIgnoreCase(nodeClass, "viewpager")
                    val isRecyclerViewClass = containsIgnoreCase(nodeClass, "recyclerview")
                    val hasBounds = hasText || hasDesc || hasViewId || isViewPagerClass || isRecyclerViewClass
                    if (hasBounds) {
                        node.getBoundsInScreen(rect)
                    } else {
                        rect.setEmpty()
                    }
                    val onscreen = isOnscreenRect(rect, screenWidthPx, screenHeightPx)

                    // Lazily materialize trimmed/lowercased strings ONLY for onscreen nodes with text/desc
                    var rawText = ""
                    var rawDesc = ""
                    var textLower = ""
                    var descLower = ""
                    if (onscreen && (hasText || hasDesc)) {
                        if (hasText) {
                            rawText = textCs!!.toString().trim()
                            textLower = rawText.lowercase()
                        }
                        if (hasDesc) {
                            rawDesc = descCs!!.toString().trim()
                            descLower = rawDesc.lowercase()
                        }
                    }

                    // Detect Profile / You / Account / Channel / Home-carousel / Feed non-Shorts surfaces
                    if (onscreen) {
                        if (!isAccountOrProfileSurface) {
                            if (hasViewId && containsAnyIgnoreCase(viewId, YOUTUBE_PROFILE_ACCOUNT_IDS)) {
                                isAccountOrProfileSurface = true
                            } else if ((hasText || hasDesc) && isYouTubeProfileOrAccountCue(textLower, descLower, "")) {
                                isAccountOrProfileSurface = true
                            }
                        }
                        if (!isNonShortsSurface && hasViewId && containsAnyIgnoreCase(viewId, YOUTUBE_NON_SHORTS_FEED_IDS)) {
                            isNonShortsSurface = true
                        }
                        if (textLower.isNotEmpty() || descLower.isNotEmpty()) {
                            val cue = textLower.ifEmpty { descLower }
                            val isPlayerTitleNode = hasViewId && containsAnyIgnoreCase(viewId, YOUTUBE_FINGERPRINT_IDS)
                            if (!isPlayerTitleNode && rect.top <= channelHeaderBottomLimit) {
                                if (!hasChannelSubscriberCue && YOUTUBE_CHANNEL_SUBSCRIBER_REGEX.containsMatchIn(cue)) {
                                    hasChannelSubscriberCue = true
                                }
                                if (!hasChannelVideosCue && YOUTUBE_CHANNEL_VIDEO_REGEX.containsMatchIn(cue)) {
                                    hasChannelVideosCue = true
                                }
                                if (!hasUpperAtHandle && (cue.startsWith("@") || cue.contains(" @")) && !cue.contains("subscribe")) {
                                    hasUpperAtHandle = true
                                }
                            }
                            if (!isPlayerTitleNode && !hasUpperSubscribeBtn &&
                                rect.top <= channelSubscribeBottomLimit &&
                                rect.left <= channelSubscribeLeftLimit &&
                                (cue == "subscribe" || cue == "subscribed" ||
                                    cue.startsWith("subscribe to ") || cue.startsWith("subscribed to "))
                            ) {
                                hasUpperSubscribeBtn = true
                            }
                            if (channelSortHits.size < 2 && cue in YOUTUBE_CHANNEL_SORT_LABELS) {
                                channelSortHits.add(cue)
                            }
                            if (descLower.endsWith("play short") || descLower.contains("- play short")) {
                                playShortRowBuckets.add(rect.top / cardBucketPx)
                            }
                            if (YOUTUBE_FEED_AGE_REGEX.containsMatchIn(descLower) ||
                                YOUTUBE_FEED_AGE_REGEX.containsMatchIn(textLower)
                            ) {
                                feedAgeRowBuckets.add(rect.top / cardBucketPx)
                            }
                            if (rect.top <= channelTabTopLimit && rect.bottom <= channelTabBottomLimit) {
                                val normTab = normalizeYouTubeTabLabel(textLower.ifEmpty { descLower })
                                if (normTab != null) {
                                    val cy = rect.centerY()
                                    val key = "$normTab@${cy / channelTabRowTolerance}"
                                    if (channelTabSeen.add(key)) {
                                        channelTabRows.add(normTab to cy)
                                    }
                                }
                            }
                        }
                    }

                    // Exclude standard 16:9 horizontal YouTube watch page (require upper-player bounds so miniplayer/bottom controls never poison Shorts)
                    if (!isStandardWatchPage) {
                        val watchIdHit = hasViewId && containsAnyIgnoreCase(viewId, YOUTUBE_WATCH_PAGE_IDS)
                        if (watchIdHit) {
                            if (rect.width() > 0 && rect.height() > 0 && rect.bottom <= watchUpperBottomLimit) {
                                isStandardWatchPage = true
                            }
                        } else if (onscreen && (
                                textLower == "enter fullscreen" || descLower == "enter fullscreen" ||
                                    descLower == "exit fullscreen" || descLower == "minimize player" ||
                                    descLower == "collapse player" || descLower.startsWith("autoplay is ")
                                )
                        ) {
                            isStandardWatchPage = true
                        }
                    }

                    // Only evaluate player containers, chrome IDs, right-rail actions, pagers, and tokens
                    // when the node is genuinely onscreen and NOT inside nav bars, shelves, carousels, or profile headers.
                    if (!inNonPlayerZone && onscreen) {
                        if (hasViewId) {
                            if (!hasStrongContainer) {
                                val isStrongCandidate = containsAnyIgnoreCase(viewId, YOUTUBE_STRONG_CONTAINER_IDS) ||
                                    containsAnyIgnoreCase(viewId, YOUTUBE_SIZED_CONTAINER_IDS)
                                if (isStrongCandidate &&
                                    visibleIntersectionMeets(rect, screenWidthPx, screenHeightPx, minPagerWidth, minPagerHeight)
                                ) {
                                    hasStrongContainer = true
                                }
                            }
                            if (!hasShortsChromeId && containsAnyIgnoreCase(viewId, YOUTUBE_SHORT_IDS)) {
                                val isProgressBar = containsAnyIgnoreCase(viewId, YOUTUBE_PROGRESS_BAR_IDS)
                                if (isProgressBar) {
                                    hasShortsChromeId = true
                                } else if (rect.top < bottomChromeCutoff &&
                                    (!containsAnyIgnoreCase(viewId, YOUTUBE_STRONG_CONTAINER_IDS) &&
                                        !containsAnyIgnoreCase(viewId, YOUTUBE_SIZED_CONTAINER_IDS) ||
                                        visibleIntersectionMeets(rect, screenWidthPx, screenHeightPx, minPagerWidth, minPagerHeight))
                                ) {
                                    hasShortsChromeId = true
                                }
                            }
                        }

                        // Strict right vertical action rail detection (rejects "More actions", "pivot", "Liked videos", and long titles)
                        if (rightRailLeftCutoff > 0 && (descLower.isNotEmpty() || textLower.isNotEmpty())) {
                            val cue = descLower.ifEmpty { textLower }
                            val actionKey = isYouTubeRightRailAction(cue)
                            if (actionKey != null && actionKey !in rightRailSeen &&
                                rect.left >= rightRailLeftCutoff &&
                                rect.width() <= rightRailMaxWidth &&
                                rect.height() in 1..rightRailMaxHeight &&
                                rect.top >= rightRailTopCutoff &&
                                rect.bottom <= rightRailBottomCutoff
                            ) {
                                rightRailSeen.add(actionKey)
                                rightRailActionCount++
                            }
                        }

                        // Skip comments RecyclerView so scrolling comments doesn't become the active Shorts pager,
                        // but never skip an explicit Shorts pager ID.
                        val isExplicitPagerId = hasViewId && (
                            containsIgnoreCase(viewId, "reel_recycler") ||
                                containsIgnoreCase(viewId, "shorts_pager")
                            )
                        val isCommentsContainer = !isExplicitPagerId && (
                            containsIgnoreCase(viewId, "comment") ||
                                containsIgnoreCase(viewId, "engagement_panel") ||
                                descLower == "comments"
                            )
                        if (!isCommentsContainer && (isExplicitPagerId || isViewPagerClass || isRecyclerViewClass)) {
                            if (visibleIntersectionMeets(rect, screenWidthPx, screenHeightPx, minPagerWidth, minPagerHeight)) {
                                foundFullScreenPager = true
                                val priority = when {
                                    isExplicitPagerId -> 3
                                    isViewPagerClass -> 2
                                    else -> 1
                                }
                                if (priority > bestPagerPriority) {
                                    bestPagerPriority = priority
                                    bestPagerNode = node
                                    bestPagerRect.set(rect)
                                }
                            }
                        }

                        if (rawText.isNotEmpty() || rawDesc.isNotEmpty()) {
                            val isPriorityNode = hasViewId && containsAnyIgnoreCase(viewId, YOUTUBE_FINGERPRINT_IDS)
                            val hasAtHandle = rawText.contains("@") || rawDesc.contains("@")
                            if (rect.bottom > 0 && rect.top < screenBottomLimit) {
                                if (isPriorityNode || hasAtHandle) {
                                    if (rawText.length in 2..160) priorityParts.add(rawText)
                                    if (rawDesc.length in 2..160) priorityParts.add(rawDesc)
                                } else if (rect.top >= 0 && rect.top < bottomChromeCutoff && rect.bottom <= screenBottomLimit) {
                                    if (rawText.length in 3..140) fallbackParts.add(rawText)
                                    if (rawDesc.length in 4..140) fallbackParts.add(rawDesc)
                                }
                            }
                        }
                    }

                    // Traverse children in reverse drawing order so foreground panes (Channel page / Account sheet)
                    // are inspected BEFORE backgrounded Shorts fragments inside WatchWhileActivity/MainActivity.
                    val count = node.childCount.coerceAtMost(50)
                    for (i in (count - 1) downTo 0) {
                        node.getChild(i)?.let {
                            acquiredNodes?.add(it)
                            queue.add(it)
                            zoneQueue.add(inNonPlayerZone)
                        }
                    }
                } finally {
                    // Deferred to outer finally so bestPagerNode and children stay valid for helpers.
                }
            }

            if (!isAccountOrProfileSurface && (
                    hasChannelSubscriberCue ||
                        hasUpperSubscribeBtn ||
                        (hasChannelVideosCue && hasUpperAtHandle) ||
                        channelSortHits.size >= 2 ||
                        hasSameRowChannelTabs(channelTabRows, channelTabRowTolerance)
                    )
            ) {
                isAccountOrProfileSurface = true
            }
            if (!isNonShortsSurface && (playShortRowBuckets.size >= 2 || feedAgeRowBuckets.size >= 2)) {
                isNonShortsSurface = true
            }

            val inViewer = shouldCountAsYouTubeShort(
                isStandardWatchPage = isStandardWatchPage,
                hasStrongShortsContainer = hasStrongContainer,
                selectedShortsTab = selectedShortsTab,
                selectedNonShortsTab = selectedNonShortsTab,
                hasShortsChromeId = hasShortsChromeId,
                rightRailActionCount = rightRailActionCount,
                foundFullScreenPager = foundFullScreenPager,
                classHintMatch = classHintMatch,
                isAccountOrProfileSurface = isAccountOrProfileSurface,
                isNonShortsSurface = isNonShortsSurface
            )
            if (!inViewer) {
                return ReelSnapshot(inViewer = false)
            }

            val confidence = if (hasStrongContainer || (selectedShortsTab && !selectedNonShortsTab)) {
                DetectionConfidence.HIGH
            } else {
                DetectionConfidence.MEDIUM
            }

            var resolvedIndex: Int? = null
            var fromPager = false
            var resolvedPriority = priorityParts
            var resolvedFallback = fallbackParts
            var coverage = 1f

            val dominant = bestPagerNode?.let { pager ->
                findDominantPage(pager, bestPagerRect, screenBottomLimit)
            }
            try {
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
                        screenHeightPx = screenBottomLimit,
                        bottomChromeCutoff = bottomChromeCutoff,
                        priorityOut = pagePriority,
                        fallbackOut = pageFallback
                    )
                    if (pagePriority.isNotEmpty() || pageFallback.isNotEmpty()) {
                        resolvedPriority = pagePriority
                        resolvedFallback = pageFallback
                    }
                } else {
                    bestPagerNode?.collectionItemInfo?.let { item ->
                        if (item.rowIndex >= 0) {
                            resolvedIndex = item.rowIndex
                        }
                    }
                }
            } finally {
                val domNode = dominant?.node
                if (domNode != null && domNode !== root && domNode !== bestPagerNode) {
                    recycleIfNeeded(domNode)
                }
            }

            // Always keep priority + fallback combined monotonically so Litho/Morphe binding a 3rd
            // priority node never drops fallback tokens and splits one Short into two counts.
            val combinedSource = LinkedHashSet<String>()
            combinedSource.addAll(resolvedPriority)
            combinedSource.addAll(resolvedFallback)
            val tokens = extractYouTubeStableTokens(combinedSource)

            // Hash purely on tokens when available so index flicker (null <-> 0) still hits exact hash dedup.
            val hashInput = if (tokens.isNotEmpty()) {
                tokens.sorted().joinToString("|")
            } else if (resolvedIndex != null) {
                "#yt=$resolvedIndex"
            } else {
                ""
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
        } finally {
            queue.clear()
            if (acquiredNodes != null) {
                recycleAllUnique(acquiredNodes, root)
            }
            bestPagerNode = null
        }
    }

    internal fun shouldCountAsYouTubeShort(
        isStandardWatchPage: Boolean,
        hasStrongShortsContainer: Boolean,
        selectedShortsTab: Boolean,
        selectedNonShortsTab: Boolean,
        hasShortsChromeId: Boolean,
        rightRailActionCount: Int,
        foundFullScreenPager: Boolean,
        classHintMatch: Boolean,
        isAccountOrProfileSurface: Boolean = false,
        isNonShortsSurface: Boolean = false
    ): Boolean = when {
        // Profile / "You" / Account menu / Channel page NEVER counts as a Short
        isAccountOrProfileSurface -> false
        // Home feed / Shorts grid / carousel / scrolled Channel video list NEVER counts,
        // even if a stale reel_player_page_container stays mounted behind it!
        isNonShortsSurface -> false
        // Explicit full-screen Shorts container (when not on a lingering non-Shorts tab without Shorts chrome)
        hasStrongShortsContainer && (!selectedNonShortsTab || hasShortsChromeId || rightRailActionCount >= 2) -> true
        selectedShortsTab && !selectedNonShortsTab -> true
        // Standard 16:9 watch page (when neither strong Shorts container nor Shorts tab is active)
        isStandardWatchPage -> false
        // Strictly filtered, onscreen Shorts player chrome IDs (outside nav/shelves)
        hasShortsChromeId -> true
        // Strict right-edge Shorts action stack + full-screen pager
        rightRailActionCount >= 4 && foundFullScreenPager -> true
        selectedNonShortsTab -> false
        rightRailActionCount >= 3 && foundFullScreenPager -> true
        classHintMatch && (hasShortsChromeId || rightRailActionCount >= 2) -> true
        else -> false
    }

    private val YOUTUBE_COUNT_LIKE_REGEX = Regex("""^\d[\d.,]*\s*[kmb]?\s+likes?$""")
    private val YOUTUBE_COUNT_DISLIKE_REGEX = Regex("""^\d[\d.,]*\s*[kmb]?\s+dislikes?$""")
    private val YOUTUBE_COUNT_COMMENT_REGEX = Regex("""^\d[\d.,]*\s*[kmb]?\s+comments?$""")
    private val YOUTUBE_CHANNEL_SUBSCRIBER_REGEX = Regex("""\b\d[\d.,]*\s*[kmb]?\s+subscribers?\b""")
    private val YOUTUBE_CHANNEL_VIDEO_REGEX = Regex("""\b\d[\d.,]*\s*[kmb]?\s+videos?\b""")
    private val YOUTUBE_VIEW_COMMENTS_REGEX = Regex("""^view\s+[\d.,]+\s*[kmb]?\s+comments?$""")
    private val YOUTUBE_FEED_AGE_REGEX = Regex("""\b\d+\s+(second|minute|hour|day|week|month|year)s?\s+ago\b""")

    internal fun normalizeYouTubeTabLabel(rawLower: String): String? {
        if (rawLower.isEmpty() || rawLower.length > 40) return null
        val cleaned = rawLower
            .substringBefore(',')
            .substringBefore('.')
            .removeSuffix(" tab")
            .removeSuffix(" selected")
            .trim()
        return if (cleaned in YOUTUBE_CHANNEL_TAB_LABELS) cleaned else null
    }

    internal fun hasSameRowChannelTabs(
        tabs: List<Pair<String, Int>>,
        rowTolerancePx: Int
    ): Boolean {
        for (i in 0 until tabs.size) {
            val (labelA, yA) = tabs[i]
            for (j in i + 1 until tabs.size) {
                val (labelB, yB) = tabs[j]
                if (labelA != labelB && kotlin.math.abs(yA - yB) <= rowTolerancePx) {
                    return true
                }
            }
        }
        return false
    }

    internal fun isYouTubeRightRailAction(cueLower: String): String? {
        if (cueLower.length !in 4..96) return null
        if (cueLower == "liked videos" || cueLower.startsWith("more actions") || cueLower.contains("pivot")) {
            return null
        }
        return when {
            cueLower == "dislike" || cueLower == "disliked" ||
                cueLower.startsWith("dislike this") || cueLower.startsWith("remove dislike") ||
                YOUTUBE_COUNT_DISLIKE_REGEX.matches(cueLower) -> "dislike"
            cueLower == "like" || cueLower == "liked" || cueLower == "unlike" ||
                cueLower.startsWith("like this") || cueLower.startsWith("unlike this") ||
                cueLower == "like short" || cueLower == "like video" ||
                YOUTUBE_COUNT_LIKE_REGEX.matches(cueLower) -> "like"
            cueLower == "comment" || cueLower == "comments" ||
                cueLower.startsWith("view comments") || cueLower.startsWith("open comments") ||
                YOUTUBE_VIEW_COMMENTS_REGEX.matches(cueLower) ||
                YOUTUBE_COUNT_COMMENT_REGEX.matches(cueLower) -> "comment"
            cueLower == "share" || cueLower.startsWith("share this") ||
                cueLower == "share short" || cueLower == "share video" -> "share"
            cueLower == "remix" || cueLower.startsWith("remix this") ||
                cueLower == "remix short" || cueLower == "remix video" -> "remix"
            cueLower == "sound" || cueLower == "original sound" ||
                cueLower.startsWith("use this sound") || cueLower.startsWith("sound by ") -> "sound"
            else -> null
        }
    }

    internal fun isYouTubeNonPlayerZoneViewId(viewIdLower: String): Boolean =
        YOUTUBE_NON_PLAYER_ZONE_IDS.any { viewIdLower.contains(it) }

    internal fun isYouTubeNonShortsFeedViewId(viewIdLower: String): Boolean =
        YOUTUBE_NON_SHORTS_FEED_IDS.any { viewIdLower.contains(it) }

    internal fun isYouTubeProfileOrAccountCue(
        textLower: String,
        descLower: String,
        viewIdLower: String
    ): Boolean {
        if (viewIdLower.isNotEmpty() && YOUTUBE_PROFILE_ACCOUNT_IDS.any { viewIdLower.contains(it) }) {
            return true
        }
        return textLower in YOUTUBE_PROFILE_ACCOUNT_PHRASES ||
            descLower in YOUTUBE_PROFILE_ACCOUNT_PHRASES ||
            textLower.startsWith("manage your google account") ||
            descLower.startsWith("manage your google account") ||
            textLower.startsWith("switch account") ||
            descLower.startsWith("switch account") ||
            textLower.startsWith("more about this channel") ||
            descLower.startsWith("more about this channel") ||
            textLower.contains("youtube.com/@") ||
            descLower.contains("youtube.com/@")
    }

    private fun isOnscreenRect(rect: Rect, screenWidthPx: Int, screenHeightPx: Int): Boolean {
        if (rect.width() <= 0 || rect.height() <= 0) return false
        val maxW = if (screenWidthPx > 0) screenWidthPx else Int.MAX_VALUE
        val maxH = if (screenHeightPx > 0) screenHeightPx + 120 else Int.MAX_VALUE
        return rect.right > 0 && rect.left < maxW && rect.bottom > 0 && rect.top < maxH
    }

    private fun visibleIntersectionMeets(
        rect: Rect,
        screenWidthPx: Int,
        screenHeightPx: Int,
        minWidth: Int,
        minHeight: Int
    ): Boolean {
        if (rect.width() <= 0 || rect.height() <= 0) return false
        val visLeft = rect.left.coerceAtLeast(0)
        val visTop = rect.top.coerceAtLeast(0)
        val visRight = if (screenWidthPx > 0) rect.right.coerceAtMost(screenWidthPx) else rect.right
        val visBottom = if (screenHeightPx > 0) rect.bottom.coerceAtMost(screenHeightPx + 120) else rect.bottom
        val visW = visRight - visLeft
        val visH = visBottom - visTop
        return visH >= minHeight && (minWidth == 0 || visW >= minWidth)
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
        try {
            while (queue.isNotEmpty() && visited < YOUTUBE_PAGE_SUBTREE_MAX_NODES) {
                val node = queue.removeFirst()
                try {
                    visited++
                    if (node !== pageRoot && !node.isVisibleToUser) continue

                    val viewId: String? = node.viewIdResourceName
                    if (!viewId.isNullOrEmpty() && containsAnyIgnoreCase(viewId, YOUTUBE_NON_PLAYER_ZONE_IDS)) continue

                    val textCs: CharSequence? = node.text
                    val descCs: CharSequence? = node.contentDescription
                    val hasText = !isNullOrBlankCharSeq(textCs)
                    val hasDesc = !isNullOrBlankCharSeq(descCs)
                    if (hasText || hasDesc) {
                        val isPriority = (!viewId.isNullOrEmpty() && containsAnyIgnoreCase(viewId, YOUTUBE_FINGERPRINT_IDS)) ||
                            containsIgnoreCase(textCs, "@") || containsIgnoreCase(descCs, "@")
                        node.getBoundsInScreen(rect)
                        if (isPriority) {
                            if (rect.bottom > 0 && rect.top < screenHeightPx) {
                                if (hasText && trimmedLength(textCs) in 2..160) priorityOut.add(textCs!!.toString().trim())
                                if (hasDesc && trimmedLength(descCs) in 2..160) priorityOut.add(descCs!!.toString().trim())
                            }
                        } else if (rect.top >= 0 && rect.top < bottomChromeCutoff && rect.bottom <= screenHeightPx) {
                            if (hasText && trimmedLength(textCs) in 3..140) fallbackOut.add(textCs!!.toString().trim())
                            if (hasDesc && trimmedLength(descCs) in 4..140) fallbackOut.add(descCs!!.toString().trim())
                        }
                    }
                    val n = node.childCount.coerceAtMost(40)
                    for (i in 0 until n) {
                        node.getChild(i)?.let { queue.add(it) }
                    }
                } finally {
                    if (node !== pageRoot) recycleIfNeeded(node)
                }
            }
        } finally {
            recycleRemaining(queue, pageRoot)
        }
    }

    /**
     * YouTube Shorts-specific token cleaner that removes noisy Litho/Morphe accessibility boilerplate
     * (like "Like this video along with 123,456 other people", RYD counts, SponsorBlock labels)
     * while keeping creator @handles, channel names, and Short titles intact so consecutive Shorts never falsely dedup.
     */
    internal fun extractYouTubeStableTokens(parts: Collection<String>): Set<String> {
        val result = LinkedHashSet<String>()

        for (raw in parts) {
            var cleaned = raw.trim().lowercase()
            if (cleaned.isEmpty()) continue
            if (RATIO_INDICATOR_REGEX.matches(cleaned) || TIMESTAMP_REGEX.matches(cleaned)) {
                continue
            }
            if (cleaned.startsWith("like this video") ||
                cleaned.startsWith("unlike this video") ||
                cleaned.startsWith("dislike this video") ||
                cleaned.startsWith("remove dislike") ||
                cleaned.startsWith("share this video") ||
                cleaned.startsWith("remix this") ||
                cleaned.startsWith("use this sound") ||
                cleaned.startsWith("view comments") ||
                cleaned.startsWith("open comments") ||
                cleaned.startsWith("turn on captions") ||
                cleaned.startsWith("turn off captions") ||
                cleaned.startsWith("save to playlist") ||
                cleaned.startsWith("tap to ") ||
                cleaned.startsWith("seek slider") ||
                cleaned.startsWith("not interested") ||
                cleaned.startsWith("skip sponsor") ||
                cleaned.startsWith("skip intro") ||
                cleaned.startsWith("skip outro") ||
                cleaned.startsWith("playback speed") ||
                cleaned.startsWith("copy link") ||
                cleaned == "original sound" ||
                cleaned == "more actions" ||
                cleaned == "shorts player" ||
                YOUTUBE_METRIC_LINE_REGEX.matches(cleaned) ||
                YOUTUBE_VIEW_COMMENTS_REGEX.matches(cleaned)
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

            for (match in TOKEN_REGEX.findAll(cleaned)) {
                val word = match.value
                if (word in YOUTUBE_STOP_WORDS) continue
                if (VOLATILE_NUMBER_REGEX.matches(word)) continue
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
        var transferredWinner: AccessibilityNodeInfo? = null
        val acquired = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            ArrayList<AccessibilityNodeInfo>(16)
        } else {
            null
        }
        val containerRect = Rect(pagerRect)

        // Unwrap up to 2 nested full-screen pager wrappers (e.g. ViewPager2 -> internal RecyclerView -> pages)
        try {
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
                    acquired?.add(child)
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

                val winner = bestChild ?: return null

                val cls: CharSequence? = winner.className
                val isInnerPager = visibleFullWidthCount == 1 &&
                    bestCov >= 0.90f &&
                    (containsIgnoreCase(cls, "recyclerview") || containsIgnoreCase(cls, "viewpager"))
                if (isInnerPager) {
                    container = winner
                    winner.getBoundsInScreen(containerRect)
                } else {
                    transferredWinner = winner
                    return DominantPage(winner, bestCov)
                }
            }
            return null
        } finally {
            if (acquired != null) {
                val seen = java.util.Collections.newSetFromMap(
                    java.util.IdentityHashMap<AccessibilityNodeInfo, Boolean>(acquired.size)
                )
                for (i in 0 until acquired.size) {
                    val n = acquired[i]
                    if (n !== pager && n !== transferredWinner && seen.add(n)) {
                        recycleIfNeeded(n)
                    }
                }
            }
        }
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
        try {
            while (queue.isNotEmpty() && visited < PAGE_SUBTREE_MAX_NODES) {
                val node = queue.removeFirst()
                try {
                    visited++
                    if (node !== pageRoot && !node.isVisibleToUser) continue

                    val viewId: String? = node.viewIdResourceName
                    val textCs: CharSequence? = node.text
                    val descCs: CharSequence? = node.contentDescription
                    val hasText = !isNullOrBlankCharSeq(textCs)
                    val hasDesc = !isNullOrBlankCharSeq(descCs)
                    if (hasText || hasDesc) {
                        val isPriority = fingerprintIds.isNotEmpty() &&
                            !viewId.isNullOrEmpty() &&
                            containsAnyIgnoreCase(viewId, fingerprintIds)
                        node.getBoundsInScreen(rect)
                        if (isPriority) {
                            if (rect.bottom > 0 && rect.top < screenHeightPx) {
                                if (hasText && trimmedLength(textCs) in 2..160) priorityOut.add(textCs!!.toString().trim())
                                if (hasDesc && trimmedLength(descCs) in 2..160) priorityOut.add(descCs!!.toString().trim())
                            }
                        } else if (rect.top >= 0 && rect.top < bottomChromeCutoff && rect.bottom <= screenHeightPx) {
                            if (hasText && trimmedLength(textCs) in 3..120) fallbackOut.add(textCs!!.toString().trim())
                            if (hasDesc && trimmedLength(descCs) in 4..120) fallbackOut.add(descCs!!.toString().trim())
                        }
                    }
                    val n = node.childCount.coerceAtMost(20)
                    for (i in 0 until n) {
                        node.getChild(i)?.let { queue.add(it) }
                    }
                } finally {
                    if (node !== pageRoot) recycleIfNeeded(node)
                }
            }
        } finally {
            recycleRemaining(queue, pageRoot)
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
        isInstagramStoryClassCharSeq(classNameLower)

    private fun isInstagramStoryClassCharSeq(className: CharSequence?): Boolean =
        containsIgnoreCase(className, "reelviewer") ||
            containsIgnoreCase(className, "reelviewactivity") ||
            containsIgnoreCase(className, "reelviewfragment") ||
            containsIgnoreCase(className, "storyviewer") ||
            containsIgnoreCase(className, "storiesviewer") ||
            containsIgnoreCase(className, "showreel") ||
            containsIgnoreCase(className, "storiesactivity") ||
            containsIgnoreCase(className, "storyactivity") ||
            containsIgnoreCase(className, "highlightviewer")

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
    ): Boolean = isInstagramHardStoryUiCue(
        textLower = textLower,
        descLower = descLower,
        isProgressLike = isProgressLike,
        topPx = topPx,
        bottomPx = bottomPx,
        widthPx = widthPx,
        heightPx = heightPx,
        screenHeightPx = screenHeightPx,
        screenWidthPx = screenWidthPx
    ) || isInstagramBottomReplyUiCue(
        textLower = textLower,
        descLower = descLower,
        hintLower = hintLower,
        isEditText = isEditText,
        topPx = topPx,
        screenHeightPx = screenHeightPx
    )

    internal fun isInstagramHardStoryUiCue(
        textLower: String,
        descLower: String,
        isProgressLike: Boolean,
        topPx: Int,
        bottomPx: Int,
        widthPx: Int,
        heightPx: Int,
        screenHeightPx: Int,
        screenWidthPx: Int
    ): Boolean = isInstagramHardStoryUiCueCharSeq(
        textCs = textLower,
        descCs = descLower,
        isProgressLike = isProgressLike,
        topPx = topPx,
        bottomPx = bottomPx,
        widthPx = widthPx,
        heightPx = heightPx,
        screenHeightPx = screenHeightPx,
        screenWidthPx = screenWidthPx
    )

    private fun isInstagramHardStoryUiCueCharSeq(
        textCs: CharSequence?,
        descCs: CharSequence?,
        isProgressLike: Boolean,
        topPx: Int,
        bottomPx: Int,
        widthPx: Int,
        heightPx: Int,
        screenHeightPx: Int,
        screenWidthPx: Int
    ): Boolean {
        if (screenHeightPx <= 0) return false
        if (hasHardStoryTextCue(textCs) || hasHardStoryTextCue(descCs)) return true

        // Stories ALWAYS have a thin horizontal progress bar across the top; Reels puts it at the bottom.
        if (isProgressLike && screenWidthPx > 0 &&
            topPx >= 0 && bottomPx <= (screenHeightPx * 0.16f).toInt() &&
            widthPx >= (screenWidthPx * 0.55f).toInt() &&
            heightPx in 1..(screenHeightPx * 0.05f).toInt()
        ) {
            return true
        }

        // Story-only bottom actions
        if (topPx >= (screenHeightPx * 0.70f).toInt()) {
            if (hasHardStoryBottomActionCue(textCs) || hasHardStoryBottomActionCue(descCs)) {
                return true
            }
        }

        // Top Story header markers
        if (topPx <= (screenHeightPx * 0.18f).toInt()) {
            if (hasHardStoryHeaderCue(textCs) || hasHardStoryHeaderCue(descCs)) {
                return true
            }
        }

        return false
    }

    private fun hasHardStoryTextCue(cs: CharSequence?): Boolean {
        if (cs == null || cs.isEmpty()) return false
        return containsIgnoreCase(cs, "pause story") ||
            containsIgnoreCase(cs, "next story") ||
            containsIgnoreCase(cs, "previous story") ||
            containsIgnoreCase(cs, "mute story") ||
            containsIgnoreCase(cs, "unmute story") ||
            containsIgnoreCase(cs, "stop watching story")
    }

    private fun hasHardStoryBottomActionCue(cs: CharSequence?): Boolean {
        if (cs == null || cs.isEmpty()) return false
        return equalsTrimmedIgnoreCase(cs, "add to your story") ||
            equalsTrimmedIgnoreCase(cs, "share to story")
    }

    private fun hasHardStoryHeaderCue(cs: CharSequence?): Boolean {
        if (cs == null || cs.isEmpty()) return false
        return equalsTrimmedIgnoreCase(cs, "your story") ||
            equalsTrimmedIgnoreCase(cs, "close friends") ||
            startsWithTrimmedIgnoreCase(cs, "story of ") ||
            equalsTrimmedIgnoreCase(cs, "sponsored story") ||
            equalsTrimmedIgnoreCase(cs, "add to highlight")
    }

    internal fun isInstagramBottomReplyUiCue(
        textLower: String,
        descLower: String,
        hintLower: String,
        isEditText: Boolean,
        topPx: Int,
        screenHeightPx: Int
    ): Boolean = isInstagramBottomReplyUiCueCharSeq(
        textCs = textLower,
        descCs = descLower,
        hintCs = hintLower,
        isEditText = isEditText,
        topPx = topPx,
        screenHeightPx = screenHeightPx
    )

    private fun isInstagramBottomReplyUiCueCharSeq(
        textCs: CharSequence?,
        descCs: CharSequence?,
        hintCs: CharSequence?,
        isEditText: Boolean,
        topPx: Int,
        screenHeightPx: Int
    ): Boolean {
        if (screenHeightPx <= 0 || topPx < (screenHeightPx * 0.70f).toInt()) return false
        if (isEditText && (
                hasBottomReplyEditTextCue(textCs) ||
                    hasBottomReplyEditTextCue(descCs) ||
                    hasBottomReplyEditTextCue(hintCs)
                )
        ) {
            return true
        }
        return hasBottomReplyLabelCue(textCs) ||
            hasBottomReplyLabelCue(descCs) ||
            hasBottomReplyLabelCue(hintCs)
    }

    private fun hasBottomReplyEditTextCue(cs: CharSequence?): Boolean {
        if (cs == null || cs.isEmpty()) return false
        return containsIgnoreCase(cs, "send message") || containsIgnoreCase(cs, "reply")
    }

    private fun hasBottomReplyLabelCue(cs: CharSequence?): Boolean {
        if (cs == null || cs.isEmpty()) return false
        return equalsTrimmedIgnoreCase(cs, "send message") ||
            startsWithTrimmedIgnoreCase(cs, "send message ") ||
            startsWithTrimmedIgnoreCase(cs, "reply to ")
    }

    internal fun isInstagramHardStoryViewId(viewIdLower: String): Boolean =
        isInstagramHardStoryViewIdCharSeq(viewIdLower)

    private fun isInstagramHardStoryViewIdCharSeq(viewId: CharSequence?): Boolean =
        containsAnyIgnoreCase(viewId, INSTAGRAM_HARD_STORY_VIEWER_IDS)

    internal fun isInstagramReplyComposerViewId(viewIdLower: String): Boolean =
        isInstagramReplyComposerViewIdCharSeq(viewIdLower)

    private fun isInstagramReplyComposerViewIdCharSeq(viewId: CharSequence?): Boolean =
        containsAnyIgnoreCase(viewId, INSTAGRAM_REPLY_COMPOSER_IDS)

    internal fun isInstagramStoryViewId(viewIdLower: String): Boolean =
        INSTAGRAM_STORY_VIEWER_IDS.any { viewIdLower.contains(it) }

    internal fun isInstagramReelsViewerId(viewIdLower: String): Boolean =
        !isInstagramStoryViewId(viewIdLower) && INSTAGRAM_VIEWER_IDS.any { viewIdLower.contains(it) }

    internal fun shouldCountAsInstagramReel(
        foundStoryViewerId: Boolean,
        foundStrictPagerId: Boolean,
        foundSecondaryViewerId: Boolean,
        selectedReelsTab: Boolean,
        selectedNonReelTab: Boolean,
        foundNonReelPageMarker: Boolean,
        foundFullScreenInlineReel: Boolean,
        foundFullScreenPager: Boolean,
        classHintMatch: Boolean,
        foundReplyBarCue: Boolean = false
    ): Boolean = when {
        // Hard Instagram Stories signals ALWAYS win — never count or show pill on Stories!
        foundStoryViewerId -> false
        // Explicit full-screen Reels pager (works when opened from Reels tab, DM, Home, Profile, Audio, or Explore!)
        foundStrictPagerId -> true
        // Instagram DM Reels viewer: bottom "Reply to..." / "Send message" bar INSIDE clips_viewer_* / direct_clips_viewer (no Story cues!)
        foundReplyBarCue && (foundSecondaryViewerId || (classHintMatch && foundFullScreenInlineReel)) -> true
        // Plain DM chat thread or Story without hard cues -> NEVER count!
        foundReplyBarCue -> false
        // Unambiguously selected Reels bottom tab with no pushed Profile/Audio/Feed/Search page on top
        selectedReelsTab && !selectedNonReelTab && !foundNonReelPageMarker -> true
        // If user is on Home / Profile / Audio / Search / Explore / DM without a full-screen Reels pager, NEVER count!
        selectedNonReelTab || foundNonReelPageMarker -> false
        // Secondary viewer layout containers (already required >= 72% height)
        foundSecondaryViewerId -> true
        // Otherwise require near-fullscreen inline clips (>= 80% height) + pager OR viewer Activity
        foundFullScreenInlineReel && foundFullScreenPager -> true
        classHintMatch -> true
        else -> false
    }

    private const val IG_FLAG_WIDE_CLICKABLE_BTN = 1
    private const val IG_FLAG_SMALL_CLICKABLE_BTN = 2

    private class InstagramExclusionState {
        var hasHardStoryCue = false
        var hasAdViewId = false
        var hasSponsoredLabel = false
        var hasAdCta = false
        var hasSuggestionViewId = false
        var hasSuggestionStrongHeader = false
        var hasSuggestedForYouCue = false
        var hasSeeAllCue = false
        var hasFollowSuggestionContext = false
        var hasReelUfiAction = false
        val followButtonCenters = mutableListOf<Pair<Int, Int>>()

        fun recordFollowButton(cx: Int, cy: Int) {
            val dup = followButtonCenters.any { (ex, ey) ->
                kotlin.math.abs(cx - ex) < 160 && kotlin.math.abs(cy - ey) < 100
            }
            if (!dup) followButtonCenters.add(cx to cy)
        }

        fun isExcluded(): Boolean = shouldExcludeInstagramPage(
            hasAdViewId = hasAdViewId,
            hasSponsoredLabel = hasSponsoredLabel,
            hasAdCta = hasAdCta,
            hasSuggestionViewId = hasSuggestionViewId,
            hasSuggestionStrongHeader = hasSuggestionStrongHeader,
            hasSuggestedForYouCue = hasSuggestedForYouCue,
            hasSeeAllCue = hasSeeAllCue,
            hasFollowSuggestionContext = hasFollowSuggestionContext,
            distinctFollowButtonCount = followButtonCenters.size,
            hasReelUfiAction = hasReelUfiAction
        )
    }

    private fun collectInstagramPageTokensAndExclusion(
        pageRoot: AccessibilityNodeInfo,
        fingerprintIds: List<String>,
        screenHeightPx: Int,
        screenWidthPx: Int,
        bottomChromeCutoff: Int,
        priorityOut: LinkedHashSet<String>,
        fallbackOut: LinkedHashSet<String>,
        checkHardStory: Boolean = false
    ): InstagramExclusionState {
        val state = InstagramExclusionState()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val flagsQueue = ArrayDeque<Int>()
        queue.add(pageRoot)
        flagsQueue.add(0)
        var visited = 0
        val rect = Rect()
        try {
            while (queue.isNotEmpty() && visited < INSTAGRAM_PAGE_SUBTREE_MAX_NODES) {
                val node = queue.removeFirst()
                val ancestorFlags = flagsQueue.removeFirst()
                try {
                    visited++
                    if (node !== pageRoot && !node.isVisibleToUser) continue

                    val viewId: String? = node.viewIdResourceName
                    val hasViewId = !viewId.isNullOrEmpty()
                    val nodeClass: CharSequence? = node.className
                    val textCs: CharSequence? = node.text
                    val descCs: CharSequence? = node.contentDescription
                    val hasText = !isNullOrBlankCharSeq(textCs)
                    val hasDesc = !isNullOrBlankCharSeq(descCs)
                    node.getBoundsInScreen(rect)

                    if (checkHardStory) {
                        if (hasViewId && isInstagramHardStoryViewIdCharSeq(viewId)) {
                            state.hasHardStoryCue = true
                            return state
                        }
                        val isProgressLike = containsIgnoreCase(nodeClass, "progressbar") || containsIgnoreCase(viewId, "progress")
                        if ((hasText || hasDesc || isProgressLike) &&
                            isInstagramHardStoryUiCueCharSeq(
                                textCs = textCs,
                                descCs = descCs,
                                isProgressLike = isProgressLike,
                                topPx = rect.top,
                                bottomPx = rect.bottom,
                                widthPx = rect.width(),
                                heightPx = rect.height(),
                                screenHeightPx = screenHeightPx,
                                screenWidthPx = screenWidthPx
                            )
                        ) {
                            state.hasHardStoryCue = true
                            return state
                        }
                    }

                    val visibleInY = screenHeightPx <= 0 || (rect.bottom > 0 && rect.top < screenHeightPx)
                    val visibleInX = screenWidthPx <= 0 || (rect.right > 0 && rect.left < screenWidthPx)
                    var rawText: String? = null
                    var rawDesc: String? = null
                    var textLower = ""
                    var descLower = ""
                    if (visibleInY && visibleInX && (hasText || hasDesc)) {
                        if (hasText) {
                            rawText = textCs!!.toString().trim()
                            textLower = rawText.lowercase()
                        }
                        if (hasDesc) {
                            rawDesc = descCs!!.toString().trim()
                            descLower = rawDesc.lowercase()
                        }
                    }

                    val childFlags = updateInstagramExclusionState(
                        state = state,
                        node = node,
                        viewId = viewId,
                        nodeClass = nodeClass,
                        textLower = textLower,
                        descLower = descLower,
                        rect = rect,
                        screenHeightPx = screenHeightPx,
                        screenWidthPx = screenWidthPx,
                        ancestorFlags = ancestorFlags
                    )

                    if (hasText || hasDesc) {
                        val isPriority = fingerprintIds.isNotEmpty() &&
                            hasViewId &&
                            containsAnyIgnoreCase(viewId, fingerprintIds)
                        if (isPriority) {
                            if (rect.bottom > 0 && rect.top < screenHeightPx) {
                                if (hasText && trimmedLength(textCs) in 2..160) {
                                    priorityOut.add(rawText ?: textCs!!.toString().trim())
                                }
                                if (hasDesc && trimmedLength(descCs) in 2..160) {
                                    priorityOut.add(rawDesc ?: descCs!!.toString().trim())
                                }
                            }
                        } else if (rect.top >= 0 && rect.top < bottomChromeCutoff && rect.bottom <= screenHeightPx) {
                            if (hasText && trimmedLength(textCs) in 3..120) {
                                fallbackOut.add(rawText ?: textCs!!.toString().trim())
                            }
                            if (hasDesc && trimmedLength(descCs) in 4..120) {
                                fallbackOut.add(rawDesc ?: descCs!!.toString().trim())
                            }
                        }
                    }

                    val n = node.childCount.coerceAtMost(24)
                    for (i in 0 until n) {
                        node.getChild(i)?.let {
                            queue.add(it)
                            flagsQueue.add(childFlags)
                        }
                    }
                } finally {
                    if (node !== pageRoot) recycleIfNeeded(node)
                }
            }
        } finally {
            recycleRemaining(queue, pageRoot)
        }
        return state
    }

    private fun updateInstagramExclusionState(
        state: InstagramExclusionState,
        node: AccessibilityNodeInfo,
        viewId: CharSequence?,
        nodeClass: CharSequence?,
        textLower: String,
        descLower: String,
        rect: Rect,
        screenHeightPx: Int,
        screenWidthPx: Int,
        ancestorFlags: Int
    ): Int {
        val visibleInY = screenHeightPx <= 0 || (rect.bottom > 0 && rect.top < screenHeightPx)
        val visibleInX = screenWidthPx <= 0 || (rect.right > 0 && rect.left < screenWidthPx)
        val isClickable = node.isClickable
        var nextFlags = ancestorFlags
        if (isClickable && screenHeightPx > 0) {
            val h = rect.height()
            val w = rect.width()
            if (h in 1..(screenHeightPx * 0.14f).toInt() &&
                rect.top >= (screenHeightPx * 0.42f).toInt() &&
                (screenWidthPx <= 0 || w >= (screenWidthPx * 0.40f).toInt())
            ) {
                nextFlags = nextFlags or IG_FLAG_WIDE_CLICKABLE_BTN
            }
            if (h in 1..(screenHeightPx * 0.12f).toInt() &&
                (screenWidthPx <= 0 || w in 1..(screenWidthPx * 0.55f).toInt())
            ) {
                nextFlags = nextFlags or IG_FLAG_SMALL_CLICKABLE_BTN
            }
        }
        if (!visibleInY || !visibleInX) return nextFlags

        val hasViewId = !viewId.isNullOrEmpty()
        if (hasViewId) {
            if (!state.hasAdViewId && isInstagramAdViewIdCharSeq(viewId)) {
                state.hasAdViewId = true
            }
            if (!state.hasSuggestionViewId && isInstagramSuggestionViewIdCharSeq(viewId)) {
                state.hasSuggestionViewId = true
            }
            if (!state.hasReelUfiAction && isInstagramReelUfiViewIdCharSeq(viewId)) {
                state.hasReelUfiAction = true
            }
        }

        if (textLower.isEmpty() && descLower.isEmpty()) return nextFlags

        val isButtonClass = containsIgnoreCase(nodeClass, "button")
        val inWideBtn = (ancestorFlags and IG_FLAG_WIDE_CLICKABLE_BTN) != 0
        val inSmallBtn = (ancestorFlags and IG_FLAG_SMALL_CLICKABLE_BTN) != 0

        if (!state.hasSponsoredLabel && isInstagramSponsoredLabelCharSeq(textLower, descLower, viewId)) {
            state.hasSponsoredLabel = true
        }
        if (!state.hasAdCta && isInstagramAdCtaCueCharSeq(
                textLower = textLower,
                descLower = descLower,
                viewId = viewId,
                isButtonLike = isButtonClass || isClickable || inWideBtn,
                topPx = rect.top,
                bottomPx = rect.bottom,
                widthPx = rect.width(),
                screenHeightPx = screenHeightPx,
                screenWidthPx = screenWidthPx
            )
        ) {
            state.hasAdCta = true
        }

        val isCaptionOrComment = containsIgnoreCase(viewId, "caption") || containsIgnoreCase(viewId, "comment")
        if (!isCaptionOrComment) {
            val isTabNode = containsIgnoreCase(viewId, "_tab") || containsIgnoreCase(viewId, "tab_")
            if (!isTabNode) {
                if (textLower.isNotEmpty()) updateInstagramCandidateState(state, textLower)
                if (descLower.isNotEmpty()) updateInstagramCandidateState(state, descLower)
            }
            val isFollowBtnLike = isButtonClass || isClickable || inSmallBtn ||
                containsIgnoreCase(viewId, "follow_button") || containsIgnoreCase(viewId, "follow_btn")
            if (isFollowBtnLike && !isTabNode &&
                isInstagramFollowButtonCueCharSeq(textLower, descLower, viewId) &&
                rect.width() > 0 && rect.height() > 0
            ) {
                state.recordFollowButton(rect.centerX(), rect.centerY())
            }
        }
        return nextFlags
    }

    private fun updateInstagramCandidateState(state: InstagramExclusionState, candidate: String) {
        if (!state.hasSuggestionStrongHeader && isInstagramSuggestionHeader(candidate)) {
            state.hasSuggestionStrongHeader = true
        }
        if (!state.hasSuggestedForYouCue &&
            (candidate == "suggested for you" || candidate == "suggested accounts for you" ||
                candidate.startsWith("suggested for you ·") || candidate.startsWith("suggested for you •"))
        ) {
            state.hasSuggestedForYouCue = true
        }
        if (!state.hasSeeAllCue && (candidate == "see all" || candidate == "see all suggestions")) {
            state.hasSeeAllCue = true
        }
        if (!state.hasFollowSuggestionContext && (
                candidate.startsWith("followed by ") ||
                    candidate == "follows you" ||
                    candidate == "new to instagram" ||
                    candidate.contains("mutual friend") ||
                    candidate.startsWith("suggested because") ||
                    candidate.startsWith("similar to ") ||
                    candidate == "in your contacts"
                )
        ) {
            state.hasFollowSuggestionContext = true
        }
        if (!state.hasReelUfiAction && isInstagramReelUfiLabel(candidate)) {
            state.hasReelUfiAction = true
        }
    }

    internal fun isInstagramAdViewId(viewIdLower: String): Boolean =
        isInstagramAdViewIdCharSeq(viewIdLower)

    private fun isInstagramAdViewIdCharSeq(viewId: CharSequence?): Boolean {
        if (viewId.isNullOrEmpty()) return false
        if (!containsIgnoreCase(viewId, "ad") && !containsIgnoreCase(viewId, "sponsored")) {
            return false
        }
        val start = idNameStartIndex(viewId)
        val sub = if (start > 0) viewId.subSequence(start, viewId.length) else viewId
        return INSTAGRAM_AD_VIEW_ID_REGEX.containsMatchIn(sub)
    }

    internal fun isInstagramSuggestionViewId(viewIdLower: String): Boolean =
        isInstagramSuggestionViewIdCharSeq(viewIdLower)

    private fun isInstagramSuggestionViewIdCharSeq(viewId: CharSequence?): Boolean {
        if (viewId.isNullOrEmpty()) return false
        val start = idNameStartIndex(viewId)
        return containsAnyIgnoreCase(viewId, INSTAGRAM_SUGGESTION_VIEW_IDS, start)
    }

    internal fun isInstagramSponsoredLabel(
        textLower: String,
        descLower: String,
        viewIdLower: String
    ): Boolean = isInstagramSponsoredLabelCharSeq(textLower, descLower, viewIdLower)

    private fun isInstagramSponsoredLabelCharSeq(
        textLower: String,
        descLower: String,
        viewId: CharSequence?
    ): Boolean {
        if (containsIgnoreCase(viewId, "caption") || containsIgnoreCase(viewId, "comment")) return false
        return matchesSponsoredLabel(textLower) || matchesSponsoredLabel(descLower)
    }

    private fun matchesSponsoredLabel(raw: String): Boolean {
        val s = raw.trim()
        if (s.isEmpty() || s.length > 80) return false
        if (s.contains("not sponsored") ||
            s.contains("isn't sponsored") ||
            s.contains("isnt sponsored") ||
            s.contains("never sponsored") ||
            s.contains("no sponsored") ||
            s.contains("unsponsored") ||
            s.contains("un-sponsored") ||
            s.contains("paid partnership")
        ) {
            return false
        }
        if (s in INSTAGRAM_AD_EXACT_LABELS) return true
        if (INSTAGRAM_SPONSORED_PREFIX_REGEX.matches(s)) return true
        if (INSTAGRAM_SPONSORED_SUFFIX_REGEX.matches(s)) return true
        if (INSTAGRAM_AD_PREFIX_REGEX.matches(s)) return true
        return false
    }

    internal fun isInstagramAdCtaCue(
        textLower: String,
        descLower: String,
        viewIdLower: String,
        isButtonLike: Boolean,
        topPx: Int,
        bottomPx: Int,
        widthPx: Int,
        screenHeightPx: Int,
        screenWidthPx: Int
    ): Boolean = isInstagramAdCtaCueCharSeq(
        textLower = textLower,
        descLower = descLower,
        viewId = viewIdLower,
        isButtonLike = isButtonLike,
        topPx = topPx,
        bottomPx = bottomPx,
        widthPx = widthPx,
        screenHeightPx = screenHeightPx,
        screenWidthPx = screenWidthPx
    )

    private fun isInstagramAdCtaCueCharSeq(
        textLower: String,
        descLower: String,
        viewId: CharSequence?,
        isButtonLike: Boolean,
        topPx: Int,
        bottomPx: Int,
        widthPx: Int,
        screenHeightPx: Int,
        screenWidthPx: Int
    ): Boolean {
        if (containsIgnoreCase(viewId, "caption") || containsIgnoreCase(viewId, "comment")) return false
        if (screenHeightPx > 0 && (topPx < (screenHeightPx * 0.42f).toInt() || bottomPx > (screenHeightPx * 0.96f).toInt())) {
            return false
        }
        val wideEnough = screenWidthPx > 0 && widthPx >= (screenWidthPx * 0.40f).toInt()
        if (!isButtonLike && !wideEnough) return false
        return matchesAdCtaExact(textLower) || matchesAdCtaExact(descLower)
    }

    private fun matchesAdCtaExact(raw: String): Boolean {
        if (raw.isEmpty()) return false
        val cleaned = raw.trim()
            .removeSuffix(", button")
            .removeSuffix(". button")
            .removeSuffix(" button")
            .trim()
        return cleaned in INSTAGRAM_AD_CTA_EXACT
    }

    internal fun isInstagramSuggestionHeader(candidateLower: String): Boolean {
        val s = candidateLower.trim()
        if (s in INSTAGRAM_SUGGESTION_STRONG_HEADERS) return true
        return INSTAGRAM_SUGGESTION_STRONG_HEADERS.any { header ->
            s.startsWith("$header ·") || s.startsWith("$header •") || s.startsWith("$header,")
        }
    }

    internal fun isInstagramFollowButtonCue(
        textLower: String,
        descLower: String,
        viewIdLower: String
    ): Boolean = isInstagramFollowButtonCueCharSeq(textLower, descLower, viewIdLower)

    private fun isInstagramFollowButtonCueCharSeq(
        textLower: String,
        descLower: String,
        viewId: CharSequence?
    ): Boolean {
        if (containsIgnoreCase(viewId, "caption") ||
            containsIgnoreCase(viewId, "comment") ||
            containsIgnoreCase(viewId, "tab")
        ) {
            return false
        }
        return matchesFollowButton(textLower) || matchesFollowButton(descLower)
    }

    private fun matchesFollowButton(raw: String): Boolean {
        if (raw.isEmpty()) return false
        val cleaned = raw.trim()
            .removeSuffix(", button")
            .removeSuffix(". button")
            .removeSuffix(" button")
            .trim()
        if (cleaned == "follow" || cleaned == "follow back") return true
        if (INSTAGRAM_FOLLOW_USER_REGEX.matches(cleaned)) {
            val target = cleaned.removePrefix("follow").trim().removePrefix("@")
            if (target !in INSTAGRAM_FOLLOW_STOP_TARGETS) return true
        }
        return false
    }

    private fun isInstagramReelUfiViewIdCharSeq(viewId: CharSequence?): Boolean =
        containsIgnoreCase(viewId, "clips_ufi") ||
            containsIgnoreCase(viewId, "clips_caption") ||
            containsIgnoreCase(viewId, "clips_audio") ||
            containsIgnoreCase(viewId, "clips_music") ||
            containsIgnoreCase(viewId, "clips_like") ||
            containsIgnoreCase(viewId, "clips_comment") ||
            containsIgnoreCase(viewId, "clips_share")

    private fun isInstagramReelUfiLabel(candidateLower: String): Boolean =
        candidateLower == "like" ||
            candidateLower == "unlike" ||
            candidateLower.startsWith("like number") ||
            candidateLower == "comment" ||
            candidateLower == "comments" ||
            candidateLower.startsWith("view comment") ||
            candidateLower == "share" ||
            candidateLower == "send" ||
            candidateLower == "remix" ||
            candidateLower == "save" ||
            candidateLower == "original audio" ||
            candidateLower.startsWith("audio by ") ||
            candidateLower.startsWith("use audio")

    internal fun shouldExcludeInstagramPage(
        hasAdViewId: Boolean,
        hasSponsoredLabel: Boolean,
        hasAdCta: Boolean,
        hasSuggestionViewId: Boolean,
        hasSuggestionStrongHeader: Boolean,
        hasSuggestedForYouCue: Boolean,
        hasSeeAllCue: Boolean,
        hasFollowSuggestionContext: Boolean,
        distinctFollowButtonCount: Int,
        hasReelUfiAction: Boolean
    ): Boolean = when {
        hasAdViewId || hasSponsoredLabel || hasAdCta -> true
        hasSuggestionViewId || hasSuggestionStrongHeader -> true
        distinctFollowButtonCount >= 3 -> true
        distinctFollowButtonCount >= 2 && (hasSuggestedForYouCue || hasSeeAllCue || hasFollowSuggestionContext || !hasReelUfiAction) -> true
        hasSuggestedForYouCue && (hasSeeAllCue || (hasFollowSuggestionContext && !hasReelUfiAction)) -> true
        else -> false
    }

    /**
     * Strips volatile counters ("53K", "1,035", "1/3", "2h ago") and UI chrome words
     * so ticking like/comment counters or caption expansion don't look like a new reel.
     */
    internal fun extractStableTokens(parts: Collection<String>): Set<String> {
        val result = LinkedHashSet<String>()
        for (part in parts) {
            // Skip carousel indicators like "1/3" or pure timestamps like "0:12"
            if (RATIO_INDICATOR_REGEX.matches(part) || TIMESTAMP_REGEX.matches(part)) {
                continue
            }
            for (match in TOKEN_REGEX.findAll(part.lowercase())) {
                val word = match.value
                if (word in STOP_WORDS) continue
                if (VOLATILE_NUMBER_REGEX.matches(word)) continue
                result.add(word)
                if (result.size >= 36) return result
            }
        }
        return result
    }

    internal fun isMessengerPackage(packageName: String): Boolean =
        MESSENGER_PACKAGES.any { equalsIgnoreCase(packageName, it) }

    /**
     * Dedicated detector for Reels opened directly inside Facebook Messenger (com.facebook.orca /
     * com.facebook.mlite), including single shared Reels opened from a chat thread.
     * Strictly excludes normal Messenger chats, inbox, voice/video calls, and Stories (montage).
     */
    private fun inspectMessengerReel(
        root: AccessibilityNodeInfo?,
        className: String?,
        screenHeightPx: Int,
        screenWidthPx: Int
    ): ReelSnapshot {
        if (screenWidthPx > 0 && screenHeightPx > 0 && screenWidthPx > screenHeightPx) {
            return ReelSnapshot(inViewer = false)
        }
        val classHintMatch = containsIgnoreCase(className, "reelsviewer") ||
            containsIgnoreCase(className, "fbshorts") ||
            containsIgnoreCase(className, "shortformvideo") ||
            containsIgnoreCase(className, "reelsactivity") ||
            containsIgnoreCase(className, "clipsviewer")

        if (containsIgnoreCase(className, "montage") ||
            containsIgnoreCase(className, "storyviewer") ||
            containsIgnoreCase(className, "storiesviewer") ||
            containsIgnoreCase(className, "incall") ||
            containsIgnoreCase(className, "callactivity")
        ) {
            return ReelSnapshot(inViewer = false)
        }
        if (root == null) {
            return if (classHintMatch) {
                ReelSnapshot(inViewer = true, confidence = DetectionConfidence.MEDIUM)
            } else {
                ReelSnapshot(inViewer = false)
            }
        }

        var isChatOrStory = false
        var selectedMessengerTab = false
        var hasStrongViewerId = false
        var hasFullScreenMediaSurface = false
        var hasExplicitReelCue = false
        var hasFollowOrAudioCue = false
        var rightRailActionCount = 0
        var pagerIndex: Int? = null
        var bestPagerNode: AccessibilityNodeInfo? = null
        val bestPagerRect = Rect()
        var bestPagerPriority = 0
        val fallbackParts = LinkedHashSet<String>()
        val rightRailSeen = HashSet<String>()
        val rect = Rect()

        val minMediaHeight = (screenHeightPx * 0.70f).toInt().coerceAtLeast(450)
        val minMediaWidth = if (screenWidthPx > 0) (screenWidthPx * 0.75f).toInt() else 0
        val rightRailLeftCutoff = if (screenWidthPx > 0) (screenWidthPx * 0.65f).toInt() else 0
        val rightRailTopCutoff = (screenHeightPx * 0.25f).toInt()
        val bottomChromeCutoff = (screenHeightPx * 0.94f).toInt()
        val bottomComposerCutoff = (screenHeightPx * 0.70f).toInt()

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val acquiredNodes = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            ArrayList<AccessibilityNodeInfo>(128)
        } else {
            null
        }
        queue.add(root)
        var visited = 0
        try {
            while (queue.isNotEmpty() && visited < MAX_NODES) {
                val node = queue.removeFirst()
                try {
                    visited++
                    if (node !== root && !node.isVisibleToUser) continue

                    val viewId: String? = node.viewIdResourceName
                    val hasViewId = !viewId.isNullOrEmpty()
                    val nodeClass: CharSequence? = node.className
                    val textCs: CharSequence? = node.text
                    val descCs: CharSequence? = node.contentDescription
                    val hasText = !isNullOrBlankCharSeq(textCs)
                    val hasDesc = !isNullOrBlankCharSeq(descCs)
                    node.getBoundsInScreen(rect)

                    // Reject Messenger chats, inbox, calls, and Stories (montage)
                    if (hasViewId && containsAnyIgnoreCase(viewId, MESSENGER_CHAT_OR_STORY_IDS)) {
                        isChatOrStory = true
                        return ReelSnapshot(inViewer = false)
                    }
                    val isEditText = containsIgnoreCase(nodeClass, "edittext")
                    if (isEditText && rect.top >= bottomComposerCutoff) {
                        val hintCs = node.hintText
                        if (isMessengerComposerCue(textCs) ||
                            isMessengerComposerCue(descCs) ||
                            isMessengerComposerCue(hintCs)
                        ) {
                            isChatOrStory = true
                            return ReelSnapshot(inViewer = false)
                        }
                    }
                    val isProgressLike = containsIgnoreCase(nodeClass, "progressbar") || containsIgnoreCase(viewId, "progress")
                    if (isProgressLike && screenWidthPx > 0 &&
                        rect.top >= 0 && rect.bottom <= (screenHeightPx * 0.16f).toInt() &&
                        rect.width() >= (screenWidthPx * 0.55f).toInt() &&
                        rect.height() in 1..(screenHeightPx * 0.05f).toInt()
                    ) {
                        isChatOrStory = true
                        return ReelSnapshot(inViewer = false)
                    }
                    if (isMessengerStoryCue(textCs) || isMessengerStoryCue(descCs)) {
                        isChatOrStory = true
                        return ReelSnapshot(inViewer = false)
                    }

                    if (node.isSelected) {
                        val tabCue = if (hasDesc) descCs else textCs
                        if (equalsTrimmedIgnoreCase(tabCue, "chats") ||
                            equalsTrimmedIgnoreCase(tabCue, "people") ||
                            equalsTrimmedIgnoreCase(tabCue, "stories") ||
                            equalsTrimmedIgnoreCase(tabCue, "calls") ||
                            equalsTrimmedIgnoreCase(tabCue, "marketplace")
                        ) {
                            selectedMessengerTab = true
                        }
                    }

                    // Strong Meta Reels viewer resource IDs
                    if (!hasStrongViewerId && hasViewId && containsAnyIgnoreCase(viewId, MESSENGER_REEL_IDS)) {
                        if (rect.height() >= (screenHeightPx * 0.50f).toInt().coerceAtLeast(350) ||
                            containsIgnoreCase(viewId, "clips_viewer_view_pager") ||
                            containsIgnoreCase(viewId, "clips_viewer_pager") ||
                            containsIgnoreCase(viewId, "reel_player_page_container")
                        ) {
                            hasStrongViewerId = true
                        }
                    }

                    // Full-screen media surface / pager detection
                    val isViewPagerClass = containsIgnoreCase(nodeClass, "viewpager")
                    val isPagerClass = isViewPagerClass || containsIgnoreCase(nodeClass, "recyclerview")
                    val isMediaSurface = isPagerClass ||
                        containsIgnoreCase(nodeClass, "webview") ||
                        containsIgnoreCase(nodeClass, "surfaceview") ||
                        containsIgnoreCase(nodeClass, "textureview") ||
                        containsIgnoreCase(nodeClass, "videoview")
                    if (isMediaSurface && rect.height() >= minMediaHeight && rect.width() >= minMediaWidth && rect.width() > 0) {
                        hasFullScreenMediaSurface = true
                        if (isPagerClass) {
                            val priority = if (isViewPagerClass) 2 else 1
                            if (priority > bestPagerPriority) {
                                bestPagerPriority = priority
                                bestPagerNode = node
                                bestPagerRect.set(rect)
                            }
                        }
                        if (pagerIndex == null) {
                            node.collectionItemInfo?.let { item ->
                                if (item.rowIndex >= 0) pagerIndex = item.rowIndex
                            }
                        }
                    }

                    // Explicit Reels cues & right-rail actions (covers WebView / obfuscated single-Reel viewers)
                    val inRightRail = rightRailLeftCutoff > 0 &&
                        rect.left >= rightRailLeftCutoff &&
                        rect.top >= rightRailTopCutoff &&
                        rect.bottom <= screenHeightPx
                    if (hasText) {
                        if (!hasExplicitReelCue && isMessengerExplicitReelCue(textCs)) {
                            hasExplicitReelCue = true
                        }
                        if (!hasFollowOrAudioCue && isMessengerFollowOrAudioCue(textCs)) {
                            hasFollowOrAudioCue = true
                        }
                        if (inRightRail) {
                            val actionKey = messengerRightRailActionKey(textCs)
                            if (actionKey != null && rightRailSeen.add(actionKey)) {
                                rightRailActionCount++
                            }
                        }
                    }
                    if (hasDesc) {
                        if (!hasExplicitReelCue && isMessengerExplicitReelCue(descCs)) {
                            hasExplicitReelCue = true
                        }
                        if (!hasFollowOrAudioCue && isMessengerFollowOrAudioCue(descCs)) {
                            hasFollowOrAudioCue = true
                        }
                        if (inRightRail) {
                            val actionKey = messengerRightRailActionKey(descCs)
                            if (actionKey != null && rightRailSeen.add(actionKey)) {
                                rightRailActionCount++
                            }
                        }
                    }

                    if ((hasText || hasDesc) &&
                        rect.top >= 0 && rect.top < bottomChromeCutoff && rect.bottom <= screenHeightPx
                    ) {
                        if (hasText && trimmedLength(textCs) in 3..120) {
                            fallbackParts.add(textCs!!.toString().trim())
                        }
                        if (hasDesc && trimmedLength(descCs) in 4..120) {
                            fallbackParts.add(descCs!!.toString().trim())
                        }
                    }

                    val count = node.childCount.coerceAtMost(24)
                    for (i in 0 until count) {
                        node.getChild(i)?.let {
                            acquiredNodes?.add(it)
                            queue.add(it)
                        }
                    }
                } finally {
                    // Deferred to outer finally so bestPagerNode and children stay valid for helpers.
                }
            }

            val inViewer = shouldCountAsMessengerReel(
                isChatOrStory = isChatOrStory,
                selectedMessengerTab = selectedMessengerTab,
                hasStrongViewerId = hasStrongViewerId,
                classHintMatch = classHintMatch,
                hasFullScreenMediaSurface = hasFullScreenMediaSurface,
                hasExplicitReelCue = hasExplicitReelCue,
                rightRailActionCount = rightRailActionCount,
                hasFollowOrAudioCue = hasFollowOrAudioCue
            )
            if (!inViewer) return ReelSnapshot(inViewer = false)

            val confidence = if (hasStrongViewerId || (hasFullScreenMediaSurface && rightRailActionCount >= 3)) {
                DetectionConfidence.HIGH
            } else {
                DetectionConfidence.MEDIUM
            }

            var resolvedIndex = pagerIndex
            var fromPager = false
            var resolvedFallback = fallbackParts
            var coverage = 1f

            val dominant = bestPagerNode?.let { pager ->
                findDominantPage(pager, bestPagerRect, screenHeightPx)
            }
            try {
                if (dominant != null) {
                    coverage = dominant.coverage
                    if (coverage < SETTLED_COVERAGE_THRESHOLD) {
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
                    collectPageTokens(
                        pageRoot = dominant.node,
                        fingerprintIds = emptyList(),
                        screenHeightPx = screenHeightPx,
                        bottomChromeCutoff = bottomChromeCutoff,
                        priorityOut = pagePriority,
                        fallbackOut = pageFallback
                    )
                    if (pageFallback.isNotEmpty()) {
                        resolvedFallback = pageFallback
                    }
                }
            } finally {
                val domNode = dominant?.node
                if (domNode != null && domNode !== root && domNode !== bestPagerNode) {
                    recycleIfNeeded(domNode)
                }
            }

            val tokens = extractStableTokens(resolvedFallback)
            val hashInput = buildString {
                if (tokens.isNotEmpty()) append(tokens.sorted().joinToString("|"))
                if (resolvedIndex != null) append("#fbm=").append(resolvedIndex)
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
        } finally {
            queue.clear()
            if (acquiredNodes != null) {
                recycleAllUnique(acquiredNodes, root)
            }
            bestPagerNode = null
        }
    }

    internal fun shouldCountAsMessengerReel(
        isChatOrStory: Boolean,
        selectedMessengerTab: Boolean,
        hasStrongViewerId: Boolean,
        classHintMatch: Boolean,
        hasFullScreenMediaSurface: Boolean,
        hasExplicitReelCue: Boolean,
        rightRailActionCount: Int,
        hasFollowOrAudioCue: Boolean
    ): Boolean = when {
        isChatOrStory -> false
        selectedMessengerTab -> false
        hasStrongViewerId -> true
        classHintMatch && hasFullScreenMediaSurface -> true
        hasFullScreenMediaSurface && rightRailActionCount >= 3 -> true
        hasFullScreenMediaSurface && hasExplicitReelCue && (hasFollowOrAudioCue || rightRailActionCount >= 1) -> true
        else -> false
    }

    private fun isMessengerComposerCue(cs: CharSequence?): Boolean {
        if (cs == null || cs.isEmpty()) return false
        return equalsTrimmedIgnoreCase(cs, "aa") ||
            equalsTrimmedIgnoreCase(cs, "message") ||
            equalsTrimmedIgnoreCase(cs, "message...") ||
            startsWithTrimmedIgnoreCase(cs, "type a message") ||
            startsWithTrimmedIgnoreCase(cs, "write a message") ||
            startsWithTrimmedIgnoreCase(cs, "send message") ||
            startsWithTrimmedIgnoreCase(cs, "send a message") ||
            startsWithTrimmedIgnoreCase(cs, "reply")
    }

    private fun isMessengerStoryCue(cs: CharSequence?): Boolean {
        if (cs == null || cs.isEmpty()) return false
        return containsIgnoreCase(cs, "pause story") ||
            containsIgnoreCase(cs, "next story") ||
            containsIgnoreCase(cs, "previous story") ||
            containsIgnoreCase(cs, "mute story") ||
            equalsTrimmedIgnoreCase(cs, "your story") ||
            equalsTrimmedIgnoreCase(cs, "add to your story") ||
            equalsTrimmedIgnoreCase(cs, "share to story")
    }

    private fun isMessengerExplicitReelCue(cs: CharSequence?): Boolean {
        if (cs == null || cs.isEmpty()) return false
        return equalsTrimmedIgnoreCase(cs, "reel") ||
            equalsTrimmedIgnoreCase(cs, "reels") ||
            containsIgnoreCase(cs, "open in facebook") ||
            containsIgnoreCase(cs, "open in instagram") ||
            containsIgnoreCase(cs, "watch on facebook") ||
            containsIgnoreCase(cs, "watch on instagram") ||
            containsIgnoreCase(cs, "view on instagram") ||
            containsIgnoreCase(cs, "view on facebook") ||
            containsIgnoreCase(cs, "watch more reels") ||
            containsIgnoreCase(cs, "see more reels") ||
            containsIgnoreCase(cs, "original audio")
    }

    private fun isMessengerFollowOrAudioCue(cs: CharSequence?): Boolean {
        if (cs == null || cs.isEmpty()) return false
        return equalsTrimmedIgnoreCase(cs, "follow") ||
            equalsTrimmedIgnoreCase(cs, "follow back") ||
            equalsTrimmedIgnoreCase(cs, "original audio") ||
            startsWithTrimmedIgnoreCase(cs, "audio by ") ||
            containsIgnoreCase(cs, "use audio")
    }

    private fun messengerRightRailActionKey(cs: CharSequence?): String? {
        if (cs == null || cs.isEmpty()) return null
        return when {
            startsWithTrimmedIgnoreCase(cs, "like") -> "like"
            startsWithTrimmedIgnoreCase(cs, "react") -> "react"
            containsIgnoreCase(cs, "comment") -> "comment"
            startsWithTrimmedIgnoreCase(cs, "share") -> "share"
            startsWithTrimmedIgnoreCase(cs, "send") -> "send"
            containsIgnoreCase(cs, "remix") -> "remix"
            equalsTrimmedIgnoreCase(cs, "save") || startsWithTrimmedIgnoreCase(cs, "save ") -> "save"
            equalsTrimmedIgnoreCase(cs, "follow") -> "follow"
            containsIgnoreCase(cs, "more options") || containsIgnoreCase(cs, "more actions") -> "more"
            else -> null
        }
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

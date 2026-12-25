package com.brainguard.app.service

import java.util.LinkedList

/**
 * Pure, JVM-testable reel state tracker tuned for zero half-swipe false counts,
 * instant feel on full exposure, and catching rapid 2-3 reel swipes.
 *
 * Guarantees:
 * - Mid-swipe / half-swipe / tiny-drag frames (snapshot.isSettled == false) NEVER count
 *   and NEVER corrupt the pending or committed reel.
 * - A reel counts as soon as it stays fully exposed for [dwellMillis] (default 120 ms).
 * - During a rapid 2-3 reel swipe where a middle reel WAS fully exposed for at least
 *   [flushExposedMillis] (default 60 ms) before the next distinct reel also fully exposed,
 *   the middle reel is flushed cleanly (+1) so fast swipes don't get swallowed!
 * - Bouncing back to the current reel or rewatching any of the last [historySize] (60)
 *   reels adds 0.
 */
class ReelViewTracker(
    private val dwellMillis: Long = 120L,
    private val flushExposedMillis: Long = 60L,
    private val historySize: Int = 60,
    private val sameReelOverlapThreshold: Double = 0.60,
    private val distinctIndexOverlapThreshold: Double = 0.80,
    private val distinctTrustedIndexOverlapThreshold: Double = 0.85,
    private val allowShortTitleDistinctIndex: Boolean = false
) {
    private data class SeenEntry(
        val platformKey: String,
        val hash: String?,
        val tokens: Set<String>,
        val pagerIndex: Int?,
        val fromPager: Boolean
    )

    private var pendingEntry: SeenEntry? = null
    private var pendingSinceMillis: Long = 0L
    private var pendingAlreadyCounted: Boolean = false
    private var lastCommittedEntry: SeenEntry? = null

    private val recentHistory = LinkedList<SeenEntry>()

    /**
     * Call when ReelDetector inspects the active screen (on background thread!).
     * Returns the number of brand-new reels to increment (normally 0 or 1; 2 if a rapidly-swiped
     * middle reel flushed right as the next settled reel arrived and immediately met dwell).
     */
    fun onSnapshot(
        platformKey: String,
        snapshot: ReelSnapshot,
        scrollPagerIndex: Int?,
        nowMillis: Long
    ): Int {
        if (!snapshot.inViewer) {
            pendingEntry = null
            pendingAlreadyCounted = false
            return 0
        }

        // CRITICAL: Never count half-swipes, peeking slivers, or mid-drag frames!
        if (!snapshot.isSettled) {
            return 0
        }

        // Ignore excluded non-reel cards inside the viewer (e.g. Instagram ads / follow suggestions),
        // while still flushing an already-exposed real reel from a rapid Reel -> Ad swipe.
        if (snapshot.isExcludedItem) {
            var flushed = 0
            val pending = pendingEntry
            if (pending != null && !pendingAlreadyCounted &&
                pending.platformKey == platformKey &&
                (nowMillis - pendingSinceMillis) >= flushExposedMillis
            ) {
                if (commit(pending)) {
                    flushed = 1
                }
            }
            pendingEntry = null
            pendingAlreadyCounted = false
            return flushed
        }

        val effectiveIndex = if (snapshot.pagerIndex != null) snapshot.pagerIndex else scrollPagerIndex
        val fromPager = snapshot.pagerIndexFromPager && snapshot.pagerIndex != null
        val hasIdentity = snapshot.tokens.isNotEmpty() || effectiveIndex != null
        if (!hasIdentity) {
            // Blank loading frame (e.g. black buffering screen) — do not count!
            return 0
        }

        val current = SeenEntry(
            platformKey = platformKey,
            hash = snapshot.fingerprintHash,
            tokens = snapshot.tokens,
            pagerIndex = effectiveIndex,
            fromPager = fromPager
        )

        // Same as the currently committed reel (tiny pixel drag, bounce-back, caption drift, likes ticking)?
        val last = lastCommittedEntry
        if (last != null && isSameReel(last, current)) {
            pendingEntry = current
            pendingAlreadyCounted = true
            return 0
        }

        // Same as our currently settling (fully exposed) candidate reel?
        val pending = pendingEntry
        if (pending != null && isSameReel(pending, current)) {
            if (!pendingAlreadyCounted && (nowMillis - pendingSinceMillis) >= dwellMillis) {
                return if (commit(current)) 1 else 0
            }
            return 0
        }

        // A brand-new FULLY EXPOSED reel replaced a previous uncounted FULLY EXPOSED reel!
        // If the previous one was exposed long enough (>= flushExposedMillis), count it so rapid
        // 2-3 reel swipes never lose middle reels!
        var flushed = 0
        if (pending != null && !pendingAlreadyCounted &&
            pending.platformKey == platformKey &&
            (nowMillis - pendingSinceMillis) >= flushExposedMillis
        ) {
            if (commit(pending)) {
                flushed = 1
            }
        }

        // Start short settle timer for the newly exposed reel
        pendingEntry = current
        pendingSinceMillis = nowMillis
        pendingAlreadyCounted = false
        return flushed
    }

    /**
     * Call from a scheduled dwell tick right after [dwellMillis] so even if the user sits
     * completely still watching a newly snapped reel without firing another event, it commits cleanly.
     */
    fun onDwellTick(nowMillis: Long): String? {
        val pending = pendingEntry ?: return null
        if (pendingAlreadyCounted) return null
        if ((nowMillis - pendingSinceMillis) >= dwellMillis) {
            val counted = commit(pending)
            return if (counted) pending.platformKey else null
        }
        return null
    }

    fun onViewerClosed() {
        pendingEntry = null
        pendingAlreadyCounted = false
        // Keep recentHistory and lastCommittedEntry so pulling down Notification Shade or
        // returning to the exact same reel doesn't double-count it.
    }

    fun resetAll() {
        pendingEntry = null
        pendingAlreadyCounted = false
        lastCommittedEntry = null
        recentHistory.clear()
    }

    private fun commit(entry: SeenEntry): Boolean {
        pendingAlreadyCounted = true

        // Check rolling 60-reel dedup buffer (scrolling back up to rewatch adds 0!)
        val seenBefore = recentHistory.any { isSameReel(it, entry) }
        lastCommittedEntry = entry
        if (seenBefore) {
            return false
        }

        recentHistory.addFirst(entry)
        while (recentHistory.size > historySize) {
            recentHistory.removeLast()
        }
        return true
    }

    private fun isSameReel(a: SeenEntry, b: SeenEntry): Boolean {
        if (a.platformKey != b.platformKey) return false

        // Exact hash match when both exist
        if (a.hash != null && b.hash != null && a.hash == b.hash) return true

        val indexDiffers = a.pagerIndex != null && b.pagerIndex != null && a.pagerIndex != b.pagerIndex
        val bothTrustedPager = a.fromPager && b.fromPager

        if (a.tokens.isNotEmpty() && b.tokens.isNotEmpty()) {
            val overlap = overlapCoefficient(a.tokens, b.tokens)
            return when {
                indexDiffers && bothTrustedPager -> overlap >= distinctTrustedIndexOverlapThreshold
                indexDiffers && allowShortTitleDistinctIndex -> overlap >= distinctIndexOverlapThreshold
                indexDiffers -> overlap >= distinctIndexOverlapThreshold
                else -> overlap >= sameReelOverlapThreshold
            }
        }

        // Fall back to pager index equality when no text tokens exist
        return a.pagerIndex != null && b.pagerIndex != null && a.pagerIndex == b.pagerIndex
    }

    private fun overlapCoefficient(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val smaller = if (a.size <= b.size) a else b
        val larger = if (a.size <= b.size) b else a
        var shared = 0
        for (token in smaller) {
            if (token in larger) shared++
        }
        return shared.toDouble() / smaller.size.toDouble()
    }
}

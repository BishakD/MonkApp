package com.brainguard.app.data

import java.time.LocalDate

enum class TrackedPlatform(
    val key: String,
    val displayName: String,
    val packageNames: List<String>,
    val accentColorHex: Long
) {
    INSTAGRAM(
        key = "instagram",
        displayName = "Instagram Reels",
        packageNames = listOf("com.instagram.android", "com.instagram.lite"),
        accentColorHex = 0xFFE1306C
    ),
    YOUTUBE(
        key = "youtube",
        displayName = "YouTube Shorts",
        packageNames = listOf(
            "com.google.android.youtube",
            "app.revanced.android.youtube",
            "app.rvx.android.youtube"
        ),
        accentColorHex = 0xFFFF0033
    ),
    FACEBOOK(
        key = "facebook",
        displayName = "Facebook Reels",
        packageNames = listOf(
            "com.facebook.katana",
            "com.facebook.lite",
            "com.facebook.orca",
            "com.facebook.mlite"
        ),
        accentColorHex = 0xFF1877F2
    ),
    SNAPCHAT(
        key = "snapchat",
        displayName = "Snapchat Spotlight",
        packageNames = listOf("com.snapchat.android"),
        accentColorHex = 0xFFFFFC00
    ),
    TIKTOK(
        key = "tiktok",
        displayName = "TikTok",
        packageNames = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
        accentColorHex = 0xFF25F4EE
    );

    companion object {
        fun fromPackage(packageName: String): TrackedPlatform? =
            entries.firstOrNull { packageName in it.packageNames }

        fun fromKey(key: String): TrackedPlatform? =
            entries.firstOrNull { it.key == key }
    }
}

enum class CounterSize(val label: String, val scaleFactor: Float, val visible: Boolean) {
    SMALL("Small", 1.05f, true),
    MEDIUM("Medium", 1.25f, true),
    LARGE("Large", 1.48f, true),
    HIDDEN("Hidden", 0f, false)
}

enum class BlockStyle(val label: String, val description: String) {
    OVERLAY_AND_BACK("Shield + Exit", "Shows the referee shield and kicks you out of Reels/apps"),
    OVERLAY_ONLY("Referee Shield", "Covers the screen until you leave or the lock ends"),
    EXIT_ONLY("Instant Bounce", "Silently presses Back/Home whenever blocked content opens")
}

enum class RuleType {
    SCHEDULE,
    REEL_CAP
}

enum class RuleScope {
    REELS_ONLY,
    FULL_APPS
}

/**
 * Separate app selection buckets so Strict Mode (productivity) and Sleep Window (nightly cutoff)
 * maintain completely independent lists of apps.
 */
enum class AppBucket(val title: String, val subtitle: String) {
    STRICT_MODE(
        title = "Nap Mode apps",
        subtitle = "Locked only while a timed Nap Mode session is running"
    ),
    SLEEP_WINDOW(
        title = "Sleep Window apps",
        subtitle = "Blocked every night during your Sleep Window"
    )
}

enum class BrainMood {
    HEALTHY,
    WORRIED,
    TIRED,
    DROOPY,
    ROTTED;

    companion object {
        fun forCount(count: Int, dailyLimit: Int): BrainMood {
            val safeLimit = dailyLimit.coerceAtLeast(1)
            val ratio = count.toFloat() / safeLimit.toFloat()
            return when {
                count == 0 -> HEALTHY
                ratio <= 0.6f && count < 40 -> HEALTHY
                ratio <= 1.0f && count < 80 -> WORRIED
                ratio <= 1.5f && count < 130 -> TIRED
                count < 200 -> DROOPY
                else -> ROTTED
            }
        }
    }
}

enum class StreakDayStatus {
    NONE,
    HIT,
    FROZEN,
    MISSED
}

data class CalendarDayState(
    val date: LocalDate,
    val status: StreakDayStatus,
    val reelCount: Int?
)

data class StreakSnapshot(
    val currentStreak: Int,
    val bestStreak: Int,
    val freezesLeft: Int,
    val todayQualifies: Boolean,
    val dayStatuses: Map<LocalDate, StreakDayStatus>
)

data class AppInfo(
    val packageName: String,
    val label: String
)

data class BlockDecision(
    val blocked: Boolean,
    val isFullApp: Boolean,
    val reasonTitle: String,
    val reasonSubtitle: String,
    val unlockAtEpochMillis: Long? = null,
    val allowCooldownSnooze: Boolean = false,
    val isStrictActive: Boolean = false,
    val targetPackage: String = "",
    val motivationText: String? = null
)

/**
 * Monotonic uptime anchor used to prevent wall-clock jumps from bypassing timed locks
 * or the 7-day daily cap cooldown within a boot session.
 */
data class MonotonicAnchor(
    val anchorElapsedMillis: Long = -1L,
    val durationMillis: Long = 0L,
    val bootCount: Int = -1
) {
    val isSet: Boolean
        get() = anchorElapsedMillis >= 0L && durationMillis > 0L

    /**
     * Returns remaining milliseconds based on monotonic uptime if this anchor belongs to
     * the current boot session. Returns null when no anchor exists or the device rebooted.
     */
    fun remainingMillisOrNull(
        currentElapsedMillis: Long,
        currentBootCount: Int
    ): Long? {
        if (!isSet) return null
        if (bootCount < 0 || currentBootCount < 0 || bootCount != currentBootCount) return null
        if (currentElapsedMillis < anchorElapsedMillis) return null
        val elapsed = currentElapsedMillis - anchorElapsedMillis
        return (durationMillis - elapsed).coerceAtLeast(0L)
    }

    /**
     * Re-anchors a deadline-backed timer after a wall-clock change or device reboot.
     * Within the same boot session, monotonic remaining time is authoritative so jumping
     * the system clock forward or backward cannot shorten or extend the timer.
     * Across a reboot (different bootCount), uses remaining wall time clamped to the last
     * known duration so backward jumps cannot extend locks beyond their original length.
     */
    fun reanchorDeadline(
        wallUntilMillis: Long,
        nowMillis: Long,
        currentElapsedMillis: Long,
        currentBootCount: Int
    ): Pair<Long, MonotonicAnchor> {
        val monoRem = remainingMillisOrNull(currentElapsedMillis, currentBootCount)
        val remaining = if (monoRem != null) {
            monoRem
        } else {
            val wallRem = (wallUntilMillis - nowMillis).coerceAtLeast(0L)
            if (isSet) minOf(wallRem, durationMillis) else wallRem
        }
        return if (remaining > 0L) {
            (nowMillis + remaining) to MonotonicAnchor(
                anchorElapsedMillis = currentElapsedMillis,
                durationMillis = remaining,
                bootCount = currentBootCount
            )
        } else {
            0L to MonotonicAnchor()
        }
    }
}

data class GuardSettings(
    val dailyLimit: Int = 10,
    val dailyLimitLastChangedMillis: Long = 0L,
    val counterSize: CounterSize = CounterSize.MEDIUM,
    val blockStyle: BlockStyle = BlockStyle.OVERLAY_AND_BACK,
    val cooldownSeconds: Int = 30,
    val enabledPlatforms: Set<String> = setOf("instagram", "youtube", "facebook", "snapchat"),
    // Timed Strict Mode (productivity lock — never forever!)
    val strictLockUntilMillis: Long = 0L,
    val strictLockBlockReels: Boolean = true,
    // Quick 1-hour Reels-only lock triggered from the expanded floating pill
    val reelsLockUntilMillis: Long = 0L,
    // Daily recurring Sleep Window (default 12:30 am – 6:30 am)
    val sleepWindowEnabled: Boolean = false,
    val sleepWindowStartMinute: Int = 30,
    val sleepWindowEndMinute: Int = 390,
    val sleepWindowBlockReels: Boolean = true,
    // Onboarding & streak metadata (monthly freeze count is derived strictly from Room history)
    val onboardingCompleted: Boolean = false,
    val setupEpochDay: Long = LocalDate.now().toEpochDay(),
    val bestStreak: Int = 0,
    val overlayX: Int = 0,
    val overlayY: Int = 180,
    val overlayXRatio: Float? = null,
    val overlayYRatio: Float? = null,
    val pillHiddenUntilMillis: Long = 0L,
    val snoozedUntilMillis: Long = 0L,
    // Monotonic uptime anchors protecting timed locks & 7-day cap cooldown from wall-clock jumps
    val strictLockAnchor: MonotonicAnchor = MonotonicAnchor(),
    val reelsLockAnchor: MonotonicAnchor = MonotonicAnchor(),
    val dailyLimitAnchor: MonotonicAnchor = MonotonicAnchor()
) {
    fun strictLockRemainingMillis(
        nowMillis: Long = System.currentTimeMillis(),
        elapsedRealtimeMillis: Long = -1L,
        bootCount: Int = -1
    ): Long {
        val monoRem = strictLockAnchor.remainingMillisOrNull(elapsedRealtimeMillis, bootCount)
        return monoRem ?: (strictLockUntilMillis - nowMillis).coerceAtLeast(0L)
    }

    fun isStrictLockActive(
        nowMillis: Long = System.currentTimeMillis(),
        elapsedRealtimeMillis: Long = -1L,
        bootCount: Int = -1
    ): Boolean = strictLockRemainingMillis(nowMillis, elapsedRealtimeMillis, bootCount) > 0L

    fun reelsLockRemainingMillis(
        nowMillis: Long = System.currentTimeMillis(),
        elapsedRealtimeMillis: Long = -1L,
        bootCount: Int = -1
    ): Long {
        val monoRem = reelsLockAnchor.remainingMillisOrNull(elapsedRealtimeMillis, bootCount)
        return monoRem ?: (reelsLockUntilMillis - nowMillis).coerceAtLeast(0L)
    }

    fun isReelsLockActive(
        nowMillis: Long = System.currentTimeMillis(),
        elapsedRealtimeMillis: Long = -1L,
        bootCount: Int = -1
    ): Boolean = reelsLockRemainingMillis(nowMillis, elapsedRealtimeMillis, bootCount) > 0L

    fun nextDailyLimitChangeMillis(): Long =
        if (dailyLimitLastChangedMillis <= 0L) 0L
        else dailyLimitLastChangedMillis + DAILY_LIMIT_COOLDOWN_MILLIS

    fun dailyLimitCooldownRemainingMillis(
        nowMillis: Long = System.currentTimeMillis(),
        elapsedRealtimeMillis: Long = -1L,
        bootCount: Int = -1
    ): Long {
        val monoRem = dailyLimitAnchor.remainingMillisOrNull(elapsedRealtimeMillis, bootCount)
        if (monoRem != null) return monoRem
        return if (dailyLimitLastChangedMillis > 0L) {
            (nextDailyLimitChangeMillis() - nowMillis).coerceAtLeast(0L)
        } else {
            0L
        }
    }

    fun isDailyLimitWeeklyLocked(
        nowMillis: Long = System.currentTimeMillis(),
        elapsedRealtimeMillis: Long = -1L,
        bootCount: Int = -1
    ): Boolean = dailyLimitCooldownRemainingMillis(nowMillis, elapsedRealtimeMillis, bootCount) > 0L

    fun isPillHiddenForever(): Boolean = pillHiddenUntilMillis == Long.MAX_VALUE

    fun isPillHidden(nowMillis: Long = System.currentTimeMillis()): Boolean =
        !counterSize.visible || pillHiddenUntilMillis > nowMillis

    companion object {
        const val DAILY_LIMIT_COOLDOWN_MILLIS = 7L * 24L * 60L * 60L * 1000L
    }
}

data class OverlayBounds(
    val minX: Int,
    val maxX: Int,
    val minY: Int,
    val maxY: Int
) {
    val spanX: Int get() = (maxX - minX).coerceAtLeast(0)
    val spanY: Int get() = (maxY - minY).coerceAtLeast(0)
}

object PillPositionMath {
    const val DEFAULT_X_RATIO: Float = 0.5f
    const val DEFAULT_Y_RATIO: Float = 0.04f

    fun clampRatio(value: Float): Float =
        if (value.isNaN()) 0.5f else value.coerceIn(0f, 1f)

    fun computeUsableBounds(
        screenWidth: Int,
        screenHeight: Int,
        insetLeft: Int,
        insetTop: Int,
        insetRight: Int,
        insetBottom: Int,
        pillWidth: Int,
        pillHeight: Int,
        edgeMarginPx: Int
    ): OverlayBounds {
        val safeW = screenWidth.coerceAtLeast(1)
        val safeH = screenHeight.coerceAtLeast(1)
        val safePillW = pillWidth.coerceAtLeast(0)
        val safePillH = pillHeight.coerceAtLeast(0)
        val safeMargin = edgeMarginPx.coerceAtLeast(0)

        val minX = insetLeft.coerceAtLeast(0) + safeMargin
        val maxX = (safeW - insetRight.coerceAtLeast(0) - safeMargin - safePillW).coerceAtLeast(minX)
        val minY = insetTop.coerceAtLeast(0) + safeMargin
        val maxY = (safeH - insetBottom.coerceAtLeast(0) - safeMargin - safePillH).coerceAtLeast(minY)
        return OverlayBounds(minX = minX, maxX = maxX, minY = minY, maxY = maxY)
    }

    fun pixelsToRatios(x: Int, y: Int, bounds: OverlayBounds): Pair<Float, Float> {
        val rx = if (bounds.spanX > 0) (x - bounds.minX).toFloat() / bounds.spanX.toFloat() else DEFAULT_X_RATIO
        val ry = if (bounds.spanY > 0) (y - bounds.minY).toFloat() / bounds.spanY.toFloat() else DEFAULT_Y_RATIO
        return clampRatio(rx) to clampRatio(ry)
    }

    fun ratiosToPixels(xRatio: Float, yRatio: Float, bounds: OverlayBounds): Pair<Int, Int> {
        val safeRx = clampRatio(xRatio)
        val safeRy = clampRatio(yRatio)
        val px = (bounds.minX + safeRx * bounds.spanX).toInt().coerceIn(bounds.minX, maxOf(bounds.minX, bounds.maxX))
        val py = (bounds.minY + safeRy * bounds.spanY).toInt().coerceIn(bounds.minY, maxOf(bounds.minY, bounds.maxY))
        return px to py
    }

    fun defaultYRatioForOffset(bounds: OverlayBounds, preferredTopOffsetPx: Int): Float {
        if (bounds.spanY <= 0) return DEFAULT_Y_RATIO
        return clampRatio(preferredTopOffsetPx.coerceAtLeast(0).toFloat() / bounds.spanY.toFloat())
    }

    /**
     * Resolves normalized 0f..1f pill ratios without ever misinterpreting legacy integer pixel
     * coordinates as ratios. When ratio keys are absent (or non-finite), migrates legacy pixel
     * coordinates once against current usable [bounds] and clamps to 0f..1f, or falls back to
     * safe default top-center ratios.
     */
    fun resolveRatios(
        xRatio: Float?,
        yRatio: Float?,
        legacyX: Int,
        legacyY: Int,
        bounds: OverlayBounds,
        defaultYRatio: Float = DEFAULT_Y_RATIO
    ): Pair<Float, Float> {
        val validX = xRatio?.takeIf { it.isFinite() }?.let(::clampRatio)
        val validY = yRatio?.takeIf { it.isFinite() }?.let(::clampRatio)
        if (validX != null && validY != null) return validX to validY

        val safeDefaultY = clampRatio(defaultYRatio)
        val (migratedX, migratedY) = if (legacyX > 0) {
            if (legacyY > 0) {
                pixelsToRatios(legacyX, legacyY, bounds)
            } else {
                pixelsToRatios(legacyX, bounds.minY, bounds).first to safeDefaultY
            }
        } else {
            DEFAULT_X_RATIO to safeDefaultY
        }
        return (validX ?: migratedX) to (validY ?: migratedY)
    }
}

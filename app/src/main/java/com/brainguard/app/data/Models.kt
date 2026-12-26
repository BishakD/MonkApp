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
            "app.rvx.android.youtube",
            "app.morphe.android.youtube"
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
        title = "Monk Mode apps",
        subtitle = "Locked only while a timed Monk Mode session is running"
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
    val winBackActive: Boolean,
    val winBackDaysLeft: Int,
    val winBackTargetCount: Int,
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
    // Onboarding & streak metadata
    val onboardingCompleted: Boolean = false,
    val setupEpochDay: Long = LocalDate.now().toEpochDay(),
    val freezesLeft: Int = 2,
    val lastFreezeRefillWeekEpochDay: Long = 0L,
    val bestStreak: Int = 0,
    val overlayX: Int = 0,
    val overlayY: Int = 180,
    val pillHiddenUntilMillis: Long = 0L,
    val snoozedUntilMillis: Long = 0L,
    // Material 3 Expressive visual & motion preferences
    val useDynamicColor: Boolean = false,
    val calmerMotion: Boolean = false
) {
    fun isStrictLockActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        strictLockUntilMillis > nowMillis

    fun isReelsLockActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        reelsLockUntilMillis > nowMillis

    fun nextDailyLimitChangeMillis(): Long =
        if (dailyLimitLastChangedMillis <= 0L) 0L
        else dailyLimitLastChangedMillis + DAILY_LIMIT_COOLDOWN_MILLIS

    fun isDailyLimitWeeklyLocked(nowMillis: Long = System.currentTimeMillis()): Boolean =
        dailyLimitLastChangedMillis > 0L && nowMillis < nextDailyLimitChangeMillis()

    fun isPillHiddenForever(): Boolean = pillHiddenUntilMillis == Long.MAX_VALUE

    fun isPillHidden(nowMillis: Long = System.currentTimeMillis()): Boolean =
        !counterSize.visible || pillHiddenUntilMillis > nowMillis

    companion object {
        const val DAILY_LIMIT_COOLDOWN_MILLIS = 7L * 24L * 60L * 60L * 1000L
    }
}

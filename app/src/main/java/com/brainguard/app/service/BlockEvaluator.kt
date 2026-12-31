package com.brainguard.app.service

import com.brainguard.app.data.AppBucket
import com.brainguard.app.data.BlockDecision
import com.brainguard.app.data.BlockRuleEntity
import com.brainguard.app.data.BlockedAppEntity
import com.brainguard.app.data.GuardSettings
import com.brainguard.app.data.RuleScope
import com.brainguard.app.data.RuleType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Pure testable decision engine for NekoNap:
 * 1. Timed Strict Mode (productivity lock, 15m up to 2 days, own app bucket + optional Reels)
 * 2. Sleep Window (daily recurring window, default 12:30 am - 6:30 am, own app bucket + optional Reels)
 * 3. Custom Schedule rules
 * NOTE: Daily Reel Limit (REEL_CAP) is reminder-only — it triggers the expanding pill overlay
 * without blocking or locking the app.
 */
object BlockEvaluator {

    fun isMinuteInWindow(minuteOfDay: Int, startMinute: Int, endMinute: Int): Boolean {
        if (startMinute == endMinute) return true
        return if (startMinute < endMinute) {
            minuteOfDay in startMinute until endMinute
        } else {
            // Overnight wrap (e.g., 11:00 pm to 6:30 am)
            minuteOfDay >= startMinute || minuteOfDay < endMinute
        }
    }

    fun isDayIncluded(daysMask: Int, isoDayOfWeek: Int): Boolean {
        val bit = 1 shl (isoDayOfWeek - 1)
        return (daysMask and bit) != 0
    }

    fun computeScheduleEndMillis(
        endMinute: Int,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long {
        val safeEnd = ((endMinute % 1440) + 1440) % 1440
        val targetTime = LocalTime.of(safeEnd / 60, safeEnd % 60)
        var target = ZonedDateTime.of(now.toLocalDate(), targetTime, now.zone)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return target.toInstant().toEpochMilli()
    }

    fun isScheduleActive(
        startMinute: Int,
        endMinute: Int,
        daysMask: Int,
        now: ZonedDateTime
    ): Boolean {
        val minute = now.hour * 60 + now.minute
        if (!isMinuteInWindow(minute, startMinute, endMinute)) return false
        return if (startMinute > endMinute && minute < endMinute) {
            val prevIso = now.minusDays(1).dayOfWeek.value
            isDayIncluded(daysMask, prevIso) || isDayIncluded(daysMask, now.dayOfWeek.value)
        } else {
            isDayIncluded(daysMask, now.dayOfWeek.value)
        }
    }

    fun isSleepWindowActive(
        settings: GuardSettings,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Boolean {
        if (!settings.sleepWindowEnabled) return false
        return isScheduleActive(
            startMinute = settings.sleepWindowStartMinute,
            endMinute = settings.sleepWindowEndMinute,
            daysMask = 127,
            now = now
        )
    }

    fun isAnyBlockActive(
        settings: GuardSettings,
        rules: List<BlockRuleEntity>,
        todayReels: Int,
        nowMillis: Long = System.currentTimeMillis(),
        now: ZonedDateTime = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault()),
        elapsedRealtimeMillis: Long = -1L,
        bootCount: Int = -1,
        focusStrictBlocking: Boolean = false,
        focusStrictUnlockAtMillis: Long? = null
    ): Boolean {
        if (settings.isStrictLockActive(nowMillis, elapsedRealtimeMillis, bootCount)) return true
        if (focusStrictBlocking) return true
        if (settings.isReelsLockActive(nowMillis, elapsedRealtimeMillis, bootCount)) return true
        if (isSleepWindowActive(settings, now)) return true
        return rules.any { rule ->
            rule.enabled && rule.type == RuleType.SCHEDULE &&
                isScheduleActive(rule.startMinute, rule.endMinute, rule.daysMask, now)
        }
    }

    fun formatUnlockCountdown(remainingMillis: Long): String {
        val totalSec = (remainingMillis / 1000L).coerceAtLeast(0L)
        val days = totalSec / 86400
        val hours = (totalSec % 86400) / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        return when {
            days > 0 -> String.format("%dd %02dh %02dm left", days, hours, mins)
            hours > 0 -> String.format("%dh %02dm %02ds left", hours, mins, secs)
            mins > 0 -> String.format("%dm %02ds left", mins, secs)
            else -> String.format("%ds left", secs)
        }
    }

    fun formatStudyMotivation(remainingMillis: Long): String {
        val totalMins = ((remainingMillis + 59_999L) / 60_000L).coerceAtLeast(0L)
        val days = totalMins / 1440
        val hours = (totalMins % 1440) / 60
        val mins = totalMins % 60
        return when {
            totalMins <= 1L -> "Less than a minute left — finish strong!"
            days > 0 && hours > 0 -> "$days day${if (days == 1L) "" else "s"} $hours hr left to study — stay focused!"
            days > 0 -> "$days day${if (days == 1L) "" else "s"} left to unlock — stay locked in!"
            hours > 0 && mins > 0 -> "$hours hr $mins min left to study — keep going!"
            hours > 0 -> "$hours hour${if (hours == 1L) "" else "s"} left to study — you've got this!"
            mins == 1L -> "1 minute left until unlock — almost there!"
            else -> "$mins minutes left to study — stay focused!"
        }
    }

    fun evaluate(
        packageName: String,
        inShortFormPlayer: Boolean,
        settings: GuardSettings,
        rules: List<BlockRuleEntity>,
        blockedApps: List<BlockedAppEntity>,
        todayReels: Int,
        nowMillis: Long = System.currentTimeMillis(),
        now: ZonedDateTime = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault()),
        elapsedRealtimeMillis: Long = -1L,
        bootCount: Int = -1,
        focusStrictBlocking: Boolean = false,
        focusStrictUnlockAtMillis: Long? = null
    ): BlockDecision {
        val strictActive = settings.isStrictLockActive(nowMillis, elapsedRealtimeMillis, bootCount)
        val reelsLockActive = settings.isReelsLockActive(nowMillis, elapsedRealtimeMillis, bootCount)

        // Respect temporary snooze ONLY when no strict, focus-strict, or quick Reels lock is running
        if (!strictActive && !focusStrictBlocking && !reelsLockActive && settings.snoozedUntilMillis > nowMillis) {
            return BlockDecision(false, false, "", "", targetPackage = packageName)
        }

        val strictApp = blockedApps.firstOrNull {
            it.bucket == AppBucket.STRICT_MODE && it.packageName == packageName
        }
        val sleepApp = blockedApps.firstOrNull {
            it.bucket == AppBucket.SLEEP_WINDOW && it.packageName == packageName
        }

        // 1. Timed Strict Mode (highest priority — completely unbypassable until timer ends)
        if (strictActive) {
            val blocksApp = strictApp != null
            val blocksReels = settings.strictLockBlockReels && inShortFormPlayer
            if (blocksApp || blocksReels) {
                val remaining = settings.strictLockRemainingMillis(nowMillis, elapsedRealtimeMillis, bootCount)
                val unlockAt = if (remaining > 0L) nowMillis + remaining else settings.strictLockUntilMillis
                return BlockDecision(
                    blocked = true,
                    isFullApp = blocksApp,
                    reasonTitle = if (blocksApp) "${strictApp!!.appLabel} is locked" else "Reels are locked",
                    reasonSubtitle = "Nap Mode active",
                    unlockAtEpochMillis = unlockAt,
                    allowCooldownSnooze = false,
                    isStrictActive = true,
                    targetPackage = packageName,
                    motivationText = formatStudyMotivation(remaining)
                )
            }
        }

        // 1a. Focus-Synced Strict Mode (evaluated after manual Nap Mode so a break never unlocks Nap Mode)
        if (focusStrictBlocking) {
            val blocksApp = strictApp != null
            val blocksReels = settings.strictLockBlockReels && inShortFormPlayer
            if (blocksApp || blocksReels) {
                val remaining = focusStrictUnlockAtMillis?.let { (it - nowMillis).coerceAtLeast(0L) }
                return BlockDecision(
                    blocked = true,
                    isFullApp = blocksApp,
                    reasonTitle = if (blocksApp) "${strictApp!!.appLabel} is locked" else "Reels are locked",
                    reasonSubtitle = "Focus Strict Mode active",
                    unlockAtEpochMillis = focusStrictUnlockAtMillis,
                    allowCooldownSnooze = false,
                    isStrictActive = true,
                    targetPackage = packageName,
                    motivationText = if (remaining != null) formatStudyMotivation(remaining) else "Stay focused until your break."
                )
            }
        }

        // 1b. Quick 1-hour Reels-only lock triggered straight from the expanded counter pill
        if (reelsLockActive && inShortFormPlayer) {
            val remaining = settings.reelsLockRemainingMillis(nowMillis, elapsedRealtimeMillis, bootCount)
            val unlockAt = if (remaining > 0L) nowMillis + remaining else settings.reelsLockUntilMillis
            return BlockDecision(
                blocked = true,
                isFullApp = false,
                reasonTitle = "Reels are locked",
                reasonSubtitle = "1-hour quick lock active",
                unlockAtEpochMillis = unlockAt,
                allowCooldownSnooze = false,
                isStrictActive = true,
                targetPackage = packageName,
                motivationText = formatStudyMotivation(remaining)
            )
        }

        // 2. Daily recurring Sleep Window (independent app list)
        if (isSleepWindowActive(settings, now)) {
            val blocksSleepApp = sleepApp != null
            val blocksSleepReels = settings.sleepWindowBlockReels && inShortFormPlayer
            if (blocksSleepApp || blocksSleepReels) {
                val unlockAt = computeScheduleEndMillis(settings.sleepWindowEndMinute, now)
                return BlockDecision(
                    blocked = true,
                    isFullApp = blocksSleepApp,
                    reasonTitle = if (blocksSleepApp) "${sleepApp!!.appLabel} is resting" else "Sleep Window",
                    reasonSubtitle = "Nightly cutoff — get some rest",
                    unlockAtEpochMillis = unlockAt,
                    allowCooldownSnooze = !strictActive && !focusStrictBlocking && settings.cooldownSeconds > 0,
                    isStrictActive = strictActive,
                    targetPackage = packageName,
                    motivationText = "Your brain recharges while you sleep."
                )
            }
        }

        // 3. Daily Reel Cap & any custom rules
        for (rule in rules) {
            if (!rule.enabled) continue
            val appliesToTarget = when (rule.scope) {
                RuleScope.REELS_ONLY -> inShortFormPlayer
                RuleScope.FULL_APPS -> strictApp != null || sleepApp != null || inShortFormPlayer
            }
            if (!appliesToTarget) continue

            when (rule.type) {
                RuleType.SCHEDULE -> {
                    if (isScheduleActive(rule.startMinute, rule.endMinute, rule.daysMask, now)) {
                        val isFull = rule.scope == RuleScope.FULL_APPS && (strictApp != null || sleepApp != null)
                        val appLabel = strictApp?.appLabel ?: sleepApp?.appLabel
                        return BlockDecision(
                            blocked = true,
                            isFullApp = isFull,
                            reasonTitle = if (isFull && appLabel != null) "$appLabel is blocked" else "Reels are blocked",
                            reasonSubtitle = rule.label,
                            unlockAtEpochMillis = computeScheduleEndMillis(rule.endMinute, now),
                            allowCooldownSnooze = !strictActive && !focusStrictBlocking && settings.cooldownSeconds > 0,
                            isStrictActive = strictActive,
                            targetPackage = packageName
                        )
                    }
                }
                RuleType.REEL_CAP -> {
                    // Reminder-only: hitting the daily reel limit expands the floating pill into
                    // a friendly center-screen reminder without locking or blocking the app.
                }
            }
        }

        return BlockDecision(false, false, "", "", targetPackage = packageName)
    }

    private val PROTECTED_SETTINGS_VIEW_ID_TOKENS = listOf(
        "uninstall_button",
        "force_stop_button",
        "action_button",
        "switch_widget",
        "uninstall_confirm"
    )

    private val PROTECTED_SETTINGS_CLASS_TOKENS = listOf(
        "uninstalleractivity",
        "uninstallappprogress",
        "deviceadminadd",
        "toggleaccessibilityservice",
        "installedappdetails",
        "appinfodashboard",
        "appinfoactivity",
        "accessibilitydetails",
        "managedspace"
    )

    /**
     * Guards ONLY OS Settings, permission controller, security center, and package installer
     * uninstall/tamper screens while a timed Monk Mode session is running.
     * Uses locale-independent view resource IDs and Activity/Fragment class heuristics alongside
     * English phrase matching so non-English locales remain protected.
     * Launchers / Home screens / App drawers are deliberately NEVER matched so users can
     * never get locked out of opening apps or their app drawer.
     */
    fun isProtectedSettingsScreen(
        packageName: String,
        screenTextJoined: String,
        appName: String = "NekoNap",
        viewIds: Collection<String> = emptyList(),
        screenClassName: String = ""
    ): Boolean {
        val pkg = packageName.lowercase()
        val isSettingsOrInstaller = isSettingsOrInstallerPackage(pkg)
        if (!isSettingsOrInstaller) return false

        val text = screenTextJoined.lowercase()
        val mentionsApp = text.contains(appName.lowercase()) ||
            text.contains("nekonap") ||
            text.contains("monk app") ||
            text.contains("brainguard") ||
            text.contains("com.brainguard.app") ||
            text.contains("brainguard reel")
        if (!mentionsApp) return false

        val classLower = screenClassName.lowercase()
        val hasUninstallViewId = viewIds.any { rawId ->
            val id = rawId.lowercase()
            id.contains("uninstall_button") || id.contains("uninstall_confirm")
        }
        val hasUninstallSignal = text.contains("uninstall") ||
            classLower.contains("uninstall") ||
            hasUninstallViewId

        // Always allow updating NekoNap via the package installer
        if (pkg.contains("packageinstaller") && !hasUninstallSignal) {
            val isUpdateScreen = text.contains("update this app") ||
                text.contains("do you want to update") ||
                text.contains("updating") ||
                classLower.contains("installinstalling") ||
                classLower.contains("installstaging") ||
                classLower.contains("packageinstalleractivity")
            if (isUpdateScreen) {
                return false
            }
        }

        // Locale-independent Android resource IDs (works across Hindi, Spanish, Japanese, etc.)
        if (viewIds.any { rawId ->
                val id = rawId.lowercase().substringAfter(":id/", rawId.lowercase())
                PROTECTED_SETTINGS_VIEW_ID_TOKENS.any { token -> id == token || id.contains(token) }
            }
        ) {
            return true
        }

        // Locale-independent Settings / PackageInstaller / DeviceAdmin class heuristics
        if (classLower.isNotEmpty() && PROTECTED_SETTINGS_CLASS_TOKENS.any { classLower.contains(it) }) {
            return true
        }

        // Strict tamper phrases only — never match bare "stop", "delete", "disable", or "app info"
        val sensitiveActions = listOf(
            "uninstall",
            "deactivate",
            "device admin",
            "admin app",
            "force stop",
            "turn off",
            "accessibility",
            "clear storage",
            "clear data",
            "remove app",
            "use brainguard",
            "use nekonap",
            "use monk app"
        )
        return sensitiveActions.any { text.contains(it) }
    }

    internal fun isSettingsOrInstallerPackage(packageName: String): Boolean {
        val p = packageName.lowercase()
        return p.contains("packageinstaller") ||
            p.contains("permissioncontroller") ||
            p.contains("safecenter") ||
            p.contains("securitycenter") ||
            p.contains("appmanager") ||
            p == "com.android.settings" ||
            p == "com.google.android.settings" ||
            p.endsWith(".settings") ||
            p.contains(".settings.")
    }
}

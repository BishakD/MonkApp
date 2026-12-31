package com.brainguard.app

import com.brainguard.app.data.AppBucket
import com.brainguard.app.data.BlockRuleEntity
import com.brainguard.app.data.BlockedAppEntity
import com.brainguard.app.data.GuardSettings
import com.brainguard.app.data.RuleScope
import com.brainguard.app.data.RuleType
import com.brainguard.app.service.BlockEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class BlockEvaluatorTest {

    @Test
    fun overnightWindowWrapsAcrossMidnight() {
        assertTrue(BlockEvaluator.isMinuteInWindow(1400, 1380, 390))
        assertTrue(BlockEvaluator.isMinuteInWindow(30, 1380, 390))
        assertFalse(BlockEvaluator.isMinuteInWindow(600, 1380, 390))
    }

    @Test
    fun timedStrictModeBlocksOnlyStrictBucketAndIgnoresSnooze() {
        val now = 1_700_000_000_000L
        val apps = listOf(
            BlockedAppEntity("com.chess", AppBucket.STRICT_MODE, "Chess"),
            BlockedAppEntity("com.netflix", AppBucket.SLEEP_WINDOW, "Netflix")
        )
        val settings = GuardSettings(
            strictLockUntilMillis = now + 59 * 60_000L,
            strictLockBlockReels = true,
            snoozedUntilMillis = now + 5 * 60_000L // Must be ignored in Strict Mode!
        )

        val chess = BlockEvaluator.evaluate("com.chess", false, settings, emptyList(), apps, 0, nowMillis = now)
        val netflix = BlockEvaluator.evaluate("com.netflix", false, settings, emptyList(), apps, 0, nowMillis = now)
        val reels = BlockEvaluator.evaluate("com.instagram.android", true, settings, emptyList(), apps, 0, nowMillis = now)

        assertTrue(chess.blocked)
        assertTrue(chess.isFullApp)
        assertTrue(chess.isStrictActive)
        assertFalse(chess.allowCooldownSnooze)
        assertTrue(chess.motivationText!!.contains("59 minutes left to study"))

        assertFalse(netflix.blocked)
        assertTrue(reels.blocked)
        assertFalse(reels.isFullApp)
    }

    @Test
    fun sleepWindowUsesIndependentAppBucket() {
        val apps = listOf(
            BlockedAppEntity("com.chess", AppBucket.STRICT_MODE, "Chess"),
            BlockedAppEntity("com.netflix", AppBucket.SLEEP_WINDOW, "Netflix")
        )
        val settings = GuardSettings(
            sleepWindowEnabled = true,
            sleepWindowStartMinute = 30,   // 12:30 am
            sleepWindowEndMinute = 390,    // 6:30 am
            sleepWindowBlockReels = false
        )
        val night2am = ZonedDateTime.of(2026, 12, 23, 2, 0, 0, 0, ZoneId.of("UTC"))
        val noon = ZonedDateTime.of(2026, 12, 23, 12, 0, 0, 0, ZoneId.of("UTC"))

        val netflixNight = BlockEvaluator.evaluate("com.netflix", false, settings, emptyList(), apps, 0, night2am.toInstant().toEpochMilli(), night2am)
        val chessNight = BlockEvaluator.evaluate("com.chess", false, settings, emptyList(), apps, 0, night2am.toInstant().toEpochMilli(), night2am)
        val reelsNight = BlockEvaluator.evaluate("com.instagram.android", true, settings, emptyList(), apps, 0, night2am.toInstant().toEpochMilli(), night2am)
        val netflixNoon = BlockEvaluator.evaluate("com.netflix", false, settings, emptyList(), apps, 0, noon.toInstant().toEpochMilli(), noon)

        assertTrue(netflixNight.blocked)
        assertTrue(netflixNight.isFullApp)
        assertEquals("Netflix is resting", netflixNight.reasonTitle)
        assertFalse(chessNight.blocked)
        assertFalse(reelsNight.blocked)
        assertFalse(netflixNoon.blocked)
    }

    @Test
    fun reelCapRuleIsReminderOnlyAndNeverBlocksAppOrReels() {
        val rules = listOf(
            BlockRuleEntity(
                id = 1,
                label = "Daily reel limit",
                type = RuleType.REEL_CAP,
                scope = RuleScope.REELS_ONLY,
                enabled = true,
                reelLimit = 10
            )
        )
        val inDm = BlockEvaluator.evaluate("com.instagram.android", false, GuardSettings(dailyLimit = 10), rules, emptyList(), 12)
        val inReels = BlockEvaluator.evaluate("com.instagram.android", true, GuardSettings(dailyLimit = 10), rules, emptyList(), 12)
        assertFalse(inDm.blocked)
        assertFalse(inReels.blocked)
        assertFalse(BlockEvaluator.isAnyBlockActive(GuardSettings(dailyLimit = 10), rules, 12))
    }

    @Test
    fun countdownAndStudyMotivationFormatCorrectly() {
        assertEquals("1d 02h 05m left", BlockEvaluator.formatUnlockCountdown((26 * 3600 + 5 * 60) * 1000L))
        assertEquals("1h 00m 00s left", BlockEvaluator.formatUnlockCountdown(3600 * 1000L))
        assertEquals("59m 12s left", BlockEvaluator.formatUnlockCountdown((59 * 60 + 12) * 1000L))
        assertEquals("1 hour left to study — you've got this!", BlockEvaluator.formatStudyMotivation(3600 * 1000L))
        assertEquals("59 minutes left to study — stay focused!", BlockEvaluator.formatStudyMotivation(59 * 60_000L))
        assertEquals("1 day 2 hr left to study — stay focused!", BlockEvaluator.formatStudyMotivation(26 * 3600 * 1000L))
    }

    @Test
    fun strictModeDetectsStandardAndOemUninstallScreens() {
        assertTrue(BlockEvaluator.isProtectedSettingsScreen("com.android.settings", "App info Monk App Uninstall Force stop"))
        assertTrue(BlockEvaluator.isProtectedSettingsScreen("com.google.android.packageinstaller", "Do you want to uninstall Monk App?"))
        assertTrue(BlockEvaluator.isProtectedSettingsScreen("com.miui.securitycenter", "Clear data BrainGuard Force stop"))
        // Launchers, home screens, app drawers, and unrelated OEM apps must NEVER trigger BACK lock-out!
        assertFalse(BlockEvaluator.isProtectedSettingsScreen("com.google.android.apps.nexuslauncher", "Remove app BrainGuard Uninstall"))
        assertFalse(BlockEvaluator.isProtectedSettingsScreen("com.miui.home", "Monk App Stopwatch"))
        assertFalse(BlockEvaluator.isProtectedSettingsScreen("com.mi.android.globallauncher", "Monk App Delete"))
        assertFalse(BlockEvaluator.isProtectedSettingsScreen("com.oneplus.music", "Monk App Stop"))
        assertFalse(BlockEvaluator.isProtectedSettingsScreen("com.coloros.filemanager", "Monk App Delete"))
        // Updates in Package Installer must always be allowed even while locked
        assertFalse(BlockEvaluator.isProtectedSettingsScreen("com.google.android.packageinstaller", "Do you want to update Monk App?"))
        // Unrelated settings pages and non-settings apps stay unaffected
        assertFalse(BlockEvaluator.isProtectedSettingsScreen("com.android.settings", "Wi-Fi Network & internet"))
        assertFalse(BlockEvaluator.isProtectedSettingsScreen("com.instagram.android", "Uninstall BrainGuard"))
    }

    @Test
    fun quickOneHourReelsLockBlocksReelsOnlyAndIgnoresSnooze() {
        val now = 1_700_000_000_000L
        val apps = listOf(BlockedAppEntity("com.chess", AppBucket.STRICT_MODE, "Chess"))
        val settings = GuardSettings(
            reelsLockUntilMillis = now + 60 * 60_000L,
            snoozedUntilMillis = now + 5 * 60_000L
        )
        val reels = BlockEvaluator.evaluate("com.instagram.android", true, settings, emptyList(), apps, 0, nowMillis = now)
        val dm = BlockEvaluator.evaluate("com.instagram.android", false, settings, emptyList(), apps, 0, nowMillis = now)
        val chess = BlockEvaluator.evaluate("com.chess", false, settings, emptyList(), apps, 0, nowMillis = now)

        assertTrue(reels.blocked)
        assertFalse(reels.isFullApp)
        assertTrue(reels.isStrictActive)
        assertFalse(reels.allowCooldownSnooze)
        assertFalse(dm.blocked)
        assertFalse(chess.blocked)
        assertTrue(BlockEvaluator.isAnyBlockActive(settings, emptyList(), 0, nowMillis = now))
    }

    @Test
    fun monotonicAnchorResistsForwardWallClockJumpForNapModeAndReelsLock() {
        val startWall = 1_700_000_000_000L
        val startElapsed = 10_000L
        val boot = 7
        val oneHour = 60 * 60_000L
        val apps = listOf(BlockedAppEntity("com.chess", AppBucket.STRICT_MODE, "Chess"))

        val strictAnchor = com.brainguard.app.data.MonotonicAnchor(
            anchorElapsedMillis = startElapsed,
            durationMillis = oneHour,
            bootCount = boot
        )
        val settings = GuardSettings(
            strictLockUntilMillis = startWall + oneHour,
            strictLockBlockReels = true,
            strictLockAnchor = strictAnchor,
            reelsLockUntilMillis = startWall + oneHour,
            reelsLockAnchor = strictAnchor
        )

        // Jump wall clock forward +5 days while only 10 minutes of monotonic uptime passed
        val jumpedWall = startWall + 5L * 24L * 60L * 60_000L
        val tenMinsLaterElapsed = startElapsed + 10 * 60_000L

        val chess = BlockEvaluator.evaluate(
            packageName = "com.chess",
            inShortFormPlayer = false,
            settings = settings,
            rules = emptyList(),
            blockedApps = apps,
            todayReels = 0,
            nowMillis = jumpedWall,
            elapsedRealtimeMillis = tenMinsLaterElapsed,
            bootCount = boot
        )
        assertTrue(chess.blocked)
        assertTrue(chess.isStrictActive)
        assertEquals(jumpedWall + 50 * 60_000L, chess.unlockAtEpochMillis)
        assertTrue(chess.motivationText!!.contains("50 minutes left to study"))
        assertTrue(
            BlockEvaluator.isAnyBlockActive(
                settings = settings,
                rules = emptyList(),
                todayReels = 0,
                nowMillis = jumpedWall,
                elapsedRealtimeMillis = tenMinsLaterElapsed,
                bootCount = boot
            )
        )

        // Quick 1-hour Reels lock also stays active under the same forward clock jump
        val reelsOnlySettings = GuardSettings(
            reelsLockUntilMillis = startWall + oneHour,
            reelsLockAnchor = strictAnchor
        )
        val reelsDecision = BlockEvaluator.evaluate(
            packageName = "com.instagram.android",
            inShortFormPlayer = true,
            settings = reelsOnlySettings,
            rules = emptyList(),
            blockedApps = emptyList(),
            todayReels = 0,
            nowMillis = jumpedWall,
            elapsedRealtimeMillis = tenMinsLaterElapsed,
            bootCount = boot
        )
        assertTrue(reelsDecision.blocked)
        assertFalse(reelsDecision.isFullApp)
        assertEquals(jumpedWall + 50 * 60_000L, reelsDecision.unlockAtEpochMillis)

        // After full 1 hour of monotonic uptime, both unlock even if wall clock was jumped backward
        val backwardWall = startWall - 24L * 60L * 60_000L
        val oneHourLaterElapsed = startElapsed + oneHour
        val expiredDecision = BlockEvaluator.evaluate(
            packageName = "com.chess",
            inShortFormPlayer = false,
            settings = settings,
            rules = emptyList(),
            blockedApps = apps,
            todayReels = 0,
            nowMillis = backwardWall,
            elapsedRealtimeMillis = oneHourLaterElapsed,
            bootCount = boot
        )
        assertFalse(expiredDecision.blocked)
    }

    @Test
    fun protectedSettingsScreenCatchesNonEnglishLocalesViaResourceIdsAndClasses() {
        // Hindi App Info / Uninstall / Force stop — zero English action phrases
        assertTrue(
            BlockEvaluator.isProtectedSettingsScreen(
                packageName = "com.android.settings",
                screenTextJoined = "NekoNap जानकारी अनइंस्टॉल करें जबरन रोकें",
                viewIds = listOf("com.android.settings:id/uninstall_button")
            )
        )
        assertTrue(
            BlockEvaluator.isProtectedSettingsScreen(
                packageName = "com.android.settings",
                screenTextJoined = "NekoNap Detener forzosamente",
                viewIds = listOf("com.android.settings:id/force_stop_button")
            )
        )
        // Japanese Device Admin deactivate button
        assertTrue(
            BlockEvaluator.isProtectedSettingsScreen(
                packageName = "com.android.settings",
                screenTextJoined = "NekoNap 無効にする",
                viewIds = listOf("com.android.settings:id/action_button")
            )
        )
        // Non-English Accessibility toggle switch
        assertTrue(
            BlockEvaluator.isProtectedSettingsScreen(
                packageName = "com.android.settings",
                screenTextJoined = "NekoNap アクセシビリティ",
                viewIds = listOf("android:id/switch_widget")
            )
        )
        // Locale-independent class heuristics
        assertTrue(
            BlockEvaluator.isProtectedSettingsScreen(
                packageName = "com.google.android.packageinstaller",
                screenTextJoined = "¿Quieres desinstalar NekoNap?",
                screenClassName = "com.android.packageinstaller.UninstallerActivity"
            )
        )
        assertTrue(
            BlockEvaluator.isProtectedSettingsScreen(
                packageName = "com.android.settings",
                screenTextJoined = "NekoNap",
                screenClassName = "com.android.settings.applications.InstalledAppDetails"
            )
        )
        // Non-English PackageInstaller UPDATE screen stays allowed
        assertFalse(
            BlockEvaluator.isProtectedSettingsScreen(
                packageName = "com.google.android.packageinstaller",
                screenTextJoined = "¿Quieres actualizar NekoNap?",
                screenClassName = "com.android.packageinstaller.InstallInstalling"
            )
        )
        // Unrelated Settings screen with switch_widget (does not mention NekoNap) stays allowed
        assertFalse(
            BlockEvaluator.isProtectedSettingsScreen(
                packageName = "com.android.settings",
                screenTextJoined = "Wi-Fi WLAN",
                viewIds = listOf("android:id/switch_widget")
            )
        )
        // Non-Settings app with uninstall_button never triggers back lockout
        assertFalse(
            BlockEvaluator.isProtectedSettingsScreen(
                packageName = "com.instagram.android",
                screenTextJoined = "NekoNap",
                viewIds = listOf("com.instagram.android:id/uninstall_button")
            )
        )
    }

    @Test
    fun focusStrictBlocksStrictAppsAndReelsAndIgnoresSnooze() {
        val now = 1_700_000_000_000L
        val unlockAt = now + 20 * 60_000L
        val apps = listOf(
            BlockedAppEntity("com.chess", AppBucket.STRICT_MODE, "Chess"),
            BlockedAppEntity("com.netflix", AppBucket.SLEEP_WINDOW, "Netflix")
        )
        val settings = GuardSettings(
            strictLockBlockReels = true,
            snoozedUntilMillis = now + 10 * 60_000L, // Must be ignored during Focus Strict Mode
            cooldownSeconds = 10
        )

        val chess = BlockEvaluator.evaluate(
            packageName = "com.chess",
            inShortFormPlayer = false,
            settings = settings,
            rules = emptyList(),
            blockedApps = apps,
            todayReels = 0,
            nowMillis = now,
            focusStrictBlocking = true,
            focusStrictUnlockAtMillis = unlockAt
        )
        assertTrue(chess.blocked)
        assertTrue(chess.isFullApp)
        assertTrue(chess.isStrictActive)
        assertFalse(chess.allowCooldownSnooze)
        assertEquals("Focus Strict Mode active", chess.reasonSubtitle)
        assertEquals(unlockAt, chess.unlockAtEpochMillis)

        val reels = BlockEvaluator.evaluate(
            packageName = "com.instagram.android",
            inShortFormPlayer = true,
            settings = settings,
            rules = emptyList(),
            blockedApps = apps,
            todayReels = 0,
            nowMillis = now,
            focusStrictBlocking = true,
            focusStrictUnlockAtMillis = unlockAt
        )
        assertTrue(reels.blocked)
        assertFalse(reels.isFullApp)
        assertTrue(reels.isStrictActive)
        assertFalse(reels.allowCooldownSnooze)
        assertEquals("Focus Strict Mode active", reels.reasonSubtitle)
        assertEquals(unlockAt, reels.unlockAtEpochMillis)

        val dm = BlockEvaluator.evaluate(
            packageName = "com.instagram.android",
            inShortFormPlayer = false,
            settings = settings,
            rules = emptyList(),
            blockedApps = apps,
            todayReels = 0,
            nowMillis = now,
            focusStrictBlocking = true,
            focusStrictUnlockAtMillis = unlockAt
        )
        assertFalse(dm.blocked)

        val netflix = BlockEvaluator.evaluate(
            packageName = "com.netflix",
            inShortFormPlayer = false,
            settings = settings,
            rules = emptyList(),
            blockedApps = apps,
            todayReels = 0,
            nowMillis = now,
            focusStrictBlocking = true,
            focusStrictUnlockAtMillis = unlockAt
        )
        assertFalse(netflix.blocked)

        assertTrue(
            BlockEvaluator.isAnyBlockActive(
                settings = settings,
                rules = emptyList(),
                todayReels = 0,
                nowMillis = now,
                focusStrictBlocking = true,
                focusStrictUnlockAtMillis = unlockAt
            )
        )

        // When strictLockBlockReels is false, Reels stay open during Focus Strict Mode
        val appsOnlySettings = settings.copy(strictLockBlockReels = false)
        val reelsAllowed = BlockEvaluator.evaluate(
            packageName = "com.instagram.android",
            inShortFormPlayer = true,
            settings = appsOnlySettings,
            rules = emptyList(),
            blockedApps = apps,
            todayReels = 0,
            nowMillis = now,
            focusStrictBlocking = true,
            focusStrictUnlockAtMillis = unlockAt
        )
        assertFalse(reelsAllowed.blocked)
    }

    @Test
    fun focusStrictBreakUnlocksWhenNoManualNapModeButNeverOverridesManualNapMode() {
        val now = 1_700_000_000_000L
        val apps = listOf(BlockedAppEntity("com.chess", AppBucket.STRICT_MODE, "Chess"))

        // Break with no manual Nap Mode -> unlocked
        val noManual = GuardSettings(strictLockBlockReels = true)
        assertFalse(
            BlockEvaluator.evaluate(
                packageName = "com.chess",
                inShortFormPlayer = false,
                settings = noManual,
                rules = emptyList(),
                blockedApps = apps,
                todayReels = 0,
                nowMillis = now,
                focusStrictBlocking = false
            ).blocked
        )
        assertFalse(
            BlockEvaluator.evaluate(
                packageName = "com.instagram.android",
                inShortFormPlayer = true,
                settings = noManual,
                rules = emptyList(),
                blockedApps = apps,
                todayReels = 0,
                nowMillis = now,
                focusStrictBlocking = false
            ).blocked
        )

        // Break while manual Nap Mode IS active -> manual Nap Mode MUST still lock!
        val manualNap = GuardSettings(
            strictLockUntilMillis = now + 45 * 60_000L,
            strictLockBlockReels = true
        )
        val chessDuringBreak = BlockEvaluator.evaluate(
            packageName = "com.chess",
            inShortFormPlayer = false,
            settings = manualNap,
            rules = emptyList(),
            blockedApps = apps,
            todayReels = 0,
            nowMillis = now,
            focusStrictBlocking = false
        )
        assertTrue(chessDuringBreak.blocked)
        assertTrue(chessDuringBreak.isStrictActive)
        assertEquals("Nap Mode active", chessDuringBreak.reasonSubtitle)
        assertFalse(chessDuringBreak.allowCooldownSnooze)

        // Even when BOTH manual Nap Mode and Focus Strict Mode are active, manual Nap Mode takes precedence
        val bothActive = BlockEvaluator.evaluate(
            packageName = "com.chess",
            inShortFormPlayer = false,
            settings = manualNap,
            rules = emptyList(),
            blockedApps = apps,
            todayReels = 0,
            nowMillis = now,
            focusStrictBlocking = true,
            focusStrictUnlockAtMillis = now + 10 * 60_000L
        )
        assertTrue(bothActive.blocked)
        assertEquals("Nap Mode active", bothActive.reasonSubtitle)
        assertEquals(now + 45 * 60_000L, bothActive.unlockAtEpochMillis)
    }

    @Test
    fun focusStrictDisablesCooldownSnoozeOnSleepWindowAndScheduleRules() {
        val apps = listOf(BlockedAppEntity("com.netflix", AppBucket.SLEEP_WINDOW, "Netflix"))
        val night2am = ZonedDateTime.of(2026, 12, 23, 2, 0, 0, 0, ZoneId.of("UTC"))
        val settings = GuardSettings(
            sleepWindowEnabled = true,
            sleepWindowStartMinute = 30,
            sleepWindowEndMinute = 390,
            cooldownSeconds = 15
        )
        val sleepDuringFocus = BlockEvaluator.evaluate(
            packageName = "com.netflix",
            inShortFormPlayer = false,
            settings = settings,
            rules = emptyList(),
            blockedApps = apps,
            todayReels = 0,
            nowMillis = night2am.toInstant().toEpochMilli(),
            now = night2am,
            focusStrictBlocking = true
        )
        assertTrue(sleepDuringFocus.blocked)
        assertFalse(sleepDuringFocus.allowCooldownSnooze)

        val rules = listOf(
            BlockRuleEntity(
                id = 1,
                label = "Late night",
                type = RuleType.SCHEDULE,
                scope = RuleScope.FULL_APPS,
                enabled = true,
                startMinute = 0,
                endMinute = 300,
                daysMask = 127
            )
        )
        val scheduleDuringFocus = BlockEvaluator.evaluate(
            packageName = "com.netflix",
            inShortFormPlayer = false,
            settings = GuardSettings(cooldownSeconds = 15),
            rules = rules,
            blockedApps = apps,
            todayReels = 0,
            nowMillis = night2am.toInstant().toEpochMilli(),
            now = night2am,
            focusStrictBlocking = true
        )
        assertTrue(scheduleDuringFocus.blocked)
        assertFalse(scheduleDuringFocus.allowCooldownSnooze)
    }
}

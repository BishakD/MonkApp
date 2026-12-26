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
}

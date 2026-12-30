package com.brainguard.app

import com.brainguard.app.data.TrackedPlatform
import com.brainguard.app.service.BrainGuardAccessibilityService
import com.brainguard.app.service.BrainGuardAccessibilityService.Companion.ActiveWindowWatchAction
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityScopingTest {

    private val ownPkg = "com.brainguard.app"
    private val settingsPkgs = listOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.miui.securitycenter"
    )

    @Test
    fun idleScopeExcludesSettingsAndDisabledPlatformsAndIsSortedDeduped() {
        val scoped = BrainGuardAccessibilityService.buildScopedPackageNames(
            ownPackageName = ownPkg,
            enabledPlatforms = setOf("instagram", "youtube"),
            blockedPackageNames = arrayOf("com.chess", "com.instagram.android", "com.chess"),
            lockActive = false,
            settingsOrInstallerPackages = settingsPkgs
        )

        val expected = arrayOf(
            "app.revanced.android.youtube",
            "app.rvx.android.youtube",
            "com.android.systemui",
            "com.brainguard.app",
            "com.chess",
            "com.google.android.youtube",
            "com.instagram.android",
            "com.instagram.lite"
        )
        assertArrayEquals(expected, scoped)
        assertFalse(scoped.contains("com.android.settings"))
        assertFalse(scoped.contains("com.google.android.packageinstaller"))
        assertFalse(scoped.contains("com.miui.securitycenter"))
        assertFalse(scoped.contains("com.snapchat.android"))
    }

    @Test
    fun activeLockScopeIncludesSettingsAndInstallerPackages() {
        val scoped = BrainGuardAccessibilityService.buildScopedPackageNames(
            ownPackageName = ownPkg,
            enabledPlatforms = setOf("instagram"),
            blockedPackageNames = arrayOf("com.netflix"),
            lockActive = true,
            settingsOrInstallerPackages = settingsPkgs
        )

        assertTrue(scoped.contains(ownPkg))
        assertTrue(scoped.contains(BrainGuardAccessibilityService.SYSTEM_UI_PACKAGE))
        assertTrue(scoped.contains("com.instagram.android"))
        assertTrue(scoped.contains("com.instagram.lite"))
        assertTrue(scoped.contains("com.netflix"))
        assertTrue(scoped.contains("com.android.settings"))
        assertTrue(scoped.contains("com.google.android.packageinstaller"))
        assertTrue(scoped.contains("com.miui.securitycenter"))
        assertArrayEquals(scoped.sortedArray(), scoped)
    }

    @Test
    fun scopeIsNeverEmptyEvenWhenNoPlatformsOrBlockedApps() {
        val scoped = BrainGuardAccessibilityService.buildScopedPackageNames(
            ownPackageName = ownPkg,
            enabledPlatforms = emptySet(),
            blockedPackageNames = emptyArray(),
            lockActive = false,
            settingsOrInstallerPackages = settingsPkgs
        )
        assertArrayEquals(
            arrayOf("com.android.systemui", "com.brainguard.app"),
            scoped
        )
    }

    @Test
    fun scopeNeverEmptyEvenWithBlankOwnPackage() {
        val scoped = BrainGuardAccessibilityService.buildScopedPackageNames(
            ownPackageName = "",
            enabledPlatforms = emptySet(),
            blockedPackageNames = emptyArray(),
            lockActive = false,
            settingsOrInstallerPackages = emptyList()
        )
        assertTrue(scoped.isNotEmpty())
        assertArrayEquals(arrayOf("com.android.systemui"), scoped)
    }

    @Test
    fun activeWindowClassificationHandlesUnscopedSwitchShadeAndOverlays() {
        // Switching to WhatsApp or Launcher (Recents/Home) dismisses pill/shield immediately
        assertEquals(
            ActiveWindowWatchAction.DISMISS_ALL,
            BrainGuardAccessibilityService.classifyActiveWindow(
                activeWindowPackage = "com.whatsapp",
                ownPackageName = ownPkg,
                isMainActivityResumed = false,
                lastBlockedPackage = "",
                activeTrackedPackage = "com.instagram.android",
                activeTrackedPlatform = TrackedPlatform.INSTAGRAM
            )
        )
        assertEquals(
            ActiveWindowWatchAction.DISMISS_ALL,
            BrainGuardAccessibilityService.classifyActiveWindow(
                activeWindowPackage = "com.google.android.apps.nexuslauncher",
                ownPackageName = ownPkg,
                isMainActivityResumed = false,
                lastBlockedPackage = "com.chess",
                activeTrackedPackage = null,
                activeTrackedPlatform = null
            )
        )

        // Staying in tracked platform or blocked app keeps overlay
        assertEquals(
            ActiveWindowWatchAction.KEEP,
            BrainGuardAccessibilityService.classifyActiveWindow(
                activeWindowPackage = "com.instagram.android",
                ownPackageName = ownPkg,
                isMainActivityResumed = false,
                lastBlockedPackage = "",
                activeTrackedPackage = "com.instagram.android",
                activeTrackedPlatform = TrackedPlatform.INSTAGRAM
            )
        )
        assertEquals(
            ActiveWindowWatchAction.KEEP,
            BrainGuardAccessibilityService.classifyActiveWindow(
                activeWindowPackage = "com.chess",
                ownPackageName = ownPkg,
                isMainActivityResumed = false,
                lastBlockedPackage = "com.chess",
                activeTrackedPackage = null,
                activeTrackedPlatform = null
            )
        )

        // Own overlay window keeps shield/morph card; resumed MainActivity dismisses
        assertEquals(
            ActiveWindowWatchAction.KEEP,
            BrainGuardAccessibilityService.classifyActiveWindow(
                activeWindowPackage = ownPkg,
                ownPackageName = ownPkg,
                isMainActivityResumed = false,
                lastBlockedPackage = "com.instagram.android",
                activeTrackedPackage = "com.instagram.android",
                activeTrackedPlatform = TrackedPlatform.INSTAGRAM
            )
        )
        assertEquals(
            ActiveWindowWatchAction.DISMISS_ALL,
            BrainGuardAccessibilityService.classifyActiveWindow(
                activeWindowPackage = ownPkg,
                ownPackageName = ownPkg,
                isMainActivityResumed = true,
                lastBlockedPackage = "com.instagram.android",
                activeTrackedPackage = "com.instagram.android",
                activeTrackedPlatform = TrackedPlatform.INSTAGRAM
            )
        )

        // SystemUI triggers shade-hide; transient null root keeps current state until next tick
        assertEquals(
            ActiveWindowWatchAction.HIDE_FOR_SHADE,
            BrainGuardAccessibilityService.classifyActiveWindow(
                activeWindowPackage = "com.android.systemui",
                ownPackageName = ownPkg,
                isMainActivityResumed = false,
                lastBlockedPackage = "",
                activeTrackedPackage = "com.instagram.android",
                activeTrackedPlatform = TrackedPlatform.INSTAGRAM
            )
        )
        assertEquals(
            ActiveWindowWatchAction.KEEP,
            BrainGuardAccessibilityService.classifyActiveWindow(
                activeWindowPackage = null,
                ownPackageName = ownPkg,
                isMainActivityResumed = false,
                lastBlockedPackage = "",
                activeTrackedPackage = "com.instagram.android",
                activeTrackedPlatform = TrackedPlatform.INSTAGRAM
            )
        )
    }
}

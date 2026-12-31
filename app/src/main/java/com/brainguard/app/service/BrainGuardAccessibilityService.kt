package com.brainguard.app.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import com.brainguard.app.BrainGuardApp
import com.brainguard.app.data.BlockRuleEntity
import com.brainguard.app.data.BlockStyle
import com.brainguard.app.data.BlockedAppEntity
import com.brainguard.app.data.GuardSettings
import com.brainguard.app.data.MonotonicAnchor
import com.brainguard.app.data.PreferencesStore
import com.brainguard.app.data.RuleType
import com.brainguard.app.data.TrackedPlatform
import com.brainguard.app.pomodoro.PomodoroManager
import com.brainguard.app.pomodoro.PomodoroPhase
import com.brainguard.app.pomodoro.PomodoroStatus
import com.brainguard.app.widget.BrainGuardWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.time.LocalDate
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * High-performance AccessibilityService where ALL AccessibilityNodeInfo tree walks run on a
 * dedicated single-thread background executor — keeping the main thread 100% free so floating
 * pill dragging runs at full 120Hz with zero lag and rapid 2-3 reel swipes are caught accurately.
 */
class BrainGuardAccessibilityService : AccessibilityService() {

    private data class InspectRequest(
        val platform: TrackedPlatform,
        val packageName: String,
        val className: String?,
        val scrollIndex: Int? = null
    )

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inspectExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "BrainGuard-TreeInspect").apply { isDaemon = true }
    }
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var overlayController: OverlayController

    // Instagram / Facebook / Snapchat / TikTok tracker (untouched)
    private val reelTracker = ReelViewTracker(
        dwellMillis = 120L,
        flushExposedMillis = 60L,
        historySize = 60
    )

    // Dedicated YouTube Shorts tracker (tuned against Litho/Morphe updates & transient redraws)
    private val youtubeTracker = ReelViewTracker(
        dwellMillis = 260L,
        flushExposedMillis = 120L,
        historySize = 80,
        sameReelOverlapThreshold = 0.55,
        distinctIndexOverlapThreshold = 0.86,
        distinctTrustedIndexOverlapThreshold = 0.87,
        allowShortTitleDistinctIndex = true
    )

    @Volatile private var settings = GuardSettings()
    @Volatile private var rules: List<BlockRuleEntity> = emptyList()
    @Volatile private var blockedApps: List<BlockedAppEntity> = emptyList()
    @Volatile private var blockedPackageNames: Array<String> = emptyArray()
    @Volatile private var focusStrictSessionLocked: Boolean = false
    @Volatile private var focusStrictBlocking: Boolean = false
    @Volatile private var focusStrictUnlockAtMillis: Long? = null
    @Volatile private var lastAppliedPackageNames: Array<String>? = null
    @Volatile private var lastAppliedLockActive: Boolean = false
    @Volatile private var cachedSettingsOrInstallerPackages: List<String>? = null
    private val settingsPackagesLoadInFlight = AtomicBoolean(false)
    private var lockExpiryRescopeRunnable: Runnable? = null
    @Volatile private var powerManager: PowerManager? = null
    @Volatile private var cachedBootCount: Int = -1
    private val todayReels = AtomicInteger(0)
    @Volatile private var currentEpochDay: Long = LocalDate.now().toEpochDay()
    private val dayEpochFlow = MutableStateFlow(currentEpochDay)
    private val inFlightDbWrites = AtomicInteger(0)
    private var dateChangeReceiverRegistered = false
    private val dateChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            if (action == Intent.ACTION_TIME_CHANGED || action == Intent.ACTION_DATE_CHANGED) {
                val now = System.currentTimeMillis()
                val elapsed = SystemClock.elapsedRealtime()
                val bootCount = currentBootCount()
                serviceScope.launch {
                    runCatching { (application as BrainGuardApp).prefs.reanchorTimers(now, elapsed, bootCount) }
                }
            }
            mainHandler.post {
                ensureCurrentDay()
                updateServicePackageScope()
            }
        }
    }

    private var lastEnforceActionMillis: Long = 0L
    @Volatile private var lastBlockedPackage: String = ""
    private var lastClosedBlockedPkg: String = ""
    private var lastClosedAtMillis: Long = 0L
    private var lastClosedWasFullApp: Boolean = false
    private var pendingLeaveBackRunnable: Runnable? = null

    // Off-main-thread coalesced inspection state (single immutable snapshot prevents torn tuples!)
    private val inspectInFlight = AtomicBoolean(false)
    private val inspectDirty = AtomicBoolean(false)
    @Volatile private var pendingInspectRequest: InspectRequest? = null
    @Volatile private var lastScreenClassName: String? = null
    @Volatile private var activeTrackedPlatform: TrackedPlatform? = null
    @Volatile private var activeTrackedPackage: String? = null
    @Volatile private var inReelViewerNow: Boolean = false
    @Volatile private var pillVisible: Boolean = false
    @Volatile private var reminderVisible: Boolean = false
    @Volatile private var systemShadeOpen: Boolean = false
    private var activeWindowWatchRunnable: Runnable? = null
    private val activeWindowCheckInFlight = AtomicBoolean(false)

    private var inspectRunnable: Runnable? = null
    private var scheduledInspectTargetUptime: Long = Long.MAX_VALUE
    private var youtubeRetryRunnable: Runnable? = null
    private var youtubeRetryCount: Int = 0
    @Volatile private var youtubeEventNeedsRetry: Boolean = false
    @Volatile private var youtubeClickSuppressUntilMillis: Long = 0L
    private var dwellRunnable: Runnable? = null
    private var limitReminderShownForLimit: Int = -1

    private fun currentBootCount(): Int {
        val cached = cachedBootCount
        if (cached >= 0) return cached
        return PreferencesStore.readBootCount(this).also { if (it >= 0) cachedBootCount = it }
    }

    private fun clearPendingScrollIndex(expectedPlatform: TrackedPlatform? = null, expectedPkg: String? = null) {
        val cur = pendingInspectRequest ?: return
        if (expectedPlatform != null && cur.platform != expectedPlatform) return
        if (expectedPkg != null && cur.packageName != expectedPkg) return
        if (cur.scrollIndex != null) {
            pendingInspectRequest = cur.copy(scrollIndex = null)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        cachedBootCount = PreferencesStore.readBootCount(this)
        val app = application as BrainGuardApp

        // Immediately narrow serviceInfo.packageNames off the XML default before flows finish emitting
        updateServicePackageScope()

        serviceScope.launch {
            runCatching { app.prefs.reanchorTimers() }
        }

        ensureCurrentDay()
        if (!dateChangeReceiverRegistered) {
            runCatching {
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_DATE_CHANGED)
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                }
                ContextCompat.registerReceiver(
                    this,
                    dateChangeReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                dateChangeReceiverRegistered = true
            }
        }

        overlayController = OverlayController(
            context = this,
            useAccessibilityOverlayForPill = true,
            onPillMoved = { xRatio, yRatio ->
                serviceScope.launch { app.prefs.updateOverlayPositionRatios(xRatio, yRatio) }
            },
            onPillHideRequested = { untilMillis ->
                pillVisible = false
                stopActiveWindowWatchIfIdle()
                if (untilMillis != null) {
                    serviceScope.launch { app.prefs.setPillHiddenUntil(untilMillis) }
                }
            },
            onLockReelsOneHour = {
                val now = System.currentTimeMillis()
                val elapsed = SystemClock.elapsedRealtime()
                val bootCount = currentBootCount()
                val duration = 60 * 60_000L
                val until = now + duration
                settings = settings.copy(
                    reelsLockUntilMillis = until,
                    reelsLockAnchor = MonotonicAnchor(elapsed, duration, bootCount),
                    snoozedUntilMillis = 0L
                )
                updateServicePackageScope(now, elapsed, bootCount)
                serviceScope.launch { app.prefs.startReelsLock(until, now, elapsed, bootCount) }

                val pkg = activeTrackedPackage ?: activeTrackedPlatform?.packageNames?.firstOrNull()
                if (pkg != null) {
                    val decision = BlockEvaluator.evaluate(
                        packageName = pkg,
                        inShortFormPlayer = true,
                        settings = settings,
                        rules = rules,
                        blockedApps = blockedApps,
                        todayReels = todayReels.get(),
                        nowMillis = now,
                        elapsedRealtimeMillis = elapsed,
                        bootCount = bootCount,
                        focusStrictBlocking = focusStrictBlocking,
                        focusStrictUnlockAtMillis = focusStrictUnlockAtMillis
                    )
                    if (decision.blocked) {
                        cancelPendingInspect()
                        cancelDwellTimer()
                        hidePillTracked()
                        inReelViewerNow = false
                        pendingInspectRequest = null
                        showBlockShieldTracked(pkg, decision, settings.cooldownSeconds)
                    }
                }
            },
            onLeaveRequested = { isFullApp ->
                val leavingPkg = lastBlockedPackage.ifEmpty { activeTrackedPackage.orEmpty() }
                lastClosedBlockedPkg = leavingPkg
                lastClosedAtMillis = System.currentTimeMillis()
                lastClosedWasFullApp = isFullApp
                lastBlockedPackage = ""
                cancelPendingInspect()
                cancelDwellTimer()
                inReelViewerNow = false
                pendingInspectRequest = null
                stopActiveWindowWatchIfIdle()
                if (!isFullApp) {
                    lastScreenClassName = null
                    reelTracker.onViewerClosed()
                    youtubeTracker.onViewerClosed()
                }
                pendingLeaveBackRunnable?.let { mainHandler.removeCallbacks(it) }
                val action = if (isFullApp) GLOBAL_ACTION_HOME else GLOBAL_ACTION_BACK
                val r = Runnable {
                    pendingLeaveBackRunnable = null
                    performGlobalAction(action)
                }
                pendingLeaveBackRunnable = r
                // Wait briefly after synchronous overlay removal so focus returns to Instagram/YouTube
                mainHandler.postDelayed(r, 95L)
            },
            onSnoozeGranted = {
                serviceScope.launch {
                    val now = System.currentTimeMillis()
                    val elapsed = SystemClock.elapsedRealtime()
                    val bootCount = currentBootCount()
                    if (!settings.isStrictLockActive(now, elapsed, bootCount) &&
                        !settings.isReelsLockActive(now, elapsed, bootCount) &&
                        !focusStrictBlocking
                    ) {
                        app.prefs.setSnoozedUntil(now + 5 * 60_000L)
                    }
                }
            }
        )

        serviceScope.launch {
            app.prefs.settingsFlow.collectLatest { updated ->
                settings = updated
                if (updated.dailyLimit > todayReels.get() && limitReminderShownForLimit != -1) {
                    limitReminderShownForLimit = -1
                }
                mainHandler.post {
                    updateServicePackageScope()
                    if (updated.isPillHidden() && ::overlayController.isInitialized) {
                        hidePillTracked()
                    }
                }
            }
        }
        serviceScope.launch {
            PomodoroManager.getInstance(this@BrainGuardAccessibilityService)
                .activeState
                .collectLatest { state ->
                    val wasBlocking = focusStrictBlocking
                    val sessionLocked = state?.focusStrictEnabled == true && state.status != PomodoroStatus.COMPLETED
                    val nowBlocking = state?.isFocusStrictBlockingNow() == true
                    val unlockAt = if (
                        state != null &&
                        state.focusStrictEnabled &&
                        state.status == PomodoroStatus.RUNNING &&
                        state.currentSegment?.phase == PomodoroPhase.FOCUS
                    ) {
                        state.segmentEndTimeMillis
                    } else {
                        null
                    }
                    focusStrictSessionLocked = sessionLocked
                    focusStrictBlocking = nowBlocking
                    focusStrictUnlockAtMillis = unlockAt
                    mainHandler.post {
                        updateServicePackageScope()
                    }
                    if (!wasBlocking && nowBlocking &&
                        powerManager?.isInteractive != false &&
                        !BrainGuardApp.isMainActivityResumed
                    ) {
                        triggerInstantFocusStrictRelockCheck()
                    }
                }
        }
        serviceScope.launch {
            app.dao.observeRules().distinctUntilChanged().collectLatest { rules = it }
        }
        serviceScope.launch {
            app.dao.observeBlockedApps().distinctUntilChanged().collectLatest { list ->
                blockedApps = list
                blockedPackageNames = list.map { it.packageName }.distinct().toTypedArray()
                mainHandler.post { updateServicePackageScope() }
            }
        }
        serviceScope.launch {
            dayEpochFlow
                .flatMapLatest { epoch ->
                    app.dao.observeDay(epoch).map { stat -> epoch to (stat?.totalReels ?: 0) }
                }
                .collectLatest { (observedEpoch, dbTotal) ->
                    mainHandler.post {
                        val systemToday = LocalDate.now().toEpochDay()
                        if (systemToday != currentEpochDay) {
                            ensureCurrentDay(systemToday)
                            return@post
                        }
                        if (shouldAcceptObservedDayCount(
                                emittedEpoch = observedEpoch,
                                activeEpoch = currentEpochDay,
                                systemTodayEpoch = systemToday,
                                inFlightWrites = inFlightDbWrites.get()
                            )
                        ) {
                            todayReels.set(dbTotal)
                        }
                    }
                }
        }
    }

    @Synchronized
    private fun ensureCurrentDay(todayEpoch: Long = LocalDate.now().toEpochDay()): Boolean {
        if (todayEpoch == currentEpochDay) {
            if (dayEpochFlow.value != todayEpoch) {
                dayEpochFlow.value = todayEpoch
            }
            return false
        }
        currentEpochDay = todayEpoch
        dayEpochFlow.value = todayEpoch
        todayReels.set(0)
        limitReminderShownForLimit = -1
        pendingInspectRequest = null
        inReelViewerNow = false
        lastScreenClassName = null
        cancelPendingInspect()
        cancelDwellTimer()
        stopActiveWindowWatchIfIdle()
        reelTracker.resetAll()
        youtubeTracker.resetAll()
        return true
    }

    private fun isLeaveGraceActive(pkg: String, nowMillis: Long): Boolean {
        if (lastClosedBlockedPkg.isEmpty() || pkg != lastClosedBlockedPkg) return false
        val windowMs = if (lastClosedWasFullApp) 1000L else 1200L
        return (nowMillis - lastClosedAtMillis) < windowMs
    }

    private fun dismissOverlaysNow() {
        pendingLeaveBackRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingLeaveBackRunnable = null
        cancelPendingInspect()
        cancelDwellTimer()
        cancelActiveWindowWatch()
        pillVisible = false
        reminderVisible = false
        if (::overlayController.isInitialized) {
            overlayController.hideChoiceDialog()
            overlayController.hideLimitReminder()
            overlayController.hidePill()
            overlayController.hideBlockShield()
        }
        lastBlockedPackage = ""
        activeTrackedPlatform = null
        activeTrackedPackage = null
        inReelViewerNow = false
        pendingInspectRequest = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pm = powerManager ?: (getSystemService(Context.POWER_SERVICE) as? PowerManager).also { powerManager = it }
        if (pm != null && !pm.isInteractive) {
            cancelActiveWindowWatch()
            return
        }

        val rawPkg = event.packageName ?: return
        val eventType = event.eventType
        val currentSettings = settings

        // Fast-skip system-wide scroll/click events before LocalDate.now(), String conversion, or BlockEvaluator
        if (eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
            eventType == AccessibilityEvent.TYPE_VIEW_CLICKED
        ) {
            if (shouldSkipScrollOrClickEvent(rawPkg, currentSettings.enabledPlatforms)) {
                return
            }
        }

        val nowMillis = System.currentTimeMillis()
        val elapsedMillis = SystemClock.elapsedRealtime()
        val bootCount = currentBootCount()
        val lockActive = currentSettings.isStrictLockActive(nowMillis, elapsedMillis, bootCount) ||
            currentSettings.isReelsLockActive(nowMillis, elapsedMillis, bootCount) ||
            focusStrictSessionLocked
        if (lockActive != lastAppliedLockActive) {
            updateServicePackageScope(nowMillis, elapsedMillis, bootCount)
        }

        if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            if (shouldSkipContentChangedEvent(
                    packageName = rawPkg,
                    enabledPlatforms = currentSettings.enabledPlatforms,
                    blockedPackageNames = blockedPackageNames,
                    napOrReelsLockActive = lockActive
                )
            ) {
                return
            }
        }

        val pkg = rawPkg.toString()

        // Midnight / clock / timezone rollover (re-subscribes observeDay to the new day!)
        ensureCurrentDay(LocalDate.now().toEpochDay())

        // Ignore our own overlay window events so shields/pills never self-dismiss in a loop
        if (pkg == packageName) {
            val isMainActivityEvent = BrainGuardApp.isMainActivityResumed ||
                event.className?.toString()?.contains("MainActivity") == true
            if (isMainActivityEvent) {
                dismissOverlaysNow()
            }
            return
        }

        // Brief grace period after tapping "Close app" (full-app exit only; Reels-only lets
        // navigation events through so exiting Reels clears the grace window immediately)
        if (lastClosedWasFullApp && isLeaveGraceActive(pkg, nowMillis)) {
            return
        }

        // Hide overlays immediately if Notification Shade / Control Center opens (zero IPC!)
        if (pkg == SYSTEM_UI_PACKAGE) {
            val cls = event.className?.toString()?.lowercase().orEmpty()
            val isShadeOrControlCenter = cls.contains("notification") ||
                cls.contains("shade") ||
                cls.contains("quicksettings") ||
                cls.contains("controlcenter") ||
                cls.contains("panel") ||
                cls.contains("volumedialog")
            if (isShadeOrControlCenter) {
                systemShadeOpen = true
                hideLimitReminderTracked()
                hidePillTracked()
                cancelDwellTimer()
            } else if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                submitShadeVerify()
            }
            return
        }

        // 1. Strict Mode / 1-hour Reels lock Settings & Uninstall Guard (offloaded off main thread!)
        if (lockActive && isLikelySettingsOrInstaller(pkg)) {
            val screenClass = if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                event.className?.toString().orEmpty()
            } else {
                ""
            }
            submitSettingsGuardCheck(pkg, screenClass)
            return
        }

        // 2. Frame-0 Full-App Blocking check (ZERO AccessibilityNodeInfo IPC — instant!)
        val fullAppDecision = BlockEvaluator.evaluate(
            packageName = pkg,
            inShortFormPlayer = false,
            settings = currentSettings,
            rules = rules,
            blockedApps = blockedApps,
            todayReels = todayReels.get(),
            nowMillis = nowMillis,
            elapsedRealtimeMillis = elapsedMillis,
            bootCount = bootCount,
            focusStrictBlocking = focusStrictBlocking,
            focusStrictUnlockAtMillis = focusStrictUnlockAtMillis
        )
        if (fullAppDecision.blocked) {
            cancelPendingInspect()
            cancelDwellTimer()
            hideLimitReminderTracked()
            hidePillTracked()
            inReelViewerNow = false
            pendingInspectRequest = null
            applyBlockDecision(pkg, fullAppDecision, nowMillis)
            return
        }

        // 3. Check if this package is a tracked short-form platform
        val platform = TrackedPlatform.fromPackage(pkg)
        val trackingPlatform = platform != null && platform.key in currentSettings.enabledPlatforms

        if (!trackingPlatform) {
            if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                if (pkg != lastBlockedPackage) {
                    hideBlockShieldTracked()
                }
                cancelPendingInspect()
                cancelDwellTimer()
                hideLimitReminderTracked()
                hidePillTracked()
                reelTracker.onViewerClosed()
                youtubeTracker.onViewerClosed()
                activeTrackedPlatform = null
                activeTrackedPackage = null
                inReelViewerNow = false
                pendingInspectRequest = null
                lastScreenClassName = null
                stopActiveWindowWatchIfIdle()
            }
            return
        }

        // Clear stale shade flag once real tracked-app events stream back in
        if (systemShadeOpen && eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            systemShadeOpen = false
        }

        if (activeTrackedPlatform != platform) {
            cancelDwellTimer()
            reelTracker.onViewerClosed()
            youtubeTracker.onViewerClosed()
            activeTrackedPlatform = platform
            inReelViewerNow = false
            pendingInspectRequest = null
            lastScreenClassName = null
            youtubeClickSuppressUntilMillis = 0L
            stopActiveWindowWatchIfIdle()
        }
        activeTrackedPackage = pkg

        // Shorts are portrait-only: short-circuit before scheduling any YouTube background tree walk in landscape
        if (platform == TrackedPlatform.YOUTUBE) {
            val dm = resources.displayMetrics
            if (shouldShortCircuitYouTubeLandscape(dm.widthPixels, dm.heightPixels)) {
                cancelPendingInspect()
                cancelDwellTimer()
                if (inReelViewerNow) {
                    hideLimitReminderTracked()
                    hidePillTracked()
                    youtubeTracker.onViewerClosed()
                    inReelViewerNow = false
                } else {
                    hidePillTracked()
                }
                pendingInspectRequest = null
                youtubeEventNeedsRetry = false
                stopActiveWindowWatchIfIdle()
                return
            }
        }

        val prevReq = pendingInspectRequest
        var nextScrollIndex = if (prevReq != null && prevReq.platform == platform && prevReq.packageName == pkg) {
            prevReq.scrollIndex
        } else {
            null
        }

        // Ignore horizontal-only scrolls (e.g., 1/3 photo carousel swipes inside a reel)
        var isVerticalScroll = false
        var isVerticalPagerScroll = false
        if (eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            val hasScrollDeltas = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
            val rawDx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) event.scrollDeltaX else 0
            val rawDy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) event.scrollDeltaY else 0
            val dx = kotlin.math.abs(rawDx)
            val dy = kotlin.math.abs(rawDy)
            if (dx > 0 && dy == 0) {
                return
            }
            val evtScrollClass = event.className?.toString()?.lowercase().orEmpty()
            val isYtNonPagerScroll = platform == TrackedPlatform.YOUTUBE && (
                evtScrollClass.contains("seekbar") ||
                    evtScrollClass.contains("horizontal") ||
                    evtScrollClass.contains("comment") ||
                    evtScrollClass.contains("tab") ||
                    evtScrollClass.contains("textview") ||
                    evtScrollClass.contains("edittext") ||
                    evtScrollClass.contains("webview") ||
                    evtScrollClass.contains("listview")
                )
            val isYtExplicitPagerClass = evtScrollClass.contains("reelrecycler") || evtScrollClass.contains("viewpager")
            val hasIndexChange = event.fromIndex >= 0 && event.toIndex >= 0 && event.fromIndex != event.toIndex
            if (platform == TrackedPlatform.YOUTUBE &&
                dy == 0 &&
                !isYtExplicitPagerClass &&
                (isYtNonPagerScroll || (hasScrollDeltas && dx == 0) || (!hasScrollDeltas && !hasIndexChange))
            ) {
                isVerticalScroll = false
            } else {
                isVerticalScroll = dy > 0 || hasIndexChange
            }
            isVerticalPagerScroll = isVerticalScroll &&
                !isYtNonPagerScroll &&
                (isYtExplicitPagerClass || inReelViewerNow)
            if (platform == TrackedPlatform.YOUTUBE && isVerticalScroll && !isYtNonPagerScroll) {
                youtubeClickSuppressUntilMillis = 0L
            }
            // Capture scroll index while confirmed inside a full-screen viewer.
            // On YouTube, only accept real vertical scrolls or explicit pager classes so
            // layout passes / comments / carousels with scrollDeltaY == 0 never corrupt scrollIndex.
            // On API 26-27 (where scroll deltas are unavailable), fall back to fromIndex/toIndex changes.
            val verticalDeltaOk = if (platform == TrackedPlatform.YOUTUBE) {
                !isYtNonPagerScroll &&
                    (event.itemCount <= 0 || event.toIndex < event.itemCount) &&
                    if (hasScrollDeltas) {
                        rawDy != 0 || (rawDx == 0 && isYtExplicitPagerClass)
                    } else {
                        hasIndexChange
                    }
            } else {
                if (hasScrollDeltas) rawDy != 0 else hasIndexChange
            }
            if (inReelViewerNow && verticalDeltaOk && hasIndexChange) {
                nextScrollIndex = event.toIndex
            }
        }

        // On YouTube, tapping a channel name, avatar, or @handle inside a Short opens a
        // Channel page inside the same Activity — suppress transitional frame counts until settled
        // (cleared immediately on the next vertical swipe).
        if (platform == TrackedPlatform.YOUTUBE &&
            inReelViewerNow &&
            eventType == AccessibilityEvent.TYPE_VIEW_CLICKED
        ) {
            val clickedLabel = buildString {
                if (!event.text.isNullOrEmpty()) {
                    append(event.text.joinToString(" "))
                }
                val desc = event.contentDescription?.toString().orEmpty()
                if (desc.isNotEmpty()) {
                    if (isNotEmpty()) append(' ')
                    append(desc)
                }
            }.trim().lowercase()
            if (!isLikelyYouTubeInPlayerControl(clickedLabel)) {
                youtubeClickSuppressUntilMillis = System.currentTimeMillis() + 1500L
                cancelDwellTimer()
                nextScrollIndex = null
                clearPendingScrollIndex(platform, pkg)
            }
        }

        // Remember Fragment/Activity className from window changes so child taps inside Stories
        // (e.g. android.view.View clicks) never wipe out ReelViewerFragment / StoryViewerActivity.
        val evtClass = event.className?.toString()
        val isScreenClass = evtClass != null && isScreenLevelClass(evtClass)
        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && isScreenClass) {
            lastScreenClassName = evtClass
            if (platform == TrackedPlatform.YOUTUBE) {
                nextScrollIndex = null
            }
            if (platform == TrackedPlatform.INSTAGRAM && ReelDetector.isInstagramStoryClass(evtClass.lowercase())) {
                cancelPendingInspect()
                cancelDwellTimer()
                hidePillTracked()
                reelTracker.onViewerClosed()
                inReelViewerNow = false
                pendingInspectRequest = null
                stopActiveWindowWatchIfIdle()
                return
            }
        }
        val effectiveClass = if (isScreenClass) evtClass else lastScreenClassName

        // Publish one immutable snapshot so inspectExecutor can never read a torn tuple across app switches
        pendingInspectRequest = InspectRequest(
            platform = platform,
            packageName = pkg,
            className = effectiveClass,
            scrollIndex = nextScrollIndex
        )
        if (platform == TrackedPlatform.YOUTUBE) {
            if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || isVerticalPagerScroll) {
                cancelYouTubeRetry()
                youtubeRetryCount = 0
                youtubeEventNeedsRetry = shouldRetryYouTubeEntry(
                    eventType = eventType,
                    isVerticalPagerScroll = isVerticalPagerScroll
                )
            } else if (eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
                (eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED && !isVerticalPagerScroll)
            ) {
                cancelYouTubeRetry()
                youtubeRetryCount = 0
                youtubeEventNeedsRetry = false
            }
        }
        val delayMs = computeInspectDelayMs(
            eventType = eventType,
            isVerticalScroll = isVerticalScroll,
            inReelViewerNow = inReelViewerNow,
            platform = platform
        )
        scheduleBackgroundInspect(delayMs)
    }

    private fun isScreenLevelClass(cls: String): Boolean {
        val lower = cls.lowercase()
        if (lower.startsWith("android.widget.") || lower.startsWith("android.view.")) return false
        return lower.contains("activity") ||
            lower.contains("fragment") ||
            lower.contains("modal") ||
            lower.startsWith("com.instagram.")
    }

    private fun isLikelySettingsOrInstaller(pkg: String): Boolean =
        BlockEvaluator.isSettingsOrInstallerPackage(pkg)

    private fun submitShadeVerify() {
        inspectExecutor.execute {
            val root = try { rootInActiveWindow } catch (_: Exception) { null }
            val topPkg = try {
                root?.packageName?.toString()
            } catch (_: Exception) {
                null
            } finally {
                ReelDetector.recycleIfNeeded(root)
            }
            if (topPkg == SYSTEM_UI_PACKAGE) {
                mainHandler.post {
                    systemShadeOpen = true
                    hideLimitReminderTracked()
                    hidePillTracked()
                    cancelDwellTimer()
                }
            }
        }
    }

    private fun submitSettingsGuardCheck(pkg: String, eventClassName: String = "") {
        inspectExecutor.execute {
            val root = try { rootInActiveWindow } catch (_: Exception) { null }
            try {
                val topPkg = try { root?.packageName?.toString() } catch (_: Exception) { null }
                // Verify the active top window really is the Settings/Installer screen (never act on a background event)
                if (topPkg != null && !BlockEvaluator.isSettingsOrInstallerPackage(topPkg)) return@execute
                val targetPkg = topPkg ?: pkg
                val trustedClass = if (topPkg == null || topPkg == pkg) eventClassName else ""
                val viewIds = ArrayList<String>(32)
                val text = collectLimitedText(root, viewIds)
                if (BlockEvaluator.isProtectedSettingsScreen(
                        packageName = targetPkg,
                        screenTextJoined = text,
                        viewIds = viewIds,
                        screenClassName = trustedClass
                    )
                ) {
                    mainHandler.post {
                        val now = System.currentTimeMillis()
                        if (now - lastEnforceActionMillis > 900L) {
                            lastEnforceActionMillis = now
                            performGlobalAction(GLOBAL_ACTION_BACK)
                        }
                    }
                }
            } finally {
                ReelDetector.recycleIfNeeded(root)
            }
        }
    }

    private fun applyBlockDecision(pkg: String, decision: com.brainguard.app.data.BlockDecision, nowMillis: Long) {
        val useExitOnly = !decision.isStrictActive && settings.blockStyle == BlockStyle.EXIT_ONLY
        if (!useExitOnly) {
            showBlockShieldTracked(pkg, decision, settings.cooldownSeconds)
        } else if (nowMillis - lastEnforceActionMillis > 500L) {
            lastEnforceActionMillis = nowMillis
            if (decision.isFullApp) {
                performGlobalAction(GLOBAL_ACTION_HOME)
            } else {
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
        }
    }

    private fun triggerInstantFocusStrictRelockCheck() {
        try {
            inspectExecutor.execute {
                val root = try { rootInActiveWindow } catch (_: Exception) { null }
                val topPkg = try {
                    root?.packageName?.toString()
                } catch (_: Exception) {
                    null
                } finally {
                    ReelDetector.recycleIfNeeded(root)
                }
                if (topPkg.isNullOrBlank() || topPkg == packageName || topPkg == SYSTEM_UI_PACKAGE) {
                    return@execute
                }
                val now = System.currentTimeMillis()
                val elapsed = SystemClock.elapsedRealtime()
                val bootCount = currentBootCount()
                val inShortForm = topPkg == activeTrackedPackage && inReelViewerNow
                val decision = BlockEvaluator.evaluate(
                    packageName = topPkg,
                    inShortFormPlayer = inShortForm,
                    settings = settings,
                    rules = rules,
                    blockedApps = blockedApps,
                    todayReels = todayReels.get(),
                    nowMillis = now,
                    elapsedRealtimeMillis = elapsed,
                    bootCount = bootCount,
                    focusStrictBlocking = focusStrictBlocking,
                    focusStrictUnlockAtMillis = focusStrictUnlockAtMillis
                )
                if (decision.blocked) {
                    mainHandler.post {
                        if (!focusStrictBlocking || BrainGuardApp.isMainActivityResumed) return@post
                        cancelPendingInspect()
                        cancelDwellTimer()
                        hideLimitReminderTracked()
                        hidePillTracked()
                        inReelViewerNow = false
                        pendingInspectRequest = null
                        applyBlockDecision(topPkg, decision, System.currentTimeMillis())
                    }
                }
            }
        } catch (_: Exception) {
            // Executor may be shutting down in onDestroy
        }
    }

    private fun scheduleBackgroundInspect(delayMs: Long) {
        if (delayMs == 0L) {
            inspectRunnable?.let { mainHandler.removeCallbacks(it) }
            inspectRunnable = null
            scheduledInspectTargetUptime = Long.MAX_VALUE
            dispatchBackgroundInspect()
            return
        }
        val targetUptime = SystemClock.uptimeMillis() + delayMs
        // True throttle: keep an already-queued inspect unless a higher-priority event wants it sooner
        if (inspectRunnable != null && targetUptime >= scheduledInspectTargetUptime) return
        inspectRunnable?.let { mainHandler.removeCallbacks(it) }
        scheduledInspectTargetUptime = targetUptime
        val r = Runnable {
            inspectRunnable = null
            scheduledInspectTargetUptime = Long.MAX_VALUE
            dispatchBackgroundInspect()
        }
        inspectRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun dispatchBackgroundInspect() {
        if (!inspectInFlight.compareAndSet(false, true)) {
            // Worker is busy right now — coalesce into a single follow-up pass as soon as it finishes!
            inspectDirty.set(true)
            return
        }
        inspectExecutor.execute {
            try {
                do {
                    inspectDirty.set(false)
                    runTreeInspectOffMain()
                } while (inspectDirty.get())
            } finally {
                inspectInFlight.set(false)
            }
        }
    }

    private fun runTreeInspectOffMain() {
        val request = pendingInspectRequest ?: return
        val platform = request.platform
        val pkg = request.packageName
        val clsName = request.className
        val scrollIdxSnap = request.scrollIndex
        if (BrainGuardApp.isMainActivityResumed) {
            mainHandler.post {
                hidePillTracked()
                hideLimitReminderTracked()
                inReelViewerNow = false
                clearPendingScrollIndex(platform, pkg)
                stopActiveWindowWatchIfIdle()
            }
            return
        }

        val dm = resources.displayMetrics
        var screenHeightPx = dm.heightPixels
        var screenWidthPx = dm.widthPixels
        if (platform == TrackedPlatform.YOUTUBE && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val wm = getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager
            val bounds = wm?.currentWindowMetrics?.bounds
            if (bounds != null && bounds.height() > 0 && bounds.width() > 0) {
                screenHeightPx = bounds.height()
                screenWidthPx = bounds.width()
            }
        }
        if (platform == TrackedPlatform.YOUTUBE && shouldShortCircuitYouTubeLandscape(screenWidthPx, screenHeightPx)) {
            mainHandler.post {
                if (activeTrackedPackage == pkg) {
                    hidePillTracked()
                    hideLimitReminderTracked()
                    youtubeTracker.onViewerClosed()
                    inReelViewerNow = false
                    clearPendingScrollIndex(platform, pkg)
                    stopActiveWindowWatchIfIdle()
                }
            }
            return
        }

        val root = try { rootInActiveWindow } catch (_: Exception) { null }
        val snapshot: ReelSnapshot
        try {
            val activeWinPkg = try { root?.packageName?.toString() } catch (_: Exception) { null }

            if (activeWinPkg == SYSTEM_UI_PACKAGE) {
                mainHandler.post {
                    systemShadeOpen = true
                    hideLimitReminderTracked()
                    hidePillTracked()
                    inReelViewerNow = false
                    stopActiveWindowWatchIfIdle()
                }
                return
            }
            if (activeWinPkg == packageName) {
                return
            }
            if (activeWinPkg != null && activeWinPkg !in platform.packageNames) {
                mainHandler.post {
                    if (activeTrackedPackage == pkg) {
                        hidePillTracked()
                        hideLimitReminderTracked()
                        reelTracker.onViewerClosed()
                        youtubeTracker.onViewerClosed()
                        inReelViewerNow = false
                        clearPendingScrollIndex(platform, pkg)
                        stopActiveWindowWatchIfIdle()
                    }
                }
                return
            }

            snapshot = ReelDetector.inspect(
                platform = platform,
                root = root,
                className = clsName,
                screenHeightPx = screenHeightPx,
                screenWidthPx = screenWidthPx,
                packageName = pkg
            )
        } finally {
            ReelDetector.recycleIfNeeded(root)
        }
        val now = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        val bootCount = currentBootCount()

        mainHandler.post {
            onInspectResult(platform, pkg, snapshot, scrollIdxSnap, now, elapsed, bootCount)
        }
    }

    private fun onInspectResult(
        platform: TrackedPlatform,
        pkg: String,
        snapshot: ReelSnapshot,
        scrollIdxSnap: Int?,
        now: Long,
        elapsedMillis: Long,
        bootCount: Int
    ) {
        if (BrainGuardApp.isMainActivityResumed) {
            hidePillTracked()
            hideLimitReminderTracked()
            inReelViewerNow = false
            clearPendingScrollIndex(platform, pkg)
            stopActiveWindowWatchIfIdle()
            return
        }
        if (systemShadeOpen) {
            systemShadeOpen = false
        }
        if (ensureCurrentDay(LocalDate.now().toEpochDay())) {
            hidePillTracked()
            hideLimitReminderTracked()
            stopActiveWindowWatchIfIdle()
            return
        }

        // Check Reels-only blocking (Strict Mode, Focus Strict Mode, 1-hour quick Reels lock, Sleep Window, Schedules)
        val decision = BlockEvaluator.evaluate(
            packageName = pkg,
            inShortFormPlayer = snapshot.inViewer,
            settings = settings,
            rules = rules,
            blockedApps = blockedApps,
            todayReels = todayReels.get(),
            nowMillis = now,
            elapsedRealtimeMillis = elapsedMillis,
            bootCount = bootCount,
            focusStrictBlocking = focusStrictBlocking,
            focusStrictUnlockAtMillis = focusStrictUnlockAtMillis
        )
        if (decision.blocked) {
            if (!decision.isFullApp && isLeaveGraceActive(pkg, now)) {
                // Still backing out of Reels after tapping "Quit Reels" — suppress flicker & stray counts
                cancelDwellTimer()
                hidePillTracked()
                inReelViewerNow = false
                clearPendingScrollIndex(platform, pkg)
                stopActiveWindowWatchIfIdle()
                return
            }
            cancelPendingInspect()
            cancelDwellTimer()
            hideLimitReminderTracked()
            hidePillTracked()
            inReelViewerNow = false
            pendingInspectRequest = null
            applyBlockDecision(pkg, decision, now)
            return
        }

        if (lastBlockedPackage == pkg) {
            hideBlockShieldTracked()
        }

        if (!snapshot.inViewer) {
            if (pkg == lastClosedBlockedPkg && !lastClosedWasFullApp) {
                lastClosedBlockedPkg = ""
            }
            cancelDwellTimer()
            hidePillTracked()
            trackerFor(platform).onViewerClosed()
            inReelViewerNow = false
            clearPendingScrollIndex(platform, pkg)
            stopActiveWindowWatchIfIdle()
            if (platform == TrackedPlatform.YOUTUBE && youtubeEventNeedsRetry) {
                scheduleYouTubeRetry()
            }
            return
        }

        inReelViewerNow = true
        scheduleActiveWindowWatch()
        if (snapshot.isExcludedItem) {
            clearPendingScrollIndex(platform, pkg)
        }

        if (platform == TrackedPlatform.YOUTUBE && now < youtubeClickSuppressUntilMillis) {
            cancelDwellTimer()
            if (!settings.isPillHidden(now)) {
                showOrUpdatePillTracked(
                    count = todayReels.get(),
                    dailyLimit = settings.dailyLimit,
                    size = settings.counterSize,
                    savedX = settings.overlayX,
                    savedY = settings.overlayY,
                    savedXRatio = settings.overlayXRatio,
                    savedYRatio = settings.overlayYRatio
                )
            }
            return
        }

        // Always evaluate & count reels even when the pill is hidden!
        val increment = trackerFor(platform).onSnapshot(
            platformKey = platform.key,
            snapshot = snapshot,
            scrollPagerIndex = if (snapshot.isExcludedItem) null else scrollIdxSnap,
            nowMillis = now
        )
        if (increment > 0) {
            recordNewReels(platform, increment)
        } else if (!settings.isPillHidden(now)) {
            showOrUpdatePillTracked(
                count = todayReels.get(),
                dailyLimit = settings.dailyLimit,
                size = settings.counterSize,
                savedX = settings.overlayX,
                savedY = settings.overlayY,
                savedXRatio = settings.overlayXRatio,
                savedYRatio = settings.overlayYRatio
            )
        } else {
            hidePillTracked()
        }

        if (platform == TrackedPlatform.YOUTUBE) {
            val ytNeedsMore = !snapshot.isSettled ||
                (snapshot.tokens.isEmpty() && snapshot.pagerIndex == null && scrollIdxSnap == null)
            if (ytNeedsMore) {
                scheduleYouTubeRetry()
            } else {
                cancelYouTubeRetry()
                youtubeRetryCount = 0
                youtubeEventNeedsRetry = false
            }
        }

        if (snapshot.isSettled && !snapshot.isExcludedItem) {
            scheduleDwellCommit()
        } else {
            // Mid-swipe or excluded item (ad / follow suggestions): do NOT fire dwell timer!
            cancelDwellTimer()
        }
    }

    private fun scheduleYouTubeRetry() {
        if (youtubeRetryCount >= 2) {
            youtubeEventNeedsRetry = false
            return
        }
        if (youtubeRetryRunnable != null) return
        val delayMs = if (youtubeRetryCount == 0) 180L else 380L
        youtubeRetryCount++
        val r = Runnable {
            youtubeRetryRunnable = null
            if (activeTrackedPlatform == TrackedPlatform.YOUTUBE &&
                !systemShadeOpen &&
                (youtubeEventNeedsRetry || inReelViewerNow)
            ) {
                dispatchBackgroundInspect()
            }
        }
        youtubeRetryRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun cancelYouTubeRetry() {
        youtubeRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        youtubeRetryRunnable = null
    }

    private fun cancelPendingInspect() {
        inspectRunnable?.let { mainHandler.removeCallbacks(it) }
        inspectRunnable = null
        scheduledInspectTargetUptime = Long.MAX_VALUE
        cancelYouTubeRetry()
        inspectDirty.set(false)
    }

    private fun trackerFor(platform: TrackedPlatform): ReelViewTracker =
        if (platform == TrackedPlatform.YOUTUBE) youtubeTracker else reelTracker

    private fun scheduleDwellCommit() {
        dwellRunnable?.let { mainHandler.removeCallbacks(it) }
        val activePlatform = activeTrackedPlatform ?: return
        val delayMs = if (activePlatform == TrackedPlatform.YOUTUBE) 280L else 140L
        val r = Runnable {
            dwellRunnable = null
            if (systemShadeOpen) return@Runnable
            if (ensureCurrentDay(LocalDate.now().toEpochDay())) return@Runnable
            val currentPlatform = activeTrackedPlatform ?: return@Runnable
            if (currentPlatform != activePlatform) return@Runnable
            val now = System.currentTimeMillis()
            val committedPlatformKey = trackerFor(currentPlatform).onDwellTick(now)
            if (committedPlatformKey != null) {
                TrackedPlatform.fromKey(committedPlatformKey)?.let { p ->
                    recordNewReels(p, 1)
                }
            }
        }
        dwellRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun cancelDwellTimer() {
        dwellRunnable?.let { mainHandler.removeCallbacks(it) }
        dwellRunnable = null
    }

    private fun recordNewReels(platform: TrackedPlatform, delta: Int) {
        if (delta <= 0) return
        val epoch = LocalDate.now().toEpochDay()
        ensureCurrentDay(epoch)
        val newTotal = todayReels.addAndGet(delta)
        val prevTotal = newTotal - delta

        val now = System.currentTimeMillis()
        val limit = settings.dailyLimit.coerceAtLeast(1)
        val justCrossedLimit = prevTotal < limit && newTotal >= limit
        val reminderEnabled = isDailyLimitReminderEnabled(rules)

        if (reminderEnabled && justCrossedLimit && limitReminderShownForLimit != limit && !systemShadeOpen) {
            limitReminderShownForLimit = limit
            showDailyLimitReminderTracked(
                count = newTotal,
                dailyLimit = limit,
                size = settings.counterSize,
                savedX = settings.overlayX,
                savedY = settings.overlayY,
                showPillAfter = !settings.isPillHidden(now),
                savedXRatio = settings.overlayXRatio,
                savedYRatio = settings.overlayYRatio
            )
        } else if (!settings.isPillHidden(now) && !systemShadeOpen) {
            showOrUpdatePillTracked(
                count = newTotal,
                dailyLimit = limit,
                size = settings.counterSize,
                savedX = settings.overlayX,
                savedY = settings.overlayY,
                savedXRatio = settings.overlayXRatio,
                savedYRatio = settings.overlayYRatio
            )
        }

        val app = application as BrainGuardApp
        val limitSnap = settings.dailyLimit
        inFlightDbWrites.incrementAndGet()
        serviceScope.launch {
            var committedTotal: Int? = null
            try {
                committedTotal = app.dao.incrementDayAndPlatform(
                    epochDay = epoch,
                    platformKey = platform.key,
                    delta = delta,
                    dailyLimitSnapshot = limitSnap
                )
                runCatching { BrainGuardWidget.refreshAll(applicationContext) }
            } finally {
                val finalTotal = committedTotal
                mainHandler.post {
                    if (inFlightDbWrites.decrementAndGet() == 0 &&
                        finalTotal != null &&
                        epoch == currentEpochDay &&
                        epoch == LocalDate.now().toEpochDay()
                    ) {
                        todayReels.set(finalTotal)
                    }
                }
            }
        }
    }

    private fun showOrUpdatePillTracked(
        count: Int,
        dailyLimit: Int,
        size: com.brainguard.app.data.CounterSize,
        savedX: Int,
        savedY: Int,
        savedXRatio: Float?,
        savedYRatio: Float?
    ) {
        if (!::overlayController.isInitialized) return
        pillVisible = true
        overlayController.showOrUpdatePill(
            count = count,
            dailyLimit = dailyLimit,
            size = size,
            savedX = savedX,
            savedY = savedY,
            savedXRatio = savedXRatio,
            savedYRatio = savedYRatio
        )
        scheduleActiveWindowWatch()
    }

    private fun hidePillTracked() {
        pillVisible = false
        if (::overlayController.isInitialized) {
            overlayController.hidePill()
        }
        stopActiveWindowWatchIfIdle()
    }

    private fun showDailyLimitReminderTracked(
        count: Int,
        dailyLimit: Int,
        size: com.brainguard.app.data.CounterSize,
        savedX: Int,
        savedY: Int,
        showPillAfter: Boolean,
        savedXRatio: Float?,
        savedYRatio: Float?
    ) {
        if (!::overlayController.isInitialized) return
        reminderVisible = true
        if (showPillAfter) pillVisible = true
        overlayController.showDailyLimitReminder(
            count = count,
            dailyLimit = dailyLimit,
            size = size,
            savedX = savedX,
            savedY = savedY,
            showPillAfter = showPillAfter,
            savedXRatio = savedXRatio,
            savedYRatio = savedYRatio
        )
        scheduleActiveWindowWatch()
    }

    private fun hideLimitReminderTracked() {
        reminderVisible = false
        if (::overlayController.isInitialized) {
            overlayController.hideLimitReminder()
        }
        stopActiveWindowWatchIfIdle()
    }

    private fun showBlockShieldTracked(
        pkg: String,
        decision: com.brainguard.app.data.BlockDecision,
        cooldownSeconds: Int
    ) {
        if (!::overlayController.isInitialized) return
        lastBlockedPackage = pkg
        overlayController.showBlockShield(decision, cooldownSeconds)
        scheduleActiveWindowWatch()
    }

    private fun hideBlockShieldTracked() {
        lastBlockedPackage = ""
        if (::overlayController.isInitialized) {
            overlayController.hideBlockShield()
        }
        stopActiveWindowWatchIfIdle()
    }

    private fun isScreenInteractive(): Boolean {
        val pm = powerManager ?: (getSystemService(Context.POWER_SERVICE) as? PowerManager).also { powerManager = it }
        return pm?.isInteractive == true
    }

    private fun hasVisibleOverlayOrViewer(): Boolean {
        val blockedPkg = lastBlockedPackage
        val shieldShowing = blockedPkg.isNotEmpty() &&
            ::overlayController.isInitialized &&
            overlayController.isShieldShowingFor(blockedPkg)
        return inReelViewerNow || pillVisible || reminderVisible || shieldShowing
    }

    private fun scheduleActiveWindowWatch() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { scheduleActiveWindowWatch() }
            return
        }
        if (!hasVisibleOverlayOrViewer() || !isScreenInteractive()) {
            cancelActiveWindowWatch()
            return
        }
        if (activeWindowWatchRunnable != null) return
        val r = Runnable {
            activeWindowWatchRunnable = null
            if (!hasVisibleOverlayOrViewer() || !isScreenInteractive()) return@Runnable
            runActiveWindowCheckOffMain()
        }
        activeWindowWatchRunnable = r
        mainHandler.postDelayed(r, ACTIVE_WINDOW_WATCH_INTERVAL_MS)
    }

    private fun stopActiveWindowWatchIfIdle() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { stopActiveWindowWatchIfIdle() }
            return
        }
        if (!hasVisibleOverlayOrViewer()) {
            cancelActiveWindowWatch()
        }
    }

    private fun cancelActiveWindowWatch() {
        activeWindowWatchRunnable?.let { mainHandler.removeCallbacks(it) }
        activeWindowWatchRunnable = null
    }

    private fun runActiveWindowCheckOffMain() {
        if (!activeWindowCheckInFlight.compareAndSet(false, true)) {
            scheduleActiveWindowWatch()
            return
        }
        try {
            inspectExecutor.execute {
                val activeWinPkg = try {
                    val root = try { rootInActiveWindow } catch (_: Exception) { null }
                    try {
                        root?.packageName?.toString()
                    } catch (_: Exception) {
                        null
                    } finally {
                        ReelDetector.recycleIfNeeded(root)
                    }
                } finally {
                    activeWindowCheckInFlight.set(false)
                }
                mainHandler.post {
                    if (!hasVisibleOverlayOrViewer() || !isScreenInteractive()) {
                        cancelActiveWindowWatch()
                        return@post
                    }
                    when (
                        classifyActiveWindow(
                            activeWindowPackage = activeWinPkg,
                            ownPackageName = packageName,
                            isMainActivityResumed = BrainGuardApp.isMainActivityResumed,
                            lastBlockedPackage = lastBlockedPackage,
                            activeTrackedPackage = activeTrackedPackage,
                            activeTrackedPlatform = activeTrackedPlatform
                        )
                    ) {
                        ActiveWindowWatchAction.KEEP -> scheduleActiveWindowWatch()
                        ActiveWindowWatchAction.HIDE_FOR_SHADE -> {
                            systemShadeOpen = true
                            hideLimitReminderTracked()
                            hidePillTracked()
                            cancelDwellTimer()
                            scheduleActiveWindowWatch()
                        }
                        ActiveWindowWatchAction.DISMISS_ALL -> {
                            reelTracker.onViewerClosed()
                            youtubeTracker.onViewerClosed()
                            lastScreenClassName = null
                            dismissOverlaysNow()
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Executor may be shutting down in onDestroy
            activeWindowCheckInFlight.set(false)
        }
    }

    private fun updateServicePackageScope(
        nowMillis: Long = System.currentTimeMillis(),
        elapsedMillis: Long = SystemClock.elapsedRealtime(),
        bootCount: Int = currentBootCount()
    ) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { updateServicePackageScope() }
            return
        }
        val currentSettings = settings
        val strictRemaining = currentSettings.strictLockRemainingMillis(nowMillis, elapsedMillis, bootCount)
        val reelsRemaining = currentSettings.reelsLockRemainingMillis(nowMillis, elapsedMillis, bootCount)
        val lockActive = strictRemaining > 0L || reelsRemaining > 0L || focusStrictSessionLocked
        if (lockActive) {
            val nextExpiryMs = when {
                strictRemaining > 0L && reelsRemaining > 0L -> minOf(strictRemaining, reelsRemaining)
                strictRemaining > 0L -> strictRemaining
                reelsRemaining > 0L -> reelsRemaining
                else -> null
            }
            if (nextExpiryMs != null) {
                scheduleLockExpiryRescope(nextExpiryMs)
            } else {
                cancelLockExpiryRescope()
            }
            if (cachedSettingsOrInstallerPackages == null) {
                ensureSettingsOrInstallerPackagesLoaded()
            }
        } else {
            cancelLockExpiryRescope()
        }
        val desired = buildScopedPackageNames(
            ownPackageName = packageName,
            enabledPlatforms = currentSettings.enabledPlatforms,
            blockedPackageNames = blockedPackageNames,
            lockActive = lockActive,
            settingsOrInstallerPackages = cachedSettingsOrInstallerPackages.orEmpty()
        )
        applyServicePackageScope(desired, lockActive)
    }

    @Synchronized
    private fun applyServicePackageScope(desired: Array<String>, lockActive: Boolean) {
        lastAppliedLockActive = lockActive
        if (lastAppliedPackageNames?.contentEquals(desired) == true) {
            return
        }
        val info = try {
            serviceInfo
        } catch (_: Exception) {
            null
        } ?: return
        info.packageNames = desired
        try {
            serviceInfo = info
            lastAppliedPackageNames = desired
        } catch (_: Exception) {
            // Service may be tearing down / unbinding concurrently
        }
    }

    private fun scheduleLockExpiryRescope(remainingMillis: Long) {
        cancelLockExpiryRescope()
        val delayMs = (remainingMillis + 50L).coerceAtLeast(100L)
        val r = Runnable {
            lockExpiryRescopeRunnable = null
            updateServicePackageScope()
        }
        lockExpiryRescopeRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun cancelLockExpiryRescope() {
        lockExpiryRescopeRunnable?.let { mainHandler.removeCallbacks(it) }
        lockExpiryRescopeRunnable = null
    }

    private fun ensureSettingsOrInstallerPackagesLoaded() {
        if (cachedSettingsOrInstallerPackages != null) return
        if (!settingsPackagesLoadInFlight.compareAndSet(false, true)) return
        serviceScope.launch {
            val discovered = try {
                queryInstalledSettingsOrInstallerPackages()
            } finally {
                settingsPackagesLoadInFlight.set(false)
            }
            cachedSettingsOrInstallerPackages = discovered
            mainHandler.post { updateServicePackageScope() }
        }
    }

    private fun queryInstalledSettingsOrInstallerPackages(): List<String> {
        val found = LinkedHashSet<String>()
        val pm = packageManager
        runCatching {
            val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(0)
            }
            for (pkgInfo in packages) {
                val name = pkgInfo.packageName ?: continue
                if (BlockEvaluator.isSettingsOrInstallerPackage(name)) {
                    found.add(name)
                }
            }
        }
        val packageUri = Uri.parse("package:$packageName")
        val intents = listOf(
            Intent(Settings.ACTION_SETTINGS),
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri),
            Intent(Intent.ACTION_DELETE, packageUri),
            Intent(Intent.ACTION_UNINSTALL_PACKAGE, packageUri)
        )
        for (intent in intents) {
            runCatching {
                val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(
                        intent,
                        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                }
                for (ri in resolved) {
                    val name = ri.activityInfo?.packageName ?: continue
                    if (BlockEvaluator.isSettingsOrInstallerPackage(name)) {
                        found.add(name)
                    }
                }
            }
        }
        return found.sorted()
    }

    private fun collectLimitedText(
        root: AccessibilityNodeInfo?,
        viewIdsOut: MutableCollection<String>? = null
    ): String {
        if (root == null) return ""
        val sb = StringBuilder()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        try {
            while (queue.isNotEmpty() && visited < SETTINGS_SCAN_MAX_NODES) {
                val node = queue.removeFirst()
                try {
                    visited++
                    if (sb.length < SETTINGS_SCAN_MAX_TEXT_CHARS) {
                        node.text?.let { sb.append(' ').append(it) }
                        node.contentDescription?.let { sb.append(' ').append(it) }
                    }
                    if (viewIdsOut != null && viewIdsOut.size < SETTINGS_SCAN_MAX_NODES) {
                        node.viewIdResourceName?.takeIf { it.isNotBlank() }?.let { viewIdsOut.add(it) }
                    }
                    val childCount = node.childCount.coerceAtMost(24)
                    for (i in 0 until childCount) {
                        node.getChild(i)?.let { queue.add(it) }
                    }
                } finally {
                    if (node !== root) ReelDetector.recycleIfNeeded(node)
                }
            }
        } finally {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                while (queue.isNotEmpty()) {
                    val n = queue.removeFirst()
                    if (n !== root) ReelDetector.recycleIfNeeded(n)
                }
            } else {
                queue.clear()
            }
        }
        return sb.toString()
    }

    override fun onInterrupt() {
        dismissOverlaysNow()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        dismissOverlaysNow()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instanceRef?.get() === this) instanceRef = null
        if (dateChangeReceiverRegistered) {
            runCatching { unregisterReceiver(dateChangeReceiver) }
            dateChangeReceiverRegistered = false
        }
        pendingLeaveBackRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingLeaveBackRunnable = null
        cancelLockExpiryRescope()
        cancelActiveWindowWatch()
        cancelPendingInspect()
        cancelDwellTimer()
        inspectExecutor.shutdownNow()
        if (::overlayController.isInitialized) overlayController.release()
        serviceScope.cancel()
    }

    companion object {
        private const val SETTINGS_SCAN_MAX_NODES = 140
        private const val SETTINGS_SCAN_MAX_TEXT_CHARS = 3200
        internal const val SYSTEM_UI_PACKAGE = "com.android.systemui"
        internal const val ACTIVE_WINDOW_WATCH_INTERVAL_MS = 750L
        internal const val IDLE_CONTENT_CHANGE_DEBOUNCE_MS = 250L

        internal enum class ActiveWindowWatchAction {
            KEEP,
            HIDE_FOR_SHADE,
            DISMISS_ALL
        }

        internal fun buildScopedPackageNames(
            ownPackageName: String,
            enabledPlatforms: Set<String>,
            blockedPackageNames: Array<String>,
            lockActive: Boolean,
            settingsOrInstallerPackages: Collection<String>
        ): Array<String> {
            val result = LinkedHashSet<String>()
            if (ownPackageName.isNotBlank()) {
                result.add(ownPackageName)
            }
            result.add(SYSTEM_UI_PACKAGE)
            val entries = TrackedPlatform.entries
            for (i in entries.indices) {
                val platform = entries[i]
                if (platform.key in enabledPlatforms) {
                    for (pkg in platform.packageNames) {
                        if (pkg.isNotBlank()) result.add(pkg)
                    }
                }
            }
            for (pkg in blockedPackageNames) {
                if (pkg.isNotBlank()) result.add(pkg)
            }
            if (lockActive) {
                for (pkg in settingsOrInstallerPackages) {
                    if (pkg.isNotBlank()) result.add(pkg)
                }
            }
            // Trap #1: never pass null or empty array to AccessibilityServiceInfo.packageNames.
            if (result.isEmpty()) {
                result.add(ownPackageName.ifBlank { SYSTEM_UI_PACKAGE })
            }
            return result.toTypedArray().also { it.sort() }
        }

        internal fun classifyActiveWindow(
            activeWindowPackage: String?,
            ownPackageName: String,
            isMainActivityResumed: Boolean,
            lastBlockedPackage: String,
            activeTrackedPackage: String?,
            activeTrackedPlatform: TrackedPlatform?
        ): ActiveWindowWatchAction {
            if (activeWindowPackage == null) return ActiveWindowWatchAction.KEEP
            if (activeWindowPackage == ownPackageName) {
                return if (isMainActivityResumed) {
                    ActiveWindowWatchAction.DISMISS_ALL
                } else {
                    ActiveWindowWatchAction.KEEP
                }
            }
            if (activeWindowPackage == SYSTEM_UI_PACKAGE) {
                return ActiveWindowWatchAction.HIDE_FOR_SHADE
            }
            if (lastBlockedPackage.isNotEmpty() && activeWindowPackage == lastBlockedPackage) {
                return ActiveWindowWatchAction.KEEP
            }
            if (activeTrackedPackage != null && activeWindowPackage == activeTrackedPackage) {
                return ActiveWindowWatchAction.KEEP
            }
            if (activeTrackedPlatform != null && activeWindowPackage in activeTrackedPlatform.packageNames) {
                return ActiveWindowWatchAction.KEEP
            }
            return ActiveWindowWatchAction.DISMISS_ALL
        }

        @Volatile
        private var instanceRef: WeakReference<BrainGuardAccessibilityService>? = null

        fun dismissOverlays() {
            instanceRef?.get()?.dismissOverlaysNow()
        }

        internal fun shouldAcceptObservedDayCount(
            emittedEpoch: Long,
            activeEpoch: Long,
            systemTodayEpoch: Long,
            inFlightWrites: Int
        ): Boolean = emittedEpoch == activeEpoch &&
            emittedEpoch == systemTodayEpoch &&
            inFlightWrites == 0

        internal fun isDailyLimitReminderEnabled(rules: List<BlockRuleEntity>): Boolean {
            val reelCapRules = rules.filter { it.type == RuleType.REEL_CAP }
            if (reelCapRules.isEmpty()) return true
            return reelCapRules.any { it.enabled }
        }

        internal fun shouldSkipScrollOrClickEvent(
            packageName: CharSequence,
            enabledPlatforms: Set<String>
        ): Boolean = !isEnabledTrackedPlatformPackage(packageName, enabledPlatforms)

        internal fun shouldShortCircuitYouTubeLandscape(
            screenWidthPx: Int,
            screenHeightPx: Int
        ): Boolean = screenWidthPx > 0 && screenHeightPx > 0 && screenWidthPx > screenHeightPx

        internal fun shouldRetryYouTubeEntry(
            eventType: Int,
            isVerticalPagerScroll: Boolean
        ): Boolean = eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || isVerticalPagerScroll

        internal fun computeInspectDelayMs(
            eventType: Int,
            isVerticalScroll: Boolean,
            inReelViewerNow: Boolean,
            platform: TrackedPlatform
        ): Long = when {
            eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> 0L
            isVerticalScroll -> 95L
            eventType == AccessibilityEvent.TYPE_VIEW_CLICKED -> 55L
            !inReelViewerNow && (platform == TrackedPlatform.YOUTUBE || platform == TrackedPlatform.INSTAGRAM) ->
                IDLE_CONTENT_CHANGE_DEBOUNCE_MS
            else -> 35L
        }

        internal fun shouldSkipContentChangedEvent(
            packageName: CharSequence,
            enabledPlatforms: Set<String>,
            blockedPackageNames: Array<String>,
            napOrReelsLockActive: Boolean
        ): Boolean {
            if (isEnabledTrackedPlatformPackage(packageName, enabledPlatforms)) return false
            for (i in blockedPackageNames.indices) {
                if (blockedPackageNames[i].contentEquals(packageName)) return false
            }
            if (napOrReelsLockActive && isSettingsOrInstallerCharSeq(packageName)) return false
            return true
        }

        internal fun isEnabledTrackedPlatformPackage(
            packageName: CharSequence,
            enabledPlatforms: Set<String>
        ): Boolean {
            val entries = TrackedPlatform.entries
            for (i in entries.indices) {
                val platform = entries[i]
                if (platform.key !in enabledPlatforms) continue
                val pkgs = platform.packageNames
                for (j in pkgs.indices) {
                    if (pkgs[j].contentEquals(packageName)) return true
                }
            }
            return false
        }

        internal fun isSettingsOrInstallerCharSeq(packageName: CharSequence): Boolean =
            charSeqContainsIgnoreCase(packageName, "packageinstaller") ||
                charSeqContainsIgnoreCase(packageName, "permissioncontroller") ||
                charSeqContainsIgnoreCase(packageName, "safecenter") ||
                charSeqContainsIgnoreCase(packageName, "securitycenter") ||
                charSeqContainsIgnoreCase(packageName, "appmanager") ||
                charSeqEqualsIgnoreCase(packageName, "com.android.settings") ||
                charSeqEqualsIgnoreCase(packageName, "com.google.android.settings") ||
                charSeqEndsWithIgnoreCase(packageName, ".settings") ||
                charSeqContainsIgnoreCase(packageName, ".settings.")

        private fun charSeqContainsIgnoreCase(haystack: CharSequence, needleLower: String): Boolean {
            val hLen = haystack.length
            val nLen = needleLower.length
            if (nLen == 0) return true
            if (nLen > hLen) return false
            outer@ for (i in 0..(hLen - nLen)) {
                for (j in 0 until nLen) {
                    if (haystack[i + j].lowercaseChar() != needleLower[j]) continue@outer
                }
                return true
            }
            return false
        }

        private fun charSeqEndsWithIgnoreCase(haystack: CharSequence, suffixLower: String): Boolean {
            val hLen = haystack.length
            val sLen = suffixLower.length
            if (sLen > hLen) return false
            val offset = hLen - sLen
            for (i in 0 until sLen) {
                if (haystack[offset + i].lowercaseChar() != suffixLower[i]) return false
            }
            return true
        }

        private fun charSeqEqualsIgnoreCase(a: CharSequence, bLower: String): Boolean {
            if (a.length != bLower.length) return false
            for (i in bLower.indices) {
                if (a[i].lowercaseChar() != bLower[i]) return false
            }
            return true
        }

        internal fun isLikelyYouTubeInPlayerControl(labelLower: String): Boolean {
            if (labelLower.isEmpty()) return false
            // Always treat channel/handle/profile clicks as leaving the Short
            if (labelLower.contains("@") ||
                labelLower.contains("go to channel") ||
                labelLower.contains("open channel") ||
                labelLower.contains("view channel") ||
                labelLower == "you" ||
                labelLower == "account" ||
                labelLower == "profile" ||
                labelLower == "home" ||
                labelLower == "subscriptions" ||
                labelLower == "library"
            ) {
                return false
            }
            return labelLower == "like" ||
                labelLower == "liked" ||
                labelLower == "unlike" ||
                labelLower.startsWith("like this") ||
                labelLower.startsWith("unlike this") ||
                labelLower == "dislike" ||
                labelLower == "disliked" ||
                labelLower.startsWith("dislike this") ||
                labelLower.startsWith("remove dislike") ||
                labelLower == "comment" ||
                labelLower == "comments" ||
                labelLower.startsWith("view comments") ||
                labelLower.startsWith("open comments") ||
                labelLower == "share" ||
                labelLower.startsWith("share this") ||
                labelLower == "remix" ||
                labelLower.startsWith("remix this") ||
                labelLower == "sound" ||
                labelLower == "original sound" ||
                labelLower.startsWith("use this sound") ||
                labelLower == "subscribe" ||
                labelLower == "subscribed" ||
                labelLower.startsWith("subscribe to ") ||
                labelLower.startsWith("subscribed to ") ||
                labelLower == "pause" ||
                labelLower == "play" ||
                labelLower == "pause video" ||
                labelLower == "play video" ||
                labelLower == "mute" ||
                labelLower == "unmute" ||
                labelLower == "captions" ||
                labelLower.startsWith("turn on captions") ||
                labelLower.startsWith("turn off captions") ||
                labelLower == "save" ||
                labelLower == "saved" ||
                labelLower == "more actions" ||
                labelLower == "search"
        }
    }
}

package com.brainguard.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.ui.theme.NothingMotion
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.brainguard.app.data.AppBucket
import com.brainguard.app.data.BlockRuleEntity
import com.brainguard.app.data.BlockedAppEntity
import com.brainguard.app.data.DailyStatEntity
import com.brainguard.app.data.GuardSettings
import com.brainguard.app.data.RuleType
import com.brainguard.app.data.StreakCalculator
import com.brainguard.app.data.StreakSnapshot
import androidx.compose.runtime.rememberUpdatedState
import com.brainguard.app.ui.components.BrainBottomNavBar
import com.brainguard.app.ui.components.MainTab
import com.brainguard.app.ui.screens.AppPickerSheet
import com.brainguard.app.ui.screens.BlocksScreen
import com.brainguard.app.ui.screens.DailyLimitSheet
import com.brainguard.app.pomodoro.PomodoroPreset
import com.brainguard.app.ui.screens.FocusDockedMiniPlayerSlot
import com.brainguard.app.ui.screens.FocusScreen
import com.brainguard.app.ui.screens.GlobalFocusOverlayHost
import com.brainguard.app.ui.screens.FocusTimersPanelController
import com.brainguard.app.ui.screens.FocusTimersSidePanel
import com.brainguard.app.ui.screens.FriendsScreen
import com.brainguard.app.ui.screens.NothingTimerEditorDialog
import com.brainguard.app.ui.screens.OnboardingScreen
import com.brainguard.app.ui.screens.ProgressScreen
import com.brainguard.app.ui.screens.RuleEditorSheet
import com.brainguard.app.ui.screens.SettingsScreen
import com.brainguard.app.ui.screens.StreakScreen
import com.brainguard.app.ui.screens.TodayScreen
import com.brainguard.app.ui.theme.BrainGuardTheme
import com.brainguard.app.util.PermissionUtils
import android.content.Intent
import android.os.SystemClock
import com.brainguard.app.data.FriendsSyncManager
import com.brainguard.app.pomodoro.PomodoroStatus
import com.brainguard.app.service.PomodoroTimerService
import com.brainguard.app.widget.BrainGuardWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val openFriendsSignal = MutableStateFlow(false)
    private val openFocusSignal = MutableStateFlow(false)
    private val focusPromptSeed = MutableStateFlow(0)
    private var skipInitialStartIncrement = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        focusPromptSeed.value = System.currentTimeMillis().toInt()
        skipInitialStartIncrement = true
        val dark = Color(0xFF000000).toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(dark),
            navigationBarStyle = SystemBarStyle.dark(dark)
        )
        if (intent?.getBooleanExtra(FriendsSyncManager.EXTRA_OPEN_FRIENDS, false) == true) {
            openFriendsSignal.value = true
        }
        if (intent?.getBooleanExtra(PomodoroTimerService.EXTRA_OPEN_FOCUS, false) == true) {
            openFocusSignal.value = true
        }
        setContent {
            val openFriends by openFriendsSignal.collectAsState()
            val openFocus by openFocusSignal.collectAsState()
            val promptSeed by focusPromptSeed.collectAsState()
            BrainGuardRoot(
                app = application as BrainGuardApp,
                openFriendsTrigger = openFriends,
                onConsumedOpenFriends = { openFriendsSignal.value = false },
                openFocusTrigger = openFocus,
                onConsumedOpenFocus = { openFocusSignal.value = false },
                focusPromptSeed = promptSeed
            )
        }
    }

    override fun onStart() {
        super.onStart()
        if (skipInitialStartIncrement) {
            skipInitialStartIncrement = false
        } else {
            focusPromptSeed.value += 1
        }
        (application as? BrainGuardApp)?.pomodoroManager?.refreshTodayFocusDay()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(FriendsSyncManager.EXTRA_OPEN_FRIENDS, false)) {
            openFriendsSignal.value = true
        }
        if (intent.getBooleanExtra(PomodoroTimerService.EXTRA_OPEN_FOCUS, false)) {
            openFocusSignal.value = true
        }
    }

    override fun onResume() {
        super.onResume()
        BrainGuardApp.isMainActivityResumed = true
        com.brainguard.app.service.BrainGuardAccessibilityService.dismissOverlays()
        (application as? BrainGuardApp)?.pomodoroManager?.refreshTodayFocusDay()
        (application as? BrainGuardApp)?.friendsSyncManager?.onAppResumed()
    }

    override fun onPause() {
        BrainGuardApp.isMainActivityResumed = false
        (application as? BrainGuardApp)?.friendsSyncManager?.onAppPaused()
        super.onPause()
    }
}

private const val NOTIF_PROMPT_PREFS = "nekonap_runtime_prompts"
private const val KEY_NOTIF_PROMPTED = "post_notifications_prompted_focus_friends"

private enum class SubScreen {
    NONE,
    STREAK,
    SETTINGS,
    DAILY_LIMIT,
    APP_PICKER
}

@Composable
private fun BrainGuardRoot(
    app: BrainGuardApp,
    openFriendsTrigger: Boolean = false,
    onConsumedOpenFriends: () -> Unit = {},
    openFocusTrigger: Boolean = false,
    onConsumedOpenFocus: () -> Unit = {},
    focusPromptSeed: Int = 0
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var today by remember { mutableStateOf(LocalDate.now()) }

    val settings by app.prefs.settingsFlow.collectAsState(initial = GuardSettings())
    val incomingFriendCount by app.friendsSyncManager.incomingRequestCount.collectAsState()
    val pomodoroActive by app.pomodoroManager.activeState.collectAsState()
    val rules by app.dao.observeRules().collectAsState(initial = emptyList())
    val allBucketedApps by app.dao.observeBlockedApps().collectAsState(initial = emptyList())

    val strictApps = remember(allBucketedApps) {
        allBucketedApps.filter { it.bucket == AppBucket.STRICT_MODE }
    }
    val sleepApps = remember(allBucketedApps) {
        allBucketedApps.filter { it.bucket == AppBucket.SLEEP_WINDOW }
    }

    var selectedTab by remember { mutableStateOf(MainTab.TODAY) }
    var subScreen by remember { mutableStateOf(SubScreen.NONE) }
    var subScreenBackStack by remember { mutableStateOf(listOf<SubScreen>()) }
    var bottomNotice by remember { mutableStateOf<String?>(null) }
    val focusPanelController = remember(scope) { FocusTimersPanelController(scope) }
    var showFocusAddDialog by remember { mutableStateOf(false) }
    var editingFocusPreset by remember { mutableStateOf<PomodoroPreset?>(null) }
    var isFocusOverlayOpen by remember { mutableStateOf(false) }
    var isTimerFullExpanded by remember { mutableStateOf(false) }
    var isMiniBarDragging by remember { mutableStateOf(false) }
    val focusPlayerProgress = remember { Animatable(0f) }
    val focusAmbientProgress = remember { Animatable(0f) }
    val focusMiniPlayerPresence = remember { Animatable(0f) }
    var expandFocusTimerTrigger by remember { mutableIntStateOf(0) }
    var collapseFocusTimerTrigger by remember { mutableIntStateOf(0) }
    var openAmbientTrigger by remember { mutableIntStateOf(0) }
    var closeAmbientTrigger by remember { mutableIntStateOf(0) }
    var isAmbientDraggingFromHome by remember { mutableStateOf(false) }
    var rootWidthPx by remember { mutableIntStateOf(0) }
    var rootHeightPx by remember { mutableIntStateOf(0) }
    val hasActiveMiniPlayer = pomodoroActive != null && pomodoroActive?.status != PomodoroStatus.COMPLETED

    LaunchedEffect(bottomNotice) {
        if (bottomNotice != null) {
            delay(4800L)
            bottomNotice = null
        }
    }

    val selectTab: (MainTab) -> Unit = remember(focusPanelController) {
        { tab ->
            focusPanelController.closeImmediate()
            selectedTab = tab
        }
    }

    LaunchedEffect(openFriendsTrigger) {
        if (openFriendsTrigger) {
            focusPanelController.closeImmediate()
            isAmbientDraggingFromHome = false
            openAmbientTrigger = 0
            closeAmbientTrigger = 0
            selectedTab = MainTab.FRIENDS
            subScreen = SubScreen.NONE
            subScreenBackStack = emptyList()
            onConsumedOpenFriends()
        }
    }

    LaunchedEffect(openFocusTrigger) {
        if (openFocusTrigger) {
            focusPanelController.closeImmediate()
            isAmbientDraggingFromHome = false
            openAmbientTrigger = 0
            closeAmbientTrigger = 0
            selectedTab = MainTab.FOCUS
            subScreen = SubScreen.NONE
            subScreenBackStack = emptyList()
            val cur = app.pomodoroManager.activeState.value
            if (cur != null && cur.status != PomodoroStatus.COMPLETED) {
                expandFocusTimerTrigger += 1
            }
            onConsumedOpenFocus()
        }
    }

    LaunchedEffect(subScreen) {
        if (subScreen != SubScreen.NONE) {
            isAmbientDraggingFromHome = false
            openAmbientTrigger = 0
            closeAmbientTrigger = 0
            focusAmbientProgress.snapTo(0f)
        }
    }

    LaunchedEffect(selectedTab, subScreen) {
        app.friendsSyncManager.setOnFriendsScreen(
            selectedTab == MainTab.FRIENDS && subScreen == SubScreen.NONE
        )
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // One-time prompt; permission state is checked directly by notification senders.
    }

    LaunchedEffect(selectedTab, settings.onboardingCompleted) {
        if (!settings.onboardingCompleted) return@LaunchedEffect
        if (selectedTab != MainTab.FOCUS && selectedTab != MainTab.FRIENDS) return@LaunchedEffect
        if (!PermissionUtils.needsNotificationPermission()) return@LaunchedEffect
        val alreadyGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (alreadyGranted) return@LaunchedEffect
        val promptPrefs = context.getSharedPreferences(NOTIF_PROMPT_PREFS, Context.MODE_PRIVATE)
        if (!promptPrefs.getBoolean(KEY_NOTIF_PROMPTED, false)) {
            promptPrefs.edit().putBoolean(KEY_NOTIF_PROMPTED, true).apply()
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    var pickerBucket by remember { mutableStateOf(AppBucket.STRICT_MODE) }
    var editingRule by remember { mutableStateOf<BlockRuleEntity?>(null) }
    var showRuleEditor by remember { mutableStateOf(false) }

    val navigateToSub: (SubScreen) -> Unit = { target ->
        if (target != subScreen) {
            focusPanelController.closeImmediate()
            isAmbientDraggingFromHome = false
            openAmbientTrigger = 0
            closeAmbientTrigger = 0
            subScreenBackStack = subScreenBackStack + subScreen
            subScreen = target
        }
    }
    val navigateBack: () -> Unit = {
        when {
            showFocusAddDialog || editingFocusPreset != null -> {
                showFocusAddDialog = false
                editingFocusPreset = null
            }
            focusPanelController.isTargetOpen -> {
                focusPanelController.close()
            }
            showRuleEditor -> {
                showRuleEditor = false
                editingRule = null
            }
            subScreen != SubScreen.NONE -> {
                subScreen = subScreenBackStack.lastOrNull() ?: SubScreen.NONE
                subScreenBackStack = subScreenBackStack.dropLast(1)
            }
            selectedTab != MainTab.TODAY -> {
                selectTab(MainTab.TODAY)
            }
        }
    }

    var accessibilityOk by remember { mutableStateOf(PermissionUtils.isAccessibilityEnabled(context)) }
    var overlayOk by remember { mutableStateOf(PermissionUtils.canDrawOverlays(context)) }
    var batteryOk by remember { mutableStateOf(PermissionUtils.isIgnoringBatteryOptimizations(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                today = LocalDate.now()
                app.pomodoroManager.refreshTodayFocusDay()
                accessibilityOk = PermissionUtils.isAccessibilityEnabled(context)
                overlayOk = PermissionUtils.canDrawOverlays(context)
                batteryOk = PermissionUtils.isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val strictModeActive = settings.isStrictLockActive()

    HistorySideEffects(
        app = app,
        today = today,
        dailyLimit = settings.dailyLimit,
        setupEpochDay = settings.setupEpochDay,
        storedBestStreak = settings.bestStreak
    )

    BrainGuardTheme {
        if (!settings.onboardingCompleted) {
            OnboardingScreen(
                accessibilityOk = accessibilityOk,
                overlayOk = overlayOk,
                batteryOk = batteryOk,
                onDone = {
                    scope.launch { app.prefs.markOnboardingCompleted() }
                }
            )
            return@BrainGuardTheme
        }

        val missingBanner = when {
            !accessibilityOk -> "Enable Accessibility to count & block Reels/apps"
            !overlayOk -> "Allow overlay permission for live pill & lock shield"
            !batteryOk -> "Allow unrestricted battery so tracking stays alive"
            else -> null
        }

        BackHandler(enabled = showRuleEditor || subScreen != SubScreen.NONE || selectedTab != MainTab.TODAY) {
            navigateBack()
        }

        val spatialInt = tween<IntOffset>(
            durationMillis = NothingMotion.EXPAND_MS,
            easing = NothingMotion.DecelEase
        )
        val effectsFloat = tween<Float>(
            durationMillis = NothingMotion.FAST_MS,
            easing = NothingMotion.StandardEase
        )
        val tabStateHolder = rememberSaveableStateHolder()

        AnimatedContent(
            targetState = subScreen,
            transitionSpec = {
                val openingSheet = targetState == SubScreen.DAILY_LIMIT || targetState == SubScreen.APP_PICKER
                val closingSheet = initialState == SubScreen.DAILY_LIMIT || initialState == SubScreen.APP_PICKER
                when {
                    targetState != SubScreen.NONE && openingSheet ->
                        (slideInVertically(spatialInt) { it / 6 } + fadeIn(effectsFloat)) togetherWith fadeOut(effectsFloat)
                    targetState == SubScreen.NONE && closingSheet ->
                        fadeIn(effectsFloat) togetherWith (slideOutVertically(spatialInt) { it / 6 } + fadeOut(effectsFloat))
                    targetState != SubScreen.NONE ->
                        (slideInHorizontally(spatialInt) { it / 5 } + fadeIn(effectsFloat)) togetherWith
                            (slideOutHorizontally(spatialInt) { -it / 10 } + fadeOut(effectsFloat))
                    else ->
                        (slideInHorizontally(spatialInt) { -it / 10 } + fadeIn(effectsFloat)) togetherWith
                            (slideOutHorizontally(spatialInt) { it / 5 } + fadeOut(effectsFloat))
                }
            },
            label = "subScreenTransition",
            modifier = Modifier.fillMaxSize()
        ) { currentSub ->
            when (currentSub) {
                SubScreen.STREAK -> StreakScreenHost(
                    app = app,
                    today = today,
                    dailyLimit = settings.dailyLimit,
                    setupEpochDay = settings.setupEpochDay,
                    storedBestStreak = settings.bestStreak,
                    onBack = navigateBack
                )

                SubScreen.SETTINGS -> {
                    val bootCount = remember(context) { com.brainguard.app.data.PreferencesStore.readBootCount(context) }
                    val elapsedNow = SystemClock.elapsedRealtime()
                    val settingsLockActive = settings.isStrictLockActive(
                        elapsedRealtimeMillis = elapsedNow,
                        bootCount = bootCount
                    ) || settings.isReelsLockActive(
                        elapsedRealtimeMillis = elapsedNow,
                        bootCount = bootCount
                    )
                    SettingsScreen(
                        settings = settings,
                        strictModeActive = settingsLockActive,
                        accessibilityOk = accessibilityOk,
                        overlayOk = overlayOk,
                        batteryOk = batteryOk,
                        onOpenDailyLimit = { navigateToSub(SubScreen.DAILY_LIMIT) },
                        onCycleCounterSize = { size -> scope.launch { app.prefs.setCounterSize(size) } },
                        onCycleBlockStyle = { style ->
                            val e = SystemClock.elapsedRealtime()
                            if (!settings.isStrictLockActive(elapsedRealtimeMillis = e, bootCount = bootCount) &&
                                !settings.isReelsLockActive(elapsedRealtimeMillis = e, bootCount = bootCount)
                            ) {
                                scope.launch { app.prefs.setBlockStyle(style) }
                            }
                        },
                        onCycleCooldown = { sec ->
                            val e = SystemClock.elapsedRealtime()
                            if (!settings.isStrictLockActive(elapsedRealtimeMillis = e, bootCount = bootCount) &&
                                !settings.isReelsLockActive(elapsedRealtimeMillis = e, bootCount = bootCount)
                            ) {
                                scope.launch { app.prefs.setCooldownSeconds(sec) }
                            }
                        },
                        onTogglePlatform = { key, enabled ->
                            // Defense-in-depth: cannot disable tracked platforms while Nap Mode blocks Reels or 1-hour Reels lock is active
                            val e = SystemClock.elapsedRealtime()
                            val strictNow = settings.isStrictLockActive(elapsedRealtimeMillis = e, bootCount = bootCount)
                            val reelsLockNow = settings.isReelsLockActive(elapsedRealtimeMillis = e, bootCount = bootCount)
                            val lockedOff = (strictNow && settings.strictLockBlockReels && !enabled) ||
                                (reelsLockNow && !enabled)
                            if (!lockedOff) {
                                scope.launch { app.prefs.togglePlatform(key, enabled) }
                            }
                        },
                        onToggleDynamicColor = {},
                        onToggleCalmerMotion = {},
                        onBack = navigateBack
                    )
                }

                SubScreen.DAILY_LIMIT -> DailyLimitSheet(
                    currentLimit = settings.dailyLimit,
                    lastChangedMillis = settings.dailyLimitLastChangedMillis,
                    strictModeActive = strictModeActive,
                    onSave = { newLimit ->
                        // Defense-in-depth: never raise limit while Strict Mode is active
                        val safeLimit = if (settings.isStrictLockActive()) {
                            minOf(newLimit, settings.dailyLimit)
                        } else newLimit
                        val nowMillis = System.currentTimeMillis()
                        scope.launch {
                            val updated = app.prefs.setDailyLimit(safeLimit, nowMillis)
                            if (updated) {
                                rules.firstOrNull { it.type == RuleType.REEL_CAP && it.label == "Daily reel limit" }
                                    ?.let { app.dao.updateRule(it.copy(reelLimit = safeLimit)) }
                                launch(Dispatchers.IO) {
                                    runCatching { BrainGuardWidget.refreshAll(app) }
                                }
                                val nextFmt = DateTimeFormatter.ofPattern("EEE, MMM d")
                                val nextDate = Instant.ofEpochMilli(nowMillis + GuardSettings.DAILY_LIMIT_COOLDOWN_MILLIS)
                                    .atZone(ZoneId.systemDefault())
                                    .format(nextFmt)
                                bottomNotice = "You can change the daily cap once per week — next change on $nextDate."
                            }
                        }
                        navigateBack()
                    },
                    onDismiss = navigateBack
                )

                SubScreen.APP_PICKER -> {
                    val currentForBucket = if (pickerBucket == AppBucket.STRICT_MODE) strictApps else sleepApps
                    val currentSet = currentForBucket.map { it.packageName }.toSet()
                    val lockedSet = if (pickerBucket == AppBucket.STRICT_MODE && strictModeActive) {
                        currentSet
                    } else {
                        emptySet()
                    }
                    AppPickerSheet(
                        bucket = pickerBucket,
                        currentlySelectedPackages = currentSet,
                        lockedPackages = lockedSet,
                        onConfirm = { chosenApps ->
                            scope.launch {
                                val chosenSet = chosenApps.map { it.packageName }.toSet()
                                // Defense-in-depth: never delete apps from STRICT_MODE while timer is active
                                val stillStrict = pickerBucket == AppBucket.STRICT_MODE && settings.isStrictLockActive()
                                val protectedPkgs = if (stillStrict) currentSet else emptySet()

                                currentForBucket
                                    .filter { it.packageName !in chosenSet && it.packageName !in protectedPkgs }
                                    .forEach { app.dao.deleteAppFromBucket(pickerBucket, it.packageName) }

                                chosenApps.forEach { info ->
                                    app.dao.upsertBlockedApp(
                                        BlockedAppEntity(
                                            packageName = info.packageName,
                                            bucket = pickerBucket,
                                            appLabel = info.label
                                        )
                                    )
                                }
                            }
                            navigateBack()
                        },
                        onBack = navigateBack
                    )
                }

                SubScreen.NONE -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { sz ->
                                if (sz.width > 0 && sz.width != rootWidthPx) rootWidthPx = sz.width
                                if (sz.height > 0 && sz.height != rootHeightPx) rootHeightPx = sz.height
                            }
                    ) {
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                fadeIn(
                                    animationSpec = tween(
                                        durationMillis = NothingMotion.CROSSFADE_MS,
                                        easing = NothingMotion.StandardEase
                                    )
                                ) togetherWith fadeOut(
                                    animationSpec = tween(
                                        durationMillis = NothingMotion.CROSSFADE_MS,
                                        easing = NothingMotion.StandardEase
                                    )
                                )
                            },
                            label = "tabTransition",
                            modifier = Modifier.fillMaxSize()
                        ) { tab ->
                            tabStateHolder.SaveableStateProvider(key = tab.name) {
                                when (tab) {
                                    MainTab.TODAY -> TodayScreenHost(
                                        app = app,
                                        today = today,
                                        dailyLimit = settings.dailyLimit,
                                        setupEpochDay = settings.setupEpochDay,
                                        storedBestStreak = settings.bestStreak,
                                        strictLockUntilMillis = settings.strictLockUntilMillis,
                                        reelsLockUntilMillis = settings.reelsLockUntilMillis,
                                        pillHidden = settings.isPillHidden(),
                                        pillHiddenUntilMillis = settings.pillHiddenUntilMillis,
                                        missingPermissionText = missingBanner,
                                        focusTimerActive = pomodoroActive != null && pomodoroActive?.status != PomodoroStatus.COMPLETED,
                                        focusStatusLabel = when (pomodoroActive?.status) {
                                            PomodoroStatus.RUNNING -> "RUNNING"
                                            PomodoroStatus.PAUSED -> "PAUSED"
                                            PomodoroStatus.RINGING -> "TIME'S UP"
                                            else -> "POMODORO"
                                        },
                                        onFixPermissions = {
                                            when {
                                                !accessibilityOk -> PermissionUtils.openAccessibilitySettings(context)
                                                !overlayOk -> PermissionUtils.openOverlaySettings(context)
                                                else -> PermissionUtils.requestIgnoreBatteryOptimizations(context)
                                            }
                                        },
                                        onTurnOnCounter = {
                                            scope.launch { app.prefs.showPillAgain() }
                                        },
                                        onOpenStreak = { navigateToSub(SubScreen.STREAK) },
                                        onOpenSettings = { navigateToSub(SubScreen.SETTINGS) },
                                        onLockReels = { selectTab(MainTab.BLOCKS) },
                                        onOpenFocus = { selectTab(MainTab.FOCUS) },
                                        onAdjustDailyLimit = { navigateToSub(SubScreen.DAILY_LIMIT) }
                                    )

                                    MainTab.PROGRESS -> ProgressScreenHost(
                                        app = app,
                                        today = today,
                                        dailyLimit = settings.dailyLimit,
                                        setupEpochDay = settings.setupEpochDay,
                                        storedBestStreak = settings.bestStreak,
                                        hasActiveMiniPlayer = hasActiveMiniPlayer,
                                        onOpenStreak = { navigateToSub(SubScreen.STREAK) }
                                    )

                                    MainTab.FOCUS -> FocusScreen(
                                        pomodoroManager = app.pomodoroManager,
                                        ambientSoundManager = app.ambientSoundManager,
                                        panelController = focusPanelController,
                                        onOpenTimersPanel = { focusPanelController.open() },
                                        focusPromptSeed = focusPromptSeed,
                                        ambientExpandProgress = focusAmbientProgress,
                                        miniPlayerPresence = focusMiniPlayerPresence,
                                        isFullScreenOverlayOpen = isFocusOverlayOpen,
                                        isFocusHome = selectedTab == MainTab.FOCUS &&
                                            subScreen == SubScreen.NONE &&
                                            !showRuleEditor &&
                                            !showFocusAddDialog &&
                                            editingFocusPreset == null &&
                                            !focusPanelController.isTargetOpen &&
                                            !isTimerFullExpanded &&
                                            !isMiniBarDragging,
                                        onExpandTimer = { expandFocusTimerTrigger += 1 },
                                        onOpenAmbientSounds = { openAmbientTrigger += 1 },
                                        onCloseAmbientSounds = { closeAmbientTrigger += 1 },
                                        onAmbientDragStateChanged = { dragging -> isAmbientDraggingFromHome = dragging },
                                        onAddTimer = { showFocusAddDialog = true },
                                        onEditTimer = { preset -> editingFocusPreset = preset }
                                    )

                                    MainTab.BLOCKS -> BlocksScreen(
                                        settings = settings,
                                        rules = rules,
                                        strictApps = strictApps,
                                        sleepApps = sleepApps,
                                        todayReels = 0,
                                        onToggleRule = { rule, enabled ->
                                            if (!(settings.isStrictLockActive() && rule.enabled && !enabled)) {
                                                scope.launch { app.dao.updateRule(rule.copy(enabled = enabled)) }
                                            }
                                        },
                                        onEditRule = { rule ->
                                            if (!(settings.isStrictLockActive() && rule.enabled)) {
                                                editingRule = rule
                                                showRuleEditor = true
                                            }
                                        },
                                        onAddRule = {
                                            editingRule = null
                                            showRuleEditor = true
                                        },
                                        onToggleSleepWindow = { enabled ->
                                            scope.launch { app.prefs.setSleepWindowEnabled(enabled) }
                                        },
                                        onUpdateSleepWindow = { startMin, endMin, blockReels ->
                                            scope.launch { app.prefs.setSleepWindowTimes(startMin, endMin, blockReels) }
                                        },
                                        onToggleStrictBlockReels = { enabled ->
                                            if (!(settings.isStrictLockActive() && settings.strictLockBlockReels && !enabled)) {
                                                scope.launch { app.prefs.setStrictLockBlockReels(enabled) }
                                            }
                                        },
                                        onOpenAppPicker = { bucket ->
                                            pickerBucket = bucket
                                            navigateToSub(SubScreen.APP_PICKER)
                                        },
                                        onStartStrictLock = { mins, blockReels ->
                                            val until = System.currentTimeMillis() + mins * 60_000L
                                            scope.launch { app.prefs.startStrictLock(until, blockReels) }
                                        },
                                        hasActiveMiniPlayer = hasActiveMiniPlayer
                                    )

                                    MainTab.FRIENDS -> FriendsScreenHost(
                                        app = app,
                                        today = today,
                                        dailyLimit = settings.dailyLimit,
                                        setupEpochDay = settings.setupEpochDay,
                                        storedBestStreak = settings.bestStreak,
                                        hasActiveMiniPlayer = hasActiveMiniPlayer
                                    )
                                }
                            }
                        }

                        // Bottom-anchored dock containing compact mini-player flush above bottom navigation bar
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .zIndex(5f)
                        ) {
                            FocusDockedMiniPlayerSlot(
                                pomodoroManager = app.pomodoroManager,
                                playerExpandProgress = focusPlayerProgress,
                                miniPlayerPresence = focusMiniPlayerPresence,
                                isTimerFullExpanded = isTimerFullExpanded,
                                isDraggingFromMini = isMiniBarDragging,
                                rootHeightPx = rootHeightPx,
                                onDragStart = { isMiniBarDragging = true },
                                onDragEnd = { velocityY, _, currentProgress ->
                                    isMiniBarDragging = false
                                    val shouldExpand = when {
                                        velocityY < -500f -> true
                                        velocityY > 500f -> false
                                        else -> currentProgress >= 0.35f
                                    }
                                    if (shouldExpand) {
                                        expandFocusTimerTrigger += 1
                                    } else {
                                        collapseFocusTimerTrigger += 1
                                    }
                                },
                                onExpand = { expandFocusTimerTrigger += 1 },
                                modifier = Modifier.zIndex(0f)
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(1f)
                                    .graphicsLayer {
                                        val hideP = maxOf(focusPlayerProgress.value, focusAmbientProgress.value).coerceIn(0f, 1f)
                                        translationY = hideP * size.height
                                        alpha = (1f - hideP * 1.15f).coerceIn(0f, 1f)
                                    }
                            ) {
                                BrainBottomNavBar(
                                    selectedTab = selectedTab,
                                    onSelect = selectTab,
                                    friendsBadgeCount = incomingFriendCount,
                                    focusBadgeActive = hasActiveMiniPlayer
                                )
                            }
                        }

                        // Global Full-Screen Timer & Ambient Sounds overlay (mounts zero fillMaxSize nodes when collapsed)
                        GlobalFocusOverlayHost(
                            pomodoroManager = app.pomodoroManager,
                            ambientSoundManager = app.ambientSoundManager,
                            playerExpandProgress = focusPlayerProgress,
                            ambientExpandProgress = focusAmbientProgress,
                            miniPlayerPresence = focusMiniPlayerPresence,
                            expandTimerRequestCount = expandFocusTimerTrigger,
                            openAmbientRequestCount = openAmbientTrigger,
                            closeAmbientRequestCount = closeAmbientTrigger,
                            onConsumedExpandTimer = { expandFocusTimerTrigger = 0 },
                            onConsumedCollapseTimer = { collapseFocusTimerTrigger = 0 },
                            onConsumedOpenAmbient = { openAmbientTrigger = 0 },
                            onConsumedCloseAmbient = { closeAmbientTrigger = 0 },
                            isAmbientDraggingFromHome = isAmbientDraggingFromHome,
                            onFullScreenOverlayChanged = { isOpen -> isFocusOverlayOpen = isOpen },
                            isDraggingFromMini = isMiniBarDragging,
                            collapseTimerRequestCount = collapseFocusTimerTrigger,
                            onTimerExpandedChanged = { expanded -> isTimerFullExpanded = expanded },
                            rootWidthPx = rootWidthPx,
                            rootHeightPx = rootHeightPx,
                            modifier = Modifier.zIndex(10f)
                        )
                    }
                }
            }
        }

        // Global bottom notice banner (e.g. after updating the daily cap once-per-week rule)
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = bottomNotice != null,
                enter = slideInVertically(
                    animationSpec = tween(NothingMotion.EXPAND_MS, easing = NothingMotion.DecelEase),
                    initialOffsetY = { it / 2 }
                ) + fadeIn(tween(NothingMotion.FAST_MS)),
                exit = slideOutVertically(
                    animationSpec = tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase),
                    targetOffsetY = { it / 2 }
                ) + fadeOut(tween(NothingMotion.FAST_MS)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(
                        bottom = when {
                            subScreen != SubScreen.NONE -> 20.dp
                            hasActiveMiniPlayer -> 134.dp
                            else -> 74.dp
                        }
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(NothingColors.Surface2.copy(alpha = 0.96f))
                        .border(1.dp, NothingColors.HairlineStrong, RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = NothingColors.Yellow,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = bottomNotice ?: "",
                        fontFamily = NothingFonts.Sans,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = NothingColors.White,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        if (showRuleEditor) {
            RuleEditorSheet(
                existingRule = editingRule,
                onSave = { rule ->
                    scope.launch {
                        val lockedNow = settings.isStrictLockActive() && editingRule?.enabled == true
                        if (!lockedNow) {
                            if (rule.id == 0L) app.dao.insertRule(rule) else app.dao.updateRule(rule)
                        }
                    }
                    showRuleEditor = false
                    editingRule = null
                },
                onDelete = if (editingRule != null && !(strictModeActive && editingRule?.enabled == true)) {
                    { rule ->
                        scope.launch { app.dao.deleteRule(rule) }
                        showRuleEditor = false
                        editingRule = null
                    }
                } else null,
                onDismiss = {
                    showRuleEditor = false
                    editingRule = null
                }
            )
        }

        if (selectedTab == MainTab.FOCUS && subScreen == SubScreen.NONE && !isFocusOverlayOpen) {
            FocusTimersSidePanel(
                controller = focusPanelController,
                pomodoroManager = app.pomodoroManager,
                onAddTimer = { showFocusAddDialog = true },
                onEditTimer = { preset -> editingFocusPreset = preset }
            )
        }

        if (showFocusAddDialog) {
            NothingTimerEditorDialog(
                editingPreset = null,
                onDismiss = { showFocusAddDialog = false },
                onSave = { label, focus, brk, total, startNow ->
                    app.pomodoroManager.addPreset(
                        label = label,
                        focusMinutes = focus,
                        breakMinutes = brk,
                        totalMinutes = total,
                        startImmediately = startNow
                    )
                    showFocusAddDialog = false
                    if (startNow) {
                        focusPanelController.close()
                        expandFocusTimerTrigger += 1
                    }
                }
            )
        }

        val targetFocusEdit = editingFocusPreset
        if (targetFocusEdit != null) {
            NothingTimerEditorDialog(
                editingPreset = targetFocusEdit,
                onDismiss = { editingFocusPreset = null },
                onSave = { label, focus, brk, total, startNow ->
                    app.pomodoroManager.updatePreset(
                        presetId = targetFocusEdit.id,
                        label = label,
                        focusMinutes = focus,
                        breakMinutes = brk,
                        totalMinutes = total,
                        startImmediately = startNow
                    )
                    editingFocusPreset = null
                    if (startNow) {
                        focusPanelController.close()
                        expandFocusTimerTrigger += 1
                    }
                }
            )
        }
    }
}

private data class HistoryUiState(
    val allDays: List<DailyStatEntity>,
    val todayReels: Int,
    val streakSnapshot: StreakSnapshot
)

/**
 * Observes Room history strictly in a coroutine (no root Compose State) so reel swipes
 * never trigger root recompositions while best-streak persistence and auto-sync remain live.
 */
@Composable
private fun HistorySideEffects(
    app: BrainGuardApp,
    today: LocalDate,
    dailyLimit: Int,
    setupEpochDay: Long,
    storedBestStreak: Int
) {
    val latestSetupDay by rememberUpdatedState(setupEpochDay)
    val latestStoredBest by rememberUpdatedState(storedBestStreak)
    LaunchedEffect(app, today, dailyLimit) {
        var lastSyncedKey: Triple<Int, Int, Int>? = null
        app.dao.observeAllDays().collect { allDays ->
            val storedBest = latestStoredBest
            val setupDay = latestSetupDay
            val snap = kotlinx.coroutines.withContext(Dispatchers.Default) {
                StreakCalculator.calculate(
                    allDays = allDays,
                    currentDailyLimit = dailyLimit,
                    setupEpochDay = setupDay,
                    freezesLeft = StreakCalculator.MAX_MONTHLY_FREEZES,
                    lastRefillWeekEpochDay = StreakCalculator.monthStartOf(today).toEpochDay(),
                    storedBestStreak = storedBest,
                    today = today
                )
            }
            if (snap.bestStreak > storedBest) {
                app.prefs.updateBestStreak(snap.bestStreak)
            }
            val todayReels = allDays.firstOrNull { it.epochDay == today.toEpochDay() }?.totalReels ?: 0
            val syncKey = Triple(snap.currentStreak, todayReels, dailyLimit)
            if (syncKey != lastSyncedKey) {
                lastSyncedKey = syncKey
                app.friendsSyncManager.scheduleAutoPush()
            }
        }
    }
}

@Composable
private fun rememberScopedHistory(
    app: BrainGuardApp,
    today: LocalDate,
    dailyLimit: Int,
    setupEpochDay: Long,
    storedBestStreak: Int
): HistoryUiState {
    val allDaysFlow = remember(app) { app.dao.observeAllDays() }
    val allDays by allDaysFlow.collectAsState(initial = emptyList())
    val todayReels = remember(allDays, today) {
        allDays.firstOrNull { it.epochDay == today.toEpochDay() }?.totalReels ?: 0
    }
    val streakSnapshot = remember(allDays, dailyLimit, setupEpochDay, storedBestStreak, today) {
        StreakCalculator.calculate(
            allDays = allDays,
            currentDailyLimit = dailyLimit,
            setupEpochDay = setupEpochDay,
            freezesLeft = StreakCalculator.MAX_MONTHLY_FREEZES,
            lastRefillWeekEpochDay = StreakCalculator.monthStartOf(today).toEpochDay(),
            storedBestStreak = storedBestStreak,
            today = today
        )
    }
    return HistoryUiState(allDays, todayReels, streakSnapshot)
}

@Composable
private fun StreakScreenHost(
    app: BrainGuardApp,
    today: LocalDate,
    dailyLimit: Int,
    setupEpochDay: Long,
    storedBestStreak: Int,
    onBack: () -> Unit
) {
    val history = rememberScopedHistory(app, today, dailyLimit, setupEpochDay, storedBestStreak)
    StreakScreen(
        snapshot = history.streakSnapshot,
        dailyLimit = dailyLimit,
        onBack = onBack,
        today = today
    )
}

@Composable
private fun TodayScreenHost(
    app: BrainGuardApp,
    today: LocalDate,
    dailyLimit: Int,
    setupEpochDay: Long,
    storedBestStreak: Int,
    strictLockUntilMillis: Long,
    reelsLockUntilMillis: Long,
    pillHidden: Boolean,
    pillHiddenUntilMillis: Long,
    missingPermissionText: String?,
    focusTimerActive: Boolean,
    focusStatusLabel: String,
    onFixPermissions: () -> Unit,
    onTurnOnCounter: () -> Unit,
    onOpenStreak: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockReels: () -> Unit,
    onOpenFocus: () -> Unit,
    onAdjustDailyLimit: () -> Unit
) {
    val history = rememberScopedHistory(app, today, dailyLimit, setupEpochDay, storedBestStreak)
    val focusTodayMillis by app.pomodoroManager.todayFocusMillis.collectAsStateWithLifecycle()
    val focusActiveState by app.pomodoroManager.activeState.collectAsStateWithLifecycle()
    TodayScreen(
        todayReels = history.todayReels,
        dailyLimit = dailyLimit,
        currentStreak = history.streakSnapshot.currentStreak,
        todayFrozen = history.streakSnapshot.dayStatuses[today] == com.brainguard.app.data.StreakDayStatus.FROZEN,
        strictLockUntilMillis = strictLockUntilMillis,
        reelsLockUntilMillis = reelsLockUntilMillis,
        pillHidden = pillHidden,
        pillHiddenUntilMillis = pillHiddenUntilMillis,
        missingPermissionText = missingPermissionText,
        focusTimerActive = focusTimerActive,
        focusStatusLabel = focusStatusLabel,
        focusTodayMillis = focusTodayMillis,
        focusActiveState = focusActiveState,
        isVisible = true,
        onFixPermissions = onFixPermissions,
        onTurnOnCounter = onTurnOnCounter,
        onOpenStreak = onOpenStreak,
        onOpenSettings = onOpenSettings,
        onLockReels = onLockReels,
        onOpenFocus = onOpenFocus,
        onAdjustDailyLimit = onAdjustDailyLimit,
        onRefreshFocusDay = { app.pomodoroManager.refreshTodayFocusDay() }
    )
}

@Composable
private fun ProgressScreenHost(
    app: BrainGuardApp,
    today: LocalDate,
    dailyLimit: Int,
    setupEpochDay: Long,
    storedBestStreak: Int,
    hasActiveMiniPlayer: Boolean,
    onOpenStreak: () -> Unit
) {
    val history = rememberScopedHistory(app, today, dailyLimit, setupEpochDay, storedBestStreak)
    val todayPlatformFlow = remember(app, today) {
        app.dao.observePlatformCountsForDay(today.toEpochDay())
    }
    val todayPlatformCounts by todayPlatformFlow.collectAsState(initial = emptyList())
    ProgressScreen(
        todayReels = history.todayReels,
        dailyLimit = dailyLimit,
        allDays = history.allDays,
        todayPlatformCounts = todayPlatformCounts,
        streakSnapshot = history.streakSnapshot,
        onOpenStreak = onOpenStreak,
        today = today,
        hasActiveMiniPlayer = hasActiveMiniPlayer
    )
}

@Composable
private fun FriendsScreenHost(
    app: BrainGuardApp,
    today: LocalDate,
    dailyLimit: Int,
    setupEpochDay: Long,
    storedBestStreak: Int,
    hasActiveMiniPlayer: Boolean
) {
    val history = rememberScopedHistory(app, today, dailyLimit, setupEpochDay, storedBestStreak)
    FriendsScreen(
        app = app,
        todayReels = history.todayReels,
        dailyLimit = dailyLimit,
        currentStreak = history.streakSnapshot.currentStreak,
        allDays = history.allDays,
        today = today,
        hasActiveMiniPlayer = hasActiveMiniPlayer
    )
}

package com.brainguard.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardCommandKey
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.brainguard.app.R
import com.brainguard.app.pomodoro.AmbientCatalog
import com.brainguard.app.pomodoro.AmbientSoundItem
import com.brainguard.app.pomodoro.AmbientSoundManager
import com.brainguard.app.pomodoro.AmbientSoundState
import com.brainguard.app.pomodoro.AmbientStarterMix
import com.brainguard.app.pomodoro.PomodoroActiveState
import com.brainguard.app.pomodoro.PomodoroManager
import com.brainguard.app.pomodoro.PomodoroPhase
import com.brainguard.app.pomodoro.PomodoroPreset
import com.brainguard.app.pomodoro.PomodoroSchedule
import com.brainguard.app.pomodoro.PomodoroStatus
import com.brainguard.app.ui.components.NothingBracketBadge
import com.brainguard.app.ui.components.NothingButtonStyle
import com.brainguard.app.ui.components.NothingCard
import com.brainguard.app.ui.components.NothingKicker
import com.brainguard.app.ui.components.NothingPillButton
import com.brainguard.app.ui.components.NothingSteppedDot
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.ui.theme.NothingMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Cached top-level hero gradient brush so scrolling never reallocates shaders. */
private val HeroScrimBrush: Brush = Brush.verticalGradient(
    0.00f to Color(0x5209090B),
    0.36f to Color(0x6609090B),
    0.52f to Color(0xA6000000),
    0.67f to Color(0xD9000000),
    0.82f to Color(0xF5000000),
    0.95f to NothingColors.Black,
    1.00f to NothingColors.Black
)

/**
 * Shared controller for the draggable left-edge Timers side panel.
 * Progress lives in an [Animatable] read inside graphicsLayer only so dragging stays 120fps.
 */
@Stable
class FocusTimersPanelController(private val scope: CoroutineScope) {
    val progress = Animatable(0f)
    var panelWidthPx: Float = 900f
    var isTargetOpen by mutableStateOf(false)
        private set

    fun open() {
        isTargetOpen = true
        scope.launch {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(NothingMotion.SLIDE_MS, easing = NothingMotion.DecelEase)
            )
        }
    }

    fun close() {
        isTargetOpen = false
        scope.launch {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(NothingMotion.EXPAND_MS, easing = NothingMotion.StandardEase)
            )
        }
    }

    fun closeImmediate() {
        isTargetOpen = false
        scope.launch { progress.snapTo(0f) }
    }

    suspend fun snapTo(value: Float) {
        progress.snapTo(value.coerceIn(0f, 1f))
    }

    fun settleAfterDrag(velocityX: Float, openingGesture: Boolean) {
        val current = progress.value
        val shouldOpen = if (openingGesture) {
            velocityX > 420f || current >= 0.26f
        } else {
            !(velocityX < -420f || current <= 0.74f)
        }
        if (shouldOpen) open() else close()
    }
}

/**
 * Focus screen integrating the Moodist ambient sound catalog seamlessly with the Pomodoro timer:
 * - Zero scroll-pixel recomposition: scroll offset is read exclusively inside graphicsLayer/offset
 *   lambdas of tiny isolated leaf composables.
 * - Zero timer-tick recomposition on the catalog: clock digits tick aligned to whole seconds inside
 *   [FocusMorphingClockText] and the dial ring ticks inside [HeroMergedPomodoroDial].
 * - Supports dragging left-to-right anywhere on the screen to pull open [FocusTimersSidePanel].
 */
@Composable
fun FocusScreen(
    pomodoroManager: PomodoroManager,
    ambientSoundManager: AmbientSoundManager,
    panelController: FocusTimersPanelController,
    onOpenTimersPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val activeState by pomodoroManager.activeState.collectAsState()
    val ambientState by ambientSoundManager.state.collectAsState()

    var showMixPopover by remember { mutableStateOf(false) }
    var showActiveSoundsPopover by remember { mutableStateOf(false) }
    var showMenuPopover by remember { mutableStateOf(false) }
    var showPresetsDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showTodoDialog by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }

    val listState = rememberLazyListState()
    val currentActive = activeState
    val isPomodoroRunning = currentActive != null && currentActive.status != PomodoroStatus.COMPLETED
    val isPomodoroCompleted = currentActive?.status == PomodoroStatus.COMPLETED

    val favoriteItems = remember(ambientState.favoriteOrder) {
        ambientState.favoriteOrder.mapNotNull { AmbientCatalog.byId[it] }
    }
    val favRows = remember(favoriteItems) { favoriteItems.chunked(2) }
    val fullCategoryRows = remember {
        AmbientCatalog.categories.associate { cat -> cat.id to cat.sounds.chunked(2) }
    }
    val collapsedCategoryRows = remember {
        AmbientCatalog.categories.associate { cat -> cat.id to cat.sounds.take(DEFAULT_VISIBLE_SOUNDS).chunked(2) }
    }

    LaunchedEffect(currentActive?.status) {
        pomodoroManager.ensureServiceSynced()
    }

    val gesturesBlocked by rememberUpdatedState(
        searchExpanded ||
            showMixPopover ||
            showActiveSoundsPopover ||
            showMenuPopover ||
            showPresetsDialog ||
            showSleepTimerDialog ||
            showTodoDialog ||
            panelController.isTargetOpen
    )

    BackHandler(enabled = searchExpanded || showMixPopover || showActiveSoundsPopover || showMenuPopover || showPresetsDialog || showSleepTimerDialog || showTodoDialog) {
        when {
            showPresetsDialog || showSleepTimerDialog || showTodoDialog -> {
                showPresetsDialog = false
                showSleepTimerDialog = false
                showTodoDialog = false
            }
            searchExpanded -> {
                searchExpanded = false
                searchQuery = ""
            }
            else -> {
                showMixPopover = false
                showActiveSoundsPopover = false
                showMenuPopover = false
            }
        }
    }

    // Stable callbacks so sound cards skip recomposition when unrelated state changes
    val onToggleSound = remember(ambientSoundManager) {
        { id: String -> ambientSoundManager.toggleSound(id) }
    }
    val onToggleFav = remember(ambientSoundManager) {
        { id: String -> ambientSoundManager.toggleFavorite(id) }
    }
    val onVolumeChange = remember(ambientSoundManager) {
        { id: String, vol: Float -> ambientSoundManager.setSoundVolume(id, vol) }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(NothingColors.Black)
            .pointerInput(panelController) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (gesturesBlocked) return@awaitEachGesture
                    var totalX = 0f
                    var totalY = 0f
                    var draggingPanel = false
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (draggingPanel) {
                                val vx = velocityTracker.calculateVelocity().x
                                panelController.settleAfterDrag(velocityX = vx, openingGesture = true)
                            }
                            break
                        }
                        if (change.isConsumed && !draggingPanel) {
                            // Active slider or other horizontal control owns this touch
                            break
                        }
                        val delta = change.positionChange()
                        totalX += delta.x
                        totalY += delta.y
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        if (!draggingPanel) {
                            if (abs(totalY) > slop && abs(totalY) > abs(totalX)) {
                                // Vertical scroll belongs to LazyColumn
                                break
                            }
                            if (totalX > slop && abs(totalX) > abs(totalY) * 1.2f) {
                                draggingPanel = true
                                change.consume()
                                val width = panelController.panelWidthPx.coerceAtLeast(1f)
                                val next = (totalX / width).coerceIn(0f, 1f)
                                scope.launch { panelController.snapTo(next) }
                            }
                        } else {
                            change.consume()
                            val width = panelController.panelWidthPx.coerceAtLeast(1f)
                            val next = (totalX / width).coerceIn(0f, 1f)
                            scope.launch { panelController.snapTo(next) }
                        }
                    }
                }
            }
    ) {
        val maxWidthDp = maxWidth
        val maxHeightDp = maxHeight
        val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val topBarHeightDp = 58.dp
        val heroHeightDp = maxHeightDp * 0.75f
        val topBarCenterYDp = statusBarTopDp + 30.dp

        val maxWidthPx = with(density) { maxWidthDp.toPx() }
        val heroHeightPx = with(density) { heroHeightDp.toPx() }
        val topBarCenterYPx = with(density) { topBarCenterYDp.toPx() }
        val collapseRangePx = (heroHeightPx - with(density) { (statusBarTopDp + topBarHeightDp).toPx() })
            .coerceAtLeast(1f)
        val stickWindowPx = with(density) { 96.dp.toPx() }.coerceAtLeast(1f)

        // Read strictly inside draw/layout lambdas — NEVER inside FocusScreen's composable body
        val scrollPxProvider: () -> Float = remember(listState, heroHeightPx) {
            {
                if (listState.firstVisibleItemIndex == 0) {
                    listState.firstVisibleItemScrollOffset.toFloat()
                } else {
                    heroHeightPx
                }
            }
        }
        val collapseProgressProvider: () -> Float = remember(scrollPxProvider, collapseRangePx) {
            { (scrollPxProvider() / collapseRangePx).coerceIn(0f, 1f) }
        }
        val stickTProvider: () -> Float = remember(scrollPxProvider, heroHeightPx, topBarCenterYPx, stickWindowPx) {
            {
                val curCenterY = (heroHeightPx - scrollPxProvider()).coerceAtLeast(topBarCenterYPx)
                val distToTop = (curCenterY - topBarCenterYPx).coerceAtLeast(0f)
                (1f - distToTop / stickWindowPx).coerceIn(0f, 1f)
            }
        }

        // Hero dial deterministic geometry so the morphing clock digits stay pixel-locked
        val availForDialDp = (heroHeightDp - statusBarTopDp - topBarHeightDp - 44.dp).coerceAtLeast(260.dp)
        val dialBlockTopDp = statusBarTopDp + topBarHeightDp + ((availForDialDp - 312.dp) / 2f).coerceAtLeast(4.dp)
        val dialCenterYPx = with(density) { (dialBlockTopDp + 138.dp).toPx() }

        val heroTextTopDp = (maxHeightDp * 0.22f).coerceAtLeast(statusBarTopDp + 76.dp)
        val menuMaxHeightDp = (maxHeightDp - 326.dp).coerceAtLeast(220.dp)

        // Scrollable full Focus page: Hero -> Play anchor -> Favorites -> 8 Moodist categories (84 sounds)
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 148.dp),
            modifier = Modifier
                .fillMaxSize()
                .background(NothingColors.Black)
        ) {
            item(key = "hero", contentType = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeightDp)
                ) {
                    // Full-bleed hero image fading smoothly to pure AMOLED black at bottom (3/4 height)
                    Image(
                        painter = painterResource(id = R.drawable.focus_hero_bg),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(0.12f, 0f),
                        modifier = Modifier.fillMaxSize()
                    )
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(HeroScrimBrush)
                    )

                    when {
                        isPomodoroRunning -> {
                            HeroMergedPomodoroDial(
                                state = currentActive,
                                onPause = {
                                    performCrispHaptic(context, false)
                                    pomodoroManager.pause()
                                },
                                onResume = {
                                    performCrispHaptic(context, true)
                                    pomodoroManager.resume()
                                },
                                onSkip = {
                                    performCrispHaptic(context, false)
                                    pomodoroManager.skipSegment()
                                },
                                onReset = {
                                    performCrispHaptic(context, false)
                                    pomodoroManager.reset()
                                },
                                onStopRingAdvance = {
                                    performCrispHaptic(context, true)
                                    pomodoroManager.stopRingAndAdvance()
                                },
                                onStop = {
                                    performCrispHaptic(context, true)
                                    pomodoroManager.stopAndDismiss()
                                },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = dialBlockTopDp)
                                    .graphicsLayer {
                                        val p = collapseProgressProvider()
                                        alpha = (1f - p * 1.65f).coerceIn(0f, 1f)
                                        val s = 1f - p * 0.22f
                                        scaleX = s
                                        scaleY = s
                                    }
                            )
                        }
                        isPomodoroCompleted -> {
                            HeroMergedCompletedNotice(
                                state = currentActive,
                                onDismiss = {
                                    performCrispHaptic(context, false)
                                    pomodoroManager.stopAndDismiss()
                                },
                                onRestart = {
                                    performCrispHaptic(context, true)
                                    pomodoroManager.startPreset(
                                        PomodoroPreset(
                                            id = currentActive.presetId,
                                            label = currentActive.label,
                                            focusMinutes = currentActive.focusMinutes,
                                            breakMinutes = currentActive.breakMinutes,
                                            totalMinutes = currentActive.totalMinutes
                                        )
                                    )
                                },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = heroTextTopDp + 18.dp)
                            )
                        }
                        else -> {
                            // Idle hero headline + 84 ambient sounds badge (no logo icon, no subtitle)
                            FocusHeroIdleCopy(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .padding(top = heroTextTopDp, start = 24.dp, end = 24.dp)
                                    .graphicsLayer {
                                        alpha = (1f - collapseProgressProvider() * 1.4f).coerceIn(0f, 1f)
                                    }
                            )
                        }
                    }
                }
            }

            // Clearance under the floating Play pill at the bottom edge of the hero
            item(key = "catalog_top_spacer", contentType = "spacer") {
                Spacer(Modifier.height(34.dp))
            }

            // Dynamic Favorites section positioned at the very top right below the Play button
            if (favRows.isNotEmpty()) {
                item(key = "cat_header_favorites", contentType = "cat_header") {
                    MoodistCategoryHeader(
                        title = "Favorites",
                        icon = Icons.Rounded.Favorite,
                        stemHeight = 46.dp
                    )
                }
                items(
                    items = favRows,
                    key = { row -> "fav_row_${row.joinToString("_") { it.id }}" },
                    contentType = { "sound_row" }
                ) { rowItems ->
                    SoundCardGridRow(
                        rowItems = rowItems,
                        selectedVolumes = ambientState.selectedVolumes,
                        loadingIds = ambientState.loadingIds,
                        errorIds = ambientState.errorIds,
                        favoriteIds = ambientState.favoriteIds,
                        onToggle = onToggleSound,
                        onToggleFavorite = onToggleFav,
                        onVolumeChange = onVolumeChange
                    )
                }
                item(key = "cat_spacer_favorites", contentType = "spacer") {
                    Spacer(Modifier.height(10.dp))
                }
            }

            // Complete 8-category Moodist catalog (84 sounds)
            AmbientCatalog.categories.forEach { category ->
                item(key = "cat_header_${category.id}", contentType = "cat_header") {
                    MoodistCategoryHeader(
                        title = category.title,
                        icon = category.icon,
                        stemHeight = 48.dp
                    )
                }

                val isExpanded = expandedCategories[category.id] == true
                val hasOverflow = category.sounds.size > DEFAULT_VISIBLE_SOUNDS
                val soundRows = if (hasOverflow && !isExpanded) {
                    collapsedCategoryRows[category.id].orEmpty()
                } else {
                    fullCategoryRows[category.id].orEmpty()
                }
                val hiddenHasActive = hasOverflow && !isExpanded &&
                    category.sounds.drop(DEFAULT_VISIBLE_SOUNDS).any { it.id in ambientState.selectedVolumes }

                items(
                    items = soundRows,
                    key = { row -> "row_${category.id}_${row.joinToString("_") { it.id }}" },
                    contentType = { "sound_row" }
                ) { rowItems ->
                    SoundCardGridRow(
                        rowItems = rowItems,
                        selectedVolumes = ambientState.selectedVolumes,
                        loadingIds = ambientState.loadingIds,
                        errorIds = ambientState.errorIds,
                        favoriteIds = ambientState.favoriteIds,
                        onToggle = onToggleSound,
                        onToggleFavorite = onToggleFav,
                        onVolumeChange = onVolumeChange
                    )
                }

                if (hasOverflow) {
                    item(key = "show_more_${category.id}", contentType = "show_more") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            MoodistShowMoreButton(
                                expanded = isExpanded,
                                hasHiddenActive = hiddenHasActive,
                                onClick = { expandedCategories[category.id] = !isExpanded }
                            )
                        }
                    }
                }

                item(key = "cat_spacer_${category.id}", contentType = "spacer") {
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        // Isolated top bar chrome (backdrop, Focus heading, Stop button) — ZERO scroll recomposition
        FocusTopBarChrome(
            topBarHeightDp = topBarHeightDp,
            isPomodoroRunning = isPomodoroRunning,
            searchExpanded = searchExpanded,
            collapseProgressProvider = collapseProgressProvider,
            stickTProvider = stickTProvider,
            onStopTimer = {
                performCrispHaptic(context, strong = true)
                pomodoroManager.stopAndDismiss()
            }
        )

        // Single morphing timer countdown clock gliding from center dial -> top-left bar
        if (isPomodoroRunning && !searchExpanded) {
            FocusMorphingClockText(
                activeState = currentActive,
                maxWidthPx = maxWidthPx,
                dialCenterYPx = dialCenterYPx,
                topBarCenterYPx = topBarCenterYPx,
                collapseProgressProvider = collapseProgressProvider
            )
        }

        // Persistent Play/Pause pill: starts centered at 3/4 height, sticks to top via offset+scale only
        if (!searchExpanded) {
            FocusStickyPlayButton(
                isPlaying = ambientState.isPlaying,
                maxWidthPx = maxWidthPx,
                heroHeightPx = heroHeightPx,
                topBarCenterYPx = topBarCenterYPx,
                scrollPxProvider = scrollPxProvider,
                stickTProvider = stickTProvider,
                onClick = {
                    performCrispHaptic(context, strong = true)
                    ambientSoundManager.togglePlayPause()
                }
            )
        }

        // Tap-outside scrim while search bar or popovers are open
        if (searchExpanded || showMixPopover || showActiveSoundsPopover || showMenuPopover) {
            val dismissInt = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (searchExpanded) Color.Black.copy(alpha = 0.55f) else Color.Transparent)
                    .clickable(
                        interactionSource = dismissInt,
                        indication = null,
                        onClick = {
                            searchExpanded = false
                            searchQuery = ""
                            showMixPopover = false
                            showActiveSoundsPopover = false
                            showMenuPopover = false
                        }
                    )
            )
        }

        // Expanding top-right Search button (same 42.dp diameter) + live 84-sound suggestions
        ExpandingFocusSearchBar(
            expanded = searchExpanded,
            query = searchQuery,
            maxExpandedWidth = (maxWidthDp - 32.dp).coerceAtLeast(220.dp),
            maxDropdownHeight = (maxHeightDp * 0.48f).coerceAtLeast(220.dp),
            allSounds = AmbientCatalog.allSounds,
            ambientState = ambientState,
            onExpand = {
                showMixPopover = false
                showActiveSoundsPopover = false
                showMenuPopover = false
                searchExpanded = true
            },
            onCollapse = {
                searchExpanded = false
                searchQuery = ""
            },
            onQueryChange = { searchQuery = it },
            onSelectSound = { sound ->
                ambientSoundManager.selectAndPlay(sound.id)
                searchExpanded = false
                searchQuery = ""
            },
            onToggleFavorite = onToggleFav,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 9.dp, end = 16.dp)
        )

        // "Play a mix" popover anchored above the bottom-right 3-icon stack
        AnimatedVisibility(
            visible = showMixPopover,
            enter = fadeIn(tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase)),
            exit = fadeOut(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 248.dp)
        ) {
            PlayAMixPopover(
                mixes = ambientSoundManager.allMixes(ambientState),
                ambientState = ambientState,
                onSelectMix = { mix ->
                    performCrispHaptic(context, strong = true)
                    if (ambientState.activeMixId == mix.id && ambientState.isPlaying) {
                        ambientSoundManager.togglePlayPause()
                    } else {
                        ambientSoundManager.playMix(mix)
                    }
                    showMixPopover = false
                }
            )
        }

        // Active sounds popover showing how many noises are active with individual remove + Close all
        AnimatedVisibility(
            visible = showActiveSoundsPopover,
            enter = fadeIn(tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase)),
            exit = fadeOut(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 248.dp)
        ) {
            ActiveSoundsPopover(
                maxHeight = menuMaxHeightDp,
                ambientState = ambientState,
                onRemoveSound = { soundId ->
                    performCrispHaptic(context, strong = false)
                    ambientSoundManager.unselectSound(soundId)
                },
                onCloseAll = {
                    performCrispHaptic(context, strong = true)
                    ambientSoundManager.stopAllAndClear()
                    showActiveSoundsPopover = false
                }
            )
        }

        // Trimmed 4-item Focus options menu popover anchored above the bottom-right 3-icon stack
        AnimatedVisibility(
            visible = showMenuPopover,
            enter = fadeIn(tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase)),
            exit = fadeOut(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 248.dp)
        ) {
            val sleepBadge = ambientState.sleepTimerEndMillis?.let { end ->
                val remSec = ((end - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L)
                val mins = ((remSec + 59L) / 60L).coerceAtLeast(1L)
                "${mins}m"
            }
            val todoBadge = if (ambientState.todos.isNotEmpty()) {
                "${ambientState.todos.count { !it.done }}"
            } else null

            FocusOptionsMenuPopover(
                maxHeight = menuMaxHeightDp,
                sleepBadge = sleepBadge,
                todoBadge = todoBadge,
                onYourPresets = {
                    showMenuPopover = false
                    showPresetsDialog = true
                },
                onShuffleSounds = {
                    showMenuPopover = false
                    ambientSoundManager.shuffleMix()
                },
                onSleepTimer = {
                    showMenuPopover = false
                    showSleepTimerDialog = true
                },
                onTodoChecklist = {
                    showMenuPopover = false
                    showTodoDialog = true
                }
            )
        }

        // Bottom-left circular stopwatch icon opening the left Timers side panel
        val panelOrbInt = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 20.dp, bottom = 74.dp)
                .size(48.dp)
                .expressivePressScale(panelOrbInt, 0.92f)
                .clip(CircleShape)
                .background(NothingColors.Surface1)
                .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                .clickable(
                    interactionSource = panelOrbInt,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = false)
                        showMixPopover = false
                        showActiveSoundsPopover = false
                        showMenuPopover = false
                        searchExpanded = false
                        onOpenTimersPanel()
                    }
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = "Open timers panel",
                tint = NothingColors.White,
                modifier = Modifier.size(22.dp)
            )
        }

        // Bottom-right vertical icon stack: "Play a mix" -> Active Sounds (count + Close all) -> Menu
        val activeSoundCount = ambientState.selectedVolumes.size
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 74.dp)
        ) {
            val mixInt = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .expressivePressScale(mixInt, 0.92f)
                    .clip(CircleShape)
                    .background(NothingColors.White)
                    .clickable(
                        interactionSource = mixInt,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, strong = false)
                            showActiveSoundsPopover = false
                            showMenuPopover = false
                            searchExpanded = false
                            showMixPopover = !showMixPopover
                        }
                    )
            ) {
                Icon(
                    imageVector = if (showMixPopover) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = if (showMixPopover) "Close mixes menu" else "Play a mix",
                    tint = NothingColors.Black,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Middle icon: Active noises count & quick "Close all" popover
            val activeInt = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .expressivePressScale(activeInt, 0.92f)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(NothingColors.Surface1)
                        .border(
                            1.dp,
                            if (activeSoundCount > 0 || showActiveSoundsPopover) {
                                NothingColors.White.copy(alpha = 0.36f)
                            } else {
                                NothingColors.HairlineStrong
                            },
                            CircleShape
                        )
                        .clickable(
                            interactionSource = activeInt,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, strong = false)
                                showMixPopover = false
                                showMenuPopover = false
                                searchExpanded = false
                                showActiveSoundsPopover = !showActiveSoundsPopover
                            }
                        )
                ) {
                    Icon(
                        imageVector = if (showActiveSoundsPopover) Icons.Rounded.Close else Icons.Rounded.GraphicEq,
                        contentDescription = if (showActiveSoundsPopover) {
                            "Close active sounds panel"
                        } else {
                            "Active sounds ($activeSoundCount)"
                        },
                        tint = if (activeSoundCount > 0 || showActiveSoundsPopover) {
                            NothingColors.White
                        } else {
                            NothingColors.White.copy(alpha = 0.55f)
                        },
                        modifier = Modifier.size(21.dp)
                    )
                }

                if (activeSoundCount > 0 && !showActiveSoundsPopover) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(19.dp)
                            .clip(CircleShape)
                            .background(NothingColors.White)
                            .border(1.dp, NothingColors.Black, CircleShape)
                    ) {
                        Text(
                            text = if (activeSoundCount > 9) "9+" else "$activeSoundCount",
                            color = NothingColors.Black,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            style = TextStyle(
                                fontFamily = NothingFonts.Sans,
                                fontSize = 10.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                lineHeightStyle = LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.Both
                                )
                            )
                        )
                    }
                }
            }

            val menuInt = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .expressivePressScale(menuInt, 0.92f)
                    .clip(CircleShape)
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                    .clickable(
                        interactionSource = menuInt,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, strong = false)
                            showMixPopover = false
                            showActiveSoundsPopover = false
                            searchExpanded = false
                            showMenuPopover = !showMenuPopover
                        }
                    )
            ) {
                Icon(
                    imageVector = if (showMenuPopover) Icons.Rounded.Close else Icons.Rounded.Menu,
                    contentDescription = if (showMenuPopover) "Close options menu" else "Open options menu",
                    tint = NothingColors.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }

    if (showPresetsDialog) {
        YourPresetsDialog(
            ambientSoundManager = ambientSoundManager,
            ambientState = ambientState,
            onDismiss = { showPresetsDialog = false }
        )
    }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            ambientSoundManager = ambientSoundManager,
            ambientState = ambientState,
            onDismiss = { showSleepTimerDialog = false }
        )
    }

    if (showTodoDialog) {
        TodoChecklistDialog(
            ambientSoundManager = ambientSoundManager,
            ambientState = ambientState,
            onDismiss = { showTodoDialog = false }
        )
    }
}

@Composable
private fun FocusHeroIdleCopy(modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Text(
            text = "Ambient Sounds\nFor Focus and Calm",
            fontFamily = NothingFonts.Fraunces,
            fontSize = 38.sp,
            fontWeight = FontWeight.Normal,
            lineHeight = 40.sp,
            letterSpacing = (-0.8).sp,
            textAlign = TextAlign.Center,
            color = NothingColors.White
        )

        Spacer(Modifier.height(22.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .clip(CircleShape)
                .background(Color(0x5709090B))
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                .padding(horizontal = 13.dp, vertical = 7.dp)
        ) {
            SoundwaveGlyph(
                color = NothingColors.White,
                modifier = Modifier.size(width = 14.dp, height = 13.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.SemiBold,
                            color = NothingColors.White
                        )
                    ) {
                        append("84")
                    }
                    withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.Normal,
                            color = NothingColors.White.copy(alpha = 0.85f)
                        )
                    ) {
                        append(" ambient sounds")
                    }
                },
                fontFamily = NothingFonts.Sans,
                fontSize = 13.5.sp,
                lineHeight = 14.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FocusTopBarChrome(
    topBarHeightDp: Dp,
    isPomodoroRunning: Boolean,
    searchExpanded: Boolean,
    collapseProgressProvider: () -> Float,
    stickTProvider: () -> Float,
    onStopTimer: () -> Unit
) {
    val stopInteractive by remember(isPomodoroRunning, searchExpanded, collapseProgressProvider) {
        derivedStateOf {
            isPomodoroRunning && !searchExpanded && collapseProgressProvider() > 0.78f
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Solid AMOLED top bar backdrop fading in purely in graphicsLayer
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    val p = collapseProgressProvider()
                    alpha = if (searchExpanded) 1f else ((p - 0.62f) / 0.38f).coerceIn(0f, 1f)
                }
                .background(NothingColors.Black)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(topBarHeightDp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(NothingColors.Hairline)
            )
        }

        // Restored top-left "Focus" heading (no LIVE / PAUSED / BREAK text next to search)
        Text(
            text = "Focus",
            fontFamily = NothingFonts.Heading,
            fontSize = 32.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.sp,
            color = NothingColors.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 18.dp, top = 8.dp)
                .graphicsLayer {
                    val p = collapseProgressProvider()
                    val s = if (!isPomodoroRunning) 1f + (0.78f - 1f) * stickTProvider() else 1f
                    alpha = when {
                        searchExpanded -> 0f
                        isPomodoroRunning -> (1f - p * 2.8f).coerceIn(0f, 1f)
                        else -> 1f
                    }
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    scaleX = s
                    scaleY = s
                }
        )

        // Top-right Stop button inside the retracted horizontal timer bar once scrolled past hero
        if (isPomodoroRunning && !searchExpanded) {
            val stopInt = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 12.dp, end = 66.dp)
                    .size(36.dp)
                    .graphicsLayer {
                        val p = collapseProgressProvider()
                        alpha = ((p - 0.68f) / 0.32f).coerceIn(0f, 1f)
                    }
                    .expressivePressScale(stopInt, 0.90f)
                    .clip(CircleShape)
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.Red.copy(alpha = 0.55f), CircleShape)
                    .clickable(
                        interactionSource = stopInt,
                        indication = null,
                        enabled = stopInteractive,
                        onClick = onStopTimer
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = "Stop timer",
                    tint = NothingColors.Red,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun FocusMorphingClockText(
    activeState: PomodoroActiveState,
    maxWidthPx: Float,
    dialCenterYPx: Float,
    topBarCenterYPx: Float,
    collapseProgressProvider: () -> Float
) {
    val density = LocalDensity.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var textWidthPx by remember { mutableIntStateOf(0) }
    var textHeightPx by remember { mutableIntStateOf(0) }

    // Align clock updates to exact whole-second boundaries (1 tick/sec instead of 5 ticks/sec!)
    LaunchedEffect(activeState.status, activeState.presetId) {
        while (activeState.status == PomodoroStatus.RUNNING) {
            val now = System.currentTimeMillis()
            nowMillis = now
            val rem = activeState.segmentRemainingAt(now)
            val delayMs = (rem % 1000L).let { if (it in 50L..1000L) it else 1000L }
            delay(delayMs)
        }
        nowMillis = System.currentTimeMillis()
    }

    val isRinging = activeState.status == PomodoroStatus.RINGING
    val remainingText = if (isRinging) "00:00" else PomodoroSchedule.formatClock(activeState.segmentRemainingAt(nowMillis))
    val baseFontSize = if (remainingText.length > 5) 36.sp else 48.sp
    val targetScale = if (remainingText.length > 5) 0.56f else 0.44f
    val endLeftPx = remember(density) { with(density) { 16.dp.toPx() } }

    Text(
        text = remainingText,
        fontFamily = NothingFonts.DotMatrix,
        fontSize = baseFontSize,
        fontWeight = FontWeight.Medium,
        color = if (isRinging) NothingColors.Red else NothingColors.White,
        maxLines = 1,
        modifier = Modifier
            .onSizeChanged { sz ->
                if (sz.width > 0) textWidthPx = sz.width
                if (sz.height > 0) textHeightPx = sz.height
            }
            .graphicsLayer {
                if (textWidthPx <= 0) {
                    alpha = 0f
                    return@graphicsLayer
                }
                alpha = 1f
                val morphT = NothingMotion.StandardEase.transform(collapseProgressProvider())
                val curScale = 1f + (targetScale - 1f) * morphT
                val startCenterX = maxWidthPx / 2f
                val endCenterX = endLeftPx + (textWidthPx * targetScale) / 2f
                val curCenterX = startCenterX + (endCenterX - startCenterX) * morphT
                val curCenterY = dialCenterYPx + (topBarCenterYPx - dialCenterYPx) * morphT
                transformOrigin = TransformOrigin.Center
                translationX = curCenterX - textWidthPx / 2f
                translationY = curCenterY - textHeightPx / 2f
                scaleX = curScale
                scaleY = curScale
            }
    )
}

@Composable
private fun FocusStickyPlayButton(
    isPlaying: Boolean,
    maxWidthPx: Float,
    heroHeightPx: Float,
    topBarCenterYPx: Float,
    scrollPxProvider: () -> Float,
    stickTProvider: () -> Float,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val baseWidthPx = remember(density) { with(density) { 136.dp.toPx() } }
    val baseHeightPx = remember(density) { with(density) { 46.dp.toPx() } }
    val playLeftPx = ((maxWidthPx - baseWidthPx) / 2f).roundToInt()
    val playInt = remember { MutableInteractionSource() }

    // Fixed layout size; moves via offset{} and shrinks uniformly via graphicsLayer{} — zero relayout!
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .offset {
                val curCenterY = (heroHeightPx - scrollPxProvider()).coerceAtLeast(topBarCenterYPx)
                IntOffset(playLeftPx, (curCenterY - baseHeightPx / 2f).roundToInt())
            }
            .graphicsLayer {
                val s = 1f + (0.80f - 1f) * stickTProvider()
                transformOrigin = TransformOrigin.Center
                scaleX = s
                scaleY = s
            }
            .width(136.dp)
            .height(46.dp)
            .expressivePressScale(playInt, 0.96f)
            .clip(CircleShape)
            .background(NothingColors.White)
            .border(1.dp, NothingColors.Black, CircleShape)
            .clickable(
                interactionSource = playInt,
                indication = null,
                onClick = onClick
            )
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (isPlaying) "Pause ambient sounds" else "Play ambient sounds",
            tint = NothingColors.Black,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (isPlaying) "Pause" else "Play",
            fontFamily = NothingFonts.Sans,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = NothingColors.Black,
            maxLines = 1
        )
    }
}

private const val DEFAULT_VISIBLE_SOUNDS = 8

@Composable
private fun SoundCardGridRow(
    rowItems: List<AmbientSoundItem>,
    selectedVolumes: Map<String, Float>,
    loadingIds: Set<String>,
    errorIds: Set<String>,
    favoriteIds: Set<String>,
    onToggle: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onVolumeChange: (String, Float) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
    ) {
        rowItems.forEach { sound ->
            val id = sound.id
            val selected = id in selectedVolumes
            MoodistSoundCard(
                item = sound,
                isSelected = selected,
                isLoading = id in loadingIds,
                isError = id in errorIds,
                isFavorite = id in favoriteIds,
                volume = selectedVolumes[id] ?: 0.50f,
                onToggle = { onToggle(id) },
                onToggleFavorite = { onToggleFavorite(id) },
                onVolumeChange = { vol -> onVolumeChange(id, vol) },
                modifier = Modifier.weight(1f)
            )
        }
        if (rowItems.size == 1) {
            Spacer(Modifier.weight(1f))
        }
    }
}

/** Crisp 7-bar centered soundwave glyph matching Moodist's "84 ambient sounds" badge icon. */
@Composable
private fun SoundwaveGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val barHeights = floatArrayOf(0.28f, 0.52f, 0.80f, 1.0f, 0.72f, 0.48f, 0.26f)
        val count = barHeights.size
        val strokeWidth = (size.width / 13f).coerceAtLeast(1.2f)
        val step = (size.width - strokeWidth) / (count - 1).coerceAtLeast(1)
        val centerY = size.height / 2f

        for (i in 0 until count) {
            val x = strokeWidth / 2f + step * i
            val halfH = (size.height * barHeights[i]) / 2f
            drawLine(
                color = color,
                start = Offset(x, centerY - halfH),
                end = Offset(x, centerY + halfH),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun PlayAMixPopover(
    mixes: List<AmbientStarterMix>,
    ambientState: AmbientSoundState,
    onSelectMix: (AmbientStarterMix) -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .width(296.dp)
            .clip(shape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.HairlineStrong, shape)
            .padding(vertical = 8.dp, horizontal = 6.dp)
    ) {
        Text(
            text = "Choose a mix, then adjust the sounds.",
            fontFamily = NothingFonts.Sans,
            fontSize = 13.sp,
            color = NothingColors.GreyDim,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )

        mixes.forEach { mix ->
            val isThisPlaying = ambientState.activeMixId == mix.id && ambientState.isPlaying
            val rowInt = remember(mix.id) { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isThisPlaying) NothingColors.Surface2 else Color.Transparent)
                    .clickable(
                        interactionSource = rowInt,
                        indication = null,
                        onClick = { onSelectMix(mix) }
                    )
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mix.name,
                        fontFamily = NothingFonts.Sans,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NothingColors.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = mix.description,
                        fontFamily = NothingFonts.Sans,
                        fontSize = 12.5.sp,
                        color = NothingColors.GreyDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(10.dp))
                Icon(
                    imageVector = if (isThisPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isThisPlaying) "Pause ${mix.name}" else "Play ${mix.name}",
                    tint = NothingColors.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun ActiveSoundsPopover(
    maxHeight: Dp,
    ambientState: AmbientSoundState,
    onRemoveSound: (String) -> Unit,
    onCloseAll: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    val activeEntries = remember(ambientState.selectedVolumes) {
        ambientState.selectedVolumes.entries.mapNotNull { (id, vol) ->
            AmbientCatalog.byId[id]?.let { item -> item to vol }
        }
    }

    Column(
        modifier = Modifier
            .width(268.dp)
            .heightIn(max = maxHeight)
            .clip(shape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.HairlineStrong, shape)
            .padding(vertical = 10.dp, horizontal = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = "Active sounds",
                fontFamily = NothingFonts.Sans,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = NothingColors.White
            )
            NothingBracketBadge(
                text = "${activeEntries.size}",
                color = if (activeEntries.isNotEmpty()) NothingColors.White else NothingColors.TextDim
            )
        }

        if (activeEntries.isEmpty()) {
            Text(
                text = "No noises playing.",
                fontFamily = NothingFonts.Sans,
                fontSize = 13.sp,
                color = NothingColors.GreyDim,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
            )
        } else {
            Spacer(Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                activeEntries.forEach { (item, volume) ->
                    val pct = (volume * 100f).roundToInt().coerceIn(0, 100)
                    val removeInt = remember(item.id) { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = NothingColors.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = item.label,
                            fontFamily = NothingFonts.Sans,
                            fontSize = 14.sp,
                            color = NothingColors.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "$pct%",
                            fontFamily = NothingFonts.Mono,
                            fontSize = 10.5.sp,
                            color = NothingColors.GreyDim
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(NothingColors.Surface2)
                                .clickable(
                                    interactionSource = removeInt,
                                    indication = null,
                                    onClick = { onRemoveSound(item.id) }
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Stop ${item.label}",
                                tint = NothingColors.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(
                thickness = 1.dp,
                color = NothingColors.Hairline,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            Spacer(Modifier.height(10.dp))
            NothingPillButton(
                text = "Close all",
                style = NothingButtonStyle.DESTRUCTIVE_RED,
                height = 40.dp,
                strongHaptic = true,
                onClick = onCloseAll,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
            )
        }
    }
}

@Composable
private fun FocusOptionsMenuPopover(
    maxHeight: Dp,
    sleepBadge: String?,
    todoBadge: String?,
    onYourPresets: () -> Unit,
    onShuffleSounds: () -> Unit,
    onSleepTimer: () -> Unit,
    onTodoChecklist: () -> Unit
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(10.dp)

    Column(
        modifier = Modifier
            .width(248.dp)
            .heightIn(max = maxHeight)
            .clip(shape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.HairlineStrong, shape)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 6.dp)
    ) {
        FocusMenuItem(
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            label = "Your Presets",
            onClick = {
                performCrispHaptic(context, false)
                onYourPresets()
            }
        )
        FocusMenuItem(
            icon = Icons.Rounded.Shuffle,
            label = "Shuffle Sounds",
            onClick = {
                performCrispHaptic(context, true)
                onShuffleSounds()
            }
        )
        FocusMenuItem(
            icon = Icons.Rounded.DarkMode,
            label = "Sleep Timer",
            badge = sleepBadge,
            onClick = {
                performCrispHaptic(context, false)
                onSleepTimer()
            }
        )
        FocusMenuItem(
            icon = Icons.Rounded.CheckCircleOutline,
            label = "Todo Checklist",
            badge = todoBadge,
            onClick = {
                performCrispHaptic(context, false)
                onTodoChecklist()
            }
        )
    }
}

@Composable
private fun FocusMenuItem(
    icon: ImageVector,
    label: String,
    badge: String? = null,
    onClick: () -> Unit
) {
    val contentColor = NothingColors.White.copy(alpha = 0.92f)
    val rowInt = remember(label) { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = rowInt,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(13.dp))
        Text(
            text = label,
            fontFamily = NothingFonts.Sans,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Normal,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (badge != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = badge,
                fontFamily = NothingFonts.Mono,
                fontSize = 10.5.sp,
                color = NothingColors.GreyDim,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(NothingColors.Surface3)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

/**
 * Full-height left side panel displaying the borderless stacked timer tiles
 * and the yellow '+' circular orb in its bottom-right corner.
 * - Opens by dragging FocusScreen left-to-right or tapping the bottom-left arrow.
 * - Closes by dragging right-to-left on the panel/scrim, tapping 'X', or pressing Back.
 * - Driven entirely in graphicsLayer via [controller].progress for 120fps zero-recomposition drag.
 */
@Composable
fun FocusTimersSidePanel(
    controller: FocusTimersPanelController,
    pomodoroManager: PomodoroManager,
    onAddTimer: () -> Unit,
    onEditTimer: (PomodoroPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val presets by pomodoroManager.presets.collectAsState()
    val activeState by pomodoroManager.activeState.collectAsState()
    var openPresetId by remember { mutableStateOf<String?>(null) }

    val shouldCompose by remember(controller) {
        derivedStateOf { controller.isTargetOpen || controller.progress.value > 0.002f }
    }

    LaunchedEffect(controller.isTargetOpen) {
        if (!controller.isTargetOpen) openPresetId = null
    }

    BackHandler(enabled = controller.isTargetOpen) {
        if (openPresetId != null) {
            openPresetId = null
        } else {
            controller.close()
        }
    }

    if (!shouldCompose) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(controller) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalX = 0f
                    var totalY = 0f
                    var draggingClose = false
                    var startProgress = controller.progress.value
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (draggingClose) {
                                val vx = velocityTracker.calculateVelocity().x
                                controller.settleAfterDrag(velocityX = vx, openingGesture = false)
                            }
                            break
                        }
                        if (change.isConsumed) {
                            if (!draggingClose) continue
                        }
                        val delta = change.positionChange()
                        totalX += delta.x
                        totalY += delta.y
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        if (!draggingClose) {
                            if (abs(totalY) > slop && abs(totalY) > abs(totalX)) {
                                // User is scrolling timer tiles vertically
                                break
                            }
                            if (totalX < -slop && abs(totalX) > abs(totalY) * 1.15f) {
                                draggingClose = true
                                startProgress = controller.progress.value
                                openPresetId = null
                                change.consume()
                                val width = controller.panelWidthPx.coerceAtLeast(1f)
                                val next = (startProgress + totalX / width).coerceIn(0f, 1f)
                                scope.launch { controller.snapTo(next) }
                            }
                        } else {
                            change.consume()
                            val width = controller.panelWidthPx.coerceAtLeast(1f)
                            val next = (startProgress + totalX / width).coerceIn(0f, 1f)
                            scope.launch { controller.snapTo(next) }
                        }
                    }
                }
            }
    ) {
        val density = LocalDensity.current
        val computedWidthDp = (maxWidth * 0.86f).coerceAtMost(360.dp)
        val computedWidthPx = with(density) { computedWidthDp.toPx() }
        LaunchedEffect(computedWidthPx) {
            if (computedWidthPx > 0f) controller.panelWidthPx = computedWidthPx
        }

        // Dimmed scrim tracking panel progress smoothly in draw layer
        val scrimInt = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = (controller.progress.value * 0.68f).coerceIn(0f, 0.68f)
                }
                .background(Color.Black)
                .clickable(
                    interactionSource = scrimInt,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = false)
                        controller.close()
                    }
                )
        )

        // Left-edge sliding panel driven purely in graphicsLayer (120fps zero recomposition)
        val panelInt = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(computedWidthDp)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = -(1f - controller.progress.value.coerceIn(0f, 1f)) * computedWidthPx
                }
                .background(NothingColors.Black)
                .clickable(
                    interactionSource = panelInt,
                    indication = null,
                    onClick = {
                        if (openPresetId != null) openPresetId = null
                    }
                )
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    // Panel header with subtle drag indicator pill
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(32.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(NothingColors.HairlineStrong)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Timers",
                                fontFamily = NothingFonts.Heading,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = 0.sp,
                                color = NothingColors.White
                            )
                            NothingBracketBadge(text = "${presets.size}")
                        }

                        val closeInt = remember { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .expressivePressScale(closeInt, 0.90f)
                                .clip(CircleShape)
                                .background(NothingColors.Surface3)
                                .clickable(
                                    interactionSource = closeInt,
                                    indication = null,
                                    onClick = {
                                        performCrispHaptic(context, strong = false)
                                        controller.close()
                                    }
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close timers panel",
                                tint = NothingColors.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    val currentActive = activeState
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 148.dp
                        )
                    ) {
                        if (presets.isEmpty()) {
                            item(key = "empty") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(NothingColors.Surface1)
                                        .padding(20.dp)
                                ) {
                                    Text(
                                        text = "No timers saved.",
                                        fontFamily = NothingFonts.Sans,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = NothingColors.White
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "TAP + TO CREATE A TIMER.",
                                        fontFamily = NothingFonts.Mono,
                                        fontSize = 10.sp,
                                        color = NothingColors.TextDim
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(presets, key = { _, p -> p.id }) { index, preset ->
                                val isFirst = index == 0
                                val isLast = index == presets.lastIndex
                                val topCorner = if (isFirst) 20.dp else 4.dp
                                val bottomCorner = if (isLast) 20.dp else 4.dp
                                val isActive = currentActive?.presetId == preset.id &&
                                    currentActive.status != PomodoroStatus.COMPLETED
                                val isRunning = isActive && currentActive?.status == PomodoroStatus.RUNNING

                                Box(
                                    modifier = Modifier
                                        .animateItem(
                                            placementSpec = tween(
                                                durationMillis = NothingMotion.EXPAND_MS,
                                                easing = NothingMotion.DecelEase
                                            )
                                        )
                                        .padding(bottom = if (isLast) 0.dp else 3.dp)
                                ) {
                                    SwipeableMinimalTimerTile(
                                        preset = preset,
                                        isActive = isActive,
                                        isRunning = isRunning,
                                        isOpen = openPresetId == preset.id,
                                        onOpenChange = { open ->
                                            openPresetId = if (open) preset.id
                                            else if (openPresetId == preset.id) null
                                            else openPresetId
                                        },
                                        topCorner = topCorner,
                                        bottomCorner = bottomCorner,
                                        onEdit = {
                                            if (openPresetId != null) {
                                                openPresetId = null
                                            } else {
                                                performCrispHaptic(context, false)
                                                onEditTimer(preset)
                                            }
                                        },
                                        onTogglePlayPause = {
                                            openPresetId = null
                                            performCrispHaptic(context, true)
                                            if (isActive && currentActive?.status == PomodoroStatus.PAUSED) {
                                                pomodoroManager.resume()
                                                controller.close()
                                            } else if (isActive && currentActive?.status == PomodoroStatus.RUNNING) {
                                                pomodoroManager.pause()
                                            } else {
                                                pomodoroManager.startPreset(preset)
                                                controller.close()
                                            }
                                        },
                                        onDelete = {
                                            if (openPresetId == preset.id) openPresetId = null
                                            pomodoroManager.deletePreset(preset.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Essential Space–inspired solid YELLOW '+' circular orb kept at the same bottom-right position
                val fabInt = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 20.dp, bottom = 74.dp)
                        .size(56.dp)
                        .expressivePressScale(fabInt, 0.92f)
                        .clip(CircleShape)
                        .background(NothingColors.Yellow)
                        .clickable(
                            interactionSource = fabInt,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, strong = true)
                                onAddTimer()
                            }
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add Pomodoro timer",
                        tint = NothingColors.Black,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            // Subtle vertical right edge divider separating left drawer from dimmed canvas
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(NothingColors.Hairline)
            )
        }
    }
}

/**
 * Minimal Voice-Recorder-style timer tile with 3-zone right-to-left swipe-to-delete:
 * - Short swipe left past ~44dp fires a light haptic; releasing pins it open at 80dp showing
 *   a clickable red bin button (matches the reference screenshot).
 * - Tapping the revealed red bin deletes the tile; tapping the foreground tile closes it.
 * - Swiping past 3/4 (75%) of the tile fires a strong haptic (darkening red + popping icon);
 *   releasing at >= 75% slides the tile out and deletes it.
 * - Full-width drag (>= 96%) deletes immediately without waiting for finger lift.
 */
@Composable
private fun SwipeableMinimalTimerTile(
    preset: PomodoroPreset,
    isActive: Boolean,
    isRunning: Boolean,
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    topCorner: Dp,
    bottomCorner: Dp,
    onEdit: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offsetX = remember(preset.id) { Animatable(0f) }
    val revealWidthPx = remember(density) { with(density) { 80.dp.toPx() } }
    var rowWidthPx by remember(preset.id) { mutableFloatStateOf(1f) }
    var armedForReveal by remember(preset.id) { mutableStateOf(false) }
    var armedForDelete by remember(preset.id) { mutableStateOf(false) }
    var deleted by remember(preset.id) { mutableStateOf(false) }
    val currentOnDelete by rememberUpdatedState(onDelete)
    val currentOnOpenChange by rememberUpdatedState(onOpenChange)
    val currentIsOpen by rememberUpdatedState(isOpen)

    // Smoothly close this tile if another tile was opened or Back was pressed
    LaunchedEffect(isOpen) {
        if (!deleted && !isOpen && offsetX.value < -1f) {
            armedForReveal = false
            armedForDelete = false
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220, easing = NothingMotion.DecelEase)
            )
        }
    }

    val swipePx = (-offsetX.value).coerceAtLeast(0f)
    val progress = if (rowWidthPx > 0f) (swipePx / rowWidthPx).coerceIn(0f, 1f) else 0f
    val outerShape = RoundedCornerShape(
        topStart = topCorner.coerceAtLeast(0.dp),
        topEnd = topCorner.coerceAtLeast(0.dp),
        bottomStart = bottomCorner.coerceAtLeast(0.dp),
        bottomEnd = bottomCorner.coerceAtLeast(0.dp)
    )

    // Smoothly round the sliding tile's right corners as it separates from the red delete bed
    val cornerLerp = (swipePx / revealWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val dynamicRightTop = (topCorner.value + (20f - topCorner.value) * cornerLerp).dp.coerceAtLeast(0.dp)
    val dynamicRightBottom = (bottomCorner.value + (20f - bottomCorner.value) * cornerLerp).dp.coerceAtLeast(0.dp)
    val tileShape = RoundedCornerShape(
        topStart = topCorner.coerceAtLeast(0.dp),
        topEnd = dynamicRightTop,
        bottomStart = bottomCorner.coerceAtLeast(0.dp),
        bottomEnd = dynamicRightBottom
    )

    val iconScale by animateFloatAsState(
        targetValue = if (armedForDelete) 1.22f else 1f,
        animationSpec = tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase),
        label = "binScale"
    )
    val revealWidthDp = with(density) { swipePx.toDp() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { size ->
                if (size.width > 0) rowWidthPx = size.width.toFloat()
            }
            .clip(outerShape)
    ) {
        // Revealed signal-red delete surface beneath the sliding tile (tappable when pinned open)
        if (swipePx > 0.5f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(if (armedForDelete) NothingColors.RedPressed else NothingColors.Red)
            ) {
                val binInt = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(revealWidthDp.coerceAtLeast(0.dp))
                        .clickable(
                            interactionSource = binInt,
                            indication = null,
                            onClick = {
                                if (!deleted) {
                                    deleted = true
                                    performCrispHaptic(context, strong = true)
                                    val w = rowWidthPx.coerceAtLeast(1f)
                                    scope.launch {
                                        offsetX.animateTo(
                                            targetValue = -w,
                                            animationSpec = tween(
                                                durationMillis = NothingMotion.FAST_MS,
                                                easing = NothingMotion.StandardEase
                                            )
                                        )
                                        currentOnDelete()
                                    }
                                }
                            }
                        )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete timer",
                        tint = NothingColors.White,
                        modifier = Modifier
                            .size(23.dp)
                            .scale(iconScale)
                    )
                }
            }
        }

        // Foreground draggable tile
        val tileInteraction = remember { MutableInteractionSource() }
        val metaText = remember(preset.focusMinutes, preset.breakMinutes, preset.totalMinutes) {
            val focusPart = "${preset.focusMinutes}m focus"
            val totalPart = PomodoroSchedule.formatCompactDuration(preset.totalMinutes)
            if (preset.breakMinutes > 0) "$focusPart  |  ${preset.breakMinutes}m break  |  $totalPart"
            else "$focusPart  |  $totalPart"
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .clip(tileShape)
                .background(if (isActive) NothingColors.Surface2 else NothingColors.Surface1)
                .pointerInput(preset.id) {
                    var dragOffsetPx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragOffsetPx = offsetX.value
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (deleted) return@detectHorizontalDragGestures
                            val width = rowWidthPx.coerceAtLeast(1f)
                            val target = (dragOffsetPx + dragAmount).coerceIn(-width, 0f)
                            // Consume drags moving left or closing an already-open tile
                            if (dragOffsetPx < 0f || dragAmount < 0f) {
                                change.consume()
                            }
                            dragOffsetPx = target
                            scope.launch { offsetX.snapTo(target) }

                            val revealTrigger = revealWidthPx * 0.55f
                            val deleteThreshold = width * 0.75f   // 3/4 of tile width
                            val fullThreshold = width * 0.96f
                            val absOffset = abs(target)

                            if (absOffset >= fullThreshold) {
                                deleted = true
                                if (!armedForDelete) {
                                    armedForDelete = true
                                    performCrispHaptic(context, strong = true)
                                }
                                currentOnDelete()
                            } else if (absOffset >= deleteThreshold && !armedForDelete) {
                                armedForDelete = true
                                armedForReveal = true
                                performCrispHaptic(context, strong = true)
                            } else if (absOffset < deleteThreshold && armedForDelete) {
                                armedForDelete = false
                                performCrispHaptic(context, strong = false)
                            } else if (absOffset >= revealTrigger && !armedForReveal) {
                                armedForReveal = true
                                performCrispHaptic(context, strong = false)
                            } else if (absOffset < revealTrigger && armedForReveal) {
                                armedForReveal = false
                            }
                        },
                        onDragEnd = {
                            if (deleted) return@detectHorizontalDragGestures
                            val width = rowWidthPx.coerceAtLeast(1f)
                            val revealTrigger = revealWidthPx * 0.55f
                            val deleteThreshold = width * 0.75f   // 3/4 of tile width
                            val absDrag = abs(dragOffsetPx)

                            when {
                                absDrag >= deleteThreshold -> {
                                    deleted = true
                                    scope.launch {
                                        offsetX.animateTo(
                                            targetValue = -width,
                                            animationSpec = tween(
                                                durationMillis = NothingMotion.FAST_MS,
                                                easing = NothingMotion.StandardEase
                                            )
                                        )
                                        currentOnDelete()
                                    }
                                }
                                absDrag >= revealTrigger -> {
                                    armedForDelete = false
                                    armedForReveal = true
                                    currentOnOpenChange(true)
                                    scope.launch {
                                        offsetX.animateTo(
                                            targetValue = -revealWidthPx,
                                            animationSpec = tween(
                                                durationMillis = 200,
                                                easing = NothingMotion.DecelEase
                                            )
                                        )
                                    }
                                }
                                else -> {
                                    armedForDelete = false
                                    armedForReveal = false
                                    currentOnOpenChange(false)
                                    scope.launch {
                                        offsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(
                                                durationMillis = 200,
                                                easing = NothingMotion.DecelEase
                                            )
                                        )
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            if (deleted) return@detectHorizontalDragGestures
                            armedForDelete = false
                            val target = if (currentIsOpen) -revealWidthPx else 0f
                            armedForReveal = currentIsOpen
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = target,
                                    animationSpec = tween(
                                        durationMillis = 200,
                                        easing = NothingMotion.DecelEase
                                    )
                                )
                            }
                        }
                    )
                }
                .clickable(
                    interactionSource = tileInteraction,
                    indication = null,
                    onClick = {
                        if (isOpen || abs(offsetX.value) >= revealWidthPx * 0.4f) {
                            performCrispHaptic(context, false)
                            onOpenChange(false)
                        } else if (abs(offsetX.value) < 6f) {
                            onEdit()
                        }
                    }
                )
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = preset.label,
                        fontFamily = NothingFonts.Sans,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = NothingColors.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isActive) {
                        Spacer(Modifier.width(8.dp))
                        NothingSteppedDot(
                            color = NothingColors.Red,
                            size = 6.dp,
                            pulsing = isRunning
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = com.brainguard.app.ui.components.annotatedDotNumbers(
                        metaText,
                        digitFontSize = 12.5.sp
                    ),
                    fontFamily = NothingFonts.Mono,
                    fontSize = 11.sp,
                    color = NothingColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(12.dp))

            // Single circular Play/Pause control on the right (no delete icon beside it)
            val playInt = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .expressivePressScale(playInt, 0.92f)
                    .clip(CircleShape)
                    .background(if (isRunning) NothingColors.White else NothingColors.Surface3)
                    .clickable(
                        interactionSource = playInt,
                        indication = null,
                        onClick = onTogglePlayPause
                    )
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isRunning) "Pause" else "Start",
                    tint = if (isRunning) NothingColors.Black else NothingColors.White,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun NothingRecorderDialCard(
    state: PomodoroActiveState,
    nowMillis: Long,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onReset: () -> Unit,
    onStopRingAdvance: () -> Unit,
    onStop: () -> Unit
) {
    val isBreak = state.currentSegment?.phase == PomodoroPhase.BREAK
    val isRinging = state.status == PomodoroStatus.RINGING
    val isRunning = state.status == PomodoroStatus.RUNNING

    val rawProgress = if (isRinging) 1f else state.segmentProgressAt(nowMillis)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        animationSpec = tween(220, easing = NothingMotion.StandardEase),
        label = "dialSweep"
    )

    val ringColor = when {
        isRinging -> NothingColors.Red
        isBreak -> NothingColors.Yellow
        else -> NothingColors.White
    }
    val remainingText = if (isRinging) "00:00" else PomodoroSchedule.formatClock(state.segmentRemainingAt(nowMillis))

    NothingCard(
        containerColor = NothingColors.Surface1,
        borderColor = if (isRinging) NothingColors.Red else NothingColors.Hairline,
        contentPadding = 22.dp
    ) {
        Text(
            text = state.label,
            fontFamily = NothingFonts.Sans,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = NothingColors.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(18.dp))

        // Minimal single-ring dial with centered Doto countdown only
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(212.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f - 6.dp.toPx()

                drawCircle(
                    color = NothingColors.White.copy(alpha = 0.12f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                val remainingSweep = (1f - animatedProgress).coerceIn(0f, 1f) * 360f
                if (remainingSweep > 0.5f) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = remainingSweep,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            Text(
                text = remainingText,
                fontFamily = NothingFonts.DotMatrix,
                fontSize = if (remainingText.length > 5) 36.sp else 48.sp,
                fontWeight = FontWeight.Medium,
                color = if (isRinging) NothingColors.Red else NothingColors.White,
                maxLines = 1
            )
        }

        Spacer(Modifier.height(22.dp))

        if (isRinging) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NothingPillButton(
                    text = "End",
                    onClick = onStop,
                    style = NothingButtonStyle.GHOST_HAIRLINE,
                    height = 48.dp,
                    modifier = Modifier.weight(0.38f)
                )
                NothingPillButton(
                    text = if (state.finishSessionAfterRing) "Stop chime" else "Stop & next",
                    onClick = onStopRingAdvance,
                    style = NothingButtonStyle.DESTRUCTIVE_RED,
                    height = 48.dp,
                    modifier = Modifier.weight(0.62f)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DialIconButton(
                    icon = Icons.Rounded.Replay,
                    contentDescription = "Reset",
                    containerColor = NothingColors.Surface2,
                    borderColor = NothingColors.Hairline,
                    iconTint = NothingColors.White,
                    iconSize = 21.dp,
                    onClick = onReset
                )
                DialIconButton(
                    icon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isRunning) "Pause" else "Resume",
                    containerColor = if (isBreak) NothingColors.Yellow else NothingColors.White,
                    borderColor = Color.Transparent,
                    iconTint = NothingColors.Black,
                    iconSize = 25.dp,
                    onClick = if (isRunning) onPause else onResume
                )
                DialIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Skip",
                    containerColor = NothingColors.Surface2,
                    borderColor = NothingColors.Hairline,
                    iconTint = NothingColors.White,
                    iconSize = 23.dp,
                    onClick = onSkip
                )
                DialIconButton(
                    icon = Icons.Rounded.Stop,
                    contentDescription = "Stop",
                    containerColor = NothingColors.Surface2,
                    borderColor = NothingColors.Red.copy(alpha = 0.35f),
                    iconTint = NothingColors.Red,
                    iconSize = 21.dp,
                    onClick = onStop
                )
            }
        }
    }
}

@Composable
private fun DialIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    containerColor: Color,
    borderColor: Color,
    iconTint: Color,
    iconSize: Dp,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(50.dp)
            .expressivePressScale(interactionSource, 0.92f)
            .clip(CircleShape)
            .background(containerColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.dp, borderColor, CircleShape)
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Simplified create/configure dialog for Focus timers matching the user's minimal layout:
 * - Name pill input
 * - Single grouped card with Focus / Break / Total rows (pill value chip + vertical ^/v stepper)
 * - Clean single-line [ NR · XH TOTAL ] summary
 * - Save & Save & Start / Start buttons with generous spacing
 */
@Composable
fun NothingTimerEditorDialog(
    editingPreset: PomodoroPreset?,
    onDismiss: () -> Unit,
    onSave: (label: String, focusMinutes: Int, breakMinutes: Int, totalMinutes: Int, startNow: Boolean) -> Unit
) {
    val context = LocalContext.current
    var label by remember(editingPreset?.id) { mutableStateOf(editingPreset?.label ?: "") }
    var focusMinutes by remember(editingPreset?.id) { mutableStateOf(editingPreset?.focusMinutes ?: 25) }
    var breakMinutes by remember(editingPreset?.id) { mutableStateOf(editingPreset?.breakMinutes ?: 5) }
    var totalMinutes by remember(editingPreset?.id) { mutableStateOf(editingPreset?.totalMinutes ?: 180) }

    if (totalMinutes < focusMinutes) totalMinutes = focusMinutes

    val previewSegments = remember(focusMinutes, breakMinutes, totalMinutes) {
        PomodoroSchedule.buildSegments(focusMinutes, breakMinutes, totalMinutes)
    }
    val previewRounds = previewSegments.count { it.phase == PomodoroPhase.FOCUS }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = NothingColors.Surface1,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .border(1.dp, NothingColors.HairlineStrong, RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (editingPreset == null) "New Timer" else "Edit Timer",
                        fontFamily = NothingFonts.Heading,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.sp,
                        color = NothingColors.White
                    )
                    val closeInt = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .expressivePressScale(closeInt, 0.9f)
                            .clip(CircleShape)
                            .background(NothingColors.Surface2)
                            .border(1.dp, NothingColors.Hairline, CircleShape)
                            .clickable(interactionSource = closeInt, indication = null) {
                                performCrispHaptic(context, false)
                                onDismiss()
                            }
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = NothingColors.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Rounded pill Name input
                OutlinedTextField(
                    value = label,
                    onValueChange = { if (it.length <= 28) label = it },
                    placeholder = {
                        Text(
                            "Name",
                            fontFamily = NothingFonts.Sans,
                            fontSize = 15.sp,
                            color = NothingColors.TextDim
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(28.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NothingColors.White,
                        unfocusedBorderColor = NothingColors.HairlineStrong,
                        focusedContainerColor = NothingColors.Black,
                        unfocusedContainerColor = NothingColors.Black,
                        focusedTextColor = NothingColors.White,
                        unfocusedTextColor = NothingColors.White,
                        cursorColor = NothingColors.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(22.dp))

                // Single grouped container with Focus / Break / Total rows
                val groupShape = RoundedCornerShape(22.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(groupShape)
                        .background(NothingColors.Black)
                        .border(1.dp, NothingColors.HairlineStrong, groupShape)
                ) {
                    SimplifiedTimerStepperRow(
                        label = "Focus",
                        valueText = "${focusMinutes}M",
                        onInc = {
                            val next = (focusMinutes + 5).coerceAtMost(PomodoroSchedule.MAX_FOCUS_MINUTES)
                            if (next != focusMinutes) {
                                focusMinutes = next
                                if (totalMinutes < next) totalMinutes = next
                                true
                            } else false
                        },
                        onDec = {
                            val next = (focusMinutes - 5).coerceAtLeast(PomodoroSchedule.MIN_FOCUS_MINUTES)
                            if (next != focusMinutes) {
                                focusMinutes = next
                                true
                            } else false
                        }
                    )

                    androidx.compose.material3.HorizontalDivider(
                        thickness = 0.75.dp,
                        color = NothingColors.Hairline
                    )

                    SimplifiedTimerStepperRow(
                        label = "Break",
                        valueText = if (breakMinutes == 0) "OFF" else "${breakMinutes}M",
                        onInc = {
                            val next = (breakMinutes + 1).coerceAtMost(PomodoroSchedule.MAX_BREAK_MINUTES)
                            if (next != breakMinutes) {
                                breakMinutes = next
                                true
                            } else false
                        },
                        onDec = {
                            val next = (breakMinutes - 1).coerceAtLeast(PomodoroSchedule.MIN_BREAK_MINUTES)
                            if (next != breakMinutes) {
                                breakMinutes = next
                                true
                            } else false
                        }
                    )

                    androidx.compose.material3.HorizontalDivider(
                        thickness = 0.75.dp,
                        color = NothingColors.Hairline
                    )

                    SimplifiedTimerStepperRow(
                        label = "Total",
                        valueText = PomodoroSchedule.formatCompactDuration(totalMinutes).uppercase(),
                        onInc = {
                            val next = (totalMinutes + 30).coerceAtMost(PomodoroSchedule.MAX_TOTAL_MINUTES)
                            if (next != totalMinutes) {
                                totalMinutes = next
                                true
                            } else false
                        },
                        onDec = {
                            val minTotal = focusMinutes.coerceAtLeast(PomodoroSchedule.MIN_TOTAL_MINUTES)
                            val next = (totalMinutes - 30).coerceAtLeast(minTotal)
                            if (next != totalMinutes) {
                                totalMinutes = next
                                true
                            } else false
                        }
                    )
                }

                Spacer(Modifier.height(22.dp))

                // Clean single-line summary
                Text(
                    text = com.brainguard.app.ui.components.annotatedDotNumbers(
                        "[ ${previewRounds}R  ·  ${PomodoroSchedule.formatCompactDuration(totalMinutes).uppercase()} TOTAL ]",
                        digitFontSize = 14.sp
                    ),
                    fontFamily = NothingFonts.Mono,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.0.sp,
                    color = NothingColors.GreyDim,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NothingPillButton(
                        text = "Save",
                        onClick = { onSave(label, focusMinutes, breakMinutes, totalMinutes, false) },
                        style = NothingButtonStyle.GHOST_HAIRLINE,
                        height = 50.dp,
                        modifier = Modifier.weight(0.40f)
                    )
                    NothingPillButton(
                        text = if (editingPreset == null) "Save & Start" else "Start",
                        onClick = { onSave(label, focusMinutes, breakMinutes, totalMinutes, true) },
                        style = NothingButtonStyle.PRIMARY_INVERTED,
                        height = 50.dp,
                        modifier = Modifier.weight(0.60f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SimplifiedTimerStepperRow(
    label: String,
    valueText: String,
    onInc: () -> Boolean,
    onDec: () -> Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = NothingFonts.Sans,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = NothingColors.White,
            modifier = Modifier.weight(1f)
        )

        // Centered pill value badge
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(74.dp)
                .height(38.dp)
                .clip(CircleShape)
                .background(NothingColors.Surface1)
                .border(1.dp, NothingColors.HairlineStrong, CircleShape)
        ) {
            Text(
                text = com.brainguard.app.ui.components.annotatedDotNumbers(
                    valueText,
                    digitFontSize = 15.5.sp
                ),
                fontFamily = NothingFonts.Mono,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = NothingColors.White,
                maxLines = 1
            )
        }

        Spacer(Modifier.width(14.dp))

        // Vertical up/down chevron stepper pill with tap + hold-to-accelerate & haptics
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .width(38.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(NothingColors.Surface2)
                .border(1.dp, NothingColors.Hairline, RoundedCornerShape(19.dp))
        ) {
            RepeatHoldChevronButton(
                icon = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Increase $label",
                onStep = onInc
            )
            RepeatHoldChevronButton(
                icon = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Decrease $label",
                onStep = onDec
            )
        }
    }
}

/**
 * Tactile chevron button supporting:
 * - Single tap -> 1 step + crisp haptic.
 * - Press & hold -> waits 340ms, then smoothly accelerates (170ms -> 105ms -> 58ms)
 *   with crisp haptic ticks on each step until released or hitting the min/max clamp.
 */
@Composable
private fun RepeatHoldChevronButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onStep: () -> Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnStep by rememberUpdatedState(onStep)
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.80f else 1f,
        animationSpec = tween(durationMillis = 90, easing = NothingMotion.DecelEase),
        label = "chevronPress"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .scale(scale)
            .pointerInput(contentDescription) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true

                    // Immediate first step on press
                    if (currentOnStep()) {
                        performCrispHaptic(context, strong = false)
                    }

                    val repeatJob = scope.launch {
                        delay(340L)
                        var tick = 0
                        while (true) {
                            tick += 1
                            val changed = currentOnStep()
                            if (changed) {
                                // Subtle stronger tick every 8 fast steps to emphasize speed milestones
                                val milestone = tick >= 12 && tick % 8 == 0
                                performCrispHaptic(context, strong = milestone)
                            } else {
                                break
                            }
                            val intervalMs = when {
                                tick <= 4 -> 170L
                                tick <= 10 -> 105L
                                else -> 58L
                            }
                            delay(intervalMs)
                        }
                    }

                    try {
                        waitForUpOrCancellation()
                    } finally {
                        repeatJob.cancel()
                        pressed = false
                    }
                }
            }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = NothingColors.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

package com.brainguard.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.material.icons.rounded.PushPin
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.brainguard.app.R
import com.brainguard.app.pomodoro.AmbientCatalog
import com.brainguard.app.pomodoro.AmbientSoundItem
import com.brainguard.app.pomodoro.AmbientSoundManager
import com.brainguard.app.pomodoro.AmbientSoundState
import com.brainguard.app.pomodoro.AmbientStarterMix
import com.brainguard.app.pomodoro.FocusTodoItem
import com.brainguard.app.pomodoro.PomodoroActiveState
import com.brainguard.app.pomodoro.PomodoroManager
import com.brainguard.app.pomodoro.PomodoroPhase
import com.brainguard.app.pomodoro.PomodoroPreset
import com.brainguard.app.pomodoro.PomodoroSchedule
import com.brainguard.app.pomodoro.PomodoroStatus
import com.brainguard.app.pomodoro.PomodoroStore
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val DEFAULT_VISIBLE_SOUNDS = 8

@Immutable
private data class SoundRow(
    val key: String,
    val first: AmbientSoundItem,
    val second: AmbientSoundItem? = null
)

@Immutable
private data class SoundCardUiState(
    val isSelected: Boolean,
    val isLoading: Boolean,
    val isError: Boolean,
    val isFavorite: Boolean,
    val volume: Float
)

private fun List<AmbientSoundItem>.toSoundRows(prefix: String): List<SoundRow> {
    if (isEmpty()) return emptyList()
    val result = ArrayList<SoundRow>((size + 1) / 2)
    var i = 0
    while (i < size) {
        val first = this[i]
        val second = if (i + 1 < size) this[i + 1] else null
        val key = if (second != null) "${prefix}_${first.id}_${second.id}" else "${prefix}_${first.id}"
        result.add(SoundRow(key = key, first = first, second = second))
        i += 2
    }
    return result
}

private val FullCategoryRows: Map<String, List<SoundRow>> = AmbientCatalog.categories.associate { cat ->
    cat.id to cat.sounds.toSoundRows("row_${cat.id}")
}

private val CollapsedCategoryRows: Map<String, List<SoundRow>> = AmbientCatalog.categories.associate { cat ->
    cat.id to cat.sounds.take(DEFAULT_VISIBLE_SOUNDS).toSoundRows("row_${cat.id}")
}

private val OverflowSoundIds: Map<String, Set<String>> = AmbientCatalog.categories
    .filter { it.sounds.size > DEFAULT_VISIBLE_SOUNDS }
    .associate { cat ->
        cat.id to cat.sounds.drop(DEFAULT_VISIBLE_SOUNDS).mapTo(HashSet()) { it.id }
    }

private val SOUNDWAVE_BAR_HEIGHTS = floatArrayOf(0.28f, 0.52f, 0.80f, 1.0f, 0.72f, 0.48f, 0.26f)
private val PopoverShape = RoundedCornerShape(10.dp)
private val EmptyStringSet: Set<String> = emptySet()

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
    val configuration = LocalConfiguration.current

    // Collect without `by` delegation so FocusScreen's root body never reads full state objects!
    val activeStateState = pomodoroManager.activeState.collectAsState()
    val ambientStateState = ambientSoundManager.state.collectAsState()
    val presetsState = pomodoroManager.presets.collectAsState()
    val pinnedIdsState = pomodoroManager.pinnedPresetIds.collectAsState()
    val ambientStateProvider: () -> AmbientSoundState = remember(ambientStateState) {
        { ambientStateState.value }
    }
    val pinnedPresets by remember(presetsState, pinnedIdsState) {
        derivedStateOf {
            val byId = presetsState.value.associateBy { it.id }
            pinnedIdsState.value.mapNotNull { byId[it] }.take(PomodoroStore.MAX_PINNED_TIMERS)
        }
    }

    // Hero-expand / reverse-collapse shared-element transition state
    val miniCircleBounds = remember { mutableStateMapOf<String, Rect>() }
    var rootPosInRoot by remember { mutableStateOf(Offset.Zero) }
    var isHeroTransitionActive by remember { mutableStateOf(false) }
    var flyingPreset by remember { mutableStateOf<PomodoroPreset?>(null) }
    var flyingStartRect by remember { mutableStateOf<Rect?>(null) }
    var flyingClockText by remember { mutableStateOf("25:00") }
    var flyingRingColor by remember { mutableStateOf(NothingColors.White) }
    var collapsingActiveSnapshot by remember { mutableStateOf<PomodoroActiveState?>(null) }
    val heroAnimProgress = remember { Animatable(0f) }
    var heroTransitionJob by remember { mutableStateOf<Job?>(null) }

    var showMixPopover by remember { mutableStateOf(false) }
    var showActiveSoundsPopover by remember { mutableStateOf(false) }
    var showAddPlaylistPopover by remember { mutableStateOf(false) }
    var showMenuPopover by remember { mutableStateOf(false) }
    var showPresetsDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showTodoDialog by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }

    var rootWidthPx by remember { mutableIntStateOf(0) }
    var rootHeightPx by remember { mutableIntStateOf(0) }

    val listState = rememberLazyListState()
    val activeStatus by remember(activeStateState) {
        derivedStateOf { activeStateState.value?.status }
    }
    val isPomodoroRunning = activeStatus != null && activeStatus != PomodoroStatus.COMPLETED
    val isPomodoroCompleted = activeStatus == PomodoroStatus.COMPLETED

    // Single shared 1,000 ms tick source for both dial progress and morphing clock (stopped when paused/idle)
    val sharedNowMillisState = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val sharedTickKey = activeStateState.value?.let { Triple(it.status, it.presetId, it.segmentEndTimeMillis) }
    LaunchedEffect(sharedTickKey) {
        val snap = activeStateState.value
        sharedNowMillisState.longValue = System.currentTimeMillis()
        while (snap != null && snap.status == PomodoroStatus.RUNNING) {
            val now = System.currentTimeMillis()
            sharedNowMillisState.longValue = now
            val rem = snap.segmentRemainingAt(now)
            if (rem <= 0L) break
            val delayMs = (rem % 1000L).let { if (it in 50L..1000L) it else 1000L }
            delay(delayMs)
        }
        sharedNowMillisState.longValue = System.currentTimeMillis()
    }
    val sharedNowMillisProvider: () -> Long = remember(sharedNowMillisState) {
        { sharedNowMillisState.longValue }
    }

    val favoriteOrder by remember(ambientStateState) {
        derivedStateOf { ambientStateState.value.favoriteOrder }
    }
    val favRows = remember(favoriteOrder) {
        favoriteOrder.mapNotNull { AmbientCatalog.byId[it] }.toSoundRows("fav_row")
    }

    LaunchedEffect(activeStatus) {
        pomodoroManager.ensureServiceSynced()
    }

    LaunchedEffect(showActiveSoundsPopover) {
        if (!showActiveSoundsPopover) showAddPlaylistPopover = false
    }

    val gesturesBlocked by rememberUpdatedState(
        searchExpanded ||
            showMixPopover ||
            showActiveSoundsPopover ||
            showAddPlaylistPopover ||
            showMenuPopover ||
            showPresetsDialog ||
            showSleepTimerDialog ||
            showTodoDialog ||
            panelController.isTargetOpen
    )

    BackHandler(enabled = searchExpanded || showMixPopover || showActiveSoundsPopover || showAddPlaylistPopover || showMenuPopover || showPresetsDialog || showSleepTimerDialog || showTodoDialog) {
        when {
            showPresetsDialog || showSleepTimerDialog || showTodoDialog -> {
                showPresetsDialog = false
                showSleepTimerDialog = false
                showTodoDialog = false
            }
            showAddPlaylistPopover -> {
                showAddPlaylistPopover = false
            }
            searchExpanded -> {
                searchExpanded = false
                searchQuery = ""
            }
            else -> {
                showMixPopover = false
                showActiveSoundsPopover = false
                showAddPlaylistPopover = false
                showMenuPopover = false
            }
        }
    }

    // Stable callbacks passed straight through to MoodistSoundCard with zero per-row wrapping
    val onToggleSound = remember(ambientSoundManager) {
        { id: String -> ambientSoundManager.toggleSound(id) }
    }
    val onToggleFav = remember(ambientSoundManager) {
        { id: String -> ambientSoundManager.toggleFavorite(id) }
    }
    val onVolumeChange = remember(ambientSoundManager) {
        { id: String, vol: Float -> ambientSoundManager.setSoundVolume(id, vol) }
    }

    val maxWidthDp = if (rootWidthPx > 0) with(density) { rootWidthPx.toDp() } else configuration.screenWidthDp.dp
    val maxHeightDp = if (rootHeightPx > 0) with(density) { rootHeightPx.toDp() } else configuration.screenHeightDp.dp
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

    // Isolate the > 0 boundary via derivedStateOf so scrolling past rows 1..42 never invalidates chrome
    val isPastHeroState = remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }
    val scrollPxProvider: () -> Float = remember(listState, isPastHeroState, heroHeightPx) {
        {
            if (isPastHeroState.value) {
                heroHeightPx
            } else {
                listState.firstVisibleItemScrollOffset.toFloat()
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

    // Hero dial positioned cleanly over the hero headline area (matching user layout sketch)
    // so the 204dp ring sits high and the 4 controls sit right above the pinned mini-timer row.
    val dialBlockTopDp = statusBarTopDp + topBarHeightDp + 18.dp
    val dialCenterYPx = with(density) { (dialBlockTopDp + 138.dp).toPx() }

    val heroTextTopDp = (maxHeightDp * 0.22f).coerceAtLeast(statusBarTopDp + 76.dp)
    val miniRowTopGapDp = ((heroHeightDp - 23.dp - (heroTextTopDp + 132.dp) - MINI_TIMER_DIAMETER_DP) / 2f)
        .coerceIn(28.dp, 68.dp)
    val heroDialDiameterPx = with(density) { HERO_DIAL_DIAMETER_DP.toPx() }
    val miniDiameterPx = with(density) { MINI_TIMER_DIAMETER_DP.toPx() }
    val miniGapPx = with(density) { MINI_TIMER_GAP_DP.toPx() }
    val menuMaxHeightDp = (maxHeightDp - 326.dp).coerceAtLeast(220.dp)

    fun fallbackMiniRectFor(presetId: String): Rect {
        val count = pinnedPresets.size.coerceAtLeast(1)
        val idx = pinnedPresets.indexOfFirst { it.id == presetId }.coerceAtLeast(0)
        val totalW = count * miniDiameterPx + (count - 1) * miniGapPx
        val startLeft = (maxWidthPx - totalW) / 2f + idx * (miniDiameterPx + miniGapPx)
        val top = with(density) { (heroTextTopDp + 132.dp + miniRowTopGapDp).toPx() }
        return Rect(startLeft, top, startLeft + miniDiameterPx, top + miniDiameterPx)
    }

    fun launchExpandFromMini(preset: PomodoroPreset) {
        if (isHeroTransitionActive) return
        val firstDur = preset.segments.firstOrNull()?.durationMillis ?: (preset.focusMinutes * 60_000L)
        val localStart = miniCircleBounds[preset.id]?.translate(-rootPosInRoot) ?: fallbackMiniRectFor(preset.id)
        performCrispHaptic(context, strong = true)
        heroTransitionJob?.cancel()
        collapsingActiveSnapshot = null
        flyingPreset = preset
        flyingStartRect = localStart
        flyingClockText = PomodoroSchedule.formatClock(firstDur)
        flyingRingColor = NothingColors.White
        isHeroTransitionActive = true
        heroTransitionJob = scope.launch {
            heroAnimProgress.snapTo(0f)
            if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                launch { listState.animateScrollToItem(0) }
            }
            pomodoroManager.startPreset(preset)
            heroAnimProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 340, easing = NothingMotion.DecelEase)
            )
            isHeroTransitionActive = false
            flyingPreset = null
            flyingStartRect = null
        }
    }

    fun launchCollapseFromActive(cur: PomodoroActiveState) {
        if (isHeroTransitionActive) return
        val pinnedTarget = pinnedPresets.firstOrNull { it.id == cur.presetId }
        val now = System.currentTimeMillis()
        val clockText = if (cur.status == PomodoroStatus.RINGING) {
            "00:00"
        } else {
            PomodoroSchedule.formatClock(cur.segmentRemainingAt(now))
        }
        val ringCol = when {
            cur.status == PomodoroStatus.RINGING -> NothingColors.Red
            cur.currentSegment?.phase == PomodoroPhase.BREAK -> NothingColors.Yellow
            else -> NothingColors.White
        }
        heroTransitionJob?.cancel()
        collapsingActiveSnapshot = cur
        flyingClockText = clockText
        flyingRingColor = ringCol
        if (pinnedTarget != null) {
            flyingPreset = pinnedTarget
            flyingStartRect = miniCircleBounds[pinnedTarget.id]?.translate(-rootPosInRoot)
                ?: fallbackMiniRectFor(pinnedTarget.id)
        } else {
            // Unpinned while expanded: smoothly fade out without flying back to a missing slot
            flyingPreset = null
            flyingStartRect = null
        }
        isHeroTransitionActive = true
        heroTransitionJob = scope.launch {
            heroAnimProgress.snapTo(1f)
            pomodoroManager.stopAndDismiss()
            heroAnimProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = if (pinnedTarget != null) 300 else 220,
                    easing = NothingMotion.StandardEase
                )
            )
            isHeroTransitionActive = false
            flyingPreset = null
            flyingStartRect = null
            collapsingActiveSnapshot = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NothingColors.Black)
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    rootPosInRoot = coords.positionInRoot()
                }
            }
            .onSizeChanged { sz ->
                if (sz.width > 0 && sz.width != rootWidthPx) rootWidthPx = sz.width
                if (sz.height > 0 && sz.height != rootHeightPx) rootHeightPx = sz.height
            }
            .pointerInput(panelController) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (gesturesBlocked) return@awaitEachGesture
                    var totalX = 0f
                    var totalY = 0f
                    var draggingPanel = false
                    var velocityTracker: VelocityTracker? = null
                    var dragChannel: Channel<Float>? = null
                    var snapJob: Job? = null

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val changes = event.changes
                            var change: PointerInputChange? = null
                            for (i in changes.indices) {
                                if (changes[i].id == down.id) {
                                    change = changes[i]
                                    break
                                }
                            }
                            if (change == null) break
                            if (!change.pressed) {
                                if (draggingPanel) {
                                    val vx = velocityTracker?.calculateVelocity()?.x ?: 0f
                                    dragChannel?.close()
                                    dragChannel = null
                                    snapJob?.cancel()
                                    snapJob = null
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

                            if (!draggingPanel) {
                                if (abs(totalY) > slop && abs(totalY) > abs(totalX)) {
                                    // Vertical scroll belongs to LazyColumn
                                    break
                                }
                                if (totalX > slop && abs(totalX) > abs(totalY) * 1.2f) {
                                    draggingPanel = true
                                    change.consume()
                                    velocityTracker = VelocityTracker().also {
                                        it.addPosition(down.uptimeMillis, down.position)
                                        it.addPosition(change.uptimeMillis, change.position)
                                    }
                                    val ch = Channel<Float>(Channel.CONFLATED)
                                    dragChannel = ch
                                    snapJob = scope.launch {
                                        for (target in ch) {
                                            panelController.snapTo(target)
                                        }
                                    }
                                    val width = panelController.panelWidthPx.coerceAtLeast(1f)
                                    ch.trySend((totalX / width).coerceIn(0f, 1f))
                                }
                            } else {
                                change.consume()
                                velocityTracker?.addPosition(change.uptimeMillis, change.position)
                                val width = panelController.panelWidthPx.coerceAtLeast(1f)
                                dragChannel?.trySend((totalX / width).coerceIn(0f, 1f))
                            }
                        }
                    } finally {
                        dragChannel?.close()
                        snapJob?.cancel()
                    }
                }
            }
    ) {
        // Scrollable full Focus page: Hero -> Favorites -> 8 Moodist categories (84 sounds)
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

                    val currentActive = activeStateState.value
                    val activeOrCollapsing = if (isPomodoroRunning && currentActive != null) {
                        currentActive
                    } else if (isHeroTransitionActive && collapsingActiveSnapshot != null) {
                        collapsingActiveSnapshot
                    } else {
                        null
                    }
                    val showIdleLayer = activeOrCollapsing == null || isHeroTransitionActive
                    val idleLayerAlphaProvider: () -> Float = remember(isHeroTransitionActive, heroAnimProgress, collapseProgressProvider) {
                        {
                            val scrollFade = (1f - collapseProgressProvider() * 1.4f).coerceIn(0f, 1f)
                            val transitionFade = if (isHeroTransitionActive) (1f - heroAnimProgress.value).coerceIn(0f, 1f) else 1f
                            scrollFade * transitionFade
                        }
                    }

                    val todos = ambientStateState.value.todos
                    val hasTodos = todos.isNotEmpty()
                    val allTodosDone = hasTodos && todos.all { it.done }
                    var todoClearing by remember { mutableStateOf(false) }
                    val todoBatchAlpha = remember { Animatable(1f) }

                    LaunchedEffect(allTodosDone, showTodoDialog, todos.size) {
                        if (allTodosDone && !showTodoDialog) {
                            delay(480L)
                            todoClearing = true
                            todoBatchAlpha.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(
                                    durationMillis = 300,
                                    easing = NothingMotion.DecelEase
                                )
                            )
                            ambientSoundManager.clearCompletedTodos()
                            todoClearing = false
                            todoBatchAlpha.snapTo(1f)
                        } else {
                            todoClearing = false
                            todoBatchAlpha.snapTo(1f)
                        }
                    }

                    val heroCopyPresence by animateFloatAsState(
                        targetValue = if (hasTodos) 0f else 1f,
                        animationSpec = tween(
                            durationMillis = if (hasTodos) 180 else 320,
                            easing = NothingMotion.DecelEase
                        ),
                        label = "heroCopyPresence"
                    )
                    val drawerTimerT by animateFloatAsState(
                        targetValue = if (isPomodoroRunning) 1f else 0f,
                        animationSpec = tween(
                            durationMillis = 340,
                            easing = NothingMotion.DecelEase
                        ),
                        label = "todoDrawerTimerT"
                    )
                    val latestDrawerTimerT = rememberUpdatedState(drawerTimerT)
                    val todoDropTProvider: () -> Float = remember(isHeroTransitionActive, heroAnimProgress) {
                        {
                            if (isHeroTransitionActive) {
                                heroAnimProgress.value.coerceIn(0f, 1f)
                            } else {
                                latestDrawerTimerT.value
                            }
                        }
                    }

                    val idleTodoCenterYPx = with(density) { (heroTextTopDp + 66.dp).toPx() }
                    val todoControlsBottomDp = dialBlockTopDp + 312.dp
                    val todoPlayTopDp = heroHeightDp - 23.dp
                    val todoGapDp = (todoPlayTopDp - todoControlsBottomDp).coerceAtLeast(64.dp)
                    val compactTodoCenterYPx = with(density) { (todoControlsBottomDp + todoGapDp / 2f).toPx() }
                    val todoCompactScale = ((todoGapDp - 22.dp) / 148.dp).coerceIn(0.64f, 0.78f)

                    if (isPomodoroCompleted && currentActive != null && !isHeroTransitionActive) {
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
                    } else {
                        // Idle hero headline + 84 ambient sounds badge + centered pinned mini-timers row
                        if (showIdleLayer) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .padding(top = heroTextTopDp, start = 24.dp, end = 24.dp)
                            ) {
                                FocusHeroIdleCopy(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            alpha = idleLayerAlphaProvider() * heroCopyPresence
                                        }
                                )
                                if (pinnedPresets.isNotEmpty()) {
                                    Spacer(Modifier.height(miniRowTopGapDp))
                                    PinnedMiniTimersRow(
                                        pinnedPresets = pinnedPresets,
                                        hiddenPresetId = if (isHeroTransitionActive) flyingPreset?.id else null,
                                        otherAlphaProvider = idleLayerAlphaProvider,
                                        interactionEnabled = !isPomodoroRunning && !isHeroTransitionActive && !gesturesBlocked,
                                        onBoundsChanged = { id, rect -> miniCircleBounds[id] = rect },
                                        onTapPreset = { preset -> launchExpandFromMini(preset) },
                                        onUnpinPreset = { id -> pomodoroManager.unpinPreset(id) }
                                    )
                                }
                            }
                        }

                        // Expanded Pomodoro dial (seamless ring handoff with HeroExpandFlyingTimer)
                        if (activeOrCollapsing != null) {
                            val usingFlyingRing = isHeroTransitionActive && flyingPreset != null && flyingStartRect != null
                            val dialChromeAlphaProvider: () -> Float = remember(isHeroTransitionActive, heroAnimProgress) {
                                {
                                    if (isHeroTransitionActive) {
                                        ((heroAnimProgress.value - 0.30f) / 0.70f).coerceIn(0f, 1f)
                                    } else {
                                        1f
                                    }
                                }
                            }
                            SharedTickHeroMergedPomodoroDial(
                                state = activeOrCollapsing,
                                nowMillisProvider = sharedNowMillisProvider,
                                hideRing = usingFlyingRing,
                                chromeAlphaProvider = dialChromeAlphaProvider,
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
                                    launchCollapseFromActive(activeOrCollapsing)
                                },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = dialBlockTopDp)
                                    .graphicsLayer {
                                        val p = collapseProgressProvider()
                                        val scrollAlpha = (1f - p * 1.65f).coerceIn(0f, 1f)
                                        val unpinnedFade = if (isHeroTransitionActive && !usingFlyingRing) {
                                            heroAnimProgress.value.coerceIn(0f, 1f)
                                        } else {
                                            1f
                                        }
                                        alpha = scrollAlpha * unpinnedFade
                                        val s = 1f - p * 0.22f
                                        scaleX = s
                                        scaleY = s
                                    }
                            )
                        }

                        // Minimal plain-text Focus todo list: sits in hero headline slot when idle,
                        // drops down compactly between timer controls and Play button when a timer runs.
                        if (hasTodos) {
                            FocusHeroTodoOverlay(
                                todos = todos,
                                idleCenterYPx = idleTodoCenterYPx,
                                compactCenterYPx = compactTodoCenterYPx,
                                compactScale = todoCompactScale,
                                dropTProvider = todoDropTProvider,
                                batchAlphaProvider = { todoBatchAlpha.value },
                                scrollAlphaProvider = {
                                    (1f - collapseProgressProvider() * 1.5f).coerceIn(0f, 1f)
                                },
                                interactionEnabled = !todoClearing && !gesturesBlocked,
                                onToggleTodo = { id ->
                                    performCrispHaptic(context, strong = false)
                                    ambientSoundManager.toggleTodo(id)
                                },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .zIndex(2f)
                            )
                        }
                    }
                }
            }

            // Dynamic Favorites section positioned cleanly below the initial hero viewport
            val initialCatalogTopSpacing = (maxHeightDp * 0.25f).coerceAtLeast(180.dp)
            if (favRows.isNotEmpty()) {
                item(key = "cat_header_favorites", contentType = "cat_header") {
                    MoodistCategoryHeader(
                        title = "Favorites",
                        icon = Icons.Rounded.Favorite,
                        stemHeight = 46.dp,
                        topSpacing = initialCatalogTopSpacing
                    )
                }
                items(
                    items = favRows,
                    key = { row -> "fav_${row.key}" },
                    contentType = { "sound_row" }
                ) { row ->
                    SoundCardGridRow(
                        row = row,
                        ambientStateProvider = ambientStateProvider,
                        onToggle = onToggleSound,
                        onToggleFavorite = onToggleFav,
                        onVolumeChange = onVolumeChange
                    )
                }
            }

            // Complete 8-category Moodist catalog (84 sounds)
            AmbientCatalog.categories.forEachIndexed { catIndex, category ->
                val headerTopSpacing = if (catIndex == 0 && favRows.isEmpty()) initialCatalogTopSpacing else 10.dp
                item(key = "cat_header_${category.id}", contentType = "cat_header") {
                    MoodistCategoryHeader(
                        title = category.title,
                        icon = category.icon,
                        stemHeight = 48.dp,
                        topSpacing = headerTopSpacing
                    )
                }

                val isExpanded = expandedCategories[category.id] == true
                val overflowIds = OverflowSoundIds[category.id]
                val hasOverflow = overflowIds != null
                val soundRows = if (hasOverflow && !isExpanded) {
                    CollapsedCategoryRows[category.id].orEmpty()
                } else {
                    FullCategoryRows[category.id].orEmpty()
                }

                items(
                    items = soundRows,
                    key = { row -> row.key },
                    contentType = { "sound_row" }
                ) { row ->
                    SoundCardGridRow(
                        row = row,
                        ambientStateProvider = ambientStateProvider,
                        onToggle = onToggleSound,
                        onToggleFavorite = onToggleFav,
                        onVolumeChange = onVolumeChange
                    )
                }

                if (overflowIds != null) {
                    item(key = "show_more_${category.id}", contentType = "show_more") {
                        MoodistShowMoreSlot(
                            expanded = isExpanded,
                            overflowIds = overflowIds,
                            ambientStateProvider = ambientStateProvider,
                            onClick = { expandedCategories[category.id] = !isExpanded }
                        )
                    }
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
        val usingFlyingRingOverlay = isHeroTransitionActive && flyingPreset != null && flyingStartRect != null
        val clockActiveForSlot = activeStateState.value
            ?: if (isHeroTransitionActive && !usingFlyingRingOverlay) collapsingActiveSnapshot else null
        if (clockActiveForSlot != null && clockActiveForSlot.status != PomodoroStatus.COMPLETED && !searchExpanded && !usingFlyingRingOverlay) {
            FocusMorphingClockText(
                activeState = clockActiveForSlot,
                nowMillisProvider = sharedNowMillisProvider,
                maxWidthPx = maxWidthPx,
                dialCenterYPx = dialCenterYPx,
                topBarCenterYPx = topBarCenterYPx,
                collapseProgressProvider = collapseProgressProvider,
                extraAlphaProvider = {
                    if (isHeroTransitionActive) heroAnimProgress.value.coerceIn(0f, 1f) else 1f
                }
            )
        }

        // Seamless flying ring + cross-fading dot-matrix digits during pinned mini-timer expand/collapse
        val activeFlyingPreset = flyingPreset
        val activeFlyingStartRect = flyingStartRect
        if (usingFlyingRingOverlay && activeFlyingPreset != null && activeFlyingStartRect != null && !searchExpanded) {
            HeroExpandFlyingTimer(
                preset = activeFlyingPreset,
                clockText = flyingClockText,
                ringColor = flyingRingColor,
                startRect = activeFlyingStartRect,
                endCenter = Offset(maxWidthPx / 2f, dialCenterYPx),
                endDiameterPx = heroDialDiameterPx,
                progressProvider = { heroAnimProgress.value }
            )
        }

        // Persistent Play/Pause pill: starts centered at 3/4 height, sticks to top via offset+scale only
        if (!searchExpanded) {
            FocusStickyPlayButton(
                ambientStateProvider = ambientStateProvider,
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
        if (searchExpanded || showMixPopover || showActiveSoundsPopover || showAddPlaylistPopover || showMenuPopover) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (searchExpanded) Color.Black.copy(alpha = 0.55f) else Color.Transparent)
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        onClick = {
                            if (showAddPlaylistPopover && !searchExpanded && !showMixPopover && !showMenuPopover) {
                                showAddPlaylistPopover = false
                            } else {
                                searchExpanded = false
                                searchQuery = ""
                                showMixPopover = false
                                showActiveSoundsPopover = false
                                showAddPlaylistPopover = false
                                showMenuPopover = false
                            }
                        }
                    )
            )
        }

        // Expanding top-right Search button (same 42.dp diameter) + live 84-sound suggestions
        FocusSearchBarHost(
            expanded = searchExpanded,
            query = searchQuery,
            maxExpandedWidth = (maxWidthDp - 32.dp).coerceAtLeast(220.dp),
            maxDropdownHeight = (maxHeightDp * 0.48f).coerceAtLeast(220.dp),
            ambientStateProvider = ambientStateProvider,
            onExpand = {
                showMixPopover = false
                showActiveSoundsPopover = false
                showAddPlaylistPopover = false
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

        // "Play a mix" / Playlists popover anchored above the bottom-right 3-icon stack
        AnimatedVisibility(
            visible = showMixPopover,
            enter = fadeIn(tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase)),
            exit = fadeOut(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 248.dp)
        ) {
            val ambientState = ambientStateState.value
            PlayAMixPopover(
                mixes = ambientSoundManager.allMixes(ambientState),
                ambientState = ambientState,
                maxHeight = menuMaxHeightDp,
                onSelectMix = { mix ->
                    performCrispHaptic(context, strong = true)
                    if (ambientState.activeMixId == mix.id && ambientState.isPlaying) {
                        ambientSoundManager.togglePlayPause()
                    } else {
                        ambientSoundManager.playMix(mix)
                    }
                    showMixPopover = false
                },
                onDeleteCustomMix = { mixId ->
                    ambientSoundManager.deleteMix(mixId)
                }
            )
        }

        // Wider Active sounds popover + compact "Add to playlist" popup stacked directly above it
        val activePopupWidthDp = (maxWidthDp * 0.84f).coerceIn(280.dp, 380.dp)
        val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val imeBottomDp = with(density) { WindowInsets.ime.getBottom(density).toDp() }
        val activeStackBottomDp = if (imeBottomDp > navBottomDp) {
            imeBottomDp + 16.dp
        } else {
            navBottomDp + 248.dp
        }
        val effectiveActiveMaxHeight = if (imeBottomDp > navBottomDp) {
            (maxHeightDp - activeStackBottomDp - statusBarTopDp - 130.dp).coerceAtLeast(110.dp)
        } else {
            menuMaxHeightDp
        }

        AnimatedVisibility(
            visible = showActiveSoundsPopover,
            enter = fadeIn(tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase)),
            exit = fadeOut(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = activeStackBottomDp)
        ) {
            val ambientState = ambientStateState.value
            var activeCardHeightPx by remember { mutableIntStateOf(0) }
            val pillGapDp = 8.dp
            val pillGapPx = with(density) { pillGapDp.roundToPx() }
            val slideExtraPx = with(density) { 18.dp.roundToPx() }
            val pillBottomPadDp = with(density) { (activeCardHeightPx + pillGapPx).toDp() }

            Box(contentAlignment = Alignment.BottomEnd) {
                // Pill input + SAVE float at zIndex 0f behind ActiveSoundsPopover so they emerge
                // vertically straight from beneath the menu's top edge.
                Box(
                    modifier = Modifier
                        .zIndex(0f)
                        .padding(bottom = pillBottomPadDp)
                ) {
                    AnimatedVisibility(
                        visible = showAddPlaylistPopover,
                        enter = slideInVertically(
                            animationSpec = tween(durationMillis = 260, easing = NothingMotion.DecelEase),
                            initialOffsetY = { fullHeight -> fullHeight + pillGapPx + slideExtraPx }
                        ) + fadeIn(
                            animationSpec = tween(durationMillis = 150, easing = NothingMotion.DecelEase)
                        ),
                        exit = slideOutVertically(
                            animationSpec = tween(durationMillis = 200, easing = NothingMotion.StandardEase),
                            targetOffsetY = { fullHeight -> fullHeight + pillGapPx + slideExtraPx }
                        ) + fadeOut(
                            animationSpec = tween(durationMillis = 140, easing = NothingMotion.StandardEase)
                        )
                    ) {
                        AddToPlaylistPopover(
                            width = activePopupWidthDp,
                            hasActiveSound = ambientState.hasActiveSound,
                            onSave = { name ->
                                if (ambientSoundManager.saveCurrentAsPreset(name)) {
                                    performCrispHaptic(context, strong = true)
                                    showAddPlaylistPopover = false
                                    Toast.makeText(context, "Saved \"$name\"", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                }

                ActiveSoundsPopover(
                    width = activePopupWidthDp,
                    maxHeight = effectiveActiveMaxHeight,
                    ambientState = ambientState,
                    onVolumeChange = onVolumeChange,
                    onAddToPlaylistClick = {
                        performCrispHaptic(context, strong = false)
                        showAddPlaylistPopover = !showAddPlaylistPopover
                    },
                    onRemoveSound = { soundId ->
                        performCrispHaptic(context, strong = false)
                        ambientSoundManager.unselectSound(soundId)
                    },
                    onCloseAll = {
                        performCrispHaptic(context, strong = true)
                        ambientSoundManager.stopAllAndClear()
                        showAddPlaylistPopover = false
                        showActiveSoundsPopover = false
                    },
                    modifier = Modifier
                        .zIndex(1f)
                        .onSizeChanged { activeCardHeightPx = it.height }
                )
            }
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
            val ambientState = ambientStateState.value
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

        // Bottom-right vertical icon stack isolated so selectedVolumes.size never recomposes FocusScreen
        FocusBottomRightStack(
            ambientStateProvider = ambientStateProvider,
            showMixPopover = showMixPopover,
            showActiveSoundsPopover = showActiveSoundsPopover,
            showMenuPopover = showMenuPopover,
            onToggleMix = {
                showActiveSoundsPopover = false
                showMenuPopover = false
                searchExpanded = false
                showMixPopover = !showMixPopover
            },
            onToggleActive = {
                showMixPopover = false
                showMenuPopover = false
                searchExpanded = false
                showActiveSoundsPopover = !showActiveSoundsPopover
            },
            onToggleMenu = {
                showMixPopover = false
                showActiveSoundsPopover = false
                searchExpanded = false
                showMenuPopover = !showMenuPopover
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 74.dp)
        )
    }

    if (showPresetsDialog) {
        YourPresetsDialog(
            ambientSoundManager = ambientSoundManager,
            ambientState = ambientStateState.value,
            onDismiss = { showPresetsDialog = false }
        )
    }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            ambientSoundManager = ambientSoundManager,
            ambientState = ambientStateState.value,
            onDismiss = { showSleepTimerDialog = false }
        )
    }

    if (showTodoDialog) {
        TodoChecklistDialog(
            ambientSoundManager = ambientSoundManager,
            ambientState = ambientStateState.value,
            onDismiss = { showTodoDialog = false }
        )
    }
}

@Composable
private fun FocusMorphingClockSlot(
    activeStateState: State<PomodoroActiveState?>,
    maxWidthPx: Float,
    dialCenterYPx: Float,
    topBarCenterYPx: Float,
    collapseProgressProvider: () -> Float,
    nowMillisProvider: () -> Long = { System.currentTimeMillis() }
) {
    val currentActive = activeStateState.value ?: return
    FocusMorphingClockText(
        activeState = currentActive,
        nowMillisProvider = nowMillisProvider,
        maxWidthPx = maxWidthPx,
        dialCenterYPx = dialCenterYPx,
        topBarCenterYPx = topBarCenterYPx,
        collapseProgressProvider = collapseProgressProvider
    )
}

@Composable
private fun FocusSearchBarHost(
    expanded: Boolean,
    query: String,
    maxExpandedWidth: Dp,
    maxDropdownHeight: Dp,
    ambientStateProvider: () -> AmbientSoundState,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectSound: (AmbientSoundItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // When collapsed, do NOT read ambientStateProvider() so sound/volume/fav changes never touch search
    val selectedIds = if (expanded) {
        val ids by remember(ambientStateProvider) {
            derivedStateOf { ambientStateProvider().selectedVolumes.keys }
        }
        ids
    } else {
        EmptyStringSet
    }
    val favoriteIds = if (expanded) {
        val ids by remember(ambientStateProvider) {
            derivedStateOf { ambientStateProvider().favoriteIds }
        }
        ids
    } else {
        EmptyStringSet
    }

    ExpandingFocusSearchBar(
        expanded = expanded,
        query = query,
        maxExpandedWidth = maxExpandedWidth,
        maxDropdownHeight = maxDropdownHeight,
        allSounds = AmbientCatalog.allSounds,
        selectedIds = selectedIds,
        favoriteIds = favoriteIds,
        onExpand = onExpand,
        onCollapse = onCollapse,
        onQueryChange = onQueryChange,
        onSelectSound = onSelectSound,
        onToggleFavorite = onToggleFavorite,
        modifier = modifier
    )
}

@Composable
private fun MoodistShowMoreSlot(
    expanded: Boolean,
    overflowIds: Set<String>,
    ambientStateProvider: () -> AmbientSoundState,
    onClick: () -> Unit
) {
    val hasHiddenActive = if (!expanded) {
        val active by remember(overflowIds, ambientStateProvider) {
            derivedStateOf {
                val volumes = ambientStateProvider().selectedVolumes
                overflowIds.any { it in volumes }
            }
        }
        active
    } else {
        false
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth()
    ) {
        MoodistShowMoreButton(
            expanded = expanded,
            hasHiddenActive = hasHiddenActive,
            onClick = onClick
        )
    }
}

@Composable
private fun FocusBottomRightStack(
    ambientStateProvider: () -> AmbientSoundState,
    showMixPopover: Boolean,
    showActiveSoundsPopover: Boolean,
    showMenuPopover: Boolean,
    onToggleMix: () -> Unit,
    onToggleActive: () -> Unit,
    onToggleMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeSoundCount by remember(ambientStateProvider) {
        derivedStateOf { ambientStateProvider().selectedVolumes.size }
    }

    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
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
                        onToggleMix()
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
                            onToggleActive()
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
                        onToggleMenu()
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

/**
 * Minimal plain-text todo checklist directly over the Focus hero background (no card or border).
 * - Idle: sits in the hero headline slot (replacing [FocusHeroIdleCopy]).
 * - Timer running / expanded: smoothly drops down and scales compactly into the gap between
 *   the 4 circular timer controls and the sticky Play pill button, staying fully tappable.
 */
@Composable
private fun FocusHeroTodoOverlay(
    todos: List<FocusTodoItem>,
    idleCenterYPx: Float,
    compactCenterYPx: Float,
    compactScale: Float,
    dropTProvider: () -> Float,
    batchAlphaProvider: () -> Float,
    scrollAlphaProvider: () -> Float,
    interactionEnabled: Boolean,
    onToggleTodo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var blockHeightPx by remember { mutableIntStateOf(0) }
    val enterAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        enterAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 220, easing = NothingMotion.DecelEase)
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { if (it.height > 0) blockHeightPx = it.height }
            .offset {
                val t = dropTProvider().coerceIn(0f, 1f)
                val centerY = idleCenterYPx + (compactCenterYPx - idleCenterYPx) * t
                IntOffset(0, (centerY - blockHeightPx / 2f).roundToInt())
            }
            .graphicsLayer {
                val t = dropTProvider().coerceIn(0f, 1f)
                val s = (1f + (compactScale - 1f) * t).coerceAtLeast(0.01f)
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin.Center
                alpha = (enterAlpha.value * batchAlphaProvider() * scrollAlphaProvider()).coerceIn(0f, 1f)
            }
    ) {
        Column(
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .widthIn(min = 160.dp, max = 300.dp)
                .padding(horizontal = 24.dp)
        ) {
            todos.forEach { item ->
                key(item.id) {
                    val rowInt = remember(item.id) { MutableInteractionSource() }
                    val itemAlpha by animateFloatAsState(
                        targetValue = if (item.done) 0.46f else 1f,
                        animationSpec = tween(durationMillis = 180, easing = NothingMotion.DecelEase),
                        label = "heroTodoAlpha"
                    )
                    val checkFillAlpha by animateFloatAsState(
                        targetValue = if (item.done) 1f else 0f,
                        animationSpec = tween(durationMillis = 160, easing = NothingMotion.DecelEase),
                        label = "heroTodoCheck"
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(
                                enabled = interactionEnabled,
                                interactionSource = rowInt,
                                indication = null,
                                onClick = { onToggleTodo(item.id) }
                            )
                            .padding(vertical = 4.dp, horizontal = 4.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(17.dp)
                                .clip(CircleShape)
                                .background(NothingColors.White.copy(alpha = checkFillAlpha * itemAlpha))
                                .border(
                                    width = 1.5.dp,
                                    color = NothingColors.White.copy(alpha = if (item.done) 0.55f else 0.90f),
                                    shape = CircleShape
                                )
                        ) {
                            if (checkFillAlpha > 0.05f) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = if (item.done) "Completed" else null,
                                    tint = NothingColors.Black.copy(alpha = checkFillAlpha),
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(10.dp))

                        Text(
                            text = item.text,
                            fontFamily = NothingFonts.Sans,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 18.sp,
                            color = NothingColors.White.copy(alpha = itemAlpha),
                            textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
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
    Box(modifier = Modifier.fillMaxSize()) {
        // Solid AMOLED top bar backdrop fading in via drawBehind (zero offscreen saveLayer)
        val topBarAlphaProvider: () -> Float = remember(searchExpanded, collapseProgressProvider) {
            { if (searchExpanded) 1f else ((collapseProgressProvider() - 0.62f) / 0.38f).coerceIn(0f, 1f) }
        }
        Spacer(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .drawBehind {
                    val a = topBarAlphaProvider()
                    if (a > 0f) {
                        drawRect(color = NothingColors.Black, alpha = a)
                        val lineH = 1.dp.toPx()
                        drawRect(
                            color = NothingColors.Hairline,
                            topLeft = Offset(0f, size.height - lineH),
                            size = Size(size.width, lineH),
                            alpha = a
                        )
                    }
                }
                .statusBarsPadding()
                .height(topBarHeightDp + 1.dp)
        )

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
    }
}

@Composable
private fun FocusMorphingClockText(
    activeState: PomodoroActiveState,
    nowMillisProvider: () -> Long,
    maxWidthPx: Float,
    dialCenterYPx: Float,
    topBarCenterYPx: Float,
    collapseProgressProvider: () -> Float,
    extraAlphaProvider: () -> Float = { 1f }
) {
    val density = LocalDensity.current
    var textWidthPx by remember { mutableIntStateOf(0) }
    var textHeightPx by remember { mutableIntStateOf(0) }

    val isRinging = activeState.status == PomodoroStatus.RINGING
    val nowMillis = nowMillisProvider()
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
                alpha = extraAlphaProvider().coerceIn(0f, 1f)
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

/**
 * Active Pomodoro dial driven by FocusScreen's shared 1,000 ms tick source instead of its own 500 ms loop.
 */
@Composable
private fun SharedTickHeroMergedPomodoroDial(
    state: PomodoroActiveState,
    nowMillisProvider: () -> Long,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onReset: () -> Unit,
    onStopRingAdvance: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    hideRing: Boolean = false,
    chromeAlphaProvider: () -> Float = { 1f }
) {
    val isBreak = state.currentSegment?.phase == PomodoroPhase.BREAK
    val isRinging = state.status == PomodoroStatus.RINGING
    val isRunning = state.status == PomodoroStatus.RUNNING

    val rawProgress = if (isRinging) 1f else state.segmentProgressAt(nowMillisProvider())
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        animationSpec = tween(220, easing = NothingMotion.StandardEase),
        label = "mergedDialSweep"
    )

    val ringColor = when {
        isRinging -> NothingColors.Red
        isBreak -> NothingColors.Yellow
        else -> NothingColors.White
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = state.label,
            fontFamily = NothingFonts.Sans,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = NothingColors.White.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .height(20.dp)
                .graphicsLayer { alpha = chromeAlphaProvider().coerceIn(0f, 1f) }
        )

        Spacer(Modifier.height(16.dp))

        Canvas(
            modifier = Modifier
                .size(HERO_DIAL_DIAMETER_DP)
                .graphicsLayer { alpha = if (hideRing) 0f else 1f }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 5.dp.toPx()

            drawCircle(
                color = Color.White.copy(alpha = 0.18f),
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

        Spacer(Modifier.height(22.dp))

        if (isRinging) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(50.dp)
                    .graphicsLayer { alpha = chromeAlphaProvider().coerceIn(0f, 1f) }
            ) {
                SharedDialGlassPill(
                    text = "End",
                    containerColor = Color(0x4D000000),
                    borderColor = Color.White.copy(alpha = 0.28f),
                    textColor = NothingColors.White,
                    onClick = onStop,
                    modifier = Modifier.width(104.dp)
                )
                SharedDialGlassPill(
                    text = if (state.finishSessionAfterRing) "Stop chime" else "Stop & next",
                    containerColor = NothingColors.Red.copy(alpha = 0.72f),
                    borderColor = NothingColors.Red,
                    textColor = NothingColors.White,
                    onClick = onStopRingAdvance,
                    modifier = Modifier.width(146.dp)
                )
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(50.dp)
                    .graphicsLayer { alpha = chromeAlphaProvider().coerceIn(0f, 1f) }
            ) {
                SharedDialIconButton(
                    icon = Icons.Rounded.Replay,
                    contentDescription = "Reset",
                    containerColor = Color(0x3D000000),
                    borderColor = Color.White.copy(alpha = 0.28f),
                    iconTint = NothingColors.White,
                    iconSize = 21.dp,
                    onClick = onReset
                )
                SharedDialIconButton(
                    icon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isRunning) "Pause" else "Resume",
                    containerColor = if (isBreak) NothingColors.Yellow.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.24f),
                    borderColor = if (isBreak) NothingColors.Yellow.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.45f),
                    iconTint = NothingColors.White,
                    iconSize = 25.dp,
                    onClick = if (isRunning) onPause else onResume
                )
                SharedDialIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Skip",
                    containerColor = Color(0x3D000000),
                    borderColor = Color.White.copy(alpha = 0.28f),
                    iconTint = NothingColors.White,
                    iconSize = 23.dp,
                    onClick = onSkip
                )
                SharedDialIconButton(
                    icon = Icons.Rounded.Stop,
                    contentDescription = "Stop",
                    containerColor = Color(0x3D000000),
                    borderColor = NothingColors.Red.copy(alpha = 0.55f),
                    iconTint = NothingColors.Red,
                    iconSize = 21.dp,
                    onClick = onStop
                )
            }
        }
    }
}

@Composable
private fun SharedDialIconButton(
    icon: ImageVector,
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
            .border(1.dp, borderColor, CircleShape)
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

@Composable
private fun SharedDialGlassPill(
    text: String,
    containerColor: Color,
    borderColor: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(46.dp)
            .expressivePressScale(interactionSource, 0.96f)
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Text(
            text = text,
            fontFamily = NothingFonts.Sans,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun FocusStickyPlayButton(
    ambientStateProvider: () -> AmbientSoundState,
    maxWidthPx: Float,
    heroHeightPx: Float,
    topBarCenterYPx: Float,
    scrollPxProvider: () -> Float,
    stickTProvider: () -> Float,
    onClick: () -> Unit
) {
    val isPlaying by remember(ambientStateProvider) {
        derivedStateOf { ambientStateProvider().isPlaying }
    }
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

@Composable
private fun SoundCardGridRow(
    row: SoundRow,
    ambientStateProvider: () -> AmbientSoundState,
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
        SoundCardSlot(
            item = row.first,
            ambientStateProvider = ambientStateProvider,
            onToggle = onToggle,
            onToggleFavorite = onToggleFavorite,
            onVolumeChange = onVolumeChange,
            modifier = Modifier.weight(1f)
        )
        val second = row.second
        if (second != null) {
            SoundCardSlot(
                item = second,
                ambientStateProvider = ambientStateProvider,
                onToggle = onToggle,
                onToggleFavorite = onToggleFavorite,
                onVolumeChange = onVolumeChange,
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

/**
 * Narrow per-card snapshot observer: dragging sound A's volume changes only A's [SoundCardUiState];
 * unrelated visible cards B..H return an equal value object and skip recomposition entirely.
 */
@Composable
private fun SoundCardSlot(
    item: AmbientSoundItem,
    ambientStateProvider: () -> AmbientSoundState,
    onToggle: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onVolumeChange: (String, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val id = item.id
    val cardState by remember(id, ambientStateProvider) {
        derivedStateOf {
            val s = ambientStateProvider()
            val selectedVol = s.selectedVolumes[id]
            SoundCardUiState(
                isSelected = selectedVol != null,
                isLoading = id in s.loadingIds,
                isError = id in s.errorIds,
                isFavorite = id in s.favoriteIds,
                volume = selectedVol ?: 0.50f
            )
        }
    }
    MoodistSoundCard(
        item = item,
        isSelected = cardState.isSelected,
        isLoading = cardState.isLoading,
        isError = cardState.isError,
        isFavorite = cardState.isFavorite,
        volume = cardState.volume,
        onToggle = onToggle,
        onToggleFavorite = onToggleFavorite,
        onVolumeChange = onVolumeChange,
        modifier = modifier
    )
}

/** Crisp 7-bar centered soundwave glyph matching Moodist's "84 ambient sounds" badge icon. */
@Composable
private fun SoundwaveGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = SOUNDWAVE_BAR_HEIGHTS.size
        val strokeWidth = (size.width / 13f).coerceAtLeast(1.2f)
        val step = (size.width - strokeWidth) / (count - 1).coerceAtLeast(1)
        val centerY = size.height / 2f

        for (i in 0 until count) {
            val x = strokeWidth / 2f + step * i
            val halfH = (size.height * SOUNDWAVE_BAR_HEIGHTS[i]) / 2f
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
    maxHeight: Dp,
    onSelectMix: (AmbientStarterMix) -> Unit,
    onDeleteCustomMix: (String) -> Unit
) {
    var openMixId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .width(296.dp)
            .heightIn(max = maxHeight)
            .clip(PopoverShape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.HairlineStrong, PopoverShape)
            .padding(vertical = 8.dp, horizontal = 6.dp)
    ) {
        Text(
            text = if (mixes.isEmpty()) "No playlists saved yet." else "Choose a mix, then adjust the sounds.",
            fontFamily = NothingFonts.Sans,
            fontSize = 13.sp,
            color = NothingColors.GreyDim,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .animateContentSize(
                    animationSpec = tween(
                        durationMillis = NothingMotion.EXPAND_MS,
                        easing = NothingMotion.DecelEase
                    )
                )
        ) {
            mixes.forEach { mix ->
                key(mix.id) {
                    val isThisPlaying = ambientState.activeMixId == mix.id && ambientState.isPlaying
                    val rowBg = if (isThisPlaying) NothingColors.Surface2 else NothingColors.Surface1
                    val rowContent: @Composable () -> Unit = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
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

                    SwipeablePlaylistRow(
                        itemKey = mix.id,
                        isOpen = openMixId == mix.id,
                        onOpenChange = { open ->
                            openMixId = if (open) mix.id
                            else if (openMixId == mix.id) null
                            else openMixId
                        },
                        cornerRadius = 6.dp,
                        revealCornerRadius = 10.dp,
                        backgroundColor = rowBg,
                        onClick = {
                            if (openMixId != null) {
                                openMixId = null
                            } else {
                                onSelectMix(mix)
                            }
                        },
                        onDelete = {
                            if (openMixId == mix.id) openMixId = null
                            onDeleteCustomMix(mix.id)
                        },
                        content = rowContent
                    )
                }
            }
        }
    }
}

@Composable
private fun AddToPlaylistPopover(
    width: Dp,
    hasActiveSound: Boolean,
    onSave: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val trimmed = name.trim()
    val canSave = trimmed.isNotEmpty() && hasActiveSound

    LaunchedEffect(Unit) {
        delay(40L)
        runCatching { focusRequester.requestFocus() }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.width(width)
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .clip(CircleShape)
                .background(NothingColors.Surface1)
                .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                .padding(horizontal = 16.dp)
        ) {
            if (name.isEmpty()) {
                Text(
                    text = if (hasActiveSound) "Playlist name..." else "No active sounds",
                    fontFamily = NothingFonts.Sans,
                    fontSize = 13.5.sp,
                    color = NothingColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = name,
                onValueChange = { if (it.length <= 28) name = it },
                singleLine = true,
                enabled = hasActiveSound,
                cursorBrush = SolidColor(NothingColors.White),
                textStyle = TextStyle(
                    fontFamily = NothingFonts.Sans,
                    fontSize = 13.5.sp,
                    color = NothingColors.White
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (canSave) {
                            onSave(trimmed)
                            name = ""
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        }

        NothingPillButton(
            text = "SAVE",
            style = NothingButtonStyle.PRIMARY_INVERTED,
            height = 42.dp,
            enabled = canSave,
            strongHaptic = true,
            onClick = {
                if (canSave) {
                    onSave(trimmed)
                    name = ""
                }
            },
            modifier = Modifier.widthIn(min = 84.dp)
        )
    }
}

@Composable
private fun ActiveSoundsPopover(
    width: Dp,
    maxHeight: Dp,
    ambientState: AmbientSoundState,
    onVolumeChange: (String, Float) -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onRemoveSound: (String) -> Unit,
    onCloseAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeEntries = remember(ambientState.selectedVolumes) {
        ambientState.selectedVolumes.entries.mapNotNull { (id, vol) ->
            AmbientCatalog.byId[id]?.let { item -> item to vol }
        }
    }
    val hasActive = activeEntries.isNotEmpty()
    val addPlaylistInt = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .width(width)
            .heightIn(max = maxHeight)
            .clip(PopoverShape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.HairlineStrong, PopoverShape)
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
                color = NothingColors.White,
                maxLines = 1
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(
                        interactionSource = addPlaylistInt,
                        indication = null,
                        enabled = hasActive,
                        onClick = onAddToPlaylistClick
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Add to playlist",
                    fontFamily = NothingFonts.Sans,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (hasActive) NothingColors.White else NothingColors.TextDim,
                    maxLines = 1
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add to playlist",
                    tint = if (hasActive) NothingColors.White else NothingColors.TextDim,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        if (!hasActive) {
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
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.label,
                            fontFamily = NothingFonts.Sans,
                            fontSize = 13.5.sp,
                            color = NothingColors.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(10.dp))
                        SlimVolumeSlider(
                            soundId = item.id,
                            value = volume,
                            enabled = true,
                            onValueChange = onVolumeChange,
                            modifier = Modifier.width(104.dp)
                        )
                        Spacer(Modifier.width(10.dp))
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
    Column(
        modifier = Modifier
            .width(248.dp)
            .heightIn(max = maxHeight)
            .clip(PopoverShape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.HairlineStrong, PopoverShape)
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
                color = NothingColors.GreyDim,
                maxLines = 1,
                style = TextStyle(
                    fontFamily = NothingFonts.Mono,
                    fontSize = 10.5.sp,
                    fontFeatureSettings = "tnum"
                ),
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
    val pinnedPresetIds by pomodoroManager.pinnedPresetIds.collectAsState()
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
                    var velocityTracker: VelocityTracker? = null
                    var dragChannel: Channel<Float>? = null
                    var snapJob: Job? = null

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val changes = event.changes
                            var change: PointerInputChange? = null
                            for (i in changes.indices) {
                                if (changes[i].id == down.id) {
                                    change = changes[i]
                                    break
                                }
                            }
                            if (change == null) break
                            if (!change.pressed) {
                                if (draggingClose) {
                                    val vx = velocityTracker?.calculateVelocity()?.x ?: 0f
                                    dragChannel?.close()
                                    dragChannel = null
                                    snapJob?.cancel()
                                    snapJob = null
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
                                    velocityTracker = VelocityTracker().also {
                                        it.addPosition(down.uptimeMillis, down.position)
                                        it.addPosition(change.uptimeMillis, change.position)
                                    }
                                    val ch = Channel<Float>(Channel.CONFLATED)
                                    dragChannel = ch
                                    snapJob = scope.launch {
                                        for (target in ch) {
                                            controller.snapTo(target)
                                        }
                                    }
                                    val width = controller.panelWidthPx.coerceAtLeast(1f)
                                    ch.trySend((startProgress + totalX / width).coerceIn(0f, 1f))
                                }
                            } else {
                                change.consume()
                                velocityTracker?.addPosition(change.uptimeMillis, change.position)
                                val width = controller.panelWidthPx.coerceAtLeast(1f)
                                dragChannel?.trySend((startProgress + totalX / width).coerceIn(0f, 1f))
                            }
                        }
                    } finally {
                        dragChannel?.close()
                        snapJob?.cancel()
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

        // Dimmed scrim tracking panel progress smoothly via drawBehind (zero offscreen saveLayer)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val a = (controller.progress.value * 0.68f).coerceIn(0f, 0.68f)
                    if (a > 0f) drawRect(color = Color.Black, alpha = a)
                }
                .clickable(
                    interactionSource = null,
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
                            item(key = "empty", contentType = "empty_timers") {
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
                            itemsIndexed(
                                items = presets,
                                key = { _, p -> p.id },
                                contentType = { _, _ -> "timer_tile" }
                            ) { index, preset ->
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
                                        isPinned = preset.id in pinnedPresetIds,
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
                                        onTogglePin = {
                                            openPresetId = null
                                            when (pomodoroManager.togglePin(preset.id)) {
                                                PomodoroManager.PinToggleResult.PINNED,
                                                PomodoroManager.PinToggleResult.UNPINNED -> {
                                                    performCrispHaptic(context, strong = false)
                                                }
                                                PomodoroManager.PinToggleResult.LIMIT_REACHED -> {
                                                    performCrispHaptic(context, strong = true)
                                                    Toast.makeText(
                                                        context,
                                                        "Max 3 timers pinned — hold one on Focus to unpin",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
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
    isPinned: Boolean,
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    topCorner: Dp,
    bottomCorner: Dp,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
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
    val outerShape = remember(topCorner, bottomCorner) {
        RoundedCornerShape(
            topStart = topCorner.coerceAtLeast(0.dp),
            topEnd = topCorner.coerceAtLeast(0.dp),
            bottomStart = bottomCorner.coerceAtLeast(0.dp),
            bottomEnd = bottomCorner.coerceAtLeast(0.dp)
        )
    }

    // Smoothly round the sliding tile's right corners as it separates from the red delete bed;
    // reuse cached outerShape at rest to avoid per-recomposition RoundedCornerShape allocations.
    val tileShape = if (swipePx > 0.5f) {
        val cornerLerp = (swipePx / revealWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val dynamicRightTop = (topCorner.value + (20f - topCorner.value) * cornerLerp).dp.coerceAtLeast(0.dp)
        val dynamicRightBottom = (bottomCorner.value + (20f - bottomCorner.value) * cornerLerp).dp.coerceAtLeast(0.dp)
        RoundedCornerShape(
            topStart = topCorner.coerceAtLeast(0.dp),
            topEnd = dynamicRightTop,
            bottomStart = bottomCorner.coerceAtLeast(0.dp),
            bottomEnd = dynamicRightBottom
        )
    } else {
        outerShape
    }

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
                    text = metaText,
                    color = NothingColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = NothingFonts.Mono,
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum"
                    )
                )
            }

            Spacer(Modifier.width(10.dp))

            // Pin/Unpin standalone icon toggle right beside Play/Pause (filled when pinned, outlined when unpinned)
            val pinInt = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .expressivePressScale(pinInt, 0.90f)
                    .clickable(
                        interactionSource = pinInt,
                        indication = null,
                        onClick = onTogglePin
                    )
            ) {
                Icon(
                    imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (isPinned) "Unpin from Focus" else "Pin to Focus",
                    tint = if (isPinned) NothingColors.White else NothingColors.TextDim,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(Modifier.width(8.dp))

            // Circular Play/Pause control on the right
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
                    text = "[ ${previewRounds}R  ·  ${PomodoroSchedule.formatCompactDuration(totalMinutes).uppercase()} TOTAL ]",
                    color = NothingColors.GreyDim,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        fontFamily = NothingFonts.Mono,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp,
                        fontFeatureSettings = "tnum"
                    ),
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
                text = valueText,
                color = NothingColors.White,
                maxLines = 1,
                style = TextStyle(
                    fontFamily = NothingFonts.Mono,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                )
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

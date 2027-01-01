package com.brainguard.app.ui.screens

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardCommandKey
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.LibraryMusic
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
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brainguard.app.BrainGuardApp
import com.brainguard.app.R
import com.brainguard.app.data.GuardSettings
import com.brainguard.app.data.PreferencesStore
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
import com.brainguard.app.pomodoro.liveTodayFocusMillis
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
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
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
    val volume: Float,
    val isLimitReached: Boolean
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
private val PopoverShape = AmbientSharpShape
private val EmptyStringSet: Set<String> = emptySet()

private val FOCUS_NAV_BAR_HEIGHT_DP: Dp = 59.dp
private val FOCUS_CARD_CORNER_DP: Dp = 22.dp
private val FOCUS_BOTTOM_CONTROL_ROW_HEIGHT_DP: Dp = 52.dp
private val FOCUS_CORNER_BUTTON_DP: Dp = 48.dp
private val FOCUS_CENTER_BUTTON_DP: Dp = 44.dp
private val FOCUS_CENTER_BUTTON_ICON_DP: Dp = 20.dp
private val FOCUS_CENTER_GROUP_GAP_DP: Dp = 8.dp
private const val FOCUS_EXPAND_DURATION_MS = 280

private fun resolveFocusNotepadPhrase(seed: Int, formattedTodayFocus: String): String {
    val idx = ((seed % 8) + 8) % 8
    return when (idx) {
        0 -> "Drink some Water!"
        1 -> "The Space is Yours"
        2 -> "Physics Done?"
        3 -> "Clean your Room!"
        4 -> "NekoNano!"
        5 -> "You Focused for $formattedTodayFocus today!!!"
        6 -> "Ready when You are"
        else -> "Magic Pen!"
    }
}

private fun formatTimerSubtitle(preset: PomodoroPreset, separator: String = " | "): String {
    return if (preset.breakMinutes > 0) {
        val laps = preset.roundCount.coerceIn(PomodoroSchedule.MIN_LAPS, PomodoroSchedule.MAX_LAPS)
        "${preset.focusMinutes}m$separator${preset.breakMinutes}m$separator${laps}L"
    } else if (preset.totalMinutes != preset.focusMinutes) {
        val totalPart = PomodoroSchedule.formatCompactDuration(preset.totalMinutes)
        "${preset.focusMinutes}m$separator$totalPart"
    } else {
        "${preset.focusMinutes}m"
    }
}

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
 * Non-scrolling, fixed-viewport pure-AMOLED Focus screen featuring:
 * - Clean left-aligned "Focus" heading (plus compact optional exact-alarm banner).
 * - Two equal-height rounded #141414 cards (1.dp hairline border):
 *   - Top Card: 5-line To-Do list preserving inline edit, backspace step-up delete, and tap-outside auto-save.
 *   - Bottom Card: Scrollable timer tile list (zero scrollbars/indicators) expanding smoothly from the
 *     exact tapped tile's bounds into the inline circular timer dial and +1m pill.
 * - Fixed bottom control bar directly above the navigation dock with ambient Music button (left),
 *   symmetrically grouped 4-button timer controls (center), and solid Yellow (+) button (right).
 */
@Composable
fun FocusScreen(
    pomodoroManager: PomodoroManager,
    ambientSoundManager: AmbientSoundManager,
    panelController: FocusTimersPanelController,
    focusPromptSeed: Int = 0,
    ambientExpandProgress: Animatable<Float, AnimationVector1D> = remember { Animatable(0f) },
    isAmbientOverlayOpen: Boolean = false,
    isFocusHome: Boolean = true,
    externalAddTimerRequest: Int = 0,
    externalEditPreset: PomodoroPreset? = null,
    onConsumedExternalEditorRequest: () -> Unit = {},
    onOpenAmbientSounds: () -> Unit = {},
    onCloseAmbientSounds: () -> Unit = {},
    onAmbientDragStateChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as BrainGuardApp }
    val bootCount = remember(context) { PreferencesStore.readBootCount(context) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val settingsState = app.prefs.settingsFlow.collectAsStateWithLifecycle(initialValue = GuardSettings())
    val activeStateState = pomodoroManager.activeState.collectAsStateWithLifecycle()
    val armedFocusStrictState = pomodoroManager.armedFocusStrict.collectAsStateWithLifecycle()
    val todayFocusMillisState = pomodoroManager.todayFocusMillis.collectAsStateWithLifecycle()
    val ambientStateState = ambientSoundManager.state.collectAsStateWithLifecycle()
    val presetsState = pomodoroManager.presets.collectAsStateWithLifecycle()

    var napModeNowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var napModeElapsedMillis by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val guardSettings = settingsState.value
    val isManualNapModeActive = guardSettings.isStrictLockActive(
        nowMillis = napModeNowMillis,
        elapsedRealtimeMillis = napModeElapsedMillis,
        bootCount = bootCount
    )
    val currentActive = activeStateState.value
    val isStrictLockedOn = currentActive?.focusStrictEnabled == true &&
        currentActive.status != PomodoroStatus.COMPLETED
    val isStrictDisableStop = isStrictLockedOn && currentActive?.focusStrictDisableStop == true
    val isArmed = !isStrictLockedOn && armedFocusStrictState.value && !isManualNapModeActive

    var showStrictCurtain by remember { mutableStateOf(false) }
    var strictDisableStopChecked by remember { mutableStateOf(false) }
    var headerPopupMessage by remember { mutableStateOf<String?>(null) }
    var displayedHeaderPopupText by remember { mutableStateOf("") }
    var headerPopupEventId by remember { mutableIntStateOf(0) }

    LaunchedEffect(headerPopupEventId) {
        if (headerPopupEventId == 0) return@LaunchedEffect
        delay(3_000L)
        headerPopupMessage = null
    }

    LaunchedEffect(guardSettings.strictLockUntilMillis, guardSettings.strictLockAnchor) {
        val now = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        napModeNowMillis = now
        napModeElapsedMillis = elapsed
        val remaining = guardSettings.strictLockRemainingMillis(now, elapsed, bootCount)
        if (remaining > 0L) {
            // Single one-shot delay until manual Nap Mode expires (zero polling when off).
            delay(remaining + 120L)
            napModeNowMillis = System.currentTimeMillis()
            napModeElapsedMillis = SystemClock.elapsedRealtime()
        }
    }

    LaunchedEffect(isManualNapModeActive, isStrictLockedOn) {
        if (isManualNapModeActive) {
            showStrictCurtain = false
            strictDisableStopChecked = false
            pomodoroManager.clearArmedFocusStrict()
        } else if (isStrictLockedOn) {
            showStrictCurtain = false
            strictDisableStopChecked = false
        }
    }

    var openSwipePresetId by remember { mutableStateOf<String?>(null) }
    var isTodoEditing by remember { mutableStateOf(false) }
    var todoDraft by remember { mutableStateOf("") }
    val todoEditDrafts = remember { mutableStateMapOf<String, TextFieldValue>() }
    var activeTodoFocusKey by remember { mutableStateOf<String?>(null) }
    var lastTodoCommitMillis by remember { mutableLongStateOf(0L) }
    var rootOffsetInRoot by remember { mutableStateOf(Offset.Zero) }
    var todoCardBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    val todoFocusRequester = remember { FocusRequester() }
    var rootWidthPx by remember { mutableIntStateOf(0) }

    // Inline slide-up Add/Edit Timer panel state inside Bottom Card
    var isEditorOpen by remember { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<PomodoroPreset?>(null) }
    var editorLabel by remember { mutableStateOf("") }
    var editorFocusMinutes by remember { mutableIntStateOf(25) }
    var editorBreakMinutes by remember { mutableIntStateOf(5) }
    var editorLaps by remember { mutableIntStateOf(DEFAULT_EDITOR_LAPS) }
    var editorSessionKey by remember { mutableIntStateOf(0) }

    // Inline bottom-card expansion state (zero-overshoot bounds expansion from tapped tile to card)
    val initialActivePresent = currentActive != null
    val cardExpandProgress = remember { Animatable(if (initialActivePresent) 1f else 0f) }
    var isCardExpanded by remember { mutableStateOf(initialActivePresent) }
    var expandOriginRectInCard by remember { mutableStateOf<Rect?>(null) }
    var expandOriginPreset by remember { mutableStateOf<PomodoroPreset?>(null) }
    var collapsingSnapshot by remember { mutableStateOf<PomodoroActiveState?>(null) }
    var cardExpandJob by remember { mutableStateOf<Job?>(null) }
    val tileBoundsInRootMap = remember { mutableStateMapOf<String, Rect>() }
    var bottomCardBoundsInRoot by remember { mutableStateOf<Rect?>(null) }

    val activeStatus = currentActive?.status
    val hasActiveTimer = currentActive != null

    // Lightweight phrase-refresh tick while RUNNING FOCUS so "You Focused for X today!!!" stays fresh
    val phraseNowMillisState = remember { mutableLongStateOf(System.currentTimeMillis()) }
    var exactAlarmAllowed by remember { mutableStateOf(canScheduleExactAlarmsCompat(context)) }
    var exactAlarmBannerDismissed by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                pomodoroManager.refreshTodayFocusDay()
                val now = System.currentTimeMillis()
                phraseNowMillisState.longValue = now
                napModeNowMillis = now
                napModeElapsedMillis = SystemClock.elapsedRealtime()
                exactAlarmAllowed = canScheduleExactAlarmsCompat(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val phraseTickKey = currentActive?.let {
        Triple(it.status, it.segmentIndex, it.segmentEndTimeMillis)
    }
    LaunchedEffect(phraseTickKey) {
        val snap = activeStateState.value
        phraseNowMillisState.longValue = System.currentTimeMillis()
        if (snap == null ||
            snap.status != PomodoroStatus.RUNNING ||
            snap.currentSegment?.phase != PomodoroPhase.FOCUS
        ) return@LaunchedEffect
        while (true) {
            delay(5_000L)
            phraseNowMillisState.longValue = System.currentTimeMillis()
        }
    }

    LaunchedEffect(activeStatus) {
        pomodoroManager.ensureServiceSynced()
    }

    fun closeInlineEditor() {
        isEditorOpen = false
        editingPreset = null
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    fun openInlineEditor(preset: PomodoroPreset?) {
        if (isTodoEditing) {
            val currentTodos = ambientSoundManager.state.value.todos
            val edits = todoEditDrafts.mapValues { it.value.text }
            val hadNewDraft = currentTodos.size < AmbientSoundManager.MAX_TODOS && todoDraft.trim().isNotEmpty()
            ambientSoundManager.commitTodoEdits(edits = edits, newDraft = todoDraft)
            todoEditDrafts.clear()
            todoDraft = ""
            activeTodoFocusKey = null
            isTodoEditing = false
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            if (hadNewDraft) {
                performCrispHaptic(context, strong = false)
            }
        }
        if (showStrictCurtain) {
            showStrictCurtain = false
            strictDisableStopChecked = false
        }
        openSwipePresetId = null
        editingPreset = preset
        editorLabel = preset?.label ?: ""
        val initialFocus = (preset?.focusMinutes ?: 25).coerceIn(
            PomodoroSchedule.MIN_FOCUS_MINUTES,
            PomodoroSchedule.MAX_FOCUS_MINUTES
        )
        val initialBreak = (preset?.breakMinutes ?: 5).coerceIn(
            PomodoroSchedule.MIN_BREAK_MINUTES,
            PomodoroSchedule.MAX_BREAK_MINUTES
        )
        val initialLaps = (preset?.roundCount ?: DEFAULT_EDITOR_LAPS).coerceIn(
            PomodoroSchedule.MIN_LAPS,
            PomodoroSchedule.MAX_LAPS
        )
        editorFocusMinutes = initialFocus
        editorBreakMinutes = initialBreak
        editorLaps = initialLaps
        editorSessionKey += 1
        isEditorOpen = true
    }

    LaunchedEffect(externalAddTimerRequest, externalEditPreset) {
        when {
            externalEditPreset != null -> {
                openInlineEditor(externalEditPreset)
                onConsumedExternalEditorRequest()
            }
            externalAddTimerRequest > 0 -> {
                openInlineEditor(null)
                onConsumedExternalEditorRequest()
            }
        }
    }

    fun saveInlineEditor(startImmediately: Boolean) {
        val safeFocus = editorFocusMinutes.coerceIn(
            PomodoroSchedule.MIN_FOCUS_MINUTES,
            PomodoroSchedule.MAX_FOCUS_MINUTES
        )
        val safeBreak = editorBreakMinutes.coerceIn(
            PomodoroSchedule.MIN_BREAK_MINUTES,
            PomodoroSchedule.MAX_BREAK_MINUTES
        )
        val safeLaps = editorLaps.coerceIn(
            PomodoroSchedule.MIN_LAPS,
            PomodoroSchedule.MAX_LAPS
        )
        val safeTotal = PomodoroSchedule.totalMinutesForLaps(
            focusMinutes = safeFocus,
            breakMinutes = safeBreak,
            laps = safeLaps
        )
        val target = editingPreset
        val savedPreset = if (target == null) {
            pomodoroManager.addPreset(
                label = editorLabel,
                focusMinutes = safeFocus,
                breakMinutes = safeBreak,
                totalMinutes = safeTotal,
                startImmediately = false
            )
        } else {
            pomodoroManager.updatePreset(
                presetId = target.id,
                label = editorLabel,
                focusMinutes = safeFocus,
                breakMinutes = safeBreak,
                totalMinutes = safeTotal,
                startImmediately = false
            ) ?: target
        }
        closeInlineEditor()
        if (startImmediately && !isStrictLockedOn) {
            openSwipePresetId = null
            expandOriginRectInCard = null
            expandOriginPreset = savedPreset
            collapsingSnapshot = null
            cardExpandJob?.cancel()
            isCardExpanded = true
            pomodoroManager.startPreset(savedPreset)
            cardExpandJob = scope.launch {
                cardExpandProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = FOCUS_EXPAND_DURATION_MS,
                        easing = NothingMotion.StandardEase
                    )
                )
            }
        }
    }

    fun expandFromTile(preset: PomodoroPreset) {
        if (isTodoEditing) {
            val currentTodos = ambientSoundManager.state.value.todos
            val edits = todoEditDrafts.mapValues { it.value.text }
            val hadNewDraft = currentTodos.size < AmbientSoundManager.MAX_TODOS && todoDraft.trim().isNotEmpty()
            ambientSoundManager.commitTodoEdits(edits = edits, newDraft = todoDraft)
            todoEditDrafts.clear()
            todoDraft = ""
            activeTodoFocusKey = null
            isTodoEditing = false
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            if (hadNewDraft) {
                performCrispHaptic(context, strong = false)
            }
        }
        if (showStrictCurtain) {
            showStrictCurtain = false
            strictDisableStopChecked = false
        }
        openSwipePresetId = null
        val cardBounds = bottomCardBoundsInRoot
        val tileBounds = tileBoundsInRootMap[preset.id]
        expandOriginRectInCard = if (cardBounds != null && tileBounds != null) {
            Rect(
                left = (tileBounds.left - cardBounds.left).coerceAtLeast(0f),
                top = (tileBounds.top - cardBounds.top).coerceAtLeast(0f),
                right = (tileBounds.right - cardBounds.left).coerceAtMost(cardBounds.width),
                bottom = (tileBounds.bottom - cardBounds.top).coerceAtMost(cardBounds.height)
            )
        } else {
            null
        }
        expandOriginPreset = preset
        collapsingSnapshot = null
        cardExpandJob?.cancel()
        isCardExpanded = true
        pomodoroManager.startPreset(preset)
        cardExpandJob = scope.launch {
            cardExpandProgress.snapTo(0f)
            cardExpandProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = FOCUS_EXPAND_DURATION_MS,
                    easing = NothingMotion.StandardEase
                )
            )
        }
    }

    fun collapseAndDismissTimer() {
        if (isStrictDisableStop) return
        val snap = activeStateState.value
        cardExpandJob?.cancel()
        if (snap != null) {
            collapsingSnapshot = snap
        }
        val originId = snap?.presetId ?: expandOriginPreset?.id
        val cardBounds = bottomCardBoundsInRoot
        val tileBounds = if (originId != null) tileBoundsInRootMap[originId] else null
        if (cardBounds != null && tileBounds != null) {
            expandOriginRectInCard = Rect(
                left = (tileBounds.left - cardBounds.left).coerceAtLeast(0f),
                top = (tileBounds.top - cardBounds.top).coerceAtLeast(0f),
                right = (tileBounds.right - cardBounds.left).coerceAtMost(cardBounds.width),
                bottom = (tileBounds.bottom - cardBounds.top).coerceAtMost(cardBounds.height)
            )
        }
        cardExpandJob = scope.launch {
            pomodoroManager.stopAndDismiss()
            cardExpandProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = FOCUS_EXPAND_DURATION_MS,
                    easing = NothingMotion.StandardEase
                )
            )
            isCardExpanded = false
            collapsingSnapshot = null
            expandOriginRectInCard = null
            expandOriginPreset = null
        }
    }

    // Keep the Bottom Card synced when a timer starts/stops externally (e.g., notification or side panel)
    LaunchedEffect(hasActiveTimer) {
        if (hasActiveTimer) {
            if (!isCardExpanded) {
                val originId = currentActive?.presetId
                val cardBounds = bottomCardBoundsInRoot
                val tileBounds = if (originId != null) tileBoundsInRootMap[originId] else null
                expandOriginRectInCard = if (cardBounds != null && tileBounds != null) {
                    Rect(
                        left = (tileBounds.left - cardBounds.left).coerceAtLeast(0f),
                        top = (tileBounds.top - cardBounds.top).coerceAtLeast(0f),
                        right = (tileBounds.right - cardBounds.left).coerceAtMost(cardBounds.width),
                        bottom = (tileBounds.bottom - cardBounds.top).coerceAtMost(cardBounds.height)
                    )
                } else {
                    null
                }
                expandOriginPreset = presetsState.value.firstOrNull { it.id == originId }
                collapsingSnapshot = null
                isCardExpanded = true
                cardExpandJob?.cancel()
                cardExpandJob = scope.launch {
                    cardExpandProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = FOCUS_EXPAND_DURATION_MS,
                            easing = NothingMotion.StandardEase
                        )
                    )
                }
            }
        } else if (isCardExpanded && cardExpandJob?.isActive != true) {
            cardExpandJob = scope.launch {
                cardExpandProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = FOCUS_EXPAND_DURATION_MS,
                        easing = NothingMotion.StandardEase
                    )
                )
                isCardExpanded = false
                collapsingSnapshot = null
                expandOriginRectInCard = null
                expandOriginPreset = null
            }
        }
    }

    fun startTodoEditing(initialFocusKey: String? = null) {
        val ordered = ambientSoundManager.state.value.todos
            .asReversed()
            .take(AmbientSoundManager.MAX_TODOS)
        todoEditDrafts.clear()
        ordered.forEach { item ->
            todoEditDrafts[item.id] = TextFieldValue(
                text = item.text,
                selection = TextRange(item.text.length)
            )
        }
        todoDraft = ""
        activeTodoFocusKey = initialFocusKey ?: if (ordered.size < AmbientSoundManager.MAX_TODOS) {
            NEW_TODO_FOCUS_KEY
        } else {
            ordered.firstOrNull()?.id
        }
        isTodoEditing = true
    }

    fun exitTodoEditing(saveDraft: Boolean) {
        if (saveDraft) {
            val currentTodos = ambientSoundManager.state.value.todos
            val edits = todoEditDrafts.mapValues { it.value.text }
            val hadExistingChange = edits.any { (id, text) ->
                val existing = currentTodos.firstOrNull { it.id == id } ?: return@any false
                existing.text != text.trim()
            }
            val hasNewDraft = todoDraft.trim().isNotEmpty() && currentTodos.size < AmbientSoundManager.MAX_TODOS
            ambientSoundManager.commitTodoEdits(edits = edits, newDraft = todoDraft)
            if (hadExistingChange || hasNewDraft) {
                performCrispHaptic(context, strong = false)
            }
        }
        todoEditDrafts.clear()
        todoDraft = ""
        activeTodoFocusKey = null
        isTodoEditing = false
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    fun advanceFromExistingTodo(id: String) {
        val ordered = ambientSoundManager.state.value.todos
            .asReversed()
            .take(AmbientSoundManager.MAX_TODOS)
        val idx = ordered.indexOfFirst { it.id == id }
        val nextExisting = if (idx >= 0) ordered.getOrNull(idx + 1) else null
        when {
            nextExisting != null -> activeTodoFocusKey = nextExisting.id
            ordered.size < AmbientSoundManager.MAX_TODOS -> activeTodoFocusKey = NEW_TODO_FOCUS_KEY
            else -> exitTodoEditing(saveDraft = true)
        }
    }

    fun updateExistingTodoDraft(id: String, incoming: TextFieldValue) {
        val currentTodos = ambientSoundManager.state.value.todos
        val existingItem = currentTodos.firstOrNull { it.id == id } ?: return
        val prevText = todoEditDrafts[id]?.text ?: existingItem.text
        if ('\n' in incoming.text) {
            val cleaned = incoming.text.replace("\n", "").take(120)
            if (cleaned.isEmpty()) {
                val ordered = currentTodos.asReversed().take(AmbientSoundManager.MAX_TODOS)
                val idx = ordered.indexOfFirst { it.id == id }
                val nextKey = ordered.getOrNull(idx + 1)?.id ?: NEW_TODO_FOCUS_KEY
                todoEditDrafts.remove(id)
                ambientSoundManager.deleteTodo(id)
                performCrispHaptic(context, strong = false)
                activeTodoFocusKey = nextKey
            } else {
                todoEditDrafts[id] = TextFieldValue(cleaned, TextRange(cleaned.length))
                advanceFromExistingTodo(id)
            }
            return
        }
        if (incoming.text.length > 120) return
        if (prevText.isNotEmpty() && incoming.text.isEmpty()) {
            // Backspacing an existing task to empty deletes it immediately so remaining rows step up.
            val ordered = currentTodos.asReversed().take(AmbientSoundManager.MAX_TODOS)
            val idx = ordered.indexOfFirst { it.id == id }
            val nextKey = ordered.getOrNull(idx + 1)?.id ?: NEW_TODO_FOCUS_KEY
            todoEditDrafts.remove(id)
            ambientSoundManager.deleteTodo(id)
            performCrispHaptic(context, strong = false)
            activeTodoFocusKey = nextKey
            return
        }
        todoEditDrafts[id] = incoming
    }

    fun commitTodoLine() {
        val trimmed = todoDraft.trim()
        val now = System.currentTimeMillis()
        val currentTodos = ambientSoundManager.state.value.todos
        if (trimmed.isEmpty()) {
            if (now - lastTodoCommitMillis < 200L) return
            exitTodoEditing(saveDraft = true)
            return
        }
        if (currentTodos.size < AmbientSoundManager.MAX_TODOS) {
            val nextCount = currentTodos.size + 1
            lastTodoCommitMillis = now
            ambientSoundManager.addTodo(trimmed)
            todoDraft = ""
            performCrispHaptic(context, strong = false)
            if (nextCount >= AmbientSoundManager.MAX_TODOS) {
                exitTodoEditing(saveDraft = true)
            } else {
                activeTodoFocusKey = NEW_TODO_FOCUS_KEY
            }
        } else {
            exitTodoEditing(saveDraft = true)
        }
    }

    val currentIsTodoEditing by rememberUpdatedState(isTodoEditing)
    val currentExitTodoEditing by rememberUpdatedState({ exitTodoEditing(saveDraft = true) })

    DisposableEffect(Unit) {
        onDispose {
            if (currentIsTodoEditing) {
                val edits = todoEditDrafts.mapValues { it.value.text }
                ambientSoundManager.commitTodoEdits(edits = edits, newDraft = todoDraft)
            }
        }
    }

    LaunchedEffect(isAmbientOverlayOpen) {
        if (isAmbientOverlayOpen) {
            if (isTodoEditing) exitTodoEditing(saveDraft = true)
            if (showStrictCurtain) {
                showStrictCurtain = false
                strictDisableStopChecked = false
            }
        }
    }

    BackHandler(enabled = showStrictCurtain || isEditorOpen || isTodoEditing || openSwipePresetId != null) {
        when {
            showStrictCurtain -> {
                showStrictCurtain = false
                strictDisableStopChecked = false
            }
            isEditorOpen -> closeInlineEditor()
            isTodoEditing -> exitTodoEditing(saveDraft = true)
            openSwipePresetId != null -> openSwipePresetId = null
        }
    }

    val maxWidthDp = if (rootWidthPx > 0) with(density) { rootWidthPx.toDp() } else configuration.screenWidthDp.dp
    val screenWidthPx = (if (rootWidthPx > 0) rootWidthPx.toFloat() else with(density) { maxWidthDp.toPx() }).coerceAtLeast(1f)

    val formattedTodayFocus by remember(todayFocusMillisState, activeStateState, phraseNowMillisState) {
        derivedStateOf {
            PomodoroSchedule.formatFocusDuration(
                liveTodayFocusMillis(
                    storedTodayMillis = todayFocusMillisState.value,
                    activeState = activeStateState.value,
                    nowMillis = phraseNowMillisState.longValue
                )
            )
        }
    }
    val promptPhrase = remember(focusPromptSeed, formattedTodayFocus) {
        resolveFocusNotepadPhrase(focusPromptSeed, formattedTodayFocus)
    }
    val ambientState = ambientStateState.value

    val displayActiveState = currentActive ?: collapsingSnapshot
    val cardShape = remember { RoundedCornerShape(FOCUS_CARD_CORNER_DP) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NothingColors.Black)
            .onSizeChanged { sz ->
                if (sz.width > 0 && sz.width != rootWidthPx) rootWidthPx = sz.width
            }
            .onGloballyPositioned { coords ->
                rootOffsetInRoot = coords.positionInRoot()
            }
            .pointerInput(isTodoEditing) {
                if (!isTodoEditing) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    val downInRoot = rootOffsetInRoot + down.position
                    val cardBounds = todoCardBoundsInRoot
                    if (cardBounds != null && !cardBounds.contains(downInRoot)) {
                        currentExitTodoEditing()
                    }
                }
            }
    ) {
        // Non-scrolling fixed-viewport layout above the bottom navigation dock
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = FOCUS_NAV_BAR_HEIGHT_DP + 10.dp)
        ) {
            // Header: clean "Focus" title + clipped temporary popup pill + optional exact-alarm chip + top-right Strict Mode toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Focus",
                    fontFamily = NothingFonts.Heading,
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.sp,
                    color = NothingColors.White
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                        .clipToBounds()
                ) {
                    FocusHeaderPopupPill(
                        visible = headerPopupMessage != null,
                        text = displayedHeaderPopupText
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        !exactAlarmAllowed &&
                        !exactAlarmBannerDismissed
                    ) {
                        CompactExactAlarmChip(
                            onOpenSettings = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            onDismiss = { exactAlarmBannerDismissed = true }
                        )
                    }

                    FocusStrictHeaderToggle(
                        isManualNapModeActive = isManualNapModeActive,
                        isStrictLockedOn = isStrictLockedOn,
                        isArmed = isArmed,
                        onClick = {
                            performCrispHaptic(context, strong = false)
                            when {
                                isManualNapModeActive && !isStrictLockedOn -> {
                                    displayedHeaderPopupText = "Nap Mode active"
                                    headerPopupMessage = "Nap Mode active"
                                    headerPopupEventId += 1
                                }
                                isStrictLockedOn -> {
                                    displayedHeaderPopupText = "Strict Mode unavailable"
                                    headerPopupMessage = "Strict Mode unavailable"
                                    headerPopupEventId += 1
                                }
                                showStrictCurtain -> {
                                    showStrictCurtain = false
                                    strictDisableStopChecked = false
                                }
                                isArmed -> {
                                    pomodoroManager.clearArmedFocusStrict()
                                }
                                else -> {
                                    if (isTodoEditing) exitTodoEditing(saveDraft = true)
                                    strictDisableStopChecked = false
                                    showStrictCurtain = true
                                }
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Top Card (50% height): To-Do list card preserving inline edit, backspace step-up delete & auto-save
            FocusYellowNotepadCard(
                todos = ambientState.todos,
                promptPhrase = promptPhrase,
                isEditing = isTodoEditing,
                draft = todoDraft,
                editDrafts = todoEditDrafts,
                activeFocusKey = activeTodoFocusKey,
                newDraftFocusRequester = todoFocusRequester,
                showStrictCurtain = showStrictCurtain,
                strictDisableStopChecked = strictDisableStopChecked,
                onStrictDisableStopChange = { checked ->
                    strictDisableStopChecked = checked
                },
                onStrictStart = {
                    if (!isManualNapModeActive && !isStrictLockedOn) {
                        performCrispHaptic(context, strong = true)
                        pomodoroManager.enableFocusStrict(disableStop = strictDisableStopChecked)
                        strictDisableStopChecked = false
                        showStrictCurtain = false
                    }
                },
                onStrictDismiss = {
                    strictDisableStopChecked = false
                    showStrictCurtain = false
                },
                onStartEditing = { startTodoEditing() },
                onExitEditing = { exitTodoEditing(saveDraft = true) },
                onFocusKeyChange = { key -> activeTodoFocusKey = key },
                onExistingDraftChange = { id, value -> updateExistingTodoDraft(id, value) },
                onAdvanceFromExisting = { id -> advanceFromExistingTodo(id) },
                onDraftChange = { incoming ->
                    if ('\n' in incoming) {
                        val cleaned = incoming.replace("\n", "")
                        todoDraft = cleaned.take(120)
                        commitTodoLine()
                    } else if (incoming.length <= 120) {
                        todoDraft = incoming
                    }
                },
                onCommitLine = { commitTodoLine() },
                onToggleTodo = { id -> ambientSoundManager.toggleTodo(id) },
                onClearCompletedTodos = { ambientSoundManager.clearCompletedTodos() },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        todoCardBoundsInRoot = coords.boundsInRoot()
                    }
            )

            Spacer(Modifier.height(12.dp))

            // Bottom Card (50% height): Preset tiles <-> Expanded timer dial <-> Inline slide-up Add/Edit panel
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.Hairline, cardShape)
                    .onGloballyPositioned { coords ->
                        bottomCardBoundsInRoot = coords.boundsInRoot()
                    }
            ) {
                val isOverlayCovering by remember(isCardExpanded, isEditorOpen) {
                    derivedStateOf {
                        isCardExpanded || isEditorOpen || cardExpandProgress.value > 0.001f
                    }
                }
                val currentIsOverlayCovering by rememberUpdatedState(isOverlayCovering)

                // Idle / Preset list layer (internally scrollable, strictly zero scrollbars/indicators)
                FocusTimerPresetListContent(
                    presets = presetsState.value,
                    openSwipePresetId = openSwipePresetId,
                    interactionEnabled = !isOverlayCovering,
                    onOpenSwipeChange = { id ->
                        if (!currentIsOverlayCovering) openSwipePresetId = id
                    },
                    onTileBoundsChanged = { presetId, bounds ->
                        tileBoundsInRootMap[presetId] = bounds
                    },
                    onTapPreset = { preset ->
                        if (currentIsOverlayCovering) return@FocusTimerPresetListContent
                        performCrispHaptic(context, strong = true)
                        expandFromTile(preset)
                    },
                    onEditPreset = { preset ->
                        if (currentIsOverlayCovering) return@FocusTimerPresetListContent
                        openInlineEditor(preset)
                    },
                    onDeletePreset = { preset ->
                        if (currentIsOverlayCovering) return@FocusTimerPresetListContent
                        if (openSwipePresetId == preset.id) openSwipePresetId = null
                        tileBoundsInRootMap.remove(preset.id)
                        pomodoroManager.deletePreset(preset.id)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = cardExpandProgress.value.coerceIn(0f, 1f)
                            alpha = (1f - p * 2.2f).coerceIn(0f, 1f)
                        }
                )

                // Expanding / Active Timer layer bounded from exact tapped tile rect -> full Bottom Card
                if (isCardExpanded || cardExpandProgress.value > 0.001f) {
                    displayActiveState?.let { activeSnap ->
                        FocusExpandingTimerCardLayer(
                            state = activeSnap,
                            originRectInCard = expandOriginRectInCard,
                            originPreset = expandOriginPreset,
                            progressAnim = cardExpandProgress,
                            isStopDisabled = isStrictDisableStop,
                            onAddOneMinute = {
                                performCrispHaptic(context, strong = false)
                                pomodoroManager.addOneMinute()
                            },
                            onStopRingAdvance = {
                                performCrispHaptic(context, strong = true)
                                pomodoroManager.stopRingAndAdvance()
                            },
                            onStop = {
                                if (isStrictDisableStop) return@FocusExpandingTimerCardLayer
                                performCrispHaptic(context, strong = true)
                                collapseAndDismissTimer()
                            },
                            onRestart = {
                                if (isStrictLockedOn) return@FocusExpandingTimerCardLayer
                                performCrispHaptic(context, strong = true)
                                pomodoroManager.startPreset(
                                    PomodoroPreset(
                                        id = activeSnap.presetId,
                                        label = activeSnap.label,
                                        focusMinutes = activeSnap.focusMinutes,
                                        breakMinutes = activeSnap.breakMinutes,
                                        totalMinutes = activeSnap.totalMinutes
                                    )
                                )
                            },
                            onDoneCompleted = {
                                performCrispHaptic(context, strong = false)
                                collapseAndDismissTimer()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Inline slide-up Add/Edit Timer panel strictly clipped inside the Bottom Card bounds
                androidx.compose.animation.AnimatedVisibility(
                    visible = isEditorOpen,
                    enter = slideInVertically(
                        animationSpec = tween(
                            durationMillis = FOCUS_EXPAND_DURATION_MS,
                            easing = NothingMotion.DecelEase
                        ),
                        initialOffsetY = { it }
                    ) + fadeIn(
                        animationSpec = tween(
                            durationMillis = 200,
                            easing = NothingMotion.DecelEase
                        )
                    ),
                    exit = slideOutVertically(
                        animationSpec = tween(
                            durationMillis = NothingMotion.EXPAND_MS,
                            easing = NothingMotion.StandardEase
                        ),
                        targetOffsetY = { it }
                    ) + fadeOut(
                        animationSpec = tween(
                            durationMillis = 160,
                            easing = NothingMotion.StandardEase
                        )
                    ),
                    modifier = Modifier.fillMaxSize()
                ) {
                    key(editorSessionKey) {
                        FocusInlineTimerEditorPanel(
                            label = editorLabel,
                            focusMinutes = editorFocusMinutes,
                            breakMinutes = editorBreakMinutes,
                            laps = editorLaps,
                            onLabelChange = { if (it.length <= 32) editorLabel = it },
                            onFocusChange = { editorFocusMinutes = it },
                            onBreakChange = { editorBreakMinutes = it },
                            onLapsChange = { editorLaps = it },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Fixed Bottom Control Bar with shared dock morph:
            // Music (left) + [4 timer controls <-> Save / Save & Start] (center) + Yellow +/× (right)
            FocusBottomControlBar(
                ambientIsPlaying = ambientState.isPlaying,
                activeState = currentActive,
                controlsVisible = isCardExpanded && currentActive != null &&
                    currentActive.status != PomodoroStatus.COMPLETED,
                isEditorOpen = isEditorOpen,
                isStrictLockedOn = isStrictLockedOn,
                isStrictDisableStop = isStrictDisableStop,
                onOpenAmbientSounds = {
                    if (isTodoEditing) exitTodoEditing(saveDraft = true)
                    onOpenAmbientSounds()
                },
                onReset = {
                    if (isStrictLockedOn) return@FocusBottomControlBar
                    performCrispHaptic(context, strong = false)
                    pomodoroManager.reset()
                },
                onTogglePlayPause = {
                    performCrispHaptic(context, strong = true)
                    val cur = pomodoroManager.activeState.value ?: return@FocusBottomControlBar
                    when (cur.status) {
                        PomodoroStatus.RUNNING -> pomodoroManager.pause()
                        PomodoroStatus.PAUSED -> pomodoroManager.resume()
                        PomodoroStatus.RINGING -> pomodoroManager.stopRingAndAdvance()
                        PomodoroStatus.COMPLETED -> Unit
                    }
                },
                onSkip = {
                    if (isStrictLockedOn) return@FocusBottomControlBar
                    performCrispHaptic(context, strong = false)
                    pomodoroManager.skipSegment()
                },
                onStop = {
                    if (isStrictDisableStop) return@FocusBottomControlBar
                    performCrispHaptic(context, strong = true)
                    collapseAndDismissTimer()
                },
                onSavePreset = { saveInlineEditor(startImmediately = false) },
                onSaveAndStartPreset = {
                    if (isStrictLockedOn) return@FocusBottomControlBar
                    saveInlineEditor(startImmediately = true)
                },
                onToggleEditor = {
                    if (isEditorOpen) closeInlineEditor() else openInlineEditor(null)
                }
            )
        }
    }
}

/**
 * Root-scoped global overlay hosting ONLY the Ambient Sounds overlay and its dialogs.
 * When collapsed (`progress <= 0.001f` and not dragging), NO `fillMaxSize()` container is mounted.
 */
@Composable
fun GlobalFocusOverlayHost(
    ambientSoundManager: AmbientSoundManager,
    ambientExpandProgress: Animatable<Float, AnimationVector1D>,
    openAmbientRequestCount: Int,
    closeAmbientRequestCount: Int,
    isAmbientDraggingFromHome: Boolean,
    onAmbientOverlayChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onConsumedOpenAmbient: () -> Unit = {},
    onConsumedCloseAmbient: () -> Unit = {},
    rootWidthPx: Int = 0,
    rootHeightPx: Int = 0
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    val ambientStateState = ambientSoundManager.state.collectAsStateWithLifecycle()

    var isAmbientOverlayOpen by rememberSaveable { mutableStateOf(false) }
    var showPresetsDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var ambientTransitionJob by remember { mutableStateOf<Job?>(null) }

    val isOverlayActive = isAmbientOverlayOpen || isAmbientDraggingFromHome
    LaunchedEffect(isOverlayActive) {
        onAmbientOverlayChanged(isOverlayActive)
    }
    DisposableEffect(Unit) {
        onDispose {
            onAmbientOverlayChanged(false)
        }
    }

    LaunchedEffect(Unit) {
        if (isAmbientOverlayOpen) {
            ambientExpandProgress.snapTo(1f)
        } else {
            ambientExpandProgress.snapTo(0f)
        }
    }

    fun openAmbientOverlay() {
        ambientTransitionJob?.cancel()
        isAmbientOverlayOpen = true
        ambientTransitionJob = scope.launch {
            ambientExpandProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = NothingMotion.DecelEase)
            )
        }
    }

    fun closeAmbientOverlay() {
        ambientTransitionJob?.cancel()
        ambientTransitionJob = scope.launch {
            ambientExpandProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 240, easing = NothingMotion.StandardEase)
            )
            isAmbientOverlayOpen = false
        }
    }

    LaunchedEffect(openAmbientRequestCount) {
        if (openAmbientRequestCount > 0) {
            onConsumedOpenAmbient()
            openAmbientOverlay()
        }
    }

    LaunchedEffect(closeAmbientRequestCount) {
        if (closeAmbientRequestCount > 0) {
            onConsumedCloseAmbient()
            closeAmbientOverlay()
        }
    }

    BackHandler(
        enabled = showPresetsDialog || showSleepTimerDialog || isAmbientOverlayOpen
    ) {
        when {
            showPresetsDialog || showSleepTimerDialog -> {
                showPresetsDialog = false
                showSleepTimerDialog = false
            }
            isAmbientOverlayOpen -> closeAmbientOverlay()
        }
    }

    val maxWidthDp = if (rootWidthPx > 0) with(density) { rootWidthPx.toDp() } else configuration.screenWidthDp.dp
    val maxHeightDp = if (rootHeightPx > 0) with(density) { rootHeightPx.toDp() } else configuration.screenHeightDp.dp
    val screenWidthPx = (if (rootWidthPx > 0) rootWidthPx.toFloat() else with(density) { maxWidthDp.toPx() }).coerceAtLeast(1f)

    val shouldRenderAmbient by remember(ambientExpandProgress, isAmbientOverlayOpen, isAmbientDraggingFromHome) {
        derivedStateOf {
            isAmbientOverlayOpen || isAmbientDraggingFromHome || ambientExpandProgress.value > 0.001f
        }
    }

    if (shouldRenderAmbient) {
        Box(modifier = modifier.fillMaxSize()) {
            FocusAmbientSoundsOverlay(
                ambientSoundManager = ambientSoundManager,
                ambientStateState = ambientStateState,
                maxWidthDp = maxWidthDp,
                maxHeightDp = maxHeightDp,
                screenWidthPx = screenWidthPx,
                progressAnim = ambientExpandProgress,
                onKeepOpen = { openAmbientOverlay() },
                onDismiss = { closeAmbientOverlay() },
                onOpenPresetsDialog = { showPresetsDialog = true },
                onOpenSleepTimerDialog = { showSleepTimerDialog = true },
                modifier = Modifier.zIndex(20f)
            )
        }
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
}

@Composable
private fun FocusStrictHeaderToggle(
    isManualNapModeActive: Boolean,
    isStrictLockedOn: Boolean,
    isArmed: Boolean,
    onClick: () -> Unit
) {
    val toggleVisualOn = isStrictLockedOn || isArmed
    val toggleAlpha = if (isManualNapModeActive && !isStrictLockedOn) 0.30f else 1f
    val thumbOffset by animateDpAsState(
        targetValue = if (toggleVisualOn) 22.dp else 4.dp,
        animationSpec = tween(
            durationMillis = 220,
            easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
        ),
        label = "focusStrictHeaderToggleThumb"
    )
    val trackColor = if (toggleVisualOn && !isManualNapModeActive) NothingColors.White else NothingColors.Surface1
    val trackBorderColor = if (toggleVisualOn && !isManualNapModeActive) NothingColors.White else NothingColors.HairlineStrong
    val thumbColor = if (toggleVisualOn && !isManualNapModeActive) NothingColors.Black else NothingColors.White
    val interaction = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .graphicsLayer { alpha = toggleAlpha }
            .expressivePressScale(interaction, 0.94f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 2.dp)
            .width(46.dp)
            .height(26.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.2.dp, trackBorderColor, CircleShape)
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

@Composable
private fun FocusHeaderPopupPill(
    visible: Boolean,
    text: String
) {
    val pillShape = remember { RoundedCornerShape(50) }
    val borderColor = remember { Color.White.copy(alpha = 0.14f) }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = tween(
                durationMillis = 220,
                easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
            )
        ) { -it } + fadeIn(animationSpec = tween(durationMillis = 180)),
        exit = slideOutVertically(
            animationSpec = tween(
                durationMillis = 200,
                easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
            )
        ) { -it } + fadeOut(animationSpec = tween(durationMillis = 160))
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(pillShape)
                .background(NothingColors.Surface2)
                .border(1.dp, borderColor, pillShape)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = text,
                fontFamily = NothingFonts.Sans,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = NothingColors.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FocusStrictModeCurtain(
    disableStopChecked: Boolean,
    onDisableStopChange: (Boolean) -> Unit,
    onStart: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val closeThresholdPx = remember(density) { with(density) { 56.dp.toPx() } }
    val minFlingDistancePx = remember(density) { with(density) { 12.dp.toPx() } }
    val flingVelocityThresholdPxPerSec = remember(density) { with(density) { 420.dp.toPx() } }
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    var isDragging by remember { mutableStateOf(false) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val animatedDragOffsetPx by animateFloatAsState(
        targetValue = dragOffsetPx,
        animationSpec = if (isDragging) {
            snap()
        } else {
            tween(
                durationMillis = 200,
                easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
            )
        },
        label = "focusStrictCurtainDragOffset"
    )
    val currentAnimatedDragOffsetPx by rememberUpdatedState(animatedDragOffsetPx)

    val toggleInteraction = remember { MutableInteractionSource() }
    val startInteraction = remember { MutableInteractionSource() }
    val dividerColor = remember { Color.Black.copy(alpha = 0.14f) }
    val activeThumbColor = remember { Color(0xFFFDE698) }
    val inactiveThumbBorder = remember { Color(0xFFFDE698).copy(alpha = 0.55f) }
    val tightTextStyle = remember {
        TextStyle(
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.None
            )
        )
    }

    // Outer stationary Box owns both the PointerEventPass.Main barrier (so touches/drags never leak
    // to the To-Do card underneath) and vertical drag tracking (keeping pointer coordinates stationary).
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Main).changes.forEach { it.consume() }
                    }
                }
            }
            .pointerInput(closeThresholdPx, flingVelocityThresholdPxPerSec) {
                val velocityTracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        dragOffsetPx = currentAnimatedDragOffsetPx.coerceAtMost(0f)
                        isDragging = true
                    },
                    onVerticalDrag = { change, dragAmount ->
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val nextOffset = (dragOffsetPx + dragAmount).coerceAtMost(0f)
                        if (dragAmount < 0f || dragOffsetPx < 0f) {
                            change.consume()
                        }
                        dragOffsetPx = nextOffset
                    },
                    onDragEnd = {
                        val velocityY = velocityTracker.calculateVelocity().y
                        val shouldClose = dragOffsetPx < -closeThresholdPx ||
                            (dragOffsetPx < -minFlingDistancePx && velocityY < -flingVelocityThresholdPxPerSec)
                        if (shouldClose) {
                            performCrispHaptic(context, strong = false)
                            currentOnDismiss()
                        } else {
                            isDragging = false
                            dragOffsetPx = 0f
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                        dragOffsetPx = 0f
                    }
                )
            }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = animatedDragOffsetPx }
                .background(NothingColors.Yellow)
        ) {
            val scale = (maxHeight / 300.dp).coerceIn(0.82f, 1.25f)
            val emblemSize = maxHeight * 0.179f
            val dividerWidth = (maxWidth * 0.58f).coerceAtLeast(210.dp).coerceAtMost(maxWidth - 32.dp)
            val dividerRowHeight = maxHeight * 0.127f
            val startPillWidth = (maxWidth * 0.433f).coerceAtLeast(150.dp).coerceAtMost(maxWidth - 48.dp)
            val startPillHeight = maxHeight * 0.126f

            val switchWidth = 38.dp * scale
            val switchHeight = 21.dp * scale
            val thumbInset = 2.dp * scale
            val thumbSize = switchHeight - thumbInset * 2f
            val thumbOffset by animateDpAsState(
                targetValue = if (disableStopChecked) (switchWidth - thumbSize - thumbInset) else thumbInset,
                animationSpec = tween(
                    durationMillis = 220,
                    easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
                ),
                label = "focusStrictDisableEndThumb"
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize()
            ) {
                Spacer(Modifier.weight(45f))

                FocusStrictDotExclamationEmblem(
                    yellowColor = NothingColors.Yellow,
                    blackColor = NothingColors.Black,
                    modifier = Modifier.size(emblemSize)
                )

                Spacer(Modifier.weight(41f))

                Text(
                    text = "STRICT MODE",
                    style = tightTextStyle.copy(
                        fontFamily = NothingFonts.Sans,
                        fontSize = (16.0f * scale).sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (1.6f * scale).sp,
                        color = NothingColors.Black
                    ),
                    maxLines = 1
                )

                Spacer(Modifier.weight(60f))

                Text(
                    text = "Syncs Nap Mode to your\nfocus timer. Disables Skip\nuntil the session ends.",
                    style = tightTextStyle.copy(
                        fontFamily = NothingFonts.Sans,
                        fontSize = (13.8f * scale).sp,
                        lineHeight = (19.3f * scale).sp,
                        fontWeight = FontWeight.Normal,
                        color = NothingColors.Black,
                        textAlign = TextAlign.Center
                    ),
                    maxLines = 3
                )

                Spacer(Modifier.weight(52f))

                Column(modifier = Modifier.width(dividerWidth)) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = dividerColor
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(dividerRowHeight)
                            .clickable(
                                interactionSource = toggleInteraction,
                                indication = null,
                                onClick = {
                                    performCrispHaptic(context, strong = false)
                                    onDisableStopChange(!disableStopChecked)
                                }
                            )
                    ) {
                        Text(
                            text = "DISABLE END",
                            style = tightTextStyle.copy(
                                fontFamily = NothingFonts.Sans,
                                fontSize = (12.6f * scale).sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (0.45f * scale).sp,
                                color = NothingColors.Black
                            ),
                            maxLines = 1
                        )
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .width(switchWidth)
                                .height(switchHeight)
                                .expressivePressScale(toggleInteraction, 0.94f)
                                .clip(CircleShape)
                                .background(NothingColors.Black)
                                .border(1.dp, NothingColors.Black, CircleShape)
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset(x = thumbOffset)
                                    .size(thumbSize)
                                    .clip(CircleShape)
                                    .then(
                                        if (disableStopChecked) {
                                            Modifier.background(activeThumbColor)
                                        } else {
                                            Modifier
                                                .background(Color.Transparent)
                                                .border(1.4.dp, inactiveThumbBorder, CircleShape)
                                        }
                                    )
                            )
                        }
                    }
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = dividerColor
                    )
                }

                Spacer(Modifier.weight(46f))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(startPillWidth)
                        .height(startPillHeight)
                        .expressivePressScale(startInteraction, 0.97f)
                        .clip(CircleShape)
                        .background(NothingColors.Black)
                        .clickable(
                            interactionSource = startInteraction,
                            indication = null,
                            onClick = onStart
                        )
                ) {
                    Text(
                        text = "START",
                        style = tightTextStyle.copy(
                            fontFamily = NothingFonts.Sans,
                            fontSize = (15.5f * scale).sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (1.1f * scale).sp,
                            color = NothingColors.White,
                            textAlign = TextAlign.Center
                        ),
                        maxLines = 1
                    )
                }

                Spacer(Modifier.weight(45f))
            }
        }
    }
}

@Composable
private fun FocusStrictDotExclamationEmblem(
    yellowColor: Color,
    blackColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val minDim = size.minDimension
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val outerStrokePx = (minDim * 0.025f).coerceAtLeast(1.dp.toPx())
        val outerRadius = minDim * 0.5f - outerStrokePx * 0.5f
        val ringGapPx = minDim * 0.056f
        val innerRadius = (outerRadius - outerStrokePx * 0.5f - ringGapPx).coerceAtLeast(0f)

        // Concentric outer black ring
        drawCircle(
            color = blackColor,
            radius = outerRadius,
            center = center,
            style = Stroke(width = outerStrokePx)
        )

        // Solid matte black inner circle separated by crisp yellow gap
        drawCircle(
            color = blackColor,
            radius = innerRadius,
            center = center
        )

        // Vertical dot-matrix exclamation mark: 5 uniform stem dots, 1 blank dot gap, 1 bottom dot
        val dotRadius = innerRadius * 0.060f
        val rowStep = innerRadius * 0.180f
        val firstDotY = center.y - rowStep * 3f
        val activeSlots = intArrayOf(0, 1, 2, 3, 4, 6)
        for (slot in activeSlots) {
            drawCircle(
                color = yellowColor,
                radius = dotRadius,
                center = Offset(center.x, firstDotY + slot * rowStep)
            )
        }
    }
}

@Composable
private fun CompactExactAlarmChip(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val chipShape = remember { CircleShape }
    val allowInt = remember { MutableInteractionSource() }
    val dismissInt = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(chipShape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.Hairline, chipShape)
            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = null,
            tint = NothingColors.TextDim,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = "ALLOW ALARMS",
            fontFamily = NothingFonts.Mono,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.6.sp,
            color = NothingColors.White,
            maxLines = 1,
            modifier = Modifier
                .expressivePressScale(allowInt, 0.94f)
                .clickable(
                    interactionSource = allowInt,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = false)
                        onOpenSettings()
                    }
                )
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .expressivePressScale(dismissInt, 0.90f)
                .clickable(
                    interactionSource = dismissInt,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = false)
                        onDismiss()
                    }
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss exact alarm notice",
                tint = NothingColors.TextDim,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

private const val DEFAULT_EDITOR_LAPS = 6
private val FOCUS_WHEEL_MINUTES: List<Int> = (5..120).toList()
private val BREAK_WHEEL_MINUTES: List<Int> = (0..30).toList()
private val LAPS_WHEEL_OPTIONS: List<Int> = (PomodoroSchedule.MIN_LAPS..PomodoroSchedule.MAX_LAPS).toList()

private fun mergeWheelOption(base: List<Int>, value: Int, minVal: Int, maxVal: Int): List<Int> {
    val clamped = value.coerceIn(minVal, maxVal)
    return if (clamped in base) base else (base + clamped).sorted()
}

@Composable
private fun FocusInlineTimerEditorPanel(
    label: String,
    focusMinutes: Int,
    breakMinutes: Int,
    laps: Int,
    onLabelChange: (String) -> Unit,
    onFocusChange: (Int) -> Unit,
    onBreakChange: (Int) -> Unit,
    onLapsChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Keyed per editor session (parent wraps this composable in key(editorSessionKey)) so option
    // lists never shift indices mid-drag when starting outside default wheel ranges.
    val focusOptions = remember {
        mergeWheelOption(
            FOCUS_WHEEL_MINUTES,
            focusMinutes,
            PomodoroSchedule.MIN_FOCUS_MINUTES,
            PomodoroSchedule.MAX_FOCUS_MINUTES
        )
    }
    val breakOptions = remember {
        mergeWheelOption(
            BREAK_WHEEL_MINUTES,
            breakMinutes,
            PomodoroSchedule.MIN_BREAK_MINUTES,
            PomodoroSchedule.MAX_BREAK_MINUTES
        )
    }
    val safeLaps = laps.coerceIn(PomodoroSchedule.MIN_LAPS, PomodoroSchedule.MAX_LAPS)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NothingColors.Surface1)
    ) {
        // Sibling background barrier absorbs touches hitting empty space without intercepting
        // child wheel picker drags through a parent Main-pass consumer.
        Box(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Main).changes.forEach { it.consume() }
                        }
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                    }
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Top row: minimal rounded timer name input with conditional clear × button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(NothingColors.Black)
                    .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                    .padding(start = 16.dp, end = if (label.isNotEmpty()) 6.dp else 16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.weight(1f)
                ) {
                    if (label.isEmpty()) {
                        Text(
                            text = "Timer name",
                            fontFamily = NothingFonts.Sans,
                            fontSize = 14.sp,
                            color = Color.White.copy(alpha = 0.36f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = label,
                        onValueChange = onLabelChange,
                        singleLine = true,
                        cursorBrush = SolidColor(NothingColors.White),
                        textStyle = TextStyle(
                            fontFamily = NothingFonts.Sans,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = NothingColors.White
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (label.isNotEmpty()) {
                    val clearInt = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .expressivePressScale(clearInt, 0.88f)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = clearInt,
                                indication = null,
                                onClick = {
                                    performCrispHaptic(context, strong = false)
                                    onLabelChange("")
                                }
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear timer name",
                            tint = NothingColors.TextDim,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Main body: 3 side-by-side vertical wheel pickers (Focus / Break / Laps)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                FocusWheelColumn(
                    title = "Focus",
                    items = focusOptions,
                    selectedValue = focusMinutes,
                    formatLabel = { value, isSelected -> if (isSelected) "${value}m" else "$value" },
                    onValueSelected = onFocusChange,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                FocusWheelColumn(
                    title = "Break",
                    items = breakOptions,
                    selectedValue = breakMinutes,
                    formatLabel = { value, isSelected -> if (isSelected) "${value}m" else "$value" },
                    onValueSelected = onBreakChange,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                FocusWheelColumn(
                    title = "Laps",
                    items = LAPS_WHEEL_OPTIONS,
                    selectedValue = safeLaps,
                    formatLabel = { value, isSelected -> if (isSelected) "${value}L" else "$value" },
                    onValueSelected = onLapsChange,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer { alpha = if (breakMinutes > 0) 1f else 0.4f }
                )
            }
        }
    }
}

@Composable
private fun FocusWheelColumn(
    title: String,
    items: List<Int>,
    selectedValue: Int,
    formatLabel: (Int, Boolean) -> String,
    onValueSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Text(
            text = title,
            fontFamily = NothingFonts.Sans,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.2.sp,
            color = NothingColors.TextDim,
            maxLines = 1
        )
        Spacer(Modifier.height(8.dp))
        FocusWheelPicker(
            items = items,
            selectedValue = selectedValue,
            formatLabel = formatLabel,
            onValueSelected = onValueSelected,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}

@Composable
private fun FocusWheelPicker(
    items: List<Int>,
    selectedValue: Int,
    formatLabel: (Int, Boolean) -> String,
    onValueSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val capsuleShape = remember { RoundedCornerShape(20.dp) }

    val safeInitialIndex = remember {
        val exact = items.indexOf(selectedValue)
        if (exact >= 0) exact else 0
    }
    val pagerState = rememberPagerState(
        initialPage = safeInitialIndex,
        pageCount = { items.size }
    )
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = PagerSnapDistance.atMost(6),
        snapAnimationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        snapPositionalThreshold = 0.25f
    )
    val currentOnValueSelected by rememberUpdatedState(onValueSelected)
    val currentItems by rememberUpdatedState(items)

    var lastReportedValue by remember {
        mutableIntStateOf(items.getOrElse(safeInitialIndex) { selectedValue })
    }

    // Fire haptic and state updates strictly once per discrete centered item change.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                val value = currentItems.getOrNull(page) ?: return@collect
                if (value != lastReportedValue) {
                    lastReportedValue = value
                    performCrispHaptic(context, strong = false)
                    currentOnValueSelected(value)
                }
            }
    }

    // Sync only on true external value changes so active drags/snaps are never interrupted.
    LaunchedEffect(selectedValue, items) {
        if (selectedValue == lastReportedValue) return@LaunchedEffect
        val idx = items.indexOf(selectedValue)
        if (idx >= 0 && idx != pagerState.currentPage && !pagerState.isScrollInProgress) {
            lastReportedValue = selectedValue
            pagerState.scrollToPage(idx)
        }
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(capsuleShape)
            .background(NothingColors.Surface2)
            .border(1.dp, NothingColors.Hairline, capsuleShape)
    ) {
        val visibleSlots = 5
        val itemHeight = (maxHeight / visibleSlots).coerceAtLeast(30.dp)
        val verticalPad = ((maxHeight - itemHeight) / 2f).coerceAtLeast(0.dp)

        // Subtle center-row selection guides
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .padding(horizontal = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            )
        }

        // Responsive snapping wheel with zero scrollbars/indicators
        VerticalPager(
            state = pagerState,
            pageSize = PageSize.Fixed(itemHeight),
            contentPadding = PaddingValues(vertical = verticalPad),
            beyondViewportPageCount = 2,
            flingBehavior = flingBehavior,
            horizontalAlignment = Alignment.CenterHorizontally,
            key = { page -> items.getOrElse(page) { page } },
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val value = items[page]
            val distance = abs(page - pagerState.currentPage)
            val isSelected = distance == 0
            val textColor = when (distance) {
                0 -> NothingColors.White
                1 -> Color.White.copy(alpha = 0.35f)
                else -> Color.White.copy(alpha = 0.20f)
            }
            val textSize = when (distance) {
                0 -> 19.sp
                1 -> 14.sp
                else -> 12.5.sp
            }
            val itemInt = remember(value) { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clickable(
                        interactionSource = itemInt,
                        indication = null,
                        onClick = {
                            if (page != pagerState.currentPage) {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = page,
                                        animationSpec = tween(
                                            durationMillis = 180,
                                            easing = NothingMotion.DecelEase
                                        )
                                    )
                                }
                            }
                        }
                    )
            ) {
                Text(
                    text = formatLabel(value, isSelected),
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                    color = textColor,
                    style = TextStyle(
                        fontFamily = NothingFonts.Sans,
                        fontSize = textSize,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                )
            }
        }
    }
}

@Composable
private fun FocusBottomControlBar(
    ambientIsPlaying: Boolean,
    activeState: PomodoroActiveState?,
    controlsVisible: Boolean,
    isEditorOpen: Boolean,
    isStrictLockedOn: Boolean,
    isStrictDisableStop: Boolean,
    onOpenAmbientSounds: () -> Unit,
    onReset: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkip: () -> Unit,
    onStop: () -> Unit,
    onSavePreset: () -> Unit,
    onSaveAndStartPreset: () -> Unit,
    onToggleEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val controlsAlpha by animateFloatAsState(
        targetValue = if (controlsVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = NothingMotion.CROSSFADE_MS,
            easing = NothingMotion.StandardEase
        ),
        label = "focusCenterControlsAlpha"
    )
    val addIconRotation by animateFloatAsState(
        targetValue = if (isEditorOpen) 45f else 0f,
        animationSpec = tween(
            durationMillis = NothingMotion.EXPAND_MS,
            easing = NothingMotion.StandardEase
        ),
        label = "focusAddButtonRotation"
    )
    val isRunning = activeState?.status == PomodoroStatus.RUNNING
    val isRinging = activeState?.status == PomodoroStatus.RINGING

    // Left Music Note and Right Yellow (+ / ×) stay pinned in exact positions; center crossfades cleanly.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .height(FOCUS_BOTTOM_CONTROL_ROW_HEIGHT_DP)
    ) {
        // Far left: Ambient Music Note button
        val musicInt = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(FOCUS_CORNER_BUTTON_DP)
                .expressivePressScale(musicInt, 0.92f)
                .clip(CircleShape)
                .background(if (ambientIsPlaying) NothingColors.White else NothingColors.Surface2)
                .border(
                    1.dp,
                    if (ambientIsPlaying) NothingColors.White else NothingColors.HairlineStrong,
                    CircleShape
                )
                .clickable(
                    interactionSource = musicInt,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = false)
                        onOpenAmbientSounds()
                    }
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = "Open ambient sounds",
                tint = if (ambientIsPlaying) NothingColors.Black else NothingColors.White,
                modifier = Modifier.size(22.dp)
            )
        }

        // Shared center slot: crossfades (200ms) between 4 timer controls (or idle space) and Save / Save & Start pills
        AnimatedContent(
            targetState = isEditorOpen,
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
            contentAlignment = Alignment.Center,
            label = "focusDockCenterMorph",
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
                .height(FOCUS_CENTER_BUTTON_DP)
        ) { editorMode ->
            if (editorMode) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val saveInt = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(0.42f)
                            .height(FOCUS_CENTER_BUTTON_DP)
                            .expressivePressScale(saveInt, 0.94f)
                            .clip(CircleShape)
                            .background(NothingColors.Surface2)
                            .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                            .clickable(
                                interactionSource = saveInt,
                                indication = null,
                                onClick = {
                                    performCrispHaptic(context, strong = false)
                                    onSavePreset()
                                }
                            )
                            .padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = "Save",
                            fontFamily = NothingFonts.Sans,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = NothingColors.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val saveStartInt = remember { MutableInteractionSource() }
                    val saveStartEnabled = !isStrictLockedOn
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(0.58f)
                            .height(FOCUS_CENTER_BUTTON_DP)
                            .graphicsLayer { alpha = if (saveStartEnabled) 1f else 0.30f }
                            .then(
                                if (saveStartEnabled) Modifier.expressivePressScale(saveStartInt, 0.94f)
                                else Modifier
                            )
                            .clip(CircleShape)
                            .background(NothingColors.White)
                            .clickable(
                                enabled = saveStartEnabled,
                                interactionSource = saveStartInt,
                                indication = null,
                                onClick = {
                                    performCrispHaptic(context, strong = true)
                                    onSaveAndStartPreset()
                                }
                            )
                            .padding(horizontal = 10.dp)
                    ) {
                        Text(
                            text = "Save & Start",
                            fontFamily = NothingFonts.Sans,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NothingColors.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FOCUS_CENTER_BUTTON_DP)
                ) {
                    if (controlsVisible || controlsAlpha > 0.01f) {
                        val interactive = controlsVisible && controlsAlpha >= 0.4f
                        val showReset = !isStrictLockedOn
                        val showSkip = !isStrictLockedOn
                        val showStop = !(isStrictLockedOn && (isStrictDisableStop || activeState?.focusStrictDisableStop == true))
                        val moveSpec = remember {
                            tween<IntSize>(
                                durationMillis = 280,
                                easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
                            )
                        }
                        val fadeSpec = remember {
                            tween<Float>(
                                durationMillis = 200,
                                easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
                            )
                        }
                        val enterSpec = remember(moveSpec, fadeSpec) {
                            fadeIn(fadeSpec) + expandHorizontally(moveSpec, expandFrom = Alignment.CenterHorizontally)
                        }
                        val exitSpec = remember(moveSpec, fadeSpec) {
                            fadeOut(fadeSpec) + shrinkHorizontally(moveSpec, shrinkTowards = Alignment.CenterHorizontally)
                        }
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.graphicsLayer { alpha = controlsAlpha }
                        ) {
                            AnimatedVisibility(
                                visible = showReset,
                                enter = enterSpec,
                                exit = exitSpec
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FocusDockCircleButton(
                                        icon = Icons.Rounded.Replay,
                                        contentDescription = "Reset session",
                                        containerColor = NothingColors.Surface2,
                                        borderColor = NothingColors.HairlineStrong,
                                        iconTint = NothingColors.White,
                                        enabled = interactive && showReset,
                                        onClick = onReset
                                    )
                                    Spacer(Modifier.width(FOCUS_CENTER_GROUP_GAP_DP))
                                }
                            }
                            FocusDockCircleButton(
                                icon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = when {
                                    isRunning -> "Pause"
                                    isRinging -> "Stop alarm and continue"
                                    else -> "Resume"
                                },
                                containerColor = if (isRinging) NothingColors.Red else NothingColors.White,
                                borderColor = if (isRinging) NothingColors.Red else NothingColors.White,
                                iconTint = if (isRinging) NothingColors.White else NothingColors.Black,
                                enabled = interactive,
                                onClick = onTogglePlayPause
                            )
                            AnimatedVisibility(
                                visible = showSkip,
                                enter = enterSpec,
                                exit = exitSpec
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(Modifier.width(FOCUS_CENTER_GROUP_GAP_DP))
                                    FocusDockCircleButton(
                                        icon = Icons.Rounded.SkipNext,
                                        contentDescription = "Skip segment",
                                        containerColor = NothingColors.Surface2,
                                        borderColor = NothingColors.HairlineStrong,
                                        iconTint = NothingColors.White,
                                        enabled = interactive && showSkip,
                                        onClick = onSkip
                                    )
                                }
                            }
                            AnimatedVisibility(
                                visible = showStop,
                                enter = enterSpec,
                                exit = exitSpec
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(Modifier.width(FOCUS_CENTER_GROUP_GAP_DP))
                                    FocusDockStopButton(
                                        contentDescription = "Stop session",
                                        enabled = interactive && showStop,
                                        onClick = onStop
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Far right: Solid Yellow (+ / ×) button with rotating black + icon (pressed #E5B300)
        val addInt = remember { MutableInteractionSource() }
        val addPressed by addInt.collectIsPressedAsState()
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(FOCUS_CORNER_BUTTON_DP)
                .expressivePressScale(addInt, 0.92f)
                .clip(CircleShape)
                .background(if (addPressed) NothingColors.YellowPressed else NothingColors.Yellow)
                .clickable(
                    interactionSource = addInt,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = true)
                        onToggleEditor()
                    }
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = if (isEditorOpen) "Close timer editor" else "Add timer",
                tint = NothingColors.Black,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer { rotationZ = addIconRotation }
            )
        }
    }
}

@Composable
private fun FocusDockCircleButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    borderColor: Color,
    iconTint: Color,
    enabled: Boolean,
    visualAlpha: Float = 1f,
    onClick: () -> Unit
) {
    val intSrc = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(FOCUS_CENTER_BUTTON_DP)
            .graphicsLayer { alpha = visualAlpha }
            .then(
                if (enabled) Modifier.expressivePressScale(intSrc, 0.92f)
                else Modifier
            )
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = intSrc,
                indication = null,
                onClick = onClick
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(FOCUS_CENTER_BUTTON_ICON_DP)
        )
    }
}

@Composable
private fun FocusDockStopButton(
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val intSrc = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(FOCUS_CENTER_BUTTON_DP)
            .then(
                if (enabled) Modifier.expressivePressScale(intSrc, 0.92f)
                else Modifier
            )
            .clip(CircleShape)
            .background(NothingColors.White)
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            }
            .clickable(
                enabled = enabled,
                interactionSource = intSrc,
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .size(15.dp)
                .clip(RoundedCornerShape(3.5.dp))
                .background(NothingColors.Black)
        )
    }
}

@Composable
private fun FocusTimerPresetListContent(
    presets: List<PomodoroPreset>,
    openSwipePresetId: String?,
    interactionEnabled: Boolean,
    onOpenSwipeChange: (String?) -> Unit,
    onTileBoundsChanged: (String, Rect) -> Unit,
    onTapPreset: (PomodoroPreset) -> Unit,
    onEditPreset: (PomodoroPreset) -> Unit,
    onDeletePreset: (PomodoroPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    if (presets.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.padding(horizontal = 24.dp)
        ) {
            Text(
                text = "No timers yet. Tap + to create one.",
                fontFamily = NothingFonts.Sans,
                fontSize = 14.sp,
                color = NothingColors.TextDim,
                textAlign = TextAlign.Center
            )
        }
    } else {
        // Strictly zero scrollbars, zero scroll indicators, zero page capsules; flush to card top/bottom edges
        LazyColumn(
            userScrollEnabled = interactionEnabled,
            modifier = modifier
        ) {
            itemsIndexed(
                items = presets,
                key = { _, preset -> preset.id },
                contentType = { _, _ -> "focus_timer_tile" }
            ) { index, preset ->
                FocusPlainTimerTile(
                    preset = preset,
                    isSwipeOpen = openSwipePresetId == preset.id,
                    interactionEnabled = interactionEnabled,
                    onSwipeOpenChange = { open ->
                        onOpenSwipeChange(
                            if (open) preset.id
                            else if (openSwipePresetId == preset.id) null
                            else openSwipePresetId
                        )
                    },
                    onBoundsChanged = { rect -> onTileBoundsChanged(preset.id, rect) },
                    onTapStart = { onTapPreset(preset) },
                    onEdit = { onEditPreset(preset) },
                    onDelete = { onDeletePreset(preset) }
                )
                if (index < presets.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = NothingColors.Hairline,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusPlainTimerTile(
    preset: PomodoroPreset,
    isSwipeOpen: Boolean,
    interactionEnabled: Boolean,
    onSwipeOpenChange: (Boolean) -> Unit,
    onBoundsChanged: (Rect) -> Unit,
    onTapStart: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offsetX = remember(preset.id) { Animatable(0f) }
    val revealWidthPx = remember(density) { with(density) { 74.dp.toPx() } }
    var rowWidthPx by remember(preset.id) { mutableFloatStateOf(1f) }
    var armedForReveal by remember(preset.id) { mutableStateOf(false) }
    var armedForDelete by remember(preset.id) { mutableStateOf(false) }
    var deleted by remember(preset.id) { mutableStateOf(false) }
    val currentOnDelete by rememberUpdatedState(onDelete)
    val currentOnSwipeOpenChange by rememberUpdatedState(onSwipeOpenChange)
    val currentIsOpen by rememberUpdatedState(isSwipeOpen)
    val currentInteractionEnabled by rememberUpdatedState(interactionEnabled)

    LaunchedEffect(isSwipeOpen) {
        if (!deleted && !isSwipeOpen && offsetX.value < -1f) {
            armedForReveal = false
            armedForDelete = false
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 200, easing = NothingMotion.DecelEase)
            )
        }
    }

    val shiftPx = (-offsetX.value.roundToInt()).coerceAtLeast(0)
    val revealWidthDp = with(density) { shiftPx.toDp() }
    val subtitle = remember(preset.focusMinutes, preset.breakMinutes, preset.totalMinutes) {
        formatTimerSubtitle(preset)
    }

    val iconScale by animateFloatAsState(
        targetValue = if (armedForDelete) 1.18f else 1f,
        animationSpec = tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase),
        label = "focusTileBinScale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .onSizeChanged { sz ->
                if (sz.width > 0) rowWidthPx = sz.width.toFloat()
            }
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    onBoundsChanged(coords.boundsInRoot())
                }
            }
    ) {
        if (shiftPx > 0) {
            Box(
                modifier = Modifier.matchParentSize()
            ) {
                val binInt = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(revealWidthDp)
                        .clipToBounds()
                        .background(if (armedForDelete) NothingColors.RedPressed else NothingColors.Red)
                        .clickable(
                            enabled = interactionEnabled,
                            interactionSource = binInt,
                            indication = null,
                            onClick = {
                                if (!deleted && currentInteractionEnabled) {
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
                            .size(21.dp)
                            .scale(iconScale)
                    )
                }
            }
        }

        val rowInt = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(-shiftPx, 0) }
                .background(NothingColors.Surface1)
                .pointerInput(preset.id, interactionEnabled) {
                    if (!interactionEnabled) return@pointerInput
                    var dragOffsetPx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragOffsetPx = offsetX.value },
                        onHorizontalDrag = { change, dragAmount ->
                            if (deleted || !currentInteractionEnabled) return@detectHorizontalDragGestures
                            val width = rowWidthPx.coerceAtLeast(1f)
                            val target = (dragOffsetPx + dragAmount).coerceIn(-width, 0f)
                            if (dragOffsetPx < 0f || dragAmount < 0f) {
                                change.consume()
                            }
                            dragOffsetPx = target
                            scope.launch { offsetX.snapTo(target) }

                            val revealTrigger = revealWidthPx * 0.55f
                            val deleteThreshold = width * 0.75f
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
                            val deleteThreshold = width * 0.75f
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
                                    currentOnSwipeOpenChange(true)
                                    scope.launch {
                                        offsetX.animateTo(
                                            targetValue = -revealWidthPx,
                                            animationSpec = tween(200, easing = NothingMotion.DecelEase)
                                        )
                                    }
                                }
                                else -> {
                                    armedForDelete = false
                                    armedForReveal = false
                                    currentOnSwipeOpenChange(false)
                                    scope.launch {
                                        offsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(200, easing = NothingMotion.DecelEase)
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
                                    animationSpec = tween(200, easing = NothingMotion.DecelEase)
                                )
                            }
                        }
                    )
                }
                .clickable(
                    enabled = interactionEnabled,
                    interactionSource = rowInt,
                    indication = null,
                    onClick = {
                        if (!currentInteractionEnabled) return@clickable
                        if (isSwipeOpen || abs(offsetX.value) >= revealWidthPx * 0.4f) {
                            performCrispHaptic(context, false)
                            onSwipeOpenChange(false)
                        } else if (abs(offsetX.value) < 6f) {
                            onTapStart()
                        }
                    }
                )
                .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = preset.label,
                    fontFamily = NothingFonts.Sans,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = NothingColors.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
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

            Spacer(Modifier.width(4.dp))

            val editInt = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .expressivePressScale(editInt, 0.90f)
                    .clip(CircleShape)
                    .clickable(
                        enabled = interactionEnabled,
                        interactionSource = editInt,
                        indication = null,
                        onClick = {
                            if (!currentInteractionEnabled) return@clickable
                            performCrispHaptic(context, strong = false)
                            onEdit()
                        }
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit ${preset.label}",
                    tint = NothingColors.White.copy(alpha = 0.50f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Expands from the exact tapped tile's bounds ([originRectInCard]) to fill the entire Bottom Card
 * using zero-overshoot `CubicBezierEasing(0.4f, 0f, 0.2f, 1f)` over `280ms`.
 */
@Composable
private fun FocusExpandingTimerCardLayer(
    state: PomodoroActiveState,
    originRectInCard: Rect?,
    originPreset: PomodoroPreset?,
    progressAnim: Animatable<Float, AnimationVector1D>,
    isStopDisabled: Boolean,
    onAddOneMinute: () -> Unit,
    onStopRingAdvance: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    onDoneCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Main).changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        val cardWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val cardHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val p = progressAnim.value.coerceIn(0f, 1f)

        val startLeft = originRectInCard?.left ?: 0f
        val startTop = originRectInCard?.top ?: (cardHeightPx * 0.25f)
        val startRight = originRectInCard?.right ?: cardWidthPx
        val startBottom = originRectInCard?.bottom ?: (cardHeightPx * 0.45f)

        val curLeft = startLeft + (0f - startLeft) * p
        val curTop = startTop + (0f - startTop) * p
        val curWidth = ((startRight - startLeft) + (cardWidthPx - (startRight - startLeft)) * p)
            .coerceAtLeast(1f)
        val curHeight = ((startBottom - startTop) + (cardHeightPx - (startBottom - startTop)) * p)
            .coerceAtLeast(1f)
        val cornerDp = lerp(8.dp, FOCUS_CARD_CORNER_DP, p).coerceAtLeast(0.dp)
        val containerShape = RoundedCornerShape(cornerDp)

        Box(
            modifier = Modifier
                .offset { IntOffset(curLeft.roundToInt(), curTop.roundToInt()) }
                .size(
                    width = with(density) { curWidth.toDp() },
                    height = with(density) { curHeight.toDp() }
                )
                .clip(containerShape)
                .background(NothingColors.Surface1)
        ) {
            // Subtle outgoing tile label during first ~30% of expansion
            if (p < 0.35f && originPreset != null) {
                val tileAlpha = (1f - p / 0.30f).coerceIn(0f, 1f)
                Column(
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp)
                        .graphicsLayer { alpha = tileAlpha }
                ) {
                    Text(
                        text = originPreset.label,
                        fontFamily = NothingFonts.Sans,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = NothingColors.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Expanded active timer content anchored to full card dimensions to avoid text reflow during bounds interpolation
            val contentAlpha = ((p - 0.14f) / 0.86f).coerceIn(0f, 1f)
            val contentScale = 0.94f + 0.06f * p
            if (contentAlpha > 0.01f) {
                FocusExpandedTimerCardContent(
                    state = state,
                    isStopDisabled = isStopDisabled,
                    onAddOneMinute = onAddOneMinute,
                    onStopRingAdvance = onStopRingAdvance,
                    onStop = onStop,
                    onRestart = onRestart,
                    onDoneCompleted = onDoneCompleted,
                    modifier = Modifier
                        .size(width = this@BoxWithConstraints.maxWidth, height = this@BoxWithConstraints.maxHeight)
                        .graphicsLayer {
                            alpha = contentAlpha
                            scaleX = contentScale
                            scaleY = contentScale
                            transformOrigin = TransformOrigin.Center
                        }
                )
            }
        }
    }
}

@Composable
private fun FocusExpandedTimerCardContent(
    state: PomodoroActiveState,
    isStopDisabled: Boolean,
    onAddOneMinute: () -> Unit,
    onStopRingAdvance: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    onDoneCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRinging = state.status == PomodoroStatus.RINGING
    val isCompleted = state.status == PomodoroStatus.COMPLETED
    val isBreak = state.currentSegment?.phase == PomodoroPhase.BREAK

    BoxWithConstraints(
        modifier = modifier.padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        val availableH = maxHeight
        // Compute responsive dial diameter so top label + dial + +1m pill sit balanced with breathing room
        val dialDiameter = (availableH - 82.dp).coerceIn(124.dp, 200.dp)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Top-left inside card: active preset name in Space Grotesk
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.label,
                    fontFamily = NothingFonts.Sans,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = NothingColors.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isBreak && !isCompleted) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "BREAK",
                        fontFamily = NothingFonts.Mono,
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        color = NothingColors.Yellow
                    )
                } else if (state.status == PomodoroStatus.PAUSED) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "PAUSED",
                        fontFamily = NothingFonts.Mono,
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        color = NothingColors.TextDim
                    )
                }
            }

            // 2–5. Isolated leaf composable owns the 1-second tick so parent card & screen never recompose
            FocusTickingDialAndBar(
                state = state,
                dialDiameter = dialDiameter,
                isStopDisabled = isStopDisabled,
                onAddOneMinute = onAddOneMinute,
                onStopRingAdvance = onStopRingAdvance,
                onStop = onStop,
                onRestart = onRestart,
                onDoneCompleted = onDoneCompleted,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
    }
}

/**
 * Isolated leaf composable driving the 1-second countdown tick strictly inside the timer dial
 * so 1s ticks never recompose [FocusScreen], the To-Do card, or the dock.
 */
@Composable
private fun FocusTickingDialAndBar(
    state: PomodoroActiveState,
    dialDiameter: Dp,
    isStopDisabled: Boolean,
    onAddOneMinute: () -> Unit,
    onStopRingAdvance: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    onDoneCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val nowMillisState = remember { mutableLongStateOf(System.currentTimeMillis()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                nowMillisState.longValue = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val tickKey = Triple(state.status, state.presetId, state.segmentEndTimeMillis)
    LaunchedEffect(tickKey) {
        nowMillisState.longValue = System.currentTimeMillis()
        while (state.status == PomodoroStatus.RUNNING) {
            val now = System.currentTimeMillis()
            nowMillisState.longValue = now
            val rem = state.segmentRemainingAt(now)
            if (rem <= 0L) break
            val delayMs = (rem % 1000L).let { if (it in 50L..1000L) it else 1000L }
            delay(delayMs)
        }
        nowMillisState.longValue = System.currentTimeMillis()
    }

    val now = nowMillisState.longValue
    val currentSeg = state.currentSegment
    val isBreak = currentSeg?.phase == PomodoroPhase.BREAK
    val isRinging = state.status == PomodoroStatus.RINGING
    val isCompleted = state.status == PomodoroStatus.COMPLETED

    val ringColor = when {
        isRinging -> NothingColors.Red
        isBreak -> NothingColors.Yellow
        else -> NothingColors.White
    }

    val rawSegProgress = if (isRinging || isCompleted) 1f else state.segmentProgressAt(now)
    val animatedSegProgress by animateFloatAsState(
        targetValue = rawSegProgress.coerceIn(0f, 1f),
        animationSpec = tween(220, easing = NothingMotion.StandardEase),
        label = "inlineDialSweep"
    )

    val clockText = if (isRinging || isCompleted) {
        "00:00"
    } else {
        PomodoroSchedule.formatClock(state.segmentRemainingAt(now))
    }
    val clockFontSize = when {
        clockText.length >= 7 -> (dialDiameter.value * 0.19f).coerceIn(22f, 32f).sp
        else -> (dialDiameter.value * 0.24f).coerceIn(28f, 42f).sp
    }

    val roundText = when {
        isCompleted -> "DONE"
        isRinging -> "TIME'S UP"
        currentSeg == null -> ""
        else -> "${currentSeg.roundNumber}/${currentSeg.totalRounds}"
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.padding(top = 4.dp)
    ) {
        // 2 & 3. Centered minimal circular dial with dead-center DotMatrix clock & bottom-interior round counter
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(dialDiameter)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = (size.minDimension / 2f - 4.dp.toPx()).coerceAtLeast(1f)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.16f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    val remainingSweep = (1f - animatedSegProgress).coerceIn(0f, 1f) * 360f
                    if (isRinging) {
                        drawCircle(
                            color = NothingColors.Red,
                            radius = radius,
                            center = center,
                            style = Stroke(width = 3.dp.toPx())
                        )
                    } else if (remainingSweep > 0.5f && !isCompleted) {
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

                // Countdown numerals dead center
                Text(
                    text = clockText,
                    color = if (isRinging) NothingColors.Red else NothingColors.White,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        fontFamily = NothingFonts.DotMatrix,
                        fontSize = clockFontSize,
                        lineHeight = clockFontSize,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Center,
                            trim = LineHeightStyle.Trim.Both
                        )
                    ),
                    modifier = Modifier.align(Alignment.Center)
                )

                // Round/lap counter tucked cleanly inside the bottom interior of the dial circle
                if (roundText.isNotEmpty()) {
                    Text(
                        text = roundText,
                        color = when {
                            isRinging -> NothingColors.Red
                            isBreak -> NothingColors.Yellow
                            else -> NothingColors.TextDim
                        },
                        maxLines = 1,
                        style = TextStyle(
                            fontFamily = NothingFonts.Mono,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.8.sp,
                            fontFeatureSettings = "tnum",
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                            lineHeightStyle = LineHeightStyle(
                                alignment = LineHeightStyle.Alignment.Center,
                                trim = LineHeightStyle.Trim.Both
                            )
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (dialDiameter * 0.17f).coerceAtLeast(14.dp))
                    )
                }
            }
        }

        // 4. Directly below dial: compact +1m pill (or Ringing/Completed action pills)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 4.dp)
        ) {
            when {
                isRinging -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NothingPillButton(
                            text = "End",
                            style = NothingButtonStyle.GHOST_HAIRLINE,
                            height = 34.dp,
                            enabled = !isStopDisabled,
                            onClick = onStop,
                            modifier = Modifier
                                .width(86.dp)
                                .graphicsLayer { alpha = if (isStopDisabled) 0.30f else 1f }
                        )
                        NothingPillButton(
                            text = if (state.finishSessionAfterRing) "Stop alarm" else "Continue",
                            style = NothingButtonStyle.DESTRUCTIVE_RED,
                            height = 34.dp,
                            strongHaptic = true,
                            onClick = onStopRingAdvance,
                            modifier = Modifier.width(128.dp)
                        )
                    }
                }
                isCompleted -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NothingPillButton(
                            text = "Done",
                            style = NothingButtonStyle.GHOST_HAIRLINE,
                            height = 34.dp,
                            onClick = onDoneCompleted,
                            modifier = Modifier.width(96.dp)
                        )
                        NothingPillButton(
                            text = "Restart",
                            style = NothingButtonStyle.PRIMARY_INVERTED,
                            height = 34.dp,
                            strongHaptic = true,
                            onClick = onRestart,
                            modifier = Modifier.width(108.dp)
                        )
                    }
                }
                else -> {
                    val plusInt = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(28.dp)
                            .expressivePressScale(plusInt, 0.94f)
                            .clip(CircleShape)
                            .background(NothingColors.Surface2)
                            .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                            .clickable(
                                interactionSource = plusInt,
                                indication = null,
                                onClick = onAddOneMinute
                            )
                            .padding(horizontal = 14.dp)
                    ) {
                        Text(
                            text = "+1m",
                            color = NothingColors.White,
                            maxLines = 1,
                            style = TextStyle(
                                fontFamily = NothingFonts.Mono,
                                fontSize = 11.sp,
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
        }
    }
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
    val hasActiveMix by remember(ambientStateProvider) {
        derivedStateOf { ambientStateProvider().activeMixId != null }
    }
    val hasSleepTimer by remember(ambientStateProvider) {
        derivedStateOf { ambientStateProvider().sleepTimerEndMillis != null }
    }

    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
    ) {
        // Top circle: Starter & Custom Mixes / Save Preset (inverted white when a mix is active or open)
        val mixInverted = hasActiveMix || showMixPopover
        val mixInt = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(46.dp)
                .expressivePressScale(mixInt, 0.92f)
                .clip(CircleShape)
                .background(if (mixInverted) NothingColors.White else NothingColors.Surface2)
                .border(
                    1.dp,
                    if (mixInverted) NothingColors.White else NothingColors.HairlineStrong,
                    CircleShape
                )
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
                imageVector = if (showMixPopover) Icons.Rounded.Close else Icons.Rounded.LibraryMusic,
                contentDescription = if (showMixPopover) "Close mixes menu" else "Mixes and presets",
                tint = if (mixInverted) NothingColors.Black else NothingColors.White,
                modifier = Modifier.size(21.dp)
            )
        }

        // Middle circle: Active Mixer / Sleep Timer (inverted when sleep timer active or open)
        val activeInverted = hasSleepTimer || showActiveSoundsPopover
        val activeInt = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(46.dp)
                .expressivePressScale(activeInt, 0.92f)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(if (activeInverted) NothingColors.White else NothingColors.Surface2)
                    .border(
                        1.dp,
                        when {
                            activeInverted -> NothingColors.White
                            activeSoundCount > 0 -> NothingColors.White.copy(alpha = 0.42f)
                            else -> NothingColors.HairlineStrong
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
                        "Close active sounds mixer"
                    } else {
                        "Active mixer ($activeSoundCount)"
                    },
                    tint = when {
                        activeInverted -> NothingColors.Black
                        activeSoundCount > 0 -> NothingColors.White
                        else -> NothingColors.White.copy(alpha = 0.72f)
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
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (hasSleepTimer) NothingColors.Yellow else NothingColors.White)
                        .border(1.dp, NothingColors.Black, CircleShape)
                ) {
                    Text(
                        text = if (activeSoundCount > 9) "9+" else "$activeSoundCount",
                        color = NothingColors.Black,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = TextStyle(
                            fontFamily = NothingFonts.Sans,
                            fontSize = 9.5.sp,
                            lineHeight = 9.5.sp,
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
            } else if (hasSleepTimer && !showActiveSoundsPopover) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 1.dp, end = 1.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(NothingColors.Yellow)
                        .border(1.dp, NothingColors.Black, CircleShape)
                )
            }
        }

        // Bottom circle: Favorites / Shuffle / Options menu
        val menuInt = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(46.dp)
                .expressivePressScale(menuInt, 0.92f)
                .clip(CircleShape)
                .background(if (showMenuPopover) NothingColors.White else NothingColors.Surface2)
                .border(
                    1.dp,
                    if (showMenuPopover) NothingColors.White else NothingColors.HairlineStrong,
                    CircleShape
                )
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
                tint = if (showMenuPopover) NothingColors.Black else NothingColors.White,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

private const val NEW_TODO_FOCUS_KEY = "__new_todo_draft__"

/**
 * Yellow 5-line To-Do Notepad Card:
 * - Solid Nothing Yellow (#FFC700), rounded 22.dp, #000000 high-contrast ink.
 * - 5 equal horizontal sections separated by 4 dotted horizontal lines (remembered PathEffect).
 * - Normal mode: top-right shows Pencil icon; tapping a task row toggles done/strikethrough.
 * - Edit mode: top-right smoothly morphs Pencil → Check (zero-overshoot mechanical tween);
 *   tapping any existing task focuses its inline BasicTextField (never strikes it through).
 *   Backspacing an existing task until empty deletes it immediately and animates remaining rows
 *   stepping up smoothly (240ms StandardEase, zero bounce).
 * - Auto-saves on Check tap, Back, tab switch, or tapping anywhere outside the card bounds.
 */
@Composable
private fun FocusYellowNotepadCard(
    todos: List<FocusTodoItem>,
    promptPhrase: String,
    isEditing: Boolean,
    draft: String,
    editDrafts: Map<String, TextFieldValue>,
    activeFocusKey: String?,
    newDraftFocusRequester: FocusRequester,
    showStrictCurtain: Boolean,
    strictDisableStopChecked: Boolean,
    onStrictDisableStopChange: (Boolean) -> Unit,
    onStrictStart: () -> Unit,
    onStrictDismiss: () -> Unit,
    onStartEditing: () -> Unit,
    onExitEditing: () -> Unit,
    onFocusKeyChange: (String?) -> Unit,
    onExistingDraftChange: (String, TextFieldValue) -> Unit,
    onAdvanceFromExisting: (String) -> Unit,
    onDraftChange: (String) -> Unit,
    onCommitLine: () -> Unit,
    onToggleTodo: (String) -> Unit,
    onClearCompletedTodos: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val cardShape = remember { RoundedCornerShape(22.dp) }
    val lineColor = remember { Color.Black.copy(alpha = 0.28f) }
    val lineStrokePx = remember(density) { with(density) { 1.4.dp.toPx() } }
    val dashEffect = remember(density) {
        val dotPx = with(density) { 1.2.dp.toPx() }
        val gapPx = with(density) { 5.2.dp.toPx() }
        PathEffect.dashPathEffect(floatArrayOf(dotPx, gapPx), 0f)
    }

    val orderedTodos = remember(todos) { todos.asReversed().take(AmbientSoundManager.MAX_TODOS) }
    val hasTodos = orderedTodos.isNotEmpty()
    val allTodosDone = hasTodos && orderedTodos.all { it.done }
    val showNewDraftRow = isEditing && orderedTodos.size < AmbientSoundManager.MAX_TODOS
    var todoClearing by remember { mutableStateOf(false) }
    val todoBatchAlpha = remember { Animatable(1f) }
    val itemFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }

    // Prune stale FocusRequesters when tasks are deleted or cleared.
    LaunchedEffect(orderedTodos) {
        val liveIds = orderedTodos.mapTo(HashSet()) { it.id }
        itemFocusRequesters.keys.retainAll(liveIds)
    }

    LaunchedEffect(isEditing, activeFocusKey, orderedTodos.size) {
        if (!isEditing) return@LaunchedEffect
        val target = activeFocusKey ?: return@LaunchedEffect
        delay(24L)
        val requester = if (target == NEW_TODO_FOCUS_KEY) {
            if (showNewDraftRow) newDraftFocusRequester else null
        } else {
            itemFocusRequesters[target]
        }
        if (requester != null) {
            runCatching { requester.requestFocus() }
            keyboardController?.show()
        }
    }

    LaunchedEffect(allTodosDone, isEditing, todos.size) {
        if (allTodosDone && !isEditing) {
            delay(350L)
            todoClearing = true
            todoBatchAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = 220,
                    easing = NothingMotion.DecelEase
                )
            )
            onClearCompletedTodos()
            todoClearing = false
            todoBatchAlpha.snapTo(1f)
        } else {
            todoClearing = false
            todoBatchAlpha.snapTo(1f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(NothingColors.Yellow)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = size.height / 5f
            val insetX = 14.dp.toPx()
            for (i in 1..4) {
                val y = step * i
                drawLine(
                    color = lineColor,
                    start = Offset(insetX, y),
                    end = Offset(size.width - insetX, y),
                    strokeWidth = lineStrokePx,
                    cap = StrokeCap.Round,
                    pathEffect = dashEffect
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val slotHeightDp = maxHeight / AmbientSoundManager.MAX_TODOS

            if (!hasTodos && !isEditing) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = slotHeightDp * 2f)
                        .height(slotHeightDp)
                ) {
                    Text(
                        text = promptPhrase,
                        fontFamily = NothingFonts.Sans,
                        fontSize = 18.5.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    )
                }
            } else {
                LazyColumn(
                    userScrollEnabled = false,
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = orderedTodos,
                        key = { _, item -> item.id },
                        contentType = { _, _ -> "todo_row" }
                    ) { index, item ->
                        val rowEndPad by animateDpAsState(
                            targetValue = if (index == 0) 54.dp else 18.dp,
                            animationSpec = tween(
                                durationMillis = NothingMotion.EXPAND_MS,
                                easing = NothingMotion.StandardEase
                            ),
                            label = "todoRowEndPad"
                        )
                        val rowInteraction = remember(item.id) { MutableInteractionSource() }
                        val itemRequester = remember(item.id) {
                            itemFocusRequesters.getOrPut(item.id) { FocusRequester() }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillParentMaxWidth()
                                .height(slotHeightDp)
                                .animateItem(
                                    fadeInSpec = tween(
                                        durationMillis = 180,
                                        easing = NothingMotion.DecelEase
                                    ),
                                    placementSpec = tween(
                                        durationMillis = NothingMotion.EXPAND_MS,
                                        easing = NothingMotion.StandardEase
                                    ),
                                    fadeOutSpec = tween(
                                        durationMillis = 160,
                                        easing = NothingMotion.StandardEase
                                    )
                                )
                                .graphicsLayer { alpha = todoBatchAlpha.value }
                                .clickable(
                                    interactionSource = rowInteraction,
                                    indication = null,
                                    enabled = !todoClearing,
                                    onClick = {
                                        if (isEditing) {
                                            // Edit mode: tapping focuses inline field without toggling done/strikethrough.
                                            onFocusKeyChange(item.id)
                                            runCatching { itemRequester.requestFocus() }
                                            keyboardController?.show()
                                        } else {
                                            performCrispHaptic(context, strong = false)
                                            onToggleTodo(item.id)
                                        }
                                    }
                                )
                                .padding(
                                    start = 18.dp,
                                    end = rowEndPad
                                )
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(19.dp)
                                    .clip(CircleShape)
                                    .background(if (item.done) Color.Black else Color.Transparent)
                                    .border(
                                        1.8.dp,
                                        if (isEditing && !item.done) Color.Black.copy(alpha = 0.65f) else Color.Black,
                                        CircleShape
                                    )
                            ) {
                                if (item.done) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Done",
                                        tint = NothingColors.Yellow,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            if (isEditing) {
                                val fieldValue = editDrafts[item.id] ?: TextFieldValue(
                                    text = item.text,
                                    selection = TextRange(item.text.length)
                                )
                                BasicTextField(
                                    value = fieldValue,
                                    onValueChange = { incoming -> onExistingDraftChange(item.id, incoming) },
                                    singleLine = true,
                                    cursorBrush = SolidColor(Color.Black),
                                    textStyle = TextStyle(
                                        fontFamily = NothingFonts.Sans,
                                        fontSize = 17.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (item.done) Color.Black.copy(alpha = 0.55f) else Color.Black
                                    ),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Sentences,
                                        imeAction = if (index < AmbientSoundManager.MAX_TODOS - 1) {
                                            ImeAction.Next
                                        } else {
                                            ImeAction.Done
                                        }
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { onAdvanceFromExisting(item.id) },
                                        onDone = { onAdvanceFromExisting(item.id) }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(itemRequester)
                                )
                            } else {
                                Text(
                                    text = item.text,
                                    fontFamily = NothingFonts.Sans,
                                    fontSize = 17.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (item.done) Color.Black.copy(alpha = 0.42f) else Color.Black,
                                    textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (showNewDraftRow) {
                        item(
                            key = NEW_TODO_FOCUS_KEY,
                            contentType = "todo_new_draft"
                        ) {
                            val draftSlotIndex = orderedTodos.size
                            val draftEndPad by animateDpAsState(
                                targetValue = if (draftSlotIndex == 0) 54.dp else 18.dp,
                                animationSpec = tween(
                                    durationMillis = NothingMotion.EXPAND_MS,
                                    easing = NothingMotion.StandardEase
                                ),
                                label = "todoDraftEndPad"
                            )
                            val draftRowInt = remember { MutableInteractionSource() }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillParentMaxWidth()
                                    .height(slotHeightDp)
                                    .animateItem(
                                        fadeInSpec = tween(
                                            durationMillis = 180,
                                            easing = NothingMotion.DecelEase
                                        ),
                                        placementSpec = tween(
                                            durationMillis = NothingMotion.EXPAND_MS,
                                            easing = NothingMotion.StandardEase
                                        ),
                                        fadeOutSpec = tween(
                                            durationMillis = 160,
                                            easing = NothingMotion.StandardEase
                                        )
                                    )
                                    .clickable(
                                        interactionSource = draftRowInt,
                                        indication = null,
                                        onClick = {
                                            onFocusKeyChange(NEW_TODO_FOCUS_KEY)
                                            runCatching { newDraftFocusRequester.requestFocus() }
                                            keyboardController?.show()
                                        }
                                    )
                                    .padding(
                                        start = 18.dp,
                                        end = draftEndPad
                                    )
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(19.dp)
                                        .clip(CircleShape)
                                        .border(1.8.dp, Color.Black.copy(alpha = 0.50f), CircleShape)
                                )
                                Spacer(Modifier.width(12.dp))
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (draft.isEmpty()) {
                                        Text(
                                            text = "Add task",
                                            fontFamily = NothingFonts.Sans,
                                            fontSize = 17.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color.Black.copy(alpha = 0.34f),
                                            maxLines = 1
                                        )
                                    }
                                    BasicTextField(
                                        value = draft,
                                        onValueChange = onDraftChange,
                                        singleLine = true,
                                        cursorBrush = SolidColor(Color.Black),
                                        textStyle = TextStyle(
                                            fontFamily = NothingFonts.Sans,
                                            fontSize = 17.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black
                                        ),
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences,
                                            imeAction = if (draftSlotIndex < AmbientSoundManager.MAX_TODOS - 1) {
                                                ImeAction.Next
                                            } else {
                                                ImeAction.Done
                                            }
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = { onCommitLine() },
                                            onDone = { onCommitLine() }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(newDraftFocusRequester)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val editInt = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 8.dp)
                .size(40.dp)
                .expressivePressScale(editInt, 0.90f)
                .clip(CircleShape)
                .clickable(
                    interactionSource = editInt,
                    indication = null,
                    enabled = !showStrictCurtain,
                    onClick = {
                        performCrispHaptic(context, strong = false)
                        if (isEditing) onExitEditing() else onStartEditing()
                    }
                )
        ) {
            AnimatedContent(
                targetState = isEditing,
                transitionSpec = {
                    (fadeIn(tween(durationMillis = 180, easing = NothingMotion.DecelEase)) +
                        scaleIn(
                            initialScale = 0.85f,
                            animationSpec = tween(durationMillis = 180, easing = NothingMotion.DecelEase)
                        )) togetherWith (
                        fadeOut(tween(durationMillis = 140, easing = NothingMotion.StandardEase)) +
                            scaleOut(
                                targetScale = 0.85f,
                                animationSpec = tween(durationMillis = 140, easing = NothingMotion.StandardEase)
                            )
                        )
                },
                label = "todoEditModeIcon"
            ) { editing ->
                Icon(
                    imageVector = if (editing) Icons.Rounded.Check else Icons.Rounded.Edit,
                    contentDescription = if (editing) "Save and finish editing" else "Edit notepad",
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Yellow slide-down Strict Mode curtain clipped strictly inside the exact Top Card shape.
        AnimatedVisibility(
            visible = showStrictCurtain,
            enter = slideInVertically(
                animationSpec = tween(
                    durationMillis = 280,
                    easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
                )
            ) { -it },
            exit = slideOutVertically(
                animationSpec = tween(
                    durationMillis = 240,
                    easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
                )
            ) { -it },
            modifier = Modifier.fillMaxSize()
        ) {
            FocusStrictModeCurtain(
                disableStopChecked = strictDisableStopChecked,
                onDisableStopChange = onStrictDisableStopChange,
                onStart = onStrictStart,
                onDismiss = onStrictDismiss,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private fun canScheduleExactAlarmsCompat(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val am = context.getSystemService(AlarmManager::class.java) ?: return true
    return am.canScheduleExactAlarms()
}

@Composable
private fun FocusAmbientSoundsOverlay(
    ambientSoundManager: AmbientSoundManager,
    ambientStateState: State<AmbientSoundState>,
    maxWidthDp: Dp,
    maxHeightDp: Dp,
    screenWidthPx: Float,
    progressAnim: Animatable<Float, *>,
    onKeepOpen: () -> Unit,
    onDismiss: () -> Unit,
    onOpenPresetsDialog: () -> Unit,
    onOpenSleepTimerDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val safeWidthPx = screenWidthPx.coerceAtLeast(1f)
    val gridState = rememberLazyGridState()

    val ambientStateProvider: () -> AmbientSoundState = remember(ambientStateState) {
        { ambientStateState.value }
    }
    val favoriteOrder by remember(ambientStateState) {
        derivedStateOf { ambientStateState.value.favoriteOrder }
    }
    val favoriteItems = remember(favoriteOrder) {
        favoriteOrder.mapNotNull { AmbientCatalog.byId[it] }
    }

    var searchQuery by remember { mutableStateOf("") }
    var showMixPopover by remember { mutableStateOf(false) }
    var showActiveSoundsPopover by remember { mutableStateOf(false) }
    var showAddPlaylistPopover by remember { mutableStateOf(false) }
    var showMenuPopover by remember { mutableStateOf(false) }
    val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(showActiveSoundsPopover) {
        if (!showActiveSoundsPopover) showAddPlaylistPopover = false
    }

    BackHandler(
        enabled = showMixPopover || showActiveSoundsPopover || showAddPlaylistPopover ||
            showMenuPopover || searchQuery.isNotEmpty()
    ) {
        when {
            showAddPlaylistPopover -> showAddPlaylistPopover = false
            showMixPopover || showActiveSoundsPopover || showMenuPopover -> {
                showMixPopover = false
                showActiveSoundsPopover = false
                showMenuPopover = false
            }
            searchQuery.isNotEmpty() -> searchQuery = ""
        }
    }

    var lastCapToastMillis by remember { mutableLongStateOf(0L) }
    val onToggleSound = remember(ambientSoundManager, context) {
        { id: String ->
            val accepted = ambientSoundManager.toggleSound(id)
            if (!accepted) {
                performCrispHaptic(context, strong = true)
                val now = SystemClock.elapsedRealtime()
                if (now - lastCapToastMillis >= 1500L) {
                    lastCapToastMillis = now
                    Toast.makeText(
                        context,
                        "Max ${AmbientSoundManager.MAX_ACTIVE_SOUNDS} sounds active",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            Unit
        }
    }
    val onToggleFav = remember(ambientSoundManager) {
        { id: String -> ambientSoundManager.toggleFavorite(id) }
    }
    val onVolumeChange = remember(ambientSoundManager) {
        { id: String, vol: Float -> ambientSoundManager.setSoundVolume(id, vol) }
    }

    val filteredSounds = remember(searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) emptyList()
        else AmbientCatalog.allSounds.filter { it.searchKey.contains(q) }
    }

    val anyPopoverOpen by rememberUpdatedState(
        showMixPopover || showActiveSoundsPopover || showAddPlaylistPopover || showMenuPopover
    )
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnKeepOpen by rememberUpdatedState(onKeepOpen)

    val menuMaxHeightDp = (maxHeightDp - 310.dp).coerceAtLeast(220.dp)
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeBottomDp = with(density) { WindowInsets.ime.getBottom(density).toDp() }
    val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val activePopupWidthDp = (maxWidthDp * 0.84f).coerceIn(280.dp, 380.dp)
    val activeStackBottomDp = if (imeBottomDp > navBottomDp) {
        imeBottomDp + 16.dp
    } else {
        navBottomDp + 190.dp
    }
    val effectiveActiveMaxHeight = if (imeBottomDp > navBottomDp) {
        (maxHeightDp - activeStackBottomDp - statusBarTopDp - 130.dp).coerceAtLeast(110.dp)
    } else {
        menuMaxHeightDp
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progressAnim.value.coerceIn(0f, 1f)
                translationX = -(1f - p) * safeWidthPx
            }
            .background(NothingColors.Black)
            .pointerInput(safeWidthPx) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (anyPopoverOpen) return@awaitEachGesture
                    var totalX = 0f
                    var totalY = 0f
                    var draggingClose = false
                    var released = false
                    var startProgress = progressAnim.value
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
                                released = true
                                if (draggingClose) {
                                    val vx = velocityTracker?.calculateVelocity()?.x ?: 0f
                                    dragChannel?.close()
                                    dragChannel = null
                                    snapJob?.cancel()
                                    snapJob = null
                                    if (vx < -480f || progressAnim.value <= 0.75f) {
                                        currentOnDismiss()
                                    } else {
                                        currentOnKeepOpen()
                                    }
                                }
                                break
                            }
                            if (change.isConsumed && !draggingClose) {
                                // Respect SlimVolumeSlider horizontal drags and other controls
                                break
                            }
                            val delta = change.positionChange()
                            totalX += delta.x
                            totalY += delta.y

                            if (!draggingClose) {
                                if (abs(totalY) > slop && abs(totalY) > abs(totalX)) {
                                    break
                                }
                                if (totalX < -slop && abs(totalX) > abs(totalY) * 1.3f) {
                                    draggingClose = true
                                    startProgress = progressAnim.value
                                    change.consume()
                                    velocityTracker = VelocityTracker().also {
                                        it.addPosition(down.uptimeMillis, down.position)
                                        it.addPosition(change.uptimeMillis, change.position)
                                    }
                                    val ch = Channel<Float>(Channel.CONFLATED)
                                    dragChannel = ch
                                    snapJob = scope.launch {
                                        for (target in ch) {
                                            progressAnim.snapTo(target)
                                        }
                                    }
                                    ch.trySend((startProgress + totalX / safeWidthPx).coerceIn(0f, 1f))
                                }
                            } else {
                                change.consume()
                                velocityTracker?.addPosition(change.uptimeMillis, change.position)
                                dragChannel?.trySend((startProgress + totalX / safeWidthPx).coerceIn(0f, 1f))
                            }
                        }
                    } finally {
                        dragChannel?.close()
                        snapJob?.cancel()
                        if (draggingClose && !released) {
                            if (progressAnim.value <= 0.75f) {
                                currentOnDismiss()
                            } else {
                                currentOnKeepOpen()
                            }
                        }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top bar: subtle [ 6 / 6 ] cap badge on left (when full) + circular bordered '×' button on right
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, start = 16.dp, end = 16.dp)
            ) {
                val activeSoundCount by remember(ambientStateProvider) {
                    derivedStateOf { ambientStateProvider().selectedVolumes.size }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeSoundCount >= AmbientSoundManager.MAX_ACTIVE_SOUNDS,
                    enter = fadeIn(tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase)),
                    exit = fadeOut(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase)),
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    NothingBracketBadge(
                        text = "$activeSoundCount / ${AmbientSoundManager.MAX_ACTIVE_SOUNDS}",
                        color = NothingColors.White
                    )
                }

                val closeInt = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(40.dp)
                        .expressivePressScale(closeInt, 0.92f)
                        .clip(CircleShape)
                        .background(NothingColors.Surface2)
                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .clickable(
                            interactionSource = closeInt,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, false)
                                onDismiss()
                            }
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close ambient sounds",
                        tint = NothingColors.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Clean bold header strictly reading "Ambient Sounds." (zero subtitles or badges)
            Text(
                text = "Ambient Sounds.",
                fontFamily = NothingFonts.Heading,
                fontSize = 31.sp,
                fontWeight = FontWeight.Bold,
                color = NothingColors.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 6.dp, bottom = 18.dp)
            )

            // Sharp-cornered rectangular search bar matching the catalog card grid
            AmbientSharpSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search 84 sounds...",
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(Modifier.height(8.dp))

            // 2-column sharp-cornered LazyVerticalGrid with stable key = { it.id }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = gridState,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = navBottomDp + 224.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (searchQuery.isNotBlank()) {
                    if (filteredSounds.isEmpty()) {
                        item(key = "no_matches", span = { GridItemSpan(2) }) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp)
                            ) {
                                Text(
                                    text = "No matching sounds.",
                                    fontFamily = NothingFonts.Sans,
                                    fontSize = 14.sp,
                                    color = NothingColors.TextDim
                                )
                            }
                        }
                    } else {
                        gridItems(
                            items = filteredSounds,
                            key = { it.id },
                            contentType = { "sound_card" }
                        ) { item ->
                            SoundCardSlot(
                                item = item,
                                ambientStateProvider = ambientStateProvider,
                                onToggle = onToggleSound,
                                onToggleFavorite = onToggleFav,
                                onVolumeChange = onVolumeChange,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    if (favoriteItems.isNotEmpty()) {
                        item(
                            key = "amb_cat_favorites",
                            span = { GridItemSpan(2) },
                            contentType = "cat_header"
                        ) {
                            MoodistCategoryHeader(
                                title = "Favorites",
                                icon = Icons.Rounded.Favorite,
                                stemHeight = 20.dp,
                                topSpacing = 4.dp
                            )
                        }
                        gridItems(
                            items = favoriteItems,
                            key = { "fav_${it.id}" },
                            contentType = { "sound_card" }
                        ) { item ->
                            SoundCardSlot(
                                item = item,
                                ambientStateProvider = ambientStateProvider,
                                onToggle = onToggleSound,
                                onToggleFavorite = onToggleFav,
                                onVolumeChange = onVolumeChange,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    AmbientCatalog.categories.forEachIndexed { catIndex, category ->
                        item(
                            key = "amb_cat_${category.id}",
                            span = { GridItemSpan(2) },
                            contentType = "cat_header"
                        ) {
                            MoodistCategoryHeader(
                                title = category.title,
                                icon = category.icon,
                                stemHeight = if (catIndex == 0 && favoriteItems.isEmpty()) 22.dp else 28.dp,
                                topSpacing = if (catIndex == 0 && favoriteItems.isEmpty()) 4.dp else 8.dp
                            )
                        }
                        val isExpanded = expandedCategories[category.id] == true
                        val overflowIds = OverflowSoundIds[category.id]
                        val visibleSounds = if (overflowIds != null && !isExpanded) {
                            category.sounds.take(DEFAULT_VISIBLE_SOUNDS)
                        } else {
                            category.sounds
                        }
                        gridItems(
                            items = visibleSounds,
                            key = { it.id },
                            contentType = { "sound_card" }
                        ) { item ->
                            SoundCardSlot(
                                item = item,
                                ambientStateProvider = ambientStateProvider,
                                onToggle = onToggleSound,
                                onToggleFavorite = onToggleFav,
                                onVolumeChange = onVolumeChange,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (overflowIds != null) {
                            item(
                                key = "amb_more_${category.id}",
                                span = { GridItemSpan(2) },
                                contentType = "show_more"
                            ) {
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
            }
        }

        // Tap-outside scrim for open popovers
        if (showMixPopover || showActiveSoundsPopover || showAddPlaylistPopover || showMenuPopover) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        onClick = {
                            if (showAddPlaylistPopover && !showMixPopover && !showMenuPopover) {
                                showAddPlaylistPopover = false
                            } else {
                                showMixPopover = false
                                showActiveSoundsPopover = false
                                showAddPlaylistPopover = false
                                showMenuPopover = false
                            }
                        }
                    )
            )
        }

        // Bottom-center floating inverted Play/Pause pill
        val isPlayingAmbient by remember(ambientStateProvider) {
            derivedStateOf { ambientStateProvider().isPlaying }
        }
        val playPillInt = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
                .height(46.dp)
                .widthIn(min = 114.dp)
                .expressivePressScale(playPillInt, 0.94f)
                .clip(CircleShape)
                .background(NothingColors.White)
                .clickable(
                    interactionSource = playPillInt,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = true)
                        ambientSoundManager.togglePlayPause()
                    }
                )
                .padding(horizontal = 20.dp)
        ) {
            Icon(
                imageVector = if (isPlayingAmbient) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlayingAmbient) "Pause ambient sounds" else "Play ambient sounds",
                tint = NothingColors.Black,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isPlayingAmbient) "Pause" else "Play",
                fontFamily = NothingFonts.Sans,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = NothingColors.Black
            )
        }

        // Starter & Custom Mixes / Save Preset popover
        AnimatedVisibility(
            visible = showMixPopover,
            enter = fadeIn(tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase)),
            exit = fadeOut(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 14.dp, bottom = 190.dp)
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

        // Active Sound Mixer popover
        AnimatedVisibility(
            visible = showActiveSoundsPopover,
            enter = fadeIn(tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase)),
            exit = fadeOut(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = activeStackBottomDp)
        ) {
            val ambientState = ambientStateState.value
            var activeCardHeightPx by remember { mutableIntStateOf(0) }
            val pillGapDp = 8.dp
            val pillGapPx = with(density) { pillGapDp.roundToPx() }
            val slideExtraPx = with(density) { 18.dp.roundToPx() }
            val pillBottomPadDp = with(density) { (activeCardHeightPx + pillGapPx).toDp() }

            Box(contentAlignment = Alignment.BottomEnd) {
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
                        ) + fadeIn(tween(150, easing = NothingMotion.DecelEase)),
                        exit = slideOutVertically(
                            animationSpec = tween(durationMillis = 200, easing = NothingMotion.StandardEase),
                            targetOffsetY = { fullHeight -> fullHeight + pillGapPx + slideExtraPx }
                        ) + fadeOut(tween(140, easing = NothingMotion.StandardEase))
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

        // Options menu popover (Presets, Shuffle, Sleep Timer)
        AnimatedVisibility(
            visible = showMenuPopover,
            enter = fadeIn(tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase)),
            exit = fadeOut(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 14.dp, bottom = 190.dp)
        ) {
            val ambientState = ambientStateState.value
            val sleepBadge = ambientState.sleepTimerEndMillis?.let { end ->
                val remSec = ((end - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L)
                val mins = ((remSec + 59L) / 60L).coerceAtLeast(1L)
                "${mins}m"
            }

            FocusOptionsMenuPopover(
                maxHeight = menuMaxHeightDp,
                sleepBadge = sleepBadge,
                onYourPresets = {
                    showMenuPopover = false
                    onOpenPresetsDialog()
                },
                onShuffleSounds = {
                    showMenuPopover = false
                    ambientSoundManager.shuffleMix()
                },
                onSleepTimer = {
                    showMenuPopover = false
                    onOpenSleepTimerDialog()
                }
            )
        }

        // Right-edge vertical stack of 3 circular buttons
        FocusBottomRightStack(
            ambientStateProvider = ambientStateProvider,
            showMixPopover = showMixPopover,
            showActiveSoundsPopover = showActiveSoundsPopover,
            showMenuPopover = showMenuPopover,
            onToggleMix = {
                showActiveSoundsPopover = false
                showMenuPopover = false
                showMixPopover = !showMixPopover
            },
            onToggleActive = {
                showMixPopover = false
                showMenuPopover = false
                showActiveSoundsPopover = !showActiveSoundsPopover
            },
            onToggleMenu = {
                showMixPopover = false
                showActiveSoundsPopover = false
                showMenuPopover = !showMenuPopover
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 14.dp, bottom = 24.dp)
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
                volume = selectedVol ?: 0.50f,
                isLimitReached = s.selectedVolumes.size >= AmbientSoundManager.MAX_ACTIVE_SOUNDS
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
        isLimitReached = cardState.isLimitReached,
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
            .clip(RectangleShape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.HairlineStrong, RectangleShape)
            .padding(vertical = 8.dp, horizontal = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = if (mixes.isEmpty()) "No mixes saved." else "Mixes & Presets",
                fontFamily = NothingFonts.Sans,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = NothingColors.White,
                modifier = Modifier.weight(1f)
            )
        }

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
                        cornerRadius = 0.dp,
                        revealCornerRadius = 0.dp,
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Active sounds",
                    fontFamily = NothingFonts.Sans,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NothingColors.White,
                    maxLines = 1
                )
                if (activeEntries.size >= AmbientSoundManager.MAX_ACTIVE_SOUNDS) {
                    NothingBracketBadge(
                        text = "${activeEntries.size}/${AmbientSoundManager.MAX_ACTIVE_SOUNDS}",
                        color = NothingColors.GreyDim
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(AmbientSharpShape)
                    .clickable(
                        interactionSource = addPlaylistInt,
                        indication = null,
                        enabled = hasActive,
                        onClick = onAddToPlaylistClick
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Save",
                    fontFamily = NothingFonts.Sans,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (hasActive) NothingColors.White else NothingColors.TextDim,
                    maxLines = 1
                )
                Spacer(Modifier.width(2.dp))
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
    onYourPresets: () -> Unit,
    onShuffleSounds: () -> Unit,
    onSleepTimer: () -> Unit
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
    val presets by pomodoroManager.presets.collectAsStateWithLifecycle()
    val activeState by pomodoroManager.activeState.collectAsStateWithLifecycle()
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
            formatTimerSubtitle(preset, separator = "  |  ")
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

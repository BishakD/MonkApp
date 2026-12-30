package com.brainguard.app.ui.screens

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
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
private val PopoverShape = AmbientSharpShape
private val EmptyStringSet: Set<String> = emptySet()

private val FOCUS_NAV_BAR_HEIGHT_DP: Dp = 59.dp
private val FOCUS_HOME_NAV_CLEARANCE_DP: Dp = 74.dp
private val FOCUS_MINI_PLAYER_SLOT_HEIGHT_DP: Dp = 59.dp
private val FOCUS_CORNER_LIFT_DELTA_DP: Dp = 59.dp
private val FULL_PLAYER_DIAL_DIAMETER_DP: Dp = 220.dp
private val FULL_PLAYER_CONTROL_DIAMETER_DP: Dp = 56.dp
private val FULL_PLAYER_CONTROL_ICON_DP: Dp = 24.dp
private val MINI_PLAYER_HAIRLINE_COLOR: Color = Color.White.copy(alpha = 0.14f)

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

private fun formatTimerSubtitle(preset: PomodoroPreset): String {
    val totalPart = PomodoroSchedule.formatCompactDuration(preset.totalMinutes)
    return if (preset.breakMinutes > 0) {
        "${preset.focusMinutes}m | ${preset.breakMinutes}m | $totalPart"
    } else {
        "${preset.focusMinutes}m | $totalPart"
    }
}

private fun formatActiveSubtitle(state: PomodoroActiveState): String {
    val totalPart = PomodoroSchedule.formatCompactDuration(state.totalMinutes)
    return if (state.breakMinutes > 0) {
        "${state.focusMinutes}m | ${state.breakMinutes}m | $totalPart"
    } else {
        "${state.focusMinutes}m | $totalPart"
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
 * Distraction-free pure-AMOLED Focus home screen featuring:
 * - Clean left-aligned "Focus" heading.
 * - Yellow 5-line To-Do Notepad card (#FFC700) with dotted dividers, pencil editor button,
 *   5 readable slots, auto-clearing on final completion, and 8 rotating prompts seeded on resume.
 * - Compact #141414 Timers Card preserving tap-to-edit, pin, play, and swipe-to-delete.
 * - Floating bottom corner MusicNote (♪) and Add (+) circle buttons with precision animation
 *   (lifting cleanly above Mini-Player, animating downward ONLY on session completion while collapsed).
 * - Spotify-style expanding Full-Screen Active Timer Player with vertical drag-down collapse,
 *   plus a full-screen Ambient Sounds overlay preserving all 84 Moodist sounds and popovers.
 */
@Composable
fun FocusScreen(
    pomodoroManager: PomodoroManager,
    ambientSoundManager: AmbientSoundManager,
    panelController: FocusTimersPanelController,
    onOpenTimersPanel: () -> Unit,
    focusPromptSeed: Int = 0,
    ambientExpandProgress: Animatable<Float, AnimationVector1D> = remember { Animatable(0f) },
    miniPlayerPresence: Animatable<Float, AnimationVector1D> = remember { Animatable(0f) },
    isFullScreenOverlayOpen: Boolean = false,
    isFocusHome: Boolean = true,
    onExpandTimer: () -> Unit = {},
    onOpenAmbientSounds: () -> Unit = {},
    onCloseAmbientSounds: () -> Unit = {},
    onAmbientDragStateChanged: (Boolean) -> Unit = {},
    onAddTimer: () -> Unit = {},
    onEditTimer: (PomodoroPreset) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val activeStateState = pomodoroManager.activeState.collectAsStateWithLifecycle()
    val todayFocusMillisState = pomodoroManager.todayFocusMillis.collectAsStateWithLifecycle()
    val ambientStateState = ambientSoundManager.state.collectAsStateWithLifecycle()
    val presetsState = pomodoroManager.presets.collectAsStateWithLifecycle()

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
    var rootHeightPx by remember { mutableIntStateOf(0) }

    val currentActive = activeStateState.value
    val hasActiveUncompleted = currentActive != null && currentActive.status != PomodoroStatus.COMPLETED

    // Lightweight minute-aligned tick while RUNNING so "You Focused for X today!!!" stays fresh
    val sharedNowMillisState = remember { mutableLongStateOf(System.currentTimeMillis()) }
    var exactAlarmAllowed by remember { mutableStateOf(canScheduleExactAlarmsCompat(context)) }
    var exactAlarmBannerDismissed by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                pomodoroManager.refreshTodayFocusDay()
                sharedNowMillisState.longValue = System.currentTimeMillis()
                exactAlarmAllowed = canScheduleExactAlarmsCompat(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val sharedTickKey = currentActive?.let {
        Triple(it.status, it.segmentIndex, it.segmentEndTimeMillis)
    }
    LaunchedEffect(sharedTickKey) {
        val snap = activeStateState.value
        sharedNowMillisState.longValue = System.currentTimeMillis()
        if (snap == null ||
            snap.status != PomodoroStatus.RUNNING ||
            snap.currentSegment?.phase != PomodoroPhase.FOCUS
        ) return@LaunchedEffect
        while (true) {
            delay(5_000L)
            sharedNowMillisState.longValue = System.currentTimeMillis()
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
            // Some IMEs send both '\n' and onNext/onDone for a single Enter press; ignore the trailing empty signal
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

    // Auto-save pending edits if the user switches away from the Focus tab while editing.
    DisposableEffect(Unit) {
        onDispose {
            if (currentIsTodoEditing) {
                val edits = todoEditDrafts.mapValues { it.value.text }
                ambientSoundManager.commitTodoEdits(edits = edits, newDraft = todoDraft)
            }
        }
    }

    // Dismiss inline typing cleanly if a full-screen overlay opens over Focus Home
    LaunchedEffect(isFullScreenOverlayOpen) {
        if (isFullScreenOverlayOpen && isTodoEditing) {
            exitTodoEditing(saveDraft = true)
        }
    }

    BackHandler(enabled = isTodoEditing || openSwipePresetId != null) {
        when {
            isTodoEditing -> exitTodoEditing(saveDraft = true)
            openSwipePresetId != null -> openSwipePresetId = null
        }
    }

    val maxWidthDp = if (rootWidthPx > 0) with(density) { rootWidthPx.toDp() } else configuration.screenWidthDp.dp
    val maxHeightDp = if (rootHeightPx > 0) with(density) { rootHeightPx.toDp() } else configuration.screenHeightDp.dp
    val screenWidthPx = (if (rootWidthPx > 0) rootWidthPx.toFloat() else with(density) { maxWidthDp.toPx() }).coerceAtLeast(1f)
    val cornerLiftPx = remember(density) { with(density) { FOCUS_CORNER_LIFT_DELTA_DP.toPx() } }

    val notepadHeightDp = (maxHeightDp * 0.40f).coerceIn(270.dp, 360.dp)
    val formattedTodayFocus by remember(todayFocusMillisState, activeStateState, sharedNowMillisState) {
        derivedStateOf {
            PomodoroSchedule.formatFocusDuration(
                liveTodayFocusMillis(
                    storedTodayMillis = todayFocusMillisState.value,
                    activeState = activeStateState.value,
                    nowMillis = sharedNowMillisState.longValue
                )
            )
        }
    }
    val promptPhrase = remember(focusPromptSeed, formattedTodayFocus) {
        resolveFocusNotepadPhrase(focusPromptSeed, formattedTodayFocus)
    }
    val ambientState = ambientStateState.value

    val canSwipeOpenAmbient by rememberUpdatedState(
        isFocusHome &&
            !isFullScreenOverlayOpen &&
            !isTodoEditing &&
            openSwipePresetId == null &&
            !panelController.isTargetOpen &&
            panelController.progress.value <= 0.002f
    )
    val currentScreenWidthPx by rememberUpdatedState(screenWidthPx)
    val currentOnOpenAmbient by rememberUpdatedState(onOpenAmbientSounds)
    val currentOnCloseAmbient by rememberUpdatedState(onCloseAmbientSounds)
    val currentOnAmbientDrag by rememberUpdatedState(onAmbientDragStateChanged)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NothingColors.Black)
            .onSizeChanged { sz ->
                if (sz.width > 0 && sz.width != rootWidthPx) rootWidthPx = sz.width
                if (sz.height > 0 && sz.height != rootHeightPx) rootHeightPx = sz.height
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
            .pointerInput(Unit) {
                val slop = viewConfiguration.touchSlop
                val edgeIgnoreXPx = 36.dp.toPx()
                val topIgnoreYPx = 88.dp.toPx()
                val minSwipeDxPx = 56.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!canSwipeOpenAmbient) return@awaitEachGesture
                    if (down.position.x < edgeIgnoreXPx || down.position.y < topIgnoreYPx) {
                        return@awaitEachGesture
                    }
                    var totalX = 0f
                    var totalY = 0f
                    var draggingAmbient = false
                    var released = false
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
                                if (draggingAmbient) {
                                    val vx = velocityTracker?.calculateVelocity()?.x ?: 0f
                                    dragChannel?.close()
                                    dragChannel = null
                                    snapJob?.cancel()
                                    snapJob = null
                                    currentOnAmbientDrag(false)
                                    if (vx > 480f || ambientExpandProgress.value >= 0.25f) {
                                        currentOnOpenAmbient()
                                    } else {
                                        currentOnCloseAmbient()
                                    }
                                }
                                break
                            }
                            if (!canSwipeOpenAmbient && !draggingAmbient) {
                                break
                            }
                            if (change.isConsumed && !draggingAmbient) {
                                break
                            }
                            val delta = change.positionChange()
                            totalX += delta.x
                            totalY += delta.y

                            if (!draggingAmbient) {
                                // Yield immediately to vertical scrolling or right-to-left timer row swipe-to-delete
                                if ((abs(totalY) > slop && abs(totalY) > abs(totalX)) || totalX < -slop) {
                                    break
                                }
                                if (totalX >= minSwipeDxPx && abs(totalX) > abs(totalY) * 1.5f) {
                                    draggingAmbient = true
                                    currentOnAmbientDrag(true)
                                    change.consume()
                                    velocityTracker = VelocityTracker().also {
                                        it.addPosition(down.uptimeMillis, down.position)
                                        it.addPosition(change.uptimeMillis, change.position)
                                    }
                                    val ch = Channel<Float>(Channel.CONFLATED)
                                    dragChannel = ch
                                    snapJob = scope.launch {
                                        for (target in ch) {
                                            ambientExpandProgress.snapTo(target)
                                        }
                                    }
                                    ch.trySend((totalX / currentScreenWidthPx).coerceIn(0f, 1f))
                                }
                            } else {
                                change.consume()
                                velocityTracker?.addPosition(change.uptimeMillis, change.position)
                                dragChannel?.trySend((totalX / currentScreenWidthPx).coerceIn(0f, 1f))
                            }
                        }
                    } finally {
                        dragChannel?.close()
                        snapJob?.cancel()
                        if (draggingAmbient) {
                            currentOnAmbientDrag(false)
                            if (!released) {
                                currentOnCloseAmbient()
                            }
                        }
                    }
                }
            }
    ) {
        // 1. Minimal pure-AMOLED Focus Home screen
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(
                    top = 10.dp,
                    bottom = if (hasActiveUncompleted) 224.dp else 156.dp
                )
        ) {
            Text(
                text = "Focus",
                fontFamily = NothingFonts.Heading,
                fontSize = 31.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.sp,
                color = NothingColors.White,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            AnimatedVisibility(
                visible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    !exactAlarmAllowed &&
                    !exactAlarmBannerDismissed,
                enter = fadeIn(tween(durationMillis = 200, easing = NothingMotion.DecelEase)),
                exit = fadeOut(tween(durationMillis = 160, easing = NothingMotion.StandardEase))
            ) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    ExactAlarmPermissionBanner(
                        onOpenSettings = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        },
                        onDismiss = { exactAlarmBannerDismissed = true }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            FocusYellowNotepadCard(
                todos = ambientState.todos,
                promptPhrase = promptPhrase,
                cardHeight = notepadHeightDp,
                isEditing = isTodoEditing,
                draft = todoDraft,
                editDrafts = todoEditDrafts,
                activeFocusKey = activeTodoFocusKey,
                newDraftFocusRequester = todoFocusRequester,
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
                modifier = Modifier.onGloballyPositioned { coords ->
                    todoCardBoundsInRoot = coords.boundsInRoot()
                }
            )

            Spacer(Modifier.height(16.dp))

            FocusTimersCard(
                presets = presetsState.value,
                activeState = currentActive,
                openSwipePresetId = openSwipePresetId,
                onOpenSwipeChange = { openSwipePresetId = it },
                onEditPreset = { preset ->
                    if (isTodoEditing) exitTodoEditing(saveDraft = true)
                    onEditTimer(preset)
                },
                onPlayPreset = { preset ->
                    if (isTodoEditing) exitTodoEditing(saveDraft = true)
                    openSwipePresetId = null
                    val cur = pomodoroManager.activeState.value
                    when {
                        cur != null && cur.presetId == preset.id && cur.status == PomodoroStatus.RUNNING -> {
                            pomodoroManager.pause()
                        }
                        cur != null && cur.presetId == preset.id && cur.status == PomodoroStatus.PAUSED -> {
                            pomodoroManager.resume()
                        }
                        cur != null && cur.presetId == preset.id && cur.status == PomodoroStatus.RINGING -> {
                            onExpandTimer()
                        }
                        else -> {
                            pomodoroManager.startPreset(preset)
                            onExpandTimer()
                        }
                    }
                },
                onDeletePreset = { preset ->
                    if (openSwipePresetId == preset.id) openSwipePresetId = null
                    pomodoroManager.deletePreset(preset.id)
                }
            )
        }

        // 2. Floating bottom corner circle buttons: Ambient Sounds (♪) bottom-left, Add Timer (+) bottom-right
        val musicCornerInt = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 20.dp, bottom = FOCUS_HOME_NAV_CLEARANCE_DP)
                .graphicsLayer {
                    translationY = -cornerLiftPx * miniPlayerPresence.value.coerceIn(0f, 1f)
                }
                .size(48.dp)
                .expressivePressScale(musicCornerInt, 0.92f)
                .clip(CircleShape)
                .background(if (ambientState.isPlaying) NothingColors.White else NothingColors.Surface2)
                .border(
                    1.dp,
                    if (ambientState.isPlaying) NothingColors.White else NothingColors.HairlineStrong,
                    CircleShape
                )
                .clickable(
                    interactionSource = musicCornerInt,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = false)
                        if (isTodoEditing) exitTodoEditing(saveDraft = true)
                        onOpenAmbientSounds()
                    }
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = "Open ambient sounds",
                tint = if (ambientState.isPlaying) NothingColors.Black else NothingColors.White,
                modifier = Modifier.size(22.dp)
            )
        }

        val addCornerInt = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = FOCUS_HOME_NAV_CLEARANCE_DP)
                .graphicsLayer {
                    translationY = -cornerLiftPx * miniPlayerPresence.value.coerceIn(0f, 1f)
                }
                .size(48.dp)
                .expressivePressScale(addCornerInt, 0.92f)
                .clip(CircleShape)
                .background(NothingColors.Surface2)
                .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                .clickable(
                    interactionSource = addCornerInt,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = false)
                        if (isTodoEditing) exitTodoEditing(saveDraft = true)
                        openSwipePresetId = null
                        onAddTimer()
                    }
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add timer",
                tint = NothingColors.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Root-scoped global overlay hosting:
 * - The continuous finger-tracking Full-Screen Active Timer Player (ONLY mounted while expanding/expanded).
 * - The full-screen Ambient Sounds overlay (ONLY mounted while opening/open).
 *
 * When both overlays are collapsed (`progress <= 0.001f` and not dragging), NO `fillMaxSize()`
 * container, scrim, `clickable`, or `pointerInput` node is composed above tab content.
 */
@Composable
fun GlobalFocusOverlayHost(
    pomodoroManager: PomodoroManager,
    ambientSoundManager: AmbientSoundManager,
    playerExpandProgress: Animatable<Float, AnimationVector1D>,
    ambientExpandProgress: Animatable<Float, AnimationVector1D>,
    miniPlayerPresence: Animatable<Float, AnimationVector1D>,
    expandTimerRequestCount: Int,
    openAmbientRequestCount: Int,
    closeAmbientRequestCount: Int,
    isAmbientDraggingFromHome: Boolean,
    onFullScreenOverlayChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isDraggingFromMini: Boolean = false,
    collapseTimerRequestCount: Int = 0,
    onConsumedExpandTimer: () -> Unit = {},
    onConsumedCollapseTimer: () -> Unit = {},
    onConsumedOpenAmbient: () -> Unit = {},
    onConsumedCloseAmbient: () -> Unit = {},
    onTimerExpandedChanged: (Boolean) -> Unit = {},
    rootWidthPx: Int = 0,
    rootHeightPx: Int = 0
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val activeStateState = pomodoroManager.activeState.collectAsStateWithLifecycle()
    val ambientStateState = ambientSoundManager.state.collectAsStateWithLifecycle()

    var isTimerExpanded by rememberSaveable { mutableStateOf(false) }
    var isTimerDragging by remember { mutableStateOf(false) }
    var isAmbientOverlayOpen by rememberSaveable { mutableStateOf(false) }
    var showPresetsDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }

    var ambientTransitionJob by remember { mutableStateOf<Job?>(null) }
    var playerTransitionJob by remember { mutableStateOf<Job?>(null) }
    var exitingFullPlayerSnapshot by remember { mutableStateOf<PomodoroActiveState?>(null) }
    var prevHadActiveTimer by remember {
        val initial = activeStateState.value
        mutableStateOf(initial != null && initial.status != PomodoroStatus.COMPLETED)
    }
    var prevActiveStatus by remember { mutableStateOf(activeStateState.value?.status) }

    val isAnyFullScreenOverlay = isTimerExpanded || isTimerDragging || isDraggingFromMini || isAmbientOverlayOpen || isAmbientDraggingFromHome
    LaunchedEffect(isAnyFullScreenOverlay) {
        onFullScreenOverlayChanged(isAnyFullScreenOverlay)
    }
    LaunchedEffect(isTimerExpanded) {
        onTimerExpandedChanged(isTimerExpanded)
    }
    LaunchedEffect(isDraggingFromMini) {
        if (isDraggingFromMini) {
            playerTransitionJob?.cancel()
            exitingFullPlayerSnapshot = null
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            onFullScreenOverlayChanged(false)
            onTimerExpandedChanged(false)
        }
    }

    val currentActive = activeStateState.value
    val activeStatus = currentActive?.status
    val hasActiveUncompleted = currentActive != null && activeStatus != PomodoroStatus.COMPLETED

    LaunchedEffect(Unit) {
        if (isTimerExpanded && activeStateState.value != null) {
            miniPlayerPresence.snapTo(1f)
            playerExpandProgress.snapTo(1f)
        } else if (hasActiveUncompleted) {
            miniPlayerPresence.snapTo(1f)
            playerExpandProgress.snapTo(0f)
        } else {
            miniPlayerPresence.snapTo(0f)
            playerExpandProgress.snapTo(0f)
        }
        if (isAmbientOverlayOpen) {
            ambientExpandProgress.snapTo(1f)
        } else {
            ambientExpandProgress.snapTo(0f)
        }
    }

    // Shared 1,000 ms tick source running ONLY while a Pomodoro segment is actively RUNNING
    val sharedNowMillisState = remember { mutableLongStateOf(System.currentTimeMillis()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                pomodoroManager.refreshTodayFocusDay()
                sharedNowMillisState.longValue = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val sharedTickKey = currentActive?.let {
        Triple(it.status, it.presetId, it.segmentEndTimeMillis)
    }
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

    LaunchedEffect(activeStatus) {
        pomodoroManager.ensureServiceSynced()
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

    fun expandFullPlayer() {
        playerTransitionJob?.cancel()
        ambientTransitionJob?.cancel()
        exitingFullPlayerSnapshot = null
        isTimerDragging = false
        isAmbientOverlayOpen = false
        isTimerExpanded = true
        playerTransitionJob = scope.launch {
            ambientExpandProgress.snapTo(0f)
            miniPlayerPresence.snapTo(1f)
            playerExpandProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = NothingMotion.DecelEase)
            )
        }
    }

    fun collapseFullPlayer() {
        playerTransitionJob?.cancel()
        isTimerDragging = false
        val cur = activeStateState.value
        val shouldClearCompleted = cur?.status == PomodoroStatus.COMPLETED
        playerTransitionJob = scope.launch {
            if (shouldClearCompleted) {
                exitingFullPlayerSnapshot = cur
                miniPlayerPresence.snapTo(0f)
                pomodoroManager.stopAndDismiss()
            }
            playerExpandProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 280, easing = NothingMotion.StandardEase)
            )
            isTimerExpanded = false
            exitingFullPlayerSnapshot = null
        }
    }

    fun settlePlayerAfterDrag(velocityY: Float, startProgress: Float, currentProgress: Float) {
        isTimerDragging = false
        val shouldExpand = when {
            velocityY < -500f -> true
            velocityY > 500f -> false
            startProgress < 0.5f -> currentProgress >= 0.35f
            else -> currentProgress > 0.65f
        }
        if (shouldExpand) {
            expandFullPlayer()
        } else {
            collapseFullPlayer()
        }
    }

    fun stopAndCollapseFullPlayer() {
        playerTransitionJob?.cancel()
        isTimerDragging = false
        val cur = activeStateState.value
        playerTransitionJob = scope.launch {
            // Precision rule: NO downward corner-button animation on manual stop inside full screen
            exitingFullPlayerSnapshot = cur
            miniPlayerPresence.snapTo(0f)
            pomodoroManager.stopAndDismiss()
            playerExpandProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 280, easing = NothingMotion.StandardEase)
            )
            isTimerExpanded = false
            exitingFullPlayerSnapshot = null
        }
    }

    LaunchedEffect(expandTimerRequestCount) {
        if (expandTimerRequestCount > 0) {
            onConsumedExpandTimer()
            val cur = pomodoroManager.activeState.value
            if (cur != null && cur.status != PomodoroStatus.COMPLETED) {
                expandFullPlayer()
            }
        }
    }

    LaunchedEffect(collapseTimerRequestCount) {
        if (collapseTimerRequestCount > 0) {
            onConsumedCollapseTimer()
            collapseFullPlayer()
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

    // Precision Animation Rule for Mini-Player & Focus Home '+' / '♪' buttons:
    // ONLY animate gliding downward (280ms, StandardEase) when an active timer completes naturally while collapsed.
    LaunchedEffect(activeStatus, isTimerExpanded) {
        val wasActive = prevHadActiveTimer
        val previousStatus = prevActiveStatus
        when {
            hasActiveUncompleted -> {
                miniPlayerPresence.snapTo(1f)
            }
            !isTimerExpanded && wasActive && previousStatus != PomodoroStatus.COMPLETED && activeStatus == PomodoroStatus.COMPLETED -> {
                miniPlayerPresence.snapTo(1f)
                miniPlayerPresence.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 280, easing = NothingMotion.StandardEase)
                )
            }
            isTimerExpanded && activeStatus == PomodoroStatus.COMPLETED -> {
                miniPlayerPresence.snapTo(0f)
            }
            else -> {
                miniPlayerPresence.snapTo(0f)
                if (isTimerExpanded && currentActive == null && playerTransitionJob?.isActive != true) {
                    playerExpandProgress.snapTo(0f)
                    isTimerExpanded = false
                }
            }
        }
        prevHadActiveTimer = hasActiveUncompleted
        prevActiveStatus = activeStatus
    }

    BackHandler(
        enabled = showPresetsDialog || showSleepTimerDialog || isAmbientOverlayOpen || isTimerExpanded
    ) {
        when {
            showPresetsDialog || showSleepTimerDialog -> {
                showPresetsDialog = false
                showSleepTimerDialog = false
            }
            isAmbientOverlayOpen -> closeAmbientOverlay()
            isTimerExpanded -> collapseFullPlayer()
        }
    }

    val maxWidthDp = if (rootWidthPx > 0) with(density) { rootWidthPx.toDp() } else configuration.screenWidthDp.dp
    val maxHeightDp = if (rootHeightPx > 0) with(density) { rootHeightPx.toDp() } else configuration.screenHeightDp.dp
    val screenWidthPx = (if (rootWidthPx > 0) rootWidthPx.toFloat() else with(density) { maxWidthDp.toPx() }).coerceAtLeast(1f)
    val screenHeightPx = if (rootHeightPx > 0) rootHeightPx.toFloat() else with(density) { maxHeightDp.toPx() }
    val navBarContentPx = remember(density) { with(density) { FOCUS_NAV_BAR_HEIGHT_DP.toPx() } }
    val miniSlotHeightPx = remember(density) { with(density) { FOCUS_MINI_PLAYER_SLOT_HEIGHT_DP.toPx() } }
    val navInsetPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val navBarTotalPx = navBarContentPx + navInsetPx
    val miniRestTopPx = (screenHeightPx - navBarTotalPx - miniSlotHeightPx).coerceAtLeast(0f)

    val ambientState = ambientStateState.value
    val activePlayerState = when {
        hasActiveUncompleted -> currentActive
        isTimerExpanded && currentActive != null -> currentActive
        else -> exitingFullPlayerSnapshot
    }
    val shouldRenderFullPlayer by remember(playerExpandProgress, isTimerExpanded, isTimerDragging, isDraggingFromMini) {
        derivedStateOf {
            isTimerExpanded || isTimerDragging || isDraggingFromMini || playerExpandProgress.value > 0.001f
        }
    }
    val shouldRenderAmbient by remember(ambientExpandProgress, isAmbientOverlayOpen, isAmbientDraggingFromHome) {
        derivedStateOf {
            isAmbientOverlayOpen || isAmbientDraggingFromHome || ambientExpandProgress.value > 0.001f
        }
    }

    // Strict Hit-Test Rule: mount zero fillMaxSize() containers when both overlays are collapsed
    if (shouldRenderFullPlayer || shouldRenderAmbient) {
        Box(modifier = modifier.fillMaxSize()) {
            if (shouldRenderFullPlayer) {
                activePlayerState?.let { safePlayerState ->
                    FocusFullScreenTimerOverlay(
                        state = safePlayerState,
                        ambientIsPlaying = ambientState.isPlaying,
                        nowMillisProvider = sharedNowMillisProvider,
                        progressAnim = playerExpandProgress,
                        miniPresenceAnim = miniPlayerPresence,
                        screenHeightPx = screenHeightPx,
                        miniRestTopPx = miniRestTopPx,
                        miniHeightPx = miniSlotHeightPx,
                        canInteract = !isAmbientOverlayOpen && !isAmbientDraggingFromHome,
                        isDraggingFromMini = isDraggingFromMini,
                        onDragStart = {
                            playerTransitionJob?.cancel()
                            isTimerDragging = true
                        },
                        onDragEnd = { velocityY, startProgress, currentProgress ->
                            settlePlayerAfterDrag(velocityY, startProgress, currentProgress)
                        },
                        onCollapse = { collapseFullPlayer() },
                        onOpenAmbientSounds = { openAmbientOverlay() },
                        onReset = { pomodoroManager.reset() },
                        onPause = { pomodoroManager.pause() },
                        onResume = { pomodoroManager.resume() },
                        onSkip = { pomodoroManager.skipSegment() },
                        onAddOneMinute = { pomodoroManager.addOneMinute() },
                        onStop = { stopAndCollapseFullPlayer() },
                        onStopRingAdvance = { pomodoroManager.stopRingAndAdvance() },
                        onRestart = {
                            pomodoroManager.startPreset(
                                PomodoroPreset(
                                    id = safePlayerState.presetId,
                                    label = safePlayerState.label,
                                    focusMinutes = safePlayerState.focusMinutes,
                                    breakMinutes = safePlayerState.breakMinutes,
                                    totalMinutes = safePlayerState.totalMinutes
                                )
                            )
                        },
                        onDoneCompleted = { collapseFullPlayer() },
                        modifier = Modifier.zIndex(10f)
                    )
                }
            }

            if (shouldRenderAmbient) {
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

/**
 * Compact single-bar pure-AMOLED (`#000000`) Pomodoro Mini-Player docked flush inside the bottom
 * navigation bar `Column`. Never uses `fillMaxSize()`, guaranteeing zero hit-test interference over
 * tab content, scrolling, or the yellow inline To-Do notepad while collapsed.
 */
@Composable
fun FocusDockedMiniPlayerSlot(
    pomodoroManager: PomodoroManager,
    playerExpandProgress: Animatable<Float, AnimationVector1D>,
    miniPlayerPresence: Animatable<Float, AnimationVector1D>,
    isTimerFullExpanded: Boolean,
    isDraggingFromMini: Boolean,
    rootHeightPx: Int,
    onDragStart: () -> Unit,
    onDragEnd: (velocityY: Float, startProgress: Float, currentProgress: Float) -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    val activeState by pomodoroManager.activeState.collectAsStateWithLifecycle()
    val shouldMount by remember(playerExpandProgress, miniPlayerPresence, isTimerFullExpanded, isDraggingFromMini) {
        derivedStateOf {
            isDraggingFromMini || (
                miniPlayerPresence.value > 0.005f &&
                    !(isTimerFullExpanded && playerExpandProgress.value >= 0.99f)
                )
        }
    }
    if (!shouldMount) return

    // Preserve last non-completed snapshot during the natural-completion tuck animation
    var cachedState by remember { mutableStateOf<PomodoroActiveState?>(null) }
    val displayState = when {
        activeState != null && activeState?.status != PomodoroStatus.COMPLETED -> activeState
        activeState?.status == PomodoroStatus.COMPLETED -> activeState
        else -> cachedState
    }
    LaunchedEffect(activeState) {
        val s = activeState
        if (s != null && s.status != PomodoroStatus.COMPLETED) {
            cachedState = s
        }
    }
    val safeState = displayState ?: return

    val miniSlotHeightPx = remember(density) { with(density) { FOCUS_MINI_PLAYER_SLOT_HEIGHT_DP.toPx() } }
    val navBarContentPx = remember(density) { with(density) { FOCUS_NAV_BAR_HEIGHT_DP.toPx() } }
    val navInsetPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val screenHeightPx = if (rootHeightPx > 0) rootHeightPx.toFloat() else with(density) { configuration.screenHeightDp.dp.toPx() }
    val dragTravelPx = (screenHeightPx - navBarContentPx - navInsetPx - miniSlotHeightPx).coerceAtLeast(1f)

    // Lightweight 1s tick only while the compact mini-bar is mounted and RUNNING
    val nowMillisState = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val tickKey = Triple(safeState.status, safeState.presetId, safeState.segmentEndTimeMillis)
    LaunchedEffect(tickKey) {
        nowMillisState.longValue = System.currentTimeMillis()
        while (safeState.status == PomodoroStatus.RUNNING) {
            val now = System.currentTimeMillis()
            nowMillisState.longValue = now
            val rem = safeState.segmentRemainingAt(now)
            if (rem <= 0L) break
            val delayMs = (rem % 1000L).let { if (it in 50L..1000L) it else 1000L }
            delay(delayMs)
        }
        nowMillisState.longValue = System.currentTimeMillis()
    }
    val nowMillisProvider: () -> Long = remember(nowMillisState) { { nowMillisState.longValue } }

    val isRinging = safeState.status == PomodoroStatus.RINGING
    val isCompleted = safeState.status == PomodoroStatus.COMPLETED
    val interactive by remember(playerExpandProgress, miniPlayerPresence, isCompleted) {
        derivedStateOf { !isCompleted && playerExpandProgress.value < 0.5f && miniPlayerPresence.value >= 0.5f }
    }

    val currentDragTravelPx by rememberUpdatedState(dragTravelPx)
    val currentIsCompleted by rememberUpdatedState(isCompleted)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    // Strictly compact stationary slot height (59.dp) — never fillMaxSize()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(FOCUS_MINI_PLAYER_SLOT_HEIGHT_DP)
            .clipToBounds()
            .pointerInput(Unit) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (currentIsCompleted || miniPlayerPresence.value < 0.5f) return@awaitEachGesture
                    var totalX = 0f
                    var totalY = 0f
                    var dragging = false
                    var startProgress = playerExpandProgress.value.coerceIn(0f, 1f)
                    var dragProgress = startProgress
                    var velocityTracker: VelocityTracker? = null
                    var dragChannel: Channel<Float>? = null
                    var snapJob: Job? = null
                    var released = false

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
                                if (dragging) {
                                    val vy = velocityTracker?.calculateVelocity()?.y ?: 0f
                                    dragChannel?.close()
                                    dragChannel = null
                                    snapJob?.cancel()
                                    snapJob = null
                                    currentOnDragEnd(vy, startProgress, dragProgress)
                                }
                                break
                            }
                            if (change.isConsumed && !dragging) break

                            val delta = change.positionChange()
                            totalX += delta.x
                            totalY += delta.y

                            if (!dragging) {
                                if (abs(totalX) > slop && abs(totalX) > abs(totalY)) break
                                if (totalY > slop && abs(totalY) > abs(totalX)) break
                                if (totalY < -slop && abs(totalY) > abs(totalX) * 1.15f) {
                                    dragging = true
                                    startProgress = playerExpandProgress.value.coerceIn(0f, 1f)
                                    val travel = currentDragTravelPx.coerceAtLeast(1f)
                                    dragProgress = (startProgress - (change.position.y - down.position.y) / travel)
                                        .coerceIn(0f, 1f)
                                    currentOnDragStart()
                                    change.consume()
                                    velocityTracker = VelocityTracker().also {
                                        it.addPosition(down.uptimeMillis, down.position)
                                        it.addPosition(change.uptimeMillis, change.position)
                                    }
                                    val ch = Channel<Float>(Channel.CONFLATED)
                                    dragChannel = ch
                                    snapJob = scope.launch {
                                        for (target in ch) {
                                            playerExpandProgress.snapTo(target)
                                        }
                                    }
                                    ch.trySend(dragProgress)
                                }
                            } else {
                                change.consume()
                                velocityTracker?.addPosition(change.uptimeMillis, change.position)
                                val travel = currentDragTravelPx.coerceAtLeast(1f)
                                dragProgress = (startProgress - (change.position.y - down.position.y) / travel)
                                    .coerceIn(0f, 1f)
                                dragChannel?.trySend(dragProgress)
                            }
                        }
                    } finally {
                        dragChannel?.close()
                        snapJob?.cancel()
                        if (dragging && !released) {
                            currentOnDragEnd(0f, startProgress, dragProgress)
                        }
                    }
                }
            }
    ) {
        // Hidden via alpha=0 the instant the rising full-screen overlay mounts (p > 0.001f) to prevent double ghosting
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = playerExpandProgress.value.coerceIn(0f, 1f)
                    val miniP = miniPlayerPresence.value.coerceIn(0f, 1f)
                    translationY = (1f - miniP) * miniSlotHeightPx
                    alpha = if (p > 0.001f) 0f else miniP
                }
                .background(NothingColors.Black)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        if (isRinging) NothingColors.Red.copy(alpha = 0.70f)
                        else MINI_PLAYER_HAIRLINE_COLOR
                    )
            )
            FocusCollapsedMiniPlayer(
                state = safeState,
                nowMillisProvider = nowMillisProvider,
                interactive = interactive,
                onExpand = {
                    performCrispHaptic(context, false)
                    onExpand()
                },
                onTogglePlayPause = {
                    val cur = pomodoroManager.activeState.value ?: return@FocusCollapsedMiniPlayer
                    if (cur.status == PomodoroStatus.RUNNING) pomodoroManager.pause()
                    else if (cur.status == PomodoroStatus.PAUSED) pomodoroManager.resume()
                },
                onSkip = { pomodoroManager.skipSegment() },
                onStopRingAdvance = { pomodoroManager.stopRingAndAdvance() }
            )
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
    cardHeight: Dp,
    isEditing: Boolean,
    draft: String,
    editDrafts: Map<String, TextFieldValue>,
    activeFocusKey: String?,
    newDraftFocusRequester: FocusRequester,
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
            .height(cardHeight)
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
    }
}

private fun canScheduleExactAlarmsCompat(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val am = context.getSystemService(AlarmManager::class.java) ?: return true
    return am.canScheduleExactAlarms()
}

@Composable
private fun ExactAlarmPermissionBanner(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bannerShape = remember { RoundedCornerShape(16.dp) }
    val allowShape = remember { RoundedCornerShape(50) }
    val allowInt = remember { MutableInteractionSource() }
    val dismissInt = remember { MutableInteractionSource() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(bannerShape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.Hairline, bannerShape)
            .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = null,
            tint = NothingColors.TextDim,
            modifier = Modifier.size(18.dp)
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = "EXACT ALARMS OFF",
                fontFamily = NothingFonts.Mono,
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
                color = NothingColors.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Allow exact alarms so timers finish on time in sleep mode.",
                fontFamily = NothingFonts.Sans,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                color = NothingColors.White
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .expressivePressScale(allowInt, 0.94f)
                .clip(allowShape)
                .background(NothingColors.White)
                .clickable(
                    interactionSource = allowInt,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = false)
                        onOpenSettings()
                    }
                )
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = "ALLOW",
                fontFamily = NothingFonts.Mono,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp,
                color = NothingColors.Black,
                maxLines = 1
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .expressivePressScale(dismissInt, 0.90f)
                .clip(CircleShape)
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
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun FocusTimersCard(
    presets: List<PomodoroPreset>,
    activeState: PomodoroActiveState?,
    openSwipePresetId: String?,
    onOpenSwipeChange: (String?) -> Unit,
    onEditPreset: (PomodoroPreset) -> Unit,
    onPlayPreset: (PomodoroPreset) -> Unit,
    onDeletePreset: (PomodoroPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = remember { RoundedCornerShape(22.dp) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.Hairline, cardShape)
    ) {
        if (presets.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 28.dp)
            ) {
                Text(
                    text = "No timers yet. Tap + to create one.",
                    fontFamily = NothingFonts.Sans,
                    fontSize = 14.sp,
                    color = NothingColors.TextDim
                )
            }
        } else {
            val activeUncompletedId = if (activeState != null && activeState.status != PomodoroStatus.COMPLETED) {
                activeState.presetId
            } else {
                null
            }
            presets.forEachIndexed { index, preset ->
                key(preset.id) {
                    val isActivePreset = activeUncompletedId == preset.id
                    val isRunningPreset = isActivePreset && activeState?.status == PomodoroStatus.RUNNING
                    val isPausedPreset = isActivePreset && activeState?.status == PomodoroStatus.PAUSED
                    FocusHomeTimerRow(
                        preset = preset,
                        isActive = isActivePreset,
                        isRunning = isRunningPreset,
                        isPaused = isPausedPreset,
                        isSwipeOpen = openSwipePresetId == preset.id,
                        onSwipeOpenChange = { open ->
                            onOpenSwipeChange(
                                if (open) preset.id
                                else if (openSwipePresetId == preset.id) null
                                else openSwipePresetId
                            )
                        },
                        onEdit = { onEditPreset(preset) },
                        onPlay = { onPlayPreset(preset) },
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
}

@Composable
private fun FocusHomeTimerRow(
    preset: PomodoroPreset,
    isActive: Boolean,
    isRunning: Boolean,
    isPaused: Boolean,
    isSwipeOpen: Boolean,
    onSwipeOpenChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onPlay: () -> Unit,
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

    val swipePx = (-offsetX.value).coerceAtLeast(0f)
    val revealWidthDp = with(density) { swipePx.toDp() }
    val subtitle = remember(preset.focusMinutes, preset.breakMinutes, preset.totalMinutes) {
        formatTimerSubtitle(preset)
    }

    val iconScale by animateFloatAsState(
        targetValue = if (armedForDelete) 1.18f else 1f,
        animationSpec = tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase),
        label = "homeTimerBinScale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { sz ->
                if (sz.width > 0) rowWidthPx = sz.width.toFloat()
            }
    ) {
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
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .background(if (isActive) NothingColors.Surface2 else NothingColors.Surface1)
                .pointerInput(preset.id) {
                    var dragOffsetPx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragOffsetPx = offsetX.value },
                        onHorizontalDrag = { change, dragAmount ->
                            if (deleted) return@detectHorizontalDragGestures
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
                    interactionSource = rowInt,
                    indication = null,
                    onClick = {
                        if (isSwipeOpen || abs(offsetX.value) >= revealWidthPx * 0.4f) {
                            performCrispHaptic(context, false)
                            onSwipeOpenChange(false)
                        } else if (abs(offsetX.value) < 6f) {
                            performCrispHaptic(context, false)
                            onEdit()
                        }
                    }
                )
                .padding(horizontal = 18.dp, vertical = 14.dp)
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

            Spacer(Modifier.width(8.dp))

            val playInt = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .expressivePressScale(playInt, 0.90f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = playInt,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, strong = true)
                            onPlay()
                        }
                    )
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = when {
                        isRunning -> "Pause ${preset.label}"
                        isPaused -> "Resume ${preset.label}"
                        else -> "Start ${preset.label}"
                    },
                    tint = NothingColors.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/**
 * Full-screen Pomodoro timer overlay mounted ONLY while expanding, dragging, or fully expanded.
 * Owns downward drag-to-collapse in stationary screen coordinates while leaving all resting
 * collapsed interactions exclusively to [FocusDockedMiniPlayerSlot].
 */
@Composable
private fun FocusFullScreenTimerOverlay(
    state: PomodoroActiveState,
    ambientIsPlaying: Boolean,
    nowMillisProvider: () -> Long,
    progressAnim: Animatable<Float, AnimationVector1D>,
    miniPresenceAnim: Animatable<Float, AnimationVector1D>,
    screenHeightPx: Float,
    miniRestTopPx: Float,
    miniHeightPx: Float,
    canInteract: Boolean,
    isDraggingFromMini: Boolean,
    onDragStart: () -> Unit,
    onDragEnd: (velocityY: Float, startProgress: Float, currentProgress: Float) -> Unit,
    onCollapse: () -> Unit,
    onOpenAmbientSounds: () -> Unit,
    onReset: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onAddOneMinute: () -> Unit,
    onStop: () -> Unit,
    onStopRingAdvance: () -> Unit,
    onRestart: () -> Unit,
    onDoneCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val safeHeightPx = screenHeightPx.coerceAtLeast(1f)
    val miniLiftPx = remember(density) { with(density) { 18.dp.toPx() } }
    val fullParallaxPx = remember(density) { with(density) { 28.dp.toPx() } }

    val currentCanInteract by rememberUpdatedState(canInteract)
    val currentIsDraggingFromMini by rememberUpdatedState(isDraggingFromMini)
    val currentMiniRestTopPx by rememberUpdatedState(miniRestTopPx)
    val currentMiniHeightPx by rememberUpdatedState(miniHeightPx)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    val isInteractiveFullPlayer by remember(progressAnim) {
        derivedStateOf { progressAnim.value >= 0.5f }
    }

    val isRinging = state.status == PomodoroStatus.RINGING
    val fullInteractive = canInteract && isInteractiveFullPlayer

    // Stationary screen-space gesture host for downward drag-to-collapse while full-screen overlay is mounted
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!currentCanInteract || currentIsDraggingFromMini) return@awaitEachGesture
                    val pNow = progressAnim.value
                    if (pNow < 0.05f) return@awaitEachGesture

                    var totalX = 0f
                    var totalY = 0f
                    var dragging = false
                    var startProgress = pNow.coerceIn(0f, 1f)
                    var dragProgress = startProgress
                    var velocityTracker: VelocityTracker? = null
                    var dragChannel: Channel<Float>? = null
                    var snapJob: Job? = null
                    var released = false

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
                                if (dragging) {
                                    val vy = velocityTracker?.calculateVelocity()?.y ?: 0f
                                    dragChannel?.close()
                                    dragChannel = null
                                    snapJob?.cancel()
                                    snapJob = null
                                    currentOnDragEnd(vy, startProgress, dragProgress)
                                }
                                break
                            }
                            if (change.isConsumed && !dragging) {
                                break
                            }
                            val delta = change.positionChange()
                            totalX += delta.x
                            totalY += delta.y

                            if (!dragging) {
                                if (abs(totalX) > slop && abs(totalX) > abs(totalY)) {
                                    break
                                }
                                if (abs(totalY) > slop && abs(totalY) > abs(totalX) * 1.15f) {
                                    if (pNow >= 0.999f && totalY < 0f) break
                                    dragging = true
                                    startProgress = progressAnim.value.coerceIn(0f, 1f)
                                    val travel = currentMiniRestTopPx.coerceAtLeast(1f)
                                    dragProgress = (startProgress - (change.position.y - down.position.y) / travel)
                                        .coerceIn(0f, 1f)
                                    currentOnDragStart()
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
                                    ch.trySend(dragProgress)
                                }
                            } else {
                                change.consume()
                                velocityTracker?.addPosition(change.uptimeMillis, change.position)
                                val travel = currentMiniRestTopPx.coerceAtLeast(1f)
                                dragProgress = (startProgress - (change.position.y - down.position.y) / travel)
                                    .coerceIn(0f, 1f)
                                dragChannel?.trySend(dragProgress)
                            }
                        }
                    } finally {
                        dragChannel?.close()
                        snapJob?.cancel()
                        if (dragging && !released) {
                            currentOnDragEnd(0f, startProgress, dragProgress)
                        }
                    }
                }
            }
    ) {
        // Unified GPU-composited square-cornered sheet (0.dp radius, zero drop shadow)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progressAnim.value.coerceIn(0f, 1f)
                    val miniP = miniPresenceAnim.value.coerceIn(0f, 1f)
                    val collapsedTopPx = if (miniP > 0.001f) {
                        currentMiniRestTopPx + (1f - miniP) * currentMiniHeightPx
                    } else {
                        safeHeightPx
                    }
                    translationY = (1f - p) * collapsedTopPx
                    shape = RectangleShape
                    clip = true
                }
                .clipToBounds()
                .background(NothingColors.Black)
        ) {
            // Full-screen timer content revealed smoothly as expandProgress climbs 0f -> 1f
            FocusFullScreenTimerContent(
                state = state,
                ambientIsPlaying = ambientIsPlaying,
                nowMillisProvider = nowMillisProvider,
                interactive = fullInteractive,
                onCollapse = onCollapse,
                onOpenAmbientSounds = onOpenAmbientSounds,
                onReset = onReset,
                onPause = onPause,
                onResume = onResume,
                onSkip = onSkip,
                onAddOneMinute = onAddOneMinute,
                onStop = onStop,
                onStopRingAdvance = onStopRingAdvance,
                onRestart = onRestart,
                onDoneCompleted = onDoneCompleted,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = progressAnim.value.coerceIn(0f, 1f)
                        val miniP = miniPresenceAnim.value.coerceIn(0f, 1f)
                        alpha = if (miniP < 0.01f) {
                            (p * 1.15f).coerceIn(0f, 1f)
                        } else {
                            ((p - 0.12f) / 0.65f).coerceIn(0f, 1f)
                        }
                        translationY = (1f - p) * fullParallaxPx
                    }
            )

            // Non-interactive fading mini-player ghost lifting out at the top edge as the sheet expands
            FocusCollapsedMiniPlayer(
                state = state,
                nowMillisProvider = nowMillisProvider,
                interactive = false,
                onExpand = {},
                onTogglePlayPause = {},
                onSkip = {},
                onStopRingAdvance = {},
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 1.dp)
                    .graphicsLayer {
                        val p = progressAnim.value.coerceIn(0f, 1f)
                        val miniP = miniPresenceAnim.value.coerceIn(0f, 1f)
                        alpha = ((1f - p / 0.28f).coerceIn(0f, 1f)) * miniP
                        translationY = -p * miniLiftPx
                    }
            )

            // Crisp 1.dp top horizontal hairline fading smoothly during expansion
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .graphicsLayer {
                        val p = progressAnim.value.coerceIn(0f, 1f)
                        val miniP = miniPresenceAnim.value.coerceIn(0f, 1f)
                        alpha = ((1f - p * 3f).coerceIn(0f, 1f)) * miniP
                    }
                    .background(
                        if (isRinging) NothingColors.Red.copy(alpha = 0.70f)
                        else MINI_PLAYER_HAIRLINE_COLOR
                    )
            )
        }
    }
}

@Composable
private fun FocusCollapsedMiniPlayer(
    state: PomodoroActiveState,
    nowMillisProvider: () -> Long,
    interactive: Boolean,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkip: () -> Unit,
    onStopRingAdvance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val now = nowMillisProvider()
    val isRinging = state.status == PomodoroStatus.RINGING
    val isRunning = state.status == PomodoroStatus.RUNNING
    val isCompleted = state.status == PomodoroStatus.COMPLETED

    val clockText = if (isRinging || isCompleted) {
        "00:00"
    } else {
        PomodoroSchedule.formatClock(state.segmentRemainingAt(now))
    }
    val barInt = remember { MutableInteractionSource() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(FOCUS_MINI_PLAYER_SLOT_HEIGHT_DP - 1.dp)
            .clickable(
                enabled = interactive,
                interactionSource = barInt,
                indication = null,
                onClick = onExpand
            )
            .padding(start = 18.dp, end = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = state.label,
                fontFamily = NothingFonts.Sans,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = NothingColors.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                text = " · $clockText",
                color = if (isRinging) NothingColors.Red else NothingColors.GreyDim,
                maxLines = 1,
                style = TextStyle(
                    fontFamily = NothingFonts.Mono,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                )
            )
        }

        if (isRinging) {
            val stopAlarmInt = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(34.dp)
                    .expressivePressScale(stopAlarmInt, 0.94f)
                    .clip(CircleShape)
                    .background(NothingColors.Red)
                    .clickable(
                        enabled = interactive,
                        interactionSource = stopAlarmInt,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, strong = true)
                            onStopRingAdvance()
                        }
                    )
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = "Stop",
                    fontFamily = NothingFonts.Sans,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NothingColors.White
                )
            }
        } else if (!isCompleted) {
            val playPauseInt = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .expressivePressScale(playPauseInt, 0.90f)
                    .clip(CircleShape)
                    .clickable(
                        enabled = interactive,
                        interactionSource = playPauseInt,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, strong = true)
                            onTogglePlayPause()
                        }
                    )
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isRunning) "Pause" else "Resume",
                    tint = NothingColors.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            val skipInt = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .expressivePressScale(skipInt, 0.90f)
                    .clip(CircleShape)
                    .clickable(
                        enabled = interactive,
                        interactionSource = skipInt,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, strong = false)
                            onSkip()
                        }
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Skip segment",
                    tint = NothingColors.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun FocusFullScreenTimerContent(
    state: PomodoroActiveState,
    ambientIsPlaying: Boolean,
    nowMillisProvider: () -> Long,
    interactive: Boolean,
    onCollapse: () -> Unit,
    onOpenAmbientSounds: () -> Unit,
    onReset: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onAddOneMinute: () -> Unit,
    onStop: () -> Unit,
    onStopRingAdvance: () -> Unit,
    onRestart: () -> Unit,
    onDoneCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val now = nowMillisProvider()

    val currentSeg = state.currentSegment
    val isBreak = currentSeg?.phase == PomodoroPhase.BREAK
    val isRinging = state.status == PomodoroStatus.RINGING
    val isRunning = state.status == PomodoroStatus.RUNNING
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
        label = "fullDialSweep"
    )

    val clockText = if (isRinging || isCompleted) {
        "00:00"
    } else {
        PomodoroSchedule.formatClock(state.segmentRemainingAt(now))
    }
    val clockFontSize = if (clockText.length >= 7) 42.sp else 54.sp

    val roundText = when {
        isCompleted -> "DONE"
        isRinging -> "TIME'S UP"
        currentSeg == null -> ""
        isBreak -> "BREAK · ${currentSeg.roundNumber}/${currentSeg.totalRounds}"
        else -> "${currentSeg.roundNumber}/${currentSeg.totalRounds}"
    }

    val totalSessionMillis = remember(state.segments, state.totalExtraMillis, state.extraSegmentMillis) {
        val base = state.segments.sumOf { it.durationMillis }
        (base + maxOf(state.totalExtraMillis, state.extraSegmentMillis).coerceAtLeast(0L)).coerceAtLeast(1L)
    }
    val totalRemaining = if (isCompleted) 0L else state.totalRemainingAt(now)
    val sessionElapsed = (totalSessionMillis - totalRemaining).coerceIn(0L, totalSessionMillis)
    val rawSessionProgress = (sessionElapsed.toFloat() / totalSessionMillis.toFloat()).coerceIn(0f, 1f)
    val animatedSessionProgress by animateFloatAsState(
        targetValue = rawSessionProgress,
        animationSpec = tween(240, easing = NothingMotion.StandardEase),
        label = "fullSessionBar"
    )

    Column(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(top = 12.dp, bottom = 32.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            val collapseInt = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .expressivePressScale(collapseInt, 0.92f)
                    .clip(CircleShape)
                    .background(NothingColors.Surface2)
                    .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                    .clickable(
                        enabled = interactive,
                        interactionSource = collapseInt,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, false)
                            onCollapse()
                        }
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Collapse timer",
                    tint = NothingColors.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(FULL_PLAYER_DIAL_DIAMETER_DP)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.minDimension / 2f - 5.dp.toPx()
                    drawCircle(
                        color = Color.White.copy(alpha = 0.16f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                    val remainingSweep = (1f - animatedSegProgress).coerceIn(0f, 1f) * 360f
                    if (remainingSweep > 0.5f && !isCompleted) {
                        drawArc(
                            color = if (isRinging) NothingColors.Red else ringColor,
                            startAngle = -90f,
                            sweepAngle = if (isRinging) 360f else remainingSweep,
                            useCenter = false,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = Size(radius * 2f, radius * 2f),
                            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = clockText,
                        color = if (isRinging) NothingColors.Red else NothingColors.White,
                        maxLines = 1,
                        style = TextStyle(
                            fontFamily = NothingFonts.DotMatrix,
                            fontSize = clockFontSize,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = roundText,
                        color = when {
                            isRinging -> NothingColors.Red
                            isBreak -> NothingColors.Yellow
                            else -> NothingColors.GreyDim
                        },
                        maxLines = 1,
                        style = TextStyle(
                            fontFamily = NothingFonts.Mono,
                            fontSize = 12.sp,
                            letterSpacing = 1.1.sp,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.label,
                    fontFamily = NothingFonts.Sans,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NothingColors.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = formatActiveSubtitle(state),
                    color = NothingColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = NothingFonts.Mono,
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum"
                    )
                )
            }

            Spacer(Modifier.width(14.dp))

            val musicInt = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .expressivePressScale(musicInt, 0.92f)
                    .clip(CircleShape)
                    .background(if (ambientIsPlaying) NothingColors.White else NothingColors.Surface2)
                    .border(
                        1.dp,
                        if (ambientIsPlaying) NothingColors.White else NothingColors.HairlineStrong,
                        CircleShape
                    )
                    .clickable(
                        enabled = interactive,
                        interactionSource = musicInt,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, false)
                            onOpenAmbientSounds()
                        }
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = "Ambient sounds",
                    tint = if (ambientIsPlaying) NothingColors.Black else NothingColors.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
        ) {
            val trackH = 3.5.dp.toPx()
            val knobR = 6.dp.toPx()
            val cy = size.height / 2f
            val usableW = (size.width - knobR * 2f).coerceAtLeast(1f)
            val fillX = knobR + usableW * animatedSessionProgress

            drawLine(
                color = Color.White.copy(alpha = 0.18f),
                start = Offset(knobR, cy),
                end = Offset(size.width - knobR, cy),
                strokeWidth = trackH,
                cap = StrokeCap.Round
            )
            if (fillX > knobR) {
                drawLine(
                    color = ringColor,
                    start = Offset(knobR, cy),
                    end = Offset(fillX, cy),
                    strokeWidth = trackH,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(
                color = ringColor,
                radius = knobR,
                center = Offset(fillX, cy)
            )
        }

        Spacer(Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 26.dp)
        ) {
            Text(
                text = PomodoroSchedule.formatFocusDuration(sessionElapsed),
                color = NothingColors.TextDim,
                style = TextStyle(
                    fontFamily = NothingFonts.Mono,
                    fontSize = 10.5.sp,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.Both
                    )
                ),
                modifier = Modifier.align(Alignment.CenterStart)
            )

            if (!isRinging && !isCompleted) {
                val plusInt = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .height(26.dp)
                        .expressivePressScale(plusInt, 0.94f)
                        .clip(CircleShape)
                        .background(NothingColors.Surface1)
                        .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                        .clickable(
                            enabled = interactive,
                            interactionSource = plusInt,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, false)
                                onAddOneMinute()
                            }
                        )
                        .padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = "+1m",
                        color = NothingColors.White,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        style = TextStyle(
                            fontFamily = NothingFonts.Mono,
                            fontSize = 10.5.sp,
                            lineHeight = 11.sp,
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

            Text(
                text = if (isCompleted) "0m" else "-${PomodoroSchedule.formatRemainingMillisCompact(totalRemaining)}",
                color = NothingColors.TextDim,
                style = TextStyle(
                    fontFamily = NothingFonts.Mono,
                    fontSize = 10.5.sp,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.Both
                    )
                ),
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        Spacer(Modifier.height(28.dp))

        when {
            isRinging -> {
                if (state.ringReason.isNotBlank()) {
                    Text(
                        text = state.ringReason,
                        fontFamily = NothingFonts.Sans,
                        fontSize = 13.5.sp,
                        color = NothingColors.GreyDim,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NothingPillButton(
                        text = "End",
                        style = NothingButtonStyle.GHOST_HAIRLINE,
                        height = 50.dp,
                        onClick = { if (interactive) onStop() },
                        modifier = Modifier.weight(0.36f)
                    )
                    NothingPillButton(
                        text = if (state.finishSessionAfterRing) "Stop alarm" else "Stop alarm & continue",
                        style = NothingButtonStyle.DESTRUCTIVE_RED,
                        height = 50.dp,
                        strongHaptic = true,
                        onClick = { if (interactive) onStopRingAdvance() },
                        modifier = Modifier.weight(0.64f)
                    )
                }
            }
            isCompleted -> {
                Text(
                    text = "${PomodoroSchedule.formatCompactDuration(state.effectiveTotalMinutes)} session complete",
                    fontFamily = NothingFonts.Sans,
                    fontSize = 14.sp,
                    color = NothingColors.GreyDim,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NothingPillButton(
                        text = "Done",
                        style = NothingButtonStyle.GHOST_HAIRLINE,
                        height = 50.dp,
                        onClick = { if (interactive) onDoneCompleted() },
                        modifier = Modifier.weight(0.45f)
                    )
                    NothingPillButton(
                        text = "Restart",
                        style = NothingButtonStyle.PRIMARY_INVERTED,
                        height = 50.dp,
                        strongHaptic = true,
                        onClick = { if (interactive) onRestart() },
                        modifier = Modifier.weight(0.55f)
                    )
                }
            }
            else -> {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FullPlayerCircleButton(
                        icon = Icons.Rounded.Replay,
                        contentDescription = "Reset session",
                        diameter = FULL_PLAYER_CONTROL_DIAMETER_DP,
                        iconSize = FULL_PLAYER_CONTROL_ICON_DP,
                        containerColor = NothingColors.Surface2,
                        borderColor = NothingColors.HairlineStrong,
                        iconTint = NothingColors.White,
                        enabled = interactive,
                        onClick = {
                            performCrispHaptic(context, false)
                            onReset()
                        }
                    )
                    FullPlayerCircleButton(
                        icon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isRunning) "Pause" else "Resume",
                        diameter = FULL_PLAYER_CONTROL_DIAMETER_DP,
                        iconSize = FULL_PLAYER_CONTROL_ICON_DP,
                        containerColor = NothingColors.White,
                        borderColor = NothingColors.White,
                        iconTint = NothingColors.Black,
                        enabled = interactive,
                        onClick = {
                            performCrispHaptic(context, strong = true)
                            if (isRunning) onPause() else onResume()
                        }
                    )
                    FullPlayerCircleButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "Skip segment",
                        diameter = FULL_PLAYER_CONTROL_DIAMETER_DP,
                        iconSize = FULL_PLAYER_CONTROL_ICON_DP,
                        containerColor = NothingColors.Surface2,
                        borderColor = NothingColors.HairlineStrong,
                        iconTint = NothingColors.White,
                        enabled = interactive,
                        onClick = {
                            performCrispHaptic(context, false)
                            onSkip()
                        }
                    )
                    FullPlayerCircleButton(
                        icon = Icons.Rounded.Stop,
                        contentDescription = "Stop session",
                        diameter = FULL_PLAYER_CONTROL_DIAMETER_DP,
                        iconSize = FULL_PLAYER_CONTROL_ICON_DP,
                        containerColor = NothingColors.Surface2,
                        borderColor = NothingColors.Red.copy(alpha = 0.65f),
                        iconTint = NothingColors.Red,
                        enabled = interactive,
                        onClick = {
                            performCrispHaptic(context, strong = true)
                            onStop()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FullPlayerCircleButton(
    icon: ImageVector,
    contentDescription: String,
    diameter: Dp,
    iconSize: Dp,
    containerColor: Color,
    borderColor: Color,
    iconTint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val intSrc = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(diameter)
            .expressivePressScale(intSrc, 0.92f)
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
            modifier = Modifier.size(iconSize)
        )
    }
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

    val onToggleSound = remember(ambientSoundManager) {
        { id: String -> ambientSoundManager.toggleSound(id) }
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
            // Top-right circular bordered '×' button (#1C1C1C fill, 1.dp White@0.12f border)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, start = 16.dp, end = 16.dp)
            ) {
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
            val focusPart = "${preset.focusMinutes}m"
            val totalPart = PomodoroSchedule.formatCompactDuration(preset.totalMinutes)
            if (preset.breakMinutes > 0) "$focusPart  |  ${preset.breakMinutes}m  |  $totalPart"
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

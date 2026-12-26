package com.brainguard.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.brainguard.app.pomodoro.PomodoroActiveState
import com.brainguard.app.pomodoro.PomodoroManager
import com.brainguard.app.pomodoro.PomodoroPhase
import com.brainguard.app.pomodoro.PomodoroPreset
import com.brainguard.app.pomodoro.PomodoroSchedule
import com.brainguard.app.pomodoro.PomodoroStatus
import com.brainguard.app.ui.components.NothingBracketBadge
import com.brainguard.app.ui.components.NothingButtonStyle
import com.brainguard.app.ui.components.NothingCard
import com.brainguard.app.ui.components.NothingDotSubstrate
import com.brainguard.app.ui.components.NothingKicker
import com.brainguard.app.ui.components.NothingPillButton
import com.brainguard.app.ui.components.NothingSteppedDot
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.ui.theme.NothingMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Minimal Nothing OS Recorder–inspired Focus (Pomodoro) screen on pure #000000 AMOLED.
 * - No subtext under the "Focus" heading.
 * - Stacked timer tiles with a single play/pause button on the right.
 * - Right-to-left swipe reveals a signal-red bin beneath (4/5 haptic arm + release delete,
 *   full-width immediate delete).
 * - Tapping anywhere on a tile outside the play/pause button opens its configuration editor.
 * - Preserves the solid yellow '+' circular orb in the bottom-right corner.
 */
@Composable
fun FocusScreen(
    pomodoroManager: PomodoroManager,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val presets by pomodoroManager.presets.collectAsState()
    val activeState by pomodoroManager.activeState.collectAsState()

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<PomodoroPreset?>(null) }
    var openPresetId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activeState?.status) {
        pomodoroManager.ensureServiceSynced()
        while (activeState?.status == PomodoroStatus.RUNNING || activeState?.status == PomodoroStatus.RINGING) {
            nowMillis = System.currentTimeMillis()
            delay(200L)
        }
        nowMillis = System.currentTimeMillis()
    }

    BackHandler(enabled = showAddDialog || editingPreset != null || openPresetId != null) {
        if (showAddDialog || editingPreset != null) {
            showAddDialog = false
            editingPreset = null
        } else {
            openPresetId = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NothingColors.Black)
    ) {
        NothingDotSubstrate(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 172.dp
            )
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Focus",
                        fontFamily = NothingFonts.Heading,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.sp,
                        color = NothingColors.White
                    )
                    if (activeState != null && activeState?.status != PomodoroStatus.COMPLETED) {
                        val ringing = activeState?.status == PomodoroStatus.RINGING
                        val isBreak = activeState?.currentSegment?.phase == PomodoroPhase.BREAK
                        NothingKicker(
                            text = when {
                                ringing -> "CHIME"
                                activeState?.status == PomodoroStatus.PAUSED -> "PAUSED"
                                isBreak -> "BREAK"
                                else -> "LIVE"
                            },
                            dotColor = if (isBreak && !ringing) NothingColors.Yellow else NothingColors.Red,
                            pulsingDot = activeState?.status == PomodoroStatus.RUNNING || ringing
                        )
                    }
                }
            }

            val currentActive = activeState
            if (currentActive != null && currentActive.status != PomodoroStatus.COMPLETED) {
                item(key = "active_dial") {
                    Spacer(Modifier.height(14.dp))
                    NothingRecorderDialCard(
                        state = currentActive,
                        nowMillis = nowMillis,
                        onPause = {
                            performCrispHaptic(context, false)
                            pomodoroManager.pause()
                        },
                        onResume = {
                            performCrispHaptic(context, true)
                            pomodoroManager.resume()
                        },
                        onAddMinute = {
                            performCrispHaptic(context, false)
                            pomodoroManager.addOneMinute()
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
                        }
                    )
                }
            } else if (currentActive?.status == PomodoroStatus.COMPLETED) {
                item(key = "completed") {
                    Spacer(Modifier.height(14.dp))
                    NothingCard(
                        containerColor = NothingColors.Surface1,
                        borderColor = NothingColors.Yellow.copy(alpha = 0.6f)
                    ) {
                        NothingKicker(
                            text = "Session complete",
                            dotColor = NothingColors.Yellow
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${currentActive.label} · ${PomodoroSchedule.formatCompactDuration(currentActive.totalMinutes)}",
                            fontFamily = NothingFonts.Sans,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NothingColors.White
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NothingPillButton(
                                text = "Dismiss",
                                onClick = { pomodoroManager.stopAndDismiss() },
                                style = NothingButtonStyle.GHOST_HAIRLINE,
                                height = 42.dp,
                                modifier = Modifier.weight(1f)
                            )
                            NothingPillButton(
                                text = "Restart",
                                onClick = {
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
                                style = NothingButtonStyle.PRIMARY_INVERTED,
                                height = 42.dp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item(key = "presets_kicker") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp, bottom = 10.dp, start = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Timers",
                        fontFamily = NothingFonts.Sans,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = NothingColors.GreyDim
                    )
                    NothingBracketBadge(text = "${presets.size}")
                }
            }

            if (presets.isEmpty()) {
                item(key = "empty") {
                    NothingCard(containerColor = NothingColors.Surface1) {
                        Text(
                            text = "No timers saved.",
                            fontFamily = NothingFonts.Sans,
                            fontSize = 15.sp,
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
                            .padding(bottom = if (isLast) 0.dp else 2.dp)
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
                                    editingPreset = preset
                                }
                            },
                            onTogglePlayPause = {
                                openPresetId = null
                                performCrispHaptic(context, true)
                                if (isActive && currentActive?.status == PomodoroStatus.PAUSED) {
                                    pomodoroManager.resume()
                                } else if (isActive && currentActive?.status == PomodoroStatus.RUNNING) {
                                    pomodoroManager.pause()
                                } else {
                                    pomodoroManager.startPreset(preset)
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

        // Essential Space–inspired rare solid YELLOW '+' circular orb above floating pill nav
        val fabInt = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 94.dp)
                .size(56.dp)
                .expressivePressScale(fabInt, 0.92f)
                .clip(CircleShape)
                .background(NothingColors.Yellow)
                .clickable(
                    interactionSource = fabInt,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = true)
                        showAddDialog = true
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

    if (showAddDialog) {
        NothingTimerEditorDialog(
            editingPreset = null,
            onDismiss = { showAddDialog = false },
            onSave = { label, focus, brk, total, startNow ->
                pomodoroManager.addPreset(
                    label = label,
                    focusMinutes = focus,
                    breakMinutes = brk,
                    totalMinutes = total,
                    startImmediately = startNow
                )
                showAddDialog = false
            }
        )
    }

    val targetEdit = editingPreset
    if (targetEdit != null) {
        NothingTimerEditorDialog(
            editingPreset = targetEdit,
            onDismiss = { editingPreset = null },
            onSave = { label, focus, brk, total, startNow ->
                pomodoroManager.updatePreset(
                    presetId = targetEdit.id,
                    label = label,
                    focusMinutes = focus,
                    breakMinutes = brk,
                    totalMinutes = total,
                    startImmediately = startNow
                )
                editingPreset = null
            }
        )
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
                .border(
                    width = 1.dp,
                    color = if (isActive) NothingColors.White.copy(alpha = 0.28f) else NothingColors.Hairline,
                    shape = tileShape
                )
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
                .padding(horizontal = 18.dp, vertical = 16.dp)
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
    onAddMinute: () -> Unit,
    onSkip: () -> Unit,
    onReset: () -> Unit,
    onStopRingAdvance: () -> Unit,
    onStop: () -> Unit
) {
    val seg = state.currentSegment
    val isBreak = seg?.phase == PomodoroPhase.BREAK
    val isRinging = state.status == PomodoroStatus.RINGING
    val isRunning = state.status == PomodoroStatus.RUNNING
    val segments = remember(state.focusMinutes, state.breakMinutes, state.totalMinutes) { state.segments }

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
    val endTimeLabel = remember(state.estimatedEndTimeMillis(nowMillis) / 60_000L, state.status) {
        val formatter = DateTimeFormatter.ofPattern("h:mm a")
        Instant.ofEpochMilli(state.estimatedEndTimeMillis(nowMillis))
            .atZone(ZoneId.systemDefault())
            .format(formatter)
            .uppercase()
    }

    NothingCard(
        containerColor = NothingColors.Surface1,
        borderColor = if (isRinging) NothingColors.Red else NothingColors.HairlineStrong,
        contentPadding = 18.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = state.label,
                fontFamily = NothingFonts.Sans,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = NothingColors.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            NothingBracketBadge(
                text = "${state.focusMinutes}/${state.breakMinutes} · ${PomodoroSchedule.formatCompactDuration(state.totalMinutes)}"
            )
        }

        Spacer(Modifier.height(18.dp))

        // Concentric Nothing Recorder / EQ Bullseye Dial
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(238.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerR = size.minDimension / 2f - 10.dp.toPx()
                val midR = outerR - 18.dp.toPx()
                val innerR = outerR - 36.dp.toPx()

                drawCircle(
                    color = NothingColors.White.copy(alpha = 0.08f),
                    radius = midR,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = NothingColors.White.copy(alpha = 0.05f),
                    radius = innerR,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                for (i in 0 until 60) {
                    val deg = i * 6f - 90f
                    val rad = deg * (PI / 180.0)
                    val major = i % 5 == 0
                    val tickInner = outerR - (if (major) 9.dp.toPx() else 5.dp.toPx())
                    val p1 = Offset(center.x + (cos(rad) * tickInner).toFloat(), center.y + (sin(rad) * tickInner).toFloat())
                    val p2 = Offset(center.x + (cos(rad) * outerR).toFloat(), center.y + (sin(rad) * outerR).toFloat())
                    drawLine(
                        color = NothingColors.White.copy(alpha = if (major) 0.30f else 0.12f),
                        start = p1,
                        end = p2,
                        strokeWidth = if (major) 1.5.dp.toPx() else 1.dp.toPx()
                    )
                }

                val remainingSweep = (1f - animatedProgress).coerceIn(0f, 1f) * 360f
                val arcSize = Size(outerR * 2f, outerR * 2f)
                val topLeft = Offset(center.x - outerR, center.y - outerR)
                if (remainingSweep > 0.5f) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = remainingSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                val tipRad = (-90f + remainingSweep) * (PI / 180.0)
                val tip = Offset(
                    center.x + (cos(tipRad) * outerR).toFloat(),
                    center.y + (sin(tipRad) * outerR).toFloat()
                )
                drawCircle(
                    color = if (isBreak && !isRinging) NothingColors.Yellow else NothingColors.Red,
                    radius = 5.5.dp.toPx(),
                    center = tip
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NothingSteppedDot(
                        color = if (isBreak && !isRinging) NothingColors.Yellow else NothingColors.Red,
                        size = 6.dp,
                        pulsing = isRunning || isRinging
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            isRinging -> "TIME'S UP"
                            isBreak -> "BREAK · ${seg?.roundNumber ?: 1}/${seg?.totalRounds ?: 1}"
                            else -> "FOCUS · ${seg?.roundNumber ?: 1}/${seg?.totalRounds ?: 1}"
                        },
                        fontFamily = NothingFonts.Mono,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                        color = NothingColors.GreyDim
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = remainingText,
                    fontFamily = NothingFonts.DotMatrix,
                    fontSize = if (remainingText.length > 5) 36.sp else 46.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isRinging) NothingColors.Red else NothingColors.White,
                    maxLines = 1
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = if (isRinging) "PLAYING 1M CHIME" else "ENDS $endTimeLabel",
                    fontFamily = NothingFonts.Mono,
                    fontSize = 10.sp,
                    letterSpacing = 1.2.sp,
                    color = if (isRinging) NothingColors.Red else NothingColors.TextDim
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val count = segments.size.coerceAtMost(18)
            for (i in 0 until count) {
                val segBreak = segments[i].phase == PomodoroPhase.BREAK
                val color = when {
                    i < state.segmentIndex -> if (segBreak) NothingColors.Yellow.copy(0.65f) else NothingColors.White.copy(0.85f)
                    i == state.segmentIndex -> if (segBreak) NothingColors.Yellow else NothingColors.Red
                    else -> NothingColors.White.copy(alpha = 0.16f)
                }
                Box(
                    modifier = Modifier
                        .size(if (i == state.segmentIndex) 10.dp else 7.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        if (isRinging) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NothingPillButton(
                    text = "End",
                    onClick = onStop,
                    style = NothingButtonStyle.GHOST_HAIRLINE,
                    height = 50.dp,
                    modifier = Modifier.weight(0.38f)
                )
                NothingPillButton(
                    text = if (state.finishSessionAfterRing) "Stop chime" else "Stop & next",
                    onClick = onStopRingAdvance,
                    style = NothingButtonStyle.DESTRUCTIVE_RED,
                    height = 50.dp,
                    modifier = Modifier.weight(0.62f)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val addInt = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .expressivePressScale(addInt, 0.93f)
                        .clip(CircleShape)
                        .background(NothingColors.Surface2)
                        .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                        .clickable(interactionSource = addInt, indication = null, onClick = onAddMinute)
                ) {
                    Text(
                        text = "+1M",
                        fontFamily = NothingFonts.Mono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = NothingColors.White
                    )
                }

                val toggleInt = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(68.dp)
                        .expressivePressScale(toggleInt, 0.93f)
                        .clip(CircleShape)
                        .background(if (isBreak) NothingColors.Yellow else NothingColors.White)
                        .clickable(
                            interactionSource = toggleInt,
                            indication = null,
                            onClick = if (isRunning) onPause else onResume
                        )
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isRunning) "Pause" else "Resume",
                        tint = NothingColors.Black,
                        modifier = Modifier.size(32.dp)
                    )
                }

                val skipInt = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .expressivePressScale(skipInt, 0.93f)
                        .clip(CircleShape)
                        .background(NothingColors.Surface2)
                        .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                        .clickable(interactionSource = skipInt, indication = null, onClick = onSkip)
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Skip", tint = NothingColors.White, modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            ) {
                NothingPillButton(
                    text = "Reset",
                    onClick = onReset,
                    style = NothingButtonStyle.GHOST_HAIRLINE,
                    height = 38.dp,
                    strongHaptic = false
                )
                NothingPillButton(
                    text = "Stop",
                    onClick = onStop,
                    style = NothingButtonStyle.DESTRUCTIVE_RED,
                    height = 38.dp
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
private fun NothingTimerEditorDialog(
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
                text = valueText,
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

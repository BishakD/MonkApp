package com.brainguard.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.BrainColors
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FocusScreen(
    pomodoroManager: PomodoroManager,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val presets by pomodoroManager.presets.collectAsState()
    val activeState by pomodoroManager.activeState.collectAsState()

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showAddDialog by remember { mutableStateOf(false) }

    // Smooth UI ticker only while running or ringing
    LaunchedEffect(activeState?.status) {
        pomodoroManager.ensureServiceSynced()
        while (activeState?.status == PomodoroStatus.RUNNING || activeState?.status == PomodoroStatus.RINGING) {
            nowMillis = System.currentTimeMillis()
            delay(200L)
        }
        nowMillis = System.currentTimeMillis()
    }

    BackHandler(enabled = showAddDialog) {
        showAddDialog = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        // Subtle ambient top warmth matching TodayScreen
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            when {
                                activeState?.status == PomodoroStatus.RINGING ->
                                    BrainColors.StreakOrange.copy(alpha = 0.22f)
                                activeState?.currentSegment?.phase == PomodoroPhase.BREAK ->
                                    BrainColors.HealthyGreen.copy(alpha = 0.14f)
                                else -> BrainColors.AmbientGlowSoft
                            },
                            Color.Transparent
                        )
                    )
                )
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 14.dp,
                bottom = 172.dp // clearance above floating FAB + floating nav dock
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Focus",
                            style = MaterialTheme.typography.headlineLarge,
                            color = scheme.onBackground
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Pomodoro timer · works with or without Monk Mode",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                            fontSize = 12.5.sp
                        )
                    }

                    if (activeState != null && activeState?.status != PomodoroStatus.COMPLETED) {
                        val isBreak = activeState?.currentSegment?.phase == PomodoroPhase.BREAK
                        val statusColor = when {
                            activeState?.status == PomodoroStatus.RINGING -> BrainColors.StreakOrange
                            isBreak -> BrainColors.HealthyGreen
                            else -> BrainColors.CreamTop
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(statusColor.copy(alpha = 0.16f))
                                .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (activeState?.status == PomodoroStatus.RINGING)
                                    Icons.Rounded.MusicNote else Icons.Rounded.HourglassTop,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = when (activeState?.status) {
                                    PomodoroStatus.RINGING -> "Ringing"
                                    PomodoroStatus.PAUSED -> "Paused"
                                    else -> if (isBreak) "Break" else "Active"
                                },
                                color = statusColor,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Active Google Clock-style Timer Card
            val currentActive = activeState
            if (currentActive != null && currentActive.status != PomodoroStatus.COMPLETED) {
                item(key = "active_timer") {
                    ActivePomodoroHeroCard(
                        state = currentActive,
                        nowMillis = nowMillis,
                        onPause = {
                            performCrispHaptic(context, strong = false)
                            pomodoroManager.pause()
                        },
                        onResume = {
                            performCrispHaptic(context, strong = true)
                            pomodoroManager.resume()
                        },
                        onAddMinute = {
                            performCrispHaptic(context, strong = false)
                            pomodoroManager.addOneMinute()
                        },
                        onSkip = {
                            performCrispHaptic(context, strong = false)
                            pomodoroManager.skipSegment()
                        },
                        onReset = {
                            performCrispHaptic(context, strong = false)
                            pomodoroManager.reset()
                        },
                        onStopRingAdvance = {
                            performCrispHaptic(context, strong = true)
                            pomodoroManager.stopRingAndAdvance()
                        },
                        onStop = {
                            performCrispHaptic(context, strong = true)
                            pomodoroManager.stopAndDismiss()
                        }
                    )
                }
            } else if (currentActive?.status == PomodoroStatus.COMPLETED) {
                item(key = "completed_banner") {
                    CompletedSessionCard(
                        state = currentActive,
                        onRestart = {
                            performCrispHaptic(context, strong = true)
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
                        onDismiss = {
                            performCrispHaptic(context, strong = false)
                            pomodoroManager.stopAndDismiss()
                        }
                    )
                }
            }

            // Section header for presets
            item(key = "presets_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (currentActive != null) 4.dp else 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Timers & Presets",
                        color = scheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${presets.size} saved",
                        color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (presets.isEmpty()) {
                item(key = "empty_presets") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(scheme.surfaceContainer)
                            .border(1.dp, BrainColors.SurfaceStroke, RoundedCornerShape(24.dp))
                            .padding(vertical = 32.dp, horizontal = 20.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.HourglassTop,
                                contentDescription = null,
                                tint = BrainColors.CreamTop.copy(alpha = 0.7f),
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "No saved Pomodoro timers yet",
                                color = scheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Tap the + button below to create your custom focus & break schedule.",
                                color = scheme.onSurfaceVariant.copy(alpha = 0.75f),
                                fontSize = 12.5.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(presets, key = { it.id }) { preset ->
                    val isThisActive = currentActive?.presetId == preset.id &&
                        currentActive.status != PomodoroStatus.COMPLETED
                    PomodoroPresetCard(
                        preset = preset,
                        isActive = isThisActive,
                        isRunning = isThisActive && currentActive?.status == PomodoroStatus.RUNNING,
                        onStart = {
                            performCrispHaptic(context, strong = true)
                            if (isThisActive && currentActive?.status == PomodoroStatus.PAUSED) {
                                pomodoroManager.resume()
                            } else if (isThisActive && currentActive?.status == PomodoroStatus.RUNNING) {
                                pomodoroManager.pause()
                            } else {
                                pomodoroManager.startPreset(preset)
                            }
                        },
                        onDelete = {
                            performCrispHaptic(context, strong = false)
                            pomodoroManager.deletePreset(preset.id)
                        }
                    )
                }
            }
        }

        // Google Clock-style floating + FAB positioned bottom-right above floating nav bar
        val fabInteraction = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 92.dp)
                .size(58.dp)
                .expressivePressScale(fabInteraction, pressedScale = 0.90f)
                .shadow(elevation = 14.dp, shape = RoundedCornerShape(20.dp), clip = false)
                .clip(RoundedCornerShape(20.dp))
                .background(BrainColors.CreamButtonBrush)
                .border(1.dp, BrainColors.CreamLip.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                .clickable(
                    interactionSource = fabInteraction,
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
                tint = BrainColors.EspressoInk,
                modifier = Modifier.size(30.dp)
            )
        }
    }

    if (showAddDialog) {
        AddPomodoroDialog(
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
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActivePomodoroHeroCard(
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
    val scheme = MaterialTheme.colorScheme
    val seg = state.currentSegment
    val isBreak = seg?.phase == PomodoroPhase.BREAK
    val isRinging = state.status == PomodoroStatus.RINGING
    val isRunning = state.status == PomodoroStatus.RUNNING
    val segments = remember(state.focusMinutes, state.breakMinutes, state.totalMinutes) {
        state.segments
    }

    val accentColor = when {
        isRinging -> BrainColors.StreakOrange
        isBreak -> BrainColors.HealthyGreen
        else -> BrainColors.CreamTop
    }
    val secondaryAccent = when {
        isRinging -> BrainColors.CreamTop
        isBreak -> BrainColors.FreezeBlueLight
        else -> BrainColors.WarningOrange
    }

    val rawProgress = if (isRinging) 1f else state.segmentProgressAt(nowMillis)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "pomodoroRingProgress"
    )

    val ringPulse = rememberInfiniteTransition(label = "ringPulse")
    val pulseScale by ringPulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringPulseScale"
    )

    val remainingText = if (isRinging) {
        "00:00"
    } else {
        PomodoroSchedule.formatClock(state.segmentRemainingAt(nowMillis))
    }

    val endTimeLabel = remember(state.estimatedEndTimeMillis(nowMillis) / 60_000L, state.status) {
        val formatter = DateTimeFormatter.ofPattern("h:mm a")
        Instant.ofEpochMilli(state.estimatedEndTimeMillis(nowMillis))
            .atZone(ZoneId.systemDefault())
            .format(formatter)
    }

    val centerCorner by animateDpAsState(
        targetValue = if (isRunning) 22.dp else 32.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "pauseResumeCorner"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(scheme.surfaceContainer)
            .border(
                width = if (isRinging) 1.5.dp else 1.dp,
                color = if (isRinging) accentColor.copy(alpha = 0.65f) else BrainColors.SurfaceStroke,
                shape = RoundedCornerShape(30.dp)
            )
            .padding(horizontal = 18.dp, vertical = 20.dp)
    ) {
        // Top label row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = state.label,
                color = scheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${state.focusMinutes}m / ${state.breakMinutes}m · ${
                    PomodoroSchedule.formatCompactDuration(state.totalMinutes)
                }",
                color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(16.dp))

        // Google Clock-inspired Circular Countdown Dial
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(236.dp)
                .scale(if (isRinging) pulseScale else 1f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 14.dp.toPx()
                val inset = strokeWidth / 2f + 4.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val topLeft = Offset(inset, inset)

                // Soft track
                drawArc(
                    color = Color(0xFF2B271F),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Remaining sweep (Google Clock empties clockwise or fills smoothly)
                val remainingSweep = (1f - animatedProgress).coerceIn(0f, 1f) * 360f
                val sweepToDraw = if (isRinging) 360f else remainingSweep
                if (sweepToDraw > 0.5f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colorStops = arrayOf(
                                0.0f to accentColor,
                                0.5f to secondaryAccent,
                                1.0f to accentColor
                            )
                        ),
                        startAngle = -90f,
                        sweepAngle = sweepToDraw,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                // Phase badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isRinging -> Icons.Rounded.NotificationsActive
                            isBreak -> Icons.Rounded.SelfImprovement
                            else -> Icons.Rounded.HourglassTop
                        },
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = when {
                            isRinging -> "TIME'S UP"
                            isBreak -> "BREAK · ${seg?.roundNumber ?: 1}/${seg?.totalRounds ?: 1}"
                            else -> "FOCUS · ${seg?.roundNumber ?: 1}/${seg?.totalRounds ?: 1}"
                        },
                        color = accentColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = remainingText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = if (remainingText.length > 5) 40.sp else 48.sp,
                        lineHeight = 52.sp,
                        letterSpacing = (-1.2).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = scheme.onSurface,
                    maxLines = 1
                )

                Spacer(Modifier.height(6.dp))

                if (isRinging) {
                    Text(
                        text = "Playing chime (1 min)",
                        color = accentColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        text = "${PomodoroSchedule.formatRemainingMillisCompact(state.totalRemainingAt(nowMillis))} left · ends $endTimeLabel",
                        color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Segment progress strip (F · B · F · B ...)
        Spacer(Modifier.height(14.dp))
        SegmentProgressStrip(
            segmentCount = segments.size,
            currentIndex = state.segmentIndex,
            phases = segments.map { it.phase },
            accentFocus = BrainColors.CreamTop,
            accentBreak = BrainColors.HealthyGreen
        )

        Spacer(Modifier.height(8.dp))
        AnimatedContent(
            targetState = when {
                isRinging -> state.ringReason.ifBlank { "Phase finished" }
                state.nextSegment != null -> {
                    val nxt = state.nextSegment!!
                    val phaseName = if (nxt.phase == PomodoroPhase.BREAK) "break" else "focus"
                    "Up next: ${nxt.durationMinutes}m $phaseName"
                }
                else -> "Final segment of session"
            },
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
            label = "upNextLabel"
        ) { msg ->
            Text(
                text = msg,
                color = if (isRinging) BrainColors.CreamTop else scheme.onSurfaceVariant.copy(alpha = 0.74f),
                fontSize = 12.sp,
                fontWeight = if (isRinging) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(18.dp))

        if (isRinging) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val endInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(0.38f)
                        .height(54.dp)
                        .expressivePressScale(endInteraction, 0.94f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(scheme.surfaceContainerHigh)
                        .border(1.dp, BrainColors.SurfaceStroke, RoundedCornerShape(22.dp))
                        .clickable(
                            interactionSource = endInteraction,
                            indication = null,
                            onClick = onStop
                        )
                ) {
                    Text(
                        text = "End",
                        color = scheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                val nextInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(0.62f)
                        .height(54.dp)
                        .expressivePressScale(nextInteraction, 0.94f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(BrainColors.CreamButtonBrush)
                        .clickable(
                            interactionSource = nextInteraction,
                            indication = null,
                            onClick = onStopRingAdvance
                        )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (state.finishSessionAfterRing) Icons.Rounded.Stop else Icons.Rounded.SkipNext,
                            contentDescription = null,
                            tint = BrainColors.EspressoInk,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (state.finishSessionAfterRing) "Stop music" else "Stop & next",
                            color = BrainColors.EspressoInk,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.5.sp
                        )
                    }
                }
            }
        } else {
            // Google Clock-inspired 3-button row: [+1:00]  [Pause/Resume]  [Skip]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val addInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .expressivePressScale(addInteraction, 0.93f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(scheme.surfaceContainerHigh)
                        .clickable(
                            interactionSource = addInteraction,
                            indication = null,
                            onClick = onAddMinute
                        )
                ) {
                    Text(
                        text = "+1:00",
                        color = scheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                val toggleInteraction = remember { MutableInteractionSource() }
                val safeCorner = centerCorner.coerceAtLeast(16.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1.35f)
                        .height(64.dp)
                        .expressivePressScale(toggleInteraction, 0.93f)
                        .clip(RoundedCornerShape(safeCorner))
                        .background(
                            if (isBreak) Brush.verticalGradient(listOf(BrainColors.HealthyGreen, Color(0xFF5BB23B)))
                            else BrainColors.CreamButtonBrush
                        )
                        .clickable(
                            interactionSource = toggleInteraction,
                            indication = null,
                            onClick = if (isRunning) onPause else onResume
                        )
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isRunning) "Pause" else "Resume",
                        tint = BrainColors.EspressoInk,
                        modifier = Modifier.size(32.dp)
                    )
                }

                val skipInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .expressivePressScale(skipInteraction, 0.93f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(scheme.surfaceContainerHigh)
                        .clickable(
                            interactionSource = skipInteraction,
                            indication = null,
                            onClick = onSkip
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Skip phase",
                        tint = scheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Secondary quiet actions: Reset & Stop
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val resetInteraction = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .expressivePressScale(resetInteraction, 0.94f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(scheme.surfaceContainerLowest)
                        .clickable(
                            interactionSource = resetInteraction,
                            indication = null,
                            onClick = onReset
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Reset",
                        color = scheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                val stopInteraction = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .expressivePressScale(stopInteraction, 0.94f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(BrainColors.AlertRed.copy(alpha = 0.14f))
                        .clickable(
                            interactionSource = stopInteraction,
                            indication = null,
                            onClick = onStop
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = null,
                        tint = BrainColors.AlertRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Stop",
                        color = BrainColors.AlertRed,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentProgressStrip(
    segmentCount: Int,
    currentIndex: Int,
    phases: List<PomodoroPhase>,
    accentFocus: Color,
    accentBreak: Color
) {
    val maxPills = segmentCount.coerceAtMost(16)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (segmentCount <= 16) {
            for (i in 0 until maxPills) {
                val isFocus = phases.getOrNull(i) != PomodoroPhase.BREAK
                val baseColor = if (isFocus) accentFocus else accentBreak
                val fill = when {
                    i < currentIndex -> baseColor.copy(alpha = 0.85f)
                    i == currentIndex -> baseColor
                    else -> Color(0xFF332F26)
                }
                val h = if (i == currentIndex) 8.dp else 6.dp
                val wWeight = if (isFocus) 1.6f else 0.7f
                Box(
                    modifier = Modifier
                        .weight(wWeight.coerceAtLeast(0.01f))
                        .height(h)
                        .clip(RoundedCornerShape(4.dp))
                        .background(fill)
                )
            }
        } else {
            // Compact fractional bar when user configures many rounds
            val frac = ((currentIndex + 1).toFloat() / segmentCount.coerceAtLeast(1)).coerceIn(0.02f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF332F26))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac)
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(accentFocus)
                )
            }
        }
    }
}

@Composable
private fun CompletedSessionCard(
    state: PomodoroActiveState,
    onRestart: () -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF1A2416))
            .border(1.dp, BrainColors.HealthyGreen.copy(alpha = 0.45f), RoundedCornerShape(28.dp))
            .padding(20.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.SelfImprovement,
            contentDescription = null,
            tint = BrainColors.HealthyGreen,
            modifier = Modifier.size(34.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Session Complete",
            color = BrainColors.HealthyGreen,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${state.label} · ${PomodoroSchedule.formatCompactDuration(state.totalMinutes)} finished",
            color = scheme.onSurfaceVariant,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val dismissInteraction = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .expressivePressScale(dismissInteraction, 0.94f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(scheme.surfaceContainerHigh)
                    .clickable(
                        interactionSource = dismissInteraction,
                        indication = null,
                        onClick = onDismiss
                    )
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text("Dismiss", color = scheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            }
            val restartInteraction = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .expressivePressScale(restartInteraction, 0.94f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BrainColors.CreamButtonBrush)
                    .clickable(
                        interactionSource = restartInteraction,
                        indication = null,
                        onClick = onRestart
                    )
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text("Start again", color = BrainColors.EspressoInk, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp)
            }
        }
    }
}

@Composable
private fun PomodoroPresetCard(
    preset: PomodoroPreset,
    isActive: Boolean,
    isRunning: Boolean,
    onStart: () -> Unit,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val cardInteraction = remember { MutableInteractionSource() }
    val playInteraction = remember { MutableInteractionSource() }
    val deleteInteraction = remember { MutableInteractionSource() }

    val borderColor = if (isActive) BrainColors.CreamTop.copy(alpha = 0.55f) else BrainColors.SurfaceStroke
    val rounds = remember(preset.focusMinutes, preset.breakMinutes, preset.totalMinutes) {
        preset.roundCount
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .expressivePressScale(cardInteraction, 0.98f)
            .clip(RoundedCornerShape(24.dp))
            .background(if (isActive) Color(0xFF262117) else scheme.surfaceContainer)
            .border(1.dp, borderColor, RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onStart
            )
            .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 16.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = preset.label,
                    color = scheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isActive) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isRunning) BrainColors.CreamTop else BrainColors.WarningOrange)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Big Google Clock-style numeric summary
            Text(
                text = "${preset.focusMinutes}m focus · ${
                    if (preset.breakMinutes > 0) "${preset.breakMinutes}m break" else "no break"
                }",
                color = BrainColors.CreamTop,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.2).sp
            )

            Spacer(Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniTag(
                    text = "${PomodoroSchedule.formatCompactDuration(preset.totalMinutes)} total",
                    color = scheme.surfaceContainerHigh,
                    textColor = scheme.onSurfaceVariant
                )
                MiniTag(
                    text = "$rounds ${if (rounds == 1) "round" else "rounds"}",
                    color = scheme.surfaceContainerHigh,
                    textColor = scheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.width(6.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .expressivePressScale(deleteInteraction, 0.88f)
                .clip(CircleShape)
                .clickable(
                    interactionSource = deleteInteraction,
                    indication = null,
                    onClick = onDelete
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete preset",
                tint = scheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(19.dp)
            )
        }

        Spacer(Modifier.width(4.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .expressivePressScale(playInteraction, 0.90f)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    if (isRunning) scheme.surfaceContainerHigh
                    else BrainColors.CreamTop
                )
                .clickable(
                    interactionSource = playInteraction,
                    indication = null,
                    onClick = onStart
                )
        ) {
            Icon(
                imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isRunning) "Pause timer" else "Start timer",
                tint = if (isRunning) BrainColors.CreamTop else BrainColors.EspressoInk,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun MiniTag(
    text: String,
    color: Color,
    textColor: Color
) {
    Text(
        text = text,
        color = textColor,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
private fun AddPomodoroDialog(
    onDismiss: () -> Unit,
    onSave: (label: String, focusMinutes: Int, breakMinutes: Int, totalMinutes: Int, startNow: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    var label by remember { mutableStateOf("") }
    var focusMinutes by remember { mutableStateOf(25) }
    var breakMinutes by remember { mutableStateOf(5) }
    var totalMinutes by remember { mutableStateOf(180) }

    // Keep totalMinutes >= focusMinutes
    if (totalMinutes < focusMinutes) {
        totalMinutes = focusMinutes
    }

    val previewSegments = remember(focusMinutes, breakMinutes, totalMinutes) {
        PomodoroSchedule.buildSegments(focusMinutes, breakMinutes, totalMinutes)
    }
    val previewRounds = previewSegments.count { it.phase == PomodoroPhase.FOCUS }
    val (totalFocusMins, totalBreakMins) = remember(previewSegments) {
        PomodoroSchedule.summarizeTotals(previewSegments)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = BrainColors.SurfaceDark,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .border(1.dp, BrainColors.SurfaceStroke, RoundedCornerShape(30.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "New Pomodoro Timer",
                        color = scheme.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    val closeInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .expressivePressScale(closeInteraction, 0.9f)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHigh)
                            .clickable(
                                interactionSource = closeInteraction,
                                indication = null,
                                onClick = {
                                    performCrispHaptic(context, false)
                                    onDismiss()
                                }
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = scheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = label,
                    onValueChange = { if (it.length <= 28) label = it },
                    placeholder = { Text("Label (e.g. Study, Deep Work)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrainColors.CreamTop,
                        unfocusedBorderColor = BrainColors.SurfaceStroke,
                        focusedContainerColor = scheme.surfaceContainer,
                        unfocusedContainerColor = scheme.surfaceContainer,
                        focusedTextColor = scheme.onSurface,
                        unfocusedTextColor = scheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))

                DurationPickerRow(
                    title = "Focus session",
                    valueText = "${focusMinutes} min",
                    chips = listOf(15 to "15m", 25 to "25m", 30 to "30m", 45 to "45m", 50 to "50m", 60 to "60m"),
                    selectedValue = focusMinutes,
                    onSelect = {
                        performCrispHaptic(context, false)
                        focusMinutes = it
                        if (totalMinutes < it) totalMinutes = it
                    },
                    onDecrement = {
                        performCrispHaptic(context, false)
                        focusMinutes = (focusMinutes - 5).coerceAtLeast(PomodoroSchedule.MIN_FOCUS_MINUTES)
                    },
                    onIncrement = {
                        performCrispHaptic(context, false)
                        focusMinutes = (focusMinutes + 5).coerceAtMost(PomodoroSchedule.MAX_FOCUS_MINUTES)
                        if (totalMinutes < focusMinutes) totalMinutes = focusMinutes
                    }
                )

                Spacer(Modifier.height(14.dp))

                DurationPickerRow(
                    title = "Break length",
                    valueText = if (breakMinutes == 0) "No break" else "${breakMinutes} min",
                    chips = listOf(0 to "Off", 3 to "3m", 5 to "5m", 10 to "10m", 15 to "15m", 20 to "20m"),
                    selectedValue = breakMinutes,
                    accent = BrainColors.HealthyGreen,
                    onSelect = {
                        performCrispHaptic(context, false)
                        breakMinutes = it
                    },
                    onDecrement = {
                        performCrispHaptic(context, false)
                        breakMinutes = (breakMinutes - 1).coerceAtLeast(PomodoroSchedule.MIN_BREAK_MINUTES)
                    },
                    onIncrement = {
                        performCrispHaptic(context, false)
                        breakMinutes = (breakMinutes + 1).coerceAtMost(PomodoroSchedule.MAX_BREAK_MINUTES)
                    }
                )

                Spacer(Modifier.height(14.dp))

                DurationPickerRow(
                    title = "Total duration",
                    valueText = PomodoroSchedule.formatCompactDuration(totalMinutes),
                    chips = listOf(30 to "30m", 60 to "1h", 120 to "2h", 180 to "3h", 240 to "4h", 360 to "6h"),
                    selectedValue = totalMinutes,
                    onSelect = {
                        performCrispHaptic(context, false)
                        totalMinutes = it.coerceAtLeast(focusMinutes)
                    },
                    onDecrement = {
                        performCrispHaptic(context, false)
                        totalMinutes = (totalMinutes - 30).coerceAtLeast(focusMinutes.coerceAtLeast(PomodoroSchedule.MIN_TOTAL_MINUTES))
                    },
                    onIncrement = {
                        performCrispHaptic(context, false)
                        totalMinutes = (totalMinutes + 30).coerceAtMost(PomodoroSchedule.MAX_TOTAL_MINUTES)
                    }
                )

                Spacer(Modifier.height(16.dp))

                // Live schedule preview
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(scheme.surfaceContainer)
                        .border(1.dp, BrainColors.CreamTop.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "$previewRounds ${if (previewRounds == 1) "round" else "rounds"} · ${
                            PomodoroSchedule.formatCompactDuration(totalMinutes)
                        } total",
                        color = BrainColors.CreamTop,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${PomodoroSchedule.formatCompactDuration(totalFocusMins)} focus" +
                            if (totalBreakMins > 0) " + ${PomodoroSchedule.formatCompactDuration(totalBreakMins)} breaks"
                            else " (continuous)",
                        color = scheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Persistent countdown notification + 1 min calm chime on every phase end.",
                        color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                        fontSize = 11.sp
                    )
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val saveInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(0.45f)
                            .height(52.dp)
                            .expressivePressScale(saveInteraction, 0.94f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(scheme.surfaceContainerHigh)
                            .border(1.dp, BrainColors.SurfaceStroke, RoundedCornerShape(20.dp))
                            .clickable(
                                interactionSource = saveInteraction,
                                indication = null,
                                onClick = {
                                    performCrispHaptic(context, true)
                                    onSave(label, focusMinutes, breakMinutes, totalMinutes, false)
                                }
                            )
                    ) {
                        Text(
                            text = "Save",
                            color = scheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp
                        )
                    }

                    val startInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(0.55f)
                            .height(52.dp)
                            .expressivePressScale(startInteraction, 0.94f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(BrainColors.CreamButtonBrush)
                            .clickable(
                                interactionSource = startInteraction,
                                indication = null,
                                onClick = {
                                    performCrispHaptic(context, true)
                                    onSave(label, focusMinutes, breakMinutes, totalMinutes, true)
                                }
                            )
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = BrainColors.EspressoInk,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Save & Start",
                                color = BrainColors.EspressoInk,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DurationPickerRow(
    title: String,
    valueText: String,
    chips: List<Pair<Int, String>>,
    selectedValue: Int,
    accent: Color = BrainColors.CreamTop,
    onSelect: (Int) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                color = scheme.onSurface,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StepperIconButton(icon = Icons.Rounded.Remove, onClick = onDecrement)
                Text(
                    text = valueText,
                    color = accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(72.dp)
                )
                StepperIconButton(icon = Icons.Rounded.Add, onClick = onIncrement)
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            chips.forEach { (value, label) ->
                val active = selectedValue == value
                val chipInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .expressivePressScale(chipInteraction, 0.92f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) accent else scheme.surfaceContainerHigh)
                        .clickable(
                            interactionSource = chipInteraction,
                            indication = null,
                            onClick = { onSelect(value) }
                        )
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = label,
                        color = if (active) BrainColors.EspressoInk else scheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun StepperIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(32.dp)
            .expressivePressScale(interaction, 0.88f)
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.surfaceContainerHigh)
            .border(1.dp, BrainColors.SurfaceStroke, RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.onSurface,
            modifier = Modifier.size(16.dp)
        )
    }
}

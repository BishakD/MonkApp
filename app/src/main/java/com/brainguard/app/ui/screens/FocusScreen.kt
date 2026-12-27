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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.brainguard.app.R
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Focus screen featuring the Moodist-inspired ambient hero background fading smoothly
 * into pure #000000 AMOLED black by 3/4 screen height:
 * - Centered Fraunces title ("Ambient Sounds\nFor Focus and Calm") and "84 ambient sounds" pill
 *   (no logo icon, no "Free and open-source." line, no browse/category text).
 * - Centered Play/Pause pill positioned at 3/4 of the screen height from the top.
 * - Top-right magnifying glass search icon (visual placeholder, haptic only for now).
 * - Bottom-left circular one-step back arrow icon opening [FocusTimersSidePanel].
 * - Bottom-right "Play a mix" inverted pill popover and circular 3-line menu popover.
 * - Active Pomodoro dial / completion card cleanly overlays the screen while a timer is running.
 */
@Composable
fun FocusScreen(
    pomodoroManager: PomodoroManager,
    ambientSoundManager: AmbientSoundManager,
    onOpenTimersPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeState by pomodoroManager.activeState.collectAsState()
    val ambientState by ambientSoundManager.state.collectAsState()

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showMixPopover by remember { mutableStateOf(false) }
    var showMenuPopover by remember { mutableStateOf(false) }

    val hasPomodoroOverlay = activeState != null

    LaunchedEffect(activeState?.status) {
        pomodoroManager.ensureServiceSynced()
        while (activeState?.status == PomodoroStatus.RUNNING || activeState?.status == PomodoroStatus.RINGING) {
            nowMillis = System.currentTimeMillis()
            delay(200L)
        }
        nowMillis = System.currentTimeMillis()
    }

    BackHandler(enabled = showMixPopover || showMenuPopover) {
        showMixPopover = false
        showMenuPopover = false
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(NothingColors.Black)
    ) {
        val heroHeight = maxHeight * 0.75f
        val heroTopPadding = (maxHeight * 0.21f).coerceAtLeast(88.dp)
        val playButtonTop = (maxHeight * 0.75f - 23.dp)
            .coerceIn(0.dp, (maxHeight - 196.dp).coerceAtLeast(0.dp))
        val menuMaxHeight = (maxHeight - 238.dp).coerceAtLeast(220.dp)

        // Full-bleed hero image spanning top 75% of screen height, fading to pure AMOLED black
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
                .align(Alignment.TopCenter)
        ) {
            Image(
                painter = painterResource(id = R.drawable.focus_hero_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = androidx.compose.ui.BiasAlignment(0.12f, 0f),
                modifier = Modifier.fillMaxSize()
            )
            // Progressive vertical scrim: crisp dark tint on top -> very dark mid-screen -> AMOLED black at 3/4
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color(0x5209090B),
                            0.36f to Color(0x6609090B),
                            0.52f to Color(0xA6000000),
                            0.67f to Color(0xD9000000),
                            0.82f to Color(0xF5000000),
                            0.95f to NothingColors.Black,
                            1.00f to NothingColors.Black
                        )
                    )
            )
        }

        if (!hasPomodoroOverlay) {
            // Centered Moodist-inspired hero headline + 84 ambient sounds badge (no logo, no subtitle)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = heroTopPadding, start = 24.dp, end = 24.dp)
                    .align(Alignment.TopCenter)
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

            // Center Play/Pause button positioned at 3/4 screen height from the top (where AMOLED black starts)
            val playInt = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = playButtonTop)
                    .width(136.dp)
                    .height(46.dp)
                    .expressivePressScale(playInt, 0.96f)
                    .clip(CircleShape)
                    .background(NothingColors.White)
                    .border(1.dp, NothingColors.Black, CircleShape)
                    .clickable(
                        interactionSource = playInt,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, strong = true)
                            ambientSoundManager.togglePlayPause()
                        }
                    )
            ) {
                Icon(
                    imageVector = if (ambientState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (ambientState.isPlaying) "Pause ambient sounds" else "Play ambient sounds",
                    tint = NothingColors.Black,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (ambientState.isPlaying) "Pause" else "Play",
                    fontFamily = NothingFonts.Sans,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = NothingColors.Black,
                    maxLines = 1
                )
            }
        } else {
            // Subtle dark scrim when a Pomodoro dial / completion card is active over the Focus hero
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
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
                            .padding(start = 2.dp, end = 54.dp, top = 4.dp, bottom = 4.dp),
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
            }
        }

        // Top-right magnifying glass Search icon (no functionality yet as requested)
        val searchInt = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 12.dp, end = 16.dp)
                .size(42.dp)
                .expressivePressScale(searchInt, 0.92f)
                .clip(CircleShape)
                .background(Color(0x5709090B))
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                .clickable(
                    interactionSource = searchInt,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = false)
                    }
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = NothingColors.White,
                modifier = Modifier.size(20.dp)
            )
        }

        // Tap-outside dismiss overlay while either popover is open
        if (showMixPopover || showMenuPopover) {
            val dismissInt = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = dismissInt,
                        indication = null,
                        onClick = {
                            showMixPopover = false
                            showMenuPopover = false
                        }
                    )
            )
        }

        // "Play a mix" popover anchored above the bottom-right controls
        AnimatedVisibility(
            visible = showMixPopover,
            enter = fadeIn(tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase)),
            exit = fadeOut(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 154.dp)
        ) {
            PlayAMixPopover(
                mixes = ambientSoundManager.starterMixes,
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

        // Full Focus options menu popover anchored above the bottom-right 3-line menu icon
        AnimatedVisibility(
            visible = showMenuPopover,
            enter = fadeIn(tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase)),
            exit = fadeOut(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 154.dp)
        ) {
            FocusOptionsMenuPopover(
                maxHeight = menuMaxHeight,
                hasActiveSound = ambientState.hasActiveSound,
                onDismiss = { showMenuPopover = false },
                onYourPresets = {
                    showMenuPopover = false
                    showMixPopover = true
                },
                onShuffleSounds = {
                    showMenuPopover = false
                    ambientSoundManager.shuffleMix()
                },
                onPomodoro = {
                    showMenuPopover = false
                    onOpenTimersPanel()
                }
            )
        }

        // Bottom-left circular one-step back icon opening the Timers side panel
        val panelOrbInt = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 20.dp, bottom = 94.dp)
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
                        showMenuPopover = false
                        onOpenTimersPanel()
                    }
                )
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Open timers panel",
                tint = NothingColors.White,
                modifier = Modifier.size(21.dp)
            )
        }

        // Bottom-right controls: "Play a mix" inverted pill + circular 3-line Menu/Close icon
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 94.dp)
        ) {
            val mixInt = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .height(48.dp)
                    .expressivePressScale(mixInt, 0.96f)
                    .clip(CircleShape)
                    .background(NothingColors.White)
                    .clickable(
                        interactionSource = mixInt,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, strong = false)
                            showMenuPopover = false
                            showMixPopover = !showMixPopover
                        }
                    )
                    .padding(horizontal = 18.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = null,
                    tint = NothingColors.Black,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Play a mix",
                    fontFamily = NothingFonts.Sans,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = NothingColors.Black,
                    maxLines = 1
                )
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
private fun FocusOptionsMenuPopover(
    maxHeight: Dp,
    hasActiveSound: Boolean,
    onDismiss: () -> Unit,
    onYourPresets: () -> Unit,
    onShuffleSounds: () -> Unit,
    onPomodoro: () -> Unit
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(10.dp)
    val noop: () -> Unit = {
        performCrispHaptic(context, strong = false)
        onDismiss()
    }

    Column(
        modifier = Modifier
            .width(268.dp)
            .heightIn(max = maxHeight)
            .clip(shape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.HairlineStrong, shape)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 6.dp)
    ) {
        FocusMenuItem(Icons.AutoMirrored.Rounded.QueueMusic, "Your Presets", onClick = {
            performCrispHaptic(context, false)
            onYourPresets()
        })
        FocusMenuItem(Icons.Rounded.Share, "Share Sounds", enabled = hasActiveSound, onClick = noop)
        FocusMenuItem(Icons.Rounded.Shuffle, "Shuffle Sounds", onClick = {
            performCrispHaptic(context, true)
            onShuffleSounds()
        })
        FocusMenuItem(Icons.Rounded.DarkMode, "Sleep Timer", onClick = noop)

        FocusMenuDivider()

        FocusMenuItem(Icons.Rounded.Timer, "Countdown Timer", onClick = noop)
        FocusMenuItem(Icons.Rounded.Schedule, "Pomodoro", onClick = {
            performCrispHaptic(context, false)
            onPomodoro()
        })
        FocusMenuItem(Icons.Rounded.HistoryToggleOff, "Flowmodoro", onClick = noop)
        FocusMenuItem(Icons.AutoMirrored.Rounded.Notes, "Notepad", onClick = noop)
        FocusMenuItem(Icons.Rounded.CheckCircleOutline, "Todo Checklist", onClick = noop)
        FocusMenuItem(Icons.Rounded.FilterVintage, "Breathing Exercise", onClick = noop)

        FocusMenuDivider()

        FocusMenuItem(Icons.Rounded.Headphones, "Binaural Beats", onClick = noop)
        FocusMenuItem(Icons.Rounded.GraphicEq, "Isochronic Tones", onClick = noop)
        FocusMenuItem(Icons.Rounded.MusicNote, "Lofi Music Player", onClick = noop)
        FocusMenuItem(Icons.Rounded.Sensors, "Music Radio", onClick = noop)

        FocusMenuDivider()

        FocusMenuItem(Icons.Rounded.Settings, "Settings", onClick = noop)
        FocusMenuItem(Icons.Rounded.Laptop, "System theme", showActiveDot = true, onClick = noop)
        FocusMenuItem(Icons.Rounded.LightMode, "Light theme", onClick = noop)
        FocusMenuItem(Icons.Rounded.Bedtime, "Dark theme", onClick = noop)

        FocusMenuDivider()

        FocusMenuItem(Icons.Rounded.KeyboardCommandKey, "Shortcuts", onClick = noop)

        FocusMenuDivider()

        FocusMenuItem(Icons.Rounded.LocalCafe, "Buy Me a Coffee", showExternal = true, onClick = noop)
        FocusMenuItem(Icons.Rounded.Code, "Source Code", showExternal = true, onClick = noop)
    }
}

@Composable
private fun FocusMenuDivider() {
    HorizontalDivider(
        thickness = 0.75.dp,
        color = NothingColors.Hairline,
        modifier = Modifier.padding(vertical = 5.dp)
    )
}

@Composable
private fun FocusMenuItem(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    showActiveDot: Boolean = false,
    showExternal: Boolean = false,
    onClick: () -> Unit
) {
    val contentColor = if (enabled) NothingColors.White.copy(alpha = 0.90f) else NothingColors.TextMuted
    val rowInt = remember(label) { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = rowInt,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 11.dp)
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
            modifier = if (showExternal) Modifier.weight(1f) else Modifier
        )
        if (showActiveDot) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(NothingColors.White)
            )
        }
        if (showExternal) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = NothingColors.TextDim,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * Full-height left side panel displaying the borderless stacked timer tiles
 * and the yellow '+' circular orb in its bottom-right corner.
 * Rendered above the bottom navigation dock in MainActivity so it slides cleanly
 * over the entire screen with mechanical zero-overshoot easing.
 */
@Composable
fun FocusTimersSidePanel(
    visible: Boolean,
    pomodoroManager: PomodoroManager,
    onDismiss: () -> Unit,
    onAddTimer: () -> Unit,
    onEditTimer: (PomodoroPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val presets by pomodoroManager.presets.collectAsState()
    val activeState by pomodoroManager.activeState.collectAsState()
    var openPresetId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(visible) {
        if (!visible) openPresetId = null
    }

    BackHandler(enabled = visible) {
        if (openPresetId != null) {
            openPresetId = null
        } else {
            onDismiss()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Dimmed scrim behind the side panel
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(NothingMotion.EXPAND_MS, easing = NothingMotion.DecelEase)),
            exit = fadeOut(tween(NothingMotion.EXPAND_MS, easing = NothingMotion.StandardEase))
        ) {
            val scrimInt = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.68f))
                    .clickable(
                        interactionSource = scrimInt,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, strong = false)
                            onDismiss()
                        }
                    )
            )
        }

        // Left sliding panel containing the borderless timer tiles + yellow '+' orb
        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(
                initialOffsetX = { -it },
                animationSpec = tween(NothingMotion.SLIDE_MS, easing = NothingMotion.DecelEase)
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { -it },
                animationSpec = tween(NothingMotion.EXPAND_MS, easing = NothingMotion.StandardEase)
            ),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            val panelInt = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .widthIn(max = 360.dp)
                    .fillMaxHeight()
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
                        // Panel header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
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
                                            onDismiss()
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
                                bottom = 172.dp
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
                                                    onDismiss()
                                                } else if (isActive && currentActive?.status == PomodoroStatus.RUNNING) {
                                                    pomodoroManager.pause()
                                                } else {
                                                    pomodoroManager.startPreset(preset)
                                                    onDismiss()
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

                // Subtle vertical right edge divider separating drawer from dimmed canvas
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(NothingColors.Hairline)
                )
            }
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

package com.brainguard.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.ui.components.InteractiveNekoCat
import com.brainguard.app.ui.components.NothingBracketBadge
import com.brainguard.app.ui.components.NothingButtonStyle
import com.brainguard.app.ui.components.NothingCard
import com.brainguard.app.ui.components.NothingDotSubstrate
import com.brainguard.app.ui.components.NothingKicker
import com.brainguard.app.ui.components.NothingPillButton
import com.brainguard.app.ui.components.NothingSteppedDot
import com.brainguard.app.ui.components.PermissionHealthBanner
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.ui.theme.NothingMotion
import kotlinx.coroutines.delay

@Composable
fun TodayScreen(
    todayReels: Int,
    dailyLimit: Int,
    currentStreak: Int,
    strictLockUntilMillis: Long,
    reelsLockUntilMillis: Long = 0L,
    pillHidden: Boolean,
    pillHiddenUntilMillis: Long,
    missingPermissionText: String?,
    focusTimerActive: Boolean = false,
    focusStatusLabel: String = "POMODORO",
    isVisible: Boolean = true,
    onFixPermissions: () -> Unit,
    onTurnOnCounter: () -> Unit,
    onOpenStreak: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockReels: () -> Unit,
    onOpenFocus: () -> Unit = {},
    onAdjustDailyLimit: () -> Unit
) {
    val context = LocalContext.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(strictLockUntilMillis, reelsLockUntilMillis, pillHiddenUntilMillis) {
        while (strictLockUntilMillis > System.currentTimeMillis() ||
            reelsLockUntilMillis > System.currentTimeMillis() ||
            (pillHiddenUntilMillis > System.currentTimeMillis() && pillHiddenUntilMillis != Long.MAX_VALUE)
        ) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
        nowMillis = System.currentTimeMillis()
    }

    val strictActive = strictLockUntilMillis > nowMillis
    val reelsLocked = reelsLockUntilMillis > nowMillis
    val monkModeOn = strictActive || reelsLocked
    val activeLockUntil = maxOf(
        if (strictActive) strictLockUntilMillis else 0L,
        if (reelsLocked) reelsLockUntilMillis else 0L
    )
    val overLimit = todayReels >= dailyLimit

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NothingColors.Black)
    ) {
        NothingDotSubstrate(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 10.dp, bottom = 104.dp)
        ) {
            // Top bar: NekoNap wordmark + streak pill + settings icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "NekoNap",
                        fontFamily = NothingFonts.Heading,
                        fontSize = 31.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.sp,
                        color = NothingColors.White
                    )
                    Spacer(Modifier.width(9.dp))
                    NothingSteppedDot(
                        color = if (monkModeOn || overLimit) NothingColors.Red else NothingColors.White.copy(alpha = 0.35f),
                        size = 7.dp,
                        pulsing = monkModeOn
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val streakInt = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .height(40.dp)
                            .expressivePressScale(streakInt, NothingMotion.PRESS_SCALE)
                            .clip(CircleShape)
                            .background(NothingColors.Surface1)
                            .border(1.dp, NothingColors.Hairline, CircleShape)
                            .clickable(
                                interactionSource = streakInt,
                                indication = null,
                                onClick = {
                                    performCrispHaptic(context, false)
                                    onOpenStreak()
                                }
                            )
                            .padding(horizontal = 13.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (currentStreak > 0) NothingColors.Yellow else NothingColors.TextDim)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "${currentStreak}D",
                            fontFamily = NothingFonts.DotMatrix,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Normal,
                            color = NothingColors.White
                        )
                    }

                    val settingsInt = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .expressivePressScale(settingsInt, NothingMotion.PRESS_SCALE)
                            .clip(CircleShape)
                            .background(NothingColors.Surface1)
                            .border(1.dp, NothingColors.Hairline, CircleShape)
                            .clickable(
                                interactionSource = settingsInt,
                                indication = null,
                                onClick = {
                                    performCrispHaptic(context, false)
                                    onOpenSettings()
                                }
                            )
                    ) {
                        com.brainguard.app.ui.components.NothingSettingsIcon(
                            tint = NothingColors.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            if (missingPermissionText != null) {
                Spacer(Modifier.height(12.dp))
                PermissionHealthBanner(
                    message = missingPermissionText,
                    onFix = onFixPermissions
                )
            }

            if (pillHidden) {
                Spacer(Modifier.height(10.dp))
                NothingCard(
                    containerColor = NothingColors.Surface1,
                    borderColor = NothingColors.HairlineStrong,
                    contentPadding = 12.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            NothingKicker(
                                text = "Counter paused",
                                dotColor = NothingColors.Yellow,
                                pulsingDot = false
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (pillHiddenUntilMillis == Long.MAX_VALUE) "Hidden until resumed"
                                else "Resumes in ${formatCountdownShort(pillHiddenUntilMillis - nowMillis)}",
                                fontFamily = NothingFonts.Mono,
                                fontSize = 11.sp,
                                color = NothingColors.GreyDim
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        NothingPillButton(
                            text = "Resume",
                            onClick = onTurnOnCounter,
                            style = NothingButtonStyle.PRIMARY_INVERTED,
                            height = 36.dp
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Interactive NekoNap Pixel Cat Hero (2D ball-play, sunglasses, sleeps during Focus timer)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                InteractiveNekoCat(
                    sleeping = focusTimerActive,
                    lockedIn = monkModeOn && !focusTimerActive,
                    alertMode = overLimit && !monkModeOn && !focusTimerActive,
                    areaHeight = 228.dp,
                    spriteScaleDp = 6.2.dp,
                    animate = isVisible
                )

                Spacer(Modifier.height(4.dp))

                AnimatedVisibility(
                    visible = monkModeOn,
                    enter = fadeIn(tween(NothingMotion.CROSSFADE_MS)),
                    exit = fadeOut(tween(NothingMotion.FAST_MS))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(NothingColors.Surface2)
                            .border(1.dp, NothingColors.Red.copy(alpha = 0.65f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        NothingSteppedDot(color = NothingColors.Red, size = 6.dp, pulsing = true)
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = com.brainguard.app.ui.components.annotatedDotNumbers(
                                "NAP MODE  ·  ${formatCountdownClock(activeLockUntil - nowMillis)}",
                                digitFontSize = 12.sp
                            ),
                            fontFamily = NothingFonts.Mono,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = NothingColors.White
                        )
                    }
                }

                if (!monkModeOn) {
                    Text(
                        text = when {
                            focusTimerActive -> "NAPPING · FOCUS ON"
                            overLimit -> "LIMIT REACHED · TAP"
                            else -> "TAP TO PLAY"
                        },
                        fontFamily = NothingFonts.Mono,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.4.sp,
                        color = when {
                            focusTimerActive -> NothingColors.Yellow
                            overLimit -> NothingColors.Red
                            else -> NothingColors.TextMuted
                        }
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Massive rounded dot-matrix daily counter
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = todayReels.toString(),
                        fontFamily = NothingFonts.DotMatrix,
                        fontSize = 72.sp,
                        lineHeight = 72.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (overLimit) NothingColors.Red else NothingColors.White,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.padding(bottom = 12.dp)) {
                        Text(
                            text = "/ $dailyLimit",
                            fontFamily = NothingFonts.DotMatrix,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Normal,
                            color = NothingColors.GreyDim
                        )
                        Text(
                            text = "REELS TODAY",
                            fontFamily = NothingFonts.Mono,
                            fontSize = 9.sp,
                            letterSpacing = 1.3.sp,
                            color = NothingColors.TextDim
                        )
                    }
                }
            }

            Spacer(Modifier.height(26.dp))

            // Pulled cleanly upward into the space formerly occupied by Used/Left/Streak bar
            NothingKicker(
                text = "Controls",
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NothingCard(
                    onClick = onLockReels,
                    containerColor = if (monkModeOn) NothingColors.Surface2 else NothingColors.Surface1,
                    borderColor = if (monkModeOn) NothingColors.Red.copy(alpha = 0.6f) else NothingColors.Hairline,
                    modifier = Modifier
                        .weight(1f)
                        .height(132.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Nap Mode",
                                fontFamily = NothingFonts.Sans,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NothingColors.White
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (monkModeOn) "ACTIVE" else "LOCK REELS",
                                fontFamily = NothingFonts.Mono,
                                fontSize = 10.sp,
                                letterSpacing = 1.2.sp,
                                color = if (monkModeOn) NothingColors.Red else NothingColors.TextDim
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = if (monkModeOn) NothingColors.Red else NothingColors.White,
                                modifier = Modifier.size(20.dp)
                            )
                            NothingBracketBadge(
                                text = if (monkModeOn) "ON" else "OFF",
                                color = if (monkModeOn) NothingColors.White else NothingColors.TextDim
                            )
                        }
                    }
                }

                // Focus Mode / Pomodoro card redirecting straight to Focus tab
                NothingCard(
                    onClick = onOpenFocus,
                    containerColor = if (focusTimerActive) NothingColors.Surface2 else NothingColors.Surface1,
                    borderColor = if (focusTimerActive) NothingColors.Yellow.copy(alpha = 0.6f) else NothingColors.Hairline,
                    modifier = Modifier
                        .weight(1f)
                        .height(132.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Focus Mode",
                                fontFamily = NothingFonts.Sans,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NothingColors.White
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = focusStatusLabel,
                                fontFamily = NothingFonts.Mono,
                                fontSize = 10.sp,
                                letterSpacing = 1.2.sp,
                                color = if (focusTimerActive) NothingColors.Yellow else NothingColors.TextDim
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.HourglassEmpty,
                                contentDescription = null,
                                tint = if (focusTimerActive) NothingColors.Yellow else NothingColors.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Icon(
                                imageVector = Icons.Rounded.ArrowOutward,
                                contentDescription = null,
                                tint = NothingColors.TextDim,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Clean compact Daily Cap row directly below
            NothingCard(
                onClick = onAdjustDailyLimit,
                containerColor = NothingColors.Surface1,
                contentPadding = 16.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = NothingColors.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Daily Cap",
                                fontFamily = NothingFonts.Sans,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NothingColors.White
                            )
                            Text(
                                text = com.brainguard.app.ui.components.annotatedDotNumbers(
                                    "$dailyLimit REELS / DAY",
                                    digitFontSize = 11.5.sp
                                ),
                                fontFamily = NothingFonts.Mono,
                                fontSize = 10.sp,
                                letterSpacing = 1.1.sp,
                                color = NothingColors.TextDim
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ArrowOutward,
                        contentDescription = null,
                        tint = NothingColors.TextDim,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

private fun formatCountdownClock(remainingMs: Long): String {
    val totalSec = (remainingMs.coerceAtLeast(0L) / 1000L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

private fun formatCountdownShort(remainingMs: Long): String {
    val totalMin = (remainingMs.coerceAtLeast(0L) / 60_000L)
    val h = totalMin / 60L
    val m = totalMin % 60L
    return when {
        h > 0 -> "${h}h ${m}m"
        else -> "${m}m"
    }
}

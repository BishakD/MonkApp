package com.brainguard.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.R
import com.brainguard.app.data.BrainMood
import com.brainguard.app.service.BlockEvaluator
import com.brainguard.app.ui.components.AnimatedReelCount
import com.brainguard.app.ui.components.BrainMascot
import com.brainguard.app.ui.components.Cream3DButton
import com.brainguard.app.ui.components.ExpressiveWaveProgress
import com.brainguard.app.ui.components.PermissionHealthBanner
import com.brainguard.app.ui.components.StreakPill
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.mascotDrawableForMood
import com.brainguard.app.ui.theme.BrainColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    onFixPermissions: () -> Unit,
    onTurnOnCounter: () -> Unit,
    onOpenStreak: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockReels: () -> Unit,
    onAdjustDailyLimit: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val isDefaultWarm = scheme.primary == BrainColors.CreamTop
    var starryActive by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(starryActive) {
        if (starryActive) {
            delay(1300L)
            starryActive = false
        }
    }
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

    val effectiveLockUntil = maxOf(strictLockUntilMillis, reelsLockUntilMillis)
    val strictActive = effectiveLockUntil > nowMillis
    val strictRemaining = (effectiveLockUntil - nowMillis).coerceAtLeast(0L)
    val counterIsOffNow = pillHidden || pillHiddenUntilMillis > nowMillis

    val mood = BrainMood.forCount(todayReels, dailyLimit)
    val mascotRes = when {
        strictActive -> R.drawable.brain_strict
        starryActive && mood == BrainMood.HEALTHY -> R.drawable.brain_starry
        else -> mascotDrawableForMood(mood)
    }

    val remaining = (dailyLimit - todayReels).coerceAtLeast(0)
    val progressTarget = (todayReels.toFloat() / dailyLimit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    val barColor = when {
        todayReels >= dailyLimit -> BrainColors.AlertRed
        progressTarget >= 0.75f -> BrainColors.WarningOrange
        else -> scheme.primary
    }

    val settingsInteraction = remember { MutableInteractionSource() }
    val bannerInteraction = remember { MutableInteractionSource() }
    val limitInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = if (isDefaultWarm) {
                            listOf(BrainColors.AmbientGlow, BrainColors.AmbientGlowSoft, Color.Transparent)
                        } else {
                            listOf(
                                scheme.primaryContainer.copy(alpha = 0.45f),
                                scheme.primaryContainer.copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        },
                        radius = 780f
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 22.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StreakPill(streak = currentStreak, onClick = onOpenStreak)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .expressivePressScale(settingsInteraction, pressedScale = 0.90f)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                        .clickable(
                            interactionSource = settingsInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenSettings()
                            }
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = scheme.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = missingPermissionText != null,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + expandVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec())
            ) {
                if (missingPermissionText != null) {
                    Column {
                        Spacer(Modifier.height(14.dp))
                        PermissionHealthBanner(message = missingPermissionText, onFix = onFixPermissions)
                    }
                }
            }

            AnimatedVisibility(
                visible = counterIsOffNow,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + expandVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec())
            ) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    val subtitle = when {
                        pillHiddenUntilMillis == Long.MAX_VALUE -> "Turn it on to see real-time reel counter"
                        pillHiddenUntilMillis > nowMillis -> {
                            val rem = BlockEvaluator.formatUnlockCountdown(pillHiddenUntilMillis - nowMillis)
                            "Hidden ($rem) · Turn on for live counter"
                        }
                        else -> "Turn it on to see real-time reel counter"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .expressivePressScale(bannerInteraction, pressedScale = 0.975f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(scheme.surfaceContainerLow)
                            .clickable(
                                interactionSource = bannerInteraction,
                                indication = null,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTurnOnCounter()
                                }
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHigh)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Counter is off",
                                color = scheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = subtitle,
                                color = scheme.onSurfaceVariant,
                                fontSize = 11.5.sp
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Turn on",
                            color = scheme.onPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(scheme.primary)
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            BrainMascot(
                drawableRes = mascotRes,
                size = 220.dp,
                showShadow = true,
                showSparkles = !strictActive && mood == BrainMood.HEALTHY,
                onClick = { starryActive = true }
            )

            Spacer(Modifier.height(22.dp))

            ExpressiveWaveProgress(
                progress = progressTarget,
                color = barColor,
                trackColor = scheme.surfaceContainerHighest,
                modifier = Modifier.width(230.dp)
            )

            Spacer(Modifier.height(26.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .expressivePressScale(limitInteraction, pressedScale = 0.94f)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(
                        interactionSource = limitInteraction,
                        indication = null,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAdjustDailyLimit()
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 2.dp)
            ) {
                AnimatedReelCount(
                    count = todayReels,
                    color = if (todayReels > dailyLimit) BrainColors.AlertRed else scheme.onSurface,
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = " / $dailyLimit",
                    color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier.padding(bottom = 11.dp)
                )
            }

            Spacer(Modifier.height(4.dp))

            val statusLabel = when {
                strictActive -> BlockEvaluator.formatStudyMotivation(strictRemaining)
                todayReels > dailyLimit -> "${todayReels - dailyLimit} over your limit"
                todayReels == dailyLimit -> "Daily limit reached"
                else -> "Only $remaining left · tap number to edit"
            }
            Text(
                text = statusLabel,
                color = if (strictActive || todayReels > dailyLimit) BrainColors.WarningOrange else scheme.onSurfaceVariant,
                fontSize = 14.sp,
                fontWeight = if (strictActive) FontWeight.SemiBold else FontWeight.Medium,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.weight(1.05f))

            Cream3DButton(
                text = if (strictActive) {
                    if (strictLockUntilMillis > nowMillis) {
                        "Strict · ${BlockEvaluator.formatUnlockCountdown(strictRemaining)}"
                    } else {
                        "Reels locked · ${BlockEvaluator.formatUnlockCountdown(strictRemaining)}"
                    }
                } else {
                    "Lock reels"
                },
                leadingIcon = Icons.Rounded.Lock,
                onClick = onLockReels
            )

            // Extra clearance for floating M3E pill navigation dock
            Spacer(
                Modifier
                    .navigationBarsPadding()
                    .height(94.dp)
            )
        }
    }
}

package com.brainguard.app.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.data.BrainMood
import com.brainguard.app.data.DailyStatEntity
import com.brainguard.app.data.PlatformCountEntity
import com.brainguard.app.data.StreakSnapshot
import com.brainguard.app.data.TrackedPlatform
import com.brainguard.app.ui.components.BrainMascot
import com.brainguard.app.ui.components.CircularStatRing
import com.brainguard.app.ui.components.DarkCard
import com.brainguard.app.ui.components.ExpressiveCircularWaveRing
import com.brainguard.app.ui.components.ExpressiveSegmentedSurface
import com.brainguard.app.ui.components.FlameGlyph
import com.brainguard.app.ui.components.SectionHeading
import com.brainguard.app.ui.components.SegmentPosition
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.mascotDrawableForMood
import com.brainguard.app.ui.theme.BrainColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProgressScreen(
    todayReels: Int,
    dailyLimit: Int,
    allDays: List<DailyStatEntity>,
    weeklyPlatformCounts: List<PlatformCountEntity>,
    streakSnapshot: StreakSnapshot,
    onOpenStreak: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val isDefaultWarm = scheme.primary == BrainColors.CreamTop

    val today = LocalDate.now()
    var weekOffset by remember { mutableIntStateOf(0) }
    val baseMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekStart = baseMonday.plusWeeks(weekOffset.toLong())
    val weekDays = (0..6).map { weekStart.plusDays(it.toLong()) }
    val statsByDay = allDays.associateBy { it.epochDay }

    val weekCounts = weekDays.map { d -> statsByDay[d.toEpochDay()]?.totalReels ?: 0 }
    val elapsedDays = weekDays.count { !it.isAfter(today) }.coerceAtLeast(1)
    val weekTotal = weekCounts.sum()
    val weekDailyAvg = weekTotal / elapsedDays
    val maxBar = (weekCounts.maxOrNull() ?: 1).coerceAtLeast(dailyLimit).coerceAtLeast(10)

    val mood = BrainMood.forCount(weekDailyAvg, dailyLimit)
    val headline = when {
        weekDailyAvg == 0 -> "Your calmest week yet"
        weekDailyAvg <= dailyLimit -> "Right on track this week"
        weekDailyAvg <= dailyLimit * 1.5f -> "A little over target"
        else -> "Time to slow the scroll"
    }

    val rangeFmt = DateTimeFormatter.ofPattern("MMM d")
    val rangeText = "${weekStart.format(rangeFmt)} - ${weekStart.plusDays(6).format(rangeFmt)}"
    val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")

    val totalsByPlatform = weeklyPlatformCounts
        .groupBy { it.platformKey }
        .mapValues { (_, list) -> list.sumOf { it.count } }
        .entries
        .sortedByDescending { it.value }

    val prevInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val streakRingInteraction = remember { MutableInteractionSource() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .background(
                Brush.verticalGradient(
                    listOf(
                        if (isDefaultWarm) Color(0x55713A00) else scheme.primaryContainer.copy(alpha = 0.28f),
                        Color.Transparent,
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(14.dp))

        BrainMascot(
            drawableRes = mascotDrawableForMood(mood),
            size = 128.dp,
            showShadow = false
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = headline,
            color = scheme.onSurface,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold
        )

        Spacer(Modifier.height(22.dp))

        // 3 Circular Stat Rings Row — Today & This week use M3E CircularWavyProgressIndicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                ExpressiveCircularWaveRing(
                    progress = todayReels.toFloat() / dailyLimit.coerceAtLeast(1).toFloat(),
                    color = if (todayReels > dailyLimit) BrainColors.AlertRed else scheme.primary,
                    trackColor = scheme.surfaceContainerHighest,
                    size = 98.dp
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$todayReels",
                            color = scheme.onSurface,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = "of $dailyLimit",
                            color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 11.sp
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Today",
                    color = scheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                ExpressiveCircularWaveRing(
                    progress = weekDailyAvg.toFloat() / dailyLimit.coerceAtLeast(1).toFloat(),
                    color = if (weekDailyAvg > dailyLimit) BrainColors.WarningOrange else BrainColors.HealthyGreen,
                    trackColor = scheme.surfaceContainerHighest,
                    size = 98.dp
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$weekDailyAvg",
                            color = scheme.onSurface,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = "a day",
                            color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 11.sp
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "This week",
                    color = scheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .expressivePressScale(streakRingInteraction, pressedScale = 0.92f)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(
                        interactionSource = streakRingInteraction,
                        indication = null,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenStreak()
                        }
                    )
            ) {
                CircularStatRing(
                    progress = 1f,
                    ringBrush = BrainColors.StreakRingBrush,
                    size = 98.dp,
                    strokeWidth = 6.dp
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FlameGlyph(size = 16.dp)
                        Text(
                            text = "${streakSnapshot.currentStreak}",
                            color = scheme.onSurface,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = "days",
                            color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 11.sp
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Streak ›",
                    color = scheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // Weekly M-S Mini Brain Strip
        DarkCard(cornerRadius = 26.dp, containerColor = scheme.surfaceContainerLow) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                weekDays.forEachIndexed { idx, date ->
                    val isFuture = date.isAfter(today)
                    val isToday = date == today
                    val cnt = statsByDay[date.toEpochDay()]?.totalReels ?: 0
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isToday) scheme.surfaceContainerHigh else Color.Transparent)
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = dayLetters[idx],
                            color = if (isToday) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        if (isFuture) {
                            Canvas(modifier = Modifier.size(32.dp)) {
                                drawCircle(
                                    color = scheme.surfaceContainerHighest,
                                    style = Stroke(
                                        width = 3f,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                    )
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(text = " ", fontSize = 12.sp)
                        } else {
                            val dMood = BrainMood.forCount(cnt, dailyLimit)
                            Image(
                                painter = painterResource(mascotDrawableForMood(dMood)),
                                contentDescription = null,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "$cnt",
                                color = if (isToday) scheme.onSurface else scheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Weekly 7-day spring-animated Bar Chart
        DarkCard(cornerRadius = 26.dp, containerColor = scheme.surfaceContainerLow) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .expressivePressScale(prevInteraction, 0.88f)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHigh)
                            .clickable(
                                interactionSource = prevInteraction,
                                indication = null
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                weekOffset -= 1
                            }
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, "Previous week", tint = scheme.onSurface)
                    }
                    Text(
                        text = rangeText,
                        color = scheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .expressivePressScale(nextInteraction, 0.88f)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHigh)
                            .clickable(
                                interactionSource = nextInteraction,
                                indication = null,
                                enabled = weekOffset < 0
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                weekOffset += 1
                            }
                    ) {
                        Icon(
                            Icons.Rounded.ChevronRight,
                            "Next week",
                            tint = if (weekOffset < 0) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    weekDays.forEachIndexed { idx, date ->
                        val cnt = if (date.isAfter(today)) 0 else weekCounts[idx]
                        val hFraction = (cnt.toFloat() / maxBar.toFloat()).coerceIn(0f, 1f)
                        val targetBarHeight = (96f * hFraction)
                            .coerceAtLeast(if (date.isAfter(today)) 4f else 8f)
                            .dp
                        val animatedBarHeight by animateDpAsState(
                            targetValue = targetBarHeight,
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                            label = "barH_$idx"
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (!date.isAfter(today)) {
                                Text(
                                    text = "$cnt",
                                    color = scheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .width(20.dp)
                                    .height(animatedBarHeight)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            date.isAfter(today) -> scheme.surfaceContainerHighest
                                            cnt > dailyLimit -> BrainColors.WarningOrange
                                            else -> scheme.primary
                                        }
                                    )
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = dayLetters[idx],
                                color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Expressive accent summary card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    if (isDefaultWarm) BrainColors.CreamButtonBrush
                    else Brush.verticalGradient(listOf(scheme.primary, scheme.primary.copy(alpha = 0.88f)))
                )
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "$weekTotal",
                    color = scheme.onPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum")
                )
                Text(
                    text = "Total Reels",
                    color = scheme.onPrimary.copy(alpha = 0.72f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$weekDailyAvg",
                    color = scheme.onPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum")
                )
                Text(
                    text = "Daily avg.",
                    color = scheme.onPrimary.copy(alpha = 0.72f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        SectionHeading(
            text = "By app this week",
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, bottom = 10.dp)
        )

        if (totalsByPlatform.isEmpty()) {
            ExpressiveSegmentedSurface(
                position = SegmentPosition.SINGLE,
                containerColor = scheme.surfaceContainerLow
            ) {
                Text(
                    text = "No reels counted yet this week — keep it calm!",
                    color = scheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
                totalsByPlatform.forEachIndexed { idx, (key, count) ->
                    val platform = TrackedPlatform.fromKey(key)
                    ExpressiveSegmentedSurface(
                        position = SegmentPosition.of(totalsByPlatform.size, idx),
                        containerColor = scheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(platform?.accentColorHex ?: 0xFFFFE9B4))
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = platform?.displayName ?: key,
                                color = scheme.onSurface,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$count",
                                color = scheme.primary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }
            }
        }

        // Clearance for floating M3E pill dock
        Spacer(
            Modifier
                .navigationBarsPadding()
                .height(104.dp)
        )
    }
}

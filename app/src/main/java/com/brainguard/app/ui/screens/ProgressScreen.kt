package com.brainguard.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.data.DailyStatEntity
import com.brainguard.app.data.PlatformCountEntity
import com.brainguard.app.data.StreakSnapshot
import com.brainguard.app.data.TrackedPlatform
import com.brainguard.app.ui.components.NothingBracketBadge
import com.brainguard.app.ui.components.NothingCard
import com.brainguard.app.ui.components.NothingDotSubstrate
import com.brainguard.app.ui.components.NothingKicker
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.ui.theme.NothingMotion
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

@Composable
fun ProgressScreen(
    todayReels: Int,
    dailyLimit: Int,
    allDays: List<DailyStatEntity>,
    weeklyPlatformCounts: List<PlatformCountEntity>,
    streakSnapshot: StreakSnapshot,
    onOpenStreak: () -> Unit
) {
    val context = LocalContext.current
    val today = LocalDate.now()
    var weekOffset by remember { mutableIntStateOf(0) }
    val baseMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekStart = baseMonday.plusWeeks(weekOffset.toLong())
    val weekDays = (0..6).map { weekStart.plusDays(it.toLong()) }
    val statsByDay = remember(allDays) { allDays.associateBy { it.epochDay } }

    val weekCounts = weekDays.map { d -> statsByDay[d.toEpochDay()]?.totalReels ?: 0 }
    val elapsedDays = weekDays.count { !it.isAfter(today) }.coerceAtLeast(1)
    val weekTotal = weekCounts.sum()
    val weekDailyAvg = weekTotal / elapsedDays
    val peakDay = weekCounts.maxOrNull() ?: 0
    val maxScale = peakDay.coerceAtLeast(dailyLimit).coerceAtLeast(10)

    val rangeFmt = DateTimeFormatter.ofPattern("MMM d")
    val rangeText = "${weekStart.format(rangeFmt)} – ${weekStart.plusDays(6).format(rangeFmt)}".uppercase()
    val headline = when {
        weekDailyAvg == 0 -> "Quiet week so far."
        weekDailyAvg <= dailyLimit -> "Discipline holds steady."
        else -> "Above daily threshold."
    }

    // Platform totals for last 7 days
    val igTotal = weeklyPlatformCounts.filter { it.platformKey == TrackedPlatform.INSTAGRAM.key }.sumOf { it.count }
    val ytTotal = weeklyPlatformCounts.filter { it.platformKey == TrackedPlatform.YOUTUBE.key }.sumOf { it.count }
    val fbTotal = weeklyPlatformCounts.filter { it.platformKey == TrackedPlatform.FACEBOOK.key }.sumOf { it.count }
    val platMax = maxOf(igTotal, ytTotal, fbTotal, 1)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NothingColors.Black)
    ) {
        NothingDotSubstrate(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 12.dp, bottom = 104.dp)
        ) {
            Text(
                text = "Progress",
                fontFamily = NothingFonts.Sans,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.8).sp,
                color = NothingColors.White
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = headline,
                fontFamily = NothingFonts.Mono,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                color = if (weekDailyAvg > dailyLimit) NothingColors.Red else NothingColors.GreyDim
            )

            Spacer(Modifier.height(16.dp))

            // Week Switcher Pill (Nothing X hairline bar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.Hairline, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val prevInt = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .expressivePressScale(prevInt, 0.9f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = prevInt,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, false)
                                weekOffset -= 1
                            }
                        )
                ) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous week", tint = NothingColors.White)
                }

                Text(
                    text = rangeText,
                    fontFamily = NothingFonts.Mono,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    color = NothingColors.White
                )

                val nextInt = remember { MutableInteractionSource() }
                val canGoNext = weekOffset < 0
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .expressivePressScale(nextInt, 0.9f)
                        .clip(CircleShape)
                        .clickable(
                            enabled = canGoNext,
                            interactionSource = nextInt,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, false)
                                weekOffset += 1
                            }
                        )
                ) {
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = "Next week",
                        tint = if (canGoNext) NothingColors.White else NothingColors.TextMuted
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Recorder/Weather-inspired Dot-Matrix 7-Day Bar Chart
            NothingCard(
                containerColor = NothingColors.Surface1,
                borderColor = NothingColors.HairlineStrong,
                contentPadding = 16.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    NothingKicker(text = "Weekly dot matrix")
                    NothingBracketBadge(text = "CAP $dailyLimit")
                }

                Spacer(Modifier.height(16.dp))

                DotMatrixBarChart(
                    values = weekCounts,
                    labels = weekDays.map { it.dayOfWeek.name.take(1) },
                    isTodayFlags = weekDays.map { it == today },
                    isFutureFlags = weekDays.map { it.isAfter(today) },
                    limit = dailyLimit,
                    maxScale = maxScale,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                )

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$weekTotal TOTAL",
                        fontFamily = NothingFonts.Mono,
                        fontSize = 10.sp,
                        letterSpacing = 1.1.sp,
                        color = NothingColors.GreyDim
                    )
                    Text(
                        text = "DOT > CAP = RED",
                        fontFamily = NothingFonts.Mono,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.0.sp,
                        color = NothingColors.TextMuted
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 2-Column Weather Bento Metric Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BentoMetricCard(
                    kicker = "TODAY",
                    bigValue = "$todayReels",
                    subtext = "/ $dailyLimit cap",
                    alertRed = todayReels > dailyLimit,
                    modifier = Modifier.weight(1f)
                )
                BentoMetricCard(
                    kicker = "7D AVG",
                    bigValue = "$weekDailyAvg",
                    subtext = "reels / day",
                    alertRed = weekDailyAvg > dailyLimit,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BentoMetricCard(
                    kicker = "STREAK",
                    bigValue = "${streakSnapshot.currentStreak}",
                    subtext = "best ${streakSnapshot.bestStreak}d",
                    accentDot = if (streakSnapshot.currentStreak > 0) NothingColors.Yellow else null,
                    onClick = onOpenStreak,
                    modifier = Modifier.weight(1f)
                )
                BentoMetricCard(
                    kicker = "PEAK",
                    bigValue = "$peakDay",
                    subtext = "this week",
                    alertRed = peakDay > dailyLimit,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(16.dp))
            NothingKicker(
                text = "By Platform (Last 7 Days)",
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(8.dp))

            NothingCard(
                containerColor = NothingColors.Surface1,
                contentPadding = 16.dp
            ) {
                PlatformMeterRow("INSTAGRAM", igTotal, platMax)
                Spacer(Modifier.height(14.dp))
                PlatformMeterRow("YOUTUBE SHORTS", ytTotal, platMax)
                Spacer(Modifier.height(14.dp))
                PlatformMeterRow("FACEBOOK / DM", fbTotal, platMax)
            }
        }
    }
}

@Composable
private fun BentoMetricCard(
    kicker: String,
    bigValue: String,
    subtext: String,
    alertRed: Boolean = false,
    accentDot: Color? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    NothingCard(
        containerColor = NothingColors.Surface1,
        onClick = onClick,
        modifier = modifier.height(124.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            NothingKicker(
                text = kicker,
                dotColor = accentDot ?: if (alertRed) NothingColors.Red else null,
                pulsingDot = false
            )
            Column {
                Text(
                    text = bigValue,
                    fontFamily = NothingFonts.DotMatrix,
                    fontSize = 38.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (alertRed) NothingColors.Red else NothingColors.White,
                    maxLines = 1
                )
                Text(
                    text = subtext.uppercase(),
                    fontFamily = NothingFonts.Mono,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.0.sp,
                    color = NothingColors.TextDim
                )
            }
        }
    }
}

@Composable
private fun DotMatrixBarChart(
    values: List<Int>,
    labels: List<String>,
    isTodayFlags: List<Boolean>,
    isFutureFlags: List<Boolean>,
    limit: Int,
    maxScale: Int,
    modifier: Modifier = Modifier
) {
    val rows = 10
    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val cols = values.size.coerceAtLeast(1)
            val colW = size.width / cols
            val rowH = size.height / rows
            val dotR = minOf(colW * 0.17f, rowH * 0.36f)

            // Dashed horizontal daily-cap threshold line
            val limitRatio = (limit.toFloat() / maxScale.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            val limitY = size.height * (1f - limitRatio)
            drawLine(
                color = NothingColors.White.copy(alpha = 0.32f),
                start = Offset(0f, limitY),
                end = Offset(size.width, limitY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )

            for (c in 0 until cols) {
                val valCount = values[c]
                val isFuture = isFutureFlags[c]
                val litRows = if (valCount <= 0 || isFuture) 0
                else ((valCount.toFloat() / maxScale.coerceAtLeast(1)) * rows).toInt().coerceIn(1, rows)
                val limitRowCutoff = ((limit.toFloat() / maxScale.coerceAtLeast(1)) * rows).toInt()
                val cx = colW * (c + 0.5f)

                for (r in 0 until rows) {
                    val cy = size.height - rowH * (r + 0.5f)
                    val lit = r < litRows
                    val dotColor = when {
                        isFuture -> NothingColors.White.copy(alpha = 0.06f)
                        lit && valCount > limit && r >= limitRowCutoff -> NothingColors.Red
                        lit -> NothingColors.White
                        else -> NothingColors.White.copy(alpha = 0.12f)
                    }
                    drawCircle(
                        color = dotColor,
                        radius = if (lit) dotR else dotR * 0.65f,
                        center = Offset(cx, cy)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            values.indices.forEach { idx ->
                val isToday = isTodayFlags[idx]
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isFutureFlags[idx]) "·" else "${values[idx]}",
                        fontFamily = NothingFonts.Mono,
                        fontSize = 10.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        color = if (values[idx] > limit && !isFutureFlags[idx]) NothingColors.Red
                        else if (isToday) NothingColors.White else NothingColors.TextDim,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = labels[idx],
                        fontFamily = NothingFonts.Mono,
                        fontSize = 10.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        color = if (isToday) NothingColors.Black else NothingColors.GreyDim,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isToday) NothingColors.White else Color.Transparent)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlatformMeterRow(label: String, count: Int, maxCount: Int) {
    val frac = (count.toFloat() / maxCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                fontFamily = NothingFonts.Mono,
                fontSize = 10.5.sp,
                letterSpacing = 1.2.sp,
                color = NothingColors.White
            )
            NothingBracketBadge(
                text = "$count",
                color = if (count > 0) NothingColors.White else NothingColors.TextDim
            )
        }
        Spacer(Modifier.height(7.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(NothingColors.White.copy(alpha = 0.12f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(NothingColors.White)
            )
        }
    }
}

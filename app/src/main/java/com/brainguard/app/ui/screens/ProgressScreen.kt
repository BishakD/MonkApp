package com.brainguard.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.data.DailyStatEntity
import com.brainguard.app.data.PlatformCountEntity
import com.brainguard.app.data.StreakSnapshot
import com.brainguard.app.data.TrackedPlatform
import com.brainguard.app.ui.components.NothingBracketBadge
import com.brainguard.app.ui.components.NothingDotSubstrate
import com.brainguard.app.ui.components.NothingKicker
import com.brainguard.app.ui.components.NothingSteppedDot
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.ui.theme.NothingMotion
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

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
    var showAllDays by remember { mutableStateOf(false) }

    val baseMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekStart = baseMonday.plusWeeks(weekOffset.toLong())
    val weekDays = (0..6).map { weekStart.plusDays(it.toLong()) }
    val statsByDay = remember(allDays) { allDays.associateBy { it.epochDay } }

    // Chronological Mon–Sun counts for the 7-day dot-matrix widget
    val weekCounts = weekDays.map { d -> statsByDay[d.toEpochDay()]?.totalReels ?: 0 }
    val elapsedDaysList = weekDays.filter { !it.isAfter(today) }
    val elapsedCounts = elapsedDaysList.map { d -> statsByDay[d.toEpochDay()]?.totalReels ?: 0 }
    val elapsedDays = elapsedCounts.size.coerceAtLeast(1)

    val weekTotal = weekCounts.sum()
    val weekDailyAvg = elapsedCounts.sum() / elapsedDays
    val peakDay = elapsedCounts.maxOrNull() ?: 0
    val minDay = elapsedCounts.minOrNull() ?: 0
    val daysOverCap = elapsedCounts.count { it > dailyLimit }
    val daysUnderCap = elapsedCounts.count { it <= dailyLimit }
    val maxScale = maxOf(peakDay, dailyLimit, 10)

    // Ordered rows for the collapsible daily panel (Today first when viewing current week)
    val dailyRows = remember(weekOffset, today, statsByDay) {
        if (weekOffset == 0) {
            (0..6).map { today.minusDays(it.toLong()) }
        } else {
            weekDays.reversed()
        }
    }
    val rowPeak = dailyRows.maxOfOrNull { statsByDay[it.toEpochDay()]?.totalReels ?: 0 } ?: 0
    val rowMaxScale = maxOf(rowPeak, dailyLimit, 10)

    val rangeFmt = DateTimeFormatter.ofPattern("MMM d")
    val rangeText = "${weekStart.format(rangeFmt)} – ${weekStart.plusDays(6).format(rangeFmt)}".uppercase()

    // Hero display metric: Today on current week, Daily Avg on past weeks
    val heroValue = if (weekOffset == 0) todayReels else weekDailyAvg
    val heroOverLimit = heroValue > dailyLimit
    val heroStatus = when {
        heroOverLimit -> "Over daily limit"
        heroValue == 0 -> if (weekOffset == 0) "Clean so far" else "Quiet week"
        else -> "Within limit"
    }

    // Platform totals for last 7 days
    val igTotal = weeklyPlatformCounts.filter { it.platformKey == TrackedPlatform.INSTAGRAM.key }.sumOf { it.count }
    val ytTotal = weeklyPlatformCounts.filter { it.platformKey == TrackedPlatform.YOUTUBE.key }.sumOf { it.count }
    val fbTotal = weeklyPlatformCounts.filter { it.platformKey == TrackedPlatform.FACEBOOK.key }.sumOf { it.count }
    val platMax = maxOf(igTotal, ytTotal, fbTotal, 1)
    val platformBudget = (dailyLimit * elapsedDays).coerceAtLeast(1)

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
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 108.dp)
        ) {
            // Minimalist top bar with week switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Progress",
                    fontFamily = NothingFonts.Sans,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.8).sp,
                    color = NothingColors.White
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(NothingColors.Surface1)
                        .border(1.dp, NothingColors.Hairline, CircleShape)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    val prevInt = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .expressivePressScale(prevInt, 0.88f)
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
                        Icon(
                            Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous week",
                            tint = NothingColors.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (weekOffset == 0) "THIS WEEK" else rangeText,
                        fontFamily = NothingFonts.Mono,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp,
                        color = NothingColors.GreyDim,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    val nextInt = remember { MutableInteractionSource() }
                    val canGoNext = weekOffset < 0
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .expressivePressScale(nextInt, 0.88f)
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
                            tint = if (canGoNext) NothingColors.White else NothingColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Weather-inspired Hero Summary Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "$heroValue",
                        fontFamily = NothingFonts.DotMatrix,
                        fontSize = 62.sp,
                        lineHeight = 58.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (heroOverLimit) NothingColors.Red else NothingColors.White,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (weekOffset == 0) "/ $dailyLimit" else "AVG",
                        fontFamily = NothingFonts.DotMatrix,
                        fontSize = 24.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Normal,
                        color = if (heroOverLimit) NothingColors.Red.copy(alpha = 0.85f) else NothingColors.GreyDim,
                        modifier = Modifier.padding(bottom = 7.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Text(
                        text = heroStatus,
                        fontFamily = NothingFonts.Sans,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (heroOverLimit) NothingColors.Red else NothingColors.GreyDim
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "Lowest day",
                                tint = if (minDay > dailyLimit) NothingColors.Red else NothingColors.GreyDim,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "$minDay",
                                fontFamily = NothingFonts.Mono,
                                fontSize = 12.sp,
                                color = if (minDay > dailyLimit) NothingColors.Red else NothingColors.White
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Peak day",
                                tint = if (peakDay > dailyLimit) NothingColors.Red else NothingColors.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "$peakDay",
                                fontFamily = NothingFonts.Mono,
                                fontSize = 12.sp,
                                fontWeight = if (peakDay > dailyLimit) FontWeight.Bold else FontWeight.Normal,
                                color = if (peakDay > dailyLimit) NothingColors.Red else NothingColors.White
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Weather-style Continuous Stacked Daily Range Card + Expandable "Show more"
            val topPanelShape = RoundedCornerShape(
                topStart = 22.dp,
                topEnd = 22.dp,
                bottomStart = 6.dp,
                bottomEnd = 6.dp
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(topPanelShape)
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.Hairline, topPanelShape)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                val previewDays = dailyRows.take(3)
                previewDays.forEachIndexed { idx, date ->
                    val count = statsByDay[date.toEpochDay()]?.totalReels ?: 0
                    DailyRangeRow(
                        label = dayShortLabel(date, today),
                        count = count,
                        limit = dailyLimit,
                        maxScale = rowMaxScale,
                        isToday = date == today
                    )
                    if (idx < previewDays.lastIndex) {
                        Spacer(Modifier.height(14.dp))
                    }
                }

                AnimatedVisibility(
                    visible = showAllDays,
                    enter = expandVertically(tween(NothingMotion.EXPAND_MS, easing = NothingMotion.DecelEase)) +
                        fadeIn(tween(NothingMotion.FAST_MS)),
                    exit = shrinkVertically(tween(NothingMotion.EXPAND_MS, easing = NothingMotion.DecelEase)) +
                        fadeOut(tween(NothingMotion.FAST_MS))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        dailyRows.drop(3).forEach { date ->
                            Spacer(Modifier.height(14.dp))
                            val count = statsByDay[date.toEpochDay()]?.totalReels ?: 0
                            DailyRangeRow(
                                label = dayShortLabel(date, today),
                                count = count,
                                limit = dailyLimit,
                                maxScale = rowMaxScale,
                                isToday = date == today
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            val expandShape = RoundedCornerShape(
                topStart = 6.dp,
                topEnd = 6.dp,
                bottomStart = 22.dp,
                bottomEnd = 22.dp
            )
            val chevronRotation by animateFloatAsState(
                targetValue = if (showAllDays) 180f else 0f,
                animationSpec = tween(NothingMotion.EXPAND_MS, easing = NothingMotion.DecelEase),
                label = "dailyChevron"
            )
            val showMoreInt = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .expressivePressScale(showMoreInt, 0.985f)
                    .clip(expandShape)
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.Hairline, expandShape)
                    .clickable(
                        interactionSource = showMoreInt,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, false)
                            showAllDays = !showAllDays
                        }
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = if (showAllDays) "Show less" else "Show more",
                    fontFamily = NothingFonts.Sans,
                    fontSize = 13.5.sp,
                    color = NothingColors.GreyDim
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (showAllDays) "Show less" else "Show more",
                    tint = NothingColors.GreyDim,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }

            Spacer(Modifier.height(12.dp))

            // Bento Row 1: Giant Inverted Solid White CIRCLE + Concentric Dome Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Solid white inverted circle (mirrors Weather REALFEEL circle)
                val todayOver = todayReels > dailyLimit
                val todayInt = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .expressivePressScale(todayInt, 0.96f)
                        .clip(CircleShape)
                        .background(NothingColors.White)
                        .clickable(
                            interactionSource = todayInt,
                            indication = null,
                            onClick = { performCrispHaptic(context, false) }
                        )
                        .padding(16.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (todayOver) "OVER CAP" else "TODAY",
                            fontFamily = NothingFonts.Mono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                            color = if (todayOver) NothingColors.Red else Color(0x99000000)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "$todayReels",
                            fontFamily = NothingFonts.DotMatrix,
                            fontSize = 48.sp,
                            lineHeight = 48.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (todayOver) NothingColors.Red else NothingColors.Black,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "CAP $dailyLimit",
                            fontFamily = NothingFonts.Mono,
                            fontSize = 9.5.sp,
                            letterSpacing = 1.0.sp,
                            color = if (todayOver) NothingColors.Red.copy(alpha = 0.85f) else Color(0x88000000)
                        )
                    }
                }

                // Concentric Dome Wireframe Card (mirrors Weather UV Index card)
                val avgOver = weekDailyAvg > dailyLimit
                BentoShapeCard(
                    title = "Daily avg",
                    subtitle = "$weekDailyAvg · ${if (avgOver) "Over" else if (weekDailyAvg == 0) "Clean" else "Steady"}",
                    alertRed = avgOver,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                ) {
                    ConcentricDomeGauge(
                        value = weekDailyAvg,
                        limit = dailyLimit,
                        maxScale = maxScale,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 8.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Bento Row 2: Dot-Matrix Grid Card + Geometric Wedge Cone Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Dot-Matrix Density Card (mirrors Weather Air Quality card)
                val weekOver = weekDailyAvg > dailyLimit
                BentoShapeCard(
                    title = "Weekly matrix",
                    subtitle = "$weekTotal · ${if (weekOver) "High" else "Calm"}",
                    alertRed = weekOver,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                ) {
                    CompactDotMatrixGrid(
                        values = weekCounts,
                        labels = weekDays.map { it.dayOfWeek.name.take(1) },
                        isTodayFlags = weekDays.map { it == today },
                        isFutureFlags = weekDays.map { it.isAfter(today) },
                        limit = dailyLimit,
                        maxScale = maxScale,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 8.dp)
                    )
                }

                // Geometric Wedge / Radar Cone Card (mirrors Weather Visibility card)
                val peakOver = peakDay > dailyLimit
                BentoShapeCard(
                    title = "Peak day",
                    subtitle = "$peakDay · ${if (peakOver) "Over" else "Safe"}",
                    alertRed = peakOver,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                ) {
                    WedgeRadarGauge(
                        value = peakDay,
                        limit = dailyLimit,
                        maxScale = maxScale,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 8.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Bento Row 3: Stadium Pill Streak Card + Squircle Under-Cap Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Stadium / Pill-cornered Streak tile
                val streakInt = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .weight(1f)
                        .height(114.dp)
                        .expressivePressScale(streakInt, 0.96f)
                        .clip(RoundedCornerShape(36.dp))
                        .background(NothingColors.Surface1)
                        .border(1.dp, NothingColors.Hairline, RoundedCornerShape(36.dp))
                        .clickable(
                            interactionSource = streakInt,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, false)
                                onOpenStreak()
                            }
                        )
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Streak",
                                fontFamily = NothingFonts.Sans,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = NothingColors.White
                            )
                            if (streakSnapshot.currentStreak > 0) {
                                Spacer(Modifier.width(6.dp))
                                NothingSteppedDot(
                                    color = NothingColors.Yellow,
                                    size = 6.dp,
                                    pulsing = false
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "${streakSnapshot.currentStreak}d",
                                fontFamily = NothingFonts.DotMatrix,
                                fontSize = 30.sp,
                                lineHeight = 30.sp,
                                fontWeight = FontWeight.Medium,
                                color = NothingColors.White,
                                maxLines = 1
                            )
                            Text(
                                text = "BEST ${streakSnapshot.bestStreak}D",
                                fontFamily = NothingFonts.Mono,
                                fontSize = 9.sp,
                                letterSpacing = 0.9.sp,
                                color = NothingColors.TextDim
                            )
                        }
                    }

                    // Minimalist circular ring accent for Streak
                    StreakArcMini(
                        current = streakSnapshot.currentStreak,
                        best = streakSnapshot.bestStreak,
                        modifier = Modifier.size(38.dp)
                    )
                }

                // Squircle Days-Under-Cap tile
                val allMissed = daysUnderCap == 0 && daysOverCap > 0
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(114.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(NothingColors.Surface1)
                        .border(1.dp, NothingColors.Hairline, RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Text(
                            text = "Cap pace",
                            fontFamily = NothingFonts.Sans,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (allMissed) NothingColors.Red else NothingColors.White
                        )
                        Column {
                            Text(
                                text = "$daysUnderCap/$elapsedDays",
                                fontFamily = NothingFonts.DotMatrix,
                                fontSize = 30.sp,
                                lineHeight = 30.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (allMissed) NothingColors.Red else NothingColors.White,
                                maxLines = 1
                            )
                            Text(
                                text = if (daysOverCap > 0) "$daysOverCap OVER CAP" else "ALL CLEAN",
                                fontFamily = NothingFonts.Mono,
                                fontSize = 9.sp,
                                letterSpacing = 0.9.sp,
                                color = if (daysOverCap > 0) NothingColors.Red else NothingColors.TextDim
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            NothingKicker(
                text = "By Platform (Last 7 Days)",
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            Spacer(Modifier.height(8.dp))

            val platShape = RoundedCornerShape(22.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(platShape)
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.Hairline, platShape)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                PlatformMeterRow(
                    label = "INSTAGRAM",
                    count = igTotal,
                    maxCount = platMax,
                    overBudget = igTotal > platformBudget
                )
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(thickness = 0.5.dp, color = NothingColors.Hairline)
                Spacer(Modifier.height(12.dp))
                PlatformMeterRow(
                    label = "YOUTUBE SHORTS",
                    count = ytTotal,
                    maxCount = platMax,
                    overBudget = ytTotal > platformBudget
                )
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(thickness = 0.5.dp, color = NothingColors.Hairline)
                Spacer(Modifier.height(12.dp))
                PlatformMeterRow(
                    label = "FACEBOOK / DM",
                    count = fbTotal,
                    maxCount = platMax,
                    overBudget = fbTotal > platformBudget
                )
            }
        }
    }
}

private fun dayShortLabel(date: LocalDate, today: LocalDate): String {
    return if (date == today) "Today"
    else date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
}

@Composable
private fun DailyRangeRow(
    label: String,
    count: Int,
    limit: Int,
    maxScale: Int,
    isToday: Boolean
) {
    val over = count > limit
    val primaryInk = when {
        over -> NothingColors.Red
        isToday -> NothingColors.White
        else -> NothingColors.GreyDim
    }
    val valueInk = if (over) NothingColors.Red else NothingColors.White

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = NothingFonts.Sans,
            fontSize = 14.sp,
            fontWeight = if (isToday || over) FontWeight.SemiBold else FontWeight.Normal,
            color = primaryInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(56.dp)
        )

        // Mini dot-matrix status glyph (calm vs over-limit)
        MiniDayDotGlyph(
            over = over,
            active = count > 0,
            modifier = Modifier.size(18.dp)
        )

        Spacer(Modifier.width(14.dp))

        Text(
            text = "$count",
            fontFamily = NothingFonts.Mono,
            fontSize = 12.5.sp,
            fontWeight = if (over || isToday) FontWeight.Bold else FontWeight.Normal,
            color = valueInk,
            textAlign = TextAlign.End,
            modifier = Modifier.width(30.dp)
        )

        Spacer(Modifier.width(10.dp))

        // Range bar with vertical red limit tick (Weather range-bar aesthetic)
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(14.dp)
        ) {
            val safeMax = maxScale.coerceAtLeast(1).toFloat()
            val cy = size.height / 2f
            val trackH = 2.5.dp.toPx()
            val limitX = (limit.toFloat() / safeMax).coerceIn(0.05f, 0.98f) * size.width
            val valX = (count.toFloat() / safeMax).coerceIn(0f, 1f) * size.width

            // Full track
            drawLine(
                color = NothingColors.White.copy(alpha = 0.14f),
                start = Offset(0f, cy),
                end = Offset(size.width, cy),
                strokeWidth = trackH,
                cap = StrokeCap.Round
            )

            // Filled portion up to limit
            if (valX > 0f) {
                val safeEnd = minOf(valX, limitX)
                drawLine(
                    color = if (over) NothingColors.White else NothingColors.White.copy(alpha = 0.85f),
                    start = Offset(0f, cy),
                    end = Offset(safeEnd, cy),
                    strokeWidth = trackH + 0.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Over-limit extension in signal red
            if (over && valX > limitX) {
                drawLine(
                    color = NothingColors.Red,
                    start = Offset(limitX, cy),
                    end = Offset(valX, cy),
                    strokeWidth = trackH + 0.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Vertical red daily-limit tick marker
            drawLine(
                color = NothingColors.Red,
                start = Offset(limitX, cy - 5.dp.toPx()),
                end = Offset(limitX, cy + 5.dp.toPx()),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Spacer(Modifier.width(10.dp))

        Text(
            text = "$limit",
            fontFamily = NothingFonts.Mono,
            fontSize = 12.sp,
            color = if (over) NothingColors.Red else NothingColors.TextDim,
            textAlign = TextAlign.End,
            modifier = Modifier.width(30.dp)
        )
    }
}

@Composable
private fun MiniDayDotGlyph(
    over: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val pattern = when {
            over -> listOf(
                "..#..",
                "..#..",
                "..#..",
                ".....",
                "..#.."
            )
            active -> listOf(
                ".....",
                "..##.",
                ".####",
                "..###",
                "....."
            )
            else -> listOf(
                ".....",
                ".....",
                ".#.#.",
                ".....",
                "....."
            )
        }
        val cell = size.minDimension / 5f
        val rad = cell * 0.36f
        val color = when {
            over -> NothingColors.Red
            active -> NothingColors.White.copy(alpha = 0.88f)
            else -> NothingColors.White.copy(alpha = 0.25f)
        }
        for (y in 0..4) {
            for (x in 0..4) {
                if (pattern[y][x] == '#') {
                    drawCircle(
                        color = color,
                        radius = rad,
                        center = Offset((x + 0.5f) * cell, (y + 0.5f) * cell)
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoShapeCard(
    title: String,
    subtitle: String,
    alertRed: Boolean,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(shape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.Hairline, shape)
            .padding(14.dp)
    ) {
        Text(
            text = title,
            fontFamily = NothingFonts.Sans,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = if (alertRed) NothingColors.Red else NothingColors.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            fontFamily = NothingFonts.Mono,
            fontSize = 10.5.sp,
            color = if (alertRed) NothingColors.Red else NothingColors.TextDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        content()
    }
}

/** Concentric elliptical dome rings inspired by Nothing Weather UV Index card. */
@Composable
private fun ConcentricDomeGauge(
    value: Int,
    limit: Int,
    maxScale: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val rings = 6
        val safeMax = maxScale.coerceAtLeast(1).toFloat()
        val fillFrac = (value.toFloat() / safeMax).coerceIn(0f, 1f)
        val litCount = if (value <= 0) 1 else (fillFrac * rings).toInt().coerceIn(1, rings)
        val over = value > limit

        val cx = size.width / 2f
        val maxW = size.width * 0.78f
        val maxH = size.height * 0.88f
        val baseY = size.height * 0.94f

        for (i in 0 until rings) {
            val t = (i + 1).toFloat() / rings.toFloat()
            val rw = maxW * (0.58f + 0.42f * t)
            val rh = maxH * (0.20f + 0.80f * t)
            val top = baseY - rh
            val isBase = i == 0
            val isLit = i < litCount
            val strokeColor = when {
                isLit && over && i == litCount - 1 -> NothingColors.Red
                isBase -> NothingColors.White
                isLit -> NothingColors.White.copy(alpha = 0.58f - i * 0.05f)
                else -> NothingColors.White.copy(alpha = 0.16f)
            }
            drawOval(
                color = strokeColor,
                topLeft = Offset(cx - rw / 2f, top),
                size = Size(rw, rh),
                style = Stroke(width = if (isBase || (over && i == litCount - 1)) 1.8.dp.toPx() else 1.dp.toPx())
            )
        }
    }
}

/** Compact 7-column × 6-row dot-matrix grid inspired by Nothing Weather Air Quality card. */
@Composable
private fun CompactDotMatrixGrid(
    values: List<Int>,
    labels: List<String>,
    isTodayFlags: List<Boolean>,
    isFutureFlags: List<Boolean>,
    limit: Int,
    maxScale: Int,
    modifier: Modifier = Modifier
) {
    val rows = 6
    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val cols = values.size.coerceAtLeast(1)
            val colW = size.width / cols
            val rowH = size.height / rows
            val dotR = minOf(colW * 0.22f, rowH * 0.26f)
            val safeMax = maxScale.coerceAtLeast(1).toFloat()
            val limitRowCutoff = ((limit.toFloat() / safeMax) * rows).toInt()

            for (c in 0 until cols) {
                val count = values[c]
                val isFuture = isFutureFlags[c]
                val litRows = if (count <= 0 || isFuture) 0
                else ((count.toFloat() / safeMax) * rows).toInt().coerceIn(1, rows)
                val cx = colW * (c + 0.5f)
                for (r in 0 until rows) {
                    val cy = size.height - rowH * (r + 0.5f)
                    val lit = r < litRows
                    val color = when {
                        isFuture -> NothingColors.White.copy(alpha = 0.06f)
                        lit && count > limit && r >= limitRowCutoff -> NothingColors.Red
                        lit -> NothingColors.White
                        else -> NothingColors.White.copy(alpha = 0.14f)
                    }
                    drawCircle(
                        color = color,
                        radius = if (lit) dotR else dotR * 0.78f,
                        center = Offset(cx, cy)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            values.indices.forEach { idx ->
                val over = values[idx] > limit && !isFutureFlags[idx]
                val isToday = isTodayFlags[idx]
                Text(
                    text = labels[idx],
                    fontFamily = NothingFonts.Mono,
                    fontSize = 9.sp,
                    fontWeight = if (isToday || over) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                        over -> NothingColors.Red
                        isToday -> NothingColors.White
                        else -> NothingColors.TextDim
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** Geometric horizontal wedge cone with crisp red limit arc inspired by Weather Visibility card. */
@Composable
private fun WedgeRadarGauge(
    value: Int,
    limit: Int,
    maxScale: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val safeMax = maxScale.coerceAtLeast(1).toFloat()
        val apexX = size.width * 0.06f
        val apexY = size.height * 0.56f
        val reach = size.width * 0.88f
        val spreadDeg = 18.5f
        val spreadRad = Math.toRadians(spreadDeg.toDouble())

        // Outer top and bottom cone lines
        val endTop = Offset(
            apexX + (cos(-spreadRad) * reach).toFloat(),
            apexY + (sin(-spreadRad) * reach).toFloat()
        )
        val endBot = Offset(
            apexX + (cos(spreadRad) * reach).toFloat(),
            apexY + (sin(spreadRad) * reach).toFloat()
        )
        drawLine(NothingColors.White.copy(alpha = 0.8f), Offset(apexX, apexY), endTop, strokeWidth = 1.2.dp.toPx())
        drawLine(NothingColors.White.copy(alpha = 0.8f), Offset(apexX, apexY), endBot, strokeWidth = 1.2.dp.toPx())

        // 4 curved distance arcs
        val arcFracs = listOf(0.28f, 0.50f, 0.72f, 0.94f)
        arcFracs.forEach { f ->
            val r = reach * f
            drawArc(
                color = NothingColors.White.copy(alpha = 0.35f),
                startAngle = -spreadDeg,
                sweepAngle = spreadDeg * 2f,
                useCenter = false,
                topLeft = Offset(apexX - r, apexY - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Single crisp Signal Red daily-limit threshold arc
        val limitFrac = (limit.toFloat() / safeMax).coerceIn(0.18f, 0.92f)
        val limitR = reach * limitFrac
        drawArc(
            color = NothingColors.Red,
            startAngle = -spreadDeg,
            sweepAngle = spreadDeg * 2f,
            useCenter = false,
            topLeft = Offset(apexX - limitR, apexY - limitR),
            size = Size(limitR * 2f, limitR * 2f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )

        // Active Peak marker wedge arc
        val valFrac = (value.toFloat() / safeMax).coerceIn(0.06f, 0.98f)
        val valR = reach * valFrac
        val dotAngle = 0.0
        drawCircle(
            color = if (value > limit) NothingColors.Red else NothingColors.White,
            radius = 3.5.dp.toPx(),
            center = Offset(
                apexX + (cos(dotAngle) * valR).toFloat(),
                apexY + (sin(dotAngle) * valR).toFloat()
            )
        )
    }
}

@Composable
private fun StreakArcMini(
    current: Int,
    best: Int,
    modifier: Modifier = Modifier
) {
    val frac = if (best <= 0) 0f else (current.toFloat() / best.toFloat()).coerceIn(0f, 1f)
    Canvas(modifier = modifier) {
        val stroke = 3.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(
            color = NothingColors.White.copy(alpha = 0.14f),
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        if (current > 0) {
            drawArc(
                color = NothingColors.Yellow,
                startAngle = -90f,
                sweepAngle = (frac * 360f).coerceAtLeast(24f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun PlatformMeterRow(
    label: String,
    count: Int,
    maxCount: Int,
    overBudget: Boolean
) {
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
                color = if (overBudget) NothingColors.Red else NothingColors.White
            )
            NothingBracketBadge(
                text = "$count",
                color = when {
                    overBudget -> NothingColors.Red
                    count > 0 -> NothingColors.White
                    else -> NothingColors.TextDim
                }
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
                    .background(if (overBudget) NothingColors.Red else NothingColors.White)
            )
        }
    }
}

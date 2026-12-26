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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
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

@Composable
fun ProgressScreen(
    todayReels: Int,
    dailyLimit: Int,
    allDays: List<DailyStatEntity>,
    todayPlatformCounts: List<PlatformCountEntity>,
    streakSnapshot: StreakSnapshot,
    onOpenStreak: () -> Unit
) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    var weekOffset by remember { mutableIntStateOf(0) }
    var showAllDays by remember { mutableStateOf(false) }

    val baseMonday = remember(today) { today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    val weekStart = remember(baseMonday, weekOffset) { baseMonday.plusWeeks(weekOffset.toLong()) }
    val weekDays = remember(weekStart) { (0..6).map { weekStart.plusDays(it.toLong()) } }
    val statsByDay = remember(allDays) { allDays.associateBy { it.epochDay } }

    // Chronological Mon–Sun counts for the 7-day charts
    val weekCounts = remember(weekDays, statsByDay) {
        weekDays.map { d -> statsByDay[d.toEpochDay()]?.totalReels ?: 0 }
    }
    val weekFutureFlags = remember(weekDays, today) {
        weekDays.map { it.isAfter(today) }
    }
    val elapsedCounts = remember(weekDays, today, statsByDay) {
        weekDays.filter { !it.isAfter(today) }.map { d -> statsByDay[d.toEpochDay()]?.totalReels ?: 0 }
    }
    val elapsedDays = elapsedCounts.size.coerceAtLeast(1)

    val weekTotal = weekCounts.sum()
    val weekDailyAvg = elapsedCounts.sum() / elapsedDays
    val peakDay = elapsedCounts.maxOrNull() ?: 0
    val minDay = elapsedCounts.minOrNull() ?: 0
    val maxScale = maxOf(peakDay, dailyLimit, 10)

    // Ordered rows for the collapsible daily panel (Today first when viewing current week)
    val dailyRows = remember(weekOffset, today, weekDays) {
        if (weekOffset == 0) {
            (0..6).map { today.minusDays(it.toLong()) }
        } else {
            weekDays.reversed()
        }
    }
    val rowPeak = remember(dailyRows, statsByDay) {
        dailyRows.maxOfOrNull { statsByDay[it.toEpochDay()]?.totalReels ?: 0 } ?: 0
    }
    val rowMaxScale = maxOf(rowPeak, dailyLimit, 10)

    val rangeFmt = remember { DateTimeFormatter.ofPattern("MMM d") }
    val rangeText = remember(weekStart, rangeFmt) {
        "${weekStart.format(rangeFmt)} – ${weekStart.plusDays(6).format(rangeFmt)}".uppercase()
    }

    // Hero display metric: Today on current week, Daily Avg on past weeks (all text monochrome white/grey)
    val heroValue = if (weekOffset == 0) todayReels else weekDailyAvg
    val heroOverLimit = heroValue > dailyLimit
    val heroStatus = when {
        heroOverLimit -> "Over daily limit"
        heroValue == 0 -> if (weekOffset == 0) "Clean so far" else "Quiet week"
        else -> "Within limit"
    }

    // Daily platform totals (resets automatically every day at midnight), sorted descending
    val dailyPlatforms = remember(todayPlatformCounts) {
        val byKey = todayPlatformCounts.groupBy { it.platformKey }
            .mapValues { (_, list) -> list.sumOf { it.count } }
        val base = listOf(
            "INSTAGRAM" to (byKey[TrackedPlatform.INSTAGRAM.key] ?: 0),
            "YOUTUBE SHORTS" to (byKey[TrackedPlatform.YOUTUBE.key] ?: 0),
            "FACEBOOK / DM" to (byKey[TrackedPlatform.FACEBOOK.key] ?: 0)
        )
        val extras = listOf(
            "SNAPCHAT" to (byKey[TrackedPlatform.SNAPCHAT.key] ?: 0),
            "TIKTOK" to (byKey[TrackedPlatform.TIKTOK.key] ?: 0)
        ).filter { it.second > 0 }
        (base + extras).sortedByDescending { it.second }
    }
    val platMax = maxOf(dailyPlatforms.maxOfOrNull { it.second } ?: 0, 1)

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
                    fontFamily = NothingFonts.Heading,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.sp,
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

            // Weather-inspired Hero Summary Row (strictly white/grey text)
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
                        color = NothingColors.White,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (weekOffset == 0) "/ $dailyLimit" else "AVG",
                        fontFamily = NothingFonts.DotMatrix,
                        fontSize = 24.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Normal,
                        color = NothingColors.GreyDim,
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
                        color = NothingColors.GreyDim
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
                                tint = NothingColors.GreyDim,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "$minDay",
                                fontFamily = NothingFonts.DotMatrix,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Normal,
                                color = NothingColors.White
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Highest day",
                                tint = NothingColors.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "$peakDay",
                                fontFamily = NothingFonts.DotMatrix,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Normal,
                                color = NothingColors.White
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Continuous Stacked Daily Range Card + Expandable "Show more"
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

            // Bento Row 1: Giant Inverted Solid White CIRCLE (Today) + Daily Average Line Chart
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                            text = "TODAY",
                            fontFamily = NothingFonts.Mono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                            color = Color(0x99000000)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "$todayReels",
                            fontFamily = NothingFonts.DotMatrix,
                            fontSize = 48.sp,
                            lineHeight = 48.sp,
                            fontWeight = FontWeight.Medium,
                            color = NothingColors.Black,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = com.brainguard.app.ui.components.annotatedDotNumbers(
                                "CAP $dailyLimit",
                                digitFontSize = 11.sp
                            ),
                            fontFamily = NothingFonts.Mono,
                            fontSize = 9.5.sp,
                            letterSpacing = 1.0.sp,
                            color = Color(0x88000000)
                        )
                    }
                }

                // Daily avg card with matching average-line-over-7-days chart
                BentoShapeCard(
                    title = "Daily avg",
                    subtitle = "$weekDailyAvg / day",
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                ) {
                    DailyAverageLineChart(
                        values = weekCounts,
                        isFutureFlags = weekFutureFlags,
                        average = weekDailyAvg,
                        limit = dailyLimit,
                        maxScale = maxScale,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 12.dp, bottom = 2.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Bento Row 2: Weekly Matrix + Streak (repositioned into Peak day's slot)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BentoShapeCard(
                    title = "Weekly matrix",
                    subtitle = "$weekTotal total",
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                ) {
                    CompactDotMatrixGrid(
                        values = weekCounts,
                        labels = weekDays.map { it.dayOfWeek.name.take(1) },
                        isTodayFlags = weekDays.map { it == today },
                        isFutureFlags = weekFutureFlags,
                        limit = dailyLimit,
                        maxScale = maxScale,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 10.dp)
                    )
                }

                // Repositioned Streak card (square rounded card matching Weekly matrix)
                val streakInt = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .expressivePressScale(streakInt, 0.96f)
                        .clip(RoundedCornerShape(26.dp))
                        .background(NothingColors.Surface1)
                        .border(1.dp, NothingColors.Hairline, RoundedCornerShape(26.dp))
                        .clickable(
                            interactionSource = streakInt,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, false)
                                onOpenStreak()
                            }
                        )
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Streak",
                            fontFamily = NothingFonts.Sans,
                            fontSize = 15.sp,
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
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = com.brainguard.app.ui.components.annotatedDotNumbers(
                            "Best ${streakSnapshot.bestStreak}d",
                            digitFontSize = 12.sp
                        ),
                        fontFamily = NothingFonts.Mono,
                        fontSize = 10.5.sp,
                        color = NothingColors.TextDim
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 6.dp)
                    ) {
                        StreakRingGauge(
                            current = streakSnapshot.currentStreak,
                            best = streakSnapshot.bestStreak,
                            modifier = Modifier.size(86.dp)
                        )
                        Text(
                            text = "${streakSnapshot.currentStreak}d",
                            fontFamily = NothingFonts.DotMatrix,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Medium,
                            color = NothingColors.White,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Daily platform breakdown (moved up, resets daily at midnight)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                NothingKicker(text = "By Platform · Today")
                Text(
                    text = "RESETS DAILY",
                    fontFamily = NothingFonts.Mono,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.0.sp,
                    color = NothingColors.TextMuted
                )
            }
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
                dailyPlatforms.forEachIndexed { idx, (label, count) ->
                    PlatformMeterRow(
                        label = label,
                        count = count,
                        maxCount = platMax,
                        overLimit = count > dailyLimit
                    )
                    if (idx < dailyPlatforms.lastIndex) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(thickness = 0.5.dp, color = NothingColors.Hairline)
                        Spacer(Modifier.height(12.dp))
                    }
                }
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
    val primaryInk = if (isToday) NothingColors.White else NothingColors.GreyDim

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = NothingFonts.Sans,
            fontSize = 14.sp,
            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
            color = primaryInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(56.dp)
        )

        // Mini dot-matrix status glyph (graphic cue only)
        MiniDayDotGlyph(
            over = over,
            active = count > 0,
            modifier = Modifier.size(18.dp)
        )

        Spacer(Modifier.width(14.dp))

        Text(
            text = "$count",
            fontFamily = NothingFonts.DotMatrix,
            fontSize = 14.sp,
            fontWeight = if (isToday) FontWeight.Medium else FontWeight.Normal,
            color = NothingColors.White,
            textAlign = TextAlign.End,
            modifier = Modifier.width(34.dp)
        )

        Spacer(Modifier.width(10.dp))

        // Range bar with vertical red limit tick & red over-cap bar continuation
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

            drawLine(
                color = NothingColors.White.copy(alpha = 0.14f),
                start = Offset(0f, cy),
                end = Offset(size.width, cy),
                strokeWidth = trackH,
                cap = StrokeCap.Round
            )

            if (valX > 0f) {
                val safeEnd = minOf(valX, limitX)
                drawLine(
                    color = NothingColors.White.copy(alpha = 0.88f),
                    start = Offset(0f, cy),
                    end = Offset(safeEnd, cy),
                    strokeWidth = trackH + 0.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            if (over && valX > limitX) {
                drawLine(
                    color = NothingColors.Red,
                    start = Offset(limitX, cy),
                    end = Offset(valX, cy),
                    strokeWidth = trackH + 0.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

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
            fontFamily = NothingFonts.DotMatrix,
            fontSize = 13.5.sp,
            color = NothingColors.TextDim,
            textAlign = TextAlign.End,
            modifier = Modifier.width(34.dp)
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
            color = NothingColors.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            fontFamily = NothingFonts.Mono,
            fontSize = 10.5.sp,
            color = NothingColors.TextDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        content()
    }
}

/**
 * Clean Nothing OS Daily Average chart:
 * 7 vertical hairline day bars with a bold horizontal dashed line marking the daily average
 * (and a subtle red dotted cap line for context).
 */
@Composable
private fun DailyAverageLineChart(
    values: List<Int>,
    isFutureFlags: List<Boolean>,
    average: Int,
    limit: Int,
    maxScale: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cols = values.size.coerceAtLeast(1)
        val safeMax = maxScale.coerceAtLeast(1).toFloat()
        val padTop = 6.dp.toPx()
        val padBottom = 6.dp.toPx()
        val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)
        val colW = size.width / cols
        val barW = (colW * 0.28f).coerceIn(3.dp.toPx(), 7.dp.toPx())

        // Baseline
        val baseY = padTop + plotH
        drawLine(
            color = NothingColors.White.copy(alpha = 0.14f),
            start = Offset(0f, baseY),
            end = Offset(size.width, baseY),
            strokeWidth = 1.dp.toPx()
        )

        // Subtle red daily cap reference line
        val limitY = baseY - (limit.toFloat() / safeMax).coerceIn(0f, 1f) * plotH
        drawLine(
            color = NothingColors.Red.copy(alpha = 0.65f),
            start = Offset(0f, limitY),
            end = Offset(size.width, limitY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
        )

        // 7 subtle vertical day bars
        for (i in 0 until cols) {
            val isFuture = isFutureFlags.getOrElse(i) { false }
            val v = if (isFuture) 0 else values[i]
            val h = (v.toFloat() / safeMax).coerceIn(0f, 1f) * plotH
            val left = i * colW + (colW - barW) / 2f
            if (h > 1.dp.toPx()) {
                drawRoundRect(
                    color = NothingColors.White.copy(alpha = 0.24f),
                    topLeft = Offset(left, baseY - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            } else {
                drawCircle(
                    color = NothingColors.White.copy(alpha = if (isFuture) 0.06f else 0.18f),
                    radius = barW * 0.42f,
                    center = Offset(left + barW / 2f, baseY - barW * 0.7f)
                )
            }
        }

        // Bold white horizontal dashed average line across the week + endpoint dot
        val avgY = baseY - (average.toFloat() / safeMax).coerceIn(0f, 1f) * plotH
        drawLine(
            color = NothingColors.White,
            start = Offset(0f, avgY),
            end = Offset(size.width - 5.dp.toPx(), avgY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)
        )
        drawCircle(
            color = NothingColors.White,
            radius = 3.5.dp.toPx(),
            center = Offset(size.width - 3.5.dp.toPx(), avgY)
        )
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
                val isToday = isTodayFlags[idx]
                Text(
                    text = labels[idx],
                    fontFamily = NothingFonts.Mono,
                    fontSize = 9.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = if (isToday) NothingColors.White else NothingColors.TextDim,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StreakRingGauge(
    current: Int,
    best: Int,
    modifier: Modifier = Modifier
) {
    val frac = if (best <= 0) 0f else (current.toFloat() / best.toFloat()).coerceIn(0f, 1f)
    Canvas(modifier = modifier) {
        val stroke = 4.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(
            color = NothingColors.White.copy(alpha = 0.12f),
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
                sweepAngle = (frac * 360f).coerceAtLeast(28f),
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
    overLimit: Boolean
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
                    .background(if (overLimit) NothingColors.Red else NothingColors.White)
            )
        }
    }
}

package com.brainguard.app.ui.screens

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
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.data.StreakDayStatus
import com.brainguard.app.data.StreakSnapshot
import com.brainguard.app.ui.components.CircularStatRing
import com.brainguard.app.ui.components.FlameGlyph
import com.brainguard.app.ui.components.NothingCard
import com.brainguard.app.ui.components.NothingKicker
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.BrainColors
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun StreakScreen(
    snapshot: StreakSnapshot,
    dailyLimit: Int,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val backInteraction = remember { MutableInteractionSource() }

    val today = LocalDate.now()
    val yearMonth = YearMonth.from(today)
    val monthTitle = yearMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault()).uppercase()
    val firstDay = yearMonth.atDay(1)
    val startOffset = firstDay.dayOfWeek.value - 1
    val daysInMonth = yearMonth.lengthOfMonth()

    val saverWord = if (snapshot.freezesLeft == 1) "streak saver" else "streak savers"

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(NothingColors.Black)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        // Minimal pure black header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 18.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .align(Alignment.CenterStart)
                    .expressivePressScale(backInteraction, 0.92f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = backInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            performCrispHaptic(context)
                            onBack()
                        }
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = NothingColors.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = "Streak",
                fontFamily = NothingFonts.Heading,
                color = NothingColors.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Normal,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        CircularStatRing(
            progress = 1f,
            ringBrush = BrainColors.StreakRingBrush,
            size = 196.dp,
            strokeWidth = 6.dp
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FlameGlyph(size = 30.dp)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${snapshot.currentStreak}",
                    fontFamily = NothingFonts.DotMatrix,
                    color = NothingColors.White,
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "DAY STREAK",
                    fontFamily = NothingFonts.Mono,
                    color = NothingColors.GreyDim,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = if (snapshot.todayQualifies) {
                "Stay under $dailyLimit to reach day ${snapshot.currentStreak + 1}"
            } else {
                "Daily limit of $dailyLimit hit today"
            },
            fontFamily = NothingFonts.Mono,
            color = if (snapshot.todayQualifies) NothingColors.GreyDim else NothingColors.Red,
            fontSize = 11.5.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(20.dp))

        // Monthly calendar card on pure dark hairline
        NothingCard(
            containerColor = NothingColors.Surface1,
            borderColor = NothingColors.Hairline,
            contentPadding = 16.dp
        ) {
            NothingKicker(
                text = monthTitle,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
            )

            val totalCells = startOffset + daysInMonth
            val rows = (totalCells + 6) / 7
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (c in 0 until 7) {
                        val cellIndex = r * 7 + c
                        val dayNum = cellIndex - startOffset + 1
                        if (dayNum in 1..daysInMonth) {
                            val date = yearMonth.atDay(dayNum)
                            val status = snapshot.dayStatuses[date] ?: StreakDayStatus.NONE
                            val isToday = date == today
                            CalendarDayCell(
                                dayNum = dayNum,
                                status = status,
                                isToday = isToday,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Monthly 2 Streak Savers & Best split card
        NothingCard(
            containerColor = NothingColors.Surface1,
            borderColor = NothingColors.Hairline,
            contentPadding = 16.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(NothingColors.Surface2)
                            .border(1.dp, NothingColors.Hairline, CircleShape)
                    ) {
                        FlameGlyph(frozen = true, size = 22.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "${snapshot.freezesLeft} $saverWord remaining",
                            fontFamily = NothingFonts.Sans,
                            color = NothingColors.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = "2 / month · Refills 1st",
                            fontFamily = NothingFonts.Mono,
                            color = NothingColors.TextDim,
                            fontSize = 10.sp,
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "BEST",
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.TextDim,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = "${snapshot.bestStreak}D",
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Broke it? A day at ${snapshot.winBackTargetCount} or under within 3 days wins it back.",
            fontFamily = NothingFonts.Mono,
            color = NothingColors.TextDim,
            fontSize = 10.5.sp,
            textAlign = TextAlign.Center,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(
            Modifier
                .navigationBarsPadding()
                .height(36.dp)
        )
    }
}

@Composable
private fun CalendarDayCell(
    dayNum: Int,
    status: StreakDayStatus,
    isToday: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(18.dp)) {
            when (status) {
                StreakDayStatus.HIT -> Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(NothingColors.Red)
                )
                StreakDayStatus.FROZEN -> Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(NothingColors.Yellow)
                )
                else -> Spacer(Modifier.size(6.dp))
            }
        }
        Spacer(Modifier.height(2.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(26.dp)
                .let { m ->
                    if (isToday) {
                        m.clip(CircleShape)
                            .background(NothingColors.Surface2)
                            .border(1.5.dp, NothingColors.White, CircleShape)
                    } else m
                }
        ) {
            Text(
                text = "$dayNum",
                fontFamily = NothingFonts.Sans,
                color = if (isToday) NothingColors.White else NothingColors.TextDim,
                fontSize = 12.sp,
                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
            )
        }
    }
}

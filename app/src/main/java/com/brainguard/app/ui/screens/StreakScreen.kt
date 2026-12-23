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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.data.StreakDayStatus
import com.brainguard.app.data.StreakSnapshot
import com.brainguard.app.ui.components.AnimatedReelCount
import com.brainguard.app.ui.components.CircularStatRing
import com.brainguard.app.ui.components.DarkCard
import com.brainguard.app.ui.components.FlameGlyph
import com.brainguard.app.ui.components.SectionHeading
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.rememberHeroBlobShape
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.BrainColors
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
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val isDefaultWarm = scheme.primary == BrainColors.CreamTop
    val cookieShape = rememberHeroBlobShape(softBurst = false)
    val backInteraction = remember { MutableInteractionSource() }

    val today = LocalDate.now()
    val yearMonth = YearMonth.from(today)
    val monthTitle = yearMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
    val firstDay = yearMonth.atDay(1)
    // Monday-based column offset (0..6)
    val startOffset = firstDay.dayOfWeek.value - 1
    val daysInMonth = yearMonth.lengthOfMonth()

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
        // Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 18.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.CenterStart)
                    .expressivePressScale(backInteraction, 0.90f)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh)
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
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Back",
                    tint = scheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "Streak",
                color = scheme.onSurface,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Large coral-orange-to-red gradient ring with odometer streak count
        CircularStatRing(
            progress = 1f,
            ringBrush = BrainColors.StreakRingBrush,
            size = 200.dp,
            strokeWidth = 9.dp
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FlameGlyph(size = 34.dp)
                Spacer(Modifier.height(2.dp))
                AnimatedReelCount(
                    count = snapshot.currentStreak,
                    color = scheme.onSurface,
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "day streak",
                    color = scheme.onSurfaceVariant,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Stay under $dailyLimit to reach day ${snapshot.currentStreak + 1}",
            color = scheme.onSurfaceVariant,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(22.dp))

        // Monthly flame calendar card
        DarkCard(cornerRadius = 28.dp, containerColor = scheme.surfaceContainerLow) {
            Column(modifier = Modifier.padding(18.dp)) {
                SectionHeading(
                    text = monthTitle,
                    modifier = Modifier.padding(start = 2.dp, bottom = 12.dp)
                )

                val totalCells = startOffset + daysInMonth
                val rows = (totalCells + 6) / 7
                for (r in 0 until rows) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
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
        }

        Spacer(Modifier.height(14.dp))

        // Freezes & Best split card with Cookie9Sided M3E accent badges
        DarkCard(cornerRadius = 26.dp, containerColor = scheme.surfaceContainerLow) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(cookieShape)
                            .background(scheme.surfaceContainerHigh)
                    ) {
                        FlameGlyph(frozen = true, size = 24.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "${snapshot.freezesLeft} freezes left",
                            color = scheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Refills every Monday",
                            color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Best",
                            color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                        Text(
                            text = "${snapshot.bestStreak} days",
                            color = scheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(cookieShape)
                            .background(scheme.primaryContainer)
                    ) {
                        FlameGlyph(frozen = false, size = 22.dp)
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = "Broke it? A day at ${snapshot.winBackTargetCount} or under within 3 days wins it back.",
            color = scheme.onSurfaceVariant.copy(alpha = 0.75f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(
            Modifier
                .navigationBarsPadding()
                .height(28.dp)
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
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(22.dp)) {
            when (status) {
                StreakDayStatus.HIT -> FlameGlyph(frozen = false, size = 19.dp)
                StreakDayStatus.FROZEN -> FlameGlyph(frozen = true, size = 19.dp)
                else -> Spacer(Modifier.size(19.dp))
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
                            .background(scheme.surfaceContainerHigh)
                            .border(1.5.dp, scheme.primary, CircleShape)
                    } else m
                }
        ) {
            Text(
                text = "$dayNum",
                color = if (isToday) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.65f),
                fontSize = 12.sp,
                fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Medium,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
            )
        }
    }
}

package com.brainguard.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.data.GuardSettings
import com.brainguard.app.ui.components.NothingButtonStyle
import com.brainguard.app.ui.components.NothingPillButton
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/**
 * Full-screen Nothing OS vertical scroll wheel for Daily Cap.
 * Enforces:
 * - Only changeable once every 7 days (with a clear bottom notice showing the next unlock date).
 * - While Nap Mode is active, users can only LOWER their cap (never raise it).
 */
@Composable
fun DailyLimitSheet(
    currentLimit: Int,
    lastChangedMillis: Long,
    strictModeActive: Boolean,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dismissInteraction = remember { MutableInteractionSource() }
    val nowMillis = remember(currentLimit, lastChangedMillis) { System.currentTimeMillis() }
    val nextAllowedMillis = if (lastChangedMillis <= 0L) 0L
    else lastChangedMillis + GuardSettings.DAILY_LIMIT_COOLDOWN_MILLIS
    val weeklyLocked = lastChangedMillis > 0L && nowMillis < nextAllowedMillis

    val nextAllowedDateText = remember(nextAllowedMillis) {
        if (nextAllowedMillis <= 0L) ""
        else {
            val fmt = DateTimeFormatter.ofPattern("EEE, MMM d")
            Instant.ofEpochMilli(nextAllowedMillis)
                .atZone(ZoneId.systemDefault())
                .format(fmt)
        }
    }

    val remainingLabel = remember(nextAllowedMillis, nowMillis) {
        if (nextAllowedMillis <= nowMillis) ""
        else {
            val diffMillis = nextAllowedMillis - nowMillis
            val days = diffMillis / (24L * 60L * 60L * 1000L)
            val hours = (diffMillis / (60L * 60L * 1000L)) % 24L
            when {
                days >= 2L -> "in $days days"
                days == 1L -> "in 1 day"
                hours >= 1L -> "in ${hours}h"
                else -> "soon"
            }
        }
    }

    val values = remember(currentLimit, strictModeActive, weeklyLocked) {
        val base = (5..200 step 5).toList()
        when {
            weeklyLocked -> listOf(currentLimit)
            strictModeActive -> base.filter { it <= currentLimit }.ifEmpty { listOf(currentLimit) }
            else -> base
        }
    }
    val initialIndex = remember(currentLimit, values) {
        val closest = values.minByOrNull { abs(it - currentLimit) } ?: values.last()
        values.indexOf(closest).coerceAtLeast(0)
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val fling = rememberSnapFlingBehavior(lazyListState = listState)

    val selectedIndex by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            layout.visibleItemsInfo.minByOrNull { abs((it.offset + it.size / 2) - center) }?.index ?: initialIndex
        }
    }

    LaunchedEffect(values) {
        listState.scrollToItem(initialIndex)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(NothingColors.Black)
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Spacer(Modifier.height(38.dp))
        Text(
            text = "Daily cap",
            fontFamily = NothingFonts.Heading,
            color = NothingColors.White,
            fontSize = 34.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (weeklyLocked) "Locked until $nextAllowedDateText." else "Starts today · Once per week.",
            fontFamily = NothingFonts.Mono,
            color = if (weeklyLocked) NothingColors.Red else NothingColors.TextDim,
            fontSize = 11.sp,
            letterSpacing = 0.8.sp
        )

        if (strictModeActive && !weeklyLocked) {
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.Yellow.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Lock, null, tint = NothingColors.Yellow, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Nap Mode on — you can lower your cap, not raise it above $currentLimit.",
                    fontFamily = NothingFonts.Sans,
                    color = NothingColors.White,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.weight(1f))

        if (weeklyLocked) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.HairlineStrong, RoundedCornerShape(28.dp))
                    .padding(vertical = 40.dp, horizontal = 20.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Locked",
                    tint = NothingColors.Red,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "$currentLimit",
                    fontFamily = NothingFonts.DotMatrix,
                    fontSize = 58.sp,
                    lineHeight = 58.sp,
                    fontWeight = FontWeight.Medium,
                    color = NothingColors.White
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "REELS / DAY",
                    fontFamily = NothingFonts.Mono,
                    fontSize = 11.sp,
                    letterSpacing = 1.6.sp,
                    color = NothingColors.TextDim
                )
            }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(NothingColors.Surface1)
                        .border(1.dp, NothingColors.HairlineStrong, RoundedCornerShape(22.dp))
                )

                LazyColumn(
                    state = listState,
                    flingBehavior = fling,
                    contentPadding = PaddingValues(vertical = 111.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = values,
                        key = { _, value -> value },
                        contentType = { _, _ -> "limit_value" }
                    ) { idx, value ->
                        val distance = abs(idx - selectedIndex)
                        val isSelected = distance == 0
                        val alpha = when (distance) {
                            0 -> 1f
                            1 -> 0.50f
                            2 -> 0.22f
                            else -> 0.08f
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .alpha(alpha)
                        ) {
                            Text(
                                text = "$value",
                                fontFamily = NothingFonts.DotMatrix,
                                color = NothingColors.White,
                                fontSize = if (isSelected) 40.sp else 28.sp,
                                fontWeight = FontWeight.Medium
                            )
                            if (isSelected) {
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = "REELS / DAY",
                                    fontFamily = NothingFonts.Mono,
                                    color = NothingColors.GreyDim,
                                    fontSize = 11.5.sp,
                                    letterSpacing = 1.2.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1.2f))

        NothingPillButton(
            text = if (weeklyLocked) "Locked for now" else "Save",
            enabled = !weeklyLocked,
            style = if (weeklyLocked) NothingButtonStyle.GHOST_HAIRLINE else NothingButtonStyle.PRIMARY_INVERTED,
            height = 52.dp,
            onClick = { onSave(values.getOrElse(selectedIndex) { currentLimit }) },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))

        Text(
            text = if (weeklyLocked) "Close" else "Not now",
            fontFamily = NothingFonts.Mono,
            color = NothingColors.GreyDim,
            fontSize = 12.sp,
            letterSpacing = 1.0.sp,
            modifier = Modifier
                .expressivePressScale(dismissInteraction, 0.92f)
                .clip(CircleShape)
                .clickable(
                    interactionSource = dismissInteraction,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context)
                        onDismiss()
                    }
                )
                .padding(horizontal = 24.dp, vertical = 10.dp)
        )

        Spacer(Modifier.height(12.dp))

        // Persistent bottom notice explaining the once-per-week rule
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(NothingColors.Surface1)
                .border(
                    width = 1.dp,
                    color = if (weeklyLocked) NothingColors.Red.copy(alpha = 0.45f) else NothingColors.Hairline,
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = if (weeklyLocked) NothingColors.Red else NothingColors.TextDim,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (weeklyLocked) {
                    "You can change the daily cap once per week. Next change available $nextAllowedDateText ($remainingLabel)."
                } else {
                    "You can change the daily cap once per week from when you save a new limit."
                },
                fontFamily = NothingFonts.Mono,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                color = if (weeklyLocked) NothingColors.Red else NothingColors.TextDim,
                textAlign = TextAlign.Center
            )
        }

        Spacer(
            Modifier
                .navigationBarsPadding()
                .height(8.dp)
        )
    }
}

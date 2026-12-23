package com.brainguard.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.ui.components.Cream3DButton
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.BrainColors
import kotlin.math.abs

/**
 * Full-screen vertical scroll wheel matching BrainPal's Daily Limit picker with M3E tonal styling.
 * While Strict Mode is active, users can only LOWER their limit (never raise it to cheat).
 */
@Composable
fun DailyLimitSheet(
    currentLimit: Int,
    strictModeActive: Boolean,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val dismissInteraction = remember { MutableInteractionSource() }

    val values = remember(currentLimit, strictModeActive) {
        val base = (5..200 step 5).toList()
        if (strictModeActive) {
            base.filter { it <= currentLimit }.ifEmpty { listOf(currentLimit) }
        } else {
            base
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
            .background(scheme.background)
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Spacer(Modifier.height(42.dp))
        Text(
            text = "Daily limit",
            color = scheme.onSurface,
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Starts today.",
            color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
            fontSize = 15.sp
        )

        if (strictModeActive) {
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(BrainColors.WarningOrange.copy(alpha = 0.14f))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Lock, null, tint = BrainColors.WarningOrange, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Monk Mode on — you can lower your limit, not raise it above $currentLimit.",
                    color = scheme.primary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.weight(1f))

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
                    .clip(RoundedCornerShape(24.dp))
                    .background(scheme.surfaceContainerHigh)
            )

            LazyColumn(
                state = listState,
                flingBehavior = fling,
                contentPadding = PaddingValues(vertical = 111.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(values) { idx, value ->
                    val distance = abs(idx - selectedIndex)
                    val isSelected = distance == 0
                    val alpha = when (distance) {
                        0 -> 1f
                        1 -> 0.55f
                        2 -> 0.25f
                        else -> 0.1f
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
                            color = if (isSelected) scheme.primary else scheme.onSurface,
                            fontSize = if (isSelected) 38.sp else 28.sp,
                            fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum")
                        )
                        if (isSelected) {
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "reels a day",
                                color = scheme.onSurfaceVariant,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1.2f))

        Cream3DButton(
            text = "Save",
            onClick = { onSave(values.getOrElse(selectedIndex) { currentLimit }) }
        )

        Spacer(Modifier.height(14.dp))

        Text(
            text = "Not now",
            color = scheme.onSurfaceVariant,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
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
                .padding(horizontal = 24.dp, vertical = 12.dp)
        )
        Spacer(
            Modifier
                .navigationBarsPadding()
                .height(12.dp)
        )
    }
}

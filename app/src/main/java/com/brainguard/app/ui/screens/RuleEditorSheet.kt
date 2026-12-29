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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.data.BlockRuleEntity
import com.brainguard.app.data.RuleScope
import com.brainguard.app.data.RuleType
import com.brainguard.app.ui.components.NothingButtonStyle
import com.brainguard.app.ui.components.NothingKicker
import com.brainguard.app.ui.components.NothingPillButton
import com.brainguard.app.ui.components.NothingSegmentedPill
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.ui.theme.NothingMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleEditorSheet(
    existingRule: BlockRuleEntity?,
    onSave: (BlockRuleEntity) -> Unit,
    onDelete: ((BlockRuleEntity) -> Unit)?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isEditingExistingReelCap = existingRule?.type == RuleType.REEL_CAP
    var label by remember { mutableStateOf(existingRule?.label ?: "Focus schedule") }
    var type by remember { mutableStateOf(existingRule?.type ?: RuleType.SCHEDULE) }
    var scope by remember { mutableStateOf(existingRule?.scope ?: RuleScope.REELS_ONLY) }
    var startMinute by remember { mutableIntStateOf(existingRule?.startMinute ?: 600) }
    var endMinute by remember { mutableIntStateOf(existingRule?.endMinute ?: 1080) }
    var daysMask by remember { mutableIntStateOf(existingRule?.daysMask ?: 127) }
    var reelLimit by remember { mutableIntStateOf(existingRule?.reelLimit ?: 15) }

    val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
    val typeOptions = remember { listOf(RuleType.SCHEDULE, RuleType.REEL_CAP) }
    val scopeOptions = remember { listOf(RuleScope.REELS_ONLY, RuleScope.FULL_APPS) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        containerColor = NothingColors.Surface1,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingRule == null) "New Rule" else "Edit Rule",
                    fontFamily = NothingFonts.Heading,
                    color = NothingColors.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Normal
                )
                if (existingRule != null && onDelete != null) {
                    val deleteInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .expressivePressScale(deleteInteraction, NothingMotion.PRESS_SCALE)
                            .clip(CircleShape)
                            .background(NothingColors.RedSubtle)
                            .border(1.dp, NothingColors.Red.copy(alpha = 0.45f), CircleShape)
                            .clickable(
                                interactionSource = deleteInteraction,
                                indication = null
                            ) {
                                performCrispHaptic(context, strong = true)
                                onDelete(existingRule)
                            }
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = NothingColors.Red,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Rule name", fontFamily = NothingFonts.Mono, fontSize = 11.sp) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NothingColors.White,
                    unfocusedBorderColor = NothingColors.Hairline,
                    focusedContainerColor = NothingColors.Black,
                    unfocusedContainerColor = NothingColors.Black,
                    focusedLabelColor = NothingColors.White,
                    unfocusedLabelColor = NothingColors.TextDim,
                    focusedTextColor = NothingColors.White,
                    unfocusedTextColor = NothingColors.White,
                    cursorColor = NothingColors.White
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (isEditingExistingReelCap) {
                Spacer(Modifier.height(16.dp))
                NothingKicker(text = "Rule type", modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
                NothingSegmentedPill(
                    options = listOf("Schedule", "Reel cap"),
                    selectedIndex = typeOptions.indexOf(type).coerceAtLeast(0),
                    onSelect = { type = typeOptions[it] }
                )
            }

            Spacer(Modifier.height(16.dp))
            NothingKicker(text = "What to block", modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
            NothingSegmentedPill(
                options = listOf("Reels & Shorts", "Reels + Apps"),
                selectedIndex = scopeOptions.indexOf(scope).coerceAtLeast(0),
                onSelect = { scope = scopeOptions[it] }
            )

            Spacer(Modifier.height(16.dp))

            val cardShape = RoundedCornerShape(18.dp)
            if (type == RuleType.REEL_CAP) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(NothingColors.Black)
                        .border(1.dp, NothingColors.Hairline, cardShape)
                ) {
                    StepperRowContent(
                        title = "Daily cap",
                        valueText = "$reelLimit reels",
                        onMinus = { reelLimit = (reelLimit - 5).coerceAtLeast(1) },
                        onPlus = { reelLimit = (reelLimit + 5).coerceAtMost(500) }
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(NothingColors.Black)
                        .border(1.dp, NothingColors.Hairline, cardShape)
                ) {
                    StepperRowContent(
                        title = "Start time",
                        valueText = formatMinute(startMinute),
                        onMinus = { startMinute = (startMinute - 30 + 1440) % 1440 },
                        onPlus = { startMinute = (startMinute + 30) % 1440 }
                    )
                    HorizontalDivider(thickness = 1.dp, color = NothingColors.Hairline)
                    StepperRowContent(
                        title = "End time",
                        valueText = formatMinute(endMinute),
                        onMinus = { endMinute = (endMinute - 30 + 1440) % 1440 },
                        onPlus = { endMinute = (endMinute + 30) % 1440 }
                    )
                }
                Spacer(Modifier.height(16.dp))
                NothingKicker(text = "Days", modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayLabels.forEachIndexed { idx, letter ->
                        val bit = 1 shl idx
                        val active = (daysMask and bit) != 0
                        val dayInteraction = remember(idx) { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .expressivePressScale(dayInteraction, 0.90f)
                                .clip(CircleShape)
                                .background(if (active) NothingColors.White else NothingColors.Black)
                                .border(
                                    1.dp,
                                    if (active) NothingColors.White else NothingColors.Hairline,
                                    CircleShape
                                )
                                .clickable(
                                    interactionSource = dayInteraction,
                                    indication = null
                                ) {
                                    performCrispHaptic(context)
                                    daysMask = if (active && daysMask != bit) daysMask and bit.inv()
                                    else daysMask or bit
                                }
                        ) {
                            Text(
                                text = letter,
                                fontFamily = NothingFonts.Mono,
                                color = if (active) NothingColors.Black else NothingColors.GreyDim,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            NothingPillButton(
                text = "Save rule",
                style = NothingButtonStyle.PRIMARY_INVERTED,
                height = 50.dp,
                strongHaptic = true,
                onClick = {
                    val saved = BlockRuleEntity(
                        id = existingRule?.id ?: 0L,
                        label = label.trim().ifEmpty { "Focus block" },
                        type = type,
                        scope = scope,
                        enabled = existingRule?.enabled ?: true,
                        startMinute = startMinute,
                        endMinute = endMinute,
                        daysMask = daysMask,
                        reelLimit = reelLimit
                    )
                    onSave(saved)
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun StepperRowContent(
    title: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    val context = LocalContext.current
    val minusInteraction = remember { MutableInteractionSource() }
    val plusInteraction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = title.uppercase(),
            fontFamily = NothingFonts.Mono,
            color = NothingColors.TextDim,
            fontSize = 10.5.sp,
            letterSpacing = 1.4.sp,
            modifier = Modifier.weight(1f)
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .expressivePressScale(minusInteraction, 0.90f)
                .clip(CircleShape)
                .background(NothingColors.Surface1)
                .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                .clickable(
                    interactionSource = minusInteraction,
                    indication = null,
                    onClick = { performCrispHaptic(context); onMinus() }
                )
        ) {
            Icon(Icons.Rounded.Remove, "Decrease", tint = NothingColors.White, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = valueText,
            fontFamily = NothingFonts.Sans,
            color = NothingColors.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
        )
        Spacer(Modifier.width(12.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .expressivePressScale(plusInteraction, 0.90f)
                .clip(CircleShape)
                .background(NothingColors.Surface1)
                .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                .clickable(
                    interactionSource = plusInteraction,
                    indication = null,
                    onClick = { performCrispHaptic(context); onPlus() }
                )
        ) {
            Icon(Icons.Rounded.Add, "Increase", tint = NothingColors.White, modifier = Modifier.size(16.dp))
        }
    }
}

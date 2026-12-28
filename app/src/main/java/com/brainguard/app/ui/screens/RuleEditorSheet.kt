package com.brainguard.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.data.BlockRuleEntity
import com.brainguard.app.data.RuleScope
import com.brainguard.app.data.RuleType
import com.brainguard.app.ui.components.ConnectedToggleGroup
import com.brainguard.app.ui.components.Cream3DButton
import com.brainguard.app.ui.components.ExpressiveSegmentedSurface
import com.brainguard.app.ui.components.SectionHeading
import com.brainguard.app.ui.components.SegmentPosition
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.BrainColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleEditorSheet(
    existingRule: BlockRuleEntity?,
    onSave: (BlockRuleEntity) -> Unit,
    onDelete: ((BlockRuleEntity) -> Unit)?,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingRule == null) "New Rule" else "Edit Rule",
                    color = scheme.onSurface,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                if (existingRule != null && onDelete != null) {
                    val deleteInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .expressivePressScale(deleteInteraction, 0.88f)
                            .clip(CircleShape)
                            .background(BrainColors.AlertRed.copy(alpha = 0.14f))
                            .clickable(
                                interactionSource = deleteInteraction,
                                indication = null
                            ) { performCrispHaptic(context, strong = true); onDelete(existingRule) }
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = BrainColors.AlertRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Rule name") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = scheme.primary,
                    unfocusedBorderColor = scheme.surfaceContainerHighest,
                    focusedContainerColor = scheme.surfaceContainerLow,
                    unfocusedContainerColor = scheme.surfaceContainerLow,
                    focusedTextColor = scheme.onSurface,
                    unfocusedTextColor = scheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (isEditingExistingReelCap) {
                Spacer(Modifier.height(16.dp))
                SectionHeading(text = "Rule type", modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                ConnectedToggleGroup(
                    options = listOf(RuleType.SCHEDULE, RuleType.REEL_CAP),
                    selected = type,
                    labelOf = { if (it == RuleType.SCHEDULE) "Schedule" else "Reel cap" },
                    onSelect = { type = it }
                )
            }

            Spacer(Modifier.height(16.dp))
            SectionHeading(text = "What to block", modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
            ConnectedToggleGroup(
                options = listOf(RuleScope.REELS_ONLY, RuleScope.FULL_APPS),
                selected = scope,
                labelOf = { if (it == RuleScope.REELS_ONLY) "Reels & Shorts" else "Reels + Apps" },
                onSelect = { scope = it }
            )

            Spacer(Modifier.height(16.dp))

            if (type == RuleType.REEL_CAP) {
                ExpressiveSegmentedSurface(
                    position = SegmentPosition.SINGLE,
                    containerColor = scheme.surfaceContainerLow
                ) {
                    StepperRowContent(
                        title = "Daily cap",
                        valueText = "$reelLimit reels",
                        onMinus = { reelLimit = (reelLimit - 5).coerceAtLeast(1) },
                        onPlus = { reelLimit = (reelLimit + 5).coerceAtMost(500) }
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
                    ExpressiveSegmentedSurface(
                        position = SegmentPosition.FIRST,
                        containerColor = scheme.surfaceContainerLow
                    ) {
                        StepperRowContent(
                            title = "Start time",
                            valueText = formatMinute(startMinute),
                            onMinus = { startMinute = (startMinute - 30 + 1440) % 1440 },
                            onPlus = { startMinute = (startMinute + 30) % 1440 }
                        )
                    }
                    ExpressiveSegmentedSurface(
                        position = SegmentPosition.LAST,
                        containerColor = scheme.surfaceContainerLow
                    ) {
                        StepperRowContent(
                            title = "End time",
                            valueText = formatMinute(endMinute),
                            onMinus = { endMinute = (endMinute - 30 + 1440) % 1440 },
                            onPlus = { endMinute = (endMinute + 30) % 1440 }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                SectionHeading(text = "Days", modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayLabels.forEachIndexed { idx, letter ->
                        val bit = 1 shl idx
                        val active = (daysMask and bit) != 0
                        val dayInteraction = remember { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .expressivePressScale(dayInteraction, 0.88f)
                                .clip(CircleShape)
                                .background(if (active) scheme.primary else scheme.surfaceContainerHigh)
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
                                color = if (active) scheme.onPrimary else scheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            Cream3DButton(
                text = "Save rule",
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
                }
            )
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
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val minusInteraction = remember { MutableInteractionSource() }
    val plusInteraction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(title, color = scheme.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .expressivePressScale(minusInteraction, 0.88f)
                .clip(CircleShape)
                .background(scheme.surfaceContainerHigh)
                .clickable(interactionSource = minusInteraction, indication = null, onClick = { performCrispHaptic(context); onMinus() })
        ) { Icon(Icons.Rounded.Remove, "Decrease", tint = scheme.primary, modifier = Modifier.size(18.dp)) }
        Spacer(Modifier.width(12.dp))
        Text(
            valueText,
            color = scheme.primary,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
        )
        Spacer(Modifier.width(12.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .expressivePressScale(plusInteraction, 0.88f)
                .clip(CircleShape)
                .background(scheme.surfaceContainerHigh)
                .clickable(interactionSource = plusInteraction, indication = null, onClick = { performCrispHaptic(context); onPlus() })
        ) { Icon(Icons.Rounded.Add, "Increase", tint = scheme.primary, modifier = Modifier.size(18.dp)) }
    }
}

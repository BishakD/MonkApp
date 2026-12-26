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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.R
import com.brainguard.app.data.AppBucket
import com.brainguard.app.data.BlockRuleEntity
import com.brainguard.app.data.BlockedAppEntity
import com.brainguard.app.data.GuardSettings
import com.brainguard.app.data.RuleScope
import com.brainguard.app.data.RuleType
import com.brainguard.app.service.BlockEvaluator
import com.brainguard.app.ui.components.BrainMascot
import com.brainguard.app.ui.components.Cream3DButton
import com.brainguard.app.ui.components.DarkCard
import com.brainguard.app.ui.components.ExpandingPillGroup
import com.brainguard.app.ui.components.ExpressiveSegmentedSurface
import com.brainguard.app.ui.components.SectionHeading
import com.brainguard.app.ui.components.SegmentPosition
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.BrainColors
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlocksScreen(
    settings: GuardSettings,
    rules: List<BlockRuleEntity>,
    strictApps: List<BlockedAppEntity>,
    sleepApps: List<BlockedAppEntity>,
    todayReels: Int,
    onToggleRule: (BlockRuleEntity, Boolean) -> Unit,
    onEditRule: (BlockRuleEntity) -> Unit,
    onAddRule: () -> Unit,
    onToggleSleepWindow: (Boolean) -> Unit,
    onUpdateSleepWindow: (startMin: Int, endMin: Int, blockReels: Boolean) -> Unit,
    onToggleStrictBlockReels: (Boolean) -> Unit,
    onOpenAppPicker: (AppBucket) -> Unit,
    onStartStrictLock: (durationMinutes: Int, blockReels: Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val isDefaultWarm = scheme.primary == BrainColors.CreamTop
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    var showStrictInfoSheet by remember { mutableStateOf(false) }
    var showStrictDurationSheet by remember { mutableStateOf(false) }
    var showSleepEditorSheet by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(settings.strictLockUntilMillis, settings.reelsLockUntilMillis, settings.sleepWindowEnabled) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            if (!settings.isStrictLockActive(nowMillis) &&
                !settings.isReelsLockActive(nowMillis) &&
                !settings.sleepWindowEnabled
            ) {
                break
            }
            delay(1000L)
        }
    }

    val strictActive = settings.isStrictLockActive(nowMillis)
    val reelsLockActive = settings.isReelsLockActive(nowMillis)
    val strictRemaining = (settings.strictLockUntilMillis - nowMillis).coerceAtLeast(0L)
    val reelsRemaining = (settings.reelsLockUntilMillis - nowMillis).coerceAtLeast(0L)
    val sleepActiveNow = BlockEvaluator.isSleepWindowActive(settings)
    val capHitNow = rules.any { it.enabled && it.type == RuleType.REEL_CAP && todayReels >= it.reelLimit }
    val anyBlockedNow = strictActive || reelsLockActive || sleepActiveNow || capHitNow

    val statusHeadline = when {
        strictActive -> BlockEvaluator.formatUnlockCountdown(strictRemaining)
        reelsLockActive -> BlockEvaluator.formatUnlockCountdown(reelsRemaining)
        sleepActiveNow -> "Sleep Window"
        capHitNow -> "Daily limit hit"
        else -> "Open"
    }
    val statusSubcopy = when {
        strictActive -> BlockEvaluator.formatStudyMotivation(strictRemaining)
        reelsLockActive -> "Reels quick lock active"
        sleepActiveNow -> "Unlocks at ${formatMinute(settings.sleepWindowEndMinute)}"
        capHitNow -> "Reminder only — reels stay open"
        else -> "Everything is unlocked right now"
    }

    val addRuleInteraction = remember { MutableInteractionSource() }
    val sleepAppsInteraction = remember { MutableInteractionSource() }
    val strictAppsInteraction = remember { MutableInteractionSource() }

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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Blocks",
                color = scheme.onSurface,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(com.brainguard.app.ui.theme.NothingColors.Surface1)
                    .border(1.dp, com.brainguard.app.ui.theme.NothingColors.Hairline, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (strictActive || reelsLockActive) "LOCKED" else "OPEN",
                    fontFamily = com.brainguard.app.ui.theme.NothingFonts.Mono,
                    color = if (strictActive || reelsLockActive) com.brainguard.app.ui.theme.NothingColors.Red else com.brainguard.app.ui.theme.NothingColors.GreyDim,
                    fontSize = 10.sp,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 1. Monk Mode moved directly to the VERY TOP for instant access (no Monk hero above!)
        SectionHeading(
            text = "Monk Mode",
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, bottom = 10.dp)
        )

        DarkCard(cornerRadius = 26.dp, containerColor = com.brainguard.app.ui.theme.NothingColors.Surface1) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                if (strictActive) com.brainguard.app.ui.theme.NothingColors.RedSubtle
                                else com.brainguard.app.ui.theme.NothingColors.Surface2
                            )
                            .border(
                                1.dp,
                                if (strictActive) com.brainguard.app.ui.theme.NothingColors.Red.copy(alpha = 0.5f)
                                else com.brainguard.app.ui.theme.NothingColors.Hairline,
                                CircleShape
                            )
                    ) {
                        Icon(
                            Icons.Rounded.Shield,
                            null,
                            tint = if (strictActive) com.brainguard.app.ui.theme.NothingColors.Red else com.brainguard.app.ui.theme.NothingColors.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Monk Mode",
                                color = scheme.onSurface,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "Monk Mode info",
                                tint = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { performCrispHaptic(context); showStrictInfoSheet = true }
                            )
                        }
                        Text(
                            text = if (strictActive) {
                                "Unlocks ${formatUnlockTimestamp(settings.strictLockUntilMillis)}"
                            } else {
                                "Timed lock · 15 min to 2 days · No ending early"
                            },
                            color = if (strictActive) com.brainguard.app.ui.theme.NothingColors.Red else scheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(com.brainguard.app.ui.theme.NothingColors.Black)
                        .border(1.dp, com.brainguard.app.ui.theme.NothingColors.Hairline, RoundedCornerShape(18.dp))
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Text(
                        text = if (strictApps.isEmpty()) {
                            "No apps selected yet"
                        } else {
                            val names = strictApps.take(2).joinToString(", ") { it.appLabel }
                            if (strictApps.size > 2) "$names +${strictApps.size - 2} more" else names
                        },
                        color = scheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .expressivePressScale(strictAppsInteraction, 0.93f)
                            .clip(CircleShape)
                            .background(if (strictActive) com.brainguard.app.ui.theme.NothingColors.Surface2 else com.brainguard.app.ui.theme.NothingColors.White)
                            .clickable(
                                interactionSource = strictAppsInteraction,
                                indication = null,
                                onClick = {
                                    performCrispHaptic(context)
                                    onOpenAppPicker(AppBucket.STRICT_MODE)
                                }
                            )
                            .padding(horizontal = 13.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            if (strictActive) Icons.Rounded.Add else Icons.Rounded.Apps,
                            null,
                            tint = if (strictActive) com.brainguard.app.ui.theme.NothingColors.White else com.brainguard.app.ui.theme.NothingColors.Black,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (strictActive) "Add apps (${strictApps.size})" else "Monk apps (${strictApps.size})",
                            color = if (strictActive) com.brainguard.app.ui.theme.NothingColors.White else com.brainguard.app.ui.theme.NothingColors.Black,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = "Also block Reels & Shorts",
                        color = scheme.onSurfaceVariant,
                        fontSize = 13.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveSwitch(
                        checked = settings.strictLockBlockReels,
                        onCheckedChange = { checked ->
                            if (!(strictActive && settings.strictLockBlockReels && !checked)) {
                                onToggleStrictBlockReels(checked)
                            }
                        },
                        enabled = !(strictActive && settings.strictLockBlockReels),
                        checkedTrackColor = com.brainguard.app.ui.theme.NothingColors.White,
                        checkedThumbColor = com.brainguard.app.ui.theme.NothingColors.Black
                    )
                }

                if (strictActive) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(com.brainguard.app.ui.theme.NothingColors.RedSubtle)
                            .border(1.dp, com.brainguard.app.ui.theme.NothingColors.Red.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    ) {
                        Text(
                            text = "${BlockEvaluator.formatUnlockCountdown(strictRemaining)} — ${BlockEvaluator.formatStudyMotivation(strictRemaining)}",
                            color = com.brainguard.app.ui.theme.NothingColors.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Cream3DButton(
                    text = if (strictActive) {
                        "Locked · ${BlockEvaluator.formatUnlockCountdown(strictRemaining)}"
                    } else {
                        "Start Monk Mode"
                    },
                    leadingIcon = Icons.Rounded.Lock,
                    enabled = !strictActive,
                    strongHaptic = true,
                    onClick = { showStrictDurationSheet = true }
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // 2. Rules Section
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeading(text = "Rules")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .expressivePressScale(addRuleInteraction, 0.92f)
                    .clip(CircleShape)
                    .background(com.brainguard.app.ui.theme.NothingColors.Surface2)
                    .border(1.dp, com.brainguard.app.ui.theme.NothingColors.Hairline, CircleShape)
                    .clickable(
                        interactionSource = addRuleInteraction,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context)
                            onAddRule()
                        }
                    )
                    .padding(horizontal = 13.dp, vertical = 7.dp)
            ) {
                Icon(Icons.Rounded.Add, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add rule", color = scheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
            rules.forEachIndexed { idx, rule ->
                val ruleLocked = strictActive && rule.enabled
                RuleCardRow(
                    rule = rule,
                    position = SegmentPosition.of(rules.size, idx),
                    lockedByStrict = ruleLocked,
                    onClick = { onEditRule(rule) },
                    onToggle = { enabled -> onToggleRule(rule, enabled) }
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // 3. Sleep Window Card (separate nightly app bucket)
        SectionHeading(
            text = "Nightly cutoff",
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, bottom = 10.dp)
        )

        DarkCard(cornerRadius = 26.dp, containerColor = com.brainguard.app.ui.theme.NothingColors.Surface1) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(com.brainguard.app.ui.theme.NothingColors.Surface2)
                            .border(1.dp, com.brainguard.app.ui.theme.NothingColors.Hairline, CircleShape)
                    ) {
                        Icon(
                            Icons.Rounded.Bedtime,
                            null,
                            tint = com.brainguard.app.ui.theme.NothingColors.Yellow,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { performCrispHaptic(context); showSleepEditorSheet = true }
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = "Sleep Window",
                            color = scheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${formatMinuteWindow(settings.sleepWindowStartMinute, settings.sleepWindowEndMinute)} · Every night",
                            color = if (sleepActiveNow) com.brainguard.app.ui.theme.NothingColors.Yellow else scheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                    ExpressiveSwitch(
                        checked = settings.sleepWindowEnabled,
                        onCheckedChange = onToggleSleepWindow,
                        checkedTrackColor = com.brainguard.app.ui.theme.NothingColors.White,
                        checkedThumbColor = com.brainguard.app.ui.theme.NothingColors.Black
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(com.brainguard.app.ui.theme.NothingColors.Black)
                        .border(1.dp, com.brainguard.app.ui.theme.NothingColors.Hairline, RoundedCornerShape(18.dp))
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Text(
                        text = buildString {
                            if (sleepApps.isEmpty()) {
                                append(if (settings.sleepWindowBlockReels) "Reels & Shorts only" else "No apps selected yet")
                            } else {
                                val names = sleepApps.take(2).joinToString(", ") { it.appLabel }
                                append(names)
                                if (sleepApps.size > 2) append(" +${sleepApps.size - 2} more")
                                if (settings.sleepWindowBlockReels) append(" · Reels")
                            }
                        },
                        color = scheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .expressivePressScale(sleepAppsInteraction, 0.93f)
                            .clip(CircleShape)
                            .background(com.brainguard.app.ui.theme.NothingColors.Surface2)
                            .clickable(
                                interactionSource = sleepAppsInteraction,
                                indication = null,
                                onClick = {
                                    performCrispHaptic(context)
                                    onOpenAppPicker(AppBucket.SLEEP_WINDOW)
                                }
                            )
                            .padding(horizontal = 13.dp, vertical = 9.dp)
                    ) {
                        Icon(Icons.Rounded.Apps, null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Sleep apps (${sleepApps.size})",
                            color = scheme.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(
            Modifier
                .navigationBarsPadding()
                .height(104.dp)
        )
    }

    // Strict Mode Info Sheet
    if (showStrictInfoSheet) {
        ModalBottomSheet(
            onDismissRequest = { showStrictInfoSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = sheetShape,
            containerColor = scheme.surfaceContainer,
            dragHandle = null
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .align(Alignment.CenterStart)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHigh)
                            .clickable { performCrispHaptic(context); showStrictInfoSheet = false }
                    ) {
                        Icon(Icons.Rounded.Close, "Close", tint = scheme.onSurface, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = "Monk Mode",
                        color = scheme.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                Spacer(Modifier.height(18.dp))
                BrainMascot(
                    drawableRes = R.drawable.brain_strict,
                    size = 148.dp,
                    showShadow = false
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "No ending early",
                    color = scheme.onSurface,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Pick a timer from 15 minutes up to 2 days. Until it runs out, you can't uncheck locked apps, raise your daily limit, turn off tracking, or uninstall Monk App from Settings.",
                    color = scheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))
                Cream3DButton(
                    text = "Got it",
                    onClick = { showStrictInfoSheet = false }
                )
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    // Timed Strict Mode Duration Picker Sheet — Pixel ExpandingPillGroup (15 min to 2 days)
    if (showStrictDurationSheet) {
        var includeReels by remember { mutableStateOf(settings.strictLockBlockReels) }
        var selectedMinutes by remember { mutableIntStateOf(60) }
        val presets = listOf(
            15 to "15 min",
            30 to "30 min",
            60 to "1 hour",
            120 to "2 hours",
            240 to "4 hours",
            480 to "8 hours",
            720 to "12 hours",
            1440 to "1 day",
            2880 to "2 days"
        )
        ModalBottomSheet(
            onDismissRequest = { showStrictDurationSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = sheetShape,
            containerColor = scheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Start Monk Mode",
                    color = scheme.onSurface,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = buildString {
                        append("Blocks ${strictApps.size} selected app${if (strictApps.size == 1) "" else "s"}")
                        if (includeReels) append(" + Reels & Shorts")
                        append(". You cannot cancel early.")
                    },
                    color = scheme.onSurfaceVariant,
                    fontSize = 13.sp
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(scheme.surfaceContainerLow)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Also block Reels & Shorts",
                        color = scheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveSwitch(
                        checked = includeReels,
                        onCheckedChange = { includeReels = it },
                        checkedTrackColor = BrainColors.WarningOrange,
                        checkedThumbColor = BrainColors.EspressoInk
                    )
                }

                Spacer(Modifier.height(16.dp))

                presets.chunked(3).forEach { row ->
                    ExpandingPillGroup(
                        options = row.map { it.first },
                        selected = selectedMinutes,
                        labelOf = { mins -> row.first { it.first == mins }.second },
                        onSelect = { selectedMinutes = it }
                    )
                    Spacer(Modifier.height(10.dp))
                }

                Spacer(Modifier.height(8.dp))

                val canStart = strictApps.isNotEmpty() || includeReels
                if (!canStart) {
                    Text(
                        text = "Pick at least one app or keep Reels blocking on.",
                        color = BrainColors.WarningOrange,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                val selectedLabel = presets.firstOrNull { it.first == selectedMinutes }?.second ?: "${selectedMinutes} min"
                Cream3DButton(
                    text = "Lock for $selectedLabel",
                    leadingIcon = Icons.Rounded.Lock,
                    enabled = canStart,
                    strongHaptic = true,
                    onClick = {
                        showStrictDurationSheet = false
                        onStartStrictLock(selectedMinutes, includeReels)
                    }
                )
            }
        }
    }

    // Sleep Window Time Editor Sheet
    if (showSleepEditorSheet) {
        var startMin by remember { mutableIntStateOf(settings.sleepWindowStartMinute) }
        var endMin by remember { mutableIntStateOf(settings.sleepWindowEndMinute) }
        var blockReels by remember { mutableStateOf(settings.sleepWindowBlockReels) }

        ModalBottomSheet(
            onDismissRequest = { showSleepEditorSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = sheetShape,
            containerColor = scheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Sleep Window",
                    color = scheme.onSurface,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Runs every night and blocks your Sleep apps.",
                    color = scheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
                    ExpressiveSegmentedSurface(
                        position = SegmentPosition.FIRST,
                        containerColor = scheme.surfaceContainerLow
                    ) {
                        SleepTimeStepper(
                            title = "Bedtime start",
                            valueText = formatMinute(startMin),
                            onMinus = { startMin = (startMin - 30 + 1440) % 1440 },
                            onPlus = { startMin = (startMin + 30) % 1440 }
                        )
                    }
                    ExpressiveSegmentedSurface(
                        position = SegmentPosition.LAST,
                        containerColor = scheme.surfaceContainerLow
                    ) {
                        SleepTimeStepper(
                            title = "Wake-up end",
                            valueText = formatMinute(endMin),
                            onMinus = { endMin = (endMin - 30 + 1440) % 1440 },
                            onPlus = { endMin = (endMin + 30) % 1440 }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(scheme.surfaceContainerLow)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Also block Reels & Shorts",
                        color = scheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveSwitch(
                        checked = blockReels,
                        onCheckedChange = { blockReels = it },
                        checkedTrackColor = scheme.tertiary,
                        checkedThumbColor = scheme.onTertiary
                    )
                }

                Spacer(Modifier.height(20.dp))

                Cream3DButton(
                    text = "Save Sleep Window",
                    onClick = {
                        onUpdateSleepWindow(startMin, endMin, blockReels)
                        showSleepEditorSheet = false
                    }
                )
            }
        }
    }
}

@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    checkedTrackColor: Color = MaterialTheme.colorScheme.primary,
    checkedThumbColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    Switch(
        checked = checked,
        onCheckedChange = { next ->
            performCrispHaptic(context, strong = next)
            onCheckedChange(next)
        },
        enabled = enabled,
        thumbContent = {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = checkedTrackColor,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = scheme.surfaceContainerLow,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                )
            }
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = checkedThumbColor,
            checkedTrackColor = checkedTrackColor,
            uncheckedThumbColor = scheme.onSurfaceVariant.copy(alpha = 0.72f),
            uncheckedTrackColor = scheme.surfaceContainerHighest,
            uncheckedBorderColor = Color.Transparent
        )
    )
}

@Composable
private fun SleepTimeStepper(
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

@Composable
private fun RuleCardRow(
    rule: BlockRuleEntity,
    position: SegmentPosition,
    lockedByStrict: Boolean,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val summary = when (rule.type) {
        RuleType.REEL_CAP -> "After ${rule.reelLimit} reels"
        RuleType.SCHEDULE -> {
            val daysSuffix = when (rule.daysMask) {
                127 -> ""
                31 -> ", weekdays"
                96 -> ", weekends"
                else -> ", custom days"
            }
            "${formatMinuteWindow(rule.startMinute, rule.endMinute)}$daysSuffix"
        }
    }
    ExpressiveSegmentedSurface(
        position = position,
        onClick = if (lockedByStrict) null else onClick,
        containerColor = scheme.surfaceContainerLow
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh)
            ) {
                Icon(
                    imageVector = if (rule.type == RuleType.REEL_CAP) Icons.Rounded.Tag else Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary,
                    color = scheme.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (lockedByStrict) "${rule.label} · Locked by Monk Mode"
                    else if (rule.type == RuleType.REEL_CAP) "${rule.label} · Reminder overlay"
                    else if (rule.scope == RuleScope.FULL_APPS) "${rule.label} · Reels + Apps"
                    else "${rule.label} · Reels",
                    color = if (lockedByStrict) BrainColors.WarningOrange else scheme.onSurfaceVariant.copy(alpha = 0.7f),
                    fontSize = 12.sp
                )
            }
            ExpressiveSwitch(
                checked = rule.enabled,
                onCheckedChange = { if (!lockedByStrict) onToggle(it) },
                enabled = !lockedByStrict
            )
        }
    }
}

fun formatMinuteWindow(startMin: Int, endMin: Int): String =
    "${formatMinute(startMin)} – ${formatMinute(endMin)}"

fun formatMinute(minOfDay: Int): String {
    val safe = ((minOfDay % 1440) + 1440) % 1440
    val h24 = safe / 60
    val m = safe % 60
    val ampm = if (h24 < 12) "am" else "pm"
    val h12 = when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
    }
    return if (m == 0) "$h12 $ampm" else String.format("%d:%02d %s", h12, m, ampm)
}

private fun formatUnlockTimestamp(epochMillis: Long): String {
    val zdt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    val today = Instant.now().atZone(ZoneId.systemDefault()).toLocalDate()
    val timeStr = zdt.format(DateTimeFormatter.ofPattern("h:mm a")).lowercase()
    return when {
        zdt.toLocalDate() == today -> "today at $timeStr"
        zdt.toLocalDate() == today.plusDays(1) -> "tomorrow at $timeStr"
        else -> "${zdt.format(DateTimeFormatter.ofPattern("EEE"))} at $timeStr"
    }
}

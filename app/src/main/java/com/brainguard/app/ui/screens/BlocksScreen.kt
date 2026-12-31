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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.data.AppBucket
import com.brainguard.app.data.BlockRuleEntity
import com.brainguard.app.data.BlockedAppEntity
import com.brainguard.app.data.GuardSettings
import com.brainguard.app.data.RuleScope
import com.brainguard.app.data.RuleType
import com.brainguard.app.pomodoro.PomodoroManager
import com.brainguard.app.pomodoro.PomodoroStatus
import com.brainguard.app.service.BlockEvaluator
import com.brainguard.app.ui.components.NothingBracketBadge
import com.brainguard.app.ui.components.NothingButtonStyle
import com.brainguard.app.ui.components.NothingKicker
import com.brainguard.app.ui.components.NothingPillButton
import com.brainguard.app.ui.components.NothingSteppedDot
import com.brainguard.app.ui.components.NothingSwitch
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Minimal pure-AMOLED Nothing OS overhaul of the Blocks tab:
 * - True #000000 surfaces bordered by crisp 1.dp hairlines (zero drop shadows, zero red+yellow clash).
 * - Active Nap Mode inverts cleanly to solid #FFFFFF with #000000 ink + Doto countdown, matching Today tiles.
 * - Budgeted to at most 1 signal-red stepped LED indicator while locked.
 * - Concise labels and outlined vector icons matching Today, Focus, and the docked AMOLED navbar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlocksScreen(
    settings: GuardSettings,
    rules: List<BlockRuleEntity>,
    strictApps: List<BlockedAppEntity>,
    sleepApps: List<BlockedAppEntity>,
    @Suppress("UNUSED_PARAMETER") todayReels: Int,
    onToggleRule: (BlockRuleEntity, Boolean) -> Unit,
    onEditRule: (BlockRuleEntity) -> Unit,
    onAddRule: () -> Unit,
    onToggleSleepWindow: (Boolean) -> Unit,
    onUpdateSleepWindow: (startMin: Int, endMin: Int, blockReels: Boolean) -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleStrictBlockReels: (Boolean) -> Unit,
    onOpenAppPicker: (AppBucket) -> Unit,
    onStartStrictLock: (durationMinutes: Int, blockReels: Boolean) -> Unit,
    hasActiveMiniPlayer: Boolean = false
) {
    val context = LocalContext.current
    val sheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

    var showStrictInfoSheet by remember { mutableStateOf(false) }
    var showStrictDurationSheet by remember { mutableStateOf(false) }
    var showSleepEditorSheet by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(settings.strictLockUntilMillis, settings.reelsLockUntilMillis, settings.sleepWindowEnabled) {
        while (true) {
            val now = System.currentTimeMillis()
            nowMillis = now
            val strictRem = (settings.strictLockUntilMillis - now).takeIf { it > 0L }
            val reelsRem = (settings.reelsLockUntilMillis - now).takeIf { it > 0L }
            val nextSleepBoundary = if (settings.sleepWindowEnabled) {
                (60_000L - (now % 60_000L)).coerceAtLeast(250L) + 50L
            } else null
            val waitMs = listOfNotNull(strictRem?.plus(50L), reelsRem?.plus(50L), nextSleepBoundary)
                .minOrNull() ?: break
            delay(waitMs)
        }
    }

    val pomodoroManager = remember(context) { PomodoroManager.getInstance(context) }
    val activeState by pomodoroManager.activeState.collectAsState()
    val isFocusStrictActive = activeState?.focusStrictEnabled == true &&
        activeState?.status != PomodoroStatus.COMPLETED
    LaunchedEffect(isFocusStrictActive) {
        if (isFocusStrictActive) showStrictDurationSheet = false
    }

    val strictActive = settings.isStrictLockActive(nowMillis)
    val reelsLockActive = settings.isReelsLockActive(nowMillis)
    val anyLocked = strictActive || reelsLockActive
    val sleepActiveNow = BlockEvaluator.isSleepWindowActive(
        settings,
        ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault())
    )

    val addRuleInteraction = remember { MutableInteractionSource() }
    val strictAppsInteraction = remember { MutableInteractionSource() }
    val sleepAppsInteraction = remember { MutableInteractionSource() }
    val infoInteraction = remember { MutableInteractionSource() }
    val sleepEditInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NothingColors.Black)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        // Minimal header: "Blocks" wordmark + single monochrome/LED status pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Blocks",
                fontFamily = NothingFonts.Heading,
                color = NothingColors.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.sp
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(NothingColors.Black)
                    .border(1.dp, if (anyLocked) NothingColors.HairlineStrong else NothingColors.Hairline, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                if (anyLocked) {
                    NothingSteppedDot(size = 6.dp, color = NothingColors.Red)
                }
                Text(
                    text = if (anyLocked) "LOCKED" else "OPEN",
                    fontFamily = NothingFonts.Mono,
                    color = if (anyLocked) NothingColors.White else NothingColors.TextDim,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // 1. Nap Mode hero card — Surface1 (#141414) hairline when idle, inverted solid white when active
        val napShape = RoundedCornerShape(24.dp)
        val napBg = if (strictActive) NothingColors.White else NothingColors.Surface1
        val napBorder = if (strictActive) NothingColors.White else NothingColors.Hairline
        val napPrimary = if (strictActive) NothingColors.Black else NothingColors.White
        val napSecondary = if (strictActive) NothingColors.Black.copy(alpha = 0.62f) else NothingColors.TextDim

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(napShape)
                .background(napBg)
                .border(1.dp, napBorder, napShape)
                .padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (strictActive) NothingColors.Black.copy(alpha = 0.07f) else NothingColors.Surface1)
                        .border(
                            1.dp,
                            if (strictActive) NothingColors.Black.copy(alpha = 0.14f) else NothingColors.Hairline,
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = napPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Nap Mode",
                    fontFamily = NothingFonts.Sans,
                    color = napPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .expressivePressScale(infoInteraction, 0.90f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = infoInteraction,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, strong = false)
                                showStrictInfoSheet = true
                            }
                        )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Nap Mode info",
                        tint = napSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (strictActive) {
                Spacer(Modifier.height(18.dp))
                NapModeCountdownText(strictLockUntilMillis = settings.strictLockUntilMillis)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "UNTIL ${formatUnlockTimestamp(settings.strictLockUntilMillis).uppercase()}",
                    fontFamily = NothingFonts.Mono,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                    color = napSecondary,
                    maxLines = 1
                )
            }

            Spacer(Modifier.height(18.dp))

            // Compact app bucket row
            val appsSummary = formatAppSummary(
                apps = strictApps,
                emptyLabel = if (settings.strictLockBlockReels) "Reels only" else "No apps"
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (strictActive) NothingColors.Black.copy(alpha = 0.05f) else NothingColors.Black)
                    .border(
                        1.dp,
                        if (strictActive) NothingColors.Black.copy(alpha = 0.14f) else NothingColors.Hairline,
                        RoundedCornerShape(16.dp)
                    )
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Text(
                    text = appsSummary,
                    fontFamily = NothingFonts.Sans,
                    color = napSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .expressivePressScale(strictAppsInteraction, 0.93f)
                        .clip(CircleShape)
                        .background(if (strictActive) NothingColors.Black else NothingColors.Surface1)
                        .border(
                            1.dp,
                            if (strictActive) NothingColors.Black else NothingColors.HairlineStrong,
                            CircleShape
                        )
                        .clickable(
                            interactionSource = strictAppsInteraction,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, strong = false)
                                onOpenAppPicker(AppBucket.STRICT_MODE)
                            }
                        )
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = if (strictActive) Icons.Outlined.Add else Icons.Outlined.GridView,
                        contentDescription = null,
                        tint = NothingColors.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (strictActive) "Add" else "Apps",
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    NothingBracketBadge(
                        text = "${strictApps.size}",
                        color = NothingColors.White.copy(alpha = 0.65f)
                    )
                }
            }

            if (!strictActive) {
                if (isFocusStrictActive) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "FOCUS STRICT MODE ACTIVE",
                        fontFamily = NothingFonts.Mono,
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        color = NothingColors.TextDim,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                } else {
                    Spacer(Modifier.height(12.dp))
                }
                NothingPillButton(
                    text = "Start",
                    style = NothingButtonStyle.PRIMARY_INVERTED,
                    enabled = !isFocusStrictActive,
                    height = 48.dp,
                    strongHaptic = true,
                    onClick = {
                        if (!isFocusStrictActive) {
                            showStrictDurationSheet = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(Modifier.height(26.dp))

        // 2. Rules Section — minimal AMOLED hairline rows
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NothingKicker(text = "Rules")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .expressivePressScale(addRuleInteraction, 0.92f)
                    .clip(CircleShape)
                    .background(NothingColors.Black)
                    .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                    .clickable(
                        interactionSource = addRuleInteraction,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, strong = false)
                            onAddRule()
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = NothingColors.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Add",
                    fontFamily = NothingFonts.Sans,
                    color = NothingColors.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (rules.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.Hairline, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 18.dp)
            ) {
                Text(
                    text = "NO RULES",
                    fontFamily = NothingFonts.Mono,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.4.sp,
                    color = NothingColors.TextDim
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rules.forEach { rule ->
                    val ruleLocked = strictActive && rule.enabled
                    RuleCardRow(
                        rule = rule,
                        lockedByStrict = ruleLocked,
                        onClick = { onEditRule(rule) },
                        onToggle = { enabled -> onToggleRule(rule, enabled) }
                    )
                }
            }
        }

        Spacer(Modifier.height(26.dp))

        // 3. Sleep Window card — Surface1 (#141414) with crisp 1.dp hairline
        NothingKicker(
            text = "Sleep",
            modifier = Modifier.padding(start = 2.dp, bottom = 10.dp)
        )

        val sleepCardShape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(sleepCardShape)
                .background(NothingColors.Surface1)
                .border(
                    1.dp,
                    if (sleepActiveNow) NothingColors.White.copy(alpha = 0.42f) else NothingColors.Hairline,
                    sleepCardShape
                )
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (sleepActiveNow) NothingColors.White else NothingColors.Surface1)
                        .border(
                            1.dp,
                            if (sleepActiveNow) NothingColors.White else NothingColors.Hairline,
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bedtime,
                        contentDescription = null,
                        tint = if (sleepActiveNow) NothingColors.Black else NothingColors.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = sleepEditInteraction,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, strong = false)
                                showSleepEditorSheet = true
                            }
                        )
                        .padding(vertical = 2.dp)
                ) {
                    Text(
                        text = "Sleep Window",
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatMinuteWindow(settings.sleepWindowStartMinute, settings.sleepWindowEndMinute).uppercase(),
                        fontFamily = NothingFonts.Mono,
                        color = if (sleepActiveNow) NothingColors.White else NothingColors.TextDim,
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp
                    )
                }
                NothingSwitch(
                    checked = settings.sleepWindowEnabled,
                    onCheckedChange = onToggleSleepWindow
                )
            }

            Spacer(Modifier.height(14.dp))

            val sleepSummary = formatAppSummary(
                apps = sleepApps,
                emptyLabel = if (settings.sleepWindowBlockReels) "Reels only" else "No apps",
                suffixIfNonEmpty = if (settings.sleepWindowBlockReels) " · Reels" else ""
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(NothingColors.Black)
                    .border(1.dp, NothingColors.Hairline, RoundedCornerShape(16.dp))
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Text(
                    text = sleepSummary,
                    fontFamily = NothingFonts.Sans,
                    color = NothingColors.TextDim,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .expressivePressScale(sleepAppsInteraction, 0.93f)
                        .clip(CircleShape)
                        .background(NothingColors.Surface1)
                        .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                        .clickable(
                            interactionSource = sleepAppsInteraction,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, strong = false)
                                onOpenAppPicker(AppBucket.SLEEP_WINDOW)
                            }
                        )
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GridView,
                        contentDescription = null,
                        tint = NothingColors.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Apps",
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    NothingBracketBadge(
                        text = "${sleepApps.size}",
                        color = NothingColors.White.copy(alpha = 0.65f)
                    )
                }
            }
        }

        Spacer(
            Modifier
                .navigationBarsPadding()
                .height(if (hasActiveMiniPlayer) 148.dp else 88.dp)
        )
    }

    // Nap Mode Info Sheet — Nothing OS AMOLED
    if (showStrictInfoSheet) {
        ModalBottomSheet(
            onDismissRequest = { showStrictInfoSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = sheetShape,
            containerColor = NothingColors.Surface1,
            dragHandle = null
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Nap Mode",
                        fontFamily = NothingFonts.Heading,
                        color = NothingColors.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Normal
                    )
                    SheetCloseOrb(onClick = { showStrictInfoSheet = false })
                }

                Spacer(Modifier.height(18.dp))
                Text(
                    text = "NO EARLY EXIT",
                    fontFamily = NothingFonts.Mono,
                    color = NothingColors.TextDim,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.6.sp,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Choose 15 min to 2 days. Locked apps, caps, tracking, and uninstall stay sealed until time runs out.",
                    fontFamily = NothingFonts.Sans,
                    color = NothingColors.GreyDim,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(22.dp))
                NothingPillButton(
                    text = "Got it",
                    style = NothingButtonStyle.PRIMARY_INVERTED,
                    height = 48.dp,
                    onClick = { showStrictInfoSheet = false },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Start Nap Mode Duration Picker Sheet — Nothing OS AMOLED
    if (showStrictDurationSheet && !isFocusStrictActive) {
        var includeReels by remember { mutableStateOf(settings.strictLockBlockReels) }
        var selectedMinutes by remember { mutableIntStateOf(60) }
        val presets = listOf(
            15 to "15m",
            30 to "30m",
            60 to "1h",
            120 to "2h",
            240 to "4h",
            480 to "8h",
            720 to "12h",
            1440 to "1d",
            2880 to "2d"
        )
        ModalBottomSheet(
            onDismissRequest = { showStrictDurationSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = sheetShape,
            containerColor = NothingColors.Surface1,
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Start Nap Mode",
                        fontFamily = NothingFonts.Heading,
                        color = NothingColors.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Normal
                    )
                    SheetCloseOrb(onClick = { showStrictDurationSheet = false })
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(NothingColors.Black)
                        .border(1.dp, NothingColors.Hairline, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "Block Reels & Shorts",
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    NothingSwitch(
                        checked = includeReels,
                        onCheckedChange = { includeReels = it }
                    )
                }

                Spacer(Modifier.height(16.dp))
                NothingKicker(text = "Duration", modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))

                presets.chunked(3).forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        row.forEach { (mins, label) ->
                            val selected = selectedMinutes == mins
                            val chipInt = remember(mins) { MutableInteractionSource() }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .expressivePressScale(chipInt, 0.94f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) NothingColors.White else NothingColors.Black)
                                    .border(
                                        1.dp,
                                        if (selected) NothingColors.White else NothingColors.Hairline,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable(
                                        interactionSource = chipInt,
                                        indication = null,
                                        onClick = {
                                            performCrispHaptic(context, strong = false)
                                            selectedMinutes = mins
                                        }
                                    )
                            ) {
                                Text(
                                    text = label.uppercase(),
                                    fontFamily = NothingFonts.Mono,
                                    color = if (selected) NothingColors.Black else NothingColors.White,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                val canStart = strictApps.isNotEmpty() || includeReels
                if (!canStart) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Pick an app or keep Reels blocked.",
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.Red,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.6.sp
                    )
                }

                Spacer(Modifier.height(14.dp))
                val selectedLabel = presets.firstOrNull { it.first == selectedMinutes }?.second ?: "${selectedMinutes}m"
                NothingPillButton(
                    text = "Lock · $selectedLabel",
                    style = NothingButtonStyle.PRIMARY_INVERTED,
                    enabled = canStart,
                    height = 50.dp,
                    strongHaptic = true,
                    onClick = {
                        showStrictDurationSheet = false
                        onStartStrictLock(selectedMinutes, includeReels)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // Sleep Window Time Editor Sheet — Nothing OS AMOLED
    if (showSleepEditorSheet) {
        var startMin by remember { mutableIntStateOf(settings.sleepWindowStartMinute) }
        var endMin by remember { mutableIntStateOf(settings.sleepWindowEndMinute) }
        var blockReels by remember { mutableStateOf(settings.sleepWindowBlockReels) }

        ModalBottomSheet(
            onDismissRequest = { showSleepEditorSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = sheetShape,
            containerColor = NothingColors.Surface1,
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Sleep Window",
                        fontFamily = NothingFonts.Heading,
                        color = NothingColors.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Normal
                    )
                    SheetCloseOrb(onClick = { showSleepEditorSheet = false })
                }

                Spacer(Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(NothingColors.Black)
                        .border(1.dp, NothingColors.Hairline, RoundedCornerShape(18.dp))
                ) {
                    SleepTimeStepper(
                        title = "Start",
                        valueText = formatMinute(startMin),
                        onMinus = { startMin = (startMin - 30 + 1440) % 1440 },
                        onPlus = { startMin = (startMin + 30) % 1440 }
                    )
                    HorizontalDivider(thickness = 1.dp, color = NothingColors.Hairline)
                    SleepTimeStepper(
                        title = "End",
                        valueText = formatMinute(endMin),
                        onMinus = { endMin = (endMin - 30 + 1440) % 1440 },
                        onPlus = { endMin = (endMin + 30) % 1440 }
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(NothingColors.Black)
                        .border(1.dp, NothingColors.Hairline, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "Block Reels & Shorts",
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    NothingSwitch(
                        checked = blockReels,
                        onCheckedChange = { blockReels = it }
                    )
                }

                Spacer(Modifier.height(20.dp))
                NothingPillButton(
                    text = "Save",
                    style = NothingButtonStyle.PRIMARY_INVERTED,
                    height = 48.dp,
                    strongHaptic = true,
                    onClick = {
                        onUpdateSleepWindow(startMin, endMin, blockReels)
                        showSleepEditorSheet = false
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SheetCloseOrb(onClick: () -> Unit) {
    val context = LocalContext.current
    val closeInt = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .expressivePressScale(closeInt, 0.90f)
            .clip(CircleShape)
            .background(NothingColors.Black)
            .border(1.dp, NothingColors.HairlineStrong, CircleShape)
            .clickable(
                interactionSource = closeInt,
                indication = null,
                onClick = {
                    performCrispHaptic(context, strong = false)
                    onClick()
                }
            )
    ) {
        Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = "Close",
            tint = NothingColors.White,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") checkedTrackColor: Color = MaterialTheme.colorScheme.primary,
    @Suppress("UNUSED_PARAMETER") checkedThumbColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    NothingSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled
    )
}

@Composable
private fun SleepTimeStepper(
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
                .expressivePressScale(minusInteraction, 0.88f)
                .clip(CircleShape)
                .background(NothingColors.Surface1)
                .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                .clickable(
                    interactionSource = minusInteraction,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = false)
                        onMinus()
                    }
                )
        ) {
            Icon(Icons.Outlined.Remove, "Decrease", tint = NothingColors.White, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = valueText.uppercase(),
            fontFamily = NothingFonts.Sans,
            color = NothingColors.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
            modifier = Modifier.width(86.dp)
        )
        Spacer(Modifier.width(12.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .expressivePressScale(plusInteraction, 0.88f)
                .clip(CircleShape)
                .background(NothingColors.Surface1)
                .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                .clickable(
                    interactionSource = plusInteraction,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = false)
                        onPlus()
                    }
                )
        ) {
            Icon(Icons.Outlined.Add, "Increase", tint = NothingColors.White, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun RuleCardRow(
    rule: BlockRuleEntity,
    lockedByStrict: Boolean,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val rowInteraction = remember(rule.id) { MutableInteractionSource() }
    val summary = when (rule.type) {
        RuleType.REEL_CAP -> "${rule.reelLimit} reels cap"
        RuleType.SCHEDULE -> {
            val daysSuffix = when (rule.daysMask) {
                127 -> ""
                31 -> " · Wkd"
                96 -> " · Wkend"
                else -> " · Custom"
            }
            "${formatMinuteWindow(rule.startMinute, rule.endMinute)}$daysSuffix"
        }
    }
    val meta = when {
        lockedByStrict -> "LOCKED"
        rule.type == RuleType.REEL_CAP -> "REMINDER"
        rule.scope == RuleScope.FULL_APPS -> "APPS + REELS"
        else -> "REELS"
    }
    val shape = RoundedCornerShape(20.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.Hairline, shape)
            .clickable(
                enabled = !lockedByStrict,
                interactionSource = rowInteraction,
                indication = null,
                onClick = {
                    performCrispHaptic(context, strong = false)
                    onClick()
                }
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(NothingColors.Surface1)
                .border(1.dp, NothingColors.Hairline, CircleShape)
        ) {
            Icon(
                imageVector = if (rule.type == RuleType.REEL_CAP) Icons.Outlined.Tag else Icons.Outlined.Schedule,
                contentDescription = null,
                tint = NothingColors.White,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = summary,
                fontFamily = NothingFonts.Sans,
                color = NothingColors.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = meta,
                fontFamily = NothingFonts.Mono,
                color = if (lockedByStrict) NothingColors.GreyDim else NothingColors.TextDim,
                fontSize = 10.sp,
                letterSpacing = 1.2.sp
            )
        }
        NothingSwitch(
            checked = rule.enabled,
            onCheckedChange = { if (!lockedByStrict) onToggle(it) },
            enabled = !lockedByStrict
        )
    }
}

private fun formatAppSummary(
    apps: List<BlockedAppEntity>,
    emptyLabel: String,
    suffixIfNonEmpty: String = ""
): String {
    if (apps.isEmpty()) return emptyLabel
    val names = apps.take(2).joinToString(", ") { it.appLabel }
    val extra = if (apps.size > 2) " +${apps.size - 2}" else ""
    return names + extra + suffixIfNonEmpty
}

@Composable
private fun NapModeCountdownText(strictLockUntilMillis: Long) {
    var nowMillis by remember(strictLockUntilMillis) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(strictLockUntilMillis) {
        while (true) {
            val now = System.currentTimeMillis()
            nowMillis = now
            if (now >= strictLockUntilMillis) break
            delay(1000L)
        }
    }
    val strictRemaining = (strictLockUntilMillis - nowMillis).coerceAtLeast(0L)
    Text(
        text = formatCompactCountdown(strictRemaining),
        fontFamily = NothingFonts.DotMatrix,
        fontSize = 44.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.sp,
        color = NothingColors.Black,
        maxLines = 1
    )
}

private fun formatCompactCountdown(remainingMillis: Long): String {
    val totalSec = (remainingMillis / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        String.format("%02d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format("%02d:%02d", mins, secs)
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
        zdt.toLocalDate() == today -> "today $timeStr"
        zdt.toLocalDate() == today.plusDays(1) -> "tomorrow $timeStr"
        else -> "${zdt.format(DateTimeFormatter.ofPattern("EEE"))} $timeStr"
    }
}

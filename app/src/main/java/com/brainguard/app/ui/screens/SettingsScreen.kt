package com.brainguard.app.ui.screens

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.brainguard.app.BuildConfig
import com.brainguard.app.data.BlockStyle
import com.brainguard.app.data.CounterSize
import com.brainguard.app.data.GuardSettings
import com.brainguard.app.data.TrackedPlatform
import com.brainguard.app.ui.components.NothingKicker
import com.brainguard.app.ui.components.NothingSegmentedPill
import com.brainguard.app.ui.components.NothingSwitch
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.util.PermissionUtils
import com.brainguard.app.widget.BrainGuardWidgetReceiver

/**
 * Gemini-inspired continuous stacked Settings groups on pure #000000 AMOLED black.
 * Appearance & motion section removed completely (app always runs pure Nothing OS AMOLED).
 */
@Composable
fun SettingsScreen(
    settings: GuardSettings,
    strictModeActive: Boolean,
    accessibilityOk: Boolean,
    overlayOk: Boolean,
    batteryOk: Boolean,
    onOpenDailyLimit: () -> Unit,
    onCycleCounterSize: (CounterSize) -> Unit,
    onCycleBlockStyle: (BlockStyle) -> Unit,
    onCycleCooldown: (Int) -> Unit,
    onTogglePlatform: (String, Boolean) -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleDynamicColor: (Boolean) -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleCalmerMotion: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val backInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NothingColors.Black)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        // Minimal centered Gemini-style top header on pure black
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
                text = "Settings",
                fontFamily = NothingFonts.Heading,
                color = NothingColors.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Normal,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (strictModeActive) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.Red.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Icon(Icons.Outlined.Lock, null, tint = NothingColors.Red, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Nap Mode is active — bypass options are locked until the timer ends.",
                    fontFamily = NothingFonts.Sans,
                    color = NothingColors.White,
                    fontSize = 12.sp
                )
            }
        }

        // Group 1: Counter & limits (continuous stacked card with hairline dividers)
        NothingKicker(
            text = "Counter & limits",
            modifier = Modifier.padding(start = 10.dp, bottom = 8.dp)
        )
        StackedSettingsGroup {
            val weeklyLocked = settings.isDailyLimitWeeklyLocked()
            val dailyLimitValue = when {
                weeklyLocked -> {
                    val fmt = java.time.format.DateTimeFormatter.ofPattern("MMM d")
                    val nextTxt = java.time.Instant.ofEpochMilli(settings.nextDailyLimitChangeMillis())
                        .atZone(java.time.ZoneId.systemDefault())
                        .format(fmt)
                    "${settings.dailyLimit} (next $nextTxt)"
                }
                strictModeActive -> "${settings.dailyLimit} (max)"
                else -> "${settings.dailyLimit} reels"
            }
            StackedRowItem(
                icon = Icons.Outlined.Speed,
                title = "Daily limit",
                value = dailyLimitValue,
                valueColor = if (strictModeActive || weeklyLocked) NothingColors.Red else NothingColors.GreyDim,
                onClick = {
                    performCrispHaptic(context)
                    onOpenDailyLimit()
                }
            )
            GroupDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.FormatSize, null, tint = NothingColors.White, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = "Counter pill size",
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = settings.counterSize.label,
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.GreyDim,
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                val sizes = CounterSize.entries
                NothingSegmentedPill(
                    options = sizes.map {
                        when (it) {
                            CounterSize.SMALL -> "S"
                            CounterSize.MEDIUM -> "M"
                            CounterSize.LARGE -> "L"
                            CounterSize.HIDDEN -> "Off"
                        }
                    },
                    selectedIndex = sizes.indexOf(settings.counterSize).coerceAtLeast(0),
                    onSelect = { idx -> onCycleCounterSize(sizes[idx]) }
                )
            }
            GroupDivider()
            StackedRowItem(
                icon = Icons.Outlined.GridView,
                title = "Add Home widget",
                value = "Pin",
                onClick = {
                    performCrispHaptic(context)
                    runCatching {
                        val awm = AppWidgetManager.getInstance(context)
                        if (awm.isRequestPinAppWidgetSupported) {
                            awm.requestPinAppWidget(
                                ComponentName(context, BrainGuardWidgetReceiver::class.java),
                                null,
                                null
                            )
                        }
                    }
                }
            )
        }

        Spacer(Modifier.height(22.dp))

        // Group 2: Blocking behavior (continuous stacked card)
        NothingKicker(
            text = "Blocking behavior",
            modifier = Modifier.padding(start = 10.dp, bottom = 8.dp)
        )
        StackedSettingsGroup {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .alpha(if (strictModeActive) 0.55f else 1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (strictModeActive) Icons.Outlined.Lock else Icons.Outlined.Layers,
                        null,
                        tint = if (strictModeActive) NothingColors.Red else NothingColors.White,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = "Block style",
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (strictModeActive) "Locked" else settings.blockStyle.label,
                        fontFamily = NothingFonts.Mono,
                        color = if (strictModeActive) NothingColors.Red else NothingColors.GreyDim,
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                val styles = BlockStyle.entries
                val activeStyle = if (strictModeActive) BlockStyle.OVERLAY_AND_BACK else settings.blockStyle
                NothingSegmentedPill(
                    options = listOf("Shield+", "Shield", "Bounce"),
                    selectedIndex = styles.indexOf(activeStyle).coerceAtLeast(0),
                    onSelect = { idx -> if (!strictModeActive) onCycleBlockStyle(styles[idx]) }
                )
            }
            GroupDivider()
            StackedRowItem(
                icon = if (strictModeActive) Icons.Outlined.Lock else Icons.Outlined.Timer,
                title = "Snooze wait pause",
                value = if (strictModeActive) "Locked" else if (settings.cooldownSeconds == 0) "Off" else "${settings.cooldownSeconds}s",
                valueColor = if (strictModeActive) NothingColors.Red else NothingColors.GreyDim,
                enabled = !strictModeActive,
                onClick = {
                    performCrispHaptic(context)
                    val options = listOf(0, 15, 30, 60, 120)
                    val idx = options.indexOf(settings.cooldownSeconds).takeIf { it >= 0 } ?: 2
                    onCycleCooldown(options[(idx + 1) % options.size])
                }
            )
        }

        Spacer(Modifier.height(22.dp))

        // Group 3: Tracked apps (continuous stacked card)
        NothingKicker(
            text = "Tracked short-form apps",
            modifier = Modifier.padding(start = 10.dp, bottom = 8.dp)
        )
        StackedSettingsGroup {
            TrackedPlatform.entries.forEachIndexed { idx, platform ->
                val enabled = platform.key in settings.enabledPlatforms
                val switchLocked = strictModeActive && settings.strictLockBlockReels && enabled
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (enabled) NothingColors.Red else NothingColors.Surface3)
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = if (switchLocked) "${platform.displayName} (locked)" else platform.displayName,
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    NothingSwitch(
                        checked = enabled,
                        onCheckedChange = { checked ->
                            if (!(switchLocked && !checked)) onTogglePlatform(platform.key, checked)
                        },
                        enabled = !switchLocked
                    )
                }
                if (idx < TrackedPlatform.entries.lastIndex) {
                    GroupDivider()
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Group 4: System health (continuous stacked card)
        NothingKicker(
            text = "System health",
            modifier = Modifier.padding(start = 10.dp, bottom = 8.dp)
        )
        var uninstallLockOn by remember { mutableStateOf(PermissionUtils.isUninstallLockEnabled(context)) }
        fun canScheduleExactAlarmsNow(): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
            } else {
                true
            }
        var exactAlarmOk by remember { mutableStateOf(canScheduleExactAlarmsNow()) }
        LaunchedEffect(strictModeActive) {
            uninstallLockOn = PermissionUtils.isUninstallLockEnabled(context)
        }
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val obs = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    uninstallLockOn = PermissionUtils.isUninstallLockEnabled(context)
                    exactAlarmOk = canScheduleExactAlarmsNow()
                }
            }
            lifecycleOwner.lifecycle.addObserver(obs)
            onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
        }

        StackedSettingsGroup {
            StackedRowItem(
                icon = Icons.Outlined.Shield,
                title = "Accessibility service",
                value = if (accessibilityOk) "On" else "Fix",
                valueColor = if (accessibilityOk) NothingColors.White else NothingColors.Red,
                onClick = {
                    performCrispHaptic(context)
                    PermissionUtils.openAccessibilitySettings(context)
                }
            )
            GroupDivider()
            StackedRowItem(
                icon = Icons.Outlined.Layers,
                title = "Display over other apps",
                value = if (overlayOk) "On" else "Fix",
                valueColor = if (overlayOk) NothingColors.White else NothingColors.Red,
                onClick = {
                    performCrispHaptic(context)
                    PermissionUtils.openOverlaySettings(context)
                }
            )
            GroupDivider()
            StackedRowItem(
                icon = Icons.Outlined.BatteryChargingFull,
                title = "Unrestricted battery",
                value = if (batteryOk) "On" else "Recommended",
                valueColor = if (batteryOk) NothingColors.White else NothingColors.Yellow,
                onClick = {
                    performCrispHaptic(context)
                    PermissionUtils.requestIgnoreBatteryOptimizations(context)
                }
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmOk) {
                GroupDivider()
                StackedRowItem(
                    icon = Icons.Outlined.Alarm,
                    title = "Alarms & reminders",
                    subtitle = "Enable exact chimes when battery saver is on",
                    value = "Allow",
                    valueColor = NothingColors.Yellow,
                    onClick = {
                        performCrispHaptic(context)
                        runCatching {
                            val intent = Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:${context.packageName}")
                            ).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                    }
                )
            }
            GroupDivider()
            StackedRowItem(
                icon = Icons.Outlined.Lock,
                title = "Uninstall lock",
                value = when {
                    uninstallLockOn && strictModeActive -> "Locked"
                    uninstallLockOn -> "On"
                    else -> "Recommended"
                },
                valueColor = if (uninstallLockOn) NothingColors.White else NothingColors.Yellow,
                enabled = !(strictModeActive && uninstallLockOn),
                onClick = {
                    performCrispHaptic(context)
                    if (uninstallLockOn) {
                        if (!strictModeActive) {
                            PermissionUtils.disableUninstallLock(context)
                            uninstallLockOn = false
                        }
                    } else {
                        PermissionUtils.requestUninstallLock(context)
                    }
                }
            )
        }

        Spacer(Modifier.height(22.dp))
        Text(
            text = "NEKONAP v${BuildConfig.VERSION_NAME}",
            fontFamily = NothingFonts.Mono,
            color = NothingColors.TextMuted,
            fontSize = 10.sp,
            letterSpacing = 1.4.sp,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(
            Modifier
                .navigationBarsPadding()
                .height(34.dp)
        )
    }
}

@Composable
private fun StackedSettingsGroup(
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.Hairline, RoundedCornerShape(24.dp)),
        content = content
    )
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 1.dp,
        color = NothingColors.White.copy(alpha = 0.08f)
    )
}

@Composable
private fun StackedRowItem(
    icon: ImageVector,
    title: String,
    value: String = "",
    valueColor: Color = NothingColors.GreyDim,
    subtitle: String = "",
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val inter = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(
                enabled = enabled,
                interactionSource = inter,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NothingColors.White,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = NothingFonts.Sans,
                color = NothingColors.White,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Normal
            )
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontFamily = NothingFonts.Sans,
                    color = NothingColors.GreyDim,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }
        if (value.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                fontFamily = NothingFonts.Mono,
                color = valueColor,
                fontSize = 11.5.sp,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
            )
            Spacer(Modifier.width(6.dp))
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = NothingColors.TextDim,
            modifier = Modifier.size(19.dp)
        )
    }
}

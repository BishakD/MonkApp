package com.brainguard.app.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.BuildConfig
import com.brainguard.app.data.BlockStyle
import com.brainguard.app.data.CounterSize
import com.brainguard.app.data.GuardSettings
import com.brainguard.app.data.TrackedPlatform
import com.brainguard.app.ui.components.ConnectedToggleGroup
import com.brainguard.app.ui.components.ExpressiveSegmentedSurface
import com.brainguard.app.ui.components.SectionHeading
import com.brainguard.app.ui.components.SegmentPosition
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.BrainColors
import com.brainguard.app.util.PermissionUtils
import com.brainguard.app.widget.BrainGuardWidgetReceiver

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
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleCalmerMotion: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val backInteraction = remember { MutableInteractionSource() }
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 18.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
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
                Icon(Icons.Rounded.ChevronLeft, "Back", tint = scheme.onSurface)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "Settings",
                color = scheme.onSurface,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        if (strictModeActive) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BrainColors.WarningOrange.copy(alpha = 0.14f))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Icon(Icons.Rounded.Lock, null, tint = BrainColors.WarningOrange, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Monk Mode is active — options that could bypass your lock are frozen until the timer ends.",
                    color = scheme.primary,
                    fontSize = 12.sp
                )
            }
        }

        // Core preferences segmented group
        SectionHeading(
            text = "Counter & limits",
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
            ExpressiveSegmentedSurface(
                position = SegmentPosition.FIRST,
                onClick = onOpenDailyLimit,
                containerColor = scheme.surfaceContainerLow
            ) {
                SettingsRowContent(
                    icon = Icons.Rounded.Speed,
                    title = "Daily limit",
                    value = if (strictModeActive) "${settings.dailyLimit} reels (max)" else "${settings.dailyLimit} reels",
                    valueColor = if (strictModeActive) BrainColors.WarningOrange else scheme.onSurfaceVariant
                )
            }

            ExpressiveSegmentedSurface(
                position = SegmentPosition.MIDDLE,
                containerColor = scheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FormatSize, null, tint = scheme.primary, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = "Counter pill size",
                            color = scheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = settings.counterSize.label,
                            color = scheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    ConnectedToggleGroup(
                        options = CounterSize.entries,
                        selected = settings.counterSize,
                        labelOf = { size ->
                            when (size) {
                                CounterSize.SMALL -> "S"
                                CounterSize.MEDIUM -> "M"
                                CounterSize.LARGE -> "L"
                                CounterSize.HIDDEN -> "Off"
                            }
                        },
                        onSelect = onCycleCounterSize
                    )
                }
            }

            ExpressiveSegmentedSurface(
                position = SegmentPosition.LAST,
                onClick = {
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
                },
                containerColor = scheme.surfaceContainerLow
            ) {
                SettingsRowContent(
                    icon = Icons.Rounded.GridView,
                    title = "Add Home widget",
                    value = "Pin"
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeading(
            text = "Appearance & motion",
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
            ExpressiveSegmentedSurface(
                position = SegmentPosition.FIRST,
                containerColor = scheme.surfaceContainerLow
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Palette, null, tint = scheme.primary, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Dynamic color (Material You)",
                            color = scheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (supportsDynamicColor) "Match your Pixel/Android wallpaper palette" else "Requires Android 12+",
                            color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    ExpressiveSwitch(
                        checked = settings.useDynamicColor && supportsDynamicColor,
                        onCheckedChange = onToggleDynamicColor,
                        enabled = supportsDynamicColor
                    )
                }
            }
            ExpressiveSegmentedSurface(
                position = SegmentPosition.LAST,
                containerColor = scheme.surfaceContainerLow
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Animation, null, tint = scheme.primary, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Calmer motion",
                            color = scheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (settings.calmerMotion) "Standard damped springs" else "Bouncy Pixel Expressive springs",
                            color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    ExpressiveSwitch(
                        checked = settings.calmerMotion,
                        onCheckedChange = onToggleCalmerMotion
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeading(
            text = "Blocking behavior",
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
            ExpressiveSegmentedSurface(
                position = SegmentPosition.FIRST,
                containerColor = scheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (strictModeActive) Icons.Rounded.Lock else Icons.Rounded.Layers,
                            null,
                            tint = if (strictModeActive) scheme.onSurfaceVariant else scheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = "Block style",
                            color = if (strictModeActive) scheme.onSurfaceVariant else scheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (strictModeActive) "Locked" else settings.blockStyle.label,
                            color = if (strictModeActive) BrainColors.WarningOrange else scheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    ConnectedToggleGroup(
                        options = BlockStyle.entries,
                        selected = if (strictModeActive) BlockStyle.OVERLAY_AND_BACK else settings.blockStyle,
                        labelOf = { style ->
                            when (style) {
                                BlockStyle.OVERLAY_AND_BACK -> "Shield+"
                                BlockStyle.OVERLAY_ONLY -> "Shield"
                                BlockStyle.EXIT_ONLY -> "Bounce"
                            }
                        },
                        enabled = !strictModeActive,
                        onSelect = onCycleBlockStyle
                    )
                }
            }
            ExpressiveSegmentedSurface(
                position = SegmentPosition.LAST,
                onClick = {
                    val options = listOf(0, 15, 30, 60, 120)
                    val idx = options.indexOf(settings.cooldownSeconds).takeIf { it >= 0 } ?: 2
                    onCycleCooldown(options[(idx + 1) % options.size])
                },
                enabled = !strictModeActive,
                containerColor = scheme.surfaceContainerLow
            ) {
                SettingsRowContent(
                    icon = if (strictModeActive) Icons.Rounded.Lock else Icons.Rounded.Timer,
                    title = "Snooze wait pause",
                    value = if (strictModeActive) "Disabled in Monk" else if (settings.cooldownSeconds == 0) "Off" else "${settings.cooldownSeconds}s",
                    valueColor = if (strictModeActive) BrainColors.WarningOrange else scheme.onSurfaceVariant,
                    enabled = !strictModeActive
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeading(
            text = "Tracked short-form apps",
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
            TrackedPlatform.entries.forEachIndexed { idx, platform ->
                val enabled = platform.key in settings.enabledPlatforms
                val switchLocked = strictModeActive && settings.strictLockBlockReels && enabled
                ExpressiveSegmentedSurface(
                    position = SegmentPosition.of(TrackedPlatform.entries.size, idx),
                    containerColor = scheme.surfaceContainerLow
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color(platform.accentColorHex))
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = if (switchLocked) "${platform.displayName} (locked)" else platform.displayName,
                            color = scheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveSwitch(
                            checked = enabled,
                            onCheckedChange = { checked ->
                                if (!(switchLocked && !checked)) onTogglePlatform(platform.key, checked)
                            },
                            enabled = !switchLocked
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeading(
            text = "System health",
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
            ExpressiveSegmentedSurface(
                position = SegmentPosition.FIRST,
                onClick = { PermissionUtils.openAccessibilitySettings(context) },
                containerColor = scheme.surfaceContainerLow
            ) {
                SettingsRowContent(
                    icon = Icons.Rounded.Shield,
                    title = "Accessibility service",
                    value = if (accessibilityOk) "On" else "Fix",
                    valueColor = if (accessibilityOk) BrainColors.HealthyGreen else BrainColors.WarningOrange
                )
            }
            ExpressiveSegmentedSurface(
                position = SegmentPosition.MIDDLE,
                onClick = { PermissionUtils.openOverlaySettings(context) },
                containerColor = scheme.surfaceContainerLow
            ) {
                SettingsRowContent(
                    icon = Icons.Rounded.Layers,
                    title = "Display over other apps",
                    value = if (overlayOk) "On" else "Fix",
                    valueColor = if (overlayOk) BrainColors.HealthyGreen else BrainColors.WarningOrange
                )
            }
            ExpressiveSegmentedSurface(
                position = SegmentPosition.MIDDLE,
                onClick = { PermissionUtils.requestIgnoreBatteryOptimizations(context) },
                containerColor = scheme.surfaceContainerLow
            ) {
                SettingsRowContent(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = "Unrestricted battery",
                    value = if (batteryOk) "On" else "Recommended",
                    valueColor = if (batteryOk) BrainColors.HealthyGreen else BrainColors.WarningOrange
                )
            }
            var uninstallLockOn by remember { mutableStateOf(PermissionUtils.isUninstallLockEnabled(context)) }
            LaunchedEffect(strictModeActive) {
                uninstallLockOn = PermissionUtils.isUninstallLockEnabled(context)
            }
            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                        uninstallLockOn = PermissionUtils.isUninstallLockEnabled(context)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
            }
            ExpressiveSegmentedSurface(
                position = SegmentPosition.LAST,
                enabled = !(strictModeActive && uninstallLockOn),
                onClick = {
                    if (uninstallLockOn) {
                        if (!strictModeActive) {
                            PermissionUtils.disableUninstallLock(context)
                            uninstallLockOn = false
                        }
                    } else {
                        PermissionUtils.requestUninstallLock(context)
                    }
                },
                containerColor = scheme.surfaceContainerLow
            ) {
                SettingsRowContent(
                    icon = Icons.Rounded.Lock,
                    title = "Uninstall lock",
                    value = when {
                        uninstallLockOn && strictModeActive -> "Locked"
                        uninstallLockOn -> "On"
                        else -> "Recommended"
                    },
                    valueColor = when {
                        uninstallLockOn -> BrainColors.HealthyGreen
                        else -> BrainColors.WarningOrange
                    },
                    enabled = !(strictModeActive && uninstallLockOn)
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Monk App v${BuildConfig.VERSION_NAME} · Local tracking · Optional Friends sync",
                color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                fontSize = 11.sp
            )
        }
        Spacer(
            Modifier
                .navigationBarsPadding()
                .height(30.dp)
        )
    }
}

@Composable
private fun SettingsRowContent(
    icon: ImageVector,
    title: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    enabled: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Icon(
            icon,
            null,
            tint = if (enabled) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            title,
            color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.5f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (value.isNotEmpty()) {
            Text(value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(6.dp))
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
    }
}

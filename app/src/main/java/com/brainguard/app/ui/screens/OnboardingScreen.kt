package com.brainguard.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.brainguard.app.ui.components.InteractiveNekoCat
import com.brainguard.app.ui.components.NothingButtonStyle
import com.brainguard.app.ui.components.NothingDotSubstrate
import com.brainguard.app.ui.components.NothingKicker
import com.brainguard.app.ui.components.NothingPillButton
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.util.PermissionUtils

/**
 * Nothing OS first-boot setup screen on pure #000000 AMOLED black.
 * Keeps upper content scrollable and pins Start tracking cleanly above 3-button & gesture nav bars.
 */
@Composable
fun OnboardingScreen(
    accessibilityOk: Boolean,
    overlayOk: Boolean,
    batteryOk: Boolean,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val needsNotifPermission = remember { PermissionUtils.needsNotificationPermission() }
    var notifOk by remember {
        mutableStateOf(
            !needsNotifPermission ||
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var notifRequested by remember { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifOk = granted
    }
    DisposableEffect(lifecycleOwner, needsNotifPermission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME &&
                needsNotifPermission &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ) {
                notifOk = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val totalSteps = if (needsNotifPermission) 4 else 3
    val grantedCount = buildList {
        add(accessibilityOk)
        add(overlayOk)
        add(batteryOk)
        if (needsNotifPermission) add(notifOk)
    }.count { it }
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NothingColors.Black)
    ) {
        NothingDotSubstrate(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(10.dp))

                NothingKicker(
                    text = "SYSTEM SETUP · $grantedCount / $totalSteps",
                    dotColor = if (grantedCount == totalSteps) NothingColors.Yellow else NothingColors.Red,
                    pulsingDot = grantedCount < totalSteps
                )

                Spacer(Modifier.height(8.dp))

                InteractiveNekoCat(
                    lockedIn = grantedCount == totalSteps,
                    areaHeight = 160.dp,
                    spriteScaleDp = 4.6.dp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "NekoNap",
                    fontFamily = NothingFonts.Sans,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = NothingColors.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Quiet attention. Count Reels & Shorts, lock distractions, and focus cleanly.",
                    fontFamily = NothingFonts.Sans,
                    fontSize = 13.5.sp,
                    color = NothingColors.GreyDim,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(Modifier.height(16.dp))

                // Step dot progress indicator
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(totalSteps) { idx ->
                        val lit = idx < grantedCount
                        Box(
                            modifier = Modifier
                                .size(width = if (lit) 22.dp else 8.dp, height = 8.dp)
                                .clip(CircleShape)
                                .background(if (lit) NothingColors.White else NothingColors.Surface3)
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                OnboardingPermRow(
                    icon = Icons.Rounded.Shield,
                    title = "Accessibility Service",
                    subtitle = "Counts Reels/Shorts & enforces Nap Mode",
                    granted = accessibilityOk,
                    onClick = { PermissionUtils.openAccessibilitySettings(context) }
                )
                Spacer(Modifier.height(10.dp))
                OnboardingPermRow(
                    icon = Icons.Rounded.Layers,
                    title = "Display Over Other Apps",
                    subtitle = "Live floating pill & focus block shield",
                    granted = overlayOk,
                    onClick = { PermissionUtils.openOverlaySettings(context) }
                )
                Spacer(Modifier.height(10.dp))
                OnboardingPermRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = "Unrestricted Battery",
                    subtitle = "Keeps tracking reliable in background",
                    granted = batteryOk,
                    onClick = { PermissionUtils.requestIgnoreBatteryOptimizations(context) }
                )
                if (needsNotifPermission) {
                    Spacer(Modifier.height(10.dp))
                    OnboardingPermRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Notifications",
                        subtitle = "Focus timer chimes, alarms & friend invites",
                        granted = notifOk,
                        onClick = {
                            if (notifOk || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                return@OnboardingPermRow
                            }
                            val activity = context.findActivity()
                            val permanentlyDenied = notifRequested &&
                                activity != null &&
                                !ActivityCompat.shouldShowRequestPermissionRationale(
                                    activity,
                                    Manifest.permission.POST_NOTIFICATIONS
                                )
                            if (permanentlyDenied) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            } else {
                                notifRequested = true
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }

                Spacer(Modifier.height(14.dp))
            }

            Spacer(Modifier.height(12.dp))

            NothingPillButton(
                text = if (grantedCount == totalSteps) "Start tracking" else "Continue anyway",
                onClick = {
                    performCrispHaptic(context, true)
                    onDone()
                },
                style = NothingButtonStyle.PRIMARY_INVERTED,
                height = 54.dp,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun OnboardingPermRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val inter = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .expressivePressScale(inter, 0.97f)
            .clip(RoundedCornerShape(20.dp))
            .background(if (granted) NothingColors.Surface2 else NothingColors.Surface1)
            .border(
                1.dp,
                if (granted) NothingColors.White.copy(alpha = 0.45f) else NothingColors.Hairline,
                RoundedCornerShape(20.dp)
            )
            .clickable(
                interactionSource = inter,
                indication = null,
                onClick = {
                    performCrispHaptic(context, false)
                    onClick()
                }
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (granted) NothingColors.White else NothingColors.Surface2)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.Check else icon,
                contentDescription = null,
                tint = if (granted) NothingColors.Black else NothingColors.White,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = NothingFonts.Sans,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = NothingColors.White
            )
            Text(
                text = subtitle,
                fontFamily = NothingFonts.Mono,
                fontSize = 10.sp,
                color = NothingColors.TextDim
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (granted) "OK" else "ALLOW",
            fontFamily = NothingFonts.Mono,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.1.sp,
            color = if (granted) NothingColors.Black else NothingColors.White,
            modifier = Modifier
                .clip(CircleShape)
                .background(if (granted) NothingColors.Yellow else NothingColors.Surface3)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

package com.brainguard.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.R
import com.brainguard.app.ui.components.BrainMascot
import com.brainguard.app.ui.components.Cream3DButton
import com.brainguard.app.ui.components.ExpressiveSegmentedSurface
import com.brainguard.app.ui.components.ExpressiveWaveProgress
import com.brainguard.app.ui.components.SegmentPosition
import com.brainguard.app.ui.theme.BrainColors
import com.brainguard.app.util.PermissionUtils

/**
 * Fast, skippable, zero-paywall onboarding — upgraded with M3E segmented steps and wavy setup progress.
 */
@Composable
fun OnboardingScreen(
    accessibilityOk: Boolean,
    overlayOk: Boolean,
    batteryOk: Boolean,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val isDefaultWarm = scheme.primary == BrainColors.CreamTop
    val grantedCount = listOf(accessibilityOk, overlayOk, batteryOk).count { it }
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .background(
                Brush.radialGradient(
                    colors = if (isDefaultWarm) {
                        listOf(BrainColors.AmbientGlow, Color.Transparent)
                    } else {
                        listOf(scheme.primaryContainer.copy(alpha = 0.45f), Color.Transparent)
                    },
                    radius = 700f
                )
            )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(top = 18.dp, bottom = 12.dp)
            ) {
                Spacer(Modifier.height(10.dp))
                BrainMascot(
                    drawableRes = R.drawable.brain_healthy,
                    size = 148.dp,
                    showShadow = true,
                    showSparkles = true
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Welcome to Monk App",
                    color = scheme.onSurface,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Count every reel, block Reels & full apps, and keep your streak — free with zero ads. Sign in only if you want Friends.",
                    color = scheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(18.dp))

                ExpressiveWaveProgress(
                    progress = grantedCount / 3f,
                    color = if (grantedCount == 3) BrainColors.HealthyGreen else scheme.primary,
                    trackColor = scheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "$grantedCount of 3 setup steps enabled",
                    color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
                    PermissionStepRow(
                        position = SegmentPosition.FIRST,
                        icon = Icons.Rounded.Shield,
                        title = "Accessibility service",
                        subtitle = "Detects Reels/Shorts & enforces blocks",
                        granted = accessibilityOk,
                        onClick = { PermissionUtils.openAccessibilitySettings(context) }
                    )
                    PermissionStepRow(
                        position = SegmentPosition.MIDDLE,
                        icon = Icons.Rounded.Layers,
                        title = "Display over other apps",
                        subtitle = "Shows the live counter pill & lock shield",
                        granted = overlayOk,
                        onClick = { PermissionUtils.openOverlaySettings(context) }
                    )
                    PermissionStepRow(
                        position = SegmentPosition.LAST,
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "Unrestricted battery",
                        subtitle = "Prevents Android killing tracking overnight",
                        granted = batteryOk,
                        onClick = { PermissionUtils.requestIgnoreBatteryOptimizations(context) }
                    )
                }
            }

            // Pinned CTA always stays clearly above 3-button or gesture navigation bars
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 18.dp)
            ) {
                Cream3DButton(
                    text = if (accessibilityOk && overlayOk) "Start tracking" else "Continue to app",
                    onClick = onDone
                )
            }
        }
    }
}

@Composable
private fun PermissionStepRow(
    position: SegmentPosition,
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    ExpressiveSegmentedSurface(
        position = position,
        onClick = onClick,
        containerColor = if (granted) BrainColors.HealthyGreen.copy(alpha = 0.12f) else scheme.surfaceContainerLow
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (granted) BrainColors.HealthyGreen.copy(alpha = 0.22f) else scheme.surfaceContainerHigh)
            ) {
                Icon(
                    imageVector = if (granted) Icons.Rounded.Check else icon,
                    contentDescription = null,
                    tint = if (granted) BrainColors.HealthyGreen else scheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = scheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = scheme.onSurfaceVariant.copy(alpha = 0.72f), fontSize = 12.sp)
            }
            Text(
                text = if (granted) "Done" else "Enable",
                color = if (granted) BrainColors.HealthyGreen else scheme.onPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (granted) BrainColors.HealthyGreen.copy(alpha = 0.18f) else scheme.primary)
                    .padding(horizontal = 13.dp, vertical = 6.dp)
            )
        }
    }
}

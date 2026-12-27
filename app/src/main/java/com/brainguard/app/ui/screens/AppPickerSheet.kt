package com.brainguard.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.data.AppBucket
import com.brainguard.app.data.AppInfo
import com.brainguard.app.ui.components.Cream3DButton
import com.brainguard.app.ui.components.ExpressiveSegmentedSurface
import com.brainguard.app.ui.components.SegmentPosition
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.BrainColors
import com.brainguard.app.util.InstalledAppsHelper

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppPickerSheet(
    bucket: AppBucket,
    currentlySelectedPackages: Set<String>,
    lockedPackages: Set<String>,
    onConfirm: (List<AppInfo>) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val backInteraction = remember { MutableInteractionSource() }

    var allApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    var selectedPkgs by remember(currentlySelectedPackages, lockedPackages) {
        mutableStateOf(currentlySelectedPackages + lockedPackages)
    }

    LaunchedEffect(Unit) {
        allApps = InstalledAppsHelper.getLaunchableApps(context)
    }

    val filtered = remember(allApps, search) {
        if (search.isBlank()) allApps
        else allApps.filter {
            it.label.contains(search, ignoreCase = true) ||
                it.packageName.contains(search, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 12.dp)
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
            Column {
                Text(
                    text = bucket.title,
                    color = scheme.onSurface,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${selectedPkgs.size} selected · ${bucket.subtitle}",
                    color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                    fontSize = 11.5.sp
                )
            }
        }

        if (lockedPackages.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BrainColors.WarningOrange.copy(alpha = 0.14f))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Lock, null, tint = BrainColors.WarningOrange, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Nap Mode is active — locked apps can't be unchecked until the timer ends. You can still add more.",
                    color = scheme.primary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search installed apps…", color = scheme.onSurfaceVariant.copy(alpha = 0.65f)) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = scheme.onSurfaceVariant) },
            singleLine = true,
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = scheme.primary,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = scheme.surfaceContainerHigh,
                unfocusedContainerColor = scheme.surfaceContainerLow,
                focusedTextColor = scheme.onSurface,
                unfocusedTextColor = scheme.onSurface
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.5.dp)
        ) {
            itemsIndexed(
                items = filtered,
                key = { _, app -> app.packageName },
                contentType = { _, _ -> "app_row" }
            ) { idx, app ->
                val isLocked = app.packageName in lockedPackages
                val isSelected = app.packageName in selectedPkgs || isLocked
                val iconBitmap = remember(app.packageName) {
                    InstalledAppsHelper.getAppIcon(context, app.packageName)?.toSafeBitmap()
                }
                val rowColor by animateColorAsState(
                    targetValue = when {
                        isLocked -> BrainColors.WarningOrange.copy(alpha = 0.14f)
                        isSelected -> scheme.primaryContainer.copy(alpha = 0.55f)
                        else -> scheme.surfaceContainerLow
                    },
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "appRowBg"
                )
                ExpressiveSegmentedSurface(
                    position = SegmentPosition.of(filtered.size, idx),
                    containerColor = rowColor,
                    enabled = !isLocked,
                    onClick = {
                        selectedPkgs = if (isSelected) selectedPkgs - app.packageName
                        else selectedPkgs + app.packageName
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp)
                    ) {
                        if (iconBitmap != null) {
                            Image(
                                bitmap = iconBitmap.asImageBitmap(),
                                contentDescription = app.label,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(scheme.surfaceContainerHigh)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                color = scheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isLocked) "Locked until Nap Mode ends" else app.packageName,
                                color = if (isLocked) BrainColors.WarningOrange else scheme.onSurfaceVariant.copy(alpha = 0.65f),
                                fontSize = 11.sp
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isLocked -> BrainColors.WarningOrange
                                        isSelected -> scheme.primary
                                        else -> Color.Transparent
                                    }
                                )
                                .border(
                                    1.5.dp,
                                    when {
                                        isLocked -> BrainColors.WarningOrange
                                        isSelected -> scheme.primary
                                        else -> scheme.onSurfaceVariant.copy(alpha = 0.55f)
                                    },
                                    CircleShape
                                )
                        ) {
                            when {
                                isLocked -> Icon(
                                    Icons.Rounded.Lock,
                                    null,
                                    tint = BrainColors.EspressoInk,
                                    modifier = Modifier.size(14.dp)
                                )
                                isSelected -> Icon(
                                    Icons.Rounded.Check,
                                    null,
                                    tint = scheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Cream3DButton(
            text = "Save ${selectedPkgs.size} app${if (selectedPkgs.size == 1) "" else "s"}",
            onClick = {
                val chosen = allApps.filter { it.packageName in selectedPkgs }
                onConfirm(chosen)
            }
        )
        Spacer(
            Modifier
                .navigationBarsPadding()
                .height(20.dp)
        )
    }
}

private fun Drawable.toSafeBitmap(): Bitmap {
    val size = 96
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    setBounds(0, 0, size, size)
    draw(canvas)
    return bmp
}

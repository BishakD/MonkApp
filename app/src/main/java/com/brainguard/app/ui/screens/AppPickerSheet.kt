package com.brainguard.app.ui.screens

import android.annotation.SuppressLint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.data.AppBucket
import com.brainguard.app.data.AppInfo
import com.brainguard.app.ui.components.NothingButtonStyle
import com.brainguard.app.ui.components.NothingPillButton
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.ui.theme.NothingMotion
import com.brainguard.app.util.InstalledAppsHelper

@Composable
fun AppPickerSheet(
    bucket: AppBucket,
    currentlySelectedPackages: Set<String>,
    lockedPackages: Set<String>,
    onConfirm: (List<AppInfo>) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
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
            .background(NothingColors.Black)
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
                    .size(44.dp)
                    .expressivePressScale(backInteraction, NothingMotion.PRESS_SCALE)
                    .clip(CircleShape)
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.Hairline, CircleShape)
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
                Icon(Icons.Rounded.ChevronLeft, "Back", tint = NothingColors.White)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = bucket.title,
                    fontFamily = NothingFonts.Heading,
                    color = NothingColors.White,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Normal
                )
                Text(
                    text = "${selectedPkgs.size} selected · ${bucket.subtitle}",
                    fontFamily = NothingFonts.Mono,
                    color = NothingColors.TextDim,
                    fontSize = 10.5.sp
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
                    .background(NothingColors.YellowSubtle)
                    .border(1.dp, NothingColors.Yellow.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Lock, null, tint = NothingColors.Yellow, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Nap Mode is active — locked apps can't be unchecked until the timer ends. You can still add more.",
                    fontFamily = NothingFonts.Sans,
                    color = NothingColors.White,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = {
                Text(
                    "Search installed apps…",
                    fontFamily = NothingFonts.Sans,
                    color = NothingColors.TextDim
                )
            },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = NothingColors.GreyDim) },
            singleLine = true,
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NothingColors.White,
                unfocusedBorderColor = NothingColors.Hairline,
                focusedContainerColor = NothingColors.Surface1,
                unfocusedContainerColor = NothingColors.Surface1,
                focusedTextColor = NothingColors.White,
                unfocusedTextColor = NothingColors.White,
                cursorColor = NothingColors.White
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = filtered,
                key = { _, app -> app.packageName },
                contentType = { _, _ -> "app_row" }
            ) { _, app ->
                val isLocked = app.packageName in lockedPackages
                val isSelected = app.packageName in selectedPkgs || isLocked
                val iconBitmap by rememberAsyncAppIcon(app.packageName)
                val rowColor by animateColorAsState(
                    targetValue = when {
                        isLocked -> NothingColors.YellowSubtle
                        isSelected -> NothingColors.Surface2
                        else -> NothingColors.Surface1
                    },
                    animationSpec = tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase),
                    label = "appRowBg"
                )
                val rowBorder = when {
                    isLocked -> NothingColors.Yellow.copy(alpha = 0.45f)
                    isSelected -> NothingColors.HairlineStrong
                    else -> NothingColors.Hairline
                }
                val rowShape = RoundedCornerShape(18.dp)
                val rowInteraction = remember(app.packageName) { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .expressivePressScale(rowInteraction, 0.985f)
                        .clip(rowShape)
                        .background(rowColor)
                        .border(1.dp, rowBorder, rowShape)
                        .clickable(
                            enabled = !isLocked,
                            interactionSource = rowInteraction,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, strong = false)
                                selectedPkgs = if (isSelected) selectedPkgs - app.packageName
                                else selectedPkgs + app.packageName
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 13.dp)
                ) {
                    val loadedIcon = iconBitmap
                    if (loadedIcon != null) {
                        Image(
                            bitmap = loadedIcon,
                            contentDescription = app.label,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(NothingColors.Surface2)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            fontFamily = NothingFonts.Sans,
                            color = NothingColors.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isLocked) "Locked until Nap Mode ends" else app.packageName,
                            fontFamily = NothingFonts.Mono,
                            color = if (isLocked) NothingColors.Yellow else NothingColors.TextDim,
                            fontSize = 10.sp
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isLocked -> NothingColors.Yellow
                                    isSelected -> NothingColors.White
                                    else -> Color.Transparent
                                }
                            )
                            .border(
                                1.5.dp,
                                when {
                                    isLocked -> NothingColors.Yellow
                                    isSelected -> NothingColors.White
                                    else -> NothingColors.TextDim
                                },
                                CircleShape
                            )
                    ) {
                        when {
                            isLocked -> Icon(
                                Icons.Rounded.Lock,
                                null,
                                tint = NothingColors.Black,
                                modifier = Modifier.size(14.dp)
                            )
                            isSelected -> Icon(
                                Icons.Rounded.Check,
                                null,
                                tint = NothingColors.Black,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        NothingPillButton(
            text = "Save ${selectedPkgs.size} app${if (selectedPkgs.size == 1) "" else "s"}",
            style = NothingButtonStyle.PRIMARY_INVERTED,
            height = 52.dp,
            strongHaptic = true,
            onClick = {
                val chosen = allApps.filter { it.packageName in selectedPkgs }
                onConfirm(chosen)
            },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(
            Modifier
                .navigationBarsPadding()
                .height(20.dp)
        )
    }
}

// compose-runtime 1.7.6 K1 UAST detector falsely flags `value = ...` inside produceState under Kotlin 2.0
@SuppressLint("ProduceStateDoesNotAssignValue")
@Composable
private fun rememberAsyncAppIcon(packageName: String): androidx.compose.runtime.State<ImageBitmap?> {
    val context = LocalContext.current
    val cachedIcon = remember(packageName) {
        InstalledAppsHelper.getCachedAppIcon(packageName)
    }
    return produceState<ImageBitmap?>(
        initialValue = cachedIcon,
        key1 = packageName
    ) {
        value = cachedIcon ?: InstalledAppsHelper.loadAppIconBitmap(context, packageName)
    }
}

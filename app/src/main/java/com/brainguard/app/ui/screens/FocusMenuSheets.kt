package com.brainguard.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.brainguard.app.pomodoro.AmbientSoundManager
import com.brainguard.app.pomodoro.AmbientSoundState
import com.brainguard.app.pomodoro.AmbientStarterMix
import com.brainguard.app.pomodoro.PomodoroSchedule
import com.brainguard.app.ui.components.NothingBracketBadge
import com.brainguard.app.ui.components.NothingButtonStyle
import com.brainguard.app.ui.components.NothingPillButton
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.ui.theme.NothingMotion
import kotlinx.coroutines.delay

@Composable
private fun DialogHeader(
    title: String,
    badge: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                fontFamily = NothingFonts.Heading,
                fontSize = 26.sp,
                fontWeight = FontWeight.Normal,
                color = NothingColors.White
            )
            if (badge != null) {
                NothingBracketBadge(text = badge)
            }
        }
        val closeInt = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .expressivePressScale(closeInt, 0.90f)
                .clip(CircleShape)
                .background(NothingColors.Surface2)
                .border(1.dp, NothingColors.Hairline, CircleShape)
                .clickable(interactionSource = closeInt, indication = null) {
                    performCrispHaptic(context, false)
                    onDismiss()
                }
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close",
                tint = NothingColors.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * "Your Presets" modal matching Nothing OS AMOLED design language:
 * - Lets you save the currently active multi-track blend as a custom preset.
 * - Lists custom saved presets (Play / Delete) and the 3 built-in mixes.
 */
@Composable
fun YourPresetsDialog(
    ambientSoundManager: AmbientSoundManager,
    ambientState: AmbientSoundState,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var presetName by remember { mutableStateOf("") }
    val visibleStarters = ambientSoundManager.visibleStarterMixes(ambientState)
    val totalCount = visibleStarters.size + ambientState.customPresets.size

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = NothingColors.Surface1,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .border(1.dp, NothingColors.HairlineStrong, RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                DialogHeader(
                    title = "Your Presets",
                    badge = "$totalCount",
                    onDismiss = onDismiss
                )

                if (ambientState.hasActiveSound) {
                    Spacer(Modifier.height(18.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(NothingColors.Black)
                                .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                                .padding(horizontal = 16.dp)
                        ) {
                            if (presetName.isEmpty()) {
                                Text(
                                    text = "Name current mix...",
                                    fontFamily = NothingFonts.Sans,
                                    fontSize = 13.5.sp,
                                    color = NothingColors.TextDim
                                )
                            }
                            BasicTextField(
                                value = presetName,
                                onValueChange = { if (it.length <= 28) presetName = it },
                                singleLine = true,
                                cursorBrush = SolidColor(NothingColors.White),
                                textStyle = TextStyle(
                                    fontFamily = NothingFonts.Sans,
                                    fontSize = 14.sp,
                                    color = NothingColors.White
                                ),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (ambientSoundManager.saveCurrentAsPreset(presetName)) {
                                            performCrispHaptic(context, true)
                                            presetName = ""
                                        }
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        NothingPillButton(
                            text = "Save",
                            onClick = {
                                if (ambientSoundManager.saveCurrentAsPreset(presetName)) {
                                    performCrispHaptic(context, true)
                                    presetName = ""
                                }
                            },
                            style = NothingButtonStyle.PRIMARY_INVERTED,
                            height = 44.dp,
                            modifier = Modifier.width(78.dp)
                        )
                    }
                }

                if (ambientState.customPresets.isNotEmpty()) {
                    var openPresetId by remember { mutableStateOf<String?>(null) }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "SAVED",
                        fontFamily = NothingFonts.Sans,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.4.sp,
                        color = NothingColors.TextDim
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(
                                animationSpec = tween(
                                    durationMillis = NothingMotion.EXPAND_MS,
                                    easing = NothingMotion.DecelEase
                                )
                            )
                    ) {
                        ambientState.customPresets.forEach { preset ->
                            key(preset.id) {
                                val isThisPlaying = ambientState.activeMixId == preset.id && ambientState.isPlaying
                                SwipeablePlaylistRow(
                                    itemKey = preset.id,
                                    isOpen = openPresetId == preset.id,
                                    onOpenChange = { open ->
                                        openPresetId = if (open) preset.id
                                        else if (openPresetId == preset.id) null
                                        else openPresetId
                                    },
                                    cornerRadius = 14.dp,
                                    revealCornerRadius = 14.dp,
                                    backgroundColor = if (isThisPlaying) NothingColors.Surface3 else NothingColors.Black,
                                    onClick = {
                                        if (openPresetId != null) {
                                            openPresetId = null
                                        } else {
                                            performCrispHaptic(context, true)
                                            if (ambientState.activeMixId == preset.id && ambientState.isPlaying) {
                                                ambientSoundManager.togglePlayPause()
                                            } else {
                                                ambientSoundManager.playMix(preset)
                                            }
                                            onDismiss()
                                        }
                                    },
                                    onDelete = {
                                        if (openPresetId == preset.id) openPresetId = null
                                        ambientSoundManager.deleteCustomPreset(preset.id)
                                    }
                                ) {
                                    PresetTileContent(
                                        preset = preset,
                                        isPlaying = isThisPlaying
                                    )
                                }
                            }
                        }
                    }
                }

                if (visibleStarters.isNotEmpty()) {
                    var openStarterId by remember { mutableStateOf<String?>(null) }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "STARTER MIXES",
                        fontFamily = NothingFonts.Sans,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.4.sp,
                        color = NothingColors.TextDim
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(
                                animationSpec = tween(
                                    durationMillis = NothingMotion.EXPAND_MS,
                                    easing = NothingMotion.DecelEase
                                )
                            )
                    ) {
                        visibleStarters.forEach { mix ->
                            key(mix.id) {
                                val isThisPlaying = ambientState.activeMixId == mix.id && ambientState.isPlaying
                                SwipeablePlaylistRow(
                                    itemKey = mix.id,
                                    isOpen = openStarterId == mix.id,
                                    onOpenChange = { open ->
                                        openStarterId = if (open) mix.id
                                        else if (openStarterId == mix.id) null
                                        else openStarterId
                                    },
                                    cornerRadius = 14.dp,
                                    revealCornerRadius = 14.dp,
                                    backgroundColor = if (isThisPlaying) NothingColors.Surface3 else NothingColors.Black,
                                    onClick = {
                                        if (openStarterId != null) {
                                            openStarterId = null
                                        } else {
                                            performCrispHaptic(context, true)
                                            if (ambientState.activeMixId == mix.id && ambientState.isPlaying) {
                                                ambientSoundManager.togglePlayPause()
                                            } else {
                                                ambientSoundManager.playMix(mix)
                                            }
                                            onDismiss()
                                        }
                                    },
                                    onDelete = {
                                        if (openStarterId == mix.id) openStarterId = null
                                        ambientSoundManager.deleteMix(mix.id)
                                    }
                                ) {
                                    PresetTileContent(
                                        preset = mix,
                                        isPlaying = isThisPlaying
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetTileContent(
    preset: AmbientStarterMix,
    isPlaying: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = preset.name,
                fontFamily = NothingFonts.Sans,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = NothingColors.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = preset.description,
                fontFamily = NothingFonts.Sans,
                fontSize = 12.sp,
                color = NothingColors.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (isPlaying) NothingColors.White else NothingColors.Surface2)
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = if (isPlaying) NothingColors.Black else NothingColors.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PresetTileRow(
    preset: AmbientStarterMix,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val rowInt = remember(preset.id) { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isPlaying) NothingColors.Surface3 else NothingColors.Black)
            .clickable(interactionSource = rowInt, indication = null, onClick = onPlay)
    ) {
        Box(modifier = Modifier.weight(1f)) {
            PresetTileContent(preset = preset, isPlaying = isPlaying)
        }
        if (onDelete != null) {
            val delInt = remember(preset.id) { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(34.dp)
                    .clickable(interactionSource = delInt, indication = null, onClick = onDelete)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete preset",
                    tint = NothingColors.TextDim,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Functional Sleep Timer modal matching Nothing OS AMOLED design language.
 * Fades out and pauses all ambient soundtracks cleanly when the countdown ends.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerDialog(
    ambientSoundManager: AmbientSoundManager,
    ambientState: AmbientSoundState,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedMinutes by remember { mutableIntStateOf(30) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val endMillis = ambientState.sleepTimerEndMillis

    LaunchedEffect(endMillis) {
        while (endMillis != null) {
            nowMillis = System.currentTimeMillis()
            if (nowMillis >= endMillis) break
            delay(1000L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = NothingColors.Surface1,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .border(1.dp, NothingColors.HairlineStrong, RoundedCornerShape(26.dp))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                DialogHeader(
                    title = "Sleep Timer",
                    badge = if (endMillis != null) "ACTIVE" else null,
                    onDismiss = onDismiss
                )

                Spacer(Modifier.height(22.dp))

                if (endMillis != null) {
                    val rem = (endMillis - nowMillis).coerceAtLeast(0L)
                    Text(
                        text = PomodoroSchedule.formatClock(rem),
                        fontFamily = NothingFonts.DotMatrix,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Medium,
                        color = NothingColors.White
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "SOUNDS WILL FADE OUT AUTOMATICALLY",
                        fontFamily = NothingFonts.Sans,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.2.sp,
                        color = NothingColors.TextDim
                    )
                    Spacer(Modifier.height(22.dp))
                    NothingPillButton(
                        text = "Cancel timer",
                        onClick = {
                            performCrispHaptic(context, true)
                            ambientSoundManager.cancelSleepTimer()
                            onDismiss()
                        },
                        style = NothingButtonStyle.DESTRUCTIVE_RED,
                        height = 46.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        val decInt = remember { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .expressivePressScale(decInt, 0.90f)
                                .clip(CircleShape)
                                .background(NothingColors.Black)
                                .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                                .clickable(interactionSource = decInt, indication = null) {
                                    performCrispHaptic(context, false)
                                    selectedMinutes = (selectedMinutes - 5).coerceAtLeast(5)
                                }
                        ) {
                            Icon(Icons.Rounded.Remove, "Decrease", tint = NothingColors.White, modifier = Modifier.size(20.dp))
                        }

                        Text(
                            text = "${selectedMinutes}m",
                            fontFamily = NothingFonts.DotMatrix,
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Medium,
                            color = NothingColors.White
                        )

                        val incInt = remember { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .expressivePressScale(incInt, 0.90f)
                                .clip(CircleShape)
                                .background(NothingColors.Black)
                                .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                                .clickable(interactionSource = incInt, indication = null) {
                                    performCrispHaptic(context, false)
                                    selectedMinutes = (selectedMinutes + 5).coerceAtMost(240)
                                }
                        ) {
                            Icon(Icons.Rounded.Add, "Increase", tint = NothingColors.White, modifier = Modifier.size(20.dp))
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    val quickPresets = listOf(15, 30, 45, 60, 90, 120)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        quickPresets.forEach { mins ->
                            val selected = selectedMinutes == mins
                            val chipInt = remember(mins) { MutableInteractionSource() }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(34.dp)
                                    .expressivePressScale(chipInt, 0.94f)
                                    .clip(CircleShape)
                                    .background(if (selected) NothingColors.White else NothingColors.Black)
                                    .border(
                                        1.dp,
                                        if (selected) NothingColors.White else NothingColors.HairlineStrong,
                                        CircleShape
                                    )
                                    .clickable(interactionSource = chipInt, indication = null) {
                                        performCrispHaptic(context, false)
                                        selectedMinutes = mins
                                    }
                                    .padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = "${mins}m",
                                    fontFamily = NothingFonts.Sans,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (selected) NothingColors.Black else NothingColors.GreyDim
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    NothingPillButton(
                        text = "Start timer",
                        onClick = {
                            performCrispHaptic(context, true)
                            ambientSoundManager.startSleepTimer(selectedMinutes)
                            onDismiss()
                        },
                        style = NothingButtonStyle.PRIMARY_INVERTED,
                        height = 46.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Minimal persistent Todo Checklist modal matching Nothing OS AMOLED design language.
 */
@Composable
fun TodoChecklistDialog(
    ambientSoundManager: AmbientSoundManager,
    ambientState: AmbientSoundState,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }
    val doneCount = ambientState.todos.count { it.done }
    val isAtLimit = ambientState.todos.size >= AmbientSoundManager.MAX_TODOS

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = NothingColors.Surface1,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .border(1.dp, NothingColors.HairlineStrong, RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                DialogHeader(
                    title = "Todo Checklist",
                    badge = "${ambientState.todos.size}/${AmbientSoundManager.MAX_TODOS}",
                    onDismiss = onDismiss
                )

                Spacer(Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(NothingColors.Black)
                            .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                            .padding(horizontal = 16.dp)
                    ) {
                        if (draft.isEmpty()) {
                            Text(
                                text = if (isAtLimit) "Max 5 tasks reached" else "Add a task...",
                                fontFamily = NothingFonts.Sans,
                                fontSize = 14.sp,
                                color = NothingColors.TextDim
                            )
                        }
                        BasicTextField(
                            value = draft,
                            onValueChange = { if (it.length <= 120) draft = it },
                            enabled = !isAtLimit,
                            singleLine = true,
                            cursorBrush = SolidColor(NothingColors.White),
                            textStyle = TextStyle(
                                fontFamily = NothingFonts.Sans,
                                fontSize = 14.sp,
                                color = NothingColors.White
                            ),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (!isAtLimit && draft.isNotBlank()) {
                                        performCrispHaptic(context, true)
                                        ambientSoundManager.addTodo(draft)
                                        draft = ""
                                    }
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    val addInt = remember { MutableInteractionSource() }
                    val canAdd = !isAtLimit && draft.isNotBlank()
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .then(if (canAdd) Modifier.expressivePressScale(addInt, 0.90f) else Modifier)
                            .clip(CircleShape)
                            .background(if (isAtLimit) NothingColors.Surface2 else NothingColors.White)
                            .clickable(
                                enabled = !isAtLimit,
                                interactionSource = addInt,
                                indication = null
                            ) {
                                if (draft.isNotBlank()) {
                                    performCrispHaptic(context, true)
                                    ambientSoundManager.addTodo(draft)
                                    draft = ""
                                }
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add task",
                            tint = if (isAtLimit) NothingColors.TextDim else NothingColors.Black,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (ambientState.todos.isEmpty()) {
                    Text(
                        text = "No tasks yet.",
                        fontFamily = NothingFonts.Sans,
                        fontSize = 14.sp,
                        color = NothingColors.TextDim,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                    ) {
                        items(
                            items = ambientState.todos,
                            key = { it.id },
                            contentType = { "todo_item" }
                        ) { item ->
                            val rowInt = remember(item.id) { MutableInteractionSource() }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(NothingColors.Black)
                                    .clickable(interactionSource = rowInt, indication = null) {
                                        performCrispHaptic(context, false)
                                        ambientSoundManager.toggleTodo(item.id)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(if (item.done) NothingColors.White else Color.Transparent)
                                        .border(
                                            width = 1.5.dp,
                                            color = if (item.done) NothingColors.White else NothingColors.GreyDim,
                                            shape = CircleShape
                                        )
                                ) {
                                    if (item.done) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Done",
                                            tint = NothingColors.Black,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = item.text,
                                    fontFamily = NothingFonts.Sans,
                                    fontSize = 14.5.sp,
                                    color = if (item.done) NothingColors.TextDim else NothingColors.White,
                                    textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                val delInt = remember(item.id) { MutableInteractionSource() }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clickable(interactionSource = delInt, indication = null) {
                                            performCrispHaptic(context, false)
                                            ambientSoundManager.deleteTodo(item.id)
                                        }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Delete task",
                                        tint = NothingColors.TextDim,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (doneCount > 0) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(thickness = 0.75.dp, color = NothingColors.Hairline)
                        Spacer(Modifier.height(12.dp))
                        NothingPillButton(
                            text = "Clear done ($doneCount)",
                            onClick = {
                                performCrispHaptic(context, false)
                                ambientSoundManager.clearCompletedTodos()
                            },
                            style = NothingButtonStyle.GHOST_HAIRLINE,
                            height = 40.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

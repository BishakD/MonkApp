package com.brainguard.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.brainguard.app.pomodoro.AmbientSoundItem
import com.brainguard.app.pomodoro.PomodoroActiveState
import com.brainguard.app.pomodoro.PomodoroPhase
import com.brainguard.app.pomodoro.PomodoroPreset
import com.brainguard.app.pomodoro.PomodoroSchedule
import com.brainguard.app.pomodoro.PomodoroStatus
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.ui.theme.NothingMotion
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val CategoryStemBrush: Brush = Brush.verticalGradient(
    listOf(Color.Transparent, NothingColors.HairlineStrong)
)

internal val AmbientSharpShape = RoundedCornerShape(2.dp)
private val SelectedCardBorder = NothingColors.White
private val InactiveCardBg = NothingColors.Surface1
private val ActiveCardBg = Color(0xFF242424)
private val ErrorCardBorder = NothingColors.Red.copy(alpha = 0.65f)
private val SliderTrackEnabled = Color(0xFF3F3F46)
private val SliderTrackDisabled = Color(0xFF27272A)
private val SliderThumbDisabled = Color(0xFF52525B)
private val SearchDropdownShape = AmbientSharpShape

private var cachedHatchBrush: ShaderBrush? = null
private var cachedHatchKey: Long = -1L

/**
 * Rasterizes a single seamless diagonal hatch tile once per density and reuses it across
 * every inactive [MoodistSoundCard] so scrolling draws 1 textured quad instead of ~25 AA paths.
 */
private fun getDiagonalHatchBrush(stepPx: Float, strokePx: Float): ShaderBrush {
    val tilePx = stepPx.roundToInt().coerceAtLeast(2)
    val strokeQ = (strokePx * 100f).roundToInt().coerceAtLeast(1)
    val key = (tilePx.toLong() shl 32) or (strokeQ.toLong() and 0xFFFFFFFFL)
    val existing = cachedHatchBrush
    if (existing != null && cachedHatchKey == key) return existing

    val bitmap = Bitmap.createBitmap(tilePx, tilePx, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(0x14, 0xFF, 0xFF, 0xFF)
        strokeWidth = strokePx
        style = android.graphics.Paint.Style.STROKE
        strokeCap = android.graphics.Paint.Cap.BUTT
    }
    val s = tilePx.toFloat()
    // Slope -1 diagonals: x + y = k * s (k = 0, 1, 2) so AA edges tile seamlessly in X and Y.
    for (k in 0..2) {
        val c = k * s
        canvas.drawLine(-s, c + s, c + s, -s, paint)
    }
    val shader = ImageShader(
        image = bitmap.asImageBitmap(),
        tileModeX = TileMode.Repeated,
        tileModeY = TileMode.Repeated
    )
    return ShaderBrush(shader).also {
        cachedHatchKey = key
        cachedHatchBrush = it
    }
}

/**
 * Moodist-style centered category header with optional vertical hairline stem, circular #1C1C1C
 * icon badge, and centered category title.
 */
@Composable
fun MoodistCategoryHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    stemHeight: Dp = 32.dp,
    topSpacing: Dp = 0.dp
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = topSpacing, bottom = 14.dp)
    ) {
        if (stemHeight > 0.dp) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(stemHeight)
                    .background(CategoryStemBrush)
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(NothingColors.Surface2)
                .border(1.dp, NothingColors.HairlineStrong, CircleShape)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NothingColors.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            fontFamily = NothingFonts.Fraunces,
            fontSize = 23.sp,
            fontWeight = FontWeight.Normal,
            color = NothingColors.White,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Sharp-cornered rectangular search bar matching the Ambient Sounds catalog grid:
 * #141414 fill, 1.dp White@0.16f border, 2.dp corners, Space Mono placeholder, and trailing Search/Clear icon.
 */
@Composable
fun AmbientSharpSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search 84 sounds..."
) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(AmbientSharpShape)
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.HairlineStrong, AmbientSharpShape)
            .padding(horizontal = 14.dp)
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier.weight(1f)
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    fontFamily = NothingFonts.Mono,
                    fontSize = 12.5.sp,
                    color = NothingColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(NothingColors.White),
                textStyle = TextStyle(
                    fontFamily = NothingFonts.Sans,
                    fontSize = 14.sp,
                    color = NothingColors.White
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.width(8.dp))
        if (query.isNotEmpty()) {
            val clearInt = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clickable(
                        interactionSource = clearInt,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context, false)
                            onQueryChange("")
                        }
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = NothingColors.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = NothingColors.GreyDim,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/**
 * Sharp-cornered Moodist ambient sound card adapted for pure AMOLED:
 * - Left 44.dp icon strip with cached diagonal hairline hatch tile (inactive) that flips
 *   to solid white (#FFFFFF) with black icon when active.
 * - Inactive: #141414 fill with hairline border; Active: #242424 fill with crisp #FFFFFF border.
 * - Right side shows title, heart favorite toggle, and crisp minimal volume slider.
 */
@Composable
fun MoodistSoundCard(
    item: AmbientSoundItem,
    isSelected: Boolean,
    isLoading: Boolean,
    isError: Boolean,
    isFavorite: Boolean,
    volume: Float,
    onToggle: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onVolumeChange: (String, Float) -> Unit,
    modifier: Modifier = Modifier,
    isLimitReached: Boolean = false
) {
    val context = LocalContext.current
    val isCapBlocked = !isSelected && isLimitReached
    val cardBorderColor = when {
        isError -> ErrorCardBorder
        isSelected -> SelectedCardBorder
        else -> NothingColors.Hairline
    }
    val cardBg = if (isSelected) ActiveCardBg else InactiveCardBg
    val iconTint = if (isSelected) NothingColors.Black else NothingColors.TextDim
    val titleColor = if (isSelected) NothingColors.White else NothingColors.GreyDim

    Row(
        modifier = modifier
            .height(86.dp)
            .graphicsLayer { alpha = if (isCapBlocked) 0.42f else 1f }
            .clip(AmbientSharpShape)
            .background(cardBg)
            .border(1.dp, cardBorderColor, AmbientSharpShape)
            .clickable(
                interactionSource = null,
                indication = null,
                onClick = {
                    if (!isCapBlocked) {
                        performCrispHaptic(context, strong = false)
                    }
                    onToggle(item.id)
                }
            )
    ) {
        // Left icon strip with shared cached diagonal hatch ShaderBrush when inactive
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(44.dp)
                .fillMaxHeight()
                .then(
                    if (!isSelected) {
                        Modifier.drawBehind {
                            drawRect(brush = getDiagonalHatchBrush(6.dp.toPx(), 1.dp.toPx()))
                        }
                    } else {
                        Modifier.background(NothingColors.White)
                    }
                )
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator(
                        color = if (isSelected) NothingColors.Black else NothingColors.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                }
                isError -> {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = "Failed to load",
                        tint = NothingColors.Red,
                        modifier = Modifier.size(19.dp)
                    )
                }
                else -> {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Hairline vertical divider between icon strip and content
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(cardBorderColor)
        )

        // Right content column: title + favorite heart + slim volume slider
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = item.label,
                    fontFamily = NothingFonts.Sans,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 16.sp,
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 3.dp, end = 2.dp)
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, strong = false)
                                onToggleFavorite(item.id)
                            }
                        )
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFavorite) "Remove ${item.label} from favorites" else "Favorite ${item.label}",
                        tint = if (isFavorite) NothingColors.White else NothingColors.TextDim,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            SlimVolumeSlider(
                soundId = item.id,
                value = volume,
                enabled = isSelected,
                onValueChange = onVolumeChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp)
            )
        }
    }
}

@Composable
internal fun SlimVolumeSlider(
    soundId: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (String, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = value.coerceIn(0f, 1f)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(18.dp)
            .then(
                if (enabled) {
                    Modifier.pointerInput(soundId) {
                        val slop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            val w = size.width.coerceAtLeast(1)
                            var totalX = 0f
                            var totalY = 0f
                            var dragging = false
                            var aborted = false

                            while (true) {
                                val event = awaitPointerEvent()
                                val changes = event.changes
                                var change: PointerInputChange? = null
                                for (i in changes.indices) {
                                    if (changes[i].id == down.id) {
                                        change = changes[i]
                                        break
                                    }
                                }
                                if (change == null) break
                                if (!change.pressed) {
                                    if (!aborted) {
                                        if (!dragging) {
                                            val v = (change.position.x / w).coerceIn(0.05f, 1f)
                                            currentOnValueChange(soundId, v)
                                        }
                                        change.consume()
                                    }
                                    break
                                }
                                if (change.isConsumed && !dragging) {
                                    aborted = true
                                    break
                                }
                                val delta = change.positionChange()
                                totalX += delta.x
                                totalY += delta.y
                                if (!dragging) {
                                    if (abs(totalY) > slop && abs(totalY) > abs(totalX)) {
                                        aborted = true
                                        break
                                    }
                                    if (abs(totalX) > slop && abs(totalX) >= abs(totalY)) {
                                        dragging = true
                                        change.consume()
                                        val v = (change.position.x / w).coerceIn(0.05f, 1f)
                                        currentOnValueChange(soundId, v)
                                    }
                                } else {
                                    change.consume()
                                    val v = (change.position.x / w).coerceIn(0.05f, 1f)
                                    currentOnValueChange(soundId, v)
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackH = 3.dp.toPx()
            val centerY = size.height / 2f
            val thumbR = 5.dp.toPx()
            val usableW = (size.width - thumbR * 2f).coerceAtLeast(1f)
            val thumbX = thumbR + usableW * clamped

            // Background track
            drawLine(
                color = if (enabled) SliderTrackEnabled else SliderTrackDisabled,
                start = Offset(thumbR, centerY),
                end = Offset(size.width - thumbR, centerY),
                strokeWidth = trackH,
                cap = StrokeCap.Round
            )
            // Filled progress track
            if (enabled) {
                drawLine(
                    color = NothingColors.White,
                    start = Offset(thumbR, centerY),
                    end = Offset(thumbX, centerY),
                    strokeWidth = trackH,
                    cap = StrokeCap.Round
                )
            }
            // Circular thumb
            drawCircle(
                color = if (enabled) NothingColors.White else SliderThumbDisabled,
                radius = thumbR,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

@Composable
fun MoodistShowMoreButton(
    expanded: Boolean,
    hasHiddenActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val btnInt = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .padding(top = 14.dp)
            .expressivePressScale(btnInt, 0.95f)
            .clickable(
                interactionSource = btnInt,
                indication = null,
                onClick = {
                    performCrispHaptic(context, strong = false)
                    onClick()
                }
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(34.dp)
                .clip(CircleShape)
                .background(NothingColors.Surface1)
                .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = if (expanded) "Show Less" else "Show More",
                fontFamily = NothingFonts.Sans,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = NothingColors.GreyDim
            )
        }
        if (hasHiddenActive && !expanded) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 4.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(NothingColors.White)
            )
        }
    }
}

/**
 * Top-right magnifying glass button that keeps the exact same 42.dp diameter while
 * expanding horizontally into a pill search bar with live suggestions from all 84 sounds.
 */
@Composable
fun ExpandingFocusSearchBar(
    expanded: Boolean,
    query: String,
    maxExpandedWidth: Dp,
    maxDropdownHeight: Dp,
    allSounds: List<AmbientSoundItem>,
    selectedIds: Set<String>,
    favoriteIds: Set<String>,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectSound: (AmbientSoundItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }

    val targetWidth by animateDpAsState(
        targetValue = if (expanded) maxExpandedWidth else 42.dp,
        animationSpec = tween(durationMillis = NothingMotion.SLIDE_MS, easing = NothingMotion.DecelEase),
        label = "searchPillWidth"
    )

    val filteredSounds = remember(expanded, query, allSounds) {
        if (!expanded) {
            emptyList()
        } else {
            val trimmed = query.trim().lowercase(Locale.ROOT)
            if (trimmed.isEmpty()) {
                allSounds
            } else {
                allSounds.filter { it.searchKey.contains(trimmed) }
            }
        }
    }

    LaunchedEffect(expanded) {
        if (expanded) {
            try {
                focusRequester.requestFocus()
            } catch (_: Throwable) {
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.End,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .width(targetWidth)
                .height(42.dp)
                .clip(CircleShape)
                .background(if (expanded) NothingColors.Surface1 else Color(0x5709090B))
                .border(
                    width = 1.dp,
                    color = if (expanded) NothingColors.HairlineStrong else Color.White.copy(alpha = 0.22f),
                    shape = CircleShape
                )
                .then(
                    if (!expanded) {
                        Modifier.clickable(
                            interactionSource = null,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, strong = false)
                                onExpand()
                            }
                        )
                    } else {
                        Modifier.padding(horizontal = 13.dp)
                    }
                ),
            horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search sounds",
                tint = NothingColors.White,
                modifier = Modifier.size(19.dp)
            )
            if (expanded) {
                Spacer(Modifier.width(9.dp))
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.weight(1f)
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search 84 sounds...",
                            fontFamily = NothingFonts.Sans,
                            fontSize = 14.sp,
                            color = NothingColors.TextDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        cursorBrush = SolidColor(NothingColors.White),
                        textStyle = TextStyle(
                            fontFamily = NothingFonts.Sans,
                            fontSize = 14.sp,
                            color = NothingColors.White
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                filteredSounds.firstOrNull()?.let { onSelectSound(it) }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, strong = false)
                                if (query.isNotEmpty()) onQueryChange("") else onCollapse()
                            }
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear or close search",
                        tint = NothingColors.GreyDim,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        // Live suggestion panel spanning the expanded width
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase)),
            exit = fadeOut(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase))
        ) {
            Column(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .width(maxExpandedWidth)
                    .heightIn(max = maxDropdownHeight)
                    .clip(SearchDropdownShape)
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.HairlineStrong, SearchDropdownShape)
            ) {
                if (filteredSounds.isEmpty()) {
                    Text(
                        text = "No sounds found.",
                        fontFamily = NothingFonts.Sans,
                        fontSize = 13.5.sp,
                        color = NothingColors.GreyDim,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp, horizontal = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        items(
                            items = filteredSounds,
                            key = { "search_${it.id}" },
                            contentType = { "search_result" }
                        ) { sound ->
                            val selected = sound.id in selectedIds
                            val fav = sound.id in favoriteIds
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (selected) NothingColors.Surface2 else Color.Transparent)
                                    .clickable(
                                        interactionSource = null,
                                        indication = null,
                                        onClick = {
                                            performCrispHaptic(context, strong = true)
                                            onSelectSound(sound)
                                        }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) NothingColors.White else NothingColors.Surface2)
                                        .border(1.dp, NothingColors.Hairline, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = sound.icon,
                                        contentDescription = null,
                                        tint = if (selected) NothingColors.Black else NothingColors.GreyDim,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sound.label,
                                        fontFamily = NothingFonts.Sans,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = NothingColors.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = sound.categoryTitle,
                                        fontFamily = NothingFonts.Sans,
                                        fontSize = 11.5.sp,
                                        color = NothingColors.TextDim,
                                        maxLines = 1
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Active",
                                        tint = NothingColors.White,
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .size(16.dp)
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clickable(
                                            interactionSource = null,
                                            indication = null,
                                            onClick = {
                                                performCrispHaptic(context, false)
                                                onToggleFavorite(sound.id)
                                            }
                                        )
                                ) {
                                    Icon(
                                        imageVector = if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Toggle favorite",
                                        tint = if (fav) NothingColors.White else NothingColors.TextDim,
                                        modifier = Modifier.size(16.dp)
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

/**
 * Reusable 3-zone right-to-left swipe-to-delete row matching [SwipeableMinimalTimerTile] exactly:
 * - Short swipe left past 55% of 80dp fires light haptic; releasing pins open the red bin button.
 * - Tapping the revealed red bin deletes; tapping the foreground row closes or invokes [onClick].
 * - Swiping past 75% of row width fires strong haptic (darkening red + scaling icon); releasing deletes.
 * - Full-width drag (>= 96%) deletes immediately.
 */
@Composable
fun SwipeablePlaylistRow(
    itemKey: String,
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
    revealCornerRadius: Dp = 12.dp,
    backgroundColor: Color = Color.Transparent,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offsetX = remember(itemKey) { Animatable(0f) }
    val revealWidthPx = remember(density) { with(density) { 80.dp.toPx() } }
    var rowWidthPx by remember(itemKey) { mutableFloatStateOf(1f) }
    var armedForReveal by remember(itemKey) { mutableStateOf(false) }
    var armedForDelete by remember(itemKey) { mutableStateOf(false) }
    var deleted by remember(itemKey) { mutableStateOf(false) }
    val currentOnDelete by rememberUpdatedState(onDelete)
    val currentOnOpenChange by rememberUpdatedState(onOpenChange)
    val currentIsOpen by rememberUpdatedState(isOpen)

    LaunchedEffect(isOpen) {
        if (!deleted && !isOpen && offsetX.value < -1f) {
            armedForReveal = false
            armedForDelete = false
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220, easing = NothingMotion.DecelEase)
            )
        }
    }

    val swipePx = (-offsetX.value).coerceAtLeast(0f)
    val safeBaseR = cornerRadius.coerceAtLeast(0.dp)
    val safeRevealR = revealCornerRadius.coerceAtLeast(0.dp)
    val outerShape = remember(safeBaseR) {
        if (safeBaseR == 0.dp) RectangleShape else RoundedCornerShape(safeBaseR)
    }
    val tileShape = if (safeBaseR == 0.dp && safeRevealR == 0.dp) {
        RectangleShape
    } else if (swipePx > 0.5f) {
        val cornerLerp = (swipePx / revealWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val dynamicRight = (safeBaseR.value + (safeRevealR.value - safeBaseR.value) * cornerLerp)
            .dp.coerceAtLeast(0.dp)
        RoundedCornerShape(
            topStart = safeBaseR,
            topEnd = dynamicRight,
            bottomStart = safeBaseR,
            bottomEnd = dynamicRight
        )
    } else {
        outerShape
    }

    val iconScale by animateFloatAsState(
        targetValue = if (armedForDelete) 1.22f else 1f,
        animationSpec = tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase),
        label = "playlistBinScale"
    )
    val revealWidthDp = with(density) { swipePx.toDp() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { size ->
                if (size.width > 0) rowWidthPx = size.width.toFloat()
            }
            .clip(outerShape)
    ) {
        if (swipePx > 0.5f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(if (armedForDelete) NothingColors.RedPressed else NothingColors.Red)
            ) {
                val binInt = remember(itemKey) { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(revealWidthDp.coerceAtLeast(0.dp))
                        .clickable(
                            interactionSource = binInt,
                            indication = null,
                            onClick = {
                                if (!deleted) {
                                    deleted = true
                                    performCrispHaptic(context, strong = true)
                                    val w = rowWidthPx.coerceAtLeast(1f)
                                    scope.launch {
                                        offsetX.animateTo(
                                            targetValue = -w,
                                            animationSpec = tween(
                                                durationMillis = NothingMotion.FAST_MS,
                                                easing = NothingMotion.StandardEase
                                            )
                                        )
                                        currentOnDelete()
                                    }
                                }
                            }
                        )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete playlist",
                        tint = NothingColors.White,
                        modifier = Modifier
                            .size(22.dp)
                            .scale(iconScale)
                    )
                }
            }
        }

        val rowInt = remember(itemKey) { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .clip(tileShape)
                .background(backgroundColor)
                .pointerInput(itemKey) {
                    var dragOffsetPx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragOffsetPx = offsetX.value },
                        onHorizontalDrag = { change, dragAmount ->
                            if (deleted) return@detectHorizontalDragGestures
                            val width = rowWidthPx.coerceAtLeast(1f)
                            val target = (dragOffsetPx + dragAmount).coerceIn(-width, 0f)
                            if (dragOffsetPx < 0f || dragAmount < 0f) {
                                change.consume()
                            }
                            dragOffsetPx = target
                            scope.launch { offsetX.snapTo(target) }

                            val revealTrigger = revealWidthPx * 0.55f
                            val deleteThreshold = width * 0.75f
                            val fullThreshold = width * 0.96f
                            val absOffset = abs(target)

                            if (absOffset >= fullThreshold) {
                                deleted = true
                                if (!armedForDelete) {
                                    armedForDelete = true
                                    performCrispHaptic(context, strong = true)
                                }
                                currentOnDelete()
                            } else if (absOffset >= deleteThreshold && !armedForDelete) {
                                armedForDelete = true
                                armedForReveal = true
                                performCrispHaptic(context, strong = true)
                            } else if (absOffset < deleteThreshold && armedForDelete) {
                                armedForDelete = false
                                performCrispHaptic(context, strong = false)
                            } else if (absOffset >= revealTrigger && !armedForReveal) {
                                armedForReveal = true
                                performCrispHaptic(context, strong = false)
                            } else if (absOffset < revealTrigger && armedForReveal) {
                                armedForReveal = false
                            }
                        },
                        onDragEnd = {
                            if (deleted) return@detectHorizontalDragGestures
                            val width = rowWidthPx.coerceAtLeast(1f)
                            val revealTrigger = revealWidthPx * 0.55f
                            val deleteThreshold = width * 0.75f
                            val absDrag = abs(dragOffsetPx)

                            when {
                                absDrag >= deleteThreshold -> {
                                    deleted = true
                                    scope.launch {
                                        offsetX.animateTo(
                                            targetValue = -width,
                                            animationSpec = tween(
                                                durationMillis = NothingMotion.FAST_MS,
                                                easing = NothingMotion.StandardEase
                                            )
                                        )
                                        currentOnDelete()
                                    }
                                }
                                absDrag >= revealTrigger -> {
                                    armedForDelete = false
                                    armedForReveal = true
                                    currentOnOpenChange(true)
                                    scope.launch {
                                        offsetX.animateTo(
                                            targetValue = -revealWidthPx,
                                            animationSpec = tween(
                                                durationMillis = 200,
                                                easing = NothingMotion.DecelEase
                                            )
                                        )
                                    }
                                }
                                else -> {
                                    armedForDelete = false
                                    armedForReveal = false
                                    currentOnOpenChange(false)
                                    scope.launch {
                                        offsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(
                                                durationMillis = 200,
                                                easing = NothingMotion.DecelEase
                                            )
                                        )
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            if (deleted) return@detectHorizontalDragGestures
                            armedForDelete = false
                            val target = if (currentIsOpen) -revealWidthPx else 0f
                            armedForReveal = currentIsOpen
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = target,
                                    animationSpec = tween(
                                        durationMillis = 200,
                                        easing = NothingMotion.DecelEase
                                    )
                                )
                            }
                        }
                    )
                }
                .clickable(
                    interactionSource = rowInt,
                    indication = null,
                    onClick = {
                        if (isOpen || abs(offsetX.value) >= revealWidthPx * 0.4f) {
                            performCrispHaptic(context, false)
                            onOpenChange(false)
                        } else if (abs(offsetX.value) < 6f) {
                            onClick()
                        }
                    }
                )
        ) {
            content()
        }
    }
}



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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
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
 * icon badge flanked by subtle prev/next category jump chevrons, and centered category title.
 */
@Composable
fun MoodistCategoryHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    stemHeight: Dp = 32.dp,
    topSpacing: Dp = 0.dp,
    onPrevCategory: (() -> Unit)? = null,
    onNextCategory: (() -> Unit)? = null
) {
    val context = LocalContext.current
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (onPrevCategory != null) {
                val prevInt = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .expressivePressScale(prevInt, 0.90f)
                        .clip(CircleShape)
                        .background(NothingColors.Surface1)
                        .border(1.dp, NothingColors.Hairline, CircleShape)
                        .clickable(
                            interactionSource = prevInt,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, false)
                                onPrevCategory()
                            }
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "Previous category",
                        tint = NothingColors.GreyDim,
                        modifier = Modifier.size(18.dp)
                    )
                }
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
            if (onNextCategory != null) {
                val nextInt = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .expressivePressScale(nextInt, 0.90f)
                        .clip(CircleShape)
                        .background(NothingColors.Surface1)
                        .border(1.dp, NothingColors.Hairline, CircleShape)
                        .clickable(
                            interactionSource = nextInt,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, false)
                                onNextCategory()
                            }
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Next category",
                        tint = NothingColors.GreyDim,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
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
            .clip(AmbientSharpShape)
            .background(cardBg)
            .border(1.dp, cardBorderColor, AmbientSharpShape)
            .clickable(
                interactionSource = null,
                indication = null,
                onClick = {
                    performCrispHaptic(context, strong = false)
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
 * Active Pomodoro timer dial merged directly into the hero background (no card box, no black scrim).
 * Countdown digits themselves are rendered by the scroll-linked morph overlay so they glide
 * seamlessly from the dial center to the top-left compact bar when scrolling down.
 */
@Composable
fun HeroMergedPomodoroDial(
    state: PomodoroActiveState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onReset: () -> Unit,
    onStopRingAdvance: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    hideRing: Boolean = false,
    chromeAlphaProvider: () -> Float = { 1f }
) {
    val isBreak = state.currentSegment?.phase == PomodoroPhase.BREAK
    val isRinging = state.status == PomodoroStatus.RINGING
    val isRunning = state.status == PomodoroStatus.RUNNING
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(state.status) {
        while (state.status == PomodoroStatus.RUNNING || state.status == PomodoroStatus.RINGING) {
            nowMillis = System.currentTimeMillis()
            delay(500L)
        }
        nowMillis = System.currentTimeMillis()
    }

    val rawProgress = if (isRinging) 1f else state.segmentProgressAt(nowMillis)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        animationSpec = tween(220, easing = NothingMotion.StandardEase),
        label = "mergedDialSweep"
    )

    val ringColor = when {
        isRinging -> NothingColors.Red
        isBreak -> NothingColors.Yellow
        else -> NothingColors.White
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = state.label,
            fontFamily = NothingFonts.Sans,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = NothingColors.White.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .height(20.dp)
                .graphicsLayer { alpha = chromeAlphaProvider().coerceIn(0f, 1f) }
        )

        Spacer(Modifier.height(16.dp))

        // Open ring dial directly on top of the sky/cloud hero image (digits rendered in morph layer)
        Canvas(
            modifier = Modifier
                .size(HERO_DIAL_DIAMETER_DP)
                .graphicsLayer { alpha = if (hideRing) 0f else 1f }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 5.dp.toPx()

            drawCircle(
                color = Color.White.copy(alpha = 0.18f),
                radius = radius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            val remainingSweep = (1f - animatedProgress).coerceIn(0f, 1f) * 360f
            if (remainingSweep > 0.5f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = remainingSweep,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        if (isRinging) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(50.dp)
                    .graphicsLayer { alpha = chromeAlphaProvider().coerceIn(0f, 1f) }
            ) {
                TranslucentGlassPill(
                    text = "End",
                    containerColor = Color(0x4D000000),
                    borderColor = Color.White.copy(alpha = 0.28f),
                    textColor = NothingColors.White,
                    onClick = onStop,
                    modifier = Modifier.width(104.dp)
                )
                TranslucentGlassPill(
                    text = if (state.finishSessionAfterRing) "Stop chime" else "Stop & next",
                    containerColor = NothingColors.Red.copy(alpha = 0.72f),
                    borderColor = NothingColors.Red,
                    textColor = NothingColors.White,
                    onClick = onStopRingAdvance,
                    modifier = Modifier.width(146.dp)
                )
            }
        } else {
            // Translucent circular controls so the hero background shines right through them
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(50.dp)
                    .graphicsLayer { alpha = chromeAlphaProvider().coerceIn(0f, 1f) }
            ) {
                TranslucentDialIconButton(
                    icon = Icons.Rounded.Replay,
                    contentDescription = "Reset",
                    containerColor = Color(0x3D000000),
                    borderColor = Color.White.copy(alpha = 0.28f),
                    iconTint = NothingColors.White,
                    iconSize = 21.dp,
                    onClick = onReset
                )
                TranslucentDialIconButton(
                    icon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isRunning) "Pause" else "Resume",
                    containerColor = if (isBreak) NothingColors.Yellow.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.24f),
                    borderColor = if (isBreak) NothingColors.Yellow.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.45f),
                    iconTint = NothingColors.White,
                    iconSize = 25.dp,
                    onClick = if (isRunning) onPause else onResume
                )
                TranslucentDialIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Skip",
                    containerColor = Color(0x3D000000),
                    borderColor = Color.White.copy(alpha = 0.28f),
                    iconTint = NothingColors.White,
                    iconSize = 23.dp,
                    onClick = onSkip
                )
                TranslucentDialIconButton(
                    icon = Icons.Rounded.Stop,
                    contentDescription = "Stop",
                    containerColor = Color(0x3D000000),
                    borderColor = NothingColors.Red.copy(alpha = 0.55f),
                    iconTint = NothingColors.Red,
                    iconSize = 21.dp,
                    onClick = onStop
                )
            }
        }
    }
}

@Composable
private fun TranslucentDialIconButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    borderColor: Color,
    iconTint: Color,
    iconSize: Dp,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(50.dp)
            .expressivePressScale(interactionSource, 0.92f)
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun TranslucentGlassPill(
    text: String,
    containerColor: Color,
    borderColor: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(46.dp)
            .expressivePressScale(interactionSource, 0.96f)
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Text(
            text = text,
            fontFamily = NothingFonts.Sans,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
fun HeroMergedCompletedNotice(
    state: PomodoroActiveState,
    onDismiss: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
    ) {
        Text(
            text = "Session complete",
            fontFamily = NothingFonts.Fraunces,
            fontSize = 30.sp,
            fontWeight = FontWeight.Normal,
            color = NothingColors.White,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${state.label} · ${PomodoroSchedule.formatCompactDuration(state.totalMinutes)}",
            fontFamily = NothingFonts.Sans,
            fontSize = 15.sp,
            color = NothingColors.White.copy(alpha = 0.85f),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TranslucentGlassPill(
                text = "Dismiss",
                containerColor = Color(0x47000000),
                borderColor = Color.White.copy(alpha = 0.28f),
                textColor = NothingColors.White,
                onClick = onDismiss,
                modifier = Modifier.width(120.dp)
            )
            TranslucentGlassPill(
                text = "Restart",
                containerColor = Color.White.copy(alpha = 0.26f),
                borderColor = Color.White.copy(alpha = 0.48f),
                textColor = NothingColors.White,
                onClick = onRestart,
                modifier = Modifier.width(120.dp)
            )
        }
    }
}

val HERO_DIAL_DIAMETER_DP: Dp = 204.dp
val MINI_TIMER_DIAMETER_DP: Dp = 88.dp
val MINI_TIMER_GAP_DP: Dp = 16.dp

/**
 * Centered row of up to 3 pinned mini circular timers on the Focus hero screen.
 * Reuses the exact white circular ring and [NothingFonts.DotMatrix] readout from [HeroMergedPomodoroDial].
 * - Tap opens/expands that timer via the hero-expand transition.
 * - Long-press triggers strong haptic feedback, animates scale+fade out, and unpins it.
 */
@Composable
fun PinnedMiniTimersRow(
    pinnedPresets: List<PomodoroPreset>,
    hiddenPresetId: String?,
    otherAlphaProvider: () -> Float,
    interactionEnabled: Boolean,
    onBoundsChanged: (String, Rect) -> Unit,
    onTapPreset: (PomodoroPreset) -> Unit,
    onUnpinPreset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (pinnedPresets.isEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(MINI_TIMER_GAP_DP, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = tween(
                    durationMillis = NothingMotion.EXPAND_MS,
                    easing = NothingMotion.DecelEase
                )
            )
    ) {
        pinnedPresets.forEach { preset ->
            key(preset.id) {
                PinnedMiniTimerCircle(
                    preset = preset,
                    isHidden = preset.id == hiddenPresetId,
                    alphaProvider = otherAlphaProvider,
                    interactionEnabled = interactionEnabled,
                    onBoundsChanged = { rect -> onBoundsChanged(preset.id, rect) },
                    onTap = { onTapPreset(preset) },
                    onUnpin = { onUnpinPreset(preset.id) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedMiniTimerCircle(
    preset: PomodoroPreset,
    isHidden: Boolean,
    alphaProvider: () -> Float,
    interactionEnabled: Boolean,
    onBoundsChanged: (Rect) -> Unit,
    onTap: () -> Unit,
    onUnpin: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val unpinAnim = remember(preset.id) { Animatable(0f) }
    var isUnpinning by remember(preset.id) { mutableStateOf(false) }

    val minuteText = preset.focusMinutes.toString()
    val digitFontSize = if (minuteText.length >= 3) 22.sp else 26.sp

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(MINI_TIMER_DIAMETER_DP)
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    onBoundsChanged(coords.boundsInRoot())
                }
            }
            .graphicsLayer {
                val u = unpinAnim.value.coerceIn(0f, 1f)
                val baseAlpha = if (isHidden) 0f else alphaProvider().coerceIn(0f, 1f)
                alpha = (baseAlpha * (1f - u)).coerceIn(0f, 1f)
                val s = 1f - 0.36f * u
                scaleX = s
                scaleY = s
            }
            .expressivePressScale(interactionSource, 0.93f)
            .clip(CircleShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = interactionEnabled && !isUnpinning,
                onClick = onTap,
                onLongClick = {
                    if (isUnpinning) return@combinedClickable
                    isUnpinning = true
                    performCrispHaptic(context, strong = true)
                    scope.launch {
                        unpinAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = NothingMotion.FAST_MS,
                                easing = NothingMotion.StandardEase
                            )
                        )
                        onUnpin()
                    }
                }
            )
    ) {
        MiniTimerRingContent(
            minuteText = minuteText,
            digitFontSize = digitFontSize
        )
    }
}

@Composable
private fun MiniTimerRingContent(
    minuteText: String,
    digitFontSize: androidx.compose.ui.unit.TextUnit,
    drawRing: Boolean = true
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize()
    ) {
        if (drawRing) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = (size.minDimension / 2f - 2.dp.toPx()).coerceAtLeast(1f)
                drawCircle(
                    color = Color.Black.copy(alpha = 0.22f),
                    radius = radius,
                    center = center
                )
                drawCircle(
                    color = NothingColors.White,
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2.2.dp.toPx())
                )
            }
        }
        Text(
            text = minuteText,
            maxLines = 1,
            textAlign = TextAlign.Center,
            style = TextStyle(
                fontFamily = NothingFonts.DotMatrix,
                fontSize = digitFontSize,
                lineHeight = digitFontSize,
                fontWeight = FontWeight.Medium,
                color = NothingColors.White,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both
                )
            )
        )
        Icon(
            imageVector = Icons.Rounded.PushPin,
            contentDescription = null,
            tint = NothingColors.White.copy(alpha = 0.52f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 11.dp)
                .size(11.dp)
        )
    }
}

/**
 * Shared-element-style overlay driving the smooth circle flight between a pinned mini-timer
 * and the expanded [HeroMergedPomodoroDial] position/size at 120fps via draw/graphicsLayer phases.
 */
@Composable
fun HeroExpandFlyingTimer(
    preset: PomodoroPreset,
    clockText: String,
    ringColor: Color,
    startRect: Rect,
    endCenter: Offset,
    endDiameterPx: Float,
    progressProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val miniStrokePx = remember(density) { with(density) { 2.2.dp.toPx() } }
    val heroStrokePx = remember(density) { with(density) { 3.dp.toPx() } }
    val miniInsetPx = remember(density) { with(density) { 2.dp.toPx() } }
    val heroInsetPx = remember(density) { with(density) { 5.dp.toPx() } }
    val miniDiameterPx = remember(density) { with(density) { MINI_TIMER_DIAMETER_DP.toPx() } }

    val minuteText = preset.focusMinutes.toString()
    val miniFontSize = if (minuteText.length >= 3) 22.sp else 26.sp
    val heroFontSize = if (clockText.length > 5) 36.sp else 48.sp

    var heroTextWidthPx by remember { mutableIntStateOf(0) }
    var heroTextHeightPx by remember { mutableIntStateOf(0) }

    Box(modifier = modifier.fillMaxSize()) {
        // Interpolated white circular ring drawn in draw phase (zero relayout/recomposition)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = progressProvider().coerceIn(0f, 1f)
            val cx = startRect.center.x + (endCenter.x - startRect.center.x) * t
            val cy = startRect.center.y + (endCenter.y - startRect.center.y) * t
            val diameter = startRect.width + (endDiameterPx - startRect.width) * t
            val inset = miniInsetPx + (heroInsetPx - miniInsetPx) * t
            val strokeW = miniStrokePx + (heroStrokePx - miniStrokePx) * t
            val radius = (diameter / 2f - inset).coerceAtLeast(1f)
            val center = Offset(cx, cy)

            val fillAlpha = (0.22f * (1f - t)).coerceIn(0f, 1f)
            if (fillAlpha > 0.005f) {
                drawCircle(
                    color = Color.Black,
                    radius = radius,
                    center = center,
                    alpha = fillAlpha
                )
            }
            drawCircle(
                color = ringColor,
                radius = radius,
                center = center,
                style = Stroke(width = strokeW)
            )
        }

        // Outgoing/incoming compact minute readout + bottom pin icon
        Box(
            modifier = Modifier
                .size(MINI_TIMER_DIAMETER_DP)
                .graphicsLayer {
                    val t = progressProvider().coerceIn(0f, 1f)
                    val cx = startRect.center.x + (endCenter.x - startRect.center.x) * t
                    val cy = startRect.center.y + (endCenter.y - startRect.center.y) * t
                    val s = 1f + 0.35f * t
                    transformOrigin = TransformOrigin.Center
                    translationX = cx - miniDiameterPx / 2f
                    translationY = cy - miniDiameterPx / 2f
                    scaleX = s
                    scaleY = s
                    alpha = (1f - t * 2.2f).coerceIn(0f, 1f)
                }
        ) {
            MiniTimerRingContent(
                minuteText = minuteText,
                digitFontSize = miniFontSize,
                drawRing = false
            )
        }

        // Incoming/outgoing full MM:SS dot-matrix readout matching FocusMorphingClockText exactly
        Text(
            text = clockText,
            fontFamily = NothingFonts.DotMatrix,
            fontSize = heroFontSize,
            fontWeight = FontWeight.Medium,
            color = ringColor,
            maxLines = 1,
            modifier = Modifier
                .onSizeChanged { sz ->
                    if (sz.width > 0) heroTextWidthPx = sz.width
                    if (sz.height > 0) heroTextHeightPx = sz.height
                }
                .graphicsLayer {
                    if (heroTextWidthPx <= 0) {
                        alpha = 0f
                        return@graphicsLayer
                    }
                    val t = progressProvider().coerceIn(0f, 1f)
                    val cx = startRect.center.x + (endCenter.x - startRect.center.x) * t
                    val cy = startRect.center.y + (endCenter.y - startRect.center.y) * t
                    val s = 0.56f + 0.44f * t
                    transformOrigin = TransformOrigin.Center
                    translationX = cx - heroTextWidthPx / 2f
                    translationY = cy - heroTextHeightPx / 2f
                    scaleX = s
                    scaleY = s
                    alpha = ((t - 0.25f) / 0.75f).coerceIn(0f, 1f)
                }
        )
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
    val outerShape = remember(safeBaseR) { RoundedCornerShape(safeBaseR) }
    val tileShape = if (swipePx > 0.5f) {
        val cornerLerp = (swipePx / revealWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val dynamicRight = (safeBaseR.value + (revealCornerRadius.value - safeBaseR.value) * cornerLerp)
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



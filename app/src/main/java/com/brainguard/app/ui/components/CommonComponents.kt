package com.brainguard.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import android.content.Context
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.ui.theme.BrainColors

@Volatile
private var cachedVibrator: Vibrator? = null
@Volatile
private var vibratorResolved: Boolean = false
@Volatile
private var cachedHasVibrator: Boolean = false

/**
 * Reliable hardware haptic click via VibratorManager / Vibrator (works consistently across OEMs
 * where Compose's TEXT_HANDLE_MOVE constant is muted or ignored).
 */
fun performCrispHaptic(context: Context, strong: Boolean = false) {
    runCatching {
        val appContext = context.applicationContext ?: context
        val vibrator = if (vibratorResolved) {
            cachedVibrator
        } else {
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            cachedVibrator = resolved
            cachedHasVibrator = resolved?.hasVibrator() == true
            vibratorResolved = true
            resolved
        } ?: return
        if (!cachedHasVibrator) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val effect = if (strong) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_CLICK
            vibrator.vibrate(VibrationEffect.createPredefined(effect))
        } else {
            vibrator.vibrate(
                VibrationEffect.createOneShot(
                    if (strong) 28L else 14L,
                    if (strong) 220 else 150
                )
            )
        }
    }
}

/**
 * Position of a row inside a Pixel-style Material 3 Expressive segmented group.
 */
enum class SegmentPosition {
    SINGLE,
    FIRST,
    MIDDLE,
    LAST;

    companion object {
        fun of(count: Int, index: Int): SegmentPosition = when {
            count <= 1 -> SINGLE
            index == 0 -> FIRST
            index == count - 1 -> LAST
            else -> MIDDLE
        }
    }
}

/**
 * Tactile M3 Expressive press-scale feedback backed by MaterialTheme.motionScheme.fastSpatialSpec().
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Modifier.expressivePressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.95f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "pressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun SectionHeading(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.3.sp,
        modifier = modifier.semantics { heading() }
    )
}

/**
 * Tactile 3D-lipped butter-gold CTA button enhanced with M3E spring press scale + corner morph!
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Cream3DButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 58.dp,
    strongHaptic: Boolean = false
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val topOffset by animateDpAsState(
        targetValue = if (pressed) 4.dp else 0.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "offset"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (pressed) 20.dp else 32.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "corner"
    )
    val shape = RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp))
    val scheme = MaterialTheme.colorScheme
    val isDefaultWarm = scheme.primary == BrainColors.CreamTop
    val faceBrush = if (isDefaultWarm) {
        BrainColors.CreamButtonBrush
    } else {
        Brush.verticalGradient(listOf(scheme.primary, scheme.primary.copy(alpha = 0.88f)))
    }
    val lipColor = if (isDefaultWarm) BrainColors.CreamLip else scheme.primaryContainer
    val inkColor = scheme.onPrimary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height + 5.dp)
            .alpha(if (enabled) 1f else 0.52f)
            .expressivePressScale(interactionSource, pressedScale = 0.975f)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    performCrispHaptic(context, strong = strongHaptic)
                    onClick()
                }
            )
    ) {
        // 3D bottom lip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .align(Alignment.BottomCenter)
                .clip(shape)
                .background(lipColor)
        )
        // Top gradient face
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .offset(y = topOffset)
                .clip(shape)
                .background(faceBrush)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color.Transparent)),
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = inkColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    color = inkColor,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.2).sp
                )
            }
        }
    }
}

/**
 * Pixel-style M3 Expressive segmented card/row with outer 24dp / inner 6dp radii that morph
 * smoothly on press using fastSpatialSpec() springs (zero noisy borders!).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveSegmentedSurface(
    position: SegmentPosition,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val context = LocalContext.current
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()

    val outerBase = 24.dp
    val innerBase = 6.dp
    val pressCorner = 16.dp

    val targetTop = when (position) {
        SegmentPosition.SINGLE, SegmentPosition.FIRST -> if (pressed) pressCorner else outerBase
        SegmentPosition.MIDDLE, SegmentPosition.LAST -> if (pressed) pressCorner else innerBase
    }
    val targetBottom = when (position) {
        SegmentPosition.SINGLE, SegmentPosition.LAST -> if (pressed) pressCorner else outerBase
        SegmentPosition.FIRST, SegmentPosition.MIDDLE -> if (pressed) pressCorner else innerBase
    }
    val topR by animateDpAsState(targetTop, spatial, label = "segTop")
    val bottomR by animateDpAsState(targetBottom, spatial, label = "segBottom")
    val safeTopR = topR.coerceAtLeast(0.dp)
    val safeBottomR = bottomR.coerceAtLeast(0.dp)
    val shape = RoundedCornerShape(
        topStart = safeTopR,
        topEnd = safeTopR,
        bottomStart = safeBottomR,
        bottomEnd = safeBottomR
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .let { m -> if (onClick != null) m.expressivePressScale(interactionSource, 0.985f) else m }
            .clip(shape)
            .background(containerColor)
            .let { m ->
                if (onClick != null) {
                    m.clickable(
                        enabled = enabled,
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context)
                            onClick()
                        }
                    )
                } else m
            }
    ) {
        content()
    }
}

/**
 * Official Material 3 Expressive Connected Button Group (2dp hairline gap, full-pill outer corners,
 * inner corners morph cleanly to full pill ONLY on the selected segment!).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ConnectedToggleGroup(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, item ->
            val isChecked = item == selected
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = isChecked,
                onCheckedChange = {
                    if (!isChecked) {
                        performCrispHaptic(context)
                        onSelect(item)
                    }
                },
                enabled = enabled,
                shapes = shapes,
                colors = ToggleButtonDefaults.toggleButtonColors(
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                    checkedContainerColor = scheme.primary,
                    checkedContentColor = scheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton }
            ) {
                Text(
                    text = labelOf(item),
                    fontSize = 13.sp,
                    fontWeight = if (isChecked) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Interactive expanding pill group (Pixel M3E signature feel): selecting or pressing an option
 * smoothly expands its width (~25%) while gently compressing its neighbors on a bouncy spring!
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ExpandingPillGroup(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val spatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val spatialDp = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { item ->
            val isSelected = item == selected
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()

            val targetWeight = when {
                pressed -> 1.32f
                isSelected -> 1.24f
                else -> 0.92f
            }
            val weight by animateFloatAsState(
                targetValue = targetWeight,
                animationSpec = spatialFloat,
                label = "pillWeight"
            )
            val corner by animateDpAsState(
                targetValue = when {
                    pressed -> 12.dp
                    isSelected -> 24.dp
                    else -> 16.dp
                },
                animationSpec = spatialDp,
                label = "pillCorner"
            )
            val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(weight.coerceAtLeast(0.01f))
                    .height(48.dp)
                    .clip(shape)
                    .background(if (isSelected) scheme.primary else scheme.surfaceContainerHigh)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = {
                            performCrispHaptic(context, strong = false)
                            onSelect(item)
                        }
                    )
                    .padding(horizontal = 6.dp)
            ) {
                Text(
                    text = labelOf(item),
                    color = if (isSelected) scheme.onPrimary else scheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Isolated wrapper around Material 3 Expressive wavy progress indicators so @OptIn lives in one file.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveWaveProgress(
    progress: Float,
    color: Color,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "waveProgress"
    )
    LinearWavyProgressIndicator(
        progress = { animatedProgress },
        color = color,
        trackColor = trackColor,
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveCircularWaveRing(
    progress: Float,
    color: Color,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    size: Dp = 96.dp,
    content: @Composable () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "circWave"
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        CircularWavyProgressIndicator(
            progress = { animatedProgress },
            color = color,
            trackColor = trackColor,
            modifier = Modifier.size(size)
        )
        content()
    }
}

/**
 * Vertical odometer reel counter driven by M3E spatial spring physics.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AnimatedReelCount(
    count: Int,
    color: Color,
    fontSize: TextUnit = 58.sp,
    fontWeight: FontWeight = FontWeight.Black,
    modifier: Modifier = Modifier
) {
    val spatialInt = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    val effectsFloat = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    AnimatedContent(
        targetState = count,
        transitionSpec = {
            val goingUp = targetState >= initialState
            (slideInVertically(spatialInt) { h -> if (goingUp) h / 2 else -h / 2 } + fadeIn(effectsFloat)) togetherWith
                (slideOutVertically(spatialInt) { h -> if (goingUp) -h / 2 else h / 2 } + fadeOut(effectsFloat))
        },
        label = "odometerCount",
        modifier = modifier
    ) { value ->
        Text(
            text = "$value",
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            letterSpacing = (-1.6).sp,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = fontSize,
                fontWeight = fontWeight,
                lineHeight = fontSize * 1.05f,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

/**
 * Crisp minimalist notched flame icon with inner teardrop cutout (matching user reference icon).
 * Renders warm flame gradient by default, cool blue when [frozen], or a solid [tint] override.
 */
@Composable
fun FlameGlyph(
    frozen: Boolean = false,
    size: Dp = 20.dp,
    tint: Color? = null,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 24f
        val sy = this.size.height / 24f
        val outer = Path().apply {
            moveTo(11.0f * sx, 0.7f * sy)
            cubicTo(6.0f * sx, 4.8f * sy, 0.9f * sx, 10.2f * sy, 1.0f * sx, 16.0f * sy)
            cubicTo(1.1f * sx, 18.8f * sy, 2.4f * sx, 21.0f * sy, 4.7f * sx, 22.3f * sy)
            cubicTo(3.8f * sx, 19.3f * sy, 5.0f * sx, 15.2f * sy, 8.6f * sx, 12.2f * sy)
            cubicTo(10.3f * sx, 10.8f * sy, 11.3f * sx, 10.0f * sy, 12.0f * sx, 9.8f * sy)
            cubicTo(12.7f * sx, 10.0f * sy, 13.7f * sx, 10.8f * sy, 15.4f * sx, 12.2f * sy)
            cubicTo(19.0f * sx, 15.2f * sy, 20.2f * sx, 19.3f * sy, 19.3f * sx, 22.3f * sy)
            cubicTo(21.6f * sx, 21.0f * sy, 22.9f * sx, 18.8f * sy, 23.0f * sx, 16.0f * sy)
            cubicTo(23.1f * sx, 11.2f * sy, 21.2f * sx, 7.6f * sy, 18.6f * sx, 5.3f * sy)
            cubicTo(17.8f * sx, 4.6f * sy, 17.0f * sx, 5.0f * sy, 16.6f * sx, 5.8f * sy)
            cubicTo(15.8f * sx, 7.1f * sy, 13.9f * sx, 7.2f * sy, 13.1f * sx, 5.6f * sy)
            cubicTo(12.6f * sx, 4.2f * sy, 12.8f * sx, 2.0f * sy, 11.0f * sx, 0.7f * sy)
            close()
        }
        val drop = Path().apply {
            moveTo(12.0f * sx, 13.0f * sy)
            cubicTo(14.6f * sx, 15.6f * sy, 16.2f * sx, 17.6f * sy, 16.2f * sx, 19.7f * sy)
            cubicTo(16.2f * sx, 22.1f * sy, 14.3f * sx, 23.5f * sy, 12.0f * sx, 23.5f * sy)
            cubicTo(9.7f * sx, 23.5f * sy, 7.8f * sx, 22.1f * sy, 7.8f * sx, 19.7f * sy)
            cubicTo(7.8f * sx, 17.6f * sy, 9.4f * sx, 15.6f * sy, 12.0f * sx, 13.0f * sy)
            close()
        }
        if (tint != null) {
            drawPath(outer, color = tint)
            drawPath(drop, color = tint)
        } else {
            val brush = if (frozen) BrainColors.FreezeBrush else BrainColors.FlameBrush
            drawPath(outer, brush = brush)
            drawPath(drop, brush = brush)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StreakPill(
    streak: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 14.dp else 21.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "streakCorner"
    )
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(42.dp)
            .expressivePressScale(interactionSource, pressedScale = 0.93f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    performCrispHaptic(context)
                    onClick()
                }
            )
            .padding(horizontal = 14.dp)
    ) {
        FlameGlyph(size = 18.dp)
        Spacer(Modifier.width(6.dp))
        Text(
            text = "$streak",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
fun DarkCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 24.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val context = LocalContext.current
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .let { m -> if (onClick != null) m.expressivePressScale(interactionSource, 0.985f) else m }
            .clip(shape)
            .background(containerColor)
            .let { m ->
                if (onClick != null) {
                    m.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            performCrispHaptic(context)
                            onClick()
                        }
                    )
                } else m
            }
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CircularStatRing(
    progress: Float,
    ringBrush: Brush? = null,
    ringColor: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 94.dp,
    strokeWidth: Dp = 7.dp,
    content: @Composable () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "ringProg"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            val sweep = animatedProgress * 360f
            if (sweep > 0f) {
                if (ringBrush != null) {
                    drawArc(
                        brush = ringBrush,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                } else {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }
        content()
    }
}

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    TODAY("Today", Icons.Rounded.Home, Icons.Outlined.Home),
    PROGRESS("Progress", Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    FOCUS("Focus", Icons.Rounded.HourglassTop, Icons.Outlined.HourglassEmpty),
    BLOCKS("Blocks", Icons.Rounded.Lock, Icons.Outlined.Lock),
    FRIENDS("Friends", Icons.Rounded.Group, Icons.Outlined.Group)
}

/**
 * Clean, flat, docked AMOLED bottom navigation bar matching Nothing OS aesthetics:
 * - Full-width pure #000000 surface with a crisp 1.dp top hairline (no floating pill, no blur overhead).
 * - Mechanical sliding white micro-bar indicator beneath the active tab icon.
 * - Preserves Friends red badge dot, Focus active-timer yellow dot, and crisp haptic feedback.
 */
@Composable
fun BrainBottomNavBar(
    selectedTab: MainTab,
    onSelect: (MainTab) -> Unit,
    pagerPositionProvider: (() -> Float)? = null,
    navStripLayer: GraphicsLayer? = null,
    onNavBoundsChanged: ((Rect) -> Unit)? = null,
    friendsBadgeCount: Int = 0,
    focusBadgeActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tabs = MainTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(com.brainguard.app.ui.theme.NothingColors.Black)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(com.brainguard.app.ui.theme.NothingColors.Hairline)
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
        ) {
            val tabWidth = maxWidth / tabs.size
            val animatedIndex by animateFloatAsState(
                targetValue = selectedIndex.toFloat(),
                animationSpec = tween(
                    durationMillis = com.brainguard.app.ui.theme.NothingMotion.SLIDE_MS,
                    easing = com.brainguard.app.ui.theme.NothingMotion.StandardEase
                ),
                label = "dockNavIndex"
            )
            val maxIdx = tabs.lastIndex.toFloat()

            // Crisp sliding active micro-bar along the bottom edge of the active slot
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 8.dp)
                    .width(tabWidth)
                    .graphicsLayer {
                        val liveIndex = (pagerPositionProvider?.invoke() ?: animatedIndex)
                            .coerceIn(0f, maxIdx)
                        translationX = liveIndex * size.width
                    }
            ) {
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(com.brainguard.app.ui.theme.NothingColors.White)
                )
            }

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val selected = tab == selectedTab
                    val showDot = (tab == MainTab.FRIENDS && friendsBadgeCount > 0) ||
                        (tab == MainTab.FOCUS && focusBadgeActive && !selected)
                    val dotColor = if (tab == MainTab.FOCUS) {
                        com.brainguard.app.ui.theme.NothingColors.Yellow
                    } else {
                        com.brainguard.app.ui.theme.NothingColors.Red
                    }
                    val interactionSource = remember { MutableInteractionSource() }
                    val iconAlpha by animateFloatAsState(
                        targetValue = if (selected) 1f else 0.44f,
                        animationSpec = tween(
                            durationMillis = com.brainguard.app.ui.theme.NothingMotion.FAST_MS,
                            easing = com.brainguard.app.ui.theme.NothingMotion.StandardEase
                        ),
                        label = "dockNavIconAlpha"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(bottom = 6.dp)
                            .expressivePressScale(interactionSource, pressedScale = 0.90f)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    performCrispHaptic(context, strong = false)
                                    onSelect(tab)
                                }
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label,
                                tint = Color.White.copy(alpha = iconAlpha),
                                modifier = Modifier.size(23.dp)
                            )
                            if (showDot) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 5.dp, y = (-3).dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionHealthBanner(
    message: String,
    onFix: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(interactionSource, 0.97f)
            .clip(RoundedCornerShape(18.dp))
            .background(com.brainguard.app.ui.theme.NothingColors.Surface2)
            .border(1.dp, com.brainguard.app.ui.theme.NothingColors.Red.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    performCrispHaptic(context, strong = true)
                    onFix()
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        NothingSteppedDot(
            color = com.brainguard.app.ui.theme.NothingColors.Red,
            size = 8.dp,
            pulsing = true
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            fontFamily = com.brainguard.app.ui.theme.NothingFonts.Sans,
            color = com.brainguard.app.ui.theme.NothingColors.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "FIX",
            fontFamily = com.brainguard.app.ui.theme.NothingFonts.Mono,
            color = com.brainguard.app.ui.theme.NothingColors.Black,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(com.brainguard.app.ui.theme.NothingColors.White)
                .padding(horizontal = 13.dp, vertical = 6.dp)
        )
    }
}

package com.brainguard.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.toShape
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
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.ui.res.painterResource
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
import com.brainguard.app.R
import com.brainguard.app.data.BrainMood
import com.brainguard.app.ui.theme.BrainColors

/**
 * Reliable hardware haptic click via VibratorManager / Vibrator (works consistently across OEMs
 * where Compose's TEXT_HANDLE_MOVE constant is muted or ignored).
 */
fun performCrispHaptic(context: Context, strong: Boolean = false) {
    runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return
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

fun mascotDrawableForMood(mood: BrainMood): Int = when (mood) {
    BrainMood.HEALTHY -> R.drawable.brain_healthy
    BrainMood.WORRIED -> R.drawable.brain_worried
    BrainMood.TIRED -> R.drawable.brain_tired
    BrainMood.DROOPY -> R.drawable.brain_droopy
    BrainMood.ROTTED -> R.drawable.brain_rotted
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
 * Subtle organic MaterialShapes decorative frame used strictly behind hero mascots & badges.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun rememberHeroBlobShape(softBurst: Boolean = true): Shape =
    if (softBurst) MaterialShapes.SoftBurst.toShape() else MaterialShapes.Cookie9Sided.toShape()

/**
 * Animated brain mascot with gentle floating idle motion, floor shadow, and optional organic M3E halo.
 */
@Composable
fun BrainMascot(
    drawableRes: Int,
    size: Dp = 210.dp,
    showShadow: Boolean = true,
    showSparkles: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val context = LocalContext.current
    val infinite = rememberInfiniteTransition(label = "mascot")
    val bobY by infinite.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bob"
    )
    val twinkle by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "twinkle"
    )
    val blobShape = rememberHeroBlobShape(softBurst = true)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .let { m ->
                    if (onClick != null) {
                        m.expressivePressScale(interactionSource, pressedScale = 0.92f)
                            .clickable(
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
            if (showSparkles) {
                Box(
                    modifier = Modifier
                        .size(size * 0.86f)
                        .clip(blobShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f))
                )
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawSparkle(
                        center = Offset(this.size.width * 0.08f, this.size.height * 0.22f),
                        radius = this.size.minDimension * 0.055f,
                        alpha = twinkle
                    )
                    drawSparkle(
                        center = Offset(this.size.width * 0.90f, this.size.height * 0.14f),
                        radius = this.size.minDimension * 0.04f,
                        alpha = 1.15f - twinkle
                    )
                }
            }
            Crossfade(
                targetState = drawableRes,
                animationSpec = tween(220),
                label = "mascotFade"
            ) { res ->
                Image(
                    painter = painterResource(res),
                    contentDescription = "NekoNap mascot",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(size)
                        .offset(y = bobY.dp)
                )
            }
        }
        if (showShadow) {
            Box(
                modifier = Modifier
                    .width(size * 0.62f)
                    .height(14.dp)
                    .scale(1f - bobY * 0.015f)
                    .background(
                        brush = Brush.radialGradient(
                            listOf(Color(0x558B6540), Color.Transparent)
                        ),
                        shape = CircleShape
                    )
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSparkle(
    center: Offset,
    radius: Float,
    alpha: Float
) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path, color = BrainColors.TextPrimary.copy(alpha = alpha.coerceIn(0f, 1f)))
}

/**
 * Custom vector flame glyph matching BrainPal's streak flames and blue freeze flames.
 */
@Composable
fun FlameGlyph(
    frozen: Boolean = false,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val outer = Path().apply {
            moveTo(w * 0.52f, h * 0.04f)
            cubicTo(w * 0.85f, h * 0.32f, w * 0.94f, h * 0.62f, w * 0.72f, h * 0.86f)
            cubicTo(w * 0.58f, h * 0.99f, w * 0.34f, h * 0.99f, w * 0.22f, h * 0.82f)
            cubicTo(w * 0.08f, h * 0.62f, w * 0.16f, h * 0.36f, w * 0.30f, h * 0.24f)
            cubicTo(w * 0.28f, h * 0.42f, w * 0.38f, h * 0.48f, w * 0.40f, h * 0.42f)
            cubicTo(w * 0.42f, h * 0.26f, w * 0.46f, h * 0.14f, w * 0.52f, h * 0.04f)
            close()
        }
        val inner = Path().apply {
            moveTo(w * 0.50f, h * 0.48f)
            cubicTo(w * 0.66f, h * 0.62f, w * 0.66f, h * 0.82f, w * 0.50f, h * 0.90f)
            cubicTo(w * 0.34f, h * 0.82f, w * 0.34f, h * 0.62f, w * 0.50f, h * 0.48f)
            close()
        }
        drawPath(outer, brush = if (frozen) BrainColors.FreezeBrush else BrainColors.FlameBrush)
        drawPath(
            inner,
            color = if (frozen) Color(0xFFD6F7FF) else Color(0xFFFFE69A)
        )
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
 * Nothing Gallery–inspired frosted reactive floating pill dock:
 * - Samples ONLY the navbar strip at 1/4 resolution (~345x fewer pixels blurred than full-screen)
 *   with a proportional blur radius (13f ≈ 52f full-res), upscaled with bilinear filtering for
 *   identical silky frosted glass at a fraction of the GPU cost.
 * - Uses pagerPositionProvider inside graphicsLayer { translationX / scaleX } so swiping tabs
 *   triggers ZERO recomposition and ZERO relayout on the navbar!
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
    val supportsLiveBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && navStripLayer != null

    val blurRenderEffect = remember(supportsLiveBlur) {
        if (supportsLiveBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // 13f at 0.25x scale matches 52f full-resolution Gaussian blur identically
            AndroidRenderEffect.createBlurEffect(
                13f,
                13f,
                Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        } else null
    }

    val frostedTint = remember(supportsLiveBlur) {
        if (supportsLiveBlur) {
            Brush.verticalGradient(
                listOf(
                    Color(0xFF2B2B2B).copy(alpha = 0.44f),
                    Color(0xFF171717).copy(alpha = 0.56f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color(0xFF222222).copy(alpha = 0.90f),
                    Color(0xFF161616).copy(alpha = 0.94f)
                )
            )
        }
    }

    val rimBorder = remember {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.08f)
            )
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .onGloballyPositioned { coords ->
                    onNavBoundsChanged?.invoke(coords.boundsInRoot())
                }
                .clip(CircleShape)
        ) {
            // Layer 1: Quarter-resolution blurred strip upscaled 4x (smooth reactive frosted glass)
            if (supportsLiveBlur && blurRenderEffect != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            renderEffect = blurRenderEffect
                            clip = true
                            shape = CircleShape
                        }
                        .drawBehind {
                            val layer = navStripLayer ?: return@drawBehind
                            if (layer.size.width > 0 && layer.size.height > 0) {
                                scale(scaleX = 4f, scaleY = 4f, pivot = Offset.Zero) {
                                    drawLayer(layer)
                                }
                            }
                        }
                )
            }

            // Layer 2: Frosted milky-dark glass wash + inner hairline rim
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(frostedTint)
                    .border(1.dp, rimBorder, CircleShape)
            )

            // Layer 3: Draw-phase sliding matte pill knob (ZERO recomposition/relayout on swipe) + icons
            BoxWithConstraints(
                modifier = Modifier
                    .matchParentSize()
                    .padding(5.dp)
            ) {
                val tabWidth = maxWidth / tabs.size
                val fallbackAnimated by animateFloatAsState(
                    targetValue = selectedIndex.toFloat(),
                    animationSpec = tween(
                        durationMillis = com.brainguard.app.ui.theme.NothingMotion.SLIDE_MS,
                        easing = com.brainguard.app.ui.theme.NothingMotion.StandardEase
                    ),
                    label = "navKnobIndex"
                )
                val maxIdx = tabs.lastIndex.toFloat()

                Box(
                    modifier = Modifier
                        .width(tabWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val liveIndex = (pagerPositionProvider?.invoke() ?: fallbackAnimated)
                                .coerceIn(0f, maxIdx)
                            val frac = liveIndex - kotlin.math.floor(liveIndex)
                            val stretch = 1f + kotlin.math.sin(frac * kotlin.math.PI).toFloat() * 0.24f
                            translationX = liveIndex * size.width
                            scaleX = stretch
                        }
                        .clip(CircleShape)
                        .background(Color(0xFF232323).copy(alpha = 0.80f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                )

                Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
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
                            targetValue = if (selected) 1f else 0.60f,
                            animationSpec = tween(
                                durationMillis = com.brainguard.app.ui.theme.NothingMotion.FAST_MS,
                                easing = com.brainguard.app.ui.theme.NothingMotion.StandardEase
                            ),
                            label = "navIconAlpha"
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .expressivePressScale(interactionSource, pressedScale = 0.93f)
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
                                            .size(8.dp)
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

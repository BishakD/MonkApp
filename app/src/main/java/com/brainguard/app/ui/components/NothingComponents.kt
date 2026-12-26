package com.brainguard.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.ui.theme.NothingMotion

/**
 * Subtle 1px dot-grid substrate inspired by Nothing OS Playground & Essential Space.
 * Dots sit cleanly behind cards at ~4.7% opacity.
 */
@Composable
fun NothingDotSubstrate(
    modifier: Modifier = Modifier,
    spacing: Dp = 14.dp,
    dotColor: Color = NothingColors.DotGrid
) {
    Box(
        modifier = modifier.then(
            Modifier.drawWithCache {
                val step = spacing.toPx()
                val diameter = 2.dp.toPx()
                val w = size.width
                val h = size.height
                val points = if (step > 0f) {
                    val cols = (w / step).toInt() + 1
                    val rows = (h / step).toInt() + 1
                    ArrayList<Offset>(cols * rows).apply {
                        var y = step / 2f
                        while (y < h) {
                            var x = step / 2f
                            while (x < w) {
                                add(Offset(x, y))
                                x += step
                            }
                            y += step
                        }
                    }
                } else emptyList()

                onDrawBehind {
                    if (points.isNotEmpty()) {
                        drawPoints(
                            points = points,
                            pointMode = androidx.compose.ui.graphics.PointMode.Points,
                            color = dotColor,
                            strokeWidth = diameter,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                }
            }
        )
    )
}

/** Mechanical stepped LED indicator dot (1s, 4 discrete steps — zero blurry glow). */
@Composable
fun NothingSteppedDot(
    color: Color = NothingColors.Red,
    size: Dp = 7.dp,
    pulsing: Boolean = true,
    modifier: Modifier = Modifier
) {
    val alpha = if (pulsing) {
        val inf = rememberInfiniteTransition(label = "ledPulse")
        val frac by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ledStepFrac"
        )
        NothingMotion.steppedPulse(frac)
    } else 1f

    Box(
        modifier = modifier
            .size(size)
            .alpha(alpha)
            .clip(CircleShape)
            .background(color)
    )
}

/** Uppercase mono kicker label (+0.16em tracking) with optional live dot. */
@Composable
fun NothingKicker(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = NothingColors.TextDim,
    dotColor: Color? = null,
    pulsingDot: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        if (dotColor != null) {
            NothingSteppedDot(color = dotColor, size = 6.dp, pulsing = pulsingDot)
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text.uppercase(),
            fontFamily = NothingFonts.Mono,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.7.sp,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Regex matching numeric runs including inline `:`, `.`, and `/`. */
private val DOT_NUMBER_REGEX = Regex("""\d[\d:./]*""")

/**
 * Renders every numeric run inside [text] (digits plus inline `:`, `.`, `/`)
 * using [NothingFonts.DotMatrix] (Bitcount Prop Single round dot-matrix) while
 * leaving surrounding text untouched.
 */
fun annotatedDotNumbers(
    text: String,
    digitFontSize: TextUnit = TextUnit.Unspecified
): AnnotatedString = buildAnnotatedString {
    append(text)
    val style = SpanStyle(
        fontFamily = NothingFonts.DotMatrix,
        fontWeight = FontWeight.Normal,
        fontSize = digitFontSize,
        letterSpacing = 0.sp
    )
    DOT_NUMBER_REGEX.findAll(text).forEach { match ->
        addStyle(style, match.range.first, match.range.last + 1)
    }
}

/** Essential Playground–style bracketed mono counter, e.g. `[ 42 ]`. */
@Composable
fun NothingBracketBadge(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = NothingColors.GreyDim
) {
    Text(
        text = annotatedDotNumbers("[ $text ]", digitFontSize = 12.5.sp),
        fontFamily = NothingFonts.Mono,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = color,
        maxLines = 1,
        modifier = modifier
    )
}

/** Solid opaque card on pure AMOLED black with 1dp hairline border and zero drop shadows. */
@Composable
fun NothingCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    containerColor: Color = NothingColors.Surface2,
    borderColor: Color = NothingColors.Hairline,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val alpha by animateFloatAsState(
        targetValue = if (pressed && onClick != null) NothingMotion.PRESS_ALPHA else 1f,
        animationSpec = tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase),
        label = "ncAlpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.expressivePressScale(interaction, NothingMotion.PRESS_SCALE) else Modifier)
            .alpha(alpha)
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, false)
                        onClick()
                    }
                ) else Modifier
            )
            .padding(contentPadding),
        content = content
    )
}

/** Quick-settings–style card with crisp zero-overshoot inline expand/retract. */
@Composable
fun NothingExpandableCard(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    accentDot: Color? = null,
    containerColor: Color = NothingColors.Surface2,
    expandedContent: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(NothingMotion.EXPAND_MS, easing = NothingMotion.DecelEase),
        label = "expandChevron"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(containerColor)
            .border(
                1.dp,
                if (expanded) NothingColors.HairlineStrong else NothingColors.Hairline,
                RoundedCornerShape(22.dp)
            )
            .animateContentSize(
                animationSpec = tween(NothingMotion.EXPAND_MS, easing = NothingMotion.DecelEase)
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        performCrispHaptic(context, strong = false)
                        onToggle()
                    }
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            if (accentDot != null) {
                NothingSteppedDot(color = accentDot, size = 7.dp, pulsing = false)
                Spacer(Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontFamily = NothingFonts.Sans,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NothingColors.White
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        fontFamily = NothingFonts.Mono,
                        fontSize = 10.5.sp,
                        color = NothingColors.TextDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = NothingColors.GreyDim,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(chevronAngle)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(NothingMotion.EXPAND_MS, easing = NothingMotion.DecelEase)) +
                fadeIn(tween(NothingMotion.FAST_MS)),
            exit = shrinkVertically(tween(NothingMotion.EXPAND_MS, easing = NothingMotion.DecelEase)) +
                fadeOut(tween(NothingMotion.FAST_MS))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                content = expandedContent
            )
        }
    }
}

enum class NothingButtonStyle {
    PRIMARY_INVERTED, // Solid white fill, black ink
    DESTRUCTIVE_RED,  // Solid signal red #D71921 (darkens to #B21319 on press)
    ESSENTIAL_YELLOW, // Rare solid #FFC700 (darkens to #E5B300 on press)
    GHOST_HAIRLINE    // Transparent + 1dp hairline border
}

@Composable
fun NothingPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: NothingButtonStyle = NothingButtonStyle.PRIMARY_INVERTED,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    strongHaptic: Boolean = true
) {
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val bg = when (style) {
        NothingButtonStyle.PRIMARY_INVERTED -> if (pressed) Color(0xFFDEDEDE) else NothingColors.White
        NothingButtonStyle.DESTRUCTIVE_RED -> if (pressed) NothingColors.RedPressed else NothingColors.Red
        NothingButtonStyle.ESSENTIAL_YELLOW -> if (pressed) NothingColors.YellowPressed else NothingColors.Yellow
        NothingButtonStyle.GHOST_HAIRLINE -> if (pressed) NothingColors.Surface2 else Color.Transparent
    }
    val fg = when (style) {
        NothingButtonStyle.PRIMARY_INVERTED -> NothingColors.Black
        NothingButtonStyle.DESTRUCTIVE_RED -> NothingColors.White
        NothingButtonStyle.ESSENTIAL_YELLOW -> NothingColors.Black
        NothingButtonStyle.GHOST_HAIRLINE -> NothingColors.White
    }
    val borderColor = if (style == NothingButtonStyle.GHOST_HAIRLINE) {
        NothingColors.HairlineStrong
    } else Color.Transparent

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(height)
            .alpha(if (enabled) 1f else 0.40f)
            .then(if (enabled) Modifier.expressivePressScale(interaction, NothingMotion.PRESS_SCALE) else Modifier)
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(24.dp))
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = {
                    performCrispHaptic(context, strong = strongHaptic)
                    onClick()
                }
            )
            .padding(horizontal = 20.dp)
    ) {
        Text(
            text = text.uppercase(),
            fontFamily = NothingFonts.Mono,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            color = fg,
            maxLines = 1
        )
    }
}

/**
 * Exact reference minimalist pill toggle:
 * - ON:  solid pure-white pill (#FFFFFF) with a large crisp black circle (#000000) nested on the right.
 * - OFF: pure dark pill (#141414) with a subtle hairline border and a hollow muted circle on the left.
 * Zero checkmark or X glyphs inside.
 */
@Composable
fun NothingSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 4.dp,
        animationSpec = tween(NothingMotion.CROSSFADE_MS, easing = NothingMotion.StandardEase),
        label = "nothingSwitchThumb"
    )
    val trackColor = if (checked) NothingColors.White else Color(0xFF141414)
    val trackBorder = if (checked) NothingColors.White else Color(0xFF5A5A5A)

    Box(
        modifier = modifier
            .size(width = 50.dp, height = 30.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(15.dp))
            .background(trackColor)
            .border(if (checked) 1.dp else 1.5.dp, trackBorder, RoundedCornerShape(15.dp))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    performCrispHaptic(context, strong = checked.not())
                    onCheckedChange(!checked)
                }
            )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = thumbOffset)
                .size(23.dp)
                .clip(CircleShape)
                .background(if (checked) NothingColors.Black else Color.Transparent)
                .border(
                    width = if (checked) 0.dp else 1.8.dp,
                    color = if (checked) Color.Transparent else Color(0xFF8C8C8C),
                    shape = CircleShape
                )
        )
    }
}

/**
 * Authentic Nothing OS sliding segmented pill — inverted white thumb physically slides.
 */
@Composable
fun NothingSegmentedPill(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp
) {
    if (options.isEmpty()) return
    val context = LocalContext.current
    val clamped = selectedIndex.coerceIn(0, options.lastIndex)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(20.dp))
            .background(NothingColors.Surface1)
            .border(1.dp, NothingColors.Hairline, RoundedCornerShape(20.dp))
            .padding(4.dp)
    ) {
        val segWidth = maxWidth / options.size
        val thumbX by animateDpAsState(
            targetValue = segWidth * clamped,
            animationSpec = tween(NothingMotion.SLIDE_MS, easing = NothingMotion.StandardEase),
            label = "nothingSegThumb"
        )
        Box(
            modifier = Modifier
                .offset(x = thumbX)
                .width(segWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(16.dp))
                .background(NothingColors.White)
        )
        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { idx, label ->
                val isSelected = idx == clamped
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                if (!isSelected) {
                                    performCrispHaptic(context, false)
                                    onSelect(idx)
                                }
                            }
                        )
                ) {
                    Text(
                        text = label.uppercase(),
                        fontFamily = NothingFonts.Mono,
                        fontSize = 10.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        letterSpacing = 1.0.sp,
                        color = if (isSelected) NothingColors.Black else NothingColors.GreyDim,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Nothing X radio row: unselected = 20dp hollow circle, selected = thick white donut ring.
 */
@Composable
fun NothingRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sublabel: String? = null
) {
    val context = LocalContext.current
    val strokeW by animateDpAsState(
        targetValue = if (selected) 6.5.dp else 1.8.dp,
        animationSpec = tween(NothingMotion.FAST_MS, easing = NothingMotion.DecelEase),
        label = "donutStroke"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NothingColors.Surface2)
            .border(1.dp, if (selected) NothingColors.HairlineStrong else NothingColors.Hairline, RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    performCrispHaptic(context, false)
                    onClick()
                }
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontFamily = NothingFonts.Sans,
                fontSize = 14.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = NothingColors.White
            )
            if (!sublabel.isNullOrBlank()) {
                Text(
                    text = sublabel,
                    fontFamily = NothingFonts.Mono,
                    fontSize = 10.sp,
                    color = NothingColors.TextDim
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .border(
                    width = strokeW.coerceAtLeast(1.dp),
                    color = if (selected) NothingColors.White else NothingColors.TextDim,
                    shape = CircleShape
                )
        )
    }
}

/**
 * Pure 9×9 complete-circle dot-matrix status glyph (zero clip-path/mask hacks).
 */
@Composable
fun NothingDotGlyph9x9(
    pattern: List<String>,
    dotColor: Color = NothingColors.White,
    modifier: Modifier = Modifier.size(28.dp)
) {
    Canvas(modifier = modifier) {
        val rows = pattern.size.coerceAtLeast(1)
        val cols = pattern.firstOrNull()?.length?.coerceAtLeast(1) ?: 1
        val cell = minOf(size.width / cols, size.height / rows)
        val rad = cell * 0.36f
        val ox = (size.width - cell * cols) / 2f
        val oy = (size.height - cell * rows) / 2f
        for (y in 0 until rows) {
            val row = pattern[y]
            for (x in 0 until minOf(cols, row.length)) {
                val ch = row[x]
                if (ch == '#' || ch == '1' || ch == 'r' || ch == 'y') {
                    val col = when (ch) {
                        'r' -> NothingColors.Red
                        'y' -> NothingColors.Yellow
                        else -> dotColor
                    }
                    drawCircle(
                        color = col,
                        radius = rad,
                        center = Offset(ox + (x + 0.5f) * cell, oy + (y + 0.5f) * cell)
                    )
                }
            }
        }
    }
}

object NothingGlyphPatterns {
    val LOCK_9X9 = listOf(
        "...###...",
        "..#...#..",
        "..#...#..",
        ".#######.",
        ".#######.",
        ".###.###.",
        ".###r###.",
        ".#######.",
        "..#####.."
    )

    val STREAK_9X9 = listOf(
        "....#....",
        "...###...",
        "..##.##..",
        ".###.###.",
        ".##.y.##.",
        ".##yyy##.",
        "..#####..",
        "...###...",
        "....#...."
    )

    val CHECK_9X9 = listOf(
        ".........",
        ".......#.",
        "......##.",
        ".....##..",
        ".#..##...",
        ".####....",
        "..##.....",
        ".........",
        "........."
    )
}

/**
 * Custom Nothing OS geometric settings gear icon:
 * Circular rim, 12 evenly spaced rounded radial teeth (every 30°),
 * hollow center hub ring, and 3 spokes connecting hub to rim at 0° / 120° / 240°.
 */
@Composable
fun NothingSettingsIcon(
    tint: Color = NothingColors.White,
    modifier: Modifier = Modifier.size(20.dp)
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = size.minDimension / 2f
        val strokeW = (maxR * 0.165f).coerceAtLeast(1.2f)
        val outerR = maxR * 0.72f
        val toothTipR = maxR * 0.92f
        val hubR = maxR * 0.21f
        val center = Offset(cx, cy)

        // Outer ring
        drawCircle(
            color = tint,
            radius = outerR,
            center = center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW)
        )

        // 12 evenly spaced rounded radial teeth
        for (i in 0 until 12) {
            val rad = Math.toRadians((i * 30.0))
            val cosA = kotlin.math.cos(rad).toFloat()
            val sinA = kotlin.math.sin(rad).toFloat()
            drawLine(
                color = tint,
                start = Offset(cx + cosA * outerR, cy + sinA * outerR),
                end = Offset(cx + cosA * toothTipR, cy + sinA * toothTipR),
                strokeWidth = strokeW,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }

        // 3 radial spokes (3 o'clock = 0°, 7 o'clock = 120°, 11 o'clock = 240°)
        listOf(0.0, 120.0, 240.0).forEach { deg ->
            val rad = Math.toRadians(deg)
            val cosA = kotlin.math.cos(rad).toFloat()
            val sinA = kotlin.math.sin(rad).toFloat()
            drawLine(
                color = tint,
                start = Offset(cx + cosA * hubR, cy + sinA * hubR),
                end = Offset(cx + cosA * outerR, cy + sinA * outerR),
                strokeWidth = strokeW * 0.92f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }

        // Inner hub ring
        drawCircle(
            color = tint,
            radius = hubR,
            center = center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW)
        )
    }
}

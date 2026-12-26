package com.brainguard.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.brainguard.app.ui.theme.NothingColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class MonkDotParticle(
    val gx: Int,
    val gy: Int,
    val colorKind: Char // 'w', 'r', 'y'
)

/**
 * Interactive Nothing OS dot-matrix Monk hero built purely from crisp circular dots
 * in Pure White (#FFFFFF), Signal Red (#D71921), and subtle Yellow (#FFC700).
 *
 * - Tap anywhere on the Monk to send a smooth circular LED wave ripple outward.
 * - Drag interaction removed per user preference so page scrolling stays effortless.
 * - Monk Mode switches to the levitating meditating pose with an orbiting dot halo.
 */
@Composable
fun InteractiveDotMonk(
    meditating: Boolean,
    alertMode: Boolean = false,
    size: Dp = 246.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val gridLines = remember(meditating) {
        if (meditating) DotMonkData.MEDITATING else DotMonkData.PRAYING
    }

    val particles = remember(gridLines) {
        val list = ArrayList<MonkDotParticle>(540)
        for (y in gridLines.indices) {
            val row = gridLines[y]
            for (x in row.indices) {
                val ch = row[x]
                if (ch == 'w' || ch == 'r' || ch == 'y') {
                    list.add(MonkDotParticle(gx = x, gy = y, colorKind = ch))
                }
            }
        }
        list
    }

    // Tap ripple origin & animation progress
    var rippleActive by remember { mutableStateOf(false) }
    var rippleOriginX by remember { mutableStateOf(DotMonkData.COLS / 2f) }
    var rippleOriginY by remember { mutableStateOf(DotMonkData.ROWS / 2f) }
    var rippleTime by remember { mutableStateOf(0f) }
    var frameTick by remember { mutableLongStateOf(0L) }

    // Gentle idle breathing / levitation + orbit for Monk Mode
    val infinite = rememberInfiniteTransition(label = "dotMonkIdle")
    val floatOffset by infinite.animateFloat(
        initialValue = if (meditating) -5f else -1.8f,
        targetValue = if (meditating) 5f else 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (meditating) 2200 else 3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "monkFloat"
    )
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "monkOrbit"
    )
    val pulseFrac by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "monkPulse"
    )

    // Advance wavy tap ripple only while active (zero idle CPU)
    LaunchedEffect(rippleActive) {
        if (!rippleActive) return@LaunchedEffect
        var lastNanos = 0L
        while (rippleActive) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f
                else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.032f)
                lastNanos = nanos
                rippleTime += dt
                if (rippleTime > 1.08f) {
                    rippleActive = false
                    rippleTime = 0f
                }
                frameTick = nanos
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = if (meditating) "Meditating monk dot matrix"
                else "Praying monk dot matrix"
            }
            .pointerInput(gridLines) {
                detectTapGestures { pos ->
                    val cell = minOf(
                        this.size.width.toFloat() / DotMonkData.COLS,
                        this.size.height.toFloat() / DotMonkData.ROWS
                    )
                    val offsetX = (this.size.width - cell * DotMonkData.COLS) / 2f
                    val offsetY = (this.size.height - cell * DotMonkData.ROWS) / 2f
                    rippleOriginX = (pos.x - offsetX) / cell
                    rippleOriginY = (pos.y - offsetY) / cell
                    rippleTime = 0f
                    rippleActive = true
                    performCrispHaptic(context, strong = false)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION")
            frameTick

            val cell = minOf(
                this.size.width / DotMonkData.COLS,
                this.size.height / DotMonkData.ROWS
            )
            val baseOffsetX = (this.size.width - cell * DotMonkData.COLS) / 2f
            val baseOffsetY = (this.size.height - cell * DotMonkData.ROWS) / 2f + floatOffset.dp.toPx()
            val dotRadius = cell * 0.36f

            if (meditating) {
                val centerX = this.size.width / 2f
                val centerY = this.size.height / 2f + floatOffset.dp.toPx() * 0.4f
                val rx = this.size.width * 0.46f
                val ry = this.size.height * 0.42f
                val count = 16
                for (i in 0 until count) {
                    val deg = orbitAngle + (i * (360f / count))
                    val rad = deg * (PI / 180.0)
                    val ox = centerX + (cos(rad) * rx).toFloat()
                    val oy = centerY + (sin(rad) * ry).toFloat()
                    val orbitColor = when {
                        i % 8 == 0 -> NothingColors.Yellow.copy(alpha = 0.92f)
                        i % 4 == 0 -> NothingColors.Red.copy(alpha = 0.88f)
                        else -> Color.White.copy(alpha = 0.24f)
                    }
                    val orbitR = if (i % 4 == 0) dotRadius * 1.05f else dotRadius * 0.58f
                    drawCircle(color = orbitColor, radius = orbitR, center = Offset(ox, oy))
                }
            }

            val yellowStepAlpha = if (meditating) {
                0.70f + 0.30f * (((pulseFrac * 4f).toInt() % 2).toFloat())
            } else 1f

            val rippleRadius = rippleTime * 38f
            val rippleBand = 3.4f

            for (i in particles.indices) {
                val p = particles[i]
                var drawX = baseOffsetX + (p.gx + 0.5f) * cell
                var drawY = baseOffsetY + (p.gy + 0.5f) * cell
                var r = dotRadius

                var color = when (p.colorKind) {
                    'r' -> NothingColors.Red
                    'y' -> NothingColors.Yellow.copy(alpha = yellowStepAlpha)
                    else -> if (alertMode && p.gy > 20) NothingColors.Red else NothingColors.White
                }

                if (rippleActive) {
                    val d = hypot(p.gx - rippleOriginX, p.gy - rippleOriginY)
                    val delta = abs(d - rippleRadius)
                    if (delta < rippleBand) {
                        val wave = (1f - delta / rippleBand) * (1f - rippleTime * 0.82f)
                        r *= (1f + wave * 0.45f)
                        val nx = if (d > 0.01f) (p.gx - rippleOriginX) / d else 0f
                        val ny = if (d > 0.01f) (p.gy - rippleOriginY) / d else 0f
                        drawX += nx * wave * cell * 0.95f
                        drawY += ny * wave * cell * 0.95f
                        if (p.colorKind == 'w' && wave > 0.50f) {
                            color = NothingColors.Yellow
                        }
                    }
                }

                drawCircle(
                    color = color,
                    radius = r.coerceAtLeast(1f),
                    center = Offset(drawX, drawY)
                )
            }
        }
    }
}

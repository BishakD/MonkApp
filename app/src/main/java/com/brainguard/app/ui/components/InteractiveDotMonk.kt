package com.brainguard.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

private data class MonkDotParticle(
    val gx: Int,
    val gy: Int,
    val colorKind: Char, // 'w', 'r', 'y'
    var ox: Float = 0f,  // offset from home in normalized cell units
    var oy: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f
)

/**
 * Interactive Nothing OS dot-matrix Monk hero built purely from crisp circular dots
 * in Pure White (#FFFFFF), Signal Red (#D71921), and subtle Yellow (#FFC700).
 *
 * - Dragging a finger across the Monk physically parts/ripples the tiny dots and they
 *   smoothly snap back to formation with damped mechanical physics.
 * - Tapping sends a crisp circular LED ripple wave outward from the tap point.
 * - Monk Mode switches smoothly to the meditating pose with gentle levitation and
 *   an orbiting ring of dots.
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

    // Touch coordinates in normalized grid space (-1..COLS+1, -1..ROWS+1)
    var pointerActive by remember { mutableStateOf(false) }
    var pointerGridX by remember { mutableStateOf(0f) }
    var pointerGridY by remember { mutableStateOf(0f) }
    var lastHapticZone by remember { mutableIntStateOf(-1) }

    // Tap ripple origin & progress
    var rippleActive by remember { mutableStateOf(false) }
    var rippleOriginX by remember { mutableStateOf(DotMonkData.COLS / 2f) }
    var rippleOriginY by remember { mutableStateOf(DotMonkData.ROWS / 2f) }
    var rippleTime by remember { mutableStateOf(0f) }

    // Monotonic frame tick to trigger Canvas redraw when particles move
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

    // Smooth damped spring-back physics loop (runs only while interacting or settling)
    LaunchedEffect(particles, pointerActive, rippleActive) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f
                else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.032f)
                lastNanos = nanos

                if (rippleActive) {
                    rippleTime += dt
                    if (rippleTime > 1.05f) {
                        rippleActive = false
                        rippleTime = 0f
                    }
                }

                var maxEnergy = 0f
                val interactRadius = 5.4f
                val interactRadiusSq = interactRadius * interactRadius
                val stiffness = 210f
                val damping = 16.5f // critically damped: crisp mechanical return, zero mush

                for (i in particles.indices) {
                    val p = particles[i]
                    var fx = -stiffness * p.ox - damping * p.vx
                    var fy = -stiffness * p.oy - damping * p.vy

                    if (pointerActive) {
                        val dx = (p.gx + p.ox) - pointerGridX
                        val dy = (p.gy + p.oy) - pointerGridY
                        val distSq = dx * dx + dy * dy
                        if (distSq < interactRadiusSq && distSq > 0.0001f) {
                            val dist = sqrt(distSq)
                            val strength = (1f - dist / interactRadius)
                            val push = strength * strength * 420f
                            val nx = dx / dist
                            val ny = dy / dist
                            // Radial part + tiny tangential swirl for organic sand-of-dots feel
                            fx += nx * push - ny * push * 0.22f
                            fy += ny * push + nx * push * 0.22f
                        }
                    }

                    p.vx += fx * dt
                    p.vy += fy * dt
                    p.ox = (p.ox + p.vx * dt).coerceIn(-6.5f, 6.5f)
                    p.oy = (p.oy + p.vy * dt).coerceIn(-6.5f, 6.5f)

                    val e = p.ox * p.ox + p.oy * p.oy + p.vx * p.vx + p.vy * p.vy
                    if (e > maxEnergy) maxEnergy = e
                }

                frameTick = nanos
                if (!pointerActive && !rippleActive && maxEnergy < 0.0008f) {
                    for (i in particles.indices) {
                        particles[i].ox = 0f
                        particles[i].oy = 0f
                        particles[i].vx = 0f
                        particles[i].vy = 0f
                    }
                    return@withFrameNanos
                }
            }
            if (!pointerActive && !rippleActive) {
                var settled = true
                for (i in particles.indices) {
                    val p = particles[i]
                    if (p.ox != 0f || p.oy != 0f || p.vx != 0f || p.vy != 0f) {
                        settled = false
                        break
                    }
                }
                if (settled) break
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = if (meditating) "Interactive meditating monk dot matrix"
                else "Interactive praying monk dot matrix"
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
            .pointerInput(gridLines) {
                detectDragGestures(
                    onDragStart = { pos ->
                        val cell = minOf(
                            this.size.width.toFloat() / DotMonkData.COLS,
                            this.size.height.toFloat() / DotMonkData.ROWS
                        )
                        val offsetX = (this.size.width - cell * DotMonkData.COLS) / 2f
                        val offsetY = (this.size.height - cell * DotMonkData.ROWS) / 2f
                        pointerGridX = (pos.x - offsetX) / cell
                        pointerGridY = (pos.y - offsetY) / cell
                        pointerActive = true
                        lastHapticZone = ((pointerGridY.toInt() / 6) * 8) + (pointerGridX.toInt() / 6)
                        performCrispHaptic(context, strong = false)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val pos = change.position
                        val cell = minOf(
                            this.size.width.toFloat() / DotMonkData.COLS,
                            this.size.height.toFloat() / DotMonkData.ROWS
                        )
                        val offsetX = (this.size.width - cell * DotMonkData.COLS) / 2f
                        val offsetY = (this.size.height - cell * DotMonkData.ROWS) / 2f
                        pointerGridX = (pos.x - offsetX) / cell
                        pointerGridY = (pos.y - offsetY) / cell
                        val zone = ((pointerGridY.toInt() / 6) * 8) + (pointerGridX.toInt() / 6)
                        if (zone != lastHapticZone) {
                            lastHapticZone = zone
                            performCrispHaptic(context, strong = false)
                        }
                    },
                    onDragEnd = {
                        pointerActive = false
                        lastHapticZone = -1
                    },
                    onDragCancel = {
                        pointerActive = false
                        lastHapticZone = -1
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Touch frameTick so Canvas invalidates while physics are active
            @Suppress("UNUSED_EXPRESSION")
            frameTick

            val cell = minOf(
                this.size.width / DotMonkData.COLS,
                this.size.height / DotMonkData.ROWS
            )
            val baseOffsetX = (this.size.width - cell * DotMonkData.COLS) / 2f
            val baseOffsetY = (this.size.height - cell * DotMonkData.ROWS) / 2f + floatOffset.dp.toPx()
            val dotRadius = cell * 0.36f

            // Subtle orbiting dot halo when Monk Mode is active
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
                        i % 8 == 0 -> NothingColors.Yellow.copy(alpha = 0.90f)
                        i % 4 == 0 -> NothingColors.Red.copy(alpha = 0.85f)
                        else -> Color.White.copy(alpha = 0.24f)
                    }
                    val orbitR = if (i % 4 == 0) dotRadius * 1.05f else dotRadius * 0.58f
                    drawCircle(color = orbitColor, radius = orbitR, center = Offset(ox, oy))
                }
            }

            // Stepped blink on forehead yellow dot for subtle LED character
            val yellowStepAlpha = if (meditating) {
                0.70f + 0.30f * (((pulseFrac * 4f).toInt() % 2).toFloat())
            } else 1f

            val rippleRadius = rippleTime * 38f
            val rippleBand = 3.2f

            for (i in particles.indices) {
                val p = particles[i]
                var drawX = baseOffsetX + (p.gx + p.ox + 0.5f) * cell
                var drawY = baseOffsetY + (p.gy + p.oy + 0.5f) * cell
                var r = dotRadius

                val disp = hypot(p.ox, p.oy)
                var color = when (p.colorKind) {
                    'r' -> if (alertMode) NothingColors.Red else NothingColors.Red
                    'y' -> NothingColors.Yellow.copy(alpha = yellowStepAlpha)
                    else -> if (alertMode && p.gy > 20) NothingColors.Red else NothingColors.White
                }

                // Active finger displacement brightens & pops dots subtly
                if (disp > 0.25f) {
                    val boost = (disp / 4.2f).coerceIn(0f, 1f)
                    r *= (1f + boost * 0.32f)
                    if (p.colorKind == 'r' && boost > 0.55f) {
                        color = NothingColors.Yellow.copy(alpha = 0.95f)
                    }
                }

                // Tap concentric LED wave ripple
                if (rippleActive) {
                    val d = hypot(p.gx - rippleOriginX, p.gy - rippleOriginY)
                    val delta = kotlin.math.abs(d - rippleRadius)
                    if (delta < rippleBand) {
                        val wave = (1f - delta / rippleBand) * (1f - rippleTime * 0.85f)
                        r *= (1f + wave * 0.42f)
                        val nx = if (d > 0.01f) (p.gx - rippleOriginX) / d else 0f
                        val ny = if (d > 0.01f) (p.gy - rippleOriginY) / d else 0f
                        drawX += nx * wave * cell * 0.9f
                        drawY += ny * wave * cell * 0.9f
                        if (p.colorKind == 'w' && wave > 0.52f) {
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

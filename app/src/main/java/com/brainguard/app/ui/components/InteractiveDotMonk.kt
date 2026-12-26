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
import androidx.compose.ui.graphics.Brush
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
import kotlin.random.Random

private data class MonkDotParticle(
    val gx: Int,
    val gy: Int,
    val colorKind: Char // 'w', 'r', 'y'
)

private data class AuraSpark(
    val startX: Float,  // grid space X on monk silhouette edge
    val startY: Float,  // grid space Y on monk silhouette edge
    val dirX: Float,    // outward unit direction X
    val dirY: Float,    // outward unit direction Y
    val speed: Float,   // grid units per second
    val phaseOffset: Float, // 0..1 continuous cycle offset
    val baseSize: Float // relative dot scale
)

/**
 * Interactive Nothing OS dot-matrix Monk hero built purely from crisp circular dots
 * in Pure White (#FFFFFF), Signal Red (#D71921), and subtle Yellow (#FFC700).
 *
 * - Tap anywhere on the Monk to send a smooth circular LED wave ripple outward
 *   and briefly surge the golden-yellow aura glow in Monk Mode.
 * - Monk Mode displays the levitating meditating pose with continuous golden-yellow
 *   dots radiating outward from around the entire body silhouette and fading into AMOLED black.
 */
@Composable
fun InteractiveDotMonk(
    meditating: Boolean,
    alertMode: Boolean = false,
    size: Dp = 246.dp,
    animate: Boolean = true,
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

    // Precompute outward aura emitter dots along the outer perimeter of the monk's whole body
    val auraSparks = remember(gridLines) {
        val rng = Random(42)
        val rows = gridLines.size
        val cols = gridLines.firstOrNull()?.length ?: DotMonkData.COLS
        val cx = cols / 2f
        val cy = rows / 2f
        val edgePoints = mutableListOf<Pair<Int, Int>>()
        for (y in 1 until rows - 1) {
            for (x in 1 until cols - 1) {
                if (gridLines[y][x] != '.') {
                    val isEdge = gridLines[y - 1][x] == '.' ||
                        gridLines[y + 1][x] == '.' ||
                        gridLines[y][x - 1] == '.' ||
                        gridLines[y][x + 1] == '.'
                    if (isEdge) edgePoints.add(x to y)
                }
            }
        }
        if (edgePoints.isEmpty()) emptyList()
        else List(38) { idx ->
            val (ex, ey) = edgePoints[(idx * edgePoints.size) / 38]
            val dx = ex - cx
            val dy = ey - cy
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val jitter = (rng.nextFloat() - 0.5f) * 0.25f
            AuraSpark(
                startX = ex.toFloat(),
                startY = ey.toFloat(),
                dirX = (dx / len) + jitter,
                dirY = (dy / len) - 0.14f, // slight serene upward drift
                speed = 4.2f + rng.nextFloat() * 3.8f,
                phaseOffset = rng.nextFloat(),
                baseSize = 0.52f + rng.nextFloat() * 0.42f
            )
        }
    }

    // Tap ripple origin & animation progress
    var rippleActive by remember { mutableStateOf(false) }
    var rippleOriginX by remember { mutableStateOf(DotMonkData.COLS / 2f) }
    var rippleOriginY by remember { mutableStateOf(DotMonkData.ROWS / 2f) }
    var rippleTime by remember { mutableStateOf(0f) }
    var frameTick by remember { mutableLongStateOf(0L) }

    // Gentle idle breathing / levitation + continuous yellow aura emission clock.
    // Paused completely when off-screen so neighboring HorizontalPager pages cost 0 FPS.
    val floatOffset: Float
    val auraCycle: Float
    val pulseFrac: Float
    if (animate) {
        val infinite = rememberInfiniteTransition(label = "dotMonkIdle")
        val f by infinite.animateFloat(
            initialValue = if (meditating) -5f else -1.8f,
            targetValue = if (meditating) 5f else 1.8f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (meditating) 2200 else 3000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "monkFloat"
        )
        val a by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "monkAuraCycle"
        )
        val p by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "monkPulse"
        )
        floatOffset = f
        auraCycle = a
        pulseFrac = p
    } else {
        floatOffset = 0f
        auraCycle = 0f
        pulseFrac = 0f
    }

    LaunchedEffect(rippleActive) {
        if (!rippleActive) return@LaunchedEffect
        var lastNanos = 0L
        while (rippleActive) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f
                else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.032f)
                lastNanos = nanos
                rippleTime += dt
                if (rippleTime > 1.15f) {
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
                    performCrispHaptic(context, strong = meditating)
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

            // Interactive tap surge boost (0f calm -> 1f glowing surge on tap)
            val tapGlow = if (rippleActive) {
                (1f - (rippleTime / 1.15f)).coerceIn(0f, 1f).let { it * it }
            } else 0f

            // Soft golden-yellow aura glow behind meditating monk (intensifies when tapped!)
            if (meditating) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f + floatOffset.dp.toPx() * 0.5f)
                val glowAlpha = 0.14f + 0.04f * sin(auraCycle * 2f * PI).toFloat() + tapGlow * 0.24f
                val glowRadius = this.size.minDimension * (0.48f + tapGlow * 0.12f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            NothingColors.Yellow.copy(alpha = glowAlpha),
                            NothingColors.Yellow.copy(alpha = glowAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = center
                )

                // Continuous radiating golden-yellow dots drifting outward from the whole body & fading out
                val speedMult = 1f + tapGlow * 0.75f
                for (s in auraSparks) {
                    val t = (auraCycle + s.phaseOffset) % 1f
                    val travel = t * s.speed * speedMult
                    val sx = baseOffsetX + (s.startX + s.dirX * travel + 0.5f) * cell
                    val sy = baseOffsetY + (s.startY + s.dirY * travel + 0.5f) * cell
                    // Smooth fade in right off body edge, then gentle fade out into AMOLED black
                    val fadeIn = (t / 0.14f).coerceIn(0f, 1f)
                    val fadeOut = (1f - t).let { it * it }
                    val alpha = (fadeIn * fadeOut * (0.85f + tapGlow * 0.25f)).coerceIn(0f, 1f)
                    val r = dotRadius * s.baseSize * (1f - t * 0.45f) * (1f + tapGlow * 0.30f)
                    if (alpha > 0.02f && r > 0.8f) {
                        drawCircle(
                            color = NothingColors.Yellow.copy(alpha = alpha),
                            radius = r,
                            center = Offset(sx, sy)
                        )
                    }
                }
            }

            val yellowStepAlpha = if (meditating) {
                0.72f + 0.28f * (((pulseFrac * 4f).toInt() % 2).toFloat())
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
                        val wave = (1f - delta / rippleBand) * (1f - rippleTime * 0.78f)
                        r *= (1f + wave * 0.45f)
                        val nx = if (d > 0.01f) (p.gx - rippleOriginX) / d else 0f
                        val ny = if (d > 0.01f) (p.gy - rippleOriginY) / d else 0f
                        drawX += nx * wave * cell * 0.95f
                        drawY += ny * wave * cell * 0.95f
                        if (p.colorKind == 'w' && wave > 0.45f) {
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

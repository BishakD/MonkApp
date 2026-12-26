package com.brainguard.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private enum class CatMood {
    IDLE,
    PLAY_BALL,
    SUNGLASSES,
    SLEEPING
}

private data class PixelSprite(
    val width: Int,
    val height: Int,
    val pixels: IntArray
) {
    companion object {
        fun fromGrid(lines: List<String>): PixelSprite {
            val h = lines.size
            val w = lines.maxOfOrNull { it.length } ?: 1
            val arr = IntArray(w * h)
            for (y in 0 until h) {
                val row = lines[y]
                for (x in row.indices) {
                    arr[y * w + x] = NekoCatData.argbFor(row[x])
                }
            }
            return PixelSprite(w, h, arr)
        }
    }
}

private val IDLE_SPRITES by lazy {
    listOf(
        PixelSprite.fromGrid(NekoCatData.IDLE_OPEN),
        PixelSprite.fromGrid(NekoCatData.IDLE_BREATHE),
        PixelSprite.fromGrid(NekoCatData.IDLE_OPEN),
        PixelSprite.fromGrid(NekoCatData.IDLE_BLINK),
        PixelSprite.fromGrid(NekoCatData.IDLE_OPEN),
        PixelSprite.fromGrid(NekoCatData.IDLE_EAR),
        PixelSprite.fromGrid(NekoCatData.IDLE_BREATHE),
        PixelSprite.fromGrid(NekoCatData.IDLE_OPEN),
    )
}

private val SHADES_SPRITES by lazy {
    listOf(
        PixelSprite.fromGrid(NekoCatData.SHADES_0),
        PixelSprite.fromGrid(NekoCatData.SHADES_GLINT1),
        PixelSprite.fromGrid(NekoCatData.SHADES_GLINT2),
        PixelSprite.fromGrid(NekoCatData.SHADES_GLINT3),
        PixelSprite.fromGrid(NekoCatData.SHADES_0),
        PixelSprite.fromGrid(NekoCatData.SHADES_0),
    )
}

private val SLEEP_SPRITES by lazy {
    listOf(
        PixelSprite.fromGrid(NekoCatData.SLEEP_0),
        PixelSprite.fromGrid(NekoCatData.SLEEP_0),
        PixelSprite.fromGrid(NekoCatData.SLEEP_1),
        PixelSprite.fromGrid(NekoCatData.SLEEP_2),
        PixelSprite.fromGrid(NekoCatData.SLEEP_1),
    )
}

private val WALK_SPRITES by lazy {
    listOf(
        PixelSprite.fromGrid(NekoCatData.WALK_0),
        PixelSprite.fromGrid(NekoCatData.WALK_1),
        PixelSprite.fromGrid(NekoCatData.WALK_2),
        PixelSprite.fromGrid(NekoCatData.WALK_3),
    )
}

private val BAT_SPRITE by lazy { PixelSprite.fromGrid(NekoCatData.BAT_0) }
private val JUMP_SPRITE by lazy { PixelSprite.fromGrid(NekoCatData.JUMP_0) }
private val BALL_SPRITE by lazy { PixelSprite.fromGrid(NekoCatData.YARN_BALL) }
private val Z_SPRITE by lazy { PixelSprite.fromGrid(NekoCatData.PIXEL_Z) }
private val HEART_SPRITE by lazy { PixelSprite.fromGrid(NekoCatData.PIXEL_HEART) }

/**
 * Interactive 12 fps retro pixel-art cat playground for NekoNap.
 * - Normal home state: autonomously breathes/blinks, pops on cool sunglasses, and chases/bats
 *   a signal-red yarn ball across the 2D floor area!
 * - Tapping throws the ball toward the tap or makes the cat hop with a floating pixel heart.
 * - [sleeping] (Focus timer active): curls into a cozy breathing nap with rising pixel Zs.
 * - [lockedIn] (Nap Mode / lock active): guards in cool gleaming pixel sunglasses.
 * - [alertMode] (over daily limit): unbothered shades with a subtle red alert dot.
 */
@Composable
fun InteractiveNekoCat(
    modifier: Modifier = Modifier,
    sleeping: Boolean = false,
    lockedIn: Boolean = false,
    alertMode: Boolean = false,
    forceShades: Boolean = false,
    areaHeight: Dp = 212.dp,
    spriteScaleDp: Dp = 5.5.dp,
    animate: Boolean = true
) {
    val context = LocalContext.current
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    // Normalized 2D play coordinates: X in [0.18..0.82] across play area width
    var catX by remember { mutableFloatStateOf(0.5f) }
    var catJumpY by remember { mutableFloatStateOf(0f) } // positive = airborne px
    var catFacingRight by remember { mutableStateOf(true) }
    var batFramesLeft by remember { mutableIntStateOf(0) }
    var hopVy by remember { mutableFloatStateOf(0f) }

    var mood by remember { mutableStateOf(CatMood.IDLE) }
    var moodTicksLeft by remember { mutableIntStateOf(48) }
    var tick by remember { mutableIntStateOf(0) }

    // Bouncy signal-red yarn ball physics (normalized X, elevation Y above floor)
    var ballVisible by remember { mutableStateOf(false) }
    var ballX by remember { mutableFloatStateOf(0.72f) }
    var ballY by remember { mutableFloatStateOf(0f) }
    var ballVx by remember { mutableFloatStateOf(0f) }
    var ballVy by remember { mutableFloatStateOf(0f) }

    // Floating heart pop on tap
    var heartTicks by remember { mutableIntStateOf(0) }
    var heartX by remember { mutableFloatStateOf(0.5f) }

    val effectiveMood = when {
        sleeping -> CatMood.SLEEPING
        lockedIn || forceShades || alertMode -> CatMood.SUNGLASSES
        else -> mood
    }

    LaunchedEffect(animate, sleeping, lockedIn, forceShades, alertMode) {
        if (!animate) return@LaunchedEffect
        val rng = Random(System.currentTimeMillis())
        val frameDelayMs = if (sleeping) 115L else 84L // ~9 fps nap / ~12 fps lively play

        while (true) {
            tick += 1
            if (heartTicks > 0) heartTicks -= 1

            // Apply cat vertical hop physics
            if (catJumpY > 0f || hopVy != 0f) {
                catJumpY += hopVy
                hopVy -= 2.6f
                if (catJumpY <= 0f) {
                    catJumpY = 0f
                    hopVy = 0f
                }
            }

            if (sleeping) {
                // Smoothly drift back toward center to nap peacefully
                catX += (0.5f - catX) * 0.14f
                ballVisible = false
                batFramesLeft = 0
            } else if (lockedIn || forceShades || alertMode) {
                catX += (0.5f - catX) * 0.14f
                ballVisible = false
                batFramesLeft = 0
            } else {
                // Autonomous playful Neko life-cycle!
                moodTicksLeft -= 1
                if (moodTicksLeft <= 0) {
                    when (mood) {
                        CatMood.IDLE -> {
                            // Favor ball-play frequently so it feels alive and fun!
                            mood = if (rng.nextFloat() < 0.65f) CatMood.PLAY_BALL else CatMood.SUNGLASSES
                            if (mood == CatMood.PLAY_BALL) {
                                moodTicksLeft = rng.nextInt(72, 110) // ~6–9s
                                ballVisible = true
                                ballX = if (catX < 0.5f) 0.78f else 0.22f
                                ballY = 58f
                                ballVx = if (ballX > catX) -0.008f else 0.008f
                                ballVy = 4.5f
                            } else {
                                moodTicksLeft = rng.nextInt(46, 70) // ~4–6s
                                ballVisible = false
                            }
                        }
                        CatMood.PLAY_BALL -> {
                            mood = if (rng.nextFloat() < 0.45f) CatMood.SUNGLASSES else CatMood.IDLE
                            moodTicksLeft = rng.nextInt(44, 68)
                            ballVisible = false
                            batFramesLeft = 0
                        }
                        CatMood.SUNGLASSES, CatMood.SLEEPING -> {
                            mood = CatMood.IDLE
                            moodTicksLeft = rng.nextInt(38, 60)
                            ballVisible = false
                        }
                    }
                }

                if (mood == CatMood.PLAY_BALL) {
                    ballVisible = true
                    // Ball 2D bounce physics
                    ballX += ballVx
                    if (ballX < 0.12f) {
                        ballX = 0.12f
                        ballVx = abs(ballVx) * 0.88f
                    } else if (ballX > 0.88f) {
                        ballX = 0.88f
                        ballVx = -abs(ballVx) * 0.88f
                    }
                    ballY += ballVy
                    ballVy -= 2.2f
                    if (ballY <= 0f) {
                        ballY = 0f
                        ballVy = if (abs(ballVy) > 2.8f) -ballVy * 0.64f else 0f
                        ballVx *= 0.92f
                    }

                    // Cat chases the ball across the 2D floor and bats it!
                    val dx = ballX - catX
                    if (batFramesLeft > 0) {
                        batFramesLeft -= 1
                    } else if (abs(dx) > 0.11f) {
                        catFacingRight = dx > 0f
                        val step = (dx.coerceIn(-0.028f, 0.028f))
                        catX = (catX + step).coerceIn(0.18f, 0.82f)
                        // Occasional cute pounce hop if ball is airborne
                        if (ballY > 22f && catJumpY == 0f && abs(dx) < 0.24f && rng.nextFloat() < 0.14f) {
                            hopVy = 9.5f
                        }
                    } else {
                        // In swatting range — BAT THE BALL!
                        catFacingRight = if (catX < 0.30f) true else if (catX > 0.70f) false else rng.nextBoolean()
                        batFramesLeft = 4
                        val pushDir = if (catFacingRight) 1f else -1f
                        ballVx = pushDir * (0.024f + rng.nextFloat() * 0.018f)
                        ballVy = 11.5f + rng.nextFloat() * 4.5f
                        if (catJumpY == 0f && rng.nextFloat() < 0.45f) {
                            hopVy = 7.5f
                        }
                    }
                } else {
                    // Gently meander back toward center while sitting
                    catX += (0.5f - catX) * 0.06f
                }
            }

            delay(frameDelayMs)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(areaHeight)
            .onSizeChanged { canvasSize = it }
            .pointerInput(sleeping, lockedIn, forceShades, alertMode) {
                detectTapGestures { offset ->
                    val w = canvasSize.width.coerceAtLeast(1).toFloat()
                    val tapNormX = (offset.x / w).coerceIn(0.12f, 0.88f)
                    val nearCat = abs(tapNormX - catX) < 0.16f

                    performCrispHaptic(context, strong = nearCat)

                    if (sleeping) {
                        // Gentle purr wiggle without waking the napping cat
                        heartX = catX
                        heartTicks = 12
                    } else if (lockedIn || forceShades || alertMode) {
                        // Cool hop + heart reaction
                        hopVy = 9f
                        heartX = catX
                        heartTicks = 14
                    } else if (nearCat) {
                        // Tapping the cat directly cycles mood & shows a happy pixel heart!
                        heartX = catX
                        heartTicks = 16
                        hopVy = 10f
                        when (mood) {
                            CatMood.IDLE -> {
                                mood = CatMood.SUNGLASSES
                                moodTicksLeft = 58
                                ballVisible = false
                            }
                            CatMood.SUNGLASSES -> {
                                mood = CatMood.PLAY_BALL
                                moodTicksLeft = 95
                                ballVisible = true
                                ballX = if (catX < 0.5f) 0.72f else 0.28f
                                ballY = 48f
                                ballVx = if (ballX > catX) 0.014f else -0.014f
                                ballVy = 10f
                            }
                            else -> {
                                mood = CatMood.IDLE
                                moodTicksLeft = 48
                                ballVisible = false
                            }
                        }
                    } else {
                        // Tapping anywhere in the 2D play area tosses the red ball right there!
                        mood = CatMood.PLAY_BALL
                        moodTicksLeft = 105
                        ballVisible = true
                        ballX = tapNormX
                        ballY = 64f
                        ballVx = ((catX - tapNormX) * 0.03f).coerceIn(-0.025f, 0.025f)
                        ballVy = 9.5f
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cell = spriteScaleDp.toPx().coerceAtLeast(2f)
            val floorY = size.height - 20.dp.toPx()

            // Subtle ambient dot aura when locked in or sleeping
            if (lockedIn || sleeping) {
                val pulse = 0.08f + 0.04f * sin(tick * 0.28f).toFloat()
                drawCircle(
                    color = Color(0xFFFFC700).copy(alpha = pulse),
                    radius = size.minDimension * 0.44f,
                    center = Offset(size.width * catX, floorY - cell * 10f)
                )
            }

            // Pick active pixel sprite frame
            val (sprite, flipX) = when (effectiveMood) {
                CatMood.SLEEPING -> SLEEP_SPRITES[(tick / 3) % SLEEP_SPRITES.size] to false
                CatMood.SUNGLASSES -> {
                    val idx = when {
                        tick % 24 in 0..3 -> tick % 24
                        else -> 0
                    }
                    SHADES_SPRITES[idx.coerceIn(0, SHADES_SPRITES.lastIndex)] to false
                }
                CatMood.PLAY_BALL -> {
                    val sp = when {
                        catJumpY > 4f -> JUMP_SPRITE
                        batFramesLeft > 0 -> BAT_SPRITE
                        else -> WALK_SPRITES[tick % WALK_SPRITES.size]
                    }
                    sp to !catFacingRight
                }
                CatMood.IDLE -> IDLE_SPRITES[(tick / 5) % IDLE_SPRITES.size] to false
            }

            val spriteW = sprite.width * cell
            val spriteH = sprite.height * cell
            val drawLeft = size.width * catX - spriteW / 2f
            val drawTop = floorY - spriteH - catJumpY

            // Draw pixel cat shadow grounding it softly on the 2D floor (monochrome flat pill)
            val shadowScale = (1f - (catJumpY / 140f)).coerceIn(0.55f, 1f)
            drawRect(
                color = Color.White.copy(alpha = 0.07f * shadowScale),
                topLeft = Offset(size.width * catX - (spriteW * 0.34f * shadowScale), floorY - cell * 0.3f),
                size = Size(spriteW * 0.68f * shadowScale, cell * 0.65f)
            )

            drawPixelSprite(
                sprite = sprite,
                left = drawLeft,
                top = drawTop,
                pixelSize = cell,
                flipX = flipX
            )

            // Draw bouncy red yarn ball when playing!
            if (ballVisible && effectiveMood == CatMood.PLAY_BALL) {
                val bCell = (cell * 0.92f).coerceAtLeast(2f)
                val bw = BALL_SPRITE.width * bCell
                val bh = BALL_SPRITE.height * bCell
                val bx = size.width * ballX - bw / 2f
                val by = floorY - bh - ballY
                drawPixelSprite(
                    sprite = BALL_SPRITE,
                    left = bx,
                    top = by,
                    pixelSize = bCell,
                    flipX = (tick / 2) % 2 == 1
                )
            }

            // Rising pixel Zzz animation while Focus timer is running (sleeping!)
            if (effectiveMood == CatMood.SLEEPING) {
                val zBaseX = drawLeft + spriteW * 0.22f
                val zBaseY = drawTop + spriteH * 0.30f
                for (i in 0 until 3) {
                    val phase = ((tick * 0.055f) + i * 0.33f) % 1f
                    val zx = zBaseX - phase * cell * 3.5f + sin(phase * PI * 2).toFloat() * cell * 0.8f
                    val zy = zBaseY - phase * cell * 8.5f
                    val alpha = (sin(phase * PI).toFloat()).coerceIn(0f, 1f) * 0.92f
                    val scale = (0.55f + phase * 0.35f) * cell
                    drawPixelSprite(
                        sprite = Z_SPRITE,
                        left = zx,
                        top = zy,
                        pixelSize = scale,
                        alpha = alpha
                    )
                }
            }

            // Red alert dot indicator when over daily limit
            if (alertMode && !sleeping && !lockedIn) {
                val pulseA = if ((tick / 4) % 2 == 0) 1f else 0.35f
                drawCircle(
                    color = Color(0xFFD71921).copy(alpha = pulseA),
                    radius = cell * 0.95f,
                    center = Offset(size.width * catX + spriteW * 0.36f, drawTop + cell * 2f)
                )
            }

            // Floating pixel heart when tapped!
            if (heartTicks > 0) {
                val p = 1f - (heartTicks / 16f).coerceIn(0f, 1f)
                val hx = size.width * heartX - (HEART_SPRITE.width * cell * 0.65f) / 2f
                val hy = drawTop - cell * 2f - p * cell * 6f
                drawPixelSprite(
                    sprite = HEART_SPRITE,
                    left = hx,
                    top = hy,
                    pixelSize = cell * 0.65f,
                    alpha = (1f - p * p).coerceIn(0f, 1f)
                )
            }
        }
    }
}

private fun DrawScope.drawPixelSprite(
    sprite: PixelSprite,
    left: Float,
    top: Float,
    pixelSize: Float,
    flipX: Boolean = false,
    alpha: Float = 1f
) {
    val sz = Size(pixelSize + 0.45f, pixelSize + 0.45f) // tiny overlap prevents hairline seams
    val pixels = sprite.pixels
    val w = sprite.width
    val h = sprite.height
    for (y in 0 until h) {
        val rowOffset = y * w
        val py = top + y * pixelSize
        for (x in 0 until w) {
            val argb = pixels[rowOffset + x]
            if (argb != 0) {
                val dx = if (flipX) (w - 1 - x) else x
                val px = left + dx * pixelSize
                drawRect(
                    color = Color(argb).copy(alpha = ((argb ushr 24) / 255f) * alpha),
                    topLeft = Offset(px, py),
                    size = sz
                )
            }
        }
    }
}

package com.brainguard.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private const val PREFS_NAME = "nekonap_cat"
private const val KEY_SELECTED_POSE = "selected_pose"

/**
 * Calm, cozy tap-selectable cat variants for NekoNap.
 * Never switches automatically — stays on the user's chosen pose indefinitely.
 */
private enum class CatPose {
    IDLE,        // Default: classic sitting orange tabby (no sunglasses)
    SUNGLASSES,  // Cool front-facing shades with subtle lens glint sweep
    LOAF,        // Cozy tucked-in loaf, mostly still with slow sleepy blinks
    GROOM_BELLY  // One leg up, one down: licks belly -> looks at camera -> scratches belly
}

private class PixelSprite(
    val width: Int,
    val height: Int,
    val pixels: IntArray
) {
    val bitmap: ImageBitmap by lazy {
        Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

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

private val IDLE_FRAMES by lazy {
    listOf(
        PixelSprite.fromGrid(NekoCatData.IDLE_OPEN),
        PixelSprite.fromGrid(NekoCatData.IDLE_OPEN),
        PixelSprite.fromGrid(NekoCatData.IDLE_OPEN),
        PixelSprite.fromGrid(NekoCatData.IDLE_BREATHE),
        PixelSprite.fromGrid(NekoCatData.IDLE_BREATHE),
        PixelSprite.fromGrid(NekoCatData.IDLE_OPEN),
        PixelSprite.fromGrid(NekoCatData.IDLE_BLINK),
        PixelSprite.fromGrid(NekoCatData.IDLE_OPEN),
        PixelSprite.fromGrid(NekoCatData.IDLE_OPEN),
        PixelSprite.fromGrid(NekoCatData.IDLE_EAR),
        PixelSprite.fromGrid(NekoCatData.IDLE_OPEN),
        PixelSprite.fromGrid(NekoCatData.IDLE_BREATHE),
    )
}

private val SHADES_FRAMES by lazy {
    val base = PixelSprite.fromGrid(NekoCatData.SHADES_0)
    val g1 = PixelSprite.fromGrid(NekoCatData.SHADES_GLINT1)
    val g2 = PixelSprite.fromGrid(NekoCatData.SHADES_GLINT2)
    val g3 = PixelSprite.fromGrid(NekoCatData.SHADES_GLINT3)
    listOf(base, base, base, base, base, base, g1, g2, g3, base, base, base)
}

private val LOAF_FRAMES by lazy {
    val open = PixelSprite.fromGrid(NekoCatData.LOAF_OPEN)
    val half = PixelSprite.fromGrid(NekoCatData.LOAF_HALF)
    val blink = PixelSprite.fromGrid(NekoCatData.LOAF_BLINK)
    val tail = PixelSprite.fromGrid(NekoCatData.LOAF_TAIL)
    // Mostly still & serene — occasional slow blink and subtle tail tip shift
    listOf(open, open, open, open, half, blink, half, open, open, tail, tail, open)
}

private val GROOM_FRAMES by lazy {
    val lick0 = PixelSprite.fromGrid(NekoCatData.GROOM_LICK_0)
    val lick1 = PixelSprite.fromGrid(NekoCatData.GROOM_LICK_1)
    val look = PixelSprite.fromGrid(NekoCatData.GROOM_LOOK)
    val scratch0 = PixelSprite.fromGrid(NekoCatData.GROOM_SCRATCH_0)
    val scratch1 = PixelSprite.fromGrid(NekoCatData.GROOM_SCRATCH_1)
    // Licks belly -> pauses and looks straight at the screen -> gently scratches belly
    listOf(
        lick0, lick1, lick0, lick1, lick0, lick1,
        look, look, look, look,
        scratch0, scratch1, scratch0, scratch1, scratch0, scratch1,
        look, look
    )
}

private val SLEEP_FRAMES by lazy {
    listOf(
        PixelSprite.fromGrid(NekoCatData.SLEEP_0),
        PixelSprite.fromGrid(NekoCatData.SLEEP_0),
        PixelSprite.fromGrid(NekoCatData.SLEEP_1),
        PixelSprite.fromGrid(NekoCatData.SLEEP_2),
        PixelSprite.fromGrid(NekoCatData.SLEEP_1),
    )
}

private val Z_SPRITE by lazy { PixelSprite.fromGrid(NekoCatData.PIXEL_Z) }
private val HEART_SPRITE by lazy { PixelSprite.fromGrid(NekoCatData.PIXEL_HEART) }

/**
 * Calm, persistent, tap-to-switch retro pixel-art cat companion for NekoNap.
 * - Defaults to the classic sitting cat (no sunglasses).
 * - Tapping cycles through gentle poses: Idle → Sunglasses → Cozy Loaf → Belly Grooming → Idle,
 *   and saves the user's pick permanently so it never switches on its own.
 * - Sleeps automatically with rising pixel Zzz while a Focus timer is running ([sleeping]).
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
    val prefs = remember(context) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    var selectedPose by remember {
        val saved = prefs.getString(KEY_SELECTED_POSE, CatPose.IDLE.name)
        val initial = CatPose.entries.firstOrNull { it.name == saved } ?: CatPose.IDLE
        mutableStateOf(initial)
    }

    var tick by remember { mutableIntStateOf(0) }
    var heartTicks by remember { mutableIntStateOf(0) }

    val activePose = when {
        forceShades -> CatPose.SUNGLASSES
        else -> selectedPose
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed = when (event) {
                Lifecycle.Event.ON_RESUME -> true
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY -> false
                else -> lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Gentle low-frame-rate idle breathing/blinking/grooming loop
    LaunchedEffect(animate, isResumed, sleeping, activePose) {
        if (!animate || !isResumed) return@LaunchedEffect
        val frameDelayMs = when {
            sleeping -> 360L
            activePose == CatPose.LOAF -> 420L
            activePose == CatPose.GROOM_BELLY -> 260L
            else -> 300L
        }
        while (true) {
            tick += 1
            if (heartTicks > 0) heartTicks -= 1
            delay(frameDelayMs)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(areaHeight)
            .pointerInput(sleeping, forceShades) {
                detectTapGestures {
                    performCrispHaptic(context, strong = false)
                    heartTicks = 5
                    if (!sleeping && !forceShades) {
                        val poses = CatPose.entries
                        val next = poses[(selectedPose.ordinal + 1) % poses.size]
                        selectedPose = next
                        tick = 0
                        prefs.edit().putString(KEY_SELECTED_POSE, next.name).apply()
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cell = spriteScaleDp.toPx().coerceAtLeast(2f)
            val floorY = size.height - 22.dp.toPx()

            val sprite = when {
                sleeping -> SLEEP_FRAMES[tick % SLEEP_FRAMES.size]
                activePose == CatPose.SUNGLASSES -> SHADES_FRAMES[tick % SHADES_FRAMES.size]
                activePose == CatPose.LOAF -> LOAF_FRAMES[tick % LOAF_FRAMES.size]
                activePose == CatPose.GROOM_BELLY -> GROOM_FRAMES[tick % GROOM_FRAMES.size]
                else -> IDLE_FRAMES[tick % IDLE_FRAMES.size]
            }

            val spriteW = sprite.width * cell
            val spriteH = sprite.height * cell
            val drawLeft = (size.width - spriteW) / 2f
            val drawTop = floorY - spriteH

            // Soft flat monochrome floor shadow directly beneath cat
            drawRect(
                color = Color.White.copy(alpha = 0.07f),
                topLeft = Offset((size.width - spriteW * 0.68f) / 2f, floorY - cell * 0.3f),
                size = Size(spriteW * 0.68f, cell * 0.65f)
            )

            drawPixelSprite(
                sprite = sprite,
                left = drawLeft,
                top = drawTop,
                pixelSize = cell
            )

            // Gentle rising pixel Zzz while Focus timer is active
            if (sleeping) {
                val zBaseX = drawLeft + spriteW * 0.22f
                val zBaseY = drawTop + spriteH * 0.32f
                for (i in 0 until 3) {
                    val phase = ((tick * 0.14f) + i * 0.33f) % 1f
                    val zx = zBaseX - phase * cell * 3.2f + sin(phase * PI * 2).toFloat() * cell * 0.6f
                    val zy = zBaseY - phase * cell * 8.2f
                    val alpha = sin(phase * PI).toFloat().coerceIn(0f, 1f) * 0.90f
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

            // Subtle floating pixel heart when user taps
            if (heartTicks > 0) {
                val p = 1f - (heartTicks / 5f).coerceIn(0f, 1f)
                val hx = (size.width - HEART_SPRITE.width * cell * 0.65f) / 2f
                val hy = drawTop - cell * 1.6f - p * cell * 4.5f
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
    alpha: Float = 1f
) {
    if (alpha <= 0f) return
    val dstW = (sprite.width * pixelSize).roundToInt().coerceAtLeast(1)
    val dstH = (sprite.height * pixelSize).roundToInt().coerceAtLeast(1)
    drawImage(
        image = sprite.bitmap,
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(dstW, dstH),
        alpha = alpha.coerceIn(0f, 1f),
        filterQuality = FilterQuality.None
    )
}

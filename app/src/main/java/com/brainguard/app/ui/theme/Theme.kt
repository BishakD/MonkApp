package com.brainguard.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.R

/**
 * Authentic Nothing OS–inspired AMOLED palette:
 * Pure black (#000000), pure white (#FFFFFF), neutral charcoal surfaces,
 * sparse signal red (#D71921 — 0–2 per screen), and rare solid yellow (#FFC700).
 */
object NothingColors {
    val Black = Color(0xFF000000)         // True AMOLED canvas
    val Surface1 = Color(0xFF141414)      // Solid sheets, secondary cards
    val Surface2 = Color(0xFF1C1C1C)      // Elevated cards, floating nav dock, circle buttons
    val Surface3 = Color(0xFF292929)      // Pressed neutral state, selected grey-on-grey track
    val SurfaceTrack = Color(0xFF232323)  // Progress track / unlit matrix cell
    val Hairline = Color(0x1AFFFFFF)      // 10% white 1dp border
    val HairlineStrong = Color(0x29FFFFFF)// 16% white border
    val DotGrid = Color(0x0CFFFFFF)       // ~4.7% subtle background dot substrate

    val White = Color(0xFFFFFFFF)
    val GreyDim = Color(0xFFB1B3B3)       // Window Grey secondary text
    val TextDim = Color(0x80FFFFFF)       // 50% white metadata / kickers
    val TextMuted = Color(0x52FFFFFF)     // Subtle disabled / empty labels

    // Signal red — strictly 0–2 elements per screen (live, error, destructive, over-limit)
    val Red = Color(0xFFD71921)
    val RedPressed = Color(0xFFB21319)    // Always darken ~12% on press, never lighten
    val RedSubtle = Color(0x26D71921)

    // Solid yellow — rare high-intent highlight (Essential orb, milestone / freeze)
    val Yellow = Color(0xFFFFC700)
    val YellowPressed = Color(0xFFE5B300)
    val YellowSubtle = Color(0x24FFC700)
}

/**
 * Legacy token bridge mapped strictly onto NothingColors so all screens stay
 * 100% cohesive monochrome AMOLED with zero warm-cream leakage.
 */
object BrainColors {
    val ObsidianBg = NothingColors.Black
    val SurfaceLowest = NothingColors.Black
    val SurfaceDark = NothingColors.Surface1
    val SurfaceElevated = NothingColors.Surface2
    val SurfaceHigh = NothingColors.Surface2
    val SurfaceHighest = NothingColors.Surface3
    val SurfaceStroke = NothingColors.Hairline
    val AmbientGlow = Color.Transparent
    val AmbientGlowSoft = Color.Transparent

    val CreamTop = NothingColors.White
    val CreamBottom = NothingColors.White
    val CreamLip = NothingColors.HairlineStrong
    val CreamOutline = NothingColors.HairlineStrong
    val EspressoInk = NothingColors.Black
    val EspressoMuted = NothingColors.GreyDim

    val WarningOrange = NothingColors.Yellow
    val AlertRed = NothingColors.Red
    val StreakOrange = NothingColors.Red
    val StreakRed = NothingColors.Red
    val FreezeBlueLight = NothingColors.Yellow
    val FreezeBlueDeep = NothingColors.Yellow
    val HealthyGreen = NothingColors.White

    val TextPrimary = NothingColors.White
    val TextSecondary = NothingColors.GreyDim
    val TextMuted = NothingColors.TextDim
    val NavBarBg = NothingColors.Surface2
    val NavPillActive = NothingColors.White

    val CreamButtonBrush = Brush.verticalGradient(listOf(NothingColors.White, NothingColors.White))
    val StreakRingBrush = Brush.sweepGradient(listOf(NothingColors.White, NothingColors.White))
    val FreezeBrush = Brush.verticalGradient(listOf(NothingColors.Yellow, NothingColors.Yellow))
    val FlameBrush = Brush.verticalGradient(listOf(NothingColors.Red, NothingColors.Red))
}

/**
 * Mechanical zero-overshoot motion vocabulary matching measured Nothing OS specs.
 * Transform + opacity only; no bouncy springs anywhere.
 */
object NothingMotion {
    const val FAST_MS = 140
    const val CROSSFADE_MS = 200
    const val EXPAND_MS = 240
    const val SLIDE_MS = 280
    const val PRESS_SCALE = 0.97f
    const val PRESS_ALPHA = 0.85f

    val StandardEase: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
    val DecelEase: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Stepped LED pulse (4 discrete ticks over 1 second). */
    fun steppedPulse(fraction: Float): Float {
        val step = ((fraction.coerceIn(0f, 0.9999f)) * 4f).toInt()
        return when (step) {
            0 -> 1f
            1 -> 0.55f
            2 -> 0.22f
            else -> 0.65f
        }
    }
}

/**
 * 100% open-source SIL OFL 1.1 typography stack inspired by Nothing OS.
 * Never ship proprietary NDot / NType / Lettera fonts.
 */
@OptIn(ExperimentalTextApi::class)
object NothingFonts {
    /**
     * SIL OFL 1.1 rounded dot-matrix font (Bitcount Prop Single, ELSH=0 circular dots)
     * matching Nothing's 5x7 dot-matrix numerals (2x2 dot period/colon, unslashed 0, serif 1).
     * Weight kept 400–450 so circular dots stay plump and tangent without merging.
     */
    val DotMatrix: FontFamily = FontFamily(
        Font(
            resId = R.font.bitcount_prop_single,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(400),
                FontVariation.Setting("ELSH", 0f),
                FontVariation.Setting("ELXP", 0f),
                FontVariation.Setting("slnt", 0f),
                FontVariation.Setting("CRSV", 0f)
            )
        ),
        Font(
            resId = R.font.bitcount_prop_single,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(420),
                FontVariation.Setting("ELSH", 0f),
                FontVariation.Setting("ELXP", 0f),
                FontVariation.Setting("slnt", 0f),
                FontVariation.Setting("CRSV", 0f)
            )
        ),
        Font(
            resId = R.font.bitcount_prop_single,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(450),
                FontVariation.Setting("ELSH", 0f),
                FontVariation.Setting("ELXP", 0f),
                FontVariation.Setting("slnt", 0f),
                FontVariation.Setting("CRSV", 0f)
            )
        )
    )

    /** Open-source Old Standard TT editorial serif for screen headings (closest SIL OFL match to Nothing OS Recorder titles). */
    val Heading: FontFamily = FontFamily(
        Font(resId = R.font.old_standard_regular, weight = FontWeight.Normal),
        Font(resId = R.font.old_standard_regular, weight = FontWeight.Medium),
        Font(resId = R.font.old_standard_regular, weight = FontWeight.SemiBold),
        Font(resId = R.font.old_standard_regular, weight = FontWeight.Bold)
    )

    /** Open-source Fraunces soft serif (SIL OFL 1.1) matching Moodist's hero display typography. */
    val Fraunces: FontFamily = FontFamily(
        Font(
            resId = R.font.fraunces_variable,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(400),
                FontVariation.Setting("opsz", 72f),
                FontVariation.Setting("SOFT", 0f),
                FontVariation.Setting("WONK", 0f)
            )
        ),
        Font(
            resId = R.font.fraunces_variable,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(500),
                FontVariation.Setting("opsz", 72f),
                FontVariation.Setting("SOFT", 0f),
                FontVariation.Setting("WONK", 0f)
            )
        )
    )

    /** Bundled Roboto (Nothing OS system font option) for all body, labels, and small UI text. */
    val Sans: FontFamily = FontFamily(
        Font(
            resId = R.font.roboto_variable,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(FontVariation.weight(400))
        ),
        Font(
            resId = R.font.roboto_variable,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(FontVariation.weight(500))
        ),
        Font(
            resId = R.font.roboto_variable,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(600))
        ),
        Font(
            resId = R.font.roboto_variable,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(FontVariation.weight(700))
        )
    )

    /** Mapped to Roboto per user request so all kickers, metadata, and fine print share crisp Roboto typography. */
    val Mono: FontFamily = Sans
}

private val NothingColorScheme = darkColorScheme(
    primary = NothingColors.White,
    onPrimary = NothingColors.Black,
    primaryContainer = NothingColors.Surface3,
    onPrimaryContainer = NothingColors.White,
    secondary = NothingColors.GreyDim,
    onSecondary = NothingColors.Black,
    secondaryContainer = NothingColors.Surface2,
    onSecondaryContainer = NothingColors.White,
    tertiary = NothingColors.Yellow,
    onTertiary = NothingColors.Black,
    tertiaryContainer = NothingColors.YellowSubtle,
    onTertiaryContainer = NothingColors.Yellow,
    background = NothingColors.Black,
    onBackground = NothingColors.White,
    surface = NothingColors.Black,
    onSurface = NothingColors.White,
    surfaceVariant = NothingColors.Surface2,
    onSurfaceVariant = NothingColors.GreyDim,
    surfaceContainerLowest = NothingColors.Black,
    surfaceContainerLow = NothingColors.Surface1,
    surfaceContainer = NothingColors.Surface1,
    surfaceContainerHigh = NothingColors.Surface2,
    surfaceContainerHighest = NothingColors.Surface3,
    error = NothingColors.Red,
    onError = NothingColors.White,
    errorContainer = NothingColors.RedSubtle,
    onErrorContainer = NothingColors.White,
    outline = NothingColors.HairlineStrong,
    outlineVariant = NothingColors.Hairline
)

private val NothingShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    largeIncreased = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(48.dp)
)

private val NothingTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = NothingFonts.DotMatrix,
        fontWeight = FontWeight.Medium,
        fontSize = 56.sp,
        lineHeight = 58.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = NothingFonts.Sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = NothingFonts.Sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = NothingFonts.Sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = NothingFonts.Sans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontFamily = NothingFonts.Mono,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.6.sp
    ),
    labelSmall = TextStyle(
        fontFamily = NothingFonts.Mono,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 1.2.sp
    )
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrainGuardTheme(
    @Suppress("UNUSED_PARAMETER") useDynamicColor: Boolean = false,
    @Suppress("UNUSED_PARAMETER") calmerMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    // Always enforce pure AMOLED Nothing OS palette + standard zero-overshoot motion scheme
    MaterialExpressiveTheme(
        colorScheme = NothingColorScheme,
        motionScheme = MotionScheme.standard(),
        shapes = NothingShapes,
        typography = NothingTypography,
        content = content
    )
}

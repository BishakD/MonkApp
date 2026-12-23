package com.brainguard.app.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object BrainColors {
    val ObsidianBg = Color(0xFF0A0907)
    val SurfaceLowest = Color(0xFF100F0C)
    val SurfaceDark = Color(0xFF151410)
    val SurfaceElevated = Color(0xFF1D1B16)
    val SurfaceHigh = Color(0xFF26231C)
    val SurfaceHighest = Color(0xFF312D24)
    val SurfaceStroke = Color(0xFF2A261E)
    val AmbientGlow = Color(0x8C713A00)
    val AmbientGlowSoft = Color(0x38713A00)

    val CreamTop = Color(0xFFFFE9B4)
    val CreamBottom = Color(0xFFFFD99A)
    val CreamLip = Color(0xFFB8732C)
    val CreamOutline = Color(0xFF5A4322)
    val EspressoInk = Color(0xFF2B1600)
    val EspressoMuted = Color(0xFF6B4218)

    val WarningOrange = Color(0xFFFFB367)
    val AlertRed = Color(0xFFFC4A52)
    val StreakOrange = Color(0xFFFF8A4C)
    val StreakRed = Color(0xFFFF5252)
    val FreezeBlueLight = Color(0xFF8BE4FF)
    val FreezeBlueDeep = Color(0xFF3A9BFF)
    val HealthyGreen = Color(0xFF79D056)

    val TextPrimary = Color(0xFFFCFFFA)
    val TextSecondary = Color(0xB8FCFFFA)
    val TextMuted = Color(0x80FCFFFA)
    val NavBarBg = Color(0xEE181612)
    val NavPillActive = Color(0xFFFFE9B4)

    val CreamButtonBrush = Brush.verticalGradient(listOf(CreamTop, CreamBottom))
    val StreakRingBrush = Brush.sweepGradient(
        listOf(
            Color(0xFF3A2416),
            StreakOrange,
            StreakRed,
            StreakOrange,
            Color(0xFF542818)
        )
    )
    val FreezeBrush = Brush.verticalGradient(listOf(FreezeBlueLight, FreezeBlueDeep))
    val FlameBrush = Brush.verticalGradient(listOf(Color(0xFFFFC15E), StreakOrange, StreakRed))
}

private val BrainColorScheme = darkColorScheme(
    primary = BrainColors.CreamTop,
    onPrimary = BrainColors.EspressoInk,
    primaryContainer = Color(0xFF473317),
    onPrimaryContainer = BrainColors.CreamTop,
    secondary = BrainColors.WarningOrange,
    onSecondary = BrainColors.EspressoInk,
    secondaryContainer = Color(0xFF352818),
    onSecondaryContainer = BrainColors.CreamTop,
    tertiary = Color(0xFFB7C4FF),
    onTertiary = Color(0xFF151C3A),
    tertiaryContainer = Color(0xFF232638),
    onTertiaryContainer = Color(0xFFDDE3FF),
    background = BrainColors.ObsidianBg,
    onBackground = BrainColors.TextPrimary,
    surface = BrainColors.ObsidianBg,
    onSurface = BrainColors.TextPrimary,
    surfaceVariant = BrainColors.SurfaceElevated,
    onSurfaceVariant = BrainColors.TextSecondary,
    surfaceContainerLowest = BrainColors.SurfaceLowest,
    surfaceContainerLow = BrainColors.SurfaceDark,
    surfaceContainer = BrainColors.SurfaceElevated,
    surfaceContainerHigh = BrainColors.SurfaceHigh,
    surfaceContainerHighest = BrainColors.SurfaceHighest,
    error = BrainColors.AlertRed,
    onError = Color.White,
    errorContainer = Color(0xFF4A191D),
    onErrorContainer = Color(0xFFFFD8DA),
    outline = BrainColors.CreamOutline,
    outlineVariant = BrainColors.SurfaceStroke
)

private val BrainShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    largeIncreased = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(48.dp)
)

private val BrainTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 58.sp,
        lineHeight = 62.sp,
        letterSpacing = (-1.6).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.25).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    )
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrainGuardTheme(
    useDynamicColor: Boolean = false,
    calmerMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else {
        BrainColorScheme
    }
    val motionScheme = if (calmerMotion) {
        MotionScheme.standard()
    } else {
        MotionScheme.expressive()
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = motionScheme,
        shapes = BrainShapes,
        typography = BrainTypography,
        content = content
    )
}

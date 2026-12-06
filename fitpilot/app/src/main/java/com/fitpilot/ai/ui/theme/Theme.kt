package com.fitpilot.ai.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitpilot.ai.R
import com.fitpilot.ai.data.ThemeMode

/*
 * FitPilot design system ("Ember & Graphite"). See docs/DESIGN_SYSTEM.md.
 *  - Ember (primary): the one action that matters on a screen (start, log set). Never decorative.
 *  - Teal (secondary + recoveryContainer): recovery, completed work, positive progress. secondaryContainer is a NEUTRAL
 *    warm tone on purpose: Material uses it for tonal buttons, selected chips and steppers, which must not read as "recovery".
 *  - Gold (tertiary): personal records and highlights only.
 *  - Warm graphite / paper surfaces carry everything else; hierarchy comes from surface steps, not shadows.
 * Every text/fill pair below is a Material role pair (X / onX) checked for >= 4.5:1 contrast.
 */
private val Light = lightColorScheme(
    primary = Color(0xFFB4380B), onPrimary = Color.White, primaryContainer = Color(0xFFFFDBCE), onPrimaryContainer = Color(0xFF3A0B00),
    secondary = Color(0xFF006A5E), onSecondary = Color.White, secondaryContainer = Color(0xFFE9DFD9), onSecondaryContainer = Color(0xFF2B2421),
    tertiary = Color(0xFF775A00), onTertiary = Color.White, tertiaryContainer = Color(0xFFFFDF9E), onTertiaryContainer = Color(0xFF251A00),
    background = Color(0xFFFBF8F5), onBackground = Color(0xFF1D1B19), surface = Color(0xFFFBF8F5), onSurface = Color(0xFF1D1B19),
    surfaceVariant = Color(0xFFEDE5E0), onSurfaceVariant = Color(0xFF4F4641), outline = Color(0xFF81756F), outlineVariant = Color(0xFFD5CAC3),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF6F1ED), surfaceContainer = Color(0xFFF0EBE7),
    surfaceContainerHigh = Color(0xFFEAE5E1), surfaceContainerHighest = Color(0xFFE4DFDB), surfaceDim = Color(0xFFDCD8D4), surfaceBright = Color(0xFFFBF8F5),
    inverseSurface = Color(0xFF32302E), inverseOnSurface = Color(0xFFF5F0EC), inversePrimary = Color(0xFFFFB599),
    error = Color(0xFFBA1A1A), onError = Color.White, errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFF9466), onPrimary = Color(0xFF4A1300), primaryContainer = Color(0xFF8A2800), onPrimaryContainer = Color(0xFFFFDBCE),
    secondary = Color(0xFF63DAC5), onSecondary = Color(0xFF003730), secondaryContainer = Color(0xFF3D3632), onSecondaryContainer = Color(0xFFF0E1D9),
    tertiary = Color(0xFFF2C14E), onTertiary = Color(0xFF3F2E00), tertiaryContainer = Color(0xFF5A4300), onTertiaryContainer = Color(0xFFFFDF9E),
    background = Color(0xFF131211), onBackground = Color(0xFFE9E2DE), surface = Color(0xFF131211), onSurface = Color(0xFFE9E2DE),
    surfaceVariant = Color(0xFF3B3431), onSurfaceVariant = Color(0xFFD3C5BE), outline = Color(0xFF9C8F88), outlineVariant = Color(0xFF4F4541),
    surfaceContainerLowest = Color(0xFF0D0C0B), surfaceContainerLow = Color(0xFF1B1918), surfaceContainer = Color(0xFF201E1C),
    surfaceContainerHigh = Color(0xFF2A2826), surfaceContainerHighest = Color(0xFF353230), surfaceDim = Color(0xFF131211), surfaceBright = Color(0xFF3A3735),
    inverseSurface = Color(0xFFE9E2DE), inverseOnSurface = Color(0xFF32302E), inversePrimary = Color(0xFFB4380B),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005), errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
)

/** Condensed athletic face for headlines and numbers (Barlow Condensed, SIL OFL 1.1 – assets/licenses). */
val Condensed = FontFamily(
    Font(R.font.barlow_condensed_medium, FontWeight.Medium),
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
)

private const val TNUM = "tnum"

private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 64.sp, lineHeight = 68.sp, fontFeatureSettings = TNUM),
    displayMedium = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 52.sp, lineHeight = 56.sp, fontFeatureSettings = TNUM),
    displaySmall = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 44.sp, fontFeatureSettings = TNUM),
    headlineLarge = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.SemiBold, fontSize = 23.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.2.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, letterSpacing = 0.2.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, letterSpacing = 0.3.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
)

/** Number styles: condensed, tabular figures (values that change don't jump horizontally). */
@Immutable
data class MetricType(val hero: TextStyle, val large: TextStyle, val medium: TextStyle, val small: TextStyle, val overline: TextStyle)

private val Metrics = MetricType(
    hero = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 72.sp, lineHeight = 74.sp, fontFeatureSettings = TNUM),
    large = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 48.sp, fontFeatureSettings = TNUM),
    medium = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 32.sp, fontFeatureSettings = TNUM),
    small = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp, fontFeatureSettings = TNUM),
    overline = TextStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 1.2.sp),
)

private val LocalMetrics = staticCompositionLocalOf { Metrics }

/** Access to the number styles: `FitTheme.metrics.large`. */
object FitTheme {
    val metrics: MetricType @Composable @ReadOnlyComposable get() = LocalMetrics.current
}

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(32.dp),
)

/** 4/8 spacing scale. Screen side margin is [l] on compact windows. */
object Spacing { val xxs = 2.dp; val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp; val xl = 24.dp; val xxl = 32.dp; val xxxl = 48.dp }

/** Minimum touch target for gym controls (larger than the 48dp platform minimum: sweaty hands, one thumb). */
val GymTouch = 64.dp

/** Teal container reserved for recovery (rest timer, completed sessions, deload). */
val ColorScheme.recoveryContainer: Color get() = if (isDark) Color(0xFF005047) else Color(0xFFA0F1E0)
val ColorScheme.onRecoveryContainer: Color get() = if (isDark) Color(0xFFA0F1E0) else Color(0xFF00201B)

/** Whether the current scheme is dark (for the rare drawing code that needs it). */
val ColorScheme.isDark: Boolean get() = background.luminanceApprox() < 0.5f

private fun Color.luminanceApprox(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

@Composable
fun FitPilotTheme(mode: ThemeMode = ThemeMode.SYSTEM, dynamic: Boolean = false, content: @Composable () -> Unit) {
    val dark = when (mode) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.DARK -> true; ThemeMode.LIGHT -> false }
    val ctx = LocalContext.current
    val scheme = when {
        dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> Dark
        else -> Light
    }
    // System bar icons follow the APP theme (enableEdgeToEdge follows the system one): light icons on dark surfaces.
    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) androidx.compose.runtime.SideEffect {
        (view.context as? android.app.Activity)?.window?.let { w ->
            androidx.core.view.WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(LocalMetrics provides Metrics) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}

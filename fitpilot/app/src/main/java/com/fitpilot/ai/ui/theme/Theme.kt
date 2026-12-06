package com.fitpilot.ai.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.fitpilot.ai.data.ThemeMode

/** Brand palette (docs/DESIGN_SYSTEM.md). Contrast pairs verified >= 4.5:1 for body text. */
object Brand {
    val Blue = Color(0xFF2F4BFF)
    val BlueLight = Color(0xFFBAC3FF)
    val Teal = Color(0xFF0FB5A6)
    val TealDark = Color(0xFF006A61)
    val Orange = Color(0xFFFF7A45)
    val Ink = Color(0xFF0E1220)
    val Success = Color(0xFF1E8E3E)
    val Warning = Color(0xFFB26A00)
    val Danger = Color(0xFFBA1A1A)
}

private val Light = lightColorScheme(
    primary = Brand.Blue, onPrimary = Color.White, primaryContainer = Color(0xFFDEE0FF), onPrimaryContainer = Color(0xFF00105C),
    secondary = Brand.TealDark, onSecondary = Color.White, secondaryContainer = Color(0xFF9FF2E4), onSecondaryContainer = Color(0xFF00201C),
    tertiary = Color(0xFFA33E00), onTertiary = Color.White, tertiaryContainer = Color(0xFFFFDBCD), onTertiaryContainer = Color(0xFF360F00),
    background = Color(0xFFF8F9FF), onBackground = Color(0xFF191B23), surface = Color(0xFFF8F9FF), onSurface = Color(0xFF191B23),
    surfaceVariant = Color(0xFFE2E1EC), onSurfaceVariant = Color(0xFF45464F), outline = Color(0xFF767680),
    surfaceContainer = Color(0xFFEDEEF6), surfaceContainerHigh = Color(0xFFE7E8F0), surfaceContainerLow = Color(0xFFF2F3FB),
    error = Brand.Danger,
)

private val Dark = darkColorScheme(
    primary = Brand.BlueLight, onPrimary = Color(0xFF001A8F), primaryContainer = Color(0xFF1F35D6), onPrimaryContainer = Color(0xFFDEE0FF),
    secondary = Color(0xFF83D5C8), onSecondary = Color(0xFF003731), secondaryContainer = Color(0xFF005048), onSecondaryContainer = Color(0xFF9FF2E4),
    tertiary = Color(0xFFFFB597), onTertiary = Color(0xFF581E00), tertiaryContainer = Color(0xFF7C2E00), onTertiaryContainer = Color(0xFFFFDBCD),
    background = Brand.Ink, onBackground = Color(0xFFE3E2EC), surface = Brand.Ink, onSurface = Color(0xFFE3E2EC),
    surfaceVariant = Color(0xFF45464F), onSurfaceVariant = Color(0xFFC6C5D0), outline = Color(0xFF90909A),
    surfaceContainer = Color(0xFF1A1E2D), surfaceContainerHigh = Color(0xFF242838), surfaceContainerLow = Color(0xFF151927),
    error = Color(0xFFFFB4AB),
)

private val AppTypography = Typography(
    displaySmall = TextStyle(fontSize = 36.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold),
    headlineLarge = TextStyle(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(32.dp),
)

object Spacing { val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp; val xl = 24.dp; val xxl = 32.dp }

@Composable
fun FitPilotTheme(mode: ThemeMode = ThemeMode.SYSTEM, dynamic: Boolean = false, content: @Composable () -> Unit) {
    val dark = when (mode) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.DARK -> true; ThemeMode.LIGHT -> false }
    val ctx = LocalContext.current
    val scheme = when {
        dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
}

package com.bilanciafit.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.bilanciafit.engine.Level

val Coral = Color(0xFFFF6B4A)
val Glass = Color(0xFF16181C)
val GlassHi = Color(0xFF2A2E36)
val Lcd = Color(0xFFE9F6FF)
val LowBlue = Color(0xFF3D8BFD)
val NormalGreen = Color(0xFF22A36B)
val HighOrange = Color(0xFFF08C00)

fun levelColor(l: Level) = when (l) { Level.LOW -> LowBlue; Level.NORMAL -> NormalGreen; Level.HIGH -> HighOrange }
fun levelText(l: Level) = when (l) { Level.LOW -> "Basso"; Level.NORMAL -> "Normale"; Level.HIGH -> "Alto" }

private val LightColors = lightColorScheme(
    primary = Coral, onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE3DB), onPrimaryContainer = Color(0xFF5A1A0B),
    secondary = Color(0xFF3F4652), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6E8EC), onSecondaryContainer = Color(0xFF1B1E24),
    background = Color(0xFFF4F4F2), onBackground = Color(0xFF15171A),
    surface = Color(0xFFF4F4F2), onSurface = Color(0xFF15171A),
    surfaceVariant = Color(0xFFE8E8E4), onSurfaceVariant = Color(0xFF5C626B),
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFAFAF8),
    outline = Color(0xFFD5D5D0), outlineVariant = Color(0xFFE2E2DE),
)

private val DarkColors = darkColorScheme(
    primary = Coral, onPrimary = Color.White,
    primaryContainer = Color(0xFF5A2418), onPrimaryContainer = Color(0xFFFFDAD0),
    secondary = Color(0xFFC4C9D2), onSecondary = Color(0xFF1B1E24),
    secondaryContainer = Color(0xFF2E323A), onSecondaryContainer = Color(0xFFE6E8EC),
    background = Color(0xFF0E0F12), onBackground = Color(0xFFECEEF1),
    surface = Color(0xFF0E0F12), onSurface = Color(0xFFECEEF1),
    surfaceVariant = Color(0xFF22252B), onSurfaceVariant = Color(0xFF9AA1AB),
    surfaceContainer = Color(0xFF191B20), surfaceContainerHigh = Color(0xFF20232A), surfaceContainerLow = Color(0xFF15171B),
    outline = Color(0xFF3A3E46), outlineVariant = Color(0xFF2A2D34),
)

private val Type = Typography(
    displayLarge = TextStyle(fontSize = 84.sp, fontWeight = FontWeight.Light, letterSpacing = (-2).sp, lineHeight = 88.sp),
    displayMedium = TextStyle(fontSize = 48.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp, lineHeight = 52.sp),
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold, lineHeight = 34.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun BilanciaTheme(mode: Int, content: @Composable () -> Unit) {
    val dark = when (mode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, typography = Type, content = content)
}

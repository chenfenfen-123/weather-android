package com.takehome.weather.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

data class WeatherColors(
    val accent: Color,
    val low: Color,
    val sun: Color,
)

private val DayColors = WeatherColors(
    accent = Color(0xFF9C3B2C),
    low = Color(0xFF4E6576),
    sun = Color(0xFFB86A22),
)

val LocalWeatherColors = staticCompositionLocalOf { DayColors }

private val DayScheme = lightColorScheme(
    primary = Color(0xFF1C1916),
    onPrimary = Color(0xFFE7E1D6),
    background = Color(0xFFE7E1D6),
    surface = Color(0xFFFFFDF8),
    onBackground = Color(0xFF1C1916),
    onSurface = Color(0xFF1C1916),
    onSurfaceVariant = Color(0xFF6E665D),
    outline = Color(0x331C1916),
)

@Composable
fun WeatherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DayScheme,
        typography = MaterialTheme.typography.copy(
            displayLarge = TextStyle(
                fontFamily = FontFamily.Serif,
                fontSize = 92.sp,
                lineHeight = 84.sp,
                letterSpacing = (-1.5).sp,
            ),
            headlineLarge = TextStyle(
                fontFamily = FontFamily.Serif,
                fontSize = 40.sp,
                letterSpacing = (-0.4).sp,
            ),
            titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 32.sp),
        ),
    ) {
        CompositionLocalProvider(LocalWeatherColors provides DayColors, content = content)
    }
}

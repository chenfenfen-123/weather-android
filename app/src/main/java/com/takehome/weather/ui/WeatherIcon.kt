package com.takehome.weather.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.takehome.weather.domain.WeatherGroup
import com.takehome.weather.domain.describeWeather
import com.takehome.weather.ui.theme.LocalWeatherColors

@Composable
fun WeatherIcon(code: Int, isDay: Boolean, modifier: Modifier = Modifier) {
    val group = describeWeather(code).group
    val colors = LocalWeatherColors.current
    val tint = when (group) {
        WeatherGroup.Clear, WeatherGroup.Partly -> colors.sun
        WeatherGroup.Rain -> Color(0xFF3D6F90)
        WeatherGroup.Snow -> Color(0xFF6E8EA8)
        WeatherGroup.Thunder -> colors.accent
        else -> colors.low
    }
    Canvas(modifier) {
        val radius = size.minDimension * 0.18f
        val center = Offset(size.width * 0.42f, size.height * 0.42f)
        when (group) {
            WeatherGroup.Clear -> {
                drawCircle(tint, radius, center, style = Stroke(size.minDimension * 0.06f))
                repeat(8) { index ->
                    val angle = Math.toRadians(index * 45.0)
                    val inner = radius * 1.7f
                    val outer = radius * 2.35f
                    drawLine(
                        tint,
                        Offset(
                            center.x + kotlin.math.cos(angle).toFloat() * inner,
                            center.y + kotlin.math.sin(angle).toFloat() * inner,
                        ),
                        Offset(
                            center.x + kotlin.math.cos(angle).toFloat() * outer,
                            center.y + kotlin.math.sin(angle).toFloat() * outer,
                        ),
                        strokeWidth = size.minDimension * 0.05f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            WeatherGroup.Thunder -> {
                drawCircle(tint, radius * 1.3f, Offset(size.width * 0.4f, size.height * 0.38f))
                drawLine(
                    tint,
                    Offset(size.width * 0.55f, size.height * 0.42f),
                    Offset(size.width * 0.42f, size.height * 0.78f),
                    strokeWidth = size.minDimension * 0.08f,
                    cap = StrokeCap.Round,
                )
            }
            else -> {
                drawCircle(tint, radius * 1.15f, Offset(size.width * 0.38f, size.height * 0.48f))
                drawCircle(tint.copy(alpha = 0.75f), radius * 0.9f, Offset(size.width * 0.62f, size.height * 0.42f))
                if (!isDay) {
                    drawCircle(Color.Black.copy(alpha = 0.18f), radius * 0.7f, Offset(size.width * 0.7f, size.height * 0.32f))
                }
            }
        }
    }
}

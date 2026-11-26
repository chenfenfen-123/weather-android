package com.takehome.weather.domain

import com.takehome.weather.domain.model.DayForecast
import com.takehome.weather.domain.model.TemperatureUnit
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val directions = listOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")

fun displayTemperature(celsius: Double, unit: TemperatureUnit): Int {
    val value = if (unit == TemperatureUnit.Fahrenheit) celsius * 9.0 / 5.0 + 32.0 else celsius
    return value.roundToInt()
}

fun formatTemperature(celsius: Double, unit: TemperatureUnit): String {
    return "${displayTemperature(celsius, unit)}°"
}

fun windDirectionLabel(degrees: Double): String {
    val normalized = ((degrees % 360) + 360) % 360
    val index = (normalized / 45.0).roundToInt() % 8
    return directions[index]
}

fun formatWind(speed: Double?, direction: Double?): String {
    if (speed == null) return "—"
    val rounded = "${speed.roundToInt()} km/h"
    if (direction == null) return rounded
    return "${windDirectionLabel(direction)} $rounded"
}

fun formatPercent(value: Double?): String {
    if (value == null) return "—"
    return "${value.roundToInt()}%"
}

fun formatPressure(value: Double?): String {
    if (value == null) return "—"
    return "${value.roundToInt()} hPa"
}

fun formatMillimeters(value: Double?): String {
    if (value == null) return "—"
    val rounded = (value * 10).roundToInt() / 10.0
    return String.format(Locale.US, "%.1f mm", rounded)
}

fun formatUv(value: Double?): String {
    if (value == null) return "—"
    val rounded = (value * 10).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", rounded)
    }
}

fun formatClock(time: String?): String {
    if (time == null || time.length < 16) return "—"
    return time.substring(11, 16)
}

fun dayLabel(date: String, today: String): String {
    if (date == today) return "今天"
    if (date == LocalDate.parse(today).plusDays(1).toString()) return "明天"
    return LocalDate.parse(date).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.CHINA)
}

data class ChartPoint(val x: Float, val y: Float)

fun dayBulletin(day: DayForecast, today: String, unit: TemperatureUnit): String {
    val wind = formatWind(day.windSpeedMax, day.windDirection).takeUnless { it == "—" }
    return buildString {
        append(dayLabel(day.date, today))
        append(describeWeather(day.weatherCode).label)
        append("，")
        append(formatTemperature(day.tempMin, unit))
        append(" 到 ")
        append(formatTemperature(day.tempMax, unit))
        day.precipitationProbability?.let {
            append("，降水概率 ")
            append(formatPercent(it))
        }
        day.precipitationSum?.let {
            append("，降水量 ")
            append(formatMillimeters(it))
        }
        if (wind != null) {
            append("，最大风 ")
            append(wind)
        }
        append("。")
    }
}

fun sparkline(values: List<Double>, width: Float, height: Float, inset: Float): List<ChartPoint> {
    if (values.size < 2 || width <= 0f || height <= 0f) return emptyList()
    val min = values.min()
    val max = values.max()
    val span = (max - min).takeIf { it != 0.0 } ?: 1.0
    val step = (width - inset * 2).coerceAtLeast(0f) / (values.size - 1)
    return values.mapIndexed { index, value ->
        val x = inset + index * step
        val y = 4f + (1.0 - (value - min) / span).toFloat() * (height - 8f)
        ChartPoint(x, y)
    }
}

package com.takehome.weather.data

import com.takehome.weather.data.remote.CurrentDto
import com.takehome.weather.data.remote.DailyDto
import com.takehome.weather.data.remote.ForecastResponse
import com.takehome.weather.data.remote.HourlyDto
import com.takehome.weather.domain.model.CurrentWeather
import com.takehome.weather.domain.model.DayForecast
import com.takehome.weather.domain.model.FailureReason
import com.takehome.weather.domain.model.Forecast
import com.takehome.weather.domain.model.HourPoint
import com.takehome.weather.domain.model.WeatherException

fun mapForecast(dto: ForecastResponse): Forecast {
    val current = mapCurrent(dto.current)
    val hourly = mapHourly(dto.hourly)
        .filter { hourStamp(it.time) >= hourStamp(current.observedAt) }
        .take(24)
    val daily = mapDaily(dto.daily).take(7)
    if (hourly.isEmpty() || daily.isEmpty()) throw WeatherException(FailureReason.Invalid)
    return Forecast(
        timezone = dto.timezone?.takeIf { it.isNotEmpty() } ?: "UTC",
        current = current,
        hourly = hourly,
        daily = daily,
    )
}

private fun mapCurrent(current: CurrentDto?): CurrentWeather {
    if (current?.time == null || current.time.length < 16) throw WeatherException(FailureReason.Invalid)
    val temperature = required(current.temperature)
    return CurrentWeather(
        observedAt = current.time,
        temperature = temperature,
        apparentTemperature = current.apparentTemperature ?: temperature,
        humidity = current.humidity,
        precipitation = current.precipitation,
        weatherCode = required(current.weatherCode?.toDouble()).toInt(),
        cloudCover = current.cloudCover,
        pressure = current.pressure,
        windSpeed = current.windSpeed,
        windDirection = current.windDirection,
        windGust = current.windGust,
        isDay = current.isDay != 0,
    )
}

private fun mapHourly(hourly: HourlyDto?): List<HourPoint> {
    val times = hourly?.time ?: return emptyList()
    return times.mapIndexedNotNull { index, time ->
        if (time == null) return@mapIndexedNotNull null
        val temperature = hourly.temperature?.getOrNull(index) ?: return@mapIndexedNotNull null
        val code = hourly.weatherCode?.getOrNull(index) ?: return@mapIndexedNotNull null
        HourPoint(
            time = time,
            temperature = temperature,
            precipitationProbability = hourly.precipitationProbability?.getOrNull(index),
            weatherCode = code,
            isDay = hourly.isDay?.getOrNull(index) != 0,
        )
    }
}

private fun mapDaily(daily: DailyDto?): List<DayForecast> {
    val dates = daily?.time ?: return emptyList()
    return dates.mapIndexedNotNull { index, date ->
        if (date == null) return@mapIndexedNotNull null
        val max = daily.tempMax?.getOrNull(index) ?: return@mapIndexedNotNull null
        val min = daily.tempMin?.getOrNull(index) ?: return@mapIndexedNotNull null
        val code = daily.weatherCode?.getOrNull(index) ?: return@mapIndexedNotNull null
        DayForecast(
            date = date,
            weatherCode = code,
            tempMax = max,
            tempMin = min,
            precipitationProbability = daily.precipitationProbability?.getOrNull(index),
            sunrise = daily.sunrise?.getOrNull(index),
            sunset = daily.sunset?.getOrNull(index),
            uvIndex = daily.uvIndex?.getOrNull(index),
            precipitationSum = daily.precipitationSum?.getOrNull(index),
            windSpeedMax = daily.windSpeedMax?.getOrNull(index),
            windDirection = daily.windDirection?.getOrNull(index),
        )
    }
}

private fun hourStamp(time: String): String = time.take(13)

private fun required(value: Double?): Double {
    if (value == null || !value.isFinite()) throw WeatherException(FailureReason.Invalid)
    return value
}

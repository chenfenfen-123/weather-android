package com.takehome.weather.ui

import com.takehome.weather.domain.model.CurrentWeather
import com.takehome.weather.domain.model.DayForecast
import com.takehome.weather.domain.model.FailureReason
import com.takehome.weather.domain.model.Forecast
import com.takehome.weather.domain.model.HourPoint
import com.takehome.weather.domain.model.Place

internal val previewPlace = Place("preview-shanghai", "上海", "中国", 31.2304, 121.4737)

internal fun previewForecast(): Forecast {
    return Forecast(
        timezone = "Asia/Shanghai",
        current = CurrentWeather(
            observedAt = "2026-11-26T12:15",
            temperature = 17.2,
            apparentTemperature = 16.0,
            humidity = 62.0,
            precipitation = 0.0,
            weatherCode = 1,
            cloudCover = 28.0,
            pressure = 1016.0,
            windSpeed = 9.5,
            windDirection = 201.0,
            windGust = 14.0,
            isDay = true,
        ),
        hourly = (0 until 6).map { index ->
            HourPoint(
                time = "2026-11-26T${12 + index}:00",
                temperature = 17.0 + index * 0.4,
                precipitationProbability = index * 8.0,
                weatherCode = if (index < 3) 1 else 2,
                isDay = true,
            )
        },
        daily = listOf(
            DayForecast("2026-11-26", 1, 20.0, 12.0, 10.0, "2026-11-26T06:32", "2026-11-26T16:55", 4.25),
            DayForecast("2026-11-27", 3, 18.0, 11.0, 40.0, "2026-11-27T06:33", "2026-11-27T16:54", 2.0),
        ),
    )
}

internal fun sampleReadyState(): WeatherUiState {
    return WeatherUiState(
        selected = previewPlace,
        forecast = previewForecast(),
        forecastStatus = ForecastStatus.Ready,
    )
}

internal fun sampleLoadingState(): WeatherUiState {
    return WeatherUiState(selected = previewPlace, forecastStatus = ForecastStatus.Loading)
}

internal fun sampleErrorState(): WeatherUiState {
    return WeatherUiState(
        selected = previewPlace,
        forecastStatus = ForecastStatus.Failed(FailureReason.Network),
    )
}

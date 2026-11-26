package com.takehome.weather.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class TemperatureUnit {
    Celsius,
    Fahrenheit,
}

@Serializable
data class Place(
    val id: String,
    val name: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
)

data class CurrentWeather(
    val observedAt: String,
    val temperature: Double,
    val apparentTemperature: Double,
    val humidity: Double?,
    val precipitation: Double?,
    val weatherCode: Int,
    val cloudCover: Double?,
    val pressure: Double?,
    val windSpeed: Double?,
    val windDirection: Double?,
    val windGust: Double?,
    val isDay: Boolean,
)

data class HourPoint(
    val time: String,
    val temperature: Double,
    val precipitationProbability: Double?,
    val weatherCode: Int,
    val isDay: Boolean,
)

data class DayForecast(
    val date: String,
    val weatherCode: Int,
    val tempMax: Double,
    val tempMin: Double,
    val precipitationProbability: Double?,
    val sunrise: String?,
    val sunset: String?,
    val uvIndex: Double?,
    val precipitationSum: Double? = null,
    val windSpeedMax: Double? = null,
    val windDirection: Double? = null,
)

data class Forecast(
    val timezone: String,
    val current: CurrentWeather,
    val hourly: List<HourPoint>,
    val daily: List<DayForecast>,
)

enum class FailureReason {
    Network,
    Timeout,
    Http,
    Invalid,
    Unknown,
}

class WeatherException(
    val reason: FailureReason,
    cause: Throwable? = null,
) : Exception(cause)

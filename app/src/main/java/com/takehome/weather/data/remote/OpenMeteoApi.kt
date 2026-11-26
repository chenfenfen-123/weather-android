package com.takehome.weather.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface GeocodingApi {
    @GET("v1/search")
    suspend fun search(
        @Query("name") name: String,
        @Query("count") count: Int = 8,
        @Query("language") language: String = "zh",
        @Query("format") format: String = "json",
    ): GeocodingResponse
}

interface ForecastApi {
    @GET("v1/forecast")
    suspend fun forecast(
        @Query("latitude") latitude: String,
        @Query("longitude") longitude: String,
        @Query("current") current: String,
        @Query("hourly") hourly: String,
        @Query("daily") daily: String,
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 7,
        @Query("forecast_hours") forecastHours: Int = 24,
        @Query("temperature_unit") temperatureUnit: String = "celsius",
        @Query("wind_speed_unit") windSpeedUnit: String = "kmh",
        @Query("precipitation_unit") precipitationUnit: String = "mm",
    ): ForecastResponse
}

internal const val CURRENT_FIELDS = "temperature_2m,relative_humidity_2m,apparent_temperature," +
    "is_day,precipitation,weather_code,cloud_cover,pressure_msl," +
    "wind_speed_10m,wind_direction_10m,wind_gusts_10m"

internal const val HOURLY_FIELDS = "temperature_2m,precipitation_probability,weather_code,is_day"

internal const val DAILY_FIELDS = "weather_code,temperature_2m_max,temperature_2m_min," +
    "precipitation_probability_max,precipitation_sum,wind_speed_10m_max,wind_direction_10m_dominant," +
    "sunrise,sunset,uv_index_max"

class WeatherApi(
    private val geocodingApi: GeocodingApi,
    private val forecastApi: ForecastApi,
) {
    suspend fun searchPlaces(name: String): List<GeocodingResultDto> {
        return geocodingApi.search(name).results.orEmpty()
    }

    suspend fun forecast(latitude: String, longitude: String): ForecastResponse {
        return forecastApi.forecast(
            latitude = latitude,
            longitude = longitude,
            current = CURRENT_FIELDS,
            hourly = HOURLY_FIELDS,
            daily = DAILY_FIELDS,
        )
    }
}

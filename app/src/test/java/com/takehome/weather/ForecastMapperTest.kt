package com.takehome.weather

import com.takehome.weather.data.mapForecast
import com.takehome.weather.data.remote.CurrentDto
import com.takehome.weather.data.remote.DailyDto
import com.takehome.weather.data.remote.ForecastResponse
import com.takehome.weather.data.remote.HourlyDto
import com.takehome.weather.domain.model.FailureReason
import com.takehome.weather.domain.model.WeatherException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test

class ForecastMapperTest {
    @Test
    fun hoursBeforeTheObservationAreDropped() {
        val forecast = mapForecast(sample(hours = listOf("2026-11-26T11:00", "2026-11-26T12:00", "2026-11-26T13:00")))
        assertEquals(listOf("2026-11-26T12:00", "2026-11-26T13:00"), forecast.hourly.map { it.time })
    }

    @Test
    fun aDayWithoutAMaximumIsSkipped() {
        val forecast = mapForecast(sample(dailyMax = listOf(null, 18.0)))
        assertEquals(listOf("2026-11-27"), forecast.daily.map { it.date })
    }

    @Test
    fun nightFlagComesFromIsDay() {
        val forecast = mapForecast(sample(isDay = 0))
        assertFalse(forecast.current.isDay)
    }

    @Test
    fun missingTemperatureIsInvalid() {
        try {
            mapForecast(sample(temperature = null))
            fail()
        } catch (error: WeatherException) {
            assertEquals(FailureReason.Invalid, error.reason)
        }
    }

    @Test
    fun noUsableDaysIsInvalid() {
        try {
            mapForecast(sample(dailyMax = listOf(null, null)))
            fail()
        } catch (error: WeatherException) {
            assertEquals(FailureReason.Invalid, error.reason)
        }
    }

    private fun sample(
        hours: List<String> = listOf("2026-11-26T12:00", "2026-11-26T13:00"),
        dailyMax: List<Double?> = listOf(20.0, 18.0),
        isDay: Int? = 1,
        temperature: Double? = 17.2,
    ): ForecastResponse {
        return ForecastResponse(
            timezone = "Asia/Shanghai",
            current = CurrentDto(
                time = "2026-11-26T12:15",
                temperature = temperature,
                apparentTemperature = 16.0,
                isDay = isDay,
                weatherCode = 1,
            ),
            hourly = HourlyDto(
                time = hours,
                temperature = hours.map { 17.0 },
                weatherCode = hours.map { 1 },
                isDay = hours.map { 1 },
            ),
            daily = DailyDto(
                time = listOf("2026-11-26", "2026-11-27"),
                weatherCode = listOf(1, 3),
                tempMax = dailyMax,
                tempMin = dailyMax.map { it?.minus(4.0) },
            ),
        )
    }
}

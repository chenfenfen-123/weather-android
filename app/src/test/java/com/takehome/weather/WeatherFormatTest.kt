package com.takehome.weather

import com.takehome.weather.domain.dayBulletin
import com.takehome.weather.domain.displayTemperature
import com.takehome.weather.domain.model.DayForecast
import com.takehome.weather.domain.formatUv
import com.takehome.weather.domain.formatWind
import com.takehome.weather.domain.dayLabel
import com.takehome.weather.domain.model.TemperatureUnit
import com.takehome.weather.domain.sparkline
import com.takehome.weather.domain.windDirectionLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherFormatTest {
    @Test
    fun temperatureRoundsFromThePreciseCelsiusValue() {
        assertEquals(17, displayTemperature(17.2, TemperatureUnit.Celsius))
        assertEquals(32, displayTemperature(0.0, TemperatureUnit.Fahrenheit))
        assertEquals(212, displayTemperature(100.0, TemperatureUnit.Fahrenheit))
        assertEquals(-3, displayTemperature(-2.6, TemperatureUnit.Celsius))
    }

    @Test
    fun windUsesEightDirections() {
        assertEquals("南", windDirectionLabel(201.0))
        assertEquals("南 10 km/h", formatWind(9.5, 201.0))
        assertEquals("—", formatWind(null, 201.0))
    }

    @Test
    fun dayLabelUsesTheForecastDate() {
        assertEquals("今天", dayLabel("2026-11-26", "2026-11-26"))
        assertEquals("明天", dayLabel("2026-11-27", "2026-11-26"))
        assertEquals("明天", dayLabel("2026-12-01", "2026-11-30"))
    }

    @Test
    fun eachDayHasItsOwnBulletin() {
        val day = DayForecast(
            date = "2026-11-27",
            weatherCode = 3,
            tempMax = 18.0,
            tempMin = 11.0,
            precipitationProbability = 40.0,
            sunrise = "2026-11-27T06:33",
            sunset = "2026-11-27T16:54",
            uvIndex = 2.0,
            precipitationSum = 1.2,
            windSpeedMax = 18.0,
            windDirection = 201.0,
        )
        assertEquals(
            "明天阴，11° 到 18°，降水概率 40%，降水量 1.2 mm，最大风 南 18 km/h。",
            dayBulletin(day, "2026-11-26", TemperatureUnit.Celsius),
        )
    }

    @Test
    fun ultravioletKeepsOneDecimal() {
        assertEquals("4.3", formatUv(4.25))
    }
}

class SparklineTest {
    @Test
    fun warmerValuesSitHigher() {
        val points = sparkline(listOf(0.0, 10.0), width = 100f, height = 40f, inset = 0f)
        assertTrue(points.first().y > points.last().y)
    }
}

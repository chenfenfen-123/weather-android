package com.takehome.weather.data

import com.takehome.weather.data.remote.CURRENT_FIELDS
import com.takehome.weather.data.remote.DAILY_FIELDS
import com.takehome.weather.data.remote.ForecastApi
import com.takehome.weather.data.remote.GeocodingApi
import com.takehome.weather.data.remote.GeocodingResultDto
import com.takehome.weather.data.remote.HOURLY_FIELDS
import com.takehome.weather.domain.GeocodingHit
import com.takehome.weather.domain.dedupePlaces
import com.takehome.weather.domain.model.FailureReason
import com.takehome.weather.domain.model.Forecast
import com.takehome.weather.domain.model.Place
import com.takehome.weather.domain.model.WeatherException
import com.takehome.weather.domain.preferSettlements
import com.takehome.weather.domain.searchWithAliases
import com.takehome.weather.domain.toPlace
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Locale

interface WeatherRepository {
    suspend fun search(query: String): List<Place>

    suspend fun forecast(place: Place): Forecast

    suspend fun labelLocation(latitude: Double, longitude: Double): Place
}

class DefaultWeatherRepository(
    private val geocodingApi: GeocodingApi,
    private val forecastApi: ForecastApi,
    private val geocoder: LocationLabeler,
) : WeatherRepository {
    override suspend fun search(query: String): List<Place> = guard {
        searchWithAliases(query) { name ->
            val response = geocodingApi.search(name)
            val hits = response.results.orEmpty().map { it.toHit() }
            dedupePlaces(preferSettlements(hits).mapNotNull(::toPlace))
        }
    }

    override suspend fun forecast(place: Place): Forecast = guard {
        val response = forecastApi.forecast(
            latitude = formatCoordinate(place.latitude),
            longitude = formatCoordinate(place.longitude),
            current = CURRENT_FIELDS,
            hourly = HOURLY_FIELDS,
            daily = DAILY_FIELDS,
        )
        mapForecast(response)
    }

    override suspend fun labelLocation(latitude: Double, longitude: Double): Place {
        return geocoder.label(latitude, longitude)
    }
}

fun interface LocationLabeler {
    suspend fun label(latitude: Double, longitude: Double): Place
}

private fun GeocodingResultDto.toHit(): GeocodingHit {
    return GeocodingHit(
        id = id,
        name = name,
        latitude = latitude,
        longitude = longitude,
        country = country,
        countryCode = countryCode,
        admin1 = admin1,
        featureCode = featureCode,
    )
}

private fun formatCoordinate(value: Double): String = String.format(Locale.US, "%.4f", value)

private suspend fun <T> guard(block: suspend () -> T): T {
    try {
        return block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: WeatherException) {
        throw error
    } catch (error: HttpException) {
        throw WeatherException(FailureReason.Http, error)
    } catch (error: SocketTimeoutException) {
        throw WeatherException(FailureReason.Timeout, error)
    } catch (error: IOException) {
        throw WeatherException(FailureReason.Network, error)
    } catch (error: Exception) {
        throw WeatherException(FailureReason.Invalid, error)
    }
}

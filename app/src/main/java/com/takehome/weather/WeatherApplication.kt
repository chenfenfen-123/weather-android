package com.takehome.weather

import android.app.Application
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.takehome.weather.R
import com.takehome.weather.data.DefaultWeatherRepository
import com.takehome.weather.data.PlatformGeocoder
import com.takehome.weather.data.SharedWeatherStore
import com.takehome.weather.data.remote.ForecastApi
import com.takehome.weather.data.remote.GeocodingApi
import com.takehome.weather.data.remote.WeatherApi
import com.takehome.weather.ui.WeatherViewModelFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

class WeatherApplication : Application() {
    lateinit var factory: WeatherViewModelFactory
        private set

    override fun onCreate() {
        super.onCreate()
        val client = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .build()
                chain.proceed(request)
            }
            .build()
        val json = Json { ignoreUnknownKeys = true }
        val api = WeatherApi(
            geocodingApi = retrofit(GEOCODING_URL, client, json).create(GeocodingApi::class.java),
            forecastApi = retrofit(FORECAST_URL, client, json).create(ForecastApi::class.java),
        )
        val repository = DefaultWeatherRepository(
            api = api,
            geocoder = PlatformGeocoder(this, getString(R.string.current_location)),
        )
        factory = WeatherViewModelFactory(repository, SharedWeatherStore(this))
    }

    private fun retrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory(JSON_MEDIA_TYPE))
            .build()
    }

    private companion object {
        const val TIMEOUT_SECONDS = 12L
        const val USER_AGENT = "WeatherTakeHome/1.0 (Android)"
        const val GEOCODING_URL = "https://geocoding-api.open-meteo.com/"
        const val FORECAST_URL = "https://api.open-meteo.com/"
        val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}

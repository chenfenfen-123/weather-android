package com.takehome.weather.data

import android.content.Context
import com.takehome.weather.domain.model.Place
import com.takehome.weather.domain.model.TemperatureUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class StoredWeather(
    val place: Place?,
    val unit: TemperatureUnit,
    val recents: List<Place>,
)

interface WeatherStore {
    fun load(): StoredWeather

    fun save(place: Place?, unit: TemperatureUnit, recents: List<Place>)
}

class SharedWeatherStore(context: Context) : WeatherStore {
    private val preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override fun load(): StoredWeather {
        val unit = preferences.getString(KEY_UNIT, null).decode<TemperatureUnit>() ?: TemperatureUnit.Celsius
        val place = preferences.getString(KEY_PLACE, null).decode<Place>()
        val recents = preferences.getString(KEY_RECENTS, null).decode<RecentList>()?.places.orEmpty()
        return StoredWeather(place, unit, recents)
    }

    override fun save(place: Place?, unit: TemperatureUnit, recents: List<Place>) {
        preferences.edit()
            .putString(KEY_UNIT, json.encodeToString(unit))
            .putString(KEY_PLACE, place?.let { json.encodeToString(it) })
            .putString(KEY_RECENTS, json.encodeToString(RecentList(recents)))
            .apply()
    }

    private inline fun <reified T> String?.decode(): T? {
        if (this == null) return null
        return runCatching { json.decodeFromString<T>(this) }.getOrNull()
    }

    @Serializable
    private data class RecentList(val places: List<Place>)

    private companion object {
        const val FILE = "weather"
        const val KEY_UNIT = "unit"
        const val KEY_PLACE = "place"
        const val KEY_RECENTS = "recents"
    }
}

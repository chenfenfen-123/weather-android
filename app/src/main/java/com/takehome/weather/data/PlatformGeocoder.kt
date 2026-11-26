package com.takehome.weather.data

import android.content.Context
import android.location.Geocoder
import android.os.Build
import com.takehome.weather.domain.model.Place
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Locale
import kotlin.coroutines.resume

class PlatformGeocoder(
    private val context: Context,
    private val fallbackName: String,
) : LocationLabeler {
    override suspend fun label(latitude: Double, longitude: Double): Place {
        val fallback = Place(
            id = "geo:${format(latitude, 3)},${format(longitude, 3)}",
            name = fallbackName,
            subtitle = "${format(latitude, 2)}, ${format(longitude, 2)}",
            latitude = latitude,
            longitude = longitude,
        )
        if (!Geocoder.isPresent()) return fallback
        val address = try {
            withTimeout(8_000) { reverse(latitude, longitude) }
        } catch (error: TimeoutCancellationException) {
            null
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        } ?: return fallback
        val name = address.locality ?: address.subAdminArea ?: address.adminArea ?: fallback.name
        val subtitle = if (address.countryCode == "TW") {
            "台湾"
        } else {
            listOfNotNull(
                address.adminArea?.takeUnless { it == name || it.startsWith(name) },
                address.countryName,
            ).joinToString(" · ").ifBlank { fallback.subtitle }
        }
        return fallback.copy(name = name, subtitle = subtitle)
    }

    private suspend fun reverse(latitude: Double, longitude: Double) = withContext(Dispatchers.IO) {
        val geocoder = Geocoder(context, Locale.CHINA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { continuation ->
                geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                    continuation.resume(addresses.firstOrNull()) { _, _, _ -> }
                }
            }
        } else {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
        }
    }

    private fun format(value: Double, digits: Int): String {
        return String.format(Locale.US, "%.${digits}f", value)
    }
}

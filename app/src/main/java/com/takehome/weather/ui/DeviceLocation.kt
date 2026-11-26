package com.takehome.weather.ui

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

enum class LocationFailure {
    Denied,
    Unavailable,
}

class LocationException(val failure: LocationFailure) : Exception()

@SuppressLint("MissingPermission")
suspend fun currentCoordinates(context: Context): Pair<Double, Double> {
    val fine = granted(context, android.Manifest.permission.ACCESS_FINE_LOCATION)
    val coarse = granted(context, android.Manifest.permission.ACCESS_COARSE_LOCATION)
    if (!fine && !coarse) throw LocationException(LocationFailure.Denied)
    val manager = context.getSystemService(LocationManager::class.java)
        ?: throw LocationException(LocationFailure.Unavailable)
    // 网络定位在模拟器和部分无基站库的手机上会一直不回调。精确定位允许时同时问 GPS。
    val providers = buildList {
        if (coarse && manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            add(LocationManager.NETWORK_PROVIDER)
        }
        if (fine && manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            add(LocationManager.GPS_PROVIDER)
        }
    }
    if (providers.isEmpty()) throw LocationException(LocationFailure.Unavailable)
    val fresh = firstFix(manager, providers, context)
    val location = fresh ?: lastKnown(manager, providers) ?: throw LocationException(LocationFailure.Unavailable)
    return location.latitude to location.longitude
}

@SuppressLint("MissingPermission")
private suspend fun firstFix(manager: LocationManager, providers: List<String>, context: Context): Location? {
    return coroutineScope {
        val winner = CompletableDeferred<Location?>()
        val jobs = providers.map { provider ->
            launch {
                val location = try {
                    request(manager, provider, context)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: SecurityException) {
                    null
                }
                if (location != null) winner.complete(location)
            }
        }
        launch {
            jobs.forEach { it.join() }
            winner.complete(null)
        }
        winner.await().also { coroutineContext.cancelChildren() }
    }
}

@SuppressLint("MissingPermission")
private fun lastKnown(manager: LocationManager, providers: List<String>): Location? {
    return providers.mapNotNull { provider ->
        try {
            manager.getLastKnownLocation(provider)
        } catch (_: SecurityException) {
            null
        }
    }.maxByOrNull { it.time }
}

private fun granted(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED
}

@SuppressLint("MissingPermission")
private suspend fun request(manager: LocationManager, provider: String, context: Context): Location? {
    return suspendCancellableCoroutine { continuation ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            manager.getCurrentLocation(provider, signal, ContextCompat.getMainExecutor(context)) { location ->
                // 超时取消后系统仍可能回调。已取消时再 resume 会在主线程抛异常并闪退。
                continuation.resume(location) { _, _, _ -> }
            }
        } else {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    manager.removeUpdates(this)
                    continuation.resume(location) { _, _, _ -> }
                }
            }
            continuation.invokeOnCancellation { manager.removeUpdates(listener) }
            @Suppress("DEPRECATION")
            manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
        }
    }
}

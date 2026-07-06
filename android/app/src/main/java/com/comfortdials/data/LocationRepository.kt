package com.comfortdials.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class GeoLocation(val latitude: Double, val longitude: Double)

class LocationRepository(context: Context) {
    private val appContext = context.applicationContext
    private val fusedClient = LocationServices.getFusedLocationProviderClient(appContext)
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    @SuppressLint("MissingPermission")
    suspend fun currentLocation(): GeoLocation? {
        fusedLocation()?.let { return it }
        return lastKnownLocation()
    }

    @SuppressLint("MissingPermission")
    private suspend fun fusedLocation(): GeoLocation? = suspendCancellableCoroutine { cont ->
        val token = CancellationTokenSource()
        cont.invokeOnCancellation { token.cancel() }
        fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, token.token)
            .addOnSuccessListener { location ->
                cont.resume(location?.toGeo())
            }
            .addOnFailureListener {
                cont.resume(null)
            }
    }

    @SuppressLint("MissingPermission")
    private fun lastKnownLocation(): GeoLocation? {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        val location = providers.mapNotNull { provider ->
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull(Location::getTime)
        return location?.toGeo()
    }

    private fun Location.toGeo() = GeoLocation(latitude, longitude)
}

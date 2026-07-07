package com.comfortdials.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

class PlaceNameRepository(context: Context) {
    private val appContext = context.applicationContext
    private val geocoder = Geocoder(appContext, Locale.getDefault())

    suspend fun placeName(lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        try {
            val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            cont.resume(addresses.firstOrNull())
                        }

                        override fun onError(errorMessage: String?) {
                            cont.resume(null)
                        }
                    })
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
            }
            address?.let(::formatPlaceName)
        } catch (_: Exception) {
            null
        }
    }
}

internal fun formatPlaceName(address: Address): String? {
    val parts = buildList {
        address.locality?.takeIf { it.isNotBlank() }?.let { add(it) }
        val admin = address.adminArea?.takeIf { it.isNotBlank() }
        if (admin != null && admin != address.locality) add(admin)
        if (isEmpty()) {
            address.subAdminArea?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
        if (isEmpty()) {
            address.countryName?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
    }
    val label = parts.joinToString(", ").ifBlank { address.featureName.orEmpty() }
    return label.takeIf { it.isNotBlank() }
}

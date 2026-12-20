package com.example.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import com.example.data.IndiaLocationCatalog
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

data class DetectedLocation(
    val city: String,
    val locality: String,
    val state: String,
    val latitude: Double,
    val longitude: Double
)

object LocationHelper {
    @SuppressLint("MissingPermission")
    suspend fun detectCurrentLocation(context: Context): Result<DetectedLocation> {
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val location = client.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                cts.token
            ).await() ?: client.lastLocation.await()
                ?: return Result.failure(IllegalStateException("Unable to acquire location. Try selecting your city manually."))

            val resolved = reverseGeocode(context, location.latitude, location.longitude)
            Result.success(resolved)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun reverseGeocode(
        context: Context,
        latitude: Double,
        longitude: Double
    ): DetectedLocation = withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(latitude, longitude, 1)
            val addr = addresses?.firstOrNull()
            val city = addr?.locality?.takeIf { it.length >= 2 }
                ?: addr?.subAdminArea?.takeIf { it.length >= 2 }
                ?: nearestCatalogCity(latitude, longitude).name
            val locality = addr?.subLocality?.takeIf { it.length >= 2 }
                ?: addr?.thoroughfare?.takeIf { it.length >= 2 }
                ?: "Central $city"
            val rawState = addr?.adminArea?.takeIf { it.length >= 2 }
                ?: nearestCatalogCity(latitude, longitude).state
            val state = IndiaLocationCatalog.normalizeStateName(rawState)
            DetectedLocation(
                city = city.take(60),
                locality = locality.take(80),
                state = state.take(60),
                latitude = latitude,
                longitude = longitude
            )
        } catch (_: Exception) {
            val nearest = nearestCatalogCity(latitude, longitude)
            DetectedLocation(
                city = nearest.name,
                locality = "Central ${nearest.name}",
                state = nearest.state,
                latitude = latitude,
                longitude = longitude
            )
        }
    }

    private fun nearestCatalogCity(latitude: Double, longitude: Double) =
        IndiaLocationCatalog.cities.minBy { city ->
            IndiaLocationCatalog.haversineDistanceKm(latitude, longitude, city.latitude, city.longitude)
        }
}

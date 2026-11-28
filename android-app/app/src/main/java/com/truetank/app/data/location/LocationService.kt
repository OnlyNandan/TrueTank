package com.truetank.app.data.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Coordinates(
    val lat: Double,
    val lng: Double,
    val isLiveGps: Boolean
)

@Singleton
class LocationService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(context) }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentCoordinates(): Coordinates {
        val lastKnown = runCatching { fusedClient.lastLocation.await() }.getOrNull()
        if (lastKnown != null) {
            return Coordinates(lastKnown.latitude, lastKnown.longitude, isLiveGps = true)
        }

        val current = runCatching {
            val token = CancellationTokenSource()
            fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, token.token).await()
        }.getOrNull()

        return if (current != null) {
            Coordinates(current.latitude, current.longitude, isLiveGps = true)
        } else {
            // Graceful fallback to Bengaluru city center when GPS permission is disabled or emulator has no fix
            Coordinates(lat = 12.9716, lng = 77.5946, isLiveGps = false)
        }
    }

    companion object {
        fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
            val results = FloatArray(1)
            runCatching {
                Location.distanceBetween(lat1, lng1, lat2, lng2, results)
                return results[0].toDouble()
            }
            // Pure-JVM haversine fallback
            val r = 6371000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLng = Math.toRadians(lng2 - lng1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLng / 2) * sin(dLng / 2)
            return 2 * r * asin(sqrt(a))
        }
    }
}


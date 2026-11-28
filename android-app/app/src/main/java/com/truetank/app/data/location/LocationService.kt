package com.truetank.app.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Coordinates(
    val lat: Double,
    val lng: Double,
    val isLiveGps: Boolean,
    val accuracyMeters: Float? = null
)

@Singleton
class LocationService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(context) }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentCoordinates(): Coordinates {
        if (!hasLocationPermission()) {
            return Coordinates(lat = 12.9716, lng = 77.5946, isLiveGps = false)
        }

        // 1. Fresh high-accuracy fix (with 4s timeout so UI never hangs indoors)
        val fresh = withTimeoutOrNull(4000L) {
            runCatching {
                val token = CancellationTokenSource()
                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, token.token).await()
            }.getOrNull()
        }
        if (fresh != null) {
            return Coordinates(fresh.latitude, fresh.longitude, isLiveGps = true, accuracyMeters = fresh.accuracy)
        }

        // 2. Fused lastKnown
        val lastFused = runCatching { fusedClient.lastLocation.await() }.getOrNull()
        if (lastFused != null) {
            return Coordinates(lastFused.latitude, lastFused.longitude, isLiveGps = true, accuracyMeters = lastFused.accuracy)
        }

        // 3. System LocationManager fallback (works even if Play Services cache is cold)
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val systemBest = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            runCatching { lm?.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }

        if (systemBest != null) {
            return Coordinates(systemBest.latitude, systemBest.longitude, isLiveGps = true, accuracyMeters = systemBest.accuracy)
        }

        return Coordinates(lat = 12.9716, lng = 77.5946, isLiveGps = false)
    }

    @SuppressLint("MissingPermission")
    fun observeLocationUpdates(): Flow<Coordinates> = callbackFlow {
        if (!hasLocationPermission()) {
            trySend(Coordinates(lat = 12.9716, lng = 77.5946, isLiveGps = false))
            close()
            return@callbackFlow
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 8000L)
            .setMinUpdateDistanceMeters(15f)
            .setMinUpdateIntervalMillis(4000L)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                trySend(
                    Coordinates(
                        lat = loc.latitude,
                        lng = loc.longitude,
                        isLiveGps = true,
                        accuracyMeters = loc.accuracy
                    )
                )
            }
        }

        runCatching {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        }

        awaitClose {
            runCatching { fusedClient.removeLocationUpdates(callback) }
        }
    }

    companion object {
        fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
            val results = FloatArray(1)
            runCatching {
                Location.distanceBetween(lat1, lng1, lat2, lng2, results)
                return results[0].toDouble()
            }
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

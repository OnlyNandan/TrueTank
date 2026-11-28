package com.truetank.app.data.local

import android.content.Context
import com.truetank.app.data.location.LocationService
import com.truetank.app.domain.model.CocoCategory
import com.truetank.app.domain.model.CocoStatus
import com.truetank.app.domain.model.FqiConfidence
import com.truetank.app.domain.model.FuelBrand
import com.truetank.app.domain.model.Station
import com.truetank.app.domain.model.StationAmenities
import com.truetank.app.domain.model.SyncStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Offline spatial reader over `india_omc_stations.tsv.bin` (gzipped TSV) containing 86,485 geocoded
 * IOCL, BPCL, HPCL, and Jio-bp outlets across all 36 Indian States and UTs.
 * Streams and filters locally in ~150-250ms with zero network or API cost.
 */
@Singleton
class LocalIndiaStationIndex @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun queryNearbyStations(
        lat: Double,
        lng: Double,
        radiusMeters: Double = 22_000.0
    ): List<Station> = withContext(Dispatchers.IO) {
        val degMargin = (radiusMeters / 111_000.0) + 0.03
        val now = System.currentTimeMillis()
        val matches = mutableListOf<Station>()

        runCatching {
            context.assets.open("india_omc_stations.tsv.bin").use { raw ->
                GZIPInputStream(raw).use { gz ->
                    BufferedReader(InputStreamReader(gz, Charsets.UTF_8)).use { reader ->
                        while (true) {
                            val line = reader.readLine() ?: break
                            val tab1 = line.indexOf('\t')
                            if (tab1 <= 0) continue
                            val tab2 = line.indexOf('\t', tab1 + 1)
                            if (tab2 <= tab1) continue

                            val sLat = line.substring(0, tab1).toDoubleOrNull() ?: continue
                            if (abs(sLat - lat) > degMargin) continue
                            val sLng = line.substring(tab1 + 1, tab2).toDoubleOrNull() ?: continue
                            if (abs(sLng - lng) > degMargin) continue

                            if (LocationService.distanceMeters(lat, lng, sLat, sLng) > radiusMeters) continue

                            val cols = line.split('\t')
                            if (cols.size < 10) continue

                            val id = cols[2]
                            val brand = runCatching { FuelBrand.valueOf(cols[3]) }.getOrDefault(FuelBrand.OTHER)
                            val cocoStatus = runCatching { CocoStatus.valueOf(cols[4]) }.getOrDefault(CocoStatus.DEALER)
                            val grades = cols[5].split(',').filter { it.isNotBlank() }
                            val mask = cols[6].toIntOrNull() ?: 0
                            val name = cols[7]
                            val address = cols[8]
                            val city = cols[9]

                            matches += Station(
                                id = id,
                                name = name,
                                brand = brand,
                                cocoStatus = cocoStatus,
                                cocoCategory = if (cocoStatus == CocoStatus.COCO_SCRAPED) CocoCategory.PERMANENT else CocoCategory.NONE,
                                address = address,
                                city = city,
                                lat = sLat,
                                lng = sLng,
                                fuelGrades = grades.ifEmpty { listOf("PETROL", "DIESEL") },
                                amenities = StationAmenities(
                                    cleanWashroom = (mask and 1) != 0,
                                    freeAir = true,
                                    nitrogen = (mask and 2) != 0,
                                    open24x7 = (mask and 4) != 0,
                                    drinkingWater = (mask and 8) != 0,
                                    evFast = (mask and 16) != 0,
                                    cng = (mask and 32) != 0 || "CNG" in grades
                                ),
                                fqiScore = when {
                                    cocoStatus == CocoStatus.COCO_SCRAPED -> 82
                                    brand == FuelBrand.JIO_BP -> 78
                                    else -> 76
                                },
                                fqiDeltaPct = 0.0,
                                fqiSampleCount = 0,
                                fqiConfidence = FqiConfidence.LOW,
                                updatedAt = now,
                                syncStatus = SyncStatus.SYNCED
                            )
                        }
                    }
                }
            }
        }
        matches
    }
}

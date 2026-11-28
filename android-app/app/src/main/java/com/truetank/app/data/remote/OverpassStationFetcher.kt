package com.truetank.app.data.remote

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.truetank.app.domain.model.CocoCategory
import com.truetank.app.domain.model.CocoStatus
import com.truetank.app.domain.model.FqiConfidence
import com.truetank.app.domain.model.FuelBrand
import com.truetank.app.domain.model.Station
import com.truetank.app.domain.model.StationAmenities
import com.truetank.app.domain.model.SyncStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Discovers real fuel stations around the user's live GPS coordinates from OpenStreetMap Overpass
 * (`amenity=fuel`) whenever the user travels outside pre-seeded Bengaluru/South India corridors.
 */
@Singleton
class OverpassStationFetcher @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val gson: Gson
) {
    suspend fun fetchNearbyStations(lat: Double, lng: Double, radiusMeters: Int = 10_000): List<Station> =
        withContext(Dispatchers.IO) {
            runCatching {
                val query = """
                    [out:json][timeout:12];
                    (
                      node["amenity"="fuel"](around:$radiusMeters,$lat,$lng);
                      way["amenity"="fuel"](around:$radiusMeters,$lat,$lng);
                    );
                    out center 40;
                """.trimIndent()

                val request = Request.Builder()
                    .url("https://overpass-api.de/api/interpreter")
                    .post(FormBody.Builder().add("data", query).build())
                    .build()

                val jsonStr = okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext emptyList()
                    resp.body?.string() ?: return@withContext emptyList()
                }

                val root = gson.fromJson(jsonStr, JsonObject::class.java)
                val elements = root.getAsJsonArray("elements") ?: return@withContext emptyList()
                val now = System.currentTimeMillis()

                elements.mapNotNull { elem ->
                    val obj = elem.asJsonObject
                    val osmId = obj.get("id")?.asLong ?: return@mapNotNull null
                    val tags = obj.getAsJsonObject("tags") ?: JsonObject()
                    val center = obj.getAsJsonObject("center")
                    val sLat = obj.get("lat")?.asDouble ?: center?.get("lat")?.asDouble ?: return@mapNotNull null
                    val sLng = obj.get("lon")?.asDouble ?: center?.get("lon")?.asDouble ?: return@mapNotNull null

                    val rawName = tags.get("name")?.asString?.trim().orEmpty()
                    val brandRaw = tags.get("brand")?.asString?.trim().orEmpty()
                    val operatorRaw = tags.get("operator")?.asString?.trim().orEmpty()
                    val combined = "$rawName $brandRaw $operatorRaw".uppercase()

                    val brand = inferBrand(combined)
                    val displayName = when {
                        rawName.isNotBlank() -> rawName
                        brand != FuelBrand.OTHER -> "${brand.name} Fuel Station"
                        else -> "Fuel Station"
                    }

                    val street = tags.get("addr:street")?.asString.orEmpty()
                    val suburb = tags.get("addr:suburb")?.asString.orEmpty()
                    val city = tags.get("addr:city")?.asString.orEmpty().ifBlank { suburb.ifBlank { "Nearby" } }
                    val address = listOf(street, suburb, city).filter { it.isNotBlank() }.distinct().joinToString(", ")
                        .ifBlank { "OSM Fuel Pump" }

                    val isCoco = combined.contains("COCO") || combined.contains("COMPANY OWNED")
                    val cocoStatus = when {
                        isCoco && brand in listOf(FuelBrand.IOCL, FuelBrand.BPCL, FuelBrand.HPCL) -> CocoStatus.COCO_SCRAPED
                        brand in listOf(FuelBrand.SHELL, FuelBrand.JIO_BP, FuelBrand.NAYARA) -> CocoStatus.PRIVATE
                        else -> CocoStatus.DEALER
                    }

                    val grades = buildList {
                        add("PETROL")
                        add("DIESEL")
                        if (tags.get("fuel:cng")?.asString == "yes" || combined.contains("CNG")) add("CNG")
                        if (tags.get("fuel:octane_95")?.asString == "yes" || combined.contains("XP95")) add("XP95")
                    }

                    Station(
                        id = "osm-$osmId",
                        name = displayName,
                        brand = brand,
                        cocoStatus = cocoStatus,
                        cocoCategory = if (isCoco) CocoCategory.PERMANENT else CocoCategory.NONE,
                        address = address,
                        city = city,
                        lat = sLat,
                        lng = sLng,
                        fuelGrades = grades,
                        amenities = StationAmenities(
                            open24x7 = tags.get("opening_hours")?.asString == "24/7",
                            freeAir = tags.get("compressed_air")?.asString != "no",
                            cleanWashroom = tags.get("toilets")?.asString == "yes",
                            cng = "CNG" in grades
                        ),
                        fqiScore = if (isCoco) 80 else 75,
                        fqiDeltaPct = 0.0,
                        fqiSampleCount = 0,
                        fqiConfidence = FqiConfidence.LOW,
                        updatedAt = now,
                        syncStatus = SyncStatus.SYNCED
                    )
                }
            }.getOrDefault(emptyList())
        }

    private fun inferBrand(upper: String): FuelBrand = when {
        upper.contains("INDIAN OIL") || upper.contains("INDIANOIL") || upper.contains("IOCL") -> FuelBrand.IOCL
        upper.contains("BHARAT PETROLEUM") || upper.contains("BPCL") -> FuelBrand.BPCL
        upper.contains("HINDUSTAN PETROLEUM") || upper.contains("HPCL") || upper.contains("HP PETROL") -> FuelBrand.HPCL
        upper.contains("SHELL") -> FuelBrand.SHELL
        upper.contains("JIO") || upper.contains("RELIANCE") -> FuelBrand.JIO_BP
        upper.contains("NAYARA") || upper.contains("ESSAR") -> FuelBrand.NAYARA
        else -> FuelBrand.OTHER
    }
}


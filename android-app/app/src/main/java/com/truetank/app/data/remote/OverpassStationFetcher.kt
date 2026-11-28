package com.truetank.app.data.remote

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.truetank.app.BuildConfig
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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Discovers real fuel stations around any GPS coordinate or map pan center using:
 * 1. Optional Google Places API (New) `gas_station` search when `GOOGLE_MAPS_API_KEY` is provided in `local.properties`
 * 2. Resilient multi-mirror OpenStreetMap Overpass (`amenity=fuel`) up to 500 stations within 20 km
 * 3. Photon OSM geocoder fallback if Overpass mirrors are temporarily overloaded
 */
@Singleton
class OverpassStationFetcher @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val gson: Gson
) {
    private val overpassMirrors = listOf(
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
        "https://overpass.private.coffee/api/interpreter"
    )

    suspend fun fetchNearbyStations(lat: Double, lng: Double, radiusMeters: Int = 20_000): List<Station> =
        withContext(Dispatchers.IO) {
            val collected = mutableListOf<Station>()

            if (BuildConfig.GOOGLE_MAPS_API_KEY.isNotBlank()) {
                collected += fetchFromGooglePlaces(lat, lng, radiusMeters.coerceAtMost(50_000))
            }

            val osmStations = fetchFromOverpassMirrors(lat, lng, radiusMeters)
            if (osmStations.isNotEmpty()) {
                collected += osmStations
            } else {
                collected += fetchFromPhotonFallback(lat, lng)
            }

            collected.distinctBy { it.id }
        }

    private fun fetchFromOverpassMirrors(lat: Double, lng: Double, radiusMeters: Int): List<Station> {
        val query = """
            [out:json][timeout:22];
            (
              node["amenity"="fuel"](around:$radiusMeters,$lat,$lng);
              way["amenity"="fuel"](around:$radiusMeters,$lat,$lng);
            );
            out center 500;
        """.trimIndent()

        for (endpoint in overpassMirrors) {
            val parsed = runCatching {
                val request = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", "TrueTankAndroid/1.0 (https://github.com/OnlyNandan/TrueTank)")
                    .header("Accept", "application/json")
                    .post(FormBody.Builder().add("data", query).build())
                    .build()

                val jsonStr = okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching emptyList<Station>()
                    resp.body?.string().orEmpty()
                }
                if (jsonStr.isBlank() || !jsonStr.trimStart().startsWith("{")) {
                    return@runCatching emptyList()
                }
                parseOverpassJson(jsonStr)
            }.getOrDefault(emptyList())

            if (parsed.isNotEmpty()) return parsed
        }
        return emptyList()
    }

    private fun parseOverpassJson(jsonStr: String): List<Station> {
        val root = gson.fromJson(jsonStr, JsonObject::class.java)
        val elements = root.getAsJsonArray("elements") ?: return emptyList()
        val now = System.currentTimeMillis()

        return elements.mapNotNull { elem ->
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
    }

    private fun fetchFromPhotonFallback(lat: Double, lng: Double): List<Station> = runCatching {
        val url = "https://photon.komoot.io/api/?q=petrol+pump&lat=$lat&lon=$lng&limit=50"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "TrueTankAndroid/1.0")
            .get()
            .build()

        val jsonStr = okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching emptyList<Station>()
            resp.body?.string().orEmpty()
        }
        val root = gson.fromJson(jsonStr, JsonObject::class.java)
        val features = root.getAsJsonArray("features") ?: return@runCatching emptyList()
        val now = System.currentTimeMillis()

        features.mapNotNull { el ->
            val feat = el.asJsonObject
            val props = feat.getAsJsonObject("properties") ?: JsonObject()
            if (props.get("osm_value")?.asString != "fuel") return@mapNotNull null
            val coords = feat.getAsJsonObject("geometry")?.getAsJsonArray("coordinates") ?: return@mapNotNull null
            if (coords.size() < 2) return@mapNotNull null

            val sLng = coords[0].asDouble
            val sLat = coords[1].asDouble
            val osmId = props.get("osm_id")?.asLong ?: return@mapNotNull null
            val rawName = props.get("name")?.asString?.trim().orEmpty()
            val brand = inferBrand(rawName.uppercase())
            val city = props.get("city")?.asString ?: props.get("district")?.asString ?: "Nearby"

            Station(
                id = "osm-$osmId",
                name = rawName.ifBlank { "${brand.name} Fuel Station" },
                brand = brand,
                cocoStatus = if (brand in listOf(FuelBrand.SHELL, FuelBrand.JIO_BP, FuelBrand.NAYARA)) CocoStatus.PRIVATE else CocoStatus.DEALER,
                address = listOfNotNull(props.get("street")?.asString, props.get("district")?.asString, city)
                    .filter { it.isNotBlank() }.distinct().joinToString(", ").ifBlank { city },
                city = city,
                lat = sLat,
                lng = sLng,
                fuelGrades = listOf("PETROL", "DIESEL"),
                amenities = StationAmenities(),
                fqiScore = 75,
                fqiConfidence = FqiConfidence.LOW,
                updatedAt = now,
                syncStatus = SyncStatus.SYNCED
            )
        }
    }.getOrDefault(emptyList())

    private fun fetchFromGooglePlaces(lat: Double, lng: Double, radiusMeters: Int): List<Station> = runCatching {
        val bodyObj = JsonObject().apply {
            add("includedTypes", JsonArray().apply { add("gas_station") })
            addProperty("maxResultCount", 20)
            add("locationRestriction", JsonObject().apply {
                add("circle", JsonObject().apply {
                    add("center", JsonObject().apply {
                        addProperty("latitude", lat)
                        addProperty("longitude", lng)
                    })
                    addProperty("radius", radiusMeters.toDouble())
                })
            })
        }
        val req = Request.Builder()
            .url("https://places.googleapis.com/v1/places:searchNearby")
            .header("X-Goog-Api-Key", BuildConfig.GOOGLE_MAPS_API_KEY)
            .header("X-Goog-FieldMask", "places.id,places.displayName,places.formattedAddress,places.location")
            .post(bodyObj.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val jsonStr = okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching emptyList<Station>()
            resp.body?.string().orEmpty()
        }
        val root = gson.fromJson(jsonStr, JsonObject::class.java)
        val places = root.getAsJsonArray("places") ?: return@runCatching emptyList()
        val now = System.currentTimeMillis()

        places.mapNotNull { el ->
            val place = el.asJsonObject
            val id = place.get("id")?.asString ?: return@mapNotNull null
            val displayName = place.getAsJsonObject("displayName")?.get("text")?.asString?.trim().orEmpty()
            val address = place.get("formattedAddress")?.asString?.trim().orEmpty()
            val loc = place.getAsJsonObject("location") ?: return@mapNotNull null
            val sLat = loc.get("latitude")?.asDouble ?: return@mapNotNull null
            val sLng = loc.get("longitude")?.asDouble ?: return@mapNotNull null
            val brand = inferBrand(displayName.uppercase())

            Station(
                id = "gmaps-$id",
                name = displayName.ifBlank { "Fuel Station" },
                brand = brand,
                cocoStatus = when {
                    displayName.contains("COCO", true) -> CocoStatus.COCO_SCRAPED
                    brand in listOf(FuelBrand.SHELL, FuelBrand.JIO_BP, FuelBrand.NAYARA) -> CocoStatus.PRIVATE
                    else -> CocoStatus.DEALER
                },
                address = address.ifBlank { "Google Maps Fuel Station" },
                city = address.split(",").map { it.trim() }.dropLast(2).lastOrNull() ?: "Nearby",
                lat = sLat,
                lng = sLng,
                fuelGrades = listOf("PETROL", "DIESEL"),
                amenities = StationAmenities(),
                fqiScore = 76,
                fqiConfidence = FqiConfidence.LOW,
                updatedAt = now,
                syncStatus = SyncStatus.SYNCED
            )
        }
    }.getOrDefault(emptyList())

    private fun inferBrand(upper: String): FuelBrand = when {
        upper.contains("INDIAN OIL") || upper.contains("INDIANOIL") || upper.contains("IOCL") || upper.contains("XP95") -> FuelBrand.IOCL
        upper.contains("BHARAT PETROLEUM") || upper.contains("BPCL") -> FuelBrand.BPCL
        upper.contains("HINDUSTAN PETROLEUM") || upper.contains("HPCL") || upper.contains("HP PETROL") -> FuelBrand.HPCL
        upper.contains("SHELL") -> FuelBrand.SHELL
        upper.contains("JIO") || upper.contains("RELIANCE") -> FuelBrand.JIO_BP
        upper.contains("NAYARA") || upper.contains("ESSAR") -> FuelBrand.NAYARA
        else -> FuelBrand.OTHER
    }
}

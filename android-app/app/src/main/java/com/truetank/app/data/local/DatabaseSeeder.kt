package com.truetank.app.data.local

import android.content.Context
import androidx.room.withTransaction
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.truetank.app.data.local.entity.MaintenanceExpenseEntity
import com.truetank.app.data.local.entity.StationEntity
import com.truetank.app.data.local.entity.StationPriceEntity
import com.truetank.app.data.local.entity.UserEntity
import com.truetank.app.data.local.entity.VehicleEntity
import com.truetank.app.data.location.LocationService
import com.truetank.app.data.mapper.AmenitiesDto
import com.truetank.app.data.mapper.toDomain
import com.truetank.app.data.mapper.toEntity
import com.truetank.app.domain.engine.MileageEngine
import com.truetank.app.domain.model.CocoCategory
import com.truetank.app.domain.model.CocoStatus
import com.truetank.app.domain.model.DrivingMode
import com.truetank.app.domain.model.FillType
import com.truetank.app.domain.model.FqiConfidence
import com.truetank.app.domain.model.FuelBrand
import com.truetank.app.domain.model.MaintenanceCategory
import com.truetank.app.domain.model.RefuelLog
import com.truetank.app.domain.model.SyncStatus
import com.truetank.app.domain.model.UserTier
import com.truetank.app.domain.model.Vehicle
import com.truetank.app.domain.model.VehicleStylePreset
import com.truetank.app.domain.model.VehicleType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.round

private data class SeedStationsRoot(
    val stations: List<SeedStationDto> = emptyList()
)

private data class SeedStationDto(
    val id: String,
    val name: String,
    val brand: String,
    @SerializedName("coco_status") val cocoStatus: String,
    @SerializedName("coco_category") val cocoCategory: String = "NONE",
    @SerializedName("coco_source_url") val cocoSourceUrl: String? = null,
    @SerializedName("coco_scraped_at") val cocoScrapedAt: String? = null,
    @SerializedName("coco_confirmations") val cocoConfirmations: Int = 0,
    @SerializedName("coco_disputes") val cocoDisputes: Int = 0,
    val address: String = "",
    val city: String = "",
    @SerializedName("highway_code") val highwayCode: String? = null,
    val lat: Double,
    val lng: Double,
    @SerializedName("fuel_grades_csv") val fuelGradesCsv: String = "PETROL,DIESEL",
    @SerializedName("amenities_json") val amenitiesJson: AmenitiesDto = AmenitiesDto(),
    @SerializedName("fqi_score") val fqiScore: Int = 75,
    @SerializedName("fqi_delta_pct") val fqiDeltaPct: Double = 0.0,
    @SerializedName("fqi_sample_count") val fqiSampleCount: Int = 0,
    @SerializedName("fqi_confidence") val fqiConfidence: String = "LOW",
    @SerializedName("scam_alert_count") val scamAlertCount: Int = 0,
    @SerializedName("petrol_price") val petrolPrice: Double? = null,
    @SerializedName("diesel_price") val dieselPrice: Double? = null,
    @SerializedName("xp95_price") val xp95Price: Double? = null,
    @SerializedName("cng_price") val cngPrice: Double? = null
)

private data class SampleSeedRoot(
    val user: SeedUserDto,
    val vehicles: List<SeedVehicleDto> = emptyList(),
    @SerializedName("refuel_logs") val refuelLogs: List<SeedLogDto> = emptyList(),
    @SerializedName("maintenance_expenses") val maintenanceExpenses: List<SeedExpenseDto> = emptyList()
)

private data class SeedUserDto(
    val id: String,
    @SerializedName("display_name") val displayName: String,
    @SerializedName("xp_points") val xpPoints: Int,
    @SerializedName("trust_score") val trustScore: Double,
    val tier: String,
    val badges: List<String> = emptyList()
)

private data class SeedVehicleDto(
    val id: String,
    val name: String,
    val make: String,
    val model: String,
    val year: Int,
    @SerializedName("vehicle_type") val vehicleType: String,
    @SerializedName("fuel_types") val fuelTypes: List<String>,
    @SerializedName("tank_capacity_liters") val tankCapacityLiters: Double,
    @SerializedName("baseline_city_kmpl") val baselineCityKmpl: Double?,
    @SerializedName("baseline_highway_kmpl") val baselineHighwayKmpl: Double?,
    @SerializedName("baseline_mixed_kmpl") val baselineMixedKmpl: Double?,
    @SerializedName("is_primary") val isPrimary: Boolean
)

private data class SeedLogDto(
    val id: String,
    @SerializedName("vehicle_id") val vehicleId: String,
    @SerializedName("station_id") val stationId: String?,
    val odometer: Double,
    @SerializedName("volume_liters") val volumeLiters: Double,
    @SerializedName("price_per_liter") val pricePerLiter: Double,
    @SerializedName("fuel_grade") val fuelGrade: String,
    @SerializedName("fill_type") val fillType: String,
    @SerializedName("missed_previous") val missedPrevious: Boolean,
    @SerializedName("driving_mode") val drivingMode: String,
    @SerializedName("dispenser_density") val dispenserDensity: Double?,
    @SerializedName("ocr_verified") val ocrVerified: Boolean,
    @SerializedName("gps_verified") val gpsVerified: Boolean,
    @SerializedName("days_ago") val daysAgo: Long,
    val notes: String?
)

private data class SeedExpenseDto(
    val id: String,
    @SerializedName("vehicle_id") val vehicleId: String,
    val category: String,
    val cost: Double,
    val odometer: Double?,
    @SerializedName("due_in_days") val dueInDays: Long?,
    @SerializedName("next_due_odometer") val nextDueOdometer: Double?,
    @SerializedName("days_ago") val daysAgo: Long,
    val notes: String?
)

/**
 * Amendment 4: Deadlock-free suspend seeder (avoids circular Hilt DAO injection inside
 * RoomDatabase.Callback.onCreate) exposing [isSeeded] readiness StateFlow.
 */
@Singleton
class DatabaseSeeder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: TrueTankDatabase,
    private val mileageEngine: MileageEngine,
    private val onboardingPreferences: OnboardingPreferences
) {
    private val gson = Gson()
    private val mutex = Mutex()

    private val _isSeeded = MutableStateFlow(false)
    val isSeeded: StateFlow<Boolean> = _isSeeded.asStateFlow()

    suspend fun ensureSeeded() {
        if (_isSeeded.value) return
        mutex.withLock {
            if (_isSeeded.value) return
            withContext(Dispatchers.IO) {
                val existingStations = database.stationDao().count()
                if (existingStations > 0) {
                    if (onboardingPreferences.getSeedVersion() < 3) {
                        mergeMissingSeedStationsFromAssets()
                        onboardingPreferences.setSeedVersion(3)
                    }
                    _isSeeded.value = true
                    return@withContext
                }
                seedFromAssets()
                onboardingPreferences.setSeedVersion(3)
                _isSeeded.value = true
            }
        }
    }

    private suspend fun mergeMissingSeedStationsFromAssets() {
        val now = System.currentTimeMillis()
        val dayMillis = 86_400_000L
        val existing = database.stationDao().getAll()
        val existingIds = existing.map { it.id }.toSet()
        val stationsJson = context.assets.open("coco_stations_seed.json").bufferedReader().use { it.readText() }
        val stationRoot = gson.fromJson(stationsJson, SeedStationsRoot::class.java)
        val primaryUserId = database.userDao().getPrimaryUser()?.id ?: ""

        val newStations = mutableListOf<StationEntity>()
        val newPrices = mutableListOf<StationPriceEntity>()

        for (dto in stationRoot.stations) {
            if (dto.id in existingIds) continue
            val brand = runCatching { FuelBrand.valueOf(dto.brand) }.getOrDefault(FuelBrand.OTHER)
            val tooClose = existing.any { ex ->
                val d = LocationService.distanceMeters(dto.lat, dto.lng, ex.lat, ex.lng)
                d < 28.0 || ((brand == ex.brand || brand == FuelBrand.OTHER || ex.brand == FuelBrand.OTHER) && d < 75.0)
            }
            if (tooClose) continue
            val scrapedMillis = dto.cocoScrapedAt?.let {
                runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
            }
            newStations += StationEntity(
                id = dto.id,
                name = dto.name,
                brand = brand,
                cocoStatus = runCatching { CocoStatus.valueOf(dto.cocoStatus) }.getOrDefault(CocoStatus.DEALER),
                cocoCategory = runCatching { CocoCategory.valueOf(dto.cocoCategory) }.getOrDefault(CocoCategory.NONE),
                cocoSourceUrl = dto.cocoSourceUrl,
                cocoScrapedAt = scrapedMillis,
                cocoConfirmations = dto.cocoConfirmations,
                cocoDisputes = dto.cocoDisputes,
                address = dto.address,
                city = dto.city,
                highwayCode = dto.highwayCode,
                lat = dto.lat,
                lng = dto.lng,
                fuelGradesCsv = dto.fuelGradesCsv,
                amenitiesJson = gson.toJson(dto.amenitiesJson),
                fqiScore = dto.fqiScore,
                fqiDeltaPct = dto.fqiDeltaPct,
                fqiSampleCount = dto.fqiSampleCount,
                fqiConfidence = runCatching { FqiConfidence.valueOf(dto.fqiConfidence) }.getOrDefault(FqiConfidence.LOW),
                scamAlertCount = dto.scamAlertCount,
                lastVerifiedAt = if (dto.cocoStatus == "COCO_VERIFIED") now - 3L * dayMillis else scrapedMillis,
                updatedAt = now,
                syncStatus = SyncStatus.SYNCED
            )
            dto.petrolPrice?.let { price ->
                newPrices += StationPriceEntity(
                    id = UUID.nameUUIDFromBytes("${dto.id}-PETROL".toByteArray()).toString(),
                    stationId = dto.id,
                    fuelGrade = "PETROL",
                    pricePerUnit = price,
                    reportedBy = primaryUserId,
                    upvotes = 2,
                    downvotes = 0,
                    reportedAt = now - 2L * dayMillis,
                    updatedAt = now,
                    syncStatus = SyncStatus.SYNCED
                )
            }
            dto.dieselPrice?.let { price ->
                newPrices += StationPriceEntity(
                    id = UUID.nameUUIDFromBytes("${dto.id}-DIESEL".toByteArray()).toString(),
                    stationId = dto.id,
                    fuelGrade = "DIESEL",
                    pricePerUnit = price,
                    reportedBy = primaryUserId,
                    upvotes = 2,
                    downvotes = 0,
                    reportedAt = now - 2L * dayMillis,
                    updatedAt = now,
                    syncStatus = SyncStatus.SYNCED
                )
            }
        }
        if (newStations.isNotEmpty()) {
            database.withTransaction {
                database.stationDao().upsertAll(newStations)
                if (newPrices.isNotEmpty()) {
                    database.stationPriceDao().upsertAll(newPrices)
                }
            }
        }
    }

    private suspend fun seedFromAssets() {
        val now = System.currentTimeMillis()
        val dayMillis = 86_400_000L

        val stationsJson = context.assets.open("coco_stations_seed.json").bufferedReader().use { it.readText() }
        val sampleJson = context.assets.open("sample_seed_data.json").bufferedReader().use { it.readText() }

        val stationRoot = gson.fromJson(stationsJson, SeedStationsRoot::class.java)
        val sampleRoot = gson.fromJson(sampleJson, SampleSeedRoot::class.java)

        val userId = sampleRoot.user.id
        val userEntity = UserEntity(
            id = userId,
            displayName = sampleRoot.user.displayName,
            xpPoints = sampleRoot.user.xpPoints,
            trustScore = sampleRoot.user.trustScore,
            tier = runCatching { UserTier.valueOf(sampleRoot.user.tier) }.getOrDefault(UserTier.ROAD_REGULAR),
            badgesJson = gson.toJson(sampleRoot.user.badges),
            currency = "INR",
            distanceUnit = "KM",
            createdAt = now - 100L * dayMillis,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING
        )

        val stationEntities = mutableListOf<StationEntity>()
        val priceEntities = mutableListOf<StationPriceEntity>()

        for (dto in stationRoot.stations) {
            val scrapedMillis = dto.cocoScrapedAt?.let {
                runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
            }
            stationEntities += StationEntity(
                id = dto.id,
                name = dto.name,
                brand = runCatching { FuelBrand.valueOf(dto.brand) }.getOrDefault(FuelBrand.OTHER),
                cocoStatus = runCatching { CocoStatus.valueOf(dto.cocoStatus) }.getOrDefault(CocoStatus.DEALER),
                cocoCategory = runCatching { CocoCategory.valueOf(dto.cocoCategory) }.getOrDefault(CocoCategory.NONE),
                cocoSourceUrl = dto.cocoSourceUrl,
                cocoScrapedAt = scrapedMillis,
                cocoConfirmations = dto.cocoConfirmations,
                cocoDisputes = dto.cocoDisputes,
                address = dto.address,
                city = dto.city,
                highwayCode = dto.highwayCode,
                lat = dto.lat,
                lng = dto.lng,
                fuelGradesCsv = dto.fuelGradesCsv,
                amenitiesJson = gson.toJson(dto.amenitiesJson),
                fqiScore = dto.fqiScore,
                fqiDeltaPct = dto.fqiDeltaPct,
                fqiSampleCount = dto.fqiSampleCount,
                fqiConfidence = runCatching { FqiConfidence.valueOf(dto.fqiConfidence) }.getOrDefault(FqiConfidence.LOW),
                scamAlertCount = dto.scamAlertCount,
                lastVerifiedAt = if (dto.cocoStatus == "COCO_VERIFIED") now - 3L * dayMillis else scrapedMillis,
                updatedAt = now,
                syncStatus = SyncStatus.SYNCED
            )

            dto.petrolPrice?.let { price ->
                priceEntities += StationPriceEntity(
                    id = UUID.nameUUIDFromBytes("${dto.id}-PETROL".toByteArray()).toString(),
                    stationId = dto.id,
                    fuelGrade = "PETROL",
                    pricePerUnit = price,
                    reportedBy = userId,
                    upvotes = 4,
                    downvotes = 0,
                    reportedAt = now - 2L * dayMillis,
                    updatedAt = now,
                    syncStatus = SyncStatus.SYNCED
                )
            }
            dto.dieselPrice?.let { price ->
                priceEntities += StationPriceEntity(
                    id = UUID.nameUUIDFromBytes("${dto.id}-DIESEL".toByteArray()).toString(),
                    stationId = dto.id,
                    fuelGrade = "DIESEL",
                    pricePerUnit = price,
                    reportedBy = userId,
                    upvotes = 3,
                    downvotes = 0,
                    reportedAt = now - 2L * dayMillis,
                    updatedAt = now,
                    syncStatus = SyncStatus.SYNCED
                )
            }
            dto.xp95Price?.let { price ->
                priceEntities += StationPriceEntity(
                    id = UUID.nameUUIDFromBytes("${dto.id}-XP95".toByteArray()).toString(),
                    stationId = dto.id,
                    fuelGrade = "XP95",
                    pricePerUnit = price,
                    reportedBy = userId,
                    upvotes = 2,
                    downvotes = 0,
                    reportedAt = now - 3L * dayMillis,
                    updatedAt = now,
                    syncStatus = SyncStatus.SYNCED
                )
            }
            dto.cngPrice?.let { price ->
                priceEntities += StationPriceEntity(
                    id = UUID.nameUUIDFromBytes("${dto.id}-CNG".toByteArray()).toString(),
                    stationId = dto.id,
                    fuelGrade = "CNG",
                    pricePerUnit = price,
                    reportedBy = userId,
                    upvotes = 2,
                    downvotes = 0,
                    reportedAt = now - 4L * dayMillis,
                    updatedAt = now,
                    syncStatus = SyncStatus.SYNCED
                )
            }
        }

        val vehicles = sampleRoot.vehicles.map { v ->
            val vType = runCatching { VehicleType.valueOf(v.vehicleType) }.getOrDefault(VehicleType.CAR)
            val style = when {
                v.model.contains("Himalayan", ignoreCase = true) -> VehicleStylePreset.ADV_BIKE
                v.model.contains("Classic", ignoreCase = true) || v.model.contains("Meteor", ignoreCase = true) -> VehicleStylePreset.CRUISER_BIKE
                vType == VehicleType.BIKE -> VehicleStylePreset.SPORT_BIKE
                else -> VehicleStylePreset.defaultFor(vType)
            }
            val paint = when {
                v.model.contains("Himalayan", ignoreCase = true) -> 0xFF8C7A6BL
                vType == VehicleType.BIKE -> 0xFF10B981L
                vType == VehicleType.SUV -> 0xFFEA580CL
                else -> 0xFF2563EBL
            }
            Vehicle(
                id = v.id,
                userId = userId,
                name = v.name,
                make = v.make,
                model = v.model,
                year = v.year,
                vehicleType = vType,
                fuelTypes = v.fuelTypes,
                tankCapacityLiters = v.tankCapacityLiters,
                baselineCityKmpl = v.baselineCityKmpl,
                baselineHighwayKmpl = v.baselineHighwayKmpl,
                baselineMixedKmpl = v.baselineMixedKmpl,
                isPrimary = v.isPrimary,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING,
                stylePreset = style,
                paintColorHex = paint
            )
        }

        val rawLogsByVehicle = sampleRoot.refuelLogs.map { l ->
            val loggedAt = now - l.daysAgo * dayMillis
            val totalCost = round(l.volumeLiters * l.pricePerLiter * 100.0) / 100.0
            RefuelLog(
                id = l.id,
                userId = userId,
                vehicleId = l.vehicleId,
                stationId = l.stationId,
                odometer = l.odometer,
                volumeLiters = l.volumeLiters,
                pricePerLiter = l.pricePerLiter,
                totalCost = totalCost,
                fuelGrade = l.fuelGrade,
                fillType = runCatching { FillType.valueOf(l.fillType) }.getOrDefault(FillType.FULL),
                missedPrevious = l.missedPrevious,
                drivingMode = runCatching { DrivingMode.valueOf(l.drivingMode) }.getOrDefault(DrivingMode.MIXED),
                dispenserDensity = l.dispenserDensity,
                ocrVerified = l.ocrVerified,
                gpsVerified = l.gpsVerified,
                notes = l.notes,
                loggedAt = loggedAt,
                updatedAt = loggedAt,
                syncStatus = SyncStatus.PENDING
            )
        }.groupBy { it.vehicleId }

        val computedLogs = vehicles.flatMap { v ->
            mileageEngine.recomputeVehicleLogs(rawLogsByVehicle[v.id].orEmpty(), v)
        }

        val expenses = sampleRoot.maintenanceExpenses.map { e ->
            MaintenanceExpenseEntity(
                id = e.id,
                vehicleId = e.vehicleId,
                userId = userId,
                category = runCatching { MaintenanceCategory.valueOf(e.category) }.getOrDefault(MaintenanceCategory.SERVICE),
                cost = e.cost,
                odometer = e.odometer,
                nextDueDate = e.dueInDays?.let { now + it * dayMillis },
                nextDueOdometer = e.nextDueOdometer,
                notes = e.notes,
                expenseDate = now - e.daysAgo * dayMillis,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING
            )
        }

        database.withTransaction {
            database.userDao().upsert(userEntity)
            database.stationDao().upsertAll(stationEntities)
            database.stationPriceDao().upsertAll(priceEntities)
            database.vehicleDao().upsertAll(vehicles.map { it.toEntity() })
            database.refuelLogDao().upsertAll(computedLogs.map { it.toEntity() })
            database.maintenanceExpenseDao().upsertAll(expenses)
        }
    }
}


package com.truetank.app.data.repository

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.truetank.app.data.local.LocalIndiaStationIndex
import com.truetank.app.data.local.TrueTankDatabase
import com.truetank.app.data.local.entity.StationPriceEntity
import com.truetank.app.data.local.entity.StationVerificationEntity
import com.truetank.app.data.location.LocationService
import com.truetank.app.data.mapper.toDomain
import com.truetank.app.data.mapper.toEntity
import com.truetank.app.data.mapper.toJson
import com.truetank.app.data.remote.OverpassStationFetcher
import com.truetank.app.domain.engine.FqiEngine
import com.truetank.app.domain.engine.MileageEngine
import com.truetank.app.domain.model.CocoStatus
import com.truetank.app.domain.model.MaintenanceExpense
import com.truetank.app.domain.model.RefuelLog
import com.truetank.app.domain.model.Station
import com.truetank.app.domain.model.StationAmenities
import com.truetank.app.domain.model.StationPrice
import com.truetank.app.domain.model.StationVerification
import com.truetank.app.domain.model.SyncStatus
import com.truetank.app.domain.model.UserProfile
import com.truetank.app.domain.model.UserTier
import com.truetank.app.domain.model.Vehicle
import com.truetank.app.domain.model.VerificationType
import com.truetank.app.domain.repository.CommunityRepository
import com.truetank.app.domain.repository.MaintenanceRepository
import com.truetank.app.domain.repository.RefuelRepository
import com.truetank.app.domain.repository.StationRepository
import com.truetank.app.domain.repository.VehicleRepository
import com.truetank.app.worker.SyncWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private fun enqueueDeltaSync(context: Context) {
    val request = OneTimeWorkRequestBuilder<SyncWorker>()
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        )
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
        .build()

    WorkManager.getInstance(context).enqueueUniqueWork(
        "truetank_delta_sync",
        ExistingWorkPolicy.REPLACE,
        request
    )
}

@Singleton
class StationRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: TrueTankDatabase,
    private val fqiEngine: FqiEngine,
    private val overpassFetcher: OverpassStationFetcher,
    private val localIndiaStationIndex: LocalIndiaStationIndex
) : StationRepository {

    override fun observeAllStations(): Flow<List<Station>> =
        db.stationDao().observeAllStations().map { list -> list.map { it.toDomain() } }

    override fun observeStation(stationId: String): Flow<Station?> =
        db.stationDao().observeStation(stationId).map { it?.toDomain() }

    override fun observeAllLatestPrices(): Flow<Map<String, List<StationPrice>>> =
        db.stationPriceDao().observeAllPrices().map { prices ->
            prices.map { it.toDomain() }
                .groupBy { it.stationId }
                .mapValues { (_, list) ->
                    list.groupBy { it.fuelGrade }.values.map { gradePrices ->
                        gradePrices.maxBy { it.reportedAt }
                    }
                }
        }

    override fun observePricesForStation(stationId: String): Flow<List<StationPrice>> =
        db.stationPriceDao().observePricesForStation(stationId).map { list -> list.map { it.toDomain() } }

    override fun observeVerificationsForStation(stationId: String): Flow<List<StationVerification>> =
        db.stationVerificationDao().observeForStation(stationId).map { list -> list.map { it.toDomain() } }

    override suspend fun reportFuelPrice(stationId: String, fuelGrade: String, pricePerUnit: Double) {
        val now = System.currentTimeMillis()
        val user = db.userDao().getPrimaryUser()
        db.stationPriceDao().upsert(
            StationPriceEntity(
                id = UUID.randomUUID().toString(),
                stationId = stationId,
                fuelGrade = fuelGrade.uppercase(),
                pricePerUnit = pricePerUnit,
                reportedBy = user?.id,
                upvotes = 1,
                downvotes = 0,
                reportedAt = now,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING
            )
        )
        user?.let { db.userDao().addXp(it.id, 10, now) }
        enqueueDeltaSync(context)
    }

    override suspend fun upvotePrice(priceId: String) {
        db.stationPriceDao().upvote(priceId, System.currentTimeMillis())
        enqueueDeltaSync(context)
    }

    override suspend fun submitVerification(
        stationId: String,
        type: VerificationType,
        gpsLat: Double,
        gpsLng: Double,
        photoLocalPath: String?,
        payloadJson: String
    ): Result<StationVerification> {
        val station = db.stationDao().getById(stationId)
            ?: return Result.failure(IllegalArgumentException("Station not found"))

        val distance = LocationService.distanceMeters(gpsLat, gpsLng, station.lat, station.lng)
        if ((type == VerificationType.COCO_SIGNBOARD || type == VerificationType.COCO_DIVESTED_REPORT) &&
            distance > 150.0
        ) {
            return Result.failure(
                IllegalStateException(
                    "Move within 150m of ${station.name} to submit COCO signboard proof (currently ${distance.toInt()}m away)."
                )
            )
        }

        val now = System.currentTimeMillis()
        val user = db.userDao().getPrimaryUser()
        val userId = user?.id ?: UUID.randomUUID().toString()

        val verification = StationVerification(
            id = UUID.randomUUID().toString(),
            stationId = stationId,
            userId = userId,
            verificationType = type,
            payloadJson = payloadJson,
            photoUrl = photoLocalPath,
            gpsLat = gpsLat,
            gpsLng = gpsLng,
            status = "ACCEPTED",
            createdAt = now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING
        )

        db.stationVerificationDao().upsert(verification.toEntity())

        // Update local COCO lifecycle counters & status
        val accepted = db.stationVerificationDao().getAcceptedForStation(stationId)
        val confirmCount = maxOf(
            station.cocoConfirmations + if (type == VerificationType.COCO_SIGNBOARD) 1 else 0,
            accepted.count { it.verificationType == VerificationType.COCO_SIGNBOARD }
        )
        val disputeCount = maxOf(
            station.cocoDisputes + if (type == VerificationType.COCO_DIVESTED_REPORT) 1 else 0,
            accepted.count { it.verificationType == VerificationType.COCO_DIVESTED_REPORT }
        )

        val nextStatus = when {
            disputeCount >= 3 -> CocoStatus.COCO_DISPUTED
            confirmCount >= 3 && (station.cocoStatus == CocoStatus.COCO_SCRAPED || station.cocoStatus == CocoStatus.COCO_DISPUTED || station.cocoStatus == CocoStatus.DEALER) -> CocoStatus.COCO_VERIFIED
            else -> station.cocoStatus
        }

        if (type == VerificationType.COCO_SIGNBOARD || type == VerificationType.COCO_DIVESTED_REPORT) {
            db.stationDao().updateCocoLifecycle(
                stationId = stationId,
                status = nextStatus,
                confirmations = confirmCount,
                disputes = disputeCount,
                now = now
            )
        } else if (type == VerificationType.SHORT_FUEL_REPORT) {
            db.stationDao().incrementScamAlert(stationId, now)
        }

        user?.let {
            val xp = when (type) {
                VerificationType.COCO_SIGNBOARD -> 50
                VerificationType.COCO_DIVESTED_REPORT -> 40
                VerificationType.DENSITY_CHECK -> 25
                VerificationType.SHORT_FUEL_REPORT -> 20
                VerificationType.AMENITY_UPDATE -> 15
            }
            db.userDao().addXp(it.id, xp, now)
        }

        enqueueDeltaSync(context)
        return Result.success(verification)
    }

    override suspend fun updateAmenities(stationId: String, amenities: StationAmenities) {
        db.stationDao().updateAmenities(stationId, amenities.toJson(), System.currentTimeMillis())
        enqueueDeltaSync(context)
    }

    override suspend fun recalculateStationFqi(stationId: String) {
        val eligible = db.refuelLogDao().getEligibleForStation(stationId)
        if (eligible.isEmpty()) return
        val user = db.userDao().getPrimaryUser()
        val trust = user?.trustScore ?: 1.0
        val now = System.currentTimeMillis()
        val vehicleLogsCount = eligible.size

        val samples = eligible.mapNotNull { log ->
            val mileage = log.calculatedMileage ?: return@mapNotNull null
            val delta = log.baselineDeltaPct ?: return@mapNotNull null
            // Reconstruct baseline from mileage & deltaPct: delta = (M - B)/B * 100 => B = M / (1 + delta/100)
            val denom = 1.0 + (delta / 100.0)
            if (denom <= 0.1) return@mapNotNull null
            val baseline = mileage / denom
            val ageDays = ((now - log.loggedAt).coerceAtLeast(0L)) / 86_400_000.0
            FqiEngine.FqiSample(
                mileageKmpl = mileage,
                vehicleBaselineKmpl = baseline,
                ocrVerified = log.ocrVerified,
                gpsVerified = log.gpsVerified,
                contributorTrustScore = trust,
                ageDays = ageDays,
                vehicleHistoricalCount = vehicleLogsCount.coerceAtLeast(3)
            )
        }
        if (samples.isEmpty()) return
        val result = fqiEngine.calculateStationFqi(samples)
        db.stationDao().updateFqiMetrics(
            stationId = stationId,
            score = result.score,
            deltaPct = result.shrunkDeltaPct,
            sampleCount = result.sampleCount,
            confidence = result.confidence,
            now = now
        )
    }

    override suspend fun addStationAtLocation(
        name: String,
        brand: com.truetank.app.domain.model.FuelBrand,
        fuelGrades: List<String>,
        lat: Double,
        lng: Double
    ): Station {
        val now = System.currentTimeMillis()
        val cocoStatus = when (brand) {
            com.truetank.app.domain.model.FuelBrand.SHELL,
            com.truetank.app.domain.model.FuelBrand.JIO_BP,
            com.truetank.app.domain.model.FuelBrand.NAYARA -> CocoStatus.PRIVATE
            else -> CocoStatus.DEALER
        }
        val station = Station(
            id = "user-${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            brand = brand,
            cocoStatus = cocoStatus,
            address = "GPS Pinned (${"%.4f".format(lat)}, ${"%.4f".format(lng)})",
            city = "Nearby",
            lat = lat,
            lng = lng,
            fuelGrades = fuelGrades.ifEmpty { listOf("PETROL", "DIESEL") },
            updatedAt = now,
            syncStatus = SyncStatus.PENDING
        )
        db.stationDao().upsert(station.toEntity())
        db.userDao().getPrimaryUser()?.let { db.userDao().addXp(it.id, 15, now) }
        enqueueDeltaSync(context)
        return station
    }

    override suspend fun discoverNearbyStations(lat: Double, lng: Double, force: Boolean): Int {
        val existing = db.stationDao().getAll()
        val nearbyCount = existing.count {
            LocationService.distanceMeters(lat, lng, it.lat, it.lng) <= 5_000.0
        }
        if (!force && nearbyCount >= 30) return 0

        val candidates = coroutineScope {
            val localDeferred = async { localIndiaStationIndex.queryNearbyStations(lat, lng, radiusMeters = 22_000.0) }
            val remoteDeferred = async { overpassFetcher.fetchNearbyStations(lat, lng) }
            // Official OMC outlets take priority over generic OSM pins when deduplicating
            localDeferred.await() + remoteDeferred.await()
        }
        if (candidates.isEmpty()) return 0

        val accepted = mutableListOf<Station>()
        val existingIds = existing.map { it.id }.toMutableSet()

        for (candidate in candidates) {
            if (!existingIds.add(candidate.id)) continue
            val dupInDb = existing.any { ex ->
                val d = LocationService.distanceMeters(candidate.lat, candidate.lng, ex.lat, ex.lng)
                d < 28.0 || ((candidate.brand == ex.brand || candidate.brand == com.truetank.app.domain.model.FuelBrand.OTHER || ex.brand == com.truetank.app.domain.model.FuelBrand.OTHER) && d < 75.0)
            }
            if (dupInDb) continue
            val dupInBatch = accepted.any { ex ->
                val d = LocationService.distanceMeters(candidate.lat, candidate.lng, ex.lat, ex.lng)
                d < 28.0 || ((candidate.brand == ex.brand || candidate.brand == com.truetank.app.domain.model.FuelBrand.OTHER || ex.brand == com.truetank.app.domain.model.FuelBrand.OTHER) && d < 75.0)
            }
            if (dupInBatch) continue
            accepted += candidate
        }

        if (accepted.isNotEmpty()) {
            db.stationDao().upsertAll(accepted.map { it.toEntity() })
        }
        return accepted.size
    }
}

@Singleton
class RefuelRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: TrueTankDatabase,
    private val mileageEngine: MileageEngine,
    private val stationRepository: StationRepository
) : RefuelRepository {

    override fun observeActiveLogs(): Flow<List<RefuelLog>> =
        db.refuelLogDao().observeActiveLogs().map { list -> list.map { it.toDomain() } }

    override fun observeLogsForVehicle(vehicleId: String): Flow<List<RefuelLog>> =
        db.refuelLogDao().observeLogsForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

    override fun observeDeletedLogs(): Flow<List<RefuelLog>> =
        db.refuelLogDao().observeDeletedLogs().map { list -> list.map { it.toDomain() } }

    override fun observePendingSyncCount(): Flow<Int> =
        db.refuelLogDao().observePendingCount()

    override suspend fun saveRefuelLog(log: RefuelLog): RefuelLog {
        val now = System.currentTimeMillis()
        val user = db.userDao().getPrimaryUser()
        val resolvedLog = log.copy(
            userId = log.userId.ifBlank { user?.id ?: UUID.randomUUID().toString() },
            updatedAt = now,
            syncStatus = SyncStatus.PENDING
        )
        db.refuelLogDao().upsert(resolvedLog.toEntity())
        val saved = recomputeAndPersistVehicleChain(resolvedLog.vehicleId, resolvedLog.id)
        user?.let {
            val xp = if (resolvedLog.ocrVerified && resolvedLog.gpsVerified) 30 else 15
            db.userDao().addXp(it.id, xp, now)
        }
        saved?.previousStationId?.let { prevId ->
            if (saved.eligibleForFqi) {
                stationRepository.recalculateStationFqi(prevId)
            }
        }
        enqueueDeltaSync(context)
        return saved ?: resolvedLog
    }

    override suspend fun importLogs(vehicleId: String, logs: List<RefuelLog>) {
        if (logs.isEmpty()) return
        db.refuelLogDao().upsertAll(logs.map { it.toEntity() })
        recomputeAndPersistVehicleChain(vehicleId, null)
        enqueueDeltaSync(context)
    }

    override suspend fun softDeleteLog(logId: String) {
        val now = System.currentTimeMillis()
        db.refuelLogDao().softDelete(logId, now)
        db.vehicleDao().getActiveVehicles().forEach { v ->
            recomputeAndPersistVehicleChain(v.id, null)
        }
        enqueueDeltaSync(context)
    }

    override suspend fun restoreLog(logId: String) {
        val now = System.currentTimeMillis()
        db.refuelLogDao().restore(logId, now)
        db.vehicleDao().getActiveVehicles().forEach { v ->
            recomputeAndPersistVehicleChain(v.id, null)
        }
        enqueueDeltaSync(context)
    }

    private suspend fun recomputeAndPersistVehicleChain(vehicleId: String, targetLogId: String?): RefuelLog? {
        val vehicle = db.vehicleDao().getById(vehicleId)?.toDomain() ?: return null
        val allLogs = db.refuelLogDao().getAllForVehicle(vehicleId).map { it.toDomain() }
        val recomputed = mileageEngine.recomputeVehicleLogs(allLogs, vehicle)
        db.refuelLogDao().upsertAll(recomputed.map { it.toEntity() })
        return targetLogId?.let { id -> recomputed.firstOrNull { it.id == id } }
    }
}

@Singleton
class VehicleRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: TrueTankDatabase
) : VehicleRepository {
    override fun observeActiveVehicles(): Flow<List<Vehicle>> =
        db.vehicleDao().observeActiveVehicles().map { list -> list.map { it.toDomain() } }

    override fun observeDeletedVehicles(): Flow<List<Vehicle>> =
        db.vehicleDao().observeDeletedVehicles().map { list -> list.map { it.toDomain() } }

    override suspend fun saveVehicle(vehicle: Vehicle) {
        val now = System.currentTimeMillis()
        val user = db.userDao().getPrimaryUser()
        val resolved = vehicle.copy(
            userId = vehicle.userId.ifBlank { user?.id ?: UUID.randomUUID().toString() },
            updatedAt = now,
            syncStatus = SyncStatus.PENDING
        )
        db.vehicleDao().upsert(resolved.toEntity())
        if (resolved.isPrimary) {
            db.vehicleDao().setPrimary(resolved.id, now)
        }
        enqueueDeltaSync(context)
    }

    override suspend fun setPrimaryVehicle(vehicleId: String) {
        db.vehicleDao().setPrimary(vehicleId, System.currentTimeMillis())
        enqueueDeltaSync(context)
    }

    override suspend fun softDeleteVehicle(vehicleId: String) {
        db.vehicleDao().softDelete(vehicleId, System.currentTimeMillis())
        enqueueDeltaSync(context)
    }

    override suspend fun restoreVehicle(vehicleId: String) {
        db.vehicleDao().restore(vehicleId, System.currentTimeMillis())
        enqueueDeltaSync(context)
    }
}

@Singleton
class MaintenanceRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: TrueTankDatabase
) : MaintenanceRepository {
    override fun observeAllExpenses(): Flow<List<MaintenanceExpense>> =
        db.maintenanceExpenseDao().observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeExpensesForVehicle(vehicleId: String): Flow<List<MaintenanceExpense>> =
        db.maintenanceExpenseDao().observeForVehicle(vehicleId).map { list -> list.map { it.toDomain() } }

    override suspend fun saveExpense(expense: MaintenanceExpense) {
        val now = System.currentTimeMillis()
        val user = db.userDao().getPrimaryUser()
        val resolved = expense.copy(
            userId = expense.userId.ifBlank { user?.id ?: UUID.randomUUID().toString() },
            updatedAt = now,
            syncStatus = SyncStatus.PENDING
        )
        db.maintenanceExpenseDao().upsert(resolved.toEntity())
        enqueueDeltaSync(context)
    }

    override suspend fun deleteExpense(expenseId: String) {
        db.maintenanceExpenseDao().deleteById(expenseId)
    }
}

@Singleton
class CommunityRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: TrueTankDatabase
) : CommunityRepository {
    override fun observeUserProfile(): Flow<UserProfile?> =
        db.userDao().observePrimaryUser().map { it?.toDomain() }

    override fun observeRecentVerifications(): Flow<List<StationVerification>> =
        db.stationVerificationDao().observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun awardXp(points: Int) {
        val user = db.userDao().getPrimaryUser() ?: return
        val now = System.currentTimeMillis()
        val newXp = user.xpPoints + points
        val newTier = UserTier.fromXp(newXp)
        db.userDao().upsert(
            user.copy(
                xpPoints = newXp,
                tier = newTier,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING
            )
        )
        enqueueDeltaSync(context)
    }

    override suspend fun updateDisplayName(name: String) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        val user = db.userDao().getPrimaryUser() ?: return
        db.userDao().upsert(
            user.copy(
                displayName = cleaned,
                updatedAt = System.currentTimeMillis(),
                syncStatus = SyncStatus.PENDING
            )
        )
        enqueueDeltaSync(context)
    }

    override suspend fun rebindLocalUserId(authUserId: String) {
        val current = db.userDao().getPrimaryUser() ?: return
        db.userDao().rebindLocalUserId(current.id, authUserId)
        enqueueDeltaSync(context)
    }

    override suspend fun triggerImmediateSync() {
        enqueueDeltaSync(context)
    }
}


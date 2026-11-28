package com.truetank.app.domain.repository

import com.truetank.app.domain.model.MaintenanceExpense
import com.truetank.app.domain.model.RefuelLog
import com.truetank.app.domain.model.Station
import com.truetank.app.domain.model.StationAmenities
import com.truetank.app.domain.model.StationPrice
import com.truetank.app.domain.model.StationVerification
import com.truetank.app.domain.model.UserProfile
import com.truetank.app.domain.model.Vehicle
import com.truetank.app.domain.model.VerificationType
import kotlinx.coroutines.flow.Flow

interface StationRepository {
    fun observeAllStations(): Flow<List<Station>>
    fun observeStation(stationId: String): Flow<Station?>
    fun observeAllLatestPrices(): Flow<Map<String, List<StationPrice>>>
    fun observePricesForStation(stationId: String): Flow<List<StationPrice>>
    fun observeVerificationsForStation(stationId: String): Flow<List<StationVerification>>

    suspend fun reportFuelPrice(stationId: String, fuelGrade: String, pricePerUnit: Double)
    suspend fun upvotePrice(priceId: String)
    suspend fun submitVerification(
        stationId: String,
        type: VerificationType,
        gpsLat: Double,
        gpsLng: Double,
        photoLocalPath: String? = null,
        payloadJson: String = "{}"
    ): Result<StationVerification>
    suspend fun updateAmenities(stationId: String, amenities: StationAmenities)
    suspend fun recalculateStationFqi(stationId: String)
    suspend fun addStationAtLocation(
        name: String,
        brand: com.truetank.app.domain.model.FuelBrand,
        fuelGrades: List<String>,
        lat: Double,
        lng: Double
    ): Station
    suspend fun discoverNearbyStations(lat: Double, lng: Double, force: Boolean = false): Int
}

interface RefuelRepository {
    fun observeActiveLogs(): Flow<List<RefuelLog>>
    fun observeLogsForVehicle(vehicleId: String): Flow<List<RefuelLog>>
    fun observeDeletedLogs(): Flow<List<RefuelLog>>
    fun observePendingSyncCount(): Flow<Int>

    suspend fun saveRefuelLog(log: RefuelLog): RefuelLog
    suspend fun importLogs(vehicleId: String, logs: List<RefuelLog>)
    suspend fun softDeleteLog(logId: String)
    suspend fun restoreLog(logId: String)
}

interface VehicleRepository {
    fun observeActiveVehicles(): Flow<List<Vehicle>>
    fun observeDeletedVehicles(): Flow<List<Vehicle>>

    suspend fun saveVehicle(vehicle: Vehicle)
    suspend fun setPrimaryVehicle(vehicleId: String)
    suspend fun softDeleteVehicle(vehicleId: String)
    suspend fun restoreVehicle(vehicleId: String)
}

interface MaintenanceRepository {
    fun observeAllExpenses(): Flow<List<MaintenanceExpense>>
    fun observeExpensesForVehicle(vehicleId: String): Flow<List<MaintenanceExpense>>

    suspend fun saveExpense(expense: MaintenanceExpense)
    suspend fun deleteExpense(expenseId: String)
}

interface CommunityRepository {
    fun observeUserProfile(): Flow<UserProfile?>
    fun observeRecentVerifications(): Flow<List<StationVerification>>

    suspend fun awardXp(points: Int)
    suspend fun updateDisplayName(name: String)
    suspend fun rebindLocalUserId(authUserId: String)
    suspend fun triggerImmediateSync()
}


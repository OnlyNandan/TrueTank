package com.truetank.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.truetank.app.data.local.entity.MaintenanceExpenseEntity
import com.truetank.app.data.local.entity.RefuelLogEntity
import com.truetank.app.data.local.entity.StationEntity
import com.truetank.app.data.local.entity.StationPriceEntity
import com.truetank.app.data.local.entity.StationVerificationEntity
import com.truetank.app.data.local.entity.UserEntity
import com.truetank.app.data.local.entity.VehicleEntity
import com.truetank.app.domain.model.CocoStatus
import com.truetank.app.domain.model.FqiConfidence
import com.truetank.app.domain.model.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users LIMIT 1")
    fun observePrimaryUser(): Flow<UserEntity?>

    @Query("SELECT * FROM users LIMIT 1")
    suspend fun getPrimaryUser(): UserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(user: UserEntity)

    @Query("UPDATE users SET xp_points = xp_points + :delta, updated_at = :now, sync_status = 'PENDING' WHERE id = :userId")
    suspend fun addXp(userId: String, delta: Int, now: Long)

    @Query("UPDATE users SET sync_status = :status WHERE id = :userId")
    suspend fun updateSyncStatus(userId: String, status: SyncStatus)

    @Query("UPDATE users SET id = :newAuthUserId, updated_at = :now, sync_status = 'PENDING' WHERE id = :oldUserId")
    suspend fun rebindUserPrimaryKey(oldUserId: String, newAuthUserId: String, now: Long)

    @Query("UPDATE vehicles SET user_id = :newAuthUserId, updated_at = :now, sync_status = 'PENDING' WHERE user_id = :oldUserId")
    suspend fun rebindVehicleOwners(oldUserId: String, newAuthUserId: String, now: Long)

    @Query("UPDATE refuel_logs SET user_id = :newAuthUserId, updated_at = :now, sync_status = 'PENDING' WHERE user_id = :oldUserId")
    suspend fun rebindRefuelLogOwners(oldUserId: String, newAuthUserId: String, now: Long)

    @Query("UPDATE maintenance_expenses SET user_id = :newAuthUserId, updated_at = :now, sync_status = 'PENDING' WHERE user_id = :oldUserId")
    suspend fun rebindMaintenanceOwners(oldUserId: String, newAuthUserId: String, now: Long)

    @Query("UPDATE station_prices SET reported_by = :newAuthUserId, updated_at = :now, sync_status = 'PENDING' WHERE reported_by = :oldUserId")
    suspend fun rebindPriceReporters(oldUserId: String, newAuthUserId: String, now: Long)

    @Query("UPDATE station_verifications SET user_id = :newAuthUserId, updated_at = :now, sync_status = 'PENDING' WHERE user_id = :oldUserId")
    suspend fun rebindVerificationOwners(oldUserId: String, newAuthUserId: String, now: Long)

    /**
     * Amendment 2: Atomic Room transaction executed on first Supabase sign-in so offline
     * user history passes strict `auth.uid() = user_id` RLS on sync.
     */
    @Transaction
    suspend fun rebindLocalUserId(oldUserId: String, newAuthUserId: String, now: Long = System.currentTimeMillis()) {
        if (oldUserId == newAuthUserId) return
        rebindUserPrimaryKey(oldUserId, newAuthUserId, now)
        rebindVehicleOwners(oldUserId, newAuthUserId, now)
        rebindRefuelLogOwners(oldUserId, newAuthUserId, now)
        rebindMaintenanceOwners(oldUserId, newAuthUserId, now)
        rebindPriceReporters(oldUserId, newAuthUserId, now)
        rebindVerificationOwners(oldUserId, newAuthUserId, now)
    }
}

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles WHERE is_deleted = 0 ORDER BY is_primary DESC, name ASC")
    fun observeActiveVehicles(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles WHERE is_deleted = 1 ORDER BY deleted_at DESC")
    fun observeDeletedVehicles(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles WHERE is_deleted = 0")
    suspend fun getActiveVehicles(): List<VehicleEntity>

    @Query("SELECT * FROM vehicles WHERE id = :id")
    suspend fun getById(id: String): VehicleEntity?

    @Query("SELECT * FROM vehicles WHERE sync_status != 'SYNCED'")
    suspend fun getUnsynced(): List<VehicleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(vehicle: VehicleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(vehicles: List<VehicleEntity>)

    @Query("UPDATE vehicles SET is_primary = (id = :vehicleId), updated_at = :now, sync_status = 'PENDING' WHERE is_deleted = 0")
    suspend fun setPrimary(vehicleId: String, now: Long)

    @Query("UPDATE vehicles SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING' WHERE id = :vehicleId")
    suspend fun softDelete(vehicleId: String, now: Long)

    @Query("UPDATE vehicles SET is_deleted = 0, deleted_at = NULL, updated_at = :now, sync_status = 'PENDING' WHERE id = :vehicleId")
    suspend fun restore(vehicleId: String, now: Long)

    @Query("DELETE FROM vehicles WHERE is_deleted = 1 AND deleted_at < :cutoffMillis")
    suspend fun purgeDeletedBefore(cutoffMillis: Long)

    @Query("UPDATE vehicles SET sync_status = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: String, status: SyncStatus)
}

@Dao
interface StationDao {
    @Query("SELECT * FROM stations ORDER BY fqi_score DESC, name ASC")
    fun observeAllStations(): Flow<List<StationEntity>>

    @Query("SELECT * FROM stations WHERE id = :stationId")
    fun observeStation(stationId: String): Flow<StationEntity?>

    @Query("SELECT * FROM stations WHERE id = :stationId")
    suspend fun getById(stationId: String): StationEntity?

    @Query("SELECT * FROM stations")
    suspend fun getAll(): List<StationEntity>

    @Query("SELECT COUNT(*) FROM stations")
    suspend fun count(): Int

    @Query("SELECT * FROM stations WHERE sync_status != 'SYNCED'")
    suspend fun getUnsynced(): List<StationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(station: StationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(stations: List<StationEntity>)

    @Query(
        "UPDATE stations SET fqi_score = :score, fqi_delta_pct = :deltaPct, fqi_sample_count = :sampleCount, fqi_confidence = :confidence, updated_at = :now WHERE id = :stationId"
    )
    suspend fun updateFqiMetrics(
        stationId: String,
        score: Int,
        deltaPct: Double,
        sampleCount: Int,
        confidence: FqiConfidence,
        now: Long
    )

    @Query(
        "UPDATE stations SET coco_status = :status, coco_confirmations = :confirmations, coco_disputes = :disputes, last_verified_at = :now, updated_at = :now, sync_status = 'PENDING' WHERE id = :stationId"
    )
    suspend fun updateCocoLifecycle(
        stationId: String,
        status: CocoStatus,
        confirmations: Int,
        disputes: Int,
        now: Long
    )

    @Query("UPDATE stations SET amenities_json = :amenitiesJson, updated_at = :now, sync_status = 'PENDING' WHERE id = :stationId")
    suspend fun updateAmenities(stationId: String, amenitiesJson: String, now: Long)

    @Query("UPDATE stations SET scam_alert_count = scam_alert_count + 1, updated_at = :now, sync_status = 'PENDING' WHERE id = :stationId")
    suspend fun incrementScamAlert(stationId: String, now: Long)

    @Query("UPDATE stations SET sync_status = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: String, status: SyncStatus)
}

@Dao
interface StationPriceDao {
    @Query("SELECT * FROM station_prices ORDER BY reported_at DESC")
    fun observeAllPrices(): Flow<List<StationPriceEntity>>

    @Query("SELECT * FROM station_prices WHERE station_id = :stationId ORDER BY reported_at DESC")
    fun observePricesForStation(stationId: String): Flow<List<StationPriceEntity>>

    @Query("SELECT * FROM station_prices WHERE sync_status != 'SYNCED'")
    suspend fun getUnsynced(): List<StationPriceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(price: StationPriceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(prices: List<StationPriceEntity>)

    @Query("UPDATE station_prices SET upvotes = upvotes + 1, updated_at = :now, sync_status = 'PENDING' WHERE id = :priceId")
    suspend fun upvote(priceId: String, now: Long)

    @Query("UPDATE station_prices SET sync_status = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: String, status: SyncStatus)
}

@Dao
interface RefuelLogDao {
    @Query("SELECT * FROM refuel_logs WHERE is_deleted = 0 ORDER BY logged_at DESC")
    fun observeActiveLogs(): Flow<List<RefuelLogEntity>>

    @Query("SELECT * FROM refuel_logs WHERE vehicle_id = :vehicleId AND is_deleted = 0 ORDER BY logged_at DESC")
    fun observeLogsForVehicle(vehicleId: String): Flow<List<RefuelLogEntity>>

    @Query("SELECT * FROM refuel_logs WHERE is_deleted = 1 ORDER BY deleted_at DESC")
    fun observeDeletedLogs(): Flow<List<RefuelLogEntity>>

    @Query("SELECT * FROM refuel_logs WHERE vehicle_id = :vehicleId")
    suspend fun getAllForVehicle(vehicleId: String): List<RefuelLogEntity>

    @Query("SELECT * FROM refuel_logs WHERE previous_station_id = :stationId AND eligible_for_fqi = 1 AND is_deleted = 0 ORDER BY logged_at DESC")
    suspend fun getEligibleForStation(stationId: String): List<RefuelLogEntity>

    @Query("SELECT * FROM refuel_logs WHERE sync_status != 'SYNCED'")
    suspend fun getUnsynced(): List<RefuelLogEntity>

    @Query("SELECT COUNT(*) FROM refuel_logs WHERE sync_status != 'SYNCED'")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: RefuelLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(logs: List<RefuelLogEntity>)

    @Query("UPDATE refuel_logs SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING' WHERE id = :logId")
    suspend fun softDelete(logId: String, now: Long)

    @Query("UPDATE refuel_logs SET is_deleted = 0, deleted_at = NULL, updated_at = :now, sync_status = 'PENDING' WHERE id = :logId")
    suspend fun restore(logId: String, now: Long)

    @Query("DELETE FROM refuel_logs WHERE is_deleted = 1 AND deleted_at < :cutoffMillis")
    suspend fun purgeDeletedBefore(cutoffMillis: Long)

    @Query("UPDATE refuel_logs SET sync_status = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: String, status: SyncStatus)
}

@Dao
interface StationVerificationDao {
    @Query("SELECT * FROM station_verifications WHERE station_id = :stationId ORDER BY created_at DESC")
    fun observeForStation(stationId: String): Flow<List<StationVerificationEntity>>

    @Query("SELECT * FROM station_verifications ORDER BY created_at DESC")
    fun observeAll(): Flow<List<StationVerificationEntity>>

    @Query("SELECT * FROM station_verifications WHERE station_id = :stationId AND status = 'ACCEPTED'")
    suspend fun getAcceptedForStation(stationId: String): List<StationVerificationEntity>

    @Query("SELECT * FROM station_verifications WHERE sync_status != 'SYNCED'")
    suspend fun getUnsynced(): List<StationVerificationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(verification: StationVerificationEntity)

    @Query("UPDATE station_verifications SET sync_status = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: String, status: SyncStatus)
}

@Dao
interface MaintenanceExpenseDao {
    @Query("SELECT * FROM maintenance_expenses ORDER BY expense_date DESC")
    fun observeAll(): Flow<List<MaintenanceExpenseEntity>>

    @Query("SELECT * FROM maintenance_expenses WHERE vehicle_id = :vehicleId ORDER BY expense_date DESC")
    fun observeForVehicle(vehicleId: String): Flow<List<MaintenanceExpenseEntity>>

    @Query("SELECT * FROM maintenance_expenses WHERE next_due_date IS NOT NULL ORDER BY next_due_date ASC")
    suspend fun getWithDueDates(): List<MaintenanceExpenseEntity>

    @Query("SELECT * FROM maintenance_expenses WHERE sync_status != 'SYNCED'")
    suspend fun getUnsynced(): List<MaintenanceExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(expense: MaintenanceExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(expenses: List<MaintenanceExpenseEntity>)

    @Query("DELETE FROM maintenance_expenses WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE maintenance_expenses SET sync_status = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: String, status: SyncStatus)
}


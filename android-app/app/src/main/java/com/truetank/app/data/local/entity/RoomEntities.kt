package com.truetank.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.truetank.app.domain.model.CocoCategory
import com.truetank.app.domain.model.CocoStatus
import com.truetank.app.domain.model.DrivingMode
import com.truetank.app.domain.model.FillType
import com.truetank.app.domain.model.FqiConfidence
import com.truetank.app.domain.model.FuelBrand
import com.truetank.app.domain.model.MaintenanceCategory
import com.truetank.app.domain.model.SyncStatus
import com.truetank.app.domain.model.UserTier
import com.truetank.app.domain.model.VehicleStylePreset
import com.truetank.app.domain.model.VehicleType
import com.truetank.app.domain.model.VerificationType

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "xp_points") val xpPoints: Int,
    @ColumnInfo(name = "trust_score") val trustScore: Double,
    val tier: UserTier,
    @ColumnInfo(name = "badges_json") val badgesJson: String,
    val currency: String,
    @ColumnInfo(name = "distance_unit") val distanceUnit: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus
)

@Entity(tableName = "vehicles")
data class VehicleEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "user_id") val userId: String,
    val name: String,
    val make: String,
    val model: String,
    val year: Int,
    @ColumnInfo(name = "vehicle_type") val vehicleType: VehicleType,
    @ColumnInfo(name = "fuel_types_csv") val fuelTypesCsv: String,
    @ColumnInfo(name = "tank_capacity_liters") val tankCapacityLiters: Double,
    @ColumnInfo(name = "baseline_city_kmpl") val baselineCityKmpl: Double?,
    @ColumnInfo(name = "baseline_highway_kmpl") val baselineHighwayKmpl: Double?,
    @ColumnInfo(name = "baseline_mixed_kmpl") val baselineMixedKmpl: Double?,
    @ColumnInfo(name = "is_primary") val isPrimary: Boolean,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus,
    @ColumnInfo(name = "style_preset") val stylePreset: VehicleStylePreset = VehicleStylePreset.CAR_HATCH,
    @ColumnInfo(name = "paint_color_hex") val paintColorHex: Long = 0xFF10B981L
)

@Entity(tableName = "stations")
data class StationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val brand: FuelBrand,
    @ColumnInfo(name = "coco_status") val cocoStatus: CocoStatus,
    @ColumnInfo(name = "coco_category") val cocoCategory: CocoCategory,
    @ColumnInfo(name = "coco_source_url") val cocoSourceUrl: String?,
    @ColumnInfo(name = "coco_scraped_at") val cocoScrapedAt: Long?,
    @ColumnInfo(name = "coco_confirmations") val cocoConfirmations: Int,
    @ColumnInfo(name = "coco_disputes") val cocoDisputes: Int,
    val address: String,
    val city: String,
    @ColumnInfo(name = "highway_code") val highwayCode: String?,
    val lat: Double,
    val lng: Double,
    @ColumnInfo(name = "fuel_grades_csv") val fuelGradesCsv: String,
    @ColumnInfo(name = "amenities_json") val amenitiesJson: String,
    @ColumnInfo(name = "fqi_score") val fqiScore: Int,
    @ColumnInfo(name = "fqi_delta_pct") val fqiDeltaPct: Double,
    @ColumnInfo(name = "fqi_sample_count") val fqiSampleCount: Int,
    @ColumnInfo(name = "fqi_confidence") val fqiConfidence: FqiConfidence,
    @ColumnInfo(name = "scam_alert_count") val scamAlertCount: Int,
    @ColumnInfo(name = "last_verified_at") val lastVerifiedAt: Long?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus
)

@Entity(tableName = "station_prices")
data class StationPriceEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "station_id") val stationId: String,
    @ColumnInfo(name = "fuel_grade") val fuelGrade: String,
    @ColumnInfo(name = "price_per_unit") val pricePerUnit: Double,
    @ColumnInfo(name = "reported_by") val reportedBy: String?,
    val upvotes: Int,
    val downvotes: Int,
    @ColumnInfo(name = "reported_at") val reportedAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus
)

@Entity(tableName = "refuel_logs")
data class RefuelLogEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "user_id") val userId: String,
    @ColumnInfo(name = "vehicle_id") val vehicleId: String,
    @ColumnInfo(name = "station_id") val stationId: String?,
    @ColumnInfo(name = "previous_station_id") val previousStationId: String?,
    val odometer: Double,
    @ColumnInfo(name = "distance_driven") val distanceDriven: Double?,
    @ColumnInfo(name = "volume_liters") val volumeLiters: Double,
    @ColumnInfo(name = "price_per_liter") val pricePerLiter: Double,
    @ColumnInfo(name = "total_cost") val totalCost: Double,
    @ColumnInfo(name = "fuel_grade") val fuelGrade: String,
    @ColumnInfo(name = "fill_type") val fillType: FillType,
    @ColumnInfo(name = "missed_previous") val missedPrevious: Boolean,
    @ColumnInfo(name = "driving_mode") val drivingMode: DrivingMode,
    @ColumnInfo(name = "dispenser_density") val dispenserDensity: Double?,
    @ColumnInfo(name = "calculated_mileage") val calculatedMileage: Double?,
    @ColumnInfo(name = "baseline_delta_pct") val baselineDeltaPct: Double?,
    @ColumnInfo(name = "eligible_for_fqi") val eligibleForFqi: Boolean,
    @ColumnInfo(name = "ocr_verified") val ocrVerified: Boolean,
    @ColumnInfo(name = "gps_verified") val gpsVerified: Boolean,
    @ColumnInfo(name = "local_image_uri") val localImageUri: String?,
    val notes: String?,
    @ColumnInfo(name = "logged_at") val loggedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus,
    @ColumnInfo(name = "style_preset") val stylePreset: VehicleStylePreset = VehicleStylePreset.CAR_HATCH,
    @ColumnInfo(name = "paint_color_hex") val paintColorHex: Long = 0xFF10B981L
)

@Entity(tableName = "station_verifications")
data class StationVerificationEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "station_id") val stationId: String,
    @ColumnInfo(name = "user_id") val userId: String,
    @ColumnInfo(name = "verification_type") val verificationType: VerificationType,
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    @ColumnInfo(name = "photo_url") val photoUrl: String?,
    @ColumnInfo(name = "gps_lat") val gpsLat: Double,
    @ColumnInfo(name = "gps_lng") val gpsLng: Double,
    val status: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus
)

@Entity(tableName = "maintenance_expenses")
data class MaintenanceExpenseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "vehicle_id") val vehicleId: String,
    @ColumnInfo(name = "user_id") val userId: String,
    val category: MaintenanceCategory,
    val cost: Double,
    val odometer: Double?,
    @ColumnInfo(name = "next_due_date") val nextDueDate: Long?,
    @ColumnInfo(name = "next_due_odometer") val nextDueOdometer: Double?,
    val notes: String?,
    @ColumnInfo(name = "expense_date") val expenseDate: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus
)


package com.truetank.app.data.remote.dto

import com.google.gson.annotations.SerializedName

data class UserRemoteDto(
    val id: String,
    @SerializedName("display_name") val displayName: String,
    @SerializedName("xp_points") val xpPoints: Int,
    @SerializedName("trust_score") val trustScore: Double,
    val tier: String,
    val currency: String,
    @SerializedName("distance_unit") val distanceUnit: String,
    @SerializedName("updated_at") val updatedAtIso: String
)

data class VehicleRemoteDto(
    val id: String,
    @SerializedName("user_id") val userId: String,
    val name: String,
    val make: String,
    val model: String,
    val year: Int,
    @SerializedName("vehicle_type") val vehicleType: String,
    @SerializedName("fuel_types_csv") val fuelTypesCsv: String,
    @SerializedName("tank_capacity_liters") val tankCapacityLiters: Double,
    @SerializedName("baseline_city_kmpl") val baselineCityKmpl: Double?,
    @SerializedName("baseline_highway_kmpl") val baselineHighwayKmpl: Double?,
    @SerializedName("baseline_mixed_kmpl") val baselineMixedKmpl: Double?,
    @SerializedName("is_primary") val isPrimary: Boolean,
    @SerializedName("is_deleted") val isDeleted: Boolean,
    @SerializedName("updated_at") val updatedAtIso: String
)

/**
 * Remote DTO for refuel_logs. Notice local_image_uri is intentionally omitted so thermal
 * receipt images stay strictly on-device, and zero UPI/payment fields exist.
 */
data class RefuelLogRemoteDto(
    val id: String,
    @SerializedName("user_id") val userId: String,
    @SerializedName("vehicle_id") val vehicleId: String,
    @SerializedName("station_id") val stationId: String?,
    @SerializedName("previous_station_id") val previousStationId: String?,
    val odometer: Double,
    @SerializedName("distance_driven") val distanceDriven: Double?,
    @SerializedName("volume_liters") val volumeLiters: Double,
    @SerializedName("price_per_liter") val pricePerLiter: Double,
    @SerializedName("total_cost") val totalCost: Double,
    @SerializedName("fuel_grade") val fuelGrade: String,
    @SerializedName("fill_type") val fillType: String,
    @SerializedName("missed_previous") val missedPrevious: Boolean,
    @SerializedName("driving_mode") val drivingMode: String,
    @SerializedName("dispenser_density") val dispenserDensity: Double?,
    @SerializedName("calculated_mileage") val calculatedMileage: Double?,
    @SerializedName("baseline_delta_pct") val baselineDeltaPct: Double?,
    @SerializedName("eligible_for_fqi") val eligibleForFqi: Boolean,
    @SerializedName("ocr_verified") val ocrVerified: Boolean,
    @SerializedName("gps_verified") val gpsVerified: Boolean,
    val notes: String?,
    @SerializedName("logged_at") val loggedAtIso: String,
    @SerializedName("is_deleted") val isDeleted: Boolean,
    @SerializedName("updated_at") val updatedAtIso: String
)

data class StationPriceRemoteDto(
    val id: String,
    @SerializedName("station_id") val stationId: String,
    @SerializedName("fuel_grade") val fuelGrade: String,
    @SerializedName("price_per_unit") val pricePerUnit: Double,
    @SerializedName("reported_by") val reportedBy: String?,
    val upvotes: Int,
    val downvotes: Int,
    @SerializedName("reported_at") val reportedAtIso: String,
    @SerializedName("updated_at") val updatedAtIso: String
)

data class MaintenanceRemoteDto(
    val id: String,
    @SerializedName("vehicle_id") val vehicleId: String,
    @SerializedName("user_id") val userId: String,
    val category: String,
    val cost: Double,
    val odometer: Double?,
    @SerializedName("next_due_date") val nextDueDateIso: String?,
    @SerializedName("next_due_odometer") val nextDueOdometer: Double?,
    val notes: String?,
    @SerializedName("expense_date") val expenseDateIso: String,
    @SerializedName("updated_at") val updatedAtIso: String
)

data class SubmitVerificationRpcDto(
    @SerializedName("p_verification_id") val verificationId: String,
    @SerializedName("p_station_id") val stationId: String,
    @SerializedName("p_verification_type") val verificationType: String,
    @SerializedName("p_photo_url") val photoUrl: String?,
    @SerializedName("p_gps_lat") val gpsLat: Double,
    @SerializedName("p_gps_lng") val gpsLng: Double,
    @SerializedName("p_payload_json") val payloadJson: Map<String, Any> = emptyMap()
)


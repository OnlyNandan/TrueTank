package com.truetank.app.domain.model

data class UserProfile(
    val id: String,
    val displayName: String,
    val xpPoints: Int = 0,
    val trustScore: Double = 1.0,
    val tier: UserTier = UserTier.ROOKIE,
    val badges: List<String> = emptyList(),
    val currency: String = "INR",
    val distanceUnit: String = "KM",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING
)

enum class VehicleStylePreset(val label: String, val isTwoWheeler: Boolean) {
    ADV_BIKE("ADV / Touring", true),
    CRUISER_BIKE("Cruiser / Classic", true),
    SPORT_BIKE("Street / Sport", true),
    SCOOTER("Scooter", true),
    CAR_HATCH("Hatch / Sedan", false),
    SUV("SUV / Crossover", false);

    companion object {
        fun defaultFor(vehicleType: VehicleType): VehicleStylePreset = when (vehicleType) {
            VehicleType.BIKE -> ADV_BIKE
            VehicleType.SCOOTER -> SCOOTER
            VehicleType.SUV -> SUV
            VehicleType.CAR, VehicleType.CNG, VehicleType.HYBRID -> CAR_HATCH
        }
    }
}

data class Vehicle(
    val id: String,
    val userId: String,
    val name: String,
    val make: String,
    val model: String,
    val year: Int,
    val vehicleType: VehicleType,
    val fuelTypes: List<String>,
    val tankCapacityLiters: Double,
    val baselineCityKmpl: Double? = null,
    val baselineHighwayKmpl: Double? = null,
    val baselineMixedKmpl: Double? = null,
    val isPrimary: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val stylePreset: VehicleStylePreset = VehicleStylePreset.defaultFor(vehicleType),
    val paintColorHex: Long = 0xFF10B981
) {
    fun configuredBaselineFor(mode: DrivingMode): Double? = when (mode) {
        DrivingMode.CITY -> baselineCityKmpl ?: baselineMixedKmpl
        DrivingMode.HIGHWAY -> baselineHighwayKmpl ?: baselineMixedKmpl
        DrivingMode.MIXED -> baselineMixedKmpl ?: baselineCityKmpl ?: baselineHighwayKmpl
    }
}

data class StationAmenities(
    val cleanWashroom: Boolean = false,
    val freeAir: Boolean = true,
    val nitrogen: Boolean = false,
    val open24x7: Boolean = false,
    val drinkingWater: Boolean = false,
    val cafe: Boolean = false,
    val cng: Boolean = false,
    val evFast: Boolean = false
)

data class Station(
    val id: String,
    val name: String,
    val brand: FuelBrand,
    val cocoStatus: CocoStatus,
    val cocoCategory: CocoCategory = CocoCategory.NONE,
    val cocoSourceUrl: String? = null,
    val cocoScrapedAt: Long? = null,
    val cocoConfirmations: Int = 0,
    val cocoDisputes: Int = 0,
    val address: String,
    val city: String,
    val highwayCode: String? = null,
    val lat: Double,
    val lng: Double,
    val fuelGrades: List<String> = listOf("PETROL", "DIESEL"),
    val amenities: StationAmenities = StationAmenities(),
    val fqiScore: Int = 75,
    val fqiDeltaPct: Double = 0.0,
    val fqiSampleCount: Int = 0,
    val fqiConfidence: FqiConfidence = FqiConfidence.LOW,
    val scamAlertCount: Int = 0,
    val lastVerifiedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.SYNCED
)

data class StationPrice(
    val id: String,
    val stationId: String,
    val fuelGrade: String,
    val pricePerUnit: Double,
    val reportedBy: String?,
    val upvotes: Int = 0,
    val downvotes: Int = 0,
    val reportedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING
)

data class RefuelLog(
    val id: String,
    val userId: String,
    val vehicleId: String,
    val stationId: String?,
    val previousStationId: String? = null,
    val odometer: Double,
    val distanceDriven: Double? = null,
    val volumeLiters: Double,
    val pricePerLiter: Double,
    val totalCost: Double,
    val fuelGrade: String,
    val fillType: FillType,
    val missedPrevious: Boolean = false,
    val drivingMode: DrivingMode = DrivingMode.MIXED,
    val dispenserDensity: Double? = null,
    val calculatedMileage: Double? = null,
    val baselineDeltaPct: Double? = null,
    val eligibleForFqi: Boolean = false,
    val ocrVerified: Boolean = false,
    val gpsVerified: Boolean = false,
    val localImageUri: String? = null,
    val notes: String? = null,
    val loggedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING
)

data class StationVerification(
    val id: String,
    val stationId: String,
    val userId: String,
    val verificationType: VerificationType,
    val payloadJson: String = "{}",
    val photoUrl: String? = null,
    val gpsLat: Double,
    val gpsLng: Double,
    val status: String = "ACCEPTED",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING
)

data class MaintenanceExpense(
    val id: String,
    val vehicleId: String,
    val userId: String,
    val category: MaintenanceCategory,
    val cost: Double,
    val odometer: Double? = null,
    val nextDueDate: Long? = null,
    val nextDueOdometer: Double? = null,
    val notes: String? = null,
    val expenseDate: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING
)


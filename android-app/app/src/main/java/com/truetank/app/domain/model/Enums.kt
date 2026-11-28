package com.truetank.app.domain.model

enum class FuelBrand {
    IOCL,
    BPCL,
    HPCL,
    SHELL,
    JIO_BP,
    NAYARA,
    OTHER
}

enum class CocoStatus {
    COCO_VERIFIED,
    COCO_SCRAPED,
    COCO_DISPUTED,
    DEALER,
    PRIVATE;

    val isCoco: Boolean
        get() = this == COCO_VERIFIED || this == COCO_SCRAPED
}

enum class CocoCategory {
    PERMANENT,
    TEMPORARY,
    NONE
}

enum class FillType {
    FULL,
    PARTIAL
}

enum class DrivingMode {
    CITY,
    HIGHWAY,
    MIXED
}

enum class VehicleType {
    CAR,
    BIKE,
    SCOOTER,
    SUV,
    CNG,
    HYBRID
}

enum class FqiConfidence {
    LOW,
    MEDIUM,
    HIGH
}

/**
 * Station verification types. Strictly physical signboard, density, amenity, or short-fuel checks.
 * Zero UPI receipts, payment screenshots, or VPA fields are permitted anywhere in TrueTank.
 */
enum class VerificationType {
    COCO_SIGNBOARD,
    COCO_DIVESTED_REPORT,
    DENSITY_CHECK,
    AMENITY_UPDATE,
    SHORT_FUEL_REPORT
}

enum class MaintenanceCategory {
    SERVICE,
    TYRES,
    INSURANCE,
    PUC,
    FASTAG_TOLL,
    REPAIRS
}

enum class UserTier(val label: String, val minXp: Int) {
    ROOKIE("Rookie", 0),
    ROAD_REGULAR("Road Regular", 250),
    COCO_SCOUT("COCO Scout", 800),
    OCTANE_GUARDIAN("Octane Guardian", 2000);

    companion object {
        fun fromXp(xp: Int): UserTier = entries.lastOrNull { xp >= it.minXp } ?: ROOKIE
    }
}

enum class SyncStatus {
    PENDING,
    SYNCED,
    FAILED
}


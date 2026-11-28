package com.truetank.app.data.local

import androidx.room.TypeConverter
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

class Converters {
    @TypeConverter fun fromFuelBrand(v: FuelBrand): String = v.name
    @TypeConverter fun toFuelBrand(v: String): FuelBrand = runCatching { FuelBrand.valueOf(v) }.getOrDefault(FuelBrand.OTHER)

    @TypeConverter fun fromCocoStatus(v: CocoStatus): String = v.name
    @TypeConverter fun toCocoStatus(v: String): CocoStatus = runCatching { CocoStatus.valueOf(v) }.getOrDefault(CocoStatus.DEALER)

    @TypeConverter fun fromCocoCategory(v: CocoCategory): String = v.name
    @TypeConverter fun toCocoCategory(v: String): CocoCategory = runCatching { CocoCategory.valueOf(v) }.getOrDefault(CocoCategory.NONE)

    @TypeConverter fun fromFillType(v: FillType): String = v.name
    @TypeConverter fun toFillType(v: String): FillType = runCatching { FillType.valueOf(v) }.getOrDefault(FillType.FULL)

    @TypeConverter fun fromDrivingMode(v: DrivingMode): String = v.name
    @TypeConverter fun toDrivingMode(v: String): DrivingMode = runCatching { DrivingMode.valueOf(v) }.getOrDefault(DrivingMode.MIXED)

    @TypeConverter fun fromVehicleType(v: VehicleType): String = v.name
    @TypeConverter fun toVehicleType(v: String): VehicleType = runCatching { VehicleType.valueOf(v) }.getOrDefault(VehicleType.CAR)

    @TypeConverter fun fromVehicleStylePreset(v: VehicleStylePreset): String = v.name
    @TypeConverter fun toVehicleStylePreset(v: String): VehicleStylePreset = runCatching { VehicleStylePreset.valueOf(v) }.getOrDefault(VehicleStylePreset.CAR_HATCH)

    @TypeConverter fun fromFqiConfidence(v: FqiConfidence): String = v.name
    @TypeConverter fun toFqiConfidence(v: String): FqiConfidence = runCatching { FqiConfidence.valueOf(v) }.getOrDefault(FqiConfidence.LOW)

    @TypeConverter fun fromVerificationType(v: VerificationType): String = v.name
    @TypeConverter fun toVerificationType(v: String): VerificationType = VerificationType.valueOf(v)

    @TypeConverter fun fromMaintenanceCategory(v: MaintenanceCategory): String = v.name
    @TypeConverter fun toMaintenanceCategory(v: String): MaintenanceCategory = runCatching { MaintenanceCategory.valueOf(v) }.getOrDefault(MaintenanceCategory.SERVICE)

    @TypeConverter fun fromUserTier(v: UserTier): String = v.name
    @TypeConverter fun toUserTier(v: String): UserTier = runCatching { UserTier.valueOf(v) }.getOrDefault(UserTier.ROOKIE)

    @TypeConverter fun fromSyncStatus(v: SyncStatus): String = v.name
    @TypeConverter fun toSyncStatus(v: String): SyncStatus = runCatching { SyncStatus.valueOf(v) }.getOrDefault(SyncStatus.PENDING)
}


package com.truetank.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.truetank.app.data.local.dao.MaintenanceExpenseDao
import com.truetank.app.data.local.dao.RefuelLogDao
import com.truetank.app.data.local.dao.StationDao
import com.truetank.app.data.local.dao.StationPriceDao
import com.truetank.app.data.local.dao.StationVerificationDao
import com.truetank.app.data.local.dao.UserDao
import com.truetank.app.data.local.dao.VehicleDao
import com.truetank.app.data.local.entity.MaintenanceExpenseEntity
import com.truetank.app.data.local.entity.RefuelLogEntity
import com.truetank.app.data.local.entity.StationEntity
import com.truetank.app.data.local.entity.StationPriceEntity
import com.truetank.app.data.local.entity.StationVerificationEntity
import com.truetank.app.data.local.entity.UserEntity
import com.truetank.app.data.local.entity.VehicleEntity

@Database(
    entities = [
        UserEntity::class,
        VehicleEntity::class,
        StationEntity::class,
        StationPriceEntity::class,
        RefuelLogEntity::class,
        StationVerificationEntity::class,
        MaintenanceExpenseEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class TrueTankDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun vehicleDao(): VehicleDao
    abstract fun stationDao(): StationDao
    abstract fun stationPriceDao(): StationPriceDao
    abstract fun refuelLogDao(): RefuelLogDao
    abstract fun stationVerificationDao(): StationVerificationDao
    abstract fun maintenanceExpenseDao(): MaintenanceExpenseDao
}


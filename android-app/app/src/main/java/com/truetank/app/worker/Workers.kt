package com.truetank.app.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.truetank.app.R
import com.truetank.app.data.local.TrueTankDatabase
import com.truetank.app.data.remote.SupabaseConfig
import com.truetank.app.data.remote.SupabaseRestClient
import com.truetank.app.data.remote.SupabaseStorageClient
import com.truetank.app.data.remote.dto.MaintenanceRemoteDto
import com.truetank.app.data.remote.dto.RefuelLogRemoteDto
import com.truetank.app.data.remote.dto.StationPriceRemoteDto
import com.truetank.app.data.remote.dto.SubmitVerificationRpcDto
import com.truetank.app.data.remote.dto.UserRemoteDto
import com.truetank.app.data.remote.dto.VehicleRemoteDto
import com.truetank.app.domain.model.SyncStatus
import com.truetank.app.domain.model.VerificationType
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.Instant
import java.util.concurrent.TimeUnit

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val db: TrueTankDatabase,
    private val restClient: SupabaseRestClient,
    private val storageClient: SupabaseStorageClient,
    private val gson: Gson
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        // Offline-first: when Supabase credentials are absent, keep records PENDING cleanly
        if (!SupabaseConfig.isConfigured) {
            return Result.success()
        }

        val user = db.userDao().getPrimaryUser()
        if (user != null && user.syncStatus != SyncStatus.SYNCED) {
            val res = restClient.upsertUser(
                UserRemoteDto(
                    id = user.id,
                    displayName = user.displayName,
                    xpPoints = user.xpPoints,
                    trustScore = user.trustScore,
                    tier = user.tier.name,
                    currency = user.currency,
                    distanceUnit = user.distanceUnit,
                    updatedAtIso = Instant.ofEpochMilli(user.updatedAt).toString()
                )
            )
            if (res.isSuccess) {
                db.userDao().updateSyncStatus(user.id, SyncStatus.SYNCED)
            } else {
                db.userDao().updateSyncStatus(user.id, SyncStatus.FAILED)
                return Result.retry()
            }
        }

        val unsyncedVehicles = db.vehicleDao().getUnsynced()
        if (unsyncedVehicles.isNotEmpty()) {
            val dtos = unsyncedVehicles.map { v ->
                VehicleRemoteDto(
                    id = v.id,
                    userId = v.userId,
                    name = v.name,
                    make = v.make,
                    model = v.model,
                    year = v.year,
                    vehicleType = v.vehicleType.name,
                    fuelTypesCsv = v.fuelTypesCsv,
                    tankCapacityLiters = v.tankCapacityLiters,
                    baselineCityKmpl = v.baselineCityKmpl,
                    baselineHighwayKmpl = v.baselineHighwayKmpl,
                    baselineMixedKmpl = v.baselineMixedKmpl,
                    isPrimary = v.isPrimary,
                    isDeleted = v.isDeleted,
                    updatedAtIso = Instant.ofEpochMilli(v.updatedAt).toString()
                )
            }
            if (restClient.upsertVehicles(dtos).isSuccess) {
                unsyncedVehicles.forEach { db.vehicleDao().updateSyncStatus(it.id, SyncStatus.SYNCED) }
            } else {
                unsyncedVehicles.forEach { db.vehicleDao().updateSyncStatus(it.id, SyncStatus.FAILED) }
                return Result.retry()
            }
        }

        val unsyncedLogs = db.refuelLogDao().getUnsynced()
        if (unsyncedLogs.isNotEmpty()) {
            val dtos = unsyncedLogs.map { l ->
                RefuelLogRemoteDto(
                    id = l.id,
                    userId = l.userId,
                    vehicleId = l.vehicleId,
                    stationId = l.stationId,
                    previousStationId = l.previousStationId,
                    odometer = l.odometer,
                    distanceDriven = l.distanceDriven,
                    volumeLiters = l.volumeLiters,
                    pricePerLiter = l.pricePerLiter,
                    totalCost = l.totalCost,
                    fuelGrade = l.fuelGrade,
                    fillType = l.fillType.name,
                    missedPrevious = l.missedPrevious,
                    drivingMode = l.drivingMode.name,
                    dispenserDensity = l.dispenserDensity,
                    calculatedMileage = l.calculatedMileage,
                    baselineDeltaPct = l.baselineDeltaPct,
                    eligibleForFqi = l.eligibleForFqi,
                    ocrVerified = l.ocrVerified,
                    gpsVerified = l.gpsVerified,
                    notes = l.notes,
                    loggedAtIso = Instant.ofEpochMilli(l.loggedAt).toString(),
                    isDeleted = l.isDeleted,
                    updatedAtIso = Instant.ofEpochMilli(l.updatedAt).toString()
                )
            }
            if (restClient.upsertRefuelLogs(dtos).isSuccess) {
                unsyncedLogs.forEach { db.refuelLogDao().updateSyncStatus(it.id, SyncStatus.SYNCED) }
            } else {
                unsyncedLogs.forEach { db.refuelLogDao().updateSyncStatus(it.id, SyncStatus.FAILED) }
                return Result.retry()
            }
        }

        val unsyncedPrices = db.stationPriceDao().getUnsynced()
        if (unsyncedPrices.isNotEmpty()) {
            val dtos = unsyncedPrices.map { p ->
                StationPriceRemoteDto(
                    id = p.id,
                    stationId = p.stationId,
                    fuelGrade = p.fuelGrade,
                    pricePerUnit = p.pricePerUnit,
                    reportedBy = p.reportedBy,
                    upvotes = p.upvotes,
                    downvotes = p.downvotes,
                    reportedAtIso = Instant.ofEpochMilli(p.reportedAt).toString(),
                    updatedAtIso = Instant.ofEpochMilli(p.updatedAt).toString()
                )
            }
            if (restClient.upsertStationPrices(dtos).isSuccess) {
                unsyncedPrices.forEach { db.stationPriceDao().updateSyncStatus(it.id, SyncStatus.SYNCED) }
            } else {
                unsyncedPrices.forEach { db.stationPriceDao().updateSyncStatus(it.id, SyncStatus.FAILED) }
                return Result.retry()
            }
        }

        val unsyncedVerifications = db.stationVerificationDao().getUnsynced()
        val mapType = object : TypeToken<Map<String, Any>>() {}.type
        for (v in unsyncedVerifications) {
            var remotePhotoUrl = v.photoUrl
            val isSignboardType = v.verificationType == VerificationType.COCO_SIGNBOARD ||
                v.verificationType == VerificationType.COCO_DIVESTED_REPORT
            if (isSignboardType && remotePhotoUrl != null && !remotePhotoUrl.startsWith("http")) {
                val upload = storageClient.uploadSignboardPhoto(v.stationId, v.id, remotePhotoUrl)
                if (upload.isSuccess) {
                    remotePhotoUrl = upload.getOrNull()
                }
            }
            val payloadMap = runCatching {
                gson.fromJson<Map<String, Any>>(v.payloadJson, mapType)
            }.getOrNull() ?: emptyMap()

            val rpcRes = restClient.submitCocoVerificationRpc(
                SubmitVerificationRpcDto(
                    verificationId = v.id,
                    stationId = v.stationId,
                    verificationType = v.verificationType.name,
                    photoUrl = remotePhotoUrl,
                    gpsLat = v.gpsLat,
                    gpsLng = v.gpsLng,
                    payloadJson = payloadMap
                )
            )
            if (rpcRes.isSuccess) {
                db.stationVerificationDao().updateSyncStatus(v.id, SyncStatus.SYNCED)
            } else {
                db.stationVerificationDao().updateSyncStatus(v.id, SyncStatus.FAILED)
                return Result.retry()
            }
        }

        val unsyncedMaintenance = db.maintenanceExpenseDao().getUnsynced()
        if (unsyncedMaintenance.isNotEmpty()) {
            val dtos = unsyncedMaintenance.map { m ->
                MaintenanceRemoteDto(
                    id = m.id,
                    vehicleId = m.vehicleId,
                    userId = m.userId,
                    category = m.category.name,
                    cost = m.cost,
                    odometer = m.odometer,
                    nextDueDateIso = m.nextDueDate?.let { Instant.ofEpochMilli(it).toString() },
                    nextDueOdometer = m.nextDueOdometer,
                    notes = m.notes,
                    expenseDateIso = Instant.ofEpochMilli(m.expenseDate).toString(),
                    updatedAtIso = Instant.ofEpochMilli(m.updatedAt).toString()
                )
            }
            if (restClient.upsertMaintenance(dtos).isSuccess) {
                unsyncedMaintenance.forEach { db.maintenanceExpenseDao().updateSyncStatus(it.id, SyncStatus.SYNCED) }
            } else {
                unsyncedMaintenance.forEach { db.maintenanceExpenseDao().updateSyncStatus(it.id, SyncStatus.FAILED) }
                return Result.retry()
            }
        }

        return Result.success()
    }
}

@HiltWorker
class TrashPurgeWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val db: TrueTankDatabase
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val thirtyDaysAgo = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30)
        db.refuelLogDao().purgeDeletedBefore(thirtyDaysAgo)
        db.vehicleDao().purgeDeletedBefore(thirtyDaysAgo)
        return Result.success()
    }
}

@HiltWorker
class MaintenanceReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val db: TrueTankDatabase
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val now = System.currentTimeMillis()
        val windowMillis = TimeUnit.DAYS.toMillis(14)
        val dueSoon = db.maintenanceExpenseDao().getWithDueDates()
            .filter { exp ->
                val due = exp.nextDueDate ?: return@filter false
                due <= now + windowMillis
            }

        if (dueSoon.isEmpty()) return Result.success()

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "truetank_reminders"
        val channel = NotificationChannel(
            channelId,
            "Vehicle Maintenance & Document Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        manager.createNotificationChannel(channel)

        dueSoon.take(3).forEachIndexed { idx, expense ->
            val daysLeft = ((expense.nextDueDate!! - now) / TimeUnit.DAYS.toMillis(1)).toInt()
            val statusText = if (daysLeft <= 0) "overdue" else "due in $daysLeft days"
            val notification = NotificationCompat.Builder(applicationContext, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("${expense.category.name.replace('_', ' ')} $statusText")
                .setContentText(expense.notes ?: "Open TrueTank Garage to review and renew.")
                .setAutoCancel(true)
                .build()
            manager.notify(4100 + idx, notification)
        }
        return Result.success()
    }
}


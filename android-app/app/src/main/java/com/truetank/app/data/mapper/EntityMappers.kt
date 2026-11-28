package com.truetank.app.data.mapper

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.truetank.app.data.local.entity.MaintenanceExpenseEntity
import com.truetank.app.data.local.entity.RefuelLogEntity
import com.truetank.app.data.local.entity.StationEntity
import com.truetank.app.data.local.entity.StationPriceEntity
import com.truetank.app.data.local.entity.StationVerificationEntity
import com.truetank.app.data.local.entity.UserEntity
import com.truetank.app.data.local.entity.VehicleEntity
import com.truetank.app.domain.model.MaintenanceExpense
import com.truetank.app.domain.model.RefuelLog
import com.truetank.app.domain.model.Station
import com.truetank.app.domain.model.StationAmenities
import com.truetank.app.domain.model.StationPrice
import com.truetank.app.domain.model.StationVerification
import com.truetank.app.domain.model.UserProfile
import com.truetank.app.domain.model.Vehicle

private val mapperGson = Gson()

fun UserEntity.toDomain(): UserProfile {
    val badgeListType = object : TypeToken<List<String>>() {}.type
    val parsedBadges = runCatching { mapperGson.fromJson<List<String>>(badgesJson, badgeListType) }.getOrNull() ?: emptyList()
    return UserProfile(
        id = id,
        displayName = displayName,
        xpPoints = xpPoints,
        trustScore = trustScore,
        tier = tier,
        badges = parsedBadges,
        currency = currency,
        distanceUnit = distanceUnit,
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncStatus = syncStatus
    )
}

fun UserProfile.toEntity(): UserEntity = UserEntity(
    id = id,
    displayName = displayName,
    xpPoints = xpPoints,
    trustScore = trustScore,
    tier = tier,
    badgesJson = mapperGson.toJson(badges),
    currency = currency,
    distanceUnit = distanceUnit,
    createdAt = createdAt,
    updatedAt = updatedAt,
    syncStatus = syncStatus
)

fun VehicleEntity.toDomain(): Vehicle = Vehicle(
    id = id,
    userId = userId,
    name = name,
    make = make,
    model = model,
    year = year,
    vehicleType = vehicleType,
    fuelTypes = fuelTypesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
    tankCapacityLiters = tankCapacityLiters,
    baselineCityKmpl = baselineCityKmpl,
    baselineHighwayKmpl = baselineHighwayKmpl,
    baselineMixedKmpl = baselineMixedKmpl,
    isPrimary = isPrimary,
    isDeleted = isDeleted,
    deletedAt = deletedAt,
    updatedAt = updatedAt,
    syncStatus = syncStatus,
    stylePreset = stylePreset,
    paintColorHex = paintColorHex
)

fun Vehicle.toEntity(): VehicleEntity = VehicleEntity(
    id = id,
    userId = userId,
    name = name,
    make = make,
    model = model,
    year = year,
    vehicleType = vehicleType,
    fuelTypesCsv = fuelTypes.joinToString(","),
    tankCapacityLiters = tankCapacityLiters,
    baselineCityKmpl = baselineCityKmpl,
    baselineHighwayKmpl = baselineHighwayKmpl,
    baselineMixedKmpl = baselineMixedKmpl,
    isPrimary = isPrimary,
    isDeleted = isDeleted,
    deletedAt = deletedAt,
    updatedAt = updatedAt,
    syncStatus = syncStatus,
    stylePreset = stylePreset,
    paintColorHex = paintColorHex
)

data class AmenitiesDto(
    val clean_washroom: Boolean = false,
    val free_air: Boolean = true,
    val nitrogen: Boolean = false,
    val open_24x7: Boolean = false,
    val drinking_water: Boolean = false,
    val cafe: Boolean = false,
    val cng: Boolean = false,
    val ev_fast: Boolean = false
)

fun StationAmenities.toJson(): String = mapperGson.toJson(
    AmenitiesDto(
        clean_washroom = cleanWashroom,
        free_air = freeAir,
        nitrogen = nitrogen,
        open_24x7 = open24x7,
        drinking_water = drinkingWater,
        cafe = cafe,
        cng = cng,
        ev_fast = evFast
    )
)

fun parseAmenitiesJson(json: String): StationAmenities {
    val dto = runCatching { mapperGson.fromJson(json, AmenitiesDto::class.java) }.getOrNull() ?: AmenitiesDto()
    return StationAmenities(
        cleanWashroom = dto.clean_washroom,
        freeAir = dto.free_air,
        nitrogen = dto.nitrogen,
        open24x7 = dto.open_24x7,
        drinkingWater = dto.drinking_water,
        cafe = dto.cafe,
        cng = dto.cng,
        evFast = dto.ev_fast
    )
}

fun StationEntity.toDomain(): Station = Station(
    id = id,
    name = name,
    brand = brand,
    cocoStatus = cocoStatus,
    cocoCategory = cocoCategory,
    cocoSourceUrl = cocoSourceUrl,
    cocoScrapedAt = cocoScrapedAt,
    cocoConfirmations = cocoConfirmations,
    cocoDisputes = cocoDisputes,
    address = address,
    city = city,
    highwayCode = highwayCode,
    lat = lat,
    lng = lng,
    fuelGrades = fuelGradesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
    amenities = parseAmenitiesJson(amenitiesJson),
    fqiScore = fqiScore,
    fqiDeltaPct = fqiDeltaPct,
    fqiSampleCount = fqiSampleCount,
    fqiConfidence = fqiConfidence,
    scamAlertCount = scamAlertCount,
    lastVerifiedAt = lastVerifiedAt,
    updatedAt = updatedAt,
    syncStatus = syncStatus
)

fun Station.toEntity(): StationEntity = StationEntity(
    id = id,
    name = name,
    brand = brand,
    cocoStatus = cocoStatus,
    cocoCategory = cocoCategory,
    cocoSourceUrl = cocoSourceUrl,
    cocoScrapedAt = cocoScrapedAt,
    cocoConfirmations = cocoConfirmations,
    cocoDisputes = cocoDisputes,
    address = address,
    city = city,
    highwayCode = highwayCode,
    lat = lat,
    lng = lng,
    fuelGradesCsv = fuelGrades.joinToString(","),
    amenitiesJson = amenities.toJson(),
    fqiScore = fqiScore,
    fqiDeltaPct = fqiDeltaPct,
    fqiSampleCount = fqiSampleCount,
    fqiConfidence = fqiConfidence,
    scamAlertCount = scamAlertCount,
    lastVerifiedAt = lastVerifiedAt,
    updatedAt = updatedAt,
    syncStatus = syncStatus
)

fun StationPriceEntity.toDomain(): StationPrice = StationPrice(
    id = id,
    stationId = stationId,
    fuelGrade = fuelGrade,
    pricePerUnit = pricePerUnit,
    reportedBy = reportedBy,
    upvotes = upvotes,
    downvotes = downvotes,
    reportedAt = reportedAt,
    updatedAt = updatedAt,
    syncStatus = syncStatus
)

fun StationPrice.toEntity(): StationPriceEntity = StationPriceEntity(
    id = id,
    stationId = stationId,
    fuelGrade = fuelGrade,
    pricePerUnit = pricePerUnit,
    reportedBy = reportedBy,
    upvotes = upvotes,
    downvotes = downvotes,
    reportedAt = reportedAt,
    updatedAt = updatedAt,
    syncStatus = syncStatus
)

fun RefuelLogEntity.toDomain(): RefuelLog = RefuelLog(
    id = id,
    userId = userId,
    vehicleId = vehicleId,
    stationId = stationId,
    previousStationId = previousStationId,
    odometer = odometer,
    distanceDriven = distanceDriven,
    volumeLiters = volumeLiters,
    pricePerLiter = pricePerLiter,
    totalCost = totalCost,
    fuelGrade = fuelGrade,
    fillType = fillType,
    missedPrevious = missedPrevious,
    drivingMode = drivingMode,
    dispenserDensity = dispenserDensity,
    calculatedMileage = calculatedMileage,
    baselineDeltaPct = baselineDeltaPct,
    eligibleForFqi = eligibleForFqi,
    ocrVerified = ocrVerified,
    gpsVerified = gpsVerified,
    localImageUri = localImageUri,
    notes = notes,
    loggedAt = loggedAt,
    isDeleted = isDeleted,
    deletedAt = deletedAt,
    updatedAt = updatedAt,
    syncStatus = syncStatus
)

fun RefuelLog.toEntity(): RefuelLogEntity = RefuelLogEntity(
    id = id,
    userId = userId,
    vehicleId = vehicleId,
    stationId = stationId,
    previousStationId = previousStationId,
    odometer = odometer,
    distanceDriven = distanceDriven,
    volumeLiters = volumeLiters,
    pricePerLiter = pricePerLiter,
    totalCost = totalCost,
    fuelGrade = fuelGrade,
    fillType = fillType,
    missedPrevious = missedPrevious,
    drivingMode = drivingMode,
    dispenserDensity = dispenserDensity,
    calculatedMileage = calculatedMileage,
    baselineDeltaPct = baselineDeltaPct,
    eligibleForFqi = eligibleForFqi,
    ocrVerified = ocrVerified,
    gpsVerified = gpsVerified,
    localImageUri = localImageUri,
    notes = notes,
    loggedAt = loggedAt,
    isDeleted = isDeleted,
    deletedAt = deletedAt,
    updatedAt = updatedAt,
    syncStatus = syncStatus
)

fun StationVerificationEntity.toDomain(): StationVerification = StationVerification(
    id = id,
    stationId = stationId,
    userId = userId,
    verificationType = verificationType,
    payloadJson = payloadJson,
    photoUrl = photoUrl,
    gpsLat = gpsLat,
    gpsLng = gpsLng,
    status = status,
    createdAt = createdAt,
    updatedAt = updatedAt,
    syncStatus = syncStatus
)

fun StationVerification.toEntity(): StationVerificationEntity = StationVerificationEntity(
    id = id,
    stationId = stationId,
    userId = userId,
    verificationType = verificationType,
    payloadJson = payloadJson,
    photoUrl = photoUrl,
    gpsLat = gpsLat,
    gpsLng = gpsLng,
    status = status,
    createdAt = createdAt,
    updatedAt = updatedAt,
    syncStatus = syncStatus
)

fun MaintenanceExpenseEntity.toDomain(): MaintenanceExpense = MaintenanceExpense(
    id = id,
    vehicleId = vehicleId,
    userId = userId,
    category = category,
    cost = cost,
    odometer = odometer,
    nextDueDate = nextDueDate,
    nextDueOdometer = nextDueOdometer,
    notes = notes,
    expenseDate = expenseDate,
    updatedAt = updatedAt,
    syncStatus = syncStatus
)

fun MaintenanceExpense.toEntity(): MaintenanceExpenseEntity = MaintenanceExpenseEntity(
    id = id,
    vehicleId = vehicleId,
    userId = userId,
    category = category,
    cost = cost,
    odometer = odometer,
    nextDueDate = nextDueDate,
    nextDueOdometer = nextDueOdometer,
    notes = notes,
    expenseDate = expenseDate,
    updatedAt = updatedAt,
    syncStatus = syncStatus
)


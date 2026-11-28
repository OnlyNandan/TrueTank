package com.truetank.app.domain.engine

import com.truetank.app.domain.model.FqiConfidence
import com.truetank.app.domain.model.RefuelLog
import com.truetank.app.domain.model.Station
import javax.inject.Inject

/**
 * Validates BIS BS-VI dispenser density compliance and isolates whether a mileage drop
 * (>= 10% below driver baseline) stems from Fuel Quality vs. Vehicle Health.
 */
class AnomalyEngine @Inject constructor() {

    data class DensityCheckResult(
        val isOutOfSpec: Boolean,
        val measuredDensity: Double,
        val minAllowed: Double,
        val maxAllowed: Double,
        val message: String
    )

    enum class AnomalyCause {
        NONE,
        FUEL_SUSPECT,
        VEHICLE_SUSPECT,
        INCONCLUSIVE
    }

    data class MileageAnomalyDiagnosis(
        val cause: AnomalyCause,
        val deltaPct: Double,
        val stationName: String?,
        val headline: String,
        val detail: String
    )

    companion object {
        const val PETROL_MIN_DENSITY = 720.0
        const val PETROL_MAX_DENSITY = 775.0
        const val DIESEL_MIN_DENSITY = 810.0
        const val DIESEL_MAX_DENSITY = 845.0
        const val DROP_TRIGGER_PCT = -10.0
        const val PEER_DROP_PCT = -8.0
    }

    fun checkDispenserDensity(fuelGrade: String, densityKgM3: Double?): DensityCheckResult? {
        if (densityKgM3 == null) return null
        val upper = fuelGrade.uppercase()
        if (upper.contains("CNG")) return null

        val isDiesel = upper.contains("DIESEL") || upper.contains("HSD")
        val minAllowed = if (isDiesel) DIESEL_MIN_DENSITY else PETROL_MIN_DENSITY
        val maxAllowed = if (isDiesel) DIESEL_MAX_DENSITY else PETROL_MAX_DENSITY
        val fuelLabel = if (isDiesel) "Diesel (BS-VI)" else "Petrol (BS-VI)"

        val outOfSpec = densityKgM3 < minAllowed || densityKgM3 > maxAllowed
        val message = if (outOfSpec) {
            "Density Out-of-Spec Alert: Measured ${densityKgM3} kg/m³ is outside BIS $fuelLabel range ($minAllowed–$maxAllowed kg/m³)."
        } else {
            "BIS $fuelLabel density within spec (${densityKgM3} kg/m³)."
        }

        return DensityCheckResult(
            isOutOfSpec = outOfSpec,
            measuredDensity = densityKgM3,
            minAllowed = minAllowed,
            maxAllowed = maxAllowed,
            message = message
        )
    }

    fun diagnoseMileageDrop(
        log: RefuelLog,
        attributedStation: Station?,
        recentStationPeerDropCount14d: Int = 0
    ): MileageAnomalyDiagnosis? {
        val delta = log.baselineDeltaPct ?: return null
        if (!log.eligibleForFqi || delta > DROP_TRIGGER_PCT) return null

        val stationLabel = attributedStation?.name ?: "this station"

        if (attributedStation != null &&
            (attributedStation.fqiScore < 60 || recentStationPeerDropCount14d >= 2)
        ) {
            return MileageAnomalyDiagnosis(
                cause = AnomalyCause.FUEL_SUSPECT,
                deltaPct = delta,
                stationName = attributedStation.name,
                headline = "Likely Fuel Quality Drop",
                detail = "Likely Fuel Quality Drop: Other drivers also saw lower mileage from $stationLabel."
            )
        }

        if (attributedStation != null &&
            attributedStation.fqiScore >= 75 &&
            (attributedStation.fqiConfidence == FqiConfidence.MEDIUM ||
                attributedStation.fqiConfidence == FqiConfidence.HIGH)
        ) {
            return MileageAnomalyDiagnosis(
                cause = AnomalyCause.VEHICLE_SUSPECT,
                deltaPct = delta,
                stationName = attributedStation.name,
                headline = "Likely Vehicle Issue",
                detail = "Likely Vehicle Issue: $stationLabel scores high on fuel quality. Check tyre pressure, air filter, spark plugs, or traffic/AC load."
            )
        }

        return MileageAnomalyDiagnosis(
            cause = AnomalyCause.INCONCLUSIVE,
            deltaPct = delta,
            stationName = attributedStation?.name,
            headline = "Mileage Drop Detected (${"%.1f".format(delta)}%)",
            detail = "Mileage dropped ${"%.1f".format(-delta)}% below your baseline after filling at $stationLabel. Monitor the next tank to isolate fuel vs. vehicle health."
        )
    }
}


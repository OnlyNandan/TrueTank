package com.truetank.app.domain.engine

import com.truetank.app.domain.model.DrivingMode
import com.truetank.app.domain.model.FillType
import com.truetank.app.domain.model.RefuelLog
import com.truetank.app.domain.model.Vehicle
import javax.inject.Inject

/**
 * Computes tank-to-tank mileage, accumulates partial fill-ups, enforces missed-fill resets,
 * and applies TrueTank's strict previous-station FQI attribution rule.
 */
class MileageEngine @Inject constructor(
    private val fqiEngine: FqiEngine
) {

    data class MileageComputation(
        val distanceDriven: Double?,
        val calculatedMileage: Double?,
        val previousStationId: String?,
        val eligibleForFqi: Boolean,
        val baselineDeltaPct: Double?
    )

    /**
     * Recomputes mileage, previous-station attribution, baseline deltas, and FQI eligibility
     * across an entire vehicle's log history in chronological/odometer order.
     */
    fun recomputeVehicleLogs(
        rawLogs: List<RefuelLog>,
        vehicle: Vehicle
    ): List<RefuelLog> {
        val active = rawLogs.filter { !it.isDeleted }
            .sortedWith(compareBy<RefuelLog> { it.odometer }.thenBy { it.loggedAt })
        val deleted = rawLogs.filter { it.isDeleted }

        var lastFullLog: RefuelLog? = null
        val pendingPartials = mutableListOf<RefuelLog>()
        var chainBroken = false

        val completedFullsForBaseline = mutableListOf<RefuelLog>()
        val updatedActive = mutableListOf<RefuelLog>()

        for (log in active) {
            if (log.missedPrevious) {
                pendingPartials.clear()
                if (log.fillType == FillType.FULL) {
                    lastFullLog = log
                    chainBroken = false
                } else {
                    lastFullLog = null
                    chainBroken = true
                }
                updatedActive += log.copy(
                    distanceDriven = null,
                    calculatedMileage = null,
                    previousStationId = null,
                    baselineDeltaPct = null,
                    eligibleForFqi = false
                )
                continue
            }

            if (log.fillType == FillType.PARTIAL) {
                pendingPartials += log
                updatedActive += log.copy(
                    distanceDriven = null,
                    calculatedMileage = null,
                    previousStationId = null,
                    baselineDeltaPct = null,
                    eligibleForFqi = false
                )
                continue
            }

            // Current log is FULL with missedPrevious == false
            val priorFull = lastFullLog
            if (priorFull == null || chainBroken || log.odometer <= priorFull.odometer) {
                pendingPartials.clear()
                lastFullLog = log
                chainBroken = false
                updatedActive += log.copy(
                    distanceDriven = null,
                    calculatedMileage = null,
                    previousStationId = null,
                    baselineDeltaPct = null,
                    eligibleForFqi = false
                )
                continue
            }

            val distance = log.odometer - priorFull.odometer
            val totalFuel = log.volumeLiters + pendingPartials.sumOf { it.volumeLiters }
            val mileage = if (totalFuel > 0.0) distance / totalFuel else null

            // Strict Previous-Station FQI Attribution Rule:
            // Attribute mileage to Station A (priorFull.stationId) ONLY IF:
            // 1. missedPrevious == false (already verified), AND
            // 2. priorFull.stationId != null, AND
            // 3. Zero PARTIAL fill-ups occurred from any station other than priorFull.stationId.
            val attributedStationId = priorFull.stationId
            val hasMixedPartialStations = pendingPartials.any { partial ->
                partial.stationId == null || partial.stationId != attributedStationId
            }
            val eligibleStationChain = attributedStationId != null && !hasMixedPartialStations

            // Compute baseline from prior completed full tanks in the same driving mode
            val baseline = resolveBaseline(
                priorCompleted = completedFullsForBaseline,
                mode = log.drivingMode,
                vehicle = vehicle
            )

            val deltaPct = if (mileage != null && baseline != null && baseline > 0.0) {
                ((mileage - baseline) / baseline) * 100.0
            } else {
                null
            }

            // Require at least 3 historical tanks (or a configured vehicle baseline + valid chain)
            val eligibleForFqi = eligibleStationChain && mileage != null && deltaPct != null

            val updatedLog = log.copy(
                distanceDriven = round2(distance),
                calculatedMileage = mileage?.let(::round2),
                previousStationId = attributedStationId,
                baselineDeltaPct = deltaPct?.let(::round2),
                eligibleForFqi = eligibleForFqi
            )

            updatedActive += updatedLog
            if (mileage != null) {
                completedFullsForBaseline += updatedLog
            }

            pendingPartials.clear()
            lastFullLog = updatedLog
            chainBroken = false
        }

        return (updatedActive + deleted).sortedByDescending { it.loggedAt }
    }

    private fun resolveBaseline(
        priorCompleted: List<RefuelLog>,
        mode: DrivingMode,
        vehicle: Vehicle
    ): Double? {
        val modeMileages = priorCompleted
            .filter { it.drivingMode == mode && it.calculatedMileage != null }
            .takeLast(15)
            .mapNotNull { it.calculatedMileage }

        if (modeMileages.size >= 3) {
            return fqiEngine.computeTrimmedMean(modeMileages)
        }

        val allMileages = priorCompleted
            .takeLast(15)
            .mapNotNull { it.calculatedMileage }

        if (allMileages.size >= 3) {
            return fqiEngine.computeTrimmedMean(allMileages)
        }

        return vehicle.configuredBaselineFor(mode)
    }

    private fun round2(value: Double): Double = kotlin.math.round(value * 100.0) / 100.0
}


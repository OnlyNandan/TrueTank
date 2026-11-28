package com.truetank.app.domain.engine

import com.truetank.app.domain.model.FqiConfidence
import javax.inject.Inject
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Normalized Fuel Quality Index (FQI) Engine.
 *
 * Normalizes every driver's tank-to-tank mileage against their own vehicle's rolling trimmed
 * baseline, weights by proof/trust/60-day recency decay, applies Bayesian shrinkage toward
 * neutral (0%), and maps linearly to [0, 100].
 */
class FqiEngine @Inject constructor() {

    data class FqiSample(
        val mileageKmpl: Double,
        val vehicleBaselineKmpl: Double,
        val ocrVerified: Boolean,
        val gpsVerified: Boolean,
        val contributorTrustScore: Double,
        val ageDays: Double,
        val vehicleHistoricalCount: Int = 3
    )

    data class FqiResult(
        val score: Int,
        val shrunkDeltaPct: Double,
        val sampleCount: Int,
        val effectiveSampleSize: Double,
        val confidence: FqiConfidence,
        val label: String
    )

    companion object {
        const val MIN_DELTA_CLAMP = -35.0
        const val MAX_DELTA_CLAMP = 25.0
        const val SHRINKAGE_PRIOR_STRENGTH = 5.0
        const val HALF_LIFE_DAYS = 60.0
        private val DECAY_LAMBDA = ln(2.0) / HALF_LIFE_DAYS
    }

    /**
     * Computes a rolling trimmed mean, dropping the top 10% and bottom 10% outliers
     * when at least 5 samples are present.
     */
    fun computeTrimmedMean(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val trimCount = if (sorted.size >= 5) {
            floor(sorted.size * 0.10).toInt().coerceAtLeast(1)
        } else {
            0
        }
        val trimmed = if (trimCount * 2 < sorted.size) {
            sorted.subList(trimCount, sorted.size - trimCount)
        } else {
            sorted
        }
        return trimmed.average()
    }

    fun computeRelativeDeltaPct(mileageKmpl: Double, vehicleBaselineKmpl: Double): Double {
        if (vehicleBaselineKmpl <= 0.0) return 0.0
        val raw = ((mileageKmpl - vehicleBaselineKmpl) / vehicleBaselineKmpl) * 100.0
        return raw.coerceIn(MIN_DELTA_CLAMP, MAX_DELTA_CLAMP)
    }

    fun computeSampleWeight(
        ocrVerified: Boolean,
        gpsVerified: Boolean,
        contributorTrustScore: Double,
        ageDays: Double,
        vehicleHistoricalCount: Int = 3
    ): Double {
        val wProof = when {
            ocrVerified && gpsVerified -> 1.0
            gpsVerified -> 0.6
            else -> 0.25
        }
        val wTrust = contributorTrustScore.coerceIn(0.5, 1.5)
        val clampedAge = ageDays.coerceAtLeast(0.0)
        val wRecency = exp(-DECAY_LAMBDA * clampedAge)
        val historyFactor = if (vehicleHistoricalCount >= 3) 1.0 else 0.4
        return wProof * wTrust * wRecency * historyFactor
    }

    fun calculateStationFqi(samples: List<FqiSample>): FqiResult {
        if (samples.isEmpty()) {
            return FqiResult(
                score = 75,
                shrunkDeltaPct = 0.0,
                sampleCount = 0,
                effectiveSampleSize = 0.0,
                confidence = FqiConfidence.LOW,
                label = "No verified tanks yet • Neutral baseline"
            )
        }

        var nEff = 0.0
        var weightedDeltaSum = 0.0

        for (sample in samples) {
            val delta = computeRelativeDeltaPct(sample.mileageKmpl, sample.vehicleBaselineKmpl)
            val weight = computeSampleWeight(
                ocrVerified = sample.ocrVerified,
                gpsVerified = sample.gpsVerified,
                contributorTrustScore = sample.contributorTrustScore,
                ageDays = sample.ageDays,
                vehicleHistoricalCount = sample.vehicleHistoricalCount
            )
            nEff += weight
            weightedDeltaSum += weight * delta
        }

        val meanDelta = if (nEff > 0.0) weightedDeltaSum / nEff else 0.0
        val shrunkDelta = if (nEff > 0.0) {
            (nEff * meanDelta) / (nEff + SHRINKAGE_PRIOR_STRENGTH)
        } else {
            0.0
        }

        val score = mapDeltaToScore(shrunkDelta)
        val confidence = when {
            nEff >= 12.0 -> FqiConfidence.HIGH
            nEff >= 4.0 -> FqiConfidence.MEDIUM
            else -> FqiConfidence.LOW
        }

        val roundedDelta = (shrunkDelta * 10.0).roundToInt() / 10.0
        val sign = if (roundedDelta >= 0.0) "+" else ""
        val label = "$sign$roundedDelta% avg mileage vs driver baselines • ${samples.size} verified tanks"

        return FqiResult(
            score = score,
            shrunkDeltaPct = roundedDelta,
            sampleCount = samples.size,
            effectiveSampleSize = (nEff * 100.0).roundToInt() / 100.0,
            confidence = confidence,
            label = label
        )
    }

    /**
     * Piecewise linear mapping anchored at:
     * 0% -> 75, +10% -> 95, -10% -> 50, -20% -> 25 (clamped to [0, 100]).
     */
    fun mapDeltaToScore(shrunkDeltaPct: Double): Int {
        val raw = when {
            shrunkDeltaPct >= 0.0 -> 75.0 + (shrunkDeltaPct / 10.0) * 20.0
            shrunkDeltaPct >= -10.0 -> 75.0 + (shrunkDeltaPct / 10.0) * 25.0
            else -> 50.0 + ((shrunkDeltaPct + 10.0) / 10.0) * 25.0
        }
        return raw.roundToInt().coerceIn(0, 100)
    }
}


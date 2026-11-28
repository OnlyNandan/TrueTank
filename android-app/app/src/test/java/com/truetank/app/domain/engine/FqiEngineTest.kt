package com.truetank.app.domain.engine

import com.truetank.app.domain.model.FqiConfidence
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FqiEngineTest {

    private val engine = FqiEngine()

    @Test
    fun `trimmed mean drops top and bottom 10 percent outliers`() {
        // 10 values: 1 outlier low (5.0), 1 outlier high (45.0), 8 values around 18.0
        val values = listOf(5.0, 17.5, 17.8, 18.0, 18.0, 18.0, 18.0, 18.2, 18.5, 45.0)
        val trimmed = engine.computeTrimmedMean(values)!!
        assertEquals(18.0, trimmed, 0.01)
    }

    @Test
    fun `relative mileage deviation clamps outliers to -35 and +25 percent`() {
        assertEquals(-35.0, engine.computeRelativeDeltaPct(5.0, 20.0), 0.01)
        assertEquals(25.0, engine.computeRelativeDeltaPct(40.0, 20.0), 0.01)
        assertEquals(10.0, engine.computeRelativeDeltaPct(22.0, 20.0), 0.01)
    }

    @Test
    fun `score mapping matches specification anchor points`() {
        assertEquals(75, engine.mapDeltaToScore(0.0))
        assertEquals(95, engine.mapDeltaToScore(10.0))
        assertEquals(50, engine.mapDeltaToScore(-10.0))
        assertEquals(25, engine.mapDeltaToScore(-20.0))
        assertEquals(100, engine.mapDeltaToScore(20.0))
        assertEquals(0, engine.mapDeltaToScore(-35.0))
    }

    @Test
    fun `bayesian shrinkage prevents single extreme manual entry from tanking score`() {
        val singleBadManual = listOf(
            FqiEngine.FqiSample(
                mileageKmpl = 13.0, // -35% vs 20 kmpl baseline
                vehicleBaselineKmpl = 20.0,
                ocrVerified = false,
                gpsVerified = false,
                contributorTrustScore = 0.8,
                ageDays = 1.0
            )
        )

        val result = engine.calculateStationFqi(singleBadManual)
        // weight = 0.25 * 0.8 = 0.2 -> shrunkDelta = (0.2 * -35) / 5.2 = -1.346% -> score ~72
        assertEquals(FqiConfidence.LOW, result.confidence)
        assertTrue(result.score in 70..74, "Expected shrunk score near neutral, got ${result.score}")
    }

    @Test
    fun `high volume OCR plus GPS verified positive samples produce HIGH confidence high FQI`() {
        val samples = List(15) { idx ->
            FqiEngine.FqiSample(
                mileageKmpl = 21.6, // +8% above 20.0 baseline
                vehicleBaselineKmpl = 20.0,
                ocrVerified = true,
                gpsVerified = true,
                contributorTrustScore = 1.2,
                ageDays = idx.toDouble()
            )
        }

        val result = engine.calculateStationFqi(samples)
        assertEquals(FqiConfidence.HIGH, result.confidence)
        assertTrue(result.score >= 86, "Expected high FQI >= 86, got ${result.score}")
        assertTrue(result.label.contains("15 verified tanks"))
    }
}


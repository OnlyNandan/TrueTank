package com.truetank.app.domain.engine

import com.truetank.app.domain.model.CocoStatus
import com.truetank.app.domain.model.FillType
import com.truetank.app.domain.model.FqiConfidence
import com.truetank.app.domain.model.FuelBrand
import com.truetank.app.domain.model.RefuelLog
import com.truetank.app.domain.model.Station
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AnomalyEngineTest {

    private val engine = AnomalyEngine()

    @Test
    fun `BIS BS-VI density flags out-of-spec petrol and diesel readings`() {
        val okPetrol = engine.checkDispenserDensity("XP95", 748.5)!!
        assertFalse(okPetrol.isOutOfSpec)

        val badPetrol = engine.checkDispenserDensity("PETROL", 705.0)!!
        assertTrue(badPetrol.isOutOfSpec)
        assertTrue(badPetrol.message.contains("Out-of-Spec"))

        val okDiesel = engine.checkDispenserDensity("DIESEL", 828.0)!!
        assertFalse(okDiesel.isOutOfSpec)

        val badDiesel = engine.checkDispenserDensity("HSD", 856.0)!!
        assertTrue(badDiesel.isOutOfSpec)

        assertNull(engine.checkDispenserDensity("CNG", 700.0))
    }

    @Test
    fun `fuel suspect diagnosed when station FQI is below 60`() {
        val lowFqiStation = Station(
            id = "st-low",
            name = "Dealer Fuels",
            brand = FuelBrand.IOCL,
            cocoStatus = CocoStatus.DEALER,
            address = "ORR",
            city = "Bengaluru",
            lat = 12.95,
            lng = 77.70,
            fqiScore = 48,
            fqiConfidence = FqiConfidence.HIGH
        )
        val log = RefuelLog(
            id = "log-1",
            userId = "u1",
            vehicleId = "v1",
            stationId = "st-good",
            previousStationId = "st-low",
            odometer = 10500.0,
            volumeLiters = 30.0,
            pricePerLiter = 102.86,
            totalCost = 3085.8,
            fuelGrade = "PETROL",
            fillType = FillType.FULL,
            baselineDeltaPct = -13.5,
            eligibleForFqi = true
        )

        val diagnosis = engine.diagnoseMileageDrop(log, lowFqiStation, recentStationPeerDropCount14d = 1)
        assertNotNull(diagnosis)
        assertEquals(AnomalyEngine.AnomalyCause.FUEL_SUSPECT, diagnosis!!.cause)
        assertTrue(diagnosis.detail.contains("Likely Fuel Quality Drop"))
    }

    @Test
    fun `vehicle suspect diagnosed when high FQI trusted station produces drop`() {
        val trustedCoco = Station(
            id = "st-coco",
            name = "IOCL Swagat COCO",
            brand = FuelBrand.IOCL,
            cocoStatus = CocoStatus.COCO_VERIFIED,
            address = "NH-48",
            city = "Bengaluru",
            lat = 13.02,
            lng = 77.54,
            fqiScore = 92,
            fqiConfidence = FqiConfidence.HIGH
        )
        val log = RefuelLog(
            id = "log-2",
            userId = "u1",
            vehicleId = "v1",
            stationId = "st-next",
            previousStationId = "st-coco",
            odometer = 11000.0,
            volumeLiters = 30.0,
            pricePerLiter = 102.86,
            totalCost = 3085.8,
            fuelGrade = "PETROL",
            fillType = FillType.FULL,
            baselineDeltaPct = -12.0,
            eligibleForFqi = true
        )

        val diagnosis = engine.diagnoseMileageDrop(log, trustedCoco, recentStationPeerDropCount14d = 0)
        assertNotNull(diagnosis)
        assertEquals(AnomalyEngine.AnomalyCause.VEHICLE_SUSPECT, diagnosis!!.cause)
        assertTrue(diagnosis.detail.contains("Likely Vehicle Issue"))
    }
}


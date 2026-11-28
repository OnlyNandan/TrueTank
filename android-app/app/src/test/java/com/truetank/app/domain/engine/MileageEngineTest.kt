package com.truetank.app.domain.engine

import com.truetank.app.domain.model.DrivingMode
import com.truetank.app.domain.model.FillType
import com.truetank.app.domain.model.RefuelLog
import com.truetank.app.domain.model.Vehicle
import com.truetank.app.domain.model.VehicleType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MileageEngineTest {

    private val fqiEngine = FqiEngine()
    private val engine = MileageEngine(fqiEngine)

    private val sampleVehicle = Vehicle(
        id = "veh-1",
        userId = "user-1",
        name = "Baleno Alpha",
        make = "Maruti Suzuki",
        model = "Baleno",
        year = 2023,
        vehicleType = VehicleType.CAR,
        fuelTypes = listOf("PETROL"),
        tankCapacityLiters = 37.0,
        baselineCityKmpl = 16.0,
        baselineHighwayKmpl = 20.0,
        baselineMixedKmpl = 18.0
    )

    private fun log(
        id: String,
        odo: Double,
        vol: Double,
        stationId: String?,
        fillType: FillType = FillType.FULL,
        missed: Boolean = false,
        mode: DrivingMode = DrivingMode.MIXED,
        loggedAt: Long = odo.toLong() * 1000L
    ) = RefuelLog(
        id = id,
        userId = "user-1",
        vehicleId = "veh-1",
        stationId = stationId,
        odometer = odo,
        volumeLiters = vol,
        pricePerLiter = 102.86,
        totalCost = vol * 102.86,
        fuelGrade = "PETROL",
        fillType = fillType,
        missedPrevious = missed,
        drivingMode = mode,
        loggedAt = loggedAt
    )

    @Test
    fun `full to full attributes mileage to previous station A when refilling at station B`() {
        val logs = listOf(
            log("1", 10000.0, 30.0, "station-A"),
            log("2", 10540.0, 30.0, "station-B")
        )

        val result = engine.recomputeVehicleLogs(logs, sampleVehicle).associateBy { it.id }

        assertNull(result["1"]?.calculatedMileage)
        val second = result["2"]!!
        assertEquals(540.0, second.distanceDriven!!, 0.01)
        assertEquals(18.0, second.calculatedMileage!!, 0.01)
        assertEquals("station-A", second.previousStationId)
        assertTrue(second.eligibleForFqi)
        assertEquals(0.0, second.baselineDeltaPct!!, 0.01)
    }

    @Test
    fun `partial fill at same station accumulates volume and stays FQI eligible`() {
        val logs = listOf(
            log("1", 10000.0, 28.0, "station-A", FillType.FULL),
            log("2", 10200.0, 10.0, "station-A", FillType.PARTIAL),
            log("3", 10540.0, 20.0, "station-B", FillType.FULL)
        )

        val result = engine.recomputeVehicleLogs(logs, sampleVehicle).associateBy { it.id }
        assertNull(result["2"]?.calculatedMileage)

        val third = result["3"]!!
        assertEquals(540.0, third.distanceDriven!!, 0.01)
        assertEquals(18.0, third.calculatedMileage!!, 0.01) // 540 / (10 + 20)
        assertEquals("station-A", third.previousStationId)
        assertTrue(third.eligibleForFqi)
    }

    @Test
    fun `partial fill from different station computes personal mileage but blocks FQI attribution`() {
        val logs = listOf(
            log("1", 10000.0, 28.0, "station-A", FillType.FULL),
            log("2", 10250.0, 10.0, "station-C", FillType.PARTIAL),
            log("3", 10540.0, 20.0, "station-B", FillType.FULL)
        )

        val result = engine.recomputeVehicleLogs(logs, sampleVehicle).associateBy { it.id }
        val third = result["3"]!!
        assertEquals(18.0, third.calculatedMileage!!, 0.01)
        assertEquals("station-A", third.previousStationId)
        assertFalse(third.eligibleForFqi)
    }

    @Test
    fun `missed previous resets odometer chain cleanly without corrupting subsequent tanks`() {
        val logs = listOf(
            log("1", 10000.0, 28.0, "station-A"),
            log("2", 11200.0, 25.0, "station-B", missed = true),
            log("3", 11600.0, 20.0, "station-C", missed = false)
        )

        val result = engine.recomputeVehicleLogs(logs, sampleVehicle).associateBy { it.id }

        assertNull(result["2"]?.calculatedMileage)
        assertFalse(result["2"]!!.eligibleForFqi)

        val third = result["3"]!!
        assertEquals(400.0, third.distanceDriven!!, 0.01)
        assertEquals(20.0, third.calculatedMileage!!, 0.01)
        assertEquals("station-B", third.previousStationId)
        assertTrue(third.eligibleForFqi)
    }
}


package com.truetank.app.domain.csv

import com.truetank.app.domain.model.FillType
import com.truetank.app.domain.model.RefuelLog
import com.truetank.app.domain.model.Vehicle
import com.truetank.app.domain.model.VehicleType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FuelioCsvCodecTest {

    private val codec = FuelioCsvCodec()

    @Test
    fun `parses Fuelio vehicle and log sections and round-trips export`() {
        val csv = """
            ## Vehicle
            "Name","Description","DistUnit","FuelUnit","ConsumptionUnit"
            "Honda City ZX","i-VTEC","0","0","0"
            ## Log
            "Data","Odo (km)","Fuel (litres)","Full","Price (optional)","l/100km (optional)","latitude (optional)","longitude (optional)","City (optional)","Notes (optional)","Missed","TankNumber","FuelType","VolumePrice"
            "2026-10-15 09:30","42150","31.50","1","3240.09","16.2","","","Bengaluru","IOCL COCO Hebbal","0","1","Petrol","102.86"
            "2026-10-02 18:10","41640","10.00","0","1028.60","","","","Bengaluru","Top-up","0","1","Petrol","102.86"
        """.trimIndent()

        val preview = codec.parseFuelioCsv(csv)
        assertEquals("Honda City ZX", preview.vehicleName)
        assertEquals(2, preview.rows.size)
        assertEquals(0, preview.skippedLines)

        assertEquals(FillType.FULL, preview.rows[0].fillType)
        assertEquals(42150.0, preview.rows[0].odometer, 0.01)
        assertEquals(31.50, preview.rows[0].volumeLiters, 0.01)
        assertEquals(102.86, preview.rows[0].pricePerLiter, 0.01)
        assertFalse(preview.rows[0].missedPrevious)

        assertEquals(FillType.PARTIAL, preview.rows[1].fillType)

        val vehicle = Vehicle(
            id = "v1",
            userId = "u1",
            name = "Honda City ZX",
            make = "Honda",
            model = "City",
            year = 2022,
            vehicleType = VehicleType.CAR,
            fuelTypes = listOf("PETROL"),
            tankCapacityLiters = 40.0
        )
        val logs: List<RefuelLog> = codec.toRefuelLogs(preview, "u1", "v1")
        val exported = codec.exportToFuelioCsv(vehicle, logs)
        assertTrue(exported.contains("## Vehicle"))
        assertTrue(exported.contains("## Log"))
        assertTrue(exported.contains("Honda City ZX"))
        assertTrue(exported.contains("42150.0"))
    }
}


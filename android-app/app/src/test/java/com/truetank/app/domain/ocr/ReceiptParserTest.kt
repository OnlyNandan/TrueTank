package com.truetank.app.domain.ocr

import com.truetank.app.domain.model.FuelBrand
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ReceiptParserTest {

    private val parser = ReceiptParser()
    private val sevenSegment = MlKitSevenSegmentRecognizer(parser)

    @Test
    fun `spatial row grouping stitches split thermal columns and parses Indian comma totals`() {
        val lines = listOf(
            OcrTextLine("INDIAN OIL CORPORATION LTD", 20f, 10f, 380f, 30f),
            OcrTextLine("COCO HEBBAL RING ROAD", 25f, 36f, 360f, 56f),
            OcrTextLine("DATE: 28/11/2026", 20f, 70f, 180f, 88f),
            OcrTextLine("TIME: 08:15:22", 220f, 72f, 380f, 90f),
            OcrTextLine("PRODUCT :", 20f, 100f, 130f, 120f),
            OcrTextLine("XP95", 240f, 101f, 320f, 121f),
            OcrTextLine("RATE/LTR", 20f, 130f, 140f, 150f),
            OcrTextLine("109.90", 250f, 132f, 340f, 152f),
            OcrTextLine("VOLUME(L)", 20f, 160f, 150f, 180f),
            OcrTextLine("13.19", 255f, 161f, 340f, 181f),
            OcrTextLine("TOTAL AMOUNT", 20f, 190f, 170f, 210f),
            OcrTextLine("1,450.00", 240f, 192f, 350f, 212f),
            OcrTextLine("DENSITY KG/M3", 20f, 220f, 180f, 240f),
            OcrTextLine("746.8", 255f, 221f, 340f, 241f)
        )

        val result = parser.parseReceipt(lines)

        assertEquals(FuelBrand.IOCL, result.detectedBrand)
        assertEquals("XP95", result.fuelGrade)
        assertEquals(109.90, result.pricePerLiter!!, 0.01)
        assertEquals(13.19, result.volumeLiters!!, 0.01)
        assertEquals(1450.00, result.totalCost!!, 0.01)
        assertEquals(746.8, result.dispenserDensity!!, 0.01)
        assertEquals(ParseConfidence.HIGH, result.confidence)
        assertTrue(result.dateTimeRaw!!.contains("28/11/2026"))
    }

    @Test
    fun `parses BPCL Speed high-value comma receipt and derives missing volume`() {
        val lines = listOf(
            OcrTextLine("BHARAT PETROLEUM CORP LTD", 10f, 10f, 350f, 30f),
            OcrTextLine("FUEL: SPEED", 10f, 40f, 180f, 60f),
            OcrTextLine("PRICE : 109.90", 10f, 70f, 200f, 90f),
            OcrTextLine("NET AMT : 4,396.00", 10f, 100f, 260f, 120f)
        )

        val result = parser.parseReceipt(lines)

        assertEquals(FuelBrand.BPCL, result.detectedBrand)
        assertEquals("SPEED", result.fuelGrade)
        assertEquals(4396.00, result.totalCost!!, 0.01)
        assertEquals(40.00, result.volumeLiters!!, 0.01)
        assertEquals(ParseConfidence.MEDIUM, result.confidence)
        assertEquals(CrossValidationField.VOLUME, result.derivedField)
    }

    @Test
    fun `cross validation solver recovers dropped decimal in OCR rate`() {
        val lines = listOf(
            OcrTextLine("SHELL V-POWER", 10f, 10f, 200f, 30f),
            OcrTextLine("QTY : 20.00 L", 10f, 40f, 200f, 60f),
            // Dropped decimal in 114.90 -> 11490? Out of rate bounds; test 9650 -> 96.50
            OcrTextLine("RATE : 9650", 10f, 70f, 200f, 90f),
            OcrTextLine("SALE : 1,930.00", 10f, 100f, 200f, 120f)
        )

        val result = parser.parseReceipt(lines)
        assertEquals(FuelBrand.SHELL, result.detectedBrand)
        assertEquals("V-POWER", result.fuelGrade)
        assertEquals(1930.00, result.totalCost!!, 0.01)
        // Rate 9650 exceeds maxVal 250 so rate is derived cleanly as 96.50
        assertEquals(96.50, result.pricePerLiter!!, 0.01)

        // Direct solver test when OCR drops decimal within rate bounds (e.g. 1028.6? or 188.0 vs 18.80)
        val solved = ReceiptParser.solveTriad(volume = 188.0, rate = 102.86, total = 1933.77)
        assertEquals(ParseConfidence.NEEDS_CONFIRMATION, solved.confidence)
        assertEquals(CrossValidationField.VOLUME, solved.correctedField)
        assertEquals(18.80, solved.suggestedCorrectionValue!!, 0.02)
    }

    @Test
    fun `multi-snap draft merging combines Receipt, Pump Meter density, and Odometer without wiping fields`() = runTest {
        val receiptSnap = parser.parseReceipt(
            listOf(
                OcrTextLine("HPCL COCO JAYANAGAR", 10f, 10f, 300f, 30f),
                OcrTextLine("MS PETROL", 10f, 40f, 200f, 60f),
                OcrTextLine("RATE 102.86", 10f, 70f, 200f, 90f),
                OcrTextLine("VOL 25.00", 10f, 100f, 200f, 120f),
                OcrTextLine("AMT 2,571.50", 10f, 130f, 200f, 150f)
            )
        )

        val pumpLines = listOf(
            OcrTextLine("DENSITY 744.2 KG/M3", 10f, 20f, 280f, 44f)
        )
        val pumpReading = sevenSegment.recognizePumpMeter(pumpLines)
        val pumpSnap = parser.parsePumpMeter(pumpReading, pumpLines)

        val odoSnap = parser.parseOdometer(
            listOf(
                OcrTextLine("TRIP A 312.4", 10f, 10f, 180f, 30f),
                OcrTextLine("ODO 48,925", 10f, 50f, 220f, 80f)
            )
        )

        val draft = ScanDraft()
            .merge(receiptSnap)
            .merge(pumpSnap)
            .merge(odoSnap)

        assertEquals(FuelBrand.HPCL, draft.detectedBrand)
        assertEquals(25.00, draft.volumeLiters!!, 0.01)
        assertEquals(102.86, draft.pricePerLiter!!, 0.01)
        assertEquals(2571.50, draft.totalCost!!, 0.01)
        assertEquals(744.2, draft.dispenserDensity!!, 0.01)
        assertEquals(48925.0, draft.odometer!!, 0.01)
        assertEquals(ParseConfidence.HIGH, draft.confidence)
        assertTrue(draft.ocrVerified)
        assertNotNull(draft.stationName)
    }
}


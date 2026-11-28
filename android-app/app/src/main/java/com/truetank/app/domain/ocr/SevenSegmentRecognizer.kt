package com.truetank.app.domain.ocr

import com.truetank.app.domain.model.FuelBrand

enum class ScanMode {
    RECEIPT,
    PUMP_METER,
    ODOMETER,
    MANUAL
}

enum class ParseConfidence {
    HIGH,
    MEDIUM,
    LOW,
    NEEDS_CONFIRMATION
}

enum class CrossValidationField {
    VOLUME,
    RATE,
    TOTAL
}

/**
 * Pure-Kotlin representation of an OCR-detected text line with pixel bounding box.
 * Decoupled from ML Kit Android types so spatial parsing runs cleanly in JVM JUnit 5 tests.
 */
data class OcrTextLine(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
    val centerY: Float get() = (top + bottom) / 2f
}

data class PumpMeterReading(
    val totalCost: Double? = null,
    val volumeLiters: Double? = null,
    val pricePerLiter: Double? = null,
    val dispenserDensity: Double? = null,
    val confidence: ParseConfidence = ParseConfidence.LOW
)

/**
 * Extensible recognizer interface for 7-segment LCD dispenser screens.
 * Uses bundled ML Kit by default; can be swapped for a local quantized TFLite model
 * via Hilt DI without altering UI or ViewModel code.
 */
interface SevenSegmentRecognizer {
    suspend fun recognizePumpMeter(lines: List<OcrTextLine>): PumpMeterReading
}

data class ReceiptParseResult(
    val stationName: String? = null,
    val detectedBrand: FuelBrand? = null,
    val fuelGrade: String? = null,
    val volumeLiters: Double? = null,
    val pricePerLiter: Double? = null,
    val totalCost: Double? = null,
    val dispenserDensity: Double? = null,
    val odometer: Double? = null,
    val dateTimeRaw: String? = null,
    val confidence: ParseConfidence = ParseConfidence.LOW,
    val derivedField: CrossValidationField? = null,
    val correctedField: CrossValidationField? = null,
    val suggestedCorrectionValue: Double? = null,
    val validationDeltaInr: Double? = null,
    val reconstructedRows: List<String> = emptyList()
)

/**
 * Multi-snap draft state that merges Receipt, Pump Meter, and Odometer scans into one log
 * without overwriting previously captured fields (Amendment 5).
 */
data class ScanDraft(
    val stationName: String? = null,
    val detectedBrand: FuelBrand? = null,
    val fuelGrade: String? = null,
    val volumeLiters: Double? = null,
    val pricePerLiter: Double? = null,
    val totalCost: Double? = null,
    val dispenserDensity: Double? = null,
    val odometer: Double? = null,
    val dateTimeRaw: String? = null,
    val confidence: ParseConfidence = ParseConfidence.LOW,
    val derivedField: CrossValidationField? = null,
    val correctedField: CrossValidationField? = null,
    val suggestedCorrectionValue: Double? = null,
    val ocrVerified: Boolean = false
) {
    fun merge(incoming: ReceiptParseResult): ScanDraft {
        val mergedVolume = incoming.volumeLiters ?: volumeLiters
        val mergedRate = incoming.pricePerLiter ?: pricePerLiter
        val mergedTotal = incoming.totalCost ?: totalCost

        // Re-run 2-of-3 check if fields came from different snaps
        val revalidated = ReceiptParser.solveTriad(mergedVolume, mergedRate, mergedTotal)

        return copy(
            stationName = incoming.stationName ?: stationName,
            detectedBrand = incoming.detectedBrand ?: detectedBrand,
            fuelGrade = incoming.fuelGrade ?: fuelGrade,
            volumeLiters = revalidated.volumeLiters ?: mergedVolume,
            pricePerLiter = revalidated.pricePerLiter ?: mergedRate,
            totalCost = revalidated.totalCost ?: mergedTotal,
            dispenserDensity = incoming.dispenserDensity ?: dispenserDensity,
            odometer = incoming.odometer ?: odometer,
            dateTimeRaw = incoming.dateTimeRaw ?: dateTimeRaw,
            confidence = revalidated.confidence,
            derivedField = revalidated.derivedField,
            correctedField = revalidated.correctedField,
            suggestedCorrectionValue = revalidated.suggestedCorrectionValue,
            ocrVerified = (mergedVolume != null || mergedTotal != null || odometer != null || incoming.dispenserDensity != null) || ocrVerified
        )
    }
}


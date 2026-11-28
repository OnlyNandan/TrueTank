package com.truetank.app.domain.ocr

import javax.inject.Inject

/**
 * Default ML Kit backed implementation of [SevenSegmentRecognizer].
 * Extracts Total Sale (₹), Volume (L), Rate (₹/L), and optional Density (kg/m³) from
 * dispenser LCD text lines using spatial labels and numeric-triad heuristics.
 */
class MlKitSevenSegmentRecognizer @Inject constructor(
    private val receiptParser: ReceiptParser
) : SevenSegmentRecognizer {

    override suspend fun recognizePumpMeter(lines: List<OcrTextLine>): PumpMeterReading {
        if (lines.isEmpty()) return PumpMeterReading(confidence = ParseConfidence.LOW)

        // First try label-aware parsing (many modern Indian Gilbarco/Tokheim/Wayne dispensers show labels)
        val labeled = receiptParser.parseReceipt(lines)
        if (labeled.volumeLiters != null && labeled.totalCost != null) {
            return PumpMeterReading(
                totalCost = labeled.totalCost,
                volumeLiters = labeled.volumeLiters,
                pricePerLiter = labeled.pricePerLiter,
                dispenserDensity = labeled.dispenserDensity,
                confidence = labeled.confidence
            )
        }

        // Unlabeled 3-window 7-segment LCD layout: top = Sale ₹, middle = Litres, bottom = Rate ₹/L
        val rows = receiptParser.reconstructRows(lines)
        val numbersWithY = lines
            .sortedBy { it.centerY }
            .mapNotNull { line ->
                val token = Regex("""\d{1,3}(?:,\d{2,3})*(?:\.\d{1,2})?|\d+\.\d{1,2}""")
                    .find(line.text.replace(" ", ""))
                    ?.value
                val num = token?.let { ReceiptParser.parseIndianNumber(it) }
                if (num != null && num > 0.0) line.centerY to num else null
            }

        if (numbersWithY.size >= 2) {
            val vals = numbersWithY.map { it.second }
            val rate = vals.firstOrNull { it in 45.0..200.0 }
            val total = vals.maxOrNull()?.takeIf { it >= 50.0 }
            val volume = vals.firstOrNull { v -> v != total && v != rate && v in 0.2..300.0 }

            val solved = ReceiptParser.solveTriad(volume, rate, total)
            val density = rows
                .firstOrNull { it.contains("DENS", ignoreCase = true) || it.contains("KG", ignoreCase = true) }
                ?.let { row -> Regex("""(\d{3}(?:\.\d{1,2})?)""").find(row)?.groupValues?.get(1)?.toDoubleOrNull() }

            return PumpMeterReading(
                totalCost = solved.totalCost,
                volumeLiters = solved.volumeLiters,
                pricePerLiter = solved.pricePerLiter,
                dispenserDensity = density,
                confidence = solved.confidence
            )
        }

        return PumpMeterReading(confidence = ParseConfidence.LOW)
    }
}


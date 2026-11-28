package com.truetank.app.domain.ocr

import com.truetank.app.domain.model.FuelBrand
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.round

/**
 * Spatial Thermal Receipt, Pump Meter, and Odometer Parser for Indian OMCs
 * (IOCL, BPCL, HPCL, Shell, Jio-BP, Nayara).
 *
 * Groups ML Kit Text.Line elements into horizontal rows using bounding-box vertical center
 * tolerance (`|y1 - y2| < 0.6 * avgLineHeight`), sorts left-to-right, extracts fuel fields
 * including Indian comma-formatted totals (e.g. `1,450.00`), and runs a 2-of-3 cross-validation solver.
 */
class ReceiptParser @Inject constructor() {

    fun reconstructRows(lines: List<OcrTextLine>): List<String> {
        if (lines.isEmpty()) return emptyList()

        val sortedByY = lines
            .filter { it.text.isNotBlank() }
            .sortedBy { it.centerY }
        if (sortedByY.isEmpty()) return emptyList()

        val rows = mutableListOf<MutableList<OcrTextLine>>()
        for (line in sortedByY) {
            val currentRow = rows.lastOrNull()
            if (currentRow == null) {
                rows += mutableListOf(line)
            } else {
                val avgY = currentRow.map { it.centerY }.average().toFloat()
                val avgH = ((currentRow.map { it.height }.average().toFloat() + line.height) / 2f)
                    .coerceAtLeast(1f)
                if (abs(line.centerY - avgY) < 0.6f * avgH) {
                    currentRow += line
                } else {
                    rows += mutableListOf(line)
                }
            }
        }

        return rows.map { row ->
            row.sortedBy { it.left }
                .joinToString("  ") { it.text.trim() }
        }
    }

    fun parseReceipt(lines: List<OcrTextLine>): ReceiptParseResult {
        val rows = reconstructRows(lines)
        val joined = rows.joinToString("\n")

        val brand = detectBrand(joined)
        val stationName = extractStationName(rows, brand)
        val fuelGrade = extractFuelGrade(joined)
        val dateTime = extractDateTime(joined)
        val density = extractDensity(rows)

        val volume = extractLabeledNumber(
            rows,
            VOLUME_LABEL_REGEX,
            minVal = 0.2,
            maxVal = 500.0
        )
        val rate = extractLabeledNumber(
            rows,
            RATE_LABEL_REGEX,
            minVal = 40.0,
            maxVal = 250.0
        )
        val total = extractLabeledNumber(
            rows,
            TOTAL_LABEL_REGEX,
            minVal = 20.0,
            maxVal = 100000.0
        )

        val solved = solveTriad(volume, rate, total)

        return ReceiptParseResult(
            stationName = stationName,
            detectedBrand = brand,
            fuelGrade = fuelGrade,
            volumeLiters = solved.volumeLiters,
            pricePerLiter = solved.pricePerLiter,
            totalCost = solved.totalCost,
            dispenserDensity = density,
            dateTimeRaw = dateTime,
            confidence = solved.confidence,
            derivedField = solved.derivedField,
            correctedField = solved.correctedField,
            suggestedCorrectionValue = solved.suggestedCorrectionValue,
            validationDeltaInr = solved.deltaInr,
            reconstructedRows = rows
        )
    }

    fun parseOdometer(lines: List<OcrTextLine>): ReceiptParseResult {
        val rows = reconstructRows(lines)
        val candidates = mutableListOf<Double>()

        for (row in rows) {
            val upper = row.uppercase()
            // Reject trip meters, clocks (HH:MM), voltages, temperatures
            if (upper.contains("TRIP") || upper.contains("TEMP") || upper.contains("KM/L") || upper.contains("KMPL")) {
                continue
            }
            val cleaned = row.replace(TIME_REGEX, " ")
            NUMBER_TOKEN_REGEX.findAll(cleaned).forEach { match ->
                val num = parseIndianNumber(match.value) ?: return@forEach
                // Plausible vehicle odometer: 100 km to 999,999 km
                if (num in 100.0..999_999.0) {
                    candidates += num
                }
            }
        }

        val bestOdo = candidates.maxOrNull()
        return ReceiptParseResult(
            odometer = bestOdo,
            confidence = if (bestOdo != null) ParseConfidence.HIGH else ParseConfidence.LOW,
            reconstructedRows = rows
        )
    }

    fun parsePumpMeter(reading: PumpMeterReading, lines: List<OcrTextLine>): ReceiptParseResult {
        val rows = reconstructRows(lines)
        val solved = solveTriad(reading.volumeLiters, reading.pricePerLiter, reading.totalCost)
        val density = reading.dispenserDensity ?: extractDensity(rows)

        return ReceiptParseResult(
            volumeLiters = solved.volumeLiters,
            pricePerLiter = solved.pricePerLiter,
            totalCost = solved.totalCost,
            dispenserDensity = density,
            confidence = if (solved.confidence != ParseConfidence.LOW) solved.confidence else reading.confidence,
            derivedField = solved.derivedField,
            correctedField = solved.correctedField,
            suggestedCorrectionValue = solved.suggestedCorrectionValue,
            validationDeltaInr = solved.deltaInr,
            reconstructedRows = rows
        )
    }

    private fun detectBrand(text: String): FuelBrand? {
        val u = text.uppercase()
        return when {
            u.contains("INDIAN OIL") || u.contains("INDIANOIL") || u.contains("IOCL") || u.contains("XP95") || u.contains("XP100") -> FuelBrand.IOCL
            u.contains("BHARAT PETROLEUM") || u.contains("BPCL") || u.contains("PURE FOR SURE") -> FuelBrand.BPCL
            u.contains("HINDUSTAN PETROLEUM") || u.contains("HPCL") || u.contains("HP PETROL") -> FuelBrand.HPCL
            u.contains("SHELL") || u.contains("V-POWER") -> FuelBrand.SHELL
            u.contains("JIO-BP") || u.contains("JIO BP") || u.contains("RELIANCE") -> FuelBrand.JIO_BP
            u.contains("NAYARA") || u.contains("ESSAR") -> FuelBrand.NAYARA
            else -> null
        }
    }

    private fun extractStationName(rows: List<String>, brand: FuelBrand?): String? {
        val header = rows.take(4).firstOrNull { line ->
            val u = line.uppercase()
            u.contains("COCO") ||
                u.contains("FUEL") ||
                u.contains("PETROL") ||
                u.contains("FILLING") ||
                u.contains("SERVICE") ||
                u.contains("STATION") ||
                u.contains("INDIAN OIL") ||
                u.contains("BHARAT") ||
                u.contains("HINDUSTAN") ||
                u.contains("SHELL") ||
                u.contains("JIO") ||
                u.contains("NAYARA")
        }
        return header?.trim()?.take(80) ?: brand?.name
    }

    private fun extractFuelGrade(text: String): String? {
        val u = text.uppercase()
        return when {
            Regex("""\bXP\s*100\b""").containsMatchIn(u) -> "XP100"
            Regex("""\bXP\s*95\b""").containsMatchIn(u) -> "XP95"
            Regex("""\bSPEED\s*97\b""").containsMatchIn(u) -> "SPEED97"
            Regex("""\bSPEED\b""").containsMatchIn(u) -> "SPEED"
            Regex("""\bV[-\s]?POWER\b""").containsMatchIn(u) -> "V-POWER"
            Regex("""\bPOWER\s*95\b""").containsMatchIn(u) -> "POWER95"
            Regex("""\bPOWER\b""").containsMatchIn(u) -> "POWER"
            Regex("""\bCNG\b""").containsMatchIn(u) -> "CNG"
            Regex("""\b(DIESEL|HSD)\b""").containsMatchIn(u) -> "DIESEL"
            Regex("""\b(PETROL|MS|MOTOR\s+SPIRIT|UNLEADED)\b""").containsMatchIn(u) -> "PETROL"
            else -> null
        }
    }

    private fun extractDateTime(text: String): String? {
        val date = DATE_REGEX.find(text)?.value
        val time = TIME_REGEX.find(text)?.value
        return listOfNotNull(date, time).joinToString(" ").ifBlank { null }
    }

    private fun extractDensity(rows: List<String>): Double? {
        for (row in rows) {
            if (!DENSITY_LABEL_REGEX.containsMatchIn(row)) continue
            val match = DENSITY_VALUE_REGEX.find(row) ?: continue
            val value = parseIndianNumber(match.groupValues[1]) ?: continue
            if (value in 650.0..920.0) return round2(value)
        }
        return null
    }

    private fun extractLabeledNumber(
        rows: List<String>,
        labelRegex: Regex,
        minVal: Double,
        maxVal: Double
    ): Double? {
        for ((idx, row) in rows.withIndex()) {
            val labelMatch = labelRegex.find(row) ?: continue
            val afterLabel = row.substring(labelMatch.range.last + 1)
            val candidatesInRow = NUMBER_TOKEN_REGEX.findAll(afterLabel)
                .mapNotNull { parseIndianNumber(it.value) }
                .filter { it in minVal..maxVal }
                .toList()
            if (candidatesInRow.isNotEmpty()) {
                return candidatesInRow.last()
            }
            // Also check immediately preceding token on same line or next line
            val sameLineAll = NUMBER_TOKEN_REGEX.findAll(row)
                .mapNotNull { parseIndianNumber(it.value) }
                .filter { it in minVal..maxVal }
                .toList()
            if (sameLineAll.isNotEmpty()) return sameLineAll.last()

            if (idx + 1 < rows.size) {
                val nextLineNum = NUMBER_TOKEN_REGEX.findAll(rows[idx + 1])
                    .mapNotNull { parseIndianNumber(it.value) }
                    .firstOrNull { it in minVal..maxVal }
                if (nextLineNum != null) return nextLineNum
            }
        }
        return null
    }

    companion object {
        private val VOLUME_LABEL_REGEX = Regex(
            """(?<!/)\b(VOL(?:UME)?|QTY|QUANTITY|LITRE?S?|LTR|DELIVERED)\b""",
            RegexOption.IGNORE_CASE
        )
        private val RATE_LABEL_REGEX = Regex(
            """\b(RATE(?:\s*/\s*L(?:TR)?)?|PRICE|RS\s*/\s*L(?:TR)?|UNIT\s*PRICE)\b""",
            RegexOption.IGNORE_CASE
        )
        private val TOTAL_LABEL_REGEX = Regex(
            """\b(NET\s*AMT|AMOUNT|AMT|SALE|TOTAL)\b""",
            RegexOption.IGNORE_CASE
        )
        private val DENSITY_LABEL_REGEX = Regex(
            """\b(DENS(?:ITY)?|KG\s*/\s*M3)\b""",
            RegexOption.IGNORE_CASE
        )
        private val DENSITY_VALUE_REGEX = Regex("""(\d{3}(?:\.\d{1,2})?)""")
        private val NUMBER_TOKEN_REGEX = Regex("""\d{1,3}(?:,\d{2,3})+(?:\.\d{1,3})?|\d+(?:\.\d{1,3})?""")
        private val DATE_REGEX = Regex("""\b\d{1,2}[/-]\d{1,2}[/-]\d{2,4}\b""")
        private val TIME_REGEX = Regex("""\b\d{1,2}:\d{2}(?::\d{2})?\b""")

        const val TOLERANCE_INR = 1.50

        fun parseIndianNumber(token: String): Double? {
            val cleaned = token.replace(",", "").trim()
            return cleaned.toDoubleOrNull()
        }

        data class TriadSolution(
            val volumeLiters: Double?,
            val pricePerLiter: Double?,
            val totalCost: Double?,
            val confidence: ParseConfidence,
            val derivedField: CrossValidationField? = null,
            val correctedField: CrossValidationField? = null,
            val suggestedCorrectionValue: Double? = null,
            val deltaInr: Double? = null
        )

        fun solveTriad(volume: Double?, rate: Double?, total: Double?): TriadSolution {
            // Case 1: All 3 present
            if (volume != null && rate != null && total != null) {
                val delta = abs(volume * rate - total)
                if (delta <= TOLERANCE_INR) {
                    return TriadSolution(
                        volumeLiters = round2(volume),
                        pricePerLiter = round2(rate),
                        totalCost = round2(total),
                        confidence = ParseConfidence.HIGH,
                        deltaInr = round2(delta)
                    )
                }

                // Attempt single-field OCR recovery (dropped decimal or 1-digit confusion)
                val recoveredRate = tryRecoverField(
                    raw = rate,
                    expected = total / volume,
                    minVal = 40.0,
                    maxVal = 250.0
                )
                if (recoveredRate != null && abs(volume * recoveredRate - total) <= TOLERANCE_INR) {
                    return TriadSolution(
                        volumeLiters = round2(volume),
                        pricePerLiter = round2(recoveredRate),
                        totalCost = round2(total),
                        confidence = ParseConfidence.NEEDS_CONFIRMATION,
                        correctedField = CrossValidationField.RATE,
                        suggestedCorrectionValue = round2(recoveredRate),
                        deltaInr = round2(abs(volume * recoveredRate - total))
                    )
                }

                val recoveredVol = tryRecoverField(
                    raw = volume,
                    expected = total / rate,
                    minVal = 0.2,
                    maxVal = 500.0
                )
                if (recoveredVol != null && abs(recoveredVol * rate - total) <= TOLERANCE_INR) {
                    return TriadSolution(
                        volumeLiters = round2(recoveredVol),
                        pricePerLiter = round2(rate),
                        totalCost = round2(total),
                        confidence = ParseConfidence.NEEDS_CONFIRMATION,
                        correctedField = CrossValidationField.VOLUME,
                        suggestedCorrectionValue = round2(recoveredVol),
                        deltaInr = round2(abs(recoveredVol * rate - total))
                    )
                }

                val recoveredTotal = tryRecoverField(
                    raw = total,
                    expected = volume * rate,
                    minVal = 20.0,
                    maxVal = 100000.0
                )
                if (recoveredTotal != null && abs(volume * rate - recoveredTotal) <= TOLERANCE_INR) {
                    return TriadSolution(
                        volumeLiters = round2(volume),
                        pricePerLiter = round2(rate),
                        totalCost = round2(recoveredTotal),
                        confidence = ParseConfidence.NEEDS_CONFIRMATION,
                        correctedField = CrossValidationField.TOTAL,
                        suggestedCorrectionValue = round2(recoveredTotal),
                        deltaInr = round2(abs(volume * rate - recoveredTotal))
                    )
                }

                // Fallback: flag total for 1-tap confirmation with V * R suggestion
                return TriadSolution(
                    volumeLiters = round2(volume),
                    pricePerLiter = round2(rate),
                    totalCost = round2(total),
                    confidence = ParseConfidence.NEEDS_CONFIRMATION,
                    correctedField = CrossValidationField.TOTAL,
                    suggestedCorrectionValue = round2(volume * rate),
                    deltaInr = round2(delta)
                )
            }

            // Case 2: Exactly 2 of 3 present -> compute exact 3rd value
            if (volume != null && rate != null && volume > 0 && rate > 0) {
                val solvedTotal = round2(volume * rate)
                return TriadSolution(
                    volumeLiters = round2(volume),
                    pricePerLiter = round2(rate),
                    totalCost = solvedTotal,
                    confidence = ParseConfidence.MEDIUM,
                    derivedField = CrossValidationField.TOTAL,
                    deltaInr = 0.0
                )
            }
            if (total != null && rate != null && rate > 0) {
                val solvedVol = round2(total / rate)
                return TriadSolution(
                    volumeLiters = solvedVol,
                    pricePerLiter = round2(rate),
                    totalCost = round2(total),
                    confidence = ParseConfidence.MEDIUM,
                    derivedField = CrossValidationField.VOLUME,
                    deltaInr = 0.0
                )
            }
            if (total != null && volume != null && volume > 0) {
                val solvedRate = round2(total / volume)
                return TriadSolution(
                    volumeLiters = round2(volume),
                    pricePerLiter = solvedRate,
                    totalCost = round2(total),
                    confidence = ParseConfidence.MEDIUM,
                    derivedField = CrossValidationField.RATE,
                    deltaInr = 0.0
                )
            }

            return TriadSolution(
                volumeLiters = volume?.let(::round2),
                pricePerLiter = rate?.let(::round2),
                totalCost = total?.let(::round2),
                confidence = ParseConfidence.LOW
            )
        }

        private fun tryRecoverField(
            raw: Double,
            expected: Double,
            minVal: Double,
            maxVal: Double
        ): Double? {
            if (expected !in minVal..maxVal) return null

            // Check dropped decimal point (e.g., 9650 vs 96.50, or 3245 vs 32.45)
            for (divisor in listOf(10.0, 100.0, 1000.0)) {
                val scaled = raw / divisor
                if (scaled in minVal..maxVal && abs(scaled - expected) <= 0.15) {
                    return scaled
                }
            }

            // Check single-digit OCR confusion (e.g. '8' vs '0', '6' vs '8', '5' vs '6', '1' vs '7')
            val rawStr = "%.2f".format(raw)
            val expStr = "%.2f".format(expected)
            if (rawStr.length == expStr.length) {
                val diffs = rawStr.indices.count { rawStr[it] != expStr[it] }
                if (diffs <= 2) {
                    return expected
                }
            }

            return null
        }

        private fun round2(v: Double): Double = round(v * 100.0) / 100.0
    }
}


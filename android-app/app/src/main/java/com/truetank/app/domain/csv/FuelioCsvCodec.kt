package com.truetank.app.domain.csv

import com.truetank.app.domain.model.DrivingMode
import com.truetank.app.domain.model.FillType
import com.truetank.app.domain.model.RefuelLog
import com.truetank.app.domain.model.SyncStatus
import com.truetank.app.domain.model.Vehicle
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject

/**
 * Imports Fuelio `.csv` backup exports (supporting `## Vehicle` & `## Log` sections or flat CSVs)
 * and exports TrueTank vehicles & refuel logs to Fuelio-compatible CSV.
 */
class FuelioCsvCodec @Inject constructor() {

    data class FuelioPreviewRow(
        val dateText: String,
        val odometer: Double,
        val volumeLiters: Double,
        val totalCost: Double,
        val pricePerLiter: Double,
        val fillType: FillType,
        val missedPrevious: Boolean,
        val notes: String?
    )

    data class FuelioImportPreview(
        val vehicleName: String?,
        val rows: List<FuelioPreviewRow>,
        val skippedLines: Int
    )

    fun parseFuelioCsv(csvContent: String): FuelioImportPreview {
        val lines = csvContent.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) return FuelioImportPreview(null, emptyList(), 0)

        var vehicleName: String? = null
        var inLogSection = false
        var headerMap: Map<String, Int>? = null
        val rows = mutableListOf<FuelioPreviewRow>()
        var skipped = 0

        for (line in lines) {
            if (line.startsWith("##")) {
                inLogSection = line.contains("Log", ignoreCase = true)
                headerMap = null
                continue
            }

            val delimiter = if (line.count { it == ';' } > line.count { it == ',' }) ';' else ','
            val cols = splitCsvLine(line, delimiter)

            if (!inLogSection && cols.size >= 2 && cols[0].equals("Name", ignoreCase = true)) {
                // Vehicle header row in Fuelio backup; next row holds vehicle name
                continue
            }
            if (!inLogSection && vehicleName == null && !line.contains("Data", ignoreCase = true) && !line.contains("Odo", ignoreCase = true)) {
                if (cols.isNotEmpty() && cols[0].toDoubleOrNull() == null && !cols[0].matches(Regex("""\d{4}-\d{2}-\d{2}.*"""))) {
                    vehicleName = cols[0].trim('"')
                    continue
                }
            }

            // Detect header line
            if (headerMap == null && cols.any { it.contains("Odo", ignoreCase = true) } &&
                cols.any { it.contains("Fuel", ignoreCase = true) || it.contains("Vol", ignoreCase = true) }
            ) {
                headerMap = cols.mapIndexed { idx, name -> name.trim('"', ' ').lowercase() to idx }.toMap()
                inLogSection = true
                continue
            }

            if (headerMap != null) {
                val parsed = parseRowWithHeaders(cols, headerMap)
                if (parsed != null) rows += parsed else skipped++
            }
        }

        return FuelioImportPreview(
            vehicleName = vehicleName,
            rows = rows,
            skippedLines = skipped
        )
    }

    fun toRefuelLogs(
        preview: FuelioImportPreview,
        userId: String,
        vehicleId: String
    ): List<RefuelLog> {
        return preview.rows.map { row ->
            val loggedAt = parseDateToEpochMillis(row.dateText)
            RefuelLog(
                id = UUID.randomUUID().toString(),
                userId = userId,
                vehicleId = vehicleId,
                stationId = null,
                odometer = row.odometer,
                volumeLiters = row.volumeLiters,
                pricePerLiter = row.pricePerLiter,
                totalCost = row.totalCost,
                fuelGrade = "PETROL",
                fillType = row.fillType,
                missedPrevious = row.missedPrevious,
                drivingMode = DrivingMode.MIXED,
                notes = row.notes,
                loggedAt = loggedAt,
                updatedAt = System.currentTimeMillis(),
                syncStatus = SyncStatus.PENDING
            )
        }
    }

    fun exportToFuelioCsv(vehicle: Vehicle, logs: List<RefuelLog>): String {
        val sb = StringBuilder()
        sb.appendLine("## Vehicle")
        sb.appendLine("\"Name\",\"Description\",\"DistUnit\",\"FuelUnit\",\"ConsumptionUnit\"")
        sb.appendLine("\"${vehicle.name.replace("\"", "\"\"")}\",\"${vehicle.make} ${vehicle.model}\",\"0\",\"0\",\"0\"")
        sb.appendLine("## Log")
        sb.appendLine("\"Data\",\"Odo (km)\",\"Fuel (litres)\",\"Full\",\"Price (optional)\",\"l/100km (optional)\",\"latitude (optional)\",\"longitude (optional)\",\"City (optional)\",\"Notes (optional)\",\"Missed\",\"TankNumber\",\"FuelType\",\"VolumePrice\"")

        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        for (log in logs.filter { !it.isDeleted }.sortedByDescending { it.loggedAt }) {
            val dt = LocalDateTime.ofEpochSecond(log.loggedAt / 1000L, 0, ZoneOffset.ofHoursMinutes(5, 30))
            val fullFlag = if (log.fillType == FillType.FULL) "1" else "0"
            val missedFlag = if (log.missedPrevious) "1" else "0"
            val notesEscaped = (log.notes ?: "").replace("\"", "\"\"")
            sb.appendLine(
                "\"${fmt.format(dt)}\",\"${log.odometer}\",\"${log.volumeLiters}\",\"$fullFlag\",\"${log.totalCost}\",\"${log.calculatedMileage ?: ""}\",\"\",\"\",\"\",\"$notesEscaped\",\"$missedFlag\",\"1\",\"${log.fuelGrade}\",\"${log.pricePerLiter}\""
            )
        }
        return sb.toString()
    }

    private fun parseRowWithHeaders(cols: List<String>, headers: Map<String, Int>): FuelioPreviewRow? {
        fun getCol(vararg keys: String): String? {
            for (k in keys) {
                val match = headers.entries.firstOrNull { it.key.contains(k, ignoreCase = true) }
                if (match != null && match.value < cols.size) {
                    return cols[match.value].trim('"', ' ')
                }
            }
            return null
        }

        val dateStr = getCol("data", "date") ?: ""
        val odo = getCol("odo")?.replace(",", "")?.toDoubleOrNull() ?: return null
        val vol = getCol("fuel (litres)", "fuel", "volume", "litres")?.replace(",", "")?.toDoubleOrNull()
            ?: return null
        if (vol <= 0.0) return null

        val priceTotal = getCol("price (optional)", "total", "cost", "price")?.replace(",", "")?.toDoubleOrNull()
        val unitPrice = getCol("volumeprice", "rate")?.replace(",", "")?.toDoubleOrNull()

        val resolvedUnitPrice: Double
        val resolvedTotal: Double
        when {
            unitPrice != null && priceTotal != null && priceTotal > unitPrice -> {
                resolvedUnitPrice = unitPrice
                resolvedTotal = priceTotal
            }
            priceTotal != null -> {
                resolvedTotal = priceTotal
                resolvedUnitPrice = kotlin.math.round((priceTotal / vol) * 100.0) / 100.0
            }
            unitPrice != null -> {
                resolvedUnitPrice = unitPrice
                resolvedTotal = kotlin.math.round((unitPrice * vol) * 100.0) / 100.0
            }
            else -> {
                resolvedUnitPrice = 102.0
                resolvedTotal = kotlin.math.round((102.0 * vol) * 100.0) / 100.0
            }
        }

        val fullStr = getCol("full") ?: "1"
        val fillType = if (fullStr == "0" || fullStr.equals("false", true) || fullStr.equals("partial", true)) {
            FillType.PARTIAL
        } else {
            FillType.FULL
        }

        val missedStr = getCol("missed") ?: "0"
        val missed = missedStr == "1" || missedStr.equals("true", true)
        val notes = getCol("notes")?.takeIf { it.isNotBlank() }

        return FuelioPreviewRow(
            dateText = dateStr,
            odometer = odo,
            volumeLiters = vol,
            totalCost = resolvedTotal,
            pricePerLiter = resolvedUnitPrice,
            fillType = fillType,
            missedPrevious = missed,
            notes = notes
        )
    }

    private fun parseDateToEpochMillis(raw: String): Long {
        val clean = raw.trim()
        val formats = listOf(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
        )
        for (fmt in formats) {
            runCatching {
                return LocalDateTime.parse(clean, fmt).toInstant(ZoneOffset.ofHoursMinutes(5, 30)).toEpochMilli()
            }
        }
        runCatching {
            return LocalDate.parse(clean.take(10), DateTimeFormatter.ISO_LOCAL_DATE)
                .atTime(9, 0)
                .toInstant(ZoneOffset.ofHoursMinutes(5, 30))
                .toEpochMilli()
        }
        return System.currentTimeMillis()
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result += current.toString()
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result += current.toString()
        return result
    }
}


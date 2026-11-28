package com.truetank.app.ui.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.truetank.app.data.location.LocationService
import com.truetank.app.domain.engine.AnomalyEngine
import com.truetank.app.domain.model.DrivingMode
import com.truetank.app.domain.model.FillType
import com.truetank.app.domain.model.FuelBrand
import com.truetank.app.domain.model.RefuelLog
import com.truetank.app.domain.model.Station
import com.truetank.app.domain.model.Vehicle
import com.truetank.app.domain.ocr.CrossValidationField
import com.truetank.app.domain.ocr.OcrTextLine
import com.truetank.app.domain.ocr.ParseConfidence
import com.truetank.app.domain.ocr.ReceiptParseResult
import com.truetank.app.domain.ocr.ReceiptParser
import com.truetank.app.domain.ocr.ScanDraft
import com.truetank.app.domain.ocr.ScanMode
import com.truetank.app.domain.ocr.SevenSegmentRecognizer
import com.truetank.app.domain.repository.RefuelRepository
import com.truetank.app.domain.repository.StationRepository
import com.truetank.app.domain.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import kotlin.math.round

enum class TriadField { VOLUME, RATE, TOTAL }

data class QuickScanUiState(
    val mode: ScanMode = ScanMode.RECEIPT,
    val torchEnabled: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val vehicles: List<Vehicle> = emptyList(),
    val selectedVehicleId: String? = null,
    val lastVehicleOdometer: Double? = null,
    val stations: List<Station> = emptyList(),
    val selectedStation: Station? = null,
    val nearestStationDistanceMeters: Double? = null,
    val gpsVerified: Boolean = false,
    val draft: ScanDraft = ScanDraft(),
    val volumeText: String = "",
    val rateText: String = "",
    val totalText: String = "",
    val densityText: String = "",
    val odometerText: String = "",
    val fuelGrade: String = "PETROL",
    val fillType: FillType = FillType.FULL,
    val drivingMode: DrivingMode = DrivingMode.MIXED,
    val missedPrevious: Boolean = false,
    val notes: String = "",
    val localReceiptUri: String? = null,
    val lastOcrLatencyMs: Long? = null,
    val densityAlertMessage: String? = null,
    val savedFeedback: String? = null,
    val anomalyDiagnosis: AnomalyEngine.MileageAnomalyDiagnosis? = null,
    val isScanning: Boolean = false,
    val errorMessage: String? = null
) {
    val estimatedPreviewKmpl: Pair<Double, Double>?
        get() {
            if (fillType != FillType.FULL || missedPrevious) return null
            val lastOdo = lastVehicleOdometer ?: return null
            val currOdo = odometerText.replace(",", "").toDoubleOrNull() ?: return null
            val vol = volumeText.replace(",", "").toDoubleOrNull() ?: return null
            if (currOdo <= lastOdo || vol <= 0.0) return null
            val dist = currOdo - lastOdo
            return dist to (dist / vol)
        }
}

@HiltViewModel
class QuickScanViewModel @Inject constructor(
    private val vehicleRepository: VehicleRepository,
    private val stationRepository: StationRepository,
    private val refuelRepository: RefuelRepository,
    private val locationService: LocationService,
    private val receiptParser: ReceiptParser,
    private val sevenSegmentRecognizer: SevenSegmentRecognizer,
    private val anomalyEngine: AnomalyEngine
) : ViewModel() {

    private val internalState = MutableStateFlow(
        QuickScanUiState(hasLocationPermission = locationService.hasLocationPermission())
    )
    private val editedOrder = mutableListOf<TriadField>()

    val uiState: StateFlow<QuickScanUiState> = combine(
        internalState,
        vehicleRepository.observeActiveVehicles(),
        stationRepository.observeAllStations(),
        refuelRepository.observeActiveLogs()
    ) { state, vehicles, stations, logs ->
        val selectedVehicleId = state.selectedVehicleId
            ?: vehicles.firstOrNull { it.isPrimary }?.id
            ?: vehicles.firstOrNull()?.id
        val selectedStation = state.selectedStation ?: stations.firstOrNull()
        val lastFullOdo = logs
            .filter { it.vehicleId == selectedVehicleId && it.fillType == FillType.FULL }
            .maxByOrNull { it.odometer }
            ?.odometer

        val defaultGrade = if (state.selectedVehicleId == null && state.draft.fuelGrade == null) {
            vehicles.firstOrNull { it.id == selectedVehicleId }?.fuelTypes?.firstOrNull()?.uppercase()
                ?: state.fuelGrade
        } else {
            state.fuelGrade
        }

        state.copy(
            vehicles = vehicles,
            selectedVehicleId = selectedVehicleId,
            lastVehicleOdometer = lastFullOdo,
            stations = stations,
            selectedStation = selectedStation,
            fuelGrade = defaultGrade
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), QuickScanUiState())

    init {
        refreshNearestStation()
    }

    fun onLocationPermissionUpdated(granted: Boolean) {
        internalState.update { it.copy(hasLocationPermission = granted || locationService.hasLocationPermission()) }
        if (granted || locationService.hasLocationPermission()) {
            refreshNearestStation()
        }
    }

    fun setMode(mode: ScanMode) {
        internalState.update { it.copy(mode = mode, errorMessage = null) }
    }

    fun toggleTorch() {
        internalState.update { it.copy(torchEnabled = !it.torchEnabled) }
    }

    fun selectVehicle(vehicleId: String) {
        val vehicle = uiState.value.vehicles.firstOrNull { it.id == vehicleId }
        val defaultFuel = vehicle?.fuelTypes?.firstOrNull()?.uppercase()
        internalState.update { curr ->
            val nextGrade = if (curr.draft.fuelGrade == null && defaultFuel != null) defaultFuel else curr.fuelGrade
            curr.copy(selectedVehicleId = vehicleId, fuelGrade = nextGrade)
        }
    }

    fun selectStation(station: Station) {
        viewModelScope.launch {
            val coords = locationService.getCurrentCoordinates()
            val dist = LocationService.distanceMeters(coords.lat, coords.lng, station.lat, station.lng)
            internalState.update {
                it.copy(
                    selectedStation = station,
                    nearestStationDistanceMeters = dist,
                    gpsVerified = coords.isLiveGps && dist <= 200.0
                )
            }
        }
    }

    fun preselectStationById(stationId: String) {
        val match = uiState.value.stations.firstOrNull { it.id == stationId } ?: return
        selectStation(match)
    }

    fun pinNewStationAtCurrentGps(name: String, brand: FuelBrand) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val coords = locationService.getCurrentCoordinates()
            val created = stationRepository.addStationAtLocation(
                name = name,
                brand = brand,
                fuelGrades = listOf("PETROL", "DIESEL"),
                lat = coords.lat,
                lng = coords.lng
            )
            internalState.update {
                it.copy(
                    selectedStation = created,
                    nearestStationDistanceMeters = 0.0,
                    gpsVerified = coords.isLiveGps
                )
            }
        }
    }

    fun refreshNearestStation() {
        viewModelScope.launch {
            val perm = locationService.hasLocationPermission()
            val coords = locationService.getCurrentCoordinates()
            if (coords.isLiveGps) {
                stationRepository.discoverNearbyStations(coords.lat, coords.lng, force = false)
            }
            val stations = uiState.value.stations
            if (stations.isEmpty()) return@launch
            val nearest = stations.minByOrNull {
                LocationService.distanceMeters(coords.lat, coords.lng, it.lat, it.lng)
            } ?: return@launch
            val dist = LocationService.distanceMeters(coords.lat, coords.lng, nearest.lat, nearest.lng)
            internalState.update {
                it.copy(
                    hasLocationPermission = perm,
                    selectedStation = nearest,
                    nearestStationDistanceMeters = dist,
                    gpsVerified = coords.isLiveGps && dist <= 200.0
                )
            }
        }
    }

    fun runSampleOcr(sampleType: ScanMode) {
        setMode(sampleType)
        val lines = when (sampleType) {
            ScanMode.RECEIPT -> listOf(
                OcrTextLine("INDIAN OIL CORPORATION LTD", 20f, 10f, 360f, 30f),
                OcrTextLine("PRODUCT :", 20f, 50f, 140f, 70f),
                OcrTextLine("XP95", 220f, 51f, 300f, 71f),
                OcrTextLine("RATE/LTR", 20f, 82f, 140f, 102f),
                OcrTextLine("109.90", 220f, 83f, 310f, 103f),
                OcrTextLine("VOLUME(L)", 20f, 114f, 150f, 134f),
                OcrTextLine("13.19", 220f, 115f, 310f, 135f),
                OcrTextLine("TOTAL AMOUNT", 20f, 146f, 170f, 166f),
                OcrTextLine("1,450.00", 210f, 147f, 320f, 167f)
            )
            ScanMode.PUMP_METER -> listOf(OcrTextLine("DENSITY 747.6 KG/M3", 20f, 24f, 290f, 48f))
            ScanMode.ODOMETER -> {
                val nextOdo = ((uiState.value.lastVehicleOdometer ?: 45000.0) + 492.0).toInt()
                listOf(
                    OcrTextLine("TRIP A 492.4", 20f, 12f, 190f, 32f),
                    OcrTextLine("ODO $nextOdo", 20f, 52f, 230f, 80f)
                )
            }
            ScanMode.MANUAL -> emptyList()
        }
        onOcrLinesCaptured(lines, localImagePath = null, latencyMs = 142L)
    }

    fun onOcrLinesCaptured(lines: List<OcrTextLine>, localImagePath: String?, latencyMs: Long) {
        viewModelScope.launch {
            val mode = internalState.value.mode
            val parseResult: ReceiptParseResult = when (mode) {
                ScanMode.RECEIPT -> receiptParser.parseReceipt(lines)
                ScanMode.PUMP_METER -> {
                    val meter = sevenSegmentRecognizer.recognizePumpMeter(lines)
                    receiptParser.parsePumpMeter(meter, lines)
                }
                ScanMode.ODOMETER -> receiptParser.parseOdometer(lines)
                ScanMode.MANUAL -> ReceiptParseResult()
            }

            val merged = internalState.value.draft.merge(parseResult)
            val densityMsg = anomalyEngine
                .checkDispenserDensity(merged.fuelGrade ?: internalState.value.fuelGrade, merged.dispenserDensity)
                ?.takeIf { it.isOutOfSpec }
                ?.message

            internalState.update { curr ->
                curr.copy(
                    draft = merged,
                    volumeText = merged.volumeLiters?.let(::formatDecimal) ?: curr.volumeText,
                    rateText = merged.pricePerLiter?.let(::formatDecimal) ?: curr.rateText,
                    totalText = merged.totalCost?.let(::formatDecimal) ?: curr.totalText,
                    densityText = merged.dispenserDensity?.let { "%.1f".format(it) } ?: curr.densityText,
                    odometerText = merged.odometer?.let { "%.0f".format(it) } ?: curr.odometerText,
                    fuelGrade = merged.fuelGrade ?: curr.fuelGrade,
                    localReceiptUri = localImagePath ?: curr.localReceiptUri,
                    lastOcrLatencyMs = latencyMs,
                    densityAlertMessage = densityMsg,
                    isScanning = false,
                    savedFeedback = null
                )
            }
        }
    }

    fun applySuggestedCorrection() {
        val draft = internalState.value.draft
        val field = draft.correctedField ?: return
        val value = draft.suggestedCorrectionValue ?: return
        val formatted = formatDecimal(value)
        internalState.update { curr ->
            when (field) {
                CrossValidationField.VOLUME -> curr.copy(
                    volumeText = formatted,
                    draft = draft.copy(volumeLiters = value, confidence = ParseConfidence.HIGH, correctedField = null, suggestedCorrectionValue = null)
                )
                CrossValidationField.RATE -> curr.copy(
                    rateText = formatted,
                    draft = draft.copy(pricePerLiter = value, confidence = ParseConfidence.HIGH, correctedField = null, suggestedCorrectionValue = null)
                )
                CrossValidationField.TOTAL -> curr.copy(
                    totalText = formatted,
                    draft = draft.copy(totalCost = value, confidence = ParseConfidence.HIGH, correctedField = null, suggestedCorrectionValue = null)
                )
            }
        }
    }

    fun onTriadInputChanged(field: TriadField, newValue: String) {
        editedOrder.remove(field)
        editedOrder.add(field)
        if (editedOrder.size > 2) editedOrder.removeAt(0)

        internalState.update { curr ->
            var vText = if (field == TriadField.VOLUME) newValue else curr.volumeText
            var rText = if (field == TriadField.RATE) newValue else curr.rateText
            var tText = if (field == TriadField.TOTAL) newValue else curr.totalText

            val v = vText.replace(",", "").toDoubleOrNull()
            val r = rText.replace(",", "").toDoubleOrNull()
            val t = tText.replace(",", "").toDoubleOrNull()

            if (editedOrder.size == 2) {
                val target = TriadField.entries.first { it !in editedOrder }
                when (target) {
                    TriadField.TOTAL -> if (v != null && r != null && v > 0 && r > 0) tText = formatDecimal(v * r)
                    TriadField.VOLUME -> if (t != null && r != null && r > 0) vText = formatDecimal(t / r)
                    TriadField.RATE -> if (t != null && v != null && v > 0) rText = formatDecimal(t / v)
                }
            }
            curr.copy(volumeText = vText, rateText = rText, totalText = tText, errorMessage = null)
        }
    }

    fun onDensityChanged(value: String) {
        val densityVal = value.toDoubleOrNull()
        val msg = anomalyEngine
            .checkDispenserDensity(internalState.value.fuelGrade, densityVal)
            ?.takeIf { it.isOutOfSpec }
            ?.message
        internalState.update { it.copy(densityText = value, densityAlertMessage = msg) }
    }

    fun onOdometerChanged(value: String) {
        internalState.update { it.copy(odometerText = value, errorMessage = null) }
    }

    fun onFuelGradeChanged(grade: String) {
        val densityVal = internalState.value.densityText.toDoubleOrNull()
        val msg = anomalyEngine
            .checkDispenserDensity(grade, densityVal)
            ?.takeIf { it.isOutOfSpec }
            ?.message
        internalState.update { it.copy(fuelGrade = grade, densityAlertMessage = msg) }
    }

    fun onFillTypeChanged(fillType: FillType) {
        internalState.update { it.copy(fillType = fillType) }
    }

    fun onDrivingModeChanged(mode: DrivingMode) {
        internalState.update { it.copy(drivingMode = mode) }
    }

    fun onMissedPreviousToggled(missed: Boolean) {
        internalState.update { it.copy(missedPrevious = missed) }
    }

    fun onNotesChanged(notes: String) {
        internalState.update { it.copy(notes = notes) }
    }

    fun setScanning(scanning: Boolean) {
        internalState.update { it.copy(isScanning = scanning) }
    }

    fun saveLog() {
        val state = uiState.value
        val vehicleId = state.selectedVehicleId ?: run {
            internalState.update { it.copy(errorMessage = "Please add a vehicle in Garage first.") }
            return
        }
        val odometer = state.odometerText.replace(",", "").toDoubleOrNull()
        val volume = state.volumeText.replace(",", "").toDoubleOrNull()
        val rate = state.rateText.replace(",", "").toDoubleOrNull()
        val total = state.totalText.replace(",", "").toDoubleOrNull()

        if (odometer == null || odometer <= 0.0 || volume == null || volume <= 0.0 || rate == null || rate <= 0.0) {
            internalState.update { it.copy(errorMessage = "Enter valid Odometer, Litres, and Rate/L to save.") }
            return
        }
        val resolvedTotal = total ?: (round(volume * rate * 100.0) / 100.0)
        val density = state.densityText.toDoubleOrNull()

        viewModelScope.launch {
            val saved = refuelRepository.saveRefuelLog(
                RefuelLog(
                    id = UUID.randomUUID().toString(),
                    userId = "",
                    vehicleId = vehicleId,
                    stationId = state.selectedStation?.id,
                    odometer = odometer,
                    volumeLiters = volume,
                    pricePerLiter = rate,
                    totalCost = resolvedTotal,
                    fuelGrade = state.fuelGrade,
                    fillType = state.fillType,
                    missedPrevious = state.missedPrevious,
                    drivingMode = state.drivingMode,
                    dispenserDensity = density,
                    ocrVerified = state.draft.ocrVerified,
                    gpsVerified = state.gpsVerified,
                    localImageUri = state.localReceiptUri,
                    notes = state.notes.takeIf { it.isNotBlank() }
                )
            )

            val prevStation = saved.previousStationId?.let { prevId ->
                state.stations.firstOrNull { it.id == prevId }
            }
            val diagnosis = anomalyEngine.diagnoseMileageDrop(saved, prevStation)
            val mileageStr = saved.calculatedMileage?.let { "%.2f km/L".format(it) } ?: "Baseline started"

            editedOrder.clear()
            internalState.update {
                it.copy(
                    draft = ScanDraft(),
                    volumeText = "",
                    rateText = "",
                    totalText = "",
                    densityText = "",
                    odometerText = "",
                    notes = "",
                    missedPrevious = false,
                    localReceiptUri = null,
                    savedFeedback = "Saved ($mileageStr)",
                    anomalyDiagnosis = diagnosis,
                    errorMessage = null
                )
            }
        }
    }

    private fun formatDecimal(value: Double): String = "%.2f".format(value)
}

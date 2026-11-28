package com.truetank.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.truetank.app.data.local.DatabaseSeeder
import com.truetank.app.domain.engine.AnomalyEngine
import com.truetank.app.domain.engine.FqiEngine
import com.truetank.app.domain.model.DrivingMode
import com.truetank.app.domain.model.MaintenanceExpense
import com.truetank.app.domain.model.RefuelLog
import com.truetank.app.domain.model.Station
import com.truetank.app.domain.model.Vehicle
import com.truetank.app.domain.repository.MaintenanceRepository
import com.truetank.app.domain.repository.RefuelRepository
import com.truetank.app.domain.repository.StationRepository
import com.truetank.app.domain.repository.VehicleRepository
import com.truetank.app.ui.components.LineChartPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class StationPersonalRank(
    val station: Station,
    val avgMileageKmpl: Double,
    val fillCount: Int
)

data class DashboardUiState(
    val isReady: Boolean = false,
    val vehicles: List<Vehicle> = emptyList(),
    val selectedVehicle: Vehicle? = null,
    val lastMileageKmpl: Double? = null,
    val rollingBaselineKmpl: Double? = null,
    val personalBestKmpl: Double? = null,
    val cityAvgKmpl: Double? = null,
    val highwayAvgKmpl: Double? = null,
    val mixedAvgKmpl: Double? = null,
    val totalDistanceKm: Double = 0.0,
    val runningCostPerKm: Double? = null,
    val estimatedTankRangeKm: Double? = null,
    val nextPitstopOdometerKm: Double? = null,
    val latestFuelRate: Double = 102.86,
    val monthlyFuelSpend: Double = 0.0,
    val totalFuelSpend: Double = 0.0,
    val totalMaintenanceSpend: Double = 0.0,
    val totalTco: Double = 0.0,
    val mileageChartPoints: List<LineChartPoint> = emptyList(),
    val priceTrend: List<Double> = emptyList(),
    val bestBunks: List<StationPersonalRank> = emptyList(),
    val worstBunks: List<StationPersonalRank> = emptyList(),
    val activeAnomaly: AnomalyEngine.MileageAnomalyDiagnosis? = null,
    val recentLogs: List<RefuelLog> = emptyList(),
    val stationMap: Map<String, Station> = emptyMap()
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val databaseSeeder: DatabaseSeeder,
    private val vehicleRepository: VehicleRepository,
    private val refuelRepository: RefuelRepository,
    private val stationRepository: StationRepository,
    private val maintenanceRepository: MaintenanceRepository,
    private val fqiEngine: FqiEngine,
    private val anomalyEngine: AnomalyEngine
) : ViewModel() {

    private val selectedVehicleId = MutableStateFlow<String?>(null)

    val uiState: StateFlow<DashboardUiState> = combine(
        databaseSeeder.isSeeded,
        vehicleRepository.observeActiveVehicles(),
        refuelRepository.observeActiveLogs(),
        stationRepository.observeAllStations(),
        maintenanceRepository.observeAllExpenses(),
        selectedVehicleId
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val ready = values[0] as Boolean
        @Suppress("UNCHECKED_CAST")
        val vehicles = values[1] as List<Vehicle>
        @Suppress("UNCHECKED_CAST")
        val allLogs = values[2] as List<RefuelLog>
        @Suppress("UNCHECKED_CAST")
        val stations = values[3] as List<Station>
        @Suppress("UNCHECKED_CAST")
        val allExpenses = values[4] as List<MaintenanceExpense>
        val chosenVehId = values[5] as String?

        val vehicle = chosenVehId?.let { id -> vehicles.firstOrNull { it.id == id } }
            ?: vehicles.firstOrNull { it.isPrimary }
            ?: vehicles.firstOrNull()

        val stationMap = stations.associateBy { it.id }
        val vehicleLogs = if (vehicle != null) {
            allLogs.filter { it.vehicleId == vehicle.id }.sortedBy { it.loggedAt }
        } else {
            emptyList()
        }
        val vehicleExpenses = if (vehicle != null) {
            allExpenses.filter { it.vehicleId == vehicle.id }
        } else {
            emptyList()
        }

        val withMileage = vehicleLogs.filter { it.calculatedMileage != null }
        val lastMileage = withMileage.lastOrNull()?.calculatedMileage
        val personalBest = withMileage.maxOfOrNull { it.calculatedMileage ?: 0.0 }
        val baseline = fqiEngine.computeTrimmedMean(withMileage.takeLast(15).mapNotNull { it.calculatedMileage })
            ?: vehicle?.baselineMixedKmpl

        fun modeAvg(mode: DrivingMode): Double? {
            val vals = withMileage.filter { it.drivingMode == mode }.mapNotNull { it.calculatedMileage }
            return if (vals.isNotEmpty()) vals.average() else vehicle?.configuredBaselineFor(mode)
        }

        val totalDistance = vehicleLogs.sumOf { it.distanceDriven ?: 0.0 }
        val totalFuelCost = vehicleLogs.sumOf { it.totalCost }
        val totalMaintCost = vehicleExpenses.sumOf { it.cost }
        val totalTco = totalFuelCost + totalMaintCost
        val runningCostPerKm = if (totalDistance > 0.0) totalFuelCost / totalDistance else null

        val thirtyDaysAgo = System.currentTimeMillis() - 30L * 86_400_000L
        val monthlyFuel = vehicleLogs.filter { it.loggedAt >= thirtyDaysAgo }.sumOf { it.totalCost }

        val dateFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
        val chartPoints = withMileage.takeLast(12).map { log ->
            val st = log.previousStationId?.let { stationMap[it] }
            val brandLabel = st?.brand?.name ?: "Tank"
            val stLabel = st?.name ?: "Station"
            LineChartPoint(
                label = brandLabel,
                value = log.calculatedMileage ?: 0.0,
                deltaPct = log.baselineDeltaPct,
                detailText = "${dateFmt.format(Date(log.loggedAt))} • $stLabel (${log.fuelGrade})"
            )
        }

        val priceTrend = vehicleLogs.takeLast(12).map { it.pricePerLiter }

        val rankedBunks = vehicleLogs
            .filter { it.calculatedMileage != null && it.previousStationId != null }
            .groupBy { it.previousStationId!! }
            .mapNotNull { (stId, logsAtStation) ->
                val st = stationMap[stId] ?: return@mapNotNull null
                val avg = logsAtStation.mapNotNull { it.calculatedMileage }.average()
                StationPersonalRank(st, avg, logsAtStation.size)
            }
            .sortedByDescending { it.avgMileageKmpl }

        val latestDrop = withMileage.reversed().firstOrNull { (it.baselineDeltaPct ?: 0.0) <= -10.0 }
        val activeAnomaly = latestDrop?.let { drop ->
            anomalyEngine.diagnoseMileageDrop(
                log = drop,
                attributedStation = drop.previousStationId?.let { stationMap[it] }
            )
        }

        val effectiveKmpl = baseline ?: lastMileage
        val fullTankRangeKm = if (vehicle != null && effectiveKmpl != null) {
            vehicle.tankCapacityLiters * effectiveKmpl
        } else {
            null
        }
        val lastLog = vehicleLogs.lastOrNull()
        val nextPitstopOdo = if (vehicle != null && effectiveKmpl != null && lastLog != null) {
            val reserveL = if (vehicle.stylePreset.isTwoWheeler) 2.5 else 7.0
            val safeUsableL = (vehicle.tankCapacityLiters - reserveL).coerceAtLeast(vehicle.tankCapacityLiters * 0.75)
            lastLog.odometer + safeUsableL * effectiveKmpl
        } else {
            null
        }

        DashboardUiState(
            isReady = ready,
            vehicles = vehicles,
            selectedVehicle = vehicle,
            lastMileageKmpl = lastMileage,
            rollingBaselineKmpl = baseline,
            personalBestKmpl = personalBest,
            cityAvgKmpl = modeAvg(DrivingMode.CITY),
            highwayAvgKmpl = modeAvg(DrivingMode.HIGHWAY),
            mixedAvgKmpl = modeAvg(DrivingMode.MIXED),
            totalDistanceKm = totalDistance,
            runningCostPerKm = runningCostPerKm,
            estimatedTankRangeKm = fullTankRangeKm,
            nextPitstopOdometerKm = nextPitstopOdo,
            latestFuelRate = vehicleLogs.lastOrNull()?.pricePerLiter ?: 102.86,
            monthlyFuelSpend = monthlyFuel,
            totalFuelSpend = totalFuelCost,
            totalMaintenanceSpend = totalMaintCost,
            totalTco = totalTco,
            mileageChartPoints = chartPoints,
            priceTrend = priceTrend,
            bestBunks = rankedBunks.take(3),
            worstBunks = rankedBunks.reversed().take(3),
            activeAnomaly = activeAnomaly,
            recentLogs = vehicleLogs.reversed(),
            stationMap = stationMap
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    fun selectVehicle(vehicleId: String) {
        selectedVehicleId.value = vehicleId
    }

    fun softDeleteLog(logId: String) {
        viewModelScope.launch {
            refuelRepository.softDeleteLog(logId)
        }
    }
}

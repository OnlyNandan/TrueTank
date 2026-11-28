package com.truetank.app.ui.garage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.GsonBuilder
import com.truetank.app.domain.csv.FuelioCsvCodec
import com.truetank.app.domain.model.MaintenanceCategory
import com.truetank.app.domain.model.MaintenanceExpense
import com.truetank.app.domain.model.RefuelLog
import com.truetank.app.domain.model.Vehicle
import com.truetank.app.domain.model.VehicleStylePreset
import com.truetank.app.domain.model.VehicleType
import com.truetank.app.domain.repository.MaintenanceRepository
import com.truetank.app.domain.repository.RefuelRepository
import com.truetank.app.domain.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class GarageUiState(
    val vehicles: List<Vehicle> = emptyList(),
    val deletedVehicles: List<Vehicle> = emptyList(),
    val deletedLogs: List<RefuelLog> = emptyList(),
    val allLogs: List<RefuelLog> = emptyList(),
    val expenses: List<MaintenanceExpense> = emptyList(),
    val importPreview: FuelioCsvCodec.FuelioImportPreview? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class GarageViewModel @Inject constructor(
    private val vehicleRepository: VehicleRepository,
    private val refuelRepository: RefuelRepository,
    private val maintenanceRepository: MaintenanceRepository,
    private val fuelioCsvCodec: FuelioCsvCodec
) : ViewModel() {

    private val importPreview = MutableStateFlow<FuelioCsvCodec.FuelioImportPreview?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val gson = GsonBuilder().setPrettyPrinting().create()

    val uiState: StateFlow<GarageUiState> = combine(
        vehicleRepository.observeActiveVehicles(),
        vehicleRepository.observeDeletedVehicles(),
        refuelRepository.observeDeletedLogs(),
        refuelRepository.observeActiveLogs(),
        maintenanceRepository.observeAllExpenses(),
        importPreview,
        statusMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        GarageUiState(
            vehicles = values[0] as List<Vehicle>,
            deletedVehicles = values[1] as List<Vehicle>,
            deletedLogs = values[2] as List<RefuelLog>,
            allLogs = values[3] as List<RefuelLog>,
            expenses = values[4] as List<MaintenanceExpense>,
            importPreview = values[5] as FuelioCsvCodec.FuelioImportPreview?,
            statusMessage = values[6] as String?
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GarageUiState())

    fun addVehicle(
        name: String,
        make: String,
        model: String,
        year: Int,
        type: VehicleType,
        fuelTypes: List<String>,
        tankCapacity: Double,
        stylePreset: VehicleStylePreset = VehicleStylePreset.defaultFor(type),
        paintColorHex: Long = 0xFF10B981L
    ) {
        viewModelScope.launch {
            vehicleRepository.saveVehicle(
                Vehicle(
                    id = UUID.randomUUID().toString(),
                    userId = "",
                    name = name,
                    make = make,
                    model = model,
                    year = year,
                    vehicleType = type,
                    fuelTypes = fuelTypes,
                    tankCapacityLiters = tankCapacity,
                    isPrimary = uiState.value.vehicles.isEmpty(),
                    stylePreset = stylePreset,
                    paintColorHex = paintColorHex
                )
            )
            statusMessage.value = "Added $name to Garage"
        }
    }

    fun updateVehicleShowroom(
        vehicleId: String,
        stylePreset: VehicleStylePreset,
        paintColorHex: Long
    ) {
        val current = uiState.value.vehicles.firstOrNull { it.id == vehicleId } ?: return
        viewModelScope.launch {
            vehicleRepository.saveVehicle(
                current.copy(
                    stylePreset = stylePreset,
                    paintColorHex = paintColorHex,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun setPrimaryVehicle(vehicleId: String) {
        viewModelScope.launch {
            vehicleRepository.setPrimaryVehicle(vehicleId)
        }
    }

    fun softDeleteVehicle(vehicleId: String) {
        viewModelScope.launch {
            vehicleRepository.softDeleteVehicle(vehicleId)
            statusMessage.value = "Vehicle moved to 30-day Trash Bin"
        }
    }

    fun restoreVehicle(vehicleId: String) {
        viewModelScope.launch {
            vehicleRepository.restoreVehicle(vehicleId)
            statusMessage.value = "Vehicle restored"
        }
    }

    fun restoreLog(logId: String) {
        viewModelScope.launch {
            refuelRepository.restoreLog(logId)
            statusMessage.value = "Refuel log restored"
        }
    }

    fun addMaintenanceExpense(
        vehicleId: String,
        category: MaintenanceCategory,
        cost: Double,
        odometer: Double?,
        dueInDays: Long?,
        notes: String?
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            maintenanceRepository.saveExpense(
                MaintenanceExpense(
                    id = UUID.randomUUID().toString(),
                    vehicleId = vehicleId,
                    userId = "",
                    category = category,
                    cost = cost,
                    odometer = odometer,
                    nextDueDate = dueInDays?.let { now + it * 86_400_000L },
                    notes = notes
                )
            )
            statusMessage.value = "Logged ${category.name} expense"
        }
    }

    fun renewExpenseOneYear(expense: MaintenanceExpense) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            maintenanceRepository.saveExpense(
                expense.copy(
                    nextDueDate = now + 365L * 86_400_000L,
                    expenseDate = now
                )
            )
            statusMessage.value = "Renewed ${expense.category.name} reminder (+1 year)"
        }
    }

    fun previewFuelioCsv(csvContent: String) {
        val preview = fuelioCsvCodec.parseFuelioCsv(csvContent)
        if (preview.rows.isEmpty()) {
            statusMessage.value = "No valid Fuelio log rows found in CSV."
        } else {
            importPreview.value = preview
        }
    }

    fun dismissImportPreview() {
        importPreview.value = null
    }

    fun confirmImport(targetVehicleId: String) {
        val preview = importPreview.value ?: return
        viewModelScope.launch {
            val logs = fuelioCsvCodec.toRefuelLogs(
                preview = preview,
                userId = uiState.value.vehicles.firstOrNull()?.userId.orEmpty(),
                vehicleId = targetVehicleId
            )
            refuelRepository.importLogs(targetVehicleId, logs)
            importPreview.value = null
            statusMessage.value = "Imported ${logs.size} Fuelio logs and recalculated mileage"
        }
    }

    fun buildExportCsv(): String {
        val primary = uiState.value.vehicles.firstOrNull { it.isPrimary }
            ?: uiState.value.vehicles.firstOrNull()
            ?: return ""
        val logs = uiState.value.allLogs.filter { it.vehicleId == primary.id }
        return fuelioCsvCodec.exportToFuelioCsv(primary, logs)
    }

    fun buildFullJsonBackup(): String {
        val payload = mapOf(
            "exported_at" to System.currentTimeMillis(),
            "vehicles" to uiState.value.vehicles,
            "refuel_logs" to uiState.value.allLogs,
            "maintenance_expenses" to uiState.value.expenses
        )
        return gson.toJson(payload)
    }

    fun clearStatus() {
        statusMessage.value = null
    }
}

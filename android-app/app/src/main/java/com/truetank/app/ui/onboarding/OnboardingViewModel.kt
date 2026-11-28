package com.truetank.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.truetank.app.data.local.OnboardingPreferences
import com.truetank.app.data.location.LocationService
import com.truetank.app.domain.model.Vehicle
import com.truetank.app.domain.model.VehicleStylePreset
import com.truetank.app.domain.model.VehicleType
import com.truetank.app.domain.repository.StationRepository
import com.truetank.app.domain.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class OnboardingUiState(
    val vehicleName: String = "",
    val vehicleType: VehicleType = VehicleType.BIKE,
    val stylePreset: VehicleStylePreset = VehicleStylePreset.ADV_BIKE,
    val paintColorHex: Long = 0xFF8C7A6BL,
    val fuelType: String = "PETROL",
    val tankCapacityText: String = "17",
    val addCustomVehicle: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val isFinishing: Boolean = false
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val onboardingPreferences: OnboardingPreferences,
    private val vehicleRepository: VehicleRepository,
    private val stationRepository: StationRepository,
    private val locationService: LocationService
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(hasLocationPermission = locationService.hasLocationPermission())
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun setVehicleName(name: String) = _uiState.update {
        it.copy(vehicleName = name, addCustomVehicle = name.isNotBlank())
    }

    fun setVehicleType(type: VehicleType) = _uiState.update {
        val defaultTank = when (type) {
            VehicleType.BIKE, VehicleType.SCOOTER -> "14"
            VehicleType.SUV -> "55"
            else -> "45"
        }
        it.copy(
            vehicleType = type,
            stylePreset = VehicleStylePreset.defaultFor(type),
            tankCapacityText = defaultTank
        )
    }

    fun setStylePreset(preset: VehicleStylePreset) = _uiState.update {
        val mappedType = when (preset) {
            VehicleStylePreset.ADV_BIKE, VehicleStylePreset.CRUISER_BIKE, VehicleStylePreset.SPORT_BIKE -> VehicleType.BIKE
            VehicleStylePreset.SCOOTER -> VehicleType.SCOOTER
            VehicleStylePreset.SUV -> VehicleType.SUV
            VehicleStylePreset.CAR_HATCH -> VehicleType.CAR
        }
        val defaultTank = when (preset) {
            VehicleStylePreset.SCOOTER -> "6"
            VehicleStylePreset.ADV_BIKE, VehicleStylePreset.CRUISER_BIKE, VehicleStylePreset.SPORT_BIKE -> "14"
            VehicleStylePreset.SUV -> "55"
            VehicleStylePreset.CAR_HATCH -> "45"
        }
        it.copy(stylePreset = preset, vehicleType = mappedType, tankCapacityText = defaultTank)
    }

    fun setPaintColorHex(hex: Long) = _uiState.update { it.copy(paintColorHex = hex) }

    fun setFuelType(fuel: String) = _uiState.update { it.copy(fuelType = fuel) }

    fun setTankCapacity(text: String) = _uiState.update { it.copy(tankCapacityText = text) }

    fun setAddCustomVehicle(enabled: Boolean) = _uiState.update { it.copy(addCustomVehicle = enabled) }

    fun updatePermissions(locationGranted: Boolean, cameraGranted: Boolean) {
        _uiState.update {
            it.copy(hasLocationPermission = locationGranted, hasCameraPermission = cameraGranted)
        }
        if (locationGranted) {
            viewModelScope.launch {
                val coords = locationService.getCurrentCoordinates()
                if (coords.isLiveGps) {
                    stationRepository.discoverNearbyStations(coords.lat, coords.lng)
                }
            }
        }
    }

    fun completeOnboarding() {
        val state = _uiState.value
        if (state.isFinishing) return
        _uiState.update { it.copy(isFinishing = true) }

        viewModelScope.launch {
            if (state.addCustomVehicle && state.vehicleName.isNotBlank()) {
                val cap = state.tankCapacityText.toDoubleOrNull()?.coerceAtLeast(5.0) ?: 45.0
                val baseline = when (state.vehicleType) {
                    VehicleType.BIKE, VehicleType.SCOOTER -> 32.0
                    VehicleType.SUV -> 14.5
                    else -> if (state.fuelType == "DIESEL") 19.0 else 16.5
                }
                vehicleRepository.saveVehicle(
                    Vehicle(
                        id = UUID.randomUUID().toString(),
                        userId = "",
                        name = state.vehicleName.trim(),
                        make = "My",
                        model = state.vehicleName.trim(),
                        year = 2025,
                        vehicleType = state.vehicleType,
                        fuelTypes = listOf(state.fuelType),
                        tankCapacityLiters = cap,
                        baselineMixedKmpl = baseline,
                        isPrimary = true,
                        stylePreset = state.stylePreset,
                        paintColorHex = state.paintColorHex
                    )
                )
            }
            if (locationService.hasLocationPermission()) {
                val coords = locationService.getCurrentCoordinates()
                if (coords.isLiveGps) {
                    stationRepository.discoverNearbyStations(coords.lat, coords.lng)
                }
            }
            onboardingPreferences.markCompleted()
        }
    }
}


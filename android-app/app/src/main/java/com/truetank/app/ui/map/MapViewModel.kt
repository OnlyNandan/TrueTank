package com.truetank.app.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.truetank.app.data.local.DatabaseSeeder
import com.truetank.app.data.location.Coordinates
import com.truetank.app.data.location.LocationService
import com.truetank.app.domain.engine.AnomalyEngine
import com.truetank.app.domain.model.CocoStatus
import com.truetank.app.domain.model.Station
import com.truetank.app.domain.model.StationAmenities
import com.truetank.app.domain.model.StationPrice
import com.truetank.app.domain.model.StationVerification
import com.truetank.app.domain.model.VerificationType
import com.truetank.app.domain.repository.StationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class MapFilterChip(val label: String) {
    ALL_COCO("COCO"),
    VERIFIED_COCO("Verified"),
    TOP_QUALITY("FQI 80+"),
    CHEAPEST_NEARBY("Cheapest"),
    DIESEL_STATIONS("Diesel"),
    HIGH_OCTANE("XP95+"),
    CLEAN_WASHROOMS("Washroom"),
    OPEN_24X7("24/7"),
    AIR_NITROGEN("Air/N₂"),
    CNG("CNG")
}

enum class HighwayCorridor(val code: String?, val label: String, val centerLat: Double, val centerLng: Double) {
    ALL(null, "All Roads", 12.9716, 77.5946),
    NH_275("NH-275", "NH-275 Bengaluru–Mysuru", 12.65, 77.15),
    NH_44("NH-44", "NH-44 Bengaluru–Hyderabad", 13.65, 77.65),
    NH_48("NH-48", "NH-48 Bengaluru–Chennai", 12.92, 78.20)
}

data class MapUiState(
    val isReady: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val allStations: List<Station> = emptyList(),
    val filteredStations: List<Station> = emptyList(),
    val nearestStation: Station? = null,
    val latestPrices: Map<String, List<StationPrice>> = emptyMap(),
    val selectedFilters: Set<MapFilterChip> = emptySet(),
    val selectedCorridor: HighwayCorridor = HighwayCorridor.ALL,
    val searchQuery: String = "",
    val selectedStation: Station? = null,
    val selectedStationVerifications: List<StationVerification> = emptyList(),
    val userCoords: Coordinates = Coordinates(12.9716, 77.5946, isLiveGps = false),
    val isDiscoveringPumps: Boolean = false,
    val actionMessage: String? = null,
    val actionError: String? = null,
    val showPitstopSheet: Boolean = false
)

@HiltViewModel
class MapViewModel @Inject constructor(
    private val stationRepository: StationRepository,
    private val databaseSeeder: DatabaseSeeder,
    private val locationService: LocationService,
    private val anomalyEngine: AnomalyEngine
) : ViewModel() {

    private val selectedFilters = MutableStateFlow<Set<MapFilterChip>>(emptySet())
    private val selectedCorridor = MutableStateFlow(HighwayCorridor.ALL)
    private val searchQuery = MutableStateFlow("")
    private val selectedStationId = MutableStateFlow<String?>(null)
    private val userCoords = MutableStateFlow(Coordinates(12.9716, 77.5946, isLiveGps = false))
    private val hasPerm = MutableStateFlow(locationService.hasLocationPermission())
    private val isDiscovering = MutableStateFlow(false)
    private val bannerState = MutableStateFlow<Pair<String?, String?>>(null to null)
    private val showPitstopSheet = MutableStateFlow(false)
    private val selectedVerifications = MutableStateFlow<List<StationVerification>>(emptyList())

    val uiState: StateFlow<MapUiState> = combine(
        databaseSeeder.isSeeded,
        hasPerm,
        stationRepository.observeAllStations(),
        stationRepository.observeAllLatestPrices(),
        selectedFilters,
        selectedCorridor,
        searchQuery,
        selectedStationId,
        userCoords,
        isDiscovering,
        bannerState,
        showPitstopSheet,
        selectedVerifications
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val ready = values[0] as Boolean
        val perm = values[1] as Boolean
        @Suppress("UNCHECKED_CAST")
        val stations = values[2] as List<Station>
        @Suppress("UNCHECKED_CAST")
        val prices = values[3] as Map<String, List<StationPrice>>
        @Suppress("UNCHECKED_CAST")
        val filters = values[4] as Set<MapFilterChip>
        val corridor = values[5] as HighwayCorridor
        val query = values[6] as String
        val selId = values[7] as String?
        val coords = values[8] as Coordinates
        val discovering = values[9] as Boolean
        @Suppress("UNCHECKED_CAST")
        val banner = values[10] as Pair<String?, String?>
        val pitstopOpen = values[11] as Boolean
        @Suppress("UNCHECKED_CAST")
        val verifs = values[12] as List<StationVerification>

        val filtered = applyFilters(stations, prices, filters, corridor, query, coords)
        val selected = selId?.let { id -> stations.firstOrNull { it.id == id } }
        val nearest = filtered.minByOrNull {
            LocationService.distanceMeters(coords.lat, coords.lng, it.lat, it.lng)
        }

        MapUiState(
            isReady = ready,
            hasLocationPermission = perm,
            allStations = stations,
            filteredStations = filtered,
            nearestStation = nearest,
            latestPrices = prices,
            selectedFilters = filters,
            selectedCorridor = corridor,
            searchQuery = query,
            selectedStation = selected,
            selectedStationVerifications = verifs,
            userCoords = coords,
            isDiscoveringPumps = discovering,
            actionMessage = banner.first,
            actionError = banner.second,
            showPitstopSheet = pitstopOpen
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MapUiState())

    init {
        if (locationService.hasLocationPermission()) {
            startLocationTracking()
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        hasPerm.value = granted || locationService.hasLocationPermission()
        if (hasPerm.value) {
            startLocationTracking()
        }
    }

    private fun startLocationTracking() {
        viewModelScope.launch {
            val initial = locationService.getCurrentCoordinates()
            userCoords.value = initial
            if (initial.isLiveGps) {
                discoverAround(initial.lat, initial.lng, force = false)
            }
            locationService.observeLocationUpdates().collect { coords ->
                userCoords.value = coords
            }
        }
    }

    fun refreshUserLocationAndPumps(forceDiscovery: Boolean = true) {
        hasPerm.value = locationService.hasLocationPermission()
        viewModelScope.launch {
            val coords = locationService.getCurrentCoordinates()
            userCoords.value = coords
            if (coords.isLiveGps) {
                discoverAround(coords.lat, coords.lng, force = forceDiscovery)
            }
        }
    }

    fun discoverAround(lat: Double, lng: Double, force: Boolean) {
        viewModelScope.launch {
            isDiscovering.value = true
            val added = stationRepository.discoverNearbyStations(lat, lng, force = force)
            isDiscovering.value = false
            if (force) {
                bannerState.value = (if (added > 0) "Added $added fuel pump(s) in this area" else "All mapped pumps in this area are loaded") to null
            }
        }
    }

    fun toggleFilter(chip: MapFilterChip) {
        selectedFilters.update { curr ->
            if (chip in curr) curr - chip else curr + chip
        }
    }

    fun selectCorridor(corridor: HighwayCorridor) {
        selectedCorridor.value = corridor
        showPitstopSheet.value = corridor != HighwayCorridor.ALL
    }

    fun setPitstopSheetVisible(visible: Boolean) {
        showPitstopSheet.value = visible
    }

    fun onSearchQueryChanged(q: String) {
        searchQuery.value = q
    }

    fun selectStation(stationId: String?) {
        selectedStationId.value = stationId
        bannerState.value = null to null
        if (stationId != null) {
            viewModelScope.launch {
                stationRepository.observeVerificationsForStation(stationId).collect { list ->
                    if (selectedStationId.value == stationId) {
                        selectedVerifications.value = list
                    }
                }
            }
        } else {
            selectedVerifications.value = emptyList()
        }
    }

    fun clearBanner() {
        bannerState.value = null to null
    }

    fun reportFuelPrice(stationId: String, grade: String, price: Double) {
        viewModelScope.launch {
            stationRepository.reportFuelPrice(stationId, grade, price)
            bannerState.value = "Updated $grade price to ₹${"%.2f".format(price)}" to null
        }
    }

    fun upvotePrice(priceId: String) {
        viewModelScope.launch {
            stationRepository.upvotePrice(priceId)
            bannerState.value = "Price confirmed" to null
        }
    }

    fun toggleAmenity(station: Station, updatedAmenities: StationAmenities) {
        viewModelScope.launch {
            stationRepository.updateAmenities(station.id, updatedAmenities)
            val coords = locationService.getCurrentCoordinates()
            stationRepository.submitVerification(
                stationId = station.id,
                type = VerificationType.AMENITY_UPDATE,
                gpsLat = coords.lat,
                gpsLng = coords.lng,
                payloadJson = "{\"updated\":\"amenities\"}"
            )
            bannerState.value = "Amenities updated (+15 XP)" to null
        }
    }

    fun logDensityCheck(station: Station, fuelGrade: String, densityKgM3: Double) {
        viewModelScope.launch {
            val check = anomalyEngine.checkDispenserDensity(fuelGrade, densityKgM3)
            val coords = locationService.getCurrentCoordinates()
            val payload = "{\"grade\":\"$fuelGrade\",\"density\":$densityKgM3,\"out_of_spec\":${check?.isOutOfSpec == true}}"
            stationRepository.submitVerification(
                stationId = station.id,
                type = VerificationType.DENSITY_CHECK,
                gpsLat = coords.lat,
                gpsLng = coords.lng,
                payloadJson = payload
            )
            bannerState.value = (check?.message ?: "Density check logged (+25 XP)") to null
        }
    }

    fun reportShortFuel(station: Station, note: String) {
        viewModelScope.launch {
            val coords = locationService.getCurrentCoordinates()
            stationRepository.submitVerification(
                stationId = station.id,
                type = VerificationType.SHORT_FUEL_REPORT,
                gpsLat = coords.lat,
                gpsLng = coords.lng,
                payloadJson = "{\"note\":\"${note.replace("\"", "'")}\"}"
            )
            bannerState.value = "Short-fuel alert recorded (+20 XP)" to null
        }
    }

    fun submitCocoSignboardVerification(
        station: Station,
        type: VerificationType,
        photoLocalPath: String
    ) {
        viewModelScope.launch {
            val coords = locationService.getCurrentCoordinates()
            userCoords.value = coords
            val res = stationRepository.submitVerification(
                stationId = station.id,
                type = type,
                gpsLat = coords.lat,
                gpsLng = coords.lng,
                photoLocalPath = photoLocalPath,
                payloadJson = "{\"proof\":\"physical_signboard\"}"
            )
            res.onSuccess {
                val label = if (type == VerificationType.COCO_SIGNBOARD) {
                    "COCO signboard proof submitted (+50 XP)"
                } else {
                    "Divestment report submitted (+40 XP)"
                }
                bannerState.value = label to null
            }.onFailure { err ->
                bannerState.value = null to (err.message ?: "GPS verification failed")
            }
        }
    }

    private fun applyFilters(
        stations: List<Station>,
        prices: Map<String, List<StationPrice>>,
        filters: Set<MapFilterChip>,
        corridor: HighwayCorridor,
        query: String,
        coords: Coordinates
    ): List<Station> {
        var list = stations.filter { station ->
            val matchesQuery = query.isBlank() ||
                station.name.contains(query, ignoreCase = true) ||
                station.city.contains(query, ignoreCase = true) ||
                station.address.contains(query, ignoreCase = true) ||
                (station.highwayCode?.contains(query, ignoreCase = true) == true)

            val matchesCorridor = corridor.code == null || station.highwayCode == corridor.code

            val matchesChips = filters.all { chip ->
                when (chip) {
                    MapFilterChip.ALL_COCO -> station.cocoStatus.isCoco
                    MapFilterChip.VERIFIED_COCO -> station.cocoStatus == CocoStatus.COCO_VERIFIED
                    MapFilterChip.TOP_QUALITY -> station.fqiScore >= 80
                    MapFilterChip.CHEAPEST_NEARBY -> true
                    MapFilterChip.DIESEL_STATIONS -> station.fuelGrades.any { it.contains("DIESEL", true) || it.contains("HSD", true) }
                    MapFilterChip.HIGH_OCTANE -> station.fuelGrades.any {
                        it.contains("95") || it.contains("100") || it.contains("97") || it.contains("POWER") || it.contains("SPEED")
                    }
                    MapFilterChip.CLEAN_WASHROOMS -> station.amenities.cleanWashroom
                    MapFilterChip.OPEN_24X7 -> station.amenities.open24x7
                    MapFilterChip.AIR_NITROGEN -> station.amenities.freeAir || station.amenities.nitrogen
                    MapFilterChip.CNG -> station.amenities.cng || station.fuelGrades.any { it.equals("CNG", true) }
                }
            }
            matchesQuery && matchesCorridor && matchesChips
        }

        list = when {
            MapFilterChip.CHEAPEST_NEARBY in filters -> {
                val targetGrade = if (MapFilterChip.DIESEL_STATIONS in filters) "DIESEL" else "PETROL"
                list.sortedWith(
                    compareBy<Station> { st ->
                        prices[st.id]?.firstOrNull { it.fuelGrade == targetGrade }?.pricePerUnit ?: 999.0
                    }.thenBy { st ->
                        LocationService.distanceMeters(coords.lat, coords.lng, st.lat, st.lng)
                    }
                )
            }
            corridor != HighwayCorridor.ALL -> {
                list.sortedWith(
                    compareByDescending<Station> { it.cocoStatus.isCoco }
                        .thenByDescending { it.amenities.cleanWashroom }
                        .thenByDescending { it.fqiScore }
                )
            }
            coords.isLiveGps -> {
                list.sortedBy { LocationService.distanceMeters(coords.lat, coords.lng, it.lat, it.lng) }
            }
            else -> list.sortedByDescending { it.fqiScore }
        }
        return list
    }
}

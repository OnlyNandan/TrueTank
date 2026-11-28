package com.truetank.app.ui.map

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.truetank.app.data.location.LocationService
import com.truetank.app.domain.model.CocoStatus
import com.truetank.app.domain.model.Station
import com.truetank.app.ui.components.BrandBadge
import com.truetank.app.ui.components.CocoBadge
import com.truetank.app.ui.components.FqiRing
import com.truetank.app.ui.theme.CockpitMonoStyle
import com.truetank.app.ui.theme.CrimsonAccent
import com.truetank.app.ui.theme.ElectricBlueAccent
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.has
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.match
import org.maplibre.android.style.expressions.Expression.not
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.expressions.Expression.toString as exprToString
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textOffset
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val SOURCE_STATIONS = "truetank-stations-source"
private const val LAYER_CLUSTERS = "truetank-clusters"
private const val LAYER_CLUSTER_COUNT = "truetank-cluster-count"
private const val LAYER_STATION_HALO = "truetank-station-halo"
private const val LAYER_STATION_PINS = "truetank-station-pins"
private const val LAYER_STATION_LABELS = "truetank-station-labels"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onLogRefuelAtStation: (String) -> Unit = {},
    viewModel: MapViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalTrueTankColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    remember { MapLibre.getInstance(context) }
    val mapView = remember { MapView(context) }
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var corridorMenuOpen by remember { mutableStateOf(false) }

    val styleAsset = if (colors.isDark) "asset://map_style_dark.json" else "asset://map_style_light.json"

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            mapLibreMap = map
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(12.9716, 77.5946))
                .zoom(10.8)
                .build()

            map.setStyle(Style.Builder().fromUri(styleAsset)) { style ->
                installStationLayers(style, state.filteredStations)
            }

            map.addOnMapClickListener { point ->
                val screenPt = map.projection.toScreenLocation(point)
                val hits = map.queryRenderedFeatures(screenPt, LAYER_STATION_PINS)
                val feature = hits.firstOrNull()
                val stationId = feature?.getStringProperty("id")
                if (stationId != null) {
                    viewModel.selectStation(stationId)
                    true
                } else {
                    false
                }
            }
        }
    }

    LaunchedEffect(styleAsset, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        map.setStyle(Style.Builder().fromUri(styleAsset)) { style ->
            installStationLayers(style, state.filteredStations)
        }
    }

    LaunchedEffect(state.filteredStations, mapLibreMap) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        val source = style.getSourceAs<GeoJsonSource>(SOURCE_STATIONS)
        if (source != null) {
            source.setGeoJson(buildFeatureCollection(state.filteredStations))
        } else {
            installStationLayers(style, state.filteredStations)
        }
    }

    LaunchedEffect(state.selectedCorridor, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val c = state.selectedCorridor
        val zoom = if (c == HighwayCorridor.ALL) 10.8 else 8.6
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(c.centerLat, c.centerLng), zoom))
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        )

        // Top Search + Highway Pitstop Selector + Filter Chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = colors.surface.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, colors.border),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::onSearchQueryChanged,
                        placeholder = { Text("Search COCO, Shell, NH-275...", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Box {
                    Surface(
                        color = if (state.selectedCorridor != HighwayCorridor.ALL) ElectricBlueAccent else colors.surface.copy(alpha = 0.95f),
                        border = BorderStroke(1.dp, colors.border),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .clickable { corridorMenuOpen = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.AltRoute,
                                contentDescription = "Highway Pitstop Mode",
                                tint = if (state.selectedCorridor != HighwayCorridor.ALL) Color.White else EmeraldAccent
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = state.selectedCorridor.code ?: "Pitstop",
                                color = if (state.selectedCorridor != HighwayCorridor.ALL) Color.White else colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = corridorMenuOpen,
                        onDismissRequest = { corridorMenuOpen = false }
                    ) {
                        HighwayCorridor.entries.forEach { corridor ->
                            DropdownMenuItem(
                                text = { Text(corridor.label) },
                                onClick = {
                                    viewModel.selectCorridor(corridor)
                                    corridorMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MapFilterChip.entries.forEach { chip ->
                    FilterChip(
                        selected = chip in state.selectedFilters,
                        onClick = { viewModel.toggleFilter(chip) },
                        label = { Text(chip.label, fontSize = 11.sp) }
                    )
                }
            }

            (state.actionMessage ?: state.actionError)?.let { msg ->
                val isErr = state.actionError != null
                Surface(
                    color = (if (isErr) CrimsonAccent else EmeraldAccent).copy(alpha = 0.94f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = viewModel::clearBanner, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Color.White)
                        }
                    }
                }
            }
        }

        // Bottom Controls + Swipable Nearby Station Peek Carousel
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = colors.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, colors.border),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.clickable { viewModel.setPitstopSheetVisible(true) }
                ) {
                    Text(
                        text = "${state.filteredStations.size} stations • List & Corridor",
                        color = colors.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }

                FloatingActionButton(
                    onClick = {
                        viewModel.refreshUserLocation()
                        mapLibreMap?.animateCamera(
                            CameraUpdateFactory.newLatLngZoom(
                                LatLng(state.userCoords.lat, state.userCoords.lng),
                                12.5
                            )
                        )
                    },
                    containerColor = colors.surface,
                    contentColor = ElectricBlueAccent,
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = "Center on me", modifier = Modifier.size(20.dp))
                }
            }

            if (state.filteredStations.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.filteredStations.take(10), key = { it.id }) { st ->
                        val distKm = LocationService.distanceMeters(
                            state.userCoords.lat, state.userCoords.lng, st.lat, st.lng
                        ) / 1000.0
                        val petrolPrice = state.latestPrices[st.id]
                            ?.firstOrNull { it.fuelGrade == "PETROL" }
                            ?.pricePerUnit
                        val dieselPrice = state.latestPrices[st.id]
                            ?.firstOrNull { it.fuelGrade == "DIESEL" }
                            ?.pricePerUnit
                        val showDiesel = MapFilterChip.DIESEL_STATIONS in state.selectedFilters
                        val displayPrice = if (showDiesel) dieselPrice?.let { "D ₹${"%.2f".format(it)}" } else petrolPrice?.let { "P ₹${"%.2f".format(it)}" }

                        Surface(
                            color = colors.surface.copy(alpha = 0.96f),
                            border = BorderStroke(1.dp, colors.border),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .width(276.dp)
                                .clickable {
                                    mapLibreMap?.animateCamera(
                                        CameraUpdateFactory.newLatLngZoom(LatLng(st.lat, st.lng), 14.2)
                                    )
                                    viewModel.selectStation(st.id)
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    FqiRing(score = st.fqiScore, size = 44.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = st.name,
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            maxLines = 1
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            BrandBadge(brand = st.brand)
                                            CocoBadge(status = st.cocoStatus)
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${"%.1f".format(distKm)} km${displayPrice?.let { " • $it/L" } ?: ""}",
                                        style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { launchStationNavigation(context, st) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(12.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("Go", fontSize = 10.sp)
                                        }
                                        OutlinedButton(
                                            onClick = { onLogRefuelAtStation(st.id) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Icon(Icons.Default.LocalGasStation, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(12.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("Log", fontSize = 10.sp, color = EmeraldAccent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showPitstopSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.setPitstopSheetVisible(false) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surface
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(
                    text = if (state.selectedCorridor != HighwayCorridor.ALL) {
                        "Highway Pitstops • ${state.selectedCorridor.label}"
                    } else {
                        "Filtered Stations (${state.filteredStations.size})"
                    },
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.filteredStations, key = { it.id }) { st ->
                        Surface(
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.border),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setPitstopSheetVisible(false)
                                    viewModel.selectStation(st.id)
                                    mapLibreMap?.animateCamera(
                                        CameraUpdateFactory.newLatLngZoom(LatLng(st.lat, st.lng), 14.0)
                                    )
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FqiRing(score = st.fqiScore, size = 44.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(st.name, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        BrandBadge(brand = st.brand)
                                        CocoBadge(status = st.cocoStatus)
                                    }
                                    Text(
                                        text = "${st.city}${st.highwayCode?.let { " • $it" } ?: ""}${if (st.amenities.cleanWashroom) " • Clean Washroom" else ""}",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    state.selectedStation?.let { station ->
        ModalBottomSheet(
            onDismissRequest = { viewModel.selectStation(null) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surface
        ) {
            StationBottomSheetContent(
                station = station,
                prices = state.latestPrices[station.id].orEmpty(),
                verifications = state.selectedStationVerifications,
                userCoords = state.userCoords,
                onNavigateClick = { launchStationNavigation(context, station) },
                onLogRefuelHere = {
                    viewModel.selectStation(null)
                    onLogRefuelAtStation(station.id)
                },
                onUpdatePrice = { grade, price -> viewModel.reportFuelPrice(station.id, grade, price) },
                onUpvotePrice = viewModel::upvotePrice,
                onToggleAmenity = { updated -> viewModel.toggleAmenity(station, updated) },
                onLogDensity = { grade, density -> viewModel.logDensityCheck(station, grade, density) },
                onReportShortFuel = { note -> viewModel.reportShortFuel(station, note) },
                onVerifySignboard = { type, path -> viewModel.submitCocoSignboardVerification(station, type, path) }
            )
        }
    }
}

private fun launchStationNavigation(context: Context, station: Station) {
    val encodedName = Uri.encode(station.name)
    val geoUri = Uri.parse("geo:${station.lat},${station.lng}?q=${station.lat},${station.lng}($encodedName)")
    val intent = Intent(Intent.ACTION_VIEW, geoUri)
    runCatching { context.startActivity(intent) }
}

private fun installStationLayers(style: Style, stations: List<Station>) {
    val collection = buildFeatureCollection(stations)
    val options = GeoJsonOptions()
        .withCluster(true)
        .withClusterMaxZoom(11)
        .withClusterRadius(42)

    if (style.getSource(SOURCE_STATIONS) == null) {
        style.addSource(GeoJsonSource(SOURCE_STATIONS, collection, options))
    }

    if (style.getLayer(LAYER_CLUSTERS) == null) {
        style.addLayer(
            CircleLayer(LAYER_CLUSTERS, SOURCE_STATIONS).withProperties(
                circleColor(AndroidColor.parseColor("#3B82F6")),
                circleRadius(18f),
                circleStrokeColor(AndroidColor.WHITE),
                circleStrokeWidth(2f)
            ).withFilter(has("point_count"))
        )
    }

    if (style.getLayer(LAYER_CLUSTER_COUNT) == null) {
        style.addLayer(
            SymbolLayer(LAYER_CLUSTER_COUNT, SOURCE_STATIONS).withProperties(
                textField(exprToString(get("point_count"))),
                textSize(12f),
                textColor(AndroidColor.WHITE),
                textAllowOverlap(true)
            ).withFilter(has("point_count"))
        )
    }

    if (style.getLayer(LAYER_STATION_HALO) == null) {
        style.addLayer(
            CircleLayer(LAYER_STATION_HALO, SOURCE_STATIONS).withProperties(
                circleColor(
                    match(
                        get("pin_tier"),
                        literal("#10B981"),
                        stop("COCO_VERIFIED", "#10B981"),
                        stop("COCO_SCRAPED", "#3B82F6"),
                        stop("HIGH_FQI", "#10B981"),
                        stop("AVG_FQI", "#F59E0B"),
                        stop("LOW_FQI", "#EF4444")
                    )
                ),
                circleOpacity(0.24f),
                circleRadius(18f)
            ).withFilter(not(has("point_count")))
        )
    }

    if (style.getLayer(LAYER_STATION_PINS) == null) {
        style.addLayer(
            CircleLayer(LAYER_STATION_PINS, SOURCE_STATIONS).withProperties(
                circleColor(
                    match(
                        get("pin_tier"),
                        literal("#10B981"),
                        stop("COCO_VERIFIED", "#10B981"),
                        stop("COCO_SCRAPED", "#3B82F6"),
                        stop("HIGH_FQI", "#10B981"),
                        stop("AVG_FQI", "#F59E0B"),
                        stop("LOW_FQI", "#EF4444")
                    )
                ),
                circleRadius(10.5f),
                circleStrokeColor(AndroidColor.WHITE),
                circleStrokeWidth(2.2f)
            ).withFilter(not(has("point_count")))
        )
    }

    if (style.getLayer(LAYER_STATION_LABELS) == null) {
        style.addLayer(
            SymbolLayer(LAYER_STATION_LABELS, SOURCE_STATIONS).withProperties(
                textField(get("label")),
                textSize(10.5f),
                textColor(AndroidColor.parseColor("#F1F5F9")),
                textOffset(arrayOf(0f, 1.7f))
            ).withFilter(not(has("point_count")))
        )
    }
}

private fun buildFeatureCollection(stations: List<Station>): FeatureCollection {
    val features = stations.map { st ->
        val pinTier = when {
            st.cocoStatus == CocoStatus.COCO_VERIFIED -> "COCO_VERIFIED"
            st.cocoStatus == CocoStatus.COCO_SCRAPED -> "COCO_SCRAPED"
            st.fqiScore < 60 || st.scamAlertCount > 0 -> "LOW_FQI"
            st.fqiScore >= 80 -> "HIGH_FQI"
            else -> "AVG_FQI"
        }
        Feature.fromGeometry(Point.fromLngLat(st.lng, st.lat)).apply {
            addStringProperty("id", st.id)
            addStringProperty("pin_tier", pinTier)
            addStringProperty("label", "${st.brand.name} • ${st.fqiScore}")
        }
    }
    return FeatureCollection.fromFeatures(features)
}

package com.truetank.app.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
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
import com.truetank.app.ui.theme.AmberAccent
import com.truetank.app.ui.theme.CockpitMonoStyle
import com.truetank.app.ui.theme.CrimsonAccent
import com.truetank.app.ui.theme.ElectricBlueAccent
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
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
import org.maplibre.android.style.layers.PropertyFactory.textFont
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MapScreen(
    onLogRefuelAtStation: (String) -> Unit = {},
    viewModel: MapViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalTrueTankColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    remember { MapLibre.getInstance(context) }
    val mapView = remember { MapView(context) }
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var hasCenteredOnLiveGps by remember { mutableStateOf(false) }
    var corridorMenuOpen by remember { mutableStateOf(false) }
    var showAllFiltersSheet by remember { mutableStateOf(false) }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = (results[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (results[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        viewModel.onLocationPermissionResult(granted)
    }

    LaunchedEffect(Unit) {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            locationLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        } else {
            viewModel.onLocationPermissionResult(true)
        }
    }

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
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            mapLibreMap = map
            map.uiSettings.isAttributionEnabled = false
            map.uiSettings.isLogoEnabled = false
            map.uiSettings.isCompassEnabled = false

            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(state.userCoords.lat, state.userCoords.lng))
                .zoom(12.2)
                .build()

            map.setStyle(Style.Builder().fromUri(styleAsset)) { style ->
                installStationLayers(style, state.filteredStations, colors.isDark)
                enableBlueGpsPuck(context, map, style)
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
            installStationLayers(style, state.filteredStations, colors.isDark)
            enableBlueGpsPuck(context, map, style)
        }
    }

    LaunchedEffect(state.hasLocationPermission, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        if (state.hasLocationPermission) {
            enableBlueGpsPuck(context, map, style)
        }
    }

    // Center camera automatically on user's first live GPS lock
    LaunchedEffect(state.userCoords, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (state.userCoords.isLiveGps && !hasCenteredOnLiveGps) {
            hasCenteredOnLiveGps = true
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(LatLng(state.userCoords.lat, state.userCoords.lng), 13.4)
            )
        }
    }

    LaunchedEffect(state.filteredStations, mapLibreMap) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        val source = style.getSourceAs<GeoJsonSource>(SOURCE_STATIONS)
        if (source != null) {
            source.setGeoJson(buildFeatureCollection(state.filteredStations))
        } else {
            installStationLayers(style, state.filteredStations, colors.isDark)
        }
    }

    LaunchedEffect(state.selectedCorridor, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val c = state.selectedCorridor
        if (c != HighwayCorridor.ALL) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(c.centerLat, c.centerLng), 8.6))
        }
    }

    val quickChips = listOf(
        MapFilterChip.ALL_COCO,
        MapFilterChip.DIESEL_STATIONS,
        MapFilterChip.HIGH_OCTANE,
        MapFilterChip.TOP_QUALITY,
        MapFilterChip.CHEAPEST_NEARBY
    )

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        )

        // Apple-Maps-style Floating Search Capsule & Clean Filter Row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = colors.surface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (state.searchQuery.isEmpty()) {
                            Text(
                                text = "Search pumps, COCO, highway...",
                                color = colors.textSecondary,
                                fontSize = 14.sp
                            )
                        }
                        BasicTextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::onSearchQueryChanged,
                            singleLine = true,
                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                            cursorBrush = SolidColor(EmeraldAccent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChanged("") }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }

                    IconButton(
                        onClick = {
                            val target = mapLibreMap?.cameraPosition?.target
                            if (target != null) {
                                viewModel.discoverAround(target.latitude, target.longitude, force = true)
                            } else {
                                viewModel.refreshUserLocationAndPumps(forceDiscovery = true)
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Scan area for pumps", tint = ElectricBlueAccent, modifier = Modifier.size(19.dp))
                    }

                    Box {
                        Surface(
                            color = if (state.selectedCorridor != HighwayCorridor.ALL) ElectricBlueAccent else colors.surfaceElevated,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.clickable { corridorMenuOpen = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.AltRoute,
                                    contentDescription = "Highway Pitstops",
                                    tint = if (state.selectedCorridor != HighwayCorridor.ALL) Color.White else EmeraldAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = state.selectedCorridor.code ?: "Highway",
                                    color = if (state.selectedCorridor != HighwayCorridor.ALL) Color.White else colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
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
            }

            // Clean Single Filter Strip + More Filters button
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                quickChips.forEach { chip ->
                    val selected = chip in state.selectedFilters
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.toggleFilter(chip) },
                        label = { Text(chip.label, fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                        shape = RoundedCornerShape(20.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colors.surface.copy(alpha = 0.92f),
                            selectedContainerColor = EmeraldAccent,
                            labelColor = colors.textPrimary,
                            selectedLabelColor = Color(0xFF042F1E)
                        ),
                        border = null
                    )
                }

                FilterChip(
                    selected = state.selectedFilters.any { it !in quickChips },
                    onClick = { showAllFiltersSheet = true },
                    leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    label = { Text("More", fontSize = 12.sp) },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = colors.surface.copy(alpha = 0.92f),
                        labelColor = colors.textPrimary
                    ),
                    border = null
                )
            }

            if (!state.hasLocationPermission) {
                Surface(
                    color = AmberAccent.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .clickable {
                            locationLauncher.launch(
                                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                            )
                        }
                ) {
                    Text(
                        text = "GPS is off — Tap to enable live location & nearby pumps",
                        color = Color(0xFF1F1300),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }

            (state.actionMessage ?: state.actionError)?.let { msg ->
                val isErr = state.actionError != null
                Surface(
                    color = (if (isErr) CrimsonAccent else EmeraldAccent).copy(alpha = 0.95f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        IconButton(onClick = viewModel::clearBanner, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Bottom Controls: Glove-Friendly Map Buttons + Calm Spotlight Card
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = colors.surface.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(22.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier.clickable { viewModel.setPitstopSheetVisible(true) }
                    ) {
                        Text(
                            text = if (state.isDiscoveringPumps) "Scanning..." else "${state.filteredStations.size} bunks",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                    Surface(
                        color = ElectricBlueAccent.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(22.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier.clickable {
                            val target = mapLibreMap?.cameraPosition?.target
                            if (target != null) {
                                viewModel.discoverAround(target.latitude, target.longitude, force = true)
                            } else {
                                viewModel.refreshUserLocationAndPumps(forceDiscovery = true)
                            }
                        }
                    ) {
                        Text(
                            text = "Scan Area",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }

                // Glove-friendly stacked Zoom + / - and Re-center GPS controls (50dp targets)
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Surface(
                        color = colors.surface.copy(alpha = 0.95f),
                        shape = RoundedCornerShape(24.dp),
                        shadowElevation = 4.dp
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        mapLibreMap?.let { map ->
                                            val cam = map.cameraPosition
                                            cam.target?.let { target ->
                                                map.animateCamera(
                                                    CameraUpdateFactory.newLatLngZoom(target, (cam.zoom + 1.2).coerceAtMost(18.5))
                                                )
                                            }
                                        }
                                    }
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Zoom in", tint = colors.textPrimary, modifier = Modifier.size(22.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(1.dp)
                                    .background(colors.border)
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        mapLibreMap?.let { map ->
                                            val cam = map.cameraPosition
                                            cam.target?.let { target ->
                                                map.animateCamera(
                                                    CameraUpdateFactory.newLatLngZoom(target, (cam.zoom - 1.2).coerceAtLeast(4.5))
                                                )
                                            }
                                        }
                                    }
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Zoom out", tint = colors.textPrimary, modifier = Modifier.size(22.dp))
                            }
                        }
                    }

                    Surface(
                        color = colors.surface.copy(alpha = 0.95f),
                        shape = CircleShape,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .size(50.dp)
                            .clickable {
                                if (!state.hasLocationPermission) {
                                    locationLauncher.launch(
                                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                    )
                                } else {
                                    viewModel.refreshUserLocationAndPumps(forceDiscovery = false)
                                    mapLibreMap?.animateCamera(
                                        CameraUpdateFactory.newLatLngZoom(
                                            LatLng(state.userCoords.lat, state.userCoords.lng),
                                            14.2
                                        )
                                    )
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.MyLocation,
                                contentDescription = "My GPS Location",
                                tint = if (state.userCoords.isLiveGps) ElectricBlueAccent else colors.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Decluttered Apple-Maps-style Nearest Station Spotlight Card (Radical Subtraction)
            state.nearestStation?.let { st ->
                val distKm = LocationService.distanceMeters(
                    state.userCoords.lat, state.userCoords.lng, st.lat, st.lng
                ) / 1000.0
                val showDiesel = MapFilterChip.DIESEL_STATIONS in state.selectedFilters
                val gradeKey = if (showDiesel) "DIESEL" else "PETROL"
                val gradePrice = state.latestPrices[st.id]?.firstOrNull { it.fuelGrade == gradeKey }?.pricePerUnit
                val cocoLabel = if (st.cocoStatus.isCoco) "COCO • " else ""

                Surface(
                    color = colors.surface.copy(alpha = 0.97f),
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            mapLibreMap?.animateCamera(
                                CameraUpdateFactory.newLatLngZoom(LatLng(st.lat, st.lng), 15.0)
                            )
                            viewModel.selectStation(st.id)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FqiRing(score = st.fqiScore, size = 46.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = st.name,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 1
                            )
                            Text(
                                text = "${st.brand.name} • $cocoLabel${"%.1f".format(distKm)} km${gradePrice?.let { " • ₹${"%.2f".format(it)}" } ?: ""}",
                                style = CockpitMonoStyle.copy(fontSize = 12.sp, color = colors.textSecondary),
                                maxLines = 1
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                color = ElectricBlueAccent.copy(alpha = 0.14f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clickable { launchStationNavigation(context, st) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Navigation, contentDescription = "Navigate", tint = ElectricBlueAccent, modifier = Modifier.size(20.dp))
                                }
                            }
                            Surface(
                                color = EmeraldAccent.copy(alpha = 0.14f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clickable { onLogRefuelAtStation(st.id) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.LocalGasStation, contentDescription = "Log Fill", tint = EmeraldAccent, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // All Filters Sheet
    if (showAllFiltersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAllFiltersSheet = false },
            containerColor = colors.surface
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Station Filters", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MapFilterChip.entries.forEach { chip ->
                        FilterChip(
                            selected = chip in state.selectedFilters,
                            onClick = { viewModel.toggleFilter(chip) },
                            label = { Text(chip.label, fontSize = 12.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Station / Highway Pitstop List Sheet
    if (state.showPitstopSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.setPitstopSheetVisible(false) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surface
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                Text(
                    text = if (state.selectedCorridor != HighwayCorridor.ALL) {
                        "Highway Pitstops • ${state.selectedCorridor.label}"
                    } else {
                        "Nearby Stations (${state.filteredStations.size})"
                    },
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.filteredStations, key = { it.id }) { st ->
                        val distKm = LocationService.distanceMeters(
                            state.userCoords.lat, state.userCoords.lng, st.lat, st.lng
                        ) / 1000.0
                        Surface(
                            color = colors.surfaceElevated,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setPitstopSheetVisible(false)
                                    viewModel.selectStation(st.id)
                                    mapLibreMap?.animateCamera(
                                        CameraUpdateFactory.newLatLngZoom(LatLng(st.lat, st.lng), 15.0)
                                    )
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FqiRing(score = st.fqiScore, size = 44.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(st.name, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                                    val cocoTag = if (st.cocoStatus.isCoco) "COCO • " else ""
                                    Text(
                                        text = "${st.brand.name} • $cocoTag${"%.1f".format(distKm)} km • ${st.city}${st.highwayCode?.let { " • $it" } ?: ""}",
                                        style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary),
                                        maxLines = 1
                                    )
                                }
                                Surface(
                                    color = ElectricBlueAccent.copy(alpha = 0.14f),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            launchStationNavigation(context, st)
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Navigation, contentDescription = "Navigate", tint = ElectricBlueAccent, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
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

@SuppressLint("MissingPermission")
private fun enableBlueGpsPuck(context: Context, map: MapLibreMap, style: Style) {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    if (!fine && !coarse) return

    runCatching {
        val locationComponent = map.locationComponent
        val options = LocationComponentActivationOptions.builder(context, style).build()
        locationComponent.activateLocationComponent(options)
        locationComponent.isLocationComponentEnabled = true
        locationComponent.cameraMode = CameraMode.NONE
        locationComponent.renderMode = RenderMode.COMPASS
    }
}

private fun launchStationNavigation(context: Context, station: Station) {
    val encodedName = Uri.encode(station.name)
    val geoUri = Uri.parse("geo:${station.lat},${station.lng}?q=${station.lat},${station.lng}($encodedName)")
    val intent = Intent(Intent.ACTION_VIEW, geoUri)
    runCatching { context.startActivity(intent) }
}

private fun installStationLayers(style: Style, stations: List<Station>, isDark: Boolean) {
    val collection = buildFeatureCollection(stations)
    val options = GeoJsonOptions()
        .withCluster(true)
        .withClusterMaxZoom(12)
        .withClusterRadius(38)

    if (style.getSource(SOURCE_STATIONS) == null) {
        style.addSource(GeoJsonSource(SOURCE_STATIONS, collection, options))
    }

    if (style.getLayer(LAYER_CLUSTERS) == null) {
        style.addLayer(
            CircleLayer(LAYER_CLUSTERS, SOURCE_STATIONS).withProperties(
                circleColor(AndroidColor.parseColor("#0A84FF")),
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
                textFont(arrayOf("Noto Sans Regular")),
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
                        stop("COCO_SCRAPED", "#10B981"),
                        stop("LOW_FQI", "#FF453A"),
                        stop("HIGH_FQI", "#10B981"),
                        stop("AVG_FQI", "#38BDF8")
                    )
                ),
                circleOpacity(
                    match(
                        get("is_coco"),
                        literal(0.18f),
                        stop("1", 0.34f)
                    )
                ),
                circleRadius(
                    match(
                        get("is_coco"),
                        literal(14f),
                        stop("1", 18.5f)
                    )
                )
            ).withFilter(not(has("point_count")))
        )
    }

    if (style.getLayer(LAYER_STATION_PINS) == null) {
        style.addLayer(
            CircleLayer(LAYER_STATION_PINS, SOURCE_STATIONS).withProperties(
                circleColor(
                    match(
                        get("brand"),
                        literal("#94A3B8"),
                        stop("IOCL", "#F97316"),
                        stop("BPCL", "#0A84FF"),
                        stop("HPCL", "#EF4444"),
                        stop("SHELL", "#FACC15"),
                        stop("JIO_BP", "#14B8A6"),
                        stop("NAYARA", "#8B5CF6"),
                        stop("OTHER", "#64748B")
                    )
                ),
                circleRadius(
                    match(
                        get("is_coco"),
                        literal(8.5f),
                        stop("1", 10.5f)
                    )
                ),
                circleStrokeColor(
                    match(
                        get("is_coco"),
                        literal("#FFFFFF"),
                        stop("1", "#10B981")
                    )
                ),
                circleStrokeWidth(
                    match(
                        get("is_coco"),
                        literal(1.6f),
                        stop("1", 2.4f)
                    )
                )
            ).withFilter(not(has("point_count")))
        )
    }

    if (style.getLayer(LAYER_STATION_LABELS) == null) {
        val labelColor = if (isDark) "#F5F7FA" else "#111827"
        style.addLayer(
            SymbolLayer(LAYER_STATION_LABELS, SOURCE_STATIONS).withProperties(
                textField(get("label")),
                textFont(arrayOf("Noto Sans Regular")),
                textSize(10.5f),
                textColor(AndroidColor.parseColor(labelColor)),
                textOffset(arrayOf(0f, 1.75f))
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
        val cocoPrefix = if (st.cocoStatus.isCoco) "COCO " else ""
        Feature.fromGeometry(Point.fromLngLat(st.lng, st.lat)).apply {
            addStringProperty("id", st.id)
            addStringProperty("pin_tier", pinTier)
            addStringProperty("brand", st.brand.name)
            addStringProperty("is_coco", if (st.cocoStatus.isCoco) "1" else "0")
            addStringProperty("label", "$cocoPrefix${st.brand.name} • ${st.fqiScore}")
        }
    }
    return FeatureCollection.fromFeatures(features)
}

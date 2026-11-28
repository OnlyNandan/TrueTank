package com.truetank.app.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.truetank.app.domain.engine.AnomalyEngine
import com.truetank.app.domain.model.DrivingMode
import com.truetank.app.domain.model.FillType
import com.truetank.app.domain.model.FuelBrand
import com.truetank.app.domain.ocr.ParseConfidence
import com.truetank.app.domain.ocr.ScanMode
import com.truetank.app.ui.components.AnomalyBanner
import com.truetank.app.ui.theme.AmberAccent
import com.truetank.app.ui.theme.CockpitMonoStyle
import com.truetank.app.ui.theme.CrimsonAccent
import com.truetank.app.ui.theme.ElectricBlueAccent
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickScanScreen(
    preselectedStationId: String? = null,
    onConsumePreselectedStation: () -> Unit = {},
    viewModel: QuickScanViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalTrueTankColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(state.savedFeedback) {
        if (state.savedFeedback != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    LaunchedEffect(preselectedStationId, state.stations) {
        if (preselectedStationId != null && state.stations.isNotEmpty()) {
            viewModel.preselectStationById(preselectedStationId)
            onConsumePreselectedStation()
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true || hasCameraPermission
        val locOk = (results[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (results[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        if (locOk) viewModel.onLocationPermissionUpdated(true)
    }

    LaunchedEffect(Unit) {
        val locOk = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        viewModel.onLocationPermissionUpdated(locOk)
    }

    val mlKitController = remember { LocalMlKitController(context) }
    DisposableEffect(Unit) {
        onDispose { mlKitController.close() }
    }

    var activeImageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var stationMenuOpen by remember { mutableStateOf(false) }
    var vehicleMenuOpen by remember { mutableStateOf(false) }
    var showPinPumpDialog by remember { mutableStateOf(false) }
    var demoMenuOpen by remember { mutableStateOf(false) }
    var showAdvancedOptions by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Clean Apple-style Header + Discrete Demo Menu
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Log Fill-Up",
                    color = colors.textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = state.lastOcrLatencyMs?.let { "Scanned locally in ${it}ms" } ?: "Offline OCR or quick manual entry",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
            Box {
                TextButton(onClick = { demoMenuOpen = true }) {
                    Text("Sample", color = ElectricBlueAccent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                DropdownMenu(expanded = demoMenuOpen, onDismissRequest = { demoMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Sample IOCL Receipt") },
                        onClick = { viewModel.runSampleOcr(ScanMode.RECEIPT); demoMenuOpen = false }
                    )
                    DropdownMenuItem(
                        text = { Text("+ Sample Pump Density") },
                        onClick = { viewModel.runSampleOcr(ScanMode.PUMP_METER); demoMenuOpen = false }
                    )
                    DropdownMenuItem(
                        text = { Text("+ Sample Odometer") },
                        onClick = { viewModel.runSampleOcr(ScanMode.ODOMETER); demoMenuOpen = false }
                    )
                }
            }
        }

        // Apple Segmented Mode Switcher
        Surface(color = colors.surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(4.dp)) {
                listOf(
                    ScanMode.RECEIPT to "Receipt",
                    ScanMode.PUMP_METER to "Meter",
                    ScanMode.ODOMETER to "Odometer",
                    ScanMode.MANUAL to "Manual"
                ).forEach { (mode, label) ->
                    val active = state.mode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) colors.surfaceElevated else Color.Transparent)
                            .clickable { viewModel.setMode(mode) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (active) colors.textPrimary else colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        // Camera Viewfinder (only when not Manual)
        if (state.mode != ScanMode.MANUAL) {
            Surface(
                modifier = Modifier.fillMaxWidth().height(210.dp),
                color = colors.surface,
                shape = RoundedCornerShape(20.dp)
            ) {
                if (hasCameraPermission) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        CameraPreviewPane(
                            mode = state.mode,
                            torchEnabled = state.torchEnabled,
                            onImageCaptureReady = { activeImageCapture = it },
                            modifier = Modifier.fillMaxSize()
                        )
                        IconButton(
                            onClick = viewModel::toggleTorch,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        ) {
                            Icon(
                                imageVector = if (state.torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                                contentDescription = "Flashlight",
                                tint = if (state.torchEnabled) AmberAccent else Color.White
                            )
                        }

                        Box(
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = EmeraldAccent,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !state.isScanning) {
                                        val capture = activeImageCapture ?: return@clickable
                                        viewModel.setScanning(true)
                                        mlKitController.captureAndRecognize(
                                            imageCapture = capture,
                                            outputDir = File(context.filesDir, "receipts"),
                                            onResult = { lines, file, elapsed ->
                                                viewModel.onOcrLinesCaptured(lines, file.absolutePath, elapsed)
                                            },
                                            onError = { viewModel.setScanning(false) }
                                        )
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (state.isScanning) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Rounded.CameraAlt, contentDescription = "Scan", tint = Color(0xFF042F1E))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Allow camera access to scan receipts, meters & odometers offline.",
                            color = colors.textSecondary,
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { permLauncher.launch(arrayOf(Manifest.permission.CAMERA)) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = Color(0xFF042F1E))
                        ) {
                            Text("Enable Camera", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Cross-Validation Banner
        if (state.draft.confidence == ParseConfidence.NEEDS_CONFIRMATION &&
            state.draft.suggestedCorrectionValue != null
        ) {
            Surface(color = AmberAccent.copy(alpha = 0.14f), shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Math Cross-Check", color = AmberAccent, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text(
                            text = "Set ${state.draft.correctedField?.name} to ${"%.2f".format(state.draft.suggestedCorrectionValue)}?",
                            color = colors.textPrimary,
                            fontSize = 12.sp
                        )
                    }
                    TextButton(onClick = viewModel::applySuggestedCorrection) { Text("Apply") }
                }
            }
        }

        state.densityAlertMessage?.let { alert ->
            AnomalyBanner(headline = "BIS BS-VI Density Out-of-Spec", detail = alert, isCritical = true)
        }

        state.anomalyDiagnosis?.let { diag ->
            AnomalyBanner(
                headline = diag.headline,
                detail = diag.detail,
                isCritical = diag.cause == AnomalyEngine.AnomalyCause.FUEL_SUSPECT
            )
        }

        state.savedFeedback?.let { feedback ->
            Surface(color = EmeraldAccent.copy(alpha = 0.16f), shape = RoundedCornerShape(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(feedback, color = EmeraldAccent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }
        }

        // Vehicle & GPS Station Card
        Surface(color = colors.surface, shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        val activeVehicle = state.vehicles.firstOrNull { it.id == state.selectedVehicleId }
                        OutlinedButton(
                            onClick = { vehicleMenuOpen = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(activeVehicle?.name ?: "Vehicle", maxLines = 1, fontSize = 12.sp)
                        }
                        DropdownMenu(expanded = vehicleMenuOpen, onDismissRequest = { vehicleMenuOpen = false }) {
                            state.vehicles.forEach { vehicle ->
                                DropdownMenuItem(
                                    text = { Text("${vehicle.name} (${vehicle.fuelTypes.joinToString("/")})") },
                                    onClick = { viewModel.selectVehicle(vehicle.id); vehicleMenuOpen = false }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1.4f)) {
                        OutlinedButton(
                            onClick = { stationMenuOpen = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = if (state.gpsVerified) EmeraldAccent else ElectricBlueAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(state.selectedStation?.name ?: "Station", maxLines = 1, fontSize = 12.sp)
                        }
                        DropdownMenu(expanded = stationMenuOpen, onDismissRequest = { stationMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("+ Pin Unlisted Pump at My GPS", color = EmeraldAccent, fontWeight = FontWeight.SemiBold) },
                                onClick = { stationMenuOpen = false; showPinPumpDialog = true }
                            )
                            state.stations.forEach { station ->
                                DropdownMenuItem(
                                    text = { Text("${station.name} (FQI ${station.fqiScore})") },
                                    onClick = { viewModel.selectStation(station); stationMenuOpen = false }
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            if (!state.hasLocationPermission) {
                                permLauncher.launch(
                                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                )
                            } else {
                                viewModel.refreshNearestStation()
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = "GPS Lock", tint = ElectricBlueAccent)
                    }
                }

                val gpsStatusText = if (!state.hasLocationPermission) {
                    "GPS permission off — tap target icon to auto-detect nearest pump"
                } else {
                    state.nearestStationDistanceMeters?.let { distM ->
                        val distLabel = if (distM < 1000.0) "${distM.toInt()}m" else "${"%.1f".format(distM / 1000.0)} km"
                        if (state.gpsVerified) {
                            "GPS locked ($distLabel ≤ 200m) • 1.0x FQI proof weight"
                        } else {
                            "Nearest pump is $distLabel away (200m radius for GPS-verified proof)"
                        }
                    } ?: "Checking GPS..."
                }

                Text(
                    text = gpsStatusText,
                    style = CockpitMonoStyle.copy(
                        fontSize = 11.sp,
                        color = if (state.gpsVerified) EmeraldAccent else colors.textSecondary
                    )
                )
            }
        }

        // Express Pitstop Inputs Card (Clean 3-field quick entry + 1-tap Advanced Options)
        Surface(color = colors.surface, shape = RoundedCornerShape(20.dp)) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = state.odometerText,
                    onValueChange = viewModel::onOdometerChanged,
                    label = { Text("Odometer (km)", fontSize = 12.sp) },
                    placeholder = state.lastVehicleOdometer?.let { { Text("Previous ${it.toInt()} km", fontSize = 12.sp) } },
                    textStyle = CockpitMonoStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.volumeText,
                        onValueChange = { viewModel.onTriadInputChanged(TriadField.VOLUME, it) },
                        label = { Text("Litres", fontSize = 12.sp) },
                        textStyle = CockpitMonoStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = state.totalText,
                        onValueChange = { viewModel.onTriadInputChanged(TriadField.TOTAL, it) },
                        label = { Text("Total ₹", fontSize = 12.sp) },
                        textStyle = CockpitMonoStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                state.estimatedPreviewKmpl?.let { (dist, estKmpl) ->
                    Surface(color = ElectricBlueAccent.copy(alpha = 0.12f), shape = RoundedCornerShape(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("+${"%.0f".format(dist)} km trip", color = colors.textPrimary, fontSize = 12.sp)
                            Text(
                                text = "~${"%.2f".format(estKmpl)} km/L",
                                style = CockpitMonoStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ElectricBlueAccent)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceElevated)
                        .clickable { showAdvancedOptions = !showAdvancedOptions }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val rateLabel = state.rateText.ifBlank { "Auto" }
                    val fillLabel = if (state.fillType == FillType.FULL) "Full Tank" else "Partial"
                    Text(
                        text = "${state.fuelGrade} • ₹$rateLabel/L • $fillLabel",
                        style = CockpitMonoStyle.copy(fontSize = 12.sp, color = colors.textSecondary)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (showAdvancedOptions) "Less" else "Options",
                            color = ElectricBlueAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (showAdvancedOptions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = ElectricBlueAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showAdvancedOptions) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = state.rateText,
                                onValueChange = { viewModel.onTriadInputChanged(TriadField.RATE, it) },
                                label = { Text("Rate ₹/L", fontSize = 11.sp) },
                                textStyle = CockpitMonoStyle.copy(fontSize = 15.sp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = state.densityText,
                                onValueChange = viewModel::onDensityChanged,
                                label = { Text("Density kg/m³", fontSize = 11.sp) },
                                textStyle = CockpitMonoStyle.copy(fontSize = 15.sp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("PETROL", "DIESEL", "XP95", "SPEED", "POWER", "V-POWER", "CNG").forEach { grade ->
                                FilterChip(
                                    selected = state.fuelGrade == grade,
                                    onClick = { viewModel.onFuelGradeChanged(grade) },
                                    label = { Text(grade, fontSize = 11.sp) },
                                    shape = RoundedCornerShape(18.dp)
                                )
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FillType.entries.forEach { ft ->
                                FilterChip(
                                    selected = state.fillType == ft,
                                    onClick = { viewModel.onFillTypeChanged(ft) },
                                    label = { Text(if (ft == FillType.FULL) "Full Tank" else "Partial", fontSize = 11.sp) },
                                    shape = RoundedCornerShape(18.dp)
                                )
                            }
                            DrivingMode.entries.forEach { dm ->
                                FilterChip(
                                    selected = state.drivingMode == dm,
                                    onClick = { viewModel.onDrivingModeChanged(dm) },
                                    label = { Text(dm.name.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 11.sp) },
                                    shape = RoundedCornerShape(18.dp)
                                )
                            }
                            FilterChip(
                                selected = state.missedPrevious,
                                onClick = { viewModel.onMissedPreviousToggled(!state.missedPrevious) },
                                label = { Text("Missed Fill", fontSize = 11.sp) },
                                shape = RoundedCornerShape(18.dp)
                            )
                        }

                        OutlinedTextField(
                            value = state.notes,
                            onValueChange = viewModel::onNotesChanged,
                            label = { Text("Notes (optional)", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        state.errorMessage?.let { err ->
            Text(text = err, color = CrimsonAccent, fontSize = 12.sp)
        }

        Button(
            onClick = viewModel::saveLog,
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = Color(0xFF042F1E)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            Text("Save Refuel", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }

        Spacer(Modifier.height(20.dp))
    }

    if (showPinPumpDialog) {
        var pumpName by remember { mutableStateOf("") }
        var selectedBrand by remember { mutableStateOf(FuelBrand.IOCL) }
        AlertDialog(
            onDismissRequest = { showPinPumpDialog = false },
            containerColor = colors.surface,
            title = { Text("Pin Unlisted Pump at GPS", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Saves this fuel station at your current GPS coordinates for future mileage & FQI tracking.",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = pumpName,
                        onValueChange = { pumpName = it },
                        label = { Text("Station Name") },
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FuelBrand.entries.forEach { b ->
                            FilterChip(
                                selected = selectedBrand == b,
                                onClick = { selectedBrand = b },
                                label = { Text(b.name, fontSize = 10.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pumpName.isNotBlank()) {
                            viewModel.pinNewStationAtCurrentGps(pumpName, selectedBrand)
                            showPinPumpDialog = false
                        }
                    }
                ) { Text("Pin at GPS") }
            },
            dismissButton = {
                TextButton(onClick = { showPinPumpDialog = false }) { Text("Cancel") }
            }
        )
    }
}

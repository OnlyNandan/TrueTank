package com.truetank.app.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.platform.LocalContext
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
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    val mlKitController = remember { LocalMlKitController(context) }
    DisposableEffect(Unit) {
        onDispose { mlKitController.close() }
    }

    var activeImageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var stationMenuOpen by remember { mutableStateOf(false) }
    var vehicleMenuOpen by remember { mutableStateOf(false) }
    var showPinPumpDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("3-Second Quick Scan", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Multi-snap OCR merges Receipt, Pump & Odometer", color = colors.textSecondary, fontSize = 11.sp)
            }
            state.lastOcrLatencyMs?.let { ms ->
                Surface(
                    color = EmeraldAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "ML Kit ${ms}ms",
                        style = CockpitMonoStyle.copy(fontSize = 11.sp, color = EmeraldAccent),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Mode Pills
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                ScanMode.RECEIPT to "Receipt",
                ScanMode.PUMP_METER to "Pump Meter",
                ScanMode.ODOMETER to "Odometer",
                ScanMode.MANUAL to "Manual"
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = state.mode == mode,
                    onClick = { viewModel.setMode(mode) },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
        }

        // Multi-Snap Draft Progress Checklist
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DraftCheckPill("Litres", state.volumeText.isNotBlank())
            DraftCheckPill("Rate ₹/L", state.rateText.isNotBlank())
            DraftCheckPill("Total ₹", state.totalText.isNotBlank())
            DraftCheckPill("Density", state.densityText.isNotBlank())
            DraftCheckPill("Odometer", state.odometerText.isNotBlank())
        }

        // CameraX Viewfinder + Torch + Shutter
        if (state.mode != ScanMode.MANUAL) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (hasCameraPermission) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        CameraPreviewPane(
                            mode = state.mode,
                            torchEnabled = state.torchEnabled,
                            onImageCaptureReady = { activeImageCapture = it },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Torch Toggle top-right
                        IconButton(
                            onClick = viewModel::toggleTorch,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        ) {
                            Icon(
                                imageVector = if (state.torchEnabled) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                                contentDescription = "Toggle Flashlight",
                                tint = if (state.torchEnabled) AmberAccent else Color.White
                            )
                        }

                        // Shutter button
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp)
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
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = "Scan",
                                            tint = Color(0xFF042F1E)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Camera permission powers 100% offline ML Kit receipt & pump scanning.",
                            color = colors.textSecondary,
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                            Text("Enable Camera Scanner")
                        }
                    }
                }
            }
        }

        // Quick Demo / Emulator OCR Test Strip
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = { viewModel.runSampleOcr(ScanMode.RECEIPT) },
                leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp)) },
                label = { Text("Sample IOCL Receipt", fontSize = 11.sp) }
            )
            AssistChip(
                onClick = { viewModel.runSampleOcr(ScanMode.PUMP_METER) },
                label = { Text("+ Sample Pump Density", fontSize = 11.sp) }
            )
            AssistChip(
                onClick = { viewModel.runSampleOcr(ScanMode.ODOMETER) },
                label = { Text("+ Sample Odometer", fontSize = 11.sp) }
            )
        }

        // 1-Tap Cross-Validation Confirmation Banner
        if (state.draft.confidence == ParseConfidence.NEEDS_CONFIRMATION &&
            state.draft.suggestedCorrectionValue != null
        ) {
            Surface(
                color = AmberAccent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Math Cross-Check", color = AmberAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(
                            text = "Adjust ${state.draft.correctedField?.name} to ${"%.2f".format(state.draft.suggestedCorrectionValue)}?",
                            color = colors.textPrimary,
                            fontSize = 12.sp
                        )
                    }
                    OutlinedButton(onClick = viewModel::applySuggestedCorrection) {
                        Text("Apply Fix", fontSize = 12.sp)
                    }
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
            Surface(
                color = EmeraldAccent.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, EmeraldAccent),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(feedback, color = EmeraldAccent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

        // Vehicle & Nearest GPS Station Pickers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                val activeVehicle = state.vehicles.firstOrNull { it.id == state.selectedVehicleId }
                OutlinedButton(
                    onClick = { vehicleMenuOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(activeVehicle?.name ?: "Select Vehicle", maxLines = 1, fontSize = 12.sp)
                }
                DropdownMenu(expanded = vehicleMenuOpen, onDismissRequest = { vehicleMenuOpen = false }) {
                    state.vehicles.forEach { vehicle ->
                        DropdownMenuItem(
                            text = { Text("${vehicle.name} (${vehicle.vehicleType.name})") },
                            onClick = {
                                viewModel.selectVehicle(vehicle.id)
                                vehicleMenuOpen = false
                            }
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1.4f)) {
                OutlinedButton(
                    onClick = { stationMenuOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = if (state.gpsVerified) EmeraldAccent else ElectricBlueAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(state.selectedStation?.name ?: "Select Station", maxLines = 1, fontSize = 12.sp)
                }
                DropdownMenu(expanded = stationMenuOpen, onDismissRequest = { stationMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("+ Pin Unlisted Pump at My GPS", color = EmeraldAccent, fontWeight = FontWeight.SemiBold) },
                        onClick = {
                            stationMenuOpen = false
                            showPinPumpDialog = true
                        }
                    )
                    state.stations.forEach { station ->
                        DropdownMenuItem(
                            text = { Text("${station.name} (FQI ${station.fqiScore})") },
                            onClick = {
                                viewModel.selectStation(station)
                                stationMenuOpen = false
                            }
                        )
                    }
                }
            }

            IconButton(onClick = viewModel::refreshNearestStation) {
                Icon(Icons.Default.MyLocation, contentDescription = "Detect nearest station", tint = ElectricBlueAccent)
            }
        }

        // Live GPS Station Match & FQI Proof Indicator
        state.nearestStationDistanceMeters?.let { distM ->
            val distLabel = if (distM < 1000.0) "${distM.toInt()}m" else "${"%.1f".format(distM / 1000.0)} km"
            val gpsColor = if (state.gpsVerified) EmeraldAccent else colors.textSecondary
            Text(
                text = if (state.gpsVerified) {
                    "GPS matched ($distLabel ≤ 200m) • Full 1.0x FQI proof weight"
                } else {
                    "Pump distance: $distLabel (Move within 200m with GPS for verified FQI proof)"
                },
                style = CockpitMonoStyle.copy(fontSize = 10.sp, color = gpsColor)
            )
        }

        // Triad Input Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.volumeText,
                onValueChange = { viewModel.onTriadInputChanged(TriadField.VOLUME, it) },
                label = { Text("Litres", fontSize = 11.sp) },
                textStyle = CockpitMonoStyle.copy(fontSize = 15.sp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = state.rateText,
                onValueChange = { viewModel.onTriadInputChanged(TriadField.RATE, it) },
                label = { Text("Rate ₹/L", fontSize = 11.sp) },
                textStyle = CockpitMonoStyle.copy(fontSize = 15.sp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = state.totalText,
                onValueChange = { viewModel.onTriadInputChanged(TriadField.TOTAL, it) },
                label = { Text("Total ₹", fontSize = 11.sp) },
                textStyle = CockpitMonoStyle.copy(fontSize = 15.sp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        // Odometer & Dispenser Density Row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.odometerText,
                onValueChange = viewModel::onOdometerChanged,
                label = { Text("Odometer (km)", fontSize = 11.sp) },
                placeholder = state.lastVehicleOdometer?.let { { Text("Last ${it.toInt()}", fontSize = 11.sp) } },
                textStyle = CockpitMonoStyle.copy(fontSize = 15.sp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1.2f)
            )
            OutlinedTextField(
                value = state.densityText,
                onValueChange = viewModel::onDensityChanged,
                label = { Text("Density kg/m³", fontSize = 11.sp) },
                textStyle = CockpitMonoStyle.copy(fontSize = 15.sp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        // Live Estimated Trip Mileage Preview
        state.estimatedPreviewKmpl?.let { (dist, estKmpl) ->
            Surface(
                color = ElectricBlueAccent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, ElectricBlueAccent.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "+${"%.0f".format(dist)} km since last full tank",
                        color = colors.textPrimary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "~${"%.2f".format(estKmpl)} km/L",
                        style = CockpitMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ElectricBlueAccent)
                    )
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("PETROL", "XP95", "SPEED", "POWER", "V-POWER", "DIESEL", "CNG").forEach { grade ->
                FilterChip(
                    selected = state.fuelGrade == grade,
                    onClick = { viewModel.onFuelGradeChanged(grade) },
                    label = { Text(grade, fontSize = 11.sp) }
                )
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FillType.entries.forEach { ft ->
                FilterChip(
                    selected = state.fillType == ft,
                    onClick = { viewModel.onFillTypeChanged(ft) },
                    label = { Text(if (ft == FillType.FULL) "Full Tank" else "Partial", fontSize = 11.sp) }
                )
            }
            DrivingMode.entries.forEach { dm ->
                FilterChip(
                    selected = state.drivingMode == dm,
                    onClick = { viewModel.onDrivingModeChanged(dm) },
                    label = { Text(dm.name.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 11.sp) }
                )
            }
            FilterChip(
                selected = state.missedPrevious,
                onClick = { viewModel.onMissedPreviousToggled(!state.missedPrevious) },
                label = { Text("Missed Previous", fontSize = 11.sp) }
            )
        }

        OutlinedTextField(
            value = state.notes,
            onValueChange = viewModel::onNotesChanged,
            label = { Text("Notes (optional)", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        state.errorMessage?.let { err ->
            Text(text = err, color = CrimsonAccent, fontSize = 12.sp)
        }

        Button(
            onClick = viewModel::saveLog,
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = Color(0xFF042F1E)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Save Refuel & Compute Mileage", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        Spacer(Modifier.height(36.dp))
    }

    if (showPinPumpDialog) {
        var pumpName by remember { mutableStateOf("") }
        var selectedBrand by remember { mutableStateOf(com.truetank.app.domain.model.FuelBrand.IOCL) }
        androidx.compose.material3.AlertDialog(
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
                        com.truetank.app.domain.model.FuelBrand.entries.forEach { b ->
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
                androidx.compose.material3.TextButton(onClick = { showPinPumpDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DraftCheckPill(label: String, captured: Boolean) {
    val colors = LocalTrueTankColors.current
    val accent = if (captured) EmeraldAccent else colors.textSecondary
    Surface(
        color = if (captured) EmeraldAccent.copy(alpha = 0.14f) else colors.surface,
        border = BorderStroke(1.dp, if (captured) EmeraldAccent.copy(alpha = 0.55f) else colors.border),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = if (captured) "✓ $label" else label,
            color = accent,
            fontSize = 10.sp,
            fontWeight = if (captured) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

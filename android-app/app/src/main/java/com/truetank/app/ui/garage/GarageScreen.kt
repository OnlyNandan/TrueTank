package com.truetank.app.ui.garage

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.truetank.app.domain.model.MaintenanceCategory
import com.truetank.app.domain.model.VehicleStylePreset
import com.truetank.app.domain.model.VehicleType
import com.truetank.app.ui.components.TrueTankPaintSwatches
import com.truetank.app.ui.components.VehicleColorSwatchStrip
import com.truetank.app.ui.components.VehicleShowroomCanvas
import com.truetank.app.ui.components.VehicleStylePresetStrip
import com.truetank.app.ui.theme.AmberAccent
import com.truetank.app.ui.theme.CockpitMonoStyle
import com.truetank.app.ui.theme.CrimsonAccent
import com.truetank.app.ui.theme.ElectricBlueAccent
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GarageScreen(
    viewModel: GarageViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalTrueTankColors.current
    val context = LocalContext.current

    var showAddVehicle by remember { mutableStateOf(false) }
    var showAddReminder by remember { mutableStateOf(false) }
    var showTrashBin by remember { mutableStateOf(false) }
    var selectedShowroomId by remember { mutableStateOf<String?>(null) }
    val showroomVehicle = selectedShowroomId?.let { id -> state.vehicles.firstOrNull { it.id == id } }
        ?: state.vehicles.firstOrNull { it.isPrimary }
        ?: state.vehicles.firstOrNull()

    val openCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            val content = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { r -> r.readText() }
            if (content != null) viewModel.previewFuelioCsv(content)
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let {
            val csv = viewModel.buildExportCsv()
            context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { w -> w.write(csv) }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            val json = viewModel.buildFullJsonBackup()
            context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { w -> w.write(json) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Garage", color = colors.textPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
                Surface(
                    color = EmeraldAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.clickable { showAddVehicle = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Vehicle", color = EmeraldAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        state.statusMessage?.let { msg ->
            item {
                Surface(color = EmeraldAccent.copy(alpha = 0.14f), shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, color = EmeraldAccent, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::clearStatus) { Text("OK", fontSize = 12.sp) }
                    }
                }
            }
        }

        // Hero Interactive Vehicle Showroom (Zero-bloat 2.5D Canvas + Paint Studio)
        showroomVehicle?.let { activeVehicle ->
            val vLogs = state.allLogs.filter { it.vehicleId == activeVehicle.id }
            val latestOdo = vLogs.maxOfOrNull { it.odometer }
            val avgKmpl = vLogs.mapNotNull { it.calculatedMileage }.takeIf { it.isNotEmpty() }?.average()
                ?: activeVehicle.baselineMixedKmpl
            item {
                Surface(color = colors.surface, shape = RoundedCornerShape(24.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = activeVehicle.name,
                                    color = colors.textPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${activeVehicle.make} ${activeVehicle.model} • ${activeVehicle.year} • ${activeVehicle.fuelTypes.joinToString("/")} • ${activeVehicle.tankCapacityLiters.toInt()}L",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Surface(color = colors.surfaceElevated, shape = RoundedCornerShape(10.dp)) {
                                Text(
                                    text = avgKmpl?.let { "${"%.1f".format(it)} km/L" } ?: "Ready",
                                    style = CockpitMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EmeraldAccent),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        VehicleShowroomCanvas(
                            stylePreset = activeVehicle.stylePreset,
                            paintColorHex = activeVehicle.paintColorHex,
                            modifier = Modifier.fillMaxWidth().height(175.dp),
                            interactive = true
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = latestOdo?.let { "Odometer ${it.toInt()} km" } ?: "Odometer ready",
                                style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary)
                            )
                            Text("Drag ride to tilt", color = colors.textSecondary, fontSize = 11.sp)
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = colors.border)

                        VehicleColorSwatchStrip(
                            selectedColorHex = activeVehicle.paintColorHex,
                            onSelectColor = { swatch ->
                                viewModel.updateVehicleShowroom(activeVehicle.id, activeVehicle.stylePreset, swatch.colorHex)
                            }
                        )

                        VehicleStylePresetStrip(
                            selectedPreset = activeVehicle.stylePreset,
                            onSelectPreset = { preset ->
                                viewModel.updateVehicleShowroom(activeVehicle.id, preset, activeVehicle.paintColorHex)
                            }
                        )
                    }
                }
            }
        }

        // Apple-Wallet-style Clean Fleet List
        item {
            Surface(color = colors.surface, shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    state.vehicles.forEachIndexed { idx, vehicle ->
                        val vLogs = state.allLogs.filter { it.vehicleId == vehicle.id }
                        val avgKmpl = vLogs.mapNotNull { it.calculatedMileage }.takeIf { it.isNotEmpty() }?.average()
                        val isShowroomSelected = showroomVehicle?.id == vehicle.id

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isShowroomSelected) colors.surfaceElevated.copy(alpha = 0.65f) else Color.Transparent)
                                .clickable { selectedShowroomId = vehicle.id }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VehicleShowroomCanvas(
                                stylePreset = vehicle.stylePreset,
                                paintColorHex = vehicle.paintColorHex,
                                modifier = Modifier.width(68.dp).height(42.dp),
                                interactive = false
                            )

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(vehicle.name, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(
                                    text = "${vehicle.fuelTypes.joinToString("/")} • ${vehicle.tankCapacityLiters.toInt()}L${avgKmpl?.let { " • ${"%.1f".format(it)} km/L" } ?: ""}",
                                    style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary)
                                )
                            }

                            IconButton(onClick = { viewModel.setPrimaryVehicle(vehicle.id) }) {
                                Icon(
                                    Icons.Rounded.Star,
                                    contentDescription = "Primary",
                                    tint = if (vehicle.isPrimary) EmeraldAccent else colors.textSecondary
                                )
                            }
                            IconButton(onClick = { viewModel.softDeleteVehicle(vehicle.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Move to Trash", tint = colors.textSecondary)
                            }
                        }
                        if (idx < state.vehicles.lastIndex) {
                            HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                        }
                    }
                }
            }
        }

        // Reminders Section (iOS Grouped List)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Documents & Service", color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { showAddReminder = true }) { Text("+ Add", fontSize = 13.sp) }
            }
        }

        item {
            Surface(color = colors.surface, shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    state.expenses.forEachIndexed { idx, exp ->
                        val now = System.currentTimeMillis()
                        val daysLeft = exp.nextDueDate?.let { TimeUnit.MILLISECONDS.toDays(it - now).toInt() }
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(exp.category.name.replace('_', ' '), color = colors.textPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                Text("₹${"%.0f".format(exp.cost)}", style = CockpitMonoStyle.copy(fontSize = 14.sp, color = ElectricBlueAccent, fontWeight = FontWeight.SemiBold))
                            }
                            exp.notes?.let { Text(it, color = colors.textSecondary, fontSize = 12.sp) }
                            if (daysLeft != null) {
                                val progress = (1f - (daysLeft.coerceIn(0, 180) / 180f)).coerceIn(0.05f, 1f)
                                val barColor = when {
                                    daysLeft <= 10 -> CrimsonAccent
                                    daysLeft <= 25 -> AmberAccent
                                    else -> EmeraldAccent
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = barColor,
                                    trackColor = colors.border,
                                    modifier = Modifier.fillMaxWidth().height(5.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (daysLeft <= 0) "Overdue by ${-daysLeft}d" else "Due in $daysLeft days",
                                        style = CockpitMonoStyle.copy(fontSize = 11.sp, color = barColor)
                                    )
                                    TextButton(onClick = { viewModel.renewExpenseOneYear(exp) }) { Text("Renew +1y", fontSize = 11.sp) }
                                }
                            }
                        }
                        if (idx < state.expenses.lastIndex) {
                            HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                        }
                    }
                }
            }
        }

        // Import & Backup Grouped List
        item {
            Text("Import & Backups", color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        item {
            Surface(color = colors.surface, shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    GarageActionRow(Icons.Rounded.UploadFile, "Import Fuelio CSV", "Migrate logs with instant preview") {
                        openCsvLauncher.launch(arrayOf("text/*", "application/csv"))
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    GarageActionRow(Icons.Rounded.Download, "Export Fuelio CSV", "Standard spreadsheet backup") {
                        exportCsvLauncher.launch("truetank_fuelio_export.csv")
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    GarageActionRow(Icons.Rounded.DataObject, "Full JSON Backup", "Vehicles, logs & service records") {
                        exportJsonLauncher.launch("truetank_full_backup.json")
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    GarageActionRow(
                        Icons.Rounded.RestoreFromTrash,
                        "30-Day Trash Bin",
                        "${state.deletedVehicles.size + state.deletedLogs.size} deleted item(s)"
                    ) { showTrashBin = true }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }

    state.importPreview?.let { preview ->
        val defaultVehicleId = state.vehicles.firstOrNull { it.isPrimary }?.id ?: state.vehicles.firstOrNull()?.id
        AlertDialog(
            onDismissRequest = viewModel::dismissImportPreview,
            containerColor = colors.surface,
            title = { Text("Fuelio CSV Import", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Found ${preview.rows.size} log(s) (${preview.skippedLines} skipped)${preview.vehicleName?.let { " for $it" } ?: ""}.",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                    preview.rows.take(5).forEach { r ->
                        Text(
                            text = "${r.dateText.take(10)} • ${r.odometer} km • ${r.volumeLiters} L • ₹${r.totalCost}",
                            style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textPrimary)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = defaultVehicleId != null,
                    onClick = { defaultVehicleId?.let(viewModel::confirmImport) },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = Color(0xFF042F1E))
                ) { Text("Import ${preview.rows.size}") }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissImportPreview) { Text("Cancel") } }
        )
    }

    if (showTrashBin) {
        AlertDialog(
            onDismissRequest = { showTrashBin = false },
            containerColor = colors.surface,
            title = { Text("30-Day Trash Bin", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.deletedVehicles.isEmpty() && state.deletedLogs.isEmpty()) {
                        Text("Trash bin is empty.", color = colors.textSecondary, fontSize = 13.sp)
                    }
                    state.deletedVehicles.forEach { v ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Vehicle: ${v.name}", color = colors.textPrimary, fontSize = 12.sp)
                            TextButton(onClick = { viewModel.restoreVehicle(v.id) }) { Text("Restore") }
                        }
                    }
                    state.deletedLogs.forEach { l ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Log: ${l.odometer} km (${l.volumeLiters} L)", color = colors.textPrimary, fontSize = 12.sp)
                            TextButton(onClick = { viewModel.restoreLog(l.id) }) { Text("Restore") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTrashBin = false }) { Text("Close") } }
        )
    }

    if (showAddVehicle) {
        var name by remember { mutableStateOf("") }
        var make by remember { mutableStateOf("") }
        var model by remember { mutableStateOf("") }
        var yearText by remember { mutableStateOf("2025") }
        var capText by remember { mutableStateOf("13") }
        var type by remember { mutableStateOf(VehicleType.BIKE) }
        var stylePreset by remember { mutableStateOf(VehicleStylePreset.ADV_BIKE) }
        var paintHex by remember { mutableLongStateOf(TrueTankPaintSwatches.first().colorHex) }
        var selectedFuel by remember { mutableStateOf("PETROL") }

        AlertDialog(
            onDismissRequest = { showAddVehicle = false },
            containerColor = colors.surface,
            title = { Text("Add Vehicle", color = colors.textPrimary) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VehicleShowroomCanvas(
                        stylePreset = stylePreset,
                        paintColorHex = paintHex,
                        modifier = Modifier.fillMaxWidth().height(100.dp),
                        interactive = true
                    )
                    VehicleColorSwatchStrip(
                        selectedColorHex = paintHex,
                        onSelectColor = { paintHex = it.colorHex }
                    )
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nickname") }, singleLine = true)
                    OutlinedTextField(value = make, onValueChange = { make = it }, label = { Text("Make") }, singleLine = true)
                    OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = yearText,
                            onValueChange = { yearText = it },
                            label = { Text("Year") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = capText,
                            onValueChange = { capText = it },
                            label = { Text("Tank (L)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text("Fuel Type", color = colors.textSecondary, fontSize = 11.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PETROL", "DIESEL", "CNG", "HYBRID").forEach { f ->
                            FilterChip(selected = selectedFuel == f, onClick = { selectedFuel = f }, label = { Text(f, fontSize = 10.sp) })
                        }
                    }
                    Text("Body Style", color = colors.textSecondary, fontSize = 11.sp)
                    VehicleStylePresetStrip(
                        selectedPreset = stylePreset,
                        onSelectPreset = { preset ->
                            stylePreset = preset
                            type = when (preset) {
                                VehicleStylePreset.ADV_BIKE, VehicleStylePreset.CRUISER_BIKE, VehicleStylePreset.SPORT_BIKE -> {
                                    capText = "13"; VehicleType.BIKE
                                }
                                VehicleStylePreset.SCOOTER -> {
                                    capText = "6"; VehicleType.SCOOTER
                                }
                                VehicleStylePreset.SUV -> {
                                    capText = "55"; VehicleType.SUV
                                }
                                VehicleStylePreset.CAR_HATCH -> {
                                    capText = "42"; VehicleType.CAR
                                }
                            }
                        }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val y = yearText.toIntOrNull() ?: 2025
                    val c = capText.toDoubleOrNull() ?: 13.0
                    if (name.isNotBlank()) {
                        viewModel.addVehicle(
                            name = name.trim(),
                            make = make.ifBlank { "Custom" },
                            model = model.ifBlank { name.trim() },
                            year = y,
                            type = type,
                            fuelTypes = listOf(selectedFuel),
                            tankCapacity = c,
                            stylePreset = stylePreset,
                            paintColorHex = paintHex
                        )
                        showAddVehicle = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddVehicle = false }) { Text("Cancel") } }
        )
    }

    if (showAddReminder) {
        val targetVehicleId = state.vehicles.firstOrNull { it.isPrimary }?.id ?: state.vehicles.firstOrNull()?.id
        var cat by remember { mutableStateOf(MaintenanceCategory.SERVICE) }
        var costText by remember { mutableStateOf("") }
        var dueDaysText by remember { mutableStateOf("30") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddReminder = false },
            containerColor = colors.surface,
            title = { Text("Add Maintenance / Reminder", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MaintenanceCategory.entries.forEach { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c.name, fontSize = 10.sp) })
                        }
                    }
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it },
                        label = { Text("Cost (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dueDaysText,
                        onValueChange = { dueDaysText = it },
                        label = { Text("Next Due (days from now)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val vId = targetVehicleId ?: return@Button
                    val cost = costText.toDoubleOrNull() ?: 0.0
                    val due = dueDaysText.toLongOrNull()
                    viewModel.addMaintenanceExpense(vId, cat, cost, null, due, notes.ifBlank { null })
                    showAddReminder = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddReminder = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun GarageActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = LocalTrueTankColors.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ElectricBlueAccent, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = colors.textSecondary, fontSize = 11.sp)
        }
    }
}

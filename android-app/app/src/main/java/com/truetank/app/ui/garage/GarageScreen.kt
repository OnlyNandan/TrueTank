package com.truetank.app.ui.garage

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ElectricCar
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.truetank.app.domain.model.MaintenanceCategory
import com.truetank.app.domain.model.VehicleType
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

    val openCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            val content = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { r -> r.readText() }
            if (content != null) viewModel.previewFuelioCsv(content)
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let {
            val csv = viewModel.buildExportCsv()
            context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { w -> w.write(csv) }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            val json = viewModel.buildFullJsonBackup()
            context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { w -> w.write(json) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Garage & TCO", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Multi-vehicle fleet, Fuelio import & reminders", color = colors.textSecondary, fontSize = 12.sp)
                }
                OutlinedButton(onClick = { showAddVehicle = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Vehicle", fontSize = 12.sp)
                }
            }
        }

        state.statusMessage?.let { msg ->
            item {
                Surface(
                    color = EmeraldAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmeraldAccent),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, color = EmeraldAccent, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::clearStatus) { Text("OK", fontSize = 11.sp) }
                    }
                }
            }
        }

        // Fuelio CSV Import / Export + JSON Backup + 30-day Trash Bin
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { openCsvLauncher.launch(arrayOf("text/*", "application/csv")) }) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import Fuelio CSV", fontSize = 11.sp)
                }
                OutlinedButton(onClick = { exportCsvLauncher.launch("truetank_fuelio_export.csv") }) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export CSV", fontSize = 11.sp)
                }
                OutlinedButton(onClick = { exportJsonLauncher.launch("truetank_full_backup.json") }) {
                    Icon(Icons.Default.DataObject, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("JSON Backup", fontSize = 11.sp)
                }
                OutlinedButton(onClick = { showTrashBin = true }) {
                    Icon(Icons.Default.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Trash (${state.deletedVehicles.size + state.deletedLogs.size})", fontSize = 11.sp)
                }
            }
        }

        item {
            Text("VEHICLES", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }

        items(state.vehicles, key = { it.id }) { vehicle ->
            val vLogs = state.allLogs.filter { it.vehicleId == vehicle.id }
            val latestOdo = vLogs.maxOfOrNull { it.odometer }
            val avgKmpl = vLogs.mapNotNull { it.calculatedMileage }.takeIf { it.isNotEmpty() }?.average()
            val vIcon = when (vehicle.vehicleType) {
                VehicleType.BIKE, VehicleType.SCOOTER -> Icons.Default.TwoWheeler
                VehicleType.HYBRID -> Icons.Default.ElectricCar
                else -> Icons.Default.DirectionsCar
            }

            Surface(
                color = colors.surface,
                border = BorderStroke(1.dp, if (vehicle.isPrimary) EmeraldAccent else colors.border),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = (if (vehicle.isPrimary) EmeraldAccent else ElectricBlueAccent).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = vIcon,
                            contentDescription = null,
                            tint = if (vehicle.isPrimary) EmeraldAccent else ElectricBlueAccent,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${vehicle.name} (${vehicle.year})", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            text = "${vehicle.make} ${vehicle.model} • ${vehicle.fuelTypes.joinToString("/")} • ${vehicle.tankCapacityLiters}L",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "Odo ${latestOdo?.toInt() ?: 0} km${avgKmpl?.let { " • Avg ${"%.1f".format(it)} km/L" } ?: ""}",
                            style = CockpitMonoStyle.copy(fontSize = 11.sp, color = EmeraldAccent)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.setPrimaryVehicle(vehicle.id) }) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = "Primary vehicle",
                                tint = if (vehicle.isPrimary) EmeraldAccent else colors.textSecondary
                            )
                        }
                        IconButton(onClick = { viewModel.softDeleteVehicle(vehicle.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Move to Trash", tint = colors.textSecondary)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("MAINTENANCE & DOCUMENT REMINDERS", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { showAddReminder = true }) {
                    Text("+ Add Expense", fontSize = 12.sp)
                }
            }
        }

        items(state.expenses, key = { it.id }) { exp ->
            val now = System.currentTimeMillis()
            val daysLeft = exp.nextDueDate?.let { TimeUnit.MILLISECONDS.toDays(it - now).toInt() }
            Surface(
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(exp.category.name.replace('_', ' '), color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("₹${"%.0f".format(exp.cost)}", style = CockpitMonoStyle.copy(fontSize = 14.sp, color = ElectricBlueAccent, fontWeight = FontWeight.Bold))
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
                            modifier = Modifier.fillMaxWidth().height(6.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (daysLeft <= 0) "Overdue by ${-daysLeft} days" else "Due in $daysLeft days",
                                style = CockpitMonoStyle.copy(fontSize = 11.sp, color = barColor)
                            )
                            TextButton(onClick = { viewModel.renewExpenseOneYear(exp) }) {
                                Text("Renew (+1y)", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(36.dp)) }
    }

    state.importPreview?.let { preview ->
        val defaultVehicleId = state.vehicles.firstOrNull { it.isPrimary }?.id ?: state.vehicles.firstOrNull()?.id
        AlertDialog(
            onDismissRequest = viewModel::dismissImportPreview,
            containerColor = colors.surface,
            title = { Text("Fuelio CSV Import Preview", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Detected ${preview.rows.size} log(s) (${preview.skippedLines} skipped)${preview.vehicleName?.let { " for $it" } ?: ""}.",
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
                ) { Text("Import ${preview.rows.size} Logs") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissImportPreview) { Text("Cancel") }
            }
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
        var yearText by remember { mutableStateOf("2024") }
        var capText by remember { mutableStateOf("45") }
        var type by remember { mutableStateOf(VehicleType.CAR) }
        var selectedFuel by remember { mutableStateOf("DIESEL") }

        AlertDialog(
            onDismissRequest = { showAddVehicle = false },
            containerColor = colors.surface,
            title = { Text("Add Vehicle", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VehicleType.entries.forEach { vt ->
                            FilterChip(selected = type == vt, onClick = { type = vt }, label = { Text(vt.name, fontSize = 10.sp) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val y = yearText.toIntOrNull() ?: 2024
                    val c = capText.toDoubleOrNull() ?: 45.0
                    if (name.isNotBlank()) {
                        viewModel.addVehicle(name.trim(), make.ifBlank { "Custom" }, model.ifBlank { name.trim() }, y, type, listOf(selectedFuel), c)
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

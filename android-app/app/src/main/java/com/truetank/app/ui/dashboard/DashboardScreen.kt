package com.truetank.app.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.truetank.app.domain.engine.AnomalyEngine
import com.truetank.app.domain.model.DrivingMode
import com.truetank.app.ui.components.AnomalyBanner
import com.truetank.app.ui.components.BrandBadge
import com.truetank.app.ui.components.CocoBadge
import com.truetank.app.ui.components.FuelPriceTrendChart
import com.truetank.app.ui.components.MileageTrendChart
import com.truetank.app.ui.components.SpendBreakdownCard
import com.truetank.app.ui.components.SpendSlice
import com.truetank.app.ui.components.TelemetryCard
import com.truetank.app.ui.theme.AmberAccent
import com.truetank.app.ui.theme.CockpitMonoStyle
import com.truetank.app.ui.theme.CrimsonAccent
import com.truetank.app.ui.theme.ElectricBlueAccent
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalTrueTankColors.current
    var vehicleMenuOpen by remember { mutableStateOf(false) }
    var showTripCalculator by remember { mutableStateOf(false) }
    var expandedLogId by remember { mutableStateOf<String?>(null) }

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
                    Text("Cockpit Telemetry", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Personal mileage, TCO & fuel quality", color = colors.textSecondary, fontSize = 12.sp)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showTripCalculator = true }) {
                        Icon(Icons.Default.Calculate, contentDescription = "Trip Cost Estimator", tint = EmeraldAccent)
                    }
                    Box {
                        OutlinedButton(onClick = { vehicleMenuOpen = true }, shape = RoundedCornerShape(10.dp)) {
                            Text(state.selectedVehicle?.name ?: "Vehicle", fontSize = 12.sp)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(expanded = vehicleMenuOpen, onDismissRequest = { vehicleMenuOpen = false }) {
                            state.vehicles.forEach { v ->
                                DropdownMenuItem(
                                    text = { Text("${v.name} (${v.make})") },
                                    onClick = {
                                        viewModel.selectVehicle(v.id)
                                        vehicleMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hero Vehicle Efficiency Card
        item {
            Surface(
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(EmeraldAccent.copy(alpha = 0.12f), ElectricBlueAccent.copy(alpha = 0.06f))
                            )
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${state.selectedVehicle?.make ?: ""} ${state.selectedVehicle?.model ?: "Vehicle"}",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Tracked ${"%.0f".format(state.totalDistanceKm)} km • ${state.recentLogs.size} logs",
                                style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("PERSONAL BEST", color = colors.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = state.personalBestKmpl?.let { "${"%.2f".format(it)} km/L" } ?: "--",
                                style = CockpitMonoStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = EmeraldAccent)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ModeChipStat("CITY", state.cityAvgKmpl, Modifier.weight(1f))
                        ModeChipStat("HIGHWAY", state.highwayAvgKmpl, Modifier.weight(1f))
                        ModeChipStat("MIXED", state.mixedAvgKmpl, Modifier.weight(1f))
                    }
                }
            }
        }

        // Fuel-vs-Vehicle Anomaly Banner
        state.activeAnomaly?.let { diag ->
            item {
                AnomalyBanner(
                    headline = diag.headline,
                    detail = diag.detail,
                    isCritical = diag.cause == AnomalyEngine.AnomalyCause.FUEL_SUSPECT
                )
            }
        }

        // KPI Telemetry Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryCard(
                        label = "Last Mileage",
                        value = state.lastMileageKmpl?.let { "%.2f".format(it) } ?: "--",
                        unit = "km/L",
                        accentColor = EmeraldAccent,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCard(
                        label = "Rolling Baseline",
                        value = state.rollingBaselineKmpl?.let { "%.2f".format(it) } ?: "--",
                        unit = "km/L",
                        accentColor = ElectricBlueAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryCard(
                        label = "Running Cost",
                        value = state.runningCostPerKm?.let { "₹%.2f".format(it) } ?: "--",
                        unit = "/km",
                        accentColor = AmberAccent,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCard(
                        label = "30d Fuel Spend",
                        value = "₹%.0f".format(state.monthlyFuelSpend),
                        subtitle = "Total TCO ₹${"%.0f".format(state.totalTco)}",
                        accentColor = EmeraldAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            MileageTrendChart(
                points = state.mileageChartPoints,
                baselineKmpl = state.rollingBaselineKmpl
            )
        }

        item { FuelPriceTrendChart(prices = state.priceTrend) }

        item {
            SpendBreakdownCard(
                slices = listOf(
                    SpendSlice("Fuel", state.totalFuelSpend, EmeraldAccent),
                    SpendSlice("Service, Insurance & Tolls", state.totalMaintenanceSpend, ElectricBlueAccent)
                )
            )
        }

        if (state.bestBunks.isNotEmpty()) {
            item {
                Surface(
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("MY BEST VS. WORST BUNKS", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        state.bestBunks.forEachIndexed { idx, rank ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("#${idx + 1} ${rank.station.name}", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        BrandBadge(brand = rank.station.brand)
                                        CocoBadge(status = rank.station.cocoStatus)
                                    }
                                }
                                Text(
                                    text = "${"%.2f".format(rank.avgMileageKmpl)} km/L",
                                    style = CockpitMonoStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = EmeraldAccent)
                                )
                            }
                        }

                        val worstDistinct = state.worstBunks.filter { w ->
                            state.bestBunks.none { b -> b.station.id == w.station.id } ||
                                state.bestBunks.size > 1
                        }.take(2)
                        if (worstDistinct.isNotEmpty()) {
                            Text("LOWEST REALIZED MILEAGE", color = CrimsonAccent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            worstDistinct.forEach { rank ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(rank.station.name, color = colors.textSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                    Text(
                                        text = "${"%.2f".format(rank.avgMileageKmpl)} km/L",
                                        style = CockpitMonoStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CrimsonAccent)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("RECENT REFUEL LOGS (TAP FOR TELEMETRY)", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }

        items(state.recentLogs, key = { it.id }) { log ->
            val dateStr = remember(log.loggedAt) {
                SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(log.loggedAt))
            }
            val stationName = log.stationId?.let { state.stationMap[it]?.name } ?: "Manual Station"
            val prevStationName = log.previousStationId?.let { state.stationMap[it]?.name }
            val expanded = expandedLogId == log.id

            Surface(
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.clickable { expandedLogId = if (expanded) null else log.id }
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(stationName, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                text = "$dateStr • ${"%.0f".format(log.odometer)} km • ${"%.2f".format(log.volumeLiters)} L @ ₹${"%.2f".format(log.pricePerLiter)}",
                                style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = log.calculatedMileage?.let { "${"%.2f".format(it)} km/L" } ?: log.fillType.name,
                                style = CockpitMonoStyle.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if ((log.baselineDeltaPct ?: 0.0) <= -10.0) CrimsonAccent else EmeraldAccent
                                )
                            )
                            IconButton(onClick = { viewModel.softDeleteLog(log.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Move to Trash", tint = colors.textSecondary)
                            }
                        }
                    }

                    AnimatedVisibility(visible = expanded) {
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Total ₹${"%.2f".format(log.totalCost)} • ${log.fuelGrade} • ${log.drivingMode.name}",
                                    style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary)
                                )
                                if (log.ocrVerified) {
                                    Icon(Icons.Default.Verified, contentDescription = "OCR Verified", tint = EmeraldAccent, modifier = Modifier.size(13.dp))
                                }
                            }
                            log.dispenserDensity?.let { d ->
                                Text("Dispenser Density: $d kg/m³", style = CockpitMonoStyle.copy(fontSize = 11.sp, color = ElectricBlueAccent))
                            }
                            prevStationName?.let { prev ->
                                Text(
                                    text = "FQI attributed to previous fill: $prev (${if (log.eligibleForFqi) "Eligible" else "Excluded"})",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            log.notes?.let { n ->
                                Text("Notes: $n", color = colors.textSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(36.dp)) }
    }

    if (showTripCalculator) {
        var distText by remember { mutableStateOf("300") }
        var mode by remember { mutableStateOf(DrivingMode.HIGHWAY) }
        val dist = distText.toDoubleOrNull() ?: 0.0
        val kmpl = when (mode) {
            DrivingMode.CITY -> state.cityAvgKmpl
            DrivingMode.HIGHWAY -> state.highwayAvgKmpl
            DrivingMode.MIXED -> state.mixedAvgKmpl
        } ?: state.rollingBaselineKmpl ?: 18.0
        val litresNeeded = if (kmpl > 0) dist / kmpl else 0.0
        val estCost = litresNeeded * state.latestFuelRate

        AlertDialog(
            onDismissRequest = { showTripCalculator = false },
            containerColor = colors.surface,
            title = { Text("Trip Fuel & Cost Estimator", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = distText,
                        onValueChange = { distText = it },
                        label = { Text("Planned Trip Distance (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DrivingMode.entries.forEach { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.name, fontSize = 11.sp) })
                        }
                    }
                    Surface(
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.border),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Using ${"%.1f".format(kmpl)} km/L @ ₹${"%.2f".format(state.latestFuelRate)}/L", color = colors.textSecondary, fontSize = 11.sp)
                            Text("Fuel Needed: ${"%.1f".format(litresNeeded)} L", style = CockpitMonoStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ElectricBlueAccent))
                            Text("Estimated Cost: ₹${"%.0f".format(estCost)}", style = CockpitMonoStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = EmeraldAccent))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTripCalculator = false }) { Text("Done") } }
        )
    }
}

@Composable
private fun ModeChipStat(label: String, kmpl: Double?, modifier: Modifier = Modifier) {
    val colors = LocalTrueTankColors.current
    Surface(
        modifier = modifier,
        color = colors.surface.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, colors.border),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = colors.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(
                text = kmpl?.let { "%.1f".format(it) } ?: "--",
                style = CockpitMonoStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            )
        }
    }
}

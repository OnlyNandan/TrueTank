package com.truetank.app.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.truetank.app.ui.components.FuelPriceTrendChart
import com.truetank.app.ui.components.MileageTrendChart
import com.truetank.app.ui.components.SpendBreakdownCard
import com.truetank.app.ui.components.SpendSlice
import com.truetank.app.ui.components.TelemetryCard
import com.truetank.app.ui.components.VehicleShowroomCanvas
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
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Insights, 1 = Timeline (Fuelio style)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Logbook",
                    color = colors.textPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = colors.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.clickable { showTripCalculator = true }
                    ) {
                        Icon(
                            Icons.Rounded.Calculate,
                            contentDescription = "Trip Cost Estimator",
                            tint = EmeraldAccent,
                            modifier = Modifier.padding(9.dp).size(20.dp)
                        )
                    }

                    Box {
                        Surface(
                            color = colors.surface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clickable { vehicleMenuOpen = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(state.selectedVehicle?.name ?: "Vehicle", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                        DropdownMenu(expanded = vehicleMenuOpen, onDismissRequest = { vehicleMenuOpen = false }) {
                            state.vehicles.forEach { v ->
                                DropdownMenuItem(
                                    text = { Text("${v.name} (${v.fuelTypes.joinToString("/")})") },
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

        // Apple-style Segmented Control: Insights | Timeline
        item {
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    listOf("Insights", "Timeline (${state.recentLogs.size})").forEachIndexed { idx, title ->
                        val active = selectedTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) colors.surfaceElevated else Color.Transparent)
                                .clickable { selectedTab = idx }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = title,
                                color = if (active) colors.textPrimary else colors.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        if (selectedTab == 0) {
            // Hero Efficiency & Tank Range Card
            item {
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Latest Tank Mileage", color = colors.textSecondary, fontSize = 13.sp)
                                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = state.lastMileageKmpl?.let { "%.2f".format(it) } ?: "--",
                                        style = CockpitMonoStyle.copy(fontSize = 36.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                    )
                                    Text(
                                        text = "km/L",
                                        color = EmeraldAccent,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(bottom = 5.dp)
                                    )
                                }
                                state.personalBestKmpl?.let { best ->
                                    Text(
                                        text = "Best ${"%.1f".format(best)} km/L",
                                        style = CockpitMonoStyle.copy(fontSize = 12.sp, color = EmeraldAccent)
                                    )
                                }
                            }
                            state.selectedVehicle?.let { veh ->
                                VehicleShowroomCanvas(
                                    stylePreset = veh.stylePreset,
                                    paintColorHex = veh.paintColorHex,
                                    modifier = Modifier.width(114.dp).height(68.dp),
                                    interactive = false
                                )
                            }
                        }

                        // Rivian/Ather-style Range Confidence Strip
                        state.estimatedTankRangeKm?.let { fullRangeKm ->
                            Surface(
                                color = colors.surfaceElevated,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("Full Tank Range", color = colors.textSecondary, fontSize = 11.sp)
                                        Text(
                                            text = "~${fullRangeKm.toInt()} km",
                                            style = CockpitMonoStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                        )
                                    }
                                    state.nextPitstopOdometerKm?.let { stopOdo ->
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("Safe Pitstop By", color = colors.textSecondary, fontSize = 11.sp)
                                            Text(
                                                text = "Odo ${stopOdo.toInt()} km",
                                                style = CockpitMonoStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AmberAccent)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ModePill("City", state.cityAvgKmpl, Modifier.weight(1f))
                            ModePill("Highway", state.highwayAvgKmpl, Modifier.weight(1f))
                            ModePill("Mixed", state.mixedAvgKmpl, Modifier.weight(1f))
                        }
                    }
                }
            }

            state.activeAnomaly?.let { diag ->
                item {
                    AnomalyBanner(
                        headline = diag.headline,
                        detail = diag.detail,
                        isCritical = diag.cause == AnomalyEngine.AnomalyCause.FUEL_SUSPECT
                    )
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TelemetryCard(
                        label = "Running Cost",
                        value = state.runningCostPerKm?.let { "₹%.2f".format(it) } ?: "--",
                        unit = "/km",
                        subtitle = "${"%.0f".format(state.totalDistanceKm)} km tracked",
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

            item {
                MileageTrendChart(points = state.mileageChartPoints, baselineKmpl = state.rollingBaselineKmpl)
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
                    Surface(color = colors.surface, shape = RoundedCornerShape(20.dp)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Your Top Performing Pumps", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            state.bestBunks.forEachIndexed { idx, rank ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${idx + 1}. ${rank.station.name}", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                        Text("${rank.station.brand.name} • ${rank.fillCount} fill(s)", color = colors.textSecondary, fontSize = 11.sp)
                                    }
                                    Text(
                                        text = "${"%.2f".format(rank.avgMileageKmpl)} km/L",
                                        style = CockpitMonoStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = EmeraldAccent)
                                    )
                                }
                                if (idx < state.bestBunks.lastIndex) {
                                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Fuelio-Inspired Clean Monthly Grouped Timeline
            val monthFmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
            val dayFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
            val grouped = state.recentLogs.groupBy { monthFmt.format(Date(it.loggedAt)) }

            grouped.forEach { (month, logsInMonth) ->
                item(key = "hdr_$month") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(month, color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "₹${"%.0f".format(logsInMonth.sumOf { it.totalCost })}",
                            style = CockpitMonoStyle.copy(fontSize = 13.sp, color = colors.textSecondary)
                        )
                    }
                }

                item(key = "grp_$month") {
                    Surface(color = colors.surface, shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            logsInMonth.forEachIndexed { idx, log ->
                                val stationName = log.stationId?.let { state.stationMap[it]?.name } ?: "Manual Station"
                                val expanded = expandedLogId == log.id
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { expandedLogId = if (expanded) null else log.id }
                                        .padding(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(stationName, color = colors.textPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 1)
                                            Text(
                                                text = "${dayFmt.format(Date(log.loggedAt))} • ${"%.0f".format(log.odometer)} km • ${"%.2f".format(log.volumeLiters)} L",
                                                style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary)
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = log.calculatedMileage?.let { "${"%.2f".format(it)} km/L" } ?: log.fillType.name,
                                                style = CockpitMonoStyle.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if ((log.baselineDeltaPct ?: 0.0) <= -10.0) CrimsonAccent else EmeraldAccent
                                                )
                                            )
                                            Text(
                                                text = "₹${"%.0f".format(log.totalCost)}",
                                                style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary)
                                            )
                                        }
                                    }

                                    AnimatedVisibility(visible = expanded) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text("${log.fuelGrade} • ₹${"%.2f".format(log.pricePerLiter)}/L", style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary))
                                                    if (log.ocrVerified) {
                                                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(13.dp))
                                                    }
                                                }
                                                log.dispenserDensity?.let { d ->
                                                    Text("Density $d kg/m³", style = CockpitMonoStyle.copy(fontSize = 11.sp, color = ElectricBlueAccent))
                                                }
                                            }
                                            IconButton(onClick = { viewModel.softDeleteLog(log.id) }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Move to Trash", tint = CrimsonAccent)
                                            }
                                        }
                                    }
                                }
                                if (idx < logsInMonth.lastIndex) {
                                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showTripCalculator) {
        var distText by remember { mutableStateOf("300") }
        var mode by remember { mutableStateOf(DrivingMode.HIGHWAY) }
        var riders by remember { mutableIntStateOf(1) }
        val dist = distText.toDoubleOrNull() ?: 0.0
        val kmpl = when (mode) {
            DrivingMode.CITY -> state.cityAvgKmpl
            DrivingMode.HIGHWAY -> state.highwayAvgKmpl
            DrivingMode.MIXED -> state.mixedAvgKmpl
        } ?: state.rollingBaselineKmpl ?: 18.0
        val litresNeeded = if (kmpl > 0) dist / kmpl else 0.0
        val estCost = litresNeeded * state.latestFuelRate
        val perRiderCost = estCost / riders.coerceAtLeast(1)

        AlertDialog(
            onDismissRequest = { showTripCalculator = false },
            containerColor = colors.surface,
            title = { Text("Trip & Ride Split Estimator", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("100", "250", "500").forEach { preset ->
                            FilterChip(
                                selected = distText == preset,
                                onClick = { distText = preset },
                                label = { Text("${preset} km", fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = distText,
                        onValueChange = { distText = it },
                        label = { Text("Distance (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DrivingMode.entries.forEach { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.name, fontSize = 11.sp) })
                        }
                    }
                    Text("Split Cost (Riders)", color = colors.textSecondary, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 2, 3, 4, 6).forEach { count ->
                            FilterChip(
                                selected = riders == count,
                                onClick = { riders = count },
                                label = { Text("${count}x", fontSize = 11.sp) }
                            )
                        }
                    }
                    Surface(color = colors.surfaceElevated, shape = RoundedCornerShape(12.dp)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Using ${"%.1f".format(kmpl)} km/L @ ₹${"%.2f".format(state.latestFuelRate)}/L", color = colors.textSecondary, fontSize = 11.sp)
                            Text("Fuel Needed: ${"%.1f".format(litresNeeded)} L", style = CockpitMonoStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ElectricBlueAccent))
                            Text("Total Fuel: ₹${"%.0f".format(estCost)}", style = CockpitMonoStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = EmeraldAccent))
                            if (riders > 1) {
                                Text("Per Rider ($riders): ₹${"%.0f".format(perRiderCost)}", style = CockpitMonoStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AmberAccent))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTripCalculator = false }) { Text("Done") } }
        )
    }
}

@Composable
private fun ModePill(label: String, kmpl: Double?, modifier: Modifier = Modifier) {
    val colors = LocalTrueTankColors.current
    Surface(
        modifier = modifier,
        color = colors.surfaceElevated,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = colors.textSecondary, fontSize = 11.sp)
            Text(
                text = kmpl?.let { "%.1f".format(it) } ?: "--",
                style = CockpitMonoStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            )
        }
    }
}

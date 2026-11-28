package com.truetank.app.ui.map

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.truetank.app.data.location.Coordinates
import com.truetank.app.data.location.LocationService
import com.truetank.app.domain.model.Station
import com.truetank.app.domain.model.StationAmenities
import com.truetank.app.domain.model.StationPrice
import com.truetank.app.domain.model.StationVerification
import com.truetank.app.domain.model.VerificationType
import com.truetank.app.ui.components.BrandBadge
import com.truetank.app.ui.components.CocoBadge
import com.truetank.app.ui.components.FqiRing
import com.truetank.app.ui.theme.AmberAccent
import com.truetank.app.ui.theme.CockpitMonoStyle
import com.truetank.app.ui.theme.CrimsonAccent
import com.truetank.app.ui.theme.ElectricBlueAccent
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StationBottomSheetContent(
    station: Station,
    prices: List<StationPrice>,
    verifications: List<StationVerification>,
    userCoords: Coordinates,
    onNavigateClick: () -> Unit,
    onLogRefuelHere: () -> Unit,
    onUpdatePrice: (grade: String, price: Double) -> Unit,
    onUpvotePrice: (priceId: String) -> Unit,
    onToggleAmenity: (StationAmenities) -> Unit,
    onLogDensity: (grade: String, density: Double) -> Unit,
    onReportShortFuel: (String) -> Unit,
    onVerifySignboard: (VerificationType, String) -> Unit
) {
    val colors = LocalTrueTankColors.current
    val context = LocalContext.current
    var showPriceDialog by remember { mutableStateOf(false) }
    var showDensityDialog by remember { mutableStateOf(false) }
    var signboardDialogType by remember { mutableStateOf<VerificationType?>(null) }

    val distKm = LocationService.distanceMeters(userCoords.lat, userCoords.lng, station.lat, station.lng) / 1000.0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + FQI Score Ring + Share button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FqiRing(score = station.fqiScore, size = 64.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = station.name,
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrandBadge(brand = station.brand)
                    CocoBadge(status = station.cocoStatus)
                }
                val sign = if (station.fqiDeltaPct >= 0) "+" else ""
                Text(
                    text = "$sign${"%.1f".format(station.fqiDeltaPct)}% vs baselines • ${station.fqiSampleCount} tanks • ${"%.1f".format(distKm)} km",
                    style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary)
                )
            }
            IconButton(
                onClick = {
                    val shareText = "${station.name} (${station.brand.name}) — TrueTank FQI ${station.fqiScore}/100 (${station.cocoStatus.name})\n${station.address}, ${station.city}"
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Station FQI"))
                }
            ) {
                Icon(Icons.Default.Share, contentDescription = "Share Station", tint = colors.textSecondary)
            }
        }

        Text(
            text = "${station.address} • ${station.city}${station.highwayCode?.let { " • $it" } ?: ""}",
            color = colors.textSecondary,
            fontSize = 12.sp
        )

        // Primary Cockpit Actions: Navigate + Log Refuel Here (Glove-friendly 48dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onNavigateClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricBlueAccent,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Navigate", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = onLogRefuelHere,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldAccent,
                    contentColor = Color(0xFF042F1E)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Default.LocalGasStation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pitstop Log", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Rider Anti-Scam Checklist
        Surface(
            color = colors.surfaceElevated,
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Verified, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(16.dp))
                Text(
                    text = "Pre-fill check: confirm 0.00 reset • ask printed density slip • watch nozzle lock",
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
            }
        }

        if (station.scamAlertCount > 0) {
            Surface(
                color = CrimsonAccent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, CrimsonAccent.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = CrimsonAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${station.scamAlertCount} community short-fuel / quality alert(s) in past 30 days",
                        color = CrimsonAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // GPS-gated COCO Lifecycle Verification Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { signboardDialogType = VerificationType.COCO_SIGNBOARD },
                modifier = Modifier.weight(1f)
            ) {
                Text("Verify Signboard (${station.cocoConfirmations}/3)", fontSize = 11.sp, color = EmeraldAccent)
            }
            OutlinedButton(
                onClick = { signboardDialogType = VerificationType.COCO_DIVESTED_REPORT },
                modifier = Modifier.weight(1f)
            ) {
                Text("Report Divested (${station.cocoDisputes}/3)", fontSize = 11.sp, color = AmberAccent)
            }
        }

        // Crowdsourced Fuel Prices
        Surface(
            color = colors.surfaceElevated,
            border = BorderStroke(1.dp, colors.border),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("LIVE FUEL PRICES", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { showPriceDialog = true }) {
                        Text("Update Price", fontSize = 12.sp)
                    }
                }
                if (prices.isEmpty()) {
                    Text("No prices reported yet — tap Update Price.", color = colors.textSecondary, fontSize = 12.sp)
                } else {
                    prices.forEach { price ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(price.fuelGrade, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "₹${"%.2f".format(price.pricePerUnit)}/L",
                                    style = CockpitMonoStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = EmeraldAccent)
                                )
                                Spacer(Modifier.width(8.dp))
                                IconButton(onClick = { onUpvotePrice(price.id) }) {
                                    Icon(Icons.Default.ThumbUp, contentDescription = "Confirm price", tint = ElectricBlueAccent)
                                }
                                Text("${price.upvotes}", style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary))
                            }
                        }
                    }
                }
            }
        }

        // BIS Density Check + Short Fuel Report
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { showDensityDialog = true },
                modifier = Modifier.weight(1f)
            ) {
                Text("Log Density Check", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { onReportShortFuel("Dispenser short-delivery / tampering suspected") },
                modifier = Modifier.weight(1f)
            ) {
                Text("Report Short Fuel", color = AmberAccent, fontSize = 12.sp)
            }
        }

        val latestDensity = verifications.firstOrNull { it.verificationType == VerificationType.DENSITY_CHECK }
        latestDensity?.let { v ->
            Text(
                text = "Latest BIS density verification: ${v.payloadJson}",
                style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary)
            )
        }

        // Community Amenities (1-tap toggles)
        Text("AMENITIES (TAP TO UPDATE)", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val a = station.amenities
            FilterChip(selected = a.cleanWashroom, onClick = { onToggleAmenity(a.copy(cleanWashroom = !a.cleanWashroom)) }, label = { Text("Clean Washroom", fontSize = 11.sp) })
            FilterChip(selected = a.freeAir, onClick = { onToggleAmenity(a.copy(freeAir = !a.freeAir)) }, label = { Text("Free Air", fontSize = 11.sp) })
            FilterChip(selected = a.nitrogen, onClick = { onToggleAmenity(a.copy(nitrogen = !a.nitrogen)) }, label = { Text("Nitrogen", fontSize = 11.sp) })
            FilterChip(selected = a.open24x7, onClick = { onToggleAmenity(a.copy(open24x7 = !a.open24x7)) }, label = { Text("24/7 Open", fontSize = 11.sp) })
            FilterChip(selected = a.drinkingWater, onClick = { onToggleAmenity(a.copy(drinkingWater = !a.drinkingWater)) }, label = { Text("Water", fontSize = 11.sp) })
            FilterChip(selected = a.cng, onClick = { onToggleAmenity(a.copy(cng = !a.cng)) }, label = { Text("CNG", fontSize = 11.sp) })
            FilterChip(selected = a.evFast, onClick = { onToggleAmenity(a.copy(evFast = !a.evFast)) }, label = { Text("EV Fast", fontSize = 11.sp) })
        }

        Spacer(Modifier.height(20.dp))
    }

    if (showPriceDialog) {
        var grade by remember { mutableStateOf("PETROL") }
        var priceText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPriceDialog = false },
            containerColor = colors.surface,
            title = { Text("Report Fuel Price", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        station.fuelGrades.forEach { g ->
                            FilterChip(selected = grade == g, onClick = { grade = g }, label = { Text(g, fontSize = 11.sp) })
                        }
                    }
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Price ₹/L") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        priceText.toDoubleOrNull()?.let { p ->
                            if (p in 40.0..250.0) {
                                onUpdatePrice(grade, p)
                                showPriceDialog = false
                            }
                        }
                    }
                ) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { showPriceDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDensityDialog) {
        var grade by remember { mutableStateOf("PETROL") }
        var densityText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDensityDialog = false },
            containerColor = colors.surface,
            title = { Text("Log Dispenser Density", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "BIS BS-VI Spec: Petrol 720–775 kg/m³ • Diesel 810–845 kg/m³",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PETROL", "XP95", "DIESEL").forEach { g ->
                            FilterChip(selected = grade == g, onClick = { grade = g }, label = { Text(g, fontSize = 11.sp) })
                        }
                    }
                    OutlinedTextField(
                        value = densityText,
                        onValueChange = { densityText = it },
                        label = { Text("Density (kg/m³)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        densityText.toDoubleOrNull()?.let { d ->
                            onLogDensity(grade, d)
                            showDensityDialog = false
                        }
                    }
                ) { Text("Verify") }
            },
            dismissButton = { TextButton(onClick = { showDensityDialog = false }) { Text("Cancel") } }
        )
    }

    signboardDialogType?.let { type ->
        SignboardVerificationDialog(
            station = station,
            verificationType = type,
            userCoords = userCoords,
            onDismiss = { signboardDialogType = null },
            onSubmitPhoto = { path ->
                onVerifySignboard(type, path)
                signboardDialogType = null
            }
        )
    }
}

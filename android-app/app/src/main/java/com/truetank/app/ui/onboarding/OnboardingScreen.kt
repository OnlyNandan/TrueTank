package com.truetank.app.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.truetank.app.domain.model.VehicleType
import com.truetank.app.ui.components.VehicleColorSwatchStrip
import com.truetank.app.ui.components.VehicleShowroomCanvas
import com.truetank.app.ui.components.VehicleStylePresetStrip
import com.truetank.app.ui.theme.ElectricBlueAccent
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalTrueTankColors.current
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val locOk = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        viewModel.updatePermissions(locOk, camOk)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val loc = (results[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (results[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        val cam = results[Manifest.permission.CAMERA] == true
        viewModel.updatePermissions(loc, cam)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TrueTank",
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp
            )
            if (pagerState.currentPage < 2) {
                TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(2) } }) {
                    Text("Skip", color = colors.textSecondary, fontSize = 14.sp)
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { page ->
            when (page) {
                0 -> WelcomeStep()
                1 -> VehicleSetupStep(state = state, viewModel = viewModel)
                else -> PermissionsStep(
                    hasLocation = state.hasLocationPermission,
                    hasCamera = state.hasCameraPermission,
                    onRequestPermissions = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                Manifest.permission.CAMERA
                            )
                        )
                    }
                )
            }
        }

        // Apple-style Page Indicator Dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 16.dp)
        ) {
            repeat(3) { idx ->
                val active = pagerState.currentPage == idx
                val dotColor by animateColorAsState(
                    if (active) EmeraldAccent else colors.border,
                    label = "dot"
                )
                Box(
                    modifier = Modifier
                        .height(7.dp)
                        .width(if (active) 22.dp else 7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }

        Button(
            onClick = {
                if (pagerState.currentPage < 2) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                } else {
                    viewModel.completeOnboarding()
                }
            },
            enabled = !state.isFinishing,
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldAccent,
                contentColor = Color(0xFF042F1E)
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = when (pagerState.currentPage) {
                    0 -> "Continue"
                    1 -> if (state.addCustomVehicle && state.vehicleName.isNotBlank()) "Save Vehicle & Continue" else "Continue with Demo Fleet"
                    else -> "Start Using TrueTank"
                },
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun WelcomeStep() {
    val colors = LocalTrueTankColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(listOf(EmeraldAccent.copy(alpha = 0.25f), ElectricBlueAccent.copy(alpha = 0.25f)))
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.LocalGasStation,
                contentDescription = null,
                tint = EmeraldAccent,
                modifier = Modifier.size(42.dp)
            )
        }

        Spacer(Modifier.height(24.dp))

        Text(
            text = "Know Every Drop.\nOwn Your Mileage.",
            color = colors.textPrimary,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            letterSpacing = (-0.5).sp
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Built for Indian petrol, diesel & CNG drivers with offline receipt scanning and real-world station quality scores.",
            color = colors.textSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(32.dp))

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            OnboardingFeatureRow(
                icon = Icons.Default.DocumentScanner,
                accent = EmeraldAccent,
                title = "3-Second On-Device OCR",
                subtitle = "Scan thermal bills, pump meters & odometers offline with zero cloud cost."
            )
            OnboardingFeatureRow(
                icon = Icons.Default.Verified,
                accent = ElectricBlueAccent,
                title = "Fuel Quality Index (FQI)",
                subtitle = "Compare stations by verified tank-to-tank mileage & BS-VI density checks."
            )
            OnboardingFeatureRow(
                icon = Icons.Default.Shield,
                accent = Color(0xFFFF9F0A),
                title = "Verified COCO Network",
                subtitle = "Find official IOCL, BPCL & HPCL company-operated pumps near your GPS."
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleSetupStep(
    state: OnboardingUiState,
    viewModel: OnboardingViewModel
) {
    val colors = LocalTrueTankColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Add Your Ride",
            color = colors.textPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Supports Petrol, Diesel, CNG, Cars, SUVs & Bikes. You can also explore with our pre-loaded demo fleet.",
            color = colors.textSecondary,
            fontSize = 14.sp
        )

        Spacer(Modifier.height(20.dp))

        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                VehicleShowroomCanvas(
                    stylePreset = state.stylePreset,
                    paintColorHex = state.paintColorHex,
                    modifier = Modifier.fillMaxWidth().height(115.dp),
                    interactive = true
                )

                VehicleColorSwatchStrip(
                    selectedColorHex = state.paintColorHex,
                    onSelectColor = { viewModel.setPaintColorHex(it.colorHex) }
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ride Silhouette", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    VehicleStylePresetStrip(
                        selectedPreset = state.stylePreset,
                        onSelectPreset = viewModel::setStylePreset
                    )
                }

                OutlinedTextField(
                    value = state.vehicleName,
                    onValueChange = viewModel::setVehicleName,
                    label = { Text("Nickname (e.g. Himalayan 450, Creta)") },
                    leadingIcon = { Icon(Icons.Default.DirectionsCar, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Fuel Type", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("PETROL", "DIESEL", "CNG", "HYBRID").forEach { fuel ->
                            FilterChip(
                                selected = state.fuelType == fuel,
                                onClick = { viewModel.setFuelType(fuel) },
                                label = { Text(fuel, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = state.tankCapacityText,
                    onValueChange = viewModel::setTankCapacity,
                    label = { Text("Tank Capacity (Litres)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun PermissionsStep(
    hasLocation: Boolean,
    hasCamera: Boolean,
    onRequestPermissions: () -> Unit
) {
    val colors = LocalTrueTankColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Enable Live GPS\n& 3-Second Scan",
            color = colors.textPrimary,
            fontSize = 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            letterSpacing = (-0.4).sp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "TrueTank uses your GPS to discover pumps right around you and match fill-ups automatically.",
            color = colors.textSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(26.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            PermissionStatusCard(
                icon = Icons.Default.LocationOn,
                title = "Live GPS Location",
                subtitle = if (hasLocation) "Granted — auto-detects nearby pumps & blue map dot" else "Finds pumps near you & verifies fill-ups within 200m",
                granted = hasLocation,
                onClick = onRequestPermissions
            )
            PermissionStatusCard(
                icon = Icons.Default.CameraAlt,
                title = "Camera (On-Device OCR)",
                subtitle = if (hasCamera) "Granted — instant receipt & meter scanning ready" else "Scans thermal receipts & odometer locally (zero uploads)",
                granted = hasCamera,
                onClick = onRequestPermissions
            )
        }

        Spacer(Modifier.height(20.dp))

        if (!hasLocation || !hasCamera) {
            Surface(
                color = ElectricBlueAccent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ElectricBlueAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onRequestPermissions)
            ) {
                Text(
                    text = "Allow Location & Camera Permissions",
                    color = ElectricBlueAccent,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 14.dp)
                )
            }
        }
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String
) {
    val colors = LocalTrueTankColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = colors.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun PermissionStatusCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalTrueTankColors.current
    val accent = if (granted) EmeraldAccent else ElectricBlueAccent
    Surface(
        color = colors.surface,
        shape = RoundedCornerShape(16.dp),
        border = if (granted) BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f)) else null,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (granted) Icons.Default.CheckCircle else icon,
                    contentDescription = null,
                    tint = accent
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(subtitle, color = colors.textSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
    }
}


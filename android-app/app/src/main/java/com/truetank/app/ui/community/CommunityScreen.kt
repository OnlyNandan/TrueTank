package com.truetank.app.ui.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.truetank.app.domain.model.UserTier
import com.truetank.app.ui.theme.AmberAccent
import com.truetank.app.ui.theme.CockpitMonoStyle
import com.truetank.app.ui.theme.ElectricBlueAccent
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors
import com.truetank.app.ui.theme.TrueTankColors

private val ALL_SCOUT_BADGES = listOf(
    "FIRST_SCAN" to "First 3s Scan",
    "COCO_HUNTER" to "COCO Hunter",
    "DENSITY_AUDITOR" to "Density Auditor",
    "HIGHWAY_SCOUT" to "Highway Scout",
    "OCTANE_GUARDIAN" to "Octane Guardian"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityScreen(
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    viewModel: CommunityViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalTrueTankColors.current
    val haptics = LocalHapticFeedback.current
    val user = state.user
    val unlockedSet = (user?.badges ?: emptyList()).toSet()
    var showEditNameDialog by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf("") }

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = colors.surface,
            title = {
                Text("Edit Rider Name", color = colors.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { if (it.length <= 28) nameDraft = it },
                    singleLine = true,
                    label = { Text("Display Name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameDraft.isNotBlank()) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.updateDisplayName(nameDraft)
                            showEditNameDialog = false
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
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
            Text("Profile", color = colors.textPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
        }

        // Driver Profile Card
        item {
            val xp = user?.xpPoints ?: 0
            val tier = user?.tier ?: UserTier.ROOKIE
            val nextTier = UserTier.entries.firstOrNull { it.minXp > xp }
            val progress = if (nextTier != null) {
                ((xp - tier.minXp).toFloat() / (nextTier.minXp - tier.minXp).coerceAtLeast(1)).coerceIn(0f, 1f)
            } else 1f
            val trackedDisplay = if (state.distanceUnit == "MI") {
                "${(state.trackedDistanceKm * 0.621371).toInt()} mi"
            } else {
                "${state.trackedDistanceKm.toInt()} km"
            }

            Surface(color = colors.surface, shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = user?.displayName ?: "Driver",
                                    color = colors.textPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        nameDraft = user?.displayName.orEmpty()
                                        showEditNameDialog = true
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "Edit display name",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text("${tier.label} • ${"%.2f".format(user?.trustScore ?: 1.0)}x trust weight", color = EmeraldAccent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        Text("$xp XP", style = CockpitMonoStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ElectricBlueAccent))
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        color = EmeraldAccent,
                        trackColor = colors.border,
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                    Text(
                        text = nextTier?.let { "${it.minXp - xp} XP to ${it.label}" } ?: "Highest Scout Tier Unlocked",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    Text(
                        text = "Total Fills: ${state.totalLogsCount} • Tracked: $trackedDisplay",
                        style = CockpitMonoStyle.copy(fontSize = 12.sp, color = colors.textSecondary)
                    )
                }
            }
        }

        // Badges Card
        item {
            Surface(color = colors.surface, shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Scout Badges", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ALL_SCOUT_BADGES.forEach { (id, title) ->
                            val unlocked = id in unlockedSet
                            val accent = if (unlocked) EmeraldAccent else colors.textSecondary
                            Surface(
                                color = if (unlocked) EmeraldAccent.copy(alpha = 0.14f) else colors.surfaceElevated,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (unlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(title, color = accent, fontSize = 11.sp, fontWeight = if (unlocked) FontWeight.SemiBold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Cloud Sync Status
        item {
            Surface(color = colors.surface, shape = RoundedCornerShape(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (state.isSupabaseConfigured) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = if (state.isSupabaseConfigured) EmeraldAccent else AmberAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.isSupabaseConfigured) "Supabase Cloud Sync Active" else "Offline Mode",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "${state.pendingSyncCount} local item(s) waiting for background sync",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    TextButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.triggerSync()
                        }
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Sync", fontSize = 12.sp)
                    }
                }
            }
        }

        // Apple-Settings-style Preferences
        item {
            Surface(color = colors.surface, shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Dark Appearance", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text("Midnight obsidian map & cockpit", color = colors.textSecondary, fontSize = 12.sp)
                        }
                        Switch(
                            checked = isDarkTheme,
                            onCheckedChange = { enabled ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleTheme(enabled)
                            }
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Distance Unit", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("KM", "MI").forEach { unit ->
                                FilterChip(
                                    selected = state.distanceUnit == unit,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setDistanceUnit(unit)
                                    },
                                    label = { Text(unit, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.replayOnboarding()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = ElectricBlueAccent, modifier = Modifier.size(20.dp))
                        Text("Replay Welcome & Vehicle Setup", color = ElectricBlueAccent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Play Store Privacy & Accuracy Transparency
        item {
            Surface(color = colors.surface, shape = RoundedCornerShape(20.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(18.dp))
                        Text("Privacy & Accuracy", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    PrivacyRow(
                        icon = Icons.Rounded.Lock,
                        title = "100% On-Device ML Kit OCR",
                        subtitle = "Bill & dispenser photos never leave your phone; only numeric totals are logged.",
                        colors = colors
                    )
                    PrivacyRow(
                        icon = Icons.Rounded.VerifiedUser,
                        title = "Strict Zero-UPI Policy",
                        subtitle = "TrueTank never asks for, reads, or stores UPI receipts, VPAs, or payment data.",
                        colors = colors
                    )
                    PrivacyRow(
                        icon = Icons.Rounded.EmojiEvents,
                        title = "FQI Anti-Tamper Trimmed Mean",
                        subtitle = "Station scores weigh COCO pedigree, GPS proximity, and outlier-trimmed rider logs.",
                        colors = colors
                    )
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun PrivacyRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    colors: TrueTankColors
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp).padding(top = 2.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = colors.textSecondary, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

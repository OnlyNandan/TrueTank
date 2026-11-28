package com.truetank.app.ui.community

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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

private val ALL_SCOUT_BADGES = listOf(
    "FIRST_SCAN" to "First 3s Scan",
    "COCO_HUNTER" to "COCO Hunter",
    "DENSITY_AUDITOR" to "BIS Density Auditor",
    "HIGHWAY_SCOUT" to "Highway Pitstop Scout",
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
    val user = state.user
    val unlockedSet = (user?.badges ?: emptyList()).toSet()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Text("Community & Sync", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Trust tier, badges, offline sync queue & preferences", color = colors.textSecondary, fontSize = 12.sp)
        }

        // Driver Profile & XP Card
        item {
            val xp = user?.xpPoints ?: 0
            val tier = user?.tier ?: UserTier.ROOKIE
            val nextTier = UserTier.entries.firstOrNull { it.minXp > xp }
            val progress = if (nextTier != null) {
                ((xp - tier.minXp).toFloat() / (nextTier.minXp - tier.minXp).coerceAtLeast(1)).coerceIn(0f, 1f)
            } else 1f

            Surface(
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(user?.displayName ?: "Driver", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("Tier: ${tier.label} • Trust ${"%.2f".format(user?.trustScore ?: 1.0)}x", color = EmeraldAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text("$xp XP", style = CockpitMonoStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ElectricBlueAccent))
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        color = EmeraldAccent,
                        trackColor = colors.border,
                        modifier = Modifier.fillMaxWidth().height(7.dp)
                    )
                    Text(
                        text = nextTier?.let { "${it.minXp - xp} XP to ${it.label}" } ?: "Max Trust Tier Reached",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Scout Badge Showcase
        item {
            Surface(
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SCOUT BADGE SHOWCASE", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ALL_SCOUT_BADGES.forEach { (id, title) ->
                            val unlocked = id in unlockedSet
                            val accent = if (unlocked) EmeraldAccent else colors.textSecondary
                            Surface(
                                color = if (unlocked) EmeraldAccent.copy(alpha = 0.14f) else colors.surfaceElevated,
                                border = BorderStroke(1.dp, if (unlocked) EmeraldAccent.copy(alpha = 0.5f) else colors.border),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (unlocked) Icons.Default.EmojiEvents else Icons.Default.Lock,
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

        // FQI Integrity & Proof Weights Card
        item {
            Surface(
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("HOW YOUR LOGS POWER FQI", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text("• OCR Scan + GPS (<200m): 1.00x proof weight", style = CockpitMonoStyle.copy(fontSize = 11.sp, color = EmeraldAccent))
                    Text("• GPS-Verified Manual: 0.60x proof weight", style = CockpitMonoStyle.copy(fontSize = 11.sp, color = ElectricBlueAccent))
                    Text("• Manual (No GPS): 0.25x proof weight", style = CockpitMonoStyle.copy(fontSize = 11.sp, color = colors.textSecondary))
                    Text("• Mixed partial stations stay private (never pollute FQI)", color = colors.textSecondary, fontSize = 11.sp)
                }
            }
        }

        // Offline Sync Queue Monitor
        item {
            Surface(
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (state.isSupabaseConfigured) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = if (state.isSupabaseConfigured) EmeraldAccent else AmberAccent
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.isSupabaseConfigured) "Supabase Cloud Sync Active" else "100% Offline Mode",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = if (state.isSupabaseConfigured) {
                                    "${state.pendingSyncCount} record(s) queued for delta sync"
                                } else {
                                    "Add SUPABASE_URL & SUPABASE_ANON_KEY in local.properties to enable cloud sync (${state.pendingSyncCount} local logs ready)."
                                },
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    OutlinedButton(onClick = viewModel::triggerSync, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Sync, contentDescription = null)
                        Text("Run WorkManager Sync Check", fontSize = 12.sp)
                    }
                }
            }
        }

        // Preferences
        item {
            Surface(
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("COCKPIT SETTINGS", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Obsidian Dark Mode", color = colors.textPrimary, fontSize = 14.sp)
                            Text("High-contrast night driving cockpit", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        Switch(checked = isDarkTheme, onCheckedChange = onToggleTheme)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Distance Unit", color = colors.textPrimary, fontSize = 14.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("KM", "MI").forEach { unit ->
                                FilterChip(
                                    selected = state.distanceUnit == unit,
                                    onClick = { viewModel.setDistanceUnit(unit) },
                                    label = { Text(unit, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("CONTRIBUTION LOG", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        if (state.recentVerifications.isEmpty()) {
            item {
                Text(
                    text = "Verify a COCO signboard, report fuel prices, or log BIS density checks on the Map to earn Scout XP.",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
        } else {
            items(state.recentVerifications, key = { it.id }) { v ->
                Surface(
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(v.verificationType.name.replace('_', ' '), color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(v.syncStatus.name, style = CockpitMonoStyle.copy(fontSize = 11.sp, color = EmeraldAccent))
                    }
                }
            }
        }

        item { Spacer(Modifier.height(36.dp)) }
    }
}

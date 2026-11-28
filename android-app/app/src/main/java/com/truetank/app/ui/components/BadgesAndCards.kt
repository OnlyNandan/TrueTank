package com.truetank.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.truetank.app.domain.model.CocoStatus
import com.truetank.app.domain.model.FuelBrand
import com.truetank.app.ui.theme.AmberAccent
import com.truetank.app.ui.theme.CockpitMonoStyle
import com.truetank.app.ui.theme.CrimsonAccent
import com.truetank.app.ui.theme.CyanAccent
import com.truetank.app.ui.theme.ElectricBlueAccent
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors

fun fqiColor(score: Int): Color = when {
    score >= 80 -> EmeraldAccent
    score >= 60 -> AmberAccent
    else -> CrimsonAccent
}

fun brandStyle(brand: FuelBrand): Pair<String, Color> = when (brand) {
    FuelBrand.IOCL -> "IOCL" to Color(0xFFF97316)
    FuelBrand.BPCL -> "BPCL" to Color(0xFF3B82F6)
    FuelBrand.HPCL -> "HPCL" to Color(0xFFEF4444)
    FuelBrand.SHELL -> "SHELL" to Color(0xFFFACC15)
    FuelBrand.JIO_BP -> "JIO-BP" to Color(0xFF14B8A6)
    FuelBrand.NAYARA -> "NAYARA" to Color(0xFF8B5CF6)
    FuelBrand.OTHER -> "FUEL" to CyanAccent
}

@Composable
fun BrandBadge(
    brand: FuelBrand,
    modifier: Modifier = Modifier
) {
    val (label, color) = brandStyle(brand)
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun FqiRing(
    score: Int,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val accent = fqiColor(score)
    val trackColor = LocalTrueTankColors.current.border
    val animatedSweep by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100) / 100f) * 360f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "fqi_sweep"
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val strokeWidth = 5.5.dp.toPx()
            drawArc(
                color = accent.copy(alpha = 0.10f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth + 4.dp.toPx())
            )
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = score.toString(),
                style = CockpitMonoStyle.copy(
                    fontSize = (size.value * 0.29f).sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            )
        }
    }
}

@Composable
fun CocoBadge(
    status: CocoStatus,
    modifier: Modifier = Modifier
) {
    val (label, color, icon) = when (status) {
        CocoStatus.COCO_VERIFIED -> Triple("Verified COCO", EmeraldAccent, Icons.Default.Verified)
        CocoStatus.COCO_SCRAPED -> Triple("COCO • Official List", ElectricBlueAccent, Icons.Default.Shield)
        CocoStatus.COCO_DISPUTED -> Triple("COCO Disputed", AmberAccent, Icons.Default.Warning)
        CocoStatus.DEALER -> Triple("Dealer Outlet", LocalTrueTankColors.current.textSecondary, null)
        CocoStatus.PRIVATE -> Triple("Private Network", ElectricBlueAccent.copy(alpha = 0.85f), null)
    }

    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = color,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = label,
                color = color,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun TelemetryCard(
    label: String,
    value: String,
    unit: String = "",
    subtitle: String? = null,
    accentColor: Color = EmeraldAccent,
    modifier: Modifier = Modifier
) {
    val colors = LocalTrueTankColors.current
    Surface(
        modifier = modifier,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(accentColor.copy(alpha = 0.85f), accentColor.copy(alpha = 0.15f))
                        )
                    )
            )
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label.uppercase(),
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.7.sp
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = value,
                        style = CockpitMonoStyle.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    )
                    if (unit.isNotBlank()) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = unit,
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun AnomalyBanner(
    headline: String,
    detail: String,
    isCritical: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = if (isCritical) CrimsonAccent else AmberAccent
    val colors = LocalTrueTankColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.18f))
                    .padding(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = headline,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = headline,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    text = detail,
                    color = colors.textPrimary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

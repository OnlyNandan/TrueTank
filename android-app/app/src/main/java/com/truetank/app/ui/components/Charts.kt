package com.truetank.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.truetank.app.ui.theme.AmberAccent
import com.truetank.app.ui.theme.CockpitMonoStyle
import com.truetank.app.ui.theme.CrimsonAccent
import com.truetank.app.ui.theme.ElectricBlueAccent
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors
import kotlin.math.abs

data class LineChartPoint(
    val label: String,
    val value: Double,
    val deltaPct: Double? = null,
    val detailText: String = ""
)

data class SpendSlice(
    val label: String,
    val amount: Double,
    val color: Color
)

@Composable
fun MileageTrendChart(
    points: List<LineChartPoint>,
    baselineKmpl: Double?,
    modifier: Modifier = Modifier
) {
    val colors = LocalTrueTankColors.current
    var selectedIdx by remember(points.size) { mutableIntStateOf((points.size - 1).coerceAtLeast(0)) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("MILEAGE TREND (TAP NODES)", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                baselineKmpl?.let {
                    Text(
                        text = "Baseline ${"%.1f".format(it)} km/L",
                        style = CockpitMonoStyle.copy(fontSize = 11.sp, color = ElectricBlueAccent)
                    )
                }
            }

            if (points.size < 2) {
                Text("Need at least 2 full-tank logs to chart mileage trend.", color = colors.textSecondary, fontSize = 12.sp)
            } else {
                val activePoint = points.getOrNull(selectedIdx)
                activePoint?.let { pt ->
                    val deltaStr = pt.deltaPct?.let { d ->
                        val sign = if (d >= 0) "+" else ""
                        " ($sign${"%.1f".format(d)}%)"
                    } ?: ""
                    val ptColor = when {
                        (pt.deltaPct ?: 0.0) <= -10.0 -> CrimsonAccent
                        (pt.deltaPct ?: 0.0) < -3.0 -> AmberAccent
                        else -> EmeraldAccent
                    }
                    Surface(
                        color = colors.surfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = pt.detailText.ifBlank { pt.label },
                                color = colors.textPrimary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${"%.2f".format(pt.value)} km/L$deltaStr",
                                style = CockpitMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ptColor)
                            )
                        }
                    }
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                val padX = 14.dp.toPx()
                                val w = (size.width - padX * 2).coerceAtLeast(1f)
                                val frac = ((offset.x - padX) / w).coerceIn(0f, 1f)
                                val idx = kotlin.math.round(frac * (points.size - 1)).toInt()
                                selectedIdx = idx.coerceIn(0, points.lastIndex)
                            }
                        }
                ) {
                    val values = points.map { it.value }
                    val minV = ((values.minOrNull() ?: 0.0) - 2.0).coerceAtLeast(0.0)
                    val maxV = (values.maxOrNull() ?: 30.0) + 2.0
                    val range = (maxV - minV).coerceAtLeast(1.0)

                    val padX = 14.dp.toPx()
                    val padY = 14.dp.toPx()
                    val w = size.width - padX * 2
                    val h = size.height - padY * 2

                    // Subtle horizontal cockpit gridlines
                    listOf(0.25f, 0.5f, 0.75f).forEach { f ->
                        val gy = padY + h * f
                        drawLine(
                            color = colors.border.copy(alpha = 0.55f),
                            start = Offset(padX, gy),
                            end = Offset(padX + w, gy),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Baseline dashed line
                    baselineKmpl?.let { base ->
                        val yBase = padY + h * (1f - ((base - minV) / range).toFloat()).coerceIn(0f, 1f)
                        drawLine(
                            color = ElectricBlueAccent.copy(alpha = 0.75f),
                            start = Offset(padX, yBase),
                            end = Offset(padX + w, yBase),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                        )
                    }

                    val coords = points.mapIndexed { idx, pt ->
                        val x = padX + (idx.toFloat() / (points.size - 1)) * w
                        val y = padY + h * (1f - ((pt.value - minV) / range).toFloat())
                        Offset(x, y)
                    }

                    // Area gradient fill under curve
                    val fillPath = Path().apply {
                        moveTo(coords.first().x, padY + h)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, padY + h)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(EmeraldAccent.copy(alpha = 0.25f), Color.Transparent),
                            startY = padY,
                            endY = padY + h
                        )
                    )

                    val linePath = Path().apply {
                        coords.forEachIndexed { idx, offset ->
                            if (idx == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                        }
                    }
                    drawPath(
                        path = linePath,
                        color = EmeraldAccent,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )

                    coords.forEachIndexed { idx, offset ->
                        val delta = points[idx].deltaPct ?: 0.0
                        val dotColor = when {
                            delta <= -10.0 -> CrimsonAccent
                            delta < -3.0 -> AmberAccent
                            else -> EmeraldAccent
                        }
                        if (idx == selectedIdx) {
                            drawCircle(color = dotColor.copy(alpha = 0.28f), radius = 10.dp.toPx(), center = offset)
                        }
                        drawCircle(color = dotColor, radius = if (idx == selectedIdx) 5.5.dp.toPx() else 4.dp.toPx(), center = offset)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(points.first().label, color = colors.textSecondary, fontSize = 10.sp, maxLines = 1)
                    Text(
                        text = "Peak ${"%.1f".format(points.maxOf { it.value })} • Low ${"%.1f".format(points.minOf { it.value })}",
                        style = CockpitMonoStyle.copy(fontSize = 10.sp, color = colors.textSecondary)
                    )
                    Text(points.last().label, color = colors.textSecondary, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun FuelPriceTrendChart(
    prices: List<Double>,
    modifier: Modifier = Modifier
) {
    val colors = LocalTrueTankColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("FUEL RATE TREND (₹/L)", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                if (prices.isNotEmpty()) {
                    val minP = prices.min()
                    val maxP = prices.max()
                    Text(
                        text = "₹${"%.2f".format(minP)} – ₹${"%.2f".format(maxP)}",
                        style = CockpitMonoStyle.copy(fontSize = 11.sp, color = AmberAccent)
                    )
                }
            }
            if (prices.size < 2) {
                Text("Not enough logs yet.", color = colors.textSecondary, fontSize = 12.sp)
            } else {
                Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                    val minV = (prices.minOrNull() ?: 90.0) - 1.5
                    val maxV = (prices.maxOrNull() ?: 110.0) + 1.5
                    val range = (maxV - minV).coerceAtLeast(1.0)
                    val pad = 10.dp.toPx()
                    val w = size.width - pad * 2
                    val h = size.height - pad * 2

                    val coords = prices.mapIndexed { idx, p ->
                        val x = pad + (idx.toFloat() / (prices.size - 1)) * w
                        val y = pad + h * (1f - ((p - minV) / range).toFloat())
                        Offset(x, y)
                    }

                    val fillPath = Path().apply {
                        moveTo(coords.first().x, pad + h)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, pad + h)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(AmberAccent.copy(alpha = 0.22f), Color.Transparent),
                            startY = pad,
                            endY = pad + h
                        )
                    )

                    val path = Path().apply {
                        coords.forEachIndexed { idx, c ->
                            if (idx == 0) moveTo(c.x, c.y) else lineTo(c.x, c.y)
                        }
                    }
                    drawPath(path, color = AmberAccent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                    coords.forEach { drawCircle(color = AmberAccent, radius = 3.dp.toPx(), center = it) }
                }
            }
        }
    }
}

@Composable
fun SpendBreakdownCard(
    slices: List<SpendSlice>,
    modifier: Modifier = Modifier
) {
    val colors = LocalTrueTankColors.current
    val total = slices.sumOf { it.amount }.coerceAtLeast(1.0)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("TCO SPEND BREAKDOWN (FUEL VS MAINTENANCE)", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

            Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
                var startX = 0f
                slices.filter { it.amount > 0 }.forEach { slice ->
                    val segW = (slice.amount / total).toFloat() * size.width
                    drawRoundRect(
                        color = slice.color,
                        topLeft = Offset(startX, 0f),
                        size = Size(segW.coerceAtLeast(4f), size.height),
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )
                    startX += segW
                }
            }

            slices.forEach { slice ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(slice.label, color = slice.color, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(
                        text = "₹${"%.0f".format(slice.amount)} (${"%.0f".format((slice.amount / total) * 100)}%)",
                        style = CockpitMonoStyle.copy(fontSize = 12.sp, color = colors.textPrimary)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

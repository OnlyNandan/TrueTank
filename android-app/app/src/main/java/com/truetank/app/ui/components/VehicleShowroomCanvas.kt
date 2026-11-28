package com.truetank.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.truetank.app.domain.model.VehicleStylePreset
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors

data class PaintSwatch(
    val name: String,
    val colorHex: Long
)

val TrueTankPaintSwatches = listOf(
    PaintSwatch("Hanle Black", 0xFF1F242BL),
    PaintSwatch("Kaza Brown", 0xFF8C7A6BL),
    PaintSwatch("Kamet White", 0xFFE2E8F0L),
    PaintSwatch("Halcyon Green", 0xFF10B981L),
    PaintSwatch("Racing Blue", 0xFF2563EBL),
    PaintSwatch("Crimson Red", 0xFFDC2626L),
    PaintSwatch("Gunmetal", 0xFF64748BL),
    PaintSwatch("Saffron", 0xFFD97706L)
)

fun paintNameForHex(hex: Long): String =
    TrueTankPaintSwatches.firstOrNull { it.colorHex == hex }?.name ?: "Custom Finish"

/**
 * Lightweight pure-Canvas interactive 2.5D showroom replacing heavy 3D mesh bundles.
 * Supports smooth horizontal drag parallax, ambient paint glow, and custom colorways
 * across 6 bike, scooter, hatch/sedan, and SUV body silhouettes.
 */
@Composable
fun VehicleShowroomCanvas(
    stylePreset: VehicleStylePreset,
    paintColorHex: Long,
    modifier: Modifier = Modifier,
    interactive: Boolean = true
) {
    val colors = LocalTrueTankColors.current
    val animatedPaint by animateColorAsState(
        targetValue = Color(paintColorHex),
        label = "paintColor"
    )
    var targetTilt by remember { mutableFloatStateOf(0f) }
    val tilt by animateFloatAsState(
        targetValue = targetTilt,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 240f),
        label = "showroomTilt"
    )

    val dragModifier = if (interactive) {
        Modifier.pointerInput(stylePreset) {
            detectHorizontalDragGestures(
                onDragEnd = { targetTilt = 0f },
                onDragCancel = { targetTilt = 0f },
                onHorizontalDrag = { _, dragAmount ->
                    targetTilt = (targetTilt + dragAmount / 240f).coerceIn(-1f, 1f)
                }
            )
        }
    } else {
        Modifier
    }

    val isDark = colors.isDark
    val trimDark = if (isDark) Color(0xFF101318) else Color(0xFF1E242E)
    val rimAlloy = if (isDark) Color(0xFFD6DCE5) else Color(0xFF475569)
    val frameSteel = if (isDark) Color(0xFF333B48) else Color(0xFF4B5563)
    val glassTint = if (isDark) Color(0xFF2B394B) else Color(0xFF64748B)
    val tireRubber = Color(0xFF14171C)

    Box(modifier = modifier.then(dragModifier)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val px = tilt * (w * 0.045f)

            // Soft Rivian-style radial paint reflection behind the vehicle
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animatedPaint.copy(alpha = if (isDark) 0.24f else 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f + px * 0.6f, h * 0.56f),
                    radius = w * 0.45f
                ),
                radius = w * 0.48f,
                center = Offset(w * 0.5f + px * 0.6f, h * 0.56f)
            )

            // Studio turntable ground shadow & clean floor horizon line
            val groundY = h * 0.80f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = if (isDark) 0.55f else 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f + px * 0.2f, groundY),
                    radius = w * 0.40f
                ),
                topLeft = Offset(w * 0.12f + px * 0.2f, groundY - h * 0.05f),
                size = Size(w * 0.76f, h * 0.11f)
            )

            // Subtle headlight beam cone forward (right)
            val beamOrigin = Offset(w * 0.74f + px, groundY - h * 0.30f)
            drawPath(
                path = Path().apply {
                    moveTo(beamOrigin.x, beamOrigin.y)
                    lineTo(w * 0.98f, groundY - h * 0.36f)
                    lineTo(w * 0.98f, groundY - h * 0.10f)
                    close()
                },
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFFFFF7D6).copy(alpha = 0.22f), Color.Transparent),
                    startX = beamOrigin.x,
                    endX = w * 0.98f
                )
            )

            when (stylePreset) {
                VehicleStylePreset.ADV_BIKE -> drawAdvBike(
                    w, h, groundY, px, animatedPaint, trimDark, frameSteel, tireRubber, rimAlloy
                )
                VehicleStylePreset.CRUISER_BIKE -> drawCruiserBike(
                    w, h, groundY, px, animatedPaint, trimDark, frameSteel, tireRubber, rimAlloy
                )
                VehicleStylePreset.SPORT_BIKE -> drawSportBike(
                    w, h, groundY, px, animatedPaint, trimDark, frameSteel, tireRubber, rimAlloy
                )
                VehicleStylePreset.SCOOTER -> drawScooter(
                    w, h, groundY, px, animatedPaint, trimDark, frameSteel, tireRubber, rimAlloy
                )
                VehicleStylePreset.CAR_HATCH -> drawHatchSedan(
                    w, h, groundY, px, animatedPaint, trimDark, glassTint, tireRubber, rimAlloy
                )
                VehicleStylePreset.SUV -> drawSuv(
                    w, h, groundY, px, animatedPaint, trimDark, glassTint, tireRubber, rimAlloy
                )
            }
        }
    }
}

private fun DrawScope.drawWheel(
    center: Offset,
    radius: Float,
    tireColor: Color,
    rimColor: Color,
    spokes: Int = 8,
    tiltPx: Float = 0f
) {
    // Outer tire
    drawCircle(color = tireColor, radius = radius, center = center)
    drawCircle(color = Color.White.copy(alpha = 0.08f), radius = radius * 0.96f, center = center, style = Stroke(width = radius * 0.05f))
    // Inner rim
    val rimR = radius * 0.64f
    drawCircle(color = Color(0xFF1F242B), radius = rimR, center = center)
    drawCircle(color = rimColor, radius = rimR, center = center, style = Stroke(width = radius * 0.08f))
    // Brake rotor
    drawCircle(color = rimColor.copy(alpha = 0.35f), radius = radius * 0.42f, center = center, style = Stroke(width = radius * 0.04f))
    // Spokes
    val angleStep = (2.0 * Math.PI / spokes).toFloat()
    val shiftAngle = tiltPx * 0.02f
    for (i in 0 until spokes) {
        val a = i * angleStep + shiftAngle
        drawLine(
            color = rimColor.copy(alpha = 0.72f),
            start = Offset(center.x + kotlin.math.cos(a) * radius * 0.14f, center.y + kotlin.math.sin(a) * radius * 0.14f),
            end = Offset(center.x + kotlin.math.cos(a) * rimR * 0.92f, center.y + kotlin.math.sin(a) * rimR * 0.92f),
            strokeWidth = (radius * 0.055f).coerceAtLeast(1.5f)
        )
    }
    // Hub
    drawCircle(color = rimColor, radius = radius * 0.14f, center = center)
}

private fun DrawScope.drawAdvBike(
    w: Float, h: Float, groundY: Float, px: Float,
    paint: Color, trimDark: Color, frameSteel: Color, tire: Color, rim: Color
) {
    val wheelR = h * 0.175f
    val rearWheel = Offset(w * 0.30f + px * 0.8f, groundY - wheelR)
    val frontWheel = Offset(w * 0.69f + px * 1.15f, groundY - wheelR)
    val ax = px * 0.95f

    drawWheel(rearWheel, wheelR, tire, rim, spokes = 12, tiltPx = px)
    drawWheel(frontWheel, wheelR * 1.06f, tire, rim, spokes = 14, tiltPx = px)

    // Upswept rally exhaust
    drawLine(
        color = frameSteel,
        start = Offset(w * 0.46f + ax, groundY - wheelR * 0.7f),
        end = Offset(w * 0.25f + ax, groundY - wheelR * 1.38f),
        strokeWidth = h * 0.045f,
        cap = StrokeCap.Round
    )

    // Engine & sump guard block
    drawRoundRect(
        color = trimDark,
        topLeft = Offset(w * 0.41f + ax, groundY - wheelR * 1.55f),
        size = Size(w * 0.14f, wheelR * 0.95f),
        cornerRadius = CornerRadius(8f, 8f)
    )
    // Trellis frame & swingarm
    drawLine(color = frameSteel, start = rearWheel, end = Offset(w * 0.44f + ax, groundY - wheelR * 1.15f), strokeWidth = h * 0.03f, cap = StrokeCap.Round)
    drawLine(color = paint.copy(alpha = 0.7f), start = Offset(w * 0.46f + ax, groundY - wheelR * 1.6f), end = Offset(w * 0.61f + ax, groundY - wheelR * 2.2f), strokeWidth = h * 0.025f)

    // Long USD front forks
    drawLine(
        color = Color(0xFFD4A74A),
        start = frontWheel,
        end = Offset(w * 0.60f + ax, groundY - wheelR * 2.55f),
        strokeWidth = h * 0.036f,
        cap = StrokeCap.Round
    )

    // Tall ADV windshield + round rally headlamp
    drawPath(
        path = Path().apply {
            moveTo(w * 0.62f + ax, groundY - wheelR * 2.45f)
            lineTo(w * 0.64f + ax, groundY - wheelR * 3.15f)
            lineTo(w * 0.60f + ax, groundY - wheelR * 3.22f)
            close()
        },
        color = Color.White.copy(alpha = 0.26f)
    )
    drawCircle(color = Color(0xFFFFF5CC), radius = h * 0.042f, center = Offset(w * 0.65f + ax, groundY - wheelR * 2.38f))

    // High front rally beak (painted)
    drawPath(
        path = Path().apply {
            moveTo(w * 0.60f + ax, groundY - wheelR * 2.10f)
            lineTo(w * 0.73f + ax, groundY - wheelR * 1.92f)
            lineTo(w * 0.64f + ax, groundY - wheelR * 1.80f)
            close()
        },
        color = paint
    )

    // Sculpted Himalayan-style tank (painted with highlight gradient)
    val tankPath = Path().apply {
        moveTo(w * 0.46f + ax, groundY - wheelR * 1.80f)
        quadraticTo(w * 0.51f + ax, groundY - wheelR * 2.65f, w * 0.61f + ax, groundY - wheelR * 2.30f)
        lineTo(w * 0.59f + ax, groundY - wheelR * 1.72f)
        close()
    }
    drawPath(
        path = tankPath,
        brush = Brush.verticalGradient(listOf(paint.copy(alpha = 1f), paint.copy(alpha = 0.72f)))
    )
    drawPath(path = tankPath, color = Color.White.copy(alpha = 0.18f), style = Stroke(width = 2f))

    // Rider + tail rack seat
    drawPath(
        path = Path().apply {
            moveTo(w * 0.28f + ax, groundY - wheelR * 2.02f)
            lineTo(w * 0.47f + ax, groundY - wheelR * 1.82f)
            lineTo(w * 0.44f + ax, groundY - wheelR * 1.62f)
            lineTo(w * 0.26f + ax, groundY - wheelR * 1.82f)
            close()
        },
        color = trimDark
    )
    // Painted tail panel
    drawRoundRect(
        color = paint,
        topLeft = Offset(w * 0.23f + ax, groundY - wheelR * 2.10f),
        size = Size(w * 0.12f, wheelR * 0.24f),
        cornerRadius = CornerRadius(6f, 6f)
    )
}

private fun DrawScope.drawCruiserBike(
    w: Float, h: Float, groundY: Float, px: Float,
    paint: Color, trimDark: Color, frameSteel: Color, tire: Color, rim: Color
) {
    val wheelR = h * 0.17f
    val rearWheel = Offset(w * 0.30f + px * 0.8f, groundY - wheelR)
    val frontWheel = Offset(w * 0.69f + px * 1.15f, groundY - wheelR)
    val ax = px * 0.95f

    // Swept classic fenders
    drawArc(
        color = paint,
        startAngle = 195f,
        sweepAngle = 125f,
        useCenter = false,
        topLeft = Offset(rearWheel.x - wheelR * 1.18f, rearWheel.y - wheelR * 1.18f),
        size = Size(wheelR * 2.36f, wheelR * 2.36f),
        style = Stroke(width = h * 0.045f, cap = StrokeCap.Round)
    )
    drawArc(
        color = paint,
        startAngle = 210f,
        sweepAngle = 115f,
        useCenter = false,
        topLeft = Offset(frontWheel.x - wheelR * 1.18f, frontWheel.y - wheelR * 1.18f),
        size = Size(wheelR * 2.36f, wheelR * 2.36f),
        style = Stroke(width = h * 0.045f, cap = StrokeCap.Round)
    )

    drawWheel(rearWheel, wheelR, tire, rim, spokes = 16, tiltPx = px)
    drawWheel(frontWheel, wheelR, tire, rim, spokes = 16, tiltPx = px)

    // Classic peashooter horizontal exhaust
    drawLine(
        color = rim,
        start = Offset(w * 0.54f + ax, groundY - wheelR * 0.72f),
        end = Offset(w * 0.22f + ax, groundY - wheelR * 0.64f),
        strokeWidth = h * 0.045f,
        cap = StrokeCap.Round
    )
    // Chrome/dark thumper engine block
    drawRoundRect(
        color = frameSteel,
        topLeft = Offset(w * 0.42f + ax, groundY - wheelR * 1.55f),
        size = Size(w * 0.14f, wheelR * 0.95f),
        cornerRadius = CornerRadius(12f, 12f)
    )
    // Forks & bars
    drawLine(color = rim, start = frontWheel, end = Offset(w * 0.59f + ax, groundY - wheelR * 2.55f), strokeWidth = h * 0.036f, cap = StrokeCap.Round)
    // Chrome headlamp nacelle
    drawCircle(color = Color(0xFFFFF5CC), radius = h * 0.048f, center = Offset(w * 0.64f + ax, groundY - wheelR * 2.25f))

    // Teardrop tank
    drawPath(
        path = Path().apply {
            moveTo(w * 0.44f + ax, groundY - wheelR * 1.72f)
            quadraticTo(w * 0.53f + ax, groundY - wheelR * 2.55f, w * 0.60f + ax, groundY - wheelR * 2.02f)
            lineTo(w * 0.56f + ax, groundY - wheelR * 1.68f)
            close()
        },
        color = paint
    )
    // Low scooped cruiser saddle
    drawRoundRect(
        color = trimDark,
        topLeft = Offset(w * 0.30f + ax, groundY - wheelR * 1.80f),
        size = Size(w * 0.17f, wheelR * 0.25f),
        cornerRadius = CornerRadius(14f, 14f)
    )
}

private fun DrawScope.drawSportBike(
    w: Float, h: Float, groundY: Float, px: Float,
    paint: Color, trimDark: Color, frameSteel: Color, tire: Color, rim: Color
) {
    val wheelR = h * 0.172f
    val rearWheel = Offset(w * 0.30f + px * 0.8f, groundY - wheelR)
    val frontWheel = Offset(w * 0.68f + px * 1.15f, groundY - wheelR)
    val ax = px * 0.95f

    drawWheel(rearWheel, wheelR, tire, rim, spokes = 6, tiltPx = px)
    drawWheel(frontWheel, wheelR, tire, rim, spokes = 6, tiltPx = px)

    // Stubby underbelly exhaust & frame
    drawLine(color = frameSteel, start = rearWheel, end = Offset(w * 0.46f + ax, groundY - wheelR * 1.12f), strokeWidth = h * 0.04f, cap = StrokeCap.Round)
    drawLine(color = Color(0xFFD4A74A), start = frontWheel, end = Offset(w * 0.58f + ax, groundY - wheelR * 2.28f), strokeWidth = h * 0.036f, cap = StrokeCap.Round)

    // Sharp sport fairing + sculpted tank + aggressive tail
    drawPath(
        path = Path().apply {
            moveTo(w * 0.24f + ax, groundY - wheelR * 2.38f) // tail tip
            lineTo(w * 0.43f + ax, groundY - wheelR * 1.78f)
            quadraticTo(w * 0.52f + ax, groundY - wheelR * 2.52f, w * 0.61f + ax, groundY - wheelR * 2.24f) // tank
            lineTo(w * 0.67f + ax, groundY - wheelR * 2.02f) // nose fairing
            lineTo(w * 0.54f + ax, groundY - wheelR * 1.05f) // belly fairing
            lineTo(w * 0.42f + ax, groundY - wheelR * 1.15f)
            close()
        },
        brush = Brush.linearGradient(listOf(paint, paint.copy(alpha = 0.78f)))
    )
    // Dark seat & cowl
    drawLine(color = trimDark, start = Offset(w * 0.28f + ax, groundY - wheelR * 2.15f), end = Offset(w * 0.45f + ax, groundY - wheelR * 1.78f), strokeWidth = h * 0.045f, cap = StrokeCap.Round)
    drawCircle(color = Color(0xFFE0F2FE), radius = h * 0.035f, center = Offset(w * 0.655f + ax, groundY - wheelR * 2.04f))
}

private fun DrawScope.drawScooter(
    w: Float, h: Float, groundY: Float, px: Float,
    paint: Color, trimDark: Color, frameSteel: Color, tire: Color, rim: Color
) {
    val wheelR = h * 0.135f
    val rearWheel = Offset(w * 0.32f + px * 0.8f, groundY - wheelR)
    val frontWheel = Offset(w * 0.67f + px * 1.15f, groundY - wheelR)
    val ax = px * 0.95f

    drawWheel(rearWheel, wheelR, tire, rim, spokes = 5, tiltPx = px)
    drawWheel(frontWheel, wheelR, tire, rim, spokes = 5, tiltPx = px)

    // Flat floorboard
    drawRoundRect(
        color = trimDark,
        topLeft = Offset(w * 0.43f + ax, groundY - wheelR * 1.15f),
        size = Size(w * 0.16f, wheelR * 0.38f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    // Rear body fairing (painted)
    drawPath(
        path = Path().apply {
            moveTo(w * 0.26f + ax, groundY - wheelR * 2.0f)
            quadraticTo(w * 0.35f + ax, groundY - wheelR * 2.35f, w * 0.46f + ax, groundY - wheelR * 2.0f)
            lineTo(w * 0.45f + ax, groundY - wheelR * 1.08f)
            lineTo(w * 0.25f + ax, groundY - wheelR * 1.35f)
            close()
        },
        color = paint
    )
    // Long contoured seat
    drawRoundRect(
        color = trimDark,
        topLeft = Offset(w * 0.29f + ax, groundY - wheelR * 2.38f),
        size = Size(w * 0.17f, wheelR * 0.36f),
        cornerRadius = CornerRadius(12f, 12f)
    )
    // Front legshield & handlebar fairing (painted)
    drawPath(
        path = Path().apply {
            moveTo(w * 0.56f + ax, groundY - wheelR * 1.10f)
            lineTo(w * 0.59f + ax, groundY - wheelR * 2.95f)
            lineTo(w * 0.65f + ax, groundY - wheelR * 2.85f)
            lineTo(w * 0.67f + ax, groundY - wheelR * 1.45f)
            close()
        },
        color = paint
    )
    drawCircle(color = Color(0xFFFFF5CC), radius = h * 0.038f, center = Offset(w * 0.65f + ax, groundY - wheelR * 2.45f))
}

private fun DrawScope.drawHatchSedan(
    w: Float, h: Float, groundY: Float, px: Float,
    paint: Color, trimDark: Color, glass: Color, tire: Color, rim: Color
) {
    val wheelR = h * 0.145f
    val rearWheel = Offset(w * 0.29f + px * 0.85f, groundY - wheelR)
    val frontWheel = Offset(w * 0.69f + px * 1.15f, groundY - wheelR)
    val ax = px

    // Main car body shell
    val bodyPath = Path().apply {
        moveTo(w * 0.17f + ax, groundY - wheelR * 0.75f)
        lineTo(w * 0.19f + ax, groundY - wheelR * 2.0f) // rear deck
        lineTo(w * 0.30f + ax, groundY - wheelR * 3.15f) // C pillar
        lineTo(w * 0.53f + ax, groundY - wheelR * 3.18f) // roofline
        lineTo(w * 0.66f + ax, groundY - wheelR * 2.18f) // A pillar base
        quadraticTo(w * 0.80f + ax, groundY - wheelR * 1.98f, w * 0.82f + ax, groundY - wheelR * 1.0f) // nose
        lineTo(w * 0.80f + ax, groundY - wheelR * 0.65f)
        lineTo(w * 0.19f + ax, groundY - wheelR * 0.65f)
        close()
    }
    drawPath(
        path = bodyPath,
        brush = Brush.verticalGradient(listOf(paint, paint.copy(alpha = 0.78f)))
    )
    drawPath(path = bodyPath, color = Color.White.copy(alpha = 0.16f), style = Stroke(width = 2f, join = StrokeJoin.Round))

    // Greenhouse tinted glass
    drawPath(
        path = Path().apply {
            moveTo(w * 0.25f + ax, groundY - wheelR * 2.15f)
            lineTo(w * 0.32f + ax, groundY - wheelR * 2.95f)
            lineTo(w * 0.52f + ax, groundY - wheelR * 2.96f)
            lineTo(w * 0.62f + ax, groundY - wheelR * 2.15f)
            close()
        },
        color = glass
    )
    // Character beltline & LED lights
    drawLine(
        color = Color.White.copy(alpha = 0.28f),
        start = Offset(w * 0.21f + ax, groundY - wheelR * 1.72f),
        end = Offset(w * 0.76f + ax, groundY - wheelR * 1.66f),
        strokeWidth = 2.5f
    )
    drawRoundRect(
        color = Color(0xFFEF4444),
        topLeft = Offset(w * 0.18f + ax, groundY - wheelR * 1.85f),
        size = Size(w * 0.03f, wheelR * 0.28f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = Color(0xFFFFF5CC),
        topLeft = Offset(w * 0.77f + ax, groundY - wheelR * 1.60f),
        size = Size(w * 0.045f, wheelR * 0.24f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    // Wheel arches & alloy wheels
    drawCircle(color = trimDark, radius = wheelR * 1.15f, center = rearWheel)
    drawCircle(color = trimDark, radius = wheelR * 1.15f, center = frontWheel)
    drawWheel(rearWheel, wheelR, tire, rim, spokes = 7, tiltPx = px)
    drawWheel(frontWheel, wheelR, tire, rim, spokes = 7, tiltPx = px)
}

private fun DrawScope.drawSuv(
    w: Float, h: Float, groundY: Float, px: Float,
    paint: Color, trimDark: Color, glass: Color, tire: Color, rim: Color
) {
    val wheelR = h * 0.162f
    val rearWheel = Offset(w * 0.28f + px * 0.85f, groundY - wheelR)
    val frontWheel = Offset(w * 0.70f + px * 1.15f, groundY - wheelR)
    val ax = px

    // Tall muscular SUV body
    val bodyPath = Path().apply {
        moveTo(w * 0.16f + ax, groundY - wheelR * 0.90f)
        lineTo(w * 0.17f + ax, groundY - wheelR * 2.25f)
        lineTo(w * 0.22f + ax, groundY - wheelR * 3.35f) // upright rear pillar
        lineTo(w * 0.56f + ax, groundY - wheelR * 3.35f) // long flat roof
        lineTo(w * 0.66f + ax, groundY - wheelR * 2.35f) // windshield
        lineTo(w * 0.82f + ax, groundY - wheelR * 2.15f) // tall flat bonnet
        lineTo(w * 0.83f + ax, groundY - wheelR * 0.95f)
        close()
    }
    drawPath(
        path = bodyPath,
        brush = Brush.verticalGradient(listOf(paint, paint.copy(alpha = 0.76f)))
    )
    drawPath(path = bodyPath, color = Color.White.copy(alpha = 0.16f), style = Stroke(width = 2f, join = StrokeJoin.Round))

    // Lower black SUV cladding
    drawRoundRect(
        color = trimDark,
        topLeft = Offset(w * 0.17f + ax, groundY - wheelR * 1.10f),
        size = Size(w * 0.65f, wheelR * 0.30f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    // Roof rails
    drawLine(
        color = rim,
        start = Offset(w * 0.23f + ax, groundY - wheelR * 3.44f),
        end = Offset(w * 0.55f + ax, groundY - wheelR * 3.44f),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round
    )
    // Glasshouse
    drawPath(
        path = Path().apply {
            moveTo(w * 0.21f + ax, groundY - wheelR * 2.35f)
            lineTo(w * 0.24f + ax, groundY - wheelR * 3.16f)
            lineTo(w * 0.55f + ax, groundY - wheelR * 3.16f)
            lineTo(w * 0.63f + ax, groundY - wheelR * 2.35f)
            close()
        },
        color = glass
    )
    drawRoundRect(
        color = Color(0xFFFFF5CC),
        topLeft = Offset(w * 0.78f + ax, groundY - wheelR * 2.02f),
        size = Size(w * 0.045f, wheelR * 0.28f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    drawCircle(color = trimDark, radius = wheelR * 1.18f, center = rearWheel)
    drawCircle(color = trimDark, radius = wheelR * 1.18f, center = frontWheel)
    drawWheel(rearWheel, wheelR, tire, rim, spokes = 6, tiltPx = px)
    drawWheel(frontWheel, wheelR, tire, rim, spokes = 6, tiltPx = px)
}

@Composable
fun VehicleColorSwatchStrip(
    selectedColorHex: Long,
    onSelectColor: (PaintSwatch) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTrueTankColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Finish", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(paintNameForHex(selectedColorHex), color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrueTankPaintSwatches.forEach { swatch ->
                val selected = swatch.colorHex == selectedColorHex
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(swatch.colorHex))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) EmeraldAccent else colors.border,
                            shape = CircleShape
                        )
                        .clickable { onSelectColor(swatch) }
                )
            }
        }
    }
}

@Composable
fun VehicleStylePresetStrip(
    selectedPreset: VehicleStylePreset,
    onSelectPreset: (VehicleStylePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTrueTankColors.current
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VehicleStylePreset.entries.forEach { preset ->
            val selected = preset == selectedPreset
            Surface(
                color = if (selected) EmeraldAccent else colors.surfaceElevated,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.clickable { onSelectPreset(preset) }
            ) {
                Text(
                    text = preset.label,
                    color = if (selected) Color(0xFF042F1E) else colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}


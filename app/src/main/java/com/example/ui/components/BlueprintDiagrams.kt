package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.domain.RoomCalculations
import com.example.domain.UnitFormatter
import com.example.domain.UnitSystem
import com.example.ui.theme.AmberMeasure
import com.example.ui.theme.CyanLaser
import com.example.ui.theme.EmeraldWidth
import kotlin.math.max
import kotlin.math.min

@Composable
fun FloorPlanDiagram(
    calculations: RoomCalculations,
    unitSystem: UnitSystem,
    modifier: Modifier = Modifier,
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val textColor = MaterialTheme.colorScheme.onSurface
    val fillTint = CyanLaser.copy(alpha = 0.14f)

    Canvas(modifier = modifier.fillMaxSize()) {
        val pad = 42f
        val availW = (size.width - pad * 2).coerceAtLeast(20f)
        val availH = (size.height - pad * 2).coerceAtLeast(20f)

        val l = calculations.lengthMeters.coerceAtLeast(0.1)
        val w = calculations.widthMeters.coerceAtLeast(0.1)
        val aspect = (l / w).toFloat().coerceIn(0.35f, 2.8f)

        val rectW: Float
        val rectH: Float
        if (availW / availH > aspect) {
            rectH = availH
            rectW = rectH * aspect
        } else {
            rectW = availW
            rectH = rectW / aspect
        }

        val left = (size.width - rectW) / 2f
        val top = (size.height - rectH) / 2f
        val right = left + rectW
        val bottom = top + rectH

        // Subtle blueprint fill & grid
        drawRect(
            color = fillTint,
            topLeft = Offset(left, top),
            size = Size(rectW, rectH),
        )

        val gridStep = min(rectW, rectH) / 5f
        var gx = left + gridStep
        while (gx < right) {
            drawLine(gridColor, Offset(gx, top), Offset(gx, bottom), strokeWidth = 1f)
            gx += gridStep
        }
        var gy = top + gridStep
        while (gy < bottom) {
            drawLine(gridColor, Offset(left, gy), Offset(right, gy), strokeWidth = 1f)
            gy += gridStep
        }

        // Walls colored by axis
        drawLine(CyanLaser, Offset(left, top), Offset(right, top), strokeWidth = 5f)
        drawLine(CyanLaser, Offset(left, bottom), Offset(right, bottom), strokeWidth = 5f)
        drawLine(EmeraldWidth, Offset(left, top), Offset(left, bottom), strokeWidth = 5f)
        drawLine(EmeraldWidth, Offset(right, top), Offset(right, bottom), strokeWidth = 5f)

        // Corner brackets
        val dotR = 6f
        listOf(
            Offset(left, top),
            Offset(right, top),
            Offset(right, bottom),
            Offset(left, bottom),
        ).forEach { corner ->
            drawCircle(color = Color.White, radius = dotR + 2f, center = corner)
            drawCircle(color = CyanLaser, radius = dotR, center = corner)
        }

        val native = drawContext.canvas.nativeCanvas
        val areaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor.toArgb()
            textSize = (min(rectW, rectH) * 0.14f).coerceIn(26f, 44f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        native.drawText(
            UnitFormatter.formatArea(calculations.floorAreaSqM, unitSystem),
            size.width / 2f,
            size.height / 2f + areaPaint.textSize * 0.35f,
            areaPaint,
        )

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = CyanLaser.toArgb()
            textSize = 26f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        native.drawText(
            "L: ${UnitFormatter.formatLinear(calculations.lengthMeters, unitSystem)}",
            size.width / 2f,
            top - 14f,
            labelPaint,
        )

        val widthLabelPaint = Paint(labelPaint).apply { color = EmeraldWidth.toArgb() }
        native.save()
        native.rotate(-90f, left - 16f, size.height / 2f)
        native.drawText(
            "W: ${UnitFormatter.formatLinear(calculations.widthMeters, unitSystem)}",
            left - 16f,
            size.height / 2f,
            widthLabelPaint,
        )
        native.restore()
    }
}

@Composable
fun IsometricRoomBox(
    calculations: RoomCalculations,
    unitSystem: UnitSystem,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val edgeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val hiddenColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val labelTextColor = MaterialTheme.colorScheme.onSurface

    Canvas(modifier = modifier.fillMaxSize()) {
        val maxDim = max(
            calculations.lengthMeters,
            max(calculations.widthMeters, calculations.heightMeters),
        ).coerceAtLeast(0.1)

        val lNorm = (calculations.lengthMeters / maxDim).toFloat().coerceIn(0.32f, 1.0f)
        val wNorm = (calculations.widthMeters / maxDim).toFloat().coerceIn(0.32f, 1.0f)
        val hNorm = (calculations.heightMeters / maxDim).toFloat().coerceIn(0.28f, 1.0f)

        val scale = min(size.width, size.height) * if (compact) 0.42f else 0.36f
        val lx = lNorm * scale * 0.9f
        val ly = -lNorm * scale * 0.46f
        val wx = -wNorm * scale * 0.9f
        val wy = -wNorm * scale * 0.46f
        val hz = -hNorm * scale * 0.94f

        val originX = size.width / 2f + (wNorm - lNorm) * scale * 0.25f
        val originY = size.height / 2f + scale * if (compact) 0.68f else 0.72f

        fun pt(a: Float, b: Float, c: Float): Offset =
            Offset(originX + a * lx + b * wx, originY + a * ly + b * wy + c * hz)

        val b00 = pt(0f, 0f, 0f)
        val b10 = pt(1f, 0f, 0f)
        val b11 = pt(1f, 1f, 0f)
        val b01 = pt(0f, 1f, 0f)
        val t00 = pt(0f, 0f, 1f)
        val t10 = pt(1f, 0f, 1f)
        val t11 = pt(1f, 1f, 1f)
        val t01 = pt(0f, 1f, 1f)

        val floorPath = Path().apply {
            moveTo(b00.x, b00.y)
            lineTo(b10.x, b10.y)
            lineTo(b11.x, b11.y)
            lineTo(b01.x, b01.y)
            close()
        }
        drawPath(floorPath, color = CyanLaser.copy(alpha = 0.22f))

        val leftWall = Path().apply {
            moveTo(b00.x, b00.y)
            lineTo(b01.x, b01.y)
            lineTo(t01.x, t01.y)
            lineTo(t00.x, t00.y)
            close()
        }
        drawPath(leftWall, color = EmeraldWidth.copy(alpha = 0.14f))

        val rightWall = Path().apply {
            moveTo(b00.x, b00.y)
            lineTo(b10.x, b10.y)
            lineTo(t10.x, t10.y)
            lineTo(t00.x, t00.y)
            close()
        }
        drawPath(rightWall, color = CyanLaser.copy(alpha = 0.10f))

        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
        drawLine(hiddenColor, b11, b10, strokeWidth = 2f, pathEffect = dash)
        drawLine(hiddenColor, b11, b01, strokeWidth = 2f, pathEffect = dash)
        drawLine(hiddenColor, b11, t11, strokeWidth = 2f, pathEffect = dash)

        val strokeMain = if (compact) 4f else 6f
        val strokeOuter = if (compact) 2f else 3f

        // Axis edges
        drawLine(CyanLaser, b00, b10, strokeWidth = strokeMain)
        drawLine(EmeraldWidth, b00, b01, strokeWidth = strokeMain)
        drawLine(AmberMeasure, b00, t00, strokeWidth = strokeMain)

        // Outer frame
        drawLine(edgeColor, t00, t10, strokeWidth = strokeOuter)
        drawLine(edgeColor, t10, t11, strokeWidth = strokeOuter)
        drawLine(edgeColor, t11, t01, strokeWidth = strokeOuter)
        drawLine(edgeColor, t01, t00, strokeWidth = strokeOuter)
        drawLine(edgeColor, b10, t10, strokeWidth = strokeOuter)
        drawLine(edgeColor, b01, t01, strokeWidth = strokeOuter)

        // Origin node
        drawCircle(color = Color.White, radius = if (compact) 5f else 7f, center = b00)
        drawCircle(color = AmberMeasure, radius = if (compact) 3f else 4.5f, center = b00)

        if (!compact) {
            val native = drawContext.canvas.nativeCanvas
            val volPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = labelTextColor.toArgb()
                textSize = 26f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            native.drawText(
                UnitFormatter.formatVolume(calculations.volumeCuM, unitSystem),
                size.width / 2f,
                size.height - 16f,
                volPaint,
            )

            val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AmberMeasure.toArgb()
                textSize = 22f
                textAlign = Paint.Align.LEFT
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            native.drawText(
                "H ${UnitFormatter.formatLinear(calculations.heightMeters, unitSystem)}",
                t00.x + 12f,
                (b00.y + t00.y) / 2f,
                hPaint,
            )
        }
    }
}

package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.domain.DrawnSegment
import com.example.domain.MeasurementAxis
import com.example.domain.RoomCalculations
import com.example.domain.UnitFormatter
import com.example.domain.UnitSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class SnapshotStorage(private val context: Context) {
    private val snapshotsDir: File
        get() = File(context.filesDir, "snapshots").apply { if (!exists()) mkdirs() }

    suspend fun saveAnnotatedSnapshot(
        sourceBitmap: Bitmap?,
        segments: List<DrawnSegment>,
        lengthMeters: Double,
        widthMeters: Double,
        heightMeters: Double,
        unitSystem: UnitSystem,
        annotate: Boolean,
        label: String,
    ): String = withContext(Dispatchers.IO) {
        val outputWidth = 1080
        val outputHeight = 1440
        val baseBitmap = if (sourceBitmap != null) {
            scaleAndCropBitmap(sourceBitmap, outputWidth, outputHeight)
        } else {
            createBlueprintFallbackBitmap(outputWidth, outputHeight, label)
        }

        val mutable = baseBitmap.copy(Bitmap.Config.ARGB_8888, true)
        if (baseBitmap !== sourceBitmap && baseBitmap !== mutable) {
            baseBitmap.recycle()
        }

        if (annotate) {
            drawMeasurementOverlay(
                canvas = Canvas(mutable),
                width = mutable.width.toFloat(),
                height = mutable.height.toFloat(),
                segments = segments,
                lengthMeters = lengthMeters,
                widthMeters = widthMeters,
                heightMeters = heightMeters,
                unitSystem = unitSystem,
                label = label,
            )
        }

        val fileName = "snap_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg"
        val outFile = File(snapshotsDir, fileName)
        FileOutputStream(outFile).use { stream ->
            mutable.compress(Bitmap.CompressFormat.JPEG, 88, stream)
        }
        mutable.recycle()
        outFile.absolutePath
    }

    suspend fun copyImportedImage(bytes: ByteArray): String = withContext(Dispatchers.IO) {
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: error("Could not decode selected image")
        val scaled = scaleAndCropBitmap(decoded, 1280, 960)
        if (scaled !== decoded) decoded.recycle()
        val fileName = "imp_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg"
        val outFile = File(snapshotsDir, fileName)
        FileOutputStream(outFile).use { stream ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, stream)
        }
        scaled.recycle()
        outFile.absolutePath
    }

    fun deleteFile(path: String) {
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    private fun scaleAndCropBitmap(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val srcRatio = source.width.toFloat() / source.height.toFloat().coerceAtLeast(1f)
        val dstRatio = targetW.toFloat() / targetH.toFloat()
        val (cropW, cropH, cropX, cropY) = if (srcRatio > dstRatio) {
            val newW = (source.height * dstRatio).toInt()
            listOf(newW, source.height, (source.width - newW) / 2, 0)
        } else {
            val newH = (source.width / dstRatio).toInt()
            listOf(source.width, newH, 0, (source.height - newH) / 2)
        }
        val cropped = Bitmap.createBitmap(
            source,
            cropX.coerceAtLeast(0),
            cropY.coerceAtLeast(0),
            cropW.coerceAtMost(source.width),
            cropH.coerceAtMost(source.height),
        )
        val scaled = Bitmap.createScaledBitmap(cropped, targetW, targetH, true)
        if (cropped !== scaled && cropped !== source) cropped.recycle()
        return scaled
    }

    private fun createBlueprintFallbackBitmap(width: Int, height: Int, label: String): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#0B1220"))
        val gridPaint = Paint().apply {
            color = Color.parseColor("#1E2F4A")
            strokeWidth = 2f
        }
        val step = 60f
        var x = 0f
        while (x <= width) {
            canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint)
            x += step
        }
        var y = 0f
        while (y <= height) {
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
            y += step
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 36f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(label.uppercase(Locale.US), width / 2f, height * 0.14f, textPaint)
        return bmp
    }

    private fun drawMeasurementOverlay(
        canvas: Canvas,
        width: Float,
        height: Float,
        segments: List<DrawnSegment>,
        lengthMeters: Double,
        widthMeters: Double,
        heightMeters: Double,
        unitSystem: UnitSystem,
        label: String,
    ) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 8f
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 20f
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
            alpha = 70
        }
        val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val dotRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = 5f
        }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D90B1220")
            style = Paint.Style.FILL
        }
        val badgeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        segments.forEach { seg ->
            val sx = seg.startX * width
            val sy = seg.startY * height
            val ex = seg.endX * width
            val ey = seg.endY * height
            val accent = when (seg.axis) {
                MeasurementAxis.LENGTH -> Color.parseColor("#22D3EE")
                MeasurementAxis.WIDTH -> Color.parseColor("#34D399")
                MeasurementAxis.HEIGHT -> Color.parseColor("#F59E0B")
            }

            glowPaint.color = accent
            canvas.drawLine(sx, sy, ex, ey, glowPaint)

            linePaint.color = accent
            linePaint.pathEffect = if (seg.axis == MeasurementAxis.HEIGHT) {
                DashPathEffect(floatArrayOf(22f, 14f), 0f)
            } else {
                null
            }
            canvas.drawLine(sx, sy, ex, ey, linePaint)
            linePaint.pathEffect = null

            dotFill.color = accent
            canvas.drawCircle(sx, sy, 14f, dotFill)
            canvas.drawCircle(sx, sy, 14f, dotRing)
            canvas.drawCircle(ex, ey, 14f, dotFill)
            canvas.drawCircle(ex, ey, 14f, dotRing)

            val mx = (sx + ex) / 2f
            val my = (sy + ey) / 2f
            val text = "${seg.axis.shortLabel}: ${UnitFormatter.formatLinear(seg.meters, unitSystem)}"
            val textW = badgeText.measureText(text)
            val rect = RectF(mx - textW / 2f - 24f, my - 34f, mx + textW / 2f + 24f, my + 24f)
            canvas.drawRoundRect(rect, 20f, 20f, badgePaint)
            badgeStroke.color = accent
            canvas.drawRoundRect(rect, 20f, 20f, badgeStroke)
            canvas.drawText(text, mx, my + 8f, badgeText)
        }

        // Bottom watermark strip with live metrics
        val calc = RoomCalculations(lengthMeters, widthMeters, heightMeters)
        val barTop = height - 150f
        val barPaint = Paint().apply {
            color = Color.parseColor("#CC0B1220")
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, barTop, width, height, barPaint)
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#22D3EE")
            strokeWidth = 3f
        }
        canvas.drawLine(0f, barTop, width, barTop, dividerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val timestamp = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.US).format(Date())
        canvas.drawText("SPACEMEASURE • $label", 36f, barTop + 50f, titlePaint)
        canvas.drawText(
            "Area ${UnitFormatter.formatArea(calc.floorAreaSqM, unitSystem)}  |  Vol ${UnitFormatter.formatVolume(calc.volumeCuM, unitSystem)}",
            36f,
            barTop + 96f,
            metaPaint.apply { color = Color.parseColor("#22D3EE") },
        )
        canvas.drawText(
            timestamp,
            width - 36f,
            barTop + 50f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A3B8")
                textSize = 22f
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            },
        )
    }
}

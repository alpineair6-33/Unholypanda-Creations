package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import android.net.Uri
import com.example.data.local.RoomSessionWithSnapshots
import com.example.domain.MeasurementMethod
import com.example.domain.RoomCalculations
import com.example.domain.UnitFormatter
import com.example.domain.UnitSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

class PdfReportGenerator(private val context: Context) {

    suspend fun generateToCacheFile(
        sessionWithSnapshots: RoomSessionWithSnapshots,
        unitSystem: UnitSystem,
        headerSubtitle: String,
    ): File = withContext(Dispatchers.IO) {
        val reportsDir = File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }
        val safeName = sessionWithSnapshots.session.name
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .take(32)
            .ifEmpty { "room" }
        val outFile = File(reportsDir, "SpaceMeasure_${safeName}_${sessionWithSnapshots.session.id}.pdf")
        FileOutputStream(outFile).use { stream ->
            writePdf(sessionWithSnapshots, unitSystem, headerSubtitle, stream)
        }
        outFile
    }

    suspend fun writeToOutputStream(
        sessionWithSnapshots: RoomSessionWithSnapshots,
        unitSystem: UnitSystem,
        headerSubtitle: String,
        outputStream: OutputStream,
    ) = withContext(Dispatchers.IO) {
        writePdf(sessionWithSnapshots, unitSystem, headerSubtitle, outputStream)
    }

    fun getShareUri(pdfFile: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile,
        )
    }

    private fun writePdf(
        data: RoomSessionWithSnapshots,
        unitSystem: UnitSystem,
        headerSubtitle: String,
        outputStream: OutputStream,
    ) {
        val doc = PdfDocument()
        val pageWidth = 612 // US Letter 8.5" @ 72pt/in
        val pageHeight = 792 // US Letter 11" @ 72pt/in
        val margin = 36f
        val contentWidth = pageWidth - margin * 2

        val session = data.session
        val calc = RoomCalculations(session.lengthMeters, session.widthMeters, session.heightMeters)
        val method = runCatching { MeasurementMethod.valueOf(session.measurementMethod) }
            .getOrDefault(MeasurementMethod.CAMERA_IMU)
        val dateText = SimpleDateFormat("MMMM d, yyyy • h:mm a", Locale.US)
            .format(Date(session.updatedAtMillis))

        val totalPages = 1 + if (data.snapshots.isEmpty()) 0 else ((data.snapshots.size + 1) / 2)

        // LCARS Architectural Print Palette
        val navy = Color.parseColor("#000000")
        val slate = Color.parseColor("#181B26")
        val cyan = Color.parseColor("#0284C7")
        val cyanBright = Color.parseColor("#66CCFF")
        val lcarsGold = Color.parseColor("#FF9900")
        val lcarsLavender = Color.parseColor("#CC99CC")
        val amber = Color.parseColor("#D97706")
        val emerald = Color.parseColor("#059669")
        val cardBg = Color.parseColor("#F4F5F8")
        val cardBorder = Color.parseColor("#CBD5E1")
        val textDark = Color.parseColor("#0F172A")
        val textMuted = Color.parseColor("#475569")

        // Reusable Paints
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = Color.WHITE
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            color = textDark
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = textDark
        }

        // === PAGE 1: EXECUTIVE SUMMARY, SPECS & DIAGRAMS ===
        val p1Info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val p1 = doc.startPage(p1Info)
        val c = p1.canvas
        c.drawColor(Color.WHITE)

        // LCARS Header banner with segmented bottom bar
        fillPaint.color = navy
        c.drawRect(0f, 0f, pageWidth.toFloat(), 116f, fillPaint)
        fillPaint.color = lcarsGold
        c.drawRect(0f, 108f, 220f, 116f, fillPaint)
        fillPaint.color = cyanBright
        c.drawRect(225f, 108f, 430f, 116f, fillPaint)
        fillPaint.color = lcarsLavender
        c.drawRect(435f, 108f, pageWidth.toFloat(), 116f, fillPaint)

        // Minimalist geometric brand mark
        val markRect = RectF(margin, 24f, margin + 30f, 54f)
        strokePaint.color = cyanBright
        strokePaint.strokeWidth = 2.2f
        c.drawRoundRect(markRect, 6f, 6f, strokePaint)
        c.drawLine(markRect.left + 6f, markRect.centerY(), markRect.right - 6f, markRect.centerY(), strokePaint)
        c.drawLine(markRect.centerX(), markRect.top + 6f, markRect.centerX(), markRect.bottom - 6f, strokePaint)

        titlePaint.textSize = 11f
        titlePaint.color = cyanBright
        c.drawText("SPACEMEASURE REPORT", margin + 38f, 36f, titlePaint)
        titlePaint.textSize = 9.5f
        titlePaint.color = Color.parseColor("#94A3B8")
        c.drawText(
            headerSubtitle.ifBlank { "Room Measurement & Volume Specification" },
            margin + 38f,
            50f,
            titlePaint,
        )

        titlePaint.textSize = 23f
        titlePaint.color = Color.WHITE
        c.drawText(session.name.take(36), margin, 86f, titlePaint)

        // Category + Method pill on right
        val pillText = session.category.uppercase(Locale.US)
        monoPaint.textSize = 8.5f
        val pillW = max(76f, monoPaint.measureText(pillText) + 20f)
        val pillRect = RectF(pageWidth - margin - pillW, 24f, pageWidth - margin, 44f)
        fillPaint.color = Color.parseColor("#1E293B")
        c.drawRoundRect(pillRect, 10f, 10f, fillPaint)
        strokePaint.color = cyanBright
        strokePaint.strokeWidth = 1f
        c.drawRoundRect(pillRect, 10f, 10f, strokePaint)
        monoPaint.color = cyanBright
        monoPaint.textAlign = Paint.Align.CENTER
        c.drawText(pillText, pillRect.centerX(), pillRect.centerY() + 3f, monoPaint)

        bodyPaint.textSize = 9f
        bodyPaint.color = Color.parseColor("#CBD5E1")
        bodyPaint.textAlign = Paint.Align.RIGHT
        c.drawText(dateText, pageWidth - margin, 84f, bodyPaint)
        c.drawText("Method: ${method.displayLabel}", pageWidth - margin, 98f, bodyPaint)
        bodyPaint.textAlign = Paint.Align.LEFT
        monoPaint.textAlign = Paint.Align.LEFT

        var cursorY = 136f

        // 4 KPI Cards (Length, Width, Height, Floor Area)
        val gap = 10f
        val cardW = (contentWidth - gap * 3) / 4f
        val kpiItems = listOf(
            Triple("LENGTH", UnitFormatter.formatLinear(calc.lengthMeters, unitSystem), cyan),
            Triple("WIDTH", UnitFormatter.formatLinear(calc.widthMeters, unitSystem), emerald),
            Triple("HEIGHT", UnitFormatter.formatLinear(calc.heightMeters, unitSystem), amber),
            Triple("FLOOR AREA", UnitFormatter.formatArea(calc.floorAreaSqM, unitSystem), navy),
        )
        kpiItems.forEachIndexed { idx, (label, value, accentColor) ->
            val left = margin + idx * (cardW + gap)
            val rect = RectF(left, cursorY, left + cardW, cursorY + 62f)
            fillPaint.color = cardBg
            c.drawRoundRect(rect, 8f, 8f, fillPaint)
            fillPaint.color = accentColor
            c.drawRoundRect(RectF(left, cursorY, left + 4.5f, cursorY + 62f), 2f, 2f, fillPaint)
            strokePaint.color = cardBorder
            strokePaint.strokeWidth = 0.8f
            c.drawRoundRect(rect, 8f, 8f, strokePaint)

            monoPaint.color = textMuted
            monoPaint.textSize = 8f
            c.drawText(label, left + 12f, cursorY + 20f, monoPaint)
            monoPaint.color = textDark
            monoPaint.textSize = 14.5f
            c.drawText(value, left + 12f, cursorY + 44f, monoPaint)
        }
        cursorY += 76f

        // Highlighted Total Volume Banner
        val volRect = RectF(margin, cursorY, pageWidth - margin, cursorY + 56f)
        fillPaint.color = Color.parseColor("#ECFEFF")
        c.drawRoundRect(volRect, 10f, 10f, fillPaint)
        strokePaint.color = cyan
        strokePaint.strokeWidth = 1.4f
        c.drawRoundRect(volRect, 10f, 10f, strokePaint)

        monoPaint.color = cyan
        monoPaint.textSize = 8.5f
        c.drawText("TOTAL ROOM VOLUME", margin + 16f, cursorY + 20f, monoPaint)
        monoPaint.color = navy
        monoPaint.textSize = 22f
        c.drawText(UnitFormatter.formatVolume(calc.volumeCuM, unitSystem), margin + 16f, cursorY + 45f, monoPaint)

        bodyPaint.color = textMuted
        bodyPaint.textSize = 9.5f
        bodyPaint.textAlign = Paint.Align.RIGHT
        c.drawText(
            "Equivalent: ${UnitFormatter.formatSecondaryVolume(calc.volumeCuM, unitSystem)}  •  ${String.format("%.2f", calc.volumeCuYd)} cu yd",
            pageWidth - margin - 16f,
            cursorY + 28f,
            bodyPaint,
        )
        c.drawText(
            "${String.format("%,.0f", calc.volumeGallons)} gal  •  ${String.format("%,.0f", calc.volumeLiters)} L",
            pageWidth - margin - 16f,
            cursorY + 43f,
            bodyPaint,
        )
        bodyPaint.textAlign = Paint.Align.LEFT
        cursorY += 74f

        // Section: Visual Diagrams (2D Floor Plan + 3D Isometric Volume Box)
        monoPaint.color = slate
        monoPaint.textSize = 10f
        c.drawText("ARCHITECTURAL DIAGRAMS", margin, cursorY, monoPaint)
        cursorY += 8f

        val diagGap = 12f
        val diagW = (contentWidth - diagGap) / 2f
        val diagH = 192f
        val floorRect = RectF(margin, cursorY, margin + diagW, cursorY + diagH)
        val isoRect = RectF(margin + diagW + diagGap, cursorY, pageWidth - margin, cursorY + diagH)

        drawPdfFloorPlan(c, floorRect, calc, unitSystem, cyan, emerald, navy, textMuted)
        drawPdfIsometricBox(c, isoRect, calc, unitSystem, cyan, emerald, amber, navy, textMuted)
        cursorY += diagH + 22f

        // Section: Complete Measurements Table
        monoPaint.color = slate
        monoPaint.textSize = 10f
        c.drawText("CALCULATED SPECIFICATIONS", margin, cursorY, monoPaint)
        cursorY += 10f

        val tableRows = listOf(
            listOf("Length", UnitFormatter.formatLinear(calc.lengthMeters, UnitSystem.IMPERIAL), UnitFormatter.formatLinear(calc.lengthMeters, UnitSystem.METRIC)),
            listOf("Width", UnitFormatter.formatLinear(calc.widthMeters, UnitSystem.IMPERIAL), UnitFormatter.formatLinear(calc.widthMeters, UnitSystem.METRIC)),
            listOf("Ceiling Height", UnitFormatter.formatLinear(calc.heightMeters, UnitSystem.IMPERIAL), UnitFormatter.formatLinear(calc.heightMeters, UnitSystem.METRIC)),
            listOf("Perimeter", UnitFormatter.formatLinearDecimal(calc.perimeterM, UnitSystem.IMPERIAL), UnitFormatter.formatLinearDecimal(calc.perimeterM, UnitSystem.METRIC)),
            listOf("Floor Area", UnitFormatter.formatArea(calc.floorAreaSqM, UnitSystem.IMPERIAL), UnitFormatter.formatArea(calc.floorAreaSqM, UnitSystem.METRIC)),
            listOf("Ceiling Area", UnitFormatter.formatArea(calc.ceilingAreaSqM, UnitSystem.IMPERIAL), UnitFormatter.formatArea(calc.ceilingAreaSqM, UnitSystem.METRIC)),
            listOf("Gross Wall Area", UnitFormatter.formatArea(calc.wallAreaSqM, UnitSystem.IMPERIAL), UnitFormatter.formatArea(calc.wallAreaSqM, UnitSystem.METRIC)),
            listOf("Space Volume", UnitFormatter.formatVolume(calc.volumeCuM, UnitSystem.IMPERIAL), UnitFormatter.formatVolume(calc.volumeCuM, UnitSystem.METRIC)),
        )

        val rowH = 22f
        val col1X = margin + 10f
        val col2X = margin + contentWidth * 0.46f
        val col3X = margin + contentWidth * 0.74f

        // Table Header
        fillPaint.color = slate
        c.drawRoundRect(RectF(margin, cursorY, pageWidth - margin, cursorY + rowH), 4f, 4f, fillPaint)
        monoPaint.color = Color.WHITE
        monoPaint.textSize = 8.5f
        c.drawText("METRIC", col1X, cursorY + 14.5f, monoPaint)
        c.drawText("IMPERIAL", col2X, cursorY + 14.5f, monoPaint)
        c.drawText("METRIC (SI)", col3X, cursorY + 14.5f, monoPaint)
        cursorY += rowH

        tableRows.forEachIndexed { idx, row ->
            if (idx % 2 == 1) {
                fillPaint.color = Color.parseColor("#F8FAFC")
                c.drawRect(margin, cursorY, pageWidth - margin, cursorY + rowH, fillPaint)
            }
            strokePaint.color = Color.parseColor("#E2E8F0")
            strokePaint.strokeWidth = 0.6f
            c.drawLine(margin, cursorY + rowH, pageWidth - margin, cursorY + rowH, strokePaint)

            bodyPaint.color = textDark
            bodyPaint.textSize = 9.5f
            c.drawText(row[0], col1X, cursorY + 14.5f, bodyPaint)
            monoPaint.color = textDark
            monoPaint.textSize = 9.5f
            c.drawText(row[1], col2X, cursorY + 14.5f, monoPaint)
            monoPaint.color = textMuted
            c.drawText(row[2], col3X, cursorY + 14.5f, monoPaint)
            cursorY += rowH
        }
        cursorY += 18f

        // Notes & Snapshot summary
        monoPaint.color = slate
        monoPaint.textSize = 10f
        c.drawText("SESSION NOTES & ATTACHMENTS", margin, cursorY, monoPaint)
        cursorY += 8f

        val notesRect = RectF(margin, cursorY, pageWidth - margin, cursorY + 60f)
        fillPaint.color = cardBg
        c.drawRoundRect(notesRect, 8f, 8f, fillPaint)
        strokePaint.color = cardBorder
        strokePaint.strokeWidth = 0.8f
        c.drawRoundRect(notesRect, 8f, 8f, strokePaint)

        bodyPaint.color = textDark
        bodyPaint.textSize = 9.5f
        val noteContent = session.notes.ifBlank { "No additional notes recorded for this measurement session." }
        drawWrappedText(c, noteContent, margin + 12f, cursorY + 18f, contentWidth - 24f, 13f, bodyPaint, maxLines = 2)

        monoPaint.color = cyan
        monoPaint.textSize = 8.5f
        val snapSummary = if (data.snapshots.isEmpty()) {
            "Camera Snapshots: None attached"
        } else {
            "Camera Snapshots: ${data.snapshots.size} attached (see Appendix on Page 2${if (totalPages > 2) "–$totalPages" else ""})"
        }
        c.drawText(snapSummary, margin + 12f, cursorY + 50f, monoPaint)

        drawPdfFooter(c, pageWidth, pageHeight, margin, 1, totalPages, session.name)
        doc.finishPage(p1)

        // === PAGE 2+: CAMERA SNAPSHOTS APPENDIX ===
        val chunks = data.snapshots.chunked(2)
        chunks.forEachIndexed { pageIdx, snaps ->
            val pageNum = pageIdx + 2
            val pInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            val page = doc.startPage(pInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            // Compact Header
            fillPaint.color = navy
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 58f, fillPaint)
            fillPaint.color = cyanBright
            canvas.drawRect(0f, 55f, pageWidth.toFloat(), 58f, fillPaint)
            titlePaint.textSize = 13f
            titlePaint.color = Color.WHITE
            canvas.drawText("${session.name} — Camera Snapshots", margin, 34f, titlePaint)
            monoPaint.textSize = 8.5f
            monoPaint.color = cyanBright
            monoPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(
                "${UnitFormatter.formatArea(calc.floorAreaSqM, unitSystem)}  •  ${UnitFormatter.formatVolume(calc.volumeCuM, unitSystem)}",
                pageWidth - margin,
                34f,
                monoPaint,
            )
            monoPaint.textAlign = Paint.Align.LEFT

            var slotY = 78f
            val slotH = 318f
            snaps.forEachIndexed { idxInPage, snapshot ->
                val globalIdx = pageIdx * 2 + idxInPage + 1
                val frameRect = RectF(margin, slotY, pageWidth - margin, slotY + slotH)
                fillPaint.color = Color.parseColor("#F8FAFC")
                canvas.drawRoundRect(frameRect, 10f, 10f, fillPaint)
                strokePaint.color = cardBorder
                strokePaint.strokeWidth = 1f
                canvas.drawRoundRect(frameRect, 10f, 10f, strokePaint)

                val imageRect = RectF(frameRect.left + 12f, frameRect.top + 12f, frameRect.right - 12f, frameRect.bottom - 42f)
                val bitmap = decodeScaledBitmap(snapshot.filePath, 1200, 900)
                if (bitmap != null) {
                    drawBitmapFitCenter(canvas, bitmap, imageRect)
                    bitmap.recycle()
                } else {
                    fillPaint.color = Color.parseColor("#E2E8F0")
                    canvas.drawRoundRect(imageRect, 6f, 6f, fillPaint)
                    bodyPaint.color = textMuted
                    bodyPaint.textAlign = Paint.Align.CENTER
                    canvas.drawText("Snapshot file unavailable", imageRect.centerX(), imageRect.centerY(), bodyPaint)
                    bodyPaint.textAlign = Paint.Align.LEFT
                }

                val snapTime = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US)
                    .format(Date(snapshot.capturedAtMillis))
                monoPaint.color = navy
                monoPaint.textSize = 9.5f
                canvas.drawText("SNAPSHOT #$globalIdx — ${snapshot.label.uppercase(Locale.US)}", frameRect.left + 14f, frameRect.bottom - 21f, monoPaint)
                bodyPaint.color = textMuted
                bodyPaint.textSize = 8.5f
                bodyPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(snapTime, frameRect.right - 14f, frameRect.bottom - 21f, bodyPaint)
                bodyPaint.textAlign = Paint.Align.LEFT

                slotY += slotH + 18f
            }

            drawPdfFooter(canvas, pageWidth, pageHeight, margin, pageNum, totalPages, session.name)
            doc.finishPage(page)
        }

        doc.writeTo(outputStream)
        doc.close()
    }

    private fun drawPdfFloorPlan(
        canvas: Canvas,
        bounds: RectF,
        calc: RoomCalculations,
        unitSystem: UnitSystem,
        cyan: Int,
        emerald: Int,
        navy: Int,
        textMuted: Int,
    ) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        canvas.drawRoundRect(bounds, 8f, 8f, bg)
        canvas.drawRoundRect(bounds, 8f, 8f, border)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("2D FLOOR PLAN", bounds.left + 12f, bounds.top + 18f, labelPaint)

        // Subtle grid
        val gridPaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 0.6f
        }
        val pad = 34f
        val maxW = bounds.width() - pad * 2
        val maxH = bounds.height() - pad * 2 - 12f
        val safeL = calc.lengthMeters.coerceAtLeast(0.1)
        val safeW = calc.widthMeters.coerceAtLeast(0.1)
        val ratio = (safeL / safeW).toFloat().coerceIn(0.35f, 3.0f)

        val rectW: Float
        val rectH: Float
        if (maxW / maxH > ratio) {
            rectH = maxH
            rectW = rectH * ratio
        } else {
            rectW = maxW
            rectH = rectW / ratio
        }
        val cx = bounds.centerX()
        val cy = bounds.centerY() + 8f
        val roomRect = RectF(cx - rectW / 2f, cy - rectH / 2f, cx + rectW / 2f, cy + rectH / 2f)

        var gx = roomRect.left + 18f
        while (gx < roomRect.right) {
            canvas.drawLine(gx, roomRect.top, gx, roomRect.bottom, gridPaint)
            gx += 18f
        }
        var gy = roomRect.top + 18f
        while (gy < roomRect.bottom) {
            canvas.drawLine(roomRect.left, gy, roomRect.right, gy, gridPaint)
            gy += 18f
        }

        val roomFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0F2FE") }
        roomFill.alpha = 110
        canvas.drawRect(roomRect, roomFill)

        val lengthWall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cyan
            strokeWidth = 2.6f
        }
        val widthWall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald
            strokeWidth = 2.6f
        }
        canvas.drawLine(roomRect.left, roomRect.top, roomRect.right, roomRect.top, lengthWall)
        canvas.drawLine(roomRect.left, roomRect.bottom, roomRect.right, roomRect.bottom, lengthWall)
        canvas.drawLine(roomRect.left, roomRect.top, roomRect.left, roomRect.bottom, widthWall)
        canvas.drawLine(roomRect.right, roomRect.top, roomRect.right, roomRect.bottom, widthWall)

        // Center area label
        val areaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy
            textSize = 11f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(UnitFormatter.formatArea(calc.floorAreaSqM, unitSystem), cx, cy + 4f, areaPaint)

        // Dimension labels
        val dimL = Paint(areaPaint).apply { color = cyan; textSize = 8.5f }
        canvas.drawText("L: ${UnitFormatter.formatLinear(calc.lengthMeters, unitSystem)}", cx, roomRect.top - 7f, dimL)
        val dimW = Paint(areaPaint).apply { color = emerald; textSize = 8.5f }
        canvas.save()
        canvas.rotate(-90f, roomRect.left - 8f, cy)
        canvas.drawText("W: ${UnitFormatter.formatLinear(calc.widthMeters, unitSystem)}", roomRect.left - 8f, cy, dimW)
        canvas.restore()
    }

    private fun drawPdfIsometricBox(
        canvas: Canvas,
        bounds: RectF,
        calc: RoomCalculations,
        unitSystem: UnitSystem,
        cyan: Int,
        emerald: Int,
        amber: Int,
        navy: Int,
        textMuted: Int,
    ) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        canvas.drawRoundRect(bounds, 8f, 8f, bg)
        canvas.drawRoundRect(bounds, 8f, 8f, border)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("3D VOLUME DIAGRAM", bounds.left + 12f, bounds.top + 18f, labelPaint)

        val maxDim = max(calc.lengthMeters, max(calc.widthMeters, calc.heightMeters)).coerceAtLeast(0.1)
        val lNorm = (calc.lengthMeters / maxDim).toFloat().coerceIn(0.35f, 1.0f)
        val wNorm = (calc.widthMeters / maxDim).toFloat().coerceIn(0.35f, 1.0f)
        val hNorm = (calc.heightMeters / maxDim).toFloat().coerceIn(0.30f, 1.0f)

        val scale = minOf(bounds.width(), bounds.height()) * 0.34f
        val lx = lNorm * scale * 0.88f
        val ly = -lNorm * scale * 0.44f
        val wx = -wNorm * scale * 0.88f
        val wy = -wNorm * scale * 0.44f
        val hz = -hNorm * scale * 0.92f

        val originX = bounds.centerX() + (wNorm - lNorm) * scale * 0.25f
        val originY = bounds.centerY() + scale * 0.68f

        fun pt(a: Float, b: Float, cVal: Float): Pair<Float, Float> =
            (originX + a * lx + b * wx) to (originY + a * ly + b * wy + cVal * hz)

        val b00 = pt(0f, 0f, 0f)
        val b10 = pt(1f, 0f, 0f)
        val b11 = pt(1f, 1f, 0f)
        val b01 = pt(0f, 1f, 0f)
        val t00 = pt(0f, 0f, 1f)
        val t10 = pt(1f, 0f, 1f)
        val t11 = pt(1f, 1f, 1f)
        val t01 = pt(0f, 1f, 1f)

        val floorPath = Path().apply {
            moveTo(b00.first, b00.second)
            lineTo(b10.first, b10.second)
            lineTo(b11.first, b11.second)
            lineTo(b01.first, b01.second)
            close()
        }
        canvas.drawPath(floorPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CFFAFE") })

        val leftWall = Path().apply {
            moveTo(b00.first, b00.second)
            lineTo(b01.first, b01.second)
            lineTo(t01.first, t01.second)
            lineTo(t00.first, t00.second)
            close()
        }
        canvas.drawPath(leftWall, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0F2FE"); alpha = 150 })

        val rightWall = Path().apply {
            moveTo(b00.first, b00.second)
            lineTo(b10.first, b10.second)
            lineTo(t10.first, t10.second)
            lineTo(t00.first, t00.second)
            close()
        }
        canvas.drawPath(rightWall, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D1FAE5"); alpha = 140 })

        val dashed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            strokeWidth = 1f
            pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
        }
        canvas.drawLine(b11.first, b11.second, b10.first, b10.second, dashed)
        canvas.drawLine(b11.first, b11.second, b01.first, b01.second, dashed)
        canvas.drawLine(b11.first, b11.second, t11.first, t11.second, dashed)

        val lPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cyan; strokeWidth = 2.2f }
        val wPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emerald; strokeWidth = 2.2f }
        val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = amber; strokeWidth = 2.2f }
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy; strokeWidth = 1.2f }

        // Primary measured edges
        canvas.drawLine(b00.first, b00.second, b10.first, b10.second, lPaint)
        canvas.drawLine(b00.first, b00.second, b01.first, b01.second, wPaint)
        canvas.drawLine(b00.first, b00.second, t00.first, t00.second, hPaint)

        // Outer top frame
        canvas.drawLine(t00.first, t00.second, t10.first, t10.second, edgePaint)
        canvas.drawLine(t10.first, t10.second, t11.first, t11.second, edgePaint)
        canvas.drawLine(t11.first, t11.second, t01.first, t01.second, edgePaint)
        canvas.drawLine(t01.first, t01.second, t00.first, t00.second, edgePaint)
        canvas.drawLine(b10.first, b10.second, t10.first, t10.second, edgePaint)
        canvas.drawLine(b01.first, b01.second, t01.first, t01.second, edgePaint)

        val volCaption = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy
            textSize = 9f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(
            "Vol: ${UnitFormatter.formatVolume(calc.volumeCuM, unitSystem)}",
            bounds.centerX(),
            bounds.bottom - 10f,
            volCaption,
        )
    }

    private fun drawPdfFooter(
        canvas: Canvas,
        pageWidth: Int,
        pageHeight: Int,
        margin: Float,
        pageNumber: Int,
        totalPages: Int,
        roomName: String,
    ) {
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.7f
        }
        canvas.drawLine(margin, pageHeight - 36f, pageWidth - margin, pageHeight - 36f, linePaint)
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        canvas.drawText("Generated by SpaceMeasure • $roomName", margin, pageHeight - 22f, footPaint)
        footPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Page $pageNumber of $totalPages", pageWidth - margin, pageHeight - 22f, footPaint)
        footPaint.textAlign = Paint.Align.LEFT
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint,
        maxLines: Int,
    ) {
        val words = text.split(Regex("\\s+"))
        var line = ""
        var y = startY
        var count = 0
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) <= maxWidth) {
                line = candidate
            } else {
                canvas.drawText(line, x, y, paint)
                count++
                if (count >= maxLines) return
                y += lineHeight
                line = word
            }
        }
        if (line.isNotEmpty() && count < maxLines) {
            canvas.drawText(line, x, y, paint)
        }
    }

    private fun decodeScaledBitmap(path: String, reqW: Int, reqH: Int): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        var sampleSize = 1
        while (opts.outHeight / sampleSize > reqH * 2 || opts.outWidth / sampleSize > reqW * 2) {
            sampleSize *= 2
        }
        return runCatching {
            BitmapFactory.decodeFile(
                path,
                BitmapFactory.Options().apply { inSampleSize = sampleSize },
            )
        }.getOrNull()
    }

    private fun drawBitmapFitCenter(canvas: Canvas, bitmap: Bitmap, target: RectF) {
        val bmpRatio = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
        val tgtRatio = target.width() / target.height().coerceAtLeast(1f)
        val drawRect = if (bmpRatio > tgtRatio) {
            val h = target.width() / bmpRatio
            val top = target.centerY() - h / 2f
            RectF(target.left, top, target.right, top + h)
        } else {
            val w = target.height() * bmpRatio
            val left = target.centerX() - w / 2f
            RectF(left, target.top, left + w, target.bottom)
        }
        canvas.drawBitmap(bitmap, Rect(0, 0, bitmap.width, bitmap.height), drawRect, null)
    }
}

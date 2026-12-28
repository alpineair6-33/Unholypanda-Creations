package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import com.example.domain.RoomFurnitureItem
import com.example.domain.UnitFormatter
import com.example.domain.UnitSystem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float)

data class Camera3D(
    val yawDeg: Float = 38f,
    val pitchDeg: Float = 36f,
    val zoom: Float = 1.0f,
    val roomL: Float,
    val roomW: Float,
    val roomH: Float,
    val viewportW: Float,
    val viewportH: Float,
) {
    private val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
    private val pitchRad = Math.toRadians(pitchDeg.toDouble().coerceIn(12.0, 88.5)).toFloat()
    private val maxRoomDim = max(roomL, max(roomW, roomH)).coerceAtLeast(1f)
    private val target = Vec3(roomL / 2f, roomH * 0.30f, roomW / 2f)

    private val camDist = maxRoomDim * (2.35f / zoom.coerceIn(0.45f, 2.8f))
    private val focal = min(viewportW, viewportH) * 0.92f

    // Camera position orbiting around room center
    val position = Vec3(
        x = target.x + camDist * cos(pitchRad) * sin(yawRad),
        y = target.y + camDist * sin(pitchRad),
        z = target.z + camDist * cos(pitchRad) * cos(yawRad),
    )

    // Basis vectors
    private val forward = normalize(Vec3(target.x - position.x, target.y - position.y, target.z - position.z))
    private val worldUp = if (pitchDeg > 86f) Vec3(0f, 0f, -1f) else Vec3(0f, 1f, 0f)
    private val right = normalize(cross(forward, worldUp))
    private val up = cross(right, forward)

    fun project(world: Vec3): Pair<Offset, Float>? {
        val relX = world.x - position.x
        val relY = world.y - position.y
        val relZ = world.z - position.z

        val camZ = relX * forward.x + relY * forward.y + relZ * forward.z
        if (camZ < 0.08f) return null

        val camX = relX * right.x + relY * right.y + relZ * right.z
        val camY = relX * up.x + relY * up.y + relZ * up.z

        val sx = viewportW / 2f + (camX / camZ) * focal
        val sy = viewportH / 2f - (camY / camZ) * focal
        return Offset(sx, sy) to camZ
    }

    /**
     * Intersects a touch ray from screen coordinates (sx, sy) with the floor plane y = 0.
     */
    fun screenToFloorXZ(sx: Float, sy: Float): Pair<Float, Float>? {
        val nx = (sx - viewportW / 2f) / focal
        val ny = -(sy - viewportH / 2f) / focal
        val dirX = forward.x + right.x * nx + up.x * ny
        val dirY = forward.y + right.y * nx + up.y * ny
        val dirZ = forward.z + right.z * nx + up.z * ny
        if (abs(dirY) < 0.001f) return null
        val t = -position.y / dirY
        if (t <= 0f || t > maxRoomDim * 12f) return null
        return (position.x + dirX * t) to (position.z + dirZ * t)
    }

    private fun cross(a: Vec3, b: Vec3) = Vec3(
        a.y * b.z - a.z * b.y,
        a.z * b.x - a.x * b.z,
        a.x * b.y - a.y * b.x,
    )

    private fun normalize(v: Vec3): Vec3 {
        val len = sqrt((v.x * v.x + v.y * v.y + v.z * v.z).toDouble()).toFloat().coerceAtLeast(1e-5f)
        return Vec3(v.x / len, v.y / len, v.z / len)
    }
}

object Room3DMath {
    fun getOrientedCorners(item: RoomFurnitureItem, y: Float): List<Vec3> {
        val rad = Math.toRadians(item.rotationDeg.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val hw = (item.widthMeters / 2.0).toFloat()
        val hd = (item.depthMeters / 2.0).toFloat()
        val cx = item.xMeters.toFloat()
        val cz = item.zMeters.toFloat()

        val local = listOf(
            -hw to -hd,
            hw to -hd,
            hw to hd,
            -hw to hd,
        )
        return local.map { (lx, lz) ->
            Vec3(
                x = cx + lx * cosA - lz * sinA,
                y = y,
                z = cz + lx * sinA + lz * cosA,
            )
        }
    }

    /**
     * Conservative axis-aligned bounding box half-extents after rotation for wall clamping & overlap check.
     */
    fun rotatedHalfExtents(item: RoomFurnitureItem): Pair<Double, Double> {
        val rad = Math.toRadians(item.rotationDeg.toDouble())
        val c = abs(cos(rad))
        val s = abs(sin(rad))
        val hw = item.widthMeters / 2.0
        val hd = item.depthMeters / 2.0
        return (hw * c + hd * s) to (hw * s + hd * c)
    }

    fun clampToRoom(item: RoomFurnitureItem, roomL: Double, roomW: Double): RoomFurnitureItem {
        val (rx, rz) = rotatedHalfExtents(item)
        val minX = min(rx, roomL / 2.0)
        val maxX = max(roomL / 2.0, roomL - rx)
        val minZ = min(rz, roomW / 2.0)
        val maxZ = max(roomW / 2.0, roomW - rz)
        return item.copy(
            xMeters = item.xMeters.coerceIn(minX, maxX),
            zMeters = item.zMeters.coerceIn(minZ, maxZ),
        )
    }

    fun findCollidingIds(
        items: List<RoomFurnitureItem>,
        roomH: Double,
    ): Set<Long> {
        val colliding = mutableSetOf<Long>()
        // Ignore thin floor rugs for solid furniture collisions
        val solids = items.filter { it.heightMeters > 0.08 }
        solids.forEach { if (it.heightMeters > roomH + 0.01) colliding.add(it.id) }
        for (i in solids.indices) {
            for (j in i + 1 until solids.size) {
                val a = solids[i]
                val b = solids[j]
                val (ax, az) = rotatedHalfExtents(a)
                val (bx, bz) = rotatedHalfExtents(b)
                val overlapX = abs(a.xMeters - b.xMeters) < (ax + bx - 0.02)
                val overlapZ = abs(a.zMeters - b.zMeters) < (az + bz - 0.02)
                if (overlapX && overlapZ) {
                    colliding.add(a.id)
                    colliding.add(b.id)
                }
            }
        }
        return colliding
    }

    /**
     * Hit-test screen tap against projected floor & top bounding boxes (front-most wins).
     */
    fun hitTestFurniture(
        screenPt: Offset,
        camera: Camera3D,
        items: List<RoomFurnitureItem>,
    ): RoomFurnitureItem? {
        // Check in reverse depth order (closest to camera first)
        val sorted = items.sortedBy { item ->
            val p = camera.project(Vec3(item.xMeters.toFloat(), (item.heightMeters / 2.0).toFloat(), item.zMeters.toFloat()))
            p?.second ?: Float.MAX_VALUE
        }
        return sorted.firstOrNull { item ->
            val bottom = getOrientedCorners(item, 0f).mapNotNull { camera.project(it)?.first }
            val top = getOrientedCorners(item, item.heightMeters.toFloat()).mapNotNull { camera.project(it)?.first }
            val allPts = bottom + top
            if (allPts.isEmpty()) return@firstOrNull false
            val minX = allPts.minOf { it.x } - 16f
            val maxX = allPts.maxOf { it.x } + 16f
            val minY = allPts.minOf { it.y } - 16f
            val maxY = allPts.maxOf { it.y } + 16f
            screenPt.x in minX..maxX && screenPt.y in minY..maxY
        }
    }

    /**
     * Renders the current 3D LCARS Holodeck room scene to a high-contrast JPEG-ready Bitmap
     * for attaching directly into the room's PDF report!
     */
    fun render3DSnapshotBitmap(
        roomName: String,
        roomL: Double,
        roomW: Double,
        roomH: Double,
        items: List<RoomFurnitureItem>,
        yawDeg: Float,
        pitchDeg: Float,
        zoom: Float,
        unitSystem: UnitSystem,
    ): Bitmap {
        val w = 1200
        val h = 900
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(android.graphics.Color.BLACK)

        val cam = Camera3D(
            yawDeg = yawDeg,
            pitchDeg = pitchDeg,
            zoom = zoom,
            roomL = roomL.toFloat(),
            roomW = roomW.toFloat(),
            roomH = roomH.toFloat(),
            viewportW = w.toFloat(),
            viewportH = h.toFloat() - 100f,
        )

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Floor polygon
        val fPts = listOf(
            Vec3(0f, 0f, 0f),
            Vec3(roomL.toFloat(), 0f, 0f),
            Vec3(roomL.toFloat(), 0f, roomW.toFloat()),
            Vec3(0f, 0f, roomW.toFloat()),
        ).mapNotNull { cam.project(it)?.first }
        if (fPts.size == 4) {
            val path = Path().apply {
                moveTo(fPts[0].x, fPts[0].y)
                lineTo(fPts[1].x, fPts[1].y)
                lineTo(fPts[2].x, fPts[2].y)
                lineTo(fPts[3].x, fPts[3].y)
                close()
            }
            fillPaint.color = android.graphics.Color.parseColor("#111B2E")
            canvas.drawPath(path, fillPaint)
            linePaint.color = android.graphics.Color.parseColor("#66CCFF")
            linePaint.strokeWidth = 3.5f
            canvas.drawPath(path, linePaint)
        }

        // Floor grid lines (1m spacing)
        linePaint.color = android.graphics.Color.parseColor("#24324B")
        linePaint.strokeWidth = 1.5f
        var gx = 1
        while (gx < roomL) {
            val a = cam.project(Vec3(gx.toFloat(), 0f, 0f))?.first
            val b = cam.project(Vec3(gx.toFloat(), 0f, roomW.toFloat()))?.first
            if (a != null && b != null) canvas.drawLine(a.x, a.y, b.x, b.y, linePaint)
            gx++
        }
        var gz = 1
        while (gz < roomW) {
            val a = cam.project(Vec3(0f, 0f, gz.toFloat()))?.first
            val b = cam.project(Vec3(roomL.toFloat(), 0f, gz.toFloat()))?.first
            if (a != null && b != null) canvas.drawLine(a.x, a.y, b.x, b.y, linePaint)
            gz++
        }

        // Room vertical edges & ceiling
        val topCorners = listOf(
            Vec3(0f, roomH.toFloat(), 0f),
            Vec3(roomL.toFloat(), roomH.toFloat(), 0f),
            Vec3(roomL.toFloat(), roomH.toFloat(), roomW.toFloat()),
            Vec3(0f, roomH.toFloat(), roomW.toFloat()),
        ).mapNotNull { cam.project(it)?.first }
        if (fPts.size == 4 && topCorners.size == 4) {
            linePaint.color = android.graphics.Color.parseColor("#FF9900")
            linePaint.strokeWidth = 2.5f
            linePaint.pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
            for (i in 0..3) {
                canvas.drawLine(fPts[i].x, fPts[i].y, topCorners[i].x, topCorners[i].y, linePaint)
                canvas.drawLine(topCorners[i].x, topCorners[i].y, topCorners[(i + 1) % 4].x, topCorners[(i + 1) % 4].y, linePaint)
            }
            linePaint.pathEffect = null
        }

        // Render sorted furniture boxes
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 20f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val sortedItems = items.sortedByDescending { item ->
            cam.project(Vec3(item.xMeters.toFloat(), (item.heightMeters / 2.0).toFloat(), item.zMeters.toFloat()))?.second ?: 0f
        }
        sortedItems.forEach { item ->
            val b = getOrientedCorners(item, 0f).mapNotNull { cam.project(it)?.first }
            val t = getOrientedCorners(item, item.heightMeters.toFloat()).mapNotNull { cam.project(it)?.first }
            if (b.size != 4 || t.size != 4) return@forEach
            val baseColor = item.colorHex.toInt()
            val sideColor = adjustBrightness(baseColor, 0.72f)
            val topColor = adjustBrightness(baseColor, 1.08f)

            fun drawQuad(pts: List<Offset>, color: Int, alpha: Int = 225) {
                val p = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    lineTo(pts[1].x, pts[1].y)
                    lineTo(pts[2].x, pts[2].y)
                    lineTo(pts[3].x, pts[3].y)
                    close()
                }
                fillPaint.color = color
                fillPaint.alpha = alpha
                canvas.drawPath(p, fillPaint)
                linePaint.color = android.graphics.Color.parseColor("#E6FFFFFF")
                linePaint.strokeWidth = 1.6f
                canvas.drawPath(p, linePaint)
            }

            // Sides sorted roughly by center Y
            val sides = (0..3).map { i ->
                val next = (i + 1) % 4
                listOf(b[i], b[next], t[next], t[i])
            }
            sides.forEach { drawQuad(it, sideColor, 200) }
            drawQuad(t, topColor, 235)

            val cx = t.map { it.x }.average().toFloat()
            val cy = t.map { it.y }.average().toFloat()
            canvas.drawText(item.label, cx, cy + 6f, labelPaint)
        }

        // LCARS Bottom Telemetry Band
        val barTop = h - 110f
        fillPaint.color = android.graphics.Color.parseColor("#101219")
        fillPaint.alpha = 255
        canvas.drawRect(0f, barTop, w.toFloat(), h.toFloat(), fillPaint)
        fillPaint.color = android.graphics.Color.parseColor("#FF9900")
        canvas.drawRect(0f, barTop, w.toFloat(), barTop + 6f, fillPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#FFCC99")
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#66CCFF")
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val stamp = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.US).format(Date())
        canvas.drawText("3D HOLODECK LAYOUT • ${roomName.uppercase(Locale.US)}", 32f, barTop + 44f, titlePaint)
        canvas.drawText(
            "${UnitFormatter.formatDimensionsSummary(roomL, roomW, roomH, unitSystem)}  •  ${items.size} OBJECTS  •  $stamp",
            32f,
            barTop + 82f,
            metaPaint,
        )
        return bmp
    }

    private fun adjustBrightness(color: Int, factor: Float): Int {
        val r = (android.graphics.Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (android.graphics.Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (android.graphics.Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return android.graphics.Color.rgb(r, g, b)
    }
}

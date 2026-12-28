package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AutoLayoutState
import com.example.data.RoomRepository
import com.example.data.SnapshotStorage
import com.example.domain.RoomCalculations
import com.example.domain.RoomFurnitureItem
import com.example.domain.UnitFormatter
import com.example.domain.UnitSystem
import com.example.ui.components.LcarsHeaderBand
import com.example.ui.components.LcarsPillButton
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LcarsBlue
import com.example.ui.theme.LcarsCoral
import com.example.ui.theme.LcarsGold
import com.example.ui.theme.LcarsInkDark
import com.example.ui.theme.LcarsLavender
import com.example.ui.theme.LcarsMint
import com.example.ui.theme.LcarsPanel
import com.example.ui.theme.LcarsPeach
import com.example.ui.theme.LcarsTextSecondary
import com.example.ui.theme.LcarsVoid
import com.example.ui.theme.SpaceGroteskFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun Room3DScreen(
    sessionId: Long?,
    roomName: String,
    lengthMeters: Double,
    widthMeters: Double,
    heightMeters: Double,
    unitSystem: UnitSystem,
    repository: RoomRepository,
    snapshotStorage: SnapshotStorage,
    autoLayoutState: AutoLayoutState,
    onGenerateAiLayout: (stylePrompt: String) -> Unit,
    onResetAiLayout: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val view = LocalView.current

    // Orbit camera state
    var yawDeg by remember { mutableFloatStateOf(38f) }
    var pitchDeg by remember { mutableFloatStateOf(36f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    // Furniture state (synced with Room when sessionId != null)
    val transientItems = remember { mutableStateListOf<RoomFurnitureItem>() }
    var nextTempId by remember { mutableStateOf(1L) }
    var persistedItems by remember { mutableStateOf<List<RoomFurnitureItem>>(emptyList()) }

    LaunchedEffect(sessionId) {
        if (sessionId != null) {
            repository.observeFurniture(sessionId).collect { loaded ->
                persistedItems = loaded
            }
        }
    }

    val items = if (sessionId != null) persistedItems else transientItems
    var selectedId by remember { mutableStateOf<Long?>(null) }
    val selectedItem = items.firstOrNull { it.id == selectedId }
    val collidingIds = remember(items, heightMeters) {
        Room3DMath.findCollidingIds(items, heightMeters)
    }

    var showCatalogSheet by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showAiFurnishSheet by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(2400)
            statusBanner = null
        }
    }

    val calc = remember(lengthMeters, widthMeters, heightMeters) {
        RoomCalculations(lengthMeters, widthMeters, heightMeters)
    }
    val furnitureFootprint = items.filter { it.heightMeters > 0.08 }.sumOf { it.footprintSqM }
    val coveragePct = ((furnitureFootprint / calc.floorAreaSqM.coerceAtLeast(0.01)) * 100.0).coerceIn(0.0, 100.0)

    fun upsertItem(updated: RoomFurnitureItem) {
        val clamped = Room3DMath.clampToRoom(updated, lengthMeters, widthMeters)
        if (sessionId != null) {
            persistedItems = persistedItems.map { if (it.id == clamped.id) clamped else it }
            scope.launch { repository.updateFurniture(clamped) }
        } else {
            val idx = transientItems.indexOfFirst { it.id == clamped.id }
            if (idx >= 0) transientItems[idx] = clamped
        }
    }

    fun addItem(newItem: RoomFurnitureItem) {
        val clamped = Room3DMath.clampToRoom(newItem, lengthMeters, widthMeters)
        if (sessionId != null) {
            scope.launch {
                val id = repository.addFurniture(clamped.copy(sessionId = sessionId))
                selectedId = id
            }
        } else {
            val assigned = clamped.copy(id = nextTempId++)
            transientItems.add(assigned)
            selectedId = assigned.id
        }
    }

    fun deleteItem(item: RoomFurnitureItem) {
        if (selectedId == item.id) selectedId = null
        if (sessionId != null) {
            scope.launch { repository.deleteFurniture(item.id) }
        } else {
            transientItems.removeAll { it.id == item.id }
        }
    }

    fun applyAiLayout(newItems: List<RoomFurnitureItem>) {
        selectedId = null
        val clamped = newItems.map { Room3DMath.clampToRoom(it, lengthMeters, widthMeters) }
        if (sessionId != null) {
            scope.launch {
                repository.clearFurniture(sessionId)
                clamped.forEach { repository.addFurniture(it.copy(sessionId = sessionId, id = 0)) }
                statusBanner = "Applied AI layout (${clamped.size} items)"
            }
        } else {
            transientItems.clear()
            clamped.forEach { item ->
                transientItems.add(item.copy(id = nextTempId++))
            }
            statusBanner = "Applied AI layout (${clamped.size} items)"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LcarsVoid)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // === LCARS TOP BAR ===
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .background(LcarsGold, CircleShape)
                    .testTag("room3d_back_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = LcarsInkDark)
            }
            LcarsHeaderBand(
                title = "3D Holodeck",
                codeLabel = "${items.size} OBJ",
                accentColor = LcarsLavender,
                secondaryBarColor = LcarsBlue,
                trailingBarColor = LcarsGold,
                modifier = Modifier.weight(1f),
            )
        }

        // Camera Presets & Telemetry Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val presets = listOf(
                Triple("ISO", 38f, 36f),
                Triple("TOP", 0f, 86f),
                Triple("SIDE", 90f, 22f),
                Triple("CRNR", 132f, 28f),
            )
            presets.forEach { (label, pyaw, ppitch) ->
                Surface(
                    onClick = {
                        yawDeg = pyaw
                        pitchDeg = ppitch
                    },
                    color = LcarsPanel,
                    shape = RoundedCornerShape(percent = 50),
                    border = BorderStroke(1.dp, LcarsLavender.copy(alpha = 0.6f)),
                    modifier = Modifier.height(48.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        Text(label, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = LcarsLavender)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "USE ${String.format("%.0f%%", coveragePct)}",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (collidingIds.isNotEmpty()) LcarsCoral else LcarsMint,
            )
        }

        // === INTERACTIVE 3D VIEWPORT ===
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .background(Color(0xFF05060B), RoundedCornerShape(22.dp))
                .onSizeChanged { canvasSize = it },
        ) {
            val camera = Camera3D(
                yawDeg = yawDeg,
                pitchDeg = pitchDeg,
                zoom = zoom,
                roomL = lengthMeters.toFloat(),
                roomW = widthMeters.toFloat(),
                roomH = heightMeters.toFloat(),
                viewportW = canvasSize.width.toFloat().coerceAtLeast(1f),
                viewportH = canvasSize.height.toFloat().coerceAtLeast(1f),
            )

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("room3d_canvas")
                    .pointerInput(items, yawDeg, pitchDeg, zoom, canvasSize) {
                        detectTapGestures { tapOffset ->
                            val hit = Room3DMath.hitTestFurniture(tapOffset, camera, items)
                            selectedId = hit?.id
                            if (hit != null) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                        }
                    }
                    .pointerInput(selectedId, items, yawDeg, pitchDeg, zoom, canvasSize) {
                        var isDraggingObject = false
                        var dragItemOffsetX = 0.0
                        var dragItemOffsetZ = 0.0

                        detectDragGestures(
                            onDragStart = { startPt ->
                                val active = items.firstOrNull { it.id == selectedId }
                                val hit = Room3DMath.hitTestFurniture(startPt, camera, items)
                                if (active != null && hit?.id == active.id) {
                                    isDraggingObject = true
                                    val floorPt = camera.screenToFloorXZ(startPt.x, startPt.y)
                                    if (floorPt != null) {
                                        dragItemOffsetX = active.xMeters - floorPt.first
                                        dragItemOffsetZ = active.zMeters - floorPt.second
                                    }
                                } else {
                                    isDraggingObject = false
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val active = items.firstOrNull { it.id == selectedId }
                                if (isDraggingObject && active != null) {
                                    val floorPt = camera.screenToFloorXZ(change.position.x, change.position.y)
                                    if (floorPt != null) {
                                        upsertItem(
                                            active.copy(
                                                xMeters = floorPt.first + dragItemOffsetX,
                                                zMeters = floorPt.second + dragItemOffsetZ,
                                            ),
                                        )
                                    }
                                } else {
                                    yawDeg = (yawDeg - dragAmount.x * 0.42f + 360f) % 360f
                                    pitchDeg = (pitchDeg + dragAmount.y * 0.35f).coerceIn(14f, 88f)
                                }
                            },
                            onDragEnd = { isDraggingObject = false },
                            onDragCancel = { isDraggingObject = false },
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, gestureZoom, _ ->
                            if (gestureZoom != 1f) {
                                zoom = (zoom * gestureZoom).coerceIn(0.55f, 2.4f)
                            }
                        }
                    },
            ) {
                val rL = lengthMeters.toFloat()
                val rW = widthMeters.toFloat()
                val rH = heightMeters.toFloat()

                val fPts = listOf(
                    Vec3(0f, 0f, 0f),
                    Vec3(rL, 0f, 0f),
                    Vec3(rL, 0f, rW),
                    Vec3(0f, 0f, rW),
                ).mapNotNull { camera.project(it)?.first }

                val tPts = listOf(
                    Vec3(0f, rH, 0f),
                    Vec3(rL, rH, 0f),
                    Vec3(rL, rH, rW),
                    Vec3(0f, rH, rW),
                ).mapNotNull { camera.project(it)?.first }

                // Floor plane
                if (fPts.size == 4) {
                    val floorPath = Path().apply {
                        moveTo(fPts[0].x, fPts[0].y)
                        lineTo(fPts[1].x, fPts[1].y)
                        lineTo(fPts[2].x, fPts[2].y)
                        lineTo(fPts[3].x, fPts[3].y)
                        close()
                    }
                    drawPath(floorPath, color = Color(0xFF101727))

                    // Floor grid (0.5m subgrid or 1m grid)
                    val step = if (rL > 8 || rW > 8) 1f else 0.5f
                    var gx = step
                    while (gx < rL) {
                        val a = camera.project(Vec3(gx, 0f, 0f))?.first
                        val b = camera.project(Vec3(gx, 0f, rW))?.first
                        if (a != null && b != null) {
                            drawLine(LcarsBlue.copy(alpha = if (gx % 1f == 0f) 0.25f else 0.10f), a, b, 1.2f)
                        }
                        gx += step
                    }
                    var gz = step
                    while (gz < rW) {
                        val a = camera.project(Vec3(0f, 0f, gz))?.first
                        val b = camera.project(Vec3(rL, 0f, gz))?.first
                        if (a != null && b != null) {
                            drawLine(LcarsBlue.copy(alpha = if (gz % 1f == 0f) 0.25f else 0.10f), a, b, 1.2f)
                        }
                        gz += step
                    }

                    // Floor outer edges colored by Length (Blue) & Width (Mint)
                    drawLine(LcarsBlue, fPts[0], fPts[1], strokeWidth = 4f)
                    drawLine(LcarsBlue, fPts[3], fPts[2], strokeWidth = 2.5f)
                    drawLine(LcarsMint, fPts[0], fPts[3], strokeWidth = 4f)
                    drawLine(LcarsMint, fPts[1], fPts[2], strokeWidth = 2.5f)
                }

                // Vertical walls & ceiling wireframe (LCARS Gold)
                if (fPts.size == 4 && tPts.size == 4) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                    for (i in 0..3) {
                        drawLine(LcarsGold.copy(alpha = 0.55f), fPts[i], tPts[i], strokeWidth = 2f)
                        drawLine(LcarsGold.copy(alpha = 0.45f), tPts[i], tPts[(i + 1) % 4], strokeWidth = 2f, pathEffect = dash)
                    }
                }

                val native = drawContext.canvas.nativeCanvas

                // Wall clearance lines for selected object
                selectedItem?.let { sel ->
                    val (rx, rz) = Room3DMath.rotatedHalfExtents(sel)
                    val cx = sel.xMeters.toFloat()
                    val cz = sel.zMeters.toFloat()
                    val clrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = LcarsPeach.toArgb()
                        textSize = 24f
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    }
                    val dashClear = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    val clearancePairs = listOf(
                        Triple(Vec3(0f, 0.02f, cz), Vec3((cx - rx.toFloat()).coerceAtLeast(0f), 0.02f, cz), (sel.xMeters - rx).coerceAtLeast(0.0)),
                        Triple(Vec3((cx + rx.toFloat()).coerceAtMost(rL), 0.02f, cz), Vec3(rL, 0.02f, cz), (lengthMeters - sel.xMeters - rx).coerceAtLeast(0.0)),
                        Triple(Vec3(cx, 0.02f, 0f), Vec3(cx, 0.02f, (cz - rz.toFloat()).coerceAtLeast(0f)), (sel.zMeters - rz).coerceAtLeast(0.0)),
                        Triple(Vec3(cx, 0.02f, (cz + rz.toFloat()).coerceAtMost(rW)), Vec3(cx, 0.02f, rW), (widthMeters - sel.zMeters - rz).coerceAtLeast(0.0)),
                    )
                    clearancePairs.forEach { (start, end, distM) ->
                        val p1 = camera.project(start)?.first
                        val p2 = camera.project(end)?.first
                        if (p1 != null && p2 != null && distM > 0.05) {
                            drawLine(LcarsPeach.copy(alpha = 0.78f), p1, p2, strokeWidth = 2.5f, pathEffect = dashClear)
                            native.drawText(
                                UnitFormatter.formatLinear(distM, unitSystem),
                                (p1.x + p2.x) / 2f,
                                (p1.y + p2.y) / 2f - 6f,
                                clrPaint,
                            )
                        }
                    }
                }

                // Draw depth-sorted furniture boxes
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    textSize = 23f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                }

                val sortedItems = items.sortedByDescending { item ->
                    camera.project(Vec3(item.xMeters.toFloat(), (item.heightMeters / 2.0).toFloat(), item.zMeters.toFloat()))?.second ?: 0f
                }

                sortedItems.forEach { item ->
                    val b = Room3DMath.getOrientedCorners(item, 0f).mapNotNull { camera.project(it)?.first }
                    val t = Room3DMath.getOrientedCorners(item, item.heightMeters.toFloat()).mapNotNull { camera.project(it)?.first }
                    if (b.size != 4 || t.size != 4) return@forEach

                    val isSelected = item.id == selectedId
                    val isColliding = collidingIds.contains(item.id)
                    val baseColor = if (isColliding) LcarsCoral else Color(item.colorHex)
                    val borderCol = when {
                        isColliding -> LcarsCoral
                        isSelected -> Color.White
                        else -> Color.White.copy(alpha = 0.65f)
                    }
                    val borderW = if (isSelected) 4f else 1.6f

                    fun fillQuad(pts: List<Offset>, col: Color) {
                        val path = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            lineTo(pts[1].x, pts[1].y)
                            lineTo(pts[2].x, pts[2].y)
                            lineTo(pts[3].x, pts[3].y)
                            close()
                        }
                        drawPath(path, color = col)
                        drawPath(path, color = borderCol, style = Stroke(width = borderW))
                    }

                    // Side faces (sort back-to-front by centroid depth)
                    val bottomWorld = Room3DMath.getOrientedCorners(item, 0f)
                    val topWorld = Room3DMath.getOrientedCorners(item, item.heightMeters.toFloat())
                    val faces = (0..3).map { i ->
                        val next = (i + 1) % 4
                        val mid = Vec3(
                            (bottomWorld[i].x + bottomWorld[next].x) / 2f,
                            (item.heightMeters / 2.0).toFloat(),
                            (bottomWorld[i].z + bottomWorld[next].z) / 2f,
                        )
                        val depth = camera.project(mid)?.second ?: 0f
                        depth to listOf(b[i], b[next], t[next], t[i])
                    }.sortedByDescending { it.first }

                    faces.forEachIndexed { idx, (_, pts) ->
                        val shade = if (idx < 2) 0.56f else 0.78f
                        fillQuad(
                            pts,
                            Color(
                                red = (baseColor.red * shade).coerceIn(0f, 1f),
                                green = (baseColor.green * shade).coerceIn(0f, 1f),
                                blue = (baseColor.blue * shade).coerceIn(0f, 1f),
                                alpha = if (isSelected) 0.94f else 0.82f,
                            ),
                        )
                    }
                    // Top face
                    fillQuad(t, baseColor.copy(alpha = if (isSelected) 0.98f else 0.92f))

                    // Object label
                    val cx = t.map { it.x }.average().toFloat()
                    val cy = t.map { it.y }.average().toFloat()
                    native.drawText(item.label, cx, cy + 7f, labelPaint)
                }

                // Axis dimension labels along room perimeter
                if (fPts.size == 4) {
                    val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = 24f
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        color = LcarsBlue.toArgb()
                    }
                    native.drawText(
                        "L ${UnitFormatter.formatLinear(lengthMeters, unitSystem)}",
                        (fPts[0].x + fPts[1].x) / 2f,
                        (fPts[0].y + fPts[1].y) / 2f + 28f,
                        dimPaint,
                    )
                    dimPaint.color = LcarsMint.toArgb()
                    native.drawText(
                        "W ${UnitFormatter.formatLinear(widthMeters, unitSystem)}",
                        (fPts[0].x + fPts[3].x) / 2f,
                        (fPts[0].y + fPts[3].y) / 2f + 28f,
                        dimPaint,
                    )
                }
            }

            // Zoom floating buttons
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(
                    onClick = { zoom = (zoom + 0.2f).coerceAtMost(2.4f) },
                    modifier = Modifier.background(LcarsPanel.copy(alpha = 0.85f), CircleShape),
                ) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in", tint = LcarsBlue)
                }
                IconButton(
                    onClick = { zoom = (zoom - 0.2f).coerceAtMost(2.4f).coerceAtLeast(0.55f) },
                    modifier = Modifier.background(LcarsPanel.copy(alpha = 0.85f), CircleShape),
                ) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out", tint = LcarsBlue)
                }
            }

            // Fit / Collision Warning Pill
            androidx.compose.animation.AnimatedVisibility(
                visible = collidingIds.isNotEmpty() || statusBanner != null,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            ) {
                val isWarn = collidingIds.isNotEmpty() && statusBanner == null
                Surface(
                    color = if (isWarn) LcarsCoral else LcarsMint,
                    shape = RoundedCornerShape(percent = 50),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isWarn) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = LcarsInkDark, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = statusBanner ?: "FIT WARNING • OVERLAP OR HEIGHT",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = LcarsInkDark,
                        )
                    }
                }
            }

            // Subtle interaction hint at bottom of canvas
            if (selectedItem == null) {
                Surface(
                    color = LcarsVoid.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(percent = 50),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp),
                ) {
                    Text(
                        text = if (items.isEmpty()) "Tap ADD OBJECT to place furniture in this space" else "Drag to orbit • Tap object to move/rotate",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = LcarsPeach,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }
        }

        // === SELECTED OBJECT CONTROL BAR ===
        AnimatedVisibility(visible = selectedItem != null) {
            selectedItem?.let { item ->
                Surface(
                    color = LcarsPanel,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.2.dp, Color(item.colorHex)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = item.label.uppercase(),
                                fontFamily = SpaceGroteskFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = LcarsPeach,
                            )
                            Text(
                                text = "${UnitFormatter.formatLinear(item.widthMeters, unitSystem)} × ${UnitFormatter.formatLinear(item.depthMeters, unitSystem)} × ${UnitFormatter.formatLinear(item.heightMeters, unitSystem)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = LcarsBlue,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            LcarsPillButton(
                                text = "Rot 90°",
                                color = LcarsBlue,
                                onClick = { upsertItem(item.copy(rotationDeg = (item.rotationDeg + 90f) % 360f)) },
                                modifier = Modifier.weight(1f),
                                height = 48.dp,
                                leadingContent = {
                                    Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, tint = LcarsInkDark, modifier = Modifier.size(16.dp))
                                },
                            )
                            IconButton(
                                onClick = { upsertItem(item.copy(rotationDeg = (item.rotationDeg + 15f) % 360f)) },
                                modifier = Modifier.background(LcarsLavender, CircleShape),
                            ) {
                                Text("15°", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = LcarsInkDark)
                            }
                            IconButton(
                                onClick = {
                                    addItem(item.copy(id = 0, xMeters = item.xMeters + 0.35, zMeters = item.zMeters + 0.35))
                                    statusBanner = "Duplicated ${item.label}"
                                },
                                modifier = Modifier.background(LcarsMint, CircleShape),
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate object", tint = LcarsInkDark, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { showEditSheet = true },
                                modifier = Modifier.background(LcarsPeach, CircleShape),
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit object", tint = LcarsInkDark, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { deleteItem(item) },
                                modifier = Modifier.background(LcarsCoral, CircleShape),
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete object", tint = LcarsInkDark, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // === BOTTOM ACTION BAR ===
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (sessionId != null) {
                LcarsPillButton(
                    text = "Snap 3D",
                    code = "PDF",
                    color = LcarsBlue,
                    onClick = {
                        scope.launch {
                            val bmp = Room3DMath.render3DSnapshotBitmap(
                                roomName = roomName,
                                roomL = lengthMeters,
                                roomW = widthMeters,
                                roomH = heightMeters,
                                items = items,
                                yawDeg = yawDeg,
                                pitchDeg = pitchDeg,
                                zoom = zoom,
                                unitSystem = unitSystem,
                            )
                            val path = snapshotStorage.saveAnnotatedSnapshot(
                                sourceBitmap = bmp,
                                segments = emptyList(),
                                lengthMeters = lengthMeters,
                                widthMeters = widthMeters,
                                heightMeters = heightMeters,
                                unitSystem = unitSystem,
                                annotate = false,
                                label = "3D Furniture Layout",
                            )
                            bmp.recycle()
                            repository.addSnapshotToSession(sessionId, path, "3D Furniture Layout")
                            statusBanner = "3D layout snapshot added to PDF!"
                        }
                    },
                    modifier = Modifier.weight(1f),
                    height = 52.dp,
                    testTag = "room3d_snapshot_button",
                    leadingContent = {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = LcarsInkDark, modifier = Modifier.size(18.dp))
                    },
                )
            }
            LcarsPillButton(
                text = "AI Fill",
                code = "AI",
                color = LcarsLavender,
                onClick = { showAiFurnishSheet = true },
                modifier = Modifier.weight(1f),
                height = 52.dp,
                testTag = "room3d_ai_furnish_button",
                leadingContent = {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = LcarsInkDark, modifier = Modifier.size(18.dp))
                },
            )
            LcarsPillButton(
                text = "Add Object",
                code = "REP",
                color = LcarsGold,
                onClick = { showCatalogSheet = true },
                modifier = Modifier.weight(1.2f),
                height = 52.dp,
                testTag = "room3d_add_object_button",
                leadingContent = {
                    Icon(Icons.Default.Add, contentDescription = null, tint = LcarsInkDark, modifier = Modifier.size(20.dp))
                },
            )
        }
    }

    if (showCatalogSheet) {
        FurnitureCatalogSheet(
            unitSystem = unitSystem,
            onAddTemplate = { template ->
                addItem(
                    RoomFurnitureItem(
                        sessionId = sessionId ?: 0L,
                        type = template.type,
                        label = template.label,
                        xMeters = lengthMeters / 2.0,
                        zMeters = widthMeters / 2.0,
                        widthMeters = template.widthMeters,
                        depthMeters = template.depthMeters,
                        heightMeters = template.heightMeters,
                        colorHex = template.defaultColorHex,
                    ),
                )
                statusBanner = "Added ${template.label} — drag to place"
            },
            onDismiss = { showCatalogSheet = false },
        )
    }

    if (showEditSheet && selectedItem != null) {
        EditFurnitureSheet(
            item = selectedItem,
            unitSystem = unitSystem,
            onUpdate = { updated -> upsertItem(updated) },
            onDismiss = { showEditSheet = false },
        )
    }

    if (showAiFurnishSheet) {
        LcarsAutoFurnishSheet(
            roomName = roomName,
            autoLayoutState = autoLayoutState,
            onGenerate = onGenerateAiLayout,
            onApplyLayout = ::applyAiLayout,
            onDismiss = {
                showAiFurnishSheet = false
                onResetAiLayout()
            },
        )
    }
}

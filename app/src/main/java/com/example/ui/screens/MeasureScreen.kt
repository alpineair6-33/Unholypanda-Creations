package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.MeasurementAxis
import com.example.domain.RoomCategory
import com.example.domain.UnitFormatter
import com.example.ui.components.IsometricRoomBox
import com.example.ui.components.LcarsDividerBar
import com.example.ui.components.LcarsHeaderBand
import com.example.ui.components.LcarsPillButton
import com.example.ui.components.LcarsTabPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LcarsBlue
import com.example.ui.theme.LcarsCoral
import com.example.ui.theme.LcarsGold
import com.example.ui.theme.LcarsInkDark
import com.example.ui.theme.LcarsLavender
import com.example.ui.theme.LcarsMint
import com.example.ui.theme.LcarsPanel
import com.example.ui.theme.LcarsPeach
import com.example.ui.theme.LcarsPeriwinkle
import com.example.ui.theme.LcarsTextSecondary
import com.example.ui.theme.LcarsVoid
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.viewmodel.MeasureUiState
import com.example.ui.viewmodel.MeasureViewModel
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MeasureScreen(
    viewModel: MeasureViewModel,
    onSavedAndNavigateDetail: (Long) -> Unit,
    onSavedAndOpen3D: (Long) -> Unit,
    onOpenQuick3D: (lengthM: Double, widthM: Double, heightM: Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var useManualFallback by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            useManualFallback = true
        }
    }

    var showCalibrateSheet by remember { mutableStateOf(false) }
    var showSaveSheet by remember { mutableStateOf(false) }
    var showManualSheet by remember { mutableStateOf(false) }

    // Auto-clear transient status banner
    LaunchedEffect(uiState.statusMessage) {
        if (uiState.statusMessage != null) {
            delay(2800)
            viewModel.clearStatusMessage()
        }
    }

    if (!hasCameraPermission && !useManualFallback) {
        CameraPermissionGate(
            onEnableCamera = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onUseManual = { useManualFallback = true },
            modifier = modifier,
        )
    } else {
        LiveMeasureViewfinder(
            uiState = uiState,
            cameraEnabled = hasCameraPermission,
            onRequestCamera = {
                useManualFallback = false
                permissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onSelectAxis = viewModel::selectAxis,
            onDrawSegment = viewModel::commitDrawnSegment,
            onCaptureReticle = viewModel::captureReticleAnchor,
            onCaptureSnapshot = viewModel::captureSnapshot,
            onToggleMini3D = viewModel::toggleMini3D,
            onUndo = viewModel::undoLastSegment,
            onClear = viewModel::clearSession,
            onOpenCalibrate = { showCalibrateSheet = true },
            onOpenManual = { showManualSheet = true },
            onOpenSave = { showSaveSheet = true },
            onOpen3DSpace = {
                val c = uiState.calculations
                onOpenQuick3D(c.lengthMeters, c.widthMeters, c.heightMeters)
            },
            modifier = modifier,
        )
    }

    if (showCalibrateSheet) {
        CalibrateAxisSheet(
            axis = uiState.activeAxis,
            currentMeters = uiState.currentAxisMeters,
            unitSystem = uiState.settings.unitSystem,
            onApply = viewModel::calibrateActiveAxis,
            onDismiss = { showCalibrateSheet = false },
        )
    }

    if (showManualSheet) {
        ManualDimensionsSheet(
            lengthMeters = uiState.lengthMeters,
            widthMeters = uiState.widthMeters,
            heightMeters = uiState.heightMeters,
            unitSystem = uiState.settings.unitSystem,
            onApply = viewModel::setDirectDimensions,
            onDismiss = { showManualSheet = false },
        )
    }

    if (showSaveSheet) {
        SaveSessionSheet(
            calculations = uiState.calculations,
            unitSystem = uiState.settings.unitSystem,
            snapshots = uiState.pendingSnapshots,
            onRemoveSnapshot = viewModel::removePendingSnapshot,
            onSave = { name, category, notes, open3D ->
                showSaveSheet = false
                viewModel.saveSession(name, category, notes) { newId ->
                    if (open3D) onSavedAndOpen3D(newId) else onSavedAndNavigateDetail(newId)
                }
            },
            onDismiss = { showSaveSheet = false },
        )
    }
}

@Composable
private fun CameraPermissionGate(
    onEnableCamera: () -> Unit,
    onUseManual: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_camera_permission_1798494655582)
    } else {
        null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LcarsVoid)
            .statusBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LcarsHeaderBand(
            title = "Optical Array",
            codeLabel = "CAM-01",
            accentColor = LcarsGold,
            secondaryBarColor = LcarsBlue,
        )

        Spacer(Modifier.weight(0.4f))

        Surface(
            color = LcarsPanel,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, LcarsBlue.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AsyncImage(
                    model = R.drawable.img_camera_permission_1798494655582,
                    contentDescription = "Smartphone AR grid scanning room floor",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp)),
                )

                Text(
                    text = stringResource(R.string.camera_permission_title).uppercase(),
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    letterSpacing = 1.2.sp,
                    color = LcarsPeach,
                )
                Text(
                    text = stringResource(R.string.camera_permission_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LcarsTextSecondary,
                )
                LcarsDividerBar()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("• L × W × H AR Draw", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = LcarsBlue)
                    Text("• On-Device PDF", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = LcarsGold)
                }
            }
        }

        Spacer(Modifier.weight(0.6f))

        LcarsPillButton(
            text = stringResource(R.string.enable_camera),
            code = "ENG",
            color = LcarsGold,
            onClick = onEnableCamera,
            modifier = Modifier.fillMaxWidth(),
            height = 54.dp,
            testTag = "enable_camera_button",
            leadingContent = {
                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = LcarsInkDark)
            },
        )
        LcarsPillButton(
            text = stringResource(R.string.manual_mode_cta),
            code = "MAN",
            color = LcarsLavender,
            onClick = onUseManual,
            modifier = Modifier.fillMaxWidth(),
            height = 48.dp,
            testTag = "manual_mode_button",
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LiveMeasureViewfinder(
    uiState: MeasureUiState,
    cameraEnabled: Boolean,
    onRequestCamera: () -> Unit,
    onSelectAxis: (MeasurementAxis) -> Unit,
    onDrawSegment: (Float, Float, Float, Float) -> Unit,
    onCaptureReticle: () -> Unit,
    onCaptureSnapshot: (android.graphics.Bitmap?) -> Unit,
    onToggleMini3D: () -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onOpenCalibrate: () -> Unit,
    onOpenManual: () -> Unit,
    onOpenSave: () -> Unit,
    onOpen3DSpace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }
    var showFlash by remember { mutableStateOf(false) }
    val flashAlpha by animateFloatAsState(
        targetValue = if (showFlash) 0.72f else 0f,
        animationSpec = tween(160),
        label = "shutter_flash",
    )

    LaunchedEffect(uiState.flashTrigger) {
        if (uiState.flashTrigger > 0) {
            showFlash = true
            delay(130)
            showFlash = false
        }
    }

    // Bind CameraX Preview cleanly when camera permission is granted
    DisposableEffect(cameraEnabled, lifecycleOwner) {
        var provider: ProcessCameraProvider? = null
        if (cameraEnabled) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener(
                {
                    runCatching {
                        provider = future.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        provider?.unbindAll()
                        provider?.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                        )
                    }
                },
                ContextCompat.getMainExecutor(context),
            )
        }
        onDispose {
            runCatching { provider?.unbindAll() }
        }
    }

    val activeColor = axisColor(uiState.activeAxis)
    val unitSystem = uiState.settings.unitSystem
    val calc = uiState.calculations

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LcarsVoid),
    ) {
        // Live camera feed (or dark tactical drafting grid if manual mode)
        if (cameraEnabled) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF070A12)),
            )
        }

        // Interactive AR Drawing & Reticle Canvas overlay
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(uiState.activeAxis) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            dragStart = offset
                            dragEnd = offset
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            dragEnd = change.position
                        },
                        onDragEnd = {
                            val s = dragStart
                            val e = dragEnd
                            if (s != null && e != null && size.width > 0 && size.height > 0) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onDrawSegment(
                                    s.x / size.width,
                                    s.y / size.height,
                                    e.x / size.width,
                                    e.y / size.height,
                                )
                            }
                            dragStart = null
                            dragEnd = null
                        },
                        onDragCancel = {
                            dragStart = null
                            dragEnd = null
                        },
                    )
                },
        ) {
            // Subtle drafting grid
            if (uiState.settings.showGridOverlay) {
                val gridColor = if (cameraEnabled) {
                    LcarsBlue.copy(alpha = 0.14f)
                } else {
                    LcarsBlue.copy(alpha = 0.22f)
                }
                val step = 72.dp.toPx()
                var gx = step
                while (gx < size.width) {
                    drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                    gx += step
                }
                var gy = step
                while (gy < size.height) {
                    drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                    gy += step
                }
            }

            // Center LCARS crosshair & spirit level horizon
            val cx = size.width / 2f
            val cy = size.height * 0.48f
            val reticleR = 26.dp.toPx()
            drawCircle(
                color = activeColor.copy(alpha = 0.85f),
                radius = reticleR,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx()),
            )
            drawCircle(
                color = Color.White,
                radius = 3.5.dp.toPx(),
                center = Offset(cx, cy),
            )
            val tick = 10.dp.toPx()
            drawLine(activeColor, Offset(cx - reticleR - tick, cy), Offset(cx - reticleR + 6f, cy), 3f)
            drawLine(activeColor, Offset(cx + reticleR - 6f, cy), Offset(cx + reticleR + tick, cy), 3f)
            drawLine(activeColor, Offset(cx, cy - reticleR - tick), Offset(cx, cy - reticleR + 6f), 3f)
            drawLine(activeColor, Offset(cx, cy + reticleR - 6f), Offset(cx, cy + reticleR + tick), 3f)

            // Real IMU horizon spirit-level wings
            if (uiState.settings.showLevelIndicator) {
                val rollRad = Math.toRadians(uiState.orientation.rollDeg.toDouble().coerceIn(-35.0, 35.0))
                val wingLen = 58.dp.toPx()
                val levelColor = if (uiState.orientation.isLevel) LcarsMint else LcarsGold.copy(alpha = 0.7f)
                val dx = (cos(rollRad) * wingLen).toFloat()
                val dy = (sin(rollRad) * wingLen).toFloat()
                drawLine(levelColor, Offset(cx - dx, cy - dy), Offset(cx + dx, cy + dy), strokeWidth = 2f)
            }

            val native = drawContext.canvas.nativeCanvas
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#E6000000")
            }
            val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 30f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }

            // Committed drawn segments
            uiState.drawnSegments.forEach { seg ->
                val sx = seg.startX * size.width
                val sy = seg.startY * size.height
                val ex = seg.endX * size.width
                val ey = seg.endY * size.height
                val segColor = axisColor(seg.axis)
                val pathEffect = if (seg.axis == MeasurementAxis.HEIGHT) {
                    PathEffect.dashPathEffect(floatArrayOf(18f, 12f))
                } else {
                    null
                }

                drawLine(segColor.copy(alpha = 0.35f), Offset(sx, sy), Offset(ex, ey), strokeWidth = 14f)
                drawLine(segColor, Offset(sx, sy), Offset(ex, ey), strokeWidth = 5f, pathEffect = pathEffect)
                drawCircle(Color.White, radius = 10f, center = Offset(sx, sy))
                drawCircle(segColor, radius = 7f, center = Offset(sx, sy))
                drawCircle(Color.White, radius = 10f, center = Offset(ex, ey))
                drawCircle(segColor, radius = 7f, center = Offset(ex, ey))

                val mx = (sx + ex) / 2f
                val my = (sy + ey) / 2f
                val text = "${seg.axis.shortLabel}: ${UnitFormatter.formatLinear(seg.meters, unitSystem)}"
                val tw = badgeText.measureText(text)
                val rect = android.graphics.RectF(mx - tw / 2f - 18f, my - 26f, mx + tw / 2f + 18f, my + 18f)
                native.drawRoundRect(rect, 20f, 20f, badgeBg)
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = segColor.toArgb()
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                }
                native.drawRoundRect(rect, 20f, 20f, stroke)
                native.drawText(text, mx, my + 6f, badgeText)
            }

            // Active drag preview line
            val s = dragStart
            val e = dragEnd
            if (s != null && e != null) {
                drawLine(activeColor.copy(alpha = 0.45f), s, e, strokeWidth = 14f)
                drawLine(activeColor, s, e, strokeWidth = 5f)
                drawCircle(Color.White, radius = 11f, center = s)
                drawCircle(activeColor, radius = 8f, center = e)
            }
        }

        // Camera shutter white flash overlay
        if (flashAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(flashAlpha)
                    .background(Color.White),
            )
        }

        // === TOP LCARS CHROME & AXIS SELECTOR ===
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LcarsHeaderBand(
                title = "Scanner",
                codeLabel = uiState.activeMethod.badgeLabel,
                accentColor = LcarsGold,
                secondaryBarColor = if (uiState.arCapability.isInstalled) LcarsMint else LcarsBlue,
                trailingBarColor = LcarsLavender,
                trailingContent = {
                    Surface(
                        onClick = onOpen3DSpace,
                        color = LcarsLavender,
                        shape = RoundedCornerShape(percent = 50),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_3d_from_measure_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.ViewInAr, contentDescription = "Open 3D Space", tint = LcarsInkDark, modifier = Modifier.size(18.dp))
                            Text("3D", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = LcarsInkDark)
                        }
                    }
                },
            )

            // Segmented Axis Pills (Length / Width / Height)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MeasurementAxis.entries.forEachIndexed { idx, axis ->
                    val valM = when (axis) {
                        MeasurementAxis.LENGTH -> uiState.lengthMeters
                        MeasurementAxis.WIDTH -> uiState.widthMeters
                        MeasurementAxis.HEIGHT -> uiState.heightMeters
                    }
                    LcarsTabPill(
                        label = UnitFormatter.formatLinear(valM, unitSystem),
                        code = "${axis.shortLabel}-0${idx + 1} ${axis.label.uppercase()}",
                        selected = uiState.activeAxis == axis,
                        accentColor = axisColor(axis),
                        onClick = { onSelectAxis(axis) },
                        modifier = Modifier.weight(1f),
                        testTag = "axis_pill_${axis.name.lowercase()}",
                    )
                }
            }

            // Status hint or live IMU pitch readout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = LcarsVoid.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(percent = 50),
                    border = BorderStroke(1.dp, activeColor.copy(alpha = 0.6f)),
                ) {
                    val hintText = uiState.statusMessage ?: when {
                        uiState.pendingStartAnchor != null -> "Corner 1 locked • Aim Corner 2"
                        uiState.pendingVerticalBasePitch != null -> "Base locked • Tilt up to ceiling"
                        !cameraEnabled -> "Manual grid • Drag to draw ${uiState.activeAxis.label}"
                        else -> "Drag line on view or tap MARK"
                    }
                    Text(
                        text = hintText,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = LcarsPeach,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }

                if (!cameraEnabled) {
                    Surface(
                        onClick = onRequestCamera,
                        color = LcarsGold,
                        shape = RoundedCornerShape(percent = 50),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text("ENABLE CAM", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = LcarsInkDark)
                        }
                    }
                } else {
                    Surface(
                        color = LcarsVoid.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(percent = 50),
                    ) {
                        Text(
                            text = "PIT ${String.format("%+.0f°", uiState.orientation.pitchDeg)}  AZ ${String.format("%03.0f°", uiState.orientation.azimuthDeg)}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = LcarsBlue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // Floating Mini 3D Preview Box
            AnimatedVisibility(visible = uiState.show3DMiniPreview) {
                Surface(
                    onClick = onOpen3DSpace,
                    color = LcarsVoid.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, LcarsLavender.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .size(width = 112.dp, height = 94.dp)
                        .testTag("mini_3d_preview"),
                ) {
                    Box {
                        IsometricRoomBox(
                            calculations = calc,
                            unitSystem = unitSystem,
                            compact = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp),
                        )
                        Text(
                            text = "3D VIEW",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            color = LcarsLavender,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 4.dp),
                        )
                    }
                }
            }
        }

        // === BOTTOM LCARS TELEMETRY HUD & CONTROLS ===
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Calculated Square Footage & Volume HUD Strip
            Surface(
                color = LcarsVoid.copy(alpha = 0.88f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, LcarsGold.copy(alpha = 0.75f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            "FLOOR AREA",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = LcarsBlue,
                        )
                        Text(
                            UnitFormatter.formatArea(calc.floorAreaSqM, unitSystem),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = LcarsPeach,
                            modifier = Modifier.testTag("hud_area_value"),
                        )
                    }

                    Box(
                        Modifier
                            .width(2.dp)
                            .height(30.dp)
                            .background(LcarsPeriwinkle.copy(alpha = 0.45f)),
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "SPACE VOLUME",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = LcarsGold,
                        )
                        Text(
                            UnitFormatter.formatVolume(calc.volumeCuM, unitSystem),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = LcarsPeach,
                            modifier = Modifier.testTag("hud_volume_value"),
                        )
                    }

                    Surface(
                        onClick = onOpenManual,
                        color = LcarsPanel,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp),
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Edit dimensions manually",
                                tint = LcarsPeach,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Secondary tool row: Undo, Calibrate, Clear, Toggle 3D
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onUndo,
                    modifier = Modifier
                        .background(LcarsPanel.copy(alpha = 0.9f), CircleShape)
                        .border(1.dp, LcarsBlue.copy(alpha = 0.5f), CircleShape)
                        .testTag("undo_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo last mark", tint = LcarsBlue)
                }

                IconButton(
                    onClick = onClear,
                    modifier = Modifier
                        .background(LcarsPanel.copy(alpha = 0.9f), CircleShape)
                        .border(1.dp, LcarsCoral.copy(alpha = 0.5f), CircleShape)
                        .testTag("clear_button"),
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Clear measurement session", tint = LcarsCoral)
                }

                LcarsPillButton(
                    text = "Calibrate",
                    color = LcarsPeach,
                    onClick = onOpenCalibrate,
                    modifier = Modifier.weight(1f),
                    height = 48.dp,
                    testTag = "calibrate_button",
                    leadingContent = {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = LcarsInkDark, modifier = Modifier.size(16.dp))
                    },
                )

                Surface(
                    onClick = onToggleMini3D,
                    color = if (uiState.show3DMiniPreview) LcarsLavender else LcarsPanel,
                    shape = RoundedCornerShape(percent = 50),
                    modifier = Modifier.height(48.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        Text(
                            if (uiState.show3DMiniPreview) "BOX ON" else "BOX OFF",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (uiState.show3DMiniPreview) LcarsInkDark else LcarsLavender,
                        )
                    }
                }
            }

            // Primary Capture Deck: Snapshot | MARK POINT | Save Session
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Camera Snapshot Button (shows badge count!)
                Surface(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        val bmp = if (cameraEnabled) runCatching { previewView.bitmap }.getOrNull() else null
                        onCaptureSnapshot(bmp)
                    },
                    color = LcarsBlue,
                    shape = RoundedCornerShape(percent = 50),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("capture_snapshot_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = "Capture snapshot", tint = LcarsInkDark, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (uiState.pendingSnapshots.isEmpty()) "SNAP" else "SNAP (${uiState.pendingSnapshots.size})",
                            fontFamily = SpaceGroteskFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = LcarsInkDark,
                        )
                    }
                }

                // Mark Center Reticle Point Button
                Surface(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        onCaptureReticle()
                    },
                    color = activeColor,
                    shape = RoundedCornerShape(percent = 50),
                    border = BorderStroke(2.dp, Color.White),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(58.dp)
                        .testTag("mark_point_button"),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (uiState.pendingStartAnchor != null || uiState.pendingVerticalBasePitch != null) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.AddCircleOutline
                            },
                            contentDescription = "Mark anchor point",
                            tint = LcarsInkDark,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                uiState.pendingStartAnchor != null -> "MARK PT 2"
                                uiState.pendingVerticalBasePitch != null -> "MARK TOP"
                                else -> "MARK ${uiState.activeAxis.shortLabel}"
                            },
                            fontFamily = SpaceGroteskFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 0.8.sp,
                            color = LcarsInkDark,
                        )
                    }
                }

                // Save Session Button
                Surface(
                    onClick = onOpenSave,
                    color = LcarsGold,
                    shape = RoundedCornerShape(percent = 50),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("save_session_button"),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "Save session", tint = LcarsInkDark, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "SAVE",
                            fontFamily = SpaceGroteskFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = LcarsInkDark,
                        )
                    }
                }
            }
        }
    }
}

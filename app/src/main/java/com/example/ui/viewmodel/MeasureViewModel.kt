package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SpaceMeasureApp
import com.example.data.local.AppSettings
import com.example.domain.DrawnSegment
import com.example.domain.MeasurementAxis
import com.example.domain.MeasurementMethod
import com.example.domain.PendingSnapshot
import com.example.domain.RoomCalculations
import com.example.domain.RoomCategory
import com.example.sensors.ArCapabilityState
import com.example.sensors.ArCoreHelper
import com.example.sensors.FloorAnchorPoint
import com.example.sensors.OrientationSample
import com.example.sensors.OrientationTracker
import com.example.sensors.estimateVerticalHeightMeters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MeasureUiState(
    val lengthMeters: Double = 3.6576, // 12 ft initial baseline until measured
    val widthMeters: Double = 3.048, // 10 ft initial baseline
    val heightMeters: Double = 2.4384, // 8 ft ceiling
    val hasMeasuredLength: Boolean = false,
    val hasMeasuredWidth: Boolean = false,
    val hasMeasuredHeight: Boolean = false,
    val activeAxis: MeasurementAxis = MeasurementAxis.LENGTH,
    val drawnSegments: List<DrawnSegment> = emptyList(),
    val pendingStartAnchor: FloorAnchorPoint? = null,
    val pendingVerticalBasePitch: Float? = null,
    val pendingVerticalBaseDist: Double? = null,
    val metersPerNormalizedUnit: Double = 6.2, // calibrated when user sets a known line length
    val pendingSnapshots: List<PendingSnapshot> = emptyList(),
    val arCapability: ArCapabilityState = ArCapabilityState(false, false, "Camera + IMU Mode"),
    val orientation: OrientationSample = OrientationSample(),
    val settings: AppSettings = AppSettings(),
    val show3DMiniPreview: Boolean = true,
    val isCapturingSnapshot: Boolean = false,
    val flashTrigger: Int = 0,
    val statusMessage: String? = null,
) {
    val calculations: RoomCalculations
        get() = RoomCalculations(lengthMeters, widthMeters, heightMeters)

    val activeMethod: MeasurementMethod
        get() = when {
            arCapability.isInstalled -> MeasurementMethod.AR_PLANE
            orientation.isSensorLive -> MeasurementMethod.CAMERA_IMU
            else -> MeasurementMethod.MANUAL
        }

    val currentAxisMeters: Double
        get() = when (activeAxis) {
            MeasurementAxis.LENGTH -> lengthMeters
            MeasurementAxis.WIDTH -> widthMeters
            MeasurementAxis.HEIGHT -> heightMeters
        }
}

class MeasureViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as SpaceMeasureApp).container
    private val repository = container.roomRepository
    private val snapshotStorage = container.snapshotStorage
    private val settingsRepo = container.settingsRepository
    private val orientationTracker = OrientationTracker(application)

    private val _uiState = MutableStateFlow(MeasureUiState())
    val uiState: StateFlow<MeasureUiState> = _uiState.asStateFlow()

    init {
        val capability = ArCoreHelper.checkAvailability(application)
        _uiState.update { it.copy(arCapability = capability) }

        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { settings ->
                _uiState.update { state ->
                    state.copy(
                        settings = settings,
                        heightMeters = if (!state.hasMeasuredHeight) settings.defaultCeilingMeters else state.heightMeters,
                    )
                }
            }
        }

        viewModelScope.launch {
            orientationTracker.observeOrientation().collect { sample ->
                _uiState.update { it.copy(orientation = sample) }
            }
        }
    }

    fun selectAxis(axis: MeasurementAxis) {
        _uiState.update {
            it.copy(
                activeAxis = axis,
                pendingStartAnchor = null,
                pendingVerticalBasePitch = null,
                pendingVerticalBaseDist = null,
            )
        }
    }

    fun advanceAxis() {
        val next = when (_uiState.value.activeAxis) {
            MeasurementAxis.LENGTH -> MeasurementAxis.WIDTH
            MeasurementAxis.WIDTH -> MeasurementAxis.HEIGHT
            MeasurementAxis.HEIGHT -> MeasurementAxis.LENGTH
        }
        selectAxis(next)
    }

    /**
     * Records a line segment directly drawn over the camera viewfinder in normalized 0..1 coordinates.
     */
    fun commitDrawnSegment(startX: Float, startY: Float, endX: Float, endY: Float) {
        val state = _uiState.value
        val dx = endX - startX
        val dy = endY - startY
        val normLen = kotlin.math.hypot(dx.toDouble(), dy.toDouble())
        if (normLen < 0.04) return

        // Use IMU distance scale hint if pointing downward at floor
        val imuFloorDist = state.orientation.estimateFloorDistanceMeters(state.settings.cameraHeightMeters)
        val estimatedMeters = if (imuFloorDist != null && state.activeAxis != MeasurementAxis.HEIGHT) {
            (normLen * imuFloorDist * 1.15).coerceIn(0.15, 60.0)
        } else {
            (normLen * state.metersPerNormalizedUnit).coerceIn(0.15, 60.0)
        }

        val segment = DrawnSegment(
            axis = state.activeAxis,
            startX = startX.coerceIn(0f, 1f),
            startY = startY.coerceIn(0f, 1f),
            endX = endX.coerceIn(0f, 1f),
            endY = endY.coerceIn(0f, 1f),
            meters = estimatedMeters,
        )

        val updatedSegments = state.drawnSegments.filterNot { it.axis == state.activeAxis } + segment
        _uiState.update {
            applyAxisValue(it.copy(drawnSegments = updatedSegments), state.activeAxis, estimatedMeters)
        }
    }

    /**
     * Uses the live IMU center reticle to place start/end anchors for Length, Width, or Height.
     */
    fun captureReticleAnchor() {
        val state = _uiState.value
        val sample = state.orientation
        val camH = state.settings.cameraHeightMeters

        if (state.activeAxis == MeasurementAxis.HEIGHT) {
            val basePitch = state.pendingVerticalBasePitch
            if (basePitch == null) {
                val estDist = sample.estimateFloorDistanceMeters(camH) ?: 3.0
                _uiState.update {
                    it.copy(
                        pendingVerticalBasePitch = sample.pitchDeg,
                        pendingVerticalBaseDist = estDist,
                        statusMessage = "Base locked — tilt up to ceiling & tap Mark",
                    )
                }
            } else {
                val dist = state.pendingVerticalBaseDist ?: 3.0
                val computedH = estimateVerticalHeightMeters(dist, basePitch, sample.pitchDeg)
                if (computedH != null) {
                    val seg = DrawnSegment(MeasurementAxis.HEIGHT, 0.5f, 0.72f, 0.5f, 0.24f, computedH)
                    _uiState.update {
                        applyAxisValue(
                            it.copy(
                                pendingVerticalBasePitch = null,
                                pendingVerticalBaseDist = null,
                                drawnSegments = it.drawnSegments.filterNot { s -> s.axis == MeasurementAxis.HEIGHT } + seg,
                                statusMessage = "Height locked via camera angle",
                            ),
                            MeasurementAxis.HEIGHT,
                            computedH,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            pendingVerticalBasePitch = null,
                            pendingVerticalBaseDist = null,
                            statusMessage = "Tilt upward more to calculate wall height",
                        )
                    }
                }
            }
            return
        }

        // Floor plane point-to-point raycast using azimuth + pitch
        val distToFloor = sample.estimateFloorDistanceMeters(camH)
        if (distToFloor == null) {
            _uiState.update {
                it.copy(statusMessage = "Aim slightly downward at floor, or draw line on screen")
            }
            return
        }

        val currentAnchor = FloorAnchorPoint(distToFloor, sample.azimuthDeg)
        val firstAnchor = state.pendingStartAnchor
        if (firstAnchor == null) {
            _uiState.update {
                it.copy(
                    pendingStartAnchor = currentAnchor,
                    statusMessage = "Corner 1 locked — aim at Corner 2 & tap Mark",
                )
            }
        } else {
            val distance = FloorAnchorPoint.distanceBetween(firstAnchor, currentAnchor)
                .coerceIn(0.20, 40.0)
            val seg = if (state.activeAxis == MeasurementAxis.LENGTH) {
                DrawnSegment(MeasurementAxis.LENGTH, 0.20f, 0.54f, 0.80f, 0.54f, distance)
            } else {
                DrawnSegment(MeasurementAxis.WIDTH, 0.36f, 0.68f, 0.64f, 0.38f, distance)
            }
            _uiState.update {
                applyAxisValue(
                    it.copy(
                        pendingStartAnchor = null,
                        drawnSegments = it.drawnSegments.filterNot { s -> s.axis == state.activeAxis } + seg,
                        statusMessage = "${state.activeAxis.label} captured from floor plane",
                    ),
                    state.activeAxis,
                    distance,
                )
            }
        }
    }

    /**
     * Calibrates the active axis to an exact known real-world measurement (e.g., laser reading / doorway).
     * Automatically recalibrates pixel-to-meter scale if a drawn line exists for that axis!
     */
    fun calibrateActiveAxis(meters: Double) {
        val clamped = meters.coerceIn(0.10, 120.0)
        val state = _uiState.value
        val existingSeg = state.drawnSegments.firstOrNull { it.axis == state.activeAxis }
        val newScale = if (existingSeg != null && existingSeg.normalizedLength > 0.04f) {
            (clamped / existingSeg.normalizedLength).coerceIn(0.5, 80.0)
        } else {
            state.metersPerNormalizedUnit
        }
        val updatedSegments = state.drawnSegments.map { seg ->
            if (seg.axis == state.activeAxis) seg.copy(meters = clamped) else seg
        }
        _uiState.update {
            applyAxisValue(
                it.copy(
                    metersPerNormalizedUnit = newScale,
                    drawnSegments = updatedSegments,
                    statusMessage = "${state.activeAxis.label} calibrated",
                ),
                state.activeAxis,
                clamped,
            )
        }
    }

    fun setDirectDimensions(lengthMeters: Double, widthMeters: Double, heightMeters: Double) {
        _uiState.update {
            it.copy(
                lengthMeters = lengthMeters.coerceIn(0.10, 150.0),
                widthMeters = widthMeters.coerceIn(0.10, 150.0),
                heightMeters = heightMeters.coerceIn(0.10, 40.0),
                hasMeasuredLength = true,
                hasMeasuredWidth = true,
                hasMeasuredHeight = true,
            )
        }
    }

    fun toggleMini3D() {
        _uiState.update { it.copy(show3DMiniPreview = !it.show3DMiniPreview) }
    }

    fun undoLastSegment() {
        val state = _uiState.value
        if (state.pendingStartAnchor != null || state.pendingVerticalBasePitch != null) {
            _uiState.update {
                it.copy(pendingStartAnchor = null, pendingVerticalBasePitch = null, pendingVerticalBaseDist = null)
            }
            return
        }
        if (state.drawnSegments.isEmpty()) return
        _uiState.update { it.copy(drawnSegments = it.drawnSegments.dropLast(1)) }
    }

    fun clearSession() {
        val currentSnaps = _uiState.value.pendingSnapshots
        currentSnaps.forEach { snapshotStorage.deleteFile(it.filePath) }
        _uiState.update {
            it.copy(
                drawnSegments = emptyList(),
                pendingStartAnchor = null,
                pendingVerticalBasePitch = null,
                pendingVerticalBaseDist = null,
                pendingSnapshots = emptyList(),
                hasMeasuredLength = false,
                hasMeasuredWidth = false,
                hasMeasuredHeight = false,
                activeAxis = MeasurementAxis.LENGTH,
                statusMessage = "Session cleared",
            )
        }
    }

    fun captureSnapshot(cameraBitmap: Bitmap?, labelOverride: String? = null) {
        val state = _uiState.value
        if (state.isCapturingSnapshot) return
        val label = labelOverride ?: "${state.activeAxis.label} View #${state.pendingSnapshots.size + 1}"

        _uiState.update { it.copy(isCapturingSnapshot = true) }
        viewModelScope.launch {
            runCatching {
                snapshotStorage.saveAnnotatedSnapshot(
                    sourceBitmap = cameraBitmap,
                    segments = state.drawnSegments,
                    lengthMeters = state.lengthMeters,
                    widthMeters = state.widthMeters,
                    heightMeters = state.heightMeters,
                    unitSystem = state.settings.unitSystem,
                    annotate = state.settings.annotateSnapshots,
                    label = label,
                )
            }.onSuccess { path ->
                cameraBitmap?.recycle()
                _uiState.update {
                    it.copy(
                        pendingSnapshots = it.pendingSnapshots + PendingSnapshot(path, label),
                        isCapturingSnapshot = false,
                        flashTrigger = it.flashTrigger + 1,
                        statusMessage = "Snapshot saved ($label)",
                    )
                }
            }.onFailure {
                cameraBitmap?.recycle()
                _uiState.update {
                    it.copy(isCapturingSnapshot = false, statusMessage = "Failed to capture snapshot")
                }
            }
        }
    }

    fun removePendingSnapshot(snapshot: PendingSnapshot) {
        snapshotStorage.deleteFile(snapshot.filePath)
        _uiState.update { state ->
            state.copy(pendingSnapshots = state.pendingSnapshots.filterNot { it.filePath == snapshot.filePath })
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun saveSession(
        name: String,
        category: RoomCategory,
        notes: String,
        onSaved: (Long) -> Unit,
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            val id = repository.saveNewSession(
                name = name,
                category = category.label,
                lengthMeters = state.lengthMeters,
                widthMeters = state.widthMeters,
                heightMeters = state.heightMeters,
                method = state.activeMethod,
                notes = notes,
                pendingSnapshots = state.pendingSnapshots,
            )
            // Reset pending list without deleting files (they now belong to the saved Room record!)
            _uiState.update {
                it.copy(
                    pendingSnapshots = emptyList(),
                    drawnSegments = emptyList(),
                    pendingStartAnchor = null,
                    pendingVerticalBasePitch = null,
                    statusMessage = "Saved \"$name\"",
                )
            }
            onSaved(id)
        }
    }

    private fun applyAxisValue(
        state: MeasureUiState,
        axis: MeasurementAxis,
        meters: Double,
    ): MeasureUiState {
        return when (axis) {
            MeasurementAxis.LENGTH -> state.copy(lengthMeters = meters, hasMeasuredLength = true)
            MeasurementAxis.WIDTH -> state.copy(widthMeters = meters, hasMeasuredWidth = true)
            MeasurementAxis.HEIGHT -> state.copy(heightMeters = meters, hasMeasuredHeight = true)
        }
    }
}

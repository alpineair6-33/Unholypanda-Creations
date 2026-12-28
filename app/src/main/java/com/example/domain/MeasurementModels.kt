package com.example.domain

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class UnitSystem(val displayName: String, val shortLabel: String) {
    IMPERIAL("Imperial (ft / in)", "FT"),
    METRIC("Metric (m / cm)", "M"),
}

enum class MeasurementAxis(val label: String, val shortLabel: String) {
    LENGTH("Length", "L"),
    WIDTH("Width", "W"),
    HEIGHT("Height", "H"),
}

enum class MeasurementMethod(val displayLabel: String, val badgeLabel: String) {
    AR_PLANE("ARCore Surface Plane", "AR Plane"),
    CAMERA_IMU("Camera + IMU Sensor", "Camera IMU"),
    MANUAL("Manual / Calibrated", "Manual Draw"),
}

enum class RoomCategory(val label: String) {
    LIVING_ROOM("Living Room"),
    BEDROOM("Bedroom"),
    KITCHEN("Kitchen"),
    BATHROOM("Bathroom"),
    OFFICE("Office"),
    GARAGE("Garage"),
    STORAGE("Storage"),
    WAREHOUSE("Warehouse"),
    OTHER("Other"),
}

/**
 * Normalized (0..1) measurement segment drawn directly over the camera viewfinder.
 */
data class DrawnSegment(
    val axis: MeasurementAxis,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val meters: Double,
) {
    val normalizedLength: Float
        get() = hypot((endX - startX).toDouble(), (endY - startY).toDouble()).toFloat()
}

data class PendingSnapshot(
    val filePath: String,
    val label: String,
    val capturedAtMillis: Long = System.currentTimeMillis(),
)

data class RoomCalculations(
    val lengthMeters: Double,
    val widthMeters: Double,
    val heightMeters: Double,
) {
    private val safeL = lengthMeters.coerceAtLeast(0.0)
    private val safeW = widthMeters.coerceAtLeast(0.0)
    private val safeH = heightMeters.coerceAtLeast(0.0)

    val lengthFeet: Double get() = safeL * METERS_TO_FEET
    val widthFeet: Double get() = safeW * METERS_TO_FEET
    val heightFeet: Double get() = safeH * METERS_TO_FEET

    val floorAreaSqM: Double get() = safeL * safeW
    val floorAreaSqFt: Double get() = floorAreaSqM * SQ_M_TO_SQ_FT

    val ceilingAreaSqM: Double get() = floorAreaSqM
    val ceilingAreaSqFt: Double get() = floorAreaSqFt

    val perimeterM: Double get() = 2.0 * (safeL + safeW)
    val perimeterFt: Double get() = perimeterM * METERS_TO_FEET

    val wallAreaSqM: Double get() = perimeterM * safeH
    val wallAreaSqFt: Double get() = wallAreaSqM * SQ_M_TO_SQ_FT

    val volumeCuM: Double get() = safeL * safeW * safeH
    val volumeCuFt: Double get() = volumeCuM * CU_M_TO_CU_FT
    val volumeCuYd: Double get() = volumeCuFt / 27.0
    val volumeLiters: Double get() = volumeCuM * 1000.0
    val volumeGallons: Double get() = volumeLiters * 0.264172052

    val isComplete: Boolean get() = safeL > 0.0 && safeW > 0.0 && safeH > 0.0
    val hasArea: Boolean get() = safeL > 0.0 && safeW > 0.0

    companion object {
        const val METERS_TO_FEET = 3.280839895013123
        const val FEET_TO_METERS = 0.3048
        const val SQ_M_TO_SQ_FT = 10.763910416709722
        const val CU_M_TO_CU_FT = 35.31466672148859
    }
}

object UnitFormatter {
    fun formatLinear(meters: Double, unitSystem: UnitSystem): String {
        val safe = meters.coerceAtLeast(0.0)
        return when (unitSystem) {
            UnitSystem.IMPERIAL -> {
                val totalInches = (safe * RoomCalculations.METERS_TO_FEET * 12.0).roundToInt()
                val feet = totalInches / 12
                val inches = totalInches % 12
                if (feet == 0 && inches == 0 && safe > 0.0) "< 1\"" else "${feet}' ${inches}\""
            }
            UnitSystem.METRIC -> String.format("%.2f m", safe)
        }
    }

    fun formatLinearDecimal(meters: Double, unitSystem: UnitSystem): String {
        val safe = meters.coerceAtLeast(0.0)
        return when (unitSystem) {
            UnitSystem.IMPERIAL -> String.format("%.2f ft", safe * RoomCalculations.METERS_TO_FEET)
            UnitSystem.METRIC -> String.format("%.2f m", safe)
        }
    }

    fun formatArea(sqMeters: Double, unitSystem: UnitSystem): String {
        val safe = sqMeters.coerceAtLeast(0.0)
        return when (unitSystem) {
            UnitSystem.IMPERIAL -> String.format("%.1f sq ft", safe * RoomCalculations.SQ_M_TO_SQ_FT)
            UnitSystem.METRIC -> String.format("%.2f m²", safe)
        }
    }

    fun formatVolume(cuMeters: Double, unitSystem: UnitSystem): String {
        val safe = cuMeters.coerceAtLeast(0.0)
        return when (unitSystem) {
            UnitSystem.IMPERIAL -> String.format("%.1f cu ft", safe * RoomCalculations.CU_M_TO_CU_FT)
            UnitSystem.METRIC -> String.format("%.2f m³", safe)
        }
    }

    fun formatSecondaryVolume(cuMeters: Double, unitSystem: UnitSystem): String {
        val safe = cuMeters.coerceAtLeast(0.0)
        return when (unitSystem) {
            UnitSystem.IMPERIAL -> String.format("%.2f m³", safe)
            UnitSystem.METRIC -> String.format("%.1f cu ft", safe * RoomCalculations.CU_M_TO_CU_FT)
        }
    }

    fun formatDimensionsSummary(
        lengthM: Double,
        widthM: Double,
        heightM: Double,
        unitSystem: UnitSystem,
    ): String {
        return "${formatLinear(lengthM, unitSystem)} × ${formatLinear(widthM, unitSystem)} × ${formatLinear(heightM, unitSystem)}"
    }

    fun toEditableValue(meters: Double, unitSystem: UnitSystem): Double {
        return when (unitSystem) {
            UnitSystem.IMPERIAL -> ((meters * RoomCalculations.METERS_TO_FEET) * 100.0).roundToInt() / 100.0
            UnitSystem.METRIC -> (meters * 100.0).roundToInt() / 100.0
        }
    }

    fun fromEditableValue(value: Double, unitSystem: UnitSystem): Double {
        val clamped = abs(value).coerceIn(0.05, 500.0)
        return when (unitSystem) {
            UnitSystem.IMPERIAL -> clamped * RoomCalculations.FEET_TO_METERS
            UnitSystem.METRIC -> clamped
        }
    }

    fun linearUnitSuffix(unitSystem: UnitSystem): String =
        if (unitSystem == UnitSystem.IMPERIAL) "ft" else "m"

    fun feetInchesBreakdown(meters: Double): Pair<Int, Int> {
        val totalInches = (meters.coerceAtLeast(0.0) * RoomCalculations.METERS_TO_FEET * 12.0).roundToInt()
        val feet = floor(totalInches / 12.0).toInt()
        val inches = totalInches % 12
        return feet to inches
    }
}

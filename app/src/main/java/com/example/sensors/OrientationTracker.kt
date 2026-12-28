package com.example.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class OrientationSample(
    val pitchDeg: Float = -35f,
    val rollDeg: Float = 0f,
    val azimuthDeg: Float = 0f,
    val isSensorLive: Boolean = false,
) {
    val isLevel: Boolean get() = abs(rollDeg) < 2.2f

    /**
     * Estimates horizontal distance from camera to floor point along current pitch ray.
     * Requires downward tilt (negative pitch in degrees).
     */
    fun estimateFloorDistanceMeters(cameraHeightMeters: Double): Double? {
        val downwardDeg = -pitchDeg.toDouble()
        if (downwardDeg < 6.0 || downwardDeg > 84.0) return null
        val rad = Math.toRadians(downwardDeg)
        val dist = cameraHeightMeters / tan(rad)
        return dist.takeIf { it.isFinite() && it in 0.25..25.0 }
    }
}

/**
 * 2D polar point on the floor plane captured via IMU azimuth + ground-plane raycast distance.
 */
data class FloorAnchorPoint(
    val distanceMeters: Double,
    val azimuthDeg: Float,
) {
    companion object {
        fun distanceBetween(a: FloorAnchorPoint, b: FloorAnchorPoint): Double {
            val deltaRad = Math.toRadians((b.azimuthDeg - a.azimuthDeg).toDouble())
            val dSq = a.distanceMeters * a.distanceMeters +
                b.distanceMeters * b.distanceMeters -
                2.0 * a.distanceMeters * b.distanceMeters * cos(deltaRad)
            return sqrt(dSq.coerceAtLeast(0.0)).coerceIn(0.05, 100.0)
        }
    }
}

/**
 * Computes vertical object/wall height from floor-base and ceiling-top pitch angles
 * given horizontal distance to the wall plane.
 */
fun estimateVerticalHeightMeters(
    horizontalDistanceMeters: Double,
    basePitchDeg: Float,
    topPitchDeg: Float,
): Double? {
    val a = Math.toRadians(basePitchDeg.toDouble().coerceIn(-80.0, 80.0))
    val b = Math.toRadians(topPitchDeg.toDouble().coerceIn(-80.0, 80.0))
    val h = horizontalDistanceMeters * abs(tan(b) - tan(a))
    return h.takeIf { it.isFinite() && it in 0.15..20.0 }
}

class OrientationTracker(private val context: Context) {
    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val displayManager = context.getSystemService(DisplayManager::class.java)

    fun observeOrientation(): Flow<OrientationSample> = callbackFlow {
        if (sensorManager == null) {
            trySend(OrientationSample(isSensorLive = false))
            awaitClose { }
            return@callbackFlow
        }

        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (rotationSensor == null && accelSensor == null) {
            trySend(OrientationSample(isSensorLive = false))
            awaitClose { }
            return@callbackFlow
        }

        val rotMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        val lastAccel = FloatArray(3)
        val lastMag = FloatArray(3)
        var hasAccel = false
        var hasMag = false

        var smoothPitch = -30f
        var smoothRoll = 0f
        var smoothAzimuth = 0f
        val alpha = 0.18f

        fun remapAndEmit(sourceMatrix: FloatArray) {
            val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                ?: Surface.ROTATION_0
            val (axisX, axisY) = when (rotation) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Z
            }
            SensorManager.remapCoordinateSystem(sourceMatrix, axisX, axisY, remappedMatrix)
            SensorManager.getOrientation(remappedMatrix, orientationAngles)

            val rawAzimuth = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
            val rawPitch = -Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
            val rawRoll = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()

            smoothPitch += alpha * (rawPitch - smoothPitch)
            smoothRoll += alpha * (rawRoll - smoothRoll)

            // Shortest-angle smoothing for azimuth (-180..180)
            var azDiff = rawAzimuth - smoothAzimuth
            while (azDiff > 180f) azDiff -= 360f
            while (azDiff < -180f) azDiff += 360f
            smoothAzimuth += alpha * azDiff

            trySend(
                OrientationSample(
                    pitchDeg = smoothPitch,
                    rollDeg = smoothRoll,
                    azimuthDeg = (smoothAzimuth + 360f) % 360f,
                    isSensorLive = true,
                ),
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        remapAndEmit(rotMatrix)
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, lastAccel, 0, 3)
                        hasAccel = true
                        if (rotationSensor == null) {
                            if (hasMag && SensorManager.getRotationMatrix(rotMatrix, null, lastAccel, lastMag)) {
                                remapAndEmit(rotMatrix)
                            } else {
                                val x = lastAccel[0]
                                val y = lastAccel[1]
                                val z = lastAccel[2]
                                val norm = sqrt((x * x + y * y + z * z).toDouble()).toFloat().coerceAtLeast(0.01f)
                                val pitchDeg = Math.toDegrees(
                                    kotlin.math.asin((-z / norm).coerceIn(-1f, 1f).toDouble()),
                                ).toFloat()
                                val rollDeg = Math.toDegrees(kotlin.math.atan2(x.toDouble(), y.toDouble())).toFloat()
                                smoothPitch += alpha * (pitchDeg - smoothPitch)
                                smoothRoll += alpha * (rollDeg - smoothRoll)
                                trySend(
                                    OrientationSample(
                                        pitchDeg = smoothPitch,
                                        rollDeg = smoothRoll,
                                        azimuthDeg = smoothAzimuth,
                                        isSensorLive = true,
                                    ),
                                )
                            }
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, lastMag, 0, 3)
                        hasMag = true
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            accelSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
            magSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }
}

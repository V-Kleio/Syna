package com.lgtm.core.sensors

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import com.lgtm.core.model.Heading
import com.lgtm.core.model.HeadingAccuracy
import com.lgtm.core.model.courseHeading
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference

/**
 * Compass heading from the rotation-vector sensor (plan 9.3), relative to TRUE north.
 *
 * - Rotation vector = Android's fusion of accelerometer, magnetometer and gyroscope: steadier
 *   than the magnetometer alone. The rotation matrix is remapped for the screen rotation, so the
 *   heading is where the top of the screen points, in portrait or landscape. Hold the phone flat;
 *   held upright like a camera, the azimuth becomes unstable.
 * - Magnetic → true north: adds GeomagneticField's declination at [location]'s last known fix
 *   (refreshed every 10 minutes; retried every 30 s until a fix exists, magnetic north until then).
 * - Smoothed with [AngleSmoother]; the sensor's accuracy is forwarded so M3 can show the
 *   figure-8 calibration hint for UNRELIABLE or LOW (NFR-09).
 *
 * When the phone has no rotation-vector sensor, it falls back to the GNSS course while the
 * device is moving. Course is the direction of travel, not where the phone points, so it is
 * emitted with LOW accuracy and nothing is emitted while stationary.
 */
class RotationHeadingSource(
    context: Context,
    private val location: LocationSource,
) : HeadingSource {

    private val sensors = context.getSystemService(SensorManager::class.java)
    private val displays = context.getSystemService(DisplayManager::class.java)

    override fun heading(): Flow<Heading> = callbackFlow {
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensor == null) {
            try {
                location.updates().collect { fix ->
                    fix.courseHeading()?.let { trySend(it) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Permission denied or no usable location provider: emit no heading.
            }
            awaitClose { }
            return@callbackFlow
        }

        // Written by this coroutine, read by the sensor callback on another thread.
        val declination = AtomicReference<Float?>(null)
        launch {
            while (isActive) {
                location.lastKnown()?.let { fix ->
                    declination.set(GeomagneticField(fix.lat.toFloat(), fix.lon.toFloat(), 0f, System.currentTimeMillis()).declination)
                }
                delay(if (declination.get() == null) 30_000 else 10 * 60_000)
            }
        }

        val smoother = AngleSmoother()
        var accuracy = HeadingAccuracy.UNRELIABLE
        val rotation = FloatArray(9)
        val remapped = FloatArray(9)
        val orientation = FloatArray(3)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotation, event.values)
                val (x, y) = screenAxes()
                SensorManager.remapCoordinateSystem(rotation, x, y, remapped)
                SensorManager.getOrientation(remapped, orientation)
                val magnetic = Math.toDegrees(orientation[0].toDouble()).toFloat()
                val azimuth = smoother.add(HeadingMath.trueAzimuth(magnetic, declination.get() ?: 0f))
                trySend(Heading(azimuth, accuracy))
            }

            override fun onAccuracyChanged(sensor: Sensor, status: Int) {
                accuracy = HeadingMath.accuracyOf(status)
            }
        }
        // SENSOR_DELAY_UI: about 15 readings per second, enough for a smooth arrow.
        sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose { sensors.unregisterListener(listener) }
    }.conflate()

    /** Which device axes are "right" and "up" on screen for the current rotation. */
    private fun screenAxes(): Pair<Int, Int> = when (displays.getDisplay(Display.DEFAULT_DISPLAY)?.rotation) {
        Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
        Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
        Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
        else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
    }
}

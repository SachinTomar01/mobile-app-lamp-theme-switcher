package com.obsidian.lampswitcher.motion

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

actual class PlatformMotionSensor(
    private val context: Context
) {
    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val gravitySensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val gyroSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    actual val isSupported: Boolean
        get() = gravitySensor != null || gyroSensor != null

    private var callback: ((Float, Float) -> Unit)? = null
    private var filteredTiltX: Float = 0f
    private var latestGyroZ: Float = 0f
    private var isRegistered: Boolean = false

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val cb = callback ?: return
            when (event.sensor.type) {
                Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                    val rawX = event.values[0]
                    val rawY = event.values[1]
                    val (screenX, _) = remapToDisplay(rawX, rawY)
                    // Android reports upward reaction force; negate so tilting right (+X down) yields +tiltX
                    val normalized = (-screenX / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                    val alpha = if (event.sensor.type == Sensor.TYPE_GRAVITY) 0.35f else 0.16f
                    filteredTiltX += (normalized - filteredTiltX) * alpha
                    cb(filteredTiltX, latestGyroZ)
                }
                Sensor.TYPE_GYROSCOPE -> {
                    // Counter-clockwise around +Z is positive; negate so clockwise (tilting right) yields +kick
                    latestGyroZ = (-event.values[2]).coerceIn(-6f, 6f)
                    cb(filteredTiltX, latestGyroZ)
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    actual fun start(onMotion: (tiltX: Float, gyroZ: Float) -> Unit) {
        val manager = sensorManager ?: return
        if (!isSupported) return
        callback = onMotion
        if (!isRegistered) {
            gravitySensor?.let {
                manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME)
            }
            gyroSensor?.let {
                manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME)
            }
            isRegistered = true
        }
    }

    actual fun stop() {
        callback = null
        if (isRegistered) {
            sensorManager?.unregisterListener(listener)
            isRegistered = false
        }
    }

    private fun remapToDisplay(ax: Float, ay: Float): Pair<Float, Float> {
        val rotation = currentDisplayRotation()
        return when (rotation) {
            Surface.ROTATION_90 -> -ay to ax
            Surface.ROTATION_180 -> -ax to -ay
            Surface.ROTATION_270 -> ay to -ax
            else -> ax to ay
        }
    }

    @Suppress("DEPRECATION")
    private fun currentDisplayRotation(): Int {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display?.rotation ?: Surface.ROTATION_0
            } else {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
            }
        } catch (_: Throwable) {
            Surface.ROTATION_0
        }
    }
}

@Composable
actual fun rememberPlatformMotionSensor(): PlatformMotionSensor {
    val context = LocalContext.current
    return remember(context) { PlatformMotionSensor(context) }
}

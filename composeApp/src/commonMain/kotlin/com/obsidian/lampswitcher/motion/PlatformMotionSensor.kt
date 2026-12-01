package com.obsidian.lampswitcher.motion

import androidx.compose.runtime.Composable

/**
 * Cross-platform gyroscope / fused device-motion sensor bridge.
 * Emits screen-aligned lateral gravity tilt (-1 = left edge down, +1 = right edge down)
 * and Z-axis rotational velocity (rad/s) for realistic pull-cord pendulum swing.
 * Gracefully becomes a no-op on devices/simulators without motion hardware.
 */
expect class PlatformMotionSensor {
    val isSupported: Boolean
    fun start(onMotion: (tiltX: Float, gyroZ: Float) -> Unit)
    fun stop()
}

@Composable
expect fun rememberPlatformMotionSensor(): PlatformMotionSensor

package com.obsidian.lampswitcher.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreMotion.CMMotionManager
import platform.Foundation.NSOperationQueue

@OptIn(ExperimentalForeignApi::class)
actual class PlatformMotionSensor {
    private val motionManager = CMMotionManager()

    actual val isSupported: Boolean
        get() = motionManager.deviceMotionAvailable

    actual fun start(onMotion: (tiltX: Float, gyroZ: Float) -> Unit) {
        if (!motionManager.deviceMotionAvailable) return
        motionManager.deviceMotionUpdateInterval = 1.0 / 60.0
        val queue = NSOperationQueue.mainQueue
        motionManager.startDeviceMotionUpdatesToQueue(queue) { motion, _ ->
            if (motion != null) {
                // CoreMotion gravity points downward; tilting right makes gravity.x positive
                val tiltX = motion.gravity.useContents { x.toFloat() }.coerceIn(-1f, 1f)
                val gyroZ = (-motion.rotationRate.useContents { z.toFloat() }).coerceIn(-6f, 6f)
                onMotion(tiltX, gyroZ)
            }
        }
    }

    actual fun stop() {
        if (motionManager.deviceMotionActive) {
            motionManager.stopDeviceMotionUpdates()
        }
    }
}

@Composable
actual fun rememberPlatformMotionSensor(): PlatformMotionSensor = remember { PlatformMotionSensor() }

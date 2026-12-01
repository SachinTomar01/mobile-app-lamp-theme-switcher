package com.obsidian.lampswitcher.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

actual class PlatformHaptics(
    private val context: Context,
    private val view: View
) {
    private val vibrator: Vibrator? = resolveVibrator(context)

    actual fun trigger(event: HapticEvent) {
        val vib = vibrator
        if (vib != null && vib.hasVibrator()) {
            try {
                when (event) {
                    HapticEvent.TOGGLE_SWITCH -> {
                        val timings = longArrayOf(0L, 18L, 28L, 35L)
                        val amplitudes = intArrayOf(0, 170, 0, 240)
                        vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
                    }
                    HapticEvent.BEAD_TICK -> {
                        vib.vibrate(VibrationEffect.createOneShot(8L, 105))
                    }
                    HapticEvent.SHADE_DETENT -> {
                        vib.vibrate(VibrationEffect.createOneShot(6L, 90))
                    }
                    HapticEvent.SELECTION -> {
                        vib.vibrate(VibrationEffect.createOneShot(10L, 130))
                    }
                }
                return
            } catch (_: SecurityException) {
                // Fall back to View haptic constants if VIBRATE permission is denied
            } catch (_: Throwable) {
                // Fall back safely on emulators / devices without amplitude control
            }
        }

        val constant = when (event) {
            HapticEvent.TOGGLE_SWITCH -> HapticFeedbackConstants.LONG_PRESS
            HapticEvent.BEAD_TICK -> HapticFeedbackConstants.CLOCK_TICK
            HapticEvent.SHADE_DETENT -> HapticFeedbackConstants.CLOCK_TICK
            HapticEvent.SELECTION -> HapticFeedbackConstants.CONTEXT_CLICK
        }
        view.performHapticFeedback(constant)
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}

@Composable
actual fun rememberPlatformHaptics(): PlatformHaptics {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) { PlatformHaptics(context, view) }
}

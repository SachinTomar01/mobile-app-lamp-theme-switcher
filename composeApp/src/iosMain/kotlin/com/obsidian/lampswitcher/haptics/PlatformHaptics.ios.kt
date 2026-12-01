package com.obsidian.lampswitcher.haptics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UISelectionFeedbackGenerator

actual class PlatformHaptics {
    private val heavyGenerator = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleHeavy)
    private val mediumGenerator = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium)
    private val lightGenerator = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleLight)
    private val selectionGenerator = UISelectionFeedbackGenerator()

    init {
        heavyGenerator.prepare()
        mediumGenerator.prepare()
        lightGenerator.prepare()
        selectionGenerator.prepare()
    }

    actual fun trigger(event: HapticEvent) {
        when (event) {
            HapticEvent.TOGGLE_SWITCH -> {
                heavyGenerator.impactOccurredWithIntensity(0.95)
                heavyGenerator.prepare()
            }
            HapticEvent.BEAD_TICK -> {
                lightGenerator.impactOccurredWithIntensity(0.6)
                lightGenerator.prepare()
            }
            HapticEvent.SHADE_DETENT -> {
                selectionGenerator.selectionChanged()
                selectionGenerator.prepare()
            }
            HapticEvent.SELECTION -> {
                mediumGenerator.impactOccurredWithIntensity(0.7)
                mediumGenerator.prepare()
            }
        }
    }
}

@Composable
actual fun rememberPlatformHaptics(): PlatformHaptics = remember { PlatformHaptics() }

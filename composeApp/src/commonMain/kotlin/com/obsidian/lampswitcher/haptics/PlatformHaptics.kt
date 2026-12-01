package com.obsidian.lampswitcher.haptics

import androidx.compose.runtime.Composable

enum class HapticEvent {
    TOGGLE_SWITCH,
    BEAD_TICK,
    SHADE_DETENT,
    SELECTION
}

expect class PlatformHaptics {
    fun trigger(event: HapticEvent)
}

@Composable
expect fun rememberPlatformHaptics(): PlatformHaptics

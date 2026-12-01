package com.obsidian.lampswitcher.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

enum class ThemeMode {
    LIGHT,
    OBSIDIAN_DARK
}

enum class ThemeOverride(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    AUTO("Auto")
}

enum class LampStandArchitecture(
    val badgeNumber: Int,
    val label: String,
    val specSummary: String
) {
    TOLOMEO_CANTILEVER(
        badgeNumber = 1,
        label = "Tolomeo Cantilever",
        specSummary = "01 · CNC Brushed-Aluminum Cantilever · Internal Tension Spring · Glowing Perimeter Base"
    ),
    STUDIO_MONOPOD(
        badgeNumber = 2,
        label = "Studio Monopod",
        specSummary = "02 · Sweeping Gooseneck Arch · CNC Concentric Cylinder Base · Brushed Brass Collar"
    ),
    PRECISION_GIMBAL(
        badgeNumber = 3,
        label = "Precision Gimbal",
        specSummary = "03 · Twin-Strut Parallel Arm · U-Shaped CNC Titanium Yoke · Knurled Brass Thumbscrews"
    )
}

enum class NeonPalette(
    val displayName: String,
    val hex: Long,
    val r: Int,
    val g: Int,
    val b: Int,
    val coreR: Int,
    val coreG: Int,
    val coreB: Int
) {
    CYAN(
        displayName = "Cyan",
        hex = 0xFF00E5FF,
        r = 0, g = 229, b = 255,
        coreR = 215, coreG = 252, coreB = 255
    ),
    NEON_PINK(
        displayName = "Neon Pink",
        hex = 0xFFFF2A85,
        r = 255, g = 42, b = 133,
        coreR = 255, coreG = 210, coreB = 232
    ),
    WARM_AMBER(
        displayName = "Warm Amber",
        hex = 0xFFFFB300,
        r = 255, g = 179, b = 0,
        coreR = 255, coreG = 244, coreB = 204
    ),
    EMERALD(
        displayName = "Emerald",
        hex = 0xFF00E676,
        r = 0, g = 230, b = 118,
        coreR = 212, coreG = 255, coreB = 232
    );

    fun next(): NeonPalette {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

@Stable
class LampThemeStateHolder(
    initialOverride: ThemeOverride = ThemeOverride.DARK,
    initialStand: LampStandArchitecture = LampStandArchitecture.TOLOMEO_CANTILEVER,
    initialPalette: NeonPalette = NeonPalette.CYAN
) {
    private var _themeOverride by mutableStateOf(initialOverride)
    val themeOverride: ThemeOverride
        get() = _themeOverride

    var systemPrefersDark by mutableStateOf(true)
        private set

    var activeStand by mutableStateOf(initialStand)
        private set

    var neonPalette by mutableStateOf(initialPalette)
        private set

    var hapticsEnabled by mutableStateOf(true)
        private set

    var hapticPulseToken by mutableIntStateOf(0)
        private set

    var cordPullOffset by mutableFloatStateOf(0f)
        private set

    var cordTensionRatio by mutableFloatStateOf(0f)
        private set

    val themeMode: ThemeMode
        get() = when (themeOverride) {
            ThemeOverride.LIGHT -> ThemeMode.LIGHT
            ThemeOverride.DARK -> ThemeMode.OBSIDIAN_DARK
            ThemeOverride.AUTO -> if (systemPrefersDark) ThemeMode.OBSIDIAN_DARK else ThemeMode.LIGHT
        }

    val isDarkMode: Boolean
        get() = themeMode == ThemeMode.OBSIDIAN_DARK

    val modeLabel: String
        get() {
            val autoSuffix = if (themeOverride == ThemeOverride.AUTO) " (Auto)" else ""
            return if (isDarkMode) {
                "Midnight Studio$autoSuffix · Lamp On"
            } else {
                "Morning Daylight$autoSuffix · Lamp Off"
            }
        }

    val hintText: String
        get() = if (isDarkMode) {
            "Pull centered brass cord to switch daylight · Drag dome to aim bulb angle"
        } else {
            "Pull centered brass cord to ignite neon lamp · Drag dome to aim bulb"
        }

    fun syncSystemTheme(isSystemDark: Boolean) {
        systemPrefersDark = isSystemDark
    }

    fun setThemeOverride(override: ThemeOverride) {
        _themeOverride = override
    }

    fun toggleByPullCord(): Boolean {
        _themeOverride = if (isDarkMode) ThemeOverride.LIGHT else ThemeOverride.DARK
        return isDarkMode
    }

    fun toggleAutoSensor() {
        _themeOverride = if (_themeOverride == ThemeOverride.AUTO) {
            if (isDarkMode) ThemeOverride.DARK else ThemeOverride.LIGHT
        } else {
            ThemeOverride.AUTO
        }
    }

    fun selectStand(stand: LampStandArchitecture): Boolean {
        if (stand == activeStand) return false
        activeStand = stand
        return true
    }

    fun selectNeonPalette(palette: NeonPalette) {
        neonPalette = palette
        if (!isDarkMode) {
            _themeOverride = ThemeOverride.DARK
        }
    }

    fun cycleNeonPalette() {
        neonPalette = neonPalette.next()
    }

    fun toggleHaptics(): Boolean {
        hapticsEnabled = !hapticsEnabled
        return hapticsEnabled
    }

    fun recordHapticPulse() {
        if (hapticsEnabled) {
            hapticPulseToken += 1
        }
    }

    internal fun updateCordTelemetry(pullOffset: Float, tensionRatio: Float) {
        cordPullOffset = pullOffset
        cordTensionRatio = tensionRatio
    }
}

@Composable
fun rememberLampThemeState(): LampThemeStateHolder = remember { LampThemeStateHolder() }

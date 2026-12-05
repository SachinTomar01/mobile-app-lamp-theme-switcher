package com.obsidian.lampswitcher.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.obsidian.lampswitcher.haptics.HapticEvent
import com.obsidian.lampswitcher.haptics.rememberPlatformHaptics
import com.obsidian.lampswitcher.motion.rememberPlatformMotionSensor
import com.obsidian.lampswitcher.state.LampInteractionCallbacks
import com.obsidian.lampswitcher.state.LampPhysicsEngine
import com.obsidian.lampswitcher.state.LampThemeStateHolder
import com.obsidian.lampswitcher.state.rememberLampThemeState
import com.obsidian.lampswitcher.theme.ObsidianTheme

@Composable
fun LampSwitcherScreen(
    state: LampThemeStateHolder = rememberLampThemeState(),
    activeScreen: AppScreen = AppScreen.LAMP,
    onSelectScreen: (AppScreen) -> Unit = {},
    onDarkModeChanged: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val systemDark = isSystemInDarkTheme()
    LaunchedEffect(systemDark) {
        state.syncSystemTheme(systemDark)
    }

    LaunchedEffect(state.isDarkMode) {
        onDarkModeChanged?.invoke(state.isDarkMode)
    }

    val haptics = rememberPlatformHaptics()
    val motionSensor = rememberPlatformMotionSensor()
    val engine = remember { LampPhysicsEngine(initialDarkMode = state.isDarkMode) }

    DisposableEffect(motionSensor, engine) {
        if (motionSensor.isSupported) {
            motionSensor.start { tiltX, gyroZ ->
                engine.updateDeviceMotion(tiltX, gyroZ)
            }
        }
        onDispose {
            motionSensor.stop()
        }
    }

    fun fireHaptic(event: HapticEvent, shakeStrength: Float) {
        if (!state.hapticsEnabled) return
        haptics.trigger(event)
        engine.triggerShake(shakeStrength)
        state.recordHapticPulse()
    }

    val callbacks = remember(state, engine, haptics) {
        object : LampInteractionCallbacks {
            override fun onToggleByPullCord() {
                state.toggleByPullCord()
            }

            override fun onCycleNeonPalette() {
                state.cycleNeonPalette()
            }

            override fun onToggleAutoSensor() {
                state.toggleAutoSensor()
            }

            override fun onTriggerHaptic(event: HapticEvent, shakeStrength: Float) {
                fireHaptic(event, shakeStrength)
            }
        }
    }

    ObsidianTheme(
        isDarkMode = state.isDarkMode,
        neonPalette = state.neonPalette
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            LampSwitcherCanvas(
                state = state,
                engine = engine,
                callbacks = callbacks,
                modifier = Modifier.fillMaxSize()
            )

            LampHudOverlay(
                state = state,
                activeScreen = activeScreen,
                onSelectScreen = onSelectScreen,
                onSelectStand = { stand ->
                    if (state.selectStand(stand)) {
                        engine.triggerStandSwitchImpulse()
                        fireHaptic(HapticEvent.BEAD_TICK, 1.8f)
                    }
                },
                onSelectNeonPalette = { palette ->
                    state.selectNeonPalette(palette)
                    fireHaptic(HapticEvent.SELECTION, 1.3f)
                },
                onSelectThemeOverride = { override ->
                    state.setThemeOverride(override)
                    fireHaptic(HapticEvent.SELECTION, 1.3f)
                },
                onToggleHaptics = {
                    val enabled = state.toggleHaptics()
                    if (enabled) {
                        fireHaptic(HapticEvent.BEAD_TICK, 1.6f)
                    }
                }
            )
        }
    }
}

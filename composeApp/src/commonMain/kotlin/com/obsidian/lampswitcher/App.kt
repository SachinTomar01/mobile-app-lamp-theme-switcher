package com.obsidian.lampswitcher

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.obsidian.lampswitcher.haptics.HapticEvent
import com.obsidian.lampswitcher.haptics.rememberPlatformHaptics
import com.obsidian.lampswitcher.state.rememberLampThemeState
import com.obsidian.lampswitcher.ui.AppScreen
import com.obsidian.lampswitcher.ui.GlassTriThemeScreen
import com.obsidian.lampswitcher.ui.LampSwitcherScreen
import com.obsidian.lampswitcher.ui.components.GlassSwitcherEasing

@Composable
fun App(onDarkModeChanged: ((Boolean) -> Unit)? = null) {
    val sharedThemeState = rememberLampThemeState()
    val haptics = rememberPlatformHaptics()
    var activeScreen by remember { mutableStateOf(AppScreen.LAMP) }

    fun selectScreen(next: AppScreen) {
        if (next != activeScreen) {
            if (sharedThemeState.hapticsEnabled) {
                haptics.trigger(HapticEvent.SELECTION)
            }
            activeScreen = next
        }
    }

    Crossfade(
        targetState = activeScreen,
        animationSpec = tween(durationMillis = 240, easing = GlassSwitcherEasing),
        label = "screenSwitcher"
    ) { screen ->
        when (screen) {
            AppScreen.LAMP -> LampSwitcherScreen(
                state = sharedThemeState,
                activeScreen = activeScreen,
                onSelectScreen = ::selectScreen,
                onDarkModeChanged = onDarkModeChanged
            )
            AppScreen.GLASS_PILL -> GlassTriThemeScreen(
                state = sharedThemeState,
                activeScreen = activeScreen,
                onSelectScreen = ::selectScreen,
                onEffectiveDarkChanged = onDarkModeChanged
            )
        }
    }
}

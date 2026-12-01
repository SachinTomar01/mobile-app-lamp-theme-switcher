package com.obsidian.lampswitcher

import androidx.compose.runtime.Composable
import com.obsidian.lampswitcher.ui.LampSwitcherScreen

@Composable
fun App(onDarkModeChanged: ((Boolean) -> Unit)? = null) {
    LampSwitcherScreen(onDarkModeChanged = onDarkModeChanged)
}

package com.obsidian.lampswitcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obsidian.lampswitcher.theme.ObsidianTokens
import com.obsidian.lampswitcher.ui.components.GlassSwitcherEasing

enum class AppScreen(val label: String) {
    LAMP("Lamp"),
    GLASS_PILL("Glass Pill")
}

@Composable
fun ScreenSwitcherPill(
    activeScreen: AppScreen,
    isDarkMode: Boolean,
    onSelectScreen: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val pillShape = RoundedCornerShape(999.dp)
    val bg by animateColorAsState(
        targetValue = if (isDarkMode) Color(0xCC101622) else Color(0xD9FFFCF6),
        animationSpec = tween(280, easing = GlassSwitcherEasing)
    )
    val border by animateColorAsState(
        targetValue = if (isDarkMode) Color(0x29FFFFFF) else Color(0x240F172A),
        animationSpec = tween(280, easing = GlassSwitcherEasing)
    )
    val mutedText by animateColorAsState(
        targetValue = if (isDarkMode) ObsidianTokens.Slate400 else ObsidianTokens.Slate600,
        animationSpec = tween(280, easing = GlassSwitcherEasing)
    )

    Row(
        modifier = modifier
            .clip(pillShape)
            .background(bg)
            .border(1.dp, border, pillShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppScreen.entries.forEach { screen ->
            val selected = screen == activeScreen
            val activeBg = if (selected) {
                Modifier.background(
                    brush = Brush.linearGradient(
                        listOf(ObsidianTokens.AccentBlue, ObsidianTokens.AccentBlueDeep)
                    ),
                    shape = pillShape
                )
            } else {
                Modifier
            }
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .then(activeBg)
                    .clickable { onSelectScreen(screen) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = screen.label,
                    color = if (selected) Color.White else mutedText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

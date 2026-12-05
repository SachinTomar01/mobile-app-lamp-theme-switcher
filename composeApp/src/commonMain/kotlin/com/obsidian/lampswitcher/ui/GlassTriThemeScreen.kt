package com.obsidian.lampswitcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obsidian.lampswitcher.haptics.HapticEvent
import com.obsidian.lampswitcher.haptics.rememberPlatformHaptics
import com.obsidian.lampswitcher.state.LampThemeStateHolder
import com.obsidian.lampswitcher.state.ThemeOverride
import com.obsidian.lampswitcher.ui.components.GlassSwitcherEasing
import com.obsidian.lampswitcher.ui.components.GlassTriThemeSwitcher
import com.obsidian.lampswitcher.ui.components.ThemePreference
import kotlin.math.max

@Composable
fun GlassTriThemeScreen(
    state: LampThemeStateHolder,
    activeScreen: AppScreen,
    onSelectScreen: (AppScreen) -> Unit,
    onEffectiveDarkChanged: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val realOsDark = isSystemInDarkTheme()
    var simulatedOsDark by remember { mutableStateOf<Boolean?>(null) }
    val resolvedOsDark = simulatedOsDark ?: realOsDark

    LaunchedEffect(resolvedOsDark) {
        state.syncSystemTheme(resolvedOsDark)
    }

    val selectedPreference = when (state.themeOverride) {
        ThemeOverride.LIGHT -> ThemePreference.LIGHT
        ThemeOverride.AUTO -> ThemePreference.SYSTEM
        ThemeOverride.DARK -> ThemePreference.DARK
    }

    val effectiveDark = when (selectedPreference) {
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> resolvedOsDark
        ThemePreference.DARK -> true
    }

    LaunchedEffect(effectiveDark) {
        onEffectiveDarkChanged?.invoke(effectiveDark)
    }

    val platformHaptics = rememberPlatformHaptics()

    val bgCenter by animateColorAsState(
        targetValue = if (effectiveDark) Color(0xFF13203B) else Color(0xFFBAD7FF),
        animationSpec = tween(320, easing = GlassSwitcherEasing),
        label = "bgCenter"
    )
    val bgEdge by animateColorAsState(
        targetValue = if (effectiveDark) Color(0xFF0A1120) else Color(0xFF9EC4FF),
        animationSpec = tween(320, easing = GlassSwitcherEasing),
        label = "bgEdge"
    )
    val inkPrimary by animateColorAsState(
        targetValue = if (effectiveDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
        animationSpec = tween(320, easing = GlassSwitcherEasing),
        label = "inkPrimary"
    )
    val inkSub by animateColorAsState(
        targetValue = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF334155),
        animationSpec = tween(320, easing = GlassSwitcherEasing),
        label = "inkSub"
    )
    val cardFill by animateColorAsState(
        targetValue = if (effectiveDark) Color(0xFF0B1221).copy(alpha = 0.62f) else Color(0xFFF8FAFC).copy(alpha = 0.52f),
        animationSpec = tween(320, easing = GlassSwitcherEasing),
        label = "cardFill"
    )
    val cardBorder by animateColorAsState(
        targetValue = if (effectiveDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.72f),
        animationSpec = tween(320, easing = GlassSwitcherEasing),
        label = "cardBorder"
    )

    fun updatePreference(pref: ThemePreference) {
        state.setThemeOverride(
            when (pref) {
                ThemePreference.LIGHT -> ThemeOverride.LIGHT
                ThemePreference.SYSTEM -> ThemeOverride.AUTO
                ThemePreference.DARK -> ThemeOverride.DARK
            }
        )
    }

    val statusText = when (selectedPreference) {
        ThemePreference.SYSTEM -> "System Theme · ${if (effectiveDark) "Dark" else "Light"}"
        ThemePreference.DARK -> "Dark Mode"
        ThemePreference.LIGHT -> "Light Mode"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val radius = max(size.width, size.height) * 0.85f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(bgCenter, bgEdge),
                        center = Offset(size.width * 0.5f, size.height * 0.35f),
                        radius = radius.coerceAtLeast(1f)
                    )
                )
            }
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Top Header Row with Screen Switcher Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(cardFill)
                    .border(1.dp, cardBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (effectiveDark) Color(0xFFEEF4FF) else Color(0xFFFFC107))
                )
                Text(
                    text = "3-Stop Glass Switcher",
                    color = inkPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            ScreenSwitcherPill(
                activeScreen = activeScreen,
                isDarkMode = effectiveDark,
                onSelectScreen = onSelectScreen
            )
        }

        // Centered Enterprise Showcase Content
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Appearance",
                    color = inkPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                )
                Text(
                    text = "Tap any stop or scrub horizontally · Critically damped 280ms motion",
                    color = inkSub,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center
                )
            }

            // Hero 3-Stop Frosted Glass Pill (proportional 390:124 ratio)
            GlassTriThemeSwitcher(
                selectedPreference = selectedPreference,
                onPreferenceChange = ::updatePreference,
                pillWidth = 312.dp,
                pillHeight = 100.dp,
                systemDarkOverride = resolvedOsDark
            )

            // Status Readout & Simulate OS Toggle (matching prototype)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = statusText,
                    color = inkSub,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )

                val osPillShape = RoundedCornerShape(999.dp)
                Box(
                    modifier = Modifier
                        .clip(osPillShape)
                        .background(Color.White.copy(alpha = if (effectiveDark) 0.10f else 0.24f))
                        .border(1.dp, cardBorder, osPillShape)
                        .clickable {
                            platformHaptics.trigger(HapticEvent.SELECTION)
                            simulatedOsDark = !resolvedOsDark
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Simulate OS: ${if (resolvedOsDark) "Dark" else "Light"}",
                        color = inkPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Compact Header Integration Preview Card (156dp × 50dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardFill)
                    .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Compact Header Variant",
                        color = inkPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "156dp × 50dp · Synced live",
                        color = inkSub,
                        fontSize = 11.5.sp
                    )
                }

                GlassTriThemeSwitcher(
                    selectedPreference = selectedPreference,
                    onPreferenceChange = ::updatePreference,
                    pillWidth = 156.dp,
                    pillHeight = 50.dp,
                    systemDarkOverride = resolvedOsDark
                )
            }
        }
    }
}

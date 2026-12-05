package com.obsidian.lampswitcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obsidian.lampswitcher.state.LampStandArchitecture
import com.obsidian.lampswitcher.state.LampThemeStateHolder
import com.obsidian.lampswitcher.state.NeonPalette
import com.obsidian.lampswitcher.state.ThemeOverride
import com.obsidian.lampswitcher.theme.LocalObsidianColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LampHudOverlay(
    state: LampThemeStateHolder,
    activeScreen: AppScreen,
    onSelectScreen: (AppScreen) -> Unit,
    onSelectStand: (LampStandArchitecture) -> Unit,
    onSelectNeonPalette: (NeonPalette) -> Unit,
    onSelectThemeOverride: (ThemeOverride) -> Unit,
    onToggleHaptics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalObsidianColors.current
    val pillShape = RoundedCornerShape(999.dp)

    val glassSurface by animateColorAsState(colors.surfaceGlass, tween(350))
    val glassStrong by animateColorAsState(colors.surfaceGlassStrong, tween(350))
    val glassBorder by animateColorAsState(colors.surfaceBorder, tween(350))
    val primaryText by animateColorAsState(colors.onSurfacePrimary, tween(350))
    val mutedText by animateColorAsState(colors.onSurfaceMuted, tween(350))
    val statusDotColor by animateColorAsState(colors.statusDotColor, tween(350))

    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // TOP HUD: Status + Screen Switcher + Controls + Centered 3-Stand Selector
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Status Pill
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(glassSurface)
                        .border(1.dp, glassBorder, pillShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .shadow(6.dp, CircleShape, ambientColor = statusDotColor, spotColor = statusDotColor)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    Text(
                        text = state.modeLabel,
                        color = primaryText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                ScreenSwitcherPill(
                    activeScreen = activeScreen,
                    isDarkMode = state.isDarkMode,
                    onSelectScreen = onSelectScreen
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Controls Cluster
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Neon Color Swatches
                    val swatchAlpha by animateFloatAsState(if (state.isDarkMode) 1f else 0.48f, tween(350))
                    Row(
                        modifier = Modifier
                            .alpha(swatchAlpha)
                            .clip(pillShape)
                            .background(glassSurface)
                            .border(1.dp, glassBorder, pillShape)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeonPalette.entries.forEach { palette ->
                            val selected = palette == state.neonPalette
                            val dotScale by animateFloatAsState(if (selected) 1.2f else 1f, tween(200))
                            Box(
                                modifier = Modifier
                                    .size(15.dp)
                                    .scale(dotScale)
                                    .clip(CircleShape)
                                    .background(Color(palette.hex))
                                    .border(
                                        width = if (selected) 2.dp else 0.dp,
                                        color = if (selected) colors.swatchActiveBorder else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onSelectNeonPalette(palette) }
                            )
                        }
                    }

                    // Light / Dark / Auto Segmented Control
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(glassSurface)
                            .border(1.dp, glassBorder, pillShape)
                            .padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ThemeOverride.entries.forEach { mode ->
                            val active = state.themeOverride == mode
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(if (active) colors.activeAccentStart else Color.Transparent)
                                    .clickable { onSelectThemeOverride(mode) }
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (active) Color.White else mutedText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Haptics Toggle Button with Pulsing Ring
                    HapticTogglePill(
                        enabled = state.hapticsEnabled,
                        pulseToken = state.hapticPulseToken,
                        surfaceColor = glassSurface,
                        borderColor = glassBorder,
                        textColor = primaryText,
                        activeGreen = colors.hapticActiveGreen,
                        inactiveSlate = colors.hapticInactiveSlate,
                        onClick = onToggleHaptics
                    )
                }
            }

            // Centered 3 Flagship Stand Architectures Selector
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .clip(pillShape)
                    .background(glassStrong)
                    .border(1.dp, colors.surfaceBorderStrong, pillShape)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LampStandArchitecture.entries.forEach { stand ->
                    val active = state.activeStand == stand
                    val bgModifier = if (active) {
                        Modifier.background(
                            brush = Brush.linearGradient(
                                listOf(colors.activeAccentStart, colors.activeAccentEnd)
                            ),
                            shape = pillShape
                        )
                    } else {
                        Modifier
                    }

                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .then(bgModifier)
                            .clickable { onSelectStand(stand) }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) Color(0x3DFFFFFF)
                                    else if (state.isDarkMode) Color(0x1FFFFFFF)
                                    else Color(0x140F172A)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stand.badgeNumber.toString(),
                                color = if (active) Color.White else mutedText,
                                fontSize = 9.sp,
                                lineHeight = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = stand.label,
                            color = if (active) Color.White else mutedText,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // BOTTOM BAR: Stand Architecture Spec Badge + Interaction Hint Pill
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(colors.specBadgeBackground)
                    .border(1.dp, colors.specBadgeBorder, pillShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = state.activeStand.specSummary.uppercase(),
                    color = colors.specBadgeText,
                    fontSize = 9.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(glassSurface)
                    .border(1.dp, glassBorder, pillShape)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = state.hintText,
                    color = colors.onSurfaceSecondary,
                    fontSize = 10.5.sp,
                    lineHeight = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HapticTogglePill(
    enabled: Boolean,
    pulseToken: Int,
    surfaceColor: Color,
    borderColor: Color,
    textColor: Color,
    activeGreen: Color,
    inactiveSlate: Color,
    onClick: () -> Unit
) {
    val pillShape = RoundedCornerShape(999.dp)
    val pulseProgress = remember { Animatable(0f) }

    LaunchedEffect(pulseToken) {
        if (pulseToken > 0 && enabled) {
            pulseProgress.snapTo(0f)
            pulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
            )
        }
    }

    Row(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.55f)
            .clip(pillShape)
            .background(surfaceColor)
            .border(1.dp, borderColor, pillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (enabled && pulseProgress.value > 0f && pulseProgress.value < 1f) {
                val ringScale = 1f + pulseProgress.value * 1.15f
                val ringAlpha = (1f - pulseProgress.value) * 0.75f
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .scale(ringScale)
                        .clip(CircleShape)
                        .background(activeGreen.copy(alpha = ringAlpha))
                )
            }
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (enabled) activeGreen else inactiveSlate)
            )
        }
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = if (enabled) "Haptics On" else "Haptics Off",
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

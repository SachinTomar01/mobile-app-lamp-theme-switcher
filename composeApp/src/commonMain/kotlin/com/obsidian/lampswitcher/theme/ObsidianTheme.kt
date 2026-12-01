package com.obsidian.lampswitcher.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.obsidian.lampswitcher.state.NeonPalette

@Immutable
data class ObsidianColorPalette(
    val isDark: Boolean,
    val background: Color,
    val surfaceGlass: Color,
    val surfaceGlassStrong: Color,
    val surfaceBorder: Color,
    val surfaceBorderStrong: Color,
    val onSurfacePrimary: Color,
    val onSurfaceSecondary: Color,
    val onSurfaceMuted: Color,
    val activeAccentStart: Color,
    val activeAccentEnd: Color,
    val specBadgeBackground: Color,
    val specBadgeBorder: Color,
    val specBadgeText: Color,
    val statusDotColor: Color,
    val swatchActiveBorder: Color,
    val hapticActiveGreen: Color,
    val hapticInactiveSlate: Color
)

object ObsidianTokens {
    // Wall & Backdrop RGB endpoints (exact prototype values)
    val LightWallTop = Triple(197f, 214f, 232f)       // #C5D6E8
    val LightWallMid = Triple(229f, 220f, 208f)       // #E5DCD0
    val LightWallHorizon = Triple(245f, 225f, 200f)   // #F5E1C8

    val DarkWallTop = Triple(18f, 24f, 36f)           // #121824
    val DarkWallMid = Triple(14f, 18f, 27f)           // #0E121B
    val DarkWallHorizon = Triple(11f, 14f, 20f)       // #0B0E14

    // Desk Plane RGB endpoints
    val LightDeskTop = Triple(224f, 214f, 200f)       // #E0D6C8
    val LightDeskBottom = Triple(198f, 186f, 170f)    // #C6BAAA
    val DarkDeskTop = Triple(16f, 20f, 29f)           // #10141D
    val DarkDeskBottom = Triple(10f, 13f, 19f)        // #0A0D13

    // Champagne Brass Stops
    val BrassSpecHighlight = Color(0xFFFFF6D6)
    val BrassWarmLight = Color(0xFFFFF3C4)
    val BrassCrownLight = Color(0xFFFFF0B8)
    val BrassChainBright = Color(0xFFE6C252)
    val BrassMid = Color(0xFFD4AF37)
    val BrassChainDay = Color(0xFFA1791B)
    val BrassDark = Color(0xFF8A6D1B)
    val BrassDeep = Color(0xFF7C5E10)
    val BrassGroove = Color(0xFF5C4308)

    // Architectural Metals (Anodized Dark & Brushed Silver)
    val Slate50 = Color(0xFFF8FAFC)
    val Slate100 = Color(0xFFF1F5F9)
    val Slate200 = Color(0xFFE2E8F0)
    val Slate300 = Color(0xFFCBD5E1)
    val Slate400 = Color(0xFF94A3B8)
    val Slate500 = Color(0xFF64748B)
    val Slate600 = Color(0xFF475569)
    val Slate700 = Color(0xFF334155)
    val Slate800 = Color(0xFF1E293B)
    val Slate900 = Color(0xFF0F172A)

    val ObsidianSurface900 = Color(0xFF0B0E14)
    val ObsidianMetalDeep = Color(0xFF0C1018)
    val ObsidianMetalDark = Color(0xFF0D1118)
    val ObsidianMetalBase = Color(0xFF0E131B)
    val ObsidianMetalVoid = Color(0xFF0F141E)
    val ObsidianMetalShaft = Color(0xFF121722)
    val ObsidianMetalLower = Color(0xFF141924)
    val ObsidianDomeMid = Color(0xFF151B26)
    val ObsidianMetalPanel = Color(0xFF161C28)
    val ObsidianBaseMid = Color(0xFF171D29)
    val ObsidianDeckDark = Color(0xFF18202E)
    val ObsidianCableMonopod = Color(0xFF19202D)
    val ObsidianCableTolomeo = Color(0xFF1B2230)
    val ObsidianCableGimbal = Color(0xFF1E2533)
    val ObsidianCollarTop = Color(0xFF242D3F)
    val ObsidianDomeTop = Color(0xFF242D3E)
    val ObsidianCylinderTop = Color(0xFF242E40)
    val ObsidianArmMid = Color(0xFF263042)
    val ObsidianPlinthMid = Color(0xFF2B3548)
    val ObsidianTitaniumArch = Color(0xFF2E3A4E)

    // Accent & Semantic
    val AccentBlue = Color(0xFF2563EB)
    val AccentBlueDeep = Color(0xFF1D4ED8)
    val DaylightAmberDot = Color(0xFFF59E0B)
    val HapticGreen = Color(0xFF10B981)
    val SpecTextDark = Color(0xFF93C5FD)

    fun paletteFor(isDark: Boolean, neonPalette: NeonPalette): ObsidianColorPalette {
        val neonColor = Color(neonPalette.hex)
        return if (isDark) {
            ObsidianColorPalette(
                isDark = true,
                background = ObsidianSurface900,
                surfaceGlass = Color(0xC2101622),
                surfaceGlassStrong = Color(0xD60D121C),
                surfaceBorder = Color(0x24FFFFFF),
                surfaceBorderStrong = Color(0x29FFFFFF),
                onSurfacePrimary = Slate100,
                onSurfaceSecondary = Slate300,
                onSurfaceMuted = Slate400,
                activeAccentStart = AccentBlue,
                activeAccentEnd = AccentBlueDeep,
                specBadgeBackground = Color(0x2E2563EB),
                specBadgeBorder = Color(0x593B82F6),
                specBadgeText = SpecTextDark,
                statusDotColor = neonColor,
                swatchActiveBorder = Color.White,
                hapticActiveGreen = HapticGreen,
                hapticInactiveSlate = Slate500
            )
        } else {
            ObsidianColorPalette(
                isDark = false,
                background = Color(0xFFC5D6E8),
                surfaceGlass = Color(0xD9FFFCF6),
                surfaceGlassStrong = Color(0xE6FFFCF6),
                surfaceBorder = Color(0x1F0F172A),
                surfaceBorderStrong = Color(0x240F172A),
                onSurfacePrimary = Slate900,
                onSurfaceSecondary = Slate800,
                onSurfaceMuted = Slate600,
                activeAccentStart = AccentBlue,
                activeAccentEnd = AccentBlueDeep,
                specBadgeBackground = Color(0x1F2563EB),
                specBadgeBorder = Color(0x472563EB),
                specBadgeText = AccentBlueDeep,
                statusDotColor = DaylightAmberDot,
                swatchActiveBorder = Slate900,
                hapticActiveGreen = HapticGreen,
                hapticInactiveSlate = Slate500
            )
        }
    }
}

val LocalObsidianColors = staticCompositionLocalOf {
    ObsidianTokens.paletteFor(isDark = true, neonPalette = NeonPalette.CYAN)
}

@Composable
fun ObsidianTheme(
    isDarkMode: Boolean,
    neonPalette: NeonPalette,
    content: @Composable () -> Unit
) {
    val palette = ObsidianTokens.paletteFor(isDarkMode, neonPalette)
    val neonColor = Color(neonPalette.hex)

    val materialScheme = if (isDarkMode) {
        darkColorScheme(
            primary = ObsidianTokens.AccentBlue,
            secondary = neonColor,
            background = ObsidianTokens.ObsidianSurface900,
            surface = Color(0xFF111622),
            onPrimary = Color.White,
            onBackground = ObsidianTokens.Slate50,
            onSurface = ObsidianTokens.Slate100
        )
    } else {
        lightColorScheme(
            primary = ObsidianTokens.AccentBlue,
            secondary = ObsidianTokens.DaylightAmberDot,
            background = Color(0xFFC5D6E8),
            surface = Color(0xFFFFFCF6),
            onPrimary = Color.White,
            onBackground = ObsidianTokens.Slate900,
            onSurface = ObsidianTokens.Slate900
        )
    }

    CompositionLocalProvider(LocalObsidianColors provides palette) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = Typography(),
            content = content
        )
    }
}

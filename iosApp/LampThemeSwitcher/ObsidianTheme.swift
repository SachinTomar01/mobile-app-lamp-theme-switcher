import SwiftUI

enum NeonPalette: Int, CaseIterable, Identifiable {
    case cyan = 0
    case neonPink = 1
    case warmAmber = 2
    case emerald = 3

    var id: Int { rawValue }

    var displayName: String {
        switch self {
        case .cyan: return "Cyan"
        case .neonPink: return "Neon Pink"
        case .warmAmber: return "Warm Amber"
        case .emerald: return "Emerald"
        }
    }

    var rgb: (r: Double, g: Double, b: Double) {
        switch self {
        case .cyan: return (0, 229, 255)
        case .neonPink: return (255, 42, 133)
        case .warmAmber: return (255, 179, 0)
        case .emerald: return (0, 230, 118)
        }
    }

    var coreRgb: (r: Double, g: Double, b: Double) {
        switch self {
        case .cyan: return (215, 252, 255)
        case .neonPink: return (255, 210, 232)
        case .warmAmber: return (255, 244, 204)
        case .emerald: return (212, 255, 232)
        }
    }

    var color: Color {
        let c = rgb
        return Color(red: c.r / 255.0, green: c.g / 255.0, blue: c.b / 255.0)
    }

    func next() -> NeonPalette {
        let all = Self.allCases
        return all[(rawValue + 1) % all.count]
    }
}

struct ObsidianColorPalette {
    let isDark: Bool
    let background: Color
    let surfaceGlass: Color
    let surfaceGlassStrong: Color
    let surfaceBorder: Color
    let surfaceBorderStrong: Color
    let onSurfacePrimary: Color
    let onSurfaceSecondary: Color
    let onSurfaceMuted: Color
    let activeAccentStart: Color
    let activeAccentEnd: Color
    let specBadgeBackground: Color
    let specBadgeBorder: Color
    let specBadgeText: Color
    let statusDotColor: Color
    let swatchActiveBorder: Color
    let hapticActiveGreen: Color
    let hapticInactiveSlate: Color
}

enum ObsidianTokens {
    // Wall & Backdrop RGB endpoints (0..255)
    static let lightWallTop: (Double, Double, Double) = (197, 214, 232)      // #C5D6E8
    static let lightWallMid: (Double, Double, Double) = (229, 220, 208)      // #E5DCD0
    static let lightWallHorizon: (Double, Double, Double) = (245, 225, 200)  // #F5E1C8

    static let darkWallTop: (Double, Double, Double) = (18, 24, 36)          // #121824
    static let darkWallMid: (Double, Double, Double) = (14, 18, 27)          // #0E121B
    static let darkWallHorizon: (Double, Double, Double) = (11, 14, 20)      // #0B0E14

    // Desk Plane RGB endpoints (0..255)
    static let lightDeskTop: (Double, Double, Double) = (224, 214, 200)      // #E0D6C8
    static let lightDeskBottom: (Double, Double, Double) = (198, 186, 170)   // #C6BAAA
    static let darkDeskTop: (Double, Double, Double) = (16, 20, 29)          // #10141D
    static let darkDeskBottom: (Double, Double, Double) = (10, 13, 19)       // #0A0D13

    // Champagne Brass Stops
    static let brassSpecHighlight = Color(hex: 0xFFF6D6)
    static let brassWarmLight = Color(hex: 0xFFF3C4)
    static let brassCrownLight = Color(hex: 0xFFF0B8)
    static let brassChainBright = Color(hex: 0xE6C252)
    static let brassMid = Color(hex: 0xD4AF37)
    static let brassChainDay = Color(hex: 0xA1791B)
    static let brassDark = Color(hex: 0x8A6D1B)
    static let brassDeep = Color(hex: 0x7C5E10)
    static let brassGroove = Color(hex: 0x5C4308)

    // Architectural Metals
    static let slate50 = Color(hex: 0xF8FAFC)
    static let slate100 = Color(hex: 0xF1F5F9)
    static let slate200 = Color(hex: 0xE2E8F0)
    static let slate300 = Color(hex: 0xCBD5E1)
    static let slate400 = Color(hex: 0x94A3B8)
    static let slate500 = Color(hex: 0x64748B)
    static let slate600 = Color(hex: 0x475569)
    static let slate700 = Color(hex: 0x334155)
    static let slate800 = Color(hex: 0x1E293B)
    static let slate900 = Color(hex: 0x0F172A)

    static let obsidianSurface900 = Color(hex: 0x0B0E14)
    static let obsidianMetalDeep = Color(hex: 0x0C1018)
    static let obsidianMetalDark = Color(hex: 0x0D1118)
    static let obsidianMetalBase = Color(hex: 0x0E131B)
    static let obsidianMetalVoid = Color(hex: 0x0F141E)
    static let obsidianMetalShaft = Color(hex: 0x121722)
    static let obsidianMetalLower = Color(hex: 0x141924)
    static let obsidianDomeMid = Color(hex: 0x151B26)
    static let obsidianMetalPanel = Color(hex: 0x161C28)
    static let obsidianBaseMid = Color(hex: 0x171D29)
    static let obsidianDeckDark = Color(hex: 0x18202E)
    static let obsidianCableMonopod = Color(hex: 0x19202D)
    static let obsidianCableTolomeo = Color(hex: 0x1B2230)
    static let obsidianCableGimbal = Color(hex: 0x1E2533)
    static let obsidianCollarTop = Color(hex: 0x242D3F)
    static let obsidianDomeTop = Color(hex: 0x242D3E)
    static let obsidianCylinderTop = Color(hex: 0x242E40)
    static let obsidianArmMid = Color(hex: 0x263042)
    static let obsidianPlinthMid = Color(hex: 0x2B3548)
    static let obsidianTitaniumArch = Color(hex: 0x2E3A4E)

    // Semantic Accents
    static let accentBlue = Color(hex: 0x2563EB)
    static let accentBlueDeep = Color(hex: 0x1D4ED8)
    static let daylightAmberDot = Color(hex: 0xF59E0B)
    static let hapticGreen = Color(hex: 0x10B981)
    static let specTextDark = Color(hex: 0x93C5FD)

    static func palette(isDark: Bool, neonPalette: NeonPalette) -> ObsidianColorPalette {
        if isDark {
            return ObsidianColorPalette(
                isDark: true,
                background: obsidianSurface900,
                surfaceGlass: Color(red: 16/255, green: 22/255, blue: 34/255, opacity: 0.76),
                surfaceGlassStrong: Color(red: 13/255, green: 18/255, blue: 28/255, opacity: 0.84),
                surfaceBorder: Color.white.opacity(0.14),
                surfaceBorderStrong: Color.white.opacity(0.16),
                onSurfacePrimary: slate100,
                onSurfaceSecondary: slate300,
                onSurfaceMuted: slate400,
                activeAccentStart: accentBlue,
                activeAccentEnd: accentBlueDeep,
                specBadgeBackground: Color(red: 37/255, green: 99/255, blue: 235/255, opacity: 0.18),
                specBadgeBorder: Color(red: 59/255, green: 130/255, blue: 246/255, opacity: 0.35),
                specBadgeText: specTextDark,
                statusDotColor: neonPalette.color,
                swatchActiveBorder: .white,
                hapticActiveGreen: hapticGreen,
                hapticInactiveSlate: slate500
            )
        } else {
            return ObsidianColorPalette(
                isDark: false,
                background: Color(hex: 0xC5D6E8),
                surfaceGlass: Color(red: 255/255, green: 252/255, blue: 246/255, opacity: 0.85),
                surfaceGlassStrong: Color(red: 255/255, green: 252/255, blue: 246/255, opacity: 0.90),
                surfaceBorder: Color(red: 15/255, green: 23/255, blue: 42/255, opacity: 0.12),
                surfaceBorderStrong: Color(red: 15/255, green: 23/255, blue: 42/255, opacity: 0.14),
                onSurfacePrimary: slate900,
                onSurfaceSecondary: slate800,
                onSurfaceMuted: slate600,
                activeAccentStart: accentBlue,
                activeAccentEnd: accentBlueDeep,
                specBadgeBackground: Color(red: 37/255, green: 99/255, blue: 235/255, opacity: 0.12),
                specBadgeBorder: Color(red: 37/255, green: 99/255, blue: 235/255, opacity: 0.28),
                specBadgeText: accentBlueDeep,
                statusDotColor: daylightAmberDot,
                swatchActiveBorder: slate900,
                hapticActiveGreen: hapticGreen,
                hapticInactiveSlate: slate500
            )
        }
    }
}

private struct ObsidianColorsKey: EnvironmentKey {
    static let defaultValue: ObsidianColorPalette = ObsidianTokens.palette(isDark: true, neonPalette: .cyan)
}

extension EnvironmentValues {
    var obsidianColors: ObsidianColorPalette {
        get { self[ObsidianColorsKey.self] }
        set { self[ObsidianColorsKey.self] = newValue }
    }
}

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(red: r, green: g, blue: b, opacity: alpha)
    }

    static func rgba(_ r: Double, _ g: Double, _ b: Double, _ alpha: Double) -> Color {
        Color(
            red: min(max(r / 255.0, 0), 1),
            green: min(max(g / 255.0, 0), 1),
            blue: min(max(b / 255.0, 0), 1),
            opacity: min(max(alpha, 0), 1)
        )
    }

    static func lerpRgb(
        _ light: (Double, Double, Double),
        _ dark: (Double, Double, Double),
        t: Double
    ) -> Color {
        let r = light.0 + (dark.0 - light.0) * t
        let g = light.1 + (dark.1 - light.1) * t
        let b = light.2 + (dark.2 - light.2) * t
        return Color(red: r / 255.0, green: g / 255.0, blue: b / 255.0)
    }
}

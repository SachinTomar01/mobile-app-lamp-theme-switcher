import Observation
import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

enum ThemeMode: Equatable {
    case light
    case obsidianDark
}

enum ThemeOverride: String, CaseIterable, Identifiable {
    case light = "Light"
    case dark = "Dark"
    case auto = "Auto"

    var id: String { rawValue }
}

enum LampStandArchitecture: Int, CaseIterable, Identifiable {
    case tolomeoCantilever = 1
    case studioMonopod = 2
    case precisionGimbal = 3

    var id: Int { rawValue }

    var badgeNumber: Int { rawValue }

    var label: String {
        switch self {
        case .tolomeoCantilever: return "Tolomeo Cantilever"
        case .studioMonopod: return "Studio Monopod"
        case .precisionGimbal: return "Precision Gimbal"
        }
    }

    var specSummary: String {
        switch self {
        case .tolomeoCantilever:
            return "01 · CNC Brushed-Aluminum Cantilever · Internal Tension Spring · Glowing Perimeter Base"
        case .studioMonopod:
            return "02 · Sweeping Gooseneck Arch · CNC Concentric Cylinder Base · Brushed Brass Collar"
        case .precisionGimbal:
            return "03 · Twin-Strut Parallel Arm · U-Shaped CNC Titanium Yoke · Knurled Brass Thumbscrews"
        }
    }
}

enum HapticEvent {
    case toggleSwitch
    case beadTick
    case shadeDetent
    case selection
}

@MainActor
final class PlatformHapticEngine {
    #if canImport(UIKit)
    private let heavyGenerator = UIImpactFeedbackGenerator(style: .heavy)
    private let mediumGenerator = UIImpactFeedbackGenerator(style: .medium)
    private let lightGenerator = UIImpactFeedbackGenerator(style: .light)
    private let selectionGenerator = UISelectionFeedbackGenerator()
    #endif

    init() {
        #if canImport(UIKit)
        heavyGenerator.prepare()
        mediumGenerator.prepare()
        lightGenerator.prepare()
        selectionGenerator.prepare()
        #endif
    }

    func trigger(_ event: HapticEvent) {
        #if canImport(UIKit)
        switch event {
        case .toggleSwitch:
            heavyGenerator.impactOccurred(intensity: 0.95)
            heavyGenerator.prepare()
        case .beadTick:
            lightGenerator.impactOccurred(intensity: 0.6)
            lightGenerator.prepare()
        case .shadeDetent:
            selectionGenerator.selectionChanged()
            selectionGenerator.prepare()
        case .selection:
            mediumGenerator.impactOccurred(intensity: 0.7)
            mediumGenerator.prepare()
        }
        #endif
    }
}

@MainActor
@Observable
final class ThemeManager {
    var themeOverride: ThemeOverride
    var systemPrefersDark: Bool
    var activeStand: LampStandArchitecture
    var neonPalette: NeonPalette
    var hapticsEnabled: Bool
    var hapticPulseToken: Int
    var cordPullOffset: Double
    var cordTensionRatio: Double

    private let haptics = PlatformHapticEngine()

    init(
        initialOverride: ThemeOverride = .dark,
        initialStand: LampStandArchitecture = .tolomeoCantilever,
        initialPalette: NeonPalette = .cyan
    ) {
        self.themeOverride = initialOverride
        self.systemPrefersDark = true
        self.activeStand = initialStand
        self.neonPalette = initialPalette
        self.hapticsEnabled = true
        self.hapticPulseToken = 0
        self.cordPullOffset = 0
        self.cordTensionRatio = 0
    }

    var themeMode: ThemeMode {
        switch themeOverride {
        case .light: return .light
        case .dark: return .obsidianDark
        case .auto: return systemPrefersDark ? .obsidianDark : .light
        }
    }

    var isDarkMode: Bool {
        themeMode == .obsidianDark
    }

    var palette: ObsidianColorPalette {
        ObsidianTokens.palette(isDark: isDarkMode, neonPalette: neonPalette)
    }

    var modeLabel: String {
        let autoSuffix = themeOverride == .auto ? " (Auto)" : ""
        return isDarkMode
            ? "Midnight Studio\(autoSuffix) · Lamp On"
            : "Morning Daylight\(autoSuffix) · Lamp Off"
    }

    var hintText: String {
        isDarkMode
            ? "Pull centered brass cord to switch daylight · Drag dome to aim bulb angle"
            : "Pull centered brass cord to ignite neon lamp · Drag dome to aim bulb"
    }

    func syncSystemTheme(isSystemDark: Bool) {
        systemPrefersDark = isSystemDark
    }

    func setThemeOverride(_ override: ThemeOverride) {
        themeOverride = override
    }

    @discardableResult
    func toggleByPullCord() -> Bool {
        themeOverride = isDarkMode ? .light : .dark
        return isDarkMode
    }

    func toggleAutoSensor() {
        if themeOverride == .auto {
            themeOverride = isDarkMode ? .dark : .light
        } else {
            themeOverride = .auto
        }
    }

    @discardableResult
    func selectStand(_ stand: LampStandArchitecture) -> Bool {
        guard stand != activeStand else { return false }
        activeStand = stand
        return true
    }

    func selectNeonPalette(_ palette: NeonPalette) {
        neonPalette = palette
        if !isDarkMode {
            themeOverride = .dark
        }
    }

    func cycleNeonPalette() {
        neonPalette = neonPalette.next()
    }

    @discardableResult
    func toggleHaptics() -> Bool {
        hapticsEnabled.toggle()
        return hapticsEnabled
    }

    func triggerHaptic(_ event: HapticEvent) {
        guard hapticsEnabled else { return }
        haptics.trigger(event)
        hapticPulseToken += 1
    }

    func updateCordTelemetry(pullOffset: Double, tensionRatio: Double) {
        cordPullOffset = pullOffset
        cordTensionRatio = tensionRatio
    }
}

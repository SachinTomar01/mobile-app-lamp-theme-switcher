import SwiftUI

enum AppScreen: String, CaseIterable, Identifiable {
    case lamp = "Lamp"
    case glassPill = "Glass Pill"

    var id: String { rawValue }
}

struct ScreenSwitcherPill: View {
    let activeScreen: AppScreen
    let isDarkMode: Bool
    let onSelectScreen: (AppScreen) -> Void

    var body: some View {
        HStack(spacing: 2) {
            ForEach(AppScreen.allCases) { screen in
                let selected = screen == activeScreen
                Button {
                    onSelectScreen(screen)
                } label: {
                    Text(screen.rawValue)
                        .font(.system(size: 11, weight: .bold))
                        .foregroundStyle(
                            selected
                                ? Color.white
                                : (isDarkMode ? ObsidianTokens.slate400 : ObsidianTokens.slate600)
                        )
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background {
                            if selected {
                                Capsule().fill(
                                    LinearGradient(
                                        colors: [ObsidianTokens.accentBlue, ObsidianTokens.accentBlueDeep],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    )
                                )
                            }
                        }
                }
                .buttonStyle(.plain)
            }
        }
        .padding(3)
        .background(
            isDarkMode
                ? Color(red: 16/255, green: 22/255, blue: 34/255, opacity: 0.80)
                : Color(red: 255/255, green: 252/255, blue: 246/255, opacity: 0.85),
            in: Capsule()
        )
        .overlay(
            Capsule().stroke(
                isDarkMode ? Color.white.opacity(0.16) : ObsidianTokens.slate900.opacity(0.14),
                lineWidth: 1
            )
        )
    }
}

struct GlassTriThemeScreen: View {
    @Environment(\.colorScheme) private var systemColorScheme
    @Bindable var themeManager: ThemeManager
    let activeScreen: AppScreen
    let onSelectScreen: (AppScreen) -> Void

    @State private var simulatedOsDark: Bool? = nil

    private var resolvedOsDark: Bool {
        simulatedOsDark ?? (systemColorScheme == .dark)
    }

    private var selectedPreference: ThemePreference {
        switch themeManager.themeOverride {
        case .light: return .light
        case .auto: return .system
        case .dark: return .dark
        }
    }

    private var effectiveDark: Bool {
        switch selectedPreference {
        case .light: return false
        case .system: return resolvedOsDark
        case .dark: return true
        }
    }

    private var statusText: String {
        switch selectedPreference {
        case .system: return "System Theme · \(effectiveDark ? "Dark" : "Light")"
        case .dark: return "Dark Mode"
        case .light: return "Light Mode"
        }
    }

    private func updatePreference(_ pref: ThemePreference) {
        switch pref {
        case .light: themeManager.setThemeOverride(.light)
        case .system: themeManager.setThemeOverride(.auto)
        case .dark: themeManager.setThemeOverride(.dark)
        }
    }

    var body: some View {
        let bgCenter = effectiveDark ? Color(hex: 0x13203B) : Color(hex: 0xBAD7FF)
        let bgEdge = effectiveDark ? Color(hex: 0x0A1120) : Color(hex: 0x9EC4FF)
        let inkPrimary = effectiveDark ? Color(hex: 0xF8FAFC) : Color(hex: 0x0F172A)
        let inkSub = effectiveDark ? Color(hex: 0x94A3B8) : Color(hex: 0x334155)
        let cardFill = effectiveDark
            ? Color(hex: 0x0B1221, alpha: 0.62)
            : Color(hex: 0xF8FAFC, alpha: 0.52)
        let cardBorder = effectiveDark ? Color.white.opacity(0.16) : Color.white.opacity(0.72)

        ZStack {
            RadialGradient(
                colors: [bgCenter, bgEdge],
                center: UnitPoint(x: 0.5, y: 0.35),
                startRadius: 20,
                endRadius: 650
            )
            .ignoresSafeArea()

            VStack(spacing: 0) {
                // Top Header Bar
                HStack {
                    HStack(spacing: 8) {
                        Circle()
                            .fill(effectiveDark ? Color(hex: 0xEEF4FF) : Color(hex: 0xFFC107))
                            .frame(width: 8, height: 8)
                        Text("3-Stop Glass Switcher")
                            .font(.system(size: 11.5, weight: .semibold))
                            .foregroundStyle(inkPrimary)
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(cardFill, in: Capsule())
                    .overlay(Capsule().stroke(cardBorder, lineWidth: 1))

                    Spacer()

                    ScreenSwitcherPill(
                        activeScreen: activeScreen,
                        isDarkMode: effectiveDark,
                        onSelectScreen: onSelectScreen
                    )
                }
                .padding(.horizontal, 14)
                .padding(.top, 8)

                Spacer()

                // Centered Hero Switcher & Controls
                VStack(spacing: 24) {
                    VStack(spacing: 6) {
                        Text("Appearance")
                            .font(.system(size: 26, weight: .bold))
                            .tracking(-0.4)
                            .foregroundStyle(inkPrimary)

                        Text("Tap any stop or scrub horizontally · Critically damped 280ms motion")
                            .font(.system(size: 12.5))
                            .foregroundStyle(inkSub)
                            .multilineTextAlignment(.center)
                    }

                    GlassTriThemeSwitcher(
                        selectedPreference: selectedPreference,
                        onPreferenceChange: updatePreference,
                        pillWidth: 312,
                        pillHeight: 100,
                        systemDarkOverride: resolvedOsDark
                    )

                    HStack(spacing: 12) {
                        Text(statusText)
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(inkSub)

                        Button {
                            themeManager.triggerHaptic(.selection)
                            simulatedOsDark = !resolvedOsDark
                            themeManager.syncSystemTheme(isSystemDark: resolvedOsDark)
                        } label: {
                            Text("Simulate OS: \(resolvedOsDark ? "Dark" : "Light")")
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(inkPrimary)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(
                                    Color.white.opacity(effectiveDark ? 0.10 : 0.24),
                                    in: Capsule()
                                )
                                .overlay(Capsule().stroke(cardBorder, lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }

                    // Compact Header Integration Preview Card (156pt × 50pt)
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Compact Header Variant")
                                .font(.system(size: 13.5, weight: .semibold))
                                .foregroundStyle(inkPrimary)
                            Text("156pt × 50pt · Synced live")
                                .font(.system(size: 11.5))
                                .foregroundStyle(inkSub)
                        }
                        Spacer()
                        GlassTriThemeSwitcher(
                            selectedPreference: selectedPreference,
                            onPreferenceChange: updatePreference,
                            pillWidth: 156,
                            pillHeight: 50,
                            systemDarkOverride: resolvedOsDark
                        )
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 14)
                    .background(cardFill, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 20, style: .continuous)
                            .stroke(cardBorder, lineWidth: 1)
                    )
                }
                .frame(maxWidth: 420)
                .padding(.horizontal, 16)

                Spacer()
            }
        }
        .animation(.glassBackdropCurve, value: effectiveDark)
        .onAppear {
            themeManager.syncSystemTheme(isSystemDark: resolvedOsDark)
        }
        .onChange(of: systemColorScheme) { _, newScheme in
            if simulatedOsDark == nil {
                themeManager.syncSystemTheme(isSystemDark: newScheme == .dark)
            }
        }
    }
}

#Preview {
    GlassTriThemeScreen(
        themeManager: ThemeManager(),
        activeScreen: .glassPill,
        onSelectScreen: { _ in }
    )
}

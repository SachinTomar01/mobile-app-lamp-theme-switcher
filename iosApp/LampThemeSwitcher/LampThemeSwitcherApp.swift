import SwiftUI

@main
struct LampThemeSwitcherApp: App {
    @State private var themeManager = ThemeManager()
    @State private var activeScreen: AppScreen = .lamp

    var body: some Scene {
        WindowGroup {
            ZStack {
                switch activeScreen {
                case .lamp:
                    LampSwitcherView(
                        themeManager: themeManager,
                        activeScreen: activeScreen,
                        onSelectScreen: selectScreen
                    )
                    .transition(.opacity)
                case .glassPill:
                    GlassTriThemeScreen(
                        themeManager: themeManager,
                        activeScreen: activeScreen,
                        onSelectScreen: selectScreen
                    )
                    .transition(.opacity)
                }
            }
            .animation(.glassSwitcherCurve, value: activeScreen)
        }
    }

    private func selectScreen(_ next: AppScreen) {
        guard next != activeScreen else { return }
        themeManager.triggerHaptic(.selection)
        activeScreen = next
    }
}

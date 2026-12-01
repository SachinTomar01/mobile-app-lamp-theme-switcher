import SwiftUI

@main
struct LampThemeSwitcherApp: App {
    @State private var themeManager = ThemeManager()

    var body: some Scene {
        WindowGroup {
            LampSwitcherView(themeManager: themeManager)
        }
    }
}

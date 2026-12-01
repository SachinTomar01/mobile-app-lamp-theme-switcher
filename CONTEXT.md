# Project Specification: Mobile App Lamp Theme Switcher

## 1. Goal & Scope
Build a production-grade, interactive architectural desk lamp theme switcher with **100% visual, interactive, and functional parity** across:
1. **Kotlin Multiplatform (Compose Multiplatform)** — Android & shared KMP UI
2. **Native SwiftUI (iOS)** — 100% mirror of the Compose Multiplatform / HTML prototype

The theme switcher toggles between **Light Mode** and **Obsidian Dark Mode** and syncs with system theme state.

---

## 2. Visual & Interactive Design Specs
### Architectural Desk Lamp Variants (3 Selectable Stand Designs)
1. **Tolomeo Cantilever:** Articulated dual-arm cantilevered desk lamp with tension joints and angled shade.
2. **Studio Monopod:** Minimalist vertical stand with weighted base and directional cylindrical/conical head.
3. **Precision Gimbal:** Balanced yoke/gimbal pivot mount with industrial mechanical detailing.

### Core Interactive Mechanics & Physics
- **Bezier Pull-Cord Switch:** Interactive hanging cord rendered with a dynamic quadratic/cubic Bezier curve.
  - Supports drag-to-pull gesture with spring physics and snap-back overshoot upon release.
  - Crossing the pull threshold toggles Light/Dark theme state.
- **Haptic Feedback:** Platform-native tactile feedback triggered at the pull threshold and state toggle (Android HapticFeedback / iOS `UIImpactFeedbackGenerator`).
- **Volumetric Lighting & Solar Arc:**
  - Smooth volumetric light cone emanating from the lamp shade in Dark Mode (illuminating the card/screen surface).
  - Solar arc indicator / ambient glow transition synchronizing background, surface cards, and typography between Light Mode and Obsidian Dark Mode.
- **Performance:** Zero-allocation frame rendering inside `Canvas` / SwiftUI `Canvas` / `TimelineView` loops so 60/120fps spring animations run without GC stutter.

---

## 3. Target Architecture & Deliverables
Create clean, modular, production-ready code in this repository with parity between KMP and SwiftUI:

### A. Kotlin Multiplatform (`composeApp` / `shared`)
- `ThemeState.kt`: Unidirectional state holder (`ThemeMode.LIGHT`, `ThemeMode.OBSIDIAN_DARK`, active `LampStyle`, cord tension/pull offset, system theme sync).
- `ObsidianTheme.kt`: Complete color tokens (Obsidian Dark palette + Light palette), surface elevations, glow accents, and typography.
- `LampSwitcherCanvas.kt`: Compose `Canvas` implementation rendering all 3 lamp architectures, Bezier pull-cord physics (`Animatable` with spring spec), volumetric light cone gradients, and solar arc animation.
- `PlatformHaptics.kt` (`expect` / `actual`): Native Android and iOS haptic triggers.

### B. Native SwiftUI (`iosApp` or standalone `SwiftUI/` module)
- `ThemeManager.swift`: `@Observable` / `ObservableObject` state model mirroring `ThemeState.kt` 1:1.
- `ObsidianTheme.swift`: Exact matching color hex tokens, gradients, and semantic theme environment values.
- `LampSwitcherView.swift`: SwiftUI `Canvas` + `DragGesture` + `withAnimation(.spring(...))` implementing the exact 3 lamp designs, Bezier pull-cord physics, volumetric lighting cone, solar arc, and `UIImpactFeedbackGenerator` haptics.

---

## 4. Reference Prototype
*(Note: If you have the HTML/CSS/JS prototype file from earlier, drop it into `./prototype/index.html` so `agy` can inspect exact hex colors, spring stiffness/damping values, and SVG/Canvas coordinates.)*

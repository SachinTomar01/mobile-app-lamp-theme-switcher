# Mobile App Lamp Theme Switcher

Production-grade architectural desk lamp theme switcher with **100% visual, physics, and state parity** across:
1. **Kotlin Multiplatform + Compose Multiplatform** (`composeApp/` — Android & shared KMP iOS UI)
2. **Native SwiftUI (iOS 17+)** (`iosApp/` — `@Observable`, `TimelineView`, `Canvas`, `UIImpactFeedbackGenerator`, `CoreMotion`)

Built directly from the reference prototype in [`prototype/architectural_lamp_stand_edition_3_flagship_designs.html`](prototype/architectural_lamp_stand_edition_3_flagship_designs.html).

## Live Showcase

<p align="center">
  <img src="media/lamp-theme-switcher-demo.gif" alt="Architectural Lamp Theme Switcher — All 3 Stands, Pull-Cord Spring Physics, Neon Palettes & Morning Daylight Solar Arc" width="340" />
</p>

> **Full 60fps HD Video (1080×2340):** [`media/lamp-theme-switcher-demo.mp4`](media/lamp-theme-switcher-demo.mp4)

## Flagship Features
- **3 Selectable Architectural Desk Lamp Stands**
  1. **Tolomeo Cantilever** — Tapered CNC brushed-aluminum arms, exposed brass tension cable & dynamic 7-coil helical spring stretching with pull tension, glowing perimeter ring disc base, machined elbow knuckles.
  2. **Studio Monopod** — Continuous cubic-Bezier gooseneck arch, chamfered solid cylinder base with concentric CNC groove, brushed brass base & neck swivel collars.
  3. **Precision Gimbal** — Twin-strut parallel arms with center brass tension rod and cross-tie spacers, stepped architectural plinth, knurled champagne-brass thumbscrews, engraved degree scale arc, and U-shaped titanium gimbal yoke.
- **Interactive Physics, Gyroscope & Gestures**
  - **Catenary Bezier Pull-Cord:** Semi-implicit Euler vertical (`k=175, c=13.0`) and lateral sway (`k=95, c=8.5`) springs with overshoot bounce, pull threshold (`82 pt/dp`), and tap-to-toggle impulse.
  - **Gyroscope & Gravity Pendulum Motion:** Uses fused `Sensor.TYPE_GRAVITY` + `Sensor.TYPE_GYROSCOPE` on Android and `CMMotionManager` on iOS so tilting the device swings the brass pull-cord naturally with gravity (automatically falls back when motion hardware is absent).
  - **Inverse-Kinematics Stand Flex:** Pulling or swaying the cord subtly flexes the stand joints and tilts the shade.
  - **Aimable Bell-Dome Lampshade:** Drag the dome to aim the volumetric neon light beam with rotational inertia and detent haptics; tap the dome in Obsidian Dark Mode to cycle through 4 neon palettes (Cyan, Neon Pink, Warm Amber, Emerald).
  - **Capacitive `AUTO` Base Sensor:** Tap the embedded `AUTO` pill on the lamp base (or the HUD segmented control) to sync automatically with system Light/Dark appearance.
  - **Volumetric Lighting & Solar Arc:** Clipped neon cone with 48 twinkling dust motes + ignition flicker in Obsidian Dark Mode; quadratic-Bezier rising solar disc, corona, 9 swaying golden sun rays, and directional desk shadows in Morning Daylight Mode.
- **Zero-Allocation 60/120fps Rendering** — Pre-allocated paths, particle pools, and scalar frame state on both Compose `Canvas` (`withFrameNanos`) and SwiftUI `Canvas` (`TimelineView(.animation)`).

## Building & Running

### Native SwiftUI (iOS)
```bash
cd iosApp
xcodegen generate
open LampThemeSwitcher.xcodeproj
```
Or build via CLI for iOS Simulator:
```bash
xcodebuild -project iosApp/LampThemeSwitcher.xcodeproj \
  -scheme LampThemeSwitcher \
  -destination 'generic/platform=iOS Simulator' \
  build
```

### Kotlin Multiplatform / Android (Compose Multiplatform)
Open the repository root in **Android Studio** (or Fleet) and run the `composeApp` Android configuration, or run Gradle with JDK 17+:
```bash
./gradlew :composeApp:assembleDebug
```

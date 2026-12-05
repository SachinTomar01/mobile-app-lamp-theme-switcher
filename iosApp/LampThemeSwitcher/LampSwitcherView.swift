import SwiftUI

struct LampSwitcherView: View {
    @Environment(\.colorScheme) private var systemColorScheme
    @Bindable var themeManager: ThemeManager
    var activeScreen: AppScreen = .lamp
    var onSelectScreen: (AppScreen) -> Void = { _ in }
    @State private var coordinator: LampViewCoordinator

    init(
        themeManager: ThemeManager,
        activeScreen: AppScreen = .lamp,
        onSelectScreen: @escaping (AppScreen) -> Void = { _ in }
    ) {
        self.themeManager = themeManager
        self.activeScreen = activeScreen
        self.onSelectScreen = onSelectScreen
        _coordinator = State(initialValue: LampViewCoordinator(themeManager: themeManager))
    }

    var body: some View {
        let palette = themeManager.palette

        ZStack {
            TimelineView(.animation) { timeline in
                Canvas { context, size in
                    let engine = coordinator.engine
                    engine.step(
                        timestamp: timeline.date.timeIntervalSinceReferenceDate,
                        size: size,
                        isDarkMode: themeManager.isDarkMode,
                        targetPalette: themeManager.neonPalette,
                        activeStand: themeManager.activeStand
                    )

                    let w = engine.viewportW
                    let h = engine.viewportH
                    let s = engine.sceneScale
                    let darkT = engine.darkTransition
                    let sunT = engine.easedSun
                    let beamT = engine.activeBeam
                    let nowSec = engine.elapsedSeconds
                    let r = engine.currentR
                    let g = engine.currentG
                    let b = engine.currentB
                    let cr = engine.currentCoreR
                    let cg = engine.currentCoreG
                    let cb = engine.currentCoreB

                    // 1. Studio Sky/Wall, Solar Disc & Desk Plane
                    LampCanvasRenderer.drawStudioBackdropAndDesk(
                        in: &context,
                        nowSec: nowSec,
                        w: w, h: h,
                        centerX: engine.centerX,
                        deskY: engine.deskY,
                        scale: s,
                        darkT: darkT,
                        sunT: sunT,
                        sunPos: engine.sunPos,
                        beamT: beamT,
                        r: r, g: g, b: b,
                        baseOrigin: engine.baseOrigin,
                        shadeAngle: engine.effectiveShadeAngle
                    )

                    // 2. Dark Mode Volumetric Neon Cone & Twinkling Dust Motes
                    if beamT > 0.01 {
                        LampCanvasRenderer.drawDarkModeNeonCone(
                            in: &context,
                            engine: engine,
                            nowSec: nowSec,
                            w: w,
                            deskY: engine.deskY,
                            scale: s,
                            upperJoint: engine.upperJoint,
                            shadeAngle: engine.effectiveShadeAngle,
                            beamT: beamT,
                            r: r, g: g, b: b
                        )
                    }

                    // 3. Selected Architectural Desk Lamp Stand
                    let isAutoActive = themeManager.themeOverride == .auto
                    switch themeManager.activeStand {
                    case .tolomeoCantilever:
                        LampCanvasRenderer.drawTolomeoStand(
                            in: &context,
                            scale: s,
                            darkT: darkT,
                            beamT: beamT,
                            baseOrigin: engine.baseOrigin,
                            lowerJoint: engine.lowerJoint,
                            upperJoint: engine.upperJoint,
                            pullRatio: engine.pullRatio,
                            isAutoActive: isAutoActive,
                            r: r, g: g, b: b
                        )
                    case .studioMonopod:
                        LampCanvasRenderer.drawMonopodStand(
                            in: &context,
                            scale: s,
                            darkT: darkT,
                            beamT: beamT,
                            baseOrigin: engine.baseOrigin,
                            upperJoint: engine.upperJoint,
                            pullRatio: engine.pullRatio,
                            swayRatio: engine.swayRatio,
                            isAutoActive: isAutoActive,
                            r: r, g: g, b: b
                        )
                    case .precisionGimbal:
                        LampCanvasRenderer.drawGimbalStand(
                            in: &context,
                            scale: s,
                            darkT: darkT,
                            beamT: beamT,
                            baseOrigin: engine.baseOrigin,
                            lowerJoint: engine.lowerJoint,
                            upperJoint: engine.upperJoint,
                            isAutoActive: isAutoActive,
                            r: r, g: g, b: b
                        )
                    }

                    // 4. Centered Flexible Catenary Bezier Pull Chain
                    LampCanvasRenderer.drawFlexiblePullChain(
                        in: &context,
                        top: engine.cordTop,
                        ctrl: engine.cordCtrl,
                        bottom: engine.cordBottom,
                        scale: s,
                        darkT: darkT,
                        beamT: beamT,
                        r: r, g: g, b: b
                    )

                    // 5. Rounded Mid-Century Bell-Dome Shade
                    LampCanvasRenderer.drawRoundedBellDome(
                        in: &context,
                        pivot: engine.upperJoint,
                        angleRad: engine.effectiveShadeAngle,
                        scale: s,
                        darkT: darkT,
                        sunT: sunT,
                        beamT: beamT,
                        r: r, g: g, b: b,
                        cr: cr, cg: cg, cb: cb,
                        withGimbalYoke: themeManager.activeStand == .precisionGimbal
                    )

                    // 6. Full-Area Volumetric Golden-Amber Sun Rays (Light Mode)
                    if sunT > 0.01 {
                        LampCanvasRenderer.drawFullAreaSunRays(
                            in: &context,
                            engine: engine,
                            nowSec: nowSec,
                            w: w, h: h,
                            scale: s,
                            sunT: sunT,
                            sunPos: engine.sunPos
                        )
                    }
                }
                .ignoresSafeArea()
                .gesture(
                    DragGesture(minimumDistance: 0, coordinateSpace: .local)
                        .onChanged { value in
                            coordinator.engine.handleDragChanged(
                                location: value.location,
                                startLocation: value.startLocation,
                                handler: coordinator
                            )
                            themeManager.updateCordTelemetry(
                                pullOffset: coordinator.engine.pullY,
                                tensionRatio: min(max(coordinator.engine.pullRatio, 0), 1)
                            )
                        }
                        .onEnded { value in
                            coordinator.engine.handleDragEnded(
                                location: value.location,
                                isDarkMode: themeManager.isDarkMode,
                                handler: coordinator
                            )
                        }
                )
            }

            LampHudOverlayView(
                themeManager: themeManager,
                activeScreen: activeScreen,
                onSelectScreen: onSelectScreen,
                onSelectStand: { stand in
                    if themeManager.selectStand(stand) {
                        coordinator.engine.triggerStandSwitchImpulse()
                        coordinator.onTriggerHaptic(.beadTick, shakeStrength: 1.8)
                    }
                },
                onSelectPalette: { paletteChoice in
                    themeManager.selectNeonPalette(paletteChoice)
                    coordinator.onTriggerHaptic(.selection, shakeStrength: 1.3)
                },
                onSelectOverride: { override in
                    themeManager.setThemeOverride(override)
                    coordinator.onTriggerHaptic(.selection, shakeStrength: 1.3)
                },
                onToggleHaptics: {
                    if themeManager.toggleHaptics() {
                        coordinator.onTriggerHaptic(.beadTick, shakeStrength: 1.6)
                    }
                }
            )
        }
        .environment(\.obsidianColors, palette)
        .onAppear {
            themeManager.syncSystemTheme(isSystemDark: systemColorScheme == .dark)
            coordinator.startMotionUpdates()
        }
        .onDisappear {
            coordinator.stopMotionUpdates()
        }
        .onChange(of: systemColorScheme) { _, newScheme in
            themeManager.syncSystemTheme(isSystemDark: newScheme == .dark)
        }
        .statusBarHidden(false)
    }
}

// MARK: - Interaction Coordinator

@MainActor
final class LampViewCoordinator: LampInteractionHandler {
    let themeManager: ThemeManager
    let engine: LampPhysicsEngine
    private let motionSensor = PlatformMotionSensor()

    init(themeManager: ThemeManager) {
        self.themeManager = themeManager
        self.engine = LampPhysicsEngine(initialDarkMode: themeManager.isDarkMode)
    }

    func startMotionUpdates() {
        guard motionSensor.isSupported else { return }
        motionSensor.start { [weak self] tiltX, gyroZ in
            self?.engine.updateDeviceMotion(tiltX: tiltX, gyroZ: gyroZ)
        }
    }

    func stopMotionUpdates() {
        motionSensor.stop()
    }

    func onToggleByPullCord() {
        themeManager.toggleByPullCord()
    }

    func onCycleNeonPalette() {
        themeManager.cycleNeonPalette()
    }

    func onToggleAutoSensor() {
        themeManager.toggleAutoSensor()
    }

    func onTriggerHaptic(_ event: HapticEvent, shakeStrength: Double) {
        guard themeManager.hapticsEnabled else { return }
        themeManager.triggerHaptic(event)
        engine.triggerShake(shakeStrength)
    }
}

// MARK: - Glassmorphism HUD Overlay

private struct LampHudOverlayView: View {
    @Environment(\.obsidianColors) private var colors
    let themeManager: ThemeManager
    let activeScreen: AppScreen
    let onSelectScreen: (AppScreen) -> Void
    let onSelectStand: (LampStandArchitecture) -> Void
    let onSelectPalette: (NeonPalette) -> Void
    let onSelectOverride: (ThemeOverride) -> Void
    let onToggleHaptics: () -> Void

    @State private var pulseAnimating = false

    var body: some View {
        VStack(spacing: 0) {
            // Top HUD
            VStack(spacing: 8) {
                HStack(spacing: 8) {
                    statusPill
                    Spacer(minLength: 4)
                    ScreenSwitcherPill(
                        activeScreen: activeScreen,
                        isDarkMode: themeManager.isDarkMode,
                        onSelectScreen: onSelectScreen
                    )
                }

                rightControls

                standSelectorBar
            }
            .padding(.horizontal, 12)
            .padding(.top, 8)

            Spacer(minLength: 0)

            // Bottom Spec Badge & Hint Pill
            VStack(spacing: 5) {
                Text(themeManager.activeStand.specSummary.uppercased())
                    .font(.system(size: 9, weight: .bold))
                    .tracking(0.3)
                    .foregroundStyle(colors.specBadgeText)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(colors.specBadgeBackground, in: Capsule())
                    .overlay(Capsule().stroke(colors.specBadgeBorder, lineWidth: 1))

                Text(themeManager.hintText)
                    .font(.system(size: 10.5, weight: .medium))
                    .foregroundStyle(colors.onSurfaceSecondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 5)
                    .background(colors.surfaceGlass, in: Capsule())
                    .overlay(Capsule().stroke(colors.surfaceBorder, lineWidth: 1))
            }
            .padding(.horizontal, 14)
            .padding(.bottom, 6)
            .allowsHitTesting(false)
        }
        .animation(.easeInOut(duration: 0.35), value: themeManager.isDarkMode)
        .animation(.spring(response: 0.28, dampingFraction: 0.78), value: themeManager.activeStand)
    }

    private var statusPill: some View {
        HStack(spacing: 8) {
            Circle()
                .fill(colors.statusDotColor)
                .frame(width: 8, height: 8)
                .shadow(color: colors.statusDotColor, radius: 5)

            Text(themeManager.modeLabel)
                .font(.system(size: 11.5, weight: .semibold))
                .foregroundStyle(colors.onSurfacePrimary)
                .lineLimit(1)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 6)
        .background(colors.surfaceGlass, in: Capsule())
        .overlay(Capsule().stroke(colors.surfaceBorder, lineWidth: 1))
    }

    private var rightControls: some View {
        HStack(spacing: 6) {
            // Neon Color Swatches
            HStack(spacing: 5) {
                ForEach(NeonPalette.allCases) { palette in
                    let selected = palette == themeManager.neonPalette
                    Button {
                        onSelectPalette(palette)
                    } label: {
                        Circle()
                            .fill(palette.color)
                            .frame(width: 15, height: 15)
                            .overlay(
                                Circle()
                                    .stroke(selected ? colors.swatchActiveBorder : .clear, lineWidth: 2)
                            )
                            .scaleEffect(selected ? 1.2 : 1.0)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(palette.displayName)
                }
            }
            .padding(.horizontal, 9)
            .padding(.vertical, 5)
            .background(colors.surfaceGlass, in: Capsule())
            .overlay(Capsule().stroke(colors.surfaceBorder, lineWidth: 1))
            .opacity(themeManager.isDarkMode ? 1.0 : 0.48)

            // Light / Dark / Auto Segmented Pill
            HStack(spacing: 2) {
                ForEach(ThemeOverride.allCases) { mode in
                    let active = themeManager.themeOverride == mode
                    Button {
                        onSelectOverride(mode)
                    } label: {
                        Text(mode.rawValue)
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundStyle(active ? Color.white : colors.onSurfaceMuted)
                            .padding(.horizontal, 9)
                            .padding(.vertical, 4)
                            .background(active ? colors.activeAccentStart : Color.clear, in: Capsule())
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(3)
            .background(colors.surfaceGlass, in: Capsule())
            .overlay(Capsule().stroke(colors.surfaceBorder, lineWidth: 1))

            // Haptics Toggle Button
            Button {
                onToggleHaptics()
            } label: {
                HStack(spacing: 5) {
                    ZStack {
                        if themeManager.hapticsEnabled && pulseAnimating {
                            Circle()
                                .fill(colors.hapticActiveGreen.opacity(0.65))
                                .frame(width: 7, height: 7)
                                .scaleEffect(2.2)
                                .opacity(0)
                        }
                        Circle()
                            .fill(themeManager.hapticsEnabled ? colors.hapticActiveGreen : colors.hapticInactiveSlate)
                            .frame(width: 7, height: 7)
                    }
                    .frame(width: 11, height: 11)

                    Text(themeManager.hapticsEnabled ? "Haptics On" : "Haptics Off")
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundStyle(colors.onSurfacePrimary)
                        .lineLimit(1)
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 5)
                .background(colors.surfaceGlass, in: Capsule())
                .overlay(Capsule().stroke(colors.surfaceBorder, lineWidth: 1))
                .opacity(themeManager.hapticsEnabled ? 1.0 : 0.55)
            }
            .buttonStyle(.plain)
            .onChange(of: themeManager.hapticPulseToken) { _, _ in
                pulseAnimating = false
                withAnimation(.easeOut(duration: 0.34)) {
                    pulseAnimating = true
                }
            }
        }
    }

    private var standSelectorBar: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 2) {
                ForEach(LampStandArchitecture.allCases) { stand in
                    let active = themeManager.activeStand == stand
                    Button {
                        onSelectStand(stand)
                    } label: {
                        HStack(spacing: 4) {
                            Text("\(stand.badgeNumber)")
                                .font(.system(size: 9, weight: .bold))
                                .frame(width: 14, height: 14)
                                .background(
                                    active
                                        ? Color.white.opacity(0.24)
                                        : (themeManager.isDarkMode
                                            ? Color.white.opacity(0.12)
                                            : ObsidianTokens.slate900.opacity(0.08)),
                                    in: Circle()
                                )

                            Text(stand.label)
                                .font(.system(size: 10, weight: .bold))
                                .lineLimit(1)
                        }
                        .foregroundStyle(active ? Color.white : colors.onSurfaceMuted)
                        .padding(.horizontal, 6.5)
                        .padding(.vertical, 5)
                        .background {
                            if active {
                                Capsule().fill(
                                    LinearGradient(
                                        colors: [colors.activeAccentStart, colors.activeAccentEnd],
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
            .background(colors.surfaceGlassStrong, in: Capsule())
            .overlay(Capsule().stroke(colors.surfaceBorderStrong, lineWidth: 1))
        }
        .scrollBounceBehavior(.basedOnSize)
        .fixedSize(horizontal: false, vertical: true)
    }
}

// MARK: - Core 60/120fps Canvas Renderer (100% Parity with Prototype & Compose)

private enum LampCanvasRenderer {

    // MARK: 1. Studio Sky/Wall, Solar Disc & Desk Surface
    static func drawStudioBackdropAndDesk(
        in context: inout GraphicsContext,
        nowSec: Double,
        w: Double, h: Double,
        centerX: Double, deskY: Double, scale: Double,
        darkT: Double, sunT: Double, sunPos: CGPoint,
        beamT: Double, r: Double, g: Double, b: Double,
        baseOrigin: CGPoint, shadeAngle: Double
    ) {
        let dayT = 1.0 - darkT

        let wallRect = CGRect(x: 0, y: 0, width: w, height: deskY)
        let wallGrad = Gradient(stops: [
            .init(color: .lerpRgb(ObsidianTokens.lightWallTop, ObsidianTokens.darkWallTop, t: darkT), location: 0),
            .init(color: .lerpRgb(ObsidianTokens.lightWallMid, ObsidianTokens.darkWallMid, t: darkT), location: 0.55),
            .init(color: .lerpRgb(ObsidianTokens.lightWallHorizon, ObsidianTokens.darkWallHorizon, t: darkT), location: 1)
        ])
        context.fill(
            Path(wallRect),
            with: .linearGradient(wallGrad, startPoint: .zero, endPoint: CGPoint(x: 0, y: deskY))
        )

        if dayT > 0.01 {
            let vigGrad = Gradient(stops: [
                .init(color: .clear, location: 0),
                .init(color: .rgba(115, 134, 158, 0.24 * dayT), location: 1)
            ])
            context.fill(
                Path(wallRect),
                with: .radialGradient(
                    vigGrad,
                    center: CGPoint(x: w * 0.5, y: h * 0.45),
                    startRadius: min(w, h) * 0.25,
                    endRadius: max(w, h) * 0.92
                )
            )
        }

        // Radiant Solar Disc & Corona (Light Mode)
        if sunT > 0.005 {
            let sunAlpha = min(1.0, sunT * 1.25)
            let pulse = 1.0 + sin(nowSec * 1.8) * 0.025

            let skyRadius = max(w, h) * 0.68 * pulse
            let skyGrad = Gradient(stops: [
                .init(color: .rgba(255, 244, 204, 0.82 * sunAlpha), location: 0),
                .init(color: .rgba(255, 210, 115, 0.42 * sunAlpha), location: 0.28),
                .init(color: .rgba(255, 190, 95, 0.14 * sunAlpha), location: 0.62),
                .init(color: .rgba(255, 190, 95, 0), location: 1)
            ])
            context.fill(
                Path(wallRect),
                with: .radialGradient(skyGrad, center: sunPos, startRadius: 12 * scale, endRadius: skyRadius)
            )

            let haloR = 68 * scale * pulse
            let haloGrad = Gradient(stops: [
                .init(color: .rgba(255, 215, 120, 0), location: 0),
                .init(color: .rgba(255, 200, 85, 0.38 * sunAlpha), location: 0.5),
                .init(color: .rgba(255, 215, 120, 0), location: 1)
            ])
            let haloOuter = haloR * 1.22
            context.fill(
                Path(ellipseIn: CGRect(x: sunPos.x - haloOuter, y: sunPos.y - haloOuter, width: haloOuter * 2, height: haloOuter * 2)),
                with: .radialGradient(haloGrad, center: sunPos, startRadius: haloR * 0.72, endRadius: haloOuter)
            )

            let coronaR = 48 * scale * pulse
            let coronaGrad = Gradient(stops: [
                .init(color: .rgba(255, 253, 245, 0.98 * sunAlpha), location: 0),
                .init(color: .rgba(255, 232, 158, 0.85 * sunAlpha), location: 0.42),
                .init(color: .rgba(255, 184, 48, 0.38 * sunAlpha), location: 0.78),
                .init(color: .rgba(255, 184, 48, 0), location: 1)
            ])
            context.fill(
                Path(ellipseIn: CGRect(x: sunPos.x - coronaR, y: sunPos.y - coronaR, width: coronaR * 2, height: coronaR * 2)),
                with: .radialGradient(coronaGrad, center: sunPos, startRadius: 6 * scale, endRadius: coronaR)
            )

            let coreR = 20 * scale
            let coreGrad = Gradient(stops: [
                .init(color: .rgba(255, 255, 255, sunAlpha), location: 0),
                .init(color: .rgba(255, 251, 230, 0.98 * sunAlpha), location: 0.75),
                .init(color: .rgba(255, 224, 130, 0.92 * sunAlpha), location: 1)
            ])
            context.fill(
                Path(ellipseIn: CGRect(x: sunPos.x - coreR, y: sunPos.y - coreR, width: coreR * 2, height: coreR * 2)),
                with: .radialGradient(
                    coreGrad,
                    center: CGPoint(x: sunPos.x - 3 * scale, y: sunPos.y - 3 * scale),
                    startRadius: 1 * scale,
                    endRadius: coreR
                )
            )
        }

        // Architectural Desk Plane
        let deskStart = deskY - 8 * scale
        let deskRect = CGRect(x: 0, y: deskStart, width: w, height: max(0, h - deskStart))
        let deskTop = Color.lerpRgb(ObsidianTokens.lightDeskTop, ObsidianTokens.darkDeskTop, t: darkT)
        let deskBottom = Color.lerpRgb(ObsidianTokens.lightDeskBottom, ObsidianTokens.darkDeskBottom, t: darkT)
        context.fill(
            Path(deskRect),
            with: .linearGradient(
                Gradient(stops: [
                    .init(color: deskTop, location: 0),
                    .init(color: deskBottom, location: 0.5),
                    .init(color: deskBottom, location: 1)
                ]),
                startPoint: CGPoint(x: 0, y: deskStart),
                endPoint: CGPoint(x: 0, y: h)
            )
        )

        var bevelPath = Path()
        bevelPath.move(to: CGPoint(x: 0, y: deskStart))
        bevelPath.addLine(to: CGPoint(x: w, y: deskStart))
        context.stroke(
            bevelPath,
            with: .color(darkT > 0.5 ? .rgba(255, 255, 255, 0.08 * darkT) : .rgba(71, 62, 50, 0.18 * dayT)),
            lineWidth: 1.2
        )

        // Directional Sun Shadow & Warm Sun Pool (Light Mode)
        if dayT > 0.01 {
            let dx = Double(baseOrigin.x - sunPos.x)
            let dy = max(40.0, Double(baseOrigin.y - sunPos.y))
            let lenFactor = lerpDouble(2.2, 1.05, sunT)
            let reachX = max(76 * scale, (dx / dy) * 195 * scale * lenFactor)
            let reachY = lerpDouble(22, 36, sunT) * scale
            let strength = lerpDouble(0.14, 0.24, sunT) * dayT

            var shadowPath = Path()
            shadowPath.move(to: CGPoint(x: baseOrigin.x - 56 * scale, y: deskY + 4 * scale))
            shadowPath.addLine(to: CGPoint(x: baseOrigin.x + 56 * scale, y: deskY - 2 * scale))
            shadowPath.addLine(to: CGPoint(x: baseOrigin.x + reachX + 44 * scale, y: deskY + reachY - 8 * scale))
            shadowPath.addLine(to: CGPoint(x: baseOrigin.x + reachX - 36 * scale, y: deskY + reachY + 18 * scale))
            shadowPath.closeSubpath()

            context.fill(
                shadowPath,
                with: .linearGradient(
                    Gradient(stops: [
                        .init(color: .rgba(30, 35, 45, strength), location: 0),
                        .init(color: .rgba(45, 50, 62, strength * 0.45), location: 0.55),
                        .init(color: .rgba(45, 50, 62, 0), location: 1)
                    ]),
                    startPoint: CGPoint(x: baseOrigin.x, y: deskY),
                    endPoint: CGPoint(x: baseOrigin.x + reachX, y: deskY + reachY)
                )
            )

            let sunDeskX = Double(baseOrigin.x) + reachX * 0.78 + 75 * scale
            let sunDeskY = deskY + 14 * scale
            let poolRx = 245 * scale
            let poolRy = 34 * scale
            context.fill(
                Path(ellipseIn: CGRect(x: sunDeskX - poolRx, y: sunDeskY - poolRy, width: poolRx * 2, height: poolRy * 2)),
                with: .radialGradient(
                    Gradient(stops: [
                        .init(color: .rgba(255, 245, 210, 0.65 * sunT * dayT), location: 0),
                        .init(color: .rgba(255, 224, 155, 0.28 * sunT * dayT), location: 0.55),
                        .init(color: .rgba(255, 224, 155, 0), location: 1)
                    ]),
                    center: CGPoint(x: sunDeskX, y: sunDeskY),
                    startRadius: 10 * scale,
                    endRadius: poolRx
                )
            )
        }

        // Neon Desk Pool (Dark Mode)
        if beamT > 0.01 {
            let aimShift = (shadeAngle + 0.38) * 190 * scale
            let poolX = centerX + 76 * scale - aimShift
            let poolY = deskY + 12 * scale
            let poolRx = 215 * scale
            let poolRy = 34 * scale
            context.fill(
                Path(ellipseIn: CGRect(x: poolX - poolRx, y: poolY - poolRy, width: poolRx * 2, height: poolRy * 2)),
                with: .radialGradient(
                    Gradient(stops: [
                        .init(color: .rgba(r, g, b, 0.36 * beamT), location: 0),
                        .init(color: .rgba(r, g, b, 0.13 * beamT), location: 0.45),
                        .init(color: .rgba(r, g, b, 0), location: 1)
                    ]),
                    center: CGPoint(x: poolX, y: poolY),
                    startRadius: 10 * scale,
                    endRadius: poolRx
                )
            )
        }

        // Contact Ambient Occlusion Under Lamp Base
        let aoRx = 96 * scale
        let aoRy = 18 * scale
        let aoY = deskY + 5 * scale
        let aoAlpha = lerpDouble(0.28, 0.72, darkT)
        context.fill(
            Path(ellipseIn: CGRect(x: baseOrigin.x - aoRx, y: aoY - aoRy, width: aoRx * 2, height: aoRy * 2)),
            with: .radialGradient(
                Gradient(stops: [
                    .init(color: .rgba(0, 0, 0, aoAlpha), location: 0),
                    .init(color: .rgba(0, 0, 0, aoAlpha * 0.35), location: 0.6),
                    .init(color: .rgba(0, 0, 0, 0), location: 1)
                ]),
                center: CGPoint(x: baseOrigin.x, y: aoY),
                startRadius: 8 * scale,
                endRadius: aoRx
            )
        )
    }

    // MARK: 2. Volumetric Neon Light Cone & Dust Motes
    @MainActor
    static func drawDarkModeNeonCone(
        in context: inout GraphicsContext,
        engine: LampPhysicsEngine,
        nowSec: Double,
        w: Double, deskY: Double, scale: Double,
        upperJoint: CGPoint, shadeAngle: Double,
        beamT: Double, r: Double, g: Double, b: Double
    ) {
        let cosA = cos(shadeAngle)
        let sinA = sin(shadeAngle)

        let tl = CGPoint(
            x: upperJoint.x + cosA * (8 * scale) - sinA * (22 * scale),
            y: upperJoint.y + sinA * (8 * scale) + cosA * (22 * scale)
        )
        let tr = CGPoint(
            x: upperJoint.x + cosA * (86 * scale) - sinA * (20 * scale),
            y: upperJoint.y + sinA * (86 * scale) + cosA * (20 * scale)
        )

        let beamNormal = shadeAngle + .pi * 0.5
        let midTop = CGPoint(x: (tl.x + tr.x) * 0.5, y: (tl.y + tr.y) * 0.5)
        let dropDist = max(120 * scale, (deskY + 14 * scale) - Double(midTop.y))
        let centerAimX = Double(midTop.x) + cos(beamNormal) * dropDist * 1.15
        let bottomY = deskY + 14 * scale

        let bl = CGPoint(x: max(12, centerAimX - 175 * scale), y: bottomY)
        let br = CGPoint(x: min(w - 12, centerAimX + 195 * scale), y: bottomY)

        var conePath = Path()
        conePath.move(to: tl)
        conePath.addLine(to: tr)
        conePath.addLine(to: br)
        conePath.addLine(to: bl)
        conePath.closeSubpath()

        context.fill(
            conePath,
            with: .linearGradient(
                Gradient(stops: [
                    .init(color: .rgba(r, g, b, 0.48 * beamT), location: 0),
                    .init(color: .rgba(r, g, b, 0.19 * beamT), location: 0.45),
                    .init(color: .rgba(r, g, b, 0.05 * beamT), location: 0.85),
                    .init(color: .rgba(r, g, b, 0), location: 1)
                ]),
                startPoint: midTop,
                endPoint: CGPoint(x: centerAimX, y: bottomY)
            )
        )

        context.drawLayer { layer in
            layer.clip(to: conePath)
            for m in engine.dustMotes {
                let rowY = lerpDouble(Double(tl.y) + 8 * scale, bottomY - 6 * scale, m.v)
                let minX = lerpDouble(Double(tl.x), Double(bl.x), m.v)
                let maxX = lerpDouble(Double(tr.x), Double(br.x), m.v)
                let px = lerpDouble(minX, maxX, m.u)
                let twinkle = 0.35 + 0.65 * sin(nowSec * 2.4 + m.phase)
                let mr = m.radius * scale
                layer.fill(
                    Path(ellipseIn: CGRect(x: px - mr, y: rowY - mr, width: mr * 2, height: mr * 2)),
                    with: .color(.rgba(255, 255, 255, 0.78 * twinkle * beamT))
                )
            }
        }
    }

    // MARK: 3A. Design 1 — Tolomeo Cantilever Stand
    static func drawTolomeoStand(
        in context: inout GraphicsContext,
        scale: Double, darkT: Double, beamT: Double,
        baseOrigin: CGPoint, lowerJoint: CGPoint, upperJoint: CGPoint,
        pullRatio: Double, isAutoActive: Bool,
        r: Double, g: Double, b: Double
    ) {
        let isDark = darkT > 0.5
        let dayT = 1.0 - darkT
        let bx = Double(baseOrigin.x)
        let by = Double(baseOrigin.y)

        // Rear power cord
        var cord = Path()
        cord.move(to: CGPoint(x: bx - 64 * scale, y: by - 6 * scale))
        cord.addCurve(
            to: CGPoint(x: bx - 160 * scale, y: by + 6 * scale),
            control1: CGPoint(x: bx - 104 * scale, y: by - 4 * scale),
            control2: CGPoint(x: bx - 122 * scale, y: by + 8 * scale)
        )
        context.stroke(
            cord,
            with: .color(isDark ? ObsidianTokens.obsidianCableTolomeo : ObsidianTokens.slate600),
            style: StrokeStyle(lineWidth: 3 * scale, lineCap: .round)
        )

        func drawTaperedBeam(_ p1: CGPoint, _ p2: CGPoint, w1: Double, w2: Double) {
            let ang = atan2(Double(p2.y - p1.y), Double(p2.x - p1.x))
            let nx = -sin(ang)
            let ny = cos(ang)

            let grad = isDark
                ? Gradient(stops: [
                    .init(color: ObsidianTokens.slate600, location: 0),
                    .init(color: ObsidianTokens.obsidianArmMid, location: 0.45),
                    .init(color: ObsidianTokens.obsidianMetalLower, location: 1)
                ])
                : Gradient(stops: [
                    .init(color: ObsidianTokens.slate50, location: 0),
                    .init(color: ObsidianTokens.slate400, location: 0.42),
                    .init(color: ObsidianTokens.slate600, location: 1)
                ])

            var beam = Path()
            beam.move(to: CGPoint(x: Double(p1.x) + nx * w1 * 0.5, y: Double(p1.y) + ny * w1 * 0.5))
            beam.addLine(to: CGPoint(x: Double(p2.x) + nx * w2 * 0.5, y: Double(p2.y) + ny * w2 * 0.5))
            beam.addLine(to: CGPoint(x: Double(p2.x) - nx * w2 * 0.5, y: Double(p2.y) - ny * w2 * 0.5))
            beam.addLine(to: CGPoint(x: Double(p1.x) - nx * w1 * 0.5, y: Double(p1.y) - ny * w1 * 0.5))
            beam.closeSubpath()

            context.fill(
                beam,
                with: .linearGradient(
                    grad,
                    startPoint: CGPoint(x: Double(p1.x) + nx * w1, y: Double(p1.y) + ny * w1),
                    endPoint: CGPoint(x: Double(p1.x) - nx * w1, y: Double(p1.y) - ny * w1)
                )
            )

            var chamfer = Path()
            chamfer.move(to: CGPoint(x: Double(p1.x) + nx * w1 * 0.32, y: Double(p1.y) + ny * w1 * 0.32))
            chamfer.addLine(to: CGPoint(x: Double(p2.x) + nx * w2 * 0.32, y: Double(p2.y) + ny * w2 * 0.32))
            context.stroke(
                chamfer,
                with: .color(Color.white.opacity(isDark ? 0.16 : 0.65)),
                lineWidth: 1.1 * scale
            )
        }

        let stemTop = CGPoint(x: bx, y: by - 26 * scale)
        drawTaperedBeam(CGPoint(x: bx, y: by - 12 * scale), stemTop, w1: 16 * scale, w2: 14 * scale)
        drawTaperedBeam(stemTop, lowerJoint, w1: 13.5 * scale, w2: 11 * scale)
        drawTaperedBeam(lowerJoint, upperJoint, w1: 11 * scale, w2: 8.8 * scale)

        // Exposed Tension Wire & Helical Spring Coils
        let armAng = atan2(Double(upperJoint.y - lowerJoint.y), Double(upperJoint.x - lowerJoint.x))
        let offX = -sin(armAng) * (9 * scale)
        let offY = cos(armAng) * (9 * scale)
        let cStart = CGPoint(x: Double(lowerJoint.x) + offX, y: Double(lowerJoint.y) + offY)
        let cEnd = CGPoint(x: Double(upperJoint.x) + offX * 0.85, y: Double(upperJoint.y) + offY * 0.85)

        var wire = Path()
        wire.move(to: cStart)
        wire.addLine(to: cEnd)
        context.stroke(wire, with: .color(ObsidianTokens.brassMid), lineWidth: 1.5 * scale)

        let coilStartT = 0.25
        let coilEndT = 0.52 + pullRatio * 0.08
        let coils = 7
        var coilPath = Path()
        for i in 0...(coils * 2) {
            let u = Double(i) / Double(coils * 2)
            let t = lerpDouble(coilStartT, coilEndT, u)
            let side = (i % 2 == 0 ? 1.0 : -1.0) * (3.2 * scale)
            let px = lerpDouble(Double(cStart.x), Double(cEnd.x), t) - sin(armAng) * side
            let py = lerpDouble(Double(cStart.y), Double(cEnd.y), t) + cos(armAng) * side
            if i == 0 {
                coilPath.move(to: CGPoint(x: px, y: py))
            } else {
                coilPath.addLine(to: CGPoint(x: px, y: py))
            }
        }
        context.stroke(
            coilPath,
            with: .color(isDark ? ObsidianTokens.slate300 : ObsidianTokens.slate700),
            style: StrokeStyle(lineWidth: 2.0 * scale, lineCap: .round)
        )

        // Circular Weighted Desk Base
        let discGrad = isDark
            ? Gradient(stops: [
                .init(color: ObsidianTokens.obsidianArmMid, location: 0),
                .init(color: ObsidianTokens.obsidianBaseMid, location: 0.5),
                .init(color: ObsidianTokens.obsidianMetalBase, location: 1)
            ])
            : Gradient(stops: [
                .init(color: ObsidianTokens.slate100, location: 0),
                .init(color: ObsidianTokens.slate400, location: 0.5),
                .init(color: ObsidianTokens.slate600, location: 1)
            ])
        let discRect = CGRect(x: bx - 76 * scale, y: by - 20 * scale, width: 152 * scale, height: 32 * scale)
        context.fill(
            Path(ellipseIn: discRect),
            with: .linearGradient(
                discGrad,
                startPoint: CGPoint(x: bx - 76 * scale, y: by - 16 * scale),
                endPoint: CGPoint(x: bx + 76 * scale, y: by + 6 * scale)
            )
        )

        // Glowing Perimeter Light Ring
        let ringRect = CGRect(x: bx - 72 * scale, y: by - 20.5 * scale, width: 144 * scale, height: 29 * scale)
        context.drawLayer { layer in
            if beamT > 0.05 {
                layer.addFilter(.shadow(color: .rgba(r, g, b, 0.85 * beamT), radius: 10 * scale))
                layer.stroke(Path(ellipseIn: ringRect), with: .color(.rgba(r, g, b, 0.85 * beamT)), lineWidth: 2.4 * scale)
            } else {
                layer.stroke(Path(ellipseIn: ringRect), with: .color(.rgba(212, 175, 55, 0.75 * dayT)), lineWidth: 2.4 * scale)
            }
        }

        drawBaseAutoSensor(
            in: &context,
            cx: bx, cy: by - 12 * scale, scale: scale,
            darkT: darkT, isAutoActive: isAutoActive, r: r, g: g, b: b
        )

        // CNC Knuckles
        drawTolomeoKnuckle(in: &context, pt: stemTop, jr: 9.2 * scale, scale: scale, isDark: isDark)
        drawTolomeoKnuckle(in: &context, pt: lowerJoint, jr: 11.5 * scale, scale: scale, isDark: isDark)
        drawTolomeoKnuckle(in: &context, pt: upperJoint, jr: 9.2 * scale, scale: scale, isDark: isDark)
    }

    private static func drawTolomeoKnuckle(
        in context: inout GraphicsContext,
        pt: CGPoint, jr: Double, scale: Double, isDark: Bool
    ) {
        let outerR = jr + 2.2 * scale
        context.fill(
            Path(ellipseIn: CGRect(x: pt.x - outerR, y: pt.y - outerR, width: outerR * 2, height: outerR * 2)),
            with: .color(isDark ? ObsidianTokens.obsidianMetalVoid : ObsidianTokens.slate800)
        )
        context.fill(
            Path(ellipseIn: CGRect(x: pt.x - jr, y: pt.y - jr, width: jr * 2, height: jr * 2)),
            with: .radialGradient(
                Gradient(stops: [
                    .init(color: ObsidianTokens.slate50, location: 0),
                    .init(color: ObsidianTokens.slate400, location: 0.55),
                    .init(color: ObsidianTokens.slate700, location: 1)
                ]),
                center: CGPoint(x: pt.x - 3 * scale, y: pt.y - 3 * scale),
                startRadius: 1,
                endRadius: jr
            )
        )
        let pinR = 3.4 * scale
        context.fill(
            Path(ellipseIn: CGRect(x: pt.x - pinR, y: pt.y - pinR, width: pinR * 2, height: pinR * 2)),
            with: .color(ObsidianTokens.brassMid)
        )
    }

    // MARK: 3B. Design 2 — Studio Monopod Stand
    static func drawMonopodStand(
        in context: inout GraphicsContext,
        scale: Double, darkT: Double, beamT: Double,
        baseOrigin: CGPoint, upperJoint: CGPoint,
        pullRatio: Double, swayRatio: Double,
        isAutoActive: Bool, r: Double, g: Double, b: Double
    ) {
        let isDark = darkT > 0.5
        let bx = Double(baseOrigin.x)
        let by = Double(baseOrigin.y)

        // Rear cable
        var cable = Path()
        cable.move(to: CGPoint(x: bx - 54 * scale, y: by - 5 * scale))
        cable.addQuadCurve(
            to: CGPoint(x: bx - 148 * scale, y: by + 5 * scale),
            control: CGPoint(x: bx - 102 * scale, y: by + 5 * scale)
        )
        context.stroke(
            cable,
            with: .color(isDark ? ObsidianTokens.obsidianCableMonopod : ObsidianTokens.slate500),
            style: StrokeStyle(lineWidth: 2.6 * scale, lineCap: .round)
        )

        // Chamfered Cylinder Base
        let cylW = 112 * scale
        let cylH = 26 * scale
        let cylTopY = by - cylH
        let cylHalfW = cylW * 0.5
        let bottomY = by - 4 * scale

        let cylGrad = isDark
            ? Gradient(stops: [
                .init(color: ObsidianTokens.obsidianCylinderTop, location: 0),
                .init(color: ObsidianTokens.obsidianMetalPanel, location: 0.45),
                .init(color: ObsidianTokens.obsidianMetalDeep, location: 1)
            ])
            : Gradient(stops: [
                .init(color: ObsidianTokens.slate200, location: 0),
                .init(color: ObsidianTokens.slate400, location: 0.45),
                .init(color: ObsidianTokens.slate600, location: 1)
            ])

        var cylSide = Path()
        cylSide.move(to: CGPoint(x: bx - cylHalfW, y: cylTopY))
        cylSide.addLine(to: CGPoint(x: bx - cylHalfW, y: bottomY))
        cylSide.addCurve(
            to: CGPoint(x: bx + cylHalfW, y: bottomY),
            control1: CGPoint(x: bx - cylHalfW, y: bottomY + 14.5 * scale),
            control2: CGPoint(x: bx + cylHalfW, y: bottomY + 14.5 * scale)
        )
        cylSide.addLine(to: CGPoint(x: bx + cylHalfW, y: cylTopY))
        cylSide.closeSubpath()

        context.fill(
            cylSide,
            with: .linearGradient(
                cylGrad,
                startPoint: CGPoint(x: bx - cylHalfW, y: cylTopY),
                endPoint: CGPoint(x: bx + cylHalfW, y: by)
            )
        )

        let topDeckGrad = isDark
            ? Gradient(stops: [
                .init(color: ObsidianTokens.slate700, location: 0),
                .init(color: ObsidianTokens.obsidianDeckDark, location: 1)
            ])
            : Gradient(stops: [
                .init(color: .white, location: 0),
                .init(color: ObsidianTokens.slate300, location: 1)
            ])
        context.fill(
            Path(ellipseIn: CGRect(x: bx - cylHalfW, y: cylTopY - 11 * scale, width: cylW, height: 22 * scale)),
            with: .radialGradient(
                topDeckGrad,
                center: CGPoint(x: bx - 16 * scale, y: cylTopY - 4 * scale),
                startRadius: 4,
                endRadius: cylW * 0.55
            )
        )

        // Concentric CNC Groove Ring
        let grooveRx = cylW * 0.38
        context.stroke(
            Path(ellipseIn: CGRect(x: bx - grooveRx, y: cylTopY - 8 * scale, width: grooveRx * 2, height: 16 * scale)),
            with: .color(isDark ? Color.white.opacity(0.14) : ObsidianTokens.slate900.opacity(0.16)),
            lineWidth: 1.2 * scale
        )

        // Sweeping Continuous Gooseneck Arch
        let archStart = CGPoint(x: bx - 10 * scale, y: cylTopY)
        let ctrl1 = CGPoint(
            x: bx - 115 * scale - pullRatio * 12 * scale,
            y: by - 135 * scale + pullRatio * 10 * scale
        )
        let ctrl2 = CGPoint(
            x: bx - 105 * scale + swayRatio * 8 * scale,
            y: Double(upperJoint.y) - 52 * scale + pullRatio * 14 * scale
        )

        var arch = Path()
        arch.move(to: archStart)
        arch.addCurve(to: upperJoint, control1: ctrl1, control2: ctrl2)

        context.stroke(
            arch,
            with: .color(isDark ? ObsidianTokens.obsidianMetalShaft : ObsidianTokens.slate700),
            style: StrokeStyle(lineWidth: 14.5 * scale, lineCap: .round)
        )
        context.stroke(
            arch,
            with: .color(isDark ? ObsidianTokens.obsidianTitaniumArch : ObsidianTokens.slate500),
            style: StrokeStyle(lineWidth: 11.5 * scale, lineCap: .round)
        )

        var archSpec = Path()
        archSpec.move(to: CGPoint(x: archStart.x - 3 * scale, y: archStart.y))
        archSpec.addCurve(
            to: CGPoint(x: upperJoint.x, y: upperJoint.y - 3 * scale),
            control1: CGPoint(x: ctrl1.x - 3 * scale, y: ctrl1.y - 2 * scale),
            control2: CGPoint(x: ctrl2.x - 2 * scale, y: ctrl2.y - 3 * scale)
        )
        context.stroke(
            archSpec,
            with: .color(Color.white.opacity(isDark ? 0.22 : 0.75)),
            style: StrokeStyle(lineWidth: 2.4 * scale, lineCap: .round)
        )

        // Brushed Brass Base & Neck Collars
        context.fill(
            Path(ellipseIn: CGRect(x: archStart.x - 11 * scale, y: archStart.y - 4.5 * scale, width: 22 * scale, height: 9 * scale)),
            with: .color(ObsidianTokens.brassMid)
        )

        let neckR = 9.5 * scale
        context.fill(
            Path(ellipseIn: CGRect(x: upperJoint.x - neckR, y: upperJoint.y - neckR, width: neckR * 2, height: neckR * 2)),
            with: .radialGradient(
                Gradient(stops: [
                    .init(color: ObsidianTokens.brassWarmLight, location: 0),
                    .init(color: ObsidianTokens.brassMid, location: 0.55),
                    .init(color: ObsidianTokens.brassDark, location: 1)
                ]),
                center: CGPoint(x: upperJoint.x - 3 * scale, y: upperJoint.y - 3 * scale),
                startRadius: 1,
                endRadius: 10 * scale
            )
        )

        drawBaseAutoSensor(
            in: &context,
            cx: bx, cy: by - 11 * scale, scale: scale,
            darkT: darkT, isAutoActive: isAutoActive, r: r, g: g, b: b
        )
    }

    // MARK: 3C. Design 3 — Precision Gimbal Stand
    static func drawGimbalStand(
        in context: inout GraphicsContext,
        scale: Double, darkT: Double, beamT: Double,
        baseOrigin: CGPoint, lowerJoint: CGPoint, upperJoint: CGPoint,
        isAutoActive: Bool, r: Double, g: Double, b: Double
    ) {
        let isDark = darkT > 0.5
        let bx = Double(baseOrigin.x)
        let by = Double(baseOrigin.y)

        // Rear Cable
        var cable = Path()
        cable.move(to: CGPoint(x: bx - 56 * scale, y: by - 6 * scale))
        cable.addCurve(
            to: CGPoint(x: bx - 155 * scale, y: by + 6 * scale),
            control1: CGPoint(x: bx - 95 * scale, y: by - 4 * scale),
            control2: CGPoint(x: bx - 115 * scale, y: by + 8 * scale)
        )
        context.stroke(
            cable,
            with: .color(isDark ? ObsidianTokens.obsidianCableGimbal : ObsidianTokens.slate600),
            style: StrokeStyle(lineWidth: 3.2 * scale, lineCap: .round)
        )

        let strutMain = isDark ? ObsidianTokens.obsidianArmMid : ObsidianTokens.slate700
        let strutHighlight = isDark ? ObsidianTokens.slate600 : ObsidianTokens.slate500

        func drawParallelStruts(_ p1: CGPoint, _ p2: CGPoint, offset: Double) {
            let ang = atan2(Double(p2.y - p1.y), Double(p2.x - p1.x))
            let nx = -sin(ang) * offset
            let ny = cos(ang) * offset

            var s1 = Path()
            s1.move(to: CGPoint(x: Double(p1.x) - nx, y: Double(p1.y) - ny))
            s1.addLine(to: CGPoint(x: Double(p2.x) - nx, y: Double(p2.y) - ny))
            context.stroke(s1, with: .color(strutMain), style: StrokeStyle(lineWidth: 5.6 * scale, lineCap: .round))

            var s2 = Path()
            s2.move(to: CGPoint(x: Double(p1.x) + nx, y: Double(p1.y) + ny))
            s2.addLine(to: CGPoint(x: Double(p2.x) + nx, y: Double(p2.y) + ny))
            context.stroke(s2, with: .color(strutHighlight), style: StrokeStyle(lineWidth: 5.6 * scale, lineCap: .round))

            var centerRod = Path()
            centerRod.move(to: p1)
            centerRod.addLine(to: p2)
            context.stroke(centerRod, with: .color(ObsidianTokens.brassMid), style: StrokeStyle(lineWidth: 1.7 * scale, lineCap: .round))

            let spacerColor = isDark ? ObsidianTokens.slate400 : ObsidianTokens.slate800
            for t in [0.33, 0.67] {
                let mx = lerpDouble(Double(p1.x), Double(p2.x), t)
                let my = lerpDouble(Double(p1.y), Double(p2.y), t)
                var tie = Path()
                tie.move(to: CGPoint(x: mx - nx * 1.15, y: my - ny * 1.15))
                tie.addLine(to: CGPoint(x: mx + nx * 1.15, y: my + ny * 1.15))
                context.stroke(tie, with: .color(spacerColor), style: StrokeStyle(lineWidth: 2.4 * scale, lineCap: .round))
            }
        }

        let baseJoint = CGPoint(x: bx, y: by - 16 * scale)
        drawParallelStruts(baseJoint, lowerJoint, offset: 6.0 * scale)
        drawParallelStruts(lowerJoint, upperJoint, offset: 5.2 * scale)

        // Stepped Architectural Base
        let plinthGrad = isDark
            ? Gradient(stops: [
                .init(color: ObsidianTokens.obsidianCableTolomeo, location: 0),
                .init(color: ObsidianTokens.obsidianPlinthMid, location: 0.5),
                .init(color: Color(hex: 0x141923), location: 1)
            ])
            : Gradient(stops: [
                .init(color: ObsidianTokens.slate300, location: 0),
                .init(color: ObsidianTokens.slate400, location: 0.45),
                .init(color: ObsidianTokens.slate600, location: 1)
            ])
        context.fill(
            Path(ellipseIn: CGRect(x: bx - 70 * scale, y: by - 18 * scale, width: 140 * scale, height: 30 * scale)),
            with: .linearGradient(
                plinthGrad,
                startPoint: CGPoint(x: bx - 70 * scale, y: by - 14 * scale),
                endPoint: CGPoint(x: bx + 70 * scale, y: by + 6 * scale)
            )
        )

        context.stroke(
            Path(ellipseIn: CGRect(x: bx - 64 * scale, y: by - 20 * scale, width: 128 * scale, height: 26 * scale)),
            with: .color(ObsidianTokens.brassMid),
            lineWidth: 2.2 * scale
        )

        let collarGrad = isDark
            ? Gradient(stops: [
                .init(color: ObsidianTokens.obsidianCollarTop, location: 0),
                .init(color: ObsidianTokens.obsidianMetalPanel, location: 1)
            ])
            : Gradient(stops: [
                .init(color: ObsidianTokens.slate200, location: 0),
                .init(color: ObsidianTokens.slate500, location: 1)
            ])
        context.fill(
            Path(ellipseIn: CGRect(x: bx - 54 * scale, y: by - 23 * scale, width: 108 * scale, height: 24 * scale)),
            with: .linearGradient(
                collarGrad,
                startPoint: CGPoint(x: bx - 54 * scale, y: by - 22 * scale),
                endPoint: CGPoint(x: bx + 54 * scale, y: by - 4 * scale)
            )
        )

        drawBaseAutoSensor(
            in: &context,
            cx: bx, cy: by - 14 * scale, scale: scale,
            darkT: darkT, isAutoActive: isAutoActive, r: r, g: g, b: b
        )

        // Knurled Champagne-Brass Thumbscrews
        drawKnurledThumbscrew(in: &context, pt: baseJoint, jr: 9.8 * scale, scale: scale)
        drawKnurledThumbscrew(in: &context, pt: lowerJoint, jr: 11.2 * scale, scale: scale)
        drawKnurledThumbscrew(in: &context, pt: upperJoint, jr: 9.8 * scale, scale: scale)

        // Engraved Degree Scale Arc next to Upper Gimbal Joint
        let tickColor: Color = beamT > 0.2
            ? .rgba(r, g, b, 0.55 * beamT)
            : (isDark ? Color.white.opacity(0.22) : ObsidianTokens.slate900.opacity(0.28))

        for deg in stride(from: -30, through: 30, by: 15) {
            let rad = Double(deg) * .pi / 180.0
            let r1 = 16 * scale
            let r2 = (deg == 0 ? 22.0 : 19.5) * scale
            var tick = Path()
            tick.move(to: CGPoint(x: Double(upperJoint.x) - cos(rad) * r1, y: Double(upperJoint.y) + sin(rad) * r1))
            tick.addLine(to: CGPoint(x: Double(upperJoint.x) - cos(rad) * r2, y: Double(upperJoint.y) + sin(rad) * r2))
            context.stroke(tick, with: .color(tickColor), lineWidth: 1.2 * scale)
        }
    }

    private static func drawKnurledThumbscrew(
        in context: inout GraphicsContext,
        pt: CGPoint, jr: Double, scale: Double
    ) {
        let teeth = 12
        let toothR = 1.8 * scale
        for t in 0..<teeth {
            let a = (Double(t) / Double(teeth)) * .pi * 2.0
            let tx = Double(pt.x) + cos(a) * jr
            let ty = Double(pt.y) + sin(a) * jr
            context.fill(
                Path(ellipseIn: CGRect(x: tx - toothR, y: ty - toothR, width: toothR * 2, height: toothR * 2)),
                with: .color(ObsidianTokens.brassDark)
            )
        }

        context.fill(
            Path(ellipseIn: CGRect(x: pt.x - jr, y: pt.y - jr, width: jr * 2, height: jr * 2)),
            with: .radialGradient(
                Gradient(stops: [
                    .init(color: ObsidianTokens.brassWarmLight, location: 0),
                    .init(color: ObsidianTokens.brassMid, location: 0.55),
                    .init(color: ObsidianTokens.brassDeep, location: 1)
                ]),
                center: CGPoint(x: pt.x - 3 * scale, y: pt.y - 3 * scale),
                startRadius: 1,
                endRadius: jr
            )
        )

        var slot = Path()
        slot.move(to: CGPoint(x: pt.x - jr * 0.55, y: pt.y - jr * 0.25))
        slot.addLine(to: CGPoint(x: pt.x + jr * 0.55, y: pt.y + jr * 0.25))
        context.stroke(slot, with: .color(ObsidianTokens.brassGroove), lineWidth: 1.6 * scale)
    }

    // MARK: Shared Capacitive AUTO Base Sensor
    private static func drawBaseAutoSensor(
        in context: inout GraphicsContext,
        cx: Double, cy: Double, scale: Double,
        darkT: Double, isAutoActive: Bool,
        r: Double, g: Double, b: Double
    ) {
        let isDark = darkT > 0.5
        let pillW = 64 * scale
        let pillH = 18.5 * scale
        let pillRect = CGRect(x: cx - pillW * 0.5, y: cy - pillH * 0.5, width: pillW, height: pillH)
        let pillPath = Path(roundedRect: pillRect, cornerRadius: pillH * 0.5)

        let fillColor = isDark
            ? Color(red: 11/255, green: 15/255, blue: 23/255, opacity: 0.92)
            : Color(red: 255/255, green: 252/255, blue: 246/255, opacity: 0.95)
        let strokeColor: Color = isAutoActive
            ? (isDark ? .rgba(r, g, b, 0.88) : ObsidianTokens.accentBlue)
            : (isDark ? Color.white.opacity(0.18) : ObsidianTokens.slate900.opacity(0.22))

        context.fill(pillPath, with: .color(fillColor))
        context.stroke(pillPath, with: .color(strokeColor), lineWidth: 1.3 * scale)

        let dotColor: Color = isAutoActive
            ? (isDark ? .rgba(r, g, b, 1.0) : ObsidianTokens.accentBlue)
            : ObsidianTokens.slate500
        let dotR = 3.1 * scale
        let dotX = pillRect.minX + 12 * scale
        context.fill(
            Path(ellipseIn: CGRect(x: dotX - dotR, y: cy - dotR, width: dotR * 2, height: dotR * 2)),
            with: .color(dotColor)
        )

        let text = Text("AUTO")
            .font(.system(size: max(7, 9.2 * scale), weight: .bold))
            .foregroundStyle(isDark ? ObsidianTokens.slate200 : ObsidianTokens.slate900)
        context.draw(
            context.resolve(text),
            at: CGPoint(x: pillRect.minX + pillW * 0.58, y: cy + 0.5 * scale),
            anchor: .center
        )
    }

    // MARK: 4. Centered Flexible Catenary Bezier Beaded Pull Cord
    static func drawFlexiblePullChain(
        in context: inout GraphicsContext,
        top: CGPoint, ctrl: CGPoint, bottom: CGPoint,
        scale: Double, darkT: Double, beamT: Double,
        r: Double, g: Double, b: Double
    ) {
        let isDark = darkT > 0.5

        let eyeR = 3.2 * scale
        context.fill(
            Path(ellipseIn: CGRect(x: top.x - eyeR, y: top.y - eyeR, width: eyeR * 2, height: eyeR * 2)),
            with: .color(ObsidianTokens.brassMid)
        )

        var cord = Path()
        cord.move(to: top)
        cord.addQuadCurve(to: bottom, control: ctrl)
        context.stroke(
            cord,
            with: .color(isDark ? .rgba(212, 175, 55, 0.65) : .rgba(133, 98, 22, 0.78)),
            style: StrokeStyle(lineWidth: 1.8 * scale, lineCap: .round)
        )

        let approxLen = hypot(Double(bottom.x - top.x), Double(bottom.y - top.y))
        let beadStep = 7.4 * scale
        let count = max(4, Int(floor((approxLen - 16 * scale) / beadStep)))
        let beadColor = isDark ? ObsidianTokens.brassChainBright : ObsidianTokens.brassChainDay
        let beadR = 2.25 * scale

        for i in 1...count {
            let t = Double(i) / Double(count + 1)
            let inv = 1.0 - t
            let px = inv * inv * Double(top.x) + 2.0 * inv * t * Double(ctrl.x) + t * t * Double(bottom.x)
            let py = inv * inv * Double(top.y) + 2.0 * inv * t * Double(ctrl.y) + t * t * Double(bottom.y)
            context.fill(
                Path(ellipseIn: CGRect(x: px - beadR, y: py - beadR, width: beadR * 2, height: beadR * 2)),
                with: .color(beadColor)
            )
        }

        let tangentAngle = atan2(Double(bottom.y - ctrl.y), Double(bottom.x - ctrl.x)) - .pi * 0.5
        let fr = 9.8 * scale

        context.drawLayer { layer in
            layer.translateBy(x: bottom.x, y: bottom.y)
            layer.rotate(by: .radians(tangentAngle))
            if beamT > 0.05 {
                layer.addFilter(.shadow(color: .rgba(r, g, b, 0.88 * beamT), radius: 11 * scale))
            }
            let finialRect = CGRect(x: -fr * 0.74, y: -fr * 1.05, width: fr * 1.48, height: fr * 2.1)
            layer.fill(
                Path(roundedRect: finialRect, cornerRadius: fr * 0.74),
                with: .radialGradient(
                    Gradient(stops: [
                        .init(color: ObsidianTokens.brassSpecHighlight, location: 0),
                        .init(color: ObsidianTokens.brassMid, location: 0.5),
                        .init(color: ObsidianTokens.brassDeep, location: 1)
                    ]),
                    center: CGPoint(x: -3 * scale, y: -4 * scale),
                    startRadius: 1,
                    endRadius: fr * 1.3
                )
            )
        }
    }

    // MARK: 5. Rounded Mid-Century Bell-Dome Lampshade
    static func drawRoundedBellDome(
        in context: inout GraphicsContext,
        pivot: CGPoint, angleRad: Double, scale: Double,
        darkT: Double, sunT: Double, beamT: Double,
        r: Double, g: Double, b: Double,
        cr: Double, cg: Double, cb: Double,
        withGimbalYoke: Bool
    ) {
        let isDark = darkT > 0.5
        let dayT = 1.0 - darkT

        context.drawLayer { layer in
            layer.translateBy(x: pivot.x, y: pivot.y)
            layer.rotate(by: .radians(angleRad))

            // 1. Swivel Brass Crown Cap
            let crownRect = CGRect(x: 32 * scale, y: -37 * scale, width: 26 * scale, height: 14 * scale)
            layer.fill(
                Path(roundedRect: crownRect, cornerRadius: 7 * scale),
                with: .linearGradient(
                    Gradient(stops: [
                        .init(color: ObsidianTokens.brassCrownLight, location: 0),
                        .init(color: ObsidianTokens.brassMid, location: 0.5),
                        .init(color: ObsidianTokens.brassDark, location: 1)
                    ]),
                    startPoint: CGPoint(x: 28 * scale, y: -38 * scale),
                    endPoint: CGPoint(x: 60 * scale, y: -22 * scale)
                )
            )

            // 2. Outer Neon Rim Aura (Dark Mode)
            if beamT > 0.01 {
                layer.drawLayer { glow in
                    glow.addFilter(.shadow(color: .rgba(r, g, b, 0.95 * beamT), radius: 14 * scale))
                    var aura = Path()
                    aura.move(to: CGPoint(x: 4 * scale, y: 20 * scale))
                    aura.addCurve(
                        to: CGPoint(x: 46 * scale, y: -30 * scale),
                        control1: CGPoint(x: 4 * scale, y: -16 * scale),
                        control2: CGPoint(x: 24 * scale, y: -30 * scale)
                    )
                    aura.addCurve(
                        to: CGPoint(x: 88 * scale, y: 20 * scale),
                        control1: CGPoint(x: 68 * scale, y: -30 * scale),
                        control2: CGPoint(x: 88 * scale, y: -16 * scale)
                    )
                    glow.stroke(aura, with: .color(.rgba(r, g, b, 0.86 * beamT)), lineWidth: 4.5 * scale)
                }
            }

            // 3. Sculpted Rounded Bell-Dome Body
            let domeGrad = isDark
                ? Gradient(stops: [
                    .init(color: ObsidianTokens.obsidianDomeTop, location: 0),
                    .init(color: ObsidianTokens.obsidianDomeMid, location: 0.55),
                    .init(color: ObsidianTokens.obsidianMetalDark, location: 1)
                ])
                : Gradient(stops: [
                    .init(color: ObsidianTokens.slate50, location: 0),
                    .init(color: ObsidianTokens.slate400, location: 0.42),
                    .init(color: ObsidianTokens.slate700, location: 1)
                ])

            var dome = Path()
            dome.move(to: CGPoint(x: 3 * scale, y: 20 * scale))
            dome.addCurve(
                to: CGPoint(x: 46 * scale, y: -30 * scale),
                control1: CGPoint(x: 3 * scale, y: -16 * scale),
                control2: CGPoint(x: 23 * scale, y: -30 * scale)
            )
            dome.addCurve(
                to: CGPoint(x: 89 * scale, y: 20 * scale),
                control1: CGPoint(x: 69 * scale, y: -30 * scale),
                control2: CGPoint(x: 89 * scale, y: -16 * scale)
            )
            dome.addQuadCurve(to: CGPoint(x: 3 * scale, y: 20 * scale), control: CGPoint(x: 46 * scale, y: 28 * scale))
            dome.closeSubpath()

            layer.fill(
                dome,
                with: .linearGradient(
                    domeGrad,
                    startPoint: CGPoint(x: 6 * scale, y: -26 * scale),
                    endPoint: CGPoint(x: 86 * scale, y: 22 * scale)
                )
            )

            // 4. Solar Rim & Specular Highlight
            let solarBoost = dayT * sunT
            var highlight = Path()
            highlight.move(to: CGPoint(x: 7 * scale, y: 13 * scale))
            highlight.addCurve(
                to: CGPoint(x: 46 * scale, y: -26 * scale),
                control1: CGPoint(x: 9 * scale, y: -12 * scale),
                control2: CGPoint(x: 25 * scale, y: -25 * scale)
            )
            layer.stroke(
                highlight,
                with: .color(isDark ? Color.white.opacity(0.15) : .rgba(255, 248, 220, 0.5 + 0.48 * solarBoost)),
                style: StrokeStyle(lineWidth: (isDark ? 2.5 : 3.8) * scale, lineCap: .round)
            )

            // 5. Recessed Diffuser Aperture & Neon Bulb
            layer.fill(
                Path(ellipseIn: CGRect(x: 4 * scale, y: 12.5 * scale, width: 84 * scale, height: 17 * scale)),
                with: .color(isDark ? Color(hex: 0x0E131D) : ObsidianTokens.slate800)
            )

            if beamT > 0.01 {
                layer.fill(
                    Path(ellipseIn: CGRect(x: 5 * scale, y: 13 * scale, width: 82 * scale, height: 16 * scale)),
                    with: .radialGradient(
                        Gradient(stops: [
                            .init(color: .rgba(cr, cg, cb, beamT), location: 0),
                            .init(color: .rgba(r, g, b, 0.92 * beamT), location: 0.55),
                            .init(color: .rgba(r, g, b, 0.25 * beamT), location: 1)
                        ]),
                        center: CGPoint(x: 46 * scale, y: 21 * scale),
                        startRadius: 3 * scale,
                        endRadius: 42 * scale
                    )
                )
            } else {
                layer.fill(
                    Path(ellipseIn: CGRect(x: 7 * scale, y: 14 * scale, width: 78 * scale, height: 14 * scale)),
                    with: .color(ObsidianTokens.slate500)
                )
            }

            // 6. Design 3 U-Shaped CNC Titanium Gimbal Yoke
            if withGimbalYoke {
                var yoke = Path()
                yoke.move(to: .zero)
                yoke.addQuadCurve(to: CGPoint(x: 46 * scale, y: -36 * scale), control: CGPoint(x: 18 * scale, y: -36 * scale))
                layer.stroke(
                    yoke,
                    with: .color(isDark ? ObsidianTokens.slate400 : ObsidianTokens.slate600),
                    style: StrokeStyle(lineWidth: 4.6 * scale, lineCap: .round)
                )

                let bearingR = 5.2 * scale
                let bearingRect = CGRect(x: 46 * scale - bearingR, y: -4 * scale - bearingR, width: bearingR * 2, height: bearingR * 2)
                layer.fill(Path(ellipseIn: bearingRect), with: .color(ObsidianTokens.brassMid))
                layer.stroke(Path(ellipseIn: bearingRect), with: .color(ObsidianTokens.slate800), lineWidth: 1.4 * scale)
            }
        }
    }

    // MARK: 6. Full-Area Volumetric Golden-Amber Sun Rays (Light Mode)
    @MainActor
    static func drawFullAreaSunRays(
        in context: inout GraphicsContext,
        engine: LampPhysicsEngine,
        nowSec: Double,
        w: Double, h: Double, scale: Double,
        sunT: Double, sunPos: CGPoint
    ) {
        let diagLen = hypot(w, h) * 1.32
        let alphaMaster = min(1.0, sunT * 1.18)

        for ray in LampPhysicsEngine.sunRays {
            let sway = sin(nowSec * ray.speed + ray.phase) * 0.024
            let shimmer = 0.84 + 0.16 * sin(nowSec * (ray.speed * 2.1) + ray.phase)
            let a1 = ray.angle + sway - ray.spread * 0.5
            let a2 = ray.angle + sway + ray.spread * 0.5
            let mid = (a1 + a2) * 0.5

            let endPt = CGPoint(x: Double(sunPos.x) + cos(mid) * diagLen, y: Double(sunPos.y) + sin(mid) * diagLen)
            let peak = ray.strength * shimmer * alphaMaster

            var rayPath = Path()
            rayPath.move(to: sunPos)
            rayPath.addLine(to: CGPoint(x: Double(sunPos.x) + cos(a1) * diagLen, y: Double(sunPos.y) + sin(a1) * diagLen))
            rayPath.addLine(to: CGPoint(x: Double(sunPos.x) + cos(a2) * diagLen, y: Double(sunPos.y) + sin(a2) * diagLen))
            rayPath.closeSubpath()

            context.fill(
                rayPath,
                with: .linearGradient(
                    Gradient(stops: [
                        .init(color: .rgba(255, 245, 200, peak * 1.15), location: 0),
                        .init(color: .rgba(255, 204, 82, peak * 0.78), location: 0.32),
                        .init(color: .rgba(255, 180, 50, peak * 0.34), location: 0.70),
                        .init(color: .rgba(255, 180, 50, 0), location: 1)
                    ]),
                    startPoint: sunPos,
                    endPoint: endPt
                )
            )
        }

        var idx = 0
        while idx < engine.dustMotes.count {
            let m = engine.dustMotes[idx]
            let px = m.u * w
            let py = m.v * h
            let twinkle = 0.4 + 0.6 * sin(nowSec * 2.0 + m.phase)
            let mr = m.radius * 0.95 * scale
            context.fill(
                Path(ellipseIn: CGRect(x: px - mr, y: py - mr, width: mr * 2, height: mr * 2)),
                with: .color(.rgba(255, 232, 148, 0.88 * twinkle * alphaMaster))
            )
            idx += 2
        }
    }
}

#Preview {
    LampSwitcherView(themeManager: ThemeManager())
}

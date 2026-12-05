import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

enum ThemePreference: Int, CaseIterable, Identifiable {
    case light = 0
    case system = 1
    case dark = 2

    var id: Int { rawValue }

    var label: String {
        switch self {
        case .light: return "Light Mode"
        case .system: return "System Theme"
        case .dark: return "Dark Mode"
        }
    }

    static func fromIndex(_ index: Int) -> ThemePreference {
        ThemePreference(rawValue: min(max(index, 0), 2)) ?? .system
    }
}

extension Animation {
    /// Critically damped, zero-overshoot enterprise timing curve matching CSS cubic-bezier(0.22, 1, 0.36, 1).
    static let glassSwitcherCurve = Animation.timingCurve(0.22, 1.0, 0.36, 1.0, duration: 0.28)
    static let glassBackdropCurve = Animation.timingCurve(0.22, 1.0, 0.36, 1.0, duration: 0.32)
}

@MainActor
private final class GlassSwitcherHaptics {
    #if canImport(UIKit)
    private let selection = UISelectionFeedbackGenerator()
    private let lightImpact = UIImpactFeedbackGenerator(style: .light)
    #endif

    init() {
        #if canImport(UIKit)
        selection.prepare()
        lightImpact.prepare()
        #endif
    }

    func tick() {
        #if canImport(UIKit)
        selection.selectionChanged()
        lightImpact.impactOccurred(intensity: 0.55)
        selection.prepare()
        lightImpact.prepare()
        #endif
    }
}

struct GlassTriThemeSwitcher: View {
    @Environment(\.colorScheme) private var systemColorScheme

    let selectedPreference: ThemePreference
    let onPreferenceChange: (ThemePreference) -> Void
    var pillWidth: CGFloat = 234
    var pillHeight: CGFloat = 74
    var systemDarkOverride: Bool? = nil

    @State private var isDragging = false
    @State private var dragNormalized: Double = 0.5
    @State private var lastTickIndex: Int = 1
    @State private var haptics = GlassSwitcherHaptics()

    private var effectiveDark: Bool {
        let osDark = systemDarkOverride ?? (systemColorScheme == .dark)
        switch selectedPreference {
        case .light: return false
        case .system: return osDark
        case .dark: return true
        }
    }

    private var targetPosition: Double {
        isDragging ? dragNormalized : Double(selectedPreference.rawValue) / 2.0
    }

    var body: some View {
        GlassTriThemeSwitcherTrack(
            position: targetPosition,
            effectiveDark: effectiveDark,
            pillWidth: pillWidth,
            pillHeight: pillHeight
        )
        .animation(isDragging ? nil : .glassSwitcherCurve, value: targetPosition)
        .animation(.glassSwitcherCurve, value: effectiveDark)
        .frame(width: pillWidth, height: pillHeight)
        .contentShape(Capsule())
        .gesture(
            DragGesture(minimumDistance: 0, coordinateSpace: .local)
                .onChanged { value in
                    let pad = pillHeight * 0.065
                    let lensDiameter = pillHeight - pad * 2
                    let travel = max(pillWidth - pad * 2 - lensDiameter, 1)

                    if !isDragging {
                        isDragging = true
                        lastTickIndex = selectedPreference.rawValue
                    }

                    let moved = abs(value.translation.width)
                    if moved > 4 {
                        let normalized = min(max((value.location.x - pad - lensDiameter * 0.5) / travel, 0), 1)
                        dragNormalized = normalized
                        let hovered = min(max(Int((normalized * 2.0).rounded()), 0), 2)
                        if hovered != lastTickIndex {
                            lastTickIndex = hovered
                            haptics.tick()
                        }
                    }
                }
                .onEnded { value in
                    let pad = pillHeight * 0.065
                    let lensDiameter = pillHeight - pad * 2
                    let centers = [
                        pad + lensDiameter * 0.5,
                        pillWidth * 0.5,
                        pillWidth - pad - lensDiameter * 0.5
                    ]

                    let targetIndex: Int
                    if abs(value.translation.width) <= 6 {
                        targetIndex = centers.indices.min(by: {
                            abs(value.location.x - centers[$0]) < abs(value.location.x - centers[$1])
                        }) ?? 1
                    } else {
                        targetIndex = min(max(Int((dragNormalized * 2.0).rounded()), 0), 2)
                    }

                    isDragging = false
                    let nextPref = ThemePreference.fromIndex(targetIndex)
                    dragNormalized = Double(nextPref.rawValue) / 2.0
                    if nextPref != selectedPreference {
                        haptics.tick()
                        onPreferenceChange(nextPref)
                    }
                }
        )
        .onAppear {
            dragNormalized = Double(selectedPreference.rawValue) / 2.0
            lastTickIndex = selectedPreference.rawValue
        }
        .onChange(of: selectedPreference) { _, newValue in
            if !isDragging {
                dragNormalized = Double(newValue.rawValue) / 2.0
                lastTickIndex = newValue.rawValue
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Theme switcher: Light, System, or Dark")
        .accessibilityValue(selectedPreference.label)
        .accessibilityAddTraits(.isButton)
    }
}

private struct GlassTriThemeSwitcherTrack: View, @MainActor Animatable {
    var position: Double
    let effectiveDark: Bool
    let pillWidth: CGFloat
    let pillHeight: CGFloat

    var animatableData: Double {
        get { position }
        set { position = newValue }
    }

    var body: some View {
        let pad = pillHeight * 0.065
        let lensDiameter = pillHeight - pad * 2
        let travel = max(pillWidth - pad * 2 - lensDiameter, 0)
        let lensOffsetX = pad + position * travel

        let trackTop = effectiveDark ? Color.white.opacity(0.09) : Color.white.opacity(0.26)
        let trackBottom = effectiveDark
            ? Color(hex: 0x0A1120, alpha: 0.48)
            : Color(hex: 0xB4D2FF, alpha: 0.20)
        let rimColor = effectiveDark ? Color.white.opacity(0.22) : Color.white.opacity(0.72)
        let lensRim = effectiveDark ? Color.white.opacity(0.36) : Color.white.opacity(0.88)

        ZStack(alignment: .leading) {
            // 1. Outer Frosted Glass Pill Track
            Capsule()
                .fill(.ultraThinMaterial)
                .overlay(
                    Capsule().fill(
                        LinearGradient(
                            colors: [trackTop, trackBottom],
                            startPoint: .top,
                            endPoint: .bottom
                        )
                    )
                )
                .overlay(
                    Capsule().strokeBorder(
                        LinearGradient(
                            colors: [rimColor, rimColor.opacity(0.25)],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        ),
                        lineWidth: 1.5
                    )
                )
                .shadow(
                    color: effectiveDark
                        ? Color.black.opacity(0.55)
                        : Color(red: 24/255, green: 62/255, blue: 128/255, opacity: 0.22),
                    radius: 18,
                    x: 0,
                    y: 12
                )

            // 2. Sliding Circular Frosted Glass Lens Thumb
            Circle()
                .fill(.ultraThinMaterial)
                .overlay(
                    Circle().fill(
                        RadialGradient(
                            colors: [
                                Color.white.opacity(effectiveDark ? 0.24 : 0.56),
                                Color.white.opacity(effectiveDark ? 0.07 : 0.18)
                            ],
                            center: UnitPoint(x: 0.28, y: 0.22),
                            startRadius: 2,
                            endRadius: lensDiameter * 0.9
                        )
                    )
                )
                .overlay(
                    Circle().strokeBorder(
                        LinearGradient(
                            colors: [lensRim, lensRim.opacity(0.38)],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        ),
                        lineWidth: 1.5
                    )
                )
                .shadow(
                    color: Color(hex: 0x0F172A, alpha: effectiveDark ? 0.36 : 0.14),
                    radius: 10,
                    x: 0,
                    y: 6
                )
                .frame(width: lensDiameter, height: lensDiameter)
                .offset(x: lensOffsetX)

            // 3. Three Fixed Icon Stops (Left: Sun, Center: System Gear, Right: Crescent Moon)
            Canvas { context, size in
                let w = size.width
                let h = size.height
                let cPad = h * 0.065
                let cLens = h - cPad * 2
                let cRadius = cLens * 0.5
                let iconSize = cLens * 0.44

                let leftCenter = CGPoint(x: cPad + cRadius, y: h * 0.5)
                let midCenter = CGPoint(x: w * 0.5, y: h * 0.5)
                let rightCenter = CGPoint(x: w - cPad - cRadius, y: h * 0.5)

                let sunFocus = 1.0 - min(max(position * 2.0, 0), 1)
                let gearFocus = 1.0 - min(max(abs(position - 0.5) * 2.0, 0), 1)
                let moonFocus = min(max((position - 0.5) * 2.0, 0), 1)

                let gearBaseColor = effectiveDark ? Color(hex: 0xF8FAFC) : Color(hex: 0x1E293B)
                let moonBaseColor = effectiveDark ? Color.white : Color(hex: 0xEEF4FF)

                // Left: Golden Sun
                context.drawLayer { layer in
                    let s = 0.92 + 0.08 * sunFocus
                    layer.translateBy(x: leftCenter.x, y: leftCenter.y)
                    layer.scaleBy(x: s, y: s)
                    drawSunIcon(
                        in: &layer,
                        radius: iconSize * 0.5,
                        color: Color(hex: 0xFFC107, alpha: 0.72 + 0.28 * sunFocus)
                    )
                }

                // Center: System Settings Gear
                context.drawLayer { layer in
                    let s = 0.92 + 0.08 * gearFocus
                    layer.translateBy(x: midCenter.x, y: midCenter.y)
                    layer.scaleBy(x: s, y: s)
                    layer.rotate(by: .degrees(18.0 * gearFocus))
                    drawGearIcon(
                        in: &layer,
                        outerRadius: iconSize * 0.48,
                        color: gearBaseColor.opacity(0.78 + 0.22 * gearFocus)
                    )
                }

                // Right: Crescent Moon
                context.drawLayer { layer in
                    let s = 0.92 + 0.08 * moonFocus
                    layer.translateBy(x: rightCenter.x, y: rightCenter.y)
                    layer.scaleBy(x: s, y: s)
                    drawCrescentMoonIcon(
                        in: &layer,
                        radius: iconSize * 0.46,
                        color: moonBaseColor.opacity(0.76 + 0.24 * moonFocus)
                    )
                }
            }
            .allowsHitTesting(false)
        }
    }

    private func drawSunIcon(in context: inout GraphicsContext, radius: CGFloat, color: Color) {
        let coreR = radius * 0.46
        context.fill(
            Path(ellipseIn: CGRect(x: -coreR, y: -coreR, width: coreR * 2, height: coreR * 2)),
            with: .color(color)
        )
        let rayInner = radius * 0.68
        let rayOuter = radius * 0.96
        let rayStroke = radius * 0.16
        for i in 0..<8 {
            let angle = Double(i) * 45.0 * .pi / 180.0
            let cosA = cos(angle)
            let sinA = sin(angle)
            var ray = Path()
            ray.move(to: CGPoint(x: cosA * rayInner, y: sinA * rayInner))
            ray.addLine(to: CGPoint(x: cosA * rayOuter, y: sinA * rayOuter))
            context.stroke(
                ray,
                with: .color(color),
                style: StrokeStyle(lineWidth: rayStroke, lineCap: .round)
            )
        }
    }

    private func drawGearIcon(in context: inout GraphicsContext, outerRadius: CGFloat, color: Color) {
        let teeth = 8
        let innerBase = outerRadius * 0.74
        let toothTip = outerRadius
        let steps = teeth * 4

        var path = Path()
        for i in 0...steps {
            let angle = (Double(i) / Double(steps)) * 2.0 * .pi
            let phase = i % 4
            let r = (phase == 1 || phase == 2) ? toothTip : innerBase
            let pt = CGPoint(x: cos(angle) * r, y: sin(angle) * r)
            if i == 0 {
                path.move(to: pt)
            } else {
                path.addLine(to: pt)
            }
        }
        path.closeSubpath()

        // Even-odd hollow center bore
        let boreR = outerRadius * 0.34
        path.addEllipse(in: CGRect(x: -boreR, y: -boreR, width: boreR * 2, height: boreR * 2))
        context.fill(path, with: .color(color), style: FillStyle(eoFill: true))
    }

    private func drawCrescentMoonIcon(in context: inout GraphicsContext, radius: CGFloat, color: Color) {
        let fullMoon = Path(ellipseIn: CGRect(x: -radius, y: -radius, width: radius * 2, height: radius * 2))
        let cutR = radius * 0.84
        let cutCenter = CGPoint(x: radius * 0.42, y: -radius * 0.34)
        let cutout = Path(ellipseIn: CGRect(
            x: cutCenter.x - cutR,
            y: cutCenter.y - cutR,
            width: cutR * 2,
            height: cutR * 2
        ))
        let crescent = fullMoon.subtracting(cutout)
        context.fill(crescent, with: .color(color))
    }
}

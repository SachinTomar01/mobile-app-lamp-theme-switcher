import CoreGraphics
import Foundation

struct DustMote {
    var u: Double
    var v: Double
    let radius: Double
    let vx: Double
    let vy: Double
    let phase: Double
}

struct SunRaySpec {
    let angle: Double
    let spread: Double
    let strength: Double
    let speed: Double
    let phase: Double
}

enum DragMode {
    case none
    case cord
    case shade
}

@MainActor
protocol LampInteractionHandler: AnyObject {
    func onToggleByPullCord()
    func onCycleNeonPalette()
    func onToggleAutoSensor()
    func onTriggerHaptic(_ event: HapticEvent, shakeStrength: Double)
}

/// Zero-allocation 60/120fps physics, kinematics, and animation state engine.
/// Mirrors LampPhysicsEngine.kt and the reference HTML prototype line-for-line.
@MainActor
final class LampPhysicsEngine {
    static let maxPullY: Double = 128
    static let maxSwayX: Double = 95
    static let pullThreshold: Double = 82

    static let springKY: Double = 175
    static let dampingY: Double = 13.0
    static let springKX: Double = 95
    static let dampingX: Double = 8.5

    static let defaultShadeAngle: Double = -0.38
    static let minShadeAngle: Double = -0.62
    static let maxShadeAngle: Double = 0.48

    static let sunRays: [SunRaySpec] = [
        SunRaySpec(angle: -0.42, spread: 0.14, strength: 0.24, speed: 0.50, phase: 0.2),
        SunRaySpec(angle: -0.16, spread: 0.18, strength: 0.30, speed: 0.40, phase: 1.1),
        SunRaySpec(angle: 0.10, spread: 0.22, strength: 0.36, speed: 0.60, phase: 2.0),
        SunRaySpec(angle: 0.36, spread: 0.25, strength: 0.42, speed: 0.45, phase: 2.8),
        SunRaySpec(angle: 0.62, spread: 0.23, strength: 0.38, speed: 0.55, phase: 3.7),
        SunRaySpec(angle: 0.88, spread: 0.21, strength: 0.34, speed: 0.40, phase: 4.5),
        SunRaySpec(angle: 1.15, spread: 0.19, strength: 0.28, speed: 0.50, phase: 5.3),
        SunRaySpec(angle: 1.44, spread: 0.17, strength: 0.22, speed: 0.35, phase: 6.0),
        SunRaySpec(angle: 1.72, spread: 0.15, strength: 0.18, speed: 0.45, phase: 0.8)
    ]

    // Smooth interpolators
    var darkTransition: Double
    var lightBeamPower: Double
    var sunArcProgress: Double
    var easedSun: Double
    var activeBeam: Double
    private var ignitionFlicker: Int = 0
    private var lastKnownDarkMode: Bool

    // Stand morph bounce
    var standSwitchPulse: Double = 0

    // Pull-cord spring state
    var pullY: Double = 0
    var pullVelY: Double = 0
    var swayX: Double = 0
    var swayVelX: Double = 0

    // Gyroscope & gravity tilt input (normalized -1..+1, rad/s)
    private var deviceTiltX: Double = 0
    private var smoothedTiltX: Double = 0
    private var deviceGyroZ: Double = 0

    // Aimable shade rotational state
    var baseShadeAngle: Double = defaultShadeAngle
    var shadeAngleVel: Double = 0
    var effectiveShadeAngle: Double = defaultShadeAngle

    // Smooth neon color RGB
    var currentR: Double = NeonPalette.cyan.rgb.r
    var currentG: Double = NeonPalette.cyan.rgb.g
    var currentB: Double = NeonPalette.cyan.rgb.b
    var currentCoreR: Double = NeonPalette.cyan.coreRgb.r
    var currentCoreG: Double = NeonPalette.cyan.coreRgb.g
    var currentCoreB: Double = NeonPalette.cyan.coreRgb.b

    // Micro-shake engine
    private var hapticShakeAmp: Double = 0
    private var hapticShakePhase: Double = 0
    var shakeX: Double = 0
    var shakeY: Double = 0

    // Frame geometry cache (logical points — zero allocation)
    var viewportW: Double = 390
    var viewportH: Double = 844
    var sceneScale: Double = 1.0
    var centerX: Double = 187.2
    var deskY: Double = 658.32
    var pullRatio: Double = 0
    var swayRatio: Double = 0

    var sunPos: CGPoint = .zero
    var baseOrigin: CGPoint = .zero
    var lowerJoint: CGPoint = .zero
    var upperJoint: CGPoint = .zero

    var cordTop: CGPoint = .zero
    var cordCtrl: CGPoint = .zero
    var cordBottom: CGPoint = .zero

    var beadHitRadius: Double = 34
    var shadeHitCenter: CGPoint = .zero
    var shadeHitRadius: Double = 68
    var autoPillCenter: CGPoint = .zero
    var autoPillW: Double = 78
    var autoPillH: Double = 26

    // Pointer drag tracking
    private(set) var dragMode: DragMode = .none
    private var isPointerActive: Bool = false
    private var dragStartPt: CGPoint = .zero
    private var pointerDownPt: CGPoint = .zero
    private var dragStartPullY: Double = 0
    private var dragStartSwayX: Double = 0
    private var dragStartShadeAngle: Double = defaultShadeAngle
    private var toggledOnCurrentDrag: Bool = false
    private var lastBeadStep: Int = 0
    private var lastShadeDetent: Int = Int((defaultShadeAngle / 0.13).rounded())

    // Pre-allocated dust motes pool (48 particles)
    var dustMotes: ContiguousArray<DustMote>

    private var startTime: TimeInterval?
    private var lastTime: TimeInterval?
    private(set) var elapsedSeconds: Double = 0

    init(initialDarkMode: Bool = true) {
        self.darkTransition = initialDarkMode ? 1.0 : 0.0
        self.lightBeamPower = initialDarkMode ? 1.0 : 0.0
        self.sunArcProgress = initialDarkMode ? 0.0 : 1.0
        self.easedSun = initialDarkMode ? 0.0 : 1.0
        self.activeBeam = initialDarkMode ? 1.0 : 0.0
        self.lastKnownDarkMode = initialDarkMode

        var motes = ContiguousArray<DustMote>()
        motes.reserveCapacity(48)
        for i in 0..<48 {
            motes.append(
                DustMote(
                    u: (Double(i) * 0.173).truncatingRemainder(dividingBy: 1.0),
                    v: (Double(i) * 0.291).truncatingRemainder(dividingBy: 1.0),
                    radius: 1.15 + Double(i % 4) * 0.55,
                    vx: Double((i % 5) - 2) * 0.00022,
                    vy: -0.00024 - Double(i % 3) * 0.00014,
                    phase: Double(i) * 0.85
                )
            )
        }
        self.dustMotes = motes
    }

    func triggerShake(_ strength: Double) {
        hapticShakeAmp = max(hapticShakeAmp, strength)
        hapticShakePhase = 0
    }

    func triggerStandSwitchImpulse() {
        standSwitchPulse = 1.0
        swayVelX += 26.0
    }

    func updateDeviceMotion(tiltX: Double, gyroZ: Double) {
        deviceTiltX = min(max(tiltX, -1.0), 1.0)
        deviceGyroZ = min(max(gyroZ, -6.0), 6.0)
    }

    func step(
        timestamp: TimeInterval,
        size: CGSize,
        isDarkMode: Bool,
        targetPalette: NeonPalette,
        activeStand: LampStandArchitecture
    ) {
        if startTime == nil {
            startTime = timestamp
            lastTime = timestamp
        }
        let dtRaw = timestamp - (lastTime ?? timestamp)
        lastTime = timestamp
        let dt = min(max(dtRaw, 0.0001), 0.05)
        elapsedSeconds = timestamp - (startTime ?? timestamp)

        viewportW = max(Double(size.width), 300)
        viewportH = max(Double(size.height), 440)

        if isDarkMode && !lastKnownDarkMode {
            ignitionFlicker = 10
        }
        lastKnownDarkMode = isDarkMode

        // Smooth device gravity tilt & decay gyro impulse
        let tiltSmooth = 1.0 - exp(-12.0 * dt)
        smoothedTiltX += (deviceTiltX - smoothedTiltX) * tiltSmooth
        deviceGyroZ *= exp(-8.0 * dt)
        let effectiveTiltX = abs(smoothedTiltX) < 0.025 ? 0.0 : smoothedTiltX
        let gyroTargetSwayX = min(max(effectiveTiltX * Self.maxSwayX * 1.15, -Self.maxSwayX), Self.maxSwayX)

        // 1. Pull-Cord Vertical & Lateral Spring Physics (with Gyro/Gravity Pendulum Target)
        if dragMode != .cord {
            let forceY = -Self.springKY * pullY - Self.dampingY * pullVelY
            pullVelY += forceY * dt
            pullY += pullVelY * dt
            if abs(pullY) < 0.04 && abs(pullVelY) < 0.04 {
                pullY = 0
                pullVelY = 0
            }

            let gyroForceX = deviceGyroZ * 42.0
            let forceX = -Self.springKX * (swayX - gyroTargetSwayX) - Self.dampingX * swayVelX + gyroForceX
            swayVelX += forceX * dt
            swayX = min(max(swayX + swayVelX * dt, -Self.maxSwayX), Self.maxSwayX)
            if abs(swayX - gyroTargetSwayX) < 0.04 && abs(swayVelX) < 0.04 && abs(deviceGyroZ) < 0.02 {
                swayX = gyroTargetSwayX
                swayVelX = 0
            }
        }

        // Lampshade rotational inertia
        if dragMode != .shade && abs(shadeAngleVel) > 0.0005 {
            baseShadeAngle += shadeAngleVel * dt
            shadeAngleVel *= pow(0.08, dt)
            if baseShadeAngle < Self.minShadeAngle {
                baseShadeAngle = Self.minShadeAngle
                shadeAngleVel = 0
            } else if baseShadeAngle > Self.maxShadeAngle {
                baseShadeAngle = Self.maxShadeAngle
                shadeAngleVel = 0
            }
        }

        // Stand switch subtle bounce
        if standSwitchPulse > 0.001 {
            standSwitchPulse *= exp(-10.0 * dt)
        } else {
            standSwitchPulse = 0
        }

        // 2. Smooth Theme & Solar Bezier Arc Interpolation
        let targetDark = isDarkMode ? 1.0 : 0.0
        let smoothFactor = 1.0 - exp(-6.5 * dt)
        let beamFactor = 1.0 - exp(-8.5 * dt)
        darkTransition += (targetDark - darkTransition) * smoothFactor
        lightBeamPower += (targetDark - lightBeamPower) * beamFactor

        let targetSun = isDarkMode ? 0.0 : 1.0
        let sunRate = isDarkMode ? 1.25 : 0.85
        if sunArcProgress < targetSun {
            sunArcProgress = min(targetSun, sunArcProgress + dt * sunRate)
        } else if sunArcProgress > targetSun {
            sunArcProgress = max(targetSun, sunArcProgress - dt * sunRate)
        }
        easedSun = sunArcProgress * sunArcProgress * (3.0 - 2.0 * sunArcProgress)

        let arcP0 = CGPoint(x: viewportW * 0.12, y: viewportH * 0.54)
        let arcP1 = CGPoint(x: viewportW * 0.14, y: viewportH * 0.22)
        let arcP2 = CGPoint(x: viewportW * 0.24, y: viewportH * 0.15)
        let invSun = 1.0 - easedSun
        sunPos = CGPoint(
            x: invSun * invSun * arcP0.x + 2.0 * invSun * easedSun * arcP1.x + easedSun * easedSun * arcP2.x,
            y: invSun * invSun * arcP0.y + 2.0 * invSun * easedSun * arcP1.y + easedSun * easedSun * arcP2.y
        )

        // Ignition flicker
        var beam = lightBeamPower
        if ignitionFlicker > 0 {
            ignitionFlicker -= 1
            if ignitionFlicker == 8 || ignitionFlicker == 7 || ignitionFlicker == 3 {
                beam *= 0.26
            }
        }
        activeBeam = beam

        // Neon palette smoothing
        let colorFactor = 1.0 - exp(-8.0 * dt)
        let targetRgb = targetPalette.rgb
        let targetCore = targetPalette.coreRgb
        currentR += (targetRgb.r - currentR) * colorFactor
        currentG += (targetRgb.g - currentG) * colorFactor
        currentB += (targetRgb.b - currentB) * colorFactor
        currentCoreR += (targetCore.r - currentCoreR) * colorFactor
        currentCoreG += (targetCore.g - currentCoreG) * colorFactor
        currentCoreB += (targetCore.b - currentCoreB) * colorFactor

        // Visual micro-shake decay
        if hapticShakeAmp > 0.04 {
            hapticShakePhase += dt * 78.0
            shakeX = sin(hapticShakePhase) * hapticShakeAmp
            shakeY = cos(hapticShakePhase * 1.15) * (hapticShakeAmp * 0.65)
            hapticShakeAmp *= exp(-24.0 * dt)
        } else {
            hapticShakeAmp = 0
            shakeX = 0
            shakeY = 0
        }

        // Responsive Architectural Scaling & Inverse-Kinematics Joint Coupling
        sceneScale = max(0.62, min(min(viewportW / 440.0, viewportH / 680.0), 1.32))
        centerX = viewportW * 0.48 + shakeX
        deskY = viewportH * 0.75 + shakeY

        pullRatio = max(-0.1, pullY) / Self.maxPullY
        swayRatio = swayX / Self.maxSwayX

        let ikDipY = (pullRatio * 14.0 + standSwitchPulse * 10.0) * sceneScale
        let ikFlexX = (pullRatio * 8.0 + swayRatio * 6.0) * sceneScale

        baseOrigin = CGPoint(x: centerX - 46.0 * sceneScale, y: deskY)
        lowerJoint = CGPoint(
            x: centerX - 114.0 * sceneScale - ikFlexX * 0.85,
            y: deskY - 144.0 * sceneScale + ikDipY * 0.65
        )
        upperJoint = CGPoint(
            x: centerX - 24.0 * sceneScale + ikFlexX * 0.65,
            y: deskY - 284.0 * sceneScale + ikDipY
        )

        let ropeCoupledTilt = pullRatio * 0.24 - swayRatio * 0.11
        effectiveShadeAngle = min(
            max(baseShadeAngle + ropeCoupledTilt, Self.minShadeAngle - 0.08),
            Self.maxShadeAngle + 0.12
        )

        let cosA = cos(effectiveShadeAngle)
        let sinA = sin(effectiveShadeAngle)

        // Centered flexible Bezier pull cord anchored at local (46, 21)
        let rimLocalX = 46.0 * sceneScale
        let rimLocalY = 21.0 * sceneScale
        cordTop = CGPoint(
            x: upperJoint.x + cosA * rimLocalX - sinA * rimLocalY,
            y: upperJoint.y + sinA * rimLocalX + cosA * rimLocalY
        )

        let cordLength = 136.0 * sceneScale + pullY
        let motionDamp = min(1.0, abs(pullRatio) + abs(effectiveTiltX) * 1.5)
        let idleAmbientSway = sin(elapsedSeconds * 2.2) * (1.8 * sceneScale) * (1.0 - motionDamp)
        let totalSwayX = swayX + idleAmbientSway

        cordBottom = CGPoint(x: cordTop.x + totalSwayX, y: cordTop.y + cordLength)
        let lagFactor = dragMode == .cord ? 0.34 : 0.56
        cordCtrl = CGPoint(x: cordTop.x + totalSwayX * lagFactor, y: cordTop.y + cordLength * 0.52)

        beadHitRadius = max(32.0, 28.0 * sceneScale)

        let shadeLocalX = 46.0 * sceneScale
        let shadeLocalY = 4.0 * sceneScale
        shadeHitCenter = CGPoint(
            x: upperJoint.x + cosA * shadeLocalX - sinA * shadeLocalY,
            y: upperJoint.y + sinA * shadeLocalX + cosA * shadeLocalY
        )
        shadeHitRadius = 68.0 * sceneScale

        let autoOffsetY: Double = {
            switch activeStand {
            case .tolomeoCantilever: return 12.0
            case .studioMonopod: return 11.0
            case .precisionGimbal: return 14.0
            }
        }()
        autoPillCenter = CGPoint(x: baseOrigin.x, y: baseOrigin.y - autoOffsetY * sceneScale)
        autoPillW = 64.0 * sceneScale + 18.0
        autoPillH = 18.5 * sceneScale + 16.0

        // Advance dust motes in place
        let frameScale = dt * 60.0
        if activeBeam > 0.01 {
            for i in 0..<dustMotes.count {
                dustMotes[i].u += dustMotes[i].vx * frameScale
                dustMotes[i].v += dustMotes[i].vy * frameScale
                if dustMotes[i].u < 0 { dustMotes[i].u += 1 }
                if dustMotes[i].u > 1 { dustMotes[i].u -= 1 }
                if dustMotes[i].v < 0 { dustMotes[i].v += 1 }
            }
        } else if easedSun > 0.01 {
            var i = 0
            while i < dustMotes.count {
                dustMotes[i].u += dustMotes[i].vx * frameScale
                dustMotes[i].v += dustMotes[i].vy * frameScale
                if dustMotes[i].u < 0.03 { dustMotes[i].u = 0.97 }
                if dustMotes[i].u > 0.97 { dustMotes[i].u = 0.03 }
                if dustMotes[i].v < 0.04 { dustMotes[i].v = 0.92 }
                i += 2
            }
        }
    }

    func handleDragChanged(location: CGPoint, startLocation: CGPoint, handler: LampInteractionHandler) {
        if !isPointerActive {
            isPointerActive = true
            onPointerDown(startLocation)
        }
        onPointerMove(location, handler: handler)
    }

    func handleDragEnded(location: CGPoint, isDarkMode: Bool, handler: LampInteractionHandler) {
        isPointerActive = false
        onPointerUp(location, isDarkMode: isDarkMode, handler: handler)
    }

    private func onPointerDown(_ pt: CGPoint) {
        pointerDownPt = pt
        if isNearPullCord(pt) {
            dragMode = .cord
            dragStartPt = pt
            dragStartPullY = pullY
            dragStartSwayX = swayX
            toggledOnCurrentDrag = false
            lastBeadStep = max(0, Int(floor(pullY / 22.0)))
            pullVelY = 0
            swayVelX = 0
        } else if isNearShade(pt) {
            dragMode = .shade
            dragStartPt = pt
            dragStartShadeAngle = baseShadeAngle
            lastShadeDetent = Int((baseShadeAngle / 0.13).rounded())
            shadeAngleVel = 0
        } else {
            dragMode = .none
        }
    }

    private func onPointerMove(_ pt: CGPoint, handler: LampInteractionHandler) {
        switch dragMode {
        case .cord:
            let dy = Double(pt.y - dragStartPt.y)
            let dx = Double(pt.x - dragStartPt.x)
            pullY = min(max(dragStartPullY + dy, -14.0), Self.maxPullY)
            swayX = min(max(dragStartSwayX + dx, -Self.maxSwayX), Self.maxSwayX)

            let beadStep = max(0, Int(floor(pullY / 22.0)))
            if beadStep != lastBeadStep && pullY < Self.pullThreshold {
                lastBeadStep = beadStep
                handler.onTriggerHaptic(.beadTick, shakeStrength: 0.9)
            }

            if pullY >= Self.pullThreshold && !toggledOnCurrentDrag {
                toggledOnCurrentDrag = true
                handler.onTriggerHaptic(.toggleSwitch, shakeStrength: 3.2)
                handler.onToggleByPullCord()
            }

        case .shade:
            let dy = Double(pt.y - dragStartPt.y)
            let dx = Double(pt.x - dragStartPt.x)
            let nextAngle = min(
                max(dragStartShadeAngle + dy * 0.0045 - dx * 0.0025, Self.minShadeAngle),
                Self.maxShadeAngle
            )
            shadeAngleVel = (nextAngle - baseShadeAngle) * 18.0
            baseShadeAngle = nextAngle

            let detentStep = Int((baseShadeAngle / 0.13).rounded())
            if detentStep != lastShadeDetent {
                lastShadeDetent = detentStep
                handler.onTriggerHaptic(.shadeDetent, shakeStrength: 0.75)
            }
            swayVelX += dx * 0.08

        case .none:
            break
        }
    }

    private func onPointerUp(_ pt: CGPoint, isDarkMode: Bool, handler: LampInteractionHandler) {
        let movedDist = hypot(Double(pt.x - pointerDownPt.x), Double(pt.y - pointerDownPt.y))
        switch dragMode {
        case .cord:
            dragMode = .none
            if movedDist < 10.0 && !toggledOnCurrentDrag {
                pullY = Self.pullThreshold + 8.0
                pullVelY = 110.0
                handler.onTriggerHaptic(.toggleSwitch, shakeStrength: 3.2)
                handler.onToggleByPullCord()
            }

        case .shade:
            dragMode = .none
            if movedDist < 10.0 && isDarkMode {
                handler.onTriggerHaptic(.selection, shakeStrength: 1.4)
                handler.onCycleNeonPalette()
            }

        case .none:
            if movedDist < 12.0 && isInAutoPill(pt) {
                handler.onTriggerHaptic(.selection, shakeStrength: 1.4)
                handler.onToggleAutoSensor()
            }
        }
    }

    private func isNearPullCord(_ pt: CGPoint) -> Bool {
        let dBead = hypot(Double(pt.x - cordBottom.x), Double(pt.y - cordBottom.y))
        if dBead <= beadHitRadius { return true }
        return distToQuadraticBezier(
            px: Double(pt.x), py: Double(pt.y),
            p0: cordTop, p1: cordCtrl, p2: cordBottom
        ) <= 24.0
    }

    private func isNearShade(_ pt: CGPoint) -> Bool {
        hypot(Double(pt.x - shadeHitCenter.x), Double(pt.y - shadeHitCenter.y)) <= shadeHitRadius
    }

    private func isInAutoPill(_ pt: CGPoint) -> Bool {
        abs(Double(pt.x - autoPillCenter.x)) <= autoPillW * 0.5 &&
            abs(Double(pt.y - autoPillCenter.y)) <= autoPillH * 0.5
    }

    private func distToQuadraticBezier(
        px: Double, py: Double,
        p0: CGPoint, p1: CGPoint, p2: CGPoint
    ) -> Double {
        var minDist = Double.infinity
        var prevX = Double(p0.x)
        var prevY = Double(p0.y)
        let steps = 12
        for i in 1...steps {
            let t = Double(i) / Double(steps)
            let inv = 1.0 - t
            let currX = inv * inv * Double(p0.x) + 2.0 * inv * t * Double(p1.x) + t * t * Double(p2.x)
            let currY = inv * inv * Double(p0.y) + 2.0 * inv * t * Double(p1.y) + t * t * Double(p2.y)
            let dx = currX - prevX
            let dy = currY - prevY
            let lenSq = dx * dx + dy * dy
            var proj = lenSq == 0 ? 0 : ((px - prevX) * dx + (py - prevY) * dy) / lenSq
            proj = min(max(proj, 0), 1)
            let d = hypot(px - (prevX + proj * dx), py - (prevY + proj * dy))
            if d < minDist { minDist = d }
            prevX = currX
            prevY = currY
        }
        return minDist
    }
}

@inline(__always)
func lerpDouble(_ a: Double, _ b: Double, _ t: Double) -> Double {
    a + (b - a) * t
}

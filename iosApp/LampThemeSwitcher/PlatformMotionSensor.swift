import CoreMotion
import Foundation
#if canImport(UIKit)
import UIKit
#endif

/// Native iOS gyroscope + fused device-motion provider.
/// Emits screen-aligned lateral tilt (-1 = left edge down, +1 = right edge down)
/// and Z-axis angular velocity (rad/s). Gracefully no-ops when unsupported (e.g. Simulator).
@MainActor
final class PlatformMotionSensor {
    private let motionManager = CMMotionManager()

    var isSupported: Bool {
        motionManager.isDeviceMotionAvailable
    }

    func start(onMotion: @escaping @MainActor (Double, Double) -> Void) {
        guard motionManager.isDeviceMotionAvailable else { return }
        motionManager.deviceMotionUpdateInterval = 1.0 / 60.0
        motionManager.startDeviceMotionUpdates(to: .main) { motion, _ in
            guard let motion else { return }
            let rawX = motion.gravity.x
            let rawY = motion.gravity.y
            let screenTiltX = Self.remapGravityToInterface(gx: rawX, gy: rawY)
            let clampedTiltX = min(max(screenTiltX, -1.0), 1.0)
            let gyroZ = min(max(-motion.rotationRate.z, -6.0), 6.0)
            onMotion(clampedTiltX, gyroZ)
        }
    }

    func stop() {
        if motionManager.isDeviceMotionActive {
            motionManager.stopDeviceMotionUpdates()
        }
    }

    private static func remapGravityToInterface(gx: Double, gy: Double) -> Double {
        #if canImport(UIKit)
        let orientation: UIInterfaceOrientation? = UIApplication.shared.connectedScenes
            .compactMap { scene -> UIInterfaceOrientation? in
                guard let windowScene = scene as? UIWindowScene else { return nil }
                if #available(iOS 26.0, *) {
                    return windowScene.effectiveGeometry.interfaceOrientation
                } else {
                    return windowScene.interfaceOrientation
                }
            }
            .first
        switch orientation {
        case .landscapeLeft:
            return -gy
        case .landscapeRight:
            return gy
        case .portraitUpsideDown:
            return -gx
        default:
            return gx
        }
        #else
        return gx
        #endif
    }
}

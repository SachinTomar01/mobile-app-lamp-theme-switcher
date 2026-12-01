package com.obsidian.lampswitcher.state

import com.obsidian.lampswitcher.haptics.HapticEvent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

class DustMote(
    var u: Float,
    var v: Float,
    val radius: Float,
    val vx: Float,
    val vy: Float,
    val phase: Float
)

data class SunRaySpec(
    val angle: Float,
    val spread: Float,
    val strength: Float,
    val speed: Float,
    val phase: Float
)

enum class DragMode {
    NONE,
    CORD,
    SHADE
}

interface LampInteractionCallbacks {
    fun onToggleByPullCord()
    fun onCycleNeonPalette()
    fun onToggleAutoSensor()
    fun onTriggerHaptic(event: HapticEvent, shakeStrength: Float)
}

/**
 * Zero-allocation 60/120fps physics, kinematics, and animation state engine.
 * All coordinates are expressed in logical density-independent points (dp / CSS px)
 * to guarantee 100% geometric and physical parity with the HTML prototype and SwiftUI.
 */
class LampPhysicsEngine(initialDarkMode: Boolean = true) {

    companion object {
        const val MAX_PULL_Y = 128f
        const val MAX_SWAY_X = 95f
        const val PULL_THRESHOLD = 82f

        const val SPRING_K_Y = 175f
        const val DAMPING_Y = 13.0f
        const val SPRING_K_X = 95f
        const val DAMPING_X = 8.5f

        const val DEFAULT_SHADE_ANGLE = -0.38f
        const val MIN_SHADE_ANGLE = -0.62f
        const val MAX_SHADE_ANGLE = 0.48f

        val SUN_RAYS: Array<SunRaySpec> = arrayOf(
            SunRaySpec(angle = -0.42f, spread = 0.14f, strength = 0.24f, speed = 0.50f, phase = 0.2f),
            SunRaySpec(angle = -0.16f, spread = 0.18f, strength = 0.30f, speed = 0.40f, phase = 1.1f),
            SunRaySpec(angle = 0.10f, spread = 0.22f, strength = 0.36f, speed = 0.60f, phase = 2.0f),
            SunRaySpec(angle = 0.36f, spread = 0.25f, strength = 0.42f, speed = 0.45f, phase = 2.8f),
            SunRaySpec(angle = 0.62f, spread = 0.23f, strength = 0.38f, speed = 0.55f, phase = 3.7f),
            SunRaySpec(angle = 0.88f, spread = 0.21f, strength = 0.34f, speed = 0.40f, phase = 4.5f),
            SunRaySpec(angle = 1.15f, spread = 0.19f, strength = 0.28f, speed = 0.50f, phase = 5.3f),
            SunRaySpec(angle = 1.44f, spread = 0.17f, strength = 0.22f, speed = 0.35f, phase = 6.0f),
            SunRaySpec(angle = 1.72f, spread = 0.15f, strength = 0.18f, speed = 0.45f, phase = 0.8f)
        )
    }

    // Smooth animation interpolators
    var darkTransition: Float = if (initialDarkMode) 1f else 0f
    var lightBeamPower: Float = if (initialDarkMode) 1f else 0f
    var sunArcProgress: Float = if (initialDarkMode) 0f else 1f
    var easedSun: Float = sunArcProgress
    var activeBeam: Float = lightBeamPower
    private var ignitionFlicker: Int = 0
    private var lastKnownDarkMode: Boolean = initialDarkMode

    // Stand morph bounce
    var standSwitchPulse: Float = 0f

    // Pull-cord spring state
    var pullY: Float = 0f
    var pullVelY: Float = 0f
    var swayX: Float = 0f
    var swayVelX: Float = 0f

    // Gyroscope & gravity tilt input (normalized -1..+1, rad/s)
    private var deviceTiltX: Float = 0f
    private var smoothedTiltX: Float = 0f
    private var deviceGyroZ: Float = 0f

    // Aimable shade rotational state
    var baseShadeAngle: Float = DEFAULT_SHADE_ANGLE
    var shadeAngleVel: Float = 0f
    var effectiveShadeAngle: Float = DEFAULT_SHADE_ANGLE

    // Neon color smooth RGB interpolation
    var currentR: Float = NeonPalette.CYAN.r.toFloat()
    var currentG: Float = NeonPalette.CYAN.g.toFloat()
    var currentB: Float = NeonPalette.CYAN.b.toFloat()
    var currentCoreR: Float = NeonPalette.CYAN.coreR.toFloat()
    var currentCoreG: Float = NeonPalette.CYAN.coreG.toFloat()
    var currentCoreB: Float = NeonPalette.CYAN.coreB.toFloat()

    // Micro-shake engine
    private var hapticShakeAmp: Float = 0f
    private var hapticShakePhase: Float = 0f
    var shakeX: Float = 0f
    var shakeY: Float = 0f

    // Frame geometry cache (logical dp — zero allocation)
    var viewportW: Float = 400f
    var viewportH: Float = 800f
    var sceneScale: Float = 1f
    var centerX: Float = 192f
    var deskY: Float = 624f
    var pullRatio: Float = 0f
    var swayRatio: Float = 0f

    // Solar disc world position
    var sunX: Float = 0f
    var sunY: Float = 0f

    // IK Joint world coordinates
    var baseOriginX: Float = 0f
    var baseOriginY: Float = 0f
    var lowerJointX: Float = 0f
    var lowerJointY: Float = 0f
    var upperJointX: Float = 0f
    var upperJointY: Float = 0f

    // Flexible pull-cord Bezier endpoints & control point
    var cordTopX: Float = 0f
    var cordTopY: Float = 0f
    var cordCtrlX: Float = 0f
    var cordCtrlY: Float = 0f
    var cordBottomX: Float = 0f
    var cordBottomY: Float = 0f

    // Hit-testing geometry (updated every frame in place)
    var beadHitRadius: Float = 34f
    var shadeHitX: Float = 0f
    var shadeHitY: Float = 0f
    var shadeHitRadius: Float = 68f
    var autoPillX: Float = 0f
    var autoPillY: Float = 0f
    var autoPillW: Float = 78f
    var autoPillH: Float = 26f

    // Pointer drag tracking
    var dragMode: DragMode = DragMode.NONE
        private set
    private var dragStartX: Float = 0f
    private var dragStartY: Float = 0f
    private var pointerDownX: Float = 0f
    private var pointerDownY: Float = 0f
    private var dragStartPullY: Float = 0f
    private var dragStartSwayX: Float = 0f
    private var dragStartShadeAngle: Float = DEFAULT_SHADE_ANGLE
    private var toggledOnCurrentDrag: Boolean = false
    private var lastBeadStep: Int = 0
    private var lastShadeDetent: Int = (DEFAULT_SHADE_ANGLE / 0.13f).roundToInt()

    // Pre-allocated dust motes pool (48 particles matching prototype)
    val dustMotes: Array<DustMote> = Array(48) { i ->
        DustMote(
            u = (i * 0.173f) % 1f,
            v = (i * 0.291f) % 1f,
            radius = 1.15f + (i % 4) * 0.55f,
            vx = ((i % 5) - 2) * 0.00022f,
            vy = -0.00024f - (i % 3) * 0.00014f,
            phase = i * 0.85f
        )
    }

    var elapsedSeconds: Float = 0f
        private set

    fun triggerShake(strength: Float) {
        hapticShakeAmp = max(hapticShakeAmp, strength)
        hapticShakePhase = 0f
    }

    fun triggerStandSwitchImpulse() {
        standSwitchPulse = 1.0f
        swayVelX += 26f
    }

    fun updateDeviceMotion(tiltX: Float, gyroZ: Float) {
        deviceTiltX = tiltX.coerceIn(-1f, 1f)
        deviceGyroZ = gyroZ.coerceIn(-6f, 6f)
    }

    fun step(
        dtRaw: Float,
        nowSeconds: Float,
        widthDp: Float,
        heightDp: Float,
        isDarkMode: Boolean,
        targetPalette: NeonPalette,
        activeStand: LampStandArchitecture
    ) {
        val dt = dtRaw.coerceIn(0.0001f, 0.05f)
        elapsedSeconds = nowSeconds
        viewportW = max(widthDp, 300f)
        viewportH = max(heightDp, 440f)

        // Trigger ignition flicker when entering Obsidian Dark Mode
        if (isDarkMode && !lastKnownDarkMode) {
            ignitionFlicker = 10
        }
        lastKnownDarkMode = isDarkMode

        // Smooth device gravity tilt & decay gyro impulse
        val tiltSmooth = 1f - exp(-12f * dt)
        smoothedTiltX += (deviceTiltX - smoothedTiltX) * tiltSmooth
        deviceGyroZ *= exp(-8f * dt)
        val effectiveTiltX = if (abs(smoothedTiltX) < 0.025f) 0f else smoothedTiltX
        val gyroTargetSwayX = (effectiveTiltX * MAX_SWAY_X * 1.15f).coerceIn(-MAX_SWAY_X, MAX_SWAY_X)

        // 1. Pull-Cord Vertical & Lateral Spring Physics (with Gyro/Gravity Pendulum Target)
        if (dragMode != DragMode.CORD) {
            val forceY = -SPRING_K_Y * pullY - DAMPING_Y * pullVelY
            pullVelY += forceY * dt
            pullY += pullVelY * dt
            if (abs(pullY) < 0.04f && abs(pullVelY) < 0.04f) {
                pullY = 0f
                pullVelY = 0f
            }

            val gyroForceX = deviceGyroZ * 42f
            val forceX = -SPRING_K_X * (swayX - gyroTargetSwayX) - DAMPING_X * swayVelX + gyroForceX
            swayVelX += forceX * dt
            swayX = (swayX + swayVelX * dt).coerceIn(-MAX_SWAY_X, MAX_SWAY_X)
            if (abs(swayX - gyroTargetSwayX) < 0.04f && abs(swayVelX) < 0.04f && abs(deviceGyroZ) < 0.02f) {
                swayX = gyroTargetSwayX
                swayVelX = 0f
            }
        }

        // Lampshade rotational inertia
        if (dragMode != DragMode.SHADE && abs(shadeAngleVel) > 0.0005f) {
            baseShadeAngle += shadeAngleVel * dt
            shadeAngleVel *= 0.08f.pow(dt)
            if (baseShadeAngle < MIN_SHADE_ANGLE) {
                baseShadeAngle = MIN_SHADE_ANGLE
                shadeAngleVel = 0f
            } else if (baseShadeAngle > MAX_SHADE_ANGLE) {
                baseShadeAngle = MAX_SHADE_ANGLE
                shadeAngleVel = 0f
            }
        }

        // Stand architecture switch subtle bounce
        if (standSwitchPulse > 0.001f) {
            standSwitchPulse *= exp(-10f * dt)
        } else {
            standSwitchPulse = 0f
        }

        // 2. Smooth Theme & Solar Bezier Arc Interpolation
        val targetDark = if (isDarkMode) 1f else 0f
        val smoothFactor = 1f - exp(-6.5f * dt)
        val beamFactor = 1f - exp(-8.5f * dt)
        darkTransition += (targetDark - darkTransition) * smoothFactor
        lightBeamPower += (targetDark - lightBeamPower) * beamFactor

        val targetSun = if (isDarkMode) 0f else 1f
        val sunRate = if (isDarkMode) 1.25f else 0.85f
        if (sunArcProgress < targetSun) {
            sunArcProgress = min(targetSun, sunArcProgress + dt * sunRate)
        } else if (sunArcProgress > targetSun) {
            sunArcProgress = max(targetSun, sunArcProgress - dt * sunRate)
        }
        easedSun = sunArcProgress * sunArcProgress * (3f - 2f * sunArcProgress)

        val arcP0x = viewportW * 0.12f
        val arcP0y = viewportH * 0.54f
        val arcP1x = viewportW * 0.14f
        val arcP1y = viewportH * 0.22f
        val arcP2x = viewportW * 0.24f
        val arcP2y = viewportH * 0.15f
        val invSun = 1f - easedSun
        sunX = invSun * invSun * arcP0x + 2f * invSun * easedSun * arcP1x + easedSun * easedSun * arcP2x
        sunY = invSun * invSun * arcP0y + 2f * invSun * easedSun * arcP1y + easedSun * easedSun * arcP2y

        // Ignition flicker on Dark Mode switch
        var beam = lightBeamPower
        if (ignitionFlicker > 0) {
            ignitionFlicker -= 1
            if (ignitionFlicker == 8 || ignitionFlicker == 7 || ignitionFlicker == 3) {
                beam *= 0.26f
            }
        }
        activeBeam = beam

        // Neon palette exponential RGB smoothing
        val colorFactor = 1f - exp(-8.0f * dt)
        currentR += (targetPalette.r - currentR) * colorFactor
        currentG += (targetPalette.g - currentG) * colorFactor
        currentB += (targetPalette.b - currentB) * colorFactor
        currentCoreR += (targetPalette.coreR - currentCoreR) * colorFactor
        currentCoreG += (targetPalette.coreG - currentCoreG) * colorFactor
        currentCoreB += (targetPalette.coreB - currentCoreB) * colorFactor

        // Visual micro-shake decay
        if (hapticShakeAmp > 0.04f) {
            hapticShakePhase += dt * 78f
            shakeX = sin(hapticShakePhase) * hapticShakeAmp
            shakeY = cos(hapticShakePhase * 1.15f) * (hapticShakeAmp * 0.65f)
            hapticShakeAmp *= exp(-24f * dt)
        } else {
            hapticShakeAmp = 0f
            shakeX = 0f
            shakeY = 0f
        }

        // Responsive Architectural Scaling & Inverse-Kinematics Joint Coupling
        sceneScale = max(0.62f, min(min(viewportW / 440f, viewportH / 680f), 1.32f))
        centerX = viewportW * 0.48f + shakeX
        deskY = viewportH * 0.75f + shakeY

        pullRatio = max(-0.1f, pullY) / MAX_PULL_Y
        swayRatio = swayX / MAX_SWAY_X

        val ikDipY = (pullRatio * 14f + standSwitchPulse * 10f) * sceneScale
        val ikFlexX = (pullRatio * 8f + swayRatio * 6f) * sceneScale

        baseOriginX = centerX - 46f * sceneScale
        baseOriginY = deskY

        lowerJointX = centerX - 114f * sceneScale - ikFlexX * 0.85f
        lowerJointY = deskY - 144f * sceneScale + ikDipY * 0.65f

        upperJointX = centerX - 24f * sceneScale + ikFlexX * 0.65f
        upperJointY = deskY - 284f * sceneScale + ikDipY

        val ropeCoupledTilt = pullRatio * 0.24f - swayRatio * 0.11f
        effectiveShadeAngle = (baseShadeAngle + ropeCoupledTilt).coerceIn(
            MIN_SHADE_ANGLE - 0.08f,
            MAX_SHADE_ANGLE + 0.12f
        )

        val cosA = cos(effectiveShadeAngle)
        val sinA = sin(effectiveShadeAngle)

        // Centered Flexible Bezier Pull Cord anchored at exact horizontal midpoint (46, 21)
        val rimLocalX = 46f * sceneScale
        val rimLocalY = 21f * sceneScale
        cordTopX = upperJointX + cosA * rimLocalX - sinA * rimLocalY
        cordTopY = upperJointY + sinA * rimLocalX + cosA * rimLocalY

        val cordLength = 136f * sceneScale + pullY
        val motionDamp = min(1f, abs(pullRatio) + abs(effectiveTiltX) * 1.5f)
        val idleAmbientSway =
            sin(nowSeconds * 2.2f) * (1.8f * sceneScale) * (1f - motionDamp)
        val totalSwayX = swayX + idleAmbientSway

        cordBottomX = cordTopX + totalSwayX
        cordBottomY = cordTopY + cordLength

        val lagFactor = if (dragMode == DragMode.CORD) 0.34f else 0.56f
        cordCtrlX = cordTopX + totalSwayX * lagFactor
        cordCtrlY = cordTopY + cordLength * 0.52f

        beadHitRadius = max(32f, 28f * sceneScale)

        // Lampshade hit circle
        val shadeLocalX = 46f * sceneScale
        val shadeLocalY = 4f * sceneScale
        shadeHitX = upperJointX + cosA * shadeLocalX - sinA * shadeLocalY
        shadeHitY = upperJointY + sinA * shadeLocalX + cosA * shadeLocalY
        shadeHitRadius = 68f * sceneScale

        // Capacitive AUTO pill sensor hit rect (matches stand-specific y offset)
        val autoOffsetY = when (activeStand) {
            LampStandArchitecture.TOLOMEO_CANTILEVER -> 12f
            LampStandArchitecture.STUDIO_MONOPOD -> 11f
            LampStandArchitecture.PRECISION_GIMBAL -> 14f
        }
        autoPillX = baseOriginX
        autoPillY = baseOriginY - autoOffsetY * sceneScale
        autoPillW = 64f * sceneScale + 18f
        autoPillH = 18.5f * sceneScale + 16f

        // Advance dust motes deterministically (zero allocations)
        val frameScale = dt * 60f
        if (activeBeam > 0.01f) {
            for (i in dustMotes.indices) {
                val m = dustMotes[i]
                m.u += m.vx * frameScale
                m.v += m.vy * frameScale
                if (m.u < 0f) m.u += 1f
                if (m.u > 1f) m.u -= 1f
                if (m.v < 0f) m.v += 1f
            }
        } else if (easedSun > 0.01f) {
            for (i in dustMotes.indices step 2) {
                val m = dustMotes[i]
                m.u += m.vx * frameScale
                m.v += m.vy * frameScale
                if (m.u < 0.03f) m.u = 0.97f
                if (m.u > 0.97f) m.u = 0.03f
                if (m.v < 0.04f) m.v = 0.92f
            }
        }
    }

    fun onPointerDown(x: Float, y: Float) {
        pointerDownX = x
        pointerDownY = y

        if (isNearPullCord(x, y)) {
            dragMode = DragMode.CORD
            dragStartX = x
            dragStartY = y
            dragStartPullY = pullY
            dragStartSwayX = swayX
            toggledOnCurrentDrag = false
            lastBeadStep = max(0, floor(pullY / 22f).toInt())
            pullVelY = 0f
            swayVelX = 0f
        } else if (isNearShade(x, y)) {
            dragMode = DragMode.SHADE
            dragStartX = x
            dragStartY = y
            dragStartShadeAngle = baseShadeAngle
            lastShadeDetent = (baseShadeAngle / 0.13f).roundToInt()
            shadeAngleVel = 0f
        } else {
            dragMode = DragMode.NONE
        }
    }

    fun onPointerMove(x: Float, y: Float, callbacks: LampInteractionCallbacks) {
        when (dragMode) {
            DragMode.CORD -> {
                val dy = y - dragStartY
                val dx = x - dragStartX
                pullY = (dragStartPullY + dy).coerceIn(-14f, MAX_PULL_Y)
                swayX = (dragStartSwayX + dx).coerceIn(-MAX_SWAY_X, MAX_SWAY_X)

                val beadStep = max(0, floor(pullY / 22f).toInt())
                if (beadStep != lastBeadStep && pullY < PULL_THRESHOLD) {
                    lastBeadStep = beadStep
                    callbacks.onTriggerHaptic(HapticEvent.BEAD_TICK, 0.9f)
                }

                if (pullY >= PULL_THRESHOLD && !toggledOnCurrentDrag) {
                    toggledOnCurrentDrag = true
                    callbacks.onTriggerHaptic(HapticEvent.TOGGLE_SWITCH, 3.2f)
                    callbacks.onToggleByPullCord()
                }
            }
            DragMode.SHADE -> {
                val dy = y - dragStartY
                val dx = x - dragStartX
                val nextAngle = (dragStartShadeAngle + dy * 0.0045f - dx * 0.0025f)
                    .coerceIn(MIN_SHADE_ANGLE, MAX_SHADE_ANGLE)
                shadeAngleVel = (nextAngle - baseShadeAngle) * 18f
                baseShadeAngle = nextAngle

                val detentStep = (baseShadeAngle / 0.13f).roundToInt()
                if (detentStep != lastShadeDetent) {
                    lastShadeDetent = detentStep
                    callbacks.onTriggerHaptic(HapticEvent.SHADE_DETENT, 0.75f)
                }
                swayVelX += dx * 0.08f
            }
            DragMode.NONE -> Unit
        }
    }

    fun onPointerUp(x: Float, y: Float, isDarkMode: Boolean, callbacks: LampInteractionCallbacks) {
        val movedDist = hypot(x - pointerDownX, y - pointerDownY)
        when (dragMode) {
            DragMode.CORD -> {
                dragMode = DragMode.NONE
                if (movedDist < 10f && !toggledOnCurrentDrag) {
                    pullY = PULL_THRESHOLD + 8f
                    pullVelY = 110f
                    callbacks.onTriggerHaptic(HapticEvent.TOGGLE_SWITCH, 3.2f)
                    callbacks.onToggleByPullCord()
                }
            }
            DragMode.SHADE -> {
                dragMode = DragMode.NONE
                if (movedDist < 10f && isDarkMode) {
                    callbacks.onTriggerHaptic(HapticEvent.SELECTION, 1.4f)
                    callbacks.onCycleNeonPalette()
                }
            }
            DragMode.NONE -> {
                if (movedDist < 12f && isInAutoPill(x, y)) {
                    callbacks.onTriggerHaptic(HapticEvent.SELECTION, 1.4f)
                    callbacks.onToggleAutoSensor()
                }
            }
        }
    }

    fun onPointerCancel() {
        dragMode = DragMode.NONE
    }

    private fun isNearPullCord(px: Float, py: Float): Boolean {
        val dBead = hypot(px - cordBottomX, py - cordBottomY)
        if (dBead <= beadHitRadius) return true
        return distToQuadraticBezier(
            px, py,
            cordTopX, cordTopY,
            cordCtrlX, cordCtrlY,
            cordBottomX, cordBottomY
        ) <= 24f
    }

    private fun isNearShade(px: Float, py: Float): Boolean {
        return hypot(px - shadeHitX, py - shadeHitY) <= shadeHitRadius
    }

    private fun isInAutoPill(px: Float, py: Float): Boolean {
        return abs(px - autoPillX) <= autoPillW * 0.5f &&
            abs(py - autoPillY) <= autoPillH * 0.5f
    }

    private fun distToQuadraticBezier(
        px: Float, py: Float,
        p0x: Float, p0y: Float,
        p1x: Float, p1y: Float,
        p2x: Float, p2y: Float
    ): Float {
        var minDist = Float.POSITIVE_INFINITY
        var prevX = p0x
        var prevY = p0y
        val steps = 12
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val inv = 1f - t
            val currX = inv * inv * p0x + 2f * inv * t * p1x + t * t * p2x
            val currY = inv * inv * p0y + 2f * inv * t * p1y + t * t * p2y
            val dx = currX - prevX
            val dy = currY - prevY
            val lenSq = dx * dx + dy * dy
            var proj = if (lenSq == 0f) 0f else ((px - prevX) * dx + (py - prevY) * dy) / lenSq
            proj = proj.coerceIn(0f, 1f)
            val d = hypot(px - (prevX + proj * dx), py - (prevY + proj * dy))
            if (d < minDist) minDist = d
            prevX = currX
            prevY = currY
        }
        return minDist
    }
}

internal fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t

internal fun radToDeg(rad: Float): Float = rad * (180f / PI.toFloat())

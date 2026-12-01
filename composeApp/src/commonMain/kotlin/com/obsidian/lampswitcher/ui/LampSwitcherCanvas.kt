package com.obsidian.lampswitcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.obsidian.lampswitcher.state.LampInteractionCallbacks
import com.obsidian.lampswitcher.state.LampPhysicsEngine
import com.obsidian.lampswitcher.state.LampStandArchitecture
import com.obsidian.lampswitcher.state.LampThemeStateHolder
import com.obsidian.lampswitcher.state.ThemeOverride
import com.obsidian.lampswitcher.state.lerpFloat
import com.obsidian.lampswitcher.state.radToDeg
import com.obsidian.lampswitcher.theme.ObsidianTokens
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Reusable pre-allocated Path scratchpad to guarantee zero heap allocations inside
 * the 60/120fps Compose Canvas draw loop.
 */
private class LampCanvasScratch {
    val shadowPath = Path()
    val conePath = Path()
    val cablePath = Path()
    val beamPath = Path()
    val coilPath = Path()
    val cylinderPath = Path()
    val archPath = Path()
    val archHighlightPath = Path()
    val cordPath = Path()
    val domeAuraPath = Path()
    val domeBodyPath = Path()
    val domeHighlightPath = Path()
    val yokePath = Path()
    val sunRayPath = Path()

    var cachedAutoScaleKey: Int = -1
    var cachedAutoLayout: TextLayoutResult? = null
}

@Composable
fun LampSwitcherCanvas(
    state: LampThemeStateHolder,
    engine: LampPhysicsEngine,
    callbacks: LampInteractionCallbacks,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val textMeasurer = rememberTextMeasurer()
    val scratch = remember { LampCanvasScratch() }

    val latestCallbacks by rememberUpdatedState(callbacks)
    var viewportWidthDp = remember { 400f }
    var viewportHeightDp = remember { 800f }
    var frameTick by remember { mutableLongStateOf(0L) }

    // Deterministic 60/120fps frame loop synchronized to display vsync
    LaunchedEffect(engine, state) {
        var firstFrameNanos = 0L
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (firstFrameNanos == 0L) {
                    firstFrameNanos = frameNanos
                    lastFrameNanos = frameNanos
                }
                val dt = ((frameNanos - lastFrameNanos) / 1_000_000_000.0).toFloat()
                val nowSeconds = ((frameNanos - firstFrameNanos) / 1_000_000_000.0).toFloat()
                lastFrameNanos = frameNanos

                engine.step(
                    dtRaw = dt,
                    nowSeconds = nowSeconds,
                    widthDp = viewportWidthDp,
                    heightDp = viewportHeightDp,
                    isDarkMode = state.isDarkMode,
                    targetPalette = state.neonPalette,
                    activeStand = state.activeStand
                )
                state.updateCordTelemetry(engine.pullY, engine.pullRatio.coerceIn(0f, 1f))
                frameTick = frameNanos
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { intSize ->
                if (density > 0f && intSize.width > 0 && intSize.height > 0) {
                    viewportWidthDp = intSize.width / density
                    viewportHeightDp = intSize.height / density
                }
            }
            .pointerInput(engine, density) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val invDensity = if (density > 0f) 1f / density else 1f
                    val startX = down.position.x * invDensity
                    val startY = down.position.y * invDensity
                    engine.onPointerDown(startX, startY)

                    var lastX = startX
                    var lastY = startY
                    var pointerActive = true
                    while (pointerActive) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                        if (change == null) {
                            engine.onPointerCancel()
                            break
                        }
                        lastX = change.position.x * invDensity
                        lastY = change.position.y * invDensity

                        when {
                            event.type == PointerEventType.Move && change.pressed -> {
                                if (engine.dragMode != com.obsidian.lampswitcher.state.DragMode.NONE) {
                                    change.consume()
                                }
                                engine.onPointerMove(lastX, lastY, latestCallbacks)
                            }
                            !change.pressed -> {
                                engine.onPointerUp(
                                    x = lastX,
                                    y = lastY,
                                    isDarkMode = state.isDarkMode,
                                    callbacks = latestCallbacks
                                )
                                pointerActive = false
                            }
                        }
                    }
                }
            }
    ) {
        // Read frameTick so Compose invalidates the draw phase every vsync without recomposing
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        // Render in logical dp coordinates for 100% parity with HTML CSS px & SwiftUI pt
        scale(scaleX = density, scaleY = density, pivot = Offset.Zero) {
            val w = engine.viewportW
            val h = engine.viewportH
            val s = engine.sceneScale
            val darkT = engine.darkTransition
            val sunT = engine.easedSun
            val beamT = engine.activeBeam
            val nowSec = engine.elapsedSeconds

            val r = engine.currentR.roundToInt().coerceIn(0, 255)
            val g = engine.currentG.roundToInt().coerceIn(0, 255)
            val b = engine.currentB.roundToInt().coerceIn(0, 255)
            val cr = engine.currentCoreR.roundToInt().coerceIn(0, 255)
            val cg = engine.currentCoreG.roundToInt().coerceIn(0, 255)
            val cb = engine.currentCoreB.roundToInt().coerceIn(0, 255)

            // 1. Studio Sky/Wall, Solar Disc & Tabletop
            drawStudioBackdropAndDesk(
                scratch = scratch,
                nowSec = nowSec,
                w = w,
                h = h,
                centerX = engine.centerX,
                deskY = engine.deskY,
                scale = s,
                darkT = darkT,
                sunT = sunT,
                sunX = engine.sunX,
                sunY = engine.sunY,
                beamT = beamT,
                r = r, g = g, b = b,
                baseOriginX = engine.baseOriginX,
                baseOriginY = engine.baseOriginY,
                shadeAngle = engine.effectiveShadeAngle
            )

            // 2. Dark Mode Volumetric Neon Cone & Twinkling Dust Motes
            if (beamT > 0.01f) {
                drawDarkModeNeonCone(
                    scratch = scratch,
                    engine = engine,
                    nowSec = nowSec,
                    w = w,
                    deskY = engine.deskY,
                    scale = s,
                    upperX = engine.upperJointX,
                    upperY = engine.upperJointY,
                    shadeAngle = engine.effectiveShadeAngle,
                    beamT = beamT,
                    r = r, g = g, b = b
                )
            }

            // 3. Selected Flagship Stand Architecture (1, 2, or 3)
            val isAutoActive = state.themeOverride == ThemeOverride.AUTO
            when (state.activeStand) {
                LampStandArchitecture.TOLOMEO_CANTILEVER -> drawTolomeoStand(
                    scratch = scratch,
                    textMeasurer = textMeasurer,
                    scale = s,
                    darkT = darkT,
                    beamT = beamT,
                    baseX = engine.baseOriginX,
                    baseY = engine.baseOriginY,
                    lowerX = engine.lowerJointX,
                    lowerY = engine.lowerJointY,
                    upperX = engine.upperJointX,
                    upperY = engine.upperJointY,
                    pullRatio = engine.pullRatio,
                    isAutoActive = isAutoActive,
                    r = r, g = g, b = b
                )
                LampStandArchitecture.STUDIO_MONOPOD -> drawMonopodStand(
                    scratch = scratch,
                    textMeasurer = textMeasurer,
                    scale = s,
                    darkT = darkT,
                    beamT = beamT,
                    baseX = engine.baseOriginX,
                    baseY = engine.baseOriginY,
                    upperX = engine.upperJointX,
                    upperY = engine.upperJointY,
                    pullRatio = engine.pullRatio,
                    swayRatio = engine.swayRatio,
                    isAutoActive = isAutoActive,
                    r = r, g = g, b = b
                )
                LampStandArchitecture.PRECISION_GIMBAL -> drawGimbalStand(
                    scratch = scratch,
                    textMeasurer = textMeasurer,
                    scale = s,
                    darkT = darkT,
                    beamT = beamT,
                    baseX = engine.baseOriginX,
                    baseY = engine.baseOriginY,
                    lowerX = engine.lowerJointX,
                    lowerY = engine.lowerJointY,
                    upperX = engine.upperJointX,
                    upperY = engine.upperJointY,
                    isAutoActive = isAutoActive,
                    r = r, g = g, b = b
                )
            }

            // 4. Centered Flexible Catenary Bezier Beaded Brass Pull Cord
            drawFlexiblePullChain(
                scratch = scratch,
                topX = engine.cordTopX,
                topY = engine.cordTopY,
                ctrlX = engine.cordCtrlX,
                ctrlY = engine.cordCtrlY,
                bottomX = engine.cordBottomX,
                bottomY = engine.cordBottomY,
                scale = s,
                darkT = darkT,
                beamT = beamT,
                r = r, g = g, b = b
            )

            // 5. Rounded Mid-Century Bell-Dome Lampshade
            drawRoundedBellDome(
                scratch = scratch,
                pivotX = engine.upperJointX,
                pivotY = engine.upperJointY,
                angleRad = engine.effectiveShadeAngle,
                scale = s,
                darkT = darkT,
                sunT = sunT,
                beamT = beamT,
                r = r, g = g, b = b,
                cr = cr, cg = cg, cb = cb,
                withGimbalYoke = state.activeStand == LampStandArchitecture.PRECISION_GIMBAL
            )

            // 6. Full-Area Volumetric Golden-Amber Sun Rays (Light Mode)
            if (sunT > 0.01f) {
                drawFullAreaSunRays(
                    scratch = scratch,
                    engine = engine,
                    nowSec = nowSec,
                    w = w,
                    h = h,
                    scale = s,
                    sunT = sunT,
                    sunX = engine.sunX,
                    sunY = engine.sunY
                )
            }
        }
    }
}

private fun lerpColorRgb(
    lightRgb: Triple<Float, Float, Float>,
    darkRgb: Triple<Float, Float, Float>,
    darkT: Float
): Color {
    val rr = lerpFloat(lightRgb.first, darkRgb.first, darkT).roundToInt().coerceIn(0, 255)
    val gg = lerpFloat(lightRgb.second, darkRgb.second, darkT).roundToInt().coerceIn(0, 255)
    val bb = lerpFloat(lightRgb.third, darkRgb.third, darkT).roundToInt().coerceIn(0, 255)
    return Color(rr, gg, bb)
}

private fun rgba(r: Int, g: Int, b: Int, alpha: Float): Color =
    Color(r, g, b, (alpha.coerceIn(0f, 1f) * 255f).roundToInt())

// =========================================================================
// STUDIO BACKDROP, SOLAR DISC & ARCHITECTURAL DESK SURFACE
// =========================================================================
private fun DrawScope.drawStudioBackdropAndDesk(
    scratch: LampCanvasScratch,
    nowSec: Float,
    w: Float,
    h: Float,
    centerX: Float,
    deskY: Float,
    scale: Float,
    darkT: Float,
    sunT: Float,
    sunX: Float,
    sunY: Float,
    beamT: Float,
    r: Int, g: Int, b: Int,
    baseOriginX: Float,
    baseOriginY: Float,
    shadeAngle: Float
) {
    val dayT = 1f - darkT

    // Wall vertical gradient
    val topCol = lerpColorRgb(ObsidianTokens.LightWallTop, ObsidianTokens.DarkWallTop, darkT)
    val midCol = lerpColorRgb(ObsidianTokens.LightWallMid, ObsidianTokens.DarkWallMid, darkT)
    val horCol = lerpColorRgb(ObsidianTokens.LightWallHorizon, ObsidianTokens.DarkWallHorizon, darkT)

    drawRect(
        brush = Brush.verticalGradient(
            0f to topCol,
            0.55f to midCol,
            1f to horCol,
            startY = 0f,
            endY = max(deskY, 1f)
        ),
        topLeft = Offset.Zero,
        size = Size(w, deskY)
    )

    // Morning daylight soft vignette
    if (dayT > 0.01f) {
        val vigRadius = max(max(w, h) * 0.92f, 1f)
        drawRect(
            brush = Brush.radialGradient(
                0f to Color.Transparent,
                0.35f to Color.Transparent,
                1f to rgba(115, 134, 158, 0.24f * dayT),
                center = Offset(w * 0.5f, h * 0.45f),
                radius = vigRadius
            ),
            topLeft = Offset.Zero,
            size = Size(w, deskY)
        )
    }

    // Radiant Solar Disc & Corona (Light Mode)
    if (sunT > 0.005f) {
        val sunAlpha = min(1f, sunT * 1.25f)
        val pulse = 1f + sin(nowSec * 1.8f) * 0.025f
        val sunCenter = Offset(sunX, sunY)

        // Wide sky glow
        val skyRadius = max(max(w, h) * 0.68f * pulse, 1f)
        drawRect(
            brush = Brush.radialGradient(
                0f to rgba(255, 244, 204, 0.82f * sunAlpha),
                0.28f to rgba(255, 210, 115, 0.42f * sunAlpha),
                0.62f to rgba(255, 190, 95, 0.14f * sunAlpha),
                1f to rgba(255, 190, 95, 0f),
                center = sunCenter,
                radius = skyRadius
            ),
            topLeft = Offset.Zero,
            size = Size(w, deskY)
        )

        // Outer halo ring
        val haloOuter = max(68f * scale * pulse * 1.22f, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                0.55f to rgba(255, 215, 120, 0f),
                0.78f to rgba(255, 200, 85, 0.38f * sunAlpha),
                1f to rgba(255, 215, 120, 0f),
                center = sunCenter,
                radius = haloOuter
            ),
            radius = haloOuter,
            center = sunCenter
        )

        // Corona
        val coronaR = max(48f * scale * pulse, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                0f to rgba(255, 253, 245, 0.98f * sunAlpha),
                0.42f to rgba(255, 232, 158, 0.85f * sunAlpha),
                0.78f to rgba(255, 184, 48, 0.38f * sunAlpha),
                1f to rgba(255, 184, 48, 0f),
                center = sunCenter,
                radius = coronaR
            ),
            radius = coronaR,
            center = sunCenter
        )

        // Hot solar core
        val coreR = max(20f * scale, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                0f to rgba(255, 255, 255, sunAlpha),
                0.75f to rgba(255, 251, 230, 0.98f * sunAlpha),
                1f to rgba(255, 224, 130, 0.92f * sunAlpha),
                center = Offset(sunX - 3f * scale, sunY - 3f * scale),
                radius = coreR
            ),
            radius = coreR,
            center = sunCenter
        )
    }

    // Architectural Desk Plane
    val deskStart = deskY - 8f * scale
    val deskTopCol = lerpColorRgb(ObsidianTokens.LightDeskTop, ObsidianTokens.DarkDeskTop, darkT)
    val deskBotCol = lerpColorRgb(ObsidianTokens.LightDeskBottom, ObsidianTokens.DarkDeskBottom, darkT)
    drawRect(
        brush = Brush.verticalGradient(
            0f to deskTopCol,
            0.5f to deskBotCol,
            1f to deskBotCol,
            startY = deskStart,
            endY = max(h, deskStart + 1f)
        ),
        topLeft = Offset(0f, deskStart),
        size = Size(w, max(0f, h - deskStart))
    )

    // Desk horizon edge bevel
    drawLine(
        color = if (darkT > 0.5f) rgba(255, 255, 255, 0.08f * darkT) else rgba(71, 62, 50, 0.18f * dayT),
        start = Offset(0f, deskStart),
        end = Offset(w, deskStart),
        strokeWidth = 1.2f
    )

    // Dynamic Directional Sun Shadow & Warm Sun Pool on Desk (Light Mode)
    if (dayT > 0.01f) {
        val dx = baseOriginX - sunX
        val dy = max(40f, baseOriginY - sunY)
        val lenFactor = lerpFloat(2.2f, 1.05f, sunT)
        val reachX = max(76f * scale, (dx / dy) * 195f * scale * lenFactor)
        val reachY = lerpFloat(22f, 36f, sunT) * scale
        val strength = lerpFloat(0.14f, 0.24f, sunT) * dayT

        scratch.shadowPath.reset()
        scratch.shadowPath.moveTo(baseOriginX - 56f * scale, deskY + 4f * scale)
        scratch.shadowPath.lineTo(baseOriginX + 56f * scale, deskY - 2f * scale)
        scratch.shadowPath.lineTo(baseOriginX + reachX + 44f * scale, deskY + reachY - 8f * scale)
        scratch.shadowPath.lineTo(baseOriginX + reachX - 36f * scale, deskY + reachY + 18f * scale)
        scratch.shadowPath.close()

        drawPath(
            path = scratch.shadowPath,
            brush = Brush.linearGradient(
                0f to rgba(30, 35, 45, strength),
                0.55f to rgba(45, 50, 62, strength * 0.45f),
                1f to rgba(45, 50, 62, 0f),
                start = Offset(baseOriginX, deskY),
                end = Offset(baseOriginX + reachX, deskY + reachY)
            )
        )

        val sunDeskX = baseOriginX + reachX * 0.78f + 75f * scale
        val sunDeskY = deskY + 14f * scale
        val poolRx = max(245f * scale, 1f)
        val poolRy = max(34f * scale, 1f)
        drawOval(
            brush = Brush.radialGradient(
                0f to rgba(255, 245, 210, 0.65f * sunT * dayT),
                0.55f to rgba(255, 224, 155, 0.28f * sunT * dayT),
                1f to rgba(255, 224, 155, 0f),
                center = Offset(sunDeskX, sunDeskY),
                radius = poolRx
            ),
            topLeft = Offset(sunDeskX - poolRx, sunDeskY - poolRy),
            size = Size(poolRx * 2f, poolRy * 2f)
        )
    }

    // Neon Desk Pool in Dark Mode
    if (beamT > 0.01f) {
        val aimShift = (shadeAngle + 0.38f) * 190f * scale
        val poolX = centerX + 76f * scale - aimShift
        val poolY = deskY + 12f * scale
        val poolRx = max(215f * scale, 1f)
        val poolRy = max(34f * scale, 1f)
        drawOval(
            brush = Brush.radialGradient(
                0f to rgba(r, g, b, 0.36f * beamT),
                0.45f to rgba(r, g, b, 0.13f * beamT),
                1f to rgba(r, g, b, 0f),
                center = Offset(poolX, poolY),
                radius = poolRx
            ),
            topLeft = Offset(poolX - poolRx, poolY - poolRy),
            size = Size(poolRx * 2f, poolRy * 2f)
        )
    }

    // Contact Ambient Occlusion Under Lamp Base
    val aoRx = max(96f * scale, 1f)
    val aoRy = max(18f * scale, 1f)
    val aoY = deskY + 5f * scale
    val aoAlpha = lerpFloat(0.28f, 0.72f, darkT)
    drawOval(
        brush = Brush.radialGradient(
            0f to rgba(0, 0, 0, aoAlpha),
            0.6f to rgba(0, 0, 0, aoAlpha * 0.35f),
            1f to rgba(0, 0, 0, 0f),
            center = Offset(baseOriginX, aoY),
            radius = aoRx
        ),
        topLeft = Offset(baseOriginX - aoRx, aoY - aoRy),
        size = Size(aoRx * 2f, aoRy * 2f)
    )
}

// =========================================================================
// DARK MODE VOLUMETRIC NEON CONE & DUST MOTES
// =========================================================================
private fun DrawScope.drawDarkModeNeonCone(
    scratch: LampCanvasScratch,
    engine: LampPhysicsEngine,
    nowSec: Float,
    w: Float,
    deskY: Float,
    scale: Float,
    upperX: Float,
    upperY: Float,
    shadeAngle: Float,
    beamT: Float,
    r: Int, g: Int, b: Int
) {
    val cosA = cos(shadeAngle)
    val sinA = sin(shadeAngle)

    val leftLocalX = 8f * scale
    val leftLocalY = 22f * scale
    val rightLocalX = 86f * scale
    val rightLocalY = 20f * scale

    val tlX = upperX + cosA * leftLocalX - sinA * leftLocalY
    val tlY = upperY + sinA * leftLocalX + cosA * leftLocalY
    val trX = upperX + cosA * rightLocalX - sinA * rightLocalY
    val trY = upperY + sinA * rightLocalX + cosA * rightLocalY

    val beamNormalAngle = shadeAngle + (PI.toFloat() * 0.5f)
    val midTopX = (tlX + trX) * 0.5f
    val midTopY = (tlY + trY) * 0.5f
    val dropDist = max(120f * scale, (deskY + 14f * scale) - midTopY)
    val centerAimX = midTopX + cos(beamNormalAngle) * dropDist * 1.15f

    val blX = max(12f, centerAimX - 175f * scale)
    val brX = min(w - 12f, centerAimX + 195f * scale)
    val bottomY = deskY + 14f * scale

    scratch.conePath.reset()
    scratch.conePath.moveTo(tlX, tlY)
    scratch.conePath.lineTo(trX, trY)
    scratch.conePath.lineTo(brX, bottomY)
    scratch.conePath.lineTo(blX, bottomY)
    scratch.conePath.close()

    drawPath(
        path = scratch.conePath,
        brush = Brush.linearGradient(
            0f to rgba(r, g, b, 0.48f * beamT),
            0.45f to rgba(r, g, b, 0.19f * beamT),
            0.85f to rgba(r, g, b, 0.05f * beamT),
            1f to rgba(r, g, b, 0f),
            start = Offset(midTopX, midTopY),
            end = Offset(centerAimX, bottomY)
        )
    )

    clipPath(scratch.conePath) {
        val motes = engine.dustMotes
        for (i in motes.indices) {
            val m = motes[i]
            val rowY = lerpFloat(tlY + 8f * scale, bottomY - 6f * scale, m.v)
            val minX = lerpFloat(tlX, blX, m.v)
            val maxX = lerpFloat(trX, brX, m.v)
            val px = lerpFloat(minX, maxX, m.u)
            val twinkle = 0.35f + 0.65f * sin(nowSec * 2.4f + m.phase)
            drawCircle(
                color = rgba(255, 255, 255, 0.78f * twinkle * beamT),
                radius = m.radius * scale,
                center = Offset(px, rowY)
            )
        }
    }
}

// =========================================================================
// DESIGN 1: TOLOMEO CANTILEVER ARCHITECT STAND
// =========================================================================
private fun DrawScope.drawTolomeoStand(
    scratch: LampCanvasScratch,
    textMeasurer: TextMeasurer,
    scale: Float,
    darkT: Float,
    beamT: Float,
    baseX: Float,
    baseY: Float,
    lowerX: Float,
    lowerY: Float,
    upperX: Float,
    upperY: Float,
    pullRatio: Float,
    isAutoActive: Boolean,
    r: Int, g: Int, b: Int
) {
    val dayT = 1f - darkT
    val isDark = darkT > 0.5f

    // Braided Rear Power Cord
    scratch.cablePath.reset()
    scratch.cablePath.moveTo(baseX - 64f * scale, baseY - 6f * scale)
    scratch.cablePath.cubicTo(
        baseX - 104f * scale, baseY - 4f * scale,
        baseX - 122f * scale, baseY + 8f * scale,
        baseX - 160f * scale, baseY + 6f * scale
    )
    drawPath(
        path = scratch.cablePath,
        color = if (isDark) ObsidianTokens.ObsidianCableTolomeo else ObsidianTokens.Slate600,
        style = Stroke(width = 3f * scale, cap = StrokeCap.Round)
    )

    fun drawTaperedBeam(p1x: Float, p1y: Float, p2x: Float, p2y: Float, w1: Float, w2: Float) {
        val ang = atan2(p2y - p1y, p2x - p1x)
        val nx = -sin(ang)
        val ny = cos(ang)

        val grad = if (isDark) {
            Brush.linearGradient(
                0f to ObsidianTokens.Slate600,
                0.45f to ObsidianTokens.ObsidianArmMid,
                1f to ObsidianTokens.ObsidianMetalLower,
                start = Offset(p1x + nx * w1, p1y + ny * w1),
                end = Offset(p1x - nx * w1, p1y - ny * w1)
            )
        } else {
            Brush.linearGradient(
                0f to ObsidianTokens.Slate50,
                0.42f to ObsidianTokens.Slate400,
                1f to ObsidianTokens.Slate600,
                start = Offset(p1x + nx * w1, p1y + ny * w1),
                end = Offset(p1x - nx * w1, p1y - ny * w1)
            )
        }

        scratch.beamPath.reset()
        scratch.beamPath.moveTo(p1x + nx * w1 * 0.5f, p1y + ny * w1 * 0.5f)
        scratch.beamPath.lineTo(p2x + nx * w2 * 0.5f, p2y + ny * w2 * 0.5f)
        scratch.beamPath.lineTo(p2x - nx * w2 * 0.5f, p2y - ny * w2 * 0.5f)
        scratch.beamPath.lineTo(p1x - nx * w1 * 0.5f, p1y - ny * w1 * 0.5f)
        scratch.beamPath.close()
        drawPath(path = scratch.beamPath, brush = grad)

        // Machined chamfer highlight
        drawLine(
            color = if (isDark) Color(0x29FFFFFF) else Color(0xA6FFFFFF),
            start = Offset(p1x + nx * w1 * 0.32f, p1y + ny * w1 * 0.32f),
            end = Offset(p2x + nx * w2 * 0.32f, p2y + ny * w2 * 0.32f),
            strokeWidth = 1.1f * scale
        )
    }

    val stemTopX = baseX
    val stemTopY = baseY - 26f * scale
    drawTaperedBeam(baseX, baseY - 12f * scale, stemTopX, stemTopY, 16f * scale, 14f * scale)
    drawTaperedBeam(stemTopX, stemTopY, lowerX, lowerY, 13.5f * scale, 11f * scale)
    drawTaperedBeam(lowerX, lowerY, upperX, upperY, 11f * scale, 8.8f * scale)

    // Exposed Internal Tension Cable & Helical Spring along Upper Arm
    val armAng = atan2(upperY - lowerY, upperX - lowerX)
    val offX = -sin(armAng) * (9f * scale)
    val offY = cos(armAng) * (9f * scale)
    val cStartX = lowerX + offX
    val cStartY = lowerY + offY
    val cEndX = upperX + offX * 0.85f
    val cEndY = upperY + offY * 0.85f

    drawLine(
        color = ObsidianTokens.BrassMid,
        start = Offset(cStartX, cStartY),
        end = Offset(cEndX, cEndY),
        strokeWidth = 1.5f * scale
    )

    val coilStartT = 0.25f
    val coilEndT = 0.52f + pullRatio * 0.08f
    val coils = 7
    scratch.coilPath.reset()
    for (i in 0..(coils * 2)) {
        val u = i.toFloat() / (coils * 2)
        val t = lerpFloat(coilStartT, coilEndT, u)
        val side = (if (i % 2 == 0) 1f else -1f) * (3.2f * scale)
        val px = lerpFloat(cStartX, cEndX, t) - sin(armAng) * side
        val py = lerpFloat(cStartY, cEndY, t) + cos(armAng) * side
        if (i == 0) scratch.coilPath.moveTo(px, py) else scratch.coilPath.lineTo(px, py)
    }
    drawPath(
        path = scratch.coilPath,
        color = if (isDark) ObsidianTokens.Slate300 else ObsidianTokens.Slate700,
        style = Stroke(width = 2.0f * scale, cap = StrokeCap.Round)
    )

    // Circular Weighted Desk Base
    val discGrad = if (isDark) {
        Brush.linearGradient(
            0f to ObsidianTokens.ObsidianArmMid,
            0.5f to ObsidianTokens.ObsidianBaseMid,
            1f to ObsidianTokens.ObsidianMetalBase,
            start = Offset(baseX - 76f * scale, baseY - 16f * scale),
            end = Offset(baseX + 76f * scale, baseY + 6f * scale)
        )
    } else {
        Brush.linearGradient(
            0f to ObsidianTokens.Slate100,
            0.5f to ObsidianTokens.Slate400,
            1f to ObsidianTokens.Slate600,
            start = Offset(baseX - 76f * scale, baseY - 16f * scale),
            end = Offset(baseX + 76f * scale, baseY + 6f * scale)
        )
    }
    drawOval(
        brush = discGrad,
        topLeft = Offset(baseX - 76f * scale, baseY - 20f * scale),
        size = Size(152f * scale, 32f * scale)
    )

    // Glowing Perimeter Light Ring (layered halo + core for GPU-native glow)
    val ringTopLeft = Offset(baseX - 72f * scale, baseY - 20.5f * scale)
    val ringSize = Size(144f * scale, 29f * scale)
    if (beamT > 0.05f) {
        drawOval(
            color = rgba(r, g, b, 0.22f * beamT),
            topLeft = ringTopLeft,
            size = ringSize,
            style = Stroke(width = 9f * scale)
        )
        drawOval(
            color = rgba(r, g, b, 0.45f * beamT),
            topLeft = ringTopLeft,
            size = ringSize,
            style = Stroke(width = 5f * scale)
        )
        drawOval(
            color = rgba(r, g, b, 0.88f * beamT),
            topLeft = ringTopLeft,
            size = ringSize,
            style = Stroke(width = 2.4f * scale)
        )
    } else {
        drawOval(
            color = rgba(212, 175, 55, 0.75f * dayT),
            topLeft = ringTopLeft,
            size = ringSize,
            style = Stroke(width = 2.4f * scale)
        )
    }

    // Flush AUTO Touch Sensor on Base
    drawBaseAutoSensor(
        scratch = scratch,
        textMeasurer = textMeasurer,
        cx = baseX,
        cy = baseY - 12f * scale,
        scale = scale,
        darkT = darkT,
        isAutoActive = isAutoActive,
        r = r, g = g, b = b
    )

    // Precision CNC Stem, Elbow & Neck Knuckles
    drawTolomeoKnuckle(stemTopX, stemTopY, 9.2f * scale, scale, isDark)
    drawTolomeoKnuckle(lowerX, lowerY, 11.5f * scale, scale, isDark)
    drawTolomeoKnuckle(upperX, upperY, 9.2f * scale, scale, isDark)
}

private fun DrawScope.drawTolomeoKnuckle(
    x: Float,
    y: Float,
    jr: Float,
    scale: Float,
    isDark: Boolean
) {
    drawCircle(
        color = if (isDark) ObsidianTokens.ObsidianMetalVoid else ObsidianTokens.Slate800,
        radius = jr + 2.2f * scale,
        center = Offset(x, y)
    )
    drawCircle(
        brush = Brush.radialGradient(
            0f to ObsidianTokens.Slate50,
            0.55f to ObsidianTokens.Slate400,
            1f to ObsidianTokens.Slate700,
            center = Offset(x - 3f * scale, y - 3f * scale),
            radius = max(jr, 1f)
        ),
        radius = jr,
        center = Offset(x, y)
    )
    drawCircle(
        color = ObsidianTokens.BrassMid,
        radius = 3.4f * scale,
        center = Offset(x, y)
    )
}

// =========================================================================
// DESIGN 2: STUDIO MONOPOD MINIMALIST STAND
// =========================================================================
private fun DrawScope.drawMonopodStand(
    scratch: LampCanvasScratch,
    textMeasurer: TextMeasurer,
    scale: Float,
    darkT: Float,
    beamT: Float,
    baseX: Float,
    baseY: Float,
    upperX: Float,
    upperY: Float,
    pullRatio: Float,
    swayRatio: Float,
    isAutoActive: Boolean,
    r: Int, g: Int, b: Int
) {
    val isDark = darkT > 0.5f

    // Subtle Minimalist Rear Cable
    scratch.cablePath.reset()
    scratch.cablePath.moveTo(baseX - 54f * scale, baseY - 5f * scale)
    scratch.cablePath.quadraticTo(
        baseX - 102f * scale, baseY + 5f * scale,
        baseX - 148f * scale, baseY + 5f * scale
    )
    drawPath(
        path = scratch.cablePath,
        color = if (isDark) ObsidianTokens.ObsidianCableMonopod else ObsidianTokens.Slate500,
        style = Stroke(width = 2.6f * scale, cap = StrokeCap.Round)
    )

    // Off-Center Solid Chamfered Cylinder Base
    val cylW = 112f * scale
    val cylH = 26f * scale
    val cylTopY = baseY - cylH
    val cylHalfW = cylW * 0.5f
    val bottomCenterY = baseY - 4f * scale

    val cylBodyGrad = if (isDark) {
        Brush.linearGradient(
            0f to ObsidianTokens.ObsidianCylinderTop,
            0.45f to ObsidianTokens.ObsidianMetalPanel,
            1f to ObsidianTokens.ObsidianMetalDeep,
            start = Offset(baseX - cylHalfW, cylTopY),
            end = Offset(baseX + cylHalfW, baseY)
        )
    } else {
        Brush.linearGradient(
            0f to ObsidianTokens.Slate200,
            0.45f to ObsidianTokens.Slate400,
            1f to ObsidianTokens.Slate600,
            start = Offset(baseX - cylHalfW, cylTopY),
            end = Offset(baseX + cylHalfW, baseY)
        )
    }

    // Cylinder Side Wall with elliptical bottom edge
    scratch.cylinderPath.reset()
    scratch.cylinderPath.moveTo(baseX - cylHalfW, cylTopY)
    scratch.cylinderPath.lineTo(baseX - cylHalfW, bottomCenterY)
    scratch.cylinderPath.arcTo(
        rect = Rect(
            left = baseX - cylHalfW,
            top = bottomCenterY - 11f * scale,
            right = baseX + cylHalfW,
            bottom = bottomCenterY + 11f * scale
        ),
        startAngleDegrees = 180f,
        sweepAngleDegrees = -180f,
        forceMoveTo = false
    )
    scratch.cylinderPath.lineTo(baseX + cylHalfW, cylTopY)
    scratch.cylinderPath.close()
    drawPath(path = scratch.cylinderPath, brush = cylBodyGrad)

    // Cylinder Top Deck
    val topDeckGrad = if (isDark) {
        Brush.radialGradient(
            0f to ObsidianTokens.Slate700,
            1f to ObsidianTokens.ObsidianDeckDark,
            center = Offset(baseX - 16f * scale, cylTopY - 4f * scale),
            radius = max(cylW * 0.55f, 1f)
        )
    } else {
        Brush.radialGradient(
            0f to Color.White,
            1f to ObsidianTokens.Slate300,
            center = Offset(baseX - 16f * scale, cylTopY - 4f * scale),
            radius = max(cylW * 0.55f, 1f)
        )
    }
    drawOval(
        brush = topDeckGrad,
        topLeft = Offset(baseX - cylHalfW, cylTopY - 11f * scale),
        size = Size(cylW, 22f * scale)
    )

    // Concentric CNC Groove Ring
    val grooveRx = cylW * 0.38f
    drawOval(
        color = if (isDark) Color(0x24FFFFFF) else Color(0x290F172A),
        topLeft = Offset(baseX - grooveRx, cylTopY - 8f * scale),
        size = Size(grooveRx * 2f, 16f * scale),
        style = Stroke(width = 1.2f * scale)
    )

    // Sweeping Continuous Gooseneck Arch Monopod
    val archStartX = baseX - 10f * scale
    val archStartY = cylTopY
    val ctrl1X = baseX - 115f * scale - pullRatio * 12f * scale
    val ctrl1Y = baseY - 135f * scale + pullRatio * 10f * scale
    val ctrl2X = baseX - 105f * scale + swayRatio * 8f * scale
    val ctrl2Y = upperY - 52f * scale + pullRatio * 14f * scale

    scratch.archPath.reset()
    scratch.archPath.moveTo(archStartX, archStartY)
    scratch.archPath.cubicTo(ctrl1X, ctrl1Y, ctrl2X, ctrl2Y, upperX, upperY)

    // Outer shadow depth stroke
    drawPath(
        path = scratch.archPath,
        color = if (isDark) ObsidianTokens.ObsidianMetalShaft else ObsidianTokens.Slate700,
        style = Stroke(width = 14.5f * scale, cap = StrokeCap.Round)
    )
    // Main brushed titanium arch
    drawPath(
        path = scratch.archPath,
        color = if (isDark) ObsidianTokens.ObsidianTitaniumArch else ObsidianTokens.Slate500,
        style = Stroke(width = 11.5f * scale, cap = StrokeCap.Round)
    )
    // Specular highlight spine
    scratch.archHighlightPath.reset()
    scratch.archHighlightPath.moveTo(archStartX - 3f * scale, archStartY)
    scratch.archHighlightPath.cubicTo(
        ctrl1X - 3f * scale, ctrl1Y - 2f * scale,
        ctrl2X - 2f * scale, ctrl2Y - 3f * scale,
        upperX, upperY - 3f * scale
    )
    drawPath(
        path = scratch.archHighlightPath,
        color = if (isDark) Color(0x38FFFFFF) else Color(0xBFFFFFFF),
        style = Stroke(width = 2.4f * scale, cap = StrokeCap.Round)
    )

    // Brushed Brass Base Collar
    drawOval(
        color = ObsidianTokens.BrassMid,
        topLeft = Offset(archStartX - 11f * scale, archStartY - 4.5f * scale),
        size = Size(22f * scale, 9f * scale)
    )

    // Neck Swivel Brass Collar
    drawCircle(
        brush = Brush.radialGradient(
            0f to ObsidianTokens.BrassWarmLight,
            0.55f to ObsidianTokens.BrassMid,
            1f to ObsidianTokens.BrassDark,
            center = Offset(upperX - 3f * scale, upperY - 3f * scale),
            radius = max(10f * scale, 1f)
        ),
        radius = 9.5f * scale,
        center = Offset(upperX, upperY)
    )

    // Capacitive AUTO Sensor on Cylinder Front Face
    drawBaseAutoSensor(
        scratch = scratch,
        textMeasurer = textMeasurer,
        cx = baseX,
        cy = baseY - 11f * scale,
        scale = scale,
        darkT = darkT,
        isAutoActive = isAutoActive,
        r = r, g = g, b = b
    )
}

// =========================================================================
// DESIGN 3: PRECISION GIMBAL ARCHITECT STAND
// =========================================================================
private fun DrawScope.drawGimbalStand(
    scratch: LampCanvasScratch,
    textMeasurer: TextMeasurer,
    scale: Float,
    darkT: Float,
    beamT: Float,
    baseX: Float,
    baseY: Float,
    lowerX: Float,
    lowerY: Float,
    upperX: Float,
    upperY: Float,
    isAutoActive: Boolean,
    r: Int, g: Int, b: Int
) {
    val isDark = darkT > 0.5f

    // Braided Rear Power Cable
    scratch.cablePath.reset()
    scratch.cablePath.moveTo(baseX - 56f * scale, baseY - 6f * scale)
    scratch.cablePath.cubicTo(
        baseX - 95f * scale, baseY - 4f * scale,
        baseX - 115f * scale, baseY + 8f * scale,
        baseX - 155f * scale, baseY + 6f * scale
    )
    drawPath(
        path = scratch.cablePath,
        color = if (isDark) ObsidianTokens.ObsidianCableGimbal else ObsidianTokens.Slate600,
        style = Stroke(width = 3.2f * scale, cap = StrokeCap.Round)
    )

    val strutMain = if (isDark) ObsidianTokens.ObsidianArmMid else ObsidianTokens.Slate700
    val strutHighlight = if (isDark) ObsidianTokens.Slate600 else ObsidianTokens.Slate500

    fun drawParallelStruts(p1x: Float, p1y: Float, p2x: Float, p2y: Float, offset: Float) {
        val ang = atan2(p2y - p1y, p2x - p1x)
        val nx = -sin(ang) * offset
        val ny = cos(ang) * offset

        drawLine(
            color = strutMain,
            start = Offset(p1x - nx, p1y - ny),
            end = Offset(p2x - nx, p2y - ny),
            strokeWidth = 5.6f * scale,
            cap = StrokeCap.Round
        )
        drawLine(
            color = strutHighlight,
            start = Offset(p1x + nx, p1y + ny),
            end = Offset(p2x + nx, p2y + ny),
            strokeWidth = 5.6f * scale,
            cap = StrokeCap.Round
        )
        // Center brass tension rod
        drawLine(
            color = ObsidianTokens.BrassMid,
            start = Offset(p1x, p1y),
            end = Offset(p2x, p2y),
            strokeWidth = 1.7f * scale,
            cap = StrokeCap.Round
        )
        // Machined cross-tie spacers at 0.33 and 0.67
        val spacerColor = if (isDark) ObsidianTokens.Slate400 else ObsidianTokens.Slate800
        for (idx in 0..1) {
            val t = if (idx == 0) 0.33f else 0.67f
            val mx = lerpFloat(p1x, p2x, t)
            val my = lerpFloat(p1y, p2y, t)
            drawLine(
                color = spacerColor,
                start = Offset(mx - nx * 1.15f, my - ny * 1.15f),
                end = Offset(mx + nx * 1.15f, my + ny * 1.15f),
                strokeWidth = 2.4f * scale,
                cap = StrokeCap.Round
            )
        }
    }

    val baseJointX = baseX
    val baseJointY = baseY - 16f * scale
    drawParallelStruts(baseJointX, baseJointY, lowerX, lowerY, 6.0f * scale)
    drawParallelStruts(lowerX, lowerY, upperX, upperY, 5.2f * scale)

    // Stepped Architectural Base Plinth
    val plinthGrad = if (isDark) {
        Brush.linearGradient(
            0f to ObsidianTokens.ObsidianCableTolomeo,
            0.5f to ObsidianTokens.ObsidianPlinthMid,
            1f to Color(0xFF141923),
            start = Offset(baseX - 70f * scale, baseY - 14f * scale),
            end = Offset(baseX + 70f * scale, baseY + 6f * scale)
        )
    } else {
        Brush.linearGradient(
            0f to ObsidianTokens.Slate300,
            0.45f to ObsidianTokens.Slate400,
            1f to ObsidianTokens.Slate600,
            start = Offset(baseX - 70f * scale, baseY - 14f * scale),
            end = Offset(baseX + 70f * scale, baseY + 6f * scale)
        )
    }
    drawOval(
        brush = plinthGrad,
        topLeft = Offset(baseX - 70f * scale, baseY - 18f * scale),
        size = Size(140f * scale, 30f * scale)
    )

    // Champagne-Brass Plinth Accent Ring
    drawOval(
        color = ObsidianTokens.BrassMid,
        topLeft = Offset(baseX - 64f * scale, baseY - 20f * scale),
        size = Size(128f * scale, 26f * scale),
        style = Stroke(width = 2.2f * scale)
    )

    // Upper Stepped Collar
    val collarGrad = if (isDark) {
        Brush.linearGradient(
            0f to ObsidianTokens.ObsidianCollarTop,
            1f to ObsidianTokens.ObsidianMetalPanel,
            start = Offset(baseX - 54f * scale, baseY - 22f * scale),
            end = Offset(baseX + 54f * scale, baseY - 4f * scale)
        )
    } else {
        Brush.linearGradient(
            0f to ObsidianTokens.Slate200,
            1f to ObsidianTokens.Slate500,
            start = Offset(baseX - 54f * scale, baseY - 22f * scale),
            end = Offset(baseX + 54f * scale, baseY - 4f * scale)
        )
    }
    drawOval(
        brush = collarGrad,
        topLeft = Offset(baseX - 54f * scale, baseY - 23f * scale),
        size = Size(108f * scale, 24f * scale)
    )

    // Integrated Capacitive AUTO Status Bar
    drawBaseAutoSensor(
        scratch = scratch,
        textMeasurer = textMeasurer,
        cx = baseX,
        cy = baseY - 14f * scale,
        scale = scale,
        darkT = darkT,
        isAutoActive = isAutoActive,
        r = r, g = g, b = b
    )

    // Knurled Champagne-Brass Tension Thumbscrews at Base, Elbow & Gimbal
    drawKnurledThumbscrew(baseJointX, baseJointY, 9.8f * scale, scale)
    drawKnurledThumbscrew(lowerX, lowerY, 11.2f * scale, scale)
    drawKnurledThumbscrew(upperX, upperY, 9.8f * scale, scale)

    // Engraved Degree Scale Arc next to Upper Gimbal Joint
    val tickColor = if (beamT > 0.2f) {
        rgba(r, g, b, 0.55f * beamT)
    } else if (isDark) {
        Color(0x38FFFFFF)
    } else {
        Color(0x470F172A)
    }
    var deg = -30
    while (deg <= 30) {
        val rad = deg * (PI.toFloat() / 180f)
        val r1 = 16f * scale
        val r2 = (if (deg == 0) 22f else 19.5f) * scale
        drawLine(
            color = tickColor,
            start = Offset(upperX - cos(rad) * r1, upperY + sin(rad) * r1),
            end = Offset(upperX - cos(rad) * r2, upperY + sin(rad) * r2),
            strokeWidth = 1.2f * scale
        )
        deg += 15
    }
}

private fun DrawScope.drawKnurledThumbscrew(x: Float, y: Float, jr: Float, scale: Float) {
    val teeth = 12
    for (t in 0 until teeth) {
        val a = (t.toFloat() / teeth) * (PI.toFloat() * 2f)
        drawCircle(
            color = ObsidianTokens.BrassDark,
            radius = 1.8f * scale,
            center = Offset(x + cos(a) * jr, y + sin(a) * jr)
        )
    }
    drawCircle(
        brush = Brush.radialGradient(
            0f to ObsidianTokens.BrassWarmLight,
            0.55f to ObsidianTokens.BrassMid,
            1f to ObsidianTokens.BrassDeep,
            center = Offset(x - 3f * scale, y - 3f * scale),
            radius = max(jr, 1f)
        ),
        radius = jr,
        center = Offset(x, y)
    )
    // Engraved screw slot
    drawLine(
        color = ObsidianTokens.BrassGroove,
        start = Offset(x - jr * 0.55f, y - jr * 0.25f),
        end = Offset(x + jr * 0.55f, y + jr * 0.25f),
        strokeWidth = 1.6f * scale
    )
}

// =========================================================================
// SHARED CAPACITIVE AUTO PILL SENSOR ON LAMP BASE
// =========================================================================
private fun DrawScope.drawBaseAutoSensor(
    scratch: LampCanvasScratch,
    textMeasurer: TextMeasurer,
    cx: Float,
    cy: Float,
    scale: Float,
    darkT: Float,
    isAutoActive: Boolean,
    r: Int, g: Int, b: Int
) {
    val isDark = darkT > 0.5f
    val pillW = 64f * scale
    val pillH = 18.5f * scale
    val pillX = cx - pillW * 0.5f
    val pillY = cy - pillH * 0.5f
    val corner = CornerRadius(pillH * 0.5f, pillH * 0.5f)

    val fillColor = if (isDark) Color(0xEB0B0F17) else Color(0xF2FFFCF6)
    val borderColor = if (isAutoActive) {
        if (isDark) rgba(r, g, b, 0.88f) else ObsidianTokens.AccentBlue
    } else {
        if (isDark) Color(0x2EFFFFFF) else Color(0x380F172A)
    }

    drawRoundRect(
        color = fillColor,
        topLeft = Offset(pillX, pillY),
        size = Size(pillW, pillH),
        cornerRadius = corner
    )
    drawRoundRect(
        color = borderColor,
        topLeft = Offset(pillX, pillY),
        size = Size(pillW, pillH),
        cornerRadius = corner,
        style = Stroke(width = 1.3f * scale)
    )

    val dotColor = if (isAutoActive) {
        if (isDark) Color(r, g, b) else ObsidianTokens.AccentBlue
    } else {
        ObsidianTokens.Slate500
    }
    drawCircle(
        color = dotColor,
        radius = 3.1f * scale,
        center = Offset(pillX + 12f * scale, cy)
    )

    // Measure AUTO label only when scale changes (zero allocation per frame)
    val scaleKey = (scale * 20f).roundToInt()
    val layout = if (scratch.cachedAutoScaleKey == scaleKey && scratch.cachedAutoLayout != null) {
        scratch.cachedAutoLayout!!
    } else {
        val fontSizePx = max(7f, (9.2f * scale))
        val measured = textMeasurer.measure(
            text = "AUTO",
            style = TextStyle(
                fontSize = (fontSizePx / density).sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
        )
        scratch.cachedAutoScaleKey = scaleKey
        scratch.cachedAutoLayout = measured
        measured
    }

    val textColor = if (isDark) ObsidianTokens.Slate200 else ObsidianTokens.Slate900
    val labelW = layout.size.width.toFloat()
    val labelH = layout.size.height.toFloat()
    drawText(
        textLayoutResult = layout,
        color = textColor,
        topLeft = Offset(
            x = pillX + pillW * 0.58f - labelW * 0.5f,
            y = cy - labelH * 0.5f + 0.5f * scale
        )
    )
}

// =========================================================================
// CENTERED FLEXIBLE CATENARY BEZIER BEADED BRASS PULL CORD
// =========================================================================
private fun DrawScope.drawFlexiblePullChain(
    scratch: LampCanvasScratch,
    topX: Float,
    topY: Float,
    ctrlX: Float,
    ctrlY: Float,
    bottomX: Float,
    bottomY: Float,
    scale: Float,
    darkT: Float,
    beamT: Float,
    r: Int, g: Int, b: Int
) {
    val isDark = darkT > 0.5f

    // Top socket eyelet
    drawCircle(
        color = ObsidianTokens.BrassMid,
        radius = 3.2f * scale,
        center = Offset(topX, topY)
    )

    // Catenary brass cord
    scratch.cordPath.reset()
    scratch.cordPath.moveTo(topX, topY)
    scratch.cordPath.quadraticTo(ctrlX, ctrlY, bottomX, bottomY)
    drawPath(
        path = scratch.cordPath,
        color = if (isDark) rgba(212, 175, 55, 0.65f) else rgba(133, 98, 22, 0.78f),
        style = Stroke(width = 1.8f * scale, cap = StrokeCap.Round)
    )

    // Individually positioned beads along the quadratic Bezier curve
    val approxLen = hypot(bottomX - topX, bottomY - topY)
    val beadStep = 7.4f * scale
    val count = max(4, floor((approxLen - 16f * scale) / beadStep).toInt())
    val beadColor = if (isDark) ObsidianTokens.BrassChainBright else ObsidianTokens.BrassChainDay
    val beadR = 2.25f * scale

    for (i in 1..count) {
        val t = i.toFloat() / (count + 1)
        val inv = 1f - t
        val px = inv * inv * topX + 2f * inv * t * ctrlX + t * t * bottomX
        val py = inv * inv * topY + 2f * inv * t * ctrlY + t * t * bottomY
        drawCircle(color = beadColor, radius = beadR, center = Offset(px, py))
    }

    // Weighted brass finial pill rotated along curve tangent
    val tangentAngleDeg = radToDeg(atan2(bottomY - ctrlY, bottomX - ctrlX) - PI.toFloat() * 0.5f)
    val fr = 9.8f * scale
    withTransform({
        translate(left = bottomX, top = bottomY)
        rotate(degrees = tangentAngleDeg, pivot = Offset.Zero)
    }) {
        if (beamT > 0.05f) {
            drawCircle(
                brush = Brush.radialGradient(
                    0f to rgba(r, g, b, 0.52f * beamT),
                    0.55f to rgba(r, g, b, 0.18f * beamT),
                    1f to rgba(r, g, b, 0f),
                    center = Offset.Zero,
                    radius = max(fr * 2.4f, 1f)
                ),
                radius = fr * 2.4f,
                center = Offset.Zero
            )
        }

        drawRoundRect(
            brush = Brush.radialGradient(
                0f to ObsidianTokens.BrassSpecHighlight,
                0.5f to ObsidianTokens.BrassMid,
                1f to ObsidianTokens.BrassDeep,
                center = Offset(-3f * scale, -4f * scale),
                radius = max(fr * 1.3f, 1f)
            ),
            topLeft = Offset(-fr * 0.74f, -fr * 1.05f),
            size = Size(fr * 1.48f, fr * 2.1f),
            cornerRadius = CornerRadius(fr * 0.74f, fr * 0.74f)
        )
    }
}

// =========================================================================
// ROUNDED MID-CENTURY BELL-DOME LAMPSHADE (+ OPTIONAL GIMBAL YOKE)
// =========================================================================
private fun DrawScope.drawRoundedBellDome(
    scratch: LampCanvasScratch,
    pivotX: Float,
    pivotY: Float,
    angleRad: Float,
    scale: Float,
    darkT: Float,
    sunT: Float,
    beamT: Float,
    r: Int, g: Int, b: Int,
    cr: Int, cg: Int, cb: Int,
    withGimbalYoke: Boolean
) {
    val isDark = darkT > 0.5f
    val dayT = 1f - darkT

    withTransform({
        translate(left = pivotX, top = pivotY)
        rotate(degrees = radToDeg(angleRad), pivot = Offset.Zero)
    }) {
        // 1. Swivel Brass Crown Cap on Top of Dome
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to ObsidianTokens.BrassCrownLight,
                0.5f to ObsidianTokens.BrassMid,
                1f to ObsidianTokens.BrassDark,
                start = Offset(28f * scale, -38f * scale),
                end = Offset(60f * scale, -22f * scale)
            ),
            topLeft = Offset(32f * scale, -37f * scale),
            size = Size(26f * scale, 14f * scale),
            cornerRadius = CornerRadius(7f * scale, 7f * scale)
        )

        // 2. Outer Neon Rim Aura (Dark Mode)
        if (beamT > 0.01f) {
            scratch.domeAuraPath.reset()
            scratch.domeAuraPath.moveTo(4f * scale, 20f * scale)
            scratch.domeAuraPath.cubicTo(
                4f * scale, -16f * scale,
                24f * scale, -30f * scale,
                46f * scale, -30f * scale
            )
            scratch.domeAuraPath.cubicTo(
                68f * scale, -30f * scale,
                88f * scale, -16f * scale,
                88f * scale, 20f * scale
            )
            // Multi-pass volumetric halo
            drawPath(
                path = scratch.domeAuraPath,
                color = rgba(r, g, b, 0.14f * beamT),
                style = Stroke(width = 18f * scale, cap = StrokeCap.Round)
            )
            drawPath(
                path = scratch.domeAuraPath,
                color = rgba(r, g, b, 0.32f * beamT),
                style = Stroke(width = 10f * scale, cap = StrokeCap.Round)
            )
            drawPath(
                path = scratch.domeAuraPath,
                color = rgba(r, g, b, 0.86f * beamT),
                style = Stroke(width = 4.5f * scale, cap = StrokeCap.Round)
            )
        }

        // 3. Sculpted Rounded Bell-Dome Body
        val domeGrad = if (isDark) {
            Brush.linearGradient(
                0f to ObsidianTokens.ObsidianDomeTop,
                0.55f to ObsidianTokens.ObsidianDomeMid,
                1f to ObsidianTokens.ObsidianMetalDark,
                start = Offset(6f * scale, -26f * scale),
                end = Offset(86f * scale, 22f * scale)
            )
        } else {
            Brush.linearGradient(
                0f to ObsidianTokens.Slate50,
                0.42f to ObsidianTokens.Slate400,
                1f to ObsidianTokens.Slate700,
                start = Offset(6f * scale, -26f * scale),
                end = Offset(86f * scale, 22f * scale)
            )
        }

        scratch.domeBodyPath.reset()
        scratch.domeBodyPath.moveTo(3f * scale, 20f * scale)
        scratch.domeBodyPath.cubicTo(
            3f * scale, -16f * scale,
            23f * scale, -30f * scale,
            46f * scale, -30f * scale
        )
        scratch.domeBodyPath.cubicTo(
            69f * scale, -30f * scale,
            89f * scale, -16f * scale,
            89f * scale, 20f * scale
        )
        scratch.domeBodyPath.quadraticTo(46f * scale, 28f * scale, 3f * scale, 20f * scale)
        scratch.domeBodyPath.close()
        drawPath(path = scratch.domeBodyPath, brush = domeGrad)

        // 4. Solar Rim & Specular Highlight on Upper Curve
        val solarBoost = dayT * sunT
        scratch.domeHighlightPath.reset()
        scratch.domeHighlightPath.moveTo(7f * scale, 13f * scale)
        scratch.domeHighlightPath.cubicTo(
            9f * scale, -12f * scale,
            25f * scale, -25f * scale,
            46f * scale, -26f * scale
        )
        drawPath(
            path = scratch.domeHighlightPath,
            color = if (isDark) Color(0x26FFFFFF) else rgba(255, 248, 220, 0.5f + 0.48f * solarBoost),
            style = Stroke(width = (if (isDark) 2.5f else 3.8f) * scale, cap = StrokeCap.Round)
        )

        // 5. Recessed Diffuser Aperture & Neon Bulb
        drawOval(
            color = if (isDark) Color(0xFF0E131D) else ObsidianTokens.Slate800,
            topLeft = Offset((46f - 42f) * scale, (21f - 8.5f) * scale),
            size = Size(84f * scale, 17f * scale)
        )

        if (beamT > 0.01f) {
            drawOval(
                brush = Brush.radialGradient(
                    0f to rgba(cr, cg, cb, beamT),
                    0.55f to rgba(r, g, b, 0.92f * beamT),
                    1f to rgba(r, g, b, 0.25f * beamT),
                    center = Offset(46f * scale, 21f * scale),
                    radius = max(42f * scale, 1f)
                ),
                topLeft = Offset((46f - 41f) * scale, (21f - 8f) * scale),
                size = Size(82f * scale, 16f * scale)
            )
        } else {
            drawOval(
                color = ObsidianTokens.Slate500,
                topLeft = Offset((46f - 39f) * scale, (21f - 7f) * scale),
                size = Size(78f * scale, 14f * scale)
            )
        }

        // 6. Design 3 U-Shaped CNC Titanium Gimbal Yoke cradling the side of the dome
        if (withGimbalYoke) {
            scratch.yokePath.reset()
            scratch.yokePath.moveTo(0f, 0f)
            scratch.yokePath.quadraticTo(18f * scale, -36f * scale, 46f * scale, -36f * scale)
            drawPath(
                path = scratch.yokePath,
                color = if (isDark) ObsidianTokens.Slate400 else ObsidianTokens.Slate600,
                style = Stroke(width = 4.6f * scale, cap = StrokeCap.Round)
            )
            drawCircle(
                color = ObsidianTokens.BrassMid,
                radius = 5.2f * scale,
                center = Offset(46f * scale, -4f * scale)
            )
            drawCircle(
                color = ObsidianTokens.Slate800,
                radius = 5.2f * scale,
                center = Offset(46f * scale, -4f * scale),
                style = Stroke(width = 1.4f * scale)
            )
        }
    }
}

// =========================================================================
// FULL-AREA VOLUMETRIC GOLDEN-AMBER SUN RAYS (LIGHT MODE)
// =========================================================================
private fun DrawScope.drawFullAreaSunRays(
    scratch: LampCanvasScratch,
    engine: LampPhysicsEngine,
    nowSec: Float,
    w: Float,
    h: Float,
    scale: Float,
    sunT: Float,
    sunX: Float,
    sunY: Float
) {
    val diagLen = hypot(w, h) * 1.32f
    val alphaMaster = min(1f, sunT * 1.18f)
    val rays = LampPhysicsEngine.SUN_RAYS

    for (i in rays.indices) {
        val ray = rays[i]
        val sway = sin(nowSec * ray.speed + ray.phase) * 0.024f
        val shimmer = 0.84f + 0.16f * sin(nowSec * (ray.speed * 2.1f) + ray.phase)
        val a1 = ray.angle + sway - ray.spread * 0.5f
        val a2 = ray.angle + sway + ray.spread * 0.5f
        val mid = (a1 + a2) * 0.5f

        val endX = sunX + cos(mid) * diagLen
        val endY = sunY + sin(mid) * diagLen
        val peak = ray.strength * shimmer * alphaMaster

        scratch.sunRayPath.reset()
        scratch.sunRayPath.moveTo(sunX, sunY)
        scratch.sunRayPath.lineTo(sunX + cos(a1) * diagLen, sunY + sin(a1) * diagLen)
        scratch.sunRayPath.lineTo(sunX + cos(a2) * diagLen, sunY + sin(a2) * diagLen)
        scratch.sunRayPath.close()

        drawPath(
            path = scratch.sunRayPath,
            brush = Brush.linearGradient(
                0f to rgba(255, 245, 200, peak * 1.15f),
                0.32f to rgba(255, 204, 82, peak * 0.78f),
                0.70f to rgba(255, 180, 50, peak * 0.34f),
                1f to rgba(255, 180, 50, 0f),
                start = Offset(sunX, sunY),
                end = Offset(endX, endY)
            )
        )
    }

    val motes = engine.dustMotes
    for (i in motes.indices step 2) {
        val m = motes[i]
        val px = m.u * w
        val py = m.v * h
        val twinkle = 0.4f + 0.6f * sin(nowSec * 2.0f + m.phase)
        drawCircle(
            color = rgba(255, 232, 148, 0.88f * twinkle * alphaMaster),
            radius = m.radius * 0.95f * scale,
            center = Offset(px, py)
        )
    }
}

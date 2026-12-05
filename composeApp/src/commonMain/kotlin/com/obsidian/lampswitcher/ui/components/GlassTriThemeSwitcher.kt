package com.obsidian.lampswitcher.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.obsidian.lampswitcher.haptics.HapticEvent
import com.obsidian.lampswitcher.haptics.rememberPlatformHaptics
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ThemePreference(val index: Int, val label: String) {
    LIGHT(0, "Light Mode"),
    SYSTEM(1, "System Theme"),
    DARK(2, "Dark Mode");

    companion object {
        fun fromIndex(index: Int): ThemePreference =
            entries.firstOrNull { it.index == index.coerceIn(0, 2) } ?: SYSTEM
    }
}

/** Critically damped enterprise easing matching CSS cubic-bezier(0.22, 1, 0.36, 1). */
val GlassSwitcherEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun GlassTriThemeSwitcher(
    selectedPreference: ThemePreference,
    onPreferenceChange: (ThemePreference) -> Unit,
    modifier: Modifier = Modifier,
    pillWidth: Dp = 234.dp,
    pillHeight: Dp = 74.dp,
    systemDarkOverride: Boolean? = null
) {
    val systemDark = systemDarkOverride ?: isSystemInDarkTheme()
    val effectiveDark = when (selectedPreference) {
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> systemDark
        ThemePreference.DARK -> true
    }

    val haptic = LocalHapticFeedback.current
    val platformHaptics = rememberPlatformHaptics()

    fun triggerCrispTick() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        platformHaptics.trigger(HapticEvent.SELECTION)
    }

    var isDragging by remember { mutableStateOf(false) }
    var dragNormalized by remember { mutableFloatStateOf(selectedPreference.index / 2f) }

    LaunchedEffect(selectedPreference, isDragging) {
        if (!isDragging) {
            dragNormalized = selectedPreference.index / 2f
        }
    }

    // Critically damped, zero-overshoot position animation (280ms)
    val animatedPosition by animateFloatAsState(
        targetValue = if (isDragging) dragNormalized else (selectedPreference.index / 2f),
        animationSpec = if (isDragging) tween(0) else tween(280, easing = GlassSwitcherEasing),
        label = "thumbPosition"
    )

    val trackFillTop by animateColorAsState(
        targetValue = if (effectiveDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.26f),
        animationSpec = tween(280, easing = GlassSwitcherEasing),
        label = "trackFillTop"
    )
    val trackFillBottom by animateColorAsState(
        targetValue = if (effectiveDark) Color(0xFF0A1120).copy(alpha = 0.48f) else Color(0xFFB4D2FF).copy(alpha = 0.20f),
        animationSpec = tween(280, easing = GlassSwitcherEasing),
        label = "trackFillBottom"
    )
    val rimHighlight by animateColorAsState(
        targetValue = if (effectiveDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.72f),
        animationSpec = tween(280, easing = GlassSwitcherEasing),
        label = "rimHighlight"
    )
    val lensRim by animateColorAsState(
        targetValue = if (effectiveDark) Color.White.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.88f),
        animationSpec = tween(280, easing = GlassSwitcherEasing),
        label = "lensRim"
    )
    val gearColor by animateColorAsState(
        targetValue = if (effectiveDark) Color(0xFFF8FAFC) else Color(0xFF1E293B),
        animationSpec = tween(280, easing = GlassSwitcherEasing),
        label = "gearColor"
    )
    val moonColor by animateColorAsState(
        targetValue = if (effectiveDark) Color(0xFFFFFFFF) else Color(0xFFEEF4FF),
        animationSpec = tween(280, easing = GlassSwitcherEasing),
        label = "moonColor"
    )
    val trackShadowColor by animateColorAsState(
        targetValue = if (effectiveDark) Color.Black.copy(alpha = 0.42f) else Color(0xFF183E80).copy(alpha = 0.16f),
        animationSpec = tween(280, easing = GlassSwitcherEasing),
        label = "trackShadowColor"
    )

    Canvas(
        modifier = modifier
            .size(pillWidth, pillHeight)
            .semantics {
                role = Role.Switch
                contentDescription = "Theme switcher: Light, System, or Dark"
                stateDescription = selectedPreference.label
            }
            .pointerInput(selectedPreference) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat()
                    val pad = size.height * 0.065f
                    val lensDiameter = size.height - pad * 2f
                    val centers = listOf(
                        pad + lensDiameter * 0.5f,
                        w * 0.5f,
                        w - pad - lensDiameter * 0.5f
                    )
                    val nearestIndex = centers.indices.minByOrNull { abs(offset.x - centers[it]) } ?: 1
                    val nextPref = ThemePreference.fromIndex(nearestIndex)
                    if (nextPref != selectedPreference) {
                        triggerCrispTick()
                        onPreferenceChange(nextPref)
                    }
                }
            }
            .pointerInput(selectedPreference) {
                var lastTickIndex = selectedPreference.index
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val pad = size.height * 0.065f
                        val lensDiameter = size.height - pad * 2f
                        val travel = (size.width - pad * 2f - lensDiameter).coerceAtLeast(1f)
                        dragNormalized = ((offset.x - pad - lensDiameter * 0.5f) / travel).coerceIn(0f, 1f)
                        lastTickIndex = (dragNormalized * 2f).roundToInt().coerceIn(0, 2)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val pad = size.height * 0.065f
                        val lensDiameter = size.height - pad * 2f
                        val travel = (size.width - pad * 2f - lensDiameter).coerceAtLeast(1f)
                        dragNormalized = (dragNormalized + dragAmount / travel).coerceIn(0f, 1f)
                        val hoveredIndex = (dragNormalized * 2f).roundToInt().coerceIn(0, 2)
                        if (hoveredIndex != lastTickIndex) {
                            lastTickIndex = hoveredIndex
                            triggerCrispTick()
                        }
                    },
                    onDragEnd = {
                        val snappedIndex = (dragNormalized * 2f).roundToInt().coerceIn(0, 2)
                        isDragging = false
                        val nextPref = ThemePreference.fromIndex(snappedIndex)
                        if (nextPref != selectedPreference) {
                            triggerCrispTick()
                            onPreferenceChange(nextPref)
                        }
                    },
                    onDragCancel = { isDragging = false }
                )
            }
    ) {
        val w = size.width
        val h = size.height
        val pad = h * 0.065f
        val lensDiameter = h - pad * 2f
        val lensRadius = lensDiameter * 0.5f
        val travel = w - pad * 2f - lensDiameter
        val corner = CornerRadius(h * 0.5f, h * 0.5f)

        // Subtle ambient elevation shadow under pill
        drawRoundRect(
            color = trackShadowColor,
            topLeft = Offset(0f, h * 0.08f),
            size = size,
            cornerRadius = corner
        )

        // 1. Outer Frosted Glass Pill Track
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(trackFillTop, trackFillBottom)),
            size = size,
            cornerRadius = corner
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(rimHighlight, rimHighlight.copy(alpha = 0.25f)),
                start = Offset.Zero,
                end = Offset(w, h)
            ),
            size = size,
            cornerRadius = corner,
            style = Stroke(width = 1.5.dp.toPx())
        )

        // 2. Sliding Circular Frosted Glass Lens Thumb
        val lensCenterX = pad + lensRadius + animatedPosition * travel
        val lensCenter = Offset(lensCenterX, h * 0.5f)

        // Soft drop shadow beneath lens thumb
        drawCircle(
            color = Color(0xFF0F172A).copy(alpha = if (effectiveDark) 0.36f else 0.12f),
            radius = lensRadius,
            center = Offset(lensCenter.x, lensCenter.y + h * 0.03f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (effectiveDark) 0.24f else 0.56f),
                    Color.White.copy(alpha = if (effectiveDark) 0.07f else 0.18f)
                ),
                center = Offset(lensCenter.x - lensRadius * 0.28f, lensCenter.y - lensRadius * 0.28f),
                radius = (lensDiameter * 0.9f).coerceAtLeast(1f)
            ),
            radius = lensRadius,
            center = lensCenter
        )
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(lensRim, lensRim.copy(alpha = 0.38f)),
                start = Offset(lensCenter.x - lensRadius, lensCenter.y - lensRadius),
                end = Offset(lensCenter.x + lensRadius, lensCenter.y + lensRadius)
            ),
            radius = lensRadius,
            center = lensCenter,
            style = Stroke(width = 1.5.dp.toPx())
        )

        // 3. Three Fixed Icon Centers (Left: Sun, Center: System Gear, Right: Moon)
        val iconSize = lensDiameter * 0.44f
        val leftCenter = Offset(pad + lensRadius, h * 0.5f)
        val midCenter = Offset(w * 0.5f, h * 0.5f)
        val rightCenter = Offset(w - pad - lensRadius, h * 0.5f)

        val sunFocus = 1f - (animatedPosition * 2f).coerceIn(0f, 1f)
        val gearFocus = 1f - (abs(animatedPosition - 0.5f) * 2f).coerceIn(0f, 1f)
        val moonFocus = ((animatedPosition - 0.5f) * 2f).coerceIn(0f, 1f)

        // Left: Golden Sun
        scale(scale = 0.92f + 0.08f * sunFocus, pivot = leftCenter) {
            drawSunIcon(
                center = leftCenter,
                radius = iconSize * 0.5f,
                color = Color(0xFFFFC107).copy(alpha = 0.72f + 0.28f * sunFocus)
            )
        }

        // Center: System Settings Gear
        scale(scale = 0.92f + 0.08f * gearFocus, pivot = midCenter) {
            rotate(degrees = 18f * gearFocus, pivot = midCenter) {
                drawGearIcon(
                    center = midCenter,
                    outerRadius = iconSize * 0.48f,
                    color = gearColor.copy(alpha = 0.78f + 0.22f * gearFocus)
                )
            }
        }

        // Right: Crescent Moon
        scale(scale = 0.92f + 0.08f * moonFocus, pivot = rightCenter) {
            drawCrescentMoonIcon(
                center = rightCenter,
                radius = iconSize * 0.46f,
                color = moonColor.copy(alpha = 0.76f + 0.24f * moonFocus)
            )
        }
    }
}

private fun DrawScope.drawSunIcon(center: Offset, radius: Float, color: Color) {
    val coreRadius = radius * 0.46f
    drawCircle(color = color, radius = coreRadius, center = center)
    val rayInner = radius * 0.68f
    val rayOuter = radius * 0.96f
    val rayStroke = radius * 0.16f
    for (i in 0 until 8) {
        val angle = (i * 45.0) * PI / 180.0
        val cosA = cos(angle).toFloat()
        val sinA = sin(angle).toFloat()
        drawLine(
            color = color,
            start = Offset(center.x + cosA * rayInner, center.y + sinA * rayInner),
            end = Offset(center.x + cosA * rayOuter, center.y + sinA * rayOuter),
            strokeWidth = rayStroke,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawGearIcon(center: Offset, outerRadius: Float, color: Color) {
    val teeth = 8
    val innerBase = outerRadius * 0.74f
    val toothTip = outerRadius
    val outerPath = Path()
    val steps = teeth * 4
    for (i in 0..steps) {
        val angle = (i.toDouble() / steps) * 2.0 * PI
        val phase = i % 4
        val r = if (phase == 1 || phase == 2) toothTip else innerBase
        val x = center.x + cos(angle).toFloat() * r
        val y = center.y + sin(angle).toFloat() * r
        if (i == 0) outerPath.moveTo(x, y) else outerPath.lineTo(x, y)
    }
    outerPath.close()

    // Geometric path subtraction produces a crisp hollow bore without BlendMode.Clear artifacts
    val borePath = Path().apply {
        addOval(Rect(center = center, radius = outerRadius * 0.34f))
    }
    val gearPath = Path.combine(PathOperation.Difference, outerPath, borePath)
    drawPath(path = gearPath, color = color)
}

private fun DrawScope.drawCrescentMoonIcon(center: Offset, radius: Float, color: Color) {
    val fullMoon = Path().apply {
        addOval(Rect(center = center, radius = radius))
    }
    val cutout = Path().apply {
        addOval(
            Rect(
                center = Offset(center.x + radius * 0.42f, center.y - radius * 0.34f),
                radius = radius * 0.84f
            )
        )
    }
    val crescent = Path.combine(PathOperation.Difference, fullMoon, cutout)
    drawPath(path = crescent, color = color)
}

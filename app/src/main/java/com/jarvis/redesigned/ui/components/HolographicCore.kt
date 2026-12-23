package com.jarvis.redesigned.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.core.performance.PerformanceTier
import com.jarvis.redesigned.data.preferences.AnimationQuality
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class CoreVisualState { IDLE, LISTENING, PROCESSING, SPEAKING, DISABLED }

/**
 * Redesigned Architectural Orbital Chronograph Core.
 * Features precision octagonal framing, smooth orbital node tracking,
 * faceted geometric emblem, and reactive breathing aura in the user's accent color.
 */
@Composable
fun HolographicCore(
    coreState: CoreVisualState,
    animationQuality: AnimationQuality,
    performanceTier: PerformanceTier,
    statusLabel: String,
    onCoreTap: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 192.dp
) {
    val colors = LocalJarvisColors.current
    val primaryColor = when (coreState) {
        CoreVisualState.DISABLED -> colors.danger
        CoreVisualState.LISTENING -> colors.success
        CoreVisualState.PROCESSING -> colors.warning
        CoreVisualState.SPEAKING -> colors.accentSecondary
        CoreVisualState.IDLE -> colors.accent
    }
    val secondaryColor = when (coreState) {
        CoreVisualState.DISABLED -> colors.danger.copy(alpha = 0.6f)
        CoreVisualState.LISTENING -> colors.accent
        else -> colors.accentSecondary
    }

    val animate = animationQuality != AnimationQuality.BATTERY_SAVER &&
        !(animationQuality == AnimationQuality.ADAPTIVE && performanceTier == PerformanceTier.LOW_END)

    val outerAngle: Float
    val innerAngle: Float
    val pulseScale: Float

    if (animate) {
        val transition = rememberInfiniteTransition(label = "jarvis_orbital_core")
        val baseSpeed = when (coreState) {
            CoreVisualState.PROCESSING -> 3400
            CoreVisualState.LISTENING -> 4200
            CoreVisualState.SPEAKING -> 5400
            else -> 14000
        }
        val speedFactor = (baseSpeed * performanceTier.animationSpeedMultiplier).toInt().coerceAtLeast(2400)
        val pulseDuration = when (coreState) {
            CoreVisualState.LISTENING, CoreVisualState.SPEAKING -> 950
            CoreVisualState.PROCESSING -> 1200
            else -> 2600
        }

        val animatedOuter by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = speedFactor, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "outer_angle"
        )
        val animatedInner by transition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = (speedFactor * 0.78f).toInt(), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "inner_angle"
        )
        val animatedPulse by transition.animateFloat(
            initialValue = 0.93f,
            targetValue = if (coreState == CoreVisualState.LISTENING) 1.07f else 1.03f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = pulseDuration, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "core_pulse"
        )
        outerAngle = animatedOuter
        innerAngle = animatedInner
        pulseScale = animatedPulse
    } else {
        outerAngle = 22f
        innerAngle = 200f
        pulseScale = 1.0f
    }

    Box(
        modifier = modifier
            .size(size)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onCoreTap
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = this.size.minDimension / 2f

            // 1. Soft breathing radial aura (zero harsh glare)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.16f * pulseScale.coerceAtMost(1.06f)),
                        primaryColor.copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR
                ),
                radius = maxR,
                center = center
            )

            // 2. Hairline architectural octagonal housing (slow rotation)
            rotate(degrees = outerAngle * 0.25f, pivot = center) {
                val octR = maxR * 0.90f
                val cut = octR * 0.42f
                val octPath = Path().apply {
                    moveTo(center.x - cut, center.y - octR)
                    lineTo(center.x + cut, center.y - octR)
                    lineTo(center.x + octR, center.y - cut)
                    lineTo(center.x + octR, center.y + cut)
                    lineTo(center.x + cut, center.y + octR)
                    lineTo(center.x - cut, center.y + octR)
                    lineTo(center.x - octR, center.y + cut)
                    lineTo(center.x - octR, center.y - cut)
                    close()
                }
                drawPath(
                    path = octPath,
                    color = primaryColor.copy(alpha = 0.26f),
                    style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round)
                )
            }

            // 3. Outer segmented chronograph orbital ring + glowing satellite nodes
            val orbitR = maxR * 0.80f
            val orbitTopLeft = Offset(center.x - orbitR, center.y - orbitR)
            val orbitSize = Size(orbitR * 2f, orbitR * 2f)
            for (i in 0 until 3) {
                val startDeg = outerAngle + i * 120f
                drawArc(
                    color = primaryColor.copy(alpha = 0.65f),
                    startAngle = startDeg,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = orbitTopLeft,
                    size = orbitSize,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
                // Precision orbital node dot at arc tip
                val tipRad = (startDeg + 72f) * PI / 180.0
                val nx = center.x + (orbitR * cos(tipRad)).toFloat()
                val ny = center.y + (orbitR * sin(tipRad)).toFloat()
                drawCircle(
                    color = secondaryColor,
                    radius = 2.6.dp.toPx(),
                    center = Offset(nx, ny)
                )
            }

            // 4. Chronograph degree ticks
            if (animationQuality != AnimationQuality.BATTERY_SAVER) {
                val tickOut = maxR * 0.72f
                val tickIn = maxR * 0.68f
                val step = performanceTier.coreTickStepDegrees
                for (deg in 0 until 360 step step) {
                    val rad = deg * PI / 180.0
                    val sx = center.x + (tickIn * cos(rad)).toFloat()
                    val sy = center.y + (tickIn * sin(rad)).toFloat()
                    val ex = center.x + (tickOut * cos(rad)).toFloat()
                    val ey = center.y + (tickOut * sin(rad)).toFloat()
                    drawLine(
                        color = primaryColor.copy(alpha = if (deg % 45 == 0) 0.45f else 0.16f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = if (deg % 45 == 0) 1.6.dp.toPx() else 1.dp.toPx()
                    )
                }
            }

            // 5. Counter-rotating inner precision arcs
            val innerR = maxR * 0.59f
            val innerTopLeft = Offset(center.x - innerR, center.y - innerR)
            val innerSize = Size(innerR * 2f, innerR * 2f)
            for (i in 0 until 4) {
                drawArc(
                    color = secondaryColor.copy(alpha = 0.52f),
                    startAngle = innerAngle + i * 90f,
                    sweepAngle = 48f,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 6. Central frosted medallion disc
            val coreR = maxR * 0.45f * pulseScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.20f),
                        colors.surfaceElevated.copy(alpha = 0.85f)
                    ),
                    center = center,
                    radius = coreR
                ),
                radius = coreR,
                center = center
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.65f),
                radius = coreR,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            JarvisLogoMark(size = 26.dp, tint = primaryColor)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "J.A.R.V.I.S",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelMedium,
                color = primaryColor
            )
        }
    }
}

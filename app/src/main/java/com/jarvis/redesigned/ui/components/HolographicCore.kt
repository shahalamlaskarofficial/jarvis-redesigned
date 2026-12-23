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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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

@Composable
fun HolographicCore(
    coreState: CoreVisualState,
    animationQuality: AnimationQuality,
    performanceTier: PerformanceTier,
    statusLabel: String,
    onCoreTap: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 188.dp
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
        CoreVisualState.DISABLED -> colors.warning
        CoreVisualState.LISTENING -> colors.accent
        else -> colors.accentSecondary
    }

    val animate = animationQuality != AnimationQuality.BATTERY_SAVER &&
        !(animationQuality == AnimationQuality.ADAPTIVE && performanceTier == PerformanceTier.LOW_END)

    val outerAngle: Float
    val innerAngle: Float
    val pulseScale: Float

    if (animate) {
        val transition = rememberInfiniteTransition(label = "jarvis_core")
        val baseSpeed = when (coreState) {
            CoreVisualState.PROCESSING -> 3000
            CoreVisualState.LISTENING -> 3800
            CoreVisualState.SPEAKING -> 4800
            else -> 11000
        }
        val speedFactor = (baseSpeed * performanceTier.animationSpeedMultiplier).toInt().coerceAtLeast(2200)
        val pulseDuration = when (coreState) {
            CoreVisualState.LISTENING, CoreVisualState.SPEAKING -> 1100
            CoreVisualState.PROCESSING -> 1300
            else -> 2400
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
                animation = tween(durationMillis = (speedFactor * 0.72f).toInt(), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "inner_angle"
        )
        val animatedPulse by transition.animateFloat(
            initialValue = 0.92f,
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
        outerAngle = 25f
        innerAngle = 210f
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
            val maxRadius = this.size.minDimension / 2f

            // Calm translucent radial aura (gentle on eyes)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.16f * pulseScale.coerceAtMost(1.05f)),
                        primaryColor.copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius
                ),
                radius = maxRadius,
                center = center
            )

            // Outer segmented ring
            val outerR = maxRadius * 0.86f
            val outerTopLeft = Offset(center.x - outerR, center.y - outerR)
            val outerSize = Size(outerR * 2f, outerR * 2f)
            for (i in 0 until 4) {
                drawArc(
                    color = primaryColor.copy(alpha = 0.52f),
                    startAngle = outerAngle + i * 90f,
                    sweepAngle = 54f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Adaptive tick density based on device performance tier
            if (animationQuality != AnimationQuality.BATTERY_SAVER) {
                val tickOuter = maxRadius * 0.76f
                val tickInner = maxRadius * 0.72f
                val stepDeg = performanceTier.coreTickStepDegrees
                for (deg in 0 until 360 step stepDeg) {
                    val rad = (deg + outerAngle * 0.2f) * PI / 180.0
                    val sx = center.x + (tickInner * cos(rad)).toFloat()
                    val sy = center.y + (tickInner * sin(rad)).toFloat()
                    val ex = center.x + (tickOuter * cos(rad)).toFloat()
                    val ey = center.y + (tickOuter * sin(rad)).toFloat()
                    drawLine(
                        color = secondaryColor.copy(alpha = if (deg % 45 == 0) 0.42f else 0.16f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = if (deg % 45 == 0) 1.6.dp.toPx() else 1.dp.toPx()
                    )
                }
            }

            // Counter-rotating inner ring
            val midR = maxRadius * 0.60f
            val midTopLeft = Offset(center.x - midR, center.y - midR)
            val midSize = Size(midR * 2f, midR * 2f)
            for (i in 0 until 3) {
                drawArc(
                    color = secondaryColor.copy(alpha = 0.62f),
                    startAngle = innerAngle + i * 120f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = midTopLeft,
                    size = midSize,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Frosted glass center disc
            val coreR = maxRadius * 0.43f * pulseScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.20f),
                        primaryColor.copy(alpha = 0.05f)
                    ),
                    center = center,
                    radius = coreR
                ),
                radius = coreR,
                center = center
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.55f),
                radius = coreR,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "J.A.R.V.I.S",
                style = MaterialTheme.typography.titleMedium,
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

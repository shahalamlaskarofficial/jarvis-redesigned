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
    isLowRamDevice: Boolean,
    statusLabel: String,
    onCoreTap: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 196.dp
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
        !(animationQuality == AnimationQuality.ADAPTIVE && isLowRamDevice)

    val outerAngle: Float
    val innerAngle: Float
    val pulseScale: Float

    if (animate) {
        val transition = rememberInfiniteTransition(label = "jarvis_core")
        val speedFactor = when (coreState) {
            CoreVisualState.PROCESSING -> 2400
            CoreVisualState.LISTENING -> 3200
            CoreVisualState.SPEAKING -> 4200
            else -> 9000
        }
        val pulseDuration = when (coreState) {
            CoreVisualState.LISTENING, CoreVisualState.SPEAKING -> 900
            CoreVisualState.PROCESSING -> 1100
            else -> 1900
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
                animation = tween(durationMillis = (speedFactor * 0.7f).toInt(), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "inner_angle"
        )
        val animatedPulse by transition.animateFloat(
            initialValue = 0.86f,
            targetValue = if (coreState == CoreVisualState.LISTENING) 1.12f else 1.06f,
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

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.28f * pulseScale.coerceAtMost(1.08f)),
                        primaryColor.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius
                ),
                radius = maxRadius,
                center = center
            )

            val outerR = maxRadius * 0.86f
            val outerTopLeft = Offset(center.x - outerR, center.y - outerR)
            val outerSize = Size(outerR * 2f, outerR * 2f)
            for (i in 0 until 4) {
                drawArc(
                    color = primaryColor.copy(alpha = 0.75f),
                    startAngle = outerAngle + i * 90f,
                    sweepAngle = 56f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            if (animationQuality != AnimationQuality.BATTERY_SAVER) {
                val tickOuter = maxRadius * 0.76f
                val tickInner = maxRadius * 0.71f
                for (deg in 0 until 360 step 15) {
                    val rad = (deg + outerAngle * 0.25f) * PI / 180.0
                    val sx = center.x + (tickInner * cos(rad)).toFloat()
                    val sy = center.y + (tickInner * sin(rad)).toFloat()
                    val ex = center.x + (tickOuter * cos(rad)).toFloat()
                    val ey = center.y + (tickOuter * sin(rad)).toFloat()
                    drawLine(
                        color = secondaryColor.copy(alpha = if (deg % 45 == 0) 0.65f else 0.25f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = if (deg % 45 == 0) 2.dp.toPx() else 1.dp.toPx()
                    )
                }
            }

            val midR = maxRadius * 0.60f
            val midTopLeft = Offset(center.x - midR, center.y - midR)
            val midSize = Size(midR * 2f, midR * 2f)
            for (i in 0 until 3) {
                drawArc(
                    color = secondaryColor.copy(alpha = 0.88f),
                    startAngle = innerAngle + i * 120f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = midTopLeft,
                    size = midSize,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            val coreR = maxRadius * 0.42f * pulseScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.34f),
                        primaryColor.copy(alpha = 0.08f)
                    ),
                    center = center,
                    radius = coreR
                ),
                radius = coreR,
                center = center
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.85f),
                radius = coreR,
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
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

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
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.unit.sp
import com.jarvis.redesigned.core.performance.PerformanceTier
import com.jarvis.redesigned.data.preferences.AnimationQuality
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class CoreVisualState { BOOTING, IDLE, LISTENING, PROCESSING, SPEAKING, DISABLED }

/**
 * Cinematic Iron Man 3-Inspired Organic Particle-Wave Mesh & Honeycomb Core.
 * Recreates the fluid swirling 3D particle energy ribbon, inner hexagonal honeycomb sphere,
 * and smooth morphing center states (Boot JARVIS reveal -> Idle Honeycomb -> Listening Mic -> Processing Radar -> Speaking Wave).
 * Optimized with adaptive particle budgets so it stays 60 FPS on every Android phone.
 */
@Composable
fun JarvisParticleOrb(
    coreState: CoreVisualState,
    animationQuality: AnimationQuality,
    performanceTier: PerformanceTier,
    rmsAmplitude: Float,
    statusLabel: String,
    onCoreTap: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 216.dp
) {
    val colors = LocalJarvisColors.current
    val primaryColor = when (coreState) {
        CoreVisualState.DISABLED -> colors.danger
        CoreVisualState.LISTENING -> colors.success
        CoreVisualState.PROCESSING -> colors.accentSecondary
        CoreVisualState.SPEAKING -> colors.accent
        CoreVisualState.BOOTING -> colors.accentSecondary
        CoreVisualState.IDLE -> colors.accent
    }
    val secondaryColor = when (coreState) {
        CoreVisualState.DISABLED -> colors.danger.copy(alpha = 0.5f)
        CoreVisualState.LISTENING -> colors.accent
        else -> colors.accentSecondary
    }

    val animate = animationQuality != AnimationQuality.BATTERY_SAVER
    val particleCount = when {
        animationQuality == AnimationQuality.BATTERY_SAVER -> 44
        performanceTier == PerformanceTier.LOW_END -> 64
        performanceTier == PerformanceTier.BALANCED -> 108
        else -> 144
    }

    val phase: Float
    val pulse: Float
    val radarSweep: Float

    if (animate) {
        val transition = rememberInfiniteTransition(label = "jarvis_im3_orb")
        val waveSpeed = when (coreState) {
            CoreVisualState.PROCESSING -> 3800
            CoreVisualState.LISTENING -> 4400
            CoreVisualState.SPEAKING -> 4800
            CoreVisualState.BOOTING -> 4200
            else -> 9500
        }
        val animPhase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = waveSpeed, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "particle_phase"
        )
        val animPulse by transition.animateFloat(
            initialValue = 0.94f,
            targetValue = if (coreState == CoreVisualState.LISTENING || coreState == CoreVisualState.SPEAKING) 1.07f else 1.03f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (coreState == CoreVisualState.IDLE) 2400 else 1000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb_pulse"
        )
        val animSweep by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radar_sweep"
        )
        phase = animPhase
        pulse = animPulse
        radarSweep = animSweep
    } else {
        phase = 0.6f
        pulse = 1.0f
        radarSweep = 45f
    }

    val audioBoost = when (coreState) {
        CoreVisualState.LISTENING -> rmsAmplitude.coerceIn(0.15f, 1.0f) * 0.14f
        CoreVisualState.SPEAKING -> 0.09f * (0.5f + 0.5f * sin(phase * 3f))
        CoreVisualState.PROCESSING -> 0.06f
        else -> 0.02f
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

            // 1. Deep Atmospheric Hologram Glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.22f * pulse),
                        primaryColor.copy(alpha = 0.07f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR
                ),
                radius = maxR,
                center = center
            )

            // 2. Organic 3D Undulating Particle-Wave Energy Ribbons (Signature Iron Man 3 visual!)
            val ribbonLayers = 3
            for (layer in 0 until ribbonLayers) {
                val baseRadius = maxR * (0.74f + layer * 0.065f + audioBoost * (layer + 1) * 0.45f)
                val layerPhase = phase * (if (layer % 2 == 0) 1f else -1.25f) + layer * 1.9f
                val waveAmp = maxR * (0.045f + audioBoost * 0.22f)
                val path = Path()
                val steps = 64

                for (s in 0..steps) {
                    val theta = (s.toFloat() / steps) * (2.0 * PI)
                    val harmonic = sin(theta * 3.0 + layerPhase) * 0.55 +
                        cos(theta * 5.0 - layerPhase * 1.4) * 0.30 +
                        sin(theta * 2.0 + layerPhase * 0.7) * 0.15
                    val r = baseRadius + (harmonic * waveAmp).toFloat()
                    val px = center.x + (r * cos(theta)).toFloat()
                    val py = center.y + (r * sin(theta)).toFloat()
                    if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()

                drawPath(
                    path = path,
                    color = (if (layer == 1) secondaryColor else primaryColor).copy(alpha = 0.28f - layer * 0.06f),
                    style = Stroke(width = (1.6f - layer * 0.3f).dp.toPx())
                )
            }

            // 3. Swirling Volumetric Particle Field along harmonic 3D orbits
            val pointsPerRing = (particleCount / 2).coerceAtLeast(20)
            for (i in 0 until pointsPerRing) {
                val frac = i.toFloat() / pointsPerRing
                val theta = frac * 2.0 * PI + phase * 0.65
                val depthWave = sin(theta * 4.0 + phase * 1.5)
                val radialOffset = cos(theta * 3.0 - phase * 1.1) * maxR * (0.065f + audioBoost * 0.3f)
                val r = maxR * (0.77f + audioBoost * 0.4f) + radialOffset.toFloat()
                val px = center.x + (r * cos(theta)).toFloat()
                val py = center.y + (r * sin(theta)).toFloat()
                val dotAlpha = (0.30f + 0.55f * ((depthWave.toFloat() + 1f) / 2f)).coerceIn(0.15f, 0.92f)
                val dotRadius = (1.1f + 1.3f * ((depthWave.toFloat() + 1f) / 2f)).dp.toPx()
                drawCircle(
                    color = if (i % 3 == 0) secondaryColor.copy(alpha = dotAlpha) else primaryColor.copy(alpha = dotAlpha),
                    radius = dotRadius,
                    center = Offset(px, py)
                )

                // Inner secondary particle stream (counter-orbiting)
                val theta2 = frac * 2.0 * PI - phase * 0.9
                val r2 = maxR * 0.66f + (sin(theta2 * 5.0 + phase) * maxR * 0.04f).toFloat()
                drawCircle(
                    color = secondaryColor.copy(alpha = dotAlpha * 0.55f),
                    radius = dotRadius * 0.72f,
                    center = Offset(
                        center.x + (r2 * cos(theta2)).toFloat(),
                        center.y + (r2 * sin(theta2)).toFloat()
                    )
                )
            }

            // 4. Inner Precision Frame Circle + Honeycomb Sphere Core
            val coreR = maxR * 0.49f * pulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.24f),
                        colors.surfaceElevated.copy(alpha = 0.78f)
                    ),
                    center = center,
                    radius = coreR
                ),
                radius = coreR,
                center = center
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.58f),
                radius = coreR,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Rotating Hexagonal Honeycomb Grid inside the Core Sphere (from 00:02-00:14 of video_1)
            rotate(degrees = (phase * 180f / PI.toFloat()) * 0.25f, pivot = center) {
                val hexR = coreR * 0.28f
                val offsets = listOf(
                    Offset(0f, 0f),
                    Offset(hexR * 1.52f, 0f),
                    Offset(-hexR * 1.52f, 0f),
                    Offset(hexR * 0.76f, hexR * 1.32f),
                    Offset(-hexR * 0.76f, hexR * 1.32f),
                    Offset(hexR * 0.76f, -hexR * 1.32f),
                    Offset(-hexR * 0.76f, -hexR * 1.32f)
                )
                offsets.forEach { off ->
                    val hc = Offset(center.x + off.x, center.y + off.y)
                    val hexPath = Path()
                    for (k in 0 until 6) {
                        val ang = (k * 60.0 + 30.0) * PI / 180.0
                        val hx = hc.x + (hexR * 0.82f * cos(ang)).toFloat()
                        val hy = hc.y + (hexR * 0.82f * sin(ang)).toFloat()
                        if (k == 0) hexPath.moveTo(hx, hy) else hexPath.lineTo(hx, hy)
                    }
                    hexPath.close()
                    drawPath(
                        path = hexPath,
                        color = primaryColor.copy(alpha = if (coreState == CoreVisualState.IDLE) 0.24f else 0.14f),
                        style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
                    )
                }
            }

            // 5. Morphing Holographic Center Icon based on live state!
            when (coreState) {
                CoreVisualState.LISTENING -> {
                    // Concentric Glowing Microphone Icon (matches 00:08 of video_1!)
                    val micW = coreR * 0.34f
                    val micH = coreR * 0.54f
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(center.x - micW / 2f, center.y - micH * 0.72f),
                        size = Size(micW, micH),
                        cornerRadius = CornerRadius(micW / 2f, micW / 2f),
                        style = Stroke(width = 2.4.dp.toPx())
                    )
                    // Mic grille lines
                    for (g in -1..1) {
                        val gy = center.y - micH * 0.22f + g * (micH * 0.14f)
                        drawLine(
                            color = secondaryColor.copy(alpha = 0.75f),
                            start = Offset(center.x - micW * 0.28f, gy),
                            end = Offset(center.x + micW * 0.28f, gy),
                            strokeWidth = 1.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    // U-cradle arc + stand
                    val cradleR = micW * 0.85f
                    drawArc(
                        color = primaryColor,
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(center.x - cradleR, center.y - cradleR * 0.65f),
                        size = Size(cradleR * 2f, cradleR * 2f),
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawLine(
                        color = primaryColor,
                        start = Offset(center.x, center.y + cradleR * 1.35f),
                        end = Offset(center.x, center.y + cradleR * 1.85f),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = primaryColor,
                        start = Offset(center.x - cradleR * 0.55f, center.y + cradleR * 1.85f),
                        end = Offset(center.x + cradleR * 0.55f, center.y + cradleR * 1.85f),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                CoreVisualState.PROCESSING -> {
                    // Sweeping Chronograph / Radar Scan Dial (matches 00:12 & 00:20 of video_1!)
                    val dialR = coreR * 0.76f
                    drawArc(
                        color = primaryColor.copy(alpha = 0.90f),
                        startAngle = radarSweep,
                        sweepAngle = 85f,
                        useCenter = false,
                        topLeft = Offset(center.x - dialR, center.y - dialR),
                        size = Size(dialR * 2f, dialR * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val handRad = radarSweep * PI / 180.0
                    drawLine(
                        color = secondaryColor,
                        start = center,
                        end = Offset(center.x + (dialR * 0.85f * cos(handRad)).toFloat(), center.y + (dialR * 0.85f * sin(handRad)).toFloat()),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = primaryColor, radius = 3.5.dp.toPx(), center = center)
                }

                CoreVisualState.SPEAKING -> {
                    // Harmonic Vocal Ring Pulses inside the Core
                    for (rIdx in 1..3) {
                        val rippleFrac = ((phase / (2f * PI.toFloat())) + rIdx * 0.33f) % 1f
                        val rippleR = coreR * (0.25f + rippleFrac * 0.65f)
                        drawCircle(
                            color = primaryColor.copy(alpha = (1f - rippleFrac) * 0.75f),
                            radius = rippleR,
                            center = center,
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    }
                }

                else -> Unit
            }
        }

        // Crisp Brand Overlay during Boot, Idle, Speaking & Disabled (Mic & Radar take center stage when Listening/Processing)
        if (coreState == CoreVisualState.IDLE || coreState == CoreVisualState.BOOTING || coreState == CoreVisualState.DISABLED || coreState == CoreVisualState.SPEAKING) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "J A R V I S",
                    style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 3.sp, fontSize = 15.sp),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = primaryColor
                )
            }
        }
    }
}

package com.jarvis.redesigned.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun VoiceWaveform(
    isListening: Boolean,
    isSpeaking: Boolean,
    amplitude: Float,
    modifier: Modifier = Modifier
) {
    val colors = LocalJarvisColors.current
    val active = isListening || isSpeaking
    val barColor = when {
        isListening -> colors.success
        isSpeaking -> colors.accent
        else -> colors.textMuted
    }

    val transition = rememberInfiniteTransition(label = "voice_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(modifier = modifier.fillMaxWidth().height(26.dp)) {
        val barCount = 28
        val spacing = size.width / barCount
        val barWidth = (spacing * 0.42f).coerceAtLeast(2.5f)
        val centerY = size.height / 2f
        val energy = when {
            isListening -> amplitude.coerceIn(0.20f, 1.0f)
            isSpeaking -> 0.56f
            else -> 0.08f
        }
        for (i in 0 until barCount) {
            val normPos = (i.toFloat() / (barCount - 1)) * 2f - 1f
            val envelope = (1f - abs(normPos) * 0.70f).coerceAtLeast(0.18f)
            val wave = if (active) abs(sin(phase + i * 0.55f)).toFloat() * 0.72f + 0.28f else 0.20f
            val barHeight = (size.height * energy * envelope * wave).coerceIn(3f, size.height)
            val x = i * spacing + (spacing - barWidth) / 2f
            drawRoundRect(
                color = barColor.copy(alpha = if (active) 0.90f else 0.22f),
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

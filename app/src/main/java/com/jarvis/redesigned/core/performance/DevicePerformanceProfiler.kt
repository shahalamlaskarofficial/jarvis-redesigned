package com.jarvis.redesigned.core.performance

import com.jarvis.redesigned.core.telemetry.DeviceTelemetry

enum class PerformanceTier(
    val displayName: String,
    val localMaxTokens: Int,
    val historyWindow: Int,
    val coreTickStepDegrees: Int,
    val animationSpeedMultiplier: Float
) {
    LOW_END(
        displayName = "Eco / Low-RAM",
        localMaxTokens = 256,
        historyWindow = 4,
        coreTickStepDegrees = 30,
        animationSpeedMultiplier = 1.4f
    ),
    BALANCED(
        displayName = "Balanced",
        localMaxTokens = 512,
        historyWindow = 8,
        coreTickStepDegrees = 15,
        animationSpeedMultiplier = 1.0f
    ),
    HIGH_END(
        displayName = "High Performance",
        localMaxTokens = 768,
        historyWindow = 12,
        coreTickStepDegrees = 12,
        animationSpeedMultiplier = 0.9f
    )
}

object DevicePerformanceProfiler {
    fun classify(telemetry: DeviceTelemetry): PerformanceTier {
        return when {
            telemetry.isLowRamDevice ||
                telemetry.isPowerSaveMode ||
                telemetry.totalRamMb <= 3500L ||
                telemetry.batteryPercent in 1..15 -> PerformanceTier.LOW_END
            telemetry.totalRamMb >= 7000L && telemetry.cpuCores >= 8 -> PerformanceTier.HIGH_END
            else -> PerformanceTier.BALANCED
        }
    }
}

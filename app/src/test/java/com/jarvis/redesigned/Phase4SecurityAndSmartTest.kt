package com.jarvis.redesigned

import com.jarvis.redesigned.core.engine.CommandParser
import com.jarvis.redesigned.core.engine.OfflineSmartEngine
import com.jarvis.redesigned.core.engine.ParsedCommand
import com.jarvis.redesigned.core.engine.SearchEngineTarget
import com.jarvis.redesigned.core.performance.DevicePerformanceProfiler
import com.jarvis.redesigned.core.performance.PerformanceTier
import com.jarvis.redesigned.core.security.AesGcmCodec
import com.jarvis.redesigned.core.telemetry.DeviceTelemetry
import com.jarvis.redesigned.core.theme.ColorMath
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.KeyGenerator

class Phase4SecurityAndSmartTest {

    @Test
    fun aesGcmCodecEncryptsAndDecryptsRoundTrip() {
        val keyGen = KeyGenerator.getInstance("AES").apply { init(256) }
        val key = keyGen.generateKey()

        val secret = "sample-test-secret-token-9988"
        val encrypted = AesGcmCodec.encrypt(secret, key)
        assertNotEquals(secret, encrypted)
        assertTrue(encrypted.contains(":"))
        assertEquals(secret, AesGcmCodec.decrypt(encrypted, key))
    }

    @Test
    fun smartCommandParserHandlesNaturalLanguageAndSensitiveGuard() {
        assertEquals(
            ParsedCommand.OpenApp("YouTube"),
            CommandParser.parse("Hey Jarvis please can you open YouTube for me")
        )
        assertEquals(
            ParsedCommand.SetAlarm(6, 30, "JARVIS Alarm"),
            CommandParser.parse("please wake me up at 6:30 am")
        )
        assertEquals(
            ParsedCommand.WebSearch(SearchEngineTarget.YOUTUBE, "lofi beats"),
            CommandParser.parse("play lofi beats on youtube")
        )
        assertTrue(
            CommandParser.parse("send whatsapp message to Rahul") is ParsedCommand.SensitiveRequest
        )
    }

    @Test
    fun offlineSmartEngineEvaluatesMathUnitsAndMemory() {
        assertEquals(90.0, OfflineSmartEngine.evaluateMath("(45 + 15) * 3 / 2")!!, 0.001)
        assertEquals(12.0, OfflineSmartEngine.evaluateMath("sqrt(144)")!!, 0.001)

        val pctAnswer = OfflineSmartEngine.tryAnswer("what is 18% of 2450?", emptyList(), 80, false)
        assertNotNull(pctAnswer)
        assertTrue(pctAnswer!!.contains("441"))

        val unitAnswer = OfflineSmartEngine.tryAnswer("convert 100 c to f", emptyList(), 80, false)
        assertNotNull(unitAnswer)
        assertTrue(unitAnswer!!.contains("212"))

        val mem = listOf(MemoryEntity(key = "Name", value = "Shah Alam"))
        val whoAmI = OfflineSmartEngine.tryAnswer("who am i", mem, 80, false)
        assertTrue(whoAmI!!.contains("Shah Alam"))
    }

    @Test
    fun performanceProfilerClassifiesLowBalancedAndHighEndDevices() {
        val lowEnd = DeviceTelemetry(totalRamMb = 3000, cpuCores = 4, batteryPercent = 50)
        val balanced = DeviceTelemetry(totalRamMb = 6000, cpuCores = 8, batteryPercent = 65)
        val highEnd = DeviceTelemetry(totalRamMb = 12000, cpuCores = 8, batteryPercent = 90)
        val lowBattery = DeviceTelemetry(totalRamMb = 12000, cpuCores = 8, batteryPercent = 12)

        assertEquals(PerformanceTier.LOW_END, DevicePerformanceProfiler.classify(lowEnd))
        assertEquals(PerformanceTier.BALANCED, DevicePerformanceProfiler.classify(balanced))
        assertEquals(PerformanceTier.HIGH_END, DevicePerformanceProfiler.classify(highEnd))
        assertEquals(PerformanceTier.LOW_END, DevicePerformanceProfiler.classify(lowBattery))
    }

    @Test
    fun customColorMathNormalizesConvertsAndComputesContrast() {
        assertEquals("#E5A93B", ColorMath.normalizeHex("e5a93b"))
        assertEquals("#E5A93B", ColorMath.normalizeHex("invalid"))

        val argb = ColorMath.parseHexToArgb("#E5A93B")
        assertEquals("#E5A93B", ColorMath.argbToHex(argb))

        val hsl = ColorMath.argbToHsl(argb)
        val roundTrip = ColorMath.hslToArgb(hsl.hue, hsl.saturation, hsl.lightness)
        assertEquals(ColorMath.argbToHex(argb), ColorMath.argbToHex(roundTrip))

        assertTrue(ColorMath.isBrightColor(0xFFE5A93BL))
        assertFalse(ColorMath.isBrightColor(0xFF1A1A20L))
    }
}

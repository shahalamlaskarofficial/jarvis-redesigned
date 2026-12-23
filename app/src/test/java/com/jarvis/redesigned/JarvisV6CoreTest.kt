package com.jarvis.redesigned

import com.jarvis.redesigned.core.brain.JarvisToolSchemas
import com.jarvis.redesigned.core.brain.OfflineNeuralBrain
import com.jarvis.redesigned.core.brain.ToolExecutionResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JarvisV6CoreTest {

    @Test
    fun offlineNeuralBrainDecomposesMultiActionCompoundSentence() {
        val plan = OfflineNeuralBrain.planOffline(
            rawInput = "it's late, dim screen to 15%, mute volume, and wake me up at 6:30 am",
            memories = emptyList(),
            batteryPercent = 82,
            isOnline = false
        )
        val names = plan.toolCalls.map { it.name }
        assertTrue("Expected brightness tool", "set_brightness" in names)
        assertTrue("Expected volume tool", "set_volume" in names)
        assertTrue("Expected alarm tool", "set_alarm" in names)
    }

    @Test
    fun offlineNeuralBrainAutoLearnsPassiveMemoryNaturally() {
        val plan = OfflineNeuralBrain.planOffline(
            rawInput = "my physics exam is next Monday",
            memories = emptyList(),
            batteryPercent = 75,
            isOnline = false
        )
        assertEquals(1, plan.toolCalls.size)
        assertEquals("save_memory", plan.toolCalls.first().name)
        assertEquals("Physics Exam", plan.toolCalls.first().args.getString("key"))
        assertEquals("next Monday", plan.toolCalls.first().args.getString("value"))
    }

    @Test
    fun localToolCallExtractorParsesStructuredJson() {
        val raw = "Sure, turning it on.\n{\"tool\":\"set_flashlight\",\"args\":{\"state\":\"on\"}}"
        val extracted = JarvisToolSchemas.extractLocalToolCall(raw)
        assertNotNull(extracted)
        assertEquals("set_flashlight", extracted!!.name)
        assertEquals("on", extracted.args.getString("state"))
    }

    @Test
    fun geminiAndOpenAiFunctionSchemasBuildCleanly() {
        val geminiTools = JarvisToolSchemas.buildGeminiToolsPayload()
        val decls = geminiTools.getJSONObject(0).getJSONArray("functionDeclarations")
        assertTrue(decls.length() >= 15)

        val openAiTools = JarvisToolSchemas.buildOpenAiToolsPayload()
        assertEquals(decls.length(), openAiTools.length())

        val reply = OfflineNeuralBrain.formatJarvisButlerReply(
            listOf(
                ToolExecutionResult("set_flashlight", "Torch ON", true, "Flashlight turned on."),
                ToolExecutionResult("set_volume", "Volume MUTE", true, "Media volume muted.")
            )
        )
        assertTrue(reply.startsWith("All set, sir."))
    }
}

package com.jarvis.redesigned

import com.jarvis.redesigned.core.agents.DetectedEmotion
import com.jarvis.redesigned.core.agents.EmotionAnalyzer
import com.jarvis.redesigned.core.agents.IntelligentMemoryRetriever
import com.jarvis.redesigned.core.agents.QualityEvaluator
import com.jarvis.redesigned.core.dev.StaticCodeReviewer
import com.jarvis.redesigned.core.engine.CommandParser
import com.jarvis.redesigned.core.engine.MediaCommandType
import com.jarvis.redesigned.core.engine.ParsedCommand
import com.jarvis.redesigned.core.engine.SearchEngineTarget
import com.jarvis.redesigned.core.research.HtmlTextExtractor
import com.jarvis.redesigned.core.voice.JarvisVoiceService
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase5CompleteFeatureTest {

    @Test
    fun emotionAndQualityEvaluationWork() {
        assertEquals(DetectedEmotion.URGENT, EmotionAnalyzer.detect("I need this fixed ASAP immediately"))
        assertEquals(DetectedEmotion.STRESSED, EmotionAnalyzer.detect("I am so stressed about my exam tomorrow"))
        assertEquals(DetectedEmotion.HAPPY, EmotionAnalyzer.detect("Awesome, it worked!"))

        val high = QualityEvaluator.evaluate("Explain physics", "Newton's law states:\n• Force equals mass times acceleration.", true)
        assertTrue(high.score >= 80)
    }

    @Test
    fun intelligentMemoryRetrieverRanksBestMatchFirst() {
        val memories = listOf(
            MemoryEntity(key = "Favorite Food", value = "Biryani", category = "Personal"),
            MemoryEntity(key = "Physics Exam Date", value = "Monday 10 AM", category = "Schedule"),
            MemoryEntity(key = "City", value = "Silchar", category = "Personal")
        )
        val ranked = IntelligentMemoryRetriever.retrieveRelevant("When is my physics exam?", memories, limit = 2)
        assertEquals("Physics Exam Date", ranked.first().key)
    }

    @Test
    fun v5CommandParserHandlesMediaResearchSmartHomeAndReminders() {
        assertEquals(ParsedCommand.MediaControl(MediaCommandType.NEXT), CommandParser.parse("next track"))
        assertEquals(ParsedCommand.ReadClipboard, CommandParser.parse("read clipboard"))
        assertEquals(ParsedCommand.RunSpeedTest, CommandParser.parse("run internet speed test"))
        assertEquals(ParsedCommand.ControlSmartDevice("bedroom light", true), CommandParser.parse("turn on bedroom light"))
        assertEquals(ParsedCommand.DeepResearch("quantum computing"), CommandParser.parse("research quantum computing"))
        assertEquals(ParsedCommand.WebSearch(SearchEngineTarget.IMAGES, "nebula"), CommandParser.parse("search images for nebula"))
        assertEquals(ParsedCommand.AddReminder("drink water", 20L), CommandParser.parse("remind me to drink water in 20 minutes"))
    }

    @Test
    fun customWakeWordAndHtmlExtractorAndStaticReviewerWork() {
        assertEquals("flashlight on", JarvisVoiceService.extractAfterWakeWord("hey friday flashlight on", "hey friday"))

        val html = "<html><head><title>Jarvis Site</title><script>var x=1;</script></head><body><h1>Hello World</h1></body></html>"
        assertEquals("Jarvis Site", HtmlTextExtractor.extractTitle(html))
        assertEquals("Jarvis Site Hello World", HtmlTextExtractor.extractReadableText(html))

        val review = StaticCodeReviewer.reviewCode("val x = y!!\nThread.sleep(1000)")
        assertTrue(review.contains("NULL SAFETY"))
        assertTrue(review.contains("PERFORMANCE"))
    }
}

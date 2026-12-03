package com.jarvis.redesigned

import com.jarvis.redesigned.core.ai.ActionProposalParser
import com.jarvis.redesigned.core.engine.CommandParser
import com.jarvis.redesigned.core.engine.ParsedCommand
import com.jarvis.redesigned.core.language.JarvisLanguage
import com.jarvis.redesigned.core.language.LanguageDetector
import com.jarvis.redesigned.core.voice.JarvisVoiceService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Phase2CoreTest {

    @Test
    fun detectsEnglishHindiAssameseAndBengali() {
        assertEquals(JarvisLanguage.ENGLISH, LanguageDetector.detect("Explain black holes"))
        assertEquals(JarvisLanguage.HINDI, LanguageDetector.detect("मौसम कैसा है"))
        assertEquals(JarvisLanguage.ASSAMESE, LanguageDetector.detect("মই অসমীয়া কওঁ আৰু টৰ্চ অন কৰা"))
        assertEquals(JarvisLanguage.BENGALI, LanguageDetector.detect("আজকের আবহাওয়া কেমন"))
    }

    @Test
    fun parsesMultilingualOfflineCommands() {
        assertEquals(ParsedCommand.Flashlight(true), CommandParser.parse("फ्लैशलाइट चालू करो"))
        assertEquals(ParsedCommand.Flashlight(false), CommandParser.parse("টৰ্চ বন্ধ কৰা"))
        assertEquals(ParsedCommand.SystemDiagnostics, CommandParser.parse("বেটাৰী দেখাওক"))
        assertEquals(ParsedCommand.OpenApp("YouTube"), CommandParser.parse("YouTube खोलो"))
    }

    @Test
    fun extractsStructuredCloudActionProposalsSafely() {
        val raw = "I can turn on your flashlight for you.\n[[ACTION_PROPOSAL: flashlight on]]"
        val parsed = ActionProposalParser.extract(raw)
        assertEquals("I can turn on your flashlight for you.", parsed.cleanText)
        assertEquals("flashlight on", parsed.proposedCommand)
    }

    @Test
    fun extractsCommandAfterWakeWord() {
        assertEquals("turn on flashlight", JarvisVoiceService.extractAfterWakeWord("Hey Jarvis turn on flashlight"))
        assertEquals("ব্যাটারি", JarvisVoiceService.extractAfterWakeWord("জার্ভিস ব্যাটারি"))
        assertNull(JarvisVoiceService.extractAfterWakeWord("hello world"))
    }
}

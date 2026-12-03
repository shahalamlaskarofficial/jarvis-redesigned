package com.jarvis.redesigned.core.language

import java.util.Locale

enum class JarvisLanguage(
    val code: String,
    val displayName: String,
    val bcp47Tag: String,
    val aiReplyInstruction: String
) {
    AUTO(
        code = "AUTO",
        displayName = "Auto Detect",
        bcp47Tag = "en-IN",
        aiReplyInstruction = "Match the exact language and script used by the user."
    ),
    ENGLISH(
        code = "EN",
        displayName = "English",
        bcp47Tag = "en-IN",
        aiReplyInstruction = "Respond clearly in English."
    ),
    HINDI(
        code = "HI",
        displayName = "हिन्दी (Hindi)",
        bcp47Tag = "hi-IN",
        aiReplyInstruction = "Respond naturally in Hindi (Devanagari script)."
    ),
    ASSAMESE(
        code = "AS",
        displayName = "অসমীয়া (Assamese)",
        bcp47Tag = "as-IN",
        aiReplyInstruction = "Respond naturally in Assamese (অসমীয়া script)."
    ),
    BENGALI(
        code = "BN",
        displayName = "বাংলা (Bengali)",
        bcp47Tag = "bn-IN",
        aiReplyInstruction = "Respond naturally in Bengali (বাংলা script)."
    );

    companion object {
        fun fromCode(code: String?): JarvisLanguage {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AUTO
        }
    }
}

object LanguageDetector {

    // Assamese-exclusive Unicode letters: ৰ (U+09F0) and ৱ (U+09F1)
    private const val ASSAMESE_RA = '\u09F0'
    private const val ASSAMESE_WA = '\u09F1'

    private val assameseMarkers = listOf(
        "মই", "তুমি", "আপুনি", "কৰা", "কৰক", "খোলা", "বন্ধ", "কিমানে", "কিমান",
        "বজাৰ", "হয়", "নহয়", "পোহৰ", "বেটাৰী", "সময়"
    )

    fun detect(text: String, preferred: JarvisLanguage = JarvisLanguage.AUTO): JarvisLanguage {
        if (preferred != JarvisLanguage.AUTO) return preferred
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return JarvisLanguage.ENGLISH

        var devanagariCount = 0
        var bengaliAssameseCount = 0
        var hasAssameseExclusiveChar = false

        for (ch in trimmed) {
            when (ch.code) {
                in 0x0900..0x097F -> devanagariCount++
                in 0x0980..0x09FF -> {
                    bengaliAssameseCount++
                    if (ch == ASSAMESE_RA || ch == ASSAMESE_WA) {
                        hasAssameseExclusiveChar = true
                    }
                }
            }
        }

        if (devanagariCount > 0 && devanagariCount >= bengaliAssameseCount) {
            return JarvisLanguage.HINDI
        }

        if (bengaliAssameseCount > 0) {
            if (hasAssameseExclusiveChar || assameseMarkers.any { trimmed.contains(it) }) {
                return JarvisLanguage.ASSAMESE
            }
            return JarvisLanguage.BENGALI
        }

        return JarvisLanguage.ENGLISH
    }

    /**
     * Translates common Hindi, Assamese, and Bengali device control phrases
     * into canonical Layer A commands so native device actions work 100% offline.
     */
    fun normalizeToNativeCommand(input: String): String {
        val t = input.trim()
        val lower = t.lowercase(Locale.ROOT)

        // Flashlight aliases (Hindi / Assamese / Bengali)
        val hasTorchWord = lower.contains("फ्लैशलाइट") || lower.contains("टॉर्च") ||
            lower.contains("টৰ্চ") || lower.contains("টর্চ") ||
            lower.contains("ফ্ল্যাশলাইট") || lower.contains("ফ্লেছলাইট")
        if (hasTorchWord) {
            return when {
                lower.contains("बंद") || lower.contains("ऑफ") || lower.contains("বন্ধ") || lower.contains("অফ") -> "flashlight off"
                lower.contains("चालू") || lower.contains("ऑन") || lower.contains("অন") || lower.contains("চালু") || lower.contains("জ্বালা") -> "flashlight on"
                else -> "flashlight"
            }
        }

        // Diagnostics / Battery aliases
        if (lower.contains("बैटरी") || lower.contains("বেটাৰী") || lower.contains("ব্যাটারি")) {
            return "battery"
        }

        // Time aliases
        if (lower.contains("कितने बजे") || lower.contains("समय क्या") ||
            lower.contains("সময় কিমান") || lower.contains("এতিয়া কিমান বাজিছে") ||
            lower.contains("কটা বাজে") || lower.contains("সময় কত")
        ) {
            return "time"
        }

        // Volume aliases
        val hasVolWord = lower.contains("आवाज") || lower.contains("वॉल्यूम") ||
            lower.contains("ভলিউম") || lower.contains("শব্দ") || lower.contains("আওয়াজ")
        if (hasVolWord) {
            return when {
                lower.contains("म्यूट") || lower.contains("बंद") || lower.contains("মিউট") || lower.contains("বন্ধ") -> "volume mute"
                lower.contains("बढ़ा") || lower.contains("ज़्यादा") || lower.contains("বঢ়া") || lower.contains("বাড়া") -> "volume up"
                lower.contains("कम") || lower.contains("কমা") -> "volume down"
                else -> t
            }
        }

        // Wi-Fi / Bluetooth aliases
        if (lower.contains("वाई-फाई") || lower.contains("वाईफाई") || lower.contains("ৱাই-ফাই") || lower.contains("ওয়াই-ফাই")) {
            return "open wifi"
        }
        if (lower.contains("ब्लूटूथ") || lower.contains("ব্লুটুথ")) {
            return "open bluetooth"
        }

        // Open app aliases: "<App> खोलो" / "<App> খোলা" / "<App> খোলো"
        val suffixOpen = Regex("^(.+?)\\s+(?:खोलो|खोलें|খোলা|খোলক|খোলো|খুলুন)$")
        suffixOpen.matchEntire(t)?.let { match ->
            return "open ${match.groupValues[1].trim()}"
        }

        return t
    }
}

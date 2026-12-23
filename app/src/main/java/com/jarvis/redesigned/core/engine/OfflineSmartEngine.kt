package com.jarvis.redesigned.core.engine

import com.jarvis.redesigned.data.local.entity.MemoryEntity
import java.security.SecureRandom
import java.text.DecimalFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Pure Kotlin Smart Offline Intelligence Engine (Layer A).
 * Gives JARVIS genuine offline reasoning for math, unit conversions, utilities,
 * natural memory lookup, study concepts, and context-aware conversation with zero API keys.
 */
object OfflineSmartEngine {

    private val numberFormat = DecimalFormat("#,##0.######")
    private val secureRandom = SecureRandom()

    private val percentageOfRegex = Regex(
        "^(?:what(?:'s| is)\\s+|calculate\\s+)?(-?\\d+(?:\\.\\d+)?)\\s*%\\s*(?:of)\\s*(-?\\d+(?:\\.\\d+)?)\\??$",
        RegexOption.IGNORE_CASE
    )
    private val convertRegex = Regex(
        "^(?:convert\\s+|what(?:'s| is)\\s+)?(-?\\d+(?:\\.\\d+)?)\\s*([a-zA-Z°/]+)\\s+(?:to|in|into)\\s+([a-zA-Z°/]+)\\??$",
        RegexOption.IGNORE_CASE
    )

    private val offlineKnowledge: List<Pair<List<String>, String>> = listOf(
        listOf("newton's first law", "inertia") to
            "Newton's First Law (Law of Inertia): An object remains at rest or in uniform motion in a straight line unless acted upon by a net external force.",
        listOf("newton's second law", "f = ma") to
            "Newton's Second Law: The rate of change of momentum is directly proportional to the applied force ($F = ma$, or $F = dp/dt$).",
        listOf("newton's third law") to
            "Newton's Third Law: For every action, there is an equal and opposite reaction acting on two different bodies.",
        listOf("ohm's law", "ohms law") to
            "Ohm's Law: At constant temperature, the current through a conductor is directly proportional to the voltage across it: V = I × R.",
        listOf("photosynthesis") to
            "Photosynthesis: Plants convert CO₂ and H₂O into glucose (C₆H₁₂O₆) and O₂ using sunlight and chlorophyll: 6CO₂ + 6H₂O → C₆H₁₂O₆ + 6O₂.",
        listOf("mitosis") to
            "Mitosis: Equational cell division producing two genetically identical diploid daughter cells (Prophase → Metaphase → Anaphase → Telophase).",
        listOf("meiosis") to
            "Meiosis: Reductional cell division producing four genetically distinct haploid gametes (n) from a diploid cell (2n).",
        listOf("avogadro", "mole concept") to
            "Avogadro's Number: 1 mole of any substance contains exactly 6.022 × 10²³ elementary entities (atoms, molecules, or ions).",
        listOf("quadratic formula") to
            "Quadratic Formula: For ax² + bx + c = 0, x = (-b ± √(b² - 4ac)) / 2a. The discriminant D = b² - 4ac determines the nature of roots.",
        listOf("pythagoras", "pythagorean theorem") to
            "Pythagorean Theorem: In a right-angled triangle, a² + b² = c², where c is the hypotenuse.",
        listOf("what is ai", "artificial intelligence") to
            "Artificial Intelligence (AI) is the simulation of intelligent behavior by machines—spanning rule-based engines, machine learning, neural networks, and language models.",
        listOf("what is api") to
            "An API (Application Programming Interface) is a structured contract that lets two software systems exchange requests and data reliably.",
        listOf("what is ram") to
            "RAM (Random Access Memory) is fast, volatile working memory holding active apps and OS data while your device is powered on.",
        listOf("speed of light") to
            "Speed of light in vacuum (c) = 299,792,458 m/s (approximately 3 × 10⁸ m/s)."
    )

    private val jokes = listOf(
        "Why do programmers prefer dark mode? Because light attracts bugs.",
        "I told my Android phone I needed a break. It immediately enabled Battery Saver.",
        "There are 10 kinds of people in the world: those who understand binary and those who don't.",
        "A SQL query walks into a bar, walks up to two tables and asks: 'Can I join you?'"
    )

    fun tryAnswer(
        rawInput: String,
        memories: List<MemoryEntity>,
        batteryPercent: Int,
        isOnline: Boolean
    ): String? {
        val text = rawInput.trim()
        if (text.isEmpty()) return null
        val lower = text.lowercase(Locale.ROOT).trimEnd('?', '!', '.')

        // 1. Percentage calculation: "18% of 2450"
        percentageOfRegex.matchEntire(text)?.let { m ->
            val pct = m.groupValues[1].toDoubleOrNull()
            val base = m.groupValues[2].toDoubleOrNull()
            if (pct != null && base != null) {
                val res = (pct / 100.0) * base
                return "${numberFormat.format(pct)}% of ${numberFormat.format(base)} = ${numberFormat.format(res)}"
            }
        }

        // 2. Unit conversion: "convert 5 km to miles", "37 c to f"
        convertRegex.matchEntire(text)?.let { m ->
            val amount = m.groupValues[1].toDoubleOrNull()
            val from = m.groupValues[2].lowercase(Locale.ROOT)
            val to = m.groupValues[3].lowercase(Locale.ROOT)
            if (amount != null) {
                convertUnits(amount, from, to)?.let { return it }
            }
        }

        // 3. Mathematical expression evaluation
        extractMathExpression(text)?.let { expr ->
            evaluateMath(expr)?.let { value ->
                return "$expr = ${numberFormat.format(value)}"
            }
        }

        // 4. Smart Utilities (Password, Coin Flip, Dice, Random Number)
        if (lower.contains("generate password") || lower.contains("random password") || lower == "password") {
            val pw = generateStrongPassword(14)
            return "Generated 14-character strong password (not logged to cloud):\n$pw"
        }
        if (lower.contains("flip a coin") || lower == "coin flip" || lower == "toss a coin") {
            return if (secureRandom.nextBoolean()) "Coin flip: Heads." else "Coin flip: Tails."
        }
        if (lower.contains("roll a dice") || lower.contains("roll dice") || lower == "dice") {
            return "Dice roll: ${secureRandom.nextInt(6) + 1}"
        }
        if (lower.contains("tell me a joke") || lower == "joke") {
            return jokes[secureRandom.nextInt(jokes.size)]
        }

        // 5. Identity & Context-Aware Conversation
        val storedName = memories.firstOrNull {
            it.key.equals("name", ignoreCase = true) || it.key.equals("my name", ignoreCase = true)
        }?.value

        if (lower in setOf("hi", "hello", "hey", "yo", "namaste", "namaskar", "hii", "hola", "hey jarvis", "hi jarvis")) {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val salutation = when (hour) {
                in 5..11 -> "Good morning"
                in 12..16 -> "Good afternoon"
                in 17..20 -> "Good evening"
                else -> "Hello"
            }
            val who = if (!storedName.isNullOrBlank()) ", $storedName" else ""
            val status = if (isOnline) "Online" else "Offline"
            return "$salutation$who. Battery is at $batteryPercent% ($status). Ask me a calculation, unit conversion, device command, or connect a free Gemini/Local AI model in Settings for open-ended questions."
        }

        if (lower.contains("how are you") || lower == "how r u") {
            return "All core subsystems are running smoothly—battery is at $batteryPercent%. What can I handle for you?"
        }

        if (lower == "thanks" || lower == "thank you" || lower == "thx" || lower == "nice" || lower == "cool") {
            return "Anytime. Just tap the core or type whenever you need something."
        }

        if (lower == "who am i" || lower == "what is my name" || lower == "what's my name") {
            return if (!storedName.isNullOrBlank()) {
                "You told me your name is $storedName."
            } else {
                "You haven't saved your name yet. Say \"my name is [Your Name]\" and I'll remember it locally."
            }
        }

        if (lower.contains("who are you") || lower.contains("what are you") || lower.contains("who made you") || lower.contains("who created you")) {
            return "I am JARVIS – Redesigned (v4.0), a free-first modular Android assistant with offline device control, smart math & unit tools, custom workflows, sandboxed skills, optional Local LiteRT AI, and optional Cloud AI."
        }

        // 6. Smart Fuzzy Personal Memory Search
        if (memories.isNotEmpty() && (lower.startsWith("what") || lower.startsWith("where") || lower.startsWith("when") || lower.startsWith("do you know") || lower.startsWith("tell me my"))) {
            val matchedMem = memories.firstOrNull { mem ->
                val k = mem.key.lowercase(Locale.ROOT)
                k.length >= 3 && lower.contains(k)
            }
            if (matchedMem != null) {
                return "From your local memory — ${matchedMem.key}: ${matchedMem.value}"
            }
        }

        // 7. Offline Quick-Reference Knowledge Base (Physics / Bio / Chem / CS)
        for ((keywords, answer) in offlineKnowledge) {
            if (keywords.any { lower.contains(it) }) {
                return answer
            }
        }

        return null
    }

    fun evaluateMath(rawExpression: String): Double? {
        val cleaned = rawExpression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(",", "")
            .trim()
        if (cleaned.isEmpty()) return null
        if (!cleaned.any { it.isDigit() }) return null
        // Must contain an operator or function so plain numbers like "2026" don't hijack chat
        val hasOperator = cleaned.any { it in "+-*/^()" } ||
            listOf("sqrt", "sin", "cos", "tan", "log", "ln", "abs").any { cleaned.lowercase().contains(it) }
        if (!hasOperator) return null

        return runCatching {
            val parser = MathRecursiveParser(cleaned)
            val result = parser.parseExpression()
            if (parser.isAtEnd() && result.isFinite()) result else null
        }.getOrNull()
    }

    private fun extractMathExpression(input: String): String? {
        val stripped = input
            .replace(Regex("^(?:calculate|compute|solve|eval|evaluate|what(?:'s| is))\\s+", RegexOption.IGNORE_CASE), "")
            .trimEnd('?', ' ')
            .replace(Regex("\\bplus\\b", RegexOption.IGNORE_CASE), "+")
            .replace(Regex("\\bminus\\b", RegexOption.IGNORE_CASE), "-")
            .replace(Regex("\\b(?:times|multiplied by)\\b", RegexOption.IGNORE_CASE), "*")
            .replace(Regex("\\b(?:divided by|over)\\b", RegexOption.IGNORE_CASE), "/")
            .replace(Regex("\\bto the power of\\b", RegexOption.IGNORE_CASE), "^")
            .trim()

        val validChars = Regex("^[0-9a-zA-Z.+\\-*/^()×÷−\\s]+$")
        return if (validChars.matches(stripped)) stripped else null
    }

    fun convertUnits(value: Double, fromRaw: String, toRaw: String): String? {
        val from = normalizeUnit(fromRaw)
        val to = normalizeUnit(toRaw)
        if (from == to) return "${numberFormat.format(value)} $fromRaw = ${numberFormat.format(value)} $toRaw"

        // Temperature
        if (from in setOf("c", "f", "k") && to in setOf("c", "f", "k")) {
            val celsius = when (from) {
                "c" -> value
                "f" -> (value - 32.0) * 5.0 / 9.0
                "k" -> value - 273.15
                else -> return null
            }
            val result = when (to) {
                "c" -> celsius
                "f" -> celsius * 9.0 / 5.0 + 32.0
                "k" -> celsius + 273.15
                else -> return null
            }
            return "${numberFormat.format(value)} ${from.uppercase()} = ${numberFormat.format(result)} ${to.uppercase()}"
        }

        // Linear conversion tables (factor to base unit)
        val lengthToMeters = mapOf(
            "mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0,
            "in" to 0.0254, "ft" to 0.3048, "yd" to 0.9144, "mi" to 1609.344
        )
        val massToGrams = mapOf(
            "mg" to 0.001, "g" to 1.0, "kg" to 1000.0, "oz" to 28.349523, "lb" to 453.59237
        )
        val dataToMb = mapOf(
            "kb" to 1.0 / 1024.0, "mb" to 1.0, "gb" to 1024.0, "tb" to 1024.0 * 1024.0
        )
        val speedToMs = mapOf(
            "m/s" to 1.0, "km/h" to 1.0 / 3.6, "kmh" to 1.0 / 3.6, "mph" to 0.44704
        )

        for (table in listOf(lengthToMeters, massToGrams, dataToMb, speedToMs)) {
            val fFactor = table[from]
            val tFactor = table[to]
            if (fFactor != null && tFactor != null) {
                val res = (value * fFactor) / tFactor
                return "${numberFormat.format(value)} $from = ${numberFormat.format(res)} $to"
            }
        }
        return null
    }

    private fun normalizeUnit(raw: String): String {
        return when (raw.lowercase(Locale.ROOT).replace("°", "")) {
            "kilometer", "kilometers", "kilometre", "kilometres", "kms" -> "km"
            "meter", "meters", "metre", "metres" -> "m"
            "centimeter", "centimeters", "cms" -> "cm"
            "millimeter", "millimeters" -> "mm"
            "mile", "miles" -> "mi"
            "foot", "feet" -> "ft"
            "inch", "inches" -> "in"
            "yard", "yards" -> "yd"
            "kilogram", "kilograms", "kgs" -> "kg"
            "gram", "grams", "gms" -> "g"
            "pound", "pounds", "lbs" -> "lb"
            "ounce", "ounces" -> "oz"
            "celsius", "centigrade" -> "c"
            "fahrenheit" -> "f"
            "kelvin" -> "k"
            "kph", "kmph" -> "km/h"
            else -> raw.lowercase(Locale.ROOT).replace("°", "")
        }
    }

    private fun generateStrongPassword(length: Int): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%&*"
        return buildString(length) {
            repeat(length) {
                append(alphabet[secureRandom.nextInt(alphabet.length)])
            }
        }
    }

    private class MathRecursiveParser(private val input: String) {
        private var pos = 0

        fun isAtEnd(): Boolean {
            skipSpaces()
            return pos >= input.length
        }

        private fun skipSpaces() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        private fun eat(charToEat: Char): Boolean {
            skipSpaces()
            if (pos < input.length && input[pos] == charToEat) {
                pos++
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+') -> x + parseTerm()
                    eat('-') -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (true) {
                x = when {
                    eat('*') -> x * parsePower()
                    eat('/') -> {
                        val denom = parsePower()
                        if (denom == 0.0) throw ArithmeticException("Division by zero")
                        x / denom
                    }
                    else -> return x
                }
            }
        }

        private fun parsePower(): Double {
            var x = parseFactor()
            if (eat('^')) {
                x = x.pow(parsePower())
            }
            return x
        }

        private fun parseFactor(): Double {
            if (eat('+')) return parseFactor()
            if (eat('-')) return -parseFactor()

            skipSpaces()
            val startPos = pos
            if (eat('(')) {
                val x = parseExpression()
                if (!eat(')')) throw IllegalArgumentException("Missing closing ')'")
                return x
            }

            if (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
                while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) pos++
                return input.substring(startPos, pos).toDouble()
            }

            if (pos < input.length && input[pos].isLetter()) {
                while (pos < input.length && input[pos].isLetter()) pos++
                val name = input.substring(startPos, pos).lowercase(Locale.ROOT)
                return when (name) {
                    "pi" -> PI
                    "e" -> Math.E
                    "sqrt" -> sqrt(parseFactor())
                    "abs" -> abs(parseFactor())
                    "sin" -> sin(Math.toRadians(parseFactor()))
                    "cos" -> cos(Math.toRadians(parseFactor()))
                    "tan" -> tan(Math.toRadians(parseFactor()))
                    "log" -> log10(parseFactor())
                    "ln" -> ln(parseFactor())
                    else -> throw IllegalArgumentException("Unknown function: $name")
                }
            }

            throw IllegalArgumentException("Unexpected character at $pos")
        }
    }
}

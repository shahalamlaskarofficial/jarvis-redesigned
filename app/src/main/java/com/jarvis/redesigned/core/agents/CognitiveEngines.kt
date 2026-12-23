package com.jarvis.redesigned.core.agents

import com.jarvis.redesigned.core.telemetry.DeviceTelemetry
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.data.local.entity.TaskEntity
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.Calendar
import java.util.Locale

enum class DetectedEmotion(val label: String, val aiGuidance: String) {
    NEUTRAL("Neutral", "Maintain balanced, crisp helpfulness."),
    STRESSED("Stressed", "User sounds stressed or overwhelmed. Stay calm, reassuring, and break steps down simply."),
    FRUSTRATED("Frustrated", "User sounds frustrated. Acknowledge briefly without fluff and jump straight to the fix."),
    URGENT("Urgent", "User needs speed. Lead with the immediate direct solution in bullet points."),
    HAPPY("Positive", "User is upbeat. Match with warm, concise energy."),
    CURIOUS("Curious", "User wants to learn. Provide clear structure and concrete examples.")
}

object EmotionAnalyzer {
    private val stressedWords = listOf("stressed", "anxious", "overwhelmed", "tired", "exhausted", "panic", "worried", "exam tomorrow")
    private val frustratedWords = listOf("broken", "not working", "wtf", "annoying", "hate", "stupid", "failed again", "stuck", "hurts")
    private val urgentWords = listOf("urgent", "asap", "immediately", "quickly", "emergency", "right now", "fast")
    private val happyWords = listOf("awesome", "great", "amazing", "works!", "worked", "thank you", "love it", "nice!")
    private val curiousWords = listOf("why ", "how does", "explain", "teach me", "what is", "compare")

    fun detect(text: String): DetectedEmotion {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            urgentWords.any { lower.contains(it) } -> DetectedEmotion.URGENT
            frustratedWords.any { lower.contains(it) } -> DetectedEmotion.FRUSTRATED
            stressedWords.any { lower.contains(it) } -> DetectedEmotion.STRESSED
            happyWords.any { lower.contains(it) } -> DetectedEmotion.HAPPY
            curiousWords.any { lower.contains(it) } -> DetectedEmotion.CURIOUS
            else -> DetectedEmotion.NEUTRAL
        }
    }
}

data class QualityEvaluation(val score: Int, val reflectionNote: String)

object QualityEvaluator {
    fun evaluate(prompt: String, reply: String, isOffline: Boolean): QualityEvaluation {
        var score = 72
        val trimmed = reply.trim()
        if (trimmed.length >= 24) score += 8
        if (trimmed.length >= 80 && prompt.length > 25) score += 6
        if (trimmed.contains("\n") || trimmed.contains("•")) score += 5
        if (trimmed.contains("error", ignoreCase = true) || trimmed.contains("failed", ignoreCase = true)) score -= 18
        if (trimmed.contains("unavailable", ignoreCase = true)) score -= 12
        if (trimmed.length < 8) score -= 25
        val clamped = score.coerceIn(20, 99)
        val note = when {
            clamped >= 88 -> "High clarity & complete (${if (isOffline) "Offline" else "Verified"})"
            clamped >= 70 -> "Solid direct response"
            else -> "Fallback / partial context"
        }
        return QualityEvaluation(clamped, note)
    }
}

object IntelligentMemoryRetriever {
    fun retrieveRelevant(query: String, memories: List<MemoryEntity>, limit: Int = 6): List<MemoryEntity> {
        if (memories.isEmpty()) return emptyList()
        val queryTokens = tokenize(query)
        if (queryTokens.isEmpty()) return memories.take(limit)

        return memories
            .map { mem ->
                val keyTokens = tokenize(mem.key)
                val valTokens = tokenize(mem.value)
                var score = 0
                for (qt in queryTokens) {
                    if (mem.key.equals(qt, ignoreCase = true)) score += 10
                    if (qt in keyTokens) score += 5
                    if (qt in valTokens) score += 2
                    if (mem.category.equals(qt, ignoreCase = true)) score += 3
                }
                mem to score
            }
            .sortedWith(compareByDescending<Pair<MemoryEntity, Int>> { it.second }.thenByDescending { it.first.updatedAt })
            .take(limit)
            .map { it.first }
    }

    private fun tokenize(text: String): Set<String> {
        return text.lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9\\u0900-\\u09FF]+"))
            .filter { it.length >= 2 }
            .toSet()
    }
}

object ProactiveAdvisor {
    data class ProactiveSuggestion(val title: String, val subtitle: String, val actionCommand: String)

    fun suggest(
        telemetry: DeviceTelemetry,
        tasks: List<TaskEntity>,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): ProactiveSuggestion {
        val urgentTask = tasks.firstOrNull { it.status == "PENDING" && it.priority == "HIGH" }
        return when {
            telemetry.batteryTempC >= 40f -> ProactiveSuggestion(
                title = "Thermal Advisory (${String.format(Locale.ROOT, "%.1f", telemetry.batteryTempC)}°C)",
                subtitle = "Run diagnostics or reduce animation load",
                actionCommand = "system diagnostics"
            )
            telemetry.batteryPercent in 1..20 && !telemetry.isCharging -> ProactiveSuggestion(
                title = "Low Battery (${telemetry.batteryPercent}%)",
                subtitle = "Enable Night mode to conserve OLED power",
                actionCommand = "night mode"
            )
            urgentTask != null -> ProactiveSuggestion(
                title = "High-Priority Task Pending",
                subtitle = urgentTask.title,
                actionCommand = urgentTask.linkedCommand.ifBlank { "daily briefing" }
            )
            hourOfDay in 5..10 -> ProactiveSuggestion(
                title = "Morning Briefing Ready",
                subtitle = "Check weather, schedule, battery & unread alerts",
                actionCommand = "daily briefing"
            )
            hourOfDay in 22..23 || hourOfDay in 0..4 -> ProactiveSuggestion(
                title = "Late-Night Comfort",
                subtitle = "Activate Night mode for dim display & silence",
                actionCommand = "night mode"
            )
            else -> ProactiveSuggestion(
                title = "Focus Sprint Available",
                subtitle = "Start a 25-minute Study session with muted audio",
                actionCommand = "start study session"
            )
        }
    }
}

data class AgentMessage(val agentName: String, val output: String)

data class MultiAgentReport(
    val finalAnswer: String,
    val trace: List<AgentMessage>,
    val quality: QualityEvaluation
)

object MultiAgentOrchestrator {
    suspend fun runParallelPlan(
        goal: String,
        isOnline: Boolean,
        researchFetcher: suspend (String) -> String,
        aiSynthesizer: (suspend (String) -> String?)? = null
    ): MultiAgentReport = coroutineScope {
        val emotion = EmotionAnalyzer.detect(goal)
        val lower = goal.lowercase(Locale.ROOT)
        val isDevGoal = listOf("code", "kotlin", "python", "api", "bug", "debug", "app", "github", "build").any { lower.contains(it) }

        val plannerJob = async {
            val steps = buildList {
                add("1. Clarify scope & constraints for: ${goal.take(70)}")
                if (isDevGoal) {
                    add("2. Design modular architecture & edge-case checks")
                    add("3. Implement, write unit tests, and run CI verification")
                } else {
                    add("2. Gather verified context & key facts")
                    add("3. Synthesize clear actionable takeaways")
                }
            }.joinToString("\n")
            AgentMessage("PlannerAgent", steps)
        }

        val specialistJob = async {
            if (isDevGoal) {
                AgentMessage(
                    "CodeAgent",
                    "Detected engineering task. Recommended workflow: decouple UI & logic, validate nullability/IO timeouts, and verify with JUnit tests."
                )
            } else if (isOnline) {
                val research = runCatching { researchFetcher(goal) }.getOrElse { "Live web lookup skipped." }
                AgentMessage("ResearchAgent", research)
            } else {
                AgentMessage("ResearchAgent", "Operating offline — relying on local knowledge & memory vault.")
            }
        }

        val results = awaitAll(plannerJob, specialistJob)
        val plannerMsg = results[0]
        val specialistMsg = results[1]

        val synthesized = aiSynthesizer?.invoke(
            "Goal: $goal\nUser tone: ${emotion.label}\nPlanner:\n${plannerMsg.output}\nSpecialist:\n${specialistMsg.output}\nSynthesize a sharp, helpful final response."
        )

        val finalDraft = synthesized?.takeIf { it.isNotBlank() } ?: buildString {
            appendLine("Multi-Agent Execution Plan (${emotion.label} tone):")
            appendLine(plannerMsg.output)
            appendLine()
            appendLine("${specialistMsg.agentName} Findings:")
            append(specialistMsg.output)
        }.trim()

        val quality = QualityEvaluator.evaluate(goal, finalDraft, !isOnline)
        val criticMsg = AgentMessage("CriticAgent", "Quality Score: ${quality.score}/100 — ${quality.reflectionNote}")

        MultiAgentReport(finalDraft, listOf(plannerMsg, specialistMsg, criticMsg), quality)
    }
}

package com.jarvis.redesigned.core.ai

import com.jarvis.redesigned.core.engine.ExecutionLayer
import com.jarvis.redesigned.core.language.JarvisLanguage

data class ChatTurn(
    val isUser: Boolean,
    val text: String
)

data class AiRequest(
    val userMessage: String,
    val history: List<ChatTurn>,
    val memorySummary: String,
    val detectedLanguage: JarvisLanguage,
    val personalityInstruction: String = "",
    val modeInstruction: String = ""
) {
    fun buildSystemPrompt(): String = buildString {
        appendLine("You are JARVIS – Redesigned, a modular Android AI assistant.")
        if (personalityInstruction.isNotBlank()) {
            appendLine("Personality style: $personalityInstruction")
        }
        if (modeInstruction.isNotBlank()) {
            appendLine("Active mode directive: $modeInstruction")
        }
        appendLine(detectedLanguage.aiReplyInstruction)
        appendLine("Never fabricate device actions or claim you executed an Android command.")
        appendLine("If the user asks for an Android device action (open app, flashlight, timer, alarm, volume, brightness, diagnostics), you may append at the very end:")
        appendLine("[[ACTION_PROPOSAL: <exact short native command>]]")
        appendLine("The Android app will validate and ask the user before running any proposed action.")
        if (memorySummary.isNotBlank()) {
            appendLine("\nRelevant local user memory:")
            appendLine(memorySummary)
        }
    }
}

sealed class AiProviderResult {
    data class Success(
        val replyText: String,
        val layer: ExecutionLayer,
        val providerName: String,
        val modelName: String,
        val isOffline: Boolean,
        val proposedCommand: String? = null
    ) : AiProviderResult()

    data class RateLimited(
        val providerName: String,
        val detail: String
    ) : AiProviderResult()

    data class Unavailable(
        val providerName: String,
        val reason: String
    ) : AiProviderResult()

    data class Failure(
        val providerName: String,
        val message: String
    ) : AiProviderResult()
}

interface AiProvider {
    val providerId: String
    val layer: ExecutionLayer
    suspend fun generate(request: AiRequest): AiProviderResult
}

data class ParsedProposal(
    val cleanText: String,
    val proposedCommand: String?
)

object ActionProposalParser {
    private val proposalRegex = Regex("\\[\\[ACTION_PROPOSAL:\\s*(.+?)\\]\\]")

    fun extract(rawResponse: String): ParsedProposal {
        val match = proposalRegex.find(rawResponse)
        val command = match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        val cleaned = rawResponse.replace(proposalRegex, "").trim()
        return ParsedProposal(
            cleanText = cleaned.ifEmpty { rawResponse.trim() },
            proposedCommand = command
        )
    }
}

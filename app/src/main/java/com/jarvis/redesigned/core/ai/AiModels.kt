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
    val modeInstruction: String = "",
    val maxTokens: Int = 650
) {
    fun buildSystemPrompt(): String = buildString {
        appendLine("You are JARVIS – Redesigned, a sharp, practical, intelligent Android AI assistant.")
        if (personalityInstruction.isNotBlank()) {
            appendLine("Personality style: $personalityInstruction")
        }
        if (modeInstruction.isNotBlank()) {
            appendLine("Active mode directive: $modeInstruction")
        }
        appendLine(detectedLanguage.aiReplyInstruction)
        appendLine("Be direct, accurate, and genuinely useful. Never claim you executed an Android device action yourself.")
        appendLine("If the user wants an Android device action (open app, flashlight, timer, alarm, volume, brightness, search, diagnostics), append on the last line:")
        appendLine("[[ACTION_PROPOSAL: <exact short native command>]]")
        if (memorySummary.isNotBlank()) {
            appendLine("\nKnown local user memory:")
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

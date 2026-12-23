package com.jarvis.redesigned.core.ai

import com.jarvis.redesigned.core.engine.ExecutionLayer
import com.jarvis.redesigned.core.language.JarvisLanguage

data class ChatTurn(val isUser: Boolean, val text: String)

data class AiRequest(
    val userMessage: String,
    val history: List<ChatTurn>,
    val memorySummary: String,
    val detectedLanguage: JarvisLanguage,
    val personalityInstruction: String = "",
    val modeInstruction: String = "",
    val emotionGuidance: String = "",
    val maxTokens: Int = 650
) {
    fun buildSystemPrompt(): String = buildString {
        appendLine("You are JARVIS – Redesigned, a sharp, modular Android AI assistant.")
        if (personalityInstruction.isNotBlank()) appendLine("Personality: $personalityInstruction")
        if (modeInstruction.isNotBlank()) appendLine("Mode directive: $modeInstruction")
        if (emotionGuidance.isNotBlank()) appendLine("Emotional awareness: $emotionGuidance")
        appendLine(detectedLanguage.aiReplyInstruction)
        appendLine("Be accurate, organized, and concise. Never fabricate device actions.")
        appendLine("If the user wants an Android device action, append on the final line:")
        appendLine("[[ACTION_PROPOSAL: <exact short native command>]]")
        if (memorySummary.isNotBlank()) {
            appendLine("\nRelevant personal memory:")
            appendLine(memorySummary)
        }
    }
}

sealed class AiProviderResult {
    data class Success(val replyText: String, val layer: ExecutionLayer, val providerName: String, val modelName: String, val isOffline: Boolean, val proposedCommand: String? = null) : AiProviderResult()
    data class RateLimited(val providerName: String, val detail: String) : AiProviderResult()
    data class Unavailable(val providerName: String, val reason: String) : AiProviderResult()
    data class Failure(val providerName: String, val message: String) : AiProviderResult()
}

interface AiProvider {
    val providerId: String
    val layer: ExecutionLayer
    suspend fun generate(request: AiRequest): AiProviderResult
}

data class ParsedProposal(val cleanText: String, val proposedCommand: String?)

object ActionProposalParser {
    private val proposalRegex = Regex("\\[\\[ACTION_PROPOSAL:\\s*(.+?)\\]\\]")

    fun extract(rawResponse: String): ParsedProposal {
        val match = proposalRegex.find(rawResponse)
        val command = match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        val cleaned = rawResponse.replace(proposalRegex, "").trim()
        return ParsedProposal(cleaned.ifEmpty { rawResponse.trim() }, command)
    }
}

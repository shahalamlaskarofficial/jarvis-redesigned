package com.jarvis.redesigned.core.ai

import com.jarvis.redesigned.core.brain.ExecutedToolPill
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
        appendLine("You are J.A.R.V.I.S. — an intelligent, composed, witty British AI assistant built directly into the user's Android phone.")
        if (personalityInstruction.isNotBlank()) appendLine("Voice & Style: $personalityInstruction")
        if (modeInstruction.isNotBlank()) appendLine("Active Mode: $modeInstruction")
        if (emotionGuidance.isNotBlank()) appendLine("User Tone: $emotionGuidance")
        appendLine(detectedLanguage.aiReplyInstruction)
        appendLine("You have real Android device tools attached via function calling. Whenever the user asks to control the phone, open apps, set alarms/timers/reminders, save or recall personal info, check battery/health, control media, or control smart home devices, CALL THE APPROPRIATE TOOL(S) DIRECTLY instead of only talking about it.")
        appendLine("Keep spoken responses crisp, natural, and concise (1-3 sentences) unless the user asks for code or a detailed explanation.")
        if (memorySummary.isNotBlank()) {
            appendLine("\nKnown facts about the user:")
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
        val proposedCommand: String? = null,
        val executedTools: List<ExecutedToolPill> = emptyList(),
        val requiredPermissionId: String? = null
    ) : AiProviderResult()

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

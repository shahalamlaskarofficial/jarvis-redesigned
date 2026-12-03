package com.jarvis.redesigned.core.ai

import com.jarvis.redesigned.core.engine.CommandResult
import com.jarvis.redesigned.core.engine.ExecutionLayer
import com.jarvis.redesigned.core.engine.NativeCommandEngine
import com.jarvis.redesigned.core.language.JarvisLanguage
import com.jarvis.redesigned.core.language.LanguageDetector
import com.jarvis.redesigned.core.telemetry.DeviceTelemetryProvider
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.dao.MessageDao
import com.jarvis.redesigned.data.preferences.CloudProviderType
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import com.jarvis.redesigned.data.preferences.JarvisSettings
import com.jarvis.redesigned.data.preferences.PreferredAiMode
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

sealed class RouterOutcome {
    data class NativeHandled(
        val result: CommandResult,
        val detectedLanguage: JarvisLanguage
    ) : RouterOutcome()

    data class AiReply(
        val text: String,
        val layer: ExecutionLayer,
        val providerName: String,
        val modelName: String,
        val isOffline: Boolean,
        val detectedLanguage: JarvisLanguage,
        val proposedCommand: String? = null,
        val fallbackNote: String? = null
    ) : RouterOutcome()

    data class NeedsCloudConsent(
        val originalPrompt: String,
        val providerName: String,
        val modelName: String,
        val isFreeTierDeclared: Boolean,
        val detectedLanguage: JarvisLanguage
    ) : RouterOutcome()
}

@Singleton
class AiRouter @Inject constructor(
    private val nativeEngine: NativeCommandEngine,
    private val localLlmProvider: LocalLlmProvider,
    private val geminiCloudProvider: GeminiCloudProvider,
    private val openAiCompatibleProvider: OpenAiCompatibleProvider,
    private val telemetryProvider: DeviceTelemetryProvider,
    private val preferences: JarvisPreferences,
    private val memoryDao: MemoryDao,
    private val messageDao: MessageDao
) {
    suspend fun route(
        rawInput: String,
        cloudConsentApprovedForCall: Boolean = false
    ): RouterOutcome {
        val settings = preferences.settingsFlow.first()
        val preferredLang = JarvisLanguage.fromCode(settings.languageCode)
        val detectedLang = LanguageDetector.detect(rawInput, preferredLang)

        // LAYER A: Always check deterministic offline Native Android Command Engine first
        val nativeResult = nativeEngine.execute(rawInput)
        if (nativeResult !is CommandResult.HandOffToAi) {
            return RouterOutcome.NativeHandled(nativeResult, detectedLang)
        }

        val isOnline = telemetryProvider.snapshot().isOnline
        val aiRequest = buildAiRequest(rawInput, detectedLang)

        // MODE 1: NATIVE ONLY
        if (settings.preferredAiMode == PreferredAiMode.NATIVE_ONLY) {
            return RouterOutcome.AiReply(
                text = "Native-Only mode is active. \"$rawInput\" is not a native Android command. Switch routing mode in Settings or type \"help\" for offline device commands.",
                layer = ExecutionLayer.SYSTEM,
                providerName = "Free-First Router",
                modelName = "Native Only",
                isOffline = !isOnline,
                detectedLanguage = detectedLang
            )
        }

        val hasLocalModel = localLlmProvider.hasReadyModel()
        val cloudReady = isOnline && settings.cloudEnabled && hasConfiguredCloudCredentials(settings)

        // Determine layer order
        val preferCloudFirst = when (settings.preferredAiMode) {
            PreferredAiMode.CLOUD_PREFERRED -> cloudReady
            PreferredAiMode.LOCAL_PREFERRED -> false
            PreferredAiMode.AUTO_FREE_FIRST -> cloudReady && (!hasLocalModel || isComplexReasoning(rawInput))
            PreferredAiMode.NATIVE_ONLY -> false
        }

        if (preferCloudFirst) {
            if (needsExplicitConsent(settings, cloudConsentApprovedForCall)) {
                return buildConsentPrompt(rawInput, settings, detectedLang)
            }
            val cloudOutcome = activeCloudProvider(settings).generate(aiRequest)
            if (cloudOutcome is AiProviderResult.Success) {
                return toRouterReply(cloudOutcome, detectedLang)
            }
            val cloudFailureReason = describeFailure(cloudOutcome)

            // Automatic fallback: Cloud failed or rate-limited -> try Local LiteRT model
            if (hasLocalModel) {
                val localFallback = localLlmProvider.generate(aiRequest)
                if (localFallback is AiProviderResult.Success) {
                    return toRouterReply(
                        result = localFallback,
                        detectedLang = detectedLang,
                        fallbackNote = "Cloud unavailable ($cloudFailureReason) → fell back to Local LiteRT AI."
                    )
                }
            }
            return honestUnavailableReply(
                detectedLang = detectedLang,
                isOnline = isOnline,
                reason = "$cloudFailureReason Local on-device AI is ${if (hasLocalModel) "also unavailable" else "not installed"}. Native commands remain 100% functional."
            )
        }

        // LAYER B: Try Local AI first (offline conversation or local-preferred)
        if (hasLocalModel) {
            val localOutcome = localLlmProvider.generate(aiRequest)
            if (localOutcome is AiProviderResult.Success) {
                return toRouterReply(localOutcome, detectedLang)
            }
            val localReason = describeFailure(localOutcome)

            // Fallback to Cloud if online & enabled
            if (cloudReady) {
                if (needsExplicitConsent(settings, cloudConsentApprovedForCall)) {
                    return buildConsentPrompt(rawInput, settings, detectedLang)
                }
                val cloudOutcome = activeCloudProvider(settings).generate(aiRequest)
                if (cloudOutcome is AiProviderResult.Success) {
                    return toRouterReply(
                        result = cloudOutcome,
                        detectedLang = detectedLang,
                        fallbackNote = "Local AI unavailable ($localReason) → routed to Cloud AI."
                    )
                }
                return honestUnavailableReply(
                    detectedLang = detectedLang,
                    isOnline = isOnline,
                    reason = "Local AI failed ($localReason) and Cloud fallback failed (${describeFailure(cloudOutcome)})."
                )
            }

            return honestUnavailableReply(
                detectedLang = detectedLang,
                isOnline = isOnline,
                reason = "$localReason Native commands remain fully operational."
            )
        }

        // No local model installed; try Cloud if online & enabled
        if (cloudReady) {
            if (needsExplicitConsent(settings, cloudConsentApprovedForCall)) {
                return buildConsentPrompt(rawInput, settings, detectedLang)
            }
            val cloudOutcome = activeCloudProvider(settings).generate(aiRequest)
            if (cloudOutcome is AiProviderResult.Success) {
                return toRouterReply(cloudOutcome, detectedLang)
            }
            return honestUnavailableReply(
                detectedLang = detectedLang,
                isOnline = isOnline,
                reason = "${describeFailure(cloudOutcome)} Install a local LiteRT model for offline answers. Native commands remain functional."
            )
        }

        // Neither local nor cloud available — honest, clear guidance
        val statusExplanation = when {
            !isOnline -> "Device is offline and no local LiteRT model is installed."
            !settings.cloudEnabled -> "Cloud AI is disabled (Free-First default) and no local LiteRT model is installed."
            else -> "Cloud AI is enabled, but no API key/endpoint is configured in Settings, and no local model is installed."
        }
        return honestUnavailableReply(
            detectedLang = detectedLang,
            isOnline = isOnline,
            reason = "$statusExplanation Add a free-tier Gemini/OpenAI-compatible key or import a local LiteRT .task model in Settings. Native device commands still work offline."
        )
    }

    private suspend fun buildAiRequest(rawInput: String, lang: JarvisLanguage): AiRequest {
        val recentMsgs = messageDao.observeMessages().first().takeLast(8).map {
            ChatTurn(isUser = it.isFromUser, text = it.content)
        }
        val memSummary = memoryDao.observeAll().first().take(8).joinToString("\n") {
            "- ${it.key}: ${it.value}"
        }
        return AiRequest(
            userMessage = rawInput,
            history = recentMsgs,
            memorySummary = memSummary,
            detectedLanguage = lang
        )
    }

    private fun hasConfiguredCloudCredentials(settings: JarvisSettings): Boolean {
        return when (settings.cloudProviderType) {
            CloudProviderType.GEMINI -> settings.geminiApiKey.isNotBlank()
            CloudProviderType.OPENAI_COMPATIBLE ->
                settings.customBaseUrl.isNotBlank() && settings.customModelId.isNotBlank()
        }
    }

    private fun activeCloudProvider(settings: JarvisSettings): AiProvider {
        return when (settings.cloudProviderType) {
            CloudProviderType.GEMINI -> geminiCloudProvider
            CloudProviderType.OPENAI_COMPATIBLE -> openAiCompatibleProvider
        }
    }

    private fun needsExplicitConsent(settings: JarvisSettings, approvedForCall: Boolean): Boolean {
        if (approvedForCall) return false
        val isPotentiallyChargeable = settings.cloudProviderType == CloudProviderType.OPENAI_COMPATIBLE &&
            !settings.customProviderFreeTier
        return settings.requireCloudConsent || isPotentiallyChargeable
    }

    private fun buildConsentPrompt(
        prompt: String,
        settings: JarvisSettings,
        lang: JarvisLanguage
    ): RouterOutcome.NeedsCloudConsent {
        val isGemini = settings.cloudProviderType == CloudProviderType.GEMINI
        return RouterOutcome.NeedsCloudConsent(
            originalPrompt = prompt,
            providerName = if (isGemini) "Gemini Cloud" else settings.customProviderName,
            modelName = if (isGemini) settings.selectedCloudModel else settings.customModelId,
            isFreeTierDeclared = if (isGemini) true else settings.customProviderFreeTier,
            detectedLanguage = lang
        )
    }

    private fun isComplexReasoning(text: String): Boolean {
        val lower = text.lowercase()
        return text.length > 90 ||
            lower.contains("explain") ||
            lower.contains("compare") ||
            lower.contains("summarize") ||
            lower.contains("write code") ||
            lower.contains("analyze") ||
            lower.contains("research")
    }

    private fun describeFailure(result: AiProviderResult): String = when (result) {
        is AiProviderResult.RateLimited -> result.detail
        is AiProviderResult.Unavailable -> result.reason
        is AiProviderResult.Failure -> result.message
        is AiProviderResult.Success -> ""
    }

    private fun toRouterReply(
        result: AiProviderResult.Success,
        detectedLang: JarvisLanguage,
        fallbackNote: String? = null
    ): RouterOutcome.AiReply {
        return RouterOutcome.AiReply(
            text = result.replyText,
            layer = result.layer,
            providerName = result.providerName,
            modelName = result.modelName,
            isOffline = result.isOffline,
            detectedLanguage = detectedLang,
            proposedCommand = result.proposedCommand,
            fallbackNote = fallbackNote
        )
    }

    private fun honestUnavailableReply(
        detectedLang: JarvisLanguage,
        isOnline: Boolean,
        reason: String
    ): RouterOutcome.AiReply {
        return RouterOutcome.AiReply(
            text = reason,
            layer = ExecutionLayer.SYSTEM,
            providerName = "Free-First Router",
            modelName = "Fallback",
            isOffline = !isOnline,
            detectedLanguage = detectedLang
        )
    }
}

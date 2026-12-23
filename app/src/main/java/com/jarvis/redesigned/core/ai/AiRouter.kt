package com.jarvis.redesigned.core.ai

import com.jarvis.redesigned.core.automation.PendingWorkflowContinuation
import com.jarvis.redesigned.core.automation.WorkflowEngine
import com.jarvis.redesigned.core.automation.WorkflowRunOutcome
import com.jarvis.redesigned.core.briefing.DailyBriefingEngine
import com.jarvis.redesigned.core.engine.CommandResult
import com.jarvis.redesigned.core.engine.ExecutionLayer
import com.jarvis.redesigned.core.engine.NativeCommandEngine
import com.jarvis.redesigned.core.engine.OfflineSmartEngine
import com.jarvis.redesigned.core.language.JarvisLanguage
import com.jarvis.redesigned.core.language.LanguageDetector
import com.jarvis.redesigned.core.modes.ContextModeManager
import com.jarvis.redesigned.core.notifications.NotificationStore
import com.jarvis.redesigned.core.permissions.PermissionManager
import com.jarvis.redesigned.core.screen.ScreenContextStore
import com.jarvis.redesigned.core.skills.SkillRegistry
import com.jarvis.redesigned.core.skills.SkillSandboxValidator
import com.jarvis.redesigned.core.skills.SkillValidationResult
import com.jarvis.redesigned.core.telemetry.DeviceTelemetryProvider
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.dao.MessageDao
import com.jarvis.redesigned.data.preferences.AssistantMode
import com.jarvis.redesigned.data.preferences.CloudProviderType
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import com.jarvis.redesigned.data.preferences.JarvisSettings
import com.jarvis.redesigned.data.preferences.PreferredAiMode
import kotlinx.coroutines.flow.first
import java.util.Locale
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
        val fallbackNote: String? = null,
        val pendingWorkflowConfirmation: PendingWorkflowContinuation? = null,
        val offerQuickWebSearch: String? = null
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
    private val workflowEngine: WorkflowEngine,
    private val skillRegistry: SkillRegistry,
    private val dailyBriefingEngine: DailyBriefingEngine,
    private val contextModeManager: ContextModeManager,
    private val permissionManager: PermissionManager,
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
        val telemetry = telemetryProvider.snapshot()
        val isOnline = telemetry.isOnline
        val lower = rawInput.trim().lowercase(Locale.ROOT)

        // 0. Custom Command Studio Workflows
        val matchedWorkflow = workflowEngine.findMatchingWorkflow(rawInput)
        if (matchedWorkflow != null) {
            return when (val wfOutcome = workflowEngine.executeWorkflow(matchedWorkflow, telemetry) { stepCmd ->
                executeAtomicStep(stepCmd)
            }) {
                is WorkflowRunOutcome.Completed -> RouterOutcome.AiReply(
                    text = wfOutcome.summary,
                    layer = ExecutionLayer.NATIVE,
                    providerName = "Automation Studio",
                    modelName = wfOutcome.workflowName,
                    isOffline = !isOnline,
                    detectedLanguage = detectedLang
                )
                is WorkflowRunOutcome.ConditionNotMet -> RouterOutcome.AiReply(
                    text = "Workflow \"${wfOutcome.workflowName}\" skipped: ${wfOutcome.reason}",
                    layer = ExecutionLayer.SYSTEM,
                    providerName = "Automation Studio",
                    modelName = "Condition Gate",
                    isOffline = !isOnline,
                    detectedLanguage = detectedLang
                )
                is WorkflowRunOutcome.NeedsStepConfirmation -> RouterOutcome.AiReply(
                    text = buildString {
                        if (wfOutcome.pending.completedOutputs.isNotEmpty()) {
                            wfOutcome.pending.completedOutputs.forEach { appendLine("• $it") }
                            appendLine()
                        }
                        append("Workflow \"${wfOutcome.pending.workflowName}\" paused for confirmation before step: \"${wfOutcome.stepToConfirm.actionCommand}\".")
                    },
                    layer = ExecutionLayer.SYSTEM,
                    providerName = "Automation Studio",
                    modelName = "Confirmation Gate",
                    isOffline = !isOnline,
                    detectedLanguage = detectedLang,
                    proposedCommand = wfOutcome.stepToConfirm.actionCommand,
                    pendingWorkflowConfirmation = wfOutcome.pending
                )
            }
        }

        // 1. Direct Context Commands (Briefing, Modes, Notifications, Screen)
        handlePhase3DirectCommands(lower, isOnline, detectedLang)?.let { return it }

        // 2. Sandboxed Skills Marketplace
        val matchedSkill = skillRegistry.matchEnabledSkill(rawInput)
        if (matchedSkill != null) {
            val (skill, arg) = matchedSkill
            return when (val verdict = SkillSandboxValidator.validateExecution(skill, arg)) {
                is SkillValidationResult.Denied -> RouterOutcome.AiReply(
                    text = verdict.reason,
                    layer = ExecutionLayer.SYSTEM,
                    providerName = "Skill Sandbox",
                    modelName = skill.name,
                    isOffline = !isOnline,
                    detectedLanguage = detectedLang
                )
                is SkillValidationResult.Allowed -> {
                    val reply = verdict.directResponse ?: executeAtomicStep(verdict.resolvedNativeCommand.orEmpty())
                    RouterOutcome.AiReply(
                        text = reply,
                        layer = ExecutionLayer.NATIVE,
                        providerName = "Skill · ${skill.name}",
                        modelName = "v${skill.version}",
                        isOffline = !isOnline,
                        detectedLanguage = detectedLang
                    )
                }
            }
        }

        // 3. LAYER A: Native Android Command Engine
        val nativeResult = nativeEngine.execute(rawInput)
        if (nativeResult !is CommandResult.HandOffToAi) {
            return RouterOutcome.NativeHandled(nativeResult, detectedLang)
        }

        // 4. LAYER A+: Offline Smart Engine (Math, Units, Utilities, Memory Q&A, Core Knowledge)
        val memories = memoryDao.observeAll().first()
        val offlineSmartAnswer = OfflineSmartEngine.tryAnswer(
            rawInput = rawInput,
            memories = memories,
            batteryPercent = telemetry.batteryPercent,
            isOnline = isOnline
        )

        val hasLocalModel = localLlmProvider.hasReadyModel()
        val cloudReady = isOnline && settings.cloudEnabled && hasConfiguredCloudCredentials(settings)

        // Instant zero-latency smart offline response when exact math/unit/tool/quick-fact matches
        // (Or if neither Local nor Cloud AI is available yet)
        if (offlineSmartAnswer != null && (!cloudReady || isDeterministicOfflineUtility(rawInput))) {
            return RouterOutcome.AiReply(
                text = offlineSmartAnswer,
                layer = ExecutionLayer.NATIVE,
                providerName = "Offline Smart Engine",
                modelName = "Instant Local",
                isOffline = !isOnline,
                detectedLanguage = detectedLang
            )
        }

        if (settings.preferredAiMode == PreferredAiMode.NATIVE_ONLY) {
            return RouterOutcome.AiReply(
                text = offlineSmartAnswer ?: "Native-Only mode is active. I can handle math, unit conversions, device commands, and memories offline—or switch to Auto Free-First in Settings for AI chat.",
                layer = ExecutionLayer.SYSTEM,
                providerName = "Offline Smart Engine",
                modelName = "Native Only",
                isOffline = !isOnline,
                detectedLanguage = detectedLang,
                offerQuickWebSearch = if (isOnline && offlineSmartAnswer == null) rawInput else null
            )
        }

        val tier = telemetry.performanceTier
        val aiRequest = buildAiRequest(rawInput, detectedLang, settings, memories, tier.historyWindow, tier.localMaxTokens)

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
            if (offlineSmartAnswer != null) {
                return RouterOutcome.AiReply(
                    text = offlineSmartAnswer,
                    layer = ExecutionLayer.NATIVE,
                    providerName = "Offline Smart Engine",
                    modelName = "Fallback",
                    isOffline = !isOnline,
                    detectedLanguage = detectedLang,
                    fallbackNote = "Cloud unavailable ($cloudFailureReason) → answered offline."
                )
            }
            return honestUnavailableReply(
                rawInput = rawInput,
                detectedLang = detectedLang,
                isOnline = isOnline,
                reason = "$cloudFailureReason You can tap Search Web below or configure a Local LiteRT model in Settings."
            )
        }

        if (hasLocalModel) {
            val localOutcome = localLlmProvider.generate(aiRequest)
            if (localOutcome is AiProviderResult.Success) {
                return toRouterReply(localOutcome, detectedLang)
            }
            val localReason = describeFailure(localOutcome)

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
                    rawInput = rawInput,
                    detectedLang = detectedLang,
                    isOnline = isOnline,
                    reason = "Local AI failed ($localReason) and Cloud fallback failed (${describeFailure(cloudOutcome)})."
                )
            }

            return honestUnavailableReply(
                rawInput = rawInput,
                detectedLang = detectedLang,
                isOnline = isOnline,
                reason = "$localReason Native commands and offline math/unit tools remain active."
            )
        }

        if (cloudReady) {
            if (needsExplicitConsent(settings, cloudConsentApprovedForCall)) {
                return buildConsentPrompt(rawInput, settings, detectedLang)
            }
            val cloudOutcome = activeCloudProvider(settings).generate(aiRequest)
            if (cloudOutcome is AiProviderResult.Success) {
                return toRouterReply(cloudOutcome, detectedLang)
            }
            return honestUnavailableReply(
                rawInput = rawInput,
                detectedLang = detectedLang,
                isOnline = isOnline,
                reason = "${describeFailure(cloudOutcome)} Tap Search Web below or check your key in Settings."
            )
        }

        val hint = if (!isOnline) {
            "You're offline and no local LiteRT model is installed yet. For deep offline chat, import a .task model in Settings → Layer B."
        } else {
            "For full AI reasoning on open-ended questions, paste a free Gemini API key in Settings → Layer C (encrypted with Android Keystore) — or tap Search Web below for an instant answer."
        }
        return honestUnavailableReply(
            rawInput = rawInput,
            detectedLang = detectedLang,
            isOnline = isOnline,
            reason = hint
        )
    }

    suspend fun executeAtomicStep(command: String): String {
        val lower = command.trim().lowercase(Locale.ROOT)
        return when {
            lower == "daily briefing" || lower == "briefing" -> dailyBriefingEngine.generateBriefing()
            lower == "gaming mode" -> contextModeManager.applyMode(AssistantMode.GAMING)
            lower == "study mode" -> contextModeManager.applyMode(AssistantMode.STUDY)
            lower == "driving mode" -> contextModeManager.applyMode(AssistantMode.DRIVING)
            lower == "night mode" -> contextModeManager.applyMode(AssistantMode.NIGHT)
            lower == "standard mode" -> contextModeManager.applyMode(AssistantMode.STANDARD)
            lower == "read notifications" -> {
                if (permissionManager.isNotificationListenerEnabled()) NotificationStore.formatSummary()
                else "Smart Notification Access not granted."
            }
            else -> when (val res = nativeEngine.execute(command)) {
                is CommandResult.Success -> res.message
                is CommandResult.PermissionRequired -> res.message
                is CommandResult.ConfirmationRequired -> res.message
                is CommandResult.Failure -> res.message
                is CommandResult.HandOffToAi -> "Unrecognized native workflow step: $command"
            }
        }
    }

    private fun isDeterministicOfflineUtility(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return OfflineSmartEngine.evaluateMath(text) != null ||
            lower.contains("convert ") ||
            lower.contains("% of ") ||
            lower.contains("password") ||
            lower.contains("flip a coin") ||
            lower.contains("roll dice") ||
            lower.contains("roll a dice")
    }

    private suspend fun handlePhase3DirectCommands(
        lower: String,
        isOnline: Boolean,
        lang: JarvisLanguage
    ): RouterOutcome? {
        if (lower == "daily briefing" || lower == "briefing" || lower == "give me my briefing") {
            return RouterOutcome.AiReply(
                text = dailyBriefingEngine.generateBriefing(),
                layer = ExecutionLayer.NATIVE,
                providerName = "Daily Briefing",
                modelName = if (isOnline) "Live Telemetry" else "Offline",
                isOffline = !isOnline,
                detectedLanguage = lang
            )
        }

        val targetMode = when (lower) {
            "gaming mode", "enable gaming mode" -> AssistantMode.GAMING
            "study mode", "enable study mode" -> AssistantMode.STUDY
            "driving mode", "enable driving mode" -> AssistantMode.DRIVING
            "night mode", "enable night mode" -> AssistantMode.NIGHT
            "standard mode", "normal mode" -> AssistantMode.STANDARD
            else -> null
        }
        if (targetMode != null) {
            return RouterOutcome.AiReply(
                text = contextModeManager.applyMode(targetMode),
                layer = ExecutionLayer.NATIVE,
                providerName = "Context Mode",
                modelName = targetMode.displayName,
                isOffline = !isOnline,
                detectedLanguage = lang
            )
        }

        if (lower == "read notifications" || lower == "notifications" || lower == "smart notifications") {
            if (!permissionManager.isNotificationListenerEnabled()) {
                return RouterOutcome.NativeHandled(
                    result = CommandResult.PermissionRequired(
                        message = "Grant \"Smart Notification Access\" so JARVIS can summarize active notifications.",
                        permissionId = "NOTIFICATION_LISTENER",
                        actionType = "SMART_NOTIFICATIONS"
                    ),
                    detectedLanguage = lang
                )
            }
            return RouterOutcome.AiReply(
                text = NotificationStore.formatSummary(limit = 8),
                layer = ExecutionLayer.NATIVE,
                providerName = "Smart Notifications",
                modelName = "In-Memory Buffer",
                isOffline = !isOnline,
                detectedLanguage = lang
            )
        }

        if (lower == "analyze screen" || lower == "read screen" || lower == "what is on my screen") {
            if (!permissionManager.isAccessibilityServiceEnabled()) {
                return RouterOutcome.NativeHandled(
                    result = CommandResult.PermissionRequired(
                        message = "Enable \"JARVIS Screen Understanding\" in Android Accessibility Settings for authorized on-demand screen reading.",
                        permissionId = "ACCESSIBILITY",
                        actionType = "SCREEN_UNDERSTANDING"
                    ),
                    detectedLanguage = lang
                )
            }
            val snap = ScreenContextStore.captureNow() ?: ScreenContextStore.snapshot.value
            val reply = if (snap.extractedText.isBlank()) {
                "Screen reader is enabled, but no external app screen has been captured yet. Switch to another app briefly, then tap Screen from the Floating Bubble or return to JARVIS."
            } else {
                "Authorized Screen Snapshot (${snap.packageName.substringAfterLast('.')}):\n${snap.extractedText.take(700)}"
            }
            return RouterOutcome.AiReply(
                text = reply,
                layer = ExecutionLayer.NATIVE,
                providerName = "Screen Context",
                modelName = "Authorized Reader",
                isOffline = !isOnline,
                detectedLanguage = lang
            )
        }

        return null
    }

    private suspend fun buildAiRequest(
        rawInput: String,
        lang: JarvisLanguage,
        settings: JarvisSettings,
        memories: List<com.jarvis.redesigned.data.local.entity.MemoryEntity>,
        historyLimit: Int,
        maxTokens: Int
    ): AiRequest {
        val recentMsgs = messageDao.observeMessages().first().takeLast(historyLimit).map {
            ChatTurn(isUser = it.isFromUser, text = it.content)
        }
        val memSummary = memories.take(8).joinToString("\n") {
            "- ${it.key}: ${it.value}"
        }
        return AiRequest(
            userMessage = rawInput,
            history = recentMsgs,
            memorySummary = memSummary,
            detectedLanguage = lang,
            personalityInstruction = settings.personality.systemPromptTone,
            modeInstruction = settings.assistantMode.aiDirective,
            maxTokens = maxTokens.coerceAtLeast(512)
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
        return text.length > 60 ||
            lower.contains("explain") ||
            lower.contains("compare") ||
            lower.contains("summarize") ||
            lower.contains("write") ||
            lower.contains("analyze") ||
            lower.contains("why ") ||
            lower.contains("how ")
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
        rawInput: String,
        detectedLang: JarvisLanguage,
        isOnline: Boolean,
        reason: String
    ): RouterOutcome.AiReply {
        return RouterOutcome.AiReply(
            text = reason,
            layer = ExecutionLayer.SYSTEM,
            providerName = "Free-First Router",
            modelName = "Setup Ready",
            isOffline = !isOnline,
            detectedLanguage = detectedLang,
            offerQuickWebSearch = if (isOnline) rawInput else null
        )
    }
}

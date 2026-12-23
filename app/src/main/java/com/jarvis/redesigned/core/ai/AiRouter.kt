package com.jarvis.redesigned.core.ai

import com.jarvis.redesigned.core.agents.DetectedEmotion
import com.jarvis.redesigned.core.agents.EmotionAnalyzer
import com.jarvis.redesigned.core.agents.IntelligentMemoryRetriever
import com.jarvis.redesigned.core.agents.MultiAgentOrchestrator
import com.jarvis.redesigned.core.agents.QualityEvaluator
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
import com.jarvis.redesigned.core.research.ResearchEngine
import com.jarvis.redesigned.core.screen.ScreenContextStore
import com.jarvis.redesigned.core.security.SecureVault
import com.jarvis.redesigned.core.skills.SkillRegistry
import com.jarvis.redesigned.core.skills.SkillSandboxValidator
import com.jarvis.redesigned.core.skills.SkillValidationResult
import com.jarvis.redesigned.core.telemetry.DeviceTelemetryProvider
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.dao.MessageDao
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.data.preferences.AssistantMode
import com.jarvis.redesigned.data.preferences.CloudProviderType
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import com.jarvis.redesigned.data.preferences.JarvisSettings
import com.jarvis.redesigned.data.preferences.PreferredAiMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

sealed class RouterOutcome {
    data class NativeHandled(val result: CommandResult, val detectedLanguage: JarvisLanguage, val detectedEmotion: DetectedEmotion = DetectedEmotion.NEUTRAL) : RouterOutcome()
    data class AiReply(
        val text: String,
        val layer: ExecutionLayer,
        val providerName: String,
        val modelName: String,
        val isOffline: Boolean,
        val detectedLanguage: JarvisLanguage,
        val detectedEmotion: DetectedEmotion = DetectedEmotion.NEUTRAL,
        val qualityScore: Int = 85,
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
    private val researchEngine: ResearchEngine,
    private val secureVault: SecureVault,
    private val permissionManager: PermissionManager,
    private val telemetryProvider: DeviceTelemetryProvider,
    private val preferences: JarvisPreferences,
    private val memoryDao: MemoryDao,
    private val messageDao: MessageDao
) {
    suspend fun route(rawInput: String, cloudConsentApprovedForCall: Boolean = false): RouterOutcome {
        val settings = preferences.settingsFlow.first()
        val preferredLang = JarvisLanguage.fromCode(settings.languageCode)
        val detectedLang = LanguageDetector.detect(rawInput, preferredLang)
        val emotion = if (settings.emotionalIntelligenceEnabled) EmotionAnalyzer.detect(rawInput) else DetectedEmotion.NEUTRAL
        val telemetry = telemetryProvider.snapshot()
        val isOnline = telemetry.isOnline
        val lower = rawInput.trim().lowercase(Locale.ROOT)

        // 0. Custom Command Studio Workflows
        val matchedWorkflow = workflowEngine.findMatchingWorkflow(rawInput)
        if (matchedWorkflow != null) {
            return when (val wfOutcome = workflowEngine.executeWorkflow(matchedWorkflow, telemetry) { executeAtomicStep(it) }) {
                is WorkflowRunOutcome.Completed -> RouterOutcome.AiReply(wfOutcome.summary, ExecutionLayer.NATIVE, "Automation Studio", wfOutcome.workflowName, !isOnline, detectedLang, emotion, 94)
                is WorkflowRunOutcome.ConditionNotMet -> RouterOutcome.AiReply("Workflow \"${wfOutcome.workflowName}\" skipped: ${wfOutcome.reason}", ExecutionLayer.SYSTEM, "Automation Studio", "Condition Gate", !isOnline, detectedLang, emotion)
                is WorkflowRunOutcome.NeedsStepConfirmation -> RouterOutcome.AiReply(
                    text = buildString {
                        if (wfOutcome.pending.completedOutputs.isNotEmpty()) {
                            wfOutcome.pending.completedOutputs.forEach { appendLine("• $it") }
                            appendLine()
                        }
                        append("Workflow \"${wfOutcome.pending.workflowName}\" paused before step: \"${wfOutcome.stepToConfirm.actionCommand}\".")
                    },
                    layer = ExecutionLayer.SYSTEM, providerName = "Automation Studio", modelName = "Confirmation Gate",
                    isOffline = !isOnline, detectedLanguage = detectedLang, detectedEmotion = emotion,
                    proposedCommand = wfOutcome.stepToConfirm.actionCommand, pendingWorkflowConfirmation = wfOutcome.pending
                )
            }
        }

        // 1. Direct Context Commands
        handleDirectContextCommands(lower, isOnline, detectedLang, emotion)?.let { return it }

        // 2. Sandboxed Skills Marketplace
        val matchedSkill = skillRegistry.matchEnabledSkill(rawInput)
        if (matchedSkill != null) {
            val (skill, arg) = matchedSkill
            return when (val verdict = SkillSandboxValidator.validateExecution(skill, arg)) {
                is SkillValidationResult.Denied -> RouterOutcome.AiReply(verdict.reason, ExecutionLayer.SYSTEM, "Skill Sandbox", skill.name, !isOnline, detectedLang, emotion)
                is SkillValidationResult.Allowed -> {
                    val reply = verdict.directResponse ?: executeAtomicStep(verdict.resolvedNativeCommand.orEmpty())
                    RouterOutcome.AiReply(reply, ExecutionLayer.NATIVE, "Skill · ${skill.name}", "v${skill.version}", !isOnline, detectedLang, emotion, 92)
                }
            }
        }

        // 3. LAYER A: Native Android Command Engine
        val nativeResult = nativeEngine.execute(rawInput)
        if (nativeResult !is CommandResult.HandOffToAi) {
            return RouterOutcome.NativeHandled(nativeResult, detectedLang, emotion)
        }

        // 4. Decrypt profile memories & run Offline Smart Engine
        val rawMemories = memoryDao.observeByProfile(settings.activeProfileId).first()
        val decryptedMemories = rawMemories.map { m -> if (m.isEncrypted) m.copy(value = secureVault.decryptString(m.value)) else m }
        val offlineSmartAnswer = OfflineSmartEngine.tryAnswer(rawInput, decryptedMemories, telemetry.batteryPercent, isOnline)
        val hasLocalModel = localLlmProvider.hasReadyModel()
        val cloudReady = isOnline && settings.cloudEnabled && hasConfiguredCloudCredentials(settings)

        if (offlineSmartAnswer != null && (!cloudReady || isDeterministicOfflineUtility(rawInput))) {
            val eval = QualityEvaluator.evaluate(rawInput, offlineSmartAnswer, !isOnline)
            return RouterOutcome.AiReply(offlineSmartAnswer, ExecutionLayer.NATIVE, "Offline Smart Engine", "Instant Local", !isOnline, detectedLang, emotion, eval.score)
        }

        if (settings.preferredAiMode == PreferredAiMode.NATIVE_ONLY) {
            return RouterOutcome.AiReply(
                text = offlineSmartAnswer ?: "Native-Only mode is active. Switch to Auto Free-First in Settings → AI for Local/Cloud reasoning.",
                layer = ExecutionLayer.SYSTEM, providerName = "Offline Smart Engine", modelName = "Native Only",
                isOffline = !isOnline, detectedLanguage = detectedLang, detectedEmotion = emotion,
                offerQuickWebSearch = if (isOnline && offlineSmartAnswer == null) rawInput else null
            )
        }

        // 5. Multi-Agent Parallel Swarm
        if (settings.multiAgentEnabled && (lower.startsWith("multi-agent ") || lower.startsWith("agents ") || lower.startsWith("orchestrate "))) {
            val goal = rawInput.substringAfter(" ").trim()
            val report = MultiAgentOrchestrator.runParallelPlan(
                goal = goal,
                isOnline = isOnline,
                researchFetcher = { q -> researchEngine.deepResearch(q) },
                aiSynthesizer = if (cloudReady && !needsExplicitConsent(settings, cloudConsentApprovedForCall)) {
                    { synthPrompt ->
                        val req = buildAiRequest(synthPrompt, detectedLang, emotion, settings, decryptedMemories, 4, 650)
                        (activeCloudProvider(settings).generate(req) as? AiProviderResult.Success)?.replyText
                    }
                } else null
            )
            val traceText = report.trace.joinToString("\n") { "[${it.agentName}] ${it.output.take(140)}" }
            return RouterOutcome.AiReply("${report.finalAnswer}\n\n— Agent Trace —\n$traceText", if (cloudReady) ExecutionLayer.CLOUD_AI else ExecutionLayer.NATIVE, "Multi-Agent Swarm", "Parallel (3 Agents)", !isOnline, detectedLang, emotion, report.quality.score)
        }

        val tier = telemetry.performanceTier
        val aiRequest = buildAiRequest(rawInput, detectedLang, emotion, settings, decryptedMemories, tier.historyWindow, tier.localMaxTokens)

        val preferCloudFirst = when (settings.preferredAiMode) {
            PreferredAiMode.CLOUD_PREFERRED -> cloudReady
            PreferredAiMode.LOCAL_PREFERRED -> false
            PreferredAiMode.AUTO_FREE_FIRST -> cloudReady && (!hasLocalModel || isComplexReasoning(rawInput))
            PreferredAiMode.NATIVE_ONLY -> false
        }

        if (preferCloudFirst) {
            if (needsExplicitConsent(settings, cloudConsentApprovedForCall)) return buildConsentPrompt(rawInput, settings, detectedLang)
            val cloudOutcome = generateWithNetworkRecovery(activeCloudProvider(settings), aiRequest)
            if (cloudOutcome is AiProviderResult.Success) return toRouterReply(rawInput, cloudOutcome, detectedLang, emotion)
            val cloudErr = describeFailure(cloudOutcome)

            if (hasLocalModel) {
                val localFb = localLlmProvider.generate(aiRequest)
                if (localFb is AiProviderResult.Success) return toRouterReply(rawInput, localFb, detectedLang, emotion, "Cloud unavailable ($cloudErr) → fell back to Local LiteRT.")
            }
            if (offlineSmartAnswer != null) {
                return RouterOutcome.AiReply(offlineSmartAnswer, ExecutionLayer.NATIVE, "Offline Smart Engine", "Fallback", !isOnline, detectedLang, emotion, fallbackNote = "Cloud unavailable ($cloudErr) → answered offline.")
            }
            return honestUnavailableReply(rawInput, detectedLang, emotion, isOnline, "$cloudErr Tap Search Web below or configure a Local LiteRT model in Settings.")
        }

        if (hasLocalModel) {
            val localOutcome = localLlmProvider.generate(aiRequest)
            if (localOutcome is AiProviderResult.Success) return toRouterReply(rawInput, localOutcome, detectedLang, emotion)
            val localErr = describeFailure(localOutcome)
            if (cloudReady) {
                if (needsExplicitConsent(settings, cloudConsentApprovedForCall)) return buildConsentPrompt(rawInput, settings, detectedLang)
                val cloudOutcome = generateWithNetworkRecovery(activeCloudProvider(settings), aiRequest)
                if (cloudOutcome is AiProviderResult.Success) return toRouterReply(rawInput, cloudOutcome, detectedLang, emotion, "Local AI unavailable ($localErr) → routed to Cloud AI.")
                return honestUnavailableReply(rawInput, detectedLang, emotion, isOnline, "Local AI failed ($localErr) and Cloud fallback failed (${describeFailure(cloudOutcome)}).")
            }
            return honestUnavailableReply(rawInput, detectedLang, emotion, isOnline, "$localErr Native commands and offline smart tools remain active.")
        }

        if (cloudReady) {
            if (needsExplicitConsent(settings, cloudConsentApprovedForCall)) return buildConsentPrompt(rawInput, settings, detectedLang)
            val cloudOutcome = generateWithNetworkRecovery(activeCloudProvider(settings), aiRequest)
            if (cloudOutcome is AiProviderResult.Success) return toRouterReply(rawInput, cloudOutcome, detectedLang, emotion)
            return honestUnavailableReply(rawInput, detectedLang, emotion, isOnline, "${describeFailure(cloudOutcome)} Tap Search Web below or check your key in Settings.")
        }

        if (isOnline && rawInput.length in 3..80) {
            val quickResearch = researchEngine.deepResearch(rawInput)
            if (!quickResearch.contains("No instant encyclopedia entry")) {
                return RouterOutcome.AiReply(quickResearch, ExecutionLayer.NATIVE, "Free Knowledge Engine", "Open Web", false, detectedLang, emotion, 84, offerQuickWebSearch = rawInput)
            }
        }

        val hint = if (!isOnline) "You're offline and no local LiteRT model is installed yet. Import a .task model in Settings → AI."
        else "Add a free Gemini API key in Settings → AI (encrypted via Keystore) for full conversational reasoning, or tap Search Web below."
        return honestUnavailableReply(rawInput, detectedLang, emotion, isOnline, hint)
    }

    private suspend fun generateWithNetworkRecovery(provider: AiProvider, request: AiRequest): AiProviderResult {
        val first = provider.generate(request)
        if (first is AiProviderResult.Failure && first.message.contains("Network error", ignoreCase = true)) {
            delay(650L)
            return provider.generate(request)
        }
        return first
    }

    suspend fun executeAtomicStep(command: String): String {
        val lower = command.trim().lowercase(Locale.ROOT)
        return when {
            lower == "daily briefing" || lower == "briefing" -> dailyBriefingEngine.generateBriefing()
            lower == "gaming mode" -> contextModeManager.applyMode(AssistantMode.GAMING)
            lower == "study mode" -> contextModeManager.applyMode(AssistantMode.STUDY)
            lower == "driving mode" -> contextModeManager.applyMode(AssistantMode.DRIVING)
            lower == "night mode" -> contextModeManager.applyMode(AssistantMode.NIGHT)
            lower == "developer mode" -> contextModeManager.applyMode(AssistantMode.DEVELOPER)
            lower == "standard mode" -> contextModeManager.applyMode(AssistantMode.STANDARD)
            lower == "read notifications" -> if (permissionManager.isNotificationListenerEnabled()) NotificationStore.formatSummary() else "Smart Notification Access not granted."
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
        return OfflineSmartEngine.evaluateMath(text) != null || lower.contains("convert ") || lower.contains("% of ") ||
            lower.contains("password") || lower.contains("flip a coin") || lower.contains("roll dice") || lower.contains("roll a dice")
    }

    private suspend fun handleDirectContextCommands(lower: String, isOnline: Boolean, lang: JarvisLanguage, emotion: DetectedEmotion): RouterOutcome? {
        if (lower in setOf("daily briefing", "briefing", "give me my briefing")) {
            return RouterOutcome.AiReply(dailyBriefingEngine.generateBriefing(), ExecutionLayer.NATIVE, "Daily Briefing", if (isOnline) "Live Telemetry" else "Offline", !isOnline, lang, emotion, 95)
        }
        val targetMode = when (lower) {
            "gaming mode", "enable gaming mode" -> AssistantMode.GAMING
            "study mode", "enable study mode" -> AssistantMode.STUDY
            "driving mode", "enable driving mode" -> AssistantMode.DRIVING
            "night mode", "enable night mode" -> AssistantMode.NIGHT
            "developer mode", "dev mode", "enable developer mode" -> AssistantMode.DEVELOPER
            "standard mode", "normal mode", "personal assistant mode" -> AssistantMode.STANDARD
            else -> null
        }
        if (targetMode != null) {
            return RouterOutcome.AiReply(contextModeManager.applyMode(targetMode), ExecutionLayer.NATIVE, "Context Mode", targetMode.displayName, !isOnline, lang, emotion, 95)
        }
        if (lower in setOf("read notifications", "notifications", "smart notifications")) {
            if (!permissionManager.isNotificationListenerEnabled()) {
                return RouterOutcome.NativeHandled(CommandResult.PermissionRequired("Grant \"Smart Notification Access\" so JARVIS can summarize active notifications.", "NOTIFICATION_LISTENER", "SMART_NOTIFICATIONS"), lang, emotion)
            }
            return RouterOutcome.AiReply(NotificationStore.formatSummary(limit = 8), ExecutionLayer.NATIVE, "Smart Notifications", "In-Memory Buffer", !isOnline, lang, emotion)
        }
        if (lower in setOf("analyze screen", "read screen", "what is on my screen")) {
            if (!permissionManager.isAccessibilityServiceEnabled()) {
                return RouterOutcome.NativeHandled(CommandResult.PermissionRequired("Enable \"JARVIS Screen Understanding\" in Android Accessibility Settings.", "ACCESSIBILITY", "SCREEN_UNDERSTANDING"), lang, emotion)
            }
            val snap = ScreenContextStore.captureNow() ?: ScreenContextStore.snapshot.value
            val reply = if (snap.extractedText.isBlank()) "Screen reader enabled, but no external screen captured yet. Switch to another app and tap Screen on the Floating Orb."
            else "Authorized Screen Snapshot (${snap.packageName.substringAfterLast('.')}):\n${snap.extractedText.take(700)}"
            return RouterOutcome.AiReply(reply, ExecutionLayer.NATIVE, "Screen Context", "Authorized Reader", !isOnline, lang, emotion)
        }
        return null
    }

    private suspend fun buildAiRequest(rawInput: String, lang: JarvisLanguage, emotion: DetectedEmotion, settings: JarvisSettings, decryptedMemories: List<MemoryEntity>, historyLimit: Int, maxTokens: Int): AiRequest {
        val recentMsgs = messageDao.observeMessages(profileId = settings.activeProfileId).first().takeLast(historyLimit).map { ChatTurn(it.isFromUser, it.content) }
        val memSummary = IntelligentMemoryRetriever.retrieveRelevant(rawInput, decryptedMemories, 6).joinToString("\n") { "- ${it.key}: ${it.value}" }
        return AiRequest(rawInput, recentMsgs, memSummary, lang, settings.personality.systemPromptTone, settings.assistantMode.aiDirective, if (settings.emotionalIntelligenceEnabled) emotion.aiGuidance else "", maxTokens.coerceAtLeast(512))
    }

    private fun hasConfiguredCloudCredentials(s: JarvisSettings): Boolean = when (s.cloudProviderType) {
        CloudProviderType.GEMINI -> s.geminiApiKey.isNotBlank()
        CloudProviderType.OPENAI_COMPATIBLE -> s.customBaseUrl.isNotBlank() && s.customModelId.isNotBlank()
    }

    private fun activeCloudProvider(s: JarvisSettings): AiProvider = when (s.cloudProviderType) {
        CloudProviderType.GEMINI -> geminiCloudProvider
        CloudProviderType.OPENAI_COMPATIBLE -> openAiCompatibleProvider
    }

    private fun needsExplicitConsent(s: JarvisSettings, approved: Boolean): Boolean {
        if (approved) return false
        return s.requireCloudConsent || (s.cloudProviderType == CloudProviderType.OPENAI_COMPATIBLE && !s.customProviderFreeTier)
    }

    private fun buildConsentPrompt(prompt: String, s: JarvisSettings, lang: JarvisLanguage): RouterOutcome.NeedsCloudConsent {
        val isGemini = s.cloudProviderType == CloudProviderType.GEMINI
        return RouterOutcome.NeedsCloudConsent(prompt, if (isGemini) "Gemini Cloud" else s.customProviderName, if (isGemini) s.selectedCloudModel else s.customModelId, if (isGemini) true else s.customProviderFreeTier, lang)
    }

    private fun isComplexReasoning(text: String): Boolean {
        val lower = text.lowercase()
        return text.length > 55 || listOf("explain", "compare", "summarize", "write", "analyze", "why ", "how ", "code", "debug").any { lower.contains(it) }
    }

    private fun describeFailure(result: AiProviderResult): String = when (result) {
        is AiProviderResult.RateLimited -> result.detail
        is AiProviderResult.Unavailable -> result.reason
        is AiProviderResult.Failure -> result.message
        is AiProviderResult.Success -> ""
    }

    private fun toRouterReply(rawInput: String, result: AiProviderResult.Success, lang: JarvisLanguage, emotion: DetectedEmotion, fallbackNote: String? = null): RouterOutcome.AiReply {
        val eval = QualityEvaluator.evaluate(rawInput, result.replyText, result.isOffline)
        return RouterOutcome.AiReply(result.replyText, result.layer, result.providerName, result.modelName, result.isOffline, lang, emotion, eval.score, result.proposedCommand, fallbackNote)
    }

    private fun honestUnavailableReply(rawInput: String, lang: JarvisLanguage, emotion: DetectedEmotion, isOnline: Boolean, reason: String): RouterOutcome.AiReply =
        RouterOutcome.AiReply(reason, ExecutionLayer.SYSTEM, "Free-First Router", "Setup Ready", !isOnline, lang, emotion, 60, offerQuickWebSearch = if (isOnline) rawInput else null)
}

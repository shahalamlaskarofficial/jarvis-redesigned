package com.jarvis.redesigned.core.ai

import com.jarvis.redesigned.core.agents.DetectedEmotion
import com.jarvis.redesigned.core.agents.EmotionAnalyzer
import com.jarvis.redesigned.core.agents.IntelligentMemoryRetriever
import com.jarvis.redesigned.core.agents.MultiAgentOrchestrator
import com.jarvis.redesigned.core.agents.QualityEvaluator
import com.jarvis.redesigned.core.automation.PendingWorkflowContinuation
import com.jarvis.redesigned.core.automation.WorkflowEngine
import com.jarvis.redesigned.core.automation.WorkflowRunOutcome
import com.jarvis.redesigned.core.brain.ExecutedToolPill
import com.jarvis.redesigned.core.brain.JarvisToolRegistry
import com.jarvis.redesigned.core.brain.OfflineNeuralBrain
import com.jarvis.redesigned.core.briefing.DailyBriefingEngine
import com.jarvis.redesigned.core.engine.CommandResult
import com.jarvis.redesigned.core.engine.ExecutionLayer
import com.jarvis.redesigned.core.engine.NativeCommandEngine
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
    data class NativeHandled(
        val result: CommandResult,
        val detectedLanguage: JarvisLanguage,
        val detectedEmotion: DetectedEmotion = DetectedEmotion.NEUTRAL
    ) : RouterOutcome()

    data class AiReply(
        val text: String,
        val layer: ExecutionLayer,
        val providerName: String,
        val modelName: String,
        val isOffline: Boolean,
        val detectedLanguage: JarvisLanguage,
        val detectedEmotion: DetectedEmotion = DetectedEmotion.NEUTRAL,
        val qualityScore: Int = 90,
        val proposedCommand: String? = null,
        val executedTools: List<ExecutedToolPill> = emptyList(),
        val requiredPermissionId: String? = null,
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
    private val toolRegistry: JarvisToolRegistry,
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
                is WorkflowRunOutcome.Completed -> RouterOutcome.AiReply(
                    text = wfOutcome.summary, layer = ExecutionLayer.NATIVE, providerName = "Workflow",
                    modelName = wfOutcome.workflowName, isOffline = !isOnline, detectedLanguage = detectedLang,
                    detectedEmotion = emotion, qualityScore = 95,
                    executedTools = listOf(ExecutedToolPill("workflow", wfOutcome.workflowName, true))
                )
                is WorkflowRunOutcome.ConditionNotMet -> RouterOutcome.AiReply(
                    text = "Workflow \"${wfOutcome.workflowName}\" skipped: ${wfOutcome.reason}",
                    layer = ExecutionLayer.SYSTEM, providerName = "Workflow", modelName = "Condition",
                    isOffline = !isOnline, detectedLanguage = detectedLang, detectedEmotion = emotion
                )
                is WorkflowRunOutcome.NeedsStepConfirmation -> RouterOutcome.AiReply(
                    text = "Workflow \"${wfOutcome.pending.workflowName}\" paused before: \"${wfOutcome.stepToConfirm.actionCommand}\".",
                    layer = ExecutionLayer.SYSTEM, providerName = "Workflow", modelName = "Confirm",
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
                    RouterOutcome.AiReply(
                        text = reply, layer = ExecutionLayer.NATIVE, providerName = "Skill", modelName = skill.name,
                        isOffline = !isOnline, detectedLanguage = detectedLang, detectedEmotion = emotion, qualityScore = 93,
                        executedTools = listOf(ExecutedToolPill("skill", skill.name, true))
                    )
                }
            }
        }

        // 3. Decrypt profile memories for Offline Neural Brain & Intelligent Context
        val rawMemories = memoryDao.observeByProfile(settings.activeProfileId).first()
        val decryptedMemories = rawMemories.map { m -> if (m.isEncrypted) m.copy(value = secureVault.decryptString(m.value)) else m }

        val hasLocalModel = localLlmProvider.hasReadyModel()
        val cloudReady = isOnline && settings.cloudEnabled && hasConfiguredCloudCredentials(settings)

        // 4. OFFLINE MULTI-ACTION NEURAL BRAIN (Handles compound commands, contextual phrasing, math, units & auto-memory with 0ms latency!)
        val offlinePlan = OfflineNeuralBrain.planOffline(rawInput, decryptedMemories, telemetry.batteryPercent, isOnline)
        if (offlinePlan.toolCalls.isNotEmpty()) {
            val results = offlinePlan.toolCalls.map { tc -> toolRegistry.execute(tc.name, tc.args) }
            val pills = results.map { ExecutedToolPill(it.toolName, it.pillLabel, it.success) }
            val permNeeded = results.firstOrNull { it.permissionId != null }?.permissionId
            val replyText = OfflineNeuralBrain.formatJarvisButlerReply(results)
            return RouterOutcome.AiReply(
                text = replyText,
                layer = ExecutionLayer.NATIVE,
                providerName = "Offline Brain",
                modelName = if (results.size > 1) "${results.size} Actions" else "Instant",
                isOffline = !isOnline,
                detectedLanguage = detectedLang,
                detectedEmotion = emotion,
                qualityScore = 96,
                executedTools = pills,
                requiredPermissionId = permNeeded
            )
        }

        // Direct native single commands (Sensitive guard, Help, SpeedTest, Email, Contacts, News, Website)
        val nativeResult = nativeEngine.execute(rawInput)
        if (nativeResult !is CommandResult.HandOffToAi) {
            return RouterOutcome.NativeHandled(nativeResult, detectedLang, emotion)
        }

        // Direct offline smart answers (math, conversions, utilities, study concepts, greetings)
        val directSmart = offlinePlan.directSpokenAnswer
        if (directSmart != null && (!cloudReady || isDeterministicUtility(rawInput))) {
            return RouterOutcome.AiReply(
                text = directSmart,
                layer = ExecutionLayer.NATIVE,
                providerName = "Offline Brain",
                modelName = "Instant Local",
                isOffline = !isOnline,
                detectedLanguage = detectedLang,
                detectedEmotion = emotion,
                qualityScore = 92
            )
        }

        if (settings.preferredAiMode == PreferredAiMode.NATIVE_ONLY) {
            return RouterOutcome.AiReply(
                text = directSmart ?: "Offline-Only mode is active, sir. I can execute device commands, compound routines, math, unit conversions, and memory lookups offline—or switch to Auto Free-First in Settings → Brain.",
                layer = ExecutionLayer.SYSTEM, providerName = "Offline Brain", modelName = "Offline Only",
                isOffline = !isOnline, detectedLanguage = detectedLang, detectedEmotion = emotion,
                offerQuickWebSearch = if (isOnline && directSmart == null) rawInput else null
            )
        }

        // 5. Multi-Agent Parallel Swarm (for explicit multi-agent requests)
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
            return RouterOutcome.AiReply(
                text = report.finalAnswer,
                layer = if (cloudReady) ExecutionLayer.CLOUD_AI else ExecutionLayer.NATIVE,
                providerName = "Multi-Agent Swarm",
                modelName = "3 Parallel Agents",
                isOffline = !isOnline,
                detectedLanguage = detectedLang,
                detectedEmotion = emotion,
                qualityScore = report.quality.score,
                executedTools = listOf(ExecutedToolPill("agents", "3 Agents Synthesized", true))
            )
        }

        val tier = telemetry.performanceTier
        val aiRequest = buildAiRequest(rawInput, detectedLang, emotion, settings, decryptedMemories, tier.historyWindow, tier.localMaxTokens)

        val preferCloudFirst = when (settings.preferredAiMode) {
            PreferredAiMode.CLOUD_PREFERRED -> cloudReady
            PreferredAiMode.LOCAL_PREFERRED -> false
            PreferredAiMode.AUTO_FREE_FIRST -> cloudReady && (!hasLocalModel || rawInput.length > 18)
            PreferredAiMode.NATIVE_ONLY -> false
        }

        // 6. CLOUD AI WITH NATIVE FUNCTION CALLING
        if (preferCloudFirst) {
            if (needsExplicitConsent(settings, cloudConsentApprovedForCall)) return buildConsentPrompt(rawInput, settings, detectedLang)
            val cloudOutcome = generateWithNetworkRecovery(activeCloudProvider(settings), aiRequest)
            if (cloudOutcome is AiProviderResult.Success) return toRouterReply(rawInput, cloudOutcome, detectedLang, emotion)
            val cloudErr = describeFailure(cloudOutcome)

            if (hasLocalModel) {
                val localFb = localLlmProvider.generate(aiRequest)
                if (localFb is AiProviderResult.Success) return toRouterReply(rawInput, localFb, detectedLang, emotion, "Cloud offline → Local Brain active.")
            }
            if (directSmart != null) {
                return RouterOutcome.AiReply(directSmart, ExecutionLayer.NATIVE, "Offline Brain", "Fallback", !isOnline, detectedLang, emotion, fallbackNote = "Cloud unavailable ($cloudErr).")
            }
            return honestUnavailableReply(rawInput, detectedLang, emotion, isOnline, "$cloudErr Tap Search Web below or check Settings → Brain.")
        }

        // 7. LOCAL ON-DEVICE LLM WITH TOOL CALLING
        if (hasLocalModel) {
            val localOutcome = localLlmProvider.generate(aiRequest)
            if (localOutcome is AiProviderResult.Success) return toRouterReply(rawInput, localOutcome, detectedLang, emotion)
            val localErr = describeFailure(localOutcome)
            if (cloudReady) {
                if (needsExplicitConsent(settings, cloudConsentApprovedForCall)) return buildConsentPrompt(rawInput, settings, detectedLang)
                val cloudOutcome = generateWithNetworkRecovery(activeCloudProvider(settings), aiRequest)
                if (cloudOutcome is AiProviderResult.Success) return toRouterReply(rawInput, cloudOutcome, detectedLang, emotion, "Local LLM busy → Cloud AI.")
                return honestUnavailableReply(rawInput, detectedLang, emotion, isOnline, "Local AI failed ($localErr) and Cloud fallback failed.")
            }
            return honestUnavailableReply(rawInput, detectedLang, emotion, isOnline, "$localErr Native device control remains 100% operational.")
        }

        if (cloudReady) {
            if (needsExplicitConsent(settings, cloudConsentApprovedForCall)) return buildConsentPrompt(rawInput, settings, detectedLang)
            val cloudOutcome = generateWithNetworkRecovery(activeCloudProvider(settings), aiRequest)
            if (cloudOutcome is AiProviderResult.Success) return toRouterReply(rawInput, cloudOutcome, detectedLang, emotion)
            return honestUnavailableReply(rawInput, detectedLang, emotion, isOnline, describeFailure(cloudOutcome))
        }

        // 8. Keyless Online Encyclopedia Fallback when no API key is pasted yet
        if (isOnline && rawInput.length in 3..80) {
            val quickResearch = researchEngine.deepResearch(rawInput)
            if (!quickResearch.contains("No instant encyclopedia entry")) {
                return RouterOutcome.AiReply(
                    text = quickResearch, layer = ExecutionLayer.NATIVE, providerName = "Open Knowledge",
                    modelName = "Free Lookup", isOffline = false, detectedLanguage = detectedLang,
                    detectedEmotion = emotion, qualityScore = 84, offerQuickWebSearch = rawInput
                )
            }
        }

        val hint = if (!isOnline) {
            "We are offline, sir. I can control your phone, run compound tasks, solve math, and manage memories right now. For full offline conversation, import a Gemma .task model in Settings → Brain."
        } else {
            "I'm running on my Offline Brain right now, sir. Paste a free Gemini 3.8 Flash key in Settings → Brain (takes 20 seconds, zero cost) to unlock full conversational intelligence—or tap Search Web below."
        }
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
                is CommandResult.HandOffToAi -> "Step noted: $command"
            }
        }
    }

    private fun isDeterministicUtility(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return lower.contains("convert ") || lower.contains("% of ") || lower.contains("password") || lower.contains("flip a coin") || lower.contains("roll dice")
    }

    private suspend fun handleDirectContextCommands(lower: String, isOnline: Boolean, lang: JarvisLanguage, emotion: DetectedEmotion): RouterOutcome? {
        if (lower in setOf("daily briefing", "briefing", "give me my briefing")) {
            return RouterOutcome.AiReply(
                text = dailyBriefingEngine.generateBriefing(), layer = ExecutionLayer.NATIVE,
                providerName = "Daily Briefing", modelName = if (isOnline) "Live" else "Offline",
                isOffline = !isOnline, detectedLanguage = lang, detectedEmotion = emotion, qualityScore = 96,
                executedTools = listOf(ExecutedToolPill("briefing", "Daily Briefing", true))
            )
        }
        val targetMode = when (lower) {
            "gaming mode", "enable gaming mode" -> AssistantMode.GAMING
            "study mode", "enable study mode" -> AssistantMode.STUDY
            "driving mode", "enable driving mode" -> AssistantMode.DRIVING
            "night mode", "enable night mode" -> AssistantMode.NIGHT
            "developer mode", "dev mode", "enable developer mode" -> AssistantMode.DEVELOPER
            "standard mode", "normal mode" -> AssistantMode.STANDARD
            else -> null
        }
        if (targetMode != null) {
            return RouterOutcome.AiReply(
                text = contextModeManager.applyMode(targetMode), layer = ExecutionLayer.NATIVE,
                providerName = "Mode Engine", modelName = targetMode.displayName,
                isOffline = !isOnline, detectedLanguage = lang, detectedEmotion = emotion, qualityScore = 96,
                executedTools = listOf(ExecutedToolPill("mode", "${targetMode.displayName} Mode", true))
            )
        }
        if (lower in setOf("read notifications", "notifications", "smart notifications")) {
            if (!permissionManager.isNotificationListenerEnabled()) {
                return RouterOutcome.NativeHandled(CommandResult.PermissionRequired("Grant \"Smart Notification Access\" so I can read active alerts.", "NOTIFICATION_LISTENER", "SMART_NOTIFICATIONS"), lang, emotion)
            }
            return RouterOutcome.AiReply(NotificationStore.formatSummary(limit = 8), ExecutionLayer.NATIVE, "Smart Alerts", "Live", !isOnline, lang, emotion)
        }
        if (lower in setOf("analyze screen", "read screen", "what is on my screen")) {
            if (!permissionManager.isAccessibilityServiceEnabled()) {
                return RouterOutcome.NativeHandled(CommandResult.PermissionRequired("Enable \"JARVIS Screen Understanding\" in Accessibility Settings.", "ACCESSIBILITY", "SCREEN_UNDERSTANDING"), lang, emotion)
            }
            val snap = ScreenContextStore.captureNow() ?: ScreenContextStore.snapshot.value
            val reply = if (snap.extractedText.isBlank()) "Screen reader is active. Switch to another app and tap Screen on the Floating Orb."
            else "Screen Context (${snap.packageName.substringAfterLast('.')}):\n${snap.extractedText.take(700)}"
            return RouterOutcome.AiReply(reply, ExecutionLayer.NATIVE, "Screen Reader", "Authorized", !isOnline, lang, emotion)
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
        val isPotentiallyChargeable = s.cloudProviderType == CloudProviderType.OPENAI_COMPATIBLE && !s.customProviderFreeTier
        return s.requireCloudConsent || isPotentiallyChargeable
    }

    private fun buildConsentPrompt(prompt: String, s: JarvisSettings, lang: JarvisLanguage): RouterOutcome.NeedsCloudConsent {
        val isGemini = s.cloudProviderType == CloudProviderType.GEMINI
        return RouterOutcome.NeedsCloudConsent(prompt, if (isGemini) "Gemini Cloud" else s.customProviderName, if (isGemini) s.selectedCloudModel else s.customModelId, if (isGemini) true else s.customProviderFreeTier, lang)
    }

    private fun describeFailure(result: AiProviderResult): String = when (result) {
        is AiProviderResult.RateLimited -> result.detail
        is AiProviderResult.Unavailable -> result.reason
        is AiProviderResult.Failure -> result.message
        is AiProviderResult.Success -> ""
    }

    private fun toRouterReply(rawInput: String, result: AiProviderResult.Success, lang: JarvisLanguage, emotion: DetectedEmotion, fallbackNote: String? = null): RouterOutcome.AiReply {
        val eval = QualityEvaluator.evaluate(rawInput, result.replyText, result.isOffline)
        return RouterOutcome.AiReply(
            text = result.replyText, layer = result.layer, providerName = result.providerName,
            modelName = result.modelName, isOffline = result.isOffline, detectedLanguage = lang,
            detectedEmotion = emotion, qualityScore = eval.score, proposedCommand = result.proposedCommand,
            executedTools = result.executedTools, requiredPermissionId = result.requiredPermissionId,
            fallbackNote = fallbackNote
        )
    }

    private fun honestUnavailableReply(rawInput: String, lang: JarvisLanguage, emotion: DetectedEmotion, isOnline: Boolean, reason: String): RouterOutcome.AiReply =
        RouterOutcome.AiReply(reason, ExecutionLayer.SYSTEM, "Offline Brain", "Ready", !isOnline, lang, emotion, 72, offerQuickWebSearch = if (isOnline) rawInput else null)
}

package com.jarvis.redesigned.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.redesigned.core.agents.DetectedEmotion
import com.jarvis.redesigned.core.agents.ProactiveAdvisor
import com.jarvis.redesigned.core.ai.AiRouter
import com.jarvis.redesigned.core.ai.GeminiCloudProvider
import com.jarvis.redesigned.core.ai.InstalledLocalModel
import com.jarvis.redesigned.core.ai.LocalLlmProvider
import com.jarvis.redesigned.core.ai.LocalModelManager
import com.jarvis.redesigned.core.ai.ModelCatalogEntry
import com.jarvis.redesigned.core.ai.ModelTransferState
import com.jarvis.redesigned.core.ai.OpenAiCompatibleProvider
import com.jarvis.redesigned.core.ai.RouterOutcome
import com.jarvis.redesigned.core.automation.PendingWorkflowContinuation
import com.jarvis.redesigned.core.automation.WorkflowCodec
import com.jarvis.redesigned.core.automation.WorkflowEngine
import com.jarvis.redesigned.core.automation.WorkflowRunOutcome
import com.jarvis.redesigned.core.automation.WorkflowStep
import com.jarvis.redesigned.core.briefing.DailyBriefingEngine
import com.jarvis.redesigned.core.comms.CommunicationsHelper
import com.jarvis.redesigned.core.dev.ApiTestResponse
import com.jarvis.redesigned.core.dev.DeveloperStudioEngine
import com.jarvis.redesigned.core.dev.GitHubRepoSummary
import com.jarvis.redesigned.core.dev.StaticCodeReviewer
import com.jarvis.redesigned.core.docs.DocumentGenerator
import com.jarvis.redesigned.core.docs.GeneratedFileInfo
import com.jarvis.redesigned.core.engine.CommandResult
import com.jarvis.redesigned.core.engine.ExecutionLayer
import com.jarvis.redesigned.core.engine.NativeCommandEngine
import com.jarvis.redesigned.core.files.AnalyzedDocument
import com.jarvis.redesigned.core.files.DocumentAnalyzer
import com.jarvis.redesigned.core.language.JarvisLanguage
import com.jarvis.redesigned.core.modes.ContextModeManager
import com.jarvis.redesigned.core.notifications.JarvisPersistentNotification
import com.jarvis.redesigned.core.notifications.NotificationStore
import com.jarvis.redesigned.core.notifications.SmartNotificationItem
import com.jarvis.redesigned.core.overlay.JarvisOverlayService
import com.jarvis.redesigned.core.overlay.OverlayStateStore
import com.jarvis.redesigned.core.permissions.PermissionManager
import com.jarvis.redesigned.core.permissions.PermissionStatusItem
import com.jarvis.redesigned.core.research.NewsHeadline
import com.jarvis.redesigned.core.research.ResearchEngine
import com.jarvis.redesigned.core.screen.ScreenContextSnapshot
import com.jarvis.redesigned.core.screen.ScreenContextStore
import com.jarvis.redesigned.core.security.BiometricCapability
import com.jarvis.redesigned.core.security.BiometricGuard
import com.jarvis.redesigned.core.security.SecureVault
import com.jarvis.redesigned.core.skills.SkillRegistry
import com.jarvis.redesigned.core.skills.SkillSandboxValidator
import com.jarvis.redesigned.core.smarthome.ExternalDeviceInfo
import com.jarvis.redesigned.core.smarthome.SmartHomeManager
import com.jarvis.redesigned.core.sync.CloudSyncManager
import com.jarvis.redesigned.core.tasks.AutonomousTaskEngine
import com.jarvis.redesigned.core.telemetry.DeviceTelemetry
import com.jarvis.redesigned.core.telemetry.DeviceTelemetryProvider
import com.jarvis.redesigned.core.telemetry.SpeedTestResult
import com.jarvis.redesigned.core.vision.VisionAnalysisResult
import com.jarvis.redesigned.core.vision.VisionIntelligenceEngine
import com.jarvis.redesigned.core.voice.JarvisVoiceService
import com.jarvis.redesigned.core.voice.VoiceCommandBus
import com.jarvis.redesigned.core.voice.VoiceManager
import com.jarvis.redesigned.core.voice.VoiceUiState
import com.jarvis.redesigned.data.local.dao.ActionLogDao
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.dao.MessageDao
import com.jarvis.redesigned.data.local.dao.SkillDao
import com.jarvis.redesigned.data.local.dao.SmartDeviceDao
import com.jarvis.redesigned.data.local.dao.TaskDao
import com.jarvis.redesigned.data.local.dao.UserProfileDao
import com.jarvis.redesigned.data.local.dao.WorkflowDao
import com.jarvis.redesigned.data.local.entity.ActionLogEntity
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.data.local.entity.MessageEntity
import com.jarvis.redesigned.data.local.entity.SkillEntity
import com.jarvis.redesigned.data.local.entity.SmartDeviceEntity
import com.jarvis.redesigned.data.local.entity.TaskEntity
import com.jarvis.redesigned.data.local.entity.UserProfileEntity
import com.jarvis.redesigned.data.local.entity.WorkflowEntity
import com.jarvis.redesigned.data.preferences.AccentPreset
import com.jarvis.redesigned.data.preferences.AnimationQuality
import com.jarvis.redesigned.data.preferences.AssistantMode
import com.jarvis.redesigned.data.preferences.AssistantPersonality
import com.jarvis.redesigned.data.preferences.CloudProviderType
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import com.jarvis.redesigned.data.preferences.JarvisSettings
import com.jarvis.redesigned.data.preferences.PreferredAiMode
import com.jarvis.redesigned.data.preferences.ThemeMode
import com.jarvis.redesigned.ui.components.CoreVisualState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ToolsHubState(
    val visionResult: VisionAnalysisResult? = null,
    val researchOutput: String = "",
    val newsHeadlines: List<NewsHeadline> = emptyList(),
    val generatedFiles: List<GeneratedFileInfo> = emptyList(),
    val apiTestResponse: ApiTestResponse? = null,
    val githubRepos: List<GitHubRepoSummary> = emptyList(),
    val devOutput: String = "",
    val tasks: List<TaskEntity> = emptyList(),
    val smartDevices: List<SmartDeviceEntity> = emptyList(),
    val pairedBluetoothDevices: List<ExternalDeviceInfo> = emptyList(),
    val speedTestResult: SpeedTestResult = SpeedTestResult(),
    val syncStatusMessage: String? = null,
    val updateCheckStatus: String? = null
)

data class JarvisUiState(
    val settings: JarvisSettings = JarvisSettings(),
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val permissions: List<PermissionStatusItem> = emptyList(),
    val messages: List<MessageEntity> = emptyList(),
    val memories: List<MemoryEntity> = emptyList(),
    val actionLogs: List<ActionLogEntity> = emptyList(),
    val profiles: List<UserProfileEntity> = emptyList(),
    val memorySearchQuery: String = "",
    val isProcessing: Boolean = false,
    val latestReply: String = "JARVIS v5.0 Complete Edition ready. Speak, run a workflow, or open Tools for Vision, Research, Dev Lab & Smart Home.",
    val pendingPermissionId: String? = null,
    val voiceState: VoiceUiState = VoiceUiState(),
    val installedLocalModels: List<InstalledLocalModel> = emptyList(),
    val recommendedModels: List<ModelCatalogEntry> = emptyList(),
    val modelTransferState: ModelTransferState = ModelTransferState.Idle,
    val pendingCloudConsent: RouterOutcome.NeedsCloudConsent? = null,
    val pendingActionProposal: String? = null,
    val activeProviderBadge: String = "SMART OFFLINE ENGINE",
    val lastDetectedLanguage: JarvisLanguage = JarvisLanguage.ENGLISH,
    val lastDetectedEmotion: DetectedEmotion = DetectedEmotion.NEUTRAL,
    val lastQualityScore: Int = 92,
    val workflows: List<WorkflowEntity> = emptyList(),
    val installedSkills: List<SkillEntity> = emptyList(),
    val marketplaceCatalog: List<SkillEntity> = emptyList(),
    val smartNotifications: List<SmartNotificationItem> = emptyList(),
    val screenSnapshot: ScreenContextSnapshot = ScreenContextSnapshot(),
    val overlayRunning: Boolean = false,
    val analyzedDocument: AnalyzedDocument? = null,
    val pendingWorkflowConfirmation: PendingWorkflowContinuation? = null,
    val studioStatusBanner: String? = null,
    val biometricCapability: BiometricCapability = BiometricCapability.UNAVAILABLE,
    val cloudTestStatus: String? = null,
    val quickWebSearchQuery: String? = null,
    val pendingSensitiveAction: String? = null,
    val tools: ToolsHubState = ToolsHubState()
) {
    val coreVisualState: CoreVisualState
        get() = when {
            settings.emergencyDisableActive -> CoreVisualState.DISABLED
            voiceState.isListening -> CoreVisualState.LISTENING
            isProcessing -> CoreVisualState.PROCESSING
            voiceState.isSpeaking -> CoreVisualState.SPEAKING
            else -> CoreVisualState.IDLE
        }

    val coreStatusLabel: String
        get() = when {
            settings.emergencyDisableActive -> "HALTED"
            voiceState.isListening -> "LISTENING"
            isProcessing -> "THINKING"
            voiceState.isSpeaking -> "SPEAKING"
            voiceState.wakeWordActive -> "WAKE READY"
            settings.assistantMode != AssistantMode.STANDARD -> settings.assistantMode.displayName.uppercase()
            else -> "READY"
        }

    val activeEngineSummary: String
        get() = if (settings.emergencyDisableActive) "LOCKED · EMERGENCY STOP" else activeProviderBadge

    val proactiveSuggestion: ProactiveAdvisor.ProactiveSuggestion
        get() = ProactiveAdvisor.suggest(telemetry, tools.tasks)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class JarvisViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferences: JarvisPreferences,
    private val aiRouter: AiRouter,
    private val nativeCommandEngine: NativeCommandEngine,
    private val geminiCloudProvider: GeminiCloudProvider,
    private val openAiCompatibleProvider: OpenAiCompatibleProvider,
    private val localModelManager: LocalModelManager,
    private val localLlmProvider: LocalLlmProvider,
    private val voiceManager: VoiceManager,
    private val voiceCommandBus: VoiceCommandBus,
    private val workflowEngine: WorkflowEngine,
    private val skillRegistry: SkillRegistry,
    private val dailyBriefingEngine: DailyBriefingEngine,
    private val contextModeManager: ContextModeManager,
    private val documentAnalyzer: DocumentAnalyzer,
    private val visionEngine: VisionIntelligenceEngine,
    private val researchEngine: ResearchEngine,
    private val documentGenerator: DocumentGenerator,
    private val devEngine: DeveloperStudioEngine,
    private val smartHomeManager: SmartHomeManager,
    private val taskEngine: AutonomousTaskEngine,
    private val cloudSyncManager: CloudSyncManager,
    private val commsHelper: CommunicationsHelper,
    private val persistentNotification: JarvisPersistentNotification,
    private val secureVault: SecureVault,
    private val biometricGuard: BiometricGuard,
    private val permissionManager: PermissionManager,
    private val telemetryProvider: DeviceTelemetryProvider,
    private val messageDao: MessageDao,
    private val memoryDao: MemoryDao,
    private val actionLogDao: ActionLogDao,
    private val workflowDao: WorkflowDao,
    private val skillDao: SkillDao,
    private val taskDao: TaskDao,
    private val smartDeviceDao: SmartDeviceDao,
    private val userProfileDao: UserProfileDao
) : ViewModel() {

    private val memoryQueryFlow = MutableStateFlow("")
    private val telemetryFlow = MutableStateFlow(telemetryProvider.snapshot())
    private val permissionsFlow = MutableStateFlow(permissionManager.getAllStatuses())
    private val isProcessingFlow = MutableStateFlow(false)
    private val latestReplyFlow = MutableStateFlow(
        "JARVIS v5.0 Complete Edition ready. Speak, run a workflow, or open Tools for Vision, Research, Dev Lab & Smart Home."
    )
    private val pendingPermissionFlow = MutableStateFlow<String?>(null)
    private val installedModelsFlow = MutableStateFlow(localModelManager.listInstalledModels())
    private val pendingCloudConsentFlow = MutableStateFlow<RouterOutcome.NeedsCloudConsent?>(null)
    private val pendingActionProposalFlow = MutableStateFlow<String?>(null)
    private val activeProviderBadgeFlow = MutableStateFlow("SMART OFFLINE ENGINE")
    private val lastLanguageFlow = MutableStateFlow(JarvisLanguage.ENGLISH)
    private val lastEmotionFlow = MutableStateFlow(DetectedEmotion.NEUTRAL)
    private val lastQualityFlow = MutableStateFlow(92)

    private val analyzedDocumentFlow = MutableStateFlow<AnalyzedDocument?>(null)
    private val pendingWorkflowFlow = MutableStateFlow<PendingWorkflowContinuation?>(null)
    private val studioBannerFlow = MutableStateFlow<String?>(null)
    private val cloudTestStatusFlow = MutableStateFlow<String?>(null)
    private val quickWebSearchFlow = MutableStateFlow<String?>(null)
    private val pendingSensitiveActionFlow = MutableStateFlow<String?>(null)
    private val biometricCapFlow = MutableStateFlow(biometricGuard.checkCapability())

    private val visionResultFlow = MutableStateFlow<VisionAnalysisResult?>(null)
    private val researchOutputFlow = MutableStateFlow("")
    private val newsHeadlinesFlow = MutableStateFlow<List<NewsHeadline>>(emptyList())
    private val generatedFilesFlow = MutableStateFlow(documentGenerator.listGeneratedFiles())
    private val apiTestResponseFlow = MutableStateFlow<ApiTestResponse?>(null)
    private val githubReposFlow = MutableStateFlow<List<GitHubRepoSummary>>(emptyList())
    private val devOutputFlow = MutableStateFlow("")
    private val pairedBtFlow = MutableStateFlow(smartHomeManager.listPairedBluetoothDevices())
    private val speedTestFlow = MutableStateFlow(SpeedTestResult())
    private val syncStatusFlow = MutableStateFlow<String?>(null)
    private val updateCheckFlow = MutableStateFlow<String?>(null)

    private val activeProfileIdFlow = preferences.settingsFlow.map { it.activeProfileId }

    private val profileMessagesFlow = activeProfileIdFlow.flatMapLatest { pid ->
        messageDao.observeMessages(profileId = pid)
    }

    private val profileMemoriesFlow = combine(activeProfileIdFlow, memoryQueryFlow) { pid, q -> pid to q }
        .flatMapLatest { (pid, query) ->
            val rawFlow = if (query.isBlank()) memoryDao.observeByProfile(pid) else memoryDao.searchByProfile(pid, query.trim())
            rawFlow.map { list ->
                list.map { m -> if (m.isEncrypted) m.copy(value = secureVault.decryptString(m.value)) else m }
            }
        }

    private val profileTasksFlow = activeProfileIdFlow.flatMapLatest { pid ->
        taskDao.observeByProfile(pid)
    }

    private val dataBundleFlow = combine(
        preferences.settingsFlow, profileMessagesFlow, profileMemoriesFlow, actionLogDao.observeRecent(), userProfileDao.observeAll()
    ) { settings, messages, memories, logs, profiles -> DataBundle(settings, messages, memories, logs, profiles) }

    private val statusBundleFlow = combine(
        telemetryFlow, permissionsFlow, isProcessingFlow, latestReplyFlow, pendingPermissionFlow
    ) { telemetry, permissions, processing, reply, permId -> StatusBundle(telemetry, permissions, processing, reply, permId) }

    private val voiceAndModelBundleFlow = combine(
        voiceManager.voiceState, voiceCommandBus.wakeWordServiceRunning, installedModelsFlow, localModelManager.transferState, lastLanguageFlow
    ) { voice, wakeRunning, installedModels, transfer, lang ->
        VoiceAndModelBundle(voice.copy(wakeWordActive = wakeRunning), installedModels, transfer, lang)
    }

    private val aiGateBundleFlow = combine(
        pendingCloudConsentFlow, pendingActionProposalFlow, activeProviderBadgeFlow, pendingWorkflowFlow, studioBannerFlow
    ) { consent, proposal, badge, pendingWf, banner -> AiGateBundle(consent, proposal, badge, pendingWf, banner) }

    private val phase3StorageBundleFlow = combine(
        workflowDao.observeAll(), skillDao.observeAll(), NotificationStore.items, ScreenContextStore.snapshot, OverlayStateStore.isRunning
    ) { workflows, skills, notifications, screenSnap, overlayRunning -> Phase3StorageBundle(workflows, skills, notifications, screenSnap, overlayRunning) }

    private val phase4BundleFlow = combine(
        analyzedDocumentFlow, biometricCapFlow, cloudTestStatusFlow, quickWebSearchFlow, pendingSensitiveActionFlow
    ) { doc, bioCap, testStatus, webQuery, sensitiveAct -> Phase4Bundle(doc, bioCap, testStatus, webQuery, sensitiveAct) }

    private val toolsPartAFlow = combine(visionResultFlow, researchOutputFlow, newsHeadlinesFlow, generatedFilesFlow, apiTestResponseFlow) { v, r, n, f, a -> ToolsPartA(v, r, n, f, a) }
    private val toolsPartBFlow = combine(githubReposFlow, devOutputFlow, profileTasksFlow, smartDeviceDao.observeAll(), pairedBtFlow) { r, d, t, dev, bt -> ToolsPartB(r, d, t, dev, bt) }
    private val toolsPartCFlow = combine(speedTestFlow, syncStatusFlow, updateCheckFlow, lastEmotionFlow, lastQualityFlow) { sp, sy, up, em, q -> ToolsPartC(sp, sy, up, em, q) }

    private val toolsStateFlow = combine(toolsPartAFlow, toolsPartBFlow, toolsPartCFlow, memoryQueryFlow) { a, b, c, mq ->
        ToolsAndMeta(
            tools = ToolsHubState(a.vision, a.research, a.news, a.files, a.apiResp, b.repos, b.devOut, b.tasks, b.devices, b.bt, c.speed, c.sync, c.update),
            emotion = c.emotion, qualityScore = c.quality, memoryQuery = mq
        )
    }

    private val megaPhaseBundleFlow = combine(phase3StorageBundleFlow, phase4BundleFlow, toolsStateFlow) { p3, p4, tm -> Triple(p3, p4, tm) }

    val uiState: StateFlow<JarvisUiState> = combine(
        dataBundleFlow, statusBundleFlow, voiceAndModelBundleFlow, aiGateBundleFlow, megaPhaseBundleFlow
    ) { data, status, vm, gate, (p3, p4, tm) ->
        JarvisUiState(
            settings = data.settings, telemetry = status.telemetry, permissions = status.permissions,
            messages = data.messages, memories = data.memories, actionLogs = data.logs, profiles = data.profiles,
            memorySearchQuery = tm.memoryQuery, isProcessing = status.isProcessing, latestReply = status.latestReply,
            pendingPermissionId = status.pendingPermissionId, voiceState = vm.voiceState,
            installedLocalModels = vm.installedModels, recommendedModels = localModelManager.recommendedCatalog,
            modelTransferState = vm.transferState, pendingCloudConsent = gate.consent,
            pendingActionProposal = gate.proposal, activeProviderBadge = gate.providerBadge,
            lastDetectedLanguage = vm.detectedLanguage, lastDetectedEmotion = tm.emotion, lastQualityScore = tm.qualityScore,
            workflows = p3.workflows, installedSkills = p3.skills, marketplaceCatalog = skillRegistry.marketplaceCatalog,
            smartNotifications = p3.notifications, screenSnapshot = p3.screenSnapshot, overlayRunning = p3.overlayRunning,
            analyzedDocument = p4.document, pendingWorkflowConfirmation = gate.pendingWorkflow,
            studioStatusBanner = gate.studioBanner, biometricCapability = p4.biometricCapability,
            cloudTestStatus = p4.cloudTestStatus, quickWebSearchQuery = p4.quickWebSearchQuery,
            pendingSensitiveAction = p4.pendingSensitiveAction, tools = tm.tools
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = JarvisUiState(
            telemetry = telemetryProvider.snapshot(),
            permissions = permissionManager.getAllStatuses(),
            installedLocalModels = localModelManager.listInstalledModels(),
            recommendedModels = localModelManager.recommendedCatalog,
            marketplaceCatalog = skillRegistry.marketplaceCatalog,
            biometricCapability = biometricGuard.checkCapability()
        )
    )

    init {
        viewModelScope.launch {
            preferences.migrateLegacySecretsToKeystore()
            workflowEngine.ensureDefaultWorkflows()
            skillRegistry.ensureSeeded()
            ensureDefaultProfiles()
        }
        viewModelScope.launch {
            voiceCommandBus.incomingVoiceCommands.collect { spokenCommand -> submitCommand(spokenCommand, fromVoice = true) }
        }
    }

    private suspend fun logAction(command: String, type: String, status: String, detail: String) {
        actionLogDao.insert(ActionLogEntity(commandInput = command, actionType = type, status = status, detail = detail))
    }

    private suspend fun ensureDefaultProfiles() {
        if (userProfileDao.count() == 0) {
            userProfileDao.upsert(UserProfileEntity("default", "Personal", "Primary", "CLASSIC_JARVIS"))
            userProfileDao.upsert(UserProfileEntity("study", "Study", "Academic", "WARM_MENTOR"))
            userProfileDao.upsert(UserProfileEntity("developer", "Developer", "Engineering", "TACTICAL_CONCISE"))
        }
    }

    fun refreshDeviceState() {
        val snap = telemetryProvider.snapshot()
        telemetryFlow.value = snap
        permissionsFlow.value = permissionManager.getAllStatuses()
        installedModelsFlow.value = localModelManager.listInstalledModels()
        biometricCapFlow.value = biometricGuard.checkCapability()
        pairedBtFlow.value = smartHomeManager.listPairedBluetoothDevices()
        generatedFilesFlow.value = documentGenerator.listGeneratedFiles()
        if (snap.batteryPercent in 1..15) viewModelScope.launch { localLlmProvider.unloadModel() }
    }

    fun submitCommand(rawInput: String, cloudConsentApprovedForCall: Boolean = false, recordUserTurn: Boolean = true, fromVoice: Boolean = false) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            refreshDeviceState()
            val currentSettings = uiState.value.settings
            val isOffline = !telemetryFlow.value.isOnline
            val profileId = currentSettings.activeProfileId

            if (fromVoice && currentSettings.voiceAuthEnabled && currentSettings.voicePassphrase.isNotBlank()) {
                if (!trimmed.lowercase().contains(currentSettings.voicePassphrase.lowercase())) {
                    val denied = "Voice Authentication active: include your enrolled voice passphrase to run voice commands."
                    latestReplyFlow.value = denied
                    logAction(trimmed, "VOICE_AUTH", "DENIED", denied)
                    return@launch
                }
            }

            if (recordUserTurn) {
                messageDao.insert(MessageEntity(profileId = profileId, isFromUser = true, content = trimmed, executionLayer = ExecutionLayer.NATIVE.name, providerName = "User", isOffline = isOffline))
            }

            if (currentSettings.emergencyDisableActive) {
                val blocked = "Assistant execution is halted because Emergency Lockdown is active."
                latestReplyFlow.value = blocked
                clearPendingGates()
                messageDao.insert(MessageEntity(profileId = profileId, isFromUser = false, content = blocked, executionLayer = ExecutionLayer.SYSTEM.name, providerName = "Safety Guard", isOffline = isOffline))
                logAction(trimmed, "EMERGENCY_BLOCK", "DENIED", blocked)
                return@launch
            }

            isProcessingFlow.value = true
            clearPendingGates()

            when (val outcome = aiRouter.route(trimmed, cloudConsentApprovedForCall)) {
                is RouterOutcome.NativeHandled -> {
                    lastLanguageFlow.value = outcome.detectedLanguage
                    lastEmotionFlow.value = outcome.detectedEmotion
                    activeProviderBadgeFlow.value = "LAYER A · NATIVE ENGINE"
                    handleNativeResult(trimmed, outcome.result, outcome.detectedLanguage, outcome.detectedEmotion, isOffline, fromVoice)
                }

                is RouterOutcome.AiReply -> {
                    lastLanguageFlow.value = outcome.detectedLanguage
                    lastEmotionFlow.value = outcome.detectedEmotion
                    lastQualityFlow.value = outcome.qualityScore
                    activeProviderBadgeFlow.value = "${outcome.providerName.uppercase()} · ${outcome.modelName}"
                    val displayText = buildString {
                        outcome.fallbackNote?.let { appendLine("[$it]"); appendLine() }
                        append(outcome.text)
                    }
                    latestReplyFlow.value = displayText
                    pendingWorkflowFlow.value = outcome.pendingWorkflowConfirmation
                    quickWebSearchFlow.value = outcome.offerQuickWebSearch
                    if (outcome.pendingWorkflowConfirmation == null) pendingActionProposalFlow.value = outcome.proposedCommand

                    messageDao.insert(MessageEntity(
                        profileId = profileId, isFromUser = false, content = displayText,
                        executionLayer = outcome.layer.name, providerName = "${outcome.providerName} (${outcome.modelName})",
                        isOffline = outcome.isOffline, qualityScore = outcome.qualityScore, detectedEmotion = outcome.detectedEmotion.label
                    ))
                    logAction(trimmed, "${outcome.layer.name}_RESPONSE", if (outcome.pendingWorkflowConfirmation != null) "NEEDS_CONFIRMATION" else "SUCCESS", "${outcome.providerName} · Q=${outcome.qualityScore} · ${outcome.detectedEmotion.label}")

                    if (currentSettings.ttsAutoSpeak && outcome.pendingWorkflowConfirmation == null) {
                        speakWithContinuousLoop(outcome.text, outcome.detectedLanguage, fromVoice)
                    }
                }

                is RouterOutcome.NeedsCloudConsent -> {
                    lastLanguageFlow.value = outcome.detectedLanguage
                    pendingCloudConsentFlow.value = outcome
                    latestReplyFlow.value = "Consent required before contacting ${outcome.providerName} (${outcome.modelName})."
                    logAction(trimmed, "CLOUD_CONSENT_GATE", "NEEDS_CONFIRMATION", outcome.providerName)
                }
            }

            isProcessingFlow.value = false
            refreshDeviceState()
        }
    }

    private fun speakWithContinuousLoop(text: String, lang: JarvisLanguage, fromVoice: Boolean) {
        val shouldContinue = fromVoice && uiState.value.settings.continuousConversation
        voiceManager.speak(text, lang) {
            if (shouldContinue && !uiState.value.settings.emergencyDisableActive) toggleVoiceListening()
        }
    }

    private fun clearPendingGates() {
        pendingPermissionFlow.value = null
        pendingCloudConsentFlow.value = null
        pendingActionProposalFlow.value = null
        pendingWorkflowFlow.value = null
        quickWebSearchFlow.value = null
        pendingSensitiveActionFlow.value = null
    }

    private suspend fun handleNativeResult(commandInput: String, result: CommandResult, language: JarvisLanguage, emotion: DetectedEmotion, isOffline: Boolean, fromVoice: Boolean) {
        val s = uiState.value.settings
        val profileId = s.activeProfileId
        when (result) {
            is CommandResult.Success -> {
                latestReplyFlow.value = result.message
                messageDao.insert(MessageEntity(profileId = profileId, isFromUser = false, content = result.message, executionLayer = result.layer.name, providerName = "Native Command Engine", isOffline = isOffline, qualityScore = 95, detectedEmotion = emotion.label))
                logAction(commandInput, result.actionType, "SUCCESS", result.message)
                if (s.ttsAutoSpeak) speakWithContinuousLoop(result.message, language, fromVoice)
            }
            is CommandResult.PermissionRequired -> {
                latestReplyFlow.value = result.message
                pendingPermissionFlow.value = result.permissionId
                messageDao.insert(MessageEntity(profileId = profileId, isFromUser = false, content = result.message, executionLayer = ExecutionLayer.SYSTEM.name, providerName = "Permission Guard", isOffline = isOffline))
                logAction(commandInput, result.actionType, "NEEDS_PERMISSION", result.message)
            }
            is CommandResult.ConfirmationRequired -> {
                latestReplyFlow.value = result.message
                pendingSensitiveActionFlow.value = result.proposedAction
                messageDao.insert(MessageEntity(profileId = profileId, isFromUser = false, content = result.message, executionLayer = ExecutionLayer.SYSTEM.name, providerName = "Safety Guard", isOffline = isOffline))
                logAction(commandInput, result.actionType, "NEEDS_CONFIRMATION", result.proposedAction)
            }
            is CommandResult.Failure -> {
                latestReplyFlow.value = result.message
                messageDao.insert(MessageEntity(profileId = profileId, isFromUser = false, content = result.message, executionLayer = ExecutionLayer.NATIVE.name, providerName = "Native Command Engine", isOffline = isOffline))
                logAction(commandInput, result.actionType, "FAILED", result.message)
                if (s.ttsAutoSpeak) voiceManager.speak(result.message, language)
            }
            is CommandResult.HandOffToAi -> Unit
        }
    }

    // ==================== v5.0 TOOLS HUB ACTIONS ====================

    fun analyzeCameraBitmap(bitmap: Bitmap) = viewModelScope.launch {
        isProcessingFlow.value = true
        val res = visionEngine.analyzeBitmapOffline(bitmap, "Camera Capture", uiState.value.settings.faceRecognitionConsent)
        visionResultFlow.value = res
        logAction("Camera Vision Scan", "VISION_SCAN", "SUCCESS", "${res.objectLabels.size} objects, ${res.ocrText.length} OCR chars")
        isProcessingFlow.value = false
    }

    fun analyzeImageUri(uri: Uri) = viewModelScope.launch {
        isProcessingFlow.value = true
        val bmp = visionEngine.decodeUriToBitmap(uri)
        if (bmp == null) {
            latestReplyFlow.value = "Could not decode selected image."
        } else {
            val res = visionEngine.analyzeBitmapOffline(bmp, "Gallery / Screenshot", uiState.value.settings.faceRecognitionConsent)
            visionResultFlow.value = res
            logAction("Image / Screenshot Analysis", "VISION_SCAN", "SUCCESS", "${res.objectLabels.size} objects, ${res.ocrText.length} OCR chars")
        }
        isProcessingFlow.value = false
    }

    fun askVisualQuestion(question: String) {
        val current = visionResultFlow.value ?: return
        val bmp = current.bitmapPreview ?: return
        viewModelScope.launch {
            isProcessingFlow.value = true
            visionResultFlow.value = current.copy(vqaAnswer = visionEngine.answerVisualQuestion(bmp, question, current))
            isProcessingFlow.value = false
        }
    }

    fun exportScannedOcrToPdf() {
        val ocr = visionResultFlow.value?.ocrText?.trim().orEmpty()
        if (ocr.isNotBlank()) generatePdfDocument("Scanned Document", ocr)
    }

    fun runDeepResearch(topic: String) {
        if (topic.isBlank()) return
        viewModelScope.launch { isProcessingFlow.value = true; researchOutputFlow.value = researchEngine.deepResearch(topic); isProcessingFlow.value = false }
    }
    fun runWebsiteAnalysis(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch { isProcessingFlow.value = true; researchOutputFlow.value = researchEngine.analyzeWebsite(url); isProcessingFlow.value = false }
    }
    fun runFactVerification(claim: String) {
        if (claim.isBlank()) return
        viewModelScope.launch { isProcessingFlow.value = true; researchOutputFlow.value = researchEngine.verifyInformation(claim); isProcessingFlow.value = false }
    }
    fun loadLiveNews(topic: String = "technology") = viewModelScope.launch {
        isProcessingFlow.value = true; newsHeadlinesFlow.value = researchEngine.fetchLiveNews(topic); isProcessingFlow.value = false
    }

    fun generatePdfDocument(title: String, body: String) {
        if (title.isBlank() || body.isBlank()) return
        viewModelScope.launch {
            documentGenerator.generatePdf(title, body)
                .onSuccess { info ->
                    generatedFilesFlow.value = documentGenerator.listGeneratedFiles()
                    researchOutputFlow.value = "PDF created: ${info.fileName} (${info.sizeKb} KB). Tap Share below."
                    logAction(title, "PDF_GEN", "SUCCESS", info.fileName)
                }
                .onFailure { researchOutputFlow.value = "PDF generation failed: ${it.localizedMessage}" }
        }
    }

    fun generateMarkdownDoc(title: String, body: String) {
        if (title.isBlank() || body.isBlank()) return
        viewModelScope.launch {
            documentGenerator.generateMarkdownDocument(title, body)
                .onSuccess { info ->
                    generatedFilesFlow.value = documentGenerator.listGeneratedFiles()
                    researchOutputFlow.value = "Markdown saved: ${info.fileName} (${info.sizeKb} KB)."
                }
                .onFailure { researchOutputFlow.value = "Document save failed: ${it.localizedMessage}" }
        }
    }

    fun shareGeneratedFile(file: GeneratedFileInfo) { documentGenerator.shareGeneratedFile(file) }

    fun saveGitHubCredentials(username: String, token: String) = viewModelScope.launch {
        preferences.updateGitHubConfig(username, token)
        devOutputFlow.value = "Saved GitHub config (token encrypted via Keystore)."
    }

    fun loadGitHubRepos(usernameOverride: String = "") = viewModelScope.launch {
        isProcessingFlow.value = true
        devEngine.fetchGitHubRepos(usernameOverride)
            .onSuccess { repos -> githubReposFlow.value = repos; devOutputFlow.value = "Loaded ${repos.size} repository(s)." }
            .onFailure { devOutputFlow.value = it.localizedMessage ?: "GitHub lookup failed." }
        isProcessingFlow.value = false
    }

    fun inspectRepoActions(repoFullName: String) = viewModelScope.launch {
        isProcessingFlow.value = true; devOutputFlow.value = devEngine.checkGitHubActionsStatus(repoFullName); isProcessingFlow.value = false
    }

    fun runApiTest(method: String, url: String, headers: String, body: String) = viewModelScope.launch {
        isProcessingFlow.value = true; apiTestResponseFlow.value = devEngine.executeApiRequest(method, url, headers, body); isProcessingFlow.value = false
    }

    fun runStaticCodeReview(code: String) { devOutputFlow.value = StaticCodeReviewer.reviewCode(code) }
    fun showTerminalHelp(topic: String) { devOutputFlow.value = StaticCodeReviewer.terminalCheatSheet(topic) }

    fun planGoalTasks(goal: String) {
        if (goal.isNotBlank()) viewModelScope.launch { taskEngine.planMultiStepGoal(goal, uiState.value.settings.activeProfileId) }
    }
    fun addQuickReminder(title: String, delayMinutes: Long, priority: String) {
        if (title.isNotBlank()) viewModelScope.launch { taskEngine.scheduleReminder(title, delayMinutes, priority, uiState.value.settings.activeProfileId) }
    }
    fun runTaskWithRecovery(task: TaskEntity) = viewModelScope.launch {
        latestReplyFlow.value = taskEngine.executeWithRecovery(task) { cmd ->
            when (val res = nativeCommandEngine.execute(cmd)) {
                is CommandResult.Success -> true to res.message
                is CommandResult.Failure -> false to res.message
                is CommandResult.PermissionRequired -> false to res.message
                is CommandResult.ConfirmationRequired -> false to res.message
                is CommandResult.HandOffToAi -> true to "Completed manual step"
            }
        }
    }
    fun deleteTask(task: TaskEntity) = viewModelScope.launch { taskDao.delete(task) }

    fun addSmartDevice(name: String, room: String, type: String, protocol: String, onUrlOrEntity: String, offUrl: String) {
        if (name.isBlank() || onUrlOrEntity.isBlank()) return
        viewModelScope.launch {
            smartDeviceDao.upsert(SmartDeviceEntity(name = name.trim(), room = room.trim().ifBlank { "Home" }, deviceType = type, protocol = protocol, entityOrOnUrl = onUrlOrEntity.trim(), offUrl = offUrl.trim()))
        }
    }
    fun toggleSmartDevice(device: SmartDeviceEntity, turnOn: Boolean) = viewModelScope.launch { latestReplyFlow.value = smartHomeManager.toggleDevice(device, turnOn) }
    fun deleteSmartDevice(device: SmartDeviceEntity) = viewModelScope.launch { smartDeviceDao.delete(device) }
    fun saveSmartHomeHubConfig(baseUrl: String, token: String) = viewModelScope.launch {
        preferences.updateSmartHomeConfig(baseUrl, token)
        latestReplyFlow.value = "Saved Home Assistant config (token encrypted in Keystore)."
    }

    fun runInternetSpeedTest() = viewModelScope.launch {
        speedTestFlow.value = SpeedTestResult(status = "Measuring ping & throughput...")
        speedTestFlow.value = telemetryProvider.runSpeedTest()
    }

    fun openQuickSms(recipient: String, body: String) { commsHelper.openSmsComposer(recipient, body) }
    fun openQuickEmail(to: String, subject: String) { commsHelper.openEmailComposer(to, subject, "") }
    fun openQuickDialer(phone: String) { commsHelper.openDialer(phone) }
    fun openQuickCalendar(title: String) { commsHelper.openCalendarEventCreator(title) }
    fun readClipboardToConsole() { submitCommand("read clipboard") }

    fun switchUserProfile(profileId: String) = viewModelScope.launch {
        preferences.updateActiveProfile(profileId)
        latestReplyFlow.value = "Switched active user profile to \"$profileId\"."
    }
    fun createUserProfile(name: String, role: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { "profile_${System.currentTimeMillis()}" }
            userProfileDao.upsert(UserProfileEntity(id, name.trim(), role.trim().ifBlank { "Custom" }))
            preferences.updateActiveProfile(id)
        }
    }

    suspend fun exportFullBackupJson(): String = cloudSyncManager.exportFullBackupJson()
    fun importFullBackupJson(json: String) = viewModelScope.launch {
        cloudSyncManager.importBackupJson(json)
            .onSuccess { syncStatusFlow.value = it }
            .onFailure { syncStatusFlow.value = "Import error: ${it.localizedMessage}" }
    }
    fun pushCloudSync() = viewModelScope.launch { syncStatusFlow.value = "Syncing to private GitHub Gist..."; syncStatusFlow.value = cloudSyncManager.pushCloudSyncToGitHubGist() }
    fun pullCloudSync() = viewModelScope.launch { syncStatusFlow.value = "Pulling from GitHub Gist..."; syncStatusFlow.value = cloudSyncManager.pullCloudSyncFromGitHubGist() }
    fun checkForAppUpdates() = viewModelScope.launch { updateCheckFlow.value = "Checking GitHub Releases..."; updateCheckFlow.value = cloudSyncManager.checkForUpdates() }

    // ==================== SECURITY, WORKFLOWS, SKILLS & SETTINGS ====================

    fun runWithBiometricProtection(activity: FragmentActivity?, title: String, subtitle: String, onAuthorized: () -> Unit) {
        if (!uiState.value.settings.biometricLockEnabled) { onAuthorized(); return }
        biometricGuard.authenticate(
            activity = activity, title = title, subtitle = subtitle,
            onSuccess = { viewModelScope.launch { logAction(title, "BIOMETRIC_AUTH", "SUCCESS", subtitle) }; onAuthorized() },
            onDenied = { reason -> latestReplyFlow.value = reason; viewModelScope.launch { logAction(title, "BIOMETRIC_AUTH", "DENIED", reason) } }
        )
    }

    fun confirmSensitiveAction(activity: FragmentActivity?, approve: Boolean) {
        val action = pendingSensitiveActionFlow.value ?: return
        if (!approve) { pendingSensitiveActionFlow.value = null; latestReplyFlow.value = "Sensitive action \"$action\" cancelled."; return }
        runWithBiometricProtection(activity, "Authorize Sensitive Action", "Confirm: $action") {
            pendingSensitiveActionFlow.value = null
            val lower = action.lowercase()
            when {
                lower.startsWith("call ") || lower.startsWith("dial ") -> {
                    val target = action.substringAfter(" ").trim()
                    commsHelper.openDialer(target)
                    latestReplyFlow.value = "Opened Android Dialer for \"$target\"."
                }
                lower.contains("sms") || lower.contains("message") -> {
                    commsHelper.openSmsComposer("", action)
                    latestReplyFlow.value = "Opened Android Messages composer."
                }
                else -> submitCommand("share $action", recordUserTurn = false)
            }
        }
    }

    fun executeQuickWebSearch() {
        val query = quickWebSearchFlow.value ?: return
        quickWebSearchFlow.value = null
        submitCommand("search google for $query", recordUserTurn = false)
    }

    fun testCloudConnection() = viewModelScope.launch {
        cloudTestStatusFlow.value = "Testing connection..."
        val result = when (uiState.value.settings.cloudProviderType) {
            CloudProviderType.GEMINI -> geminiCloudProvider.testConnection()
            CloudProviderType.OPENAI_COMPATIBLE -> openAiCompatibleProvider.testConnection()
        }
        cloudTestStatusFlow.value = result
        logAction("Test Cloud API", "CLOUD_TEST", if (result.startsWith("Success")) "SUCCESS" else "FAILED", result)
    }

    fun wipeEncryptedVault(activity: FragmentActivity?) {
        runWithBiometricProtection(activity, "Wipe Keystore Credentials", "Verify identity to erase encrypted API keys.") {
            viewModelScope.launch {
                preferences.clearEncryptedCredentials()
                cloudTestStatusFlow.value = "All encrypted credentials wiped from Android Keystore vault."
                logAction("Wipe Keystore Vault", "SECURITY_WIPE", "SUCCESS", "Credentials deleted")
            }
        }
    }

    fun clearActionLogsProtected(activity: FragmentActivity?) {
        runWithBiometricProtection(activity, "Clear Security Audit Logs", "Verify identity to erase activity logs.") {
            viewModelScope.launch { actionLogDao.clearAll() }
        }
    }

    fun setEmergencyDisableProtected(activity: FragmentActivity?, active: Boolean) {
        if (active) setEmergencyDisable(true)
        else runWithBiometricProtection(activity, "Resume JARVIS Core", "Verify identity to disable Emergency Lockdown.") { setEmergencyDisable(false) }
    }

    fun exportAuditLogsText(): String {
        val logs = uiState.value.actionLogs
        if (logs.isEmpty()) return "No audit logs recorded."
        return logs.joinToString("\n") { "[${it.status}] ${it.actionType} | ${it.commandInput} -> ${it.detail}" }
    }

    fun confirmWorkflowStep(approve: Boolean) {
        val pending = pendingWorkflowFlow.value ?: return
        pendingWorkflowFlow.value = null
        viewModelScope.launch {
            isProcessingFlow.value = true
            val isOffline = !telemetryProvider.snapshot().isOnline
            when (val res = workflowEngine.resumeAfterConfirmation(pending, approve) { aiRouter.executeAtomicStep(it) }) {
                is WorkflowRunOutcome.Completed -> {
                    latestReplyFlow.value = res.summary
                    messageDao.insert(MessageEntity(profileId = uiState.value.settings.activeProfileId, isFromUser = false, content = res.summary, executionLayer = ExecutionLayer.NATIVE.name, providerName = "Automation Studio (${res.workflowName})", isOffline = isOffline))
                }
                is WorkflowRunOutcome.NeedsStepConfirmation -> {
                    pendingWorkflowFlow.value = res.pending
                    latestReplyFlow.value = "Workflow \"${res.pending.workflowName}\" paused before step: \"${res.stepToConfirm.actionCommand}\"."
                }
                is WorkflowRunOutcome.ConditionNotMet -> latestReplyFlow.value = res.reason
            }
            isProcessingFlow.value = false
            refreshDeviceState()
        }
    }

    fun saveWorkflow(id: Long, name: String, triggerPhrase: String, triggerMode: String, conditionCode: String, steps: List<WorkflowStep>) {
        if (name.isBlank() || triggerPhrase.isBlank() || steps.isEmpty()) return
        viewModelScope.launch {
            workflowDao.upsert(WorkflowEntity(id, name.trim(), triggerPhrase.trim(), triggerMode, conditionCode, WorkflowCodec.encodeSteps(steps), true, System.currentTimeMillis()))
            studioBannerFlow.value = "Saved workflow \"${name.trim()}\"."
        }
    }
    fun toggleWorkflowEnabled(workflow: WorkflowEntity, enabled: Boolean) = viewModelScope.launch { workflowDao.upsert(workflow.copy(enabled = enabled, updatedAt = System.currentTimeMillis())) }
    fun deleteWorkflow(workflow: WorkflowEntity) = viewModelScope.launch { workflowDao.delete(workflow); studioBannerFlow.value = "Deleted workflow \"${workflow.name}\"." }
    fun exportWorkflowsJson(): String = WorkflowCodec.exportWorkflowsJson(uiState.value.workflows)
    fun importWorkflowsJson(json: String) = viewModelScope.launch {
        WorkflowCodec.importWorkflowsJson(json)
            .onSuccess { list -> list.forEach { workflowDao.upsert(it) }; studioBannerFlow.value = "Imported ${list.size} workflow(s)." }
            .onFailure { studioBannerFlow.value = "Import failed: ${it.localizedMessage}" }
    }

    fun installOrSaveSkill(skill: SkillEntity) = viewModelScope.launch { skillDao.upsert(skill.copy(installedAt = System.currentTimeMillis())); studioBannerFlow.value = "Installed \"${skill.name}\"." }
    fun toggleSkillEnabled(skill: SkillEntity, enabled: Boolean) = viewModelScope.launch { skillDao.upsert(skill.copy(enabled = enabled)) }
    fun deleteSkill(skill: SkillEntity) = viewModelScope.launch { skillDao.delete(skill); studioBannerFlow.value = "Uninstalled \"${skill.name}\"." }
    fun exportSkillsJson(): String = SkillSandboxValidator.exportToJson(uiState.value.installedSkills)
    fun importSkillsJson(json: String) = viewModelScope.launch {
        SkillSandboxValidator.importFromJson(json)
            .onSuccess { list -> skillDao.upsertAll(list); studioBannerFlow.value = "Imported ${list.size} skill(s)." }
            .onFailure { studioBannerFlow.value = "Import failed: ${it.localizedMessage}" }
    }
    fun clearStudioBanner() { studioBannerFlow.value = null }

    fun applyAssistantMode(mode: AssistantMode) = viewModelScope.launch {
        val summary = contextModeManager.applyMode(mode)
        latestReplyFlow.value = summary
        logAction("Mode -> ${mode.displayName}", "CONTEXT_MODE", "SUCCESS", summary)
        refreshDeviceState()
    }
    fun setPersonality(personality: AssistantPersonality) = viewModelScope.launch { preferences.updatePersonality(personality); latestReplyFlow.value = "Personality switched to ${personality.displayName}." }
    fun saveBriefingConfig(city: String, scheduled: Boolean) = viewModelScope.launch {
        preferences.updateBriefingConfig(city, scheduled)
        dailyBriefingEngine.scheduleDailyReminder(scheduled)
        latestReplyFlow.value = "Daily Briefing updated."
    }

    fun toggleFloatingOverlay(enable: Boolean) {
        if (enable) {
            if (uiState.value.settings.emergencyDisableActive) { latestReplyFlow.value = "Emergency Lockdown is active."; return }
            if (!permissionManager.canDrawOverlays()) { pendingPermissionFlow.value = "OVERLAY"; latestReplyFlow.value = "Grant Overlay permission first."; return }
            JarvisOverlayService.start(appContext, uiState.value.settings.activeAccentHex)
            latestReplyFlow.value = "Floating JARVIS orb launched."
        } else {
            JarvisOverlayService.stop(appContext)
            latestReplyFlow.value = "Floating JARVIS orb closed."
        }
    }

    fun analyzeDocument(uri: Uri) = viewModelScope.launch {
        isProcessingFlow.value = true
        documentAnalyzer.analyze(uri)
            .onSuccess { doc -> analyzedDocumentFlow.value = doc; latestReplyFlow.value = doc.offlineSummary }
            .onFailure { latestReplyFlow.value = it.localizedMessage ?: "Failed to read file." }
        isProcessingFlow.value = false
    }
    fun askAiAboutDocument(promptPrefix: String = "Summarize key points from this document:") {
        val doc = analyzedDocumentFlow.value ?: return
        val excerpt = doc.extractedText.take(3500)
        if (excerpt.isBlank()) { latestReplyFlow.value = "No readable text extracted from ${doc.fileName}."; return }
        submitCommand("$promptPrefix\n\n[File: ${doc.fileName}]\n$excerpt")
    }
    fun clearAnalyzedDocument() { analyzedDocumentFlow.value = null }

    fun askAiAboutCapturedScreen() {
        val snap = ScreenContextStore.snapshot.value
        if (snap.extractedText.isBlank()) { submitCommand("analyze screen"); return }
        submitCommand("Summarize and help with this screen content from ${snap.packageName.substringAfterLast('.')}:\n\n${snap.extractedText.take(2400)}")
    }
    fun clearScreenSnapshot() { ScreenContextStore.clear() }
    fun clearNotificationsBuffer() { NotificationStore.clear() }

    fun approveCloudConsent(rememberApproval: Boolean) {
        val pending = pendingCloudConsentFlow.value ?: return
        pendingCloudConsentFlow.value = null
        viewModelScope.launch {
            if (rememberApproval) preferences.updateRequireCloudConsent(false)
            submitCommand(pending.originalPrompt, cloudConsentApprovedForCall = true, recordUserTurn = false)
        }
    }
    fun dismissCloudConsent() { pendingCloudConsentFlow.value = null; latestReplyFlow.value = "Cloud request cancelled." }

    fun approveActionProposal() {
        val proposed = pendingActionProposalFlow.value ?: return
        pendingActionProposalFlow.value = null
        viewModelScope.launch {
            val isOffline = !telemetryProvider.snapshot().isOnline
            val result = nativeCommandEngine.execute(proposed)
            if (result is CommandResult.HandOffToAi) latestReplyFlow.value = "Proposed command \"$proposed\" was blocked."
            else handleNativeResult(proposed, result, lastLanguageFlow.value, lastEmotionFlow.value, isOffline, false)
        }
    }
    fun dismissActionProposal() { pendingActionProposalFlow.value = null }

    fun toggleVoiceListening() {
        if (uiState.value.settings.emergencyDisableActive) { latestReplyFlow.value = "Emergency Lockdown is active."; return }
        if (voiceManager.voiceState.value.isListening) { voiceManager.stopListening(); return }
        if (!permissionManager.hasRecordAudioPermission()) { pendingPermissionFlow.value = "RECORD_AUDIO"; latestReplyFlow.value = "Microphone permission required."; return }
        voiceManager.startListening(JarvisLanguage.fromCode(uiState.value.settings.languageCode)) { submitCommand(it, fromVoice = true) }
    }
    fun speakMessage(text: String) { voiceManager.speak(text, lastLanguageFlow.value) }
    fun stopSpeaking() { voiceManager.stopSpeaking() }

    fun toggleWakeWordService(enable: Boolean) {
        if (enable) {
            if (uiState.value.settings.emergencyDisableActive) return
            if (!permissionManager.hasRecordAudioPermission()) { pendingPermissionFlow.value = "RECORD_AUDIO"; return }
            val s = uiState.value.settings
            JarvisVoiceService.start(appContext, JarvisLanguage.fromCode(s.languageCode).bcp47Tag, s.customWakeWord)
            latestReplyFlow.value = "Wake-Word active (\"${s.customWakeWord}\")."
        } else {
            JarvisVoiceService.stop(appContext)
            latestReplyFlow.value = "Wake-Word stopped."
        }
    }

    fun importLocalModel(uri: Uri) = viewModelScope.launch { localModelManager.importFromUri(uri); installedModelsFlow.value = localModelManager.listInstalledModels() }
    fun downloadLocalModel(directUrl: String, fileName: String? = null) = viewModelScope.launch { localModelManager.downloadFromUrl(directUrl, fileName); installedModelsFlow.value = localModelManager.listInstalledModels() }
    fun selectLocalModel(model: InstalledLocalModel) = viewModelScope.launch { localModelManager.selectModel(model) }
    fun deleteLocalModel(model: InstalledLocalModel) = viewModelScope.launch { localLlmProvider.unloadModel(); localModelManager.deleteModel(model); installedModelsFlow.value = localModelManager.listInstalledModels() }
    fun unloadLocalModelFromRam() = viewModelScope.launch { localLlmProvider.unloadModel(); latestReplyFlow.value = "Unloaded local LiteRT model from RAM."; refreshDeviceState() }

    fun openPermissionById(permissionId: String) {
        when (permissionId) {
            "WRITE_SETTINGS" -> permissionManager.openWriteSettingsScreen()
            "OVERLAY" -> permissionManager.openOverlaySettingsScreen()
            "NOTIFICATION_LISTENER" -> permissionManager.openNotificationListenerSettings()
            "ACCESSIBILITY" -> permissionManager.openAccessibilitySettings()
            else -> permissionManager.openAppDetailsSettings()
        }
    }

    fun clearConversation() = viewModelScope.launch { messageDao.clearSession(profileId = uiState.value.settings.activeProfileId); latestReplyFlow.value = "Conversation history cleared." }
    fun updateMemorySearch(query: String) { memoryQueryFlow.value = query }

    fun saveMemory(id: Long = 0, key: String, value: String, category: String) {
        if (key.isBlank() || value.isBlank()) return
        viewModelScope.launch {
            val s = uiState.value.settings
            val encrypt = s.encryptNewMemories && secureVault.isKeystoreReady()
            memoryDao.upsert(MemoryEntity(
                id = id, profileId = s.activeProfileId, key = key.trim(),
                value = if (encrypt) secureVault.encryptString(value.trim()) else value.trim(),
                category = category.trim().ifEmpty { "General" }, isEncrypted = encrypt, updatedAt = System.currentTimeMillis()
            ))
        }
    }
    fun deleteMemory(memory: MemoryEntity) = viewModelScope.launch { memoryDao.delete(memory) }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferences.updateTheme(mode) }
    fun setAccentPreset(preset: AccentPreset) = viewModelScope.launch { preferences.updateAccent(preset) }
    fun setCustomAccentHex(hex: String) = viewModelScope.launch { preferences.updateCustomAccentHex(hex) }
    fun setAnimationQuality(quality: AnimationQuality) = viewModelScope.launch { preferences.updateAnimationQuality(quality) }
    fun setPreferredAiMode(mode: PreferredAiMode) = viewModelScope.launch { preferences.updatePreferredAiMode(mode) }
    fun setCloudEnabled(enabled: Boolean) = viewModelScope.launch {
        val s = uiState.value.settings
        val label = if (s.cloudProviderType == CloudProviderType.GEMINI) "Gemini Free-Tier" else s.customProviderName
        preferences.updateCloudConfig(label, s.selectedCloudModel, enabled)
    }
    fun setCloudProviderType(type: CloudProviderType) = viewModelScope.launch { preferences.updateCloudProviderType(type) }
    fun saveGeminiCredentials(apiKey: String, model: String) = viewModelScope.launch { preferences.updateGeminiCredentials(apiKey, model); cloudTestStatusFlow.value = "Gemini key encrypted in Android Keystore & Cloud AI enabled." }
    fun saveCustomProvider(name: String, baseUrl: String, apiKey: String, modelId: String, isFreeTier: Boolean) = viewModelScope.launch { preferences.updateCustomProvider(name, baseUrl, apiKey, modelId, isFreeTier); cloudTestStatusFlow.value = "Custom provider encrypted in Android Keystore." }
    fun setRequireCloudConsent(require: Boolean) = viewModelScope.launch { preferences.updateRequireCloudConsent(require) }
    fun setLanguageCode(code: String) = viewModelScope.launch { preferences.updateLanguageCode(code) }
    fun setTtsAutoSpeak(enabled: Boolean) = viewModelScope.launch { preferences.updateTtsAutoSpeak(enabled) }
    fun setTrustedAutonomy(enabled: Boolean) = viewModelScope.launch { preferences.updateTrustedAutonomy(enabled) }
    fun setBiometricLock(enabled: Boolean) = viewModelScope.launch { preferences.updateBiometricLock(enabled) }
    fun setCustomWakeWord(phrase: String) = viewModelScope.launch { preferences.updateCustomWakeWord(phrase) }
    fun setContinuousConversation(enabled: Boolean) = viewModelScope.launch { preferences.updateContinuousConversation(enabled) }
    fun saveVoiceAuth(enabled: Boolean, passphrase: String) = viewModelScope.launch { preferences.updateVoiceAuth(enabled, passphrase) }
    fun setMultiAgentEnabled(enabled: Boolean) = viewModelScope.launch { preferences.updateMultiAgent(enabled) }
    fun setEmotionalIntelligence(enabled: Boolean) = viewModelScope.launch { preferences.updateEmotionalIntelligence(enabled) }
    fun setEncryptNewMemories(enabled: Boolean) = viewModelScope.launch { preferences.updateEncryptNewMemories(enabled) }
    fun setFaceRecognitionConsent(enabled: Boolean) = viewModelScope.launch { preferences.updateFaceConsent(enabled) }
    fun setPersistentNotification(enabled: Boolean) = viewModelScope.launch { preferences.updatePersistentNotification(enabled); persistentNotification.setVisible(enabled) }

    fun setEmergencyDisable(active: Boolean) = viewModelScope.launch {
        preferences.setEmergencyDisable(active)
        if (active) {
            clearPendingGates()
            voiceManager.stopListening()
            voiceManager.stopSpeaking()
            JarvisVoiceService.stop(appContext)
            JarvisOverlayService.stop(appContext)
            persistentNotification.setVisible(false)
        }
    }

    private data class DataBundle(val settings: JarvisSettings, val messages: List<MessageEntity>, val memories: List<MemoryEntity>, val logs: List<ActionLogEntity>, val profiles: List<UserProfileEntity>)
    private data class StatusBundle(val telemetry: DeviceTelemetry, val permissions: List<PermissionStatusItem>, val isProcessing: Boolean, val latestReply: String, val pendingPermissionId: String?)
    private data class VoiceAndModelBundle(val voiceState: VoiceUiState, val installedModels: List<InstalledLocalModel>, val transferState: ModelTransferState, val detectedLanguage: JarvisLanguage)
    private data class AiGateBundle(val consent: RouterOutcome.NeedsCloudConsent?, val proposal: String?, val providerBadge: String, val pendingWorkflow: PendingWorkflowContinuation?, val studioBanner: String?)
    private data class Phase3StorageBundle(val workflows: List<WorkflowEntity>, val skills: List<SkillEntity>, val notifications: List<SmartNotificationItem>, val screenSnapshot: ScreenContextSnapshot, val overlayRunning: Boolean)
    private data class Phase4Bundle(val document: AnalyzedDocument?, val biometricCapability: BiometricCapability, val cloudTestStatus: String?, val quickWebSearchQuery: String?, val pendingSensitiveAction: String?)
    private data class ToolsPartA(val vision: VisionAnalysisResult?, val research: String, val news: List<NewsHeadline>, val files: List<GeneratedFileInfo>, val apiResp: ApiTestResponse?)
    private data class ToolsPartB(val repos: List<GitHubRepoSummary>, val devOut: String, val tasks: List<TaskEntity>, val devices: List<SmartDeviceEntity>, val bt: List<ExternalDeviceInfo>)
    private data class ToolsPartC(val speed: SpeedTestResult, val sync: String?, val update: String?, val emotion: DetectedEmotion, val quality: Int)
    private data class ToolsAndMeta(val tools: ToolsHubState, val emotion: DetectedEmotion, val qualityScore: Int, val memoryQuery: String)
}

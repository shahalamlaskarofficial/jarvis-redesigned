package com.jarvis.redesigned.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.jarvis.redesigned.core.engine.CommandResult
import com.jarvis.redesigned.core.engine.ExecutionLayer
import com.jarvis.redesigned.core.engine.NativeCommandEngine
import com.jarvis.redesigned.core.files.AnalyzedDocument
import com.jarvis.redesigned.core.files.DocumentAnalyzer
import com.jarvis.redesigned.core.language.JarvisLanguage
import com.jarvis.redesigned.core.modes.ContextModeManager
import com.jarvis.redesigned.core.notifications.NotificationStore
import com.jarvis.redesigned.core.notifications.SmartNotificationItem
import com.jarvis.redesigned.core.overlay.JarvisOverlayService
import com.jarvis.redesigned.core.overlay.OverlayStateStore
import com.jarvis.redesigned.core.permissions.PermissionManager
import com.jarvis.redesigned.core.permissions.PermissionStatusItem
import com.jarvis.redesigned.core.screen.ScreenContextSnapshot
import com.jarvis.redesigned.core.screen.ScreenContextStore
import com.jarvis.redesigned.core.security.BiometricCapability
import com.jarvis.redesigned.core.security.BiometricGuard
import com.jarvis.redesigned.core.skills.SkillRegistry
import com.jarvis.redesigned.core.skills.SkillSandboxValidator
import com.jarvis.redesigned.core.telemetry.DeviceTelemetry
import com.jarvis.redesigned.core.telemetry.DeviceTelemetryProvider
import com.jarvis.redesigned.core.voice.JarvisVoiceService
import com.jarvis.redesigned.core.voice.VoiceCommandBus
import com.jarvis.redesigned.core.voice.VoiceManager
import com.jarvis.redesigned.core.voice.VoiceUiState
import com.jarvis.redesigned.data.local.dao.ActionLogDao
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.dao.MessageDao
import com.jarvis.redesigned.data.local.dao.SkillDao
import com.jarvis.redesigned.data.local.dao.WorkflowDao
import com.jarvis.redesigned.data.local.entity.ActionLogEntity
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.data.local.entity.MessageEntity
import com.jarvis.redesigned.data.local.entity.SkillEntity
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class JarvisUiState(
    val settings: JarvisSettings = JarvisSettings(),
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val permissions: List<PermissionStatusItem> = emptyList(),
    val messages: List<MessageEntity> = emptyList(),
    val memories: List<MemoryEntity> = emptyList(),
    val actionLogs: List<ActionLogEntity> = emptyList(),
    val memorySearchQuery: String = "",
    val isProcessing: Boolean = false,
    val latestReply: String = "JARVIS v4.0 ready. Try math (18% of 2450), unit conversion (5 km to miles), device commands, or connect a free Gemini key in Settings.",
    val pendingPermissionId: String? = null,
    // Phase 2
    val voiceState: VoiceUiState = VoiceUiState(),
    val installedLocalModels: List<InstalledLocalModel> = emptyList(),
    val recommendedModels: List<ModelCatalogEntry> = emptyList(),
    val modelTransferState: ModelTransferState = ModelTransferState.Idle,
    val pendingCloudConsent: RouterOutcome.NeedsCloudConsent? = null,
    val pendingActionProposal: String? = null,
    val activeProviderBadge: String = "SMART OFFLINE ENGINE",
    val lastDetectedLanguage: JarvisLanguage = JarvisLanguage.ENGLISH,
    // Phase 3
    val workflows: List<WorkflowEntity> = emptyList(),
    val installedSkills: List<SkillEntity> = emptyList(),
    val marketplaceCatalog: List<SkillEntity> = emptyList(),
    val smartNotifications: List<SmartNotificationItem> = emptyList(),
    val screenSnapshot: ScreenContextSnapshot = ScreenContextSnapshot(),
    val overlayRunning: Boolean = false,
    val analyzedDocument: AnalyzedDocument? = null,
    val pendingWorkflowConfirmation: PendingWorkflowContinuation? = null,
    val studioStatusBanner: String? = null,
    // Phase 4 Security, Smart Fallback & Diagnostics
    val biometricCapability: BiometricCapability = BiometricCapability.UNAVAILABLE,
    val cloudTestStatus: String? = null,
    val quickWebSearchQuery: String? = null,
    val pendingSensitiveAction: String? = null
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
        get() = when {
            settings.emergencyDisableActive -> "LOCKED · EMERGENCY STOP"
            else -> activeProviderBadge
        }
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
    private val biometricGuard: BiometricGuard,
    private val permissionManager: PermissionManager,
    private val telemetryProvider: DeviceTelemetryProvider,
    private val messageDao: MessageDao,
    private val memoryDao: MemoryDao,
    private val actionLogDao: ActionLogDao,
    private val workflowDao: WorkflowDao,
    private val skillDao: SkillDao
) : ViewModel() {

    private val memoryQueryFlow = MutableStateFlow("")
    private val telemetryFlow = MutableStateFlow(telemetryProvider.snapshot())
    private val permissionsFlow = MutableStateFlow(permissionManager.getAllStatuses())
    private val isProcessingFlow = MutableStateFlow(false)
    private val latestReplyFlow = MutableStateFlow(
        "JARVIS v4.0 ready. Try math (18% of 2450), unit conversion (5 km to miles), device commands, or connect a free Gemini key in Settings."
    )
    private val pendingPermissionFlow = MutableStateFlow<String?>(null)
    private val installedModelsFlow = MutableStateFlow(localModelManager.listInstalledModels())
    private val pendingCloudConsentFlow = MutableStateFlow<RouterOutcome.NeedsCloudConsent?>(null)
    private val pendingActionProposalFlow = MutableStateFlow<String?>(null)
    private val activeProviderBadgeFlow = MutableStateFlow("SMART OFFLINE ENGINE")
    private val lastLanguageFlow = MutableStateFlow(JarvisLanguage.ENGLISH)

    private val analyzedDocumentFlow = MutableStateFlow<AnalyzedDocument?>(null)
    private val pendingWorkflowFlow = MutableStateFlow<PendingWorkflowContinuation?>(null)
    private val studioBannerFlow = MutableStateFlow<String?>(null)

    private val cloudTestStatusFlow = MutableStateFlow<String?>(null)
    private val quickWebSearchFlow = MutableStateFlow<String?>(null)
    private val pendingSensitiveActionFlow = MutableStateFlow<String?>(null)
    private val biometricCapFlow = MutableStateFlow(biometricGuard.checkCapability())

    private val filteredMemoriesFlow = memoryQueryFlow.flatMapLatest { query ->
        if (query.isBlank()) memoryDao.observeAll() else memoryDao.search(query.trim())
    }

    private val dataBundleFlow = combine(
        preferences.settingsFlow,
        messageDao.observeMessages(),
        filteredMemoriesFlow,
        actionLogDao.observeRecent(),
        memoryQueryFlow
    ) { settings, messages, memories, logs, query ->
        DataBundle(settings, messages, memories, logs, query)
    }

    private val statusBundleFlow = combine(
        telemetryFlow,
        permissionsFlow,
        isProcessingFlow,
        latestReplyFlow,
        pendingPermissionFlow
    ) { telemetry, permissions, processing, reply, permId ->
        StatusBundle(telemetry, permissions, processing, reply, permId)
    }

    private val voiceAndModelBundleFlow = combine(
        voiceManager.voiceState,
        voiceCommandBus.wakeWordServiceRunning,
        installedModelsFlow,
        localModelManager.transferState,
        lastLanguageFlow
    ) { voice, wakeRunning, installedModels, transfer, lang ->
        VoiceAndModelBundle(
            voiceState = voice.copy(wakeWordActive = wakeRunning),
            installedModels = installedModels,
            transferState = transfer,
            detectedLanguage = lang
        )
    }

    private val aiGateBundleFlow = combine(
        pendingCloudConsentFlow,
        pendingActionProposalFlow,
        activeProviderBadgeFlow,
        pendingWorkflowFlow,
        studioBannerFlow
    ) { consent, proposal, badge, pendingWf, banner ->
        AiGateBundle(consent, proposal, badge, pendingWf, banner)
    }

    private val phase3StorageBundleFlow = combine(
        workflowDao.observeAll(),
        skillDao.observeAll(),
        NotificationStore.items,
        ScreenContextStore.snapshot,
        OverlayStateStore.isRunning
    ) { workflows, skills, notifications, screenSnap, overlayRunning ->
        Phase3StorageBundle(workflows, skills, notifications, screenSnap, overlayRunning)
    }

    private val phase4BundleFlow = combine(
        analyzedDocumentFlow,
        biometricCapFlow,
        cloudTestStatusFlow,
        quickWebSearchFlow,
        pendingSensitiveActionFlow
    ) { doc, bioCap, testStatus, webQuery, sensitiveAct ->
        Phase4Bundle(doc, bioCap, testStatus, webQuery, sensitiveAct)
    }

    private val phase3And4BundleFlow = combine(
        phase3StorageBundleFlow,
        phase4BundleFlow
    ) { p3, p4 ->
        p3 to p4
    }

    val uiState: StateFlow<JarvisUiState> = combine(
        dataBundleFlow,
        statusBundleFlow,
        voiceAndModelBundleFlow,
        aiGateBundleFlow,
        phase3And4BundleFlow
    ) { data, status, vm, gate, (p3, p4) ->
        JarvisUiState(
            settings = data.settings,
            telemetry = status.telemetry,
            permissions = status.permissions,
            messages = data.messages,
            memories = data.memories,
            actionLogs = data.logs,
            memorySearchQuery = data.memoryQuery,
            isProcessing = status.isProcessing,
            latestReply = status.latestReply,
            pendingPermissionId = status.pendingPermissionId,
            voiceState = vm.voiceState,
            installedLocalModels = vm.installedModels,
            recommendedModels = localModelManager.recommendedCatalog,
            modelTransferState = vm.transferState,
            pendingCloudConsent = gate.consent,
            pendingActionProposal = gate.proposal,
            activeProviderBadge = gate.providerBadge,
            lastDetectedLanguage = vm.detectedLanguage,
            workflows = p3.workflows,
            installedSkills = p3.skills,
            marketplaceCatalog = skillRegistry.marketplaceCatalog,
            smartNotifications = p3.notifications,
            screenSnapshot = p3.screenSnapshot,
            overlayRunning = p3.overlayRunning,
            analyzedDocument = p4.document,
            pendingWorkflowConfirmation = gate.pendingWorkflow,
            studioStatusBanner = gate.studioBanner,
            biometricCapability = p4.biometricCapability,
            cloudTestStatus = p4.cloudTestStatus,
            quickWebSearchQuery = p4.quickWebSearchQuery,
            pendingSensitiveAction = p4.pendingSensitiveAction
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
            // Migrate any legacy plaintext keys into Android Keystore AES-256-GCM
            preferences.migrateLegacySecretsToKeystore()
            workflowEngine.ensureDefaultWorkflows()
            skillRegistry.ensureSeeded()
        }
        viewModelScope.launch {
            voiceCommandBus.incomingVoiceCommands.collect { spokenCommand ->
                submitCommand(spokenCommand)
            }
        }
    }

    fun refreshDeviceState() {
        val snap = telemetryProvider.snapshot()
        telemetryFlow.value = snap
        permissionsFlow.value = permissionManager.getAllStatuses()
        installedModelsFlow.value = localModelManager.listInstalledModels()
        biometricCapFlow.value = biometricGuard.checkCapability()

        // Proactively conserve battery/RAM on low battery
        if (snap.batteryPercent in 1..15) {
            viewModelScope.launch { localLlmProvider.unloadModel() }
        }
    }

    fun submitCommand(
        rawInput: String,
        cloudConsentApprovedForCall: Boolean = false,
        recordUserTurn: Boolean = true
    ) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            refreshDeviceState()
            val currentSettings = uiState.value.settings
            val isOffline = !telemetryFlow.value.isOnline

            if (recordUserTurn) {
                messageDao.insert(
                    MessageEntity(
                        isFromUser = true,
                        content = trimmed,
                        executionLayer = ExecutionLayer.NATIVE.name,
                        providerName = "User",
                        isOffline = isOffline
                    )
                )
            }

            if (currentSettings.emergencyDisableActive) {
                val blocked = "Assistant execution is halted because Emergency Disable is active. Disable it in Settings or System Monitor to resume."
                latestReplyFlow.value = blocked
                clearPendingGates()
                messageDao.insert(
                    MessageEntity(
                        isFromUser = false,
                        content = blocked,
                        executionLayer = ExecutionLayer.SYSTEM.name,
                        providerName = "Safety Guard",
                        isOffline = isOffline
                    )
                )
                actionLogDao.insert(
                    ActionLogEntity(
                        commandInput = trimmed,
                        actionType = "EMERGENCY_BLOCK",
                        status = "DENIED",
                        detail = blocked
                    )
                )
                return@launch
            }

            isProcessingFlow.value = true
            clearPendingGates()

            when (val outcome = aiRouter.route(trimmed, cloudConsentApprovedForCall)) {
                is RouterOutcome.NativeHandled -> {
                    lastLanguageFlow.value = outcome.detectedLanguage
                    activeProviderBadgeFlow.value = "LAYER A · NATIVE ENGINE"
                    handleNativeResult(trimmed, outcome.result, outcome.detectedLanguage, isOffline)
                }

                is RouterOutcome.AiReply -> {
                    lastLanguageFlow.value = outcome.detectedLanguage
                    activeProviderBadgeFlow.value = "${outcome.providerName.uppercase()} · ${outcome.modelName}"
                    val displayText = buildString {
                        outcome.fallbackNote?.let {
                            appendLine("[$it]")
                            appendLine()
                        }
                        append(outcome.text)
                    }
                    latestReplyFlow.value = displayText
                    pendingWorkflowFlow.value = outcome.pendingWorkflowConfirmation
                    quickWebSearchFlow.value = outcome.offerQuickWebSearch
                    if (outcome.pendingWorkflowConfirmation == null) {
                        pendingActionProposalFlow.value = outcome.proposedCommand
                    }

                    messageDao.insert(
                        MessageEntity(
                            isFromUser = false,
                            content = displayText,
                            executionLayer = outcome.layer.name,
                            providerName = "${outcome.providerName} (${outcome.modelName})",
                            isOffline = outcome.isOffline
                        )
                    )
                    actionLogDao.insert(
                        ActionLogEntity(
                            commandInput = trimmed,
                            actionType = "${outcome.layer.name}_RESPONSE",
                            status = if (outcome.pendingWorkflowConfirmation != null) "NEEDS_CONFIRMATION" else "SUCCESS",
                            detail = "${outcome.providerName} · ${outcome.modelName} (${outcome.detectedLanguage.code})"
                        )
                    )

                    if (currentSettings.ttsAutoSpeak && outcome.pendingWorkflowConfirmation == null) {
                        voiceManager.speak(outcome.text, outcome.detectedLanguage)
                    }
                }

                is RouterOutcome.NeedsCloudConsent -> {
                    lastLanguageFlow.value = outcome.detectedLanguage
                    pendingCloudConsentFlow.value = outcome
                    val promptMsg = "Consent required before contacting ${outcome.providerName} (${outcome.modelName}). Approve below to continue or stay offline."
                    latestReplyFlow.value = promptMsg
                    actionLogDao.insert(
                        ActionLogEntity(
                            commandInput = trimmed,
                            actionType = "CLOUD_CONSENT_GATE",
                            status = "NEEDS_CONFIRMATION",
                            detail = "${outcome.providerName} · ${outcome.modelName}"
                        )
                    )
                }
            }

            isProcessingFlow.value = false
            refreshDeviceState()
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

    private suspend fun handleNativeResult(
        commandInput: String,
        result: CommandResult,
        language: JarvisLanguage,
        isOffline: Boolean
    ) {
        val speakEnabled = uiState.value.settings.ttsAutoSpeak
        when (result) {
            is CommandResult.Success -> {
                latestReplyFlow.value = result.message
                messageDao.insert(
                    MessageEntity(
                        isFromUser = false,
                        content = result.message,
                        executionLayer = result.layer.name,
                        providerName = "Native Command Engine",
                        isOffline = isOffline
                    )
                )
                actionLogDao.insert(
                    ActionLogEntity(
                        commandInput = commandInput,
                        actionType = result.actionType,
                        status = "SUCCESS",
                        detail = result.message
                    )
                )
                if (speakEnabled) voiceManager.speak(result.message, language)
            }

            is CommandResult.PermissionRequired -> {
                latestReplyFlow.value = result.message
                pendingPermissionFlow.value = result.permissionId
                messageDao.insert(
                    MessageEntity(
                        isFromUser = false,
                        content = result.message,
                        executionLayer = ExecutionLayer.SYSTEM.name,
                        providerName = "Permission Guard",
                        isOffline = isOffline
                    )
                )
                actionLogDao.insert(
                    ActionLogEntity(
                        commandInput = commandInput,
                        actionType = result.actionType,
                        status = "NEEDS_PERMISSION",
                        detail = result.message
                    )
                )
            }

            is CommandResult.ConfirmationRequired -> {
                latestReplyFlow.value = result.message
                pendingSensitiveActionFlow.value = result.proposedAction
                messageDao.insert(
                    MessageEntity(
                        isFromUser = false,
                        content = result.message,
                        executionLayer = ExecutionLayer.SYSTEM.name,
                        providerName = "Safety Guard",
                        isOffline = isOffline
                    )
                )
                actionLogDao.insert(
                    ActionLogEntity(
                        commandInput = commandInput,
                        actionType = result.actionType,
                        status = "NEEDS_CONFIRMATION",
                        detail = result.proposedAction
                    )
                )
            }

            is CommandResult.Failure -> {
                latestReplyFlow.value = result.message
                messageDao.insert(
                    MessageEntity(
                        isFromUser = false,
                        content = result.message,
                        executionLayer = ExecutionLayer.NATIVE.name,
                        providerName = "Native Command Engine",
                        isOffline = isOffline
                    )
                )
                actionLogDao.insert(
                    ActionLogEntity(
                        commandInput = commandInput,
                        actionType = result.actionType,
                        status = "FAILED",
                        detail = result.message
                    )
                )
                if (speakEnabled) voiceManager.speak(result.message, language)
            }

            is CommandResult.HandOffToAi -> Unit
        }
    }

    // Phase 4: Biometric Gate Helper for Sensitive Operations
    fun runWithBiometricProtection(
        activity: FragmentActivity?,
        title: String,
        subtitle: String,
        onAuthorized: () -> Unit
    ) {
        if (!uiState.value.settings.biometricLockEnabled) {
            onAuthorized()
            return
        }
        biometricGuard.authenticate(
            activity = activity,
            title = title,
            subtitle = subtitle,
            onSuccess = {
                viewModelScope.launch {
                    actionLogDao.insert(
                        ActionLogEntity(
                            commandInput = title,
                            actionType = "BIOMETRIC_AUTH",
                            status = "SUCCESS",
                            detail = subtitle
                        )
                    )
                }
                onAuthorized()
            },
            onDenied = { reason ->
                latestReplyFlow.value = reason
                viewModelScope.launch {
                    actionLogDao.insert(
                        ActionLogEntity(
                            commandInput = title,
                            actionType = "BIOMETRIC_AUTH",
                            status = "DENIED",
                            detail = reason
                        )
                    )
                }
            }
        )
    }

    fun confirmSensitiveAction(activity: FragmentActivity?, approve: Boolean) {
        val action = pendingSensitiveActionFlow.value ?: return
        if (!approve) {
            pendingSensitiveActionFlow.value = null
            latestReplyFlow.value = "Sensitive action \"$action\" cancelled."
            return
        }
        runWithBiometricProtection(
            activity = activity,
            title = "Authorize Sensitive Action",
            subtitle = "Confirm: $action"
        ) {
            pendingSensitiveActionFlow.value = null
            // Open safe Android Share / Search chooser rather than silently messaging or deleting
            submitCommand("share $action", recordUserTurn = false)
        }
    }

    fun executeQuickWebSearch() {
        val query = quickWebSearchFlow.value ?: return
        quickWebSearchFlow.value = null
        submitCommand("search google for $query", recordUserTurn = false)
    }

    fun testCloudConnection() {
        viewModelScope.launch {
            cloudTestStatusFlow.value = "Testing connection..."
            val s = uiState.value.settings
            val result = when (s.cloudProviderType) {
                CloudProviderType.GEMINI -> geminiCloudProvider.testConnection()
                CloudProviderType.OPENAI_COMPATIBLE -> openAiCompatibleProvider.testConnection()
            }
            cloudTestStatusFlow.value = result
            actionLogDao.insert(
                ActionLogEntity(
                    commandInput = "Test Cloud API",
                    actionType = "CLOUD_TEST",
                    status = if (result.startsWith("Success")) "SUCCESS" else "FAILED",
                    detail = result
                )
            )
        }
    }

    fun wipeEncryptedVault(activity: FragmentActivity?) {
        runWithBiometricProtection(
            activity = activity,
            title = "Wipe Keystore Credentials",
            subtitle = "Verify identity to erase saved encrypted API keys."
        ) {
            viewModelScope.launch {
                preferences.clearEncryptedCredentials()
                cloudTestStatusFlow.value = "All encrypted API keys wiped from Android Keystore vault."
                actionLogDao.insert(
                    ActionLogEntity(
                        commandInput = "Wipe Keystore Vault",
                        actionType = "SECURITY_WIPE",
                        status = "SUCCESS",
                        detail = "Encrypted credentials deleted"
                    )
                )
            }
        }
    }

    fun clearAllMemoriesProtected(activity: FragmentActivity?) {
        runWithBiometricProtection(
            activity = activity,
            title = "Clear Personal Memory Vault",
            subtitle = "Verify identity to delete all local memories."
        ) {
            viewModelScope.launch {
                memoryDao.clearAll()
                latestReplyFlow.value = "All personal memories erased."
            }
        }
    }

    fun clearActionLogsProtected(activity: FragmentActivity?) {
        runWithBiometricProtection(
            activity = activity,
            title = "Clear Security Audit Logs",
            subtitle = "Verify identity to erase activity logs."
        ) {
            viewModelScope.launch {
                actionLogDao.clearAll()
            }
        }
    }

    fun setEmergencyDisableProtected(activity: FragmentActivity?, active: Boolean) {
        if (active) {
            // Turning emergency stop ON must always be instant with zero friction
            setEmergencyDisable(true)
        } else {
            runWithBiometricProtection(
                activity = activity,
                title = "Resume JARVIS Core",
                subtitle = "Verify identity to turn off Emergency Disable."
            ) {
                setEmergencyDisable(false)
            }
        }
    }

    fun exportAuditLogsText(): String {
        val logs = uiState.value.actionLogs
        if (logs.isEmpty()) return "No audit logs recorded."
        return logs.joinToString("\n") {
            "[${it.status}] ${it.actionType} | ${it.commandInput} -> ${it.detail}"
        }
    }

    fun confirmWorkflowStep(approve: Boolean) {
        val pending = pendingWorkflowFlow.value ?: return
        pendingWorkflowFlow.value = null
        viewModelScope.launch {
            isProcessingFlow.value = true
            val isOffline = !telemetryProvider.snapshot().isOnline
            when (val res = workflowEngine.resumeAfterConfirmation(pending, approve) { stepCmd ->
                aiRouter.executeAtomicStep(stepCmd)
            }) {
                is WorkflowRunOutcome.Completed -> {
                    latestReplyFlow.value = res.summary
                    messageDao.insert(
                        MessageEntity(
                            isFromUser = false,
                            content = res.summary,
                            executionLayer = ExecutionLayer.NATIVE.name,
                            providerName = "Automation Studio (${res.workflowName})",
                            isOffline = isOffline
                        )
                    )
                    actionLogDao.insert(
                        ActionLogEntity(
                            commandInput = res.workflowName,
                            actionType = "WORKFLOW_RESUMED",
                            status = "SUCCESS",
                            detail = if (approve) "Approved step & completed" else "Skipped step & completed"
                        )
                    )
                }
                is WorkflowRunOutcome.NeedsStepConfirmation -> {
                    pendingWorkflowFlow.value = res.pending
                    latestReplyFlow.value = "Workflow \"${res.pending.workflowName}\" paused before step: \"${res.stepToConfirm.actionCommand}\"."
                }
                is WorkflowRunOutcome.ConditionNotMet -> {
                    latestReplyFlow.value = res.reason
                }
            }
            isProcessingFlow.value = false
            refreshDeviceState()
        }
    }

    fun saveWorkflow(
        id: Long,
        name: String,
        triggerPhrase: String,
        triggerMode: String,
        conditionCode: String,
        steps: List<WorkflowStep>
    ) {
        if (name.isBlank() || triggerPhrase.isBlank() || steps.isEmpty()) return
        viewModelScope.launch {
            workflowDao.upsert(
                WorkflowEntity(
                    id = id,
                    name = name.trim(),
                    triggerPhrase = triggerPhrase.trim(),
                    triggerMode = triggerMode,
                    conditionRule = conditionCode,
                    stepsJson = WorkflowCodec.encodeSteps(steps),
                    enabled = true,
                    updatedAt = System.currentTimeMillis()
                )
            )
            studioBannerFlow.value = "Saved workflow \"${name.trim()}\"."
        }
    }

    fun toggleWorkflowEnabled(workflow: WorkflowEntity, enabled: Boolean) {
        viewModelScope.launch {
            workflowDao.upsert(workflow.copy(enabled = enabled, updatedAt = System.currentTimeMillis()))
        }
    }

    fun deleteWorkflow(workflow: WorkflowEntity) {
        viewModelScope.launch {
            workflowDao.delete(workflow)
            studioBannerFlow.value = "Deleted workflow \"${workflow.name}\"."
        }
    }

    fun exportWorkflowsJson(): String = WorkflowCodec.exportWorkflowsJson(uiState.value.workflows)

    fun importWorkflowsJson(json: String) {
        viewModelScope.launch {
            WorkflowCodec.importWorkflowsJson(json)
                .onSuccess { list ->
                    list.forEach { workflowDao.upsert(it) }
                    studioBannerFlow.value = "Imported ${list.size} workflow(s) successfully."
                }
                .onFailure { e ->
                    studioBannerFlow.value = "Import failed: ${e.localizedMessage ?: "invalid JSON"}"
                }
        }
    }

    fun installOrSaveSkill(skill: SkillEntity) {
        viewModelScope.launch {
            skillDao.upsert(skill.copy(installedAt = System.currentTimeMillis()))
            studioBannerFlow.value = "Installed sandboxed skill \"${skill.name}\"."
        }
    }

    fun toggleSkillEnabled(skill: SkillEntity, enabled: Boolean) {
        viewModelScope.launch {
            skillDao.upsert(skill.copy(enabled = enabled))
        }
    }

    fun deleteSkill(skill: SkillEntity) {
        viewModelScope.launch {
            skillDao.delete(skill)
            studioBannerFlow.value = "Uninstalled skill \"${skill.name}\"."
        }
    }

    fun exportSkillsJson(): String = SkillSandboxValidator.exportToJson(uiState.value.installedSkills)

    fun importSkillsJson(json: String) {
        viewModelScope.launch {
            SkillSandboxValidator.importFromJson(json)
                .onSuccess { list ->
                    skillDao.upsertAll(list)
                    studioBannerFlow.value = "Imported ${list.size} sandboxed skill(s)."
                }
                .onFailure { e ->
                    studioBannerFlow.value = "Skill import failed: ${e.localizedMessage ?: "invalid manifest"}"
                }
        }
    }

    fun clearStudioBanner() {
        studioBannerFlow.value = null
    }

    fun applyAssistantMode(mode: AssistantMode) {
        viewModelScope.launch {
            val summary = contextModeManager.applyMode(mode)
            latestReplyFlow.value = summary
            actionLogDao.insert(
                ActionLogEntity(
                    commandInput = "Mode -> ${mode.displayName}",
                    actionType = "CONTEXT_MODE",
                    status = "SUCCESS",
                    detail = summary
                )
            )
            refreshDeviceState()
        }
    }

    fun setPersonality(personality: AssistantPersonality) {
        viewModelScope.launch {
            preferences.updatePersonality(personality)
            latestReplyFlow.value = "Personality switched to ${personality.displayName}."
        }
    }

    fun saveBriefingConfig(city: String, scheduled: Boolean) {
        viewModelScope.launch {
            preferences.updateBriefingConfig(city, scheduled)
            dailyBriefingEngine.scheduleDailyReminder(scheduled)
            latestReplyFlow.value = buildString {
                append("Daily Briefing updated")
                if (city.isNotBlank()) append(" for ${city.trim()}")
                append(if (scheduled) " (daily reminder scheduled)." else ".")
            }
        }
    }

    fun toggleFloatingOverlay(enable: Boolean) {
        if (enable) {
            if (uiState.value.settings.emergencyDisableActive) {
                latestReplyFlow.value = "Cannot start Floating Bubble while Emergency Disable is active."
                return
            }
            if (!permissionManager.canDrawOverlays()) {
                pendingPermissionFlow.value = "OVERLAY"
                latestReplyFlow.value = "Grant \"Display Over Other Apps\" permission to launch the floating JARVIS bubble."
                return
            }
            JarvisOverlayService.start(appContext, uiState.value.settings.activeAccentHex)
            latestReplyFlow.value = "Floating JARVIS orb launched. Drag it anywhere or tap it for quick commands."
        } else {
            JarvisOverlayService.stop(appContext)
            latestReplyFlow.value = "Floating JARVIS orb closed."
        }
    }

    fun analyzeDocument(uri: Uri) {
        viewModelScope.launch {
            isProcessingFlow.value = true
            documentAnalyzer.analyze(uri)
                .onSuccess { doc ->
                    analyzedDocumentFlow.value = doc
                    latestReplyFlow.value = doc.offlineSummary
                    actionLogDao.insert(
                        ActionLogEntity(
                            commandInput = "Analyze ${doc.fileName}",
                            actionType = "DOCUMENT_ANALYSIS",
                            status = "SUCCESS",
                            detail = "${doc.formatLabel}, ${doc.wordCount} words"
                        )
                    )
                }
                .onFailure { e ->
                    latestReplyFlow.value = e.localizedMessage ?: "Failed to read selected file."
                }
            isProcessingFlow.value = false
        }
    }

    fun askAiAboutDocument(promptPrefix: String = "Summarize key points from this document:") {
        val doc = analyzedDocumentFlow.value ?: return
        val excerpt = doc.extractedText.take(3500)
        if (excerpt.isBlank()) {
            latestReplyFlow.value = "No readable text was extracted from ${doc.fileName} to send to AI."
            return
        }
        submitCommand("$promptPrefix\n\n[File: ${doc.fileName}]\n$excerpt")
    }

    fun clearAnalyzedDocument() {
        analyzedDocumentFlow.value = null
    }

    fun askAiAboutCapturedScreen() {
        val snap = ScreenContextStore.snapshot.value
        if (snap.extractedText.isBlank()) {
            submitCommand("analyze screen")
            return
        }
        submitCommand(
            "Summarize and help with this authorized screen content from ${snap.packageName.substringAfterLast('.')}:\n\n${snap.extractedText.take(2400)}"
        )
    }

    fun clearScreenSnapshot() {
        ScreenContextStore.clear()
    }

    fun clearNotificationsBuffer() {
        NotificationStore.clear()
    }

    fun approveCloudConsent(rememberApproval: Boolean) {
        val pending = pendingCloudConsentFlow.value ?: return
        pendingCloudConsentFlow.value = null
        viewModelScope.launch {
            if (rememberApproval) {
                preferences.updateRequireCloudConsent(false)
            }
            submitCommand(
                rawInput = pending.originalPrompt,
                cloudConsentApprovedForCall = true,
                recordUserTurn = false
            )
        }
    }

    fun dismissCloudConsent() {
        val pending = pendingCloudConsentFlow.value ?: return
        pendingCloudConsentFlow.value = null
        latestReplyFlow.value = "Cloud request cancelled. Staying offline."
        viewModelScope.launch {
            actionLogDao.insert(
                ActionLogEntity(
                    commandInput = pending.originalPrompt,
                    actionType = "CLOUD_CONSENT_GATE",
                    status = "DENIED",
                    detail = "User declined cloud API request"
                )
            )
        }
    }

    fun approveActionProposal() {
        val proposed = pendingActionProposalFlow.value ?: return
        pendingActionProposalFlow.value = null
        viewModelScope.launch {
            val isOffline = !telemetryProvider.snapshot().isOnline
            val result = nativeCommandEngine.execute(proposed)
            if (result is CommandResult.HandOffToAi) {
                val msg = "Proposed command \"$proposed\" is not an authorized Layer A native action and was blocked."
                latestReplyFlow.value = msg
                actionLogDao.insert(
                    ActionLogEntity(
                        commandInput = proposed,
                        actionType = "PROPOSAL_REJECTED",
                        status = "DENIED",
                        detail = msg
                    )
                )
            } else {
                handleNativeResult(proposed, result, lastLanguageFlow.value, isOffline)
            }
        }
    }

    fun dismissActionProposal() {
        val proposed = pendingActionProposalFlow.value ?: return
        pendingActionProposalFlow.value = null
        viewModelScope.launch {
            actionLogDao.insert(
                ActionLogEntity(
                    commandInput = proposed,
                    actionType = "PROPOSAL_DISMISSED",
                    status = "DENIED",
                    detail = "User dismissed AI action proposal"
                )
            )
        }
    }

    fun toggleVoiceListening() {
        if (uiState.value.settings.emergencyDisableActive) {
            latestReplyFlow.value = "Emergency Disable is active. Turn it off to use voice."
            return
        }
        if (voiceManager.voiceState.value.isListening) {
            voiceManager.stopListening()
            return
        }
        if (!permissionManager.hasRecordAudioPermission()) {
            pendingPermissionFlow.value = "RECORD_AUDIO"
            latestReplyFlow.value = "Microphone permission is required for voice commands."
            return
        }
        val lang = JarvisLanguage.fromCode(uiState.value.settings.languageCode)
        voiceManager.startListening(lang) { recognizedText ->
            submitCommand(recognizedText)
        }
    }

    fun speakMessage(text: String) {
        voiceManager.speak(text, lastLanguageFlow.value)
    }

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
    }

    fun toggleWakeWordService(enable: Boolean) {
        if (enable) {
            if (uiState.value.settings.emergencyDisableActive) {
                latestReplyFlow.value = "Cannot start Wake-Word while Emergency Disable is active."
                return
            }
            if (!permissionManager.hasRecordAudioPermission()) {
                pendingPermissionFlow.value = "RECORD_AUDIO"
                latestReplyFlow.value = "Grant Microphone permission before enabling Foreground Wake-Word."
                return
            }
            val lang = JarvisLanguage.fromCode(uiState.value.settings.languageCode)
            JarvisVoiceService.start(appContext, lang.bcp47Tag)
            latestReplyFlow.value = "Foreground Wake-Word active. Say \"Hey Jarvis\" followed by a command."
        } else {
            JarvisVoiceService.stop(appContext)
            latestReplyFlow.value = "Foreground Wake-Word stopped. Microphone released."
        }
    }

    fun importLocalModel(uri: Uri) {
        viewModelScope.launch {
            localModelManager.importFromUri(uri)
            installedModelsFlow.value = localModelManager.listInstalledModels()
        }
    }

    fun downloadLocalModel(directUrl: String, fileName: String? = null) {
        viewModelScope.launch {
            localModelManager.downloadFromUrl(directUrl, fileName)
            installedModelsFlow.value = localModelManager.listInstalledModels()
        }
    }

    fun selectLocalModel(model: InstalledLocalModel) {
        viewModelScope.launch {
            localModelManager.selectModel(model)
            latestReplyFlow.value = "Selected on-device model: ${model.name} (${model.sizeMb} MB)."
        }
    }

    fun deleteLocalModel(model: InstalledLocalModel) {
        viewModelScope.launch {
            localLlmProvider.unloadModel()
            localModelManager.deleteModel(model)
            installedModelsFlow.value = localModelManager.listInstalledModels()
        }
    }

    fun unloadLocalModelFromRam() {
        viewModelScope.launch {
            localLlmProvider.unloadModel()
            latestReplyFlow.value = "Unloaded local LiteRT model from RAM."
            refreshDeviceState()
        }
    }

    fun openPermissionById(permissionId: String) {
        when (permissionId) {
            "WRITE_SETTINGS" -> permissionManager.openWriteSettingsScreen()
            "OVERLAY" -> permissionManager.openOverlaySettingsScreen()
            "NOTIFICATION_LISTENER" -> permissionManager.openNotificationListenerSettings()
            "ACCESSIBILITY" -> permissionManager.openAccessibilitySettings()
            else -> permissionManager.openAppDetailsSettings()
        }
    }

    fun clearConversation() {
        viewModelScope.launch {
            messageDao.clearSession()
            latestReplyFlow.value = "Conversation history cleared."
        }
    }

    fun updateMemorySearch(query: String) {
        memoryQueryFlow.value = query
    }

    fun saveMemory(id: Long = 0, key: String, value: String, category: String) {
        if (key.isBlank() || value.isBlank()) return
        viewModelScope.launch {
            memoryDao.upsert(
                MemoryEntity(
                    id = id,
                    key = key.trim(),
                    value = value.trim(),
                    category = category.trim().ifEmpty { "General" },
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteMemory(memory: MemoryEntity) {
        viewModelScope.launch { memoryDao.delete(memory) }
    }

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
    fun saveGeminiCredentials(apiKey: String, model: String) = viewModelScope.launch {
        preferences.updateGeminiCredentials(apiKey, model)
        cloudTestStatusFlow.value = "Gemini key encrypted in Android Keystore & Cloud AI enabled."
    }
    fun saveCustomProvider(
        name: String,
        baseUrl: String,
        apiKey: String,
        modelId: String,
        isFreeTier: Boolean
    ) = viewModelScope.launch {
        preferences.updateCustomProvider(name, baseUrl, apiKey, modelId, isFreeTier)
        cloudTestStatusFlow.value = "Custom provider encrypted in Android Keystore."
    }
    fun setRequireCloudConsent(require: Boolean) = viewModelScope.launch { preferences.updateRequireCloudConsent(require) }
    fun setLanguageCode(code: String) = viewModelScope.launch { preferences.updateLanguageCode(code) }
    fun setTtsAutoSpeak(enabled: Boolean) = viewModelScope.launch { preferences.updateTtsAutoSpeak(enabled) }
    fun setTrustedAutonomy(enabled: Boolean) = viewModelScope.launch { preferences.updateTrustedAutonomy(enabled) }
    fun setBiometricLock(enabled: Boolean) = viewModelScope.launch { preferences.updateBiometricLock(enabled) }

    fun setEmergencyDisable(active: Boolean) = viewModelScope.launch {
        preferences.setEmergencyDisable(active)
        if (active) {
            clearPendingGates()
            voiceManager.stopListening()
            voiceManager.stopSpeaking()
            JarvisVoiceService.stop(appContext)
            JarvisOverlayService.stop(appContext)
        }
    }

    private data class DataBundle(
        val settings: JarvisSettings,
        val messages: List<MessageEntity>,
        val memories: List<MemoryEntity>,
        val logs: List<ActionLogEntity>,
        val memoryQuery: String
    )

    private data class StatusBundle(
        val telemetry: DeviceTelemetry,
        val permissions: List<PermissionStatusItem>,
        val isProcessing: Boolean,
        val latestReply: String,
        val pendingPermissionId: String?
    )

    private data class VoiceAndModelBundle(
        val voiceState: VoiceUiState,
        val installedModels: List<InstalledLocalModel>,
        val transferState: ModelTransferState,
        val detectedLanguage: JarvisLanguage
    )

    private data class AiGateBundle(
        val consent: RouterOutcome.NeedsCloudConsent?,
        val proposal: String?,
        val providerBadge: String,
        val pendingWorkflow: PendingWorkflowContinuation?,
        val studioBanner: String?
    )

    private data class Phase3StorageBundle(
        val workflows: List<WorkflowEntity>,
        val skills: List<SkillEntity>,
        val notifications: List<SmartNotificationItem>,
        val screenSnapshot: ScreenContextSnapshot,
        val overlayRunning: Boolean
    )

    private data class Phase4Bundle(
        val document: AnalyzedDocument?,
        val biometricCapability: BiometricCapability,
        val cloudTestStatus: String?,
        val quickWebSearchQuery: String?,
        val pendingSensitiveAction: String?
    )
}

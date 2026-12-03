package com.jarvis.redesigned.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.redesigned.core.ai.AiRouter
import com.jarvis.redesigned.core.ai.InstalledLocalModel
import com.jarvis.redesigned.core.ai.LocalLlmProvider
import com.jarvis.redesigned.core.ai.LocalModelManager
import com.jarvis.redesigned.core.ai.ModelCatalogEntry
import com.jarvis.redesigned.core.ai.ModelTransferState
import com.jarvis.redesigned.core.ai.RouterOutcome
import com.jarvis.redesigned.core.engine.CommandResult
import com.jarvis.redesigned.core.engine.ExecutionLayer
import com.jarvis.redesigned.core.engine.NativeCommandEngine
import com.jarvis.redesigned.core.language.JarvisLanguage
import com.jarvis.redesigned.core.permissions.PermissionManager
import com.jarvis.redesigned.core.permissions.PermissionStatusItem
import com.jarvis.redesigned.core.telemetry.DeviceTelemetry
import com.jarvis.redesigned.core.telemetry.DeviceTelemetryProvider
import com.jarvis.redesigned.core.voice.JarvisVoiceService
import com.jarvis.redesigned.core.voice.VoiceCommandBus
import com.jarvis.redesigned.core.voice.VoiceManager
import com.jarvis.redesigned.core.voice.VoiceUiState
import com.jarvis.redesigned.data.local.dao.ActionLogDao
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.dao.MessageDao
import com.jarvis.redesigned.data.local.entity.ActionLogEntity
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.data.local.entity.MessageEntity
import com.jarvis.redesigned.data.preferences.AccentPreset
import com.jarvis.redesigned.data.preferences.AnimationQuality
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
    val latestReply: String = "3-Layer Free-First Core standing by. Speak, type a native command, or configure Local/Cloud AI in Settings.",
    val pendingPermissionId: String? = null,
    // Phase 2 AI & Voice states
    val voiceState: VoiceUiState = VoiceUiState(),
    val installedLocalModels: List<InstalledLocalModel> = emptyList(),
    val recommendedModels: List<ModelCatalogEntry> = emptyList(),
    val modelTransferState: ModelTransferState = ModelTransferState.Idle,
    val pendingCloudConsent: RouterOutcome.NeedsCloudConsent? = null,
    val pendingActionProposal: String? = null,
    val activeProviderBadge: String = "NATIVE ENGINE · OFFLINE READY",
    val lastDetectedLanguage: JarvisLanguage = JarvisLanguage.ENGLISH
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
    private val localModelManager: LocalModelManager,
    private val localLlmProvider: LocalLlmProvider,
    private val voiceManager: VoiceManager,
    private val voiceCommandBus: VoiceCommandBus,
    private val permissionManager: PermissionManager,
    private val telemetryProvider: DeviceTelemetryProvider,
    private val messageDao: MessageDao,
    private val memoryDao: MemoryDao,
    private val actionLogDao: ActionLogDao
) : ViewModel() {

    private val memoryQueryFlow = MutableStateFlow("")
    private val telemetryFlow = MutableStateFlow(telemetryProvider.snapshot())
    private val permissionsFlow = MutableStateFlow(permissionManager.getAllStatuses())
    private val isProcessingFlow = MutableStateFlow(false)
    private val latestReplyFlow = MutableStateFlow(
        "3-Layer Free-First Core standing by. Speak, type a native command, or configure Local/Cloud AI in Settings."
    )
    private val pendingPermissionFlow = MutableStateFlow<String?>(null)
    private val installedModelsFlow = MutableStateFlow(localModelManager.listInstalledModels())
    private val pendingCloudConsentFlow = MutableStateFlow<RouterOutcome.NeedsCloudConsent?>(null)
    private val pendingActionProposalFlow = MutableStateFlow<String?>(null)
    private val activeProviderBadgeFlow = MutableStateFlow("LAYER A · NATIVE ENGINE")
    private val lastLanguageFlow = MutableStateFlow(JarvisLanguage.ENGLISH)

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
        activeProviderBadgeFlow
    ) { consent, proposal, badge ->
        AiGateBundle(consent, proposal, badge)
    }

    val uiState: StateFlow<JarvisUiState> = combine(
        dataBundleFlow,
        statusBundleFlow,
        voiceAndModelBundleFlow,
        aiGateBundleFlow
    ) { data, status, vm, gate ->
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
            lastDetectedLanguage = vm.detectedLanguage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = JarvisUiState(
            telemetry = telemetryProvider.snapshot(),
            permissions = permissionManager.getAllStatuses(),
            installedLocalModels = localModelManager.listInstalledModels(),
            recommendedModels = localModelManager.recommendedCatalog
        )
    )

    init {
        viewModelScope.launch {
            voiceCommandBus.incomingVoiceCommands.collect { spokenCommand ->
                submitCommand(spokenCommand)
            }
        }
    }

    fun refreshDeviceState() {
        telemetryFlow.value = telemetryProvider.snapshot()
        permissionsFlow.value = permissionManager.getAllStatuses()
        installedModelsFlow.value = localModelManager.listInstalledModels()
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
                val blocked = "Assistant execution is halted because Emergency Disable is active. Turn it off in Settings to resume."
                latestReplyFlow.value = blocked
                pendingPermissionFlow.value = null
                pendingCloudConsentFlow.value = null
                pendingActionProposalFlow.value = null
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
            pendingPermissionFlow.value = null
            pendingCloudConsentFlow.value = null
            pendingActionProposalFlow.value = null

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
                    pendingActionProposalFlow.value = outcome.proposedCommand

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
                            status = "SUCCESS",
                            detail = "${outcome.providerName} · ${outcome.modelName} (${outcome.detectedLanguage.code})"
                        )
                    )

                    if (currentSettings.ttsAutoSpeak) {
                        voiceManager.speak(outcome.text, outcome.detectedLanguage)
                    }
                }

                is RouterOutcome.NeedsCloudConsent -> {
                    lastLanguageFlow.value = outcome.detectedLanguage
                    pendingCloudConsentFlow.value = outcome
                    val promptMsg = "Consent required before contacting ${outcome.providerName} (${outcome.modelName}). Approve below to continue or keep operating offline."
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

    // Cloud Consent Actions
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
        latestReplyFlow.value = "Cloud request cancelled. Staying offline with Native Engine."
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

    // Safe Cloud Action Proposal Confirmation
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

    // Voice & Foreground Wake-Word Controls
    fun toggleVoiceListening() {
        if (uiState.value.settings.emergencyDisableActive) {
            latestReplyFlow.value = "Emergency Disable is active. Turn it off in Settings to use voice."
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

    // Local LiteRT Model Manager Actions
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

    fun resetModelTransferState() {
        localModelManager.resetTransferState()
    }

    // Permissions & Data Controls
    fun openPermissionById(permissionId: String) {
        when (permissionId) {
            "WRITE_SETTINGS" -> permissionManager.openWriteSettingsScreen()
            "OVERLAY" -> permissionManager.openOverlaySettingsScreen()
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

    fun clearActionLogs() {
        viewModelScope.launch { actionLogDao.clearAll() }
    }

    // Settings Updates
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferences.updateTheme(mode) }
    fun setAccentPreset(preset: AccentPreset) = viewModelScope.launch { preferences.updateAccent(preset) }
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
        latestReplyFlow.value = "Saved Gemini configuration ($model) locally."
    }
    fun saveCustomProvider(
        name: String,
        baseUrl: String,
        apiKey: String,
        modelId: String,
        isFreeTier: Boolean
    ) = viewModelScope.launch {
        preferences.updateCustomProvider(name, baseUrl, apiKey, modelId, isFreeTier)
        latestReplyFlow.value = "Saved custom OpenAI-compatible provider ($name)."
    }
    fun setRequireCloudConsent(require: Boolean) = viewModelScope.launch { preferences.updateRequireCloudConsent(require) }
    fun setLanguageCode(code: String) = viewModelScope.launch { preferences.updateLanguageCode(code) }
    fun setTtsAutoSpeak(enabled: Boolean) = viewModelScope.launch { preferences.updateTtsAutoSpeak(enabled) }
    fun setTrustedAutonomy(enabled: Boolean) = viewModelScope.launch { preferences.updateTrustedAutonomy(enabled) }
    fun setEmergencyDisable(active: Boolean) = viewModelScope.launch {
        preferences.setEmergencyDisable(active)
        if (active) {
            voiceManager.stopListening()
            voiceManager.stopSpeaking()
            JarvisVoiceService.stop(appContext)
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
        val providerBadge: String
    )
}

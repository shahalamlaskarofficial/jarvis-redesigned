package com.jarvis.redesigned.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.redesigned.core.engine.CommandResult
import com.jarvis.redesigned.core.engine.ExecutionLayer
import com.jarvis.redesigned.core.engine.NativeCommandEngine
import com.jarvis.redesigned.core.permissions.PermissionManager
import com.jarvis.redesigned.core.permissions.PermissionStatusItem
import com.jarvis.redesigned.core.telemetry.DeviceTelemetry
import com.jarvis.redesigned.core.telemetry.DeviceTelemetryProvider
import com.jarvis.redesigned.data.local.dao.ActionLogDao
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.dao.MessageDao
import com.jarvis.redesigned.data.local.entity.ActionLogEntity
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.data.local.entity.MessageEntity
import com.jarvis.redesigned.data.preferences.AccentPreset
import com.jarvis.redesigned.data.preferences.AnimationQuality
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import com.jarvis.redesigned.data.preferences.JarvisSettings
import com.jarvis.redesigned.data.preferences.PreferredAiMode
import com.jarvis.redesigned.data.preferences.ThemeMode
import com.jarvis.redesigned.ui.components.CoreVisualState
import dagger.hilt.android.lifecycle.HiltViewModel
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
    val latestReply: String = "Layer A Native Engine standing by. Type \"help\" to inspect offline Android commands.",
    val pendingPermissionId: String? = null
) {
    val coreVisualState: CoreVisualState
        get() = when {
            settings.emergencyDisableActive -> CoreVisualState.DISABLED
            isProcessing -> CoreVisualState.PROCESSING
            else -> CoreVisualState.IDLE
        }

    val activeEngineSummary: String
        get() = when {
            settings.emergencyDisableActive -> "LOCKED · EMERGENCY STOP"
            else -> "LAYER A · NATIVE ENGINE"
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class JarvisViewModel @Inject constructor(
    private val preferences: JarvisPreferences,
    private val nativeCommandEngine: NativeCommandEngine,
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
        "Layer A Native Engine standing by. Type \"help\" to inspect offline Android commands."
    )
    private val pendingPermissionFlow = MutableStateFlow<String?>(null)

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

    val uiState: StateFlow<JarvisUiState> = combine(
        dataBundleFlow,
        statusBundleFlow
    ) { data, status ->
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
            pendingPermissionId = status.pendingPermissionId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = JarvisUiState(
            telemetry = telemetryProvider.snapshot(),
            permissions = permissionManager.getAllStatuses()
        )
    )

    fun refreshDeviceState() {
        telemetryFlow.value = telemetryProvider.snapshot()
        permissionsFlow.value = permissionManager.getAllStatuses()
    }

    fun submitCommand(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            refreshDeviceState()
            val currentSettings = uiState.value.settings
            val isOffline = !telemetryFlow.value.isOnline

            messageDao.insert(
                MessageEntity(
                    isFromUser = true,
                    content = trimmed,
                    executionLayer = ExecutionLayer.NATIVE.name,
                    providerName = "User",
                    isOffline = isOffline
                )
            )

            if (currentSettings.emergencyDisableActive) {
                val blocked = "Assistant execution is halted because Emergency Disable is active. Turn it off in Settings to resume."
                latestReplyFlow.value = blocked
                pendingPermissionFlow.value = null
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

            val result = nativeCommandEngine.execute(trimmed)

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
                            commandInput = trimmed,
                            actionType = result.actionType,
                            status = "SUCCESS",
                            detail = result.message
                        )
                    )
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
                            commandInput = trimmed,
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
                            commandInput = trimmed,
                            actionType = result.actionType,
                            status = "FAILED",
                            detail = result.message
                        )
                    )
                }

                is CommandResult.HandOffToAi -> {
                    val handoffText = buildString {
                        append("No Layer A native command matched \"${result.originalText}\". ")
                        append("Layer B (Local AI) and Layer C (Cloud AI) routing are scheduled for Phase 2 and are not yet connected — no simulated answer was generated. ")
                        append("Type \"help\" for active offline commands or \"remember [key] is [value]\" to store personal memory.")
                    }
                    latestReplyFlow.value = handoffText
                    messageDao.insert(
                        MessageEntity(
                            isFromUser = false,
                            content = handoffText,
                            executionLayer = ExecutionLayer.SYSTEM.name,
                            providerName = "Free-First Router (Phase 1)",
                            isOffline = isOffline
                        )
                    )
                    actionLogDao.insert(
                        ActionLogEntity(
                            commandInput = trimmed,
                            actionType = "AI_HANDOFF_DEFERRED",
                            status = "SUCCESS",
                            detail = "Awaiting Phase 2 AI providers"
                        )
                    )
                }
            }

            isProcessingFlow.value = false
            refreshDeviceState()
        }
    }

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
        viewModelScope.launch {
            memoryDao.delete(memory)
        }
    }

    fun clearActionLogs() {
        viewModelScope.launch {
            actionLogDao.clearAll()
        }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferences.updateTheme(mode) }
    fun setAccentPreset(preset: AccentPreset) = viewModelScope.launch { preferences.updateAccent(preset) }
    fun setAnimationQuality(quality: AnimationQuality) = viewModelScope.launch { preferences.updateAnimationQuality(quality) }
    fun setPreferredAiMode(mode: PreferredAiMode) = viewModelScope.launch { preferences.updatePreferredAiMode(mode) }
    fun setCloudConfig(provider: String, model: String, enabled: Boolean) = viewModelScope.launch {
        preferences.updateCloudConfig(provider, model, enabled)
    }
    fun setTrustedAutonomy(enabled: Boolean) = viewModelScope.launch { preferences.updateTrustedAutonomy(enabled) }
    fun setEmergencyDisable(active: Boolean) = viewModelScope.launch { preferences.setEmergencyDisable(active) }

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
}

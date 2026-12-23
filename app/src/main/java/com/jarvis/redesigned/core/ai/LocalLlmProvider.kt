package com.jarvis.redesigned.core.ai

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.jarvis.redesigned.core.brain.ExecutedToolPill
import com.jarvis.redesigned.core.brain.JarvisToolRegistry
import com.jarvis.redesigned.core.brain.JarvisToolSchemas
import com.jarvis.redesigned.core.brain.OfflineNeuralBrain
import com.jarvis.redesigned.core.engine.ExecutionLayer
import com.jarvis.redesigned.core.telemetry.DeviceTelemetryProvider
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On-Device Offline LLM Engine (.task / .bin) with Native Tool Execution.
 * Runs 100% offline on Android and executes local device actions when the model emits a JSON tool call.
 */
@Singleton
class LocalLlmProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: JarvisPreferences,
    private val telemetryProvider: DeviceTelemetryProvider,
    private val toolRegistry: JarvisToolRegistry
) : AiProvider {

    override val providerId: String = "local_litert_llm"
    override val layer: ExecutionLayer = ExecutionLayer.LOCAL_AI

    private val mutex = Mutex()
    private var engine: LlmInference? = null
    private var loadedModelPath: String? = null

    suspend fun hasReadyModel(): Boolean {
        val path = preferences.settingsFlow.first().selectedLocalModelPath
        return path.isNotBlank() && File(path).exists()
    }

    suspend fun unloadModel() {
        mutex.withLock {
            runCatching { engine?.close() }
            engine = null
            loadedModelPath = null
        }
    }

    override suspend fun generate(request: AiRequest): AiProviderResult = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val modelPath = settings.selectedLocalModelPath.trim()
        val modelName = settings.selectedLocalModel.ifBlank { "Local LiteRT Model" }

        if (modelPath.isEmpty() || !File(modelPath).exists()) {
            return@withContext AiProviderResult.Unavailable("Local On-Device AI", "No compatible on-device .task/.bin model installed.")
        }

        val tier = telemetryProvider.snapshot().performanceTier

        mutex.withLock {
            try {
                if (engine == null || loadedModelPath != modelPath) {
                    runCatching { engine?.close() }
                    val options = LlmInference.LlmInferenceOptions.builder()
                        .setModelPath(modelPath)
                        .setMaxTokens(tier.localMaxTokens)
                        .build()
                    engine = LlmInference.createFromOptions(context, options)
                    loadedModelPath = modelPath
                }

                val compactPrompt = buildString {
                    appendLine(request.buildSystemPrompt())
                    appendLine(JarvisToolSchemas.compactLocalToolInstruction())
                    request.history.takeLast(tier.historyWindow.coerceAtMost(4)).forEach { turn ->
                        appendLine(if (turn.isUser) "User: ${turn.text}" else "JARVIS: ${turn.text}")
                    }
                    appendLine("User: ${request.userMessage}")
                    append("JARVIS:")
                }

                val rawOutput = engine?.generateResponse(compactPrompt)?.trim().orEmpty()
                if (rawOutput.isEmpty()) {
                    return@withContext AiProviderResult.Failure("Local LLM ($modelName)", "Local model returned an empty reply.")
                }

                // If the on-device LLM emitted a structured tool call, execute it directly offline!
                val localCall = JarvisToolSchemas.extractLocalToolCall(rawOutput)
                if (localCall != null) {
                    val exec = toolRegistry.execute(localCall.name, localCall.args)
                    val spoken = OfflineNeuralBrain.formatJarvisButlerReply(listOf(exec))
                    return@withContext AiProviderResult.Success(
                        replyText = spoken,
                        layer = ExecutionLayer.LOCAL_AI,
                        providerName = "Local Brain",
                        modelName = modelName,
                        isOffline = true,
                        executedTools = listOf(ExecutedToolPill(exec.toolName, exec.pillLabel, exec.success)),
                        requiredPermissionId = exec.permissionId
                    )
                }

                val parsed = ActionProposalParser.extract(rawOutput)
                AiProviderResult.Success(
                    replyText = parsed.cleanText,
                    layer = ExecutionLayer.LOCAL_AI,
                    providerName = "Local Brain",
                    modelName = "$modelName (${tier.displayName})",
                    isOffline = true,
                    proposedCommand = parsed.proposedCommand
                )
            } catch (t: Throwable) {
                runCatching { engine?.close() }
                engine = null
                loadedModelPath = null
                AiProviderResult.Unavailable(
                    providerName = "Local Brain ($modelName)",
                    reason = "On-device inference unavailable (${t.javaClass.simpleName}: ${t.localizedMessage ?: "failed"})."
                )
            }
        }
    }
}

package com.jarvis.redesigned.core.ai

import com.jarvis.redesigned.core.brain.ExecutedToolPill
import com.jarvis.redesigned.core.brain.JarvisToolRegistry
import com.jarvis.redesigned.core.brain.JarvisToolSchemas
import com.jarvis.redesigned.core.engine.ExecutionLayer
import com.jarvis.redesigned.core.language.JarvisLanguage
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OpenAiCompatibleProvider @Inject constructor(
    private val httpClient: OkHttpClient,
    private val preferences: JarvisPreferences,
    private val toolRegistry: JarvisToolRegistry
) : AiProvider {

    override val providerId: String = "openai_compatible"
    override val layer: ExecutionLayer = ExecutionLayer.CLOUD_AI

    suspend fun testConnection(): String {
        val testReq = AiRequest("Reply with only: Systems operational, sir.", emptyList(), "", JarvisLanguage.ENGLISH, maxTokens = 40)
        return when (val res = generate(testReq)) {
            is AiProviderResult.Success -> "Connected to ${res.providerName} (${res.modelName}): \"${res.replyText}\""
            is AiProviderResult.RateLimited -> "Rate limited: ${res.detail}"
            is AiProviderResult.Unavailable -> "Not ready: ${res.reason}"
            is AiProviderResult.Failure -> "Failed: ${res.message}"
        }
    }

    override suspend fun generate(request: AiRequest): AiProviderResult = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val baseUrl = settings.customBaseUrl.trim().trimEnd('/')
        val model = settings.customModelId.trim()
        val apiKey = settings.customApiKey.trim()
        val providerLabel = settings.customProviderName.ifBlank { "Custom AI" }

        if (baseUrl.isEmpty() || model.isEmpty()) {
            return@withContext AiProviderResult.Unavailable(providerLabel, "Base URL or Model ID is missing.")
        }

        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", request.buildSystemPrompt()))
            request.history.takeLast(8).forEach { turn ->
                put(JSONObject().put("role", if (turn.isUser) "user" else "assistant").put("content", turn.text))
            }
            put(JSONObject().put("role", "user").put("content", request.userMessage))
        }

        val endpoint = if (baseUrl.endsWith("/chat/completions")) baseUrl else "$baseUrl/chat/completions"
        val tools = JarvisToolSchemas.buildOpenAiToolsPayload()
        val executedPills = mutableListOf<ExecutedToolPill>()
        var neededPermId: String? = null

        for (round in 0 until 2) {
            val payload = JSONObject().apply {
                put("model", model)
                put("messages", messages)
                put("tools", tools)
                put("tool_choice", "auto")
                put("temperature", 0.65)
                put("max_tokens", request.maxTokens)
            }

            val builder = Request.Builder()
                .url(endpoint)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            if (apiKey.isNotEmpty()) builder.addHeader("Authorization", "Bearer $apiKey")

            val json: JSONObject = try {
                httpClient.newCall(builder.build()).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    when (resp.code) {
                        in 200..299 -> JSONObject(body)
                        429 -> return@withContext AiProviderResult.RateLimited(providerLabel, "Provider rate limit exceeded (HTTP 429).")
                        401, 403 -> return@withContext AiProviderResult.Failure(providerLabel, "Authentication failed (HTTP ${resp.code}).")
                        else -> return@withContext AiProviderResult.Failure(providerLabel, "$providerLabel error (HTTP ${resp.code}).")
                    }
                }
            } catch (e: Exception) {
                return@withContext AiProviderResult.Failure(providerLabel, "Network error contacting $providerLabel: ${e.localizedMessage ?: "failed"}")
            }

            val messageObj = json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                ?: return@withContext AiProviderResult.Failure(providerLabel, "Empty response from $providerLabel.")

            val toolCalls = messageObj.optJSONArray("tool_calls")
            if (toolCalls == null || toolCalls.length() == 0) {
                val text = messageObj.optString("content").trim()
                if (text.isEmpty()) return@withContext AiProviderResult.Failure(providerLabel, "Provider returned empty text.")
                val parsed = ActionProposalParser.extract(text)
                return@withContext AiProviderResult.Success(
                    replyText = parsed.cleanText,
                    layer = ExecutionLayer.CLOUD_AI,
                    providerName = providerLabel,
                    modelName = model,
                    isOffline = false,
                    proposedCommand = parsed.proposedCommand,
                    executedTools = executedPills.toList(),
                    requiredPermissionId = neededPermId
                )
            }

            messages.put(messageObj)
            for (i in 0 until toolCalls.length()) {
                val tc = toolCalls.optJSONObject(i) ?: continue
                val callId = tc.optString("id", "call_$i")
                val fn = tc.optJSONObject("function") ?: continue
                val fnName = fn.optString("name").trim()
                val fnArgs = runCatching { JSONObject(fn.optString("arguments", "{}")) }.getOrElse { JSONObject() }
                val res = toolRegistry.execute(fnName, fnArgs)
                executedPills.add(ExecutedToolPill(res.toolName, res.pillLabel, res.success))
                if (res.permissionId != null) neededPermId = res.permissionId
                messages.put(JSONObject().apply {
                    put("role", "tool")
                    put("tool_call_id", callId)
                    put("content", res.output)
                })
            }
        }

        AiProviderResult.Success(
            replyText = "Done, sir: ${executedPills.joinToString(", ") { it.label }}.",
            layer = ExecutionLayer.CLOUD_AI,
            providerName = providerLabel,
            modelName = model,
            isOffline = false,
            executedTools = executedPills.toList(),
            requiredPermissionId = neededPermId
        )
    }
}

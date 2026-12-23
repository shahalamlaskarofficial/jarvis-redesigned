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

/**
 * Native Function-Calling Gemini Cloud Client.
 * Defaults to Gemini 3.8 Flash (Free Tier) with automatic fallback to Gemini 3.5 Flash-Lite & Gemini 4 Hydrogen.
 * Executes requested Android tools natively in parallel and returns JARVIS's spoken confirmation.
 */
@Singleton
class GeminiCloudProvider @Inject constructor(
    private val httpClient: OkHttpClient,
    private val preferences: JarvisPreferences,
    private val toolRegistry: JarvisToolRegistry
) : AiProvider {

    override val providerId: String = "gemini_cloud"
    override val layer: ExecutionLayer = ExecutionLayer.CLOUD_AI

    private val freeFallbackChain = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-hydrogen")

    override suspend fun generate(request: AiRequest): AiProviderResult = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val apiKey = settings.geminiApiKey.trim()
        val primaryModel = settings.selectedCloudModel.trim().ifEmpty { "gemini-3.8-flash" }

        if (apiKey.isEmpty()) {
            return@withContext AiProviderResult.Unavailable("Gemini Cloud", "No Gemini API key configured.")
        }

        val modelsToTry = buildList {
            add(primaryModel)
            freeFallbackChain.forEach { if (it != primaryModel) add(it) }
        }

        var lastError: AiProviderResult = AiProviderResult.Failure("Gemini", "Unable to reach Gemini API.")
        for (model in modelsToTry) {
            val result = runFunctionCallingConversation(apiKey, model, request)
            if (result is AiProviderResult.Success) return@withContext result
            lastError = result
            // Only fall back to next free model on 404 (model unavailable) or 429 (per-model RPM limit)
            val shouldFallback = result is AiProviderResult.RateLimited ||
                (result is AiProviderResult.Failure && (result.message.contains("404") || result.message.contains("not found", true)))
            if (!shouldFallback) break
        }
        lastError
    }

    suspend fun testConnection(): String {
        val testReq = AiRequest(
            userMessage = "Reply with only: Systems operational, sir.",
            history = emptyList(),
            memorySummary = "",
            detectedLanguage = JarvisLanguage.ENGLISH,
            maxTokens = 40
        )
        return when (val res = generate(testReq)) {
            is AiProviderResult.Success -> "Connected to ${res.providerName} (${res.modelName}): \"${res.replyText}\""
            is AiProviderResult.RateLimited -> "Rate limited: ${res.detail}"
            is AiProviderResult.Unavailable -> "Not ready: ${res.reason}"
            is AiProviderResult.Failure -> "Failed: ${res.message}"
        }
    }

    private suspend fun runFunctionCallingConversation(
        apiKey: String,
        model: String,
        request: AiRequest
    ): AiProviderResult {
        val contents = JSONArray()
        request.history.takeLast(8).forEach { turn ->
            contents.put(
                JSONObject().apply {
                    put("role", if (turn.isUser) "user" else "model")
                    put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
                }
            )
        }
        contents.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", request.userMessage)))
            }
        )

        val toolsPayload = JarvisToolSchemas.buildGeminiToolsPayload()
        val executedPills = mutableListOf<ExecutedToolPill>()
        var neededPermId: String? = null

        // Up to 2 rounds of automatic function calling
        for (round in 0 until 2) {
            val payload = JSONObject().apply {
                put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", request.buildSystemPrompt()))))
                put("contents", contents)
                put("tools", toolsPayload)
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.65)
                    put("maxOutputTokens", request.maxTokens)
                })
            }

            val httpReq = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
                .addHeader("x-goog-api-key", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            val respJson: JSONObject = try {
                httpClient.newCall(httpReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    when (resp.code) {
                        in 200..299 -> JSONObject(body)
                        429 -> return AiProviderResult.RateLimited("Gemini ($model)", "Free-tier rate limit reached (HTTP 429).")
                        401, 403 -> return AiProviderResult.Failure("Gemini ($model)", "API key rejected (HTTP ${resp.code}). Verify key in Settings → Brain.")
                        else -> {
                            val errMsg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull().orEmpty().ifEmpty { "HTTP ${resp.code}" }
                            return AiProviderResult.Failure("Gemini ($model)", "Gemini API error (${resp.code}): $errMsg")
                        }
                    }
                }
            } catch (e: Exception) {
                return AiProviderResult.Failure("Gemini ($model)", "Network error contacting Gemini: ${e.localizedMessage ?: "connection failed"}")
            }

            val modelContent = respJson.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")
                ?: return AiProviderResult.Failure("Gemini ($model)", "Gemini returned an empty candidate.")

            val parts = modelContent.optJSONArray("parts") ?: JSONArray()
            val functionCalls = mutableListOf<Pair<String, JSONObject>>()
            val textParts = StringBuilder()

            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val fc = part.optJSONObject("functionCall")
                if (fc != null) {
                    val fnName = fc.optString("name").trim()
                    val fnArgs = fc.optJSONObject("args") ?: JSONObject()
                    if (fnName.isNotEmpty()) functionCalls.add(fnName to fnArgs)
                }
                val t = part.optString("text").trim()
                if (t.isNotEmpty()) {
                    if (textParts.isNotEmpty()) textParts.append("\n")
                    textParts.append(t)
                }
            }

            if (functionCalls.isEmpty()) {
                val finalReply = textParts.toString().trim()
                if (finalReply.isEmpty()) return AiProviderResult.Failure("Gemini ($model)", "Empty reply from Gemini.")
                val parsed = ActionProposalParser.extract(finalReply)
                return AiProviderResult.Success(
                    replyText = parsed.cleanText,
                    layer = ExecutionLayer.CLOUD_AI,
                    providerName = "Gemini",
                    modelName = model,
                    isOffline = false,
                    proposedCommand = parsed.proposedCommand,
                    executedTools = executedPills.toList(),
                    requiredPermissionId = neededPermId
                )
            }

            // Append model's functionCall turn to history
            contents.put(modelContent)

            // Execute all requested Android tools natively!
            val functionResponseParts = JSONArray()
            for ((fnName, fnArgs) in functionCalls) {
                val execResult = toolRegistry.execute(fnName, fnArgs)
                executedPills.add(ExecutedToolPill(execResult.toolName, execResult.pillLabel, execResult.success))
                if (execResult.permissionId != null) neededPermId = execResult.permissionId

                functionResponseParts.put(
                    JSONObject().put(
                        "functionResponse",
                        JSONObject().apply {
                            put("name", fnName)
                            put("response", JSONObject().apply {
                                put("success", execResult.success)
                                put("result", execResult.output)
                            })
                        }
                    )
                )
            }

            contents.put(JSONObject().apply {
                put("role", "user")
                put("parts", functionResponseParts)
            })
        }

        val fallbackSummary = if (executedPills.isNotEmpty()) {
            "Done, sir: ${executedPills.joinToString(", ") { it.label }}."
        } else {
            "Completed."
        }
        return AiProviderResult.Success(
            replyText = fallbackSummary,
            layer = ExecutionLayer.CLOUD_AI,
            providerName = "Gemini",
            modelName = model,
            isOffline = false,
            executedTools = executedPills.toList(),
            requiredPermissionId = neededPermId
        )
    }
}

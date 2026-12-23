package com.jarvis.redesigned.core.ai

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
    private val preferences: JarvisPreferences
) : AiProvider {

    override val providerId: String = "openai_compatible"
    override val layer: ExecutionLayer = ExecutionLayer.CLOUD_AI

    suspend fun testConnection(): String {
        val testReq = AiRequest(
            userMessage = "Reply with only: Connected.",
            history = emptyList(),
            memorySummary = "",
            detectedLanguage = JarvisLanguage.ENGLISH,
            maxTokens = 32
        )
        return when (val res = generate(testReq)) {
            is AiProviderResult.Success -> "Success: Connected to ${res.providerName} (${res.modelName})."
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
            return@withContext AiProviderResult.Unavailable(
                providerName = providerLabel,
                reason = "Base URL or Model ID is missing in Settings."
            )
        }

        val messages = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", request.buildSystemPrompt())
                }
            )
            request.history.takeLast(8).forEach { turn ->
                put(
                    JSONObject().apply {
                        put("role", if (turn.isUser) "user" else "assistant")
                        put("content", turn.text)
                    }
                )
            }
            put(
                JSONObject().apply {
                    put("role", "user")
                    put("content", request.userMessage)
                }
            )
        }

        val payload = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", 0.65)
            put("max_tokens", request.maxTokens)
        }

        val endpoint = if (baseUrl.endsWith("/chat/completions")) baseUrl else "$baseUrl/chat/completions"
        val builder = Request.Builder()
            .url(endpoint)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))

        if (apiKey.isNotEmpty()) {
            builder.addHeader("Authorization", "Bearer $apiKey")
        }

        try {
            httpClient.newCall(builder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                when (resp.code) {
                    in 200..299 -> {
                        val json = JSONObject(body)
                        val text = json.optJSONArray("choices")
                            ?.optJSONObject(0)
                            ?.optJSONObject("message")
                            ?.optString("content")
                            .orEmpty()
                            .trim()

                        if (text.isEmpty()) {
                            return@withContext AiProviderResult.Failure(
                                providerName = providerLabel,
                                message = "Provider returned an empty response."
                            )
                        }

                        val parsed = ActionProposalParser.extract(text)
                        AiProviderResult.Success(
                            replyText = parsed.cleanText,
                            layer = ExecutionLayer.CLOUD_AI,
                            providerName = providerLabel,
                            modelName = model,
                            isOffline = false,
                            proposedCommand = parsed.proposedCommand
                        )
                    }
                    429 -> AiProviderResult.RateLimited(
                        providerName = providerLabel,
                        detail = "Provider rate limit or quota exceeded (HTTP 429)."
                    )
                    401, 403 -> AiProviderResult.Failure(
                        providerName = providerLabel,
                        message = "Authentication failed (HTTP ${resp.code}). Check your API key."
                    )
                    else -> AiProviderResult.Failure(
                        providerName = providerLabel,
                        message = "$providerLabel error (HTTP ${resp.code})."
                    )
                }
            }
        } catch (e: Exception) {
            AiProviderResult.Failure(
                providerName = providerLabel,
                message = "Network error contacting $providerLabel: ${e.localizedMessage ?: "failed"}"
            )
        }
    }
}

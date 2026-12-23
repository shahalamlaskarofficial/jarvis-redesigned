package com.jarvis.redesigned.core.ai

import com.jarvis.redesigned.core.engine.ExecutionLayer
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
class GeminiCloudProvider @Inject constructor(
    private val httpClient: OkHttpClient,
    private val preferences: JarvisPreferences
) : AiProvider {

    override val providerId: String = "gemini_cloud"
    override val layer: ExecutionLayer = ExecutionLayer.CLOUD_AI

    override suspend fun generate(request: AiRequest): AiProviderResult = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val apiKey = settings.geminiApiKey.trim()
        val primaryModel = settings.selectedCloudModel.trim().ifEmpty { "gemini-2.5-flash" }

        if (apiKey.isEmpty()) {
            return@withContext AiProviderResult.Unavailable(
                providerName = "Gemini Cloud",
                reason = "No Gemini API key configured in Settings."
            )
        }

        val firstAttempt = callModel(apiKey, primaryModel, request)
        if (firstAttempt is AiProviderResult.Failure && firstAttempt.message.contains("404") && primaryModel != "gemini-2.0-flash") {
            return@withContext callModel(apiKey, "gemini-2.0-flash", request)
        }
        firstAttempt
    }

    suspend fun testConnection(): String {
        val testReq = AiRequest(
            userMessage = "Reply with only: Connected.",
            history = emptyList(),
            memorySummary = "",
            detectedLanguage = com.jarvis.redesigned.core.language.JarvisLanguage.ENGLISH,
            maxTokens = 32
        )
        return when (val res = generate(testReq)) {
            is AiProviderResult.Success -> "Success: Connected to ${res.providerName} (${res.modelName})."
            is AiProviderResult.RateLimited -> "Rate limited: ${res.detail}"
            is AiProviderResult.Unavailable -> "Not ready: ${res.reason}"
            is AiProviderResult.Failure -> "Failed: ${res.message}"
        }
    }

    private fun callModel(apiKey: String, model: String, request: AiRequest): AiProviderResult {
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

        val payload = JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", request.buildSystemPrompt()))
                )
            )
            put("contents", contents)
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.65)
                    put("maxOutputTokens", request.maxTokens)
                }
            )
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        val httpReq = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        return try {
            httpClient.newCall(httpReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                when (resp.code) {
                    in 200..299 -> {
                        val json = JSONObject(body)
                        val text = json.optJSONArray("candidates")
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")
                            ?.optJSONObject(0)
                            ?.optString("text")
                            .orEmpty()
                            .trim()

                        if (text.isEmpty()) {
                            return AiProviderResult.Failure(
                                providerName = "Gemini ($model)",
                                message = "Gemini returned an empty response."
                            )
                        }

                        val parsed = ActionProposalParser.extract(text)
                        AiProviderResult.Success(
                            replyText = parsed.cleanText,
                            layer = ExecutionLayer.CLOUD_AI,
                            providerName = "Gemini",
                            modelName = model,
                            isOffline = false,
                            proposedCommand = parsed.proposedCommand
                        )
                    }
                    429 -> AiProviderResult.RateLimited(
                        providerName = "Gemini ($model)",
                        detail = "Free-tier rate limit or quota reached (HTTP 429)."
                    )
                    401, 403 -> AiProviderResult.Failure(
                        providerName = "Gemini ($model)",
                        message = "API key rejected (HTTP ${resp.code}). Verify your key in Settings."
                    )
                    else -> {
                        val errMsg = runCatching {
                            JSONObject(body).optJSONObject("error")?.optString("message")
                        }.getOrNull().orEmpty().ifEmpty { "HTTP ${resp.code}" }
                        AiProviderResult.Failure(
                            providerName = "Gemini ($model)",
                            message = "Gemini API error (${resp.code}): $errMsg"
                        )
                    }
                }
            }
        } catch (e: Exception) {
            AiProviderResult.Failure(
                providerName = "Gemini ($model)",
                message = "Network error contacting Gemini: ${e.localizedMessage ?: "connection failed"}"
            )
        }
    }
}

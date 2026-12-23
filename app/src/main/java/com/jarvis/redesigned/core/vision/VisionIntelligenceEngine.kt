package com.jarvis.redesigned.core.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class VisionAnalysisResult(
    val sourceLabel: String,
    val ocrText: String = "",
    val objectLabels: List<String> = emptyList(),
    val faceSummary: String = "",
    val vqaAnswer: String = "",
    val bitmapPreview: Bitmap? = null
)

@Singleton
class VisionIntelligenceEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: OkHttpClient,
    private val preferences: JarvisPreferences
) {
    fun decodeUriToBitmap(uri: Uri): Bitmap? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return null
                scaleDown(raw, 1280)
            }
        }.getOrNull()
    }

    suspend fun analyzeBitmapOffline(
        bitmap: Bitmap,
        sourceLabel: String,
        allowFaceDetection: Boolean
    ): VisionAnalysisResult = withContext(Dispatchers.Default) {
        val scaled = scaleDown(bitmap, 1280)
        val inputImage = InputImage.fromBitmap(scaled, 0)

        val ocr = runOcr(inputImage)
        val labels = runObjectLabeling(inputImage)
        val faceInfo = if (allowFaceDetection) {
            runFaceDetection(inputImage)
        } else {
            "Face analysis skipped (enable Face Detection Consent to analyze faces)."
        }

        VisionAnalysisResult(
            sourceLabel = sourceLabel,
            ocrText = ocr,
            objectLabels = labels,
            faceSummary = faceInfo,
            bitmapPreview = scaled
        )
    }

    suspend fun answerVisualQuestion(
        bitmap: Bitmap,
        question: String,
        offlineResult: VisionAnalysisResult
    ): String = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val apiKey = settings.geminiApiKey.trim()
        val model = settings.selectedCloudModel.trim().ifEmpty { "gemini-2.5-flash" }

        if (!settings.cloudEnabled || apiKey.isEmpty()) {
            return@withContext buildString {
                appendLine("Offline Visual Summary (add a free Gemini key in Settings → AI for deep multimodal VQA):")
                if (offlineResult.objectLabels.isNotEmpty()) appendLine("• Objects: ${offlineResult.objectLabels.joinToString(", ")}")
                if (offlineResult.ocrText.isNotBlank()) appendLine("• OCR Text: ${offlineResult.ocrText.take(400)}")
                if (offlineResult.faceSummary.isNotBlank()) append("• Faces: ${offlineResult.faceSummary}")
            }.trim()
        }

        val scaled = scaleDown(bitmap, 960)
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

        val parts = JSONArray().apply {
            put(JSONObject().put("text", question.ifBlank { "Describe this image clearly and highlight any text or important objects." }))
            put(JSONObject().put("inline_data", JSONObject().apply {
                put("mime_type", "image/jpeg")
                put("data", b64)
            }))
        }
        val payload = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", parts)))

        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        try {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext "Cloud Vision returned HTTP ${resp.code}. Offline OCR & object labels remain available above."
                val text = JSONObject(resp.body?.string().orEmpty())
                    .optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)
                    ?.optString("text").orEmpty().trim()
                text.ifEmpty { "No visual answer returned." }
            }
        } catch (e: Exception) {
            "Vision VQA network error: ${e.localizedMessage ?: "offline"}"
        }
    }

    private suspend fun runOcr(image: InputImage): String = suspendCancellableCoroutine { cont ->
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
            .addOnSuccessListener { cont.resume(it.text.trim()) }
            .addOnFailureListener { cont.resume("") }
    }

    private suspend fun runObjectLabeling(image: InputImage): List<String> = suspendCancellableCoroutine { cont ->
        ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS).process(image)
            .addOnSuccessListener { labels ->
                cont.resume(labels.sortedByDescending { it.confidence }.take(8).map { "${it.text} (${(it.confidence * 100).toInt()}%)" })
            }
            .addOnFailureListener { cont.resume(emptyList()) }
    }

    private suspend fun runFaceDetection(image: InputImage): String = suspendCancellableCoroutine { cont ->
        val opts = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .build()
        FaceDetection.getClient(opts).process(image)
            .addOnSuccessListener { faces ->
                if (faces.isEmpty()) cont.resume("No faces detected.")
                else {
                    val details = faces.mapIndexed { idx, f ->
                        val smile = f.smilingProbability?.let { "${(it * 100).toInt()}% smiling" } ?: "neutral"
                        "Face ${idx + 1}: $smile"
                    }.joinToString(" · ")
                    cont.resume("${faces.size} face(s) detected ($details) — processed 100% on-device.")
                }
            }
            .addOnFailureListener { cont.resume("Face detection unavailable.") }
    }

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        return Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
    }
}

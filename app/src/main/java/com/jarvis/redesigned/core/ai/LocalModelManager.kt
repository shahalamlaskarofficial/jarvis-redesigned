package com.jarvis.redesigned.core.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class InstalledLocalModel(
    val name: String,
    val filePath: String,
    val sizeMb: Long
)

data class ModelCatalogEntry(
    val id: String,
    val displayName: String,
    val fileName: String,
    val minRamGb: Int,
    val description: String,
    val notes: String
)

sealed class ModelTransferState {
    data object Idle : ModelTransferState()
    data class InProgress(val label: String, val progressPercent: Int) : ModelTransferState()
    data class Completed(val message: String) : ModelTransferState()
    data class Error(val message: String) : ModelTransferState()
}

@Singleton
class LocalModelManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: OkHttpClient,
    private val preferences: JarvisPreferences
) {
    private val modelsDir: File
        get() = File(context.filesDir, "models").apply { if (!exists()) mkdirs() }

    private val _transferState = MutableStateFlow<ModelTransferState>(ModelTransferState.Idle)
    val transferState: StateFlow<ModelTransferState> = _transferState.asStateFlow()

    val recommendedCatalog: List<ModelCatalogEntry> = listOf(
        ModelCatalogEntry(
            id = "gemma3-1b-litert",
            displayName = "Gemma 3 1B IT (LiteRT .task)",
            fileName = "gemma3-1b-it-int4.task",
            minRamGb = 4,
            description = "Compact 4-bit quantized on-device model ideal for 4 GB+ Android phones.",
            notes = "Import a downloaded .task file from device storage or paste a direct HTTPS mirror URL."
        ),
        ModelCatalogEntry(
            id = "gemma-2b-it-cpu",
            displayName = "Gemma 2B IT (MediaPipe .bin)",
            fileName = "gemma-2b-it-cpu-int4.bin",
            minRamGb = 6,
            description = "Balanced offline reasoning and text summarization for 6 GB+ RAM devices.",
            notes = "Supports MediaPipe Tasks GenAI CPU/GPU delegates."
        ),
        ModelCatalogEntry(
            id = "qwen25-1.5b-litert",
            displayName = "Qwen 2.5 1.5B (LiteRT .task)",
            fileName = "qwen2.5-1.5b-instruct-int4.task",
            minRamGb = 6,
            description = "Strong multilingual offline performance including South Asian languages.",
            notes = "Import .task bundle directly into JARVIS local vault."
        )
    )

    fun listInstalledModels(): List<InstalledLocalModel> {
        return modelsDir.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".task") || it.name.endsWith(".bin") || it.name.endsWith(".litertlm")) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                InstalledLocalModel(
                    name = file.name,
                    filePath = file.absolutePath,
                    sizeMb = (file.length() / (1024L * 1024L)).coerceAtLeast(1L)
                )
            }
            .orEmpty()
    }

    suspend fun selectModel(model: InstalledLocalModel) {
        preferences.updateLocalModel(model.name, model.filePath)
    }

    suspend fun deleteModel(model: InstalledLocalModel): Boolean = withContext(Dispatchers.IO) {
        val file = File(model.filePath)
        val deleted = if (file.exists()) file.delete() else true
        if (deleted) {
            val remaining = listInstalledModels()
            if (remaining.isEmpty()) {
                preferences.updateLocalModel("Not Installed", "")
            } else {
                preferences.updateLocalModel(remaining.first().name, remaining.first().filePath)
            }
        }
        deleted
    }

    suspend fun importFromUri(uri: Uri): Result<InstalledLocalModel> = withContext(Dispatchers.IO) {
        try {
            val fileName = resolveDisplayName(uri) ?: "imported_model_${System.currentTimeMillis()}.task"
            if (!fileName.endsWith(".task") && !fileName.endsWith(".bin") && !fileName.endsWith(".litertlm")) {
                val msg = "Unsupported file \"$fileName\". Select a LiteRT/MediaPipe .task or .bin model."
                _transferState.value = ModelTransferState.Error(msg)
                return@withContext Result.failure(IllegalArgumentException(msg))
            }

            _transferState.value = ModelTransferState.InProgress("Importing $fileName", 0)
            val destFile = File(modelsDir, fileName)
            val totalBytes = resolveFileSize(uri)

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var copied = 0L
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        copied += read
                        if (totalBytes > 0) {
                            val pct = ((copied * 100) / totalBytes).toInt().coerceIn(0, 100)
                            _transferState.value = ModelTransferState.InProgress("Importing $fileName", pct)
                        }
                    }
                }
            } ?: error("Cannot open selected file stream.")

            val installed = InstalledLocalModel(
                name = destFile.name,
                filePath = destFile.absolutePath,
                sizeMb = (destFile.length() / (1024L * 1024L)).coerceAtLeast(1L)
            )
            preferences.updateLocalModel(installed.name, installed.filePath)
            _transferState.value = ModelTransferState.Completed("Imported ${installed.name} (${installed.sizeMb} MB)")
            Result.success(installed)
        } catch (e: Exception) {
            val msg = "Model import failed: ${e.localizedMessage ?: "unknown error"}"
            _transferState.value = ModelTransferState.Error(msg)
            Result.failure(e)
        }
    }

    suspend fun downloadFromUrl(directUrl: String, targetFileName: String? = null): Result<InstalledLocalModel> =
        withContext(Dispatchers.IO) {
            val url = directUrl.trim()
            if (!url.startsWith("https://")) {
                val msg = "Only secure HTTPS direct model URLs are permitted."
                _transferState.value = ModelTransferState.Error(msg)
                return@withContext Result.failure(IllegalArgumentException(msg))
            }

            val inferredName = targetFileName?.trim()?.takeIf { it.isNotEmpty() }
                ?: url.substringAfterLast('/').substringBefore('?').ifEmpty { "jarvis_local_model.task" }
            val destFile = File(modelsDir, inferredName)
            val tempFile = File(modelsDir, "$inferredName.part")

            try {
                _transferState.value = ModelTransferState.InProgress("Connecting...", 0)
                val req = Request.Builder().url(url).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val msg = "Download failed (HTTP ${resp.code}). Some hosts require browser login—download in browser and use Import Local File."
                        _transferState.value = ModelTransferState.Error(msg)
                        return@withContext Result.failure(IllegalStateException(msg))
                    }
                    val body = resp.body ?: error("Empty download response body.")
                    val total = body.contentLength()
                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var downloaded = 0L
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                                downloaded += read
                                val pct = if (total > 0) ((downloaded * 100) / total).toInt().coerceIn(0, 100) else 0
                                _transferState.value = ModelTransferState.InProgress("Downloading $inferredName", pct)
                            }
                        }
                    }
                }
                if (destFile.exists()) destFile.delete()
                tempFile.renameTo(destFile)

                val installed = InstalledLocalModel(
                    name = destFile.name,
                    filePath = destFile.absolutePath,
                    sizeMb = (destFile.length() / (1024L * 1024L)).coerceAtLeast(1L)
                )
                preferences.updateLocalModel(installed.name, installed.filePath)
                _transferState.value = ModelTransferState.Completed("Downloaded ${installed.name} (${installed.sizeMb} MB)")
                Result.success(installed)
            } catch (e: Exception) {
                if (tempFile.exists()) tempFile.delete()
                val msg = "Download failed: ${e.localizedMessage ?: "network error"}"
                _transferState.value = ModelTransferState.Error(msg)
                Result.failure(e)
            }
        }

    fun resetTransferState() {
        _transferState.value = ModelTransferState.Idle
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }

    private fun resolveFileSize(uri: Uri): Long {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else -1L
            } ?: -1L
    }
}

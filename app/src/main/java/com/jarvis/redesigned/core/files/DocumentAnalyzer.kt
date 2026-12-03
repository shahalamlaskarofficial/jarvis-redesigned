package com.jarvis.redesigned.core.files

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import javax.inject.Inject
import javax.inject.Singleton

data class AnalyzedDocument(
    val fileName: String,
    val fileSizeKb: Long,
    val formatLabel: String,
    val wordCount: Int,
    val lineCount: Int,
    val extractedText: String,
    val offlineSummary: String
)

@Singleton
class DocumentAnalyzer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val textExtensions = setOf(
        "txt", "md", "markdown", "json", "csv", "xml", "html", "htm",
        "kt", "java", "py", "js", "ts", "c", "cpp", "log", "yaml", "yml", "ini", "gradle"
    )

    suspend fun analyze(uri: Uri): Result<AnalyzedDocument> = withContext(Dispatchers.IO) {
        try {
            val fileName = queryDisplayName(uri) ?: "document.txt"
            val sizeBytes = queryFileSize(uri).coerceAtLeast(0L)
            val ext = fileName.substringAfterLast('.', "").lowercase()

            if (ext == "pdf") {
                return@withContext Result.success(analyzePdf(uri, fileName, sizeBytes))
            }

            if (ext.isNotEmpty() && ext !in textExtensions) {
                return@withContext Result.failure(
                    IllegalArgumentException("Unsupported binary format \".$ext\". Supported: TXT, MD, CSV, JSON, Code, and PDF.")
                )
            }

            val content = readBoundedText(uri, maxChars = 16_000)
            val lines = content.lines().filter { it.isNotBlank() }
            val words = content.split(Regex("\\s+")).filter { it.isNotBlank() }

            val summary = buildOfflineSummary(fileName, ext.uppercase().ifEmpty { "TEXT" }, lines, words.size)
            Result.success(
                AnalyzedDocument(
                    fileName = fileName,
                    fileSizeKb = (sizeBytes / 1024L).coerceAtLeast(1L),
                    formatLabel = ext.uppercase().ifEmpty { "TEXT" },
                    wordCount = words.size,
                    lineCount = lines.size,
                    extractedText = content,
                    offlineSummary = summary
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun analyzePdf(uri: Uri, fileName: String, sizeBytes: Long): AnalyzedDocument {
        var pageCount = 0
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pageCount = renderer.pageCount
                }
            }
        }

        // Safely extract readable uncompressed text fragments if present inside PDF stream
        val rawSnippet = readAsciiFragments(uri, maxBytes = 128 * 1024)
        val words = rawSnippet.split(Regex("\\s+")).filter { it.length >= 2 }

        val summary = buildString {
            appendLine("PDF Inspected: $fileName ($pageCount page${if (pageCount == 1) "" else "s"}, ${(sizeBytes / 1024L).coerceAtLeast(1L)} KB)")
            if (words.size >= 15) {
                append("Extracted readable text preview (${words.size} tokens). Tap \"Analyze with AI\" for deep reasoning.")
            } else {
                append("This PDF uses compressed streams or scanned images. Native offline viewer verified $pageCount page(s); export as TXT/Markdown for full offline text extraction.")
            }
        }

        return AnalyzedDocument(
            fileName = fileName,
            fileSizeKb = (sizeBytes / 1024L).coerceAtLeast(1L),
            formatLabel = "PDF ($pageCount pages)",
            wordCount = words.size,
            lineCount = rawSnippet.lines().size,
            extractedText = rawSnippet,
            offlineSummary = summary
        )
    }

    private fun readBoundedText(uri: Uri, maxChars: Int): String {
        val sb = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                val buf = CharArray(2048)
                var read: Int
                while (reader.read(buf).also { read = it } != -1 && sb.length < maxChars) {
                    val allowed = minOf(read, maxChars - sb.length)
                    sb.append(buf, 0, allowed)
                }
            }
        } ?: error("Unable to open document stream.")
        return sb.toString()
    }

    private fun readAsciiFragments(uri: Uri, maxBytes: Int): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
            val buf = ByteArray(maxBytes)
            val count = stream.read(buf)
            if (count > 0) buf.copyOf(count) else ByteArray(0)
        } ?: ByteArray(0)

        val text = String(bytes, Charsets.ISO_8859_1)
        val regex = Regex("\\(([^()]{3,160})\\)")
        val extracted = regex.findAll(text)
            .map { it.groupValues[1].replace(Regex("[^\\x20-\\x7E]"), " ").trim() }
            .filter { it.count { ch -> ch.isLetter() } >= 3 }
            .take(120)
            .joinToString(" ")
        return extracted.take(6000)
    }

    private fun buildOfflineSummary(
        fileName: String,
        format: String,
        nonEmptyLines: List<String>,
        wordCount: Int
    ): String {
        val preview = nonEmptyLines.take(4).joinToString("\n") { "• ${it.take(110)}" }
        return buildString {
            appendLine("File: $fileName [$format] — $wordCount words across ${nonEmptyLines.size} lines.")
            if (preview.isNotBlank()) {
                appendLine("Key opening lines:")
                append(preview)
            }
        }.trim()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }

    private fun queryFileSize(uri: Uri): Long {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getLong(0) else 0L } ?: 0L
    }
}

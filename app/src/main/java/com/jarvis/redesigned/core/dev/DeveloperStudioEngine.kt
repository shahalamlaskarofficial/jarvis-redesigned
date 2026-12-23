package com.jarvis.redesigned.core.dev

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

data class ApiTestResponse(val statusCode: Int, val latencyMs: Long, val responseBody: String, val isSuccess: Boolean)
data class GitHubRepoSummary(val fullName: String, val description: String, val defaultBranch: String, val stars: Int, val language: String)

object StaticCodeReviewer {
    fun reviewCode(code: String): String {
        val lines = code.lines()
        val findings = mutableListOf<String>()

        if (Regex("AIza[0-9A-Za-z_-]{35}|sk-[A-Za-z0-9]{20,}|ghp_[A-Za-z0-9]{20,}").containsMatchIn(code)) {
            findings.add("CRITICAL SECURITY: Possible hardcoded API key or token detected. Move to Keystore/Secrets.")
        }
        if (code.contains("!!") && !code.contains("Test")) {
            findings.add("NULL SAFETY: Avoid non-null assertion (!!) in production Kotlin; prefer safe calls (?.) or ?: fallbacks.")
        }
        if (code.contains("http://") && !code.contains("localhost") && !code.contains("127.0.0.1")) {
            findings.add("NETWORK SECURITY: Cleartext HTTP URL found. Use HTTPS to comply with Android security policies.")
        }
        if (code.contains("Thread.sleep(")) {
            findings.add("PERFORMANCE: Thread.sleep() blocks threads. Use Kotlin coroutines delay() instead.")
        }
        if (code.contains("GlobalScope.")) {
            findings.add("ARCHITECTURE: Avoid GlobalScope; bind coroutines to viewModelScope or lifecycleScope.")
        }
        val openBraces = code.count { it == '{' }
        val closeBraces = code.count { it == '}' }
        if (openBraces != closeBraces) {
            findings.add("SYNTAX BUG: Unbalanced braces ($openBraces open vs $closeBraces close).")
        }

        return buildString {
            appendLine("Static Code Review (${lines.size} lines analyzed):")
            if (findings.isEmpty()) append("• No obvious security, null-safety, or syntax defects detected.")
            else findings.forEach { appendLine("• $it") }
        }.trim()
    }

    fun terminalCheatSheet(query: String): String {
        val q = query.lowercase()
        val entries = listOf(
            "git" to "Git Essentials:\n• git status\n• git add -A && git commit -m \"msg\" && git push\n• git pull --rebase origin main\n• git log --oneline -n 10",
            "gradle" to "Gradle Android CI:\n• gradle testDebugUnitTest --stacktrace\n• gradle assembleDebug\n• gradle assembleRelease\n• gradle lintDebug",
            "termux" to "Termux on Android:\n• termux-setup-storage\n• pkg update && pkg install git python openssh\n• unzip -o file.zip",
            "python" to "Python & Jupyter:\n• python3 -m venv .venv && source .venv/bin/activate\n• pip install -r requirements.txt",
            "adb" to "ADB & Shizuku:\n• adb devices\n• adb logcat *:E\n• adb install -r app-debug.apk"
        )
        return entries.firstOrNull { q.contains(it.first) }?.second ?: entries.joinToString("\n\n") { it.second }
    }
}

@Singleton
class DeveloperStudioEngine @Inject constructor(
    private val httpClient: OkHttpClient,
    private val preferences: JarvisPreferences
) {
    suspend fun executeApiRequest(method: String, rawUrl: String, headersText: String, bodyText: String): ApiTestResponse = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (!url.startsWith("https://")) {
            return@withContext ApiTestResponse(0, 0, "Only HTTPS URLs are permitted by Android Network Security config.", false)
        }
        val startNs = System.nanoTime()
        try {
            val builder = Request.Builder().url(url)
            headersText.lines().forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    val k = line.substring(0, idx).trim()
                    val v = line.substring(idx + 1).trim()
                    if (k.isNotEmpty()) builder.addHeader(k, v)
                }
            }
            val reqBody = bodyText.toRequestBody("application/json; charset=utf-8".toMediaType())
            when (method.uppercase()) {
                "POST" -> builder.post(reqBody)
                "PUT" -> builder.put(reqBody)
                "PATCH" -> builder.patch(reqBody)
                "DELETE" -> if (bodyText.isNotBlank()) builder.delete(reqBody) else builder.delete()
                else -> builder.get()
            }
            httpClient.newCall(builder.build()).execute().use { resp ->
                val latency = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                val formatted = formatJsonIfPossible(resp.body?.string().orEmpty()).take(4000)
                ApiTestResponse(resp.code, latency, formatted.ifBlank { "(Empty response body)" }, resp.isSuccessful)
            }
        } catch (e: Exception) {
            val latency = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            ApiTestResponse(0, latency, "Request failed: ${e.localizedMessage ?: "network error"}", false)
        }
    }

    suspend fun fetchGitHubRepos(usernameOverride: String = ""): Result<List<GitHubRepoSummary>> = withContext(Dispatchers.IO) {
        runCatching {
            val s = preferences.settingsFlow.first()
            val user = usernameOverride.trim().ifBlank { s.githubUsername.trim() }
            require(user.isNotBlank()) { "Enter a GitHub username first." }
            val reqBuilder = Request.Builder()
                .url("https://api.github.com/users/$user/repos?sort=updated&per_page=10")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "JARVIS-Redesigned/5.0")
            if (s.githubToken.isNotBlank()) reqBuilder.header("Authorization", "Bearer ${s.githubToken}")
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) error("GitHub API returned HTTP ${resp.code}")
                val arr = JSONArray(resp.body?.string().orEmpty())
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    GitHubRepoSummary(
                        fullName = o.optString("full_name"),
                        description = o.optString("description").takeIf { it != "null" }.orEmpty().ifBlank { "No description" },
                        defaultBranch = o.optString("default_branch", "main"),
                        stars = o.optInt("stargazers_count", 0),
                        language = o.optString("language").takeIf { it != "null" }.orEmpty().ifBlank { "Code" }
                    )
                }
            }
        }
    }

    suspend fun checkGitHubActionsStatus(repoFullName: String): String = withContext(Dispatchers.IO) {
        runCatching {
            val s = preferences.settingsFlow.first()
            val reqBuilder = Request.Builder()
                .url("https://api.github.com/repos/$repoFullName/actions/runs?per_page=5")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "JARVIS-Redesigned/5.0")
            if (s.githubToken.isNotBlank()) reqBuilder.header("Authorization", "Bearer ${s.githubToken}")
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching "GitHub Actions API HTTP ${resp.code}."
                val runs = JSONObject(resp.body?.string().orEmpty()).optJSONArray("workflow_runs")
                    ?: return@runCatching "No workflow runs found for $repoFullName."
                if (runs.length() == 0) return@runCatching "No workflow runs found for $repoFullName."
                buildString {
                    appendLine("Recent CI Runs for $repoFullName:")
                    for (i in 0 until runs.length()) {
                        val r = runs.getJSONObject(i)
                        val name = r.optString("name", "Workflow")
                        val status = r.optString("conclusion").takeIf { it != "null" && it.isNotBlank() } ?: r.optString("status", "running")
                        appendLine("• #${i + 1} $name — ${status.uppercase()}")
                    }
                }.trim()
            }
        }.getOrElse { "Failed checking Actions: ${it.localizedMessage}" }
    }

    private fun formatJsonIfPossible(raw: String): String {
        val t = raw.trim()
        return when {
            t.startsWith("{") -> runCatching { JSONObject(t).toString(2) }.getOrDefault(raw)
            t.startsWith("[") -> runCatching { JSONArray(t).toString(2) }.getOrDefault(raw)
            else -> raw
        }
    }
}

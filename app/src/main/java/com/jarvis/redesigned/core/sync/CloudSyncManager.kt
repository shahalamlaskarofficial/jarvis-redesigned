package com.jarvis.redesigned.core.sync

import com.jarvis.redesigned.BuildConfig
import com.jarvis.redesigned.core.security.SecureVault
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.dao.TaskDao
import com.jarvis.redesigned.data.local.dao.UserProfileDao
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.data.local.entity.TaskEntity
import com.jarvis.redesigned.data.local.entity.UserProfileEntity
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
class CloudSyncManager @Inject constructor(
    private val memoryDao: MemoryDao,
    private val taskDao: TaskDao,
    private val profileDao: UserProfileDao,
    private val secureVault: SecureVault,
    private val preferences: JarvisPreferences,
    private val httpClient: OkHttpClient
) {
    suspend fun exportFullBackupJson(): String {
        val memories = memoryDao.observeAll().first()
        val tasks = taskDao.getAllSnapshot()
        val profiles = profileDao.observeAll().first()

        val root = JSONObject().apply {
            put("app", "JARVIS-Redesigned")
            put("version", BuildConfig.VERSION_NAME)
            put("exportedAt", System.currentTimeMillis())

            val memArr = JSONArray()
            memories.forEach { m ->
                val plainValue = if (m.isEncrypted) secureVault.decryptString(m.value) else m.value
                memArr.put(JSONObject().apply {
                    put("profileId", m.profileId)
                    put("key", m.key)
                    put("value", plainValue)
                    put("category", m.category)
                })
            }
            put("memories", memArr)

            val taskArr = JSONArray()
            tasks.forEach { t ->
                taskArr.put(JSONObject().apply {
                    put("profileId", t.profileId)
                    put("title", t.title)
                    put("details", t.details)
                    put("priority", t.priority)
                    put("status", t.status)
                })
            }
            put("tasks", taskArr)

            val profArr = JSONArray()
            profiles.forEach { p ->
                profArr.put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("roleLabel", p.roleLabel)
                    put("preferredPersonality", p.preferredPersonality)
                })
            }
            put("profiles", profArr)
        }
        return root.toString(2)
    }

    suspend fun importBackupJson(jsonText: String): Result<String> = runCatching {
        val root = JSONObject(jsonText.trim())
        val settings = preferences.settingsFlow.first()
        var memCount = 0
        var taskCount = 0

        root.optJSONArray("profiles")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                profileDao.upsert(UserProfileEntity(o.getString("id"), o.getString("name"), o.optString("roleLabel", "Personal"), o.optString("preferredPersonality", "CLASSIC_JARVIS")))
            }
        }
        root.optJSONArray("memories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val rawVal = o.getString("value")
                val encrypt = settings.encryptNewMemories && secureVault.isKeystoreReady()
                memoryDao.upsert(MemoryEntity(
                    profileId = o.optString("profileId", "default"),
                    key = o.getString("key"),
                    value = if (encrypt) secureVault.encryptString(rawVal) else rawVal,
                    category = o.optString("category", "General"),
                    isEncrypted = encrypt
                ))
                memCount++
            }
        }
        root.optJSONArray("tasks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                taskDao.upsert(TaskEntity(
                    profileId = o.optString("profileId", "default"),
                    title = o.getString("title"),
                    details = o.optString("details", ""),
                    priority = o.optString("priority", "MEDIUM"),
                    status = o.optString("status", "PENDING")
                ))
                taskCount++
            }
        }
        "Restored $memCount memories and $taskCount tasks."
    }

    suspend fun pushCloudSyncToGitHubGist(): String = withContext(Dispatchers.IO) {
        val s = preferences.settingsFlow.first()
        val token = s.githubToken.trim()
        if (token.isEmpty()) return@withContext "Add a GitHub PAT (gist scope) in Tools → Dev Lab to enable free Cloud Sync."
        val payload = JSONObject().apply {
            put("description", "JARVIS Redesigned Private Cloud Sync Backup")
            put("public", false)
            put("files", JSONObject().put("jarvis_backup.json", JSONObject().put("content", exportFullBackupJson())))
        }
        val gistId = s.syncGistId.trim()
        val endpoint = if (gistId.isNotEmpty()) "https://api.github.com/gists/$gistId" else "https://api.github.com/gists"
        val reqBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val reqBuilder = Request.Builder().url(endpoint).addHeader("Authorization", "Bearer $token").addHeader("Accept", "application/vnd.github+json").addHeader("User-Agent", "JARVIS-Redesigned/5.0")
        val req = if (gistId.isNotEmpty()) reqBuilder.patch(reqBody).build() else reqBuilder.post(reqBody).build()
        runCatching {
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@runCatching "Cloud Sync failed (HTTP ${resp.code})."
                val newId = JSONObject(body).optString("id")
                if (newId.isNotBlank()) preferences.updateSyncGistId(newId)
                "Cloud Sync complete! Private GitHub Gist ID: $newId"
            }
        }.getOrElse { "Cloud Sync error: ${it.localizedMessage}" }
    }

    suspend fun pullCloudSyncFromGitHubGist(): String = withContext(Dispatchers.IO) {
        val s = preferences.settingsFlow.first()
        val token = s.githubToken.trim()
        val gistId = s.syncGistId.trim()
        if (token.isEmpty() || gistId.isEmpty()) return@withContext "Push a Cloud Sync backup first or configure your GitHub PAT & Gist ID."
        val req = Request.Builder().url("https://api.github.com/gists/$gistId").addHeader("Authorization", "Bearer $token").addHeader("Accept", "application/vnd.github+json").addHeader("User-Agent", "JARVIS-Redesigned/5.0").build()
        runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching "Pull failed (HTTP ${resp.code})."
                val content = JSONObject(resp.body?.string().orEmpty()).optJSONObject("files")?.optJSONObject("jarvis_backup.json")?.optString("content").orEmpty()
                if (content.isBlank()) return@runCatching "Backup file missing in Gist."
                importBackupJson(content).getOrElse { "Restore parse error: ${it.localizedMessage}" }
            }
        }.getOrElse { "Pull failed: ${it.localizedMessage}" }
    }

    suspend fun checkForUpdates(): String = withContext(Dispatchers.IO) {
        val s = preferences.settingsFlow.first()
        val user = s.githubUsername.trim().ifBlank { "shahalamlaskarofficial" }
        val req = Request.Builder().url("https://api.github.com/repos/$user/jarvis-redesigned/releases/latest").addHeader("Accept", "application/vnd.github+json").addHeader("User-Agent", "JARVIS-Redesigned/5.0").build()
        runCatching {
            httpClient.newCall(req).execute().use { resp ->
                when (resp.code) {
                    in 200..299 -> "Installed: v${BuildConfig.VERSION_NAME} · Latest Release: ${JSONObject(resp.body?.string().orEmpty()).optString("tag_name", BuildConfig.VERSION_NAME)}"
                    404 -> "Installed: v${BuildConfig.VERSION_NAME} (Up to date — no newer GitHub Release published)."
                    else -> "Update check returned HTTP ${resp.code}."
                }
            }
        }.getOrElse { "Update check skipped (offline)." }
    }
}

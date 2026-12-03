package com.jarvis.redesigned.core.briefing

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jarvis.redesigned.core.notifications.NotificationStore
import com.jarvis.redesigned.core.permissions.PermissionManager
import com.jarvis.redesigned.core.telemetry.DeviceTelemetryProvider
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DailyBriefingEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val telemetryProvider: DeviceTelemetryProvider,
    private val preferences: JarvisPreferences,
    private val memoryDao: MemoryDao,
    private val permissionManager: PermissionManager,
    private val httpClient: OkHttpClient
) {
    suspend fun generateBriefing(): String {
        val settings = preferences.settingsFlow.first()
        val telemetry = telemetryProvider.snapshot()
        val memories = memoryDao.observeAll().first()

        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greeting = when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..20 -> "Good evening"
            else -> "Late-night briefing"
        }

        val now = Date()
        val timeText = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        val dateText = SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(now)

        val city = settings.briefingCity.ifBlank {
            memories.firstOrNull {
                it.key.equals("city", ignoreCase = true) || it.key.equals("location", ignoreCase = true)
            }?.value.orEmpty()
        }

        val weatherLine = if (telemetry.isOnline && city.isNotBlank()) {
            fetchFreeWeatherSummary(city)
        } else if (city.isBlank()) {
            "Weather: Set a city in Settings or say \"remember city is [your city]\" for live free weather."
        } else {
            "Weather: Offline (cached briefing active)."
        }

        val scheduleItems = memories.filter {
            it.category.equals("Schedule", ignoreCase = true) ||
                it.key.lowercase().contains("exam") ||
                it.key.lowercase().contains("meeting") ||
                it.key.lowercase().contains("task") ||
                it.key.lowercase().contains("todo")
        }.take(4)

        val notifSummary = if (permissionManager.isNotificationListenerEnabled()) {
            NotificationStore.formatSummary(limit = 3)
        } else {
            "Smart Notifications not enabled (grant Notification Access in System Monitor to include them)."
        }

        return buildString {
            appendLine("$greeting. It is $timeText on $dateText.")
            appendLine("• Mode: ${settings.assistantMode.displayName} · Battery: ${telemetry.batteryPercent}% (${if (telemetry.isCharging) "Charging" else "On battery"}) · ${telemetry.networkLabel}")
            appendLine("• $weatherLine")
            if (scheduleItems.isNotEmpty()) {
                appendLine("• Schedule & Tasks from Memory:")
                scheduleItems.forEach { appendLine("  - ${it.key}: ${it.value}") }
            } else {
                appendLine("• Stored Memories: ${memories.size} total item(s) in vault.")
            }
            append("• $notifSummary")
        }.trim()
    }

    fun scheduleDailyReminder(enable: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enable) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val req = PeriodicWorkRequestBuilder<DailyBriefingWorker>(24, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    private suspend fun fetchFreeWeatherSummary(city: String): String = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(city.trim(), "UTF-8")
            val geoReq = Request.Builder()
                .url("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1")
                .build()
            val (lat, lon, resolvedName) = httpClient.newCall(geoReq).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext "Weather unavailable right now."
                val results = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results")
                    ?: return@withContext "Weather: City \"$city\" not found."
                val first = results.optJSONObject(0) ?: return@withContext "Weather: City \"$city\" not found."
                Triple(first.getDouble("latitude"), first.getDouble("longitude"), first.optString("name", city))
            }

            val wxReq = Request.Builder()
                .url("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,wind_speed_10m")
                .build()
            httpClient.newCall(wxReq).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext "Weather lookup failed (HTTP ${resp.code})."
                val cur = JSONObject(resp.body?.string().orEmpty()).optJSONObject("current")
                    ?: return@withContext "Weather data unavailable."
                val temp = cur.optDouble("temperature_2m")
                val hum = cur.optInt("relative_humidity_2m")
                val wind = cur.optDouble("wind_speed_10m")
                "Weather ($resolvedName): ${temp}°C, humidity $hum%, wind ${wind} km/h."
            }
        } catch (_: Exception) {
            "Weather lookup skipped (network timeout)."
        }
    }

    companion object {
        private const val WORK_NAME = "jarvis_daily_briefing_work"
    }
}

class DailyBriefingWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        val channelId = "jarvis_daily_briefing"
        nm.createNotificationChannel(
            NotificationChannel(channelId, "JARVIS Daily Briefing", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("JARVIS Daily Briefing Ready")
            .setContentText("Open JARVIS and tap Daily Briefing for today's telemetry, schedule, and notifications.")
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(3010, notification) }
        return Result.success()
    }
}

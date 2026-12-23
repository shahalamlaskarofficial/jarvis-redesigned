package com.jarvis.redesigned.core.smarthome

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.jarvis.redesigned.data.local.dao.SmartDeviceDao
import com.jarvis.redesigned.data.local.entity.SmartDeviceEntity
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class ExternalDeviceInfo(val name: String, val address: String)

@Singleton
class SmartHomeManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val smartDeviceDao: SmartDeviceDao,
    private val preferences: JarvisPreferences,
    private val httpClient: OkHttpClient
) {
    suspend fun toggleDevice(device: SmartDeviceEntity, turnOn: Boolean): String = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val updated = device.copy(isOn = turnOn, updatedAt = System.currentTimeMillis())

        val resultMsg = if (device.protocol == "HOME_ASSISTANT") {
            val baseUrl = settings.smartHomeBaseUrl.trim().trimEnd('/')
            val token = settings.smartHomeToken.trim()
            if (baseUrl.isEmpty() || token.isEmpty()) "Configure Home Assistant URL & Token under Tools → Home (state toggled locally)."
            else callHomeAssistant(baseUrl, token, device.entityOrOnUrl, turnOn)
        } else {
            val targetUrl = if (turnOn) device.entityOrOnUrl.trim() else device.offUrl.trim().ifEmpty { device.entityOrOnUrl.trim() }
            if (!targetUrl.startsWith("https://")) "State set to ${if (turnOn) "ON" else "OFF"}. Add an HTTPS webhook URL for remote trigger."
            else callWebhook(targetUrl, device.name, turnOn)
        }
        smartDeviceDao.upsert(updated)
        "${device.name} (${device.room}): $resultMsg"
    }

    suspend fun controlByVoiceQuery(deviceQuery: String, turnOn: Boolean): String? {
        val q = deviceQuery.trim().lowercase()
        val match = smartDeviceDao.getAllSnapshot().firstOrNull {
            it.name.lowercase().contains(q) || q.contains(it.name.lowercase())
        } ?: return null
        return toggleDevice(match, turnOn)
    }

    @SuppressLint("MissingPermission")
    fun listPairedBluetoothDevices(): List<ExternalDeviceInfo> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) return emptyList()
        return runCatching {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            bm?.adapter?.bondedDevices.orEmpty().map { ExternalDeviceInfo(it.name ?: "Bluetooth Device", it.address ?: "") }
        }.getOrDefault(emptyList())
    }

    private fun callHomeAssistant(baseUrl: String, token: String, entityId: String, turnOn: Boolean): String {
        val domain = entityId.substringBefore('.', "homeassistant")
        val service = if (turnOn) "turn_on" else "turn_off"
        val body = JSONObject().put("entity_id", entityId).toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val req = Request.Builder().url("$baseUrl/api/services/$domain/$service").addHeader("Authorization", "Bearer $token").post(body).build()
        return runCatching {
            httpClient.newCall(req).execute().use { if (it.isSuccessful) "Switched ${if (turnOn) "ON" else "OFF"} via Home Assistant." else "Home Assistant HTTP ${it.code}." }
        }.getOrElse { "Home Assistant unreachable: ${it.localizedMessage}" }
    }

    private fun callWebhook(url: String, deviceName: String, turnOn: Boolean): String {
        val body = JSONObject().put("device", deviceName).put("state", if (turnOn) "ON" else "OFF").toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        return runCatching {
            httpClient.newCall(Request.Builder().url(url).post(body).build()).execute().use { if (it.isSuccessful) "Webhook executed (${if (turnOn) "ON" else "OFF"})." else "Webhook HTTP ${it.code}." }
        }.getOrElse { "Webhook error: ${it.localizedMessage}" }
    }
}

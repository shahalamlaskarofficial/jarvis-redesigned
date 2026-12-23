package com.jarvis.redesigned.core.telemetry

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import com.jarvis.redesigned.core.performance.DevicePerformanceProfiler
import com.jarvis.redesigned.core.performance.PerformanceTier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

data class SpeedTestResult(
    val pingMs: Long = 0L,
    val downloadMbps: Double = 0.0,
    val status: String = "Not tested"
)

data class DeviceTelemetry(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val isPowerSaveMode: Boolean = false,
    val batteryTempC: Float = 0f,
    val availableRamMb: Long = 0L,
    val totalRamMb: Long = 1L,
    val appHeapMb: Long = 0L,
    val freeStorageGb: Float = 0f,
    val totalStorageGb: Float = 1f,
    val cpuCores: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
    val isLowRamDevice: Boolean = false,
    val isOnline: Boolean = false,
    val networkLabel: String = "Offline",
    val deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val androidVersion: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
) {
    val usedRamPercent: Float
        get() = ((totalRamMb - availableRamMb).toFloat() / totalRamMb.coerceAtLeast(1L)).coerceIn(0f, 1f)

    val usedStoragePercent: Float
        get() = ((totalStorageGb - freeStorageGb) / totalStorageGb.coerceAtLeast(0.1f)).coerceIn(0f, 1f)

    val performanceTier: PerformanceTier
        get() = DevicePerformanceProfiler.classify(this)

    fun optimizationSuggestions(wakeWordActive: Boolean, overlayActive: Boolean): List<String> {
        val tips = mutableListOf<String>()
        if (batteryTempC >= 40f) tips.add("Battery temperature is elevated (${String.format("%.1f", batteryTempC)}°C). Pause local LLM inference and dim display.")
        if (batteryPercent in 1..20 && !isCharging) tips.add("Battery is low ($batteryPercent%). Switch Animation Budget to BATTERY_SAVER or enable Night mode.")
        if (usedRamPercent > 0.85f) tips.add("RAM pressure is high (${(usedRamPercent * 100).toInt()}%). Unload on-device LiteRT model to reclaim RAM.")
        if (freeStorageGb < 2.0f) tips.add("Storage is tight (${String.format("%.1f", freeStorageGb)} GB free). Avoid importing large local models.")
        if (wakeWordActive && batteryPercent < 30 && !isCharging) tips.add("Foreground Wake-Word uses mic power; pause it below 30% battery.")
        if (overlayActive && isPowerSaveMode) tips.add("Power Saver is active — hiding the Floating Orb reduces background wakeups.")
        if (tips.isEmpty()) tips.add("Thermal, RAM, storage, and power metrics are all healthy.")
        return tips
    }
}

@Singleton
class DeviceTelemetryProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: OkHttpClient
) {
    fun snapshot(): DeviceTelemetry {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val batteryPct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        val batteryStatus = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS)
        val isCharging = batteryStatus == BatteryManager.BATTERY_STATUS_CHARGING || batteryStatus == BatteryManager.BATTERY_STATUS_FULL

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tempC = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val runtime = Runtime.getRuntime()
        val heapMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorageGb = (statFs.totalBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat().coerceAtLeast(0.1f)
        val freeStorageGb = (statFs.availableBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat().coerceAtLeast(0f)

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val netLabel = when {
            !hasInternet -> "Offline"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Online · Wi-Fi"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Online · Mobile"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Online · Ethernet"
            else -> "Online"
        }

        return DeviceTelemetry(
            batteryPercent = batteryPct,
            isCharging = isCharging,
            isPowerSaveMode = pm.isPowerSaveMode,
            batteryTempC = tempC,
            availableRamMb = availMb,
            totalRamMb = totalMb,
            appHeapMb = heapMb,
            freeStorageGb = freeStorageGb,
            totalStorageGb = totalStorageGb,
            isLowRamDevice = am.isLowRamDevice,
            isOnline = hasInternet,
            networkLabel = netLabel
        )
    }

    suspend fun runSpeedTest(): SpeedTestResult = withContext(Dispatchers.IO) {
        if (!snapshot().isOnline) return@withContext SpeedTestResult(status = "Offline — connect to Wi-Fi or Mobile Data.")
        try {
            val pingStart = System.nanoTime()
            httpClient.newCall(Request.Builder().url("https://clients3.google.com/generate_204").head().build()).execute().close()
            val pingMs = ((System.nanoTime() - pingStart) / 1_000_000L).coerceAtLeast(1L)

            val dlStart = System.nanoTime()
            var totalBytes = 0L
            httpClient.newCall(Request.Builder().url("https://speed.cloudflare.com/__down?bytes=1000000").build()).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext SpeedTestResult(pingMs = pingMs, status = "Ping ${pingMs}ms · HTTP ${resp.code}")
                val stream = resp.body?.byteStream()
                val buf = ByteArray(16 * 1024)
                var read = 0


                while (stream != null && stream.read(buf).also { read = it } != -1) totalBytes += read
            }
            val elapsedSec = ((System.nanoTime() - dlStart) / 1_000_000_000.0).coerceAtLeast(0.05)
            val mbps = (totalBytes * 8.0) / (elapsedSec * 1_000_000.0)
            SpeedTestResult(pingMs, mbps, "Ping ${pingMs} ms · Download ${String.format("%.1f", mbps)} Mbps")
        } catch (e: Exception) {
            SpeedTestResult(status = "Speed test failed: ${e.localizedMessage ?: "network error"}")
        }
    }
}

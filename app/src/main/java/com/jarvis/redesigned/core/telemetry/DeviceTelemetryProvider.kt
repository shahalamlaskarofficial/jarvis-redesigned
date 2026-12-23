package com.jarvis.redesigned.core.telemetry

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.jarvis.redesigned.core.performance.DevicePerformanceProfiler
import com.jarvis.redesigned.core.performance.PerformanceTier
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class DeviceTelemetry(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val isPowerSaveMode: Boolean = false,
    val availableRamMb: Long = 0L,
    val totalRamMb: Long = 1L,
    val appHeapMb: Long = 0L,
    val cpuCores: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
    val isLowRamDevice: Boolean = false,
    val isOnline: Boolean = false,
    val networkLabel: String = "Offline",
    val deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val androidVersion: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
) {
    val usedRamPercent: Float
        get() = ((totalRamMb - availableRamMb).toFloat() / totalRamMb.coerceAtLeast(1L)).coerceIn(0f, 1f)

    val performanceTier: PerformanceTier
        get() = DevicePerformanceProfiler.classify(this)
}

@Singleton
class DeviceTelemetryProvider @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun snapshot(): DeviceTelemetry {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val batteryPct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        val batteryStatus = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS)
        val isCharging = batteryStatus == BatteryManager.BATTERY_STATUS_CHARGING ||
            batteryStatus == BatteryManager.BATTERY_STATUS_FULL

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val isPowerSave = pm.isPowerSaveMode

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val runtime = Runtime.getRuntime()
        val heapMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNet = cm.activeNetwork
        val caps = activeNet?.let { cm.getNetworkCapabilities(it) }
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
            isPowerSaveMode = isPowerSave,
            availableRamMb = availMb,
            totalRamMb = totalMb,
            appHeapMb = heapMb,
            isLowRamDevice = am.isLowRamDevice,
            isOnline = hasInternet,
            networkLabel = netLabel
        )
    }
}

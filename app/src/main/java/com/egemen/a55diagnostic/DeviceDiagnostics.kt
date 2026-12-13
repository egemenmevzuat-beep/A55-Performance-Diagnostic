package com.egemen.a55diagnostic

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.text.format.Formatter
import java.io.File
import org.json.JSONObject

data class DiagnosticSnapshot(
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdk: Int,
    val chipset: String,
    val cores: Int,
    val totalRam: Long,
    val availableRam: Long,
    val lowMemory: Boolean,
    val totalStorage: Long,
    val availableStorage: Long,
    val batteryPercent: Int?,
    val batteryTemperatureC: Double?,
    val batteryHealth: String,
    val thermalStatus: String,
    val cpuFrequencyMhz: Long?,
    val appPssKb: Int,
    val capturedAt: String
) {
    fun toJson(): String = JSONObject().apply {
        put("device", JSONObject().apply {
            put("manufacturer", manufacturer)
            put("model", model)
            put("androidVersion", androidVersion)
            put("sdk", sdk)
            put("chipset", chipset)
            put("cpuCores", cores)
        })
        put("memory", JSONObject().apply {
            put("totalBytes", totalRam)
            put("availableBytes", availableRam)
            put("lowMemory", lowMemory)
            put("appPssKb", appPssKb)
        })
        put("storage", JSONObject().apply {
            put("totalBytes", totalStorage)
            put("availableBytes", availableStorage)
        })
        put("battery", JSONObject().apply {
            put("percent", batteryPercent ?: JSONObject.NULL)
            put("temperatureC", batteryTemperatureC ?: JSONObject.NULL)
            put("health", batteryHealth)
        })
        put("thermalStatus", thermalStatus)
        put("cpuFrequencyMhz", cpuFrequencyMhz ?: JSONObject.NULL)
        put("capturedAt", capturedAt)
        put("limitations", "Android API sınırları nedeniyle bazı sistem ölçümleri erişilemeyebilir.")
    }.toString(2)
}

object DeviceDiagnostics {
    fun capture(context: Context): DiagnosticSnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val stat = StatFs(Environment.getDataDirectory().absolutePath)
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val batteryLevel = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val batteryScale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryTempRaw = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val batteryHealthCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { thermalLabel(powerManager.currentThermalStatus) }.getOrDefault("Erişilemiyor")
        } else "Desteklenmiyor (Android 10 gerekli)"

        val processMemory = android.os.Debug.MemoryInfo()
        android.os.Debug.getMemoryInfo(processMemory)

        return DiagnosticSnapshot(
            model = Build.MODEL ?: "Bilinmiyor",
            manufacturer = Build.MANUFACTURER ?: "Bilinmiyor",
            androidVersion = Build.VERSION.RELEASE ?: "Bilinmiyor",
            sdk = Build.VERSION.SDK_INT,
            chipset = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.takeIf { it.isNotBlank() } ?: Build.HARDWARE else Build.HARDWARE,
            cores = Runtime.getRuntime().availableProcessors(),
            totalRam = memory.totalMem,
            availableRam = memory.availMem,
            lowMemory = memory.lowMemory,
            totalStorage = stat.totalBytes,
            availableStorage = stat.availableBytes,
            batteryPercent = if (batteryLevel >= 0 && batteryScale > 0) (batteryLevel * 100 / batteryScale) else null,
            batteryTemperatureC = if (batteryTempRaw >= 0) batteryTempRaw / 10.0 else null,
            batteryHealth = batteryHealthLabel(batteryHealthCode),
            thermalStatus = thermal,
            cpuFrequencyMhz = readCpuFrequencyMhz(),
            appPssKb = processMemory.totalPss,
            capturedAt = java.time.Instant.now().toString()
        )
    }

    private fun readCpuFrequencyMhz(): Long? = runCatching {
        val raw = File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq").readText().trim().toLong()
        raw / 1000
    }.getOrNull()

    private fun thermalLabel(status: Int): String = when (status) {
        PowerManager.THERMAL_STATUS_NONE -> "Normal"
        PowerManager.THERMAL_STATUS_LIGHT -> "Hafif"
        PowerManager.THERMAL_STATUS_MODERATE -> "Orta"
        PowerManager.THERMAL_STATUS_SEVERE -> "Yüksek"
        PowerManager.THERMAL_STATUS_CRITICAL -> "Kritik"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "Acil"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "Kapanma eşiği"
        else -> "Bilinmiyor"
    }

    private fun batteryHealthLabel(code: Int): String = when (code) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "İyi"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Aşırı sıcak"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Arızalı"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Aşırı voltaj"
        BatteryManager.BATTERY_HEALTH_COLD -> "Çok soğuk"
        else -> "Bilinmiyor"
    }

    fun formatBytes(context: Context, bytes: Long): String = Formatter.formatFileSize(context, bytes)
}

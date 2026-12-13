package com.egemen.a55diagnostic

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.math.max

data class StressTestResult(
    val cpuDurationMs: Long,
    val cpuIterations: Long,
    val cpuIterationsPerSecond: Long,
    val minAvailableRamBytes: Long,
    val thermalStart: String,
    val thermalEnd: String,
    val storageBytes: Long,
    val storageWriteMbPerSecond: Double,
    val storageReadMbPerSecond: Double,
    val storageVerified: Boolean,
    val completedAt: String
) {
    fun toReport(): String = buildString {
        appendLine("CPU testi: ${cpuDurationMs} ms")
        appendLine("CPU işlem sayısı: $cpuIterations")
        appendLine("CPU hızı: $cpuIterationsPerSecond işlem/sn (cihazlar arası mutlak puan değildir)")
        appendLine("Testte görülen en düşük kullanılabilir RAM: $minAvailableRamBytes byte")
        appendLine("Termal durum: $thermalStart → $thermalEnd")
        appendLine("Depolama testi: $storageBytes byte")
        appendLine("Yazma hızı: %.2f MB/sn".format(storageWriteMbPerSecond))
        appendLine("Okuma hızı: %.2f MB/sn".format(storageReadMbPerSecond))
        appendLine("Veri doğrulaması: ${if (storageVerified) "Başarılı" else "Başarısız"}")
        appendLine("Tamamlanma: $completedAt")
    }
}

object PerformanceStressTest {
    suspend fun run(context: Context): StressTestResult {
        val cpu = withContext(Dispatchers.Default) { runCpuTest(context) }
        val disk = withContext(Dispatchers.IO) { runStorageTest(context) }
        return StressTestResult(
            cpuDurationMs = cpu.durationMs,
            cpuIterations = cpu.iterations,
            cpuIterationsPerSecond = cpu.rate,
            minAvailableRamBytes = cpu.minRam,
            thermalStart = cpu.thermalStart,
            thermalEnd = cpu.thermalEnd,
            storageBytes = disk.bytes,
            storageWriteMbPerSecond = disk.writeRate,
            storageReadMbPerSecond = disk.readRate,
            storageVerified = disk.verified,
            completedAt = java.time.Instant.now().toString()
        )
    }

    private data class CpuResult(
        val durationMs: Long, val iterations: Long, val rate: Long, val minRam: Long,
        val thermalStart: String, val thermalEnd: String
    )

    private data class DiskResult(
        val bytes: Long, val writeRate: Double, val readRate: Double, val verified: Boolean
    )

    private fun runCpuTest(context: Context): CpuResult {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val memory = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memory)
        var minRam = memory.availMem
        val startThermal = thermalLabel(pm)
        val start = System.nanoTime()
        val deadline = start + 3_000_000_000L
        var iterations = 0L
        var value = 0x1234ABCDL
        var lastSample = start
        while (System.nanoTime() < deadline) {
            repeat(20_000) {
                value = (value xor (value shl 13)) * 0x5DEECE66DL + 0xBL
                iterations++
            }
            val now = System.nanoTime()
            if (now - lastSample >= 250_000_000L) {
                am.getMemoryInfo(memory)
                minRam = minOf(minRam, memory.availMem)
                lastSample = now
            }
        }
        if (value == Long.MIN_VALUE) throw IllegalStateException("CPU test sentinel")
        val duration = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
        return CpuResult(duration, iterations, iterations * 1_000L / duration, minRam,
            startThermal, thermalLabel(pm))
    }

    private fun runStorageTest(context: Context): DiskResult {
        val size = 16L * 1024L * 1024L
        val file = File(context.cacheDir, "a55_storage_diagnostic.tmp")
        val buffer = ByteArray(64 * 1024) { index -> ((index * 31 + 17) and 0xFF).toByte() }
        val expected = MessageDigest.getInstance("SHA-256")
        val actual = MessageDigest.getInstance("SHA-256")
        try {
            val writeStart = System.nanoTime()
            FileOutputStream(file).use { stream ->
                BufferedOutputStream(stream).use { out ->
                    var remaining = size
                    while (remaining > 0) {
                        val count = minOf(buffer.size.toLong(), remaining).toInt()
                        out.write(buffer, 0, count)
                        expected.update(buffer, 0, count)
                        remaining -= count
                    }
                    out.flush()
                    stream.fd.sync()
                }
            }
            val writeSeconds = ((System.nanoTime() - writeStart) / 1_000_000_000.0).coerceAtLeast(0.001)
            val readBuffer = ByteArray(64 * 1024)
            val readStart = System.nanoTime()
            BufferedInputStream(FileInputStream(file)).use { input ->
                while (true) {
                    val count = input.read(readBuffer)
                    if (count < 0) break
                    actual.update(readBuffer, 0, count)
                }
            }
            val readSeconds = ((System.nanoTime() - readStart) / 1_000_000_000.0).coerceAtLeast(0.001)
            val mb = size / (1024.0 * 1024.0)
            return DiskResult(size, mb / writeSeconds, mb / readSeconds,
                MessageDigest.isEqual(expected.digest(), actual.digest()))
        } finally {
            runCatching { file.delete() }
        }
    }

    private fun thermalLabel(pm: PowerManager): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "Desteklenmiyor"
        return runCatching {
            when (pm.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Normal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Hafif"
                PowerManager.THERMAL_STATUS_MODERATE -> "Orta"
                PowerManager.THERMAL_STATUS_SEVERE -> "Yüksek"
                PowerManager.THERMAL_STATUS_CRITICAL -> "Kritik"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "Acil"
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Kapanma eşiği"
                else -> "Bilinmiyor"
            }
        }.getOrDefault("Erişilemiyor")
    }
}

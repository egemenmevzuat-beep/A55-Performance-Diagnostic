package com.egemen.a55diagnostic

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import java.util.concurrent.TimeUnit

data class AppUsageRow(val label: String, val durationLabel: String, val foregroundMs: Long)

object UsageDiagnostics {
    fun hasAccess(context: Context): Boolean {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        return try {
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) { false }
    }
    fun readLast24Hours(context: Context): List<AppUsageRow> {
        if (!hasAccess(context)) return emptyList()
        return try {
            val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val end = System.currentTimeMillis()
            val start = end - TimeUnit.HOURS.toMillis(24)
            manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end).orEmpty()
                .groupBy { it.packageName }
                .map { (pkg, entries) ->
                    val total = entries.sumOf { it.totalTimeInForeground }
                    val label = try {
                        val info = context.packageManager.getApplicationInfo(pkg, 0)
                        context.packageManager.getApplicationLabel(info).toString()
                    } catch (_: Exception) { pkg }
                    val mins = TimeUnit.MILLISECONDS.toMinutes(total)
                    AppUsageRow(label, if (mins >= 60) "${mins / 60} sa ${mins % 60} dk" else "${mins} dk", total)
                }
                .filter { it.foregroundMs > 0 }
                .sortedByDescending { it.foregroundMs }
        } catch (_: Exception) { emptyList() }
    }
}
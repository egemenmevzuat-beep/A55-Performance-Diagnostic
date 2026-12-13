package com.egemen.a55diagnostic

data class DiagnosticFinding(val severity: String, val title: String, val detail: String)

object DiagnosticAnalyzer {
    fun analyze(s: DiagnosticSnapshot): List<DiagnosticFinding> {
        val out = mutableListOf<DiagnosticFinding>()
        val storageRatio = if (s.totalStorage > 0) s.availableStorage.toDouble() / s.totalStorage else 1.0
        val ramRatio = if (s.totalRam > 0) s.availableRam.toDouble() / s.totalRam else 1.0
        if (storageRatio < 0.08) out += DiagnosticFinding("YÜKSEK ÖNCELİK", "Depolama alanı çok az",
            "Boş alan ${(storageRatio * 100).toInt()}%. Bu bazı yazma ve önbellek işlemlerini zorlaştırabilir; tek başına kesin neden değildir.")
        else if (storageRatio < 0.15) out += DiagnosticFinding("İZLENMELİ", "Depolama alanı azalmış",
            "Boş alan ${(storageRatio * 100).toInt()}%. Alanı artırmak performans sorunlarını ayırt etmeye yardımcı olabilir.")
        if (s.lowMemory || ramRatio < 0.10) out += DiagnosticFinding("YÜKSEK ÖNCELİK", "Bellek baskısı olasılığı",
            "Android düşük bellek bildiriyor veya kullanılabilir RAM toplamın %10'undan az.")
        if (s.thermalStatus in listOf("Orta", "Yüksek", "Kritik", "Acil", "Kapanma eşiği"))
            out += DiagnosticFinding("YÜKSEK ÖNCELİK", "Isıl kısıtlama olasılığı",
                "Android termal durumu '${s.thermalStatus}' bildiriyor; işlemci performansı sınırlandırılabilir.")
        if (s.powerSaveMode) out += DiagnosticFinding("İZLENMELİ", "Güç tasarrufu açık",
            "Güç tasarrufu arka plan ve performans davranışlarını sınırlandırabilir.")
        if (out.isEmpty()) out += DiagnosticFinding("BİLGİ", "Anlık kaynak göstergeleri normal",
            "Bu tek zamanlı ölçümdür; aralıklı yavaşlamayı dışlamaz. Daha uzun kayıt veya Samsung sistem günlükleri gerekebilir.")
        return out
    }
}
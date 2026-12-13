package com.egemen.a55diagnostic

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val Ink = Color(0xFF17231F)
private val Green = Color(0xFF176B5B)
private val Muted = Color(0xFF68756F)

class MainActivity : ComponentActivity() {
    private val frameMonitor = FrameMonitor()
    override fun onResume() { super.onResume(); frameMonitor.start() }
    override fun onPause() { frameMonitor.stop(); super.onPause() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DiagnosticApp(frameMonitor) }
    }
}

@Composable
private fun DiagnosticApp(frameMonitor: FrameMonitor) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<DiagnosticSnapshot?>(null) }
    var usage by remember { mutableStateOf<List<AppUsageRow>>(emptyList()) }
    var usageGranted by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var running by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(30) }
    var stressRunning by remember { mutableStateOf(false) }
    var stressResult by remember { mutableStateOf<StressTestResult?>(null) }
    var stressError by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            val result = withContext(Dispatchers.IO) {
                DeviceDiagnostics.capture(context) to UsageDiagnostics.readLast24Hours(context)
            }
            snapshot = result.first
            usage = result.second
            usageGranted = UsageDiagnostics.hasAccess(context)
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }
    LaunchedEffect(running) {
        if (running) {
            secondsLeft = 30
            frameMonitor.reset()
            repeat(30) { delay(1_000); secondsLeft = 29 - it }
            frameMonitor.finishTest()
            running = false
            finished = true
            refresh()
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Green, background = Color(0xFFF2F5F3), surface = Color.White)) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFFF2F5F3)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("A55 / PERFORMANS ANALİZİ", color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Yavaşlığın kaynağını ara", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("Samsung ${snapshot?.model ?: "SM-A556E"} • Android ${snapshot?.androidVersion ?: "—"}", color = Muted)

                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF173F37))) {
                    Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("OTOMATİK ÖN DEĞERLENDİRME", color = Color(0xFFB9D8CF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        val findings = snapshot?.let { DiagnosticAnalyzer.analyze(it) }.orEmpty()
                        Text(if (loading) "Cihaz taranıyor…" else findings.firstOrNull()?.title ?: "Belirgin kaynak baskısı saptanmadı",
                            color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (loading) "Ölçümler hazırlanıyor." else findings.firstOrNull()?.detail
                            ?: "Bu sonuç yalnızca erişilebilen göstergeleri kapsar; kesin arıza tespiti değildir.",
                            color = Color(0xFFD1E1DC), fontSize = 12.sp)
                    }
                }

                Text("BULGULAR", color = Green, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                snapshot?.let { s ->
                    val findings = DiagnosticAnalyzer.analyze(s)
                    findings.forEach { Metric(it.severity, it.title, it.detail) }
                    Metric("RAM", "${DeviceDiagnostics.formatBytes(context, s.availableRam)} kullanılabilir",
                        "${DeviceDiagnostics.formatBytes(context, s.totalRam)} toplam • düşük bellek: ${if (s.lowMemory) "Evet" else "Hayır"}")
                    Metric("DEPOLAMA", "${DeviceDiagnostics.formatBytes(context, s.availableStorage)} boş",
                        "${DeviceDiagnostics.formatBytes(context, s.totalStorage)} toplam")
                    Metric("TERMAL / PİL", "${s.thermalStatus} • ${s.batteryTemperatureC?.let { String.format(Locale.getDefault(), "%.1f °C", it) } ?: "sıcaklık yok"}",
                        "Pil ${s.batteryPercent?.let { "$it%" } ?: "—"} • sağlık: ${s.batteryHealth} • güç tasarrufu: ${if (s.powerSaveMode) "Açık" else "Kapalı"}")
                    Metric("CPU / EKRAN", "${s.cores} çekirdek • ${s.cpuFrequencyMhz?.let { "$it MHz" } ?: "frekans okunamadı"}",
                        "Yonga: ${s.chipset} • yenileme: ${s.refreshRateHz?.let { String.format(Locale.getDefault(), "%.0f Hz", it) } ?: "—"}")
                } ?: Text(if (loading) "Ölçüm alınıyor…" else "Ölçüm alınamadı.", color = Muted)

                Card {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("YÜK ALTINDA PERFORMANS TESTİ", color = Green, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("3 saniyelik işlemci testi ve 16 MB geçici depolama okuma-yazma testi. Test dosyası otomatik silinir. Telefon ayarları ve kişisel dosyalar değiştirilmez.",
                            color = Muted, fontSize = 12.sp)
                        stressResult?.let { result ->
                            Metric("İŞLEMCİ", "${result.cpuIterationsPerSecond} işlem/sn",
                                "${result.cpuDurationMs} ms • testte en düşük RAM: ${DeviceDiagnostics.formatBytes(context, result.minAvailableRamBytes)}")
                            Metric("DEPOLAMA", "Yazma %.1f / Okuma %.1f MB/sn".format(result.storageWriteMbPerSecond, result.storageReadMbPerSecond),
                                "16 MB veri doğrulaması: ${if (result.storageVerified) "Başarılı" else "Başarısız"}")
                            Text("Isı: ${result.thermalStart} → ${result.thermalEnd}", color = Ink, fontSize = 12.sp)
                        }
                        stressError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                        Button(onClick = {
                            if (!stressRunning) {
                                stressRunning = true
                                stressError = null
                                stressResult = null
                                scope.launch {
                                    try {
                                        stressResult = PerformanceStressTest.run(context)
                                    } catch (e: Exception) {
                                        stressError = "Test tamamlanamadı: ${e.message ?: "beklenmeyen hata"}"
                                    } finally {
                                        stressRunning = false
                                    }
                                }
                            }
                        }, enabled = !stressRunning, modifier = Modifier.fillMaxWidth()) {
                            Text(if (stressRunning) "Performans ölçülüyor…" else "İşlemci ve depolama testini başlat")
                        }
                    }
                }

                Card {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("SON 24 SAATTE UYGULAMA KULLANIMI", color = Green, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("Ekranda kullanım süresini gösterir; CPU veya pil tüketimini göstermez.",
                            color = Muted, fontSize = 12.sp)
                        if (!usageGranted) {
                            Text("Ayrıntılı kullanım kaydı için Android'in özel Kullanım erişimi izni gerekir.",
                                color = Ink, fontSize = 13.sp)
                            Button(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                                modifier = Modifier.fillMaxWidth()) { Text("Kullanım erişimini aç") }
                        } else if (usage.isEmpty()) {
                            Text("Son 24 saat için kullanım kaydı bulunamadı.", color = Muted)
                        } else usage.take(8).forEachIndexed { index, row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${index + 1}. ${row.label}", color = Ink, modifier = Modifier.weight(1f), fontSize = 13.sp)
                                Text(row.durationLabel, color = Green, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                        }
                    }
                }

                Card {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("30 SANİYELİK KARARLILIK TESTİ", color = Green, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("Yalnızca bu uygulamanın kare aralıklarını ölçer; One UI'yi doğrudan ölçmez.",
                            color = Muted, fontSize = 12.sp)
                        Box(Modifier.fillMaxWidth().height(72.dp).background(Color(0xFFF1F5F2), MaterialTheme.shapes.large),
                            contentAlignment = Alignment.Center) {
                            if (running) {
                                val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "pulse")
                                val size by transition.animateFloat(0.65f, 1f,
                                    androidx.compose.animation.core.infiniteRepeatable(
                                        androidx.compose.animation.core.tween(500),
                                        androidx.compose.animation.core.RepeatMode.Reverse), label = "size")
                                Box(Modifier.size((24 * size).dp).background(Green, CircleShape))
                            } else Text(if (finished) "Test tamamlandı" else "Test hazır", color = Muted)
                        }
                        if (running) Text("Kalan süre: $secondsLeft sn", color = Ink)
                        if (finished) Text("Kare: ${frameMonitor.totalFrames} • 32 ms üzeri: ${frameMonitor.slowFrames} • en uzun: ${String.format(Locale.getDefault(), "%.1f ms", frameMonitor.worstFrameMs)}",
                            color = Ink, fontSize = 12.sp)
                        Button(onClick = { if (!running) { finished = false; running = true } },
                            enabled = !running, modifier = Modifier.fillMaxWidth()) {
                            Text(if (running) "Test sürüyor…" else "Testi başlat")
                        }
                    }
                }

                Button(onClick = { refresh() }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Text(if (loading) "Tarama yapılıyor…" else "Yeniden tara")
                }
                Button(onClick = {
                    val s = snapshot ?: return@Button
                    val findings = DiagnosticAnalyzer.analyze(s)
                    val report = buildString {
                        appendLine("A55 PERFORMANS NEDEN ANALİZİ 1.3.0")
                        appendLine("Zaman: ${s.capturedAt}")
                        appendLine(s.toJson())
                        appendLine("\nOTOMATİK BULGULAR")
                        findings.forEach { appendLine("[${it.severity}] ${it.title}: ${it.detail}") }
                        stressResult?.let { appendLine("\nYÜK ALTINDA TEST SONUÇLARI\n${it.toReport()}") }
                        appendLine("\nSON 24 SAAT UYGULAMA KULLANIMI (ekran süresi)")
                        usage.take(10).forEach { appendLine("${it.label}: ${it.durationLabel}") }
                        appendLine("\nUygulama içi kare testi: ${if (finished) "Tamamlandı" else "Yapılmadı"}")
                        appendLine("Kare: ${frameMonitor.totalFrames}; 32ms üzeri: ${frameMonitor.slowFrames}; en uzun: ${frameMonitor.worstFrameMs} ms")
                        appendLine("SINIRLAMA: Kullanım süresi CPU/pil tüketimi değildir. Android normal uygulamalara One UI'nin tüm kare sürelerini veya diğer uygulamaların gerçek zamanlı CPU tüketimini açmaz.")
                    }
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "A55 Performans Neden Analizi")
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    context.startActivity(Intent.createChooser(send, "Teşhis raporunu paylaş"))
                }, enabled = snapshot != null, modifier = Modifier.fillMaxWidth()) {
                    Text("Ayrıntılı teşhis raporunu paylaş")
                }
                Text("Gizlilik: Ölçümler cihazda yapılır. İnternet bağlantısı veya otomatik temizlik yoktur. Kullanım erişimi isteğe bağlıdır.",
                    color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun Metric(title: String, primary: String, secondary: String) {
    Card {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(primary, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(secondary, color = Muted, fontSize = 12.sp)
        }
    }
}
package com.egemen.a55diagnostic

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
    var loading by remember { mutableStateOf(true) }
    var testRunning by remember { mutableStateOf(false) }
    var testFinished by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(20) }

    fun refresh() {
        scope.launch {
            loading = true
            snapshot = withContext(Dispatchers.IO) { DeviceDiagnostics.capture(context) }
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }
    LaunchedEffect(testRunning) {
        if (testRunning) {
            secondsLeft = 20
            frameMonitor.reset()
            repeat(20) {
                delay(1_000)
                secondsLeft = 19 - it
            }
            frameMonitor.finishTest()
            testRunning = false
            testFinished = true
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Green, background = Color(0xFFF2F5F3), surface = Color.White)) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFFF2F5F3)) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("A55 / TEŞHİS LABORATUVARI", color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Performans kontrolü", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Cihaz: ${snapshot?.manufacturer ?: "Samsung"} ${snapshot?.model ?: "SM-A556E"}  •  Android ${snapshot?.androidVersion ?: "—"}", color = Muted)

                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF173F37))) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("ÖLÇÜM YAKLAŞIMI", color = Color(0xFFB9D8CF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Önce cihazın mevcut durumunu kaydet, sonra kontrollü akıcılık testini çalıştır.", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text("Uygulama ayar değiştirmez, RAM temizlemez ve uygulama kapatmaz.", color = Color(0xFFD1E1DC), fontSize = 12.sp)
                    }
                }

                snapshot?.let { s ->
                    Metric("BELLEK", "${DeviceDiagnostics.formatBytes(context, s.availableRam)} kullanılabilir",
                        "${DeviceDiagnostics.formatBytes(context, s.totalRam)} toplam • düşük bellek: ${if (s.lowMemory) "Evet" else "Hayır"}")
                    Metric("DEPOLAMA", "${DeviceDiagnostics.formatBytes(context, s.availableStorage)} boş",
                        "${DeviceDiagnostics.formatBytes(context, s.totalStorage)} toplam")
                    Metric("PİL / TERMAL", "${s.batteryPercent?.let { "$it%" } ?: "—"} • ${s.batteryTemperatureC?.let { String.format(Locale.getDefault(), "%.1f °C", it) } ?: "—"}",
                        "Pil: ${s.batteryHealth} • termal: ${s.thermalStatus} • güç tasarrufu: ${if (s.powerSaveMode) "Açık" else "Kapalı"}")
                    Metric("İŞLEMCİ / EKRAN", "${s.cores} çekirdek • ${s.cpuFrequencyMhz?.let { "$it MHz" } ?: "frekans yok"}",
                        "Yonga: ${s.chipset} • ekran yenileme: ${s.refreshRateHz?.let { String.format(Locale.getDefault(), "%.0f Hz", it) } ?: "—"}")
                } ?: Text(if (loading) "Cihaz bilgileri okunuyor…" else "Ölçüm alınamadı. Yeniden deneyin.", color = Muted)

                Card {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("20 SANİYELİK AKICILIK TESTİ", color = Green, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("Test sırasında hareketli öğeyi izle. Ölçüm yalnızca bu uygulamanın ekrandaki kare aralıklarını kaydeder.", color = Muted, fontSize = 13.sp)
                        Box(Modifier.fillMaxWidth().height(92.dp).background(Color(0xFFF1F5F2), MaterialTheme.shapes.large), contentAlignment = Alignment.Center) {
                            if (testRunning) {
                                val transition = rememberInfiniteTransition(label = "motion")
                                val x by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "x")
                                Box(Modifier.offset(x = ((x - 0.5f) * 190).dp).size(22.dp).background(Green, CircleShape))
                            } else {
                                Text(if (testFinished) "Test tamamlandı" else "Test hazır", color = Muted)
                            }
                        }
                        if (testRunning) Text("Kalan süre: $secondsLeft sn", color = Ink, fontWeight = FontWeight.SemiBold)
                        if (testFinished || testRunning) {
                            Text("Kare aralığı: ${frameMonitor.totalFrames} • 32 ms üzeri: ${frameMonitor.slowFrames} • en uzun: ${String.format(Locale.getDefault(), "%.1f ms", frameMonitor.worstFrameMs)}",
                                color = Ink, fontSize = 13.sp)
                        }
                        Button(onClick = { if (!testRunning) { testFinished = false; testRunning = true } },
                            enabled = !testRunning, modifier = Modifier.fillMaxWidth()) {
                            Text(if (testRunning) "Test sürüyor…" else if (testFinished) "Testi yeniden çalıştır" else "Testi başlat")
                        }
                    }
                }

                Button(onClick = { refresh() }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Text(if (loading) "Ölçüm alınıyor…" else "Cihaz bilgilerini yenile")
                }
                Button(onClick = {
                    val s = snapshot ?: return@Button
                    val report = buildString {
                        appendLine("A55 Performans Teşhis Raporu")
                        appendLine("Ölçüm zamanı: ${s.capturedAt}")
                        appendLine(s.toJson())
                        appendLine()
                        appendLine("20 saniyelik uygulama içi test: ${if (testFinished) "Tamamlandı" else "Çalıştırılmadı"}")
                        appendLine("Kare aralığı: ${frameMonitor.totalFrames}, 32ms üzeri: ${frameMonitor.slowFrames}, en uzun: ${frameMonitor.worstFrameMs} ms")
                        appendLine("Not: Bu kare ölçümü yalnızca teşhis uygulamasını kapsar; One UI veya diğer uygulamaları doğrudan ölçmez.")
                    }
                    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, "A55 Performans Teşhis Raporu"); putExtra(Intent.EXTRA_TEXT, report) }
                    context.startActivity(Intent.createChooser(send, "Raporu paylaş"))
                }, enabled = snapshot != null, modifier = Modifier.fillMaxWidth()) { Text("Raporu paylaş") }

                Text("Gizlilik: İnternet izni yok. Ölçümler cihazda yapılır. Test, sistem ayarlarına müdahale etmez.",
                    color = Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun Metric(title: String, primary: String, secondary: String) {
    Card {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(primary, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(secondary, color = Muted, fontSize = 12.sp)
        }
    }
}

package com.egemen.a55diagnostic

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val frameMonitor = FrameMonitor()

    override fun onResume() {
        super.onResume()
        frameMonitor.start()
    }

    override fun onPause() {
        frameMonitor.stop()
        super.onPause()
    }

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
    var isLoading by remember { mutableStateOf(true) }
    var refreshTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        snapshot = withContext(Dispatchers.IO) { DeviceDiagnostics.capture(context) }
        refreshTime = System.currentTimeMillis()
        isLoading = false
    }

    MaterialTheme(colorScheme = lightColorScheme(
        primary = Color(0xFF176B5B),
        secondary = Color(0xFFB66A43),
        background = Color(0xFFF4F6F5),
        surface = Color.White
    )) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFFF4F6F5)) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("A55 PERFORMANS", fontSize = 13.sp, color = Color(0xFF176B5B), fontWeight = FontWeight.Bold)
                Text("Cihaz teşhis merkezi", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Color(0xFF17221F))

                val current = snapshot
                if (current == null) {
                    Text(if (isLoading) "İlk ölçüm hazırlanıyor…" else "Ölçüm alınamadı. Yeniden deneyin.",
                        color = Color(0xFF65716D))
                } else {
                    Text("${current.manufacturer} ${current.model}  •  Android ${current.androidVersion}", color = Color(0xFF65716D))
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF173F37))) {
                        Column(Modifier.padding(18.dp)) {
                            Text("GENEL DURUM", color = Color(0xFFB9D8CF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(if (current.lowMemory) "Bellek baskısı algılandı" else "Sistem belleği normal bildiriyor",
                                color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                            Text("Bu bilgi tek başına telefonun genel performansını açıklamaz.", color = Color(0xFFD1E1DC), fontSize = 12.sp)
                        }
                    }
                    MetricCard("BELLEK", Icons.Default.Memory,
                        "Kullanılabilir: ${DeviceDiagnostics.formatBytes(context, current.availableRam)}",
                        "Toplam: ${DeviceDiagnostics.formatBytes(context, current.totalRam)}  •  Uygulama: ${current.appPssKb} KB")
                    MetricCard("DEPOLAMA", Icons.Default.Storage,
                        "Boş: ${DeviceDiagnostics.formatBytes(context, current.availableStorage)}",
                        "Toplam: ${DeviceDiagnostics.formatBytes(context, current.totalStorage)}")
                    MetricCard("PİL VE SICAKLIK", Icons.Default.BatteryFull,
                        "Pil: ${current.batteryPercent?.let { "$it%" } ?: "Erişilemiyor"}  •  Pil sağlığı: ${current.batteryHealth}",
                        "Pil sıcaklığı: ${current.batteryTemperatureC?.let { String.format(Locale.getDefault(), "%.1f °C", it) } ?: "Erişilemiyor"}  •  Termal durum: ${current.thermalStatus}")
                    MetricCard("İŞLEMCİ", Icons.Default.Speed,
                        "${current.cores} mantıksal çekirdek",
                        "Yonga: ${current.chipset}  •  CPU frekansı: ${current.cpuFrequencyMhz?.let { "$it MHz" } ?: "Erişilemiyor"}")
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("ARAYÜZ AKICILIĞI", fontWeight = FontWeight.Bold, color = Color(0xFF26332F))
                            Spacer(Modifier.height(8.dp))
                            Text("İzlenen kare: ${frameMonitor.totalFrames}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text("32 ms üzeri kare: ${frameMonitor.slowFrames}  •  En uzun kare: ${String.format(Locale.getDefault(), "%.1f ms", frameMonitor.worstFrameMs)}",
                                color = Color(0xFF65716D), fontSize = 13.sp)
                            Text("Sayaç yalnızca bu uygulama ekrandayken ölçüm yapar; diğer ekranların takılmasını doğrudan ölçmez.",
                                color = Color(0xFF65716D), fontSize = 12.sp)
                        }
                    }
                }

                Button(
                    onClick = {
                        scope.launch {
                            isLoading = true
                            val result = withContext(Dispatchers.IO) { DeviceDiagnostics.capture(context) }
                            snapshot = result
                            refreshTime = System.currentTimeMillis()
                            isLoading = false
                        }
                    },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (isLoading) "Ölçüm alınıyor…" else "Şimdi yeniden ölç") }

                Button(
                    onClick = {
                        val reportSnapshot = snapshot ?: return@Button
                        val report = buildString {
                            appendLine("A55 Performans Teşhis Raporu")
                            appendLine("Ölçüm zamanı: ${reportSnapshot.capturedAt}")
                            appendLine(reportSnapshot.toJson())
                            appendLine()
                            appendLine("Arayüz ölçümü: ${frameMonitor.totalFrames} kare, ${frameMonitor.slowFrames} yavaş kare, en uzun ${frameMonitor.worstFrameMs} ms")
                        }
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "A55 Performans Teşhis Raporu")
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        context.startActivity(Intent.createChooser(send, "Teşhis raporunu paylaş"))
                    },
                    enabled = snapshot != null,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Raporu paylaş (JSON)") }

                Divider(color = Color(0xFFDDE4E0))
                Text("Gizlilik: Ağ bağlantısı ve özel izin gerektirmez. Ölçümler cihaz üzerinde yapılır.",
                    color = Color(0xFF65716D), fontSize = 12.sp)
                Text("Son yenileme: ${java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(java.util.Date(refreshTime))}",
                    color = Color(0xFF89938F), fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun MetricCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, primary: String, secondary: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("●", color = Color(0xFF176B5B), fontSize = 22.sp)
            Column {
                Text(title, color = Color(0xFF176B5B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(primary, color = Color(0xFF26332F), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(secondary, color = Color(0xFF65716D), fontSize = 12.sp)
            }
        }
    }
}

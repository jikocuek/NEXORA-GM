package com.nexora.booster

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MonitorScreen(vm: NexoraViewModel) {
    val running by OverlayService.running.collectAsState()
    val r by OverlayService.reading.collectAsState()
    val gameName = vm.apps.firstOrNull { it.pkg == r.pkg }?.label ?: r.pkg

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Monitor", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Pantau performa perangkat & game secara real-time", color = NX.Muted, fontSize = 12.sp)

        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Speed, null, tint = NX.PurpleLight)
                    Spacer(Modifier.width(8.dp))
                    Text("FPS Monitor", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(if (running) "OVERLAY ON" else "OVERLAY OFF", color = if (running) NX.Green else NX.Muted, fontSize = 11.sp)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(if (r.fps >= 0) "${r.fps}" else "--", fontSize = 52.sp, fontWeight = FontWeight.Bold)
                    Text(" FPS", color = NX.Muted, fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
                }
                if (r.pkg.isNotEmpty()) {
                    Text(gameName, color = NX.PurpleLight, fontSize = 13.sp, maxLines = 1)
                    Text("Rata-rata ${r.avg}  •  Min ${r.min}  •  Maks ${r.max}", color = NX.Muted, fontSize = 12.sp)
                } else {
                    Text(
                        "Aktifkan overlay, lalu buka game. FPS tampil di atas layar game dan dicatat di sini.",
                        color = NX.Muted, fontSize = 12.sp, lineHeight = 17.sp
                    )
                }
                Sparkline(
                    r.history.map { it.toFloat() }, NX.Purple, 0f, maxOf(60, r.max).toFloat(),
                    Modifier.fillMaxWidth().height(70.dp)
                )
                Box(
                    Modifier.fillMaxWidth().clip(CircleShape)
                        .background(if (running) Color(0xFF2A1A1E) else NX.Purple)
                        .clickable { vm.toggleOverlay() }.padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) { Text(if (running) "Matikan Overlay FPS" else "Aktifkan Overlay FPS", fontWeight = FontWeight.SemiBold) }
            }
        }

        MetricCard(Icons.Default.Memory, "CPU", if (vm.shizukuGranted) "${vm.cpu}%" else "-- (butuh Shizuku)", vm.cpuHist, 0f, 100f)
        MetricCard(Icons.Default.DeveloperBoard, "RAM", "${vm.ramPct}%  (${vm.ramUsedMb} / ${vm.ramTotalMb} MB)", vm.ramHist, 0f, 100f)
        MetricCard(Icons.Default.Thermostat, "Suhu Baterai", "${"%.1f".format(vm.temp)}°C", vm.tempHist, 25f, 50f)
        GlassCard(Modifier.fillMaxWidth(), radius = 20.dp) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (vm.charging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryFull, null, tint = NX.PurpleLight)
                Spacer(Modifier.width(10.dp))
                Text("Baterai", color = NX.Muted, modifier = Modifier.weight(1f))
                Text("${vm.batteryPct}%" + if (vm.charging) " • mengisi" else "", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun MetricCard(icon: ImageVector, title: String, value: String, values: List<Float>, minV: Float, maxV: Float) {
    GlassCard(Modifier.fillMaxWidth().height(120.dp), radius = 20.dp) {
        Sparkline(values, NX.Purple, minV, maxV, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.dp))
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = NX.PurpleLight, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, color = NX.Muted)
            }
            Spacer(Modifier.height(4.dp))
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

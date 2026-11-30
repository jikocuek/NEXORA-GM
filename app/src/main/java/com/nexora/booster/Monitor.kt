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
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.verticalScroll as vScroll
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MonitorScreen(vm: NexoraViewModel) {
    val running by GameWatchService.running.collectAsState()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Monitor", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Pantau performa perangkat secara real-time", color = NX.Muted, fontSize = 12.sp)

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
        GlassCard(Modifier.fillMaxWidth(), radius = 20.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SportsEsports, null, tint = NX.PurpleLight)
                    Spacer(Modifier.width(8.dp))
                    Text("Pemantau Game", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(if (running) "AKTIF" else "MATI", color = if (running) NX.Green else NX.Muted, fontSize = 11.sp)
                }
                Text(
                    "Menerapkan profil game otomatis saat game dibuka, mengembalikannya saat ditutup, dan memberi peringatan bila HP terlalu panas.",
                    color = NX.Muted, fontSize = 12.sp, lineHeight = 17.sp
                )
                Box(
                    Modifier.fillMaxWidth().clip(CircleShape)
                        .background(if (running) Color(0xFF5A2030) else NX.Purple)
                        .clickable { vm.toggleWatcher() }.padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) { Text(if (running) "Matikan Pemantau" else "Aktifkan Pemantau", fontWeight = FontWeight.SemiBold) }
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

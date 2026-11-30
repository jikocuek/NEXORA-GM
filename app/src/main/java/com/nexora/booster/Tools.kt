package com.nexora.booster

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Tool(
    val icon: ImageVector,
    val title: String,
    val sub: String,
    val active: Boolean,
    val onClick: () -> Unit
)

@Composable
fun ToolsScreen(vm: NexoraViewModel, onWhitelist: () -> Unit, onPermission: () -> Unit, onOpen: (Int) -> Unit = {}) {
    val watching by GameWatchService.running.collectAsState()
    val tools = listOf(
        Tool(Icons.Default.RocketLaunch, "Performance Mode", "Refresh rate maks, Game Mode & animasi cepat", vm.perfMode) { vm.togglePerf() },
        Tool(Icons.Default.CleaningServices, "Memory Cleaner", "Hentikan app latar & bebaskan RAM", false) { vm.boostNow() },
        Tool(Icons.Default.AcUnit, "Cooler Mode", "Kurangi beban sistem agar HP lebih adem", vm.coolerMode) { vm.toggleCooler() },
        Tool(Icons.Default.TouchApp, "Touch Optimizer", "Respons sentuhan lebih cepat", vm.touchMode) { vm.toggleTouch() },
        Tool(Icons.Default.DoNotDisturbOn, "Mode Fokus", "Bisukan notifikasi saat bermain", vm.dndMode) { vm.toggleDnd() },
        Tool(Icons.Default.DeleteSweep, "Bersihkan Cache", "Hapus cache semua aplikasi", false) { vm.clearCache() },
        Tool(Icons.Default.Layers, "Pemantau Game", "Profil game otomatis & peringatan suhu di latar", watching) { vm.toggleWatcher() },
        Tool(Icons.Default.Thermostat, "Peringatan Suhu", "Atur batas suhu & Cooler Mode otomatis", false) { onOpen(4) },
        Tool(Icons.Default.AspectRatio, "Resolusi Layar", "Turunkan resolusi untuk game lebih ringan", vm.resScale < 100) { onOpen(5) },
        Tool(Icons.Default.PhoneAndroid, "DPI Layar", "Ubah ukuran tampilan, langsung real-time", vm.dpi?.let { it.current != it.physical } == true) { onOpen(8) },
        Tool(Icons.Default.Palette, "Tampilan & Backup", "Warna aksen, background, backup", false) { onOpen(6) },
        Tool(Icons.Default.Shield, "Pengecualian", "Aplikasi yang tidak boleh dihentikan", false) { onWhitelist() },
        Tool(Icons.Default.VerifiedUser, "Permission", "Aktifkan semua izin lewat Shizuku", vm.allPermissionsOk) { onPermission() },
        Tool(Icons.Default.RestartAlt, "Reset Optimasi", "Kembalikan semua pengaturan default", false) { vm.resetAll() }
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Tools", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Semua fitur aktif — dijalankan lewat Shizuku (non-root)", color = NX.Muted, fontSize = 12.sp)
        Spacer(Modifier.height(2.dp))
        tools.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { ToolCard(it, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ToolCard(t: Tool, modifier: Modifier) {
    val borderC by animateColorAsState(if (t.active) NX.Purple else NX.Border, tween(250), label = "b")
    GlassCard(
        modifier.heightIn(min = 132.dp), radius = 22.dp, onClick = t.onClick,
        border = borderC
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(t.icon, if (t.active) NX.Green else NX.Purple, 42.dp)
                Spacer(Modifier.weight(1f))
                if (t.active) Text("ON", color = NX.Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Text(t.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.height(2.dp))
            Text(t.sub, color = NX.Muted, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

package com.nexora.booster

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, modifier = Modifier.weight(1f), fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SettingsDialog(vm: NexoraViewModel, onWhitelist: () -> Unit, onOpen: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NX.Card2,
        title = { Text("Pengaturan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SwitchRow("Auto Boost saat buka game", vm.autoBoost) { vm.updateAutoBoost(it) }
                SwitchRow("Auto overlay FPS saat main", vm.autoOverlay) { vm.updateAutoOverlay(it) }
                TextButton(onClick = { onDismiss(); onOpen(4) }) { Text("Overlay & peringatan suhu") }
                TextButton(onClick = { onDismiss(); onOpen(5) }) { Text("Resolusi layar") }
                TextButton(onClick = { onDismiss(); onOpen(6) }) { Text("Tampilan, tema & backup") }
                TextButton(onClick = { onDismiss(); onWhitelist() }) { Text("Pengecualian aplikasi") }
                TextButton(onClick = { onDismiss(); vm.resetAll() }) { Text("Reset semua optimasi") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } }
    )
}

@Composable
fun ProDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NX.Card2,
        title = { Text("NEXORA Pro") },
        text = { Text("Semua fitur premium sudah aktif dan bisa dipakai tanpa batas.") },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Mantap") } }
    )
}

@Composable
fun WhitelistDialog(vm: NexoraViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NX.Card2,
        title = { Text("Pengecualian") },
        text = {
            Column {
                Text("Aplikasi yang dicentang tidak akan dihentikan saat Boost.", fontSize = 12.sp, color = NX.Muted)
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(vm.apps, key = { it.pkg }) { a ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = a.pkg in vm.whitelist, onCheckedChange = { vm.toggleWhitelist(a.pkg) })
                            if (a.icon != null) {
                                Image(bitmap = a.icon, contentDescription = null, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(a.label, fontSize = 14.sp, maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Selesai") } }
    )
}

@Composable
private fun SliderRow(label: String, value: Int, range: ClosedFloatingPointRange<Float>, onChange: (Int) -> Unit) {
    var v by remember { mutableFloatStateOf(value.toFloat()) }
    Column {
        Text("$label: ${v.toInt()}", fontSize = 13.sp)
        Slider(value = v, onValueChange = { v = it; onChange(it.toInt()) }, valueRange = range)
    }
}

@Composable
private fun ChoiceChips(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, t ->
            Box(
                Modifier.clip(CircleShape).background(if (i == selected) NX.Purple else Color(0x33FFFFFF))
                    .clickable { onSelect(i) }.padding(horizontal = 14.dp, vertical = 8.dp)
            ) { Text(t, fontSize = 13.sp, color = if (i == selected) Color(0xFF140B2B) else Color.White, fontWeight = FontWeight.Medium) }
        }
    }
}

@Composable
fun OverlayOptionsDialog(vm: NexoraViewModel, onDismiss: () -> Unit) {
    val p = vm.prefs
    var show by remember { mutableStateOf(p.overlayShow) }
    var lock by remember { mutableStateOf(p.overlayLock) }
    var cpu by remember { mutableStateOf(p.showCpu) }
    var ram by remember { mutableStateOf(p.showRam) }
    var tmp by remember { mutableStateOf(p.showTemp) }
    var bat by remember { mutableStateOf(p.showBatt) }
    var clk by remember { mutableStateOf(p.showClock) }
    var size by remember { mutableIntStateOf(p.overlaySize) }
    var limit by remember { mutableIntStateOf(p.tempLimit) }
    var cooler by remember { mutableStateOf(p.autoCooler) }
    val limits = listOf(0, 42, 44, 46)
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = NX.Card2,
        title = { Text("Overlay & Suhu") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SwitchRow("Tampilkan overlay", show) { show = it; p.overlayShow = it }
                SwitchRow("Kunci posisi (tidak bisa digeser)", lock) { lock = it; p.overlayLock = it }
                Text("Ukuran teks", fontSize = 13.sp)
                ChoiceChips(listOf("Kecil", "Sedang", "Besar"), size) { size = it; p.overlaySize = it }
                SliderRow("Transparansi latar (%)", p.overlayOpacity, 30f..100f) { p.overlayOpacity = it }
                Text("Metrik yang ditampilkan", fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                SwitchRow("CPU", cpu) { cpu = it; p.showCpu = it }
                SwitchRow("RAM", ram) { ram = it; p.showRam = it }
                SwitchRow("Suhu", tmp) { tmp = it; p.showTemp = it }
                SwitchRow("Baterai", bat) { bat = it; p.showBatt = it }
                SwitchRow("Jam", clk) { clk = it; p.showClock = it }
                Text("Peringatan suhu", fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                ChoiceChips(listOf("Mati", "42°C", "44°C", "46°C"), limits.indexOf(limit).coerceAtLeast(0)) { limit = limits[it]; p.tempLimit = limits[it] }
                SwitchRow("Aktifkan Cooler Mode otomatis", cooler) { cooler = it; p.autoCooler = it }
                Text("Overlay & pemantau game aktif selama Overlay FPS dinyalakan.", color = NX.Muted, fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Selesai") } }
    )
}

@Composable
fun ResolutionDialog(vm: NexoraViewModel, onDismiss: () -> Unit) {
    val opts = listOf(100, 90, 80, 70)
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = NX.Card2,
        title = { Text("Resolusi layar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Turunkan resolusi agar game lebih ringan. Kerapatan layar ikut disesuaikan supaya tampilan tetap normal. Aktif sekarang: ${vm.resScale}%.", fontSize = 13.sp)
                ChoiceChips(opts.map { "$it%" }, opts.indexOf(vm.resScale).coerceAtLeast(0)) { vm.setResolution(opts[it]); onDismiss() }
                Text("Kalau tampilan aneh, pilih 100% atau 'Reset semua optimasi'.", color = NX.Muted, fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } }
    )
}

@Composable
fun AppearanceDialog(vm: NexoraViewModel, onPickBg: () -> Unit, onResetBg: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var accent by remember { mutableIntStateOf(vm.prefs.accent) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = NX.Card2,
        title = { Text("Tampilan & Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Warna aksen", fontSize = 13.sp)
                ChoiceChips(NX.ACCENTS.map { it.first }, accent) { accent = it; vm.prefs.accent = it; NX.setAccent(it) }
                TextButton(onClick = { onDismiss(); onPickBg() }) { Text("Pilih foto background sendiri") }
                TextButton(onClick = { onDismiss(); onResetBg() }) { Text("Kembalikan background bawaan") }
                TextButton(onClick = {
                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                    cm.setPrimaryClip(ClipData.newPlainText("nexora", vm.prefs.exportAll()))
                    vm.toast = "Backup disalin ke clipboard"
                    onDismiss()
                }) { Text("Salin backup pengaturan") }
                TextButton(onClick = {
                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                    val t = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                    val ok = t.startsWith("NEXORA-BACKUP:") && vm.prefs.importAll(t)
                    if (ok) vm.reloadFromPrefs()
                    vm.toast = if (ok) "Pengaturan dipulihkan" else "Clipboard tidak berisi backup NEXORA"
                    onDismiss()
                }) { Text("Pulihkan dari clipboard") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } }
    )
}

@Composable
fun ProfileDialog(vm: NexoraViewModel, app: AppEntry, onDismiss: () -> Unit) {
    val existing = vm.prefs.profile(app.pkg)
    var on by remember { mutableStateOf(existing != null) }
    var g by remember { mutableStateOf(existing ?: GameProfile()) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = NX.Card2,
        title = { Text("Profil ${app.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SwitchRow("Aktifkan profil game ini", on) { on = it }
                if (on) {
                    SwitchRow("Bersihkan RAM saat dibuka", g.boost) { g = g.copy(boost = it) }
                    SwitchRow("Performance Mode", g.perf) { g = g.copy(perf = it) }
                    SwitchRow("Touch Optimizer", g.touch) { g = g.copy(touch = it) }
                    SwitchRow("Mode Fokus (bisukan notifikasi)", g.dnd) { g = g.copy(dnd = it) }
                }
                Text("Diterapkan otomatis saat game dibuka dan dikembalikan saat ditutup, selama Overlay FPS aktif.", color = NX.Muted, fontSize = 11.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.prefs.setProfile(app.pkg, if (on) g else null); vm.toast = "Profil disimpan"; onDismiss() }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

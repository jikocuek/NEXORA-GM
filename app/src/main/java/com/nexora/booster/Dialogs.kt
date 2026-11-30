package com.nexora.booster

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, modifier = Modifier.weight(1f), fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SettingsDialog(vm: NexoraViewModel, onWhitelist: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NX.Card2,
        title = { Text("Pengaturan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SwitchRow("Auto Boost saat buka game", vm.autoBoost) { vm.updateAutoBoost(it) }
                SwitchRow("Auto overlay FPS saat main", vm.autoOverlay) { vm.updateAutoOverlay(it) }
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

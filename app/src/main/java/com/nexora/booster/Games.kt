package com.nexora.booster

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GamesScreen(vm: NexoraViewModel, onProfile: (AppEntry) -> Unit = {}) {
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    val base = if (tab == 0) vm.apps.filter { it.isGame || it.pkg in vm.favorites } else vm.apps
    val list = base.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("Game Launcher", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        Text(
            if (vm.autoBoost) "Auto Boost aktif — game dioptimalkan saat dibuka"
            else "Auto Boost mati (aktifkan di Pengaturan)",
            color = NX.Muted, fontSize = 12.sp
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Game & Favorit", tab == 0) { tab = 0 }
            Chip("Semua Aplikasi", tab == 1) { tab = 1 }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            placeholder = { Text("Cari aplikasi…") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NX.Purple, unfocusedBorderColor = NX.Border),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        if (list.isEmpty()) {
            Text(
                if (tab == 0) "Belum ada game terdeteksi. Buka tab \"Semua Aplikasi\" lalu beri bintang ★ pada game kamu."
                else "Tidak ada aplikasi ditemukan.",
                color = NX.Muted, fontSize = 13.sp, modifier = Modifier.padding(8.dp)
            )
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(list, key = { it.pkg }) { app ->
                GlassCard(Modifier.fillMaxWidth(), radius = 18.dp) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (app.icon != null) {
                            Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)))
                        } else {
                            Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(NX.Card2))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(app.pkg, color = NX.Muted, fontSize = 10.sp, maxLines = 1)
                        }
                        val hasProfile = vm.prefs.profile(app.pkg) != null
                        IconButton(onClick = { onProfile(app) }) {
                            Icon(Icons.Default.Tune, "Profil", tint = if (hasProfile) NX.Purple else NX.Muted)
                        }
                        val fav = app.pkg in vm.favorites
                        IconButton(onClick = { vm.toggleFavorite(app.pkg) }) {
                            Icon(if (fav) Icons.Default.Star else Icons.Default.StarBorder, null, tint = if (fav) NX.Orange else NX.Muted)
                        }
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).background(NX.Purple).clickable { vm.launchGame(app.pkg) },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.PlayArrow, "Main", tint = Color.White) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape)
            .background(if (selected) NX.Purple else Color(0xB3140D28))
            .border(1.dp, if (selected) NX.Purple else NX.Border, CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp)
    ) { Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
}

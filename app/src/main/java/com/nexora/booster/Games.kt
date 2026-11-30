package com.nexora.booster

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val InkDark = Color(0xFF140B2B)

@Composable
fun GamesScreen(vm: NexoraViewModel, onProfile: (AppEntry) -> Unit = {}) {
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    val base = if (tab == 0) vm.apps.filter { it.isGame || it.pkg in vm.favorites } else vm.apps
    val list = base.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }
    val last = vm.apps.firstOrNull { it.pkg == vm.prefs.lastGame }
    val full = GridItemSpan(2)

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { full }) {
            Column(Modifier.padding(top = 8.dp)) {
                Text("Game Launcher", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (vm.autoBoost) NX.Green else NX.Muted))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (vm.autoBoost) "Auto Boost aktif • ${list.size} aplikasi" else "Auto Boost mati • ${list.size} aplikasi",
                        color = NX.Muted, fontSize = 13.sp
                    )
                }
            }
        }
        if (last != null && query.isBlank()) {
            item(span = { full }) { LastPlayedCard(vm, last) }
        }
        item(span = { full }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Game & Favorit", tab == 0) { tab = 0 }
                    Chip("Semua Aplikasi", tab == 1) { tab = 1 }
                }
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("Cari aplikasi…", color = NX.Muted) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = NX.Muted) },
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NX.Purple, unfocusedBorderColor = NX.Border,
                        focusedContainerColor = Color(0x66140D28), unfocusedContainerColor = Color(0x66140D28),
                        cursorColor = NX.Purple
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (list.isEmpty()) {
            item(span = { full }) {
                Text(
                    if (tab == 0) "Belum ada game terdeteksi. Buka tab \"Semua Aplikasi\" lalu beri bintang ★ pada game kamu."
                    else "Tidak ada aplikasi ditemukan.",
                    color = NX.Muted, fontSize = 13.sp, modifier = Modifier.padding(8.dp)
                )
            }
        }
        items(list, key = { it.pkg }) { app ->
            GameCard(vm, app, onProfile, Modifier.animateItem())
        }
    }
}

@Composable
private fun AppIcon(app: AppEntry, size: androidx.compose.ui.unit.Dp, radius: androidx.compose.ui.unit.Dp) {
    val shape = RoundedCornerShape(radius)
    if (app.icon != null) {
        Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(size).clip(shape))
    } else {
        Box(Modifier.size(size).clip(shape).background(NX.Card2), contentAlignment = Alignment.Center) {
            Text(app.label.take(1).uppercase(), fontSize = (size.value / 2.4f).sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PlayButton(size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(Brush.linearGradient(listOf(NX.Purple, NX.Pink)))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(Icons.Default.PlayArrow, "Main", tint = InkDark, modifier = Modifier.size(size * 0.6f)) }
}

@Composable
private fun LastPlayedCard(vm: NexoraViewModel, app: AppEntry) {
    val hasProfile = vm.prefs.profile(app.pkg) != null
    GlassCard(Modifier.fillMaxWidth(), radius = 28.dp, border = NX.Purple) {
        Box(
            Modifier.matchParentSize().background(
                Brush.horizontalGradient(listOf(NX.Purple.copy(alpha = 0.22f), Color.Transparent))
            )
        )
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app, 68.dp, 20.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("TERAKHIR DIMAINKAN", color = NX.PurpleLight, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(app.label, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(if (hasProfile) "Profil game aktif" else "Ketuk ▶ untuk lanjut main", color = NX.Muted, fontSize = 12.sp)
            }
            PlayButton(54.dp) { vm.launchGame(app.pkg) }
        }
    }
}

@Composable
private fun GameCard(vm: NexoraViewModel, app: AppEntry, onProfile: (AppEntry) -> Unit, modifier: Modifier) {
    val fav = app.pkg in vm.favorites
    val hasProfile = vm.prefs.profile(app.pkg) != null
    GlassCard(modifier.fillMaxWidth(), radius = 26.dp, border = if (hasProfile) NX.Purple else NX.Border) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(92.dp).background(
                        Brush.radialGradient(listOf(NX.Purple.copy(alpha = 0.30f), Color.Transparent)), CircleShape
                    )
                )
                AppIcon(app, 62.dp, 18.dp)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                app.label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, minLines = 2,
                textAlign = TextAlign.Center, lineHeight = 18.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.toggleFavorite(app.pkg) }, modifier = Modifier.size(36.dp)) {
                    Icon(if (fav) Icons.Default.Star else Icons.Default.StarBorder, "Favorit", tint = if (fav) NX.Orange else NX.Muted)
                }
                IconButton(onClick = { onProfile(app) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Tune, "Profil", tint = if (hasProfile) NX.Purple else NX.Muted)
                }
                PlayButton(40.dp) { vm.launchGame(app.pkg) }
            }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape)
            .background(if (selected) NX.Purple else Color(0x99140D28))
            .border(1.dp, if (selected) NX.Purple else NX.Border, CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = if (selected) InkDark else Color.White)
    }
}

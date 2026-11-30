package com.nexora.booster

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val InkDark = Color(0xFF140B2B)

@Composable
fun GamesScreen(vm: NexoraViewModel, onProfile: (AppEntry) -> Unit = {}) {
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    val list = remember(vm.apps, vm.favorites, tab, query) {
        val base = if (tab == 0) vm.apps.filter { it.isGame || it.pkg in vm.favorites } else vm.apps
        base.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }
    }
    val last = vm.apps.firstOrNull { it.pkg == vm.prefs.lastGame }
    val full = GridItemSpan(3)

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { full }) { SpaceHeader(vm) }
        if (last != null && query.isBlank()) {
            item(span = { full }) { LastPlayedCard(vm, last) }
        }
        item(span = { full }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Segmented(listOf("Game & Favorit", "Semua Aplikasi"), tab) { tab = it }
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
            GameTile(vm, app, onProfile, Modifier.animateItem())
        }
    }
}

@Composable
private fun SpaceHeader(vm: NexoraViewModel) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Game Space", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Text("Siap main dengan performa maksimal", color = NX.Muted, fontSize = 13.sp)
            }
            val on = vm.autoBoost
            Row(
                Modifier.clip(CircleShape)
                    .background(if (on) NX.Green.copy(alpha = 0.16f) else Color(0x33FFFFFF))
                    .border(1.dp, if (on) NX.Green.copy(alpha = 0.6f) else NX.Border, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Bolt, null, tint = if (on) NX.Green else NX.Muted, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (on) "Auto Boost" else "Boost mati", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) NX.Green else NX.Muted)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatPill(Icons.Default.DeveloperBoard, "RAM", "${vm.ramPct}%", Modifier.weight(1f))
            StatPill(Icons.Default.Thermostat, "Suhu", "${vm.temp.toInt()}°C", Modifier.weight(1f))
            StatPill(
                Icons.Default.RocketLaunch, "Mode",
                when { vm.perfMode -> "Performa"; vm.coolerMode -> "Cooler"; else -> "Normal" },
                Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, modifier: Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color(0x66140D28))
            .border(1.dp, NX.Border, RoundedCornerShape(16.dp)).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = NX.PurpleLight, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(label, color = NX.Muted, fontSize = 10.sp, lineHeight = 12.sp)
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(Color(0x66140D28))
            .border(1.dp, NX.Border, CircleShape).padding(4.dp)
    ) {
        options.forEachIndexed { i, t ->
            val on = i == selected
            val bg by animateColorAsState(if (on) NX.Purple else Color.Transparent, tween(250), label = "seg")
            val fg by animateColorAsState(if (on) InkDark else Color.White, tween(250), label = "segText")
            Box(
                Modifier.weight(1f).clip(CircleShape).background(bg)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) { Text(t, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = fg) }
        }
    }
}

@Composable
private fun AppIcon(app: AppEntry, size: Dp, radius: Dp) {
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
private fun LastPlayedCard(vm: NexoraViewModel, app: AppEntry) {
    val hasProfile = app.pkg in vm.profilePkgs
    GlassCard(Modifier.fillMaxWidth(), radius = 30.dp, border = NX.Purple) {
        Box(
            Modifier.matchParentSize().background(
                Brush.linearGradient(listOf(NX.Purple.copy(alpha = 0.30f), Color.Transparent, NX.Pink.copy(alpha = 0.12f)))
            )
        )
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(104.dp).background(
                            Brush.radialGradient(listOf(NX.Purple.copy(alpha = 0.45f), Color.Transparent)), CircleShape
                        )
                    )
                    AppIcon(app, 78.dp, 22.dp)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("TERAKHIR DIMAINKAN", color = NX.PurpleLight, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text(app.label, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, lineHeight = 26.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(if (hasProfile) "Profil game aktif" else "Siap dimainkan", color = NX.Muted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            val src = remember { MutableInteractionSource() }
            val pressed by src.collectIsPressedAsState()
            val sc by animateFloatAsState(if (pressed) 0.97f else 1f, spring(), label = "playScale")
            Row(
                Modifier.fillMaxWidth().scale(sc).clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(NX.Purple, NX.Pink)))
                    .clickable(interactionSource = src, indication = null) { vm.launchGame(app.pkg) }
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.PlayArrow, null, tint = InkDark, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(6.dp))
                Text("MAIN SEKARANG", color = InkDark, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, letterSpacing = 1.sp)
            }
        }
    }
}

@Composable
private fun GameTile(vm: NexoraViewModel, app: AppEntry, onProfile: (AppEntry) -> Unit, modifier: Modifier) {
    val fav = app.pkg in vm.favorites
    val hasProfile = app.pkg in vm.profilePkgs
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.95f else 1f, spring(), label = "tileScale")
    GlassCard(
        modifier.fillMaxWidth().scale(sc), radius = 22.dp,
        border = if (hasProfile) NX.Purple else NX.Border
    ) {
        Column(
            Modifier.fillMaxWidth()
                .clickable(interactionSource = src, indication = null) { vm.launchGame(app.pkg) }
                .padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(78.dp).background(
                        Brush.radialGradient(listOf(NX.Purple.copy(alpha = 0.30f), Color.Transparent)), CircleShape
                    )
                )
                AppIcon(app, 56.dp, 16.dp)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                app.label, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 2, minLines = 2,
                textAlign = TextAlign.Center, lineHeight = 15.sp
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.toggleFavorite(app.pkg) }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        if (fav) Icons.Default.Star else Icons.Default.StarBorder, "Favorit",
                        tint = if (fav) NX.Orange else NX.Muted, modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = { onProfile(app) }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Tune, "Profil", tint = if (hasProfile) NX.Purple else NX.Muted, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

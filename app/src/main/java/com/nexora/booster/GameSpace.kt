package com.nexora.booster

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private val Ink = Color(0xFF140B2B)
private val PanelBg = Color(0x99140D28)

/**
 * Game Space layar penuh mode landscape ala Xarena:
 * kiri = status & mode, tengah = daftar game + pemutar, kanan = musik real-time (ytmusic-api).
 */
@Composable
fun GameSpaceScreen(vm: NexoraViewModel, onExit: () -> Unit, onProfile: (AppEntry) -> Unit) {
    val act = LocalContext.current as? Activity
    DisposableEffect(Unit) {
        act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val ctl = act?.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        ctl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            ctl?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    Box(Modifier.fillMaxSize()) {
        SpaceBackground(Modifier.fillMaxSize())
        Row(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LeftPanel(vm, onExit, Modifier.width(158.dp).fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GameArea(vm, onProfile, Modifier.weight(1f).fillMaxWidth())
                NowPlayingBar(Modifier.fillMaxWidth())
            }
            MusicPanel(vm, Modifier.width(290.dp).fillMaxHeight())
        }
    }
}

// ───────────────────────── kiri ─────────────────────────

@Composable
private fun LeftPanel(vm: NexoraViewModel, onExit: () -> Unit, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onExit, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", tint = Color.White)
            }
            NLogo(Modifier.size(28.dp))
            Spacer(Modifier.width(6.dp))
            Text("NEXORA", fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp, fontSize = 15.sp)
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(PanelBg)
                .border(1.dp, NX.Border, RoundedCornerShape(18.dp)).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Stat(Icons.Default.Memory, "CPU", if (vm.shizukuGranted) "${vm.cpu}%" else "--")
            Stat(Icons.Default.DeveloperBoard, "RAM", "${vm.ramPct}%")
            Stat(Icons.Default.Thermostat, "Suhu", "${vm.temp.toInt()}°C")
        }
        ToggleChip(Icons.Default.Bolt, "Auto Boost", vm.autoBoost) { vm.updateAutoBoost(!vm.autoBoost) }
        ToggleChip(Icons.Default.RocketLaunch, "Performa", vm.perfMode) { vm.togglePerf() }
        ToggleChip(Icons.Default.AcUnit, "Cooler", vm.coolerMode) { vm.toggleCooler() }
    }
}

@Composable
private fun Stat(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = NX.PurpleLight, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = NX.Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun ToggleChip(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (on) NX.Purple.copy(alpha = 0.22f) else PanelBg)
            .border(1.dp, if (on) NX.Purple else NX.Border, shape)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (on) NX.Purple else NX.Muted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(if (on) "ON" else "OFF", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (on) NX.Green else NX.Muted)
    }
}

// ───────────────────────── tengah ─────────────────────────

@Composable
private fun GameArea(vm: NexoraViewModel, onProfile: (AppEntry) -> Unit, modifier: Modifier) {
    var tab by remember { mutableIntStateOf(0) }
    val list = remember(vm.apps, vm.favorites, tab) {
        val base = if (tab == 0) vm.apps.filter { it.isGame || it.pkg in vm.favorites } else vm.apps
        val last = vm.prefs.lastGame
        base.sortedByDescending { it.pkg == last }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text("GAME SPACE", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp)
                Text("Pilih game, musik jalan terus", color = NX.Muted, fontSize = 11.sp)
            }
            TabPill("Game", tab == 0) { tab = 0 }
            TabPill("Semua App", tab == 1) { tab = 1 }
        }
        if (list.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    if (tab == 0) "Belum ada game terdeteksi.\nBuka \"Semua App\" lalu beri bintang ★ pada game kamu."
                    else "Tidak ada aplikasi ditemukan.",
                    color = NX.Muted, fontSize = 13.sp, textAlign = TextAlign.Center
                )
            }
        } else {
            LazyRow(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 8.dp)
            ) {
                items(list, key = { it.pkg }) { app ->
                    GameCard(vm, app, app.pkg == vm.prefs.lastGame, onProfile, Modifier.fillMaxHeight().width(138.dp))
                }
            }
        }
    }
}

@Composable
private fun TabPill(text: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(if (on) NX.Purple else PanelBg)
            .border(1.dp, if (on) NX.Purple else NX.Border, CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp)
    ) { Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) Ink else Color.White) }
}

@Composable
private fun GsIcon(app: AppEntry, size: Dp) {
    val shape = RoundedCornerShape(size * 0.28f)
    if (app.icon != null) {
        Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(size).clip(shape))
    } else {
        Box(Modifier.size(size).clip(shape).background(NX.Card2), contentAlignment = Alignment.Center) {
            Text(app.label.take(1).uppercase(), fontSize = (size.value / 2.4f).sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun GameCard(vm: NexoraViewModel, app: AppEntry, last: Boolean, onProfile: (AppEntry) -> Unit, modifier: Modifier) {
    val fav = app.pkg in vm.favorites
    val hasProfile = app.pkg in vm.profilePkgs
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xCC2A1D4F), Color(0xE6130B26))))
            .border(1.4.dp, if (last) NX.Purple else NX.Border, shape)
            .clickable { vm.launchGame(app.pkg) }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.toggleFavorite(app.pkg) }, modifier = Modifier.size(30.dp)) {
                Icon(
                    if (fav) Icons.Default.Star else Icons.Default.StarBorder, "Favorit",
                    tint = if (fav) NX.Orange else NX.Muted, modifier = Modifier.size(18.dp)
                )
            }
            if (last) Text("TERAKHIR", color = NX.PurpleLight, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            IconButton(onClick = { onProfile(app) }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Tune, "Profil", tint = if (hasProfile) NX.Purple else NX.Muted, modifier = Modifier.size(18.dp))
            }
        }
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(86.dp).background(Brush.radialGradient(listOf(NX.Purple.copy(alpha = 0.40f), Color.Transparent)), CircleShape))
            GsIcon(app, 58.dp)
        }
        Text(
            app.label, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 2,
            textAlign = TextAlign.Center, lineHeight = 15.sp, overflow = TextOverflow.Ellipsis
        )
        Row(
            Modifier.fillMaxWidth().clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(NX.Purple, NX.Pink))).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.PlayArrow, null, tint = Ink, modifier = Modifier.size(18.dp))
            Text("MAIN", color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, letterSpacing = 1.sp)
        }
    }
}

// ───────────────────────── pemutar ─────────────────────────

private fun fmt(sec: Float): String {
    val s = sec.toInt().coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
private fun SeekBar(modifier: Modifier = Modifier) {
    val frac = if (MusicPlayer.duration > 0f) (MusicPlayer.position / MusicPlayer.duration).coerceIn(0f, 1f) else 0f
    Box(
        modifier.height(16.dp).pointerInput(Unit) {
            detectTapGestures { MusicPlayer.seekTo(it.x / size.width) }
        },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0x33FFFFFF)))
        Box(
            Modifier.fillMaxWidth(frac).height(4.dp).clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(NX.Purple, NX.Pink)))
        )
    }
}

@Composable
private fun NowPlayingBar(modifier: Modifier) {
    val ctx = LocalContext.current
    val t = MusicPlayer.current
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier.clip(shape).background(PanelBg).border(1.dp, NX.Border, shape).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (t != null) {
            AsyncImage(
                model = t.thumb, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(NX.Card2)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    MusicPlayer.error ?: (if (MusicPlayer.loading && !MusicPlayer.playing) "Memuat…" else t.artist),
                    color = if (MusicPlayer.error != null) NX.Orange else NX.Muted,
                    fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(fmt(MusicPlayer.position), color = NX.Muted, fontSize = 10.sp)
                    SeekBar(Modifier.weight(1f).padding(horizontal = 6.dp))
                    Text(fmt(MusicPlayer.duration), color = NX.Muted, fontSize = 10.sp)
                }
            }
            Spacer(Modifier.width(6.dp))
            IconButton(onClick = { MusicPlayer.prev(ctx) }) { Icon(Icons.Default.SkipPrevious, "Sebelumnya", tint = Color.White) }
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(NX.Purple, NX.Pink)))
                    .clickable { MusicPlayer.toggle(ctx) },
                contentAlignment = Alignment.Center
            ) {
                if (MusicPlayer.loading && !MusicPlayer.playing) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = Ink, strokeWidth = 2.5.dp)
                } else {
                    Icon(if (MusicPlayer.playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Putar/Jeda", tint = Ink)
                }
            }
            IconButton(onClick = { MusicPlayer.next(ctx) }) { Icon(Icons.Default.SkipNext, "Berikutnya", tint = Color.White) }
        } else {
            Icon(Icons.Default.MusicNote, null, tint = NX.PurpleLight, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Text("Cari & pilih lagu di panel Musik →", color = NX.Muted, fontSize = 13.sp)
        }
    }
}

// ───────────────────────── musik (kanan) ─────────────────────────

@Composable
private fun MusicPanel(vm: NexoraViewModel, modifier: Modifier) {
    val ctx = LocalContext.current
    val server = vm.musicServer
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Track>>(emptyList()) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableIntStateOf(1) } // 0 ok, 1 memuat, 2 gagal, 3 server belum diatur
    var errMsg by remember { mutableStateOf("") }
    var showServer by remember { mutableStateOf(false) }

    // pencarian real-time (debounce) / daftar awal saat kolom kosong
    LaunchedEffect(query, server) {
        if (server.isBlank()) { status = 3; return@LaunchedEffect }
        status = 1
        if (query.isNotBlank()) delay(450)
        try {
            results = if (query.isBlank()) MusicApi.home(server) else MusicApi.search(server, query.trim())
            status = 0
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            status = 2
            errMsg = e.message ?: "Gagal terhubung"
        }
    }
    // saran pencarian
    LaunchedEffect(query, server) {
        suggestions = emptyList()
        if (query.isBlank() || server.isBlank()) return@LaunchedEffect
        delay(250)
        try {
            suggestions = MusicApi.suggest(server, query.trim())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.clip(shape).background(PanelBg).border(1.dp, NX.Border, shape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.MusicNote, null, tint = NX.Purple, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Musik", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = { showServer = true }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Settings, "Server musik", tint = NX.Muted, modifier = Modifier.size(18.dp))
            }
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp),
            placeholder = { Text("Cari lagu, artis…", color = NX.Muted, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = NX.Muted, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Close, "Hapus", tint = NX.Muted, modifier = Modifier.size(16.dp))
                }
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NX.Purple, unfocusedBorderColor = NX.Border,
                focusedContainerColor = Color(0x66140D28), unfocusedContainerColor = Color(0x66140D28),
                cursorColor = NX.Purple
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (suggestions.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(suggestions) { s ->
                    Text(
                        s, fontSize = 11.sp, maxLines = 1,
                        modifier = Modifier.clip(CircleShape).background(NX.Purple.copy(alpha = 0.18f))
                            .clickable { query = s }.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                status == 3 -> InfoState("Server musik belum diatur", "Atur server") { showServer = true }
                status == 2 && results.isEmpty() -> InfoState("Gagal: $errMsg", "Atur server") { showServer = true }
                status == 1 && results.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = NX.Purple, strokeWidth = 3.dp)
                }
                results.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Tidak ada hasil", color = NX.Muted, fontSize = 12.sp)
                }
                else -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    itemsIndexed(results, key = { i, t -> "${t.id}#$i" }) { i, t ->
                        TrackRow(t, MusicPlayer.current?.id == t.id) { MusicPlayer.playQueue(ctx, results, i) }
                    }
                }
            }
            if (status == 1 && results.isNotEmpty()) {
                LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter), color = NX.Purple, trackColor = Color.Transparent)
            }
        }
    }

    if (showServer) ServerDialog(server, onSave = { vm.updateMusicServer(it); showServer = false }, onDismiss = { showServer = false })
}

@Composable
private fun InfoState(text: String, button: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(text, color = NX.Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        TabPill(button, true, onClick)
    }
}

@Composable
private fun TrackRow(t: Track, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (active) NX.Purple.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick).padding(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = t.thumb, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(NX.Card2)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (active) NX.PurpleLight else Color.White
            )
            Text(t.artist, fontSize = 11.sp, color = NX.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (active) {
            Icon(
                if (MusicPlayer.playing) Icons.Default.GraphicEq else Icons.Default.Pause, null,
                tint = NX.Purple, modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ServerDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NX.Card2,
        title = { Text("Server musik", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tempel URL backend ytmusic-api (folder backend/ di-deploy ke Vercel).", color = NX.Muted, fontSize = 12.sp)
                OutlinedTextField(
                    value = text, onValueChange = { text = it }, singleLine = true,
                    placeholder = { Text("https://nama-kamu.vercel.app") },
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NX.Purple, cursorColor = NX.Purple)
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Simpan", color = NX.Purple) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = NX.Muted) } }
    )
}

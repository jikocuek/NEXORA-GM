package com.nexora.booster

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.shape.GenericShape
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
private val HexShape = GenericShape { s, _ ->
    moveTo(s.width * 0.25f, 0f); lineTo(s.width * 0.75f, 0f); lineTo(s.width, s.height * 0.5f)
    lineTo(s.width * 0.75f, s.height); lineTo(s.width * 0.25f, s.height); lineTo(0f, s.height * 0.5f); close()
}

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

    var intro by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(2700); intro = false }

    Box(Modifier.fillMaxSize()) {
        SpaceBackground(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TopBar(vm, onExit)
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GameArea(vm, onProfile, Modifier.weight(1f).fillMaxWidth())
                    NowPlayingBar(Modifier.fillMaxWidth())
                }
                MusicPanel(vm, Modifier.width(280.dp).fillMaxHeight())
            }
        }
        AnimatedVisibility(intro, exit = fadeOut(tween(500))) { TunnelLoading() }
    }
}

// ───────────────────────── atas / daftar game / hero ─────────────────────────

@Composable
private fun TopBar(vm: NexoraViewModel, onExit: () -> Unit) {
    val clock by produceState("--:--") {
        while (true) {
            val n = java.time.LocalTime.now()
            value = "%02d:%02d".format(n.hour, n.minute)
            delay(20_000)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(onClick = onExit, modifier = Modifier.size(32.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", tint = Color.White, modifier = Modifier.size(20.dp))
        }
        NLogo(Modifier.size(22.dp))
        Text("NEXORA", fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp, fontSize = 13.sp)
        Row(
            Modifier.clip(CircleShape).background(NX.Green.copy(alpha = 0.22f)).padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(if (vm.charging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryFull, null, tint = NX.Green, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(3.dp))
            Text("${vm.batteryPct}%", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = NX.Green)
        }
        Text(clock, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        MiniStat(Icons.Default.Memory, if (vm.shizukuGranted) "${vm.cpu}%" else "--")
        MiniStat(Icons.Default.DeveloperBoard, "${vm.ramPct}%")
        MiniStat(Icons.Default.Thermostat, "${vm.temp.toInt()}°")
        IconToggle(Icons.Default.Bolt, vm.autoBoost) { vm.updateAutoBoost(!vm.autoBoost) }
        IconToggle(Icons.Default.RocketLaunch, vm.perfMode) { vm.togglePerf() }
        IconToggle(Icons.Default.AcUnit, vm.coolerMode) { vm.toggleCooler() }
    }
}

@Composable
private fun MiniStat(icon: ImageVector, value: String) {
    Row(
        Modifier.clip(CircleShape).background(PanelBg).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = NX.PurpleLight, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text(value, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun IconToggle(icon: ImageVector, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(30.dp).clip(CircleShape)
            .background(if (on) NX.Purple.copy(alpha = 0.30f) else PanelBg)
            .border(1.dp, if (on) NX.Purple else NX.Border, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = if (on) NX.Purple else NX.Muted, modifier = Modifier.size(16.dp)) }
}

@Composable
private fun GameArea(vm: NexoraViewModel, onProfile: (AppEntry) -> Unit, modifier: Modifier) {
    var tab by remember { mutableIntStateOf(0) }
    var selPkg by remember { mutableStateOf<String?>(null) }
    val list = remember(vm.apps, vm.favorites, tab) {
        val base = if (tab == 0) vm.apps.filter { it.isGame || it.pkg in vm.favorites } else vm.apps
        val last = vm.prefs.lastGame
        base.sortedByDescending { it.pkg == last }
    }
    val sel = list.firstOrNull { it.pkg == selPkg } ?: list.firstOrNull()

    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            Modifier.width(160.dp).fillMaxHeight().clip(RoundedCornerShape(20.dp)).background(PanelBg)
                .border(1.dp, NX.Border, RoundedCornerShape(20.dp)).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TabPill("Game", tab == 0) { tab = 0 }
                TabPill("Semua", tab == 1) { tab = 1 }
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(list, key = { it.pkg }) { app ->
                    val on = app.pkg == sel?.pkg
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(if (on) NX.Purple.copy(alpha = 0.26f) else Color.Transparent)
                            .border(1.dp, if (on) NX.Purple else Color.Transparent, RoundedCornerShape(16.dp))
                            .clickable { selPkg = app.pkg }.padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GsIcon(app, 38.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(app.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
                    }
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (sel == null) {
                Text(
                    if (tab == 0) "Belum ada game terdeteksi.\nBuka \"Semua\" lalu beri bintang ★ pada game kamu." else "Tidak ada aplikasi.",
                    color = NX.Muted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center)
                )
            } else {
                Hero(vm, sel, sel.pkg == vm.prefs.lastGame, onProfile)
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

/** Game terpilih: ikon besar + nama, tombol MULAI besar di kanan bawah (seperti video referensi). */
@Composable
private fun Hero(vm: NexoraViewModel, app: AppEntry, last: Boolean, onProfile: (AppEntry) -> Unit) {
    val fav = app.pkg in vm.favorites
    val hasProfile = app.pkg in vm.profilePkgs
    Box(Modifier.fillMaxSize()) {
        Row(Modifier.align(Alignment.Center).padding(bottom = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(150.dp).background(Brush.radialGradient(listOf(NX.Purple.copy(alpha = 0.45f), Color.Transparent)), CircleShape))
                GsIcon(app, 96.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.widthIn(max = 220.dp)) {
                if (last) Text("TERAKHIR DIMAINKAN", color = NX.PurpleLight, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text(app.label, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 26.sp)
                Text(if (hasProfile) "Profil game aktif" else "Siap dimainkan", color = NX.Muted, fontSize = 11.sp)
                Row {
                    IconButton(onClick = { vm.toggleFavorite(app.pkg) }, modifier = Modifier.size(34.dp)) {
                        Icon(if (fav) Icons.Default.Star else Icons.Default.StarBorder, "Favorit", tint = if (fav) NX.Orange else NX.Muted)
                    }
                    IconButton(onClick = { onProfile(app) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Tune, "Profil", tint = if (hasProfile) NX.Purple else NX.Muted)
                    }
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomEnd).clip(RoundedCornerShape(18.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFFFF3D6E), Color(0xFFFF8FC7))))
                .clickable { vm.launchGame(app.pkg) }.padding(start = 22.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("MULAI", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, letterSpacing = 2.sp)
            Spacer(Modifier.width(14.dp))
            Box(Modifier.size(36.dp).clip(HexShape).background(Color(0x66000000)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.ChevronRight, null, tint = Color.White)
            }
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
    var retry by remember { mutableIntStateOf(0) }

    // pencarian real-time (debounce) / daftar awal saat kolom kosong
    LaunchedEffect(query, server, retry) {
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
        if (query.isBlank()) return@LaunchedEffect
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
                status == 2 && results.isEmpty() -> InfoState("Gagal: $errMsg", "Coba lagi") { retry++ }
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
        title = { Text("Server musik (opsional)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Opsional. Kosongkan = scrape langsung ke YouTube Music (tanpa server). Isi URL backend/ jika ingin pakai server sendiri.", color = NX.Muted, fontSize = 12.sp)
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

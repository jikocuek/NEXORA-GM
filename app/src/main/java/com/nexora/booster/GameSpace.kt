package com.nexora.booster

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
    var showMusic by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(0) } // 0 = Lobi Game, 1 = Game Space Center
    BackHandler(enabled = showMusic) { showMusic = false }
    BackHandler(enabled = !showMusic && page == 1) { page = 0 }
    LaunchedEffect(Unit) { delay(2700); intro = false }

    Box(Modifier.fillMaxSize()) {
        SpaceBackground(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TopBar(vm, onExit)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (page == 0) GameArea(vm, onProfile, { page = 1 }, Modifier.fillMaxSize())
                else CenterPage(vm, Modifier.fillMaxSize())
            }
            BottomBar(vm, page, { page = it }) { showMusic = true }
        }
        if (showMusic) {
            Box(Modifier.fillMaxSize().background(Color(0x77000000)).pointerInput(Unit) { detectTapGestures { showMusic = false } })
        }
        AnimatedVisibility(
            showMusic, modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally { it } + fadeIn(), exit = slideOutHorizontally { it } + fadeOut()
        ) {
            MusicPanel(
                vm,
                Modifier.width(380.dp).fillMaxHeight().windowInsetsPadding(WindowInsets.displayCutout).padding(12.dp),
                onClose = { showMusic = false }
            )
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
private fun GameArea(vm: NexoraViewModel, onProfile: (AppEntry) -> Unit, onCenter: () -> Unit, modifier: Modifier) {
    var all by remember { mutableStateOf(false) }
    var selPkg by remember { mutableStateOf<String?>(null) }
    val list = remember(vm.apps, vm.favorites, all) {
        val base = if (all) vm.apps else vm.apps.filter { it.isGame || it.pkg in vm.favorites }
        val last = vm.prefs.lastGame
        base.sortedByDescending { it.pkg == last }
    }
    val sel = list.firstOrNull { it.pkg == selPkg } ?: list.firstOrNull()

    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LazyColumn(Modifier.width(180.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (all) item(key = "back") {
                SideRow({ Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = NX.PurpleLight) }, "Selesai", "Pilih game dengan ★", false) { all = false }
            }
            items(list, key = { it.pkg }) { app ->
                SideRow(
                    { GsIcon(app, 40.dp) }, app.label,
                    if (app.pkg in vm.profilePkgs) "Profil aktif" else "Siap dimainkan", app.pkg == sel?.pkg
                ) { selPkg = app.pkg }
            }
            if (!all) item(key = "add") {
                SideRow({ Icon(Icons.Default.Add, null, tint = NX.Muted) }, "Tambah game", "Tampilkan semua app", false) { all = true }
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (sel == null) {
                Text(
                    "Belum ada game terdeteksi.\nKetuk \"Tambah game\" lalu beri bintang ★.",
                    color = NX.Muted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center)
                )
            } else {
                Hero(vm, sel, sel.pkg == vm.prefs.lastGame, onProfile, onCenter)
            }
        }
    }
}

@Composable
private fun SideRow(icon: @Composable () -> Unit, title: String, sub: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val bg = if (on) Brush.horizontalGradient(listOf(NX.Purple.copy(alpha = 0.40f), Color.Transparent))
    else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    Row(
        Modifier.fillMaxWidth().clip(shape).background(bg).clickable(onClick = onClick).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, fontSize = 9.sp, color = NX.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

/** Game terpilih: judul watermark besar, bubble asisten, tombol MULAI (seperti video referensi). */
@Composable
private fun Hero(vm: NexoraViewModel, app: AppEntry, last: Boolean, onProfile: (AppEntry) -> Unit, onCenter: () -> Unit) {
    val fav = app.pkg in vm.favorites
    val hasProfile = app.pkg in vm.profilePkgs
    Box(Modifier.fillMaxSize()) {
        Text(
            app.label.uppercase(), fontSize = 46.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false,
            color = Color.White.copy(alpha = 0.10f), textAlign = TextAlign.End, overflow = TextOverflow.Clip,
            modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 6.dp)
        )
        val bubble = RoundedCornerShape(14.dp)
        Row(
            Modifier.align(Alignment.TopEnd).clip(bubble).background(PanelBg).border(1.dp, NX.Border, bubble)
                .clickable(onClick = onCenter).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NLogo(Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Column {
                Text("Halo, Player.", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Ketuk untuk membuka Game Space Center", fontSize = 9.sp, color = NX.Muted)
            }
        }
        Row(Modifier.align(Alignment.CenterStart).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(140.dp).background(Brush.radialGradient(listOf(NX.Purple.copy(alpha = 0.45f), Color.Transparent)), CircleShape))
                GsIcon(app, 92.dp)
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

@Composable
private fun NavTab(icon: ImageVector, text: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val bg = if (on) Brush.horizontalGradient(listOf(Color(0xFFFF3D6E), Color(0xFFFF8FC7)))
    else Brush.horizontalGradient(listOf(Color(0x99140D28), Color(0x99140D28)))
    Row(
        Modifier.clip(shape).background(bg).border(1.dp, if (on) Color.Transparent else NX.Border, shape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
private fun BottomBar(vm: NexoraViewModel, page: Int, onPage: (Int) -> Unit, onMusic: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        NavTab(Icons.Default.Home, "Lobi Game", page == 0) { onPage(0) }
        Spacer(Modifier.width(8.dp))
        NavTab(Icons.Default.Speed, "Performa", page == 1) { onPage(1) }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconToggle(Icons.Default.MusicNote, MusicPlayer.playing) { onMusic() }
            IconToggle(Icons.Default.Bolt, vm.autoBoost) { vm.updateAutoBoost(!vm.autoBoost) }
            IconToggle(Icons.Default.RocketLaunch, vm.perfMode) { vm.togglePerf() }
            IconToggle(Icons.Default.AcUnit, vm.coolerMode) { vm.toggleCooler() }
        }
    }
}

@Composable
private fun CenterPage(vm: NexoraViewModel, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Gauge("CPU", if (vm.shizukuGranted) vm.cpu / 100f else 0f, if (vm.shizukuGranted) "${vm.cpu}%" else "--", Modifier.weight(1f))
        Gauge("RAM", vm.ramPct / 100f, "${vm.ramPct}%", Modifier.weight(1f))
        Gauge("SUHU", vm.temp / 60f, "${vm.temp.toInt()}°C", Modifier.weight(1f))
        Column(Modifier.weight(1.5f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("GAME SPACE CENTER", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
            ModeRow("Auto Boost", "Bersihkan RAM saat game dibuka", vm.autoBoost) { vm.updateAutoBoost(!vm.autoBoost) }
            ModeRow("Mode Performa", "Prioritaskan performa game", vm.perfMode) { vm.togglePerf() }
            ModeRow("Cooler", "Jaga suhu tetap dingin", vm.coolerMode) { vm.toggleCooler() }
        }
    }
}

@Composable
private fun Gauge(label: String, frac: Float, text: String, modifier: Modifier) {
    val f by animateFloatAsState(frac.coerceIn(0f, 1f), tween(600), label = "gauge")
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val sw = 9.dp.toPx()
            drawArc(Color(0x22FFFFFF), 135f, 270f, false, style = Stroke(sw, cap = StrokeCap.Round))
            drawArc(Brush.sweepGradient(listOf(NX.Purple, NX.Pink, NX.Purple)), 135f, 270f * f, false, style = Stroke(sw, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(label, fontSize = 10.sp, color = NX.Muted, letterSpacing = 2.sp)
        }
    }
}

@Composable
private fun ModeRow(title: String, sub: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(PanelBg).border(1.dp, if (on) NX.Purple else NX.Border, shape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(sub, fontSize = 10.sp, color = NX.Muted)
        }
        Switch(checked = on, onCheckedChange = { onClick() }, colors = SwitchDefaults.colors(checkedTrackColor = NX.Purple))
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
private fun NowPlayingBar(modifier: Modifier, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val t = MusicPlayer.current
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier.clip(shape).background(PanelBg).border(1.dp, NX.Border, shape).clickable(onClick = onClick).padding(10.dp),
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
            Text("Ketuk untuk membuka Musik", color = NX.Muted, fontSize = 13.sp)
        }
    }
}

// ───────────────────────── musik (kanan) ─────────────────────────

@Composable
private fun MusicPanel(vm: NexoraViewModel, modifier: Modifier, onClose: () -> Unit) {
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
        modifier.clip(shape).background(Color(0xF2120B26)).border(1.dp, NX.Border, shape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.MusicNote, null, tint = NX.Purple, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Musik", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = { showServer = true }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Settings, "Server musik", tint = NX.Muted, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Close, "Tutup", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        if (MusicPlayer.current != null) NowPlayingBar(Modifier.fillMaxWidth()) { }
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

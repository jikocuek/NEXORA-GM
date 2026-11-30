package com.nexora.booster

import android.content.Intent
import android.graphics.Color as AColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import java.io.File
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {
    private val vm: NexoraViewModel by viewModels()

    private val binderListener = Shizuku.OnBinderReceivedListener { runOnUiThread { vm.refreshPermissions() } }
    private val deadListener = Shizuku.OnBinderDeadListener { runOnUiThread { vm.refreshPermissions() } }
    private val permListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
        runOnUiThread { vm.refreshPermissions() }
    }

    private var customBg by mutableStateOf<ImageBitmap?>(null)
    private val bgFile get() = File(filesDir, "bg_custom.jpg")

    private val pickBg = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            val bmp = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) } ?: return@runCatching
            val s = minOf(1f, 1600f / maxOf(bmp.width, bmp.height))
            val out = if (s < 1f) android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * s).toInt(), (bmp.height * s).toInt(), true) else bmp
            bgFile.outputStream().use { out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it) }
            customBg = out.asImageBitmap()
        }.onFailure { vm.toast = "Gagal memuat foto" }
    }

    private fun loadCustomBg() {
        customBg = if (bgFile.exists()) runCatching { BitmapFactory.decodeFile(bgFile.path)?.asImageBitmap() }.getOrNull() else null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NX.setAccent(vm.prefs.accent)
        loadCustomBg()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT)
        )
        Shizuku.addBinderReceivedListenerSticky(binderListener)
        Shizuku.addBinderDeadListener(deadListener)
        Shizuku.addRequestPermissionResultListener(permListener)
        vm.refreshPermissions()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { vm.runSampling() }
        }

        setContent {
            NexoraTheme {
                var tab by remember { mutableIntStateOf(0) }
                var dialog by remember { mutableIntStateOf(0) } // 0 none, 1 settings, 2 pro, 3 whitelist, 4 suhu, 5 resolusi, 6 tampilan, 7 profil, 8 dpi
                var profileApp by remember { mutableStateOf<AppEntry?>(null) }
                var splash by remember { mutableStateOf(true) }
                val snack = remember { SnackbarHostState() }

                LaunchedEffect(Unit) {
                    delay(2300)
                    splash = false
                }
                LaunchedEffect(vm.toast) {
                    vm.toast?.let {
                        snack.showSnackbar(it)
                        vm.toast = null
                    }
                }

                Box(Modifier.fillMaxSize().background(NX.Bg)) {
                    if (tab == 1) {
                        BackHandler { tab = 0 }
                        GameSpaceScreen(vm, onExit = { tab = 0 }, onProfile = { profileApp = it; dialog = 7 })
                        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp))
                    } else {
                    val cb = customBg
                    if (cb != null) {
                        Image(cb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        SpaceBackground(Modifier.fillMaxSize())
                    }
                    Box(Modifier.fillMaxSize().background(NX.Scrim))
                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snack, Modifier.padding(bottom = 84.dp)) }
                    ) { pad ->
                        Box(Modifier.padding(pad).padding(bottom = 84.dp)) {
                            AnimatedContent(
                                targetState = tab,
                                transitionSpec = {
                                    fadeIn(tween(180)) togetherWith fadeOut(tween(100))
                                },
                                label = "tab"
                            ) { t ->
                                when (t) {
                                    0 -> HomeScreen(
                                        vm, onNav = { tab = it }, onPermission = { onPermissionClick() },
                                        onPro = { dialog = 2 }, onSettings = { dialog = 1 }
                                    )
                                    1 -> GamesScreen(vm, onProfile = { profileApp = it; dialog = 7 })
                                    2 -> MonitorScreen(vm)
                                    else -> ToolsScreen(vm, onWhitelist = { dialog = 3 }, onPermission = { onPermissionClick() }, onOpen = { dialog = it })
                                }
                            }
                        }
                    }
                    FloatingBar(
                        tab, { tab = it },
                        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp)
                    )
                    }
                    AnimatedVisibility(vm.busyLabel != null && !splash, enter = fadeIn(tween(200)), exit = fadeOut(tween(250))) {
                        BusyOverlay(vm.busyLabel ?: "")
                    }
                    when (dialog) {
                        1 -> SettingsDialog(vm, onWhitelist = { dialog = 3 }, onOpen = { dialog = it }, onDismiss = { dialog = 0 })
                        4 -> TempDialog(vm) { dialog = 0 }
                        5 -> ResolutionDialog(vm) { dialog = 0 }
                        6 -> AppearanceDialog(
                            vm,
                            onPickBg = { pickBg.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            onResetBg = { bgFile.delete(); customBg = null },
                            onDismiss = { dialog = 0 }
                        )
                        8 -> DpiDialog(vm) { dialog = 0 }
                        7 -> profileApp?.let { app -> ProfileDialog(vm, app) { dialog = 0 } }
                        2 -> ProDialog { dialog = 0 }
                        3 -> WhitelistDialog(vm) { dialog = 0 }
                    }
                    vm.perfReport?.let { PerfReportDialog(it) { vm.perfReport = null } }
                    AnimatedVisibility(splash, exit = fadeOut(tween(550)) + scaleOut(tween(550), targetScale = 1.08f)) {
                        Splash()
                    }
                }
            }
        }
        MusicPlayer.attach(this)
    }

    override fun onResume() {
        super.onResume()
        vm.refreshPermissions()
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderListener)
        Shizuku.removeBinderDeadListener(deadListener)
        Shizuku.removeRequestPermissionResultListener(permListener)
        super.onDestroy()
    }

    private fun onPermissionClick() {
        vm.refreshPermissions()
        when {
            !vm.shizukuRunning -> openShizuku() // izin sudah tersimpan di Shizuku; cukup nyalakan, NEXORA tersambung otomatis
            !vm.shizukuGranted -> try {
                Shizuku.requestPermission(REQ)
            } catch (t: Throwable) {
                vm.toast = "Gagal meminta izin Shizuku: ${t.message}"
            }
            else -> vm.grantViaShizuku()
        }
    }

    private fun openShizuku() {
        val i = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
        if (i != null) {
            startActivity(i)
            vm.toast = "Start Shizuku dulu, lalu kembali ke NEXORA"
        } else {
            vm.toast = "Shizuku belum terpasang — buka halaman unduhan"
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
        }
    }

    companion object {
        private const val REQ = 7301
    }
}

@Composable
private fun FloatingBar(sel: Int, onSel: (Int) -> Unit, modifier: Modifier = Modifier) {
    val items: List<Pair<String, ImageVector>> = listOf(
        "Beranda" to Icons.Default.Home,
        "Game" to Icons.Default.SportsEsports,
        "Monitor" to Icons.Default.BarChart,
        "Tools" to Icons.Default.GridView
    )
    val shape = RoundedCornerShape(32.dp)
    Row(
        modifier
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xF5241A44), Color(0xF5150D2B))))
            .border(1.dp, NX.Border, shape)
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { i, (label, icon) ->
            val on = sel == i
            val bg by animateColorAsState(
                if (on) NX.Purple.copy(alpha = 0.28f) else Color.Transparent, tween(300), label = "bg"
            )
            val tint by animateColorAsState(if (on) Color.White else NX.Muted, tween(300), label = "tint")
            val w by animateDpAsState(
                if (on) 116.dp else 54.dp,
                spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow), label = "w"
            )
            Row(
                Modifier.width(w).height(48.dp).clip(CircleShape).background(bg)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSel(i) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, label, tint = tint, modifier = Modifier.size(24.dp))
                if (on) {
                    Text(
                        label, color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Loader(size: androidx.compose.ui.unit.Dp, content: @Composable BoxScope.() -> Unit = {}) {
    val t = rememberInfiniteTransition(label = "loader")
    val rot by t.animateFloat(
        0f, 360f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "rot"
    )
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().rotate(rot)) {
            val sw = 5.dp.toPx()
            drawArc(
                brush = Brush.sweepGradient(listOf(Color.Transparent, NX.Purple, NX.Pink)),
                startAngle = 0f, sweepAngle = 280f, useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(sw / 2, sw / 2),
                size = androidx.compose.ui.geometry.Size(this.size.width - sw, this.size.height - sw),
                style = Stroke(sw, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

@Composable
private fun Splash() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(2000, easing = FastOutSlowInEasing)) }
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        0.92f, 1.08f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p"
    )
    Box(
        Modifier.fillMaxSize().background(Color(0xFF08040F))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        TunnelCanvas(Modifier.fillMaxSize())
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                OrbitRings(Modifier.fillMaxSize())
                NLogo(Modifier.size(72.dp).scale(pulse))
            }
            Spacer(Modifier.height(22.dp))
            Text("NEXORA", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 8.sp, color = Color.White)
            Spacer(Modifier.height(14.dp))
            Box(Modifier.width(190.dp).height(4.dp).clip(CircleShape).background(Color(0x22FFFFFF))) {
                Box(
                    Modifier.fillMaxWidth(progress.value).fillMaxHeight()
                        .background(Brush.horizontalGradient(listOf(NX.Purple, NX.Pink)))
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                when {
                    progress.value < 0.35f -> "Menyiapkan performa…"
                    progress.value < 0.70f -> "Memuat Game Space…"
                    else -> "Hampir siap…"
                },
                color = NX.Muted, fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun BusyOverlay(label: String) {
    Box(
        Modifier.fillMaxSize().background(Color(0xD9080412))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Loader(72.dp)
            Spacer(Modifier.height(18.dp))
            Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}

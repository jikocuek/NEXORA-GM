package com.nexora.booster

import android.Manifest
import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.BatteryManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

data class AppEntry(val label: String, val pkg: String, val isGame: Boolean, val icon: ImageBitmap?)

class NexoraViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Context = app
    val prefs = Prefs(app)
    private val cpuSampler = CpuSampler()

    // ---- permissions ----
    var shizukuRunning by mutableStateOf(false)
    var shizukuGranted by mutableStateOf(false)
    /** true = Shizuku pernah diizinkan (tersimpan) tapi layanannya sedang tidak terjangkau; menunggu tersambung lagi otomatis. */
    var shizukuReconnecting by mutableStateOf(false)
    var shizukuSaved by mutableStateOf(prefs.shizukuSaved)
    private var lastAliveMs = 0L
    var notifOk by mutableStateOf(false)
    val allPermissionsOk: Boolean get() = shizukuGranted && notifOk
    val missingPermissions: List<String>
        get() = buildList {
            if (!shizukuGranted) add("Shizuku")
            if (!notifOk) add("Notifikasi")
        }

    // ---- live stats ----
    var cpu by mutableIntStateOf(0)
    var ramPct by mutableIntStateOf(0)
    var ramUsedMb by mutableIntStateOf(0)
    var ramTotalMb by mutableIntStateOf(0)
    var temp by mutableFloatStateOf(0f)
    var batteryPct by mutableIntStateOf(0)
    var charging by mutableStateOf(false)
    val cpuHist = mutableStateListOf<Float>()
    val ramHist = mutableStateListOf<Float>()
    val tempHist = mutableStateListOf<Float>()

    // ---- feature state ----
    var perfMode by mutableStateOf(prefs.perfMode)
    var coolerMode by mutableStateOf(prefs.coolerMode)
    var touchMode by mutableStateOf(prefs.touchMode)
    var dndMode by mutableStateOf(prefs.dndMode)
    var autoBoost by mutableStateOf(prefs.autoBoost)
    var autoWatch by mutableStateOf(prefs.autoWatch)
    var favorites by mutableStateOf(prefs.favorites)
    var whitelist by mutableStateOf(prefs.whitelist)

    var resScale by mutableIntStateOf(prefs.resScale)
    var soundOn by mutableStateOf(prefs.soundOn)
    var profilePkgs by mutableStateOf(prefs.profilePkgs())
    var perfReport by mutableStateOf<List<Optimizer.PerfCheck>?>(null)
    var dpi by mutableStateOf<Optimizer.DpiInfo?>(null)

    var musicServer by mutableStateOf(prefs.musicServer)
    fun updateMusicServer(url: String) {
        val u = MusicApi.normalize(url)
        musicServer = u
        prefs.musicServer = u
    }

    fun refreshProfiles() { profilePkgs = prefs.profilePkgs() }

    fun updateSound(on: Boolean) { soundOn = on; prefs.soundOn = on }

    fun loadDpi() {
        viewModelScope.launch { if (shizukuGranted) dpi = Optimizer.dpiInfo() }
    }

    /** Terapkan DPI langsung (real-time), tanpa dialog konfirmasi. */
    fun applyDpi(value: Int) {
        if (!shizukuGranted) return
        viewModelScope.launch {
            if (Optimizer.setDpi(value)) dpi = dpi?.copy(current = value) ?: Optimizer.dpiInfo()
        }
    }

    fun resetDpi() {
        if (!requireShizuku()) return
        viewModelScope.launch {
            Optimizer.resetDpi()
            resScale = 100; prefs.resScale = 100
            dpi = Optimizer.dpiInfo()
            toast = "DPI dikembalikan ke bawaan"
        }
    }

    fun reloadFromPrefs() {
        perfMode = prefs.perfMode; coolerMode = prefs.coolerMode; touchMode = prefs.touchMode; dndMode = prefs.dndMode
        autoBoost = prefs.autoBoost; autoWatch = prefs.autoWatch; soundOn = prefs.soundOn; refreshProfiles()
        favorites = prefs.favorites; whitelist = prefs.whitelist; resScale = prefs.resScale
        NX.setAccent(prefs.accent)
    }

    fun setResolution(scale: Int) {
        if (!requireShizuku()) return
        runBusy(if (scale >= 100) "Mengembalikan resolusi…" else "Mengubah resolusi ke $scale%…") {
            val ok = Optimizer.setResolution(scale)
            if (ok) {
                resScale = scale
                prefs.resScale = scale
                dpi = Optimizer.dpiInfo()
            }
            toast = if (!ok) "Gagal mengubah resolusi" else if (scale >= 100) "Resolusi dikembalikan ke default" else "Resolusi diturunkan ke $scale%"
        }
    }

    var busyLabel by mutableStateOf<String?>(null)
    var toast by mutableStateOf<String?>(null)
    var apps by mutableStateOf<List<AppEntry>>(emptyList())

    // ---- score ----
    val score: Int
        get() {
            var s = 100
            s -= maxOf(0, cpu - 50) / 2
            s -= maxOf(0, ramPct - 60) / 2
            s -= maxOf(0, temp.toInt() - 38) * 2
            return s.coerceIn(5, 100)
        }
    val scoreLabel: String
        get() = when {
            score >= 85 -> "Optimal"
            score >= 65 -> "Baik"
            score >= 40 -> "Sedang"
            else -> "Berat"
        }
    val scoreDesc: String
        get() = when {
            score >= 85 -> "Nikmati pengalaman gaming lebih maksimal."
            score >= 65 -> "Disarankan Boost sebelum bermain."
            else -> "Perangkat sedang berat. Lakukan Boost & Cooler Mode."
        }
    val gaugeLabel: String get() = if (score >= 65) "Siap Bermain" else "Perlu Boost"

    init {
        loadApps()
    }

    fun refreshPermissions() {
        if (perfMode != prefs.perfMode) perfMode = prefs.perfMode
        if (coolerMode != prefs.coolerMode) coolerMode = prefs.coolerMode
        if (touchMode != prefs.touchMode) touchMode = prefs.touchMode
        if (dndMode != prefs.dndMode) dndMode = prefs.dndMode
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val now = System.currentTimeMillis()
        if (alive) {
            lastAliveMs = now
            shizukuRunning = true
            shizukuGranted = runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
            shizukuReconnecting = false
            if (shizukuGranted && !prefs.shizukuSaved) {
                prefs.shizukuSaved = true
                shizukuSaved = true
            }
        } else if (prefs.shizukuSaved && lastAliveMs > 0 && now - lastAliveMs < GRACE_MS) {
            // Putus sesaat (mis. pindah WiFi <-> data seluler): pertahankan status terhubung, jangan disconnect.
            shizukuReconnecting = true
        } else {
            shizukuRunning = false
            shizukuGranted = false
            shizukuReconnecting = prefs.shizukuSaved
        }
        notifOk = ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    private fun MutableList<Float>.push(v: Float) {
        add(v)
        if (size > 40) removeAt(0)
    }

    private fun readLocalStats() {
        val am = ctx.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        ramTotalMb = (mi.totalMem / 1048576L).toInt()
        ramUsedMb = ((mi.totalMem - mi.availMem) / 1048576L).toInt()
        ramPct = if (ramTotalMb > 0) ramUsedMb * 100 / ramTotalMb else 0
        ramHist.push(ramPct.toFloat())

        temp = Sys.batteryTemp(ctx)
        tempHist.push(temp)

        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val scale = maxOf(1, i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100)
        batteryPct = level * 100 / scale
        val st = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
    }

    suspend fun runSampling() {
        while (true) {
            refreshPermissions()
            readLocalStats()
            if (shizukuGranted) {
                val c = withContext(Dispatchers.IO) { cpuSampler.sample() }
                if (c != null) {
                    cpu = c
                    cpuHist.push(c.toFloat())
                }
                if (dpi == null) dpi = Optimizer.dpiInfo()
                if (!prefs.permsGranted) {
                    Optimizer.grantSelf(ctx)
                    prefs.permsGranted = true
                    refreshPermissions()
                }
            }
            delay(3000)
        }
    }

    // ---- apps ----
    fun loadApps() {
        viewModelScope.launch(Dispatchers.Default) {
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val res = pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            val list = res.mapNotNull { ri ->
                val ai = ri.activityInfo ?: return@mapNotNull null
                val p = ai.packageName
                if (p == ctx.packageName) return@mapNotNull null
                val info = ai.applicationInfo
                @Suppress("DEPRECATION")
                val isGame = info.category == ApplicationInfo.CATEGORY_GAME ||
                    (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                val icon = runCatching { ri.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull()
                AppEntry(ri.loadLabel(pm).toString(), p, isGame, icon)
            }.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
            withContext(Dispatchers.Main) { apps = list }
        }
    }

    fun toggleFavorite(pkg: String) {
        val n = if (pkg in favorites) favorites - pkg else favorites + pkg
        favorites = n
        prefs.favorites = n
    }

    fun toggleWhitelist(pkg: String) {
        val n = if (pkg in whitelist) whitelist - pkg else whitelist + pkg
        whitelist = n
        prefs.whitelist = n
    }

    fun updateAutoBoost(v: Boolean) {
        autoBoost = v
        prefs.autoBoost = v
    }

    fun updateAutoWatch(v: Boolean) {
        autoWatch = v
        prefs.autoWatch = v
    }

    // ---- actions ----
    private fun requireShizuku(): Boolean {
        refreshPermissions()
        if (!shizukuGranted) {
            toast = "Aktifkan Shizuku & beri izin dulu (ketuk banner Permission)"
            return false
        }
        return true
    }

    private fun runBusy(label: String, block: suspend () -> Unit) {
        if (busyLabel != null) return
        viewModelScope.launch {
            busyLabel = label
            try {
                block()
            } finally {
                busyLabel = null
            }
        }
    }

    fun boostNow() {
        if (!requireShizuku()) return
        runBusy("Boost sedang berjalan…") {
            val r = Optimizer.cleanMemory(ctx, whitelist)
            Optimizer.trimCaches()
            toast = "Boost selesai • ${r.killed} aplikasi dihentikan • ${r.freedMb} MB RAM dibebaskan"
        }
    }

    fun clearCache() {
        if (!requireShizuku()) return
        runBusy("Membersihkan cache…") {
            Optimizer.trimCaches()
            toast = "Cache aplikasi dibersihkan"
        }
    }

    fun togglePerf() {
        if (!requireShizuku()) return
        val on = !perfMode
        runBusy(if (on) "Mengaktifkan Performance Mode…" else "Menonaktifkan Performance Mode…") {
            if (on && coolerMode) {
                Optimizer.setCooler(false)
                coolerMode = false
                prefs.coolerMode = false
            }
            val (ok, total) = Optimizer.setPerformance(ctx, on, prefs.lastGame)
            perfMode = on
            prefs.perfMode = on
            if (on) {
                val report = Optimizer.verifyPerformance(ctx)
                perfReport = report
                toast = "Performance Mode aktif • ${report.count { it.ok }}/${report.size} terverifikasi"
            } else {
                toast = "Performance Mode dimatikan"
            }
        }
    }

    fun toggleCooler() {
        if (!requireShizuku()) return
        val on = !coolerMode
        runBusy(if (on) "Mengaktifkan Cooler Mode…" else "Menonaktifkan Cooler Mode…") {
            if (on) {
                if (perfMode) {
                    Optimizer.setPerformance(ctx, false, prefs.lastGame)
                    perfMode = false
                    prefs.perfMode = false
                }
                Optimizer.cleanMemory(ctx, whitelist)
            }
            val (ok, total) = Optimizer.setCooler(on)
            coolerMode = on
            prefs.coolerMode = on
            toast = if (on) "Cooler Mode aktif ($ok/$total) • beban sistem dikurangi" else "Cooler Mode dimatikan"
        }
    }

    fun toggleTouch() {
        if (!requireShizuku()) return
        val on = !touchMode
        runBusy("Mengatur Touch Optimizer…") {
            val (ok, total) = Optimizer.setTouch(on)
            touchMode = on
            prefs.touchMode = on
            toast = if (on) "Touch Optimizer aktif ($ok/$total)" else "Touch Optimizer dimatikan"
        }
    }

    fun toggleDnd() {
        if (!requireShizuku()) return
        val on = !dndMode
        runBusy("Mengatur Mode Fokus…") {
            Optimizer.setDnd(on)
            dndMode = on
            prefs.dndMode = on
            toast = if (on) "Mode Fokus aktif (notifikasi dibisukan)" else "Mode Fokus dimatikan"
        }
    }

    fun resetAll() {
        if (!requireShizuku()) return
        runBusy("Mereset optimasi…") {
            Optimizer.resetAll(ctx)
            Optimizer.resetResolution()
            dpi = Optimizer.dpiInfo()
            resScale = 100; prefs.resScale = 100
            perfMode = false; coolerMode = false; touchMode = false; dndMode = false
            prefs.perfMode = false; prefs.coolerMode = false; prefs.touchMode = false; prefs.dndMode = false
            toast = "Semua optimasi dikembalikan ke default"
        }
    }

    fun toggleWatcher() {
        if (GameWatchService.running.value) {
            ctx.stopService(Intent(ctx, GameWatchService::class.java))
            return
        }
        if (!requireShizuku()) return
        startWatcher()
    }

    private fun startWatcher() {
        ctx.startForegroundService(Intent(ctx, GameWatchService::class.java))
    }

    fun launchGame(pkg: String) {
        val launch = ctx.packageManager.getLaunchIntentForPackage(pkg)
        if (launch == null) {
            toast = "Tidak bisa membuka aplikasi ini"
            return
        }
        prefs.lastGame = pkg
        if (busyLabel != null) return
        if (soundOn) GameSound.play(ctx)
        viewModelScope.launch {
            if (autoBoost && shizukuGranted) {
                busyLabel = "Mengoptimalkan untuk game…"
                try {
                    if (coolerMode) {
                        Optimizer.setCooler(false)
                        coolerMode = false
                        prefs.coolerMode = false
                    }
                    Optimizer.cleanMemory(ctx, whitelist, setOf(pkg))
                    Optimizer.setPerformance(ctx, true, pkg)
                    perfMode = true
                    prefs.perfMode = true
                } finally {
                    busyLabel = null
                }
            }
            if ((autoWatch || pkg in profilePkgs) && shizukuGranted && !GameWatchService.running.value) startWatcher()
            ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun grantViaShizuku() {
        if (!shizukuGranted) return
        runBusy("Mengaktifkan semua permission…") {
            Optimizer.grantSelf(ctx)
            refreshPermissions()
            toast = if (allPermissionsOk) "Semua permission aktif ✓" else "Sebagian izin perlu diaktifkan manual di Pengaturan"
        }
    }

    companion object {
        /** Toleransi putus sesaat sebelum Shizuku dianggap benar-benar mati. */
        private const val GRACE_MS = 120_000L
    }
}

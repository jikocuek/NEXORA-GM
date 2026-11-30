package com.nexora.booster

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FpsReading(
    val fps: Int = -1,
    val pkg: String = "",
    val avg: Int = 0,
    val min: Int = 0,
    val max: Int = 0,
    val low1: Int = 0,
    val history: List<Int> = emptyList(),
    val status: String = "Overlay mati"
)

/** Overlay FPS + pemantau game di latar belakang (profil per game, sesi FPS, peringatan suhu). */
class OverlayService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val ui = Handler(Looper.getMainLooper())
    private var view: TextView? = null
    private lateinit var wm: WindowManager
    private lateinit var lp: WindowManager.LayoutParams
    private val prefs by lazy { Prefs(this) }
    private var lockedFlag = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startAsForeground()
        try {
            addOverlay()
        } catch (t: Throwable) {
            stopSelf()
            return
        }
        running.value = true
        scope.launch { loop() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        running.value = false
        reading.value = FpsReading()
        scope.cancel()
        view?.let { runCatching { wm.removeView(it) } }
        view = null
        super.onDestroy()
    }

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("nexora_overlay", "FPS Overlay", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel("nexora_alert", "Peringatan Suhu", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n: Notification = Notification.Builder(this, "nexora_overlay")
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("NEXORA FPS Monitor")
            .setContentText("Aktif — memantau game di latar belakang")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
    }

    private fun overlayFlags(locked: Boolean): Int {
        var f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (locked) f = f or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return f
    }

    private fun addOverlay() {
        val d = resources.displayMetrics.density
        val tv = TextView(this).apply {
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.03f
            setShadowLayer(4f * d, 0f, 1f * d, 0xFF000000.toInt())
            setPadding((14 * d).toInt(), (8 * d).toInt(), (14 * d).toInt(), (8 * d).toInt())
            text = "NEXORA • menunggu game…"
        }
        lockedFlag = prefs.overlayLock
        lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            overlayFlags(lockedFlag),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.overlayX
            y = prefs.overlayY
        }
        var sx = 0
        var sy = 0
        var tx = 0f
        var ty = 0f
        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = lp.x; sy = lp.y; tx = e.rawX; ty = e.rawY }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = sx + (e.rawX - tx).toInt()
                    lp.y = sy + (e.rawY - ty).toInt()
                    runCatching { wm.updateViewLayout(tv, lp) }
                }
                MotionEvent.ACTION_UP -> { prefs.overlayX = lp.x; prefs.overlayY = lp.y }
            }
            true
        }
        wm.addView(tv, lp)
        view = tv
        applyStyle()
    }

    /** Terapkan opsi tampilan (ukuran, transparansi, kunci posisi, tampil/sembunyi) secara langsung. */
    private fun applyStyle() {
        val tv = view ?: return
        val d = resources.displayMetrics.density
        tv.textSize = when (prefs.overlaySize) { 0 -> 12f; 2 -> 17f; else -> 14f }
        val alpha = (prefs.overlayOpacity.coerceIn(30, 100) * 255 / 100)
        tv.background = GradientDrawable().apply {
            setColor((alpha shl 24) or 0x080412)
            cornerRadius = 22f * d
            setStroke((1.5f * d).toInt().coerceAtLeast(2), 0xFFA78BFF.toInt())
        }
        tv.visibility = if (prefs.overlayShow) View.VISIBLE else View.GONE
        if (prefs.overlayLock != lockedFlag) {
            lockedFlag = prefs.overlayLock
            lp.flags = overlayFlags(lockedFlag)
            runCatching { wm.updateViewLayout(tv, lp) }
        }
    }

    private fun isSystemPkg(p: String) =
        p.contains("launcher", true) || p.contains("systemui") || p.contains("home", true) || p == "android"

    private fun finishSession(pkg: String, fps: List<Int>, startMs: Long) {
        if (pkg.isEmpty() || isSystemPkg(pkg) || fps.size < 20) return
        val sorted = fps.sorted()
        val low = sorted.take(maxOf(1, sorted.size / 100)).average().toInt()
        val dur = (System.currentTimeMillis() - startMs) / 1000
        prefs.addSession("${System.currentTimeMillis()}|$pkg|${fps.average().toInt()}|${sorted.first()}|${sorted.last()}|$low|$dur")
    }

    private data class Saved(val perf: Boolean, val touch: Boolean, val dnd: Boolean)

    private suspend fun applyProfile(pkg: String, g: GameProfile): Saved {
        val saved = Saved(prefs.perfMode, prefs.touchMode, prefs.dndMode)
        if (g.boost) Optimizer.cleanMemory(this, prefs.whitelist, setOf(pkg))
        if (g.perf && !prefs.perfMode) {
            if (prefs.coolerMode) { Optimizer.setCooler(false); prefs.coolerMode = false }
            Optimizer.setPerformance(this, true, pkg)
            prefs.perfMode = true
        }
        if (g.touch && !prefs.touchMode) { Optimizer.setTouch(true); prefs.touchMode = true }
        if (g.dnd && !prefs.dndMode) { Optimizer.setDnd(true); prefs.dndMode = true }
        return saved
    }

    private suspend fun revertProfile(g: GameProfile, s: Saved) {
        if (g.perf && !s.perf && prefs.perfMode) { Optimizer.setPerformance(this, false, null); prefs.perfMode = false }
        if (g.touch && !s.touch && prefs.touchMode) { Optimizer.setTouch(false); prefs.touchMode = false }
        if (g.dnd && !s.dnd && prefs.dndMode) { Optimizer.setDnd(false); prefs.dndMode = false }
    }

    private suspend fun tempAlert(temp: Int) {
        val nm = getSystemService(NotificationManager::class.java)
        var msg = "Suhu baterai ${temp}°C melewati batas ${prefs.tempLimit}°C"
        if (prefs.autoCooler && !prefs.coolerMode) {
            if (prefs.perfMode) { Optimizer.setPerformance(this, false, null); prefs.perfMode = false }
            Optimizer.setCooler(true)
            prefs.coolerMode = true
            msg += " • Cooler Mode diaktifkan otomatis"
        }
        nm.notify(
            2,
            Notification.Builder(this, "nexora_alert").setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("HP mulai panas").setContentText(msg).setAutoCancel(true).build()
        )
    }

    private suspend fun loop() {
        val cpuSampler = CpuSampler()
        val am = getSystemService(ActivityManager::class.java)
        val hist = ArrayDeque<Int>()
        val session = ArrayList<Int>()
        var sessionPkg = ""
        var sessionStart = 0L
        var profPkg = ""
        var profile: GameProfile? = null
        var saved: Saved? = null
        var pkg: String? = null
        var lastCpu: Int? = null
        var lastAlert = 0L
        var tick = 0
        while (currentCoroutineContext().isActive) {
            ui.post { applyStyle() }
            if (tick % 2 == 0) pkg = FpsProbe.foregroundPackage()
            tick++
            val p = pkg
            var fps = -1
            var status: String
            if (p == null) {
                status = "App yang sedang dibuka tidak terbaca (cek izin Shizuku)"
            } else if (p == packageName) {
                status = "Buka game untuk mulai mengukur FPS"
            } else {
                if (p != sessionPkg) {
                    finishSession(sessionPkg, session, sessionStart)
                    session.clear()
                    hist.clear()
                    sessionPkg = p
                    sessionStart = System.currentTimeMillis()
                }
                if (p != profPkg) {
                    val old = profile
                    val os = saved
                    if (old != null && os != null) revertProfile(old, os)
                    profile = null
                    saved = null
                    profPkg = p
                    val g = prefs.profile(p)
                    if (g != null && !isSystemPkg(p)) {
                        profile = g
                        saved = applyProfile(p, g)
                    }
                }
                fps = FpsProbe.sampleFps(p) ?: -1
                status = FpsProbe.status
                if (fps >= 0) {
                    hist.addLast(fps)
                    while (hist.size > 60) hist.removeFirst()
                    if (session.size < 7200) session.add(fps)
                }
            }
            val low = if (hist.isEmpty()) 0 else hist.sorted().take(maxOf(1, hist.size / 100)).average().toInt()
            reading.value = FpsReading(
                fps = fps, pkg = if (p != null && p != packageName) p else "",
                avg = if (hist.isEmpty()) 0 else hist.average().toInt(),
                min = hist.minOrNull() ?: 0, max = hist.maxOrNull() ?: 0, low1 = low,
                history = hist.toList(), status = status
            )
            if (tick % 2 == 1 || lastCpu == null) lastCpu = cpuSampler.sample()
            val temp = Sys.batteryTemp(this).toInt()
            val limit = prefs.tempLimit
            if (limit > 0 && temp >= limit && System.currentTimeMillis() - lastAlert > 180_000) {
                lastAlert = System.currentTimeMillis()
                tempAlert(temp)
            }
            val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            val ramPct = if (mi.totalMem > 0) (100 - mi.availMem * 100 / mi.totalMem).toInt() else 0
            val bi = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val batt = (bi?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0) * 100 /
                maxOf(1, bi?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100)
            val txt = render(fps, lastCpu, temp, ramPct, batt)
            ui.post { view?.text = txt }
            delay(1000)
        }
    }

    private fun render(fps: Int, cpu: Int?, temp: Int, ram: Int, batt: Int): CharSequence {
        val sb = SpannableStringBuilder()
        val white = 0xFFFFFFFF.toInt()
        val dim = 0xFFD9CCFF.toInt()
        fun add(t: String, c: Int, big: Boolean = false) {
            val st = sb.length
            sb.append(t)
            sb.setSpan(ForegroundColorSpan(c), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (big) {
                sb.setSpan(StyleSpan(Typeface.BOLD), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(RelativeSizeSpan(1.3f), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        val fpsCol = when {
            fps < 0 -> white
            fps >= 55 -> 0xFF4DE08F.toInt()
            fps >= 30 -> 0xFFFFD166.toInt()
            else -> 0xFFFF6B7D.toInt()
        }
        add("FPS ", dim)
        add(if (fps >= 0) "$fps" else "--", fpsCol, true)
        if (prefs.showCpu) { add("   CPU ", dim); add("${cpu ?: "--"}%", white) }
        if (prefs.showRam) { add("   RAM ", dim); add("$ram%", white) }
        if (prefs.showTemp) add("   $temp°C", if (temp >= 45) 0xFFFF6B7D.toInt() else white)
        if (prefs.showBatt) { add("   BAT ", dim); add("$batt%", white) }
        if (prefs.showClock) add("   " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), dim)
        return sb
    }

    companion object {
        val running = MutableStateFlow(false)
        val reading = MutableStateFlow(FpsReading())
    }
}

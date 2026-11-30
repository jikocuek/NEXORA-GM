package com.nexora.booster

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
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

data class FpsReading(
    val fps: Int = -1,
    val pkg: String = "",
    val avg: Int = 0,
    val min: Int = 0,
    val max: Int = 0,
    val history: List<Int> = emptyList()
)

class OverlayService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val ui = Handler(Looper.getMainLooper())
    private var view: TextView? = null
    private lateinit var wm: WindowManager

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
        scope.cancel()
        view?.let { runCatching { wm.removeView(it) } }
        view = null
        super.onDestroy()
    }

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("nexora_overlay", "FPS Overlay", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n: Notification = Notification.Builder(this, "nexora_overlay")
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("NEXORA FPS Monitor")
            .setContentText("Overlay aktif — buka game untuk melihat FPS")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    private fun addOverlay() {
        val tv = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(26, 12, 26, 12)
            text = "NEXORA • menunggu game…"
            background = GradientDrawable().apply {
                setColor(0xCC0B0B12.toInt())
                cornerRadius = 44f
                setStroke(2, 0xFF7C5CFF.toInt())
            }
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 90
        }
        wm.addView(tv, lp)
        view = tv
    }

    private suspend fun loop() {
        val cpuSampler = CpuSampler()
        val hist = ArrayDeque<Int>()
        var pkg: String? = null
        var lastPkg = ""
        var tick = 0
        while (currentCoroutineContext().isActive) {
            if (tick % 2 == 0) pkg = FpsProbe.foregroundPackage()
            tick++
            var fps = -1
            val p = pkg
            if (p != null && p != packageName) {
                if (p != lastPkg) {
                    hist.clear()
                    lastPkg = p
                }
                fps = FpsProbe.sampleFps(p) ?: -1
                if (fps >= 0) {
                    hist.addLast(fps)
                    while (hist.size > 60) hist.removeFirst()
                    reading.value = FpsReading(
                        fps = fps, pkg = p,
                        avg = hist.average().toInt(), min = hist.min(), max = hist.max(),
                        history = hist.toList()
                    )
                }
            }
            val cpu = cpuSampler.sample()
            val temp = Sys.batteryTemp(this)
            val fpsTxt = if (fps >= 0) "$fps" else "--"
            val txt = "FPS $fpsTxt  •  CPU ${cpu ?: "--"}%  •  ${temp.toInt()}°C"
            ui.post { view?.text = txt }
            delay(1000)
        }
    }

    companion object {
        val running = MutableStateFlow(false)
        val reading = MutableStateFlow(FpsReading())
    }
}

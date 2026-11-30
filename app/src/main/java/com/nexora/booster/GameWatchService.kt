package com.nexora.booster

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import android.os.IBinder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Pemantau game di latar belakang (tanpa overlay): menerapkan profil per game saat game dibuka,
 * mengembalikannya saat ditutup, dan memberi peringatan suhu. Tetap berjalan walau Shizuku sempat putus.
 */
class GameWatchService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val prefs by lazy { Prefs(this) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        running.value = true
        scope.launch { loop() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        running.value = false
        scope.cancel()
        super.onDestroy()
    }

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("nexora_watch", "Pemantau Game", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel("nexora_alert", "Peringatan Suhu", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n: Notification = Notification.Builder(this, "nexora_watch")
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("NEXORA Pemantau Game")
            .setContentText("Aktif — profil game & peringatan suhu berjalan otomatis")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
    }

    private fun isSystemPkg(p: String) =
        p.contains("launcher", true) || p.contains("systemui") || p.contains("home", true) || p == "android"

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
        var profPkg = ""
        var profile: GameProfile? = null
        var saved: Saved? = null
        var lastAlert = 0L
        val pm = getSystemService(PowerManager::class.java)
        while (currentCoroutineContext().isActive) {
            // Hemat baterai & CPU: layar mati -> tidak perlu memeriksa apa pun.
            if (!pm.isInteractive) {
                delay(10_000)
                continue
            }
            try {
                // Shizuku sempat putus / belum siap -> p == null, layanan tetap hidup dan mencoba lagi.
                val p = if (prefs.profilePkgs().isNotEmpty()) Foreground.pkg() else null
                if (p != null && p != packageName && p != profPkg) {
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
                val temp = Sys.batteryTemp(this).toInt()
                val limit = prefs.tempLimit
                if (limit > 0 && temp >= limit && System.currentTimeMillis() - lastAlert > 180_000) {
                    lastAlert = System.currentTimeMillis()
                    tempAlert(temp)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                // jangan sampai pemantau berhenti hanya karena satu siklus gagal
            }
            delay(3000)
        }
    }

    companion object {
        val running = MutableStateFlow(false)
    }
}

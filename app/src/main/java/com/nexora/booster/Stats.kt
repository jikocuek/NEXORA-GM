package com.nexora.booster

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

object Sys {
    fun batteryTemp(ctx: Context): Float {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
    }
}

/** CPU usage (%) dari /proc/stat lewat shell Shizuku. */
class CpuSampler {
    private var prevTotal = 0L
    private var prevIdle = 0L

    fun sample(): Int? {
        val line = Shell.execBlocking("head -n 1 /proc/stat").out.trim()
        if (line.startsWith("cpu")) {
            val p = line.split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (p.size >= 5) {
                val idle = p[3] + p[4]
                val total = p.take(8).sum()
                val first = prevTotal == 0L
                val dT = total - prevTotal
                val dI = idle - prevIdle
                prevTotal = total
                prevIdle = idle
                if (!first && dT > 0) return (100L * (dT - dI) / dT).toInt().coerceIn(0, 100)
            }
        }
        val out = Shell.execBlocking("dumpsys cpuinfo | grep TOTAL | head -n 1").out
        return Regex("""(\d+(?:\.\d+)?)%\s+TOTAL""").find(out)
            ?.groupValues?.get(1)?.toFloatOrNull()?.toInt()?.coerceIn(0, 100)
    }
}

/** FPS aplikasi di layar via SurfaceFlinger --latency. */
object FpsProbe {
    private var cachedPkg: String? = null
    private var cachedLayer: String? = null

    fun foregroundPackage(): String? {
        val out = Shell.execBlocking(
            "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity' | head -n 2"
        ).out
        return Regex("""u\d+\s+([A-Za-z0-9_.]+)/""").find(out)?.groupValues?.get(1)
    }

    private fun findLayer(pkg: String): String? {
        val lines = Shell.execBlocking("dumpsys SurfaceFlinger --list").out
            .lines().map { it.trim() }.filter { it.contains(pkg) }
        return lines.firstOrNull { it.startsWith("SurfaceView") && it.contains("BLAST") }
            ?: lines.firstOrNull { it.startsWith("SurfaceView") }
            ?: lines.firstOrNull { it.contains("#") && !it.startsWith("Background") && !it.contains("Task=") }
            ?: lines.firstOrNull()
    }

    fun sampleFps(pkg: String): Int? {
        if (cachedPkg != pkg) {
            cachedPkg = pkg
            cachedLayer = null
        }
        val layer = cachedLayer ?: findLayer(pkg)?.also { cachedLayer = it } ?: return null
        val safe = layer.replace("'", "'\\''")
        val out = Shell.execBlocking("dumpsys SurfaceFlinger --latency '$safe'").out
        val ts = out.lines().drop(1).mapNotNull { l ->
            val p = l.trim().split(Regex("\\s+"))
            if (p.size >= 3) p[1].toLongOrNull() else null
        }.filter { it > 0L && it != Long.MAX_VALUE }
        if (ts.size < 2) {
            cachedLayer = null
            return null
        }
        val newest = ts.max()
        if (System.nanoTime() - newest > 2_000_000_000L) return 0
        return ts.count { it > newest - 1_000_000_000L }.coerceAtMost(240)
    }
}

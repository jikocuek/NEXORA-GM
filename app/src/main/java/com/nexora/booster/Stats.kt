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

/** FPS aplikasi di layar: SurfaceFlinger --latency, cadangan dumpsys gfxinfo framestats. */
object FpsProbe {
    private var cachedPkg: String? = null
    private var layers: List<String> = emptyList()
    private var bestLayer: String? = null
    private var tick = 0
    private val lastNewest = HashMap<String, Long>()

    /** Penjelasan kondisi terakhir (ditampilkan di Monitor agar mudah didiagnosis). */
    @Volatile var status: String = ""

    private val focusRe = Regex("""u\d+\s+([A-Za-z0-9_.]+)/""")

    fun foregroundPackage(): String? {
        val a = Shell.execBlocking(
            "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity|ResumedActivity' | head -n 3"
        ).out
        focusRe.find(a)?.groupValues?.get(1)?.let { return it }
        val w = Shell.execBlocking("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' | head -n 2").out
        return focusRe.find(w)?.groupValues?.get(1)
            ?: Regex("""\s([A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+)/""").find(w)?.groupValues?.get(1)
    }

    private fun candidateLayers(pkg: String): List<String> {
        val lines = Shell.execBlocking("dumpsys SurfaceFlinger --list").out
            .lines().map { it.trim() }
            .filter { it.contains(pkg) && !it.startsWith("Background") && !it.contains("Task=") }
        return (lines.filter { it.startsWith("SurfaceView") && it.contains("BLAST") } +
            lines.filter { it.startsWith("SurfaceView") && !it.contains("BLAST") } +
            lines.filter { !it.startsWith("SurfaceView") }).distinct().take(5)
    }

    private fun fpsFrom(key: String, raw: List<Long>): Int? {
        val ts = raw.filter { it > 0L && it != Long.MAX_VALUE }.distinct().sorted()
        if (ts.size < 2) return null
        val newest = ts.last()
        val prev = lastNewest.put(key, newest)
        if (prev != null && prev == newest) return 0
        val oldest = ts.first()
        val window = newest - 1_000_000_000L
        return if (oldest > window) {
            ((ts.size - 1) * 1_000_000_000.0 / (newest - oldest)).toInt().coerceAtMost(240)
        } else {
            ts.count { it > window }.coerceAtMost(240)
        }
    }

    private fun layerFps(layer: String): Int? {
        val safe = layer.replace("'", "'\\''")
        val out = Shell.execBlocking("dumpsys SurfaceFlinger --latency '$safe'").out
        val ts = out.lines().drop(1).mapNotNull { l ->
            val p = l.trim().split(Regex("\\s+"))
            if (p.size >= 3) p[1].toLongOrNull() else null
        }
        return fpsFrom("sf:$layer", ts)
    }

    private fun gfxFps(pkg: String): Int? {
        val out = Shell.execBlocking("dumpsys gfxinfo $pkg framestats").out
        val marker = "---PROFILEDATA---"
        val start = out.indexOf(marker)
        if (start < 0) return null
        val rows = out.substring(start + marker.length).lines().map { it.trim() }.filter { it.isNotEmpty() }
        val header = rows.firstOrNull()?.split(",") ?: return null
        val col = header.indexOf("FrameCompleted")
        if (col < 0) return null
        val ts = rows.drop(1).takeWhile { it != marker }.mapNotNull { r ->
            val c = r.split(",")
            if (c.size > col && c[0] == "0") c[col].toLongOrNull() else null
        }
        return fpsFrom("gfx:$pkg", ts)
    }

    fun sampleFps(pkg: String): Int? {
        if (cachedPkg != pkg) {
            cachedPkg = pkg
            layers = emptyList()
            bestLayer = null
            tick = 0
        }
        if (layers.isEmpty()) layers = candidateLayers(pkg)
        tick++
        val best = bestLayer
        if (best != null && tick % 6 != 0) {
            layerFps(best)?.let { status = "SurfaceFlinger • ${best.take(40)}"; return it }
            bestLayer = null
            layers = emptyList()
        }
        var top: Pair<String, Int>? = null
        for (l in layers) {
            val f = layerFps(l) ?: continue
            if (top == null || f > top.second) top = l to f
        }
        if (top != null) {
            bestLayer = top.first
            status = "SurfaceFlinger • ${top.first.take(40)}"
            return top.second
        }
        gfxFps(pkg)?.let { status = "gfxinfo • $pkg"; return it }
        status = if (layers.isEmpty()) "Layer game belum ditemukan untuk $pkg" else "Layer ditemukan tapi data frame kosong"
        layers = emptyList()
        return null
    }
}

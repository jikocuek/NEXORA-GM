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

    private fun latencyFps(pkg: String): Int? {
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

    // ---- TimeStats SurfaceFlinger: jalur yang masih bekerja di Android 14+ ----
    private var tsEnabled = false
    private val tsPrev = HashMap<String, Pair<Long, Long>>()

    /** Mengembalikan FPS, -1 = baru sampel pertama (menunggu), null = tidak ada data. */
    private fun timeStatsFps(pkg: String): Int? {
        if (!tsEnabled) {
            Shell.execBlocking("dumpsys SurfaceFlinger --timestats -enable")
            tsEnabled = true
        }
        val out = Shell.execBlocking("dumpsys SurfaceFlinger --timestats -dump").out
        val now = System.nanoTime()
        var name: String? = null
        var owner: String? = null
        val cur = HashMap<String, Long>()
        for (raw in out.lines()) {
            val l = raw.trim()
            when {
                l.startsWith("layerName") -> { name = l.substringAfter("=").trim(); owner = null }
                l.startsWith("packageName") -> owner = l.substringAfter("=").trim()
                l.startsWith("totalFrames") -> {
                    val n = name
                    if (n != null && (n.contains(pkg) || owner == pkg)) {
                        l.substringAfter("=").trim().toLongOrNull()?.let { cur[n] = it }
                    }
                }
            }
        }
        if (cur.isEmpty()) return null
        var best: Int? = null
        for ((k, frames) in cur) {
            val prev = tsPrev.put(k, frames to now)
            if (prev != null) {
                val dt = (now - prev.second) / 1e9
                if (dt > 0.2) {
                    val f = ((frames - prev.first) / dt).toInt().coerceIn(0, 240)
                    if (best == null || f > best) best = f
                }
            }
        }
        return best ?: -1
    }

    private var preferred = -1
    private var methodPkg: String? = null
    private val methodNames = listOf("TimeStats", "SurfaceFlinger latency", "gfxinfo")

    /** Coba beberapa metode berurutan; metode yang berhasil diingat sebagai prioritas. */
    fun sampleFps(pkg: String): Int? {
        if (methodPkg != pkg) {
            methodPkg = pkg
            tsPrev.clear()
            preferred = -1
        }
        val order = (listOf(preferred) + listOf(0, 1, 2)).filter { it >= 0 }.distinct()
        for (m in order) {
            val r = when (m) {
                0 -> timeStatsFps(pkg)
                1 -> latencyFps(pkg)
                else -> gfxFps(pkg)
            }
            if (m == 0 && r == -1) {
                status = "TimeStats: mengukur… (tunggu 1-2 detik)"
                return null
            }
            if (r != null && r >= 0) {
                preferred = m
                status = "${methodNames[m]} • $pkg"
                return r
            }
        }
        status = "Tidak ada data frame untuk $pkg — tekan Diagnosa FPS di Monitor"
        return null
    }

    /** Laporan mentah untuk mencari penyebab FPS tidak terbaca (dijalankan dari tombol Diagnosa FPS). */
    fun diagnose(target: String?): String {
        val sb = StringBuilder()
        fun sec(title: String, cmd: String, lines: Int) {
            val o = Shell.execBlocking(cmd)
            sb.append("== ").append(title).append(" (kode ").append(o.code).append(")\n")
                .append(o.out.lines().take(lines).joinToString("\n").take(900)).append("\n\n")
        }
        sec("Perangkat", "id; getprop ro.build.version.release; getprop ro.build.version.sdk; getprop ro.product.manufacturer", 6)
        sb.append("Foreground: ").append(foregroundPackage() ?: "TIDAK TERBACA").append("\n")
        sb.append("Target game: ").append(target ?: "belum ada").append("\n\n")
        if (target == null) {
            sec("Activity mentah", "dumpsys activity activities | grep -E 'ResumedActivity' | head -n 3", 3)
            return sb.append("Buka game dengan overlay aktif, lalu jalankan diagnosa lagi.").toString()
        }
        sec("Layer SurfaceFlinger", "dumpsys SurfaceFlinger --list | grep -F '$target' | head -n 6", 6)
        val layer = Shell.execBlocking("dumpsys SurfaceFlinger --list | grep -F '$target' | head -n 1").out.trim()
        if (layer.isNotEmpty()) {
            val safe = layer.replace("'", "'\\''")
            sec("--latency", "dumpsys SurfaceFlinger --latency '$safe' | head -n 6", 6)
        }
        Shell.execBlocking("dumpsys SurfaceFlinger --timestats -enable")
        sec("timestats", "dumpsys SurfaceFlinger --timestats -dump | grep -E -A4 'layerName.*$target'", 10)
        sec("gfxinfo", "dumpsys gfxinfo $target | grep -E 'Total frames|Janky' | head -n 3", 3)
        sb.append("Status terakhir: ").append(status)
        return sb.toString()
    }
}

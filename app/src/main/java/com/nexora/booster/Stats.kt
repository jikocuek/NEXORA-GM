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

/** Mendeteksi aplikasi yang sedang di layar (lewat Shizuku). */
object Foreground {
    private val focusRe = Regex("""u\d+\s+([A-Za-z0-9_.]+)/""")

    fun pkg(): String? {
        val a = Shell.execBlocking(
            "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity|ResumedActivity' | head -n 3"
        ).out
        focusRe.find(a)?.groupValues?.get(1)?.let { return it }
        val w = Shell.execBlocking("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' | head -n 2").out
        return focusRe.find(w)?.groupValues?.get(1)
            ?: Regex("""\s([A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+)/""").find(w)?.groupValues?.get(1)
    }
}

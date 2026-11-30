package com.nexora.booster

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.Display
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class CleanResult(val killed: Int, val freedMb: Int)

/** Semua aksi optimasi berjalan lewat shell Shizuku (non-root). */
object Optimizer {

    private fun availMb(ctx: Context): Long {
        val am = ctx.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.availMem / 1048576L
    }

    private fun homePackage(ctx: Context): String? = runCatching {
        ctx.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
        )?.activityInfo?.packageName
    }.getOrNull()

    private fun imePackage(ctx: Context): String? = runCatching {
        Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')
    }.getOrNull()

    private fun smsPackage(ctx: Context): String? = runCatching { Telephony.Sms.getDefaultSmsPackage(ctx) }.getOrNull()

    private fun dialerPackage(ctx: Context): String? = runCatching {
        ctx.getSystemService(TelecomManager::class.java).defaultDialerPackage
    }.getOrNull()

    fun maxRefresh(ctx: Context): Int = try {
        val dm = ctx.getSystemService(DisplayManager::class.java)
        val d = dm.getDisplay(Display.DEFAULT_DISPLAY)
        Math.round(d.supportedModes.maxOf { it.refreshRate })
    } catch (t: Throwable) {
        60
    }

    private suspend fun runAll(cmds: List<String>): Pair<Int, Int> = withContext(Dispatchers.IO) {
        var ok = 0
        cmds.forEach { if (Shell.execBlocking(it).ok) ok++ }
        ok to cmds.size
    }

    /** Hentikan aplikasi pihak ketiga di latar belakang (kecuali daftar pengecualian). */
    suspend fun cleanMemory(ctx: Context, whitelist: Set<String>, extraProtect: Set<String> = emptySet()): CleanResult =
        withContext(Dispatchers.IO) {
            val before = availMb(ctx)
            val protect = HashSet<String>().apply {
                addAll(whitelist)
                addAll(extraProtect)
                add(ctx.packageName)
                add("moe.shizuku.privileged.api")
                homePackage(ctx)?.let { add(it) }
                imePackage(ctx)?.let { add(it) }
                smsPackage(ctx)?.let { add(it) }
                dialerPackage(ctx)?.let { add(it) }
                Foreground.pkg()?.let { add(it) }
            }
            val pkgs = Shell.execBlocking("pm list packages -3").out.lines()
                .mapNotNull { l -> l.trim().takeIf { it.startsWith("package:") }?.removePrefix("package:") }
                .filter { it !in protect }
            if (pkgs.isNotEmpty()) {
                Shell.execBlocking(pkgs.joinToString("; ") { "am force-stop $it" })
            }
            Shell.execBlocking("am kill-all")
            delay(700)
            val after = availMb(ctx)
            CleanResult(pkgs.size, (after - before).coerceAtLeast(0L).toInt())
        }

    suspend fun trimCaches() = Shell.exec("pm trim-caches 999G")

    suspend fun setPerformance(ctx: Context, on: Boolean, game: String?): Pair<Int, Int> {
        val cmds = mutableListOf<String>()
        if (on) {
            val hz = maxRefresh(ctx)
            cmds += "settings put global low_power 0"
            cmds += "cmd power set-fixed-performance-mode-enabled true"
            cmds += "cmd power set-adaptive-power-saver-enabled false"
            cmds += "settings put global adaptive_battery_management_enabled 0"
            cmds += "settings put system min_refresh_rate $hz"
            cmds += "settings put system peak_refresh_rate $hz"
            cmds += "settings put global window_animation_scale 0.5"
            cmds += "settings put global transition_animation_scale 0.5"
            cmds += "settings put global animator_duration_scale 0.5"
            if (game != null) {
                cmds += "cmd game mode performance $game"
                cmds += "cmd game set --mode performance --downscale disable --fps disable $game"
            }
        } else {
            cmds += "cmd power set-fixed-performance-mode-enabled false"
            cmds += "cmd power set-adaptive-power-saver-enabled true"
            cmds += "settings put global adaptive_battery_management_enabled 1"
            cmds += "settings delete system min_refresh_rate"
            cmds += "settings delete system peak_refresh_rate"
            cmds += "settings put global window_animation_scale 1.0"
            cmds += "settings put global transition_animation_scale 1.0"
            cmds += "settings put global animator_duration_scale 1.0"
            if (game != null) cmds += "cmd game mode standard $game"
        }
        return runAll(cmds)
    }

    data class PerfCheck(val label: String, val ok: Boolean, val detail: String)

    /** Baca balik kondisi sistem yang sebenarnya, supaya "aktif" berarti benar-benar aktif (bukan klaim). */
    suspend fun verifyPerformance(ctx: Context): List<PerfCheck> = withContext(Dispatchers.IO) {
        fun get(ns: String, key: String) = Shell.execBlocking("settings get $ns $key").out.trim()
        val hz = maxRefresh(ctx)
        val list = mutableListOf<PerfCheck>()
        val minHz = get("system", "min_refresh_rate").toFloatOrNull()?.let { Math.round(it) }
        list += PerfCheck("Refresh rate terkunci", minHz == hz, if (minHz != null) "$minHz Hz (maks layar $hz Hz)" else "tidak terbaca")
        val lp = get("global", "low_power")
        list += PerfCheck("Mode hemat baterai mati", lp == "0" || lp == "null", "nilai sistem: $lp")
        val ab = get("global", "adaptive_battery_management_enabled")
        list += PerfCheck("Baterai adaptif mati", ab == "0", "nilai sistem: $ab")
        val sup = Shell.execBlocking("cmd power get-fixed-performance-mode-supported").out
        val supported = sup.contains("true", true) && !sup.contains("not", true)
        list += PerfCheck(
            "Fixed performance mode", supported,
            if (supported) "didukung & diaktifkan" else "tidak didukung perangkat ini (dilewati sistem)"
        )
        val an = get("global", "animator_duration_scale").toFloatOrNull()
        list += PerfCheck("Animasi sistem dipercepat", an != null && an <= 0.5f, "skala ${an ?: "?"}x")
        list
    }

    // ---- DPI real-time ----
    data class DpiInfo(val physical: Int, val current: Int)

    suspend fun dpiInfo(): DpiInfo? {
        val out = Shell.exec("wm density").out
        val phys = Regex("""Physical density:\s*(\d+)""").find(out)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val ov = Regex("""Override density:\s*(\d+)""").find(out)?.groupValues?.get(1)?.toIntOrNull()
        return DpiInfo(phys, ov ?: phys)
    }

    suspend fun setDpi(dpi: Int): Boolean = Shell.exec("wm density $dpi").ok

    suspend fun resetDpi(): Boolean = Shell.exec("wm density reset").ok

    suspend fun setCooler(on: Boolean): Pair<Int, Int> = runAll(
        if (on) listOf(
            "cmd power set-fixed-performance-mode-enabled false",
            "settings put system min_refresh_rate 60",
            "settings put system peak_refresh_rate 60",
            "settings put global window_animation_scale 0.5",
            "settings put global transition_animation_scale 0.5",
            "settings put global animator_duration_scale 0.5"
        ) else listOf(
            "settings delete system min_refresh_rate",
            "settings delete system peak_refresh_rate",
            "settings put global window_animation_scale 1.0",
            "settings put global transition_animation_scale 1.0",
            "settings put global animator_duration_scale 1.0"
        )
    )

    suspend fun setTouch(on: Boolean): Pair<Int, Int> = runAll(
        if (on) listOf(
            "settings put secure long_press_timeout 250",
            "settings put secure multi_press_timeout 250"
        ) else listOf(
            "settings put secure long_press_timeout 400",
            "settings put secure multi_press_timeout 300"
        )
    )

    suspend fun setDnd(on: Boolean): Pair<Int, Int> =
        runAll(listOf(if (on) "cmd notification set_dnd priority" else "cmd notification set_dnd off"))

    suspend fun resetAll(ctx: Context): Pair<Int, Int> {
        val a = setPerformance(ctx, false, null)
        val b = setTouch(false)
        val c = setDnd(false)
        return (a.first + b.first + c.first) to (a.second + b.second + c.second)
    }

    /** Berikan izin aplikasi ini sendiri lewat Shizuku. */
    suspend fun grantSelf(ctx: Context) {
        val p = ctx.packageName
        runAll(
            listOf(
                "pm grant $p android.permission.POST_NOTIFICATIONS",
                "appops set $p RUN_IN_BACKGROUND allow",
                "appops set $p RUN_ANY_IN_BACKGROUND allow",
                "cmd deviceidle whitelist +$p"
            )
        )
    }

    suspend fun setResolution(scale: Int): Boolean {
        if (scale >= 100) return resetResolution()
        val size = Shell.exec("wm size").out
        val m = Regex("""Physical size:\s*(\d+)x(\d+)""").find(size) ?: return false
        val w = m.groupValues[1].toInt()
        val h = m.groupValues[2].toInt()
        val d = Regex("""Physical density:\s*(\d+)""").find(Shell.exec("wm density").out)
            ?.groupValues?.get(1)?.toInt() ?: return false
        val nw = (w * scale / 100 / 2) * 2
        val nh = (h * scale / 100 / 2) * 2
        val a = Shell.exec("wm size ${nw}x$nh")
        val b = Shell.exec("wm density ${d * scale / 100}")
        return a.ok && b.ok
    }

    suspend fun resetResolution(): Boolean = Shell.exec("wm size reset; wm density reset").ok
}

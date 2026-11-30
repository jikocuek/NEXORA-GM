package com.nexora.booster

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class GameProfile(val perf: Boolean = true, val touch: Boolean = false, val dnd: Boolean = false, val boost: Boolean = true)

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("nexora", Context.MODE_PRIVATE)

    private fun bool(k: String, d: Boolean) = sp.getBoolean(k, d)
    private fun put(k: String, v: Boolean) = sp.edit().putBoolean(k, v).apply()

    var perfMode: Boolean
        get() = bool("perf", false)
        set(v) = put("perf", v)
    var coolerMode: Boolean
        get() = bool("cooler", false)
        set(v) = put("cooler", v)
    var touchMode: Boolean
        get() = bool("touch", false)
        set(v) = put("touch", v)
    var dndMode: Boolean
        get() = bool("dnd", false)
        set(v) = put("dnd", v)
    var autoBoost: Boolean
        get() = bool("autoBoost", true)
        set(v) = put("autoBoost", v)
    var autoOverlay: Boolean
        get() = bool("autoOverlay", false)
        set(v) = put("autoOverlay", v)
    var permsGranted: Boolean
        get() = bool("permsGranted", false)
        set(v) = put("permsGranted", v)

    var lastGame: String?
        get() = sp.getString("lastGame", null)
        set(v) = sp.edit().putString("lastGame", v).apply()

    var favorites: Set<String>
        get() = sp.getStringSet("fav", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit().putStringSet("fav", v).apply()

    var whitelist: Set<String>
        get() = sp.getStringSet("wl", DEFAULT_WHITELIST)?.toSet() ?: DEFAULT_WHITELIST
        set(v) = sp.edit().putStringSet("wl", v).apply()

    private fun int(k: String, d: Int) = sp.getInt(k, d)
    private fun putI(k: String, v: Int) = sp.edit().putInt(k, v).apply()

    var overlayOpacity: Int get() = int("ovOp", 85); set(v) = putI("ovOp", v)
    var overlaySize: Int get() = int("ovSize", 1); set(v) = putI("ovSize", v)
    var overlayShow: Boolean get() = bool("ovShow", true); set(v) = put("ovShow", v)
    var overlayLock: Boolean get() = bool("ovLock", false); set(v) = put("ovLock", v)
    var overlayX: Int get() = int("ovX", 24); set(v) = putI("ovX", v)
    var overlayY: Int get() = int("ovY", 90); set(v) = putI("ovY", v)
    var showCpu: Boolean get() = bool("mCpu", true); set(v) = put("mCpu", v)
    var showTemp: Boolean get() = bool("mTemp", true); set(v) = put("mTemp", v)
    var showRam: Boolean get() = bool("mRam", false); set(v) = put("mRam", v)
    var showBatt: Boolean get() = bool("mBatt", false); set(v) = put("mBatt", v)
    var showClock: Boolean get() = bool("mClock", false); set(v) = put("mClock", v)
    var tempLimit: Int get() = int("tempLimit", 0); set(v) = putI("tempLimit", v)
    var autoCooler: Boolean get() = bool("autoCooler", false); set(v) = put("autoCooler", v)
    var accent: Int get() = int("accent", 0); set(v) = putI("accent", v)
    var resScale: Int get() = int("resScale", 100); set(v) = putI("resScale", v)

    fun profile(pkg: String): GameProfile? = sp.getString("prof_$pkg", null)?.let {
        val f = it.split(",")
        if (f.size < 4) null else GameProfile(f[0] == "1", f[1] == "1", f[2] == "1", f[3] == "1")
    }

    fun setProfile(pkg: String, g: GameProfile?) {
        val e = sp.edit()
        if (g == null) e.remove("prof_$pkg")
        else e.putString("prof_$pkg", listOf(g.perf, g.touch, g.dnd, g.boost).joinToString(",") { if (it) "1" else "0" })
        e.apply()
    }

    /** Baris sesi: waktu|pkg|avg|min|max|low1|durasiDetik (terbaru di depan). */
    fun sessions(): List<String> = (sp.getString("sessions", "") ?: "").lines().filter { it.isNotBlank() }

    fun addSession(line: String) {
        sp.edit().putString("sessions", (listOf(line) + sessions()).take(20).joinToString("\n")).apply()
    }

    fun exportAll(): String {
        val o = JSONObject()
        for ((k, v) in sp.all) {
            if (k == "permsGranted" || k == "sessions") continue
            val j = JSONObject()
            when (v) {
                is Boolean -> j.put("t", "b").put("v", v)
                is Int -> j.put("t", "i").put("v", v)
                is String -> j.put("t", "s").put("v", v)
                is Set<*> -> j.put("t", "a").put("v", JSONArray(v.map { it.toString() }))
                else -> continue
            }
            o.put(k, j)
        }
        return "NEXORA-BACKUP:" + o.toString()
    }

    fun importAll(text: String): Boolean = try {
        val o = JSONObject(text.trim().removePrefix("NEXORA-BACKUP:"))
        val e = sp.edit()
        for (k in o.keys()) {
            val j = o.getJSONObject(k)
            when (j.getString("t")) {
                "b" -> e.putBoolean(k, j.getBoolean("v"))
                "i" -> e.putInt(k, j.getInt("v"))
                "s" -> e.putString(k, j.getString("v"))
                "a" -> e.putStringSet(k, j.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() })
            }
        }
        e.apply()
        true
    } catch (t: Throwable) {
        false
    }

    companion object {
        val DEFAULT_WHITELIST = setOf(
            "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger",
            "com.facebook.orca", "org.thoughtcrime.securesms", "jp.naver.line.android"
        )
    }
}

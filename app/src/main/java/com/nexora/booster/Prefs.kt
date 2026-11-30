package com.nexora.booster

import android.content.Context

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

    companion object {
        val DEFAULT_WHITELIST = setOf(
            "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger",
            "com.facebook.orca", "org.thoughtcrime.securesms", "jp.naver.line.android"
        )
    }
}

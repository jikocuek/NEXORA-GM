package com.nexora.booster

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

data class ShellResult(val code: Int, val out: String) {
    val ok: Boolean
        get() = code == 0 &&
            !out.contains("Exception", ignoreCase = true) &&
            !out.contains("Unknown command", ignoreCase = true) &&
            !out.contains("Error:", ignoreCase = true)
}

/** Menjalankan perintah shell dengan hak akses Shizuku (non-root). */
object Shell {
    private val newProcessMethod by lazy {
        Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        ).apply { isAccessible = true }
    }

    private fun alive() = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    /**
     * Jalankan perintah. Bila Shizuku sedang terputus sesaat (mis. jaringan berganti WiFi <-> data seluler),
     * coba lagi beberapa kali sebelum menyerah, sehingga aplikasi tidak ikut "putus".
     */
    fun execBlocking(cmd: String): ShellResult {
        var last = ShellResult(-1, "error")
        for (attempt in 0 until 4) {
            try {
                val p = newProcessMethod.invoke(null, arrayOf("sh", "-c", "($cmd) 2>&1"), null, null) as Process
                val out = p.inputStream.bufferedReader().readText()
                return ShellResult(p.waitFor(), out)
            } catch (t: Throwable) {
                last = ShellResult(-1, t.cause?.message ?: t.message ?: "error")
                if (alive() && attempt >= 1) return last
                try { Thread.sleep(500) } catch (e: InterruptedException) { return last }
            }
        }
        return last
    }

    suspend fun exec(cmd: String): ShellResult = withContext(Dispatchers.IO) { execBlocking(cmd) }
}

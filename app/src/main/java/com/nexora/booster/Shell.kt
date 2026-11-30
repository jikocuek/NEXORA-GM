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

    fun execBlocking(cmd: String): ShellResult = try {
        val p = newProcessMethod.invoke(null, arrayOf("sh", "-c", "($cmd) 2>&1"), null, null) as Process
        val out = p.inputStream.bufferedReader().readText()
        ShellResult(p.waitFor(), out)
    } catch (t: Throwable) {
        ShellResult(-1, t.message ?: "error")
    }

    suspend fun exec(cmd: String): ShellResult = withContext(Dispatchers.IO) { execBlocking(cmd) }
}

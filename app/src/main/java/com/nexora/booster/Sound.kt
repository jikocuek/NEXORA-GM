package com.nexora.booster

import android.content.Context
import android.media.MediaPlayer

/** Suara singkat Game Space saat membuka game. */
object GameSound {
    fun play(ctx: Context) {
        runCatching {
            val mp = MediaPlayer.create(ctx.applicationContext, R.raw.game_launch) ?: return
            mp.setOnCompletionListener { it.release() }
            mp.setOnErrorListener { p, _, _ -> p.release(); true }
            mp.start()
        }
    }
}

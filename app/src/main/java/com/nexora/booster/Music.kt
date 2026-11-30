package com.nexora.booster

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Track(val id: String, val title: String, val artist: String, val thumb: String, val duration: Int)

/** Klien backend (folder /backend, memakai paket npm ytmusic-api). */
object MusicApi {
    fun normalize(base: String): String {
        val b = base.trim().removeSuffix("/")
        return if (b.isEmpty() || b.startsWith("http://") || b.startsWith("https://")) b else "https://$b"
    }

    private suspend fun get(base: String, path: String, q: String?): JSONObject = withContext(Dispatchers.IO) {
        val url = URL(normalize(base) + path + (if (q != null) "?q=" + URLEncoder.encode(q, "UTF-8") else ""))
        val c = url.openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 20_000
            c.setRequestProperty("Accept", "application/json")
            val code = c.responseCode
            val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw IOException("Server error $code")
            JSONObject(body)
        } finally {
            c.disconnect()
        }
    }

    private fun tracks(o: JSONObject): List<Track> {
        val a = o.optJSONArray("items") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            a.optJSONObject(i)?.let { j ->
                Track(j.optString("id"), j.optString("title"), j.optString("artist"), j.optString("thumb"), j.optInt("duration"))
            }
        }.filter { it.id.isNotBlank() }
    }

    suspend fun search(base: String, q: String) = tracks(get(base, "/api/search", q))
    suspend fun home(base: String) = tracks(get(base, "/api/home", null))
    suspend fun suggest(base: String, q: String): List<String> {
        val a = get(base, "/api/suggest", q).optJSONArray("items") ?: return emptyList()
        return (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
    }
}

/**
 * Pemutar: YouTube IFrame Player di dalam WebView (audio saja, tampilan disembunyikan).
 * Data lagu (judul, artis, cover, videoId) berasal dari backend ytmusic-api.
 */
object MusicPlayer {
    var queue by mutableStateOf<List<Track>>(emptyList())
    var index by mutableIntStateOf(-1)
    var playing by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var position by mutableFloatStateOf(0f)
    var duration by mutableFloatStateOf(0f)
    var error by mutableStateOf<String?>(null)

    val current: Track? get() = queue.getOrNull(index)

    private var web: WebView? = null
    private var ready = false
    private var pendingId: String? = null
    private val main = Handler(Looper.getMainLooper())
    private var appCtx: Context? = null
    private var errStreak = 0

    private const val HTML = """
<html><head><meta name="viewport" content="width=device-width,initial-scale=1"></head>
<body style="margin:0;background:#000"><div id="p"></div>
<script src="https://www.youtube.com/iframe_api"></script>
<script>
var pl;
function onYouTubeIframeAPIReady(){
  pl = new YT.Player('p',{height:'200',width:'200',
    playerVars:{playsinline:1,controls:0,disablekb:1,fs:0,rel:0,origin:'https://www.youtube.com'},
    events:{
      onReady:function(){NX.onReady()},
      onStateChange:function(e){NX.onState(e.data)},
      onError:function(e){NX.onError(e.data)}
    }});
  setInterval(function(){
    if(pl && pl.getCurrentTime){NX.onTime(pl.getCurrentTime()||0, pl.getDuration()||0)}
  },500);
}
function play(id){pl.loadVideoById(id)}
function toggle(){var s=pl.getPlayerState(); if(s==1||s==3){pl.pauseVideo()} else {pl.playVideo()}}
function seek(s){pl.seekTo(s,true)}
function halt(){pl.stopVideo()}
</script></body></html>
"""

    private class Bridge {
        @JavascriptInterface fun onReady() { MusicPlayer.main.post { MusicPlayer.handleReady() } }
        @JavascriptInterface fun onState(s: Int) { MusicPlayer.main.post { MusicPlayer.handleState(s) } }
        @JavascriptInterface fun onTime(cur: Double, dur: Double) { MusicPlayer.main.post { MusicPlayer.handleTime(cur, dur) } }
        @JavascriptInterface fun onError(code: Int) { MusicPlayer.main.post { MusicPlayer.handleError(code) } }
    }

    private fun handleReady() {
        ready = true
        pendingId?.let { evalJs("play('$it')") }
        pendingId = null
    }

    private fun handleState(s: Int) {
        when (s) {
            1 -> { playing = true; loading = false; error = null; errStreak = 0 }
            2 -> playing = false
            3 -> loading = true
            0 -> { playing = false; appCtx?.let { next(it) } }
        }
    }

    private fun handleTime(cur: Double, dur: Double) {
        position = cur.toFloat()
        if (dur > 0) duration = dur.toFloat()
    }

    private fun handleError(code: Int) {
        // 2/5 = id/format bermasalah, 100 = hilang, 101/150 = pemilik melarang disematkan
        playing = false
        loading = false
        errStreak++
        if (errStreak >= queue.size.coerceAtLeast(1)) {
            error = "Tidak ada lagu yang bisa diputar. Coba lagu lain."
        } else {
            error = "Lagu ini tidak bisa diputar di sini, lewati…"
            appCtx?.let { next(it) }
        }
    }

    fun init(ctx: Context) {
        if (web != null) return
        val app = ctx.applicationContext
        appCtx = app
        web = WebView(app).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            alpha = 0.01f
            setOnTouchListener { _, _ -> true }
            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            addJavascriptInterface(Bridge(), "NX")
            loadDataWithBaseURL("https://www.youtube.com", HTML, "text/html", "utf-8", null)
        }
    }

    /** Tempelkan WebView (kecil & transparan) ke Activity agar tetap "hidup" saat memutar. Panggil SETELAH setContent. */
    fun attach(act: Activity) {
        init(act)
        val w = web ?: return
        (w.parent as? ViewGroup)?.removeView(w)
        val px = (16 * act.resources.displayMetrics.density).toInt()
        act.addContentView(w, FrameLayout.LayoutParams(px, px, Gravity.BOTTOM or Gravity.START))
    }

    private fun evalJs(js: String) {
        main.post { web?.evaluateJavascript(js, null) }
    }

    fun playQueue(ctx: Context, list: List<Track>, start: Int) {
        init(ctx)
        queue = list
        errStreak = 0
        index = start.coerceIn(0, (list.size - 1).coerceAtLeast(0))
        startCurrent(ctx)
    }

    private fun startCurrent(ctx: Context) {
        val t = current ?: return
        val id = t.id.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
        loading = true
        position = 0f
        duration = t.duration.toFloat()
        web?.onResume()
        web?.resumeTimers()
        MusicService.start(ctx)
        if (ready) evalJs("play('$id')") else pendingId = id
    }

    fun toggle(ctx: Context) {
        if (current == null) return
        evalJs("toggle()")
        MusicService.refresh(ctx)
    }

    fun next(ctx: Context) {
        if (queue.isEmpty()) return
        index = (index + 1) % queue.size
        startCurrent(ctx)
    }

    fun prev(ctx: Context) {
        if (queue.isEmpty()) return
        if (position > 4f) { seekTo(0f); return }
        index = if (index <= 0) queue.size - 1 else index - 1
        startCurrent(ctx)
    }

    fun seekTo(fraction: Float) {
        if (duration <= 0f) return
        val s = (fraction.coerceIn(0f, 1f) * duration)
        position = s
        evalJs("seek($s)")
    }

    fun stop() {
        evalJs("halt()")
        playing = false
        loading = false
    }
}

/** Service latar depan agar musik tetap jalan saat game dibuka. */
class MusicService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACT_TOGGLE -> MusicPlayer.toggle(this)
            ACT_NEXT -> MusicPlayer.next(this)
            ACT_STOP -> {
                MusicPlayer.stop()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        startForeground(NID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        return START_STICKY
    }

    private fun action(act: String, label: String): Notification.Action {
        val pi = PendingIntent.getForegroundService(
            this, act.hashCode(), Intent(this, MusicService::class.java).setAction(act),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Action.Builder(null, label, pi).build()
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Musik NEXORA", NotificationManager.IMPORTANCE_LOW))
        val t = MusicPlayer.current
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CH)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(t?.title ?: "NEXORA Musik")
            .setContentText(t?.artist ?: "")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(action(ACT_TOGGLE, "Putar/Jeda"))
            .addAction(action(ACT_NEXT, "Berikutnya"))
            .addAction(action(ACT_STOP, "Stop"))
            .build()
    }

    companion object {
        private const val CH = "nexora_music"
        private const val NID = 7302
        private const val ACT_TOGGLE = "nexora.music.TOGGLE"
        private const val ACT_NEXT = "nexora.music.NEXT"
        private const val ACT_STOP = "nexora.music.STOP"
        private const val ACT_REFRESH = "nexora.music.REFRESH"

        fun start(ctx: Context) = refresh(ctx)

        fun refresh(ctx: Context) {
            runCatching {
                ctx.startForegroundService(Intent(ctx, MusicService::class.java).setAction(ACT_REFRESH))
            }
        }
    }
}

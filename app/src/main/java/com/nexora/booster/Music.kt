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
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.PowerManager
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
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

    // ── Metode scrape: langsung ke InnerTube YouTube Music (sama seperti ytmusic-api), tanpa server ──
    private fun ytCtx() = JSONObject().put(
        "client", JSONObject().put("clientName", "WEB_REMIX").put("clientVersion", "1.20250310.01.00").put("hl", "en").put("gl", "ID")
    )

    private suspend fun ytPost(path: String, body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val c = URL("https://music.youtube.com/youtubei/v1/$path?prettyPrint=false").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.doOutput = true
            c.connectTimeout = 10_000
            c.readTimeout = 20_000
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Origin", "https://music.youtube.com")
            c.setRequestProperty("Referer", "https://music.youtube.com/")
            c.setRequestProperty("Accept-Language", "id-ID,id;q=0.9,en;q=0.8")
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36")
            c.outputStream.use { it.write(body.put("context", ytCtx()).toString().toByteArray()) }
            val code = c.responseCode
            val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw IOException("YT Music error $code")
            JSONObject(txt)
        } finally {
            c.disconnect()
        }
    }

    private fun collect(o: Any?, key: String, out: MutableList<JSONObject>) {
        when (o) {
            is JSONObject -> {
                val ks = o.keys()
                while (ks.hasNext()) {
                    val k = ks.next()
                    val v = o.opt(k)
                    if (k == key && v is JSONObject) out.add(v) else collect(v, key, out)
                }
            }
            is JSONArray -> for (i in 0 until o.length()) collect(o.opt(i), key, out)
        }
    }

    private fun seconds(s: String): Int {
        val p = s.split(":").mapNotNull { it.toIntOrNull() }
        return when (p.size) { 2 -> p[0] * 60 + p[1]; 3 -> p[0] * 3600 + p[1] * 60 + p[2]; else -> 0 }
    }

    private fun parseItem(r: JSONObject): Track? {
        val id = r.optJSONObject("playlistItemData")?.optString("videoId").orEmpty()
        if (id.isBlank()) return null // artis/album/playlist tidak punya videoId
        val cols = r.optJSONArray("flexColumns") ?: return null
        fun runs(i: Int): List<String> {
            val a = cols.optJSONObject(i)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")?.optJSONArray("runs") ?: return emptyList()
            return (0 until a.length()).map { a.optJSONObject(it)?.optString("text").orEmpty() }
        }
        val title = runs(0).joinToString("")
        if (title.isBlank()) return null
        val parts = runs(1).map { it.trim() }.filter { it.isNotEmpty() && it != "•" }
        val artist = parts.firstOrNull { it != "Song" && it != "Video" && it != "Lagu" }.orEmpty()
        val dur = parts.lastOrNull()?.let { seconds(it) } ?: 0
        val th = r.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        var url = th?.optJSONObject(th.length() - 1)?.optString("url").orEmpty()
        if (url.contains("=w")) url = url.replace(Regex("=w\\d+-h\\d+.*$"), "=w256-h256-l90-rj")
        return Track(id, title, artist, url, dur)
    }

    private suspend fun scrapeSearch(q: String): List<Track> {
        val res = ytPost("search", JSONObject().put("query", q))
        val items = mutableListOf<JSONObject>()
        collect(res, "musicResponsiveListItemRenderer", items)
        return items.mapNotNull { parseItem(it) }.distinctBy { it.id }.take(30)
    }

    private suspend fun scrapeSuggest(q: String): List<String> {
        val res = ytPost("music/get_search_suggestions", JSONObject().put("input", q))
        val items = mutableListOf<JSONObject>()
        collect(res, "searchSuggestionRenderer", items)
        return items.mapNotNull {
            it.optJSONObject("navigationEndpoint")?.optJSONObject("searchEndpoint")?.optString("query")?.takeIf { s -> s.isNotBlank() }
        }.distinct().take(8)
    }

    const val VR_UA = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

    private fun pickAudio(a: JSONArray?): String? {
        if (a == null) return null
        var best: JSONObject? = null
        for (i in 0 until a.length()) {
            val f = a.optJSONObject(i) ?: continue
            if (f.optString("url").isBlank() || !f.optString("mimeType").startsWith("audio/mp4")) continue
            if (best == null || f.optInt("bitrate") > best.optInt("bitrate")) best = f
        }
        return best?.optString("url")
    }

    private fun pickMuxed(a: JSONArray?): String? {
        if (a == null) return null
        for (i in 0 until a.length()) {
            val u = a.optJSONObject(i)?.optString("url").orEmpty()
            if (u.isNotBlank()) return u
        }
        return null
    }

    /** Ambil URL audio langsung (scrape InnerTube). Null bila gagal -> pemutar jatuh ke IFrame. */
    suspend fun streamUrl(videoId: String): String? = withContext(Dispatchers.IO) {
        val client = JSONObject().put("clientName", "ANDROID_VR").put("clientVersion", "1.60.19")
            .put("deviceMake", "Oculus").put("deviceModel", "Quest 3").put("androidSdkVersion", 32)
            .put("osName", "Android").put("osVersion", "12L").put("hl", "en").put("gl", "ID")
        val body = JSONObject().put("videoId", videoId).put("contentCheckOk", true).put("racyCheckOk", true)
            .put("context", JSONObject().put("client", client))
        val c = URL("https://www.youtube.com/youtubei/v1/player?prettyPrint=false").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.doOutput = true
            c.connectTimeout = 10_000
            c.readTimeout = 20_000
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("User-Agent", VR_UA)
            c.setRequestProperty("X-YouTube-Client-Name", "28")
            c.setRequestProperty("X-YouTube-Client-Version", "1.60.19")
            c.setRequestProperty("Origin", "https://www.youtube.com")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            if (c.responseCode !in 200..299) return@withContext null
            val sd = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optJSONObject("streamingData")
                ?: return@withContext null
            pickAudio(sd.optJSONArray("adaptiveFormats")) ?: pickMuxed(sd.optJSONArray("formats"))
        } finally {
            c.disconnect()
        }
    }

    /** base kosong = scrape langsung; base diisi = pakai backend /backend (opsional). */
    suspend fun search(base: String, q: String): List<Track> =
        if (base.isBlank()) scrapeSearch(q) else tracks(get(base, "/api/search", q))

    suspend fun home(base: String): List<Track> =
        if (base.isBlank()) scrapeSearch("lagu populer indonesia") else tracks(get(base, "/api/home", null))

    suspend fun suggest(base: String, q: String): List<String> {
        if (base.isBlank()) return scrapeSuggest(q)
        val a = get(base, "/api/suggest", q).optJSONArray("items") ?: return emptyList()
        return (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
    }
}

/**
 * Pemutar: utama = URL audio langsung hasil scrape (MediaPlayer, stabil & tahan latar belakang).
 * Cadangan = YouTube IFrame Player di WebView tersembunyi bila URL langsung gagal.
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
    private var mp: MediaPlayer? = null
    private var useWeb = false
    private var token = 0
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val ticker = object : Runnable {
        override fun run() {
            val p = mp
            if (!useWeb && p != null) {
                try {
                    if (p.isPlaying) {
                        position = p.currentPosition / 1000f
                        if (p.duration > 0) duration = p.duration / 1000f
                    }
                } catch (_: Exception) {
                }
            }
            main.postDelayed(this, 500)
        }
    }

    private const val HTML = """
<html><head><meta name="viewport" content="width=device-width,initial-scale=1"></head>
<body style="margin:0;background:#000"><div id="p"></div>
<script src="https://www.youtube.com/iframe_api"></script>
<script>
var pl;
function onYouTubeIframeAPIReady(){
  pl = new YT.Player('p',{height:'200',width:'200',host:'https://www.youtube-nocookie.com',
    playerVars:{playsinline:1,controls:0,disablekb:1,fs:0,rel:0,origin:'https://nexora.app'},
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
        @JavascriptInterface fun onError(code: Int) { MusicPlayer.main.post { MusicPlayer.handleError() } }
    }

    private fun handleReady() {
        ready = true
        if (useWeb) pendingId?.let { evalJs("play('$it')") }
        pendingId = null
    }

    private fun handleState(s: Int) {
        if (!useWeb) return
        when (s) {
            1 -> { playing = true; loading = false; error = null; errStreak = 0 }
            2 -> playing = false
            3 -> loading = true
            0 -> { playing = false; appCtx?.let { next(it) } }
        }
    }

    private fun handleTime(cur: Double, dur: Double) {
        if (!useWeb) return
        position = cur.toFloat()
        if (dur > 0) duration = dur.toFloat()
    }

    private fun handleError() {
        if (useWeb) fail()
    }

    private fun fail() {
        playing = false
        loading = false
        errStreak++
        if (errStreak >= queue.size.coerceAtLeast(1)) {
            error = "Lagu tidak bisa diputar. Cek internet atau coba lagu lain."
        } else {
            error = "Lagu ini tidak bisa diputar, lewati…"
            appCtx?.let { next(it) }
        }
    }

    fun init(ctx: Context) {
        if (web != null) return
        val app = ctx.applicationContext
        appCtx = app
        main.post(ticker)
        web = WebView(app).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            alpha = 0.01f
            setOnTouchListener { _, _ -> true }
            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            addJavascriptInterface(Bridge(), "NX")
            loadDataWithBaseURL("https://nexora.app", HTML, "text/html", "utf-8", null)
        }
    }

    /** Tempelkan WebView (kecil & transparan) ke Activity. Panggil SETELAH setContent. */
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

    private fun releaseMp() {
        mp?.let { try { it.setOnPreparedListener(null); it.setOnCompletionListener(null); it.setOnErrorListener(null); it.release() } catch (_: Exception) { } }
        mp = null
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
        val my = ++token
        releaseMp()
        useWeb = false
        if (ready) evalJs("halt()")
        loading = true
        playing = false
        error = null
        position = 0f
        duration = t.duration.toFloat()
        MusicService.start(ctx)
        scope.launch {
            val url = try {
                MusicApi.streamUrl(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (my != token) return@launch
            if (url == null || !playDirect(ctx, url, my)) playWeb(id)
        }
    }

    private fun playDirect(ctx: Context, url: String, my: Int): Boolean = try {
        val p = MediaPlayer()
        mp = p
        p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        p.setWakeMode(ctx.applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
        p.setDataSource(ctx.applicationContext, Uri.parse(url), mapOf("User-Agent" to MusicApi.VR_UA))
        p.setOnPreparedListener {
            if (my == token) {
                it.start()
                playing = true
                loading = false
                error = null
                errStreak = 0
                if (it.duration > 0) duration = it.duration / 1000f
            }
        }
        p.setOnCompletionListener {
            if (my == token) {
                playing = false
                appCtx?.let { c -> next(c) }
            }
        }
        p.setOnErrorListener { _, _, _ ->
            if (my == token) {
                releaseMp()
                current?.let { t -> playWeb(t.id.filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '-' }) }
            }
            true
        }
        p.prepareAsync()
        true
    } catch (e: Exception) {
        releaseMp()
        false
    }

    private fun playWeb(id: String) {
        useWeb = true
        web?.onResume()
        web?.resumeTimers()
        if (ready) evalJs("play('$id')") else pendingId = id
    }

    fun toggle(ctx: Context) {
        if (current == null) return
        if (useWeb) {
            evalJs("toggle()")
        } else {
            try {
                mp?.let { if (it.isPlaying) { it.pause(); playing = false } else { it.start(); playing = true } }
            } catch (_: Exception) {
            }
        }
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
        val s = fraction.coerceIn(0f, 1f) * duration
        position = s
        if (useWeb) evalJs("seek($s)") else try { mp?.seekTo((s * 1000).toInt()) } catch (_: Exception) { }
    }

    fun stop() {
        token++
        releaseMp()
        if (ready) evalJs("halt()")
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

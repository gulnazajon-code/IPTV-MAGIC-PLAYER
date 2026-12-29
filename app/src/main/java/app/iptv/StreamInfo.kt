@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package app.iptv

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.common.C
import androidx.media3.common.Timeline
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener

/**
 * Stream info panel: shows, for the channel that is playing, the video size / codec / bitrate,
 * the audio format (codec, channels, sample rate, bitrate), the measured network speed and
 * the device (maker, model, Android version).
 *
 * Modes (Settings > Playback > Stream Info, or the "Stream Info" remote button):
 *   0 = Off (only the remote button shows it for a few seconds)
 *   1 = Auto (shows for a few seconds after a channel starts)  <- default
 *   2 = Always
 */
class StreamInfo(private val a: MainActivity) {
    val view: TextView = TextView(a).apply {
        setTextColor(-1)
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, a.px(22f))
        typeface = Typeface.DEFAULT
        setLineSpacing(0f, 1.15f)
        val p = a.px(16f).toInt()
        setPadding(p, p, p, p)
        background = GradientDrawable().apply { setColor(0xB3000000.toInt()); cornerRadius = a.px(14f) }
        visibility = View.GONE
    }

    /** layout for the root FrameLayout: top-left corner */
    fun layoutParams(): FrameLayout.LayoutParams =
        FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START)
            .apply { topMargin = a.px(36f).toInt(); leftMargin = a.px(36f).toInt() }

    var mode = 1
    @Volatile private var measuredBps = 0L
    private var shownUntil = 0L

    // ---- real stream bitrate: bytes downloaded / seconds of media loaded (most TS streams do not declare one)
    private val bytes = java.util.concurrent.atomic.AtomicLong()
    private val samples = ArrayDeque<LongArray>()   // [bytes, loaded position ms]
    private var liveBps = 0L

    val transfer = object : TransferListener {
        override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {}
        override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {}
        override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) {
            if (isNetwork) bytes.addAndGet(bytesTransferred.toLong())
        }
        override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {}
    }

    private val sampleRun: Runnable = object : Runnable {
        override fun run() {
            sample()
            view.postDelayed(this, 1000L)
        }
    }

    private fun sample() {
        val p = a.player
        if (p.playbackState != Player.STATE_READY && p.playbackState != Player.STATE_BUFFERING) return
        val t = p.currentTimeline
        val offset = if (t.isEmpty) 0L else t.getWindow(p.currentMediaItemIndex, Timeline.Window()).positionInFirstPeriodMs
        val pos = offset + p.bufferedPosition
        val last = samples.lastOrNull()
        if (last != null && pos < last[1]) samples.clear()
        samples.addLast(longArrayOf(bytes.get(), pos))
        while (samples.size > 30) samples.removeFirst()
        val first = samples.first()
        val ms = pos - first[1]
        if (ms >= 3000L) liveBps = (samples.last()[0] - first[0]) * 8000L / ms
    }

    private fun resetBitrate() { samples.clear(); liveBps = 0L }

    /** "1920x1080 H.265 (HEVC) / AC-3" for the error log */
    fun formats(): String {
        val v = a.player.videoFormat
        val au = a.player.audioFormat
        val video = if (v == null) "video ?" else "${v.width}x${v.height} ${videoName(v) ?: "?"}"
        return video + " / " + (if (au == null) "audio ?" else audioName(au))
    }

    /** names a track type that the stream has but this device cannot decode */
    private fun unsupported(tracks: androidx.media3.common.Tracks, type: Int): String? {
        val groups = tracks.groups.filter { it.type == type }
        if (groups.isEmpty() || groups.any { it.isSupported }) return null
        val f = groups[0].getTrackFormat(0)
        return if (type == C.TRACK_TYPE_AUDIO) audioName(f) else videoName(f) ?: "?"
    }

    private val hideRun = Runnable { if (mode != 2) view.visibility = View.GONE }
    private val tickRun: Runnable = object : Runnable {
        override fun run() {
            if (view.visibility == View.VISIBLE) {
                refresh()
                view.postDelayed(this, 1000L)
            }
        }
    }

    fun load() { mode = a.prefs.getInt("sinfo", 1).coerceIn(0, 2) }

    fun modeName(): String = when (mode) { 0 -> "Off"; 2 -> "Always"; else -> "Auto" }

    /** Settings row: LEFT / RIGHT / OK cycles Off > Auto > Always */
    fun cycle(d: Int) {
        mode = (mode + (if (d < 0) -1 else 1) + 3) % 3
        a.prefs.edit().putInt("sinfo", mode).apply()
        if (mode == 2) show(0) else if (mode == 0) hide()
    }

    /** the remote button: show for 10 s, or hide it if it is on screen */
    fun toggleNow() {
        if (view.visibility == View.VISIBLE && mode != 2) hide() else show(10_000L)
    }

    /** called when a channel starts to play */
    fun onChannelStart() {
        view.text = ""
        resetBitrate()
        view.removeCallbacks(sampleRun); view.postDelayed(sampleRun, 1000L)
        if (mode == 1) show(9_000L) else if (mode == 2) show(0)
    }

    /** ms = 0 -> stays until hidden (Always mode) */
    fun show(ms: Long) {
        view.removeCallbacks(hideRun)
        refresh()
        view.visibility = View.VISIBLE
        view.bringToFront()
        view.removeCallbacks(tickRun); view.postDelayed(tickRun, 1000L)
        if (ms > 0L && mode != 2) view.postDelayed(hideRun, ms)
    }

    fun hide() {
        view.removeCallbacks(hideRun); view.removeCallbacks(tickRun)
        view.visibility = View.GONE
    }

    /** hooks the player's events: called for every new player (makePlayer) */
    fun attach(p: ExoPlayer) {
        p.addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                unsupported(tracks, C.TRACK_TYPE_AUDIO)?.let { a.flash(L("No decoder for audio", "Нет декодера звука", "Декодери садо нест") + ": " + it, 6000) }
                unsupported(tracks, C.TRACK_TYPE_VIDEO)?.let { a.flash(L("This TV cannot decode video", "Телевизор не декодирует видео", "Телевизор видеоро намекушояд") + ": " + it, 6000) }
                if (view.visibility == View.VISIBLE) refresh()
            }
            override fun onRenderedFirstFrame() { if (view.visibility == View.VISIBLE) refresh() }
        })
        p.addAnalyticsListener(object : AnalyticsListener {
            override fun onBandwidthEstimate(eventTime: AnalyticsListener.EventTime, totalLoadTimeMs: Int, totalBytesLoaded: Long, bitrateEstimate: Long) {
                measuredBps = bitrateEstimate
            }
        })
    }

    fun refresh() {
        try { view.text = build() } catch (ignored: Exception) { }
    }

    // ---------------------------------------------------------------- text

    private fun build(): String {
        val p = a.player
        val sb = StringBuilder()
        val c = a.cur
        if (c != null) sb.append(c.num).append(": ").append(c.name).append('\n')

        val v: Format? = p.videoFormat
        val au: Format? = p.audioFormat

        // video
        sb.append(L("Video", "Видео", "Видео")).append(": ")
        if (v == null) sb.append(if (p.playbackState == Player.STATE_READY) "—" else L("loading…", "загрузка…", "боргирӣ…"))
        else {
            val parts = ArrayList<String>()
            if (v.width > 0 && v.height > 0) parts.add("${v.width}×${v.height}")
            videoName(v)?.let { parts.add(it) }
            if (v.frameRate > 0f) parts.add(fmtFps(v.frameRate))
            bitrateOf(v)?.let { parts.add(it) }
            sb.append(if (parts.isEmpty()) "—" else parts.joinToString(" · "))
        }
        sb.append('\n')

        // audio
        sb.append(L("Audio", "Звук", "Садо")).append(": ")
        if (au == null) sb.append(if (p.playbackState == Player.STATE_READY) "—" else L("loading…", "загрузка…", "боргирӣ…"))
        else {
            val parts = ArrayList<String>()
            parts.add(audioName(au))
            channelName(au.channelCount)?.let { parts.add(it) }
            if (au.sampleRate > 0) parts.add(fmtHz(au.sampleRate))
            bitrateOf(au)?.let { parts.add(it) }
            au.language?.takeIf { it.isNotBlank() && it != "und" }?.let { parts.add(it) }
            sb.append(parts.joinToString(" · "))
        }
        sb.append('\n')

        // measured total bitrate (video + audio)
        sb.append(L("Bitrate", "Битрейт", "Битрейт")).append(": ")
        sb.append(if (liveBps > 0L) "${liveBps / 1000} kbps" else "…")
        sb.append('\n')

        // network
        sb.append(L("Network", "Сеть", "Шабака")).append(": ").append(netName())
        if (measuredBps > 0L) sb.append(" · ").append(fmtBps(measuredBps))
        sb.append('\n')

        // device
        sb.append(L("Device", "Устройство", "Тачхизот")).append(": ").append(deviceName())
        sb.append('\n')
        sb.append("Android ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")")
        return sb.toString()
    }

    private fun L(en: String, ru: String, tg: String): String = when (a.appLang()) { "ru" -> ru; "tg" -> tg; else -> en }

    private fun bitrateOf(f: Format): String? {
        val br = if (f.averageBitrate > 0) f.averageBitrate else f.bitrate
        return if (br > 0) fmtBps(br.toLong()) else null
    }

    private fun netName(): String {
        return try {
            val cm = a.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            if (Build.VERSION.SDK_INT >= 23) {
                val n = cm.activeNetwork ?: return L("No internet", "Нет интернета", "Интернет нест")
                val cap = cm.getNetworkCapabilities(n) ?: return L("No internet", "Нет интернета", "Интернет нест")
                when {
                    cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                    cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                    cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> L("Mobile", "Мобильная", "Мобилӣ")
                    else -> L("Connected", "Подключено", "Пайваст")
                }
            } else {
                @Suppress("DEPRECATION")
                val ni = cm.activeNetworkInfo
                @Suppress("DEPRECATION")
                if (ni != null && ni.isConnected) (ni.typeName ?: "OK") else L("No internet", "Нет интернета", "Интернет нест")
            }
        } catch (ignored: Exception) { "?" }
    }

    companion object {
        /** "Samsung SM-G991B" - the maker is not repeated when the model already starts with it */
        fun deviceName(): String {
            val man = (Build.MANUFACTURER ?: "").trim()
            val mod = (Build.MODEL ?: "").trim()
            val m = man.replaceFirstChar { it.uppercase() }
            return when {
                mod.isEmpty() -> m.ifEmpty { "?" }
                man.isEmpty() || mod.startsWith(man, ignoreCase = true) -> mod
                else -> "$m $mod"
            }
        }

        fun fmtBps(bps: Long): String =
            if (bps >= 1_000_000L) String.format(java.util.Locale.US, "%.2f Mbps", bps / 1_000_000.0)
            else String.format(java.util.Locale.US, "%d kbps", Math.round(bps / 1000.0))

        fun fmtHz(hz: Int): String =
            if (hz % 1000 == 0) "${hz / 1000} kHz" else String.format(java.util.Locale.US, "%.1f kHz", hz / 1000.0)

        fun fmtFps(f: Float): String =
            if (Math.abs(f - Math.round(f)) < 0.05f) "${Math.round(f)} fps" else String.format(java.util.Locale.US, "%.2f fps", f)

        fun channelName(n: Int): String? = when (n) {
            Format.NO_VALUE, 0 -> null
            1 -> "Mono"
            2 -> "Stereo"
            3 -> "3.0"
            4 -> "4.0"
            6 -> "5.1"
            8 -> "7.1"
            else -> "$n ch"
        }

        fun videoName(f: Format): String? {
            val mime = f.sampleMimeType ?: f.containerMimeType ?: return null
            return when (mime) {
                MimeTypes.VIDEO_H264 -> "H.264"
                MimeTypes.VIDEO_H265 -> "H.265 (HEVC)"
                MimeTypes.VIDEO_MPEG2 -> "MPEG-2"
                MimeTypes.VIDEO_MP4V -> "MPEG-4"
                MimeTypes.VIDEO_VP9 -> "VP9"
                MimeTypes.VIDEO_VP8 -> "VP8"
                MimeTypes.VIDEO_AV1 -> "AV1"
                else -> mime.substringAfter('/').uppercase()
            }
        }

        fun audioName(f: Format): String {
            val mime = f.sampleMimeType ?: f.containerMimeType ?: ""
            val codecs = f.codecs ?: ""
            return when (mime) {
                MimeTypes.AUDIO_AAC -> when {
                    codecs.endsWith(".5") || codecs.endsWith(".29") -> "HE-AAC"
                    codecs.endsWith(".2") -> "AAC-LC"
                    else -> "AAC"
                }
                MimeTypes.AUDIO_AC3 -> "AC-3 (Dolby Digital)"
                MimeTypes.AUDIO_E_AC3 -> "E-AC-3 (Dolby Digital+)"
                MimeTypes.AUDIO_E_AC3_JOC -> "Dolby Atmos (E-AC-3 JOC)"
                MimeTypes.AUDIO_MPEG -> "MP3"
                MimeTypes.AUDIO_MPEG_L2 -> "MP2"
                MimeTypes.AUDIO_DTS -> "DTS"
                MimeTypes.AUDIO_OPUS -> "Opus"
                MimeTypes.AUDIO_VORBIS -> "Vorbis"
                MimeTypes.AUDIO_FLAC -> "FLAC"
                "audio/true-hd" -> "Dolby TrueHD"
                "audio/vnd.dts.hd" -> "DTS-HD"
                "audio/raw" -> "PCM"
                "" -> "?"
                else -> mime.substringAfter('/').uppercase()
            }
        }

        /** extra strings for the three interface languages (the main dictionaries stay untouched) */
        fun tr(lang: String, s: String): String? = when (lang) {
            "ru" -> when (s) {
                "Stream Info" -> "Инфо о потоке"
                "Auto" -> "Авто"; "Always" -> "Всегда"; "Off" -> "Выкл"
                "Shows bitrate, audio format, network speed and the device while watching" -> "Показывает битрейт, формат звука, скорость сети и устройство во время просмотра"
                "Stream Info button" -> "Кнопка Инфо о потоке"
                else -> null
            }
            "tg" -> when (s) {
                "Stream Info" -> "Маълумоти пахш"
                "Auto" -> "Худкор"; "Always" -> "Ҳамеша"; "Off" -> "Хомӯш"
                "Shows bitrate, audio format, network speed and the device while watching" -> "Битрейт, формати садо, суръати шабака ва тачхизотро ҳангоми тамошо нишон медиҳад"
                "Stream Info button" -> "Тугмаи маълумоти пахш"
                else -> null
            }
            else -> null
        }
    }
}

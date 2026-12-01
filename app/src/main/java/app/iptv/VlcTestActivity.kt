package app.iptv

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * Standalone LibVLC test screen.
 *
 * This deliberately runs beside the existing Media3 player so that the same IPTV
 * URL can be compared in both engines before the main app playback pipeline is migrated.
 */
class VlcTestActivity : Activity() {
    private var libVlc: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null
    private lateinit var videoLayout: VLCVideoLayout
    private lateinit var urlInput: EditText
    private lateinit var status: TextView
    private lateinit var playButton: Button
    private var attached = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val black = Color.rgb(8, 10, 15)
        val panel = Color.rgb(24, 29, 40)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(black)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }

        val heading = TextView(this).apply {
            text = "IPTV MAGIC PLAYER · VLC ENGINE TEST"
            setTextColor(Color.WHITE)
            textSize = 18f
            gravity = Gravity.CENTER_VERTICAL
        }
        root.addView(heading, LinearLayout.LayoutParams(-1, dp(44)))

        urlInput = EditText(this).apply {
            setText(intent.getStringExtra(EXTRA_URL).orEmpty())
            hint = "Paste IPTV stream URL (M3U8 / TS / HTTP)"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setPadding(dp(12), 0, dp(12), 0)
            setBackgroundColor(panel)
        }
        root.addView(urlInput, LinearLayout.LayoutParams(-1, dp(48)).apply {
            topMargin = dp(8)
        })

        videoLayout = VLCVideoLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }
        root.addView(videoLayout, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = dp(10)
        })

        status = TextView(this).apply {
            text = "Ready · Paste a stream URL and press PLAY"
            setTextColor(Color.LTGRAY)
            textSize = 13f
            gravity = Gravity.CENTER_VERTICAL
        }
        root.addView(status, LinearLayout.LayoutParams(-1, dp(42)))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        playButton = makeButton("PLAY") { playUrl() }
        controls.addView(playButton, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
            marginEnd = dp(6)
        })
        controls.addView(makeButton("PAUSE") {
            mediaPlayer?.pause()
            updateStatus("Paused")
        }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(6) })
        controls.addView(makeButton("RECONNECT") {
            playUrl()
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(controls, LinearLayout.LayoutParams(-1, dp(52)).apply {
            topMargin = dp(8)
        })

        val bottom = TextView(this).apply {
            text = "LibVLC 3.7.8 · Test only — main player is unchanged"
            setTextColor(0xFF9AA4B2.toInt())
            textSize = 11f
            gravity = Gravity.CENTER
        }
        root.addView(bottom, LinearLayout.LayoutParams(-1, dp(28)))

        setContentView(root)

        try {
            val options = arrayListOf(
                "--network-caching=1500",
                "--live-caching=1500",
                "--file-caching=1500",
                "--clock-jitter=0",
                "--clock-synchro=0"
            )
            libVlc = LibVLC(this, options)
            mediaPlayer = MediaPlayer(libVlc).also { player ->
                player.setEventListener { event ->
                    runOnUiThread {
                        when (event.type) {
                            MediaPlayer.Event.Opening -> updateStatus("Opening stream…")
                            MediaPlayer.Event.Buffering -> updateStatus("Buffering ${event.buffering.toInt()}%")
                            MediaPlayer.Event.Playing -> {
                                playButton.text = "PLAYING"
                                updateStatus("Playing")
                            }
                            MediaPlayer.Event.Paused -> updateStatus("Paused")
                            MediaPlayer.Event.Stopped -> updateStatus("Stopped")
                            MediaPlayer.Event.EndReached -> updateStatus("Stream ended")
                            MediaPlayer.Event.EncounteredError -> updateStatus("Playback error · check URL, access and stream")
                            MediaPlayer.Event.Vout -> updateStatus("Video output connected")
                        }
                    }
                }
                player.attachViews(videoLayout, null, false, false)
                attached = true
            }
        } catch (e: Exception) {
            updateStatus("LibVLC init failed: ${e.message ?: e.javaClass.simpleName}")
        }

        if (urlInput.text.isNotBlank()) {
            urlInput.postDelayed({ playUrl() }, 350)
        }
    }

    private fun playUrl() {
        val url = urlInput.text.toString().trim()
        if (url.isEmpty()) {
            urlInput.error = "Enter a stream URL"
            return
        }
        if (!(url.startsWith("http://", true) || url.startsWith("https://", true) || url.startsWith("rtsp://", true))) {
            urlInput.error = "Use an http, https or rtsp stream URL"
            return
        }
        try {
            val player = mediaPlayer ?: run {
                updateStatus("LibVLC is not initialized")
                return
            }
            player.stop()
            val media = Media(libVlc, Uri.parse(url))
            media.addOption(":network-caching=1500")
            media.addOption(":http-reconnect")
            media.addOption(":http-continuous")
            player.media = media
            media.release()
            player.play()
            playButton.text = "OPENING…"
            updateStatus("Connecting to stream…")
        } catch (e: Exception) {
            updateStatus("Could not start: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            setOnClickListener { action() }
        }

    private fun updateStatus(message: String) {
        if (::status.isInitialized) status.text = message
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    override fun onStop() {
        super.onStop()
        try { mediaPlayer?.pause() } catch (_: Exception) {}
    }

    override fun onDestroy() {
        try {
            mediaPlayer?.stop()
            if (attached) mediaPlayer?.detachViews()
            mediaPlayer?.release()
            mediaPlayer = null
            libVlc?.release()
            libVlc = null
        } catch (_: Exception) {}
        super.onDestroy()
    }

    companion object {
        const val EXTRA_URL = "app.iptv.VLC_TEST_URL"
    }
}

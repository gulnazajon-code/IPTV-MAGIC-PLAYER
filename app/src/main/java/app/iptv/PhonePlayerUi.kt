package app.iptv

import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.Editable
import android.text.TextWatcher
import android.graphics.drawable.GradientDrawable

/**
 * Touch-first phone shell. The existing TV interface and playback engine are left intact;
 * this view is only installed on handset-sized devices.
 */
fun MainActivity.isPhoneFormFactor(): Boolean {
    val c = resources.configuration
    return c.smallestScreenWidthDp < 600 || resources.displayMetrics.widthPixels < resources.displayMetrics.heightPixels
}

class PhonePlayerUi(private val a: MainActivity) {
    private val bg = Color.rgb(6, 13, 24)
    private val panelBg = Color.rgb(15, 29, 46)
    private val accent = Color.rgb(32, 200, 232)
    private lateinit var host: LinearLayout
    private lateinit var playlistSpinner: Spinner
    private lateinit var groupSpinner: Spinner
    private lateinit var search: EditText
    private lateinit var list: ListView
    private lateinit var count: TextView
    private lateinit var channelAdapter: ChannelAdapter
    private var binding = false
    private var filtered = ArrayList<Ch>()

    fun install() {
        // Move the existing Media3 player into a responsive phone layout; playback itself is unchanged.
        a.root.removeView(a.pv)
        host = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(8, 20, 36), bg)
            )
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        }

        val video = FrameLayout(a).apply { setBackgroundColor(Color.BLACK) }
        video.addView(a.pv, FrameLayout.LayoutParams(-1, -1))
        host.addView(video, LinearLayout.LayoutParams(-1, 0, 0.82f))

        val panel = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(4))
            setBackgroundColor(bg)
        }
        host.addView(panel, LinearLayout.LayoutParams(-1, 0, 1.18f))

        val header = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brandBlock = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(a).apply {
            text = "IPTV MAGIC PLAYER"
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.035f
        }
        val brandSub = TextView(a).apply {
            text = "YOUR ENTERTAINMENT HUB"
            setTextColor(Color.rgb(111, 190, 211))
            textSize = 9f
            letterSpacing = 0.16f
        }
        brandBlock.addView(brand)
        brandBlock.addView(brandSub)
        header.addView(brandBlock, LinearLayout.LayoutParams(0, dp(46), 1f))
        val add = actionButton("+ Playlist")
        add.setOnClickListener { showAddPlaylistChooser() }
        header.addView(add)
        val settings = actionButton("⋮")
        settings.setOnClickListener { showPhoneMenu() }
        header.addView(settings, LinearLayout.LayoutParams(dp(48), dp(42)).apply { leftMargin = dp(6) })
        panel.addView(header)

        playlistSpinner = Spinner(a)
        panel.addView(playlistSpinner, LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(4) })
        playlistSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!binding && position in a.sources.indices && position != a.act) a.activate(position, false)
            }
        }

        val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        groupSpinner = Spinner(a)
        row.addView(groupSpinner, LinearLayout.LayoutParams(0, dp(44), 1f))
        groupSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!binding && position in a.groups.indices) {
                    a.selectGroup(position)
                    applyFilter()
                }
            }
        }
        val guide = actionButton("Guide")
        guide.setOnClickListener { showGuide() }
        row.addView(guide, LinearLayout.LayoutParams(dp(68), dp(40)).apply { leftMargin = dp(6) })
        val playPause = actionButton("Ⅱ")
        playPause.setOnClickListener {
            if (a.player.isPlaying) a.player.pause() else a.player.play()
            playPause.text = if (a.player.isPlaying) "Ⅱ" else "▶"
        }
        row.addView(playPause, LinearLayout.LayoutParams(dp(48), dp(40)).apply { leftMargin = dp(6) })
        panel.addView(row)

        search = EditText(a).apply {
            hint = "Search channels…"
            setSingleLine(true)
            textSize = 15f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setPadding(dp(12), 0, dp(12), 0)
            background = rounded(panelBg, dp(10))
        }
        panel.addView(search, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(5) })
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { applyFilter() }
            override fun afterTextChanged(s: Editable?) {}
        })

        count = TextView(a).apply {
            setTextColor(Color.LTGRAY)
            textSize = 12f
            setPadding(dp(3), dp(5), 0, dp(4))
        }
        panel.addView(count)

        list = ListView(a).apply {
            divider = android.graphics.drawable.ColorDrawable(Color.argb(35, 255, 255, 255))
            dividerHeight = dp(1)
            cacheColorHint = Color.TRANSPARENT
            setBackgroundColor(bg)
        }
        channelAdapter = ChannelAdapter()
        list.adapter = channelAdapter
        list.setOnItemClickListener { _, _, position, _ ->
            filtered.getOrNull(position)?.let { a.play(it) }
        }
        list.setOnItemLongClickListener { _, _, position, _ ->
            filtered.getOrNull(position)?.let { channel ->
                a.toggleFav(channel.url)
                if (a.grp == 0) a.selectGroup(0, true)
                refresh()
                Toast.makeText(a, if (channel.url in a.favs) "Added to favorites" else "Removed from favorites", Toast.LENGTH_SHORT).show()
            }
            true
        }
        panel.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))

        // Keep the TV-only canvas hidden on a handset; all channel selection is touch-native here.
        a.ui.visibility = View.GONE
        a.snow.visibility = View.GONE
        a.root.addView(host, 0, FrameLayout.LayoutParams(-1, -1))
        refresh()
    }


    private fun showGuide() {
        val channel = a.cur ?: a.shown.firstOrNull()
        if (channel == null) {
            android.app.AlertDialog.Builder(a).setMessage("No channel selected").setPositiveButton("OK", null).show()
            return
        }
        val programs = a.progsOf(channel)
        val now = System.currentTimeMillis()
        val upcoming = programs.filter { it.stop > now }.take(12)
        val rows = if (upcoming.isEmpty()) listOf("No EPG data for ${channel.name}") else upcoming.map { p ->
            val start = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(p.start))
            val stop = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(p.stop))
            "$start–$stop  ${p.title}"
        }
        android.app.AlertDialog.Builder(a)
            .setTitle("Guide · ${channel.name}")
            .setItems(rows.toTypedArray()) { _, which ->
                val selected = upcoming.getOrNull(which)
                if (selected != null) {
                    val desc = a.descOf(channel, selected)
                    if (desc.isNotBlank()) android.app.AlertDialog.Builder(a)
                        .setTitle(selected.title).setMessage(desc).setPositiveButton("OK", null).show()
                }
            }
            .setPositiveButton("Close", null)
            .show()
    }

    private fun showAddPlaylistChooser() {
        android.app.AlertDialog.Builder(a)
            .setTitle("Add playlist")
            .setItems(arrayOf("M3U / M3U8 URL", "Xtream Codes", "Playlist file")) { _, which ->
                when (which) {
                    0 -> showM3uForm()
                    1 -> showXtreamForm()
                    2 -> a.pickPlaylistFile()
                }
            }.show()
    }

    private fun showPhoneMenu() {
        android.app.AlertDialog.Builder(a)
            .setTitle("IPTV MAGIC PLAYER")
            .setItems(arrayOf("Reload current playlist", "Add playlist", "Choose playlist file")) { _, which ->
                when (which) {
                    0 -> if (a.sources.isNotEmpty()) a.activate(a.act, true)
                    1 -> showAddPlaylistChooser()
                    2 -> a.pickPlaylistFile()
                }
            }.show()
    }

    private fun formField(hintText: String, password: Boolean = false): EditText =
        EditText(a).apply {
            hint = hintText
            setSingleLine(true)
            textSize = 15f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = rounded(panelBg, dp(9))
            if (password) inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

    private fun formContainer(fields: List<EditText>): LinearLayout =
        LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(2))
            fields.forEach { addView(it, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(7) }) }
        }

    private fun showM3uForm() {
        val name = formField("Playlist name")
        val url = formField("M3U / M3U8 URL")
        val epg = formField("EPG URL (optional)")
        android.app.AlertDialog.Builder(a)
            .setTitle("Add M3U playlist")
            .setView(formContainer(listOf(name, url, epg)))
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val m3u = url.text.toString().trim()
                        if (m3u.isEmpty()) { url.error = "Enter playlist URL"; return@setOnClickListener }
                        val sid = a.newId()
                        val nm = name.text.toString().trim().ifEmpty { "Playlist ${a.sources.size + 1}" }
                        a.sources = a.sources + Src(sid, nm, m3u)
                        val guide = epg.text.toString().trim()
                        if (guide.isNotEmpty()) {
                            a.epgs = a.epgs + Epg("o_$sid", "$nm EPG", guide, false, listOf(sid), sid)
                            a.saveEpgs(a.epgs)
                        }
                        a.saveSrcs(a.sources)
                        dialog.dismiss()
                        refresh()
                        a.activate(a.sources.lastIndex, true)
                    }
                }
                dialog.show()
            }
    }

    private fun showXtreamForm() {
        val name = formField("Playlist name")
        val server = formField("Server URL (http://host:port)")
        val user = formField("Username")
        val pass = formField("Password", true)
        android.app.AlertDialog.Builder(a)
            .setTitle("Add Xtream Codes")
            .setView(formContainer(listOf(name, server, user, pass)))
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Connect", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val base = server.text.toString().trim().trimEnd('/')
                            .replace(Regex("/(player_api\\.php|get\\.php|xmltv\\.php)$", RegexOption.IGNORE_CASE), "")
                        val u = user.text.toString().trim()
                        val p = pass.text.toString()
                        if (base.isBlank() || u.isBlank() || p.isBlank()) {
                            server.error = "Enter server, username and password"
                            return@setOnClickListener
                        }
                        val eu = java.net.URLEncoder.encode(u, "UTF-8")
                        val ep = java.net.URLEncoder.encode(p, "UTF-8")
                        val m3u = "$base/get.php?username=$eu&password=$ep&type=m3u_plus&output=ts"
                        val epgUrl = "$base/xmltv.php?username=$eu&password=$ep"
                        val sid = a.newId()
                        val nm = name.text.toString().trim().ifEmpty { "Xtream ${a.sources.size + 1}" }
                        a.sources = a.sources + Src(sid, nm, m3u)
                        a.epgs = a.epgs.filterNot { it.owner == sid } + Epg("o_$sid", "$nm EPG", epgUrl, false, listOf(sid), sid)
                        a.saveEpgs(a.epgs)
                        a.saveSrcs(a.sources)
                        dialog.dismiss()
                        refresh()
                        a.activate(a.sources.lastIndex, true)
                    }
                }
                dialog.show()
            }
    }

    fun refresh() {
        if (!::host.isInitialized) return
        binding = true
        try {
            val sourceNames = if (a.sources.isEmpty()) listOf("No playlist added") else a.sources.map { it.name.ifBlank { it.m3u } }
            playlistSpinner.adapter = ArrayAdapter(a, android.R.layout.simple_spinner_dropdown_item, sourceNames)
            if (a.sources.isNotEmpty()) playlistSpinner.setSelection(a.act.coerceIn(0, a.sources.lastIndex), false)
            groupSpinner.adapter = ArrayAdapter(a, android.R.layout.simple_spinner_dropdown_item, a.groups)
            groupSpinner.setSelection(a.grp.coerceIn(0, a.groups.lastIndex), false)
        } finally { binding = false }
        applyFilter()
    }

    private fun applyFilter() {
        if (!::list.isInitialized) return
        val q = if (::search.isInitialized) search.text.toString().trim().lowercase() else ""
        filtered.clear()
        filtered.addAll(a.shown.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.group.lowercase().contains(q) })
        channelAdapter.notifyDataSetChanged()
        count.text = "${filtered.size} channels"
    }

    private fun actionButton(label: String): Button = Button(a).apply {
        text = label
        isAllCaps = false
        textSize = 13f
        setTextColor(Color.WHITE)
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.rgb(22, 75, 98), Color.rgb(20, 48, 72))
        ).apply { cornerRadius = dp(11).toFloat(); setStroke(dp(1), Color.rgb(48, 145, 171)) }
        minHeight = dp(40)
        minimumHeight = dp(40)
        setPadding(dp(8), 0, dp(8), 0)
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun dp(v: Int): Int = (v * a.resources.displayMetrics.density + 0.5f).toInt()

    private inner class ChannelAdapter : android.widget.BaseAdapter() {
        override fun getCount(): Int = filtered.size
        override fun getItem(position: Int): Ch = filtered[position]
        override fun getItemId(position: Int): Long = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup?): View {
            val tv = (convertView as? TextView) ?: TextView(a).apply {
                setPadding(dp(14), dp(8), dp(10), dp(8))
                gravity = Gravity.CENTER_VERTICAL
                textSize = 15f
                setTextColor(Color.WHITE)
                minHeight = dp(54)
            }
            val ch = getItem(position)
            val playing = a.cur?.url == ch.url
            tv.text = (if (playing) "●  " else "") + ch.name + "\n" + ch.group
            tv.setTextColor(if (playing) accent else Color.WHITE)
            tv.setBackgroundColor(if (playing) Color.argb(38, 32, 200, 232) else Color.TRANSPARENT)
            return tv
        }
    }
}

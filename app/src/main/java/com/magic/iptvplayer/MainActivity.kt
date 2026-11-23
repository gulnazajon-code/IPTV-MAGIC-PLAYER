package com.magic.iptvplayer

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.r92niPhiXyTfhKKzMV5xjM8W1cAd8GN13p
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

private val Bg = Color(0xFF070B18)
private val Panel = Color(0xFF111B32)
private val Panel2 = Color(0xFF172541)
private val Cyan = Color(0xFF00C8F0)
private val Violet = Color(0xFF9860FF)
private val Muted = Color(0xFF9BAAC5)
private const val PREFS = "magic_player_settings"
private const val KEY_SOURCES = "playlist_sources_v2"
private const val KEY_FAVS = "favorite_urls_v2"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(7, 11, 24)
        window.navigationBarColor = android.graphics.Color.rgb(7, 11, 24)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, secondary = Violet, background = Bg, surface = Panel)) {
                MagicPlayerApp()
            }
        }
    }
}

private data class PlaylistSource(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: String, // M3U, XTREAM, FILE
    val url: String = "",
    val username: String = "",
    val password: String = "",
    val epgUrl: String = "",
    val localUri: String = ""
)

private data class Channel(
    val name: String,
    val url: String,
    val group: String = "Other",
    val logo: String = "",
    val tvgId: String = "",
    val sourceId: String = "",
    val kind: String = "LIVE",
    val streamId: String = "",
    val catchup: String = "",
    val catchupSource: String = "",
    val username: String = "",
    val password: String = ""
)

private data class Program(val channelId: String, val title: String, val start: String, val stop: String, val description: String)

@Composable
private fun MagicPlayerApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var sources by remember { mutableStateOf(readSources(prefs)) }
    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var seriesEpisodes by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var favorites by remember { mutableStateOf(prefs.getStringSet(KEY_FAVS, emptySet())?.toSet() ?: emptySet()) }
    var currentSourceId by rememberSaveable { mutableStateOf("") }
    var page by rememberSaveable { mutableStateOf("Home") }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("All") }
    var selected by remember { mutableStateOf<Channel?>(null) }
    var playQueue by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var playerError by remember { mutableStateOf("") }
    var programs by remember { mutableStateOf<List<Program>>(emptyList()) }
    var epgMessage by remember { mutableStateOf("EPG source интихоб нашудааст") }
    var showAdd by remember { mutableStateOf(false) }
    var editingSource by remember { mutableStateOf<PlaylistSource?>(null) }
    var archiveChannel by remember { mutableStateOf<Channel?>(null) }
    var archiveDate by rememberSaveable { mutableStateOf("2026-11-23 20:00") }

    val player = remember { ExoPlayer.Builder(context).build().apply { playWhenReady = false } }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) { playerError = "Playback: ${error.errorCodeName}" }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }

    fun saveSources(list: List<PlaylistSource>) {
        sources = list
        prefs.edit().putString(KEY_SOURCES, JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()).apply()
    }
    fun saveFavorites(set: Set<String>) {
        favorites = set
        prefs.edit().putStringSet(KEY_FAVS, set.toSet()).apply()
    }
    fun play(channel: Channel, queue: List<Channel> = channels) {
        selected = channel
        playQueue = queue
        playerError = ""
        player.stop()
        player.setMediaItem(MediaItem.fromUri(channel.url))
        player.prepare()
        player.playWhenReady = true
        page = "Player"
    }
    fun loadSource(source: PlaylistSource) {
        scope.launch {
            loading = true; message = ""
            try {
                val loaded = withContext(Dispatchers.IO) {
                    when (source.type) {
                        "XTREAM" -> loadXtream(source)
                        "FILE" -> loadM3uFromUri(context, Uri.parse(source.localUri), source.id)
                        else -> loadM3u(source.url, source.id)
                    }
                }
                require(loaded.isNotEmpty()) { "Дар Playlist ягон канал ёфт нашуд." }
                channels = loaded
                currentSourceId = source.id
                group = "All"; search = ""
                message = "${source.name}: ${loaded.size} канал бор шуд."
                page = "Live TV"
            } catch (e: Exception) { message = e.message ?: "Playlist бор нашуд." }
            finally { loading = false }
        }
    }
    fun loadEpg() {
        val src = sources.firstOrNull { it.id == currentSourceId } ?: sources.firstOrNull()
        if (src == null || src.epgUrl.isBlank()) { epgMessage = "Дар танзимоти Playlist XMLTV URL илова кунед."; return }
        scope.launch {
            loading = true
            try {
                programs = withContext(Dispatchers.IO) { loadXmlTv(src.epgUrl) }
                epgMessage = "${programs.size} барнома аз XMLTV бор шуд."
            } catch (e: Exception) { epgMessage = e.message ?: "EPG бор нашуд." }
            finally { loading = false }
        }
    }
    fun playArchive(channel: Channel, dateText: String) {
        val archiveUrl = buildCatchupUrl(channel, dateText)
        if (archiveUrl.isNullOrBlank()) { message = "Ин канал Catch-up надорад ё формати он аз ?ониби провайдер муайян нашудааст."; return }
        play(channel.copy(url = archiveUrl), playQueue)
    }

    LaunchedEffect(sources.size) {
        if (channels.isEmpty() && sources.isNotEmpty()) loadSource(sources.first())
    }

    val filePicker = r92niPhiXyTfhKKzMV5xjM8W1cAd8GN13p(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some document providers do not support persistable permissions.
            }

            val playlistName = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.ifBlank { null }
                ?: "Local playlist"

            val src = PlaylistSource(
                name = playlistName,
                type = "FILE",
                localUri = uri.toString()
            )
            saveSources(sources + src)
            loadSource(src)
        }
    }

    BackHandler(enabled = page == "Player" || showAdd || archiveChannel != null) {
        when { archiveChannel != null -> archiveChannel = null; showAdd -> showAdd = false; else -> { page = "Live TV"; player.pause() } }
    }

    if (page == "Player") {
        PlayerScreen(channel = selected, channels = playQueue, player = player, error = playerError,
            onPlay = { play(it, playQueue) }, onBack = { page = "Live TV"; player.pause() },
            onArchive = { archiveChannel = it })
    } else {
        Row(Modifier.fillMaxSize().background(Bg).padding(18.dp)) {
            Column(Modifier.width(205.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("IPTV", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                Text("MAGIC PREMIUM", color = Cyan, fontSize = 11.sp, letterSpacing = 3.sp)
                Spacer(Modifier.height(12.dp))
                listOf("Home", "Live TV", "Movies", "Series", "Favorites", "EPG", "Playlists", "Settings").forEach { item ->
                    MenuButton(item, page == item) { page = item; search = ""; group = "All" }
                }
                Spacer(Modifier.weight(1f))
                Text("MAGIC PLAYER • PREMIUM", color = Muted, fontSize = 10.sp)
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("MAGIC PLAYER", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("ANDROID TV • IPTV", color = Muted, fontSize = 11.sp)
                }
                Spacer(Modifier.height(14.dp))
                when (page) {
                    "Home" -> HomeScreen(channels.size, sources.size, message, onLive = { page = "Live TV" }, onPlaylist = { page = "Playlists" }, onReload = { sources.firstOrNull { it.id == currentSourceId }?.let(::loadSource) })
                    "Playlists" -> PlaylistManager(sources, loading, message, onAdd = { showAdd = true }, onFile = { filePicker.launch(arrayOf("audio/x-mpegurl", "application/x-mpegURL", "text/plain", "*/*")) }, onLoad = ::loadSource, onDelete = { src -> saveSources(sources.filterNot { it.id == src.id }) }, onEdit = { editingSource = it })
                    "Live TV", "Movies", "Series", "Favorites", "Series Episodes" -> {
                        val list = when (page) {
                            "Movies" -> channels.filter { it.kind == "VOD" }
                            "Series" -> channels.filter { it.kind == "SERIES" }
                            "Favorites" -> channels.filter { favorites.contains(it.url) }
                            "Series Episodes" -> seriesEpisodes
                            else -> channels.filter { it.kind == "LIVE" }
                        }
                        ChannelScreen(page, list, search, { search = it }, group, { group = it }, favorites,
                            onFavorite = { c -> saveFavorites(if (favorites.contains(c.url)) favorites - c.url else favorites + c.url) },
                            onPlay = { c ->
                                if (c.kind == "SERIES") {
                                    val source = sources.firstOrNull { it.id == c.sourceId }
                                    if (source == null) message = "Xtream source ёфт нашуд."
                                    else scope.launch {
                                        loading = true
                                        try {
                                            seriesEpisodes = withContext(Dispatchers.IO) { loadXtreamSeriesEpisodes(source, c.streamId) }
                                            if (seriesEpisodes.isEmpty()) message = "Барои ин сериал episode ёфт нашуд."
                                            else { page = "Series Episodes"; search = ""; group = "All" }
                                        } catch (e: Exception) { message = e.message ?: "Series бор нашуд." }
                                        finally { loading = false }
                                    }
                                } else play(c, list)
                            }, onArchive = { archiveChannel = it })
                    }
                    "EPG" -> EpgScreen(programs, epgMessage, loading, onLoad = ::loadEpg)
                    "Settings" -> SettingsScreen(sources.size, channels.size, favorites.size, currentSourceId, onReload = { sources.firstOrNull { it.id == currentSourceId }?.let(::loadSource) }, loading = loading)
                }
            }
        }
    }

    if (showAdd || editingSource != null) {
        SourceDialog(initial = editingSource, onDismiss = { showAdd = false; editingSource = null },
            onSave = { src ->
                val list = if (editingSource != null) sources.map { if (it.id == src.id) src else it } else sources + src
                saveSources(list); showAdd = false; editingSource = null
                if (src.type != "FILE") loadSource(src)
            })
    }
    if (archiveChannel != null) {
        AlertDialog(onDismissRequest = { archiveChannel = null }, containerColor = Panel,
            title = { Text("Catch-up / Archive", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(archiveChannel?.name ?: "", color = Muted)
                    OutlinedTextField(value = archiveDate, onValueChange = { archiveDate = it }, label = { Text("YYYY-MM-DD HH:mm") }, singleLine = true)
                    Text("Формати архив аз провайдер вобаста аст.", color = Muted, fontSize = 11.sp)
                }
            }, confirmButton = { TextButton(onClick = { archiveChannel?.let { playArchive(it, archiveDate) }; archiveChannel = null }) { Text("PLAY ARCHIVE") } },
            dismissButton = { TextButton(onClick = { archiveChannel = null }) { Text("CANCEL") } })
    }
}

@Composable private fun HomeScreen(count: Int, sourceCount: Int, message: String, onLive: () -> Unit, onPlaylist: () -> Unit, onReload: () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(24.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF123B75), Color(0xFF34205E), Panel))).border(1.dp, Violet, RoundedCornerShape(24.dp)).padding(28.dp), contentAlignment = Alignment.CenterStart) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("WELCOME TO", color = Cyan, letterSpacing = 3.sp)
                Text("MAGIC PLAYER", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Black)
                Text("Live TV • Movies • Series • EPG", color = Color(0xFFD4DDF4), fontSize = 16.sp)
                Text("$count CHANNELS  •  $sourceCount PLAYLISTS", color = Color(0xFFC6A4FF), fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Action("OPEN LIVE TV", onLive); Action("PLAYLIST MANAGER", onPlaylist, true); Action("RELOAD", onReload, true) }
            }
        }
        Text(message.ifBlank { "Пайваст кардани Playlist барои о?оз." }, color = Muted)
    }
}

@Composable private fun PlaylistManager(sources: List<PlaylistSource>, loading: Boolean, message: String, onAdd: () -> Unit, onFile: () -> Unit, onLoad: (PlaylistSource) -> Unit, onDelete: (PlaylistSource) -> Unit, onEdit: (PlaylistSource) -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("PLAYLIST MANAGER", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Action("+ ADD PLAYLIST", onAdd); Action("USB / FILE", onFile, true) }
        }
        if (message.isNotBlank()) Text(message, color = Cyan)
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Cyan)
        if (sources.isEmpty()) Empty("NO PLAYLISTS", "M3U URL, Xtream Codes ё файли M3U илова кунед.")
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sources, key = { it.id }) { src ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Panel).border(1.dp, Color(0xFF293957), RoundedCornerShape(12.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(src.name, color = Color.White, fontWeight = FontWeight.Bold); Text("${src.type} • ${src.url.ifBlank { src.localUri }}", color = Muted, fontSize = 10.sp, maxLines = 1) }
                    Action("OPEN", { onLoad(src) }, enabled = !loading)
                    Spacer(Modifier.width(6.dp)); Action("EDIT", { onEdit(src) }, true)
                    Spacer(Modifier.width(6.dp)); Action("DELETE", { onDelete(src) }, true)
                }
            }
        }
    }
}

@Composable private fun SourceDialog(initial: PlaylistSource?, onDismiss: () -> Unit, onSave: (PlaylistSource) -> Unit) {
    var type by remember { mutableStateOf(initial?.type ?: "M3U") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var url by remember { mutableStateOf(initial?.url ?: "") }
    var user by remember { mutableStateOf(initial?.username ?: "") }
    var pass by remember { mutableStateOf(initial?.password ?: "") }
    var epg by remember { mutableStateOf(initial?.epgUrl ?: "") }
    AlertDialog(onDismissRequest = onDismiss, containerColor = Panel,
        title = { Text(if (initial == null) "ADD PLAYLIST" else "EDIT PLAYLIST", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("M3U", "XTREAM").forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) }) } }
                Field(name, { name = it }, "Playlist name")
                Field(url, { url = it }, if (type == "M3U") "M3U URL" else "Server URL (http://host:port)")
                if (type == "XTREAM") { Field(user, { user = it }, "Username"); Field(pass, { pass = it }, "Password") }
                Field(epg, { epg = it }, "XMLTV EPG URL (optional)")
            }
        },
        confirmButton = { TextButton(onClick = {
            val src = PlaylistSource(id = initial?.id ?: UUID.randomUUID().toString(), name = name.ifBlank { "My Playlist" }, type = type, url = url.trim(), username = user.trim(), password = pass, epgUrl = epg.trim())
            if (src.url.isNotBlank() && (type != "XTREAM" || (user.isNotBlank() && pass.isNotBlank()))) onSave(src)
        }) { Text("SAVE") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL") } })
}

@Composable private fun ChannelScreen(title: String, all: List<Channel>, search: String, onSearch: (String) -> Unit, group: String, onGroup: (String) -> Unit, favorites: Set<String>, onFavorite: (Channel) -> Unit, onPlay: (Channel) -> Unit, onArchive: (Channel) -> Unit) {
    val groups = remember(all) { listOf("All") + all.map { it.group.ifBlank { "Other" } }.distinct().sorted() }
    val filtered = all.filter { (group == "All" || it.group == group) && (search.isBlank() || it.name.contains(search, true) || it.group.contains(search, true)) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("$title • ${all.size}", color = Cyan, fontSize = 21.sp, fontWeight = FontWeight.Bold); Text("${filtered.size} CHANNELS", color = Muted) }
        Spacer(Modifier.height(8.dp))
        Field(search, onSearch, "Search channels")
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { groups.take(8).forEach { FilterChip(selected = group == it, onClick = { onGroup(it) }, label = { Text(it, maxLines = 1) }) } }
        if (filtered.isEmpty()) Empty("NO CHANNEL FOUND", "Playlist ё ?усту??ро сан?ед.")
        else LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
            items(filtered, key = { it.sourceId + it.url }) { c ->
                var focused by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (focused) Panel2 else Panel).border(1.dp, if (focused) Cyan else Color(0xFF293957), RoundedCornerShape(10.dp)).onFocusChanged { focused = it.isFocused }.clickable { onPlay(c) }.focusable().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("?", color = Cyan); Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) { Text(c.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1); Text(c.group, color = Muted, fontSize = 10.sp) }
                    Text(if (favorites.contains(c.url)) "?" else "?", color = Color(0xFFFFD45C), fontSize = 22.sp, modifier = Modifier.clickable { onFavorite(c) }.padding(horizontal = 8.dp))
                    if (c.catchup.isNotBlank() || c.catchupSource.isNotBlank() || c.streamId.isNotBlank()) Text("?", color = Cyan, fontSize = 20.sp, modifier = Modifier.clickable { onArchive(c) }.padding(horizontal = 8.dp))
                }
            }
        }
    }
}

@Composable private fun PlayerScreen(channel: Channel?, channels: List<Channel>, player: ExoPlayer, error: String, onPlay: (Channel) -> Unit, onBack: () -> Unit, onArchive: (Channel) -> Unit) {
    var drawer by remember { mutableStateOf(false) }
    var index by remember(channel?.url, channels) { mutableIntStateOf(channels.indexOfFirst { it.url == channel?.url }.coerceAtLeast(0)) }
    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }
    LaunchedEffect(drawer, index) { if (drawer && channels.isNotEmpty()) listState.animateScrollToItem(index) }
    LaunchedEffect(Unit) { try { focus.requestFocus() } catch (_: Exception) {} }
    BackHandler { if (drawer) drawer = false else onBack() }
    Box(Modifier.fillMaxSize().background(Color.Black).focusRequester(focus).onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown) false else when (e.key) {
            Key.DirectionLeft -> { drawer = true; true }
            Key.DirectionRight -> if (drawer) { drawer = false; true } else false
            Key.Back, Key.Escape -> { if (drawer) drawer = false else onBack(); true }
            Key.DirectionUp -> if (drawer) { index = (index - 1).coerceAtLeast(0); true } else false
            Key.DirectionDown -> if (drawer) { index = (index + 1).coerceAtMost(channels.lastIndex); true } else false
            Key.Enter, Key.DirectionCenter, Key.NumPadEnter -> if (drawer) { channels.getOrNull(index)?.let(onPlay); drawer = false; true } else false
            else -> false
        }
    }.focusable()) {
        AndroidView(factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true; resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT; layoutParams = ViewGroup.LayoutParams(-1, -1) } }, update = { it.player = player; it.useController = true }, modifier = Modifier.fillMaxSize())
        Row(Modifier.align(Alignment.TopStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(.75f), Color.Transparent))).padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column { Text(channel?.name ?: "MAGIC PLAYER", color = Color.White, fontWeight = FontWeight.Bold); Text("< р?йхати канал?о • LEFT барои канал?о", color = Muted, fontSize = 10.sp) }
            Action("BACK", onBack, true)
        }
        if (error.isNotBlank()) Text(error, Modifier.align(Alignment.BottomCenter).background(Color.Black.copy(.75f)).padding(10.dp), color = Color(0xFFFF8585))
        if (drawer) Column(Modifier.fillMaxHeight().width(360.dp).align(Alignment.CenterStart).background(Color(0xF20A1228)).border(1.dp, Cyan).padding(12.dp)) {
            Text("CHANNELS • ${channels.size}", color = Cyan, fontWeight = FontWeight.Black)
            Text("^ v интихоб • OK пахш кунед", color = Muted, fontSize = 10.sp)
            LazyColumn(Modifier.weight(1f), state = listState, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                itemsIndexed(channels) { i, c ->
                    Row(Modifier.fillMaxWidth().background(if (i == index) Color(0xFF164477) else Color.Transparent).border(if (i == index) 2.dp else 0.dp, if (i == index) Cyan else Color.Transparent, RoundedCornerShape(7.dp)).clickable { index = i; onPlay(c); drawer = false }.padding(9.dp)) { Text(if (c.url == channel?.url) "? " else "  ", color = Cyan); Text(c.name, color = Color.White, maxLines = 1) }
                }
            }
            channel?.let { Action("CATCH-UP / ARCHIVE", { onArchive(it) }, true) }
        }
    }
}

@Composable private fun EpgScreen(programs: List<Program>, message: String, loading: Boolean, onLoad: () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("EPG • XMLTV", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black); Action(if (loading) "LOADING" else "LOAD EPG", onLoad, enabled = !loading) }
        Text(message, color = Muted)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) { items(programs.take(1000)) { p ->
            Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(9.dp)).padding(10.dp)) { Text(p.title, color = Color.White, fontWeight = FontWeight.Bold); Text("${p.start} — ${p.stop}  •  ${p.channelId}", color = Cyan, fontSize = 10.sp); if (p.description.isNotBlank()) Text(p.description, color = Muted, fontSize = 11.sp, maxLines = 2) }
        } }
    }
}

@Composable private fun SettingsScreen(sourceCount: Int, channelCount: Int, favCount: Int, current: String, onReload: () -> Unit, loading: Boolean) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("SETTINGS", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
        Info("Saved playlists", sourceCount.toString()); Info("Loaded channels", channelCount.toString()); Info("Favorites", favCount.toString()); Info("Active source", current.ifBlank { "Not selected" })
        Action(if (loading) "LOADING..." else "RELOAD ACTIVE PLAYLIST", onReload, enabled = !loading)
        Text("Парол?ои Xtream дар SharedPreferences-и барнома ниго? дошта мешаванд. Барои нашри ти?орат? рамзгузории ниго?дор? ва backend-и амн тавсия мешавад.", color = Muted, fontSize = 11.sp)
    }
}

@Composable private fun MenuButton(label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (selected || focused) Brush.horizontalGradient(listOf(Cyan.copy(.30f), Violet.copy(.35f))) else Brush.horizontalGradient(listOf(Panel, Panel))).border(if (selected || focused) 1.dp else .5.dp, if (selected || focused) Cyan else Color(0xFF293957), RoundedCornerShape(10.dp)).onFocusChanged { focused = it.isFocused }.clickable(onClick = onClick).focusable().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (selected || focused) "?" else "?", color = Cyan); Spacer(Modifier.width(10.dp)); Text(label, color = Color.White, fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable private fun Action(text: String, onClick: () -> Unit, secondary: Boolean = false, enabled: Boolean = true) {
    Box(Modifier.clip(RoundedCornerShape(9.dp)).background(brush = when { !enabled -> Brush.horizontalGradient(listOf(Panel, Panel)); secondary -> Brush.horizontalGradient(listOf(Panel2, Panel2)); else -> Brush.horizontalGradient(listOf(Cyan, Violet)) }).border(1.dp, if (enabled) Cyan else Muted, RoundedCornerShape(9.dp)).clickable(enabled = enabled, onClick = onClick).focusable(enabled).padding(horizontal = 13.dp, vertical = 10.dp), contentAlignment = Alignment.Center) { Text(text, color = if (enabled) Color.White else Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
}

@Composable private fun Field(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(value = value, onValueChange = onChange, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) }, keyboardOptions = KeyboardOptions(keyboardType = if (label.contains("URL", true) || label.contains("server", true)) KeyboardType.Uri else KeyboardType.Text), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Cyan, unfocusedBorderColor = Color(0xFF405276), focusedLabelColor = Cyan, unfocusedLabelColor = Muted, cursorColor = Cyan))
}
@Composable private fun Empty(title: String, text: String) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(title, color = Cyan, fontSize = 24.sp, fontWeight = FontWeight.Black); Text(text, color = Muted) } } }
@Composable private fun Info(label: String, value: String) { Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(9.dp)).padding(13.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(label, color = Muted); Text(value, color = Color.White) } }

private fun PlaylistSource.toJson() = JSONObject().put("id", id).put("name", name).put("type", type).put("url", url).put("username", username).put("password", password).put("epgUrl", epgUrl).put("localUri", localUri)
private fun readSources(prefs: android.content.SharedPreferences): List<PlaylistSource> = try {
    val arr = JSONArray(prefs.getString(KEY_SOURCES, "[]"))
    (0 until arr.length()).map { i -> val o = arr.getJSONObject(i); PlaylistSource(o.optString("id", UUID.randomUUID().toString()), o.optString("name"), o.optString("type", "M3U"), o.optString("url"), o.optString("username"), o.optString("password"), o.optString("epgUrl"), o.optString("localUri")) }
} catch (_: Exception) { emptyList() }

private fun loadM3u(address: String, sourceId: String): List<Channel> {
    require(address.startsWith("http://", true) || address.startsWith("https://", true)) { "M3U URL бояд бо http:// ё https:// о?оз шавад." }
    val conn = (URL(address).openConnection() as HttpURLConnection).apply { connectTimeout = 20000; readTimeout = 45000; instanceFollowRedirects = true; setRequestProperty("User-Agent", "IPTV-MAGIC-PLAYER/2.0"); setRequestProperty("Accept", "*/*") }
    try { val status = conn.responseCode; if (status !in 200..299) error("HTTP error: $status"); return parseM3u(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }, address, sourceId) } finally { conn.disconnect() }
}
private fun loadM3uFromUri(context: Context, uri: Uri, sourceId: String): List<Channel> = context.contentResolver.openInputStream(uri)?.use { parseM3u(it.bufferedReader(Charsets.UTF_8).use { r -> r.readText() }, uri.toString(), sourceId) } ?: emptyList()

private fun parseM3u(text: String, base: String, sourceId: String): List<Channel> {
    require(text.length <= 35_000_000) { "Playlist аз ?ад калон аст." }
    val clean = text.trimStart().removePrefix("\uFEFF")
    require(clean.startsWith("#EXTM3U", true)) { "Ин файл M3U нест." }
    if (clean.contains("#EXT-X-", true)) return listOf(Channel(base.substringAfterLast('/').ifBlank { "Live stream" }, base, "Live TV", sourceId = sourceId))
    val result = mutableListOf<Channel>(); var name = ""; var group = "Other"; var logo = ""; var tvg = ""; var catchup = ""; var catchupSource = ""
    clean.lineSequence().forEach { raw -> val line = raw.trim(); when {
        line.startsWith("#EXTINF", true) -> { name = line.substringAfterLast(',').trim().ifBlank { "Unknown channel" }; group = attr(line, "group-title").ifBlank { "Other" }; logo = attr(line, "tvg-logo"); tvg = attr(line, "tvg-id"); catchup = attr(line, "catchup"); catchupSource = attr(line, "catchup-source") }
        line.isNotBlank() && !line.startsWith("#") && name.isNotBlank() -> { val resolved = try { URI(base).resolve(line).toString() } catch (_: Exception) { line }; if (resolved.startsWith("http", true)) result.add(Channel(name, resolved, group, logo, tvg, sourceId, classifyM3uKind(name, group), catchup = catchup, catchupSource = catchupSource)); name = ""; group = "Other"; logo = ""; tvg = ""; catchup = ""; catchupSource = "" }
    } }
    return result.distinctBy { it.url }
}
private fun classifyM3uKind(name: String, group: String): String {
    val value = "$name $group".lowercase(Locale.ROOT)
    return when {
        listOf("movie", "movies", "vod", "film", "films", "кино", "фильм", "фильмы").any { value.contains(it) } -> "VOD"
        listOf("series", "serial", "сериал", "сериалы", "tv show").any { value.contains(it) } -> "SERIES"
        else -> "LIVE"
    }
}
private fun attr(line: String, key: String): String { val m = Regex("(?:^|\\s)${Regex.escape(key)}=(?:\"([^\"]*)\"|'([^']*)'|([^\\s,]+))", RegexOption.IGNORE_CASE).find(line) ?: return ""; return listOf(1,2,3).mapNotNull { m.groups[it]?.value }.firstOrNull().orEmpty() }

private fun loadXtream(src: PlaylistSource): List<Channel> {
    val base = src.url.trim().trimEnd('/')
    require(base.startsWith("http://", true) || base.startsWith("https://", true)) { "Server URL нодуруст аст." }
    val auth = "username=${enc(src.username)}&password=${enc(src.password)}"
    val liveCats = jsonArray("$base/player_api.php?$auth&action=get_live_categories")
    val live = jsonArray("$base/player_api.php?$auth&action=get_live_streams")
    val vod = jsonArray("$base/player_api.php?$auth&action=get_vod_streams")
    val series = jsonArray("$base/player_api.php?$auth&action=get_series")
    val categoryNames = mutableMapOf<String,String>(); for (i in 0 until liveCats.length()) { val o = liveCats.getJSONObject(i); categoryNames[o.optString("category_id")] = o.optString("category_name", "Live TV") }
    val result = mutableListOf<Channel>()
    for (i in 0 until live.length()) { val o = live.getJSONObject(i); val id = o.optString("stream_id"); val ext = o.optString("container_extension", "ts").ifBlank { "ts" }; result.add(Channel(o.optString("name", "Live $id"), "$base/live/${src.username}/${src.password}/$id.$ext", categoryNames[o.optString("category_id")] ?: "Live TV", o.optString("stream_icon"), o.optString("epg_channel_id"), src.id, "LIVE", id, username = src.username, password = src.password)) }
    for (i in 0 until vod.length()) { val o = vod.getJSONObject(i); val id = o.optString("stream_id"); val ext = o.optString("container_extension", "mp4"); result.add(Channel(o.optString("name", "Movie $id"), "$base/movie/${src.username}/${src.password}/$id.$ext", o.optString("category_name", "Movies"), o.optString("stream_icon"), sourceId = src.id, kind = "VOD", streamId = id, username = src.username, password = src.password)) }
    for (i in 0 until series.length()) { val o = series.getJSONObject(i); val id = o.optString("series_id"); result.add(Channel(o.optString("name", "Series $id"), "$base/series/${src.username}/${src.password}/$id.m3u8", o.optString("category_name", "Series"), o.optString("cover"), sourceId = src.id, kind = "SERIES", streamId = id, username = src.username, password = src.password)) }
    return result
}
private fun jsonArray(address: String): JSONArray { val c = (URL(address).openConnection() as HttpURLConnection).apply { connectTimeout = 20000; readTimeout = 45000; setRequestProperty("User-Agent", "IPTV-MAGIC-PLAYER/2.0") }; try { if (c.responseCode !in 200..299) error("Xtream HTTP ${c.responseCode}"); return JSONArray(c.inputStream.bufferedReader().use { it.readText() }) } finally { c.disconnect() } }
private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

private fun loadXtreamSeriesEpisodes(src: PlaylistSource, seriesId: String): List<Channel> {
    val base = src.url.trim().trimEnd('/')
    val address = "$base/player_api.php?username=${enc(src.username)}&password=${enc(src.password)}&action=get_series_info&series_id=${enc(seriesId)}"
    val c = (URL(address).openConnection() as HttpURLConnection).apply { connectTimeout = 20000; readTimeout = 45000; setRequestProperty("User-Agent", "IPTV-MAGIC-PLAYER/2.0") }
    try {
        if (c.responseCode !in 200..299) error("Xtream series HTTP ${c.responseCode}")
        val root = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        val episodes = root.optJSONObject("episodes") ?: return emptyList()
        val out = mutableListOf<Channel>()
        val seasons = episodes.keys()
        while (seasons.hasNext()) {
            val season = seasons.next()
            val arr = episodes.optJSONArray(season) ?: continue
            for (i in 0 until arr.length()) {
                val ep = arr.optJSONObject(i) ?: continue
                val id = ep.optString("id")
                if (id.isBlank()) continue
                val ext = ep.optString("container_extension", "mp4").ifBlank { "mp4" }
                val title = ep.optString("title", "Episode ${ep.optString("episode_num", (i + 1).toString())}")
                out.add(Channel("S$season • $title", "$base/series/${src.username}/${src.password}/$id.$ext", "Season $season", ep.optString("info", ""), sourceId = src.id, kind = "SERIES_EPISODE", streamId = id, username = src.username, password = src.password))
            }
        }
        return out
    } finally { c.disconnect() }
}

private fun buildCatchupUrl(c: Channel, dateText: String): String? {
    val parsed = try { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).parse(dateText) } catch (_: Exception) { null } ?: return null
    if (c.username.isNotBlank() && c.password.isNotBlank() && c.streamId.isNotBlank()) {
        val srcBase = c.url.substringBefore("/live/").substringBefore("/movie/").substringBefore("/series/")
        val start = SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.US).format(parsed)
        return "$srcBase/timeshift/${c.username}/${c.password}/120/$start/${c.streamId}.ts"
    }
    if (c.catchupSource.isNotBlank()) {
        val start = parsed.time / 1000
        return c.catchupSource.replace("${'$'}{start}", start.toString()).replace("${'$'}{duration}", "120").replace("${'$'}{utc}", start.toString()).replace("${'$'}{offset}", "0")
    }
    return null
}

private fun loadXmlTv(address: String): List<Program> {
    require(address.startsWith("http://", true) || address.startsWith("https://", true)) { "XMLTV URL бояд HTTP ё HTTPS бошад." }
    val conn = (URL(address).openConnection() as HttpURLConnection).apply { connectTimeout = 20000; readTimeout = 60000 }
    try {
        if (conn.responseCode !in 200..299) error("XMLTV HTTP ${conn.responseCode}")
        val parser = XmlPullParserFactory.newInstance().newPullParser(); parser.setInput(conn.inputStream, "UTF-8")
        val out = mutableListOf<Program>(); var event = parser.eventType; var channel = ""; var start = ""; var stop = ""; var title = ""; var desc = ""; var currentTag = ""
        while (event != XmlPullParser.END_DOCUMENT && out.size < 30000) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "programme" -> { channel = parser.getAttributeValue(null, "channel") ?: ""; start = parser.getAttributeValue(null, "start") ?: ""; stop = parser.getAttributeValue(null, "stop") ?: ""; title = ""; desc = "" }
                    "title", "desc" -> currentTag = parser.name
                }
                XmlPullParser.TEXT -> if (currentTag == "title") title += parser.text else if (currentTag == "desc") desc += parser.text
                XmlPullParser.END_TAG -> when (parser.name) { "title", "desc" -> currentTag = ""; "programme" -> if (title.isNotBlank()) out.add(Program(channel, title, start.take(14), stop.take(14), desc)) }
            }
            event = parser.next()
        }
        return out
    } finally { conn.disconnect() }
}

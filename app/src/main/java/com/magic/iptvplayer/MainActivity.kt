package com.magic.iptvplayer

import android.content.Context
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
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
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale

private val AppBackground = Color(0xFF050816)
private val AppPanel = Color(0xFF101A35)
private val AppBlue = Color(0xFF00C8FF)
private val AppPurple = Color(0xFF9B4DFF)
private val Muted = Color(0xFF9EACCC)
private const val PREFS_NAME = "magic_player_settings"
private const val KEY_PLAYLIST_URL = "playlist_url"
private const val KEY_FAVORITES = "favorite_urls"

data class Channel(
    val name: String,
    val url: String,
    val group: String = "",
    val logo: String = "",
    val tvgId: String = ""
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(5, 8, 22)
        window.navigationBarColor = android.graphics.Color.rgb(5, 8, 22)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = AppBlue,
                    secondary = AppPurple,
                    background = AppBackground,
                    surface = AppPanel
                )
            ) {
                MagicPlayerApp()
            }
        }
    }
}

@Composable
private fun MagicPlayerApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()

    var page by rememberSaveable { mutableStateOf("Home") }
    var playlistUrl by rememberSaveable {
        mutableStateOf(prefs.getString(KEY_PLAYLIST_URL, "") ?: "")
    }
    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var favorites by remember {
        mutableStateOf(prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet())
    }
    var isLoading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var searchText by rememberSaveable { mutableStateOf("") }
    var selectedGroupState by rememberSaveable { mutableStateOf("All") }
    var selectedChannel by remember { mutableStateOf<Channel?>(null) }
    var playerChannels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var playerError by remember { mutableStateOf("") }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = false
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playerError = "Навозиш қатъ шуд: ${error.errorCodeName}"
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    fun saveFavorites(newFavorites: Set<String>) {
        favorites = newFavorites
        prefs.edit().putStringSet(KEY_FAVORITES, newFavorites.toSet()).apply()
    }

    fun connectPlaylist(url: String) {
        scope.launch {
            isLoading = true
            message = ""
            try {
                val parsed = withContext(Dispatchers.IO) { loadM3U(url) }
                if (parsed.isEmpty()) {
                    message = "Дар Playlist ягон канал ёфт нашуд."
                } else {
                    channels = parsed
                    playlistUrl = url.trim()
                    prefs.edit().putString(KEY_PLAYLIST_URL, playlistUrl).apply()
                    selectedGroupState = "All"
                    searchText = ""
                    page = "Live TV"
                    message = "Playlist пайваст шуд: ${parsed.size} канал."
                }
            } catch (e: Exception) {
                message = e.message ?: "Пайвастшавӣ иҷро нашуд."
            } finally {
                isLoading = false
            }
        }
    }

    fun playChannel(channel: Channel) {
        playerChannels = when (page) {
            "Movies" -> channels.filter { isMovie(it) }
            "Series" -> channels.filter { isSeries(it) }
            "Favorites" -> channels.filter { favorites.contains(it.url) }
            else -> channels.filterNot { isMovie(it) || isSeries(it) }
        }
        selectedChannel = channel
        playerError = ""
        player.stop()
        player.setMediaItem(MediaItem.fromUri(channel.url))
        player.prepare()
        player.playWhenReady = true
        page = "Player"
    }

    // Агар Playlist пештар нигоҳ дошта шуда бошад, ҳангоми кушодани барнома бор мешавад.
    LaunchedEffect(Unit) {
        if (playlistUrl.isNotBlank()) {
            isLoading = true
            try {
                val parsed = withContext(Dispatchers.IO) { loadM3U(playlistUrl) }
                channels = parsed
                if (parsed.isNotEmpty()) message = "Playlist омода аст: ${parsed.size} канал."
            } catch (e: Exception) {
                message = "Playlist бор нашуд. URL-ро аз нав санҷед."
            } finally {
                isLoading = false
            }
        }
    }

    val menu = listOf("Home", "Live TV", "Movies", "Series", "Favorites", "EPG", "M3U Playlist", "Settings")

    if (page == "Player") {
        PlayerPage(
            channel = selectedChannel,
            channels = playerChannels,
            player = player,
            error = playerError,
            onPlayChannel = ::playChannel,
            onBack = { page = "Live TV"; player.pause() }
        )
    } else {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.width(190.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(
                "IPTV\nMAGIC",
                color = Color.White,
                fontSize = 27.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.Black
            )
            Text("PLAYER", color = AppBlue, fontSize = 12.sp, letterSpacing = 4.sp)
            Spacer(Modifier.height(16.dp))
            menu.forEach { item ->
                SideMenuItem(
                    label = item,
                    selected = page == item || (item == "M3U Playlist" && page == "M3U"),
                    onClick = {
                        page = if (item == "M3U Playlist") "M3U" else item
                        if (item == "Live TV" || item == "Movies" || item == "Series" || item == "Favorites") {
                            selectedGroupState = "All"
                            searchText = ""
                        }
                    }
                )
            }
            Spacer(Modifier.weight(1f))
            Text("MAGIC PLAYER • v1.2", color = Muted, fontSize = 10.sp)
        }

        Spacer(Modifier.width(22.dp))

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "ТЕЛЕВИЗИОНИ ХУДАТ",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Text("MAGIC PREMIUM • ANDROID TV", color = Muted, fontSize = 11.sp)
            }
            Spacer(Modifier.height(18.dp))

            when (page) {
                "Home" -> HomePage(
                    channelCount = channels.size,
                    playlistConnected = channels.isNotEmpty(),
                    onOpenPlaylist = { page = "M3U" },
                    onOpenLive = { page = "Live TV" },
                    onCategory = { page = it }
                )

                "M3U" -> PlaylistPage(
                    url = playlistUrl,
                    onUrlChange = { playlistUrl = it },
                    loading = isLoading,
                    message = message,
                    onConnect = { connectPlaylist(playlistUrl) },
                    onClear = {
                        playlistUrl = ""
                        channels = emptyList()
                        message = ""
                        prefs.edit().remove(KEY_PLAYLIST_URL).apply()
                    }
                )

                "Live TV", "Movies", "Series", "Favorites" -> {
                    val pageChannels = when (page) {
                        "Favorites" -> channels.filter { favorites.contains(it.url) }
                        "Movies" -> channels.filter { isMovie(it) }
                        "Series" -> channels.filter { isSeries(it) }
                        else -> channels.filterNot { isMovie(it) || isSeries(it) }
                    }
                    ChannelBrowser(
                        title = page,
                        allChannels = pageChannels,
                        searchText = searchText,
                        onSearchChange = { searchText = it },
                        selectedGroup = selectedGroupState,
                        onGroupChange = { newGroup -> selectedGroupState = newGroup },
                        favorites = favorites,
                        onFavorite = { channel ->
                            val updated = if (favorites.contains(channel.url)) {
                                favorites - channel.url
                            } else {
                                favorites + channel.url
                            }
                            saveFavorites(updated)
                        },
                        onPlay = ::playChannel
                    )
                }

                "EPG" -> EpgPage()

                "Settings" -> SettingsPage(
                    playlistUrl = playlistUrl,
                    channelCount = channels.size,
                    favoriteCount = favorites.size,
                    onReload = { if (playlistUrl.isNotBlank()) connectPlaylist(playlistUrl) },
                    loading = isLoading
                )

                else -> HomePage(
                    channelCount = channels.size,
                    playlistConnected = channels.isNotEmpty(),
                    onOpenPlaylist = { page = "M3U" },
                    onOpenLive = { page = "Live TV" },
                    onCategory = { page = it }
                )
            }
        }
    }
    }

}

@Composable
private fun HomePage(
    channelCount: Int,
    playlistConnected: Boolean,
    onOpenPlaylist: () -> Unit,
    onOpenLive: () -> Unit,
    onCategory: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF102D66), Color(0xFF35136D), AppPanel)
                    )
                )
                .border(1.dp, AppPurple, RoundedCornerShape(24.dp))
                .padding(28.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("WELCOME TO", color = AppBlue, fontSize = 13.sp, letterSpacing = 3.sp)
                Text("MAGIC PLAYER", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black)
                Text("Телевизиони дӯстдоштаи ту — дар як ҷо", color = Color(0xFFD5DDF5), fontSize = 16.sp)
                Text(
                    if (playlistConnected) "PLAYLIST CONNECTED • $channelCount CHANNELS"
                    else "LIVE TV • MOVIES • SERIES • EPG",
                    color = Color(0xFFC6A4FF),
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionButton("ADD M3U PLAYLIST", onOpenPlaylist)
                    ActionButton("OPEN LIVE TV", onOpenLive, secondary = true)
                }
            }
        }
        Text("КАТЕГОРИЯҲО", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("Live TV", "Movies", "Series", "Favorites", "EPG").forEachIndexed { index, title ->
                CategoryTile(title, index == 0, Modifier.weight(1f)) {
                    onCategory(title)
                }
            }
        }
        Text(
            if (playlistConnected) "Playlist фаъол аст • $channelCount канал"
            else "Барои оғоз аввал M3U / M3U8 URL илова кунед.",
            color = Muted,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun PlaylistPage(
    url: String,
    onUrlChange: (String) -> Unit,
    loading: Boolean,
    message: String,
    onConnect: () -> Unit,
    onClear: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("ADD M3U PLAYLIST", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black)
        Text("Ссылкаи пурраи M3U ё M3U8-ро ворид кунед.", color = Muted, fontSize = 15.sp)
        OutlinedTextField(
            value = url,
            onValueChange = onUrlChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("M3U / M3U8 URL") },
            placeholder = { Text("https://server.com/playlist.m3u") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = AppBlue,
                unfocusedBorderColor = Color(0xFF405276),
                focusedLabelColor = AppBlue,
                unfocusedLabelColor = Muted,
                cursorColor = AppBlue
            )
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionButton(if (loading) "CONNECTING..." else "CONNECT PLAYLIST", onConnect, enabled = !loading && url.isNotBlank())
            ActionButton("CLEAR", onClear, secondary = true, enabled = !loading)
        }
        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(color = AppBlue, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                Text("Playlist бор шуда истодааст...", color = Muted)
            }
        }
        if (message.isNotBlank()) {
            Text(message, color = if (message.contains("нашуд") || message.contains("хато") || message.contains("error", true)) Color(0xFFFF8585) else AppBlue)
        }
        Spacer(Modifier.height(8.dp))
        Text("Дастгирӣ: M3U • M3U8 • HTTP • HTTPS", color = Muted, fontSize = 13.sp)
        Text("Эзоҳ: барои URL-и HTTP сервер бояд дастрас бошад; HTTPS тавсия мешавад.", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun ChannelBrowser(
    title: String,
    allChannels: List<Channel>,
    searchText: String,
    onSearchChange: (String) -> Unit,
    selectedGroup: String,
    onGroupChange: (String) -> Unit,
    favorites: Set<String>,
    onFavorite: (Channel) -> Unit,
    onPlay: (Channel) -> Unit
) {
    val groups = remember(allChannels) {
        listOf("All") + allChannels.map { it.group.ifBlank { "Other" } }.distinct().sorted()
    }
    val filtered = allChannels.filter { channel ->
        (selectedGroup == "All" || channel.group.ifBlank { "Other" } == selectedGroup) &&
            (searchText.isBlank() || channel.name.contains(searchText, true) ||
                channel.group.contains(searchText, true))
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("$title • ${allChannels.size}", color = AppBlue, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text("Каналҳо: ${filtered.size}", color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = searchText,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Ҷустуҷӯи канал") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = AppBlue,
                unfocusedBorderColor = Color(0xFF405276),
                focusedLabelColor = AppBlue,
                unfocusedLabelColor = Muted
            )
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            groups.take(6).forEach { group ->
                FilterChip(
                    selected = selectedGroup == group,
                    onClick = { onGroupChange(group) },
                    label = { Text(group, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF164477),
                        selectedLabelColor = Color.White,
                        labelColor = Muted
                    )
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (filtered.isEmpty()) {
            EmptyState(
                if (allChannels.isEmpty()) "PLAYLIST EMPTY" else "NO CHANNEL FOUND",
                if (allChannels.isEmpty()) "Аввал M3U Playlist илова кунед." else "Ҷустуҷӯ ё гурӯҳро тағйир диҳед."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(filtered, key = { it.url }) { channel ->
                    ChannelItem(
                        channel = channel,
                        favorite = favorites.contains(channel.url),
                        onClick = { onPlay(channel) },
                        onFavorite = { onFavorite(channel) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelItem(
    channel: Channel,
    favorite: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) Color(0xFF183B70) else AppPanel)
            .border(1.dp, if (focused) AppBlue else Color(0xFF263454), RoundedCornerShape(12.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("▶", color = AppBlue, fontSize = 18.sp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(channel.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(channel.group.ifBlank { "Other" }, color = Muted, fontSize = 11.sp, maxLines = 1)
        }
        Text(
            if (favorite) "★" else "☆",
            color = if (favorite) Color(0xFFFFD45C) else Muted,
            fontSize = 23.sp,
            modifier = Modifier.clickable(onClick = onFavorite).padding(horizontal = 8.dp)
        )
    }
}

@Composable
private fun PlayerPage(
    channel: Channel?,
    channels: List<Channel>,
    player: ExoPlayer,
    error: String,
    onPlayChannel: (Channel) -> Unit,
    onBack: () -> Unit
) {
    var drawerOpen by remember { mutableStateOf(false) }
    val initialIndex = channels.indexOfFirst { it.url == channel?.url }.coerceAtLeast(0)
    var highlightedIndex by remember(channel?.url, channels) {
        mutableIntStateOf(initialIndex)
    }
    val rootFocusRequester = remember { FocusRequester() }
    val channelListState = rememberLazyListState()

    LaunchedEffect(drawerOpen, highlightedIndex) {
        if (drawerOpen && channels.isNotEmpty()) {
            channelListState.animateScrollToItem(highlightedIndex)
        }
    }

    LaunchedEffect(Unit) {
        rootFocusRequester.requestFocus()
    }

    BackHandler {
        if (drawerOpen) {
            drawerOpen = false
        } else {
            onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    false
                } else {
                    when (event.key) {
                        Key.DirectionLeft -> {
                            drawerOpen = true
                            true
                        }
                        Key.DirectionRight -> {
                            if (drawerOpen) {
                                drawerOpen = false
                                true
                            } else false
                        }
                        Key.Back, Key.Escape -> {
                            if (drawerOpen) {
                                drawerOpen = false
                            } else {
                                onBack()
                            }
                            true
                        }
                        Key.DirectionUp -> {
                            if (drawerOpen && channels.isNotEmpty()) {
                                highlightedIndex = (highlightedIndex - 1).coerceAtLeast(0)
                                true
                            } else false
                        }
                        Key.DirectionDown -> {
                            if (drawerOpen && channels.isNotEmpty()) {
                                highlightedIndex = (highlightedIndex + 1).coerceAtMost(channels.lastIndex)
                                true
                            } else false
                        }
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            if (drawerOpen && channels.isNotEmpty()) {
                                channels.getOrNull(highlightedIndex)?.let(onPlayChannel)
                                drawerOpen = false
                                true
                            } else false
                        }
                        else -> false
                    }
                }
            }
            .focusable()
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = {
                it.player = player
                it.useController = false
                it.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            },
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                    )
                )
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    channel?.name ?: "MAGIC PLAYER",
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text("← Барои рӯйхати каналҳо", color = Muted, fontSize = 11.sp)
            }
            ActionButton("BACK", onBack, secondary = true)
        }

        if (error.isNotBlank()) {
            Text(
                error,
                color = Color(0xFFFF8585),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(10.dp)
            )
        }

        if (drawerOpen) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(390.dp)
                    .align(Alignment.CenterStart)
                    .background(Color(0xF20A1228))
                    .border(1.dp, AppBlue.copy(alpha = 0.8f))
                    .padding(14.dp)
            ) {
                Text(
                    "КАНАЛҲО • ${channels.size}",
                    color = AppBlue,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
                Text("↑ ↓ интихоб кунед  •  OK пахш кунед", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    state = channelListState,
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(channels, key = { _, item -> item.url }) { index, item ->
                        val isCurrent = item.url == channel?.url
                        val isHighlighted = index == highlightedIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    when {
                                        isHighlighted -> Color(0xFF164477)
                                        isCurrent -> Color(0xFF142747)
                                        else -> Color.Transparent
                                    }
                                )
                                .border(
                                    if (isHighlighted) 2.dp else 1.dp,
                                    if (isHighlighted) AppBlue else Color(0xFF263454),
                                    RoundedCornerShape(9.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (isCurrent) "▶" else "•",
                                color = AppBlue,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.width(9.dp))
                            Text(
                                item.name,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (isHighlighted || isCurrent) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("← / BACK — пӯшидани рӯйхат", color = Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun EpgPage() {
    EmptyState(
        "EPG GUIDE",
        "Барои нишон додани барномаи телевизионӣ XMLTV / EPG URL лозим аст. Ин пайвастшавӣ дар марҳилаи навбатӣ илова мешавад."
    )
}

@Composable
private fun SettingsPage(
    playlistUrl: String,
    channelCount: Int,
    favoriteCount: Int,
    onReload: () -> Unit,
    loading: Boolean
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("SETTINGS", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
        InfoCard("Playlist URL", playlistUrl.ifBlank { "Ҳоло илова нашудааст" })
        InfoCard("Channels", channelCount.toString())
        InfoCard("Favorites", favoriteCount.toString())
        ActionButton("RELOAD PLAYLIST", onReload, enabled = playlistUrl.isNotBlank() && !loading)
        Text("Барои кори устувор аз URL-и HTTPS ва Playlist-и дуруст истифода баред.", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun InfoCard(label: String, value: String) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(AppPanel).padding(14.dp)
    ) {
        Text(label, color = AppBlue, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Text(value, color = Color.White, fontSize = 14.sp, maxLines = 2)
    }
}

@Composable
private fun EmptyState(title: String, message: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = AppBlue, fontSize = 25.sp, fontWeight = FontWeight.Black)
            Text(message, color = Muted, fontSize = 15.sp)
        }
    }
}

@Composable
private fun SideMenuItem(label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val active = selected || focused
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (active) Brush.horizontalGradient(listOf(AppBlue.copy(alpha = 0.34f), AppPurple.copy(alpha = 0.40f)))
                else Brush.horizontalGradient(listOf(AppPanel, AppPanel))
            )
            .border(if (active) 2.dp else 1.dp, if (active) AppBlue else Color(0xFF263454), RoundedCornerShape(12.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (active) "◆" else "◇", color = if (active) AppBlue else Muted, fontSize = 12.sp)
        Spacer(Modifier.width(10.dp))
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun CategoryTile(
    title: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val active = highlighted || focused
    Column(
        modifier = modifier.height(105.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) Color(0xFF123C78) else AppPanel)
            .border(if (active) 2.dp else 1.dp, if (active) AppBlue else Color(0xFF263454), RoundedCornerShape(16.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("✦", color = if (active) AppBlue else AppPurple, fontSize = 23.sp)
        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ActionButton(
    text: String,
    onClick: () -> Unit,
    secondary: Boolean = false,
    enabled: Boolean = true
) {
    val buttonBrush = when {
        !enabled -> Brush.horizontalGradient(
            listOf(AppPanel, AppPanel)
        )
        secondary -> Brush.horizontalGradient(
            listOf(
                Color(0xFF24365D),
                Color(0xFF34215D)
            )
        )
        else -> Brush.horizontalGradient(
            listOf(AppBlue, AppPurple)
        )
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .background(brush = buttonBrush)
            .border(
                1.dp,
                if (enabled) AppBlue else Color(0xFF405276),
                RoundedCornerShape(11.dp)
            )
            .clickable(
                enabled = enabled,
                onClick = onClick
            )
            .focusable(enabled = enabled)
            .padding(
                horizontal = 17.dp,
                vertical = 13.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (enabled) Color.White else Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

private fun isMovie(channel: Channel): Boolean {
    val value = "${channel.group} ${channel.name}".lowercase(Locale.ROOT)
    return listOf("movie", "movies", "film", "films", "кино", "фильм", "фильмы").any { value.contains(it) }
}

private fun isSeries(channel: Channel): Boolean {
    val value = "${channel.group} ${channel.name}".lowercase(Locale.ROOT)
    return listOf("series", "serial", "сериал", "сериалы", "tv show").any { value.contains(it) }
}

private fun loadM3U(address: String): List<Channel> {
    val cleanAddress = address.trim()
    require(cleanAddress.startsWith("https://", true) || cleanAddress.startsWith("http://", true)) {
        "M3U URL бояд бо http:// ё https:// оғоз шавад."
    }

    val connection = (URL(cleanAddress).openConnection() as HttpURLConnection).apply {
        connectTimeout = 20000
        readTimeout = 45000
        instanceFollowRedirects = true
        requestMethod = "GET"
        setRequestProperty("User-Agent", "IPTV-MAGIC-PLAYER/1.2")
        setRequestProperty("Accept", "*/*")
    }

    try {
        val status = connection.responseCode
        if (status !in 200..299) throw IllegalStateException("Сервер HTTP error: $status")
        val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        if (text.length > 25_000_000) throw IllegalStateException("Playlist аз ҳад калон аст.")
        val normalizedText = text.trimStart().removePrefix("\uFEFF")
        if (!normalizedText.startsWith("#EXTM3U", true)) {
            throw IllegalStateException("Ин URL файли M3U нест. Ссылкаи Playlist-ро санҷед.")
        }

        // Агар URL худи HLS stream (.m3u8) бошад, онро ҳамчун як канал илова мекунем.
        if (normalizedText.contains("#EXT-X-", ignoreCase = true)) {
            val streamName = URL(cleanAddress).path.substringAfterLast('/').ifBlank { "Live stream" }
            return listOf(Channel(name = streamName, url = cleanAddress, group = "Live TV"))
        }

        val result = mutableListOf<Channel>()
        var name = ""
        var group = ""
        var logo = ""
        var tvgId = ""

        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF", true) -> {
                    name = line.substringAfterLast(',').trim().ifBlank { "Unknown channel" }
                    group = extractM3uAttribute(line, "group-title")
                    logo = extractM3uAttribute(line, "tvg-logo")
                    tvgId = extractM3uAttribute(line, "tvg-id")
                }
                line.isNotBlank() && !line.startsWith("#") && name.isNotBlank() -> {
                    val resolved = resolveStreamUrl(cleanAddress, line)
                    if (resolved.startsWith("http://", true) || resolved.startsWith("https://", true)) {
                        result.add(Channel(name, resolved, group, logo, tvgId))
                    }
                    name = ""
                    group = ""
                    logo = ""
                    tvgId = ""
                }
            }
        }
        return result.distinctBy { it.url }
    } finally {
        connection.disconnect()
    }
}

private fun extractM3uAttribute(line: String, key: String): String {
    val regex = Regex("""(?:^|\s)${Regex.escape(key)}=(?:"([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE)
    val match = regex.find(line) ?: return ""
    return match.groupValues.getOrNull(1)?.takeIf { it.isNotEmpty() }
        ?: match.groupValues.getOrNull(2).orEmpty()
}

private fun resolveStreamUrl(playlistUrl: String, streamUrl: String): String {
    return try {
        URI(playlistUrl).resolve(streamUrl).toString()
    } catch (_: Exception) {
        streamUrl
    }
}

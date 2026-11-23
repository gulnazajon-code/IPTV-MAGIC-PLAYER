
package com.magic.iptvplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
import androidx.compose.runtime.mutableStateOf

private val Background = Color(0xFF050816)
private val Panel = Color(0xFF101A35)
private val Blue = Color(0xFF00C8FF)
private val Purple = Color(0xFF9B4DFF)

data class Channel(
    val name: String,
    val url: String,
    val group: String,
    val logo: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                MagicHomeScreen()
            }
        }
    }
}

@Composable
private fun MagicHomeScreen() {

    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedMenu by rememberSaveable { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableStateOf("Home") }

    var playlistUrl by rememberSaveable { mutableStateOf("") }
    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }

    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var selectedChannel by remember { mutableStateOf<Channel?>(null) }

    val player = remember {
        ExoPlayer.Builder(context).build()
    }

    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }

    fun playChannel(channel: Channel) {
        selectedChannel = channel
        player.setMediaItem(MediaItem.fromUri(channel.url))
        player.prepare()
        player.playWhenReady = true
        page = "Player"
    }

    val menu = listOf(
        "Home",
        "Live TV",
        "Movies",
        "Series",
        "Favorites",
        "EPG",
        "M3U Playlist"
    )

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .padding(22.dp)
    ) {

        Column(
            modifier = Modifier
                .width(185.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {

            Text(
                "IPTV\nMAGIC",
                color = Color.White,
                fontSize = 27.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.Black
            )

            Text(
                "PLAYER",
                color = Blue,
                fontSize = 12.sp,
                letterSpacing = 4.sp
            )

            Spacer(Modifier.height(18.dp))

            menu.forEachIndexed { index, item ->

                MenuItem(
                    label = item,
                    selected = selectedMenu == index,
                    onFocused = { selectedMenu = index },
                    onClick = {
                        page = when (item) {
                            "M3U Playlist" -> "M3U"
                            "Live TV" -> "Live TV"
                            else -> item
                        }
                    }
                )
            }
        }

        Spacer(Modifier.width(24.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    "ТЕЛЕВИЗИОНИ ХУДАТ",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "MAGIC PREMIUM • ANDROID TV",
                    color = Color(0xFFB9C7E8),
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(20.dp))

            when (page) {

                "M3U" -> {

                    M3UPage(
                        url = playlistUrl,
                        onUrlChange = { playlistUrl = it },
                        loading = loading,
                        error = error,
                        onConnect = {

                            scope.launch {

                                loading = true
                                error = ""

                                try {

                                    val result = withContext(Dispatchers.IO) {
                                        loadM3U(playlistUrl)
                                    }

                                    if (result.isEmpty()) {
                                        error = "Дар Playlist канал ёфт нашуд."
                                    } else {
                                        channels = result
                                        page = "Live TV"
                                    }

                                } catch (e: Exception) {
                                    error = e.message
                                        ?: "Пайвастшавӣ иҷро нашуд."
                                }

                                loading = false
                            }
                        }
                    )
                }

                "Live TV" -> {

                    if (channels.isEmpty()) {

                        EmptyPage(
                            "PLAYLIST EMPTY",
                            "Аввал M3U Playlist илова кун."
                        )

                    } else {

                        Text(
                            "LIVE TV • ${channels.size} CHANNELS",
                            color = Blue,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(12.dp))

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {

                            items(channels) { channel ->

                                ChannelRow(
                                    channel = channel,
                                    onClick = { playChannel(channel) }
                                )
                            }
                        }
                    }
                }

                "Player" -> {

                    selectedChannel?.let { channel ->

                        Text(
                            channel.name,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(12.dp))

                        
AndroidView(
    factory = { ctx ->
        PlayerView(ctx).also { view ->
            view.setPlayer(player)
            view.useController = true
        }
    },
    update = { view ->
        view.setPlayer(player)
    },
    modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .clip(RoundedCornerShape(14.dp))
)

                    }
                }

                "Home" -> {

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF102D66),
                                        Color(0xFF35136D),
                                        Panel
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Purple,
                                RoundedCornerShape(24.dp)
                            )
                            .padding(28.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {

                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {

                            Text(
                                "WELCOME TO",
                                color = Blue,
                                fontSize = 14.sp,
                                letterSpacing = 3.sp
                            )

                            Text(
                                "MAGIC PLAYER",
                                color = Color.White,
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Black
                            )

                            Text(
                                "Телевизиони дӯстдоштаи ту — дар як ҷо",
                                color = Color(0xFFD5DDF5),
                                fontSize = 17.sp
                            )

                            Text(
                                "V1.1 • LIVE TV • MOVIES • SERIES",
                                color = Color(0xFFC6A4FF),
                                fontSize = 13.sp
                            )

                            Spacer(Modifier.height(10.dp))

                            Text(
                                "CHANNELS: ${channels.size}",
                                color = Blue,
                                fontSize = 15.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    Text(
                        "КАТЕГОРИЯҲО",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {

                        listOf(
                            "Live TV",
                            "Movies",
                            "Series",
                            "Favorites",
                            "EPG"
                        ).forEachIndexed { index, title ->

                            CategoryCard(
                                title,
                                index == 0,
                                Modifier.weight(1f)
                            ) {
                                page = title
                            }
                        }
                    }

                    Spacer(Modifier.height(15.dp))

                    Text(
                        if (channels.isEmpty())
                            "Барои оғоз M3U Playlist илова кун"
                        else
                            "Playlist омода аст • ${channels.size} канал",
                        color = Color(0xFF9EACCC),
                        fontSize = 14.sp
                    )
                }

                else -> {

                    EmptyPage(
                        page.uppercase(),
                        "Ин қисмро дар марҳилаи оянда илова мекунем."
                    )
                }
            }
        }
    }
}

@Composable
private fun M3UPage(
    url: String,
    onUrlChange: (String) -> Unit,
    loading: Boolean,
    error: String,
    onConnect: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {

        Text(
            "ADD M3U PLAYLIST",
            color = Color.White,
            fontSize = 27.sp,
            fontWeight = FontWeight.Black
        )

        Text(
            "M3U URL-ро ворид кунед",
            color = Color(0xFFB9C7E8),
            fontSize = 17.sp
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Panel, RoundedCornerShape(13.dp))
                .border(1.dp, Blue, RoundedCornerShape(13.dp))
                .padding(17.dp)
        ) {

            if (url.isEmpty()) {
                Text(
                    "https://example.com/playlist.m3u",
                    color = Color.Gray
                )
            }

            BasicTextField(
                value = url,
                onValueChange = onUrlChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri
                ),
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = Color.White,
                    fontSize = 16.sp
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        MagicButton(
            text = if (loading) "CONNECTING..." else "CONNECT PLAYLIST",
            enabled = !loading && url.isNotBlank(),
            onClick = onConnect
        )

        if (loading) {
            CircularProgressIndicator(color = Blue)
        }

        if (error.isNotEmpty()) {
            Text(
                error,
                color = Color(0xFFFF7777),
                fontSize = 15.sp
            )
        }

        Text(
            "Дастгирӣ: M3U / M3U8",
            color = Color(0xFF9EACCC),
            fontSize = 14.sp
        )
    }
}

@Composable
private fun MagicButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {

    Box(
        modifier = Modifier
            .width(260.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (enabled) Brush.horizontalGradient(
                    listOf(Blue, Purple)
                ) else Brush.horizontalGradient(
                    listOf(Panel, Panel)
                )
            )
            .border(1.dp, Blue, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .focusable(enabled = enabled)
            .padding(17.dp),
        contentAlignment = Alignment.Center
    ) {

        Text(
            text,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
    }
}

@Composable
private fun ChannelRow(
    channel: Channel,
    onClick: () -> Unit
) {

    var focused by remember { mutableIntStateOf(0) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (focused == 1) Color(0xFF183B70) else Panel
            )
            .border(
                1.dp,
                if (focused == 1) Blue else Color(0xFF263454),
                RoundedCornerShape(12.dp)
            )
            .onFocusChanged {
                focused = if (it.isFocused) 1 else 0
            }
            .clickable(onClick = onClick)
            .focusable()
            .padding(15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            "▶",
            color = Blue,
            fontSize = 20.sp
        )

        Spacer(Modifier.width(15.dp))

        Column(modifier = Modifier.weight(1f)) {

            Text(
                channel.name,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                channel.group.ifEmpty { "Other" },
                color = Color(0xFF9EACCC),
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun MenuItem(
    label: String,
    selected: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {

    var focused by remember { mutableIntStateOf(0) }

    val active = selected || focused == 1

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (active) Brush.horizontalGradient(
                    listOf(
                        Blue.copy(alpha = 0.35f),
                        Purple.copy(alpha = 0.42f)
                    )
                ) else Brush.horizontalGradient(
                    listOf(Panel, Panel)
                )
            )
            .border(
                if (active) 2.dp else 1.dp,
                if (active) Blue else Color(0xFF263454),
                RoundedCornerShape(13.dp)
            )
            .onFocusChanged {
                focused = if (it.isFocused) 1 else 0
                if (it.isFocused) onFocused()
            }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            if (active) "◆" else "◇",
            color = if (active) Blue else Color.LightGray,
            fontSize = 14.sp
        )

        Spacer(Modifier.width(12.dp))

        Text(
            label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun CategoryCard(
    title: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {

    var focused by remember { mutableIntStateOf(0) }

    val active = highlighted || focused == 1

    Column(
        modifier = modifier
            .height(112.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(
                if (active) Brush.verticalGradient(
                    listOf(
                        Color(0xFF123C78),
                        Color(0xFF24134E)
                    )
                ) else Brush.verticalGradient(
                    listOf(Panel, Color(0xFF0A1024))
                )
            )
            .border(
                if (active) 2.dp else 1.dp,
                if (active) Blue else Color(0xFF263454),
                RoundedCornerShape(17.dp)
            )
            .onFocusChanged {
                focused = if (it.isFocused) 1 else 0
            }
            .clickable(onClick = onClick)
            .focusable()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            "✦",
            color = if (active) Blue else Purple,
            fontSize = 25.sp
        )

        Spacer(Modifier.height(6.dp))

        Text(
            title,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun EmptyPage(
    title: String,
    message: String
) {

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            title,
            color = Blue,
            fontSize = 26.sp,
            fontWeight = FontWeight.Black
        )

        Spacer(Modifier.height(12.dp))

        Text(
            message,
            color = Color(0xFFB9C7E8),
            fontSize = 16.sp
        )
    }
}

private fun loadM3U(address: String): List<Channel> {

    require(
        address.startsWith("https://", true) ||
        address.startsWith("http://", true)
    ) {
        "M3U URL бояд бо http:// ё https:// оғоз шавад."
    }

    val connection = URL(address).openConnection()

    connection.connectTimeout = 15000
    connection.readTimeout = 30000
    connection.setRequestProperty(
        "User-Agent",
        "IPTV-MAGIC-PLAYER/1.0"
    )

    try {

        if (connection is HttpURLConnection) {

            val code = connection.responseCode

            if (code !in 200..299) {
                throw Exception("Server HTTP error: $code")
            }
        }

        val content = connection.getInputStream()
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

        if (!content.trimStart().startsWith("#EXTM3U")) {
            throw Exception("Файли M3U дуруст нест.")
        }

        val result = mutableListOf<Channel>()

        var name = ""
        var group = ""
        var logo = ""

        content.lineSequence().forEach { raw ->

            val line = raw.trim()

            when {

                line.startsWith("#EXTINF", true) -> {

                    name = line.substringAfterLast(",").trim()

                    group = extractAttribute(
                        line,
                        "group-title"
                    )

                    logo = extractAttribute(
                        line,
                        "tvg-logo"
                    )
                }

                line.isNotEmpty() &&
                !line.startsWith("#") &&
                name.isNotEmpty() -> {

                    result.add(
                        Channel(
                            name = name,
                            url = line,
                            group = group,
                            logo = logo
                        )
                    )

                    name = ""
                    group = ""
                    logo = ""
                }
            }
        }

        return result

    } finally {

        if (connection is HttpURLConnection) {
            connection.disconnect()
        }
    }
}

private fun extractAttribute(
    line: String,
    key: String
): String {

    val regex = Regex(
        """(?:^|\s)${Regex.escape(key)}="([^"]*)"""",
        RegexOption.IGNORE_CASE
    )

    return regex.find(line)?.groupValues?.get(1) ?: ""
}

@Composable
fun PlaylistInput(
    onAdd: (String) -> Unit
) {
    var url by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "ADD M3U PLAYLIST",
            color = Color.White,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("M3U / M3U8 URL") },
            placeholder = {
                Text("http://server.com/playlist.m3u8")
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (url.startsWith("http://") ||
                    url.startsWith("https://")) {
                    onAdd(url.trim())
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("ADD PLAYLIST")
        }
    }
}


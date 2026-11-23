package com.magic.iptvplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Background = Color(0xFF050816)
private val Panel = Color(0xFF101A35)
private val Blue = Color(0xFF00C8FF)
private val Purple = Color(0xFF9B4DFF)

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
    var selectedMenu by remember { mutableIntStateOf(0) }
    val menu = listOf("Home", "Live TV", "Movies", "Series", "Favorites", "EPG", "Settings")

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.width(190.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "IPTV\nMAGIC",
                color = Color.White,
                fontSize = 27.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.Black
            )
            Text("PLAYER", color = Blue, fontSize = 12.sp, letterSpacing = 4.sp)
            Spacer(Modifier.height(22.dp))
            menu.forEachIndexed { index, item ->
                MenuItem(
                    label = item,
                    selected = selectedMenu == index,
                    onFocused = { selectedMenu = index }
                )
            }
        }

        Spacer(Modifier.width(24.dp))

        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ТЕЛЕВИЗИОНИ ХУДАТ", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("MAGIC PREMIUM  •  ANDROID TV", color = Color(0xFFB9C7E8), fontSize = 12.sp)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.9f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF102D66), Color(0xFF35136D), Color(0xFF101A35))
                        )
                    )
                    .border(1.dp, Purple.copy(alpha = 0.8f), RoundedCornerShape(24.dp))
                    .padding(28.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("WELCOME TO", color = Blue, fontSize = 14.sp, letterSpacing = 3.sp)
                    Text("MAGIC PLAYER", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Black)
                    Text("Телевизиони дӯстдоштаи ту — дар як ҷо", color = Color(0xFFD5DDF5), fontSize = 17.sp)
                    Text("V1.0  •  LIVE TV  •  MOVIES  •  SERIES", color = Color(0xFFC6A4FF), fontSize = 12.sp)
                }
            }

            Text("КАТЕГОРИЯҲО", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("Live TV", "Movies", "Series", "Favorites", "EPG").forEachIndexed { index, title ->
                    CategoryCard(title, index == 0, Modifier.weight(1f))
                }
            }
            Text("Барои оғоз playlist илова кун", color = Color(0xFF9EACCC), fontSize = 14.sp)
        }
    }
}

@Composable
private fun MenuItem(label: String, selected: Boolean, onFocused: () -> Unit) {
    var focused by remember { mutableIntStateOf(if (selected) 1 else 0) }
    val active = selected || focused == 1
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(if (active) Brush.horizontalGradient(listOf(Blue.copy(alpha = 0.35f), Purple.copy(alpha = 0.42f))) else Brush.horizontalGradient(listOf(Panel, Panel)))
            .border(if (active) 2.dp else 1.dp, if (active) Blue else Color(0xFF263454), RoundedCornerShape(13.dp))
            .onFocusChanged {
                focused = if (it.isFocused) 1 else 0
                if (it.isFocused) onFocused()
            }
            .focusable()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (active) "◆" else "◇", color = if (active) Blue else Color.LightGray, fontSize = 14.sp)
        Spacer(Modifier.width(12.dp))
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun CategoryCard(title: String, highlighted: Boolean, modifier: Modifier = Modifier) {
    var focused by remember { mutableIntStateOf(0) }
    val active = highlighted || focused == 1
    Column(
        modifier = modifier
            .height(112.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(if (active) Brush.verticalGradient(listOf(Color(0xFF123C78), Color(0xFF24134E))) else Brush.verticalGradient(listOf(Panel, Color(0xFF0A1024))))
            .border(if (active) 2.dp else 1.dp, if (active) Blue else Color(0xFF263454), RoundedCornerShape(17.dp))
            .onFocusChanged { focused = if (it.isFocused) 1 else 0 }
            .focusable()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("✦", color = if (active) Blue else Purple, fontSize = 25.sp)
        Spacer(Modifier.height(6.dp))
        Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

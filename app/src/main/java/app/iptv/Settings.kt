@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package app.iptv

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.GradientDrawable
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.SystemClock
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.media3.ui.AspectRatioFrameLayout
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Bundle
import android.util.Xml
import android.view.*
import android.widget.*
import androidx.media3.common.*
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.zip.GZIPInputStream
import org.json.JSONArray
import org.json.JSONObject

// settings panel (Settings screen): rows, headings, descriptions and what each row does; the drawing is in Ui.drawSettings
// Supported interface languages. Preference is stored on the TV.
val APP_LANGUAGES = listOf("ru", "tg", "en", "zh")
val APP_LANGUAGE_NAMES = listOf("Русский", "Тоҷикӣ", "English", "中文")
fun MainActivity.appLang(): String = prefs.getString("appLanguage", "en") ?: "en"
fun MainActivity.tr(s: String): String {
    val lang = appLang()
    if (lang == "en") return s
    val dict = when (lang) {
        "ru" -> mapOf(
            "Language" to "Язык", "Choose the app language" to "Выберите язык приложения",
            "Themes" to "Темы", "Font Size" to "Размер текста", "Seasonal Decorations" to "Сезонное оформление",
            "Blur Behind Menus" to "Размытие фона", "Transparency" to "Прозрачность", "Buffering" to "Буферизация",
            "Sleep Timer" to "Таймер сна", "Playlist Refresh" to "Обновление плейлистов", "Guide Refresh" to "Обновление программы",
            "Guide Length" to "Период программы", "Update EPG Now" to "Обновить EPG", "Favorites Sort" to "Сортировка избранного",
            "Within Groups" to "Внутри групп", "Reorder Groups" to "Порядок групп", "Remote Buttons" to "Кнопки пульта",
            "App Update" to "Обновление приложения", "Error Log" to "Журнал ошибок", "About" to "О приложении",
            "Appearance" to "Внешний вид", "Playback" to "Воспроизведение", "Playlists & TV Guide" to "Плейлисты и телепрограмма",
            "Favorites" to "Избранное", "App" to "Приложение", "Choose the app language" to "Выберите язык приложения"
        )
        "tg" -> mapOf(
            "Language" to "Забон", "Choose the app language" to "Забони барномаро интихоб кунед",
            "Themes" to "Намуди зоҳирӣ", "Font Size" to "Андозаи матн", "Seasonal Decorations" to "Ороиши мавсимӣ",
            "Blur Behind Menus" to "Хира кардани пасзамина", "Transparency" to "Шаффофият", "Buffering" to "Буферсозӣ",
            "Sleep Timer" to "Вақтсанҷи хоб", "Playlist Refresh" to "Навсозии плейлист", "Guide Refresh" to "Навсозии барнома",
            "Guide Length" to "Давомнокии барнома", "Update EPG Now" to "Навсозии EPG", "Favorites Sort" to "Тартиби дӯстдоштаҳо",
            "Within Groups" to "Тартиб дар гурӯҳҳо", "Reorder Groups" to "Ҷобаҷокунии гурӯҳҳо", "Remote Buttons" to "Тугмаҳои пулт",
            "App Update" to "Навсозии барнома", "Error Log" to "Сабти хатоҳо", "About" to "Дар бораи барнома",
            "Appearance" to "Намуди зоҳирӣ", "Playback" to "Пахши видео", "Playlists & TV Guide" to "Плейлист ва барномаи ТВ",
            "Favorites" to "Дӯстдоштаҳо", "App" to "Барнома"
        )
        else -> mapOf(
            "Language" to "语言", "Choose the app language" to "选择应用语言",
            "Themes" to "主题", "Font Size" to "字体大小", "Seasonal Decorations" to "季节装饰",
            "Blur Behind Menus" to "菜单背景模糊", "Transparency" to "透明度", "Buffering" to "缓冲",
            "Sleep Timer" to "睡眠定时器", "Playlist Refresh" to "播放列表刷新", "Guide Refresh" to "节目单刷新",
            "Guide Length" to "节目单长度", "Update EPG Now" to "立即更新 EPG", "Favorites Sort" to "收藏排序",
            "Within Groups" to "组内排序", "Reorder Groups" to "重新排列分组", "Remote Buttons" to "遥控器按键",
            "App Update" to "应用更新", "Error Log" to "错误日志", "About" to "关于",
            "Appearance" to "外观", "Playback" to "播放", "Playlists & TV Guide" to "播放列表和电视节目单",
            "Favorites" to "收藏", "App" to "应用"
        )
    }
    return dict[s] ?: s
}

// settings panel rows: name to current value
// rows: 0..17 existing settings, 18 = app language
fun MainActivity.settingsItems() = listOf(
    "Themes" to themeNames()[themeIdx.coerceIn(0, THEMES.lastIndex)],
    "Font Size" to FONT_NAMES[fontIdx],
    "Seasonal Decorations" to (if (seasonOn) "On" else "Off"),
    "Blur Behind Menus" to (if (android.os.Build.VERSION.SDK_INT < 24) "Not available" else if (blurOn) "On" else "Off"),
    "Transparency" to (if (seeThru) "On" else "Off"),
    "Buffering" to BUF_NAMES[bufIdx],
    "Sleep Timer" to (if (sleepMin <= 0) "Off" else "$sleepMin min"),
    "Playlist Refresh" to (if (plDays <= 0) "Manual only" else if (plDays == 1) "Every day" else "Every $plDays days"),
    "Guide Refresh" to (if (epgHours <= 0) "Manual only" else "Every $epgHours hours"),
    "Guide Length" to "$epgDaysN days",
    "Update EPG Now" to "",
    "Favorites Sort" to FAV_SORTS[favSort],
    "Within Groups" to FAV_INNER[favInner],
    "Reorder Groups" to "",
    "Remote Buttons" to "",
    "App Update" to when (updState) { 1 -> "Checking..."; 2 -> "Up to date"; 3 -> "$updTag available"; 4 -> "Downloading $updPct%"; 5 -> "Ready to install"; 6 -> "Failed"; else -> "" },
    "Error Log" to (if (errLog.isEmpty()) "Empty" else "${errLog.size} entries"),
    "About" to "",
    "Language" to APP_LANGUAGE_NAMES[APP_LANGUAGES.indexOf(appLang()).coerceAtLeast(0)]).map { tr(it.first) to it.second }

// icon in the little square at the start of each row
val SETTING_ICONS = listOf("palette", "text", "leaf", "blur", "layers", "gauge", "moon", "refresh", "refresh", "cal", "down", "star", "star", "sliders", "remote", "down", "bug", "info", "globe")

// Settings opens on these categories (Apple TV style, nothing to scroll); OK opens one, BACK comes back.
// rows = indices into settingsItems. Remote Buttons has one row: it opens its own page straight away.
class SetCat(val name: String, val icon: String, val rows: List<Int>, val desc: String)
val SET_CATS = listOf(
    SetCat("Remote Buttons", "remote", listOf(14), "Choose what each button on the remote does while watching"),
    SetCat("Appearance", "palette", listOf(0, 1, 2, 3, 4), "Theme, text size, decorations, blur and transparency"),
    SetCat("Playback", "gauge", listOf(5, 6), "Buffering and the sleep timer"),
    SetCat("Playlists & TV Guide", "cal", listOf(7, 8, 9, 10), "When playlists and the TV guide update, and how many days of programmes to keep"),
    SetCat("Favorites", "star", listOf(11, 12, 13), "How favorites are sorted and grouped"),
    SetCat("App", "info", listOf(15, 16, 17, 18), "Updates, the error log, language and About LiteTV"))
// the value shown on a category's row: its most useful setting
fun MainActivity.catValue(k: Int): String { val s = settingsItems(); return when (k) {
    1 -> s[0].second + " · " + s[1].second; 2 -> s[5].second; 3 -> s[7].second; 4 -> s[11].second; 5 -> s[15].second.ifEmpty { verLabel }; else -> "" } }

// the explanation of the selected row (shown in the footer)
fun MainActivity.settingDesc(i: Int): String = when (i) {
    0 -> "Colour of the highlights. Christmas, Halloween and New Year also colour the menus"
    1 -> "Size of the text on the TV screens"
    2 -> "Holiday icons next to the selected row" + season().let { if (it != 0) ". Today: " + seasonName(it) else "" }
    3 -> if (android.os.Build.VERSION.SDK_INT < 24) "This TV is too old to copy the video picture (needs Android 7)"
         else if (!seeThru) "Turn Transparency on to use the blur"
         else "Blurs the picture behind menus, like Apple TV. Turn it off if the TV feels slow. Off by default on TVs with 1 GB of memory or less"
    4 -> "See the picture through the menus. Off = solid menus, lighter on slow TVs"
    5 -> if (bufIdx == 0) "Channels start quickly. Best for most connections (applies when you leave Settings)" else "Channels take a moment longer to start but cope better with weak Wi-Fi (applies when you leave Settings)"
    6 -> "Closes the app after this time (a warning shows first)"
    7 -> "How often the playlists are downloaded again"
    8 -> "How often the TV guide updates itself"
    9 -> "How many days of programmes to keep"
    10 -> epgStatus()
    11 -> when (favSort) {
        0 -> "Grouped by category, in the order you choose"
        1 -> "In the order you added them"
        2 -> "By channel number, playlist by playlist"
        3 -> "Alphabetical, A to Z"
        else -> "Reverse alphabetical, Z to A"
    }
    12 -> if (favSort == 0) "Order of the channels inside each group" else "Only used with Custom groups"
    13 -> if (favSort == 0) "Move the favorite groups up or down" else "Only used with Custom groups"
    14 -> "Choose what the remote's buttons do while watching"
    16 -> "Recent problems since the app started"
    17 -> "Version, who made LiteTV, the source code and how to support it"
    18 -> "Choose the app language"
    else -> when (updState) {
        1 -> "Contacting GitHub..."
        2 -> "You have the latest version. OK checks again"
        3 -> "OK downloads it"
        4 -> "Please wait, this can take a minute"
        5 -> "OK installs it, Android asks you to confirm"
        6 -> "$updErr. OK tries again"
        else -> "Looks for a newer version by itself; OK checks now"
    }
}

// "Within groups" and "Reorder groups" only apply to the Custom groups sort; blur needs Android 7
fun MainActivity.settingEnabled(i: Int): Boolean = when (i) { 12, 13 -> favSort == 0; 3 -> seeThru && android.os.Build.VERSION.SDK_INT >= 24; else -> true }

// d = -1 (LEFT) or +1 (RIGHT / OK)
fun MainActivity.settingAct(i: Int, d: Int) {
    if (!settingEnabled(i)) return   // greyed-out rows (Blur with Transparency off, old Android) do nothing
    when (i) {
        0 -> if (d > 0) ui.openThemes()
        1 -> { fontIdx = (fontIdx + d + FONT_NAMES.size) % FONT_NAMES.size; prefs.edit().putInt("fontSize", fontIdx).apply() }
        2 -> { seasonOn = !seasonOn; prefs.edit().putBoolean("season", seasonOn).apply() }
        3 -> setBlur(!blurOn)
        4 -> toggleSeeThru(!seeThru)
        5 -> { bufIdx = (bufIdx + d + BUF_NAMES.size) % BUF_NAMES.size; prefs.edit().putInt("buf", bufIdx).apply(); bufDirty = true }
        6 -> { val k = SLEEP_OPTS.indexOf(sleepMin).let { if (it < 0) 0 else it }; setSleep(SLEEP_OPTS[(k + d + SLEEP_OPTS.size) % SLEEP_OPTS.size]) }
        7 -> { val k = PL_OPTS.indexOf(plDays).let { if (it < 0) 3 else it }; plDays = PL_OPTS[(k + d + PL_OPTS.size) % PL_OPTS.size]; prefs.edit().putInt("plD", plDays).apply() }
        8 -> {
            val k = REFRESH_OPTS.indexOf(epgHours).let { if (it < 0) 2 else it }
            epgHours = REFRESH_OPTS[(k + d + REFRESH_OPTS.size) % REFRESH_OPTS.size]; prefs.edit().putInt("epgH", epgHours).apply()
        }
        9 -> {
            val k = DAYS_OPTS.indexOf(epgDaysN).let { if (it < 0) 3 else it }
            epgDaysN = DAYS_OPTS[(k + d + DAYS_OPTS.size) % DAYS_OPTS.size]; prefs.edit().putInt("epgD", epgDaysN).apply(); daysDirty = true
        }
        10 -> if (d > 0) { if (epgJobs.get() > 0) flash("EPG is already updating") else checkEpg(true) }
        11 -> { favSort = (favSort + d + FAV_SORTS.size) % FAV_SORTS.size; prefs.edit().putInt("favSort", favSort).apply(); applyFavSort() }
        12 -> if (favSort == 0) { favInner = (favInner + d + FAV_INNER.size) % FAV_INNER.size; prefs.edit().putInt("favInner", favInner).apply(); applyFavSort() }
        13 -> if (favSort == 0 && d > 0) ui.openFavGroups()
        14 -> if (d > 0) ui.openKeys()
        15 -> if (d > 0) when (updState) { 3 -> downloadUpdate(); 5 -> installUpdate(); 1, 4 -> {}; else -> checkUpdate() }
        16 -> if (d > 0) ui.openLog()
        17 -> if (d > 0) ui.openAbout()
        18 -> {
            val k = APP_LANGUAGES.indexOf(appLang()).let { if (it < 0) 2 else it }
            prefs.edit().putString("appLanguage", APP_LANGUAGES[(k + d + APP_LANGUAGES.size) % APP_LANGUAGES.size]).apply()
            ui.invalidate()
        }
    }
}

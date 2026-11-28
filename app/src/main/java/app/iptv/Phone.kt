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

// the phone web page (QR code): playlists, shared EPGs, favorites order, backup / restore, and the tiny HTTP server behind it
fun MainActivity.localIp(): String? {
    try { for (n in java.net.NetworkInterface.getNetworkInterfaces()) for (a in n.inetAddresses)
        if (!a.isLoopbackAddress && a is java.net.Inet4Address) return a.hostAddress } catch (e: Exception) {}
    return null
}

fun MainActivity.qr(s: String, n: Int = 360): android.graphics.Bitmap {
    val m = com.google.zxing.qrcode.QRCodeWriter().encode(s, com.google.zxing.BarcodeFormat.QR_CODE, n, n)
    val bmp = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.RGB_565)
    for (x in 0 until n) for (y in 0 until n) bmp.setPixel(x, y, if (m[x, y]) -16777216 else -1)
    return bmp
}

fun MainActivity.esc(s: String) = s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;")

// the phone pages: iOS dark style, neutral like the TV menus (white for the main button); the only colour is the logo
const val LOGO_INNER = """<defs><linearGradient id=lbg x1=0 y1=0 x2=0 y2=1><stop offset=0 stop-color='#3A3A3F'/><stop offset=1 stop-color='#141416'/></linearGradient><linearGradient id=ltr x1=0 y1=0 x2=1 y2=1><stop offset=0 stop-color='#D08CFF'/><stop offset=1 stop-color='#9B30F0'/></linearGradient></defs><rect width='100' height='100' rx='22' fill='url(#lbg)'/><rect x='27' y='26' width='14' height='50' rx='7' fill='#fff'/><rect x='27' y='62' width='48' height='14' rx='7' fill='#fff'/><path d='M50 29 L72 42 L50 55 Z' fill='url(#ltr)' stroke='url(#ltr)' stroke-width='5' stroke-linejoin='round'/>"""
val logoSvg = "<svg class=logo viewBox='0 0 100 100' xmlns='http://www.w3.org/2000/svg'>$LOGO_INNER</svg>"
val iconLink = "<link rel=icon href=\"data:image/svg+xml," + java.net.URLEncoder.encode("<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 100 100'>$LOGO_INNER</svg>", "UTF-8").replace("+", "%20") + "\">"
const val css = """<style>
:root{color-scheme:dark;--bg:#080910;--card:rgba(24,27,42,.92);--field:#171b2b;--sec:#aeb8d0;--ter:#71809e;--fill:rgba(130,145,190,.16);--sep:rgba(150,170,220,.18);--accent:#a66cff;--accent2:#55c7ff}
body{font-family:-apple-system,system-ui,"Segoe UI",Roboto,sans-serif;background:radial-gradient(ellipse at 12% 0%,rgba(102,75,190,.22),transparent 42%),radial-gradient(ellipse at 100% 30%,rgba(36,142,190,.13),transparent 38%),var(--bg);color:#f7f8ff;max-width:760px;margin:0 auto;padding:28px 16px 56px;-webkit-font-smoothing:antialiased;min-height:100vh}
.hd{display:flex;align-items:center;margin-bottom:18px;padding:4px 2px}
.logo{width:52px;height:52px;margin-right:14px;flex:none;border-radius:12px;box-shadow:0 0 0 1px rgba(255,255,255,.1)}
h2{margin:0;font-size:30px;font-weight:700;letter-spacing:-.02em}
h2 span{color:var(--sec);font-weight:600}
a{color:#fff;text-decoration:none;font-weight:600}
p{line-height:1.4}
.sub{color:var(--sec)}
.seg{display:flex;gap:5px;background:rgba(28,33,52,.78);border:1px solid var(--sep);border-radius:15px;padding:5px;margin:8px 0 20px;backdrop-filter:blur(18px);box-shadow:0 10px 30px rgba(0,0,0,.2)}
.seg a,.seg span{flex:1;text-align:center;padding:9px 6px;border-radius:8px;font-size:15px;font-weight:600;color:#fff}
.seg span.on{background:linear-gradient(120deg,var(--accent),#687dff);box-shadow:0 5px 18px rgba(137,102,255,.3);color:#fff}
.msg{background:var(--card);color:#fff;padding:12px 16px;border-radius:12px;font-weight:600;box-shadow:inset 0 0 0 1px var(--sep)}
.card{background:linear-gradient(145deg,rgba(30,35,55,.96),rgba(18,21,34,.96));border:1px solid var(--sep);border-radius:18px;padding:18px;margin:14px 0;box-shadow:0 12px 32px rgba(0,0,0,.22)}
.card.drag{outline:2px solid #fff}
.card button.r{margin-top:10px;color:#FF453A}
.top{display:flex;align-items:center;justify-content:space-between;margin-bottom:6px}
.hdl{font-size:26px;line-height:1;padding:6px 16px 6px 2px;touch-action:none;cursor:grab;user-select:none;-webkit-user-select:none;color:var(--ter)}
button.a{padding:7px 14px;margin-left:8px;font-size:15px}
input:not([type=checkbox]):not([type=hidden]){width:100%;box-sizing:border-box;font-size:16px;margin:6px 0;padding:14px 15px;background:rgba(10,14,27,.78);color:#fff;border:1px solid rgba(160,180,230,.13);border-radius:12px;outline:none;transition:border-color .18s,box-shadow .18s}
input:not([type=checkbox]):not([type=hidden]):focus{border-color:var(--accent);box-shadow:0 0 0 3px rgba(166,108,255,.14)}
input::placeholder{color:var(--ter)}
input[type=checkbox]{accent-color:#fff;width:20px;height:20px;vertical-align:middle;margin-right:10px}
label{display:block;margin:10px 0}
button{font-size:15px;font-weight:650;padding:12px 20px;border:1px solid var(--sep);border-radius:12px;background:rgba(120,135,180,.14);color:#fff;font-family:inherit;cursor:pointer;transition:transform .15s,background .15s}
button.p{background:linear-gradient(120deg,#b98aff,#7a8cff);border:0;color:#080910;box-shadow:0 7px 20px rgba(135,108,255,.22)}
.ov{position:fixed;left:0;top:0;right:0;bottom:0;background:rgba(0,0,0,.55);display:flex;align-items:center;justify-content:center;padding:20px;z-index:9;-webkit-backdrop-filter:blur(24px) saturate(1.6);backdrop-filter:blur(24px) saturate(1.6)}
.btn{display:inline-block;font-size:17px;font-weight:600;padding:12px 22px;border-radius:12px;background:var(--fill);color:#fff;margin:6px 0}
.dlg{background:rgba(25,29,45,.97);border:1px solid var(--sep);border-radius:18px;padding:24px;max-width:420px;width:100%;box-shadow:0 20px 60px rgba(0,0,0,.4)}
.dlg h3{margin:0 0 10px;font-size:20px;font-weight:600}
.dlg .row{display:flex;justify-content:flex-end;margin-top:20px}
.dlg .row button{margin-left:12px}
</style>"""


// Phone web UI follows the language selected in MifaTV Settings.
fun MainActivity.phoneLocalize(html: String): String {
    val lang = appLang()
    if (lang == "en") return html
    val dict = when (lang) {
        "ru" -> mapOf(
            "Playlists" to "Плейлисты", "Shared EPGs" to "Общие EPG", "Favorites" to "Избранное",
            "Add playlist" to "Добавить плейлист", "Save" to "Сохранить", "Backup" to "Резервная копия",
            "Playlists, EPGs and favorites in one file. Download it here, then restore it on your other TVs. Restoring replaces the lists on that TV." to "Плейлисты, EPG и избранное в одном файле. Скачайте файл и восстановите его на другом телевизоре. Восстановление заменит списки на этом ТВ.",
            "Download backup" to "Скачать копию", "Choose a backup file first." to "Сначала выберите файл резервной копии.",
            "Restore from file" to "Восстановить из файла", "Restore backup?" to "Восстановить копию?",
            "This replaces the playlists, EPGs and favorites on this TV with the ones in the file." to "Плейлисты, EPG и избранное на этом ТВ будут заменены данными из файла.",
            "Restore" to "Восстановить", "Cancel" to "Отмена", "Remove" to "Удалить",
            "Name" to "Название", "M3U URL" to "Ссылка M3U", "Xtream Codes" to "Xtream Codes",
            "Server URL (http://host:port)" to "Адрес сервера (http://host:port)", "Username" to "Имя пользователя",
            "Password" to "Пароль", "EPG URL for this playlist (optional)" to "Ссылка EPG для этого плейлиста (необязательно)",
            "EPG name" to "Название EPG", "XMLTV URL (.xml or .gz)" to "Ссылка XMLTV (.xml или .gz)",
            "Apply to all playlists" to "Применить ко всем плейлистам", "Or only these:" to "Или только к выбранным:",
            "Add shared EPG" to "Добавить общий EPG", "Saved. Loading on TV..." to "Сохранено. Загрузка на ТВ...",
            "Saved. EPG updating on TV..." to "Сохранено. EPG обновляется на ТВ...",
            "Saved on TV" to "Сохранено на ТВ", "Could not reach the TV" to "Нет связи с телевизором",
            "Top" to "Вверх", "channel" to "канал", "channels" to "каналов",
            "No favorites yet. Add channels on the TV with \"Add to favorites\"." to "Избранного пока нет. Добавьте каналы на ТВ через «Добавить в избранное».",
            "Drag a group by the handle, or use Top / the arrows. The TV updates as soon as you let go. Top of this list = lowest channel numbers." to "Перетаскивайте группы за значок или используйте кнопки. ТВ обновится сразу после отпускания. Вверху списка — каналы с наименьшими номерами.",
            "The TV sorts favorites by " to "ТВ сортирует избранное по ", " right now. This order is saved, but it is only used when Favorites sort is Custom groups (TV: OK, Settings)." to ". Порядок сохранён, но используется только при сортировке «Свои группы» (ТВ: OK, Настройки).",
            "Enter Server URL, Username and Password for every Xtream playlist." to "Введите адрес сервера, имя пользователя и пароль для каждого плейлиста Xtream.",
            "Xtream login is converted to the provider's standard M3U and XMLTV endpoints. Credentials are stored in this TV's playlist URL and included in backup files." to "Вход Xtream преобразуется в стандартные адреса M3U и XMLTV провайдера. Данные сохраняются в ссылке плейлиста этого ТВ и включаются в резервную копию.",
            "A shared EPG is added once and can be applied to all playlists or only some of them. An EPG that belongs to a single playlist is set on the playlists page. A playlist with no EPG at all uses the one in its M3U header, if it has one." to "Общий EPG добавляется один раз и применяется ко всем или выбранным плейлистам. EPG для одного плейлиста задаётся на странице плейлистов. Если EPG не указан, используется адрес из заголовка M3U, если он есть.",
            "Drag a group by the handle" to "Перетаскивайте группу за значок"
        )
        "tg" -> mapOf(
            "Playlists" to "Плейлистҳо", "Shared EPGs" to "EPG-и умумӣ", "Favorites" to "Дӯстдоштаҳо",
            "Add playlist" to "Иловаи плейлист", "Save" to "Сабт кардан", "Backup" to "Нусхаи эҳтиётӣ",
            "Playlists, EPGs and favorites in one file. Download it here, then restore it on your other TVs. Restoring replaces the lists on that TV." to "Плейлистҳо, EPG ва дӯстдоштаҳо дар як файл. Файлро гиред ва дар телевизори дигар барқарор кунед. Барқароркунӣ рӯйхатҳоро иваз мекунад.",
            "Download backup" to "Гирифтани нусха", "Choose a backup file first." to "Аввал файли нусхаро интихоб кунед.",
            "Restore from file" to "Барқарор аз файл", "Restore backup?" to "Нусхаро барқарор мекунед?",
            "This replaces the playlists, EPGs and favorites on this TV with the ones in the file." to "Плейлистҳо, EPG ва дӯстдоштаҳои телевизор бо маълумоти файл иваз мешаванд.",
            "Restore" to "Барқарор кардан", "Cancel" to "Бекор кардан", "Remove" to "Нест кардан",
            "Name" to "Ном", "M3U URL" to "Суроғаи M3U", "Xtream Codes" to "Xtream Codes",
            "Server URL (http://host:port)" to "Суроғаи сервер (http://host:port)", "Username" to "Логин",
            "Password" to "Парол", "EPG URL for this playlist (optional)" to "Суроғаи EPG барои ин плейлист (ихтиёрӣ)",
            "EPG name" to "Номи EPG", "XMLTV URL (.xml or .gz)" to "Суроғаи XMLTV (.xml ё .gz)",
            "Apply to all playlists" to "Ба ҳамаи плейлистҳо татбиқ шавад", "Or only these:" to "Ё танҳо ба инҳо:",
            "Add shared EPG" to "Иловаи EPG-и умумӣ", "Saved. Loading on TV..." to "Сабт шуд. Дар ТВ бор шуда истодааст...",
            "Saved. EPG updating on TV..." to "Сабт шуд. EPG дар ТВ нав мешавад...",
            "Saved on TV" to "Дар ТВ сабт шуд", "Could not reach the TV" to "Ба телевизор пайваст шуда нашуд",
            "Top" to "Боло", "channel" to "канал", "channels" to "канал",
            "No favorites yet. Add channels on the TV with \"Add to favorites\"." to "Ҳоло дӯстдошта нест. Аз телевизор бо «Илова ба дӯстдоштаҳо» канал илова кунед.",
            "Drag a group by the handle, or use Top / the arrows. The TV updates as soon as you let go. Top of this list = lowest channel numbers." to "Гурӯҳро бо нишона кашед ё тугмаҳои тирчаро истифода баред. ТВ баъди раҳо кардан нав мешавад. Болои рӯйхат — рақамҳои хурдтар.",
            "The TV sorts favorites by " to "ТВ дӯстдоштаҳоро бо тартиби ", " right now. This order is saved, but it is only used when Favorites sort is Custom groups (TV: OK, Settings)." to " ҷудо мекунад. Ин тартиб сабт мешавад ва ҳангоми гурӯҳбандии фармоишӣ истифода мешавад.",
            "Enter Server URL, Username and Password for every Xtream playlist." to "Барои ҳар плейлисти Xtream суроғаи сервер, логин ва паролро ворид кунед.",
            "Xtream login is converted to the provider's standard M3U and XMLTV endpoints. Credentials are stored in this TV's playlist URL and included in backup files." to "Вуруди Xtream ба суроғаҳои стандартии M3U ва XMLTV табдил меёбад. Маълумот дар URL-и плейлист ва нусхаи эҳтиётӣ нигоҳ дошта мешавад.",
            "A shared EPG is added once and can be applied to all playlists or only some of them. An EPG that belongs to a single playlist is set on the playlists page. A playlist with no EPG at all uses the one in its M3U header, if it has one." to "EPG-и умумиро як бор илова карда, ба ҳамаи плейлистҳо ё танҳо баъзеашон пайваст кардан мумкин аст. EPG-и алоҳида дар саҳифаи плейлистҳо гузошта мешавад. Агар EPG набошад, суроғаи дохили сарлавҳаи M3U истифода мешавад.",
            "Drag a group by the handle" to "Гурӯҳро бо нишона кашед"
        )
        "zh" -> mapOf(
            "Playlists" to "播放列表", "Shared EPGs" to "共享 EPG", "Favorites" to "收藏夹",
            "Add playlist" to "添加播放列表", "Save" to "保存", "Backup" to "备份",
            "Playlists, EPGs and favorites in one file. Download it here, then restore it on your other TVs. Restoring replaces the lists on that TV." to "播放列表、EPG 和收藏内容保存在一个文件中。下载后可在其他电视上恢复。恢复会替换该电视上的列表。",
            "Download backup" to "下载备份", "Choose a backup file first." to "请先选择备份文件。",
            "Restore from file" to "从文件恢复", "Restore backup?" to "恢复备份？",
            "This replaces the playlists, EPGs and favorites on this TV with the ones in the file." to "此操作将用文件中的内容替换电视上的播放列表、EPG 和收藏夹。",
            "Restore" to "恢复", "Cancel" to "取消", "Remove" to "删除",
            "Name" to "名称", "M3U URL" to "M3U 地址", "Xtream Codes" to "Xtream Codes",
            "Server URL (http://host:port)" to "服务器地址 (http://host:port)", "Username" to "用户名",
            "Password" to "密码", "EPG URL for this playlist (optional)" to "此播放列表的 EPG 地址（可选）",
            "EPG name" to "EPG 名称", "XMLTV URL (.xml or .gz)" to "XMLTV 地址（.xml 或 .gz）",
            "Apply to all playlists" to "应用到所有播放列表", "Or only these:" to "或仅应用到以下列表：",
            "Add shared EPG" to "添加共享 EPG", "Saved. Loading on TV..." to "已保存，正在电视上加载...",
            "Saved. EPG updating on TV..." to "已保存，正在电视上更新 EPG...",
            "Saved on TV" to "已在电视上保存", "Could not reach the TV" to "无法连接电视",
            "Top" to "置顶", "channel" to "频道", "channels" to "个频道",
            "No favorites yet. Add channels on the TV with \"Add to favorites\"." to "暂无收藏。请在电视上选择“添加到收藏夹”。",
            "Drag a group by the handle, or use Top / the arrows. The TV updates as soon as you let go. Top of this list = lowest channel numbers." to "拖动手柄调整分组，或使用置顶/箭头。松开后电视立即更新。列表顶部为频道编号最小的项目。",
            "Enter Server URL, Username and Password for every Xtream playlist." to "请为每个 Xtream 播放列表填写服务器地址、用户名和密码。",
            "Xtream login is converted to the provider's standard M3U and XMLTV endpoints. Credentials are stored in this TV's playlist URL and included in backup files." to "Xtream 登录信息将转换为服务商标准 M3U 和 XMLTV 地址。凭据保存在电视播放列表地址及备份文件中。",
            "A shared EPG is added once and can be applied to all playlists or only some of them. An EPG that belongs to a single playlist is set on the playlists page. A playlist with no EPG at all uses the one in its M3U header, if it has one." to "共享 EPG 添加一次即可应用于全部或部分播放列表。单个播放列表的 EPG 在播放列表页面设置。若未设置 EPG，则使用 M3U 文件头中提供的地址（如有）。",
            "Drag a group by the handle" to "拖动分组手柄"
        )
        else -> emptyMap()
    }
    var out = html
    dict.entries.sortedByDescending { it.key.length }.forEach { (a,b) -> out = out.replace(a,b) }
    // If the language is changed on the TV while the phone page is open, refresh
    // the page automatically so every label follows the newly selected language.
    return out + "<script>(function(){var lang='" + lang + "';setInterval(function(){fetch('/lang',{cache:'no-store'}).then(function(r){return r.text()}).then(function(v){if(v!==lang)location.reload()}).catch(function(){});},3000)})();</script>"
}

// the three phone pages as an iOS segmented control under the logo; the page you are on is the raised white segment
fun tabs(cur: Int) = "<nav class=seg>" + listOf("/" to "Playlists", "/epg" to "Shared EPGs", "/favs" to "Favorites").mapIndexed { i, (u, n) ->
    if (i == cur) "<span class=on>$n</span>" else "<a href=$u>$n</a>" }.joinToString("") + "</nav>"

// confirmation popup in the app's style (used before a card is removed)
val askJs = """<script>
function ask(title,text,yes,lab){var o=document.createElement('div');o.className='ov';
o.innerHTML='<div class=dlg><h3></h3><p class=sub></p><div class=row><button type=button>Cancel</button><button type=button class=p>Remove</button></div></div>';
o.querySelector('h3').textContent=title;o.querySelector('p').textContent=text;
var b=o.getElementsByTagName('button');b[1].textContent=lab||'Remove';b[0].onclick=function(){o.remove()};b[1].onclick=function(){o.remove();yes()};
document.body.appendChild(o)}
function del(b){var d=b.closest('.card'),n=d.getElementsByTagName('input')[1].value.trim();
ask('Remove '+(n||'this item')+'?','It is removed when you press Save.',function(){d.remove()})}
</script>""".let { phoneLocalize(it) }

fun MainActivity.page(msg: String?): String {
    val json = JSONArray().apply {
        sources.forEach { sc ->
            put(JSONObject().put("i", sc.id).put("n", sc.name).put("m", sc.m3u)
                .put("e", epgs.firstOrNull { e -> e.owner == sc.id }?.url ?: ""))
        }
    }.toString().replace("</", "<\\/")
    return """<!doctype html><meta name=viewport content='width=device-width,initial-scale=1'><meta name=color-scheme content=dark><title>MifaTV playlists</title>$iconLink
$css
<style>
.kind{display:flex;gap:8px;margin:8px 0 12px}.kind button{flex:1}.kind .chosen{background:#fff;color:#000}
.xtfields{display:none}.hint{font-size:13px;color:var(--sec);line-height:1.45;margin:8px 0}
</style>
<body><div class=hd>$logoSvg<h2>MifaTV</h2></div>${tabs(0)}${if (msg != null) "<p class=msg>$msg</p>" else ""}
<form method=post id=playlistForm><div id=rows></div>
<button type=button onclick="add({})">+ Add playlist</button>
<button class=p style='margin-left:12px'>Save</button></form>
<div class=card><b>Backup</b>
<p class=sub>Playlists, EPGs and favorites in one file. Download it here, then restore it on your other TVs. Restoring replaces the lists on that TV.</p>
<p id=bm class=msg style='display:none'></p>
<a class=btn href=/backup download=mifatv-backup.json>Download backup</a>
<input type=file id=bf accept='.json,application/json'>
<button type=button class=p onclick="restore()">Restore from file</button></div>
$askJs
<script>
function restore(){var f=document.getElementById('bf').files[0],m=document.getElementById('bm');
if(!f){m.style.display='block';m.textContent='Choose a backup file first.';return}
ask('Restore backup?','This replaces the playlists, EPGs and favorites on this TV with the ones in the file.',function(){
var r=new FileReader();r.onload=function(){fetch('/restore',{method:'POST',body:r.result}).then(function(x){return x.text()}).then(function(t){if(t=='ok')location.href='/?restored=1';else{m.style.display='block';m.textContent=t}}).catch(function(){m.style.display='block';m.textContent='Upload failed'})};r.readAsText(f)},'Restore')}
function mv(b,dir){var d=b.closest('.card'),r=d.parentNode;if(dir<0&&d.previousElementSibling)r.insertBefore(d,d.previousElementSibling);else if(dir>0&&d.nextElementSibling)r.insertBefore(d.nextElementSibling,d)}
function drag(ev,d){ev.preventDefault();var h=ev.target;h.setPointerCapture(ev.pointerId);d.classList.add('drag');
h.onpointermove=function(e){var r=d.parentNode,p=d.previousElementSibling,n=d.nextElementSibling;
if(e.clientY<60)scrollBy(0,-12);if(e.clientY>innerHeight-60)scrollBy(0,12);
if(p){var b=p.getBoundingClientRect();if(e.clientY<b.top+b.height/2)r.insertBefore(d,p)}
if(n){var c=n.getBoundingClientRect();if(e.clientY>c.top+c.height/2)r.insertBefore(n,d)}};
h.onpointerup=h.onpointercancel=function(){d.classList.remove('drag');h.onpointermove=null}}
function toggleKind(d){var x=d.querySelector('.xtfields'),m=d.querySelector('.m3uField'),is=d.querySelector('.mode').value==='xtream';x.style.display=is?'block':'none';m.style.display=is?'none':'block'}
function parseXtream(m){try{var u=new URL(m);if(!/get\.php$/i.test(u.pathname))return null;
var user=u.searchParams.get('username'),pass=u.searchParams.get('password');if(!user||!pass)return null;
var base=u.origin+u.pathname.replace(/\/get\.php$/i,'');return {base:base,user:user,pass:pass}}catch(e){return null}}
function add(s){var d=document.createElement('div');d.className='card';
d.innerHTML='<div class=top><span class=hdl>&#9776;</span><span><button type=button class=a onclick="mv(this,-1)">&#9650;</button><button type=button class=a onclick="mv(this,1)">&#9660;</button></span></div>'+
'<input type=hidden name=i><input name=n placeholder="Name">'+
'<div class=kind><button type=button class=chosen data-kind=m3u>M3U URL</button><button type=button data-kind=xtream>Xtream Codes</button></div>'+
'<select class=mode style="display:none"><option value=m3u>M3U</option><option value=xtream>Xtream</option></select>'+
'<div class=m3uField><input class=m3uInput placeholder="M3U URL"></div>'+
'<div class=xtfields><input class=server placeholder="Server URL (http://host:port)"><input class=user placeholder="Username"><input class=pass type=password placeholder="Password"></div>'+
'<input name=e placeholder="EPG URL for this playlist (optional)">'+
'<p class=hint>Xtream login is converted to the provider\'s standard M3U and XMLTV endpoints. Credentials are stored in this TV\'s playlist URL and included in backup files.</p>'+
'<button type=button class=r onclick="del(this)">Remove</button>';
var i=d.querySelector('input[name=i]'),n=d.querySelector('input[name=n]'),m=d.querySelector('.m3uInput'),e=d.querySelector('input[name=e]');
i.value=s.i||'';n.value=s.n||'';m.value=s.m||'';e.value=s.e||'';
var x=parseXtream(s.m||'');if(x){d.querySelector('.mode').value='xtream';d.querySelector('.server').value=x.base;d.querySelector('.user').value=x.user;d.querySelector('.pass').value=x.pass}
d.querySelectorAll('.kind button').forEach(function(b){b.onclick=function(){d.querySelector('.mode').value=b.dataset.kind;d.querySelectorAll('.kind button').forEach(function(q){q.classList.toggle('chosen',q===b)});toggleKind(d)}});
toggleKind(d);
var h=d.querySelector('.hdl');h.onpointerdown=function(ev){drag(ev,d)};
document.getElementById('rows').appendChild(d)}
document.getElementById('playlistForm').addEventListener('submit',function(ev){
var cards=document.querySelectorAll('#rows>.card');
for(var j=0;j<cards.length;j++){var d=cards[j];if(d.querySelector('.mode').value!=='xtream'){d.querySelector('input[name=m]')?.remove();var inp=document.createElement('input');inp.type='hidden';inp.name='m';inp.value=d.querySelector('.m3uInput').value.trim();d.appendChild(inp);continue}
var base=d.querySelector('.server').value.trim().replace(/\/+$/,'');
var user=d.querySelector('.user').value.trim(),pass=d.querySelector('.pass').value;
if(!base||!user||!pass){ev.preventDefault();alert('Enter Server URL, Username and Password for every Xtream playlist.');return}
base=base.replace(/\/(player_api\.php|get\.php|xmltv\.php)$/i,'');
var ep=new URLSearchParams({username:user,password:pass,type:'m3u_plus',output:'ts'});
var url=base+'/get.php?'+ep.toString();
var mi=document.createElement('input');mi.type='hidden';mi.name='m';mi.value=url;d.appendChild(mi);
if(!d.querySelector('input[name=e]').value.trim()){d.querySelector('input[name=e]').value=base+'/xmltv.php?'+new URLSearchParams({username:user,password:pass}).toString()}
}
});
var S=$json;S.forEach(add);if(!S.length)add({})
</script>""".let { phoneLocalize(it) }
}
fun MainActivity.epgPage(msg: String?): String {
    val src = JSONArray().apply { sources.forEach { put(JSONObject().put("i", it.id).put("n", it.name)) } }.toString().replace("</", "<\\/")
    val eg = JSONArray().apply { epgs.filter { it.owner.isEmpty() }.forEach { e -> put(JSONObject().put("i", e.id).put("n", e.name).put("u", e.url).put("all", e.all).put("a", JSONArray(e.srcIds))) } }.toString().replace("</", "<\\/")
    return """<!doctype html><meta name=viewport content='width=device-width,initial-scale=1'><meta name=color-scheme content=dark><title>MifaTV shared EPGs</title>$iconLink
$css<body><div class=hd>$logoSvg<h2>MifaTV</h2></div>${tabs(1)}${if (msg != null) "<p class=msg>$msg</p>" else ""}
<p class=sub>A shared EPG is added once and can be applied to all playlists or only some of them. An EPG that belongs to a single playlist is set on the playlists page. A playlist with no EPG at all uses the one in its M3U header, if it has one.</p>
<form method=post><div id=rows></div>
<button type=button onclick="add({})">+ Add shared EPG</button>
<button class=p style='margin-left:12px'>Save</button></form>
$askJs
<script>
var SRC=$src,EG=$eg,k=0;
function q(t){return (t||'').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/"/g,'&quot;')}
function add(e){var c=k++,d=document.createElement('div');d.className='card';
var h='<input type=hidden name=i_'+c+' value="'+q(e.i)+'"><input name=n_'+c+' placeholder="EPG name" value="'+q(e.n)+'"><input name=u_'+c+' placeholder="XMLTV URL (.xml or .gz)" value="'+q(e.u)+'"><label><input type=checkbox name=all_'+c+(e.all?' checked':'')+'> Apply to all playlists</label><div class=sub>Or only these:</div>';
SRC.forEach(function(s){h+='<label><input type=checkbox name=a_'+c+' value="'+q(s.i)+'"'+((e.a||[]).indexOf(s.i)>=0?' checked':'')+'> '+q(s.n)+'</label>'});
h+='<button type=button class=r onclick="del(this)">Remove</button>';d.innerHTML=h;document.getElementById('rows').appendChild(d)}
EG.forEach(add);if(!EG.length)add({})
</script>""".let { phoneLocalize(it) }
}

// phone page: drag the favorite groups into the order you want; every change is saved on the TV straight away
fun MainActivity.favsPage(): String {
    val raw = favRaw(); val cnt = HashMap<String, Int>(); raw.forEach { c -> val k = favKeyL(c); cnt[k] = (cnt[k] ?: 0) + 1 }
    val g = JSONArray(); favGroupsOrdered(raw).forEach { (k, n) -> g.put(JSONObject().put("k", k).put("n", n).put("c", cnt[k] ?: 0)) }
    val json = g.toString().replace("</", "<\\/")
    val note = if (favSort == 0) "Drag a group by the handle, or use Top / the arrows. The TV updates as soon as you let go. Top of this list = lowest channel numbers."
    else "The TV sorts favorites by ${FAV_SORTS[favSort]} right now. This order is saved, but it is only used when Favorites sort is Custom groups (TV: OK, Settings)."
    return """<!doctype html><meta name=viewport content='width=device-width,initial-scale=1'><meta name=color-scheme content=dark><title>MifaTV favorites order</title>$iconLink
$css<style>.nm{flex:1;font-weight:bold;font-size:18px}.cnt{color:var(--sec);margin-right:12px;font-size:14px}.fix{opacity:.6}.card .top{margin-bottom:0}</style>
<body><div class=hd>$logoSvg<h2>MifaTV</h2></div>${tabs(2)}
<p class=sub>$note</p><p id=ms class=msg style='display:none;position:sticky;top:8px;z-index:5'></p>
<div id=rows></div>
<script>
var G=$json,R=document.getElementById('rows'),M=document.getElementById('ms'),tm;
function keys(){return Array.prototype.map.call(R.children,function(d){return d.dataset.k})}
function say(s){M.style.display='block';M.textContent=s;clearTimeout(tm);tm=setTimeout(function(){M.style.display='none'},1800)}
function save(){fetch('/favs',{method:'POST',body:JSON.stringify(keys())}).then(function(r){return r.text()}).then(function(x){say(x=='ok'?'Saved on TV':x)}).catch(function(){say('Could not reach the TV')})}
function fixed(d){return d.dataset.k=='other'}
function toTop(b){var d=b.closest('.card');if(d!=R.firstElementChild){R.insertBefore(d,R.firstElementChild);save()}}
function up(b){var d=b.closest('.card'),p=d.previousElementSibling;if(p){R.insertBefore(d,p);save()}}
function dn(b){var d=b.closest('.card'),n=d.nextElementSibling;if(n&&!fixed(n)){R.insertBefore(n,d);save()}}
function drag(ev,d){ev.preventDefault();var h=ev.target,b0=keys().join();h.setPointerCapture(ev.pointerId);d.classList.add('drag');
h.onpointermove=function(e){var p=d.previousElementSibling,n=d.nextElementSibling;
if(e.clientY<60)scrollBy(0,-12);if(e.clientY>innerHeight-60)scrollBy(0,12);
if(p){var a=p.getBoundingClientRect();if(e.clientY<a.top+a.height/2)R.insertBefore(d,p)}
if(n&&!fixed(n)){var c=n.getBoundingClientRect();if(e.clientY>c.top+c.height/2)R.insertBefore(n,d)}};
h.onpointerup=h.onpointercancel=function(){d.classList.remove('drag');h.onpointermove=null;if(keys().join()!=b0)save()}}
function add(g){var d=document.createElement('div'),f=g.k=='other';d.className='card'+(f?' fix':'');d.dataset.k=g.k;
d.innerHTML='<div class=top>'+(f?'':'<span class=hdl>&#9776;</span>')+'<span class=nm></span><span class=cnt></span>'+(f?'':'<span><button type=button class=a onclick="toTop(this)">Top</button><button type=button class=a onclick="up(this)">&#9650;</button><button type=button class=a onclick="dn(this)">&#9660;</button></span>')+'</div>';
d.querySelector('.nm').textContent=g.n;d.querySelector('.cnt').textContent=g.c+(g.c==1?' channel':' channels');
var h=d.querySelector('.hdl');if(h)h.onpointerdown=function(ev){drag(ev,d)};R.appendChild(d)}
G.forEach(add);
if(!G.length){var p=document.createElement('p');p.className='sub';p.textContent='No favorites yet. Add channels on the TV with "Add to favorites".';R.appendChild(p)}
</script>"""
}

// the phone sends the new group order as a JSON list of group keys
fun MainActivity.saveFavOrderFromPhone(txt: String): String = try {
    val a = JSONArray(txt); val ks = (0 until a.length()).map { a.getString(it) }
    runOnUiThread { setFavGroupOrder(ks); applyFavSort() }
    "ok"
} catch (e: Exception) { "Could not read the order" }

// backup = playlists + EPGs + favorites (in the order they were added) + favorites sort settings, read from the saved settings (safe to call from the web server thread)
fun MainActivity.backupJson(): String {
    val fv = prefs.getStringSet("favs", emptySet()) ?: emptySet()
    val ord = ArrayList<String>()
    try { val a = JSONArray(prefs.getString("favSeq", "[]")); for (k in 0 until a.length()) { val u = a.getString(k); if (u in fv && u !in ord) ord.add(u) } } catch (e: Exception) {}
    fv.filter { it !in ord }.sorted().forEach { ord.add(it) }
    return JSONObject().put("app", "MifaTV").put("v", 2)
        .put("sources", JSONArray(prefs.getString("srcs", "[]")))
        .put("epgs", JSONArray(prefs.getString("epgs", "[]")))
        .put("favs", JSONArray(ord))
        .put("favSort", prefs.getInt("favSort", 0)).put("favInner", prefs.getInt("favInner", 2))
        .put("favGroups", JSONArray(prefs.getString("favGroups", "[]")))
        .put("hidden", JSONArray((prefs.getStringSet("hidden", emptySet()) ?: emptySet()).sorted()))
        .put("theme2", prefs.getInt("theme2", 0)).put("blur", prefs.getBoolean("blur", defaultBlur()))
        .put("font", prefs.getInt("fontSize", 1)).put("season", prefs.getBoolean("season", true))
        .put("epgH", prefs.getInt("epgH", 12)).put("epgD", prefs.getInt("epgD", 7)).put("plD", prefs.getInt("plD", 7)).put("buf", prefs.getInt("buf", 0))
        .toString(2)
}

// replaces playlists, EPGs and favorites with the ones in a backup file; returns an error text, or null when it worked
fun MainActivity.restoreBackup(txt: String): String? {
    try {
        val o = JSONObject(txt)
        if (o.optString("app") !in listOf("LiteTV", "MifaTV")) return "This is not a MifaTV backup file"
        val sa = o.optJSONArray("sources") ?: return "The file has no playlists"
        val ea = o.optJSONArray("epgs") ?: JSONArray()
        val fa = o.optJSONArray("favs") ?: JSONArray()
        val fv = LinkedHashSet<String>(); for (k in 0 until fa.length()) fv.add(fa.getString(k))
        val ga = o.optJSONArray("favGroups") ?: JSONArray()
        prefs.edit().putString("srcs", sa.toString()).putString("epgs", ea.toString()).putStringSet("favs", HashSet(fv))
            .putString("favSeq", JSONArray(fv.toList()).toString()).putString("favGroups", ga.toString())
            .putInt("favSort", o.optInt("favSort", 0).coerceIn(0, FAV_SORTS.lastIndex)).putInt("favInner", o.optInt("favInner", 2).coerceIn(0, FAV_INNER.lastIndex)).apply()
        // hidden channels and settings (older backup files do not have them: those settings stay as they are)
        val ed = prefs.edit()
        o.optJSONArray("hidden")?.let { ha -> val hs = HashSet<String>(); for (k in 0 until ha.length()) hs.add(ha.getString(k)); ed.putStringSet("hidden", hs) }
        if (o.has("theme2")) ed.putInt("theme2", o.optInt("theme2", 0).coerceIn(0, THEMES.lastIndex))   // older backups have the old theme list: ignored
        if (o.has("blur")) ed.putBoolean("blur", o.optBoolean("blur", defaultBlur()))
        if (o.has("font")) ed.putInt("fontSize", o.optInt("font", 1).coerceIn(0, FONT_NAMES.lastIndex))
        if (o.has("season")) ed.putBoolean("season", o.optBoolean("season", true))
        if (o.has("epgH")) ed.putInt("epgH", o.optInt("epgH", 12))
        if (o.has("epgD")) ed.putInt("epgD", o.optInt("epgD", 7).coerceIn(1, 30))
        if (o.has("plD")) ed.putInt("plD", o.optInt("plD", 7).coerceIn(0, 60))
        if (o.has("buf")) ed.putInt("buf", o.optInt("buf", 0).coerceIn(0, BUF_NAMES.lastIndex))
        ed.apply()
        runOnUiThread {
            val curId = sources.getOrNull(act)?.id
            sources = readSrcs(); epgs = readEpgs(); favs.clear(); favs.addAll(fv); loadFavPrefs()
            hidden.clear(); hidden.addAll(prefs.getStringSet("hidden", emptySet())!!)
            loadTheme(); refreshTheme()
            fontIdx = prefs.getInt("fontSize", 1).coerceIn(0, FONT_NAMES.lastIndex); seasonOn = prefs.getBoolean("season", true)
            epgHours = prefs.getInt("epgH", 12); epgDaysN = prefs.getInt("epgD", 7).coerceIn(1, 30); plDays = prefs.getInt("plD", 7).coerceIn(0, 60)
            val ob = bufIdx; bufIdx = prefs.getInt("buf", 0).coerceIn(0, BUF_NAMES.lastIndex); if (ob != bufIdx) rebuildPlayer()
            act = maxOf(0, sources.indexOfFirst { it.id == curId })
            if (sources.isEmpty()) settings() else activate(act, true)
        }
        return null
    } catch (e: Exception) { return "Could not read the file" }
}

fun MainActivity.startServer() {
    if (srv != null) return
    Thread {
        try {
            val s = java.net.ServerSocket(PORT); srv = s
            while (true) { val c = s.accept(); Thread { handle(c) }.start() }
        } catch (e: Exception) {}
    }.start()
}

fun MainActivity.stopServer() { try { srv?.close() } catch (e: Exception) {}; srv = null }

fun MainActivity.handle(c: java.net.Socket) {
    try {
        c.use {
            c.soTimeout = 5000
            val i = c.getInputStream().buffered()
            fun line(): String {
                val sb = StringBuilder()
                while (true) { val b = i.read(); if (b < 0 || b == '\n'.code) break; if (b != '\r'.code) sb.append(b.toChar()) }
                return sb.toString()
            }
            val req = line(); var len = 0
            while (true) { val h = line(); if (h.isEmpty()) break; if (h.startsWith("Content-Length:", true)) len = h.substring(15).trim().toInt() }
            val out = c.getOutputStream()
            fun send(body: String, type: String = "text/html; charset=utf-8", extra: String = "") {
                val b = body.toByteArray()
                out.write("HTTP/1.1 200 OK\r\nContent-Type: $type\r\n${extra}Content-Length: ${b.size}\r\nConnection: close\r\n\r\n".toByteArray())
                out.write(b); out.flush()
            }
            val path = req.split(" ").getOrElse(1) { "/" }; val epgPg = path.startsWith("/epg")
            if (req.startsWith("POST")) {
                len = minOf(len, 4_000_000); val buf = ByteArray(len); var r = 0
                while (r < len) { val n = i.read(buf, r, len - r); if (n < 0) break; r += n }
                if (path.startsWith("/restore")) { send(restoreBackup(String(buf, 0, r, Charsets.UTF_8)) ?: "ok", "text/plain; charset=utf-8"); return@use }
                if (path.startsWith("/favs")) { send(saveFavOrderFromPhone(String(buf, 0, r, Charsets.UTF_8)), "text/plain; charset=utf-8"); return@use }
                val f = HashMap<String, MutableList<String>>()
                for (kv in String(buf, 0, r).split("&")) {
                    val q = kv.split("=", limit = 2)
                    f.getOrPut(java.net.URLDecoder.decode(q[0], "UTF-8")) { ArrayList() }.add(java.net.URLDecoder.decode(q.getOrElse(1) { "" }, "UTF-8"))
                }
                if (epgPg) {
                    val res = ArrayList<Epg>()
                    for (k in f.keys.filter { it.startsWith("u_") }.map { it.substring(2).toInt() }.sorted()) {
                        val u = (f["u_$k"]?.firstOrNull() ?: "").trim(); if (u.isEmpty()) continue
                        res.add(Epg((f["i_$k"]?.firstOrNull() ?: "").ifEmpty { newId() }, (f["n_$k"]?.firstOrNull() ?: "").trim().ifEmpty { "EPG ${res.size + 1}" },
                            u, f.containsKey("all_$k"), f["a_$k"] ?: emptyList()))
                    }
                    val all = epgs.filter { it.owner.isNotEmpty() } + res
                    saveEpgs(all)
                    runOnUiThread { epgs = all; Thread { cleanCache(); refreshEpgOnly() }.start() }
                    send(epgPage("Saved. EPG updating on TV..."))
                } else {
                    val ns = f["n"] ?: emptyList<String>(); val ms = f["m"] ?: emptyList<String>(); val ids = f["i"] ?: emptyList<String>(); val es = f["e"] ?: emptyList<String>()
                    val res = ArrayList<Src>(); val own = ArrayList<Epg>()
                    for (k in ms.indices) if (ms[k].trim().isNotEmpty()) {
                        val sid = ids.getOrElse(k) { "" }.ifEmpty { newId() }
                        val nm = ns.getOrElse(k) { "" }.trim().ifEmpty { "Source ${res.size + 1}" }
                        res.add(Src(sid, nm, ms[k].trim()))
                        val eu = es.getOrElse(k) { "" }.trim()
                        if (eu.isNotEmpty()) own.add(Epg("o_$sid", "$nm EPG", eu, false, listOf(sid), sid))
                    }
                    val all = epgs.filter { it.owner.isEmpty() } + own
                    saveSrcs(res); saveEpgs(all)
                    runOnUiThread {
                        val curId = sources.getOrNull(act)?.id   // keep the same playlist active if it still exists
                        val oldSources = sources
                        val changedIds = (oldSources.map { it.id } + res.map { it.id }).distinct().filter { id ->
                            oldSources.firstOrNull { it.id == id }?.m3u != res.firstOrNull { it.id == id }?.m3u
                        }
                        // Drop parsed channel memory for removed/edited URLs before the next screen refresh.
                        changedIds.forEach { chCache.remove(it) }
                        sources = res
                        epgs = all
                        act = res.indexOfFirst { it.id == curId }.let { if (it >= 0) it else 0 }
                        if (res.isEmpty()) {
                            chCache.clear()
                            channels = emptyList()
                            shown = emptyList()
                            groups = listOf("★ Favorites", "All")
                            grp = 1
                            searching = false
                            ui.close()
                            cleanCache()
                            settings()
                        } else {
                            activate(act, true)
                        }
                    }
                    send(page("Saved. Loading on TV..."))
                }
            } else if (path.startsWith("/favs")) {
                send(favsPage())
            } else if (path.startsWith("/backup")) {
                send(backupJson(), "application/json; charset=utf-8", "Content-Disposition: attachment; filename=\"mifatv-backup.json\"\r\n")
            } else if (path.startsWith("/lang")) {
                send(appLang(), "text/plain; charset=utf-8")
            } else send(if (epgPg) epgPage(null) else page(if (path.contains("restored")) "Backup restored. Loading on TV..." else null))
        }
    } catch (e: Exception) {}
}

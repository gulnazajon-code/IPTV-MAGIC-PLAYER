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
    val common = when (lang) {
        "ru" -> mapOf("Choose the app language" to "Выберите язык приложения", "Failed" to "Ошибка", "Checking..." to "Проверка...", "Up to date" to "Обновлено", "Empty" to "Пусто", "entries" to "записей", "On" to "Вкл.", "Off" to "Выкл.", "Not available" to "Недоступно", "Manual only" to "Вручную", "Every day" to "Каждый день", "Appearance" to "Внешний вид", "Playback" to "Воспроизведение", "Playlists & TV Guide" to "Плейлисты и телепрограмма", "Favorites" to "Избранное", "App" to "Приложение", "Remote Buttons" to "Кнопки пульта", "Watch" to "Смотреть", "TV Guide" to "Телепрограмма", "Program Info" to "Информация о программе", "Channel Settings" to "Настройки канала", "Add to Favorites" to "В избранное", "Remove from Favorites" to "Убрать из избранного", "Hide Channel" to "Скрыть канал", "Unhide Channel" to "Показать канал", "All" to "Все", "All channels" to "Все каналы", "Search" to "Поиск", "Settings" to "Настройки", "Back" to "Назад", "Cancel" to "Отмена", "Save" to "Сохранить", "Remove" to "Удалить", "OK" to "ОК", "Playlists" to "Плейлисты", "Shared EPGs" to "Общие EPG", "Backup" to "Резервная копия", "Restore from file" to "Восстановить из файла", "Download backup" to "Скачать копию", "Add playlist" to "Добавить плейлист", "Name" to "Название", "M3U URL" to "Ссылка M3U", "EPG URL for this playlist (optional)" to "Ссылка EPG для плейлиста (необязательно)", "Saved. Loading on TV..." to "Сохранено. Загружаем на ТВ...", "Could not open USB file picker" to "Не удалось открыть выбор USB-файла", "Remind me" to "Напомнить", "Reminder set" to "Напоминание установлено", "Reminder removed" to "Напоминание удалено", "No guide data" to "Нет данных программы", "Next" to "Далее", "Paused" to "Пауза", "LIVE" to "ЭФИР", "Channel Up" to "Следующий канал", "Channel Down" to "Предыдущий канал", "Open Main Menu" to "Открыть главное меню", "Audio, subtitles, aspect ratio and audio delay for the channel you are watching." to "Звук, субтитры, формат изображения и задержка звука текущего канала.", "New Year" to "Новый год", "Christmas" to "Рождество", "Halloween" to "Хэллоуин")
        "tg" -> mapOf("Choose the app language" to "Забони барномаро интихоб кунед", "Failed" to "Хато", "Checking..." to "Санҷида истодааст...", "Up to date" to "Навсозӣ шудааст", "Empty" to "Холӣ", "entries" to "сабт", "On" to "Фаъол", "Off" to "Ғайрифаъол", "Not available" to "Дастрас нест", "Manual only" to "Танҳо дастӣ", "Every day" to "Ҳар рӯз", "Appearance" to "Намуди зоҳирӣ", "Playback" to "Пахши видео", "Playlists & TV Guide" to "Плейлистҳо ва барномаи ТВ", "Favorites" to "Дӯстдоштаҳо", "App" to "Барнома", "Remote Buttons" to "Тугмаҳои пулт", "Watch" to "Тамошо", "TV Guide" to "Барномаи ТВ", "Program Info" to "Маълумоти барнома", "Channel Settings" to "Танзимоти канал", "Add to Favorites" to "Илова ба дӯстдоштаҳо", "Remove from Favorites" to "Ҳазф аз дӯстдоштаҳо", "Hide Channel" to "Пинҳон кардани канал", "Unhide Channel" to "Намоиш додани канал", "All" to "Ҳама", "All channels" to "Ҳамаи каналҳо", "Search" to "Ҷустуҷӯ", "Settings" to "Танзимот", "Back" to "Бозгашт", "Cancel" to "Бекор кардан", "Save" to "Сабт кардан", "Remove" to "Ҳазф кардан", "OK" to "Хуб", "Playlists" to "Плейлистҳо", "Shared EPGs" to "EPG-и муштарак", "Backup" to "Нусхаи эҳтиётӣ", "Restore from file" to "Барқарор аз файл", "Download backup" to "Боргирии нусха", "Add playlist" to "Иловаи плейлист", "Name" to "Ном", "M3U URL" to "Суроғаи M3U", "EPG URL for this playlist (optional)" to "Суроғаи EPG (ихтиёрӣ)", "Saved. Loading on TV..." to "Сабт шуд. Дар телевизор бор шуда истодааст...", "Could not open USB file picker" to "Интихоби файли USB кушода нашуд", "Remind me" to "Ёдрас кун", "Reminder set" to "Ёдрас гузошта шуд", "Reminder removed" to "Ёдрас ҳазф шуд", "No guide data" to "Маълумоти барнома нест", "Next" to "Баъдӣ", "Paused" to "Таваққуф", "LIVE" to "ЗИНДА", "Channel Up" to "Канали болоӣ", "Channel Down" to "Канали поёнӣ", "Open Main Menu" to "Кушодани менюи асосӣ", "Audio, subtitles, aspect ratio and audio delay for the channel you are watching." to "Овоз, зернавис, андозаи тасвир ва таъхири овози канали ҳозира.", "New Year" to "Соли нав", "Christmas" to "Иди мавлуд", "Halloween" to "Ҳеллоуин")
        "zh" -> mapOf("Choose the app language" to "选择应用语言", "Failed" to "失败", "Checking..." to "正在检查...", "Up to date" to "已是最新版本", "Empty" to "空", "entries" to "条记录", "On" to "开启", "Off" to "关闭", "Not available" to "不可用", "Manual only" to "仅手动", "Every day" to "每天", "Appearance" to "外观", "Playback" to "播放", "Playlists & TV Guide" to "播放列表和电视节目单", "Favorites" to "收藏", "App" to "应用", "Remote Buttons" to "遥控器按键", "Watch" to "观看", "TV Guide" to "电视节目单", "Program Info" to "节目资讯", "Channel Settings" to "频道设置", "Add to Favorites" to "添加到收藏", "Remove from Favorites" to "从收藏中移除", "Hide Channel" to "隐藏频道", "Unhide Channel" to "显示频道", "All" to "全部", "All channels" to "所有频道", "Search" to "搜索", "Settings" to "设置", "Back" to "返回", "Cancel" to "取消", "Save" to "保存", "Remove" to "删除", "OK" to "确定", "Playlists" to "播放列表", "Shared EPGs" to "共享 EPG", "Backup" to "备份", "Restore from file" to "从文件恢复", "Download backup" to "下载备份", "Add playlist" to "添加播放列表", "Name" to "名称", "M3U URL" to "M3U 地址", "EPG URL for this playlist (optional)" to "此播放列表的 EPG 地址（可选）", "Saved. Loading on TV..." to "已保存，正在电视上加载...", "Could not open USB file picker" to "无法打开 USB 文件选择器", "Remind me" to "提醒我", "Reminder set" to "提醒已设置", "Reminder removed" to "提醒已删除", "No guide data" to "没有节目单数据", "Next" to "下一个", "Paused" to "已暂停", "LIVE" to "直播", "Channel Up" to "上一个频道", "Channel Down" to "下一个频道", "Open Main Menu" to "打开主菜单", "Audio, subtitles, aspect ratio and audio delay for the channel you are watching." to "当前频道的音频、字幕、画面比例和音频延迟。", "New Year" to "新年", "Christmas" to "圣诞节", "Halloween" to "万圣节")
        else -> emptyMap()
    }
    // Additional fixed interface labels used across TV screens, player overlays and dialogs.
    // Channel names, playlist metadata and programme/EPG content are deliberately not translated.
    val extra = when (lang) {
        "ru" -> mapOf(
            "No channels" to "Нет каналов", "Today" to "Сегодня", "Tomorrow" to "Завтра", "Yesterday" to "Вчера",
            "Starting now" to "Начинается сейчас", "Upcoming" to "Скоро", "Ended" to "Завершено", "Starts in" to "Начнётся через",
            "SHOWS ON" to "ПЕРЕДАЧИ", "REMINDER SET" to "НАПОМИНАНИЕ УСТАНОВЛЕНО", "Reminders" to "Напоминания",
            "Now Playing" to "Сейчас играет", "Program" to "Передача", "Info" to "Информация", "Pin" to "Закрепить",
            "Pinned" to "Закреплено", "Only one" to "Только один", "this channel" to "этот канал", "Audio" to "Аудио",
            "Subtitles" to "Субтитры", "Aspect Ratio" to "Соотношение сторон", "Aspect" to "Формат", "Delay" to "Задержка",
            "Hold OK" to "Удерживайте OK", "Menu" to "Меню", "Top Right" to "Сверху справа", "Bottom Right" to "Снизу справа",
            "Bottom Left" to "Снизу слева", "Top Left" to "Сверху слева", "Swap" to "Поменять", "Corner" to "Угол",
            "Unpin" to "Открепить", "Move" to "Переместить", "Remove?" to "Удалить?", "Favorites from it stay saved" to "Избранное останется сохранённым",
            "Favorite Groups" to "Группы избранного", "Categories" to "Категории", "No guide data" to "Нет данных программы",
            "Channel Number" to "Номер канала", "Exit App" to "Закрыть приложение", "Move / Choose" to "Перемещение / Выбор",
            "Go Back" to "Назад", "Reset All Buttons" to "Сбросить все кнопки", "Add Button…" to "Добавить кнопку…",
            "Reset to Default" to "Сбросить по умолчанию", "Press the button you want to use" to "Нажмите нужную кнопку",
            "Add to Favorites" to "Добавить в избранное", "Remove Reminder" to "Удалить напоминание", "Remind Me" to "Напомнить",
            "Watch Catch-up" to "Смотреть архив", "Playlists: hold OK on a playlist to move or remove it" to "Плейлисты: удерживайте OK для перемещения или удаления",
            "Version" to "Версия", "Made By" to "Создатель", "Free, no ads" to "Бесплатно, без рекламы",
            "Open source (MIT)" to "Открытый исходный код (MIT)", "Updates & Support" to "Обновления и поддержка",
            "Press OK to" to "Нажмите OK, чтобы", "Choose" to "Выбрать", "Loading..." to "Загрузка...",
            "Locked folder" to "Заблокированная папка", "Enter password to view channels" to "Введите пароль для просмотра каналов",
            "Password" to "Пароль", "Enter new password" to "Введите новый пароль", "Confirm password" to "Подтвердите пароль",
            "Set a password for this category" to "Установите пароль для этой категории", "Lock folder" to "Заблокировать папку",
            "Unlock" to "Открыть", "Wrong password" to "Неверный пароль", "Use at least 4 digits" to "Используйте не менее 4 цифр",
            "Passwords do not match" to "Пароли не совпадают", "Folder locked" to "Папка заблокирована",
            "Do you want to exit?" to "Вы хотите выйти?", "Yes" to "Да", "No" to "Нет"
        )
        "tg" -> mapOf(
            "No channels" to "Канал нест", "Today" to "Имрӯз", "Tomorrow" to "Пагоҳ", "Yesterday" to "Дирӯз",
            "Starting now" to "Ҳоло оғоз мешавад", "Upcoming" to "Дар пеш", "Ended" to "Анҷом ёфт", "Starts in" to "Оғоз мешавад пас аз",
            "SHOWS ON" to "БАРНОМАҲО", "REMINDER SET" to "ЁДРАС ГУЗОШТА ШУД", "Reminders" to "Ёдраскуниҳо",
            "Now Playing" to "Ҳоло пахш мешавад", "Program" to "Барнома", "Info" to "Маълумот", "Pin" to "Собит кардан",
            "Pinned" to "Собит шуд", "Only one" to "Танҳо якто", "this channel" to "ин канал", "Audio" to "Овоз",
            "Subtitles" to "Зернавис", "Aspect Ratio" to "Таносуби тасвир", "Aspect" to "Тасвир", "Delay" to "Таъхир",
            "Hold OK" to "OK-ро нигоҳ доред", "Menu" to "Меню", "Top Right" to "Боло рост", "Bottom Right" to "Поён рост",
            "Bottom Left" to "Поён чап", "Top Left" to "Боло чап", "Swap" to "Иваз кардан", "Corner" to "Гӯша",
            "Unpin" to "Озод кардан", "Move" to "Ҷойивазкунӣ", "Remove?" to "Ҳазф шавад?", "Favorites from it stay saved" to "Дӯстдоштаҳо нигоҳ дошта мешаванд",
            "Favorite Groups" to "Гурӯҳҳои дӯстдошта", "Categories" to "Категорияҳо", "No guide data" to "Маълумоти барнома нест",
            "Channel Number" to "Рақами канал", "Exit App" to "Баромадан аз барнома", "Move / Choose" to "Ҷойивазкунӣ / Интихоб",
            "Go Back" to "Бозгашт", "Reset All Buttons" to "Аз нав танзим кардани тугмаҳо", "Add Button…" to "Иловаи тугма…",
            "Reset to Default" to "Барқарор ба ҳолати аввал", "Press the button you want to use" to "Тугмаи дилхоҳро пахш кунед",
            "Remove Reminder" to "Ҳазфи ёдрас", "Remind Me" to "Ёдрас кун", "Watch Catch-up" to "Тамошои архив",
            "Version" to "Версия", "Made By" to "Сохтааст", "Free, no ads" to "Ройгон, бе реклама",
            "Open source (MIT)" to "Рамзи кушода (MIT)", "Updates & Support" to "Навсозӣ ва дастгирӣ",
            "Choose" to "Интихоб", "Loading..." to "Бор шуда истодааст...",
            "Locked folder" to "Папкаи қулфшуда", "Enter password to view channels" to "Барои дидани каналҳо паролро ворид кунед",
            "Password" to "Парол", "Enter new password" to "Пароли навро ворид кунед", "Confirm password" to "Паролро тасдиқ кунед",
            "Set a password for this category" to "Барои ин гурӯҳ парол гузоред", "Lock folder" to "Қулф кардани папка",
            "Unlock" to "Кушодан", "Wrong password" to "Парол нодуруст аст", "Use at least 4 digits" to "Камаш 4 рақам ворид кунед",
            "Passwords do not match" to "Паролҳо мувофиқат намекунанд", "Folder locked" to "Папка қулф шуд",
            "Do you want to exit?" to "Мехоҳед аз барнома бароед?", "Yes" to "Ҳа", "No" to "Не"
        )
        else -> mapOf(
            "No channels" to "没有频道", "Today" to "今天", "Tomorrow" to "明天", "Yesterday" to "昨天",
            "Starting now" to "现在开始", "Upcoming" to "即将开始", "Ended" to "已结束", "Starts in" to "开始于",
            "SHOWS ON" to "正在播放", "REMINDER SET" to "提醒已设置", "Reminders" to "提醒",
            "Now Playing" to "正在播放", "Program" to "节目", "Info" to "信息", "Pin" to "固定",
            "Pinned" to "已固定", "Only one" to "仅一个", "this channel" to "此频道", "Audio" to "音频",
            "Subtitles" to "字幕", "Aspect Ratio" to "画面比例", "Aspect" to "比例", "Delay" to "延迟",
            "Hold OK" to "按住 OK", "Menu" to "菜单", "Top Right" to "右上", "Bottom Right" to "右下",
            "Bottom Left" to "左下", "Top Left" to "左上", "Swap" to "交换", "Corner" to "角落",
            "Unpin" to "取消固定", "Move" to "移动", "Remove?" to "删除？", "Favorites from it stay saved" to "收藏内容仍会保留",
            "Favorite Groups" to "收藏分组", "Categories" to "分类", "No guide data" to "没有节目单数据",
            "Channel Number" to "频道编号", "Exit App" to "退出应用", "Move / Choose" to "移动 / 选择",
            "Go Back" to "返回", "Reset All Buttons" to "重置所有按键", "Add Button…" to "添加按键…",
            "Reset to Default" to "恢复默认", "Press the button you want to use" to "按下要使用的按键",
            "Remove Reminder" to "删除提醒", "Remind Me" to "提醒我", "Watch Catch-up" to "观看回看",
            "Version" to "版本", "Made By" to "开发者", "Free, no ads" to "免费，无广告",
            "Open source (MIT)" to "开源 (MIT)", "Updates & Support" to "更新与支持", "Choose" to "选择", "Loading..." to "加载中..."
        )
    }
    val screen = when (lang) {
        "ru" -> mapOf(
            "Guide" to "Телепрограмма", "Search channels…" to "Поиск каналов…", "No channel selected" to "Канал не выбран", "No EPG data for" to "Нет данных EPG для", "Close" to "Закрыть", "Add playlist" to "Добавить плейлист", "M3U / M3U8 URL" to "Ссылка M3U / M3U8", "Playlist file" to "Файл плейлиста", "Reload current playlist" to "Перезагрузить текущий плейлист", "Choose playlist file" to "Выбрать файл плейлиста", "Playlist name" to "Название плейлиста", "EPG URL (optional)" to "Ссылка EPG (необязательно)", "Add M3U playlist" to "Добавить плейлист M3U", "Enter playlist URL" to "Введите ссылку плейлиста", "Add" to "Добавить", "Add Xtream Codes" to "Добавить Xtream Codes", "Username" to "Имя пользователя", "Connect" to "Подключить", "Enter server, username and password" to "Введите сервер, имя пользователя и пароль", "No playlist added" to "Плейлист не добавлен", "channels" to "каналов", "Added to favorites" to "Добавлено в избранное", "Removed from favorites" to "Удалено из избранного", "Update available" to "Доступно обновление", "Ready to install" to "Готово к установке", "Check now" to "Проверить сейчас", "Starting..." to "Запуск...", "Downloading EPG..." to "Загрузка EPG...", "Reading EPG..." to "Чтение EPG...", "Updating EPG..." to "Обновление EPG...", "EPG up to date" to "EPG обновлено", "Some EPG downloads failed. OK tries again" to "Не удалось загрузить часть EPG. Нажмите OK для повтора", "Download the EPG again right now" to "Загрузить EPG повторно", "EPG updated" to "EPG обновлено", "Reminder set:" to "Напоминание установлено:", "every time it's on" to "при каждом показе", "Reminder removed" to "Напоминание удалено",
            "Choose what each button on the remote does while watching" to "Назначьте действия кнопкам пульта во время просмотра", "Theme, text size, decorations, blur and transparency" to "Тема, размер текста, оформление, размытие и прозрачность", "Buffering and the sleep timer" to "Буферизация и таймер сна", "When playlists and the TV guide update, and how many days of programmes to keep" to "Обновление плейлистов и телепрограммы, срок хранения программ", "How favorites are sorted and grouped" to "Сортировка и группировка избранного", "Check for app updates from GitHub, the error log, language and About MifaTV" to "Обновления MifaTV через GitHub, журнал ошибок, язык и информация о приложении"
        )
        "tg" -> mapOf(
            "Guide" to "Барномаи ТВ", "Search channels…" to "Ҷустуҷӯи каналҳо…", "No channel selected" to "Канал интихоб нашудааст", "No EPG data for" to "Маълумоти EPG нест барои", "Close" to "Пӯшидан", "Add playlist" to "Иловаи плейлист", "M3U / M3U8 URL" to "Суроғаи M3U / M3U8", "Playlist file" to "Файли плейлист", "Reload current playlist" to "Аз нав бор кардани плейлист", "Choose playlist file" to "Интихоби файли плейлист", "Playlist name" to "Номи плейлист", "EPG URL (optional)" to "Суроғаи EPG (ихтиёрӣ)", "Add M3U playlist" to "Иловаи плейлисти M3U", "Enter playlist URL" to "Суроғаи плейлистро ворид кунед", "Add" to "Илова кардан", "Add Xtream Codes" to "Иловаи Xtream Codes", "Username" to "Логин", "Connect" to "Пайваст шудан", "Enter server, username and password" to "Сервер, логин ва паролро ворид кунед", "No playlist added" to "Плейлист илова нашудааст", "channels" to "канал", "Added to favorites" to "Ба дӯстдоштаҳо илова шуд", "Removed from favorites" to "Аз дӯстдоштаҳо ҳазф шуд", "Update available" to "Навсозӣ дастрас аст", "Ready to install" to "Барои насб омода аст", "Check now" to "Ҳозир санҷидан", "Starting..." to "Оғоз шуда истодааст...", "Downloading EPG..." to "EPG бор шуда истодааст...", "Reading EPG..." to "EPG хонда шуда истодааст...", "Updating EPG..." to "EPG нав шуда истодааст...", "EPG up to date" to "EPG нав карда шуд", "Some EPG downloads failed. OK tries again" to "Баъзе EPG-ҳо бор нашуданд. Барои такрор OK-ро пахш кунед", "Download the EPG again right now" to "EPG-ро ҳозир аз нав бор кунед", "EPG updated" to "EPG нав карда шуд", "Reminder set:" to "Ёдрас гузошта шуд:", "every time it's on" to "ҳар дафъае, ки пахш мешавад", "Reminder removed" to "Ёдрас ҳазф шуд",
            "Choose what each button on the remote does while watching" to "Амали ҳар тугмаи пултро ҳангоми тамошо интихоб кунед", "Theme, text size, decorations, blur and transparency" to "Мавзӯъ, андозаи матн, ороиш, хиракунӣ ва шаффофият", "Buffering and the sleep timer" to "Буферсозӣ ва вақтсанҷи хоб", "When playlists and the TV guide update, and how many days of programmes to keep" to "Вақти навсозии плейлисту барномаи ТВ ва рӯзҳои нигоҳдории барномаҳо", "How favorites are sorted and grouped" to "Тартиб ва гурӯҳбандии дӯстдоштаҳо", "Check for app updates from GitHub, the error log, language and About MifaTV" to "Навсозии MifaTV аз GitHub, сабти хатоҳо, забон ва маълумот дар бораи барнома"
        )
        else -> mapOf(
            "Guide" to "节目单", "Search channels…" to "搜索频道…", "No channel selected" to "未选择频道", "No EPG data for" to "没有 EPG 数据：", "Close" to "关闭", "Add playlist" to "添加播放列表", "M3U / M3U8 URL" to "M3U / M3U8 地址", "Playlist file" to "播放列表文件", "Reload current playlist" to "重新加载当前播放列表", "Choose playlist file" to "选择播放列表文件", "Playlist name" to "播放列表名称", "EPG URL (optional)" to "EPG 地址（可选）", "Add M3U playlist" to "添加 M3U 播放列表", "Enter playlist URL" to "请输入播放列表地址", "Add" to "添加", "Add Xtream Codes" to "添加 Xtream Codes", "Username" to "用户名", "Connect" to "连接", "Enter server, username and password" to "请输入服务器、用户名和密码", "No playlist added" to "尚未添加播放列表", "channels" to "个频道", "Added to favorites" to "已添加到收藏", "Removed from favorites" to "已从收藏中移除", "Update available" to "有可用更新", "Ready to install" to "准备安装", "Check now" to "立即检查", "Starting..." to "正在启动…", "Downloading EPG..." to "正在下载 EPG…", "Reading EPG..." to "正在读取 EPG…", "Updating EPG..." to "正在更新 EPG…", "EPG up to date" to "EPG 已更新", "Some EPG downloads failed. OK tries again" to "部分 EPG 下载失败。按 OK 重试", "Download the EPG again right now" to "立即重新下载 EPG", "EPG updated" to "EPG 已更新", "Reminder set:" to "已设置提醒：", "every time it's on" to "每次播放时",
            "Choose what each button on the remote does while watching" to "设置观看时遥控器各按键的功能", "Theme, text size, decorations, blur and transparency" to "主题、文字大小、装饰、模糊和透明度", "Buffering and the sleep timer" to "缓冲和睡眠定时器", "When playlists and the TV guide update, and how many days of programmes to keep" to "播放列表和节目单更新时间及节目保留天数", "How favorites are sorted and grouped" to "收藏的排序和分组方式", "Check for app updates from GitHub, the error log, language and About MifaTV" to "通过 GitHub 检查 MifaTV 更新、错误日志、语言和应用信息"
        )
    }
    val messages = when (lang) {
        "ru" -> mapOf(
            "Sleep timer off" to "Таймер сна выключен", "Catch-up ended, back to live" to "Архив завершён, возврат к эфиру", "Sleep timer: closing in 1 minute. Press any button to cancel" to "Таймер сна: закрытие через 1 минуту. Нажмите любую кнопку для отмены", "Sleep timer:" to "Таймер сна:", "This stream cannot be skipped" to "Этот поток нельзя перемотать", "Catch-up is not available for this channel" to "Архив недоступен для этого канала", "Back to live" to "Вернуться к эфиру", "Enter an M3U URL" to "Введите ссылку M3U", "Enter Server URL, Username and Password" to "Введите адрес сервера, имя пользователя и пароль", "EPG is already updating" to "EPG уже обновляется", "All buttons reset" to "Все кнопки сброшены", "That button can't be used here" to "Эту кнопку здесь использовать нельзя", "Removed:" to "Удалено:", "Unhidden:" to "Показ канала:", "Aspect ratio:" to "Формат изображения:", "Audio delay:" to "Задержка звука:", "The picture may pause while it catches up" to "Изображение может приостановиться, пока звук синхронизируется", "Allow MifaTV to install apps, then go back and press OK again" to "Разрешите MifaTV устанавливать приложения, вернитесь и нажмите OK", "Could not open the installer:" to "Не удалось открыть установщик:", "Catch-up is not available for this channel" to "Архив недоступен для этого канала", "No file manager is installed on this Android TV. Install/enable a Files app, then try USB / File again." to "На Android TV нет файлового менеджера. Установите или включите приложение Files и повторите импорт USB/файла.", "Back to live" to "Вернуться к эфиру", "Nothing pinned: press OK and choose Pin to pin the channel you are watching" to "Ничего не закреплено: нажмите OK и выберите «Закрепить» для текущего канала", "Unpinned: hold BACK again to exit the app" to "Откреплено: удерживайте BACK ещё раз для выхода", "Could not read playlist:" to "Не удалось прочитать плейлист:", "Could not read USB playlist:" to "Не удалось прочитать USB-плейлист:", "invalid file" to "неверный файл", "access denied" to "доступ запрещён", "Load failed:" to "Не удалось загрузить:", "Playlist load failed:" to "Ошибка загрузки плейлиста:"
        )
        "tg" -> mapOf(
            "Sleep timer off" to "Вақтсанҷи хоб хомӯш аст", "Catch-up ended, back to live" to "Архив анҷом ёфт, бозгашт ба пахши зинда", "Sleep timer: closing in 1 minute. Press any button to cancel" to "Вақтсанҷи хоб: пас аз 1 дақиқа барнома баста мешавад. Барои бекор кардан ягон тугмаро пахш кунед", "Sleep timer:" to "Вақтсанҷи хоб:", "This stream cannot be skipped" to "Ин пахшро гузаронида намешавад", "Catch-up is not available for this channel" to "Архив барои ин канал дастрас нест", "Back to live" to "Бозгашт ба пахши зинда", "Enter an M3U URL" to "Суроғаи M3U-ро ворид кунед", "Enter Server URL, Username and Password" to "Суроғаи сервер, логин ва паролро ворид кунед", "EPG is already updating" to "EPG аллакай нав шуда истодааст", "All buttons reset" to "Ҳамаи тугмаҳо аз нав танзим шуданд", "That button can't be used here" to "Ин тугмаро дар ин ҷо истифода бурдан намешавад", "Removed:" to "Ҳазф шуд:", "Unhidden:" to "Канал намоён шуд:", "Aspect ratio:" to "Таносуби тасвир:", "Audio delay:" to "Таъхири овоз:", "The picture may pause while it catches up" to "То ҳамоҳанг шудани овоз тасвир метавонад таваққуф кунад", "Allow MifaTV to install apps, then go back and press OK again" to "Ба MifaTV иҷозати насби барнома диҳед, баргардед ва OK-ро пахш кунед", "Could not open the installer:" to "Насбкунанда кушода нашуд:", "No file manager is installed on this Android TV. Install/enable a Files app, then try USB / File again." to "Дар Android TV мудири файл нест. Барномаи Files-ро насб ё фаъол карда, USB/Файлро аз нав санҷед.", "Back to live" to "Бозгашт ба пахши зинда", "Nothing pinned: press OK and choose Pin to pin the channel you are watching" to "Ҳеҷ чиз собит нашудааст: OK-ро пахш карда, барои канали ҳозира «Собит кардан»-ро интихоб кунед", "Unpinned: hold BACK again to exit the app" to "Озод карда шуд: барои баромадан аз барнома BACK-ро боз нигоҳ доред", "Could not read playlist:" to "Плейлист хонда нашуд:", "Could not read USB playlist:" to "Плейлисти USB хонда нашуд:", "invalid file" to "файли нодуруст", "access denied" to "дастрасӣ рад шуд", "Load failed:" to "Боркунӣ иҷро нашуд:", "Playlist load failed:" to "Хатои боркунии плейлист:"
        )
        else -> mapOf(
            "Sleep timer off" to "睡眠定时器已关闭", "Catch-up ended, back to live" to "回看结束，返回直播", "Sleep timer: closing in 1 minute. Press any button to cancel" to "睡眠定时器：1 分钟后关闭。按任意键取消", "Sleep timer:" to "睡眠定时器：", "This stream cannot be skipped" to "此流无法快进或快退", "Catch-up is not available for this channel" to "此频道不提供回看", "Back to live" to "返回直播", "Enter an M3U URL" to "请输入 M3U 地址", "Enter Server URL, Username and Password" to "请输入服务器地址、用户名和密码", "EPG is already updating" to "EPG 正在更新", "All buttons reset" to "所有按键已重置", "That button can't be used here" to "此处无法使用该按键", "Removed:" to "已删除：", "Unhidden:" to "已显示：", "Aspect ratio:" to "画面比例：", "Audio delay:" to "音频延迟：", "The picture may pause while it catches up" to "音画同步时画面可能会暂停", "Allow MifaTV to install apps, then go back and press OK again" to "请允许 MifaTV 安装应用，然后返回并再次按 OK", "Could not open the installer:" to "无法打开安装程序：", "No file manager is installed on this Android TV. Install/enable a Files app, then try USB / File again." to "此 Android TV 未安装文件管理器。请安装或启用 Files 应用，然后重试 USB/文件导入。", "Back to live" to "返回直播", "Nothing pinned: press OK and choose Pin to pin the channel you are watching" to "尚未固定内容：按 OK 并选择“固定”以固定当前频道", "Unpinned: hold BACK again to exit the app" to "已取消固定：再次按住 BACK 退出应用", "Could not read playlist:" to "无法读取播放列表：", "Could not read USB playlist:" to "无法读取 USB 播放列表：", "invalid file" to "文件无效", "access denied" to "访问被拒绝", "Load failed:" to "加载失败：", "Playlist load failed:" to "播放列表加载失败："
        )
    }
    return dict[s] ?: common[s] ?: extra[s] ?: screen[s] ?: messages[s] ?: s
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
    "App Update" to when (updState) { 1 -> "Checking..."; 3 -> "Update available"; 4 -> "$updPct%"; 5 -> "Ready to install"; 6 -> "Failed"; 2 -> "Up to date"; else -> "Check now" },
    "Error Log" to (if (errLog.isEmpty()) "Empty" else "${errLog.size} entries"),
    "About" to "",
    "Language" to APP_LANGUAGE_NAMES[APP_LANGUAGES.indexOf(appLang()).coerceAtLeast(0)],
    "Stream Info" to streamInfo.modeName(),
    "Audio Decoder" to (if (prefs.getInt("adec", 0) == 1) "Software" else "Auto")).mapIndexed { i, it -> siTr(it.first) to (if (i >= 19) siTr(it.second) else it.second) }

private fun MainActivity.siTr(s: String): String = when {
    s == "Audio Decoder" -> when (appLang()) { "ru" -> "Декодер звука"; "tg" -> "Декодери садо"; else -> s }
    s == "Software" -> when (appLang()) { "ru" -> "Программный"; "tg" -> "Барномавӣ"; else -> s }
    s == "Stream Info" || s == "Auto" || s == "Always" -> StreamInfo.tr(appLang(), s) ?: s
    else -> tr(s)
}

// icon in the little square at the start of each row
val SETTING_ICONS = listOf("palette", "text", "leaf", "blur", "layers", "gauge", "moon", "refresh", "refresh", "cal", "down", "star", "star", "sliders", "remote", "down", "bug", "info", "globe", "info", "gauge")

// Settings opens on these categories (Apple TV style, nothing to scroll); OK opens one, BACK comes back.
// rows = indices into settingsItems. Remote Buttons has one row: it opens its own page straight away.
class SetCat(val name: String, val icon: String, val rows: List<Int>, val desc: String)
val SET_CATS = listOf(
    SetCat("Remote Buttons", "remote", listOf(14), "Choose what each button on the remote does while watching"),
    SetCat("Appearance", "palette", listOf(0, 1, 2, 3, 4), "Theme, text size, decorations, blur and transparency"),
    SetCat("Playback", "gauge", listOf(5, 6, 19, 20), "Buffering and the sleep timer"),
    SetCat("Playlists & TV Guide", "cal", listOf(7, 8, 9, 10), "When playlists and the TV guide update, and how many days of programmes to keep"),
    SetCat("Favorites", "star", listOf(11, 12, 13), "How favorites are sorted and grouped"),
    SetCat("App", "info", listOf(15, 16, 17, 18), "Check for app updates from GitHub, the error log, language and About MifaTV"))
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
    15 -> when (updState) { 1 -> "Checking GitHub for the latest version..."; 2 -> "You have the latest version. OK checks again"; 3 -> "Update $updTag is available. Press OK to download"; 4 -> "Downloading update: $updPct%"; 5 -> "Download complete. Press OK to install"; 6 -> "$updErr. Press OK to try again"; else -> "Press OK to check GitHub for an app update" }
    16 -> "Recent problems since the app started"
    17 -> "Version, who made MifaTV, the source code and how to support it"
    18 -> "Choose the app language"
    19 -> StreamInfo.tr(appLang(), "Shows bitrate, audio format, network speed and the device while watching") ?: "Shows bitrate, audio format, network speed and the device while watching"
    20 -> when (appLang()) {
        "ru" -> "Если на канале нет звука, выберите «Программный» (применяется после выхода из настроек)"
        "tg" -> "Агар канал садо надиҳад, «Барномавӣ»-ро интихоб кунед (пас аз баромадан аз танзимот)"
        else -> "If a channel has no sound, choose Software (applies when you leave Settings)"
    }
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
        10 -> if (d > 0) { if (epgJobs.get() > 0) flash(tr("EPG is already updating")) else checkEpg(true) }
        11 -> { favSort = (favSort + d + FAV_SORTS.size) % FAV_SORTS.size; prefs.edit().putInt("favSort", favSort).apply(); applyFavSort() }
        12 -> if (favSort == 0) { favInner = (favInner + d + FAV_INNER.size) % FAV_INNER.size; prefs.edit().putInt("favInner", favInner).apply(); applyFavSort() }
        13 -> if (favSort == 0 && d > 0) ui.openFavGroups()
        14 -> if (d > 0) ui.openKeys()
        15 -> if (d > 0) { when (updState) { 3 -> downloadUpdate(); 5 -> installUpdate(); else -> checkUpdate() } }
        16 -> if (d > 0) ui.openLog()
        17 -> if (d > 0) ui.openAbout()
        19 -> streamInfo.cycle(d)
        20 -> { prefs.edit().putInt("adec", 1 - prefs.getInt("adec", 0)).apply(); bufDirty = true }
        18 -> {
            val k = APP_LANGUAGES.indexOf(appLang()).let { if (it < 0) 2 else it }
            prefs.edit().putString("appLanguage", APP_LANGUAGES[(k + d + APP_LANGUAGES.size) % APP_LANGUAGES.size]).apply()
            ui.invalidate()
        }
    }
}

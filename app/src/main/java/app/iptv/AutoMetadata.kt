package app.iptv

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Picture
import com.caverock.androidsvg.SVG
import java.io.File
import java.text.Normalizer
import java.util.Locale

private const val LOGO_API_URL = "https://iptv-org.github.io/api/logos.json"
private const val CHANNEL_API_URL = "https://iptv-org.github.io/api/channels.json"
private const val CATALOG_TTL_MS = 7L * 24L * 60L * 60L * 1000L

/**
 * Automatic channel-logo lookup.
 *
 * Existing tvg-logo values supplied by the playlist always win. If a playlist
 * has no logo, match tvg-id first and then the channel name/alternative names
 * against the public iptv-org channel and logo catalogues.
 */
private object LogoCatalogMemory {
    @Volatile var index: Map<String, String>? = null
    @Volatile var loadedAt: Long = 0L
    val lock = Any()
}

fun MainActivity.enrichChannelsAutomatically(src: Src, input: List<Ch>): List<Ch> {
    if (input.none { it.logo.isBlank() }) return input

    val index = try {
        automaticLogoIndex()
    } catch (e: Exception) {
        logErr("Automatic logo lookup unavailable: ${e.message ?: e.javaClass.simpleName}")
        emptyMap()
    }
    if (index.isEmpty()) return input

    return input.map { channel ->
        if (channel.logo.isNotBlank()) channel
        else {
            val logo = lookupLogo(index, channel.id, channel.name)
            if (logo.isNullOrBlank()) channel else channel.copy(logo = logo)
        }
    }
}

private fun MainActivity.automaticLogoIndex(): Map<String, String> {
    val now = System.currentTimeMillis()
    LogoCatalogMemory.index?.let {
        if (now - LogoCatalogMemory.loadedAt < 6L * 60L * 60L * 1000L) return it
    }

    synchronized(LogoCatalogMemory.lock) {
        LogoCatalogMemory.index?.let {
            if (now - LogoCatalogMemory.loadedAt < 6L * 60L * 60L * 1000L) return it
        }

        val logosFile = File(filesDir, "catalog_logos.json")
        val channelsFile = File(filesDir, "catalog_channels.json")
        downloadCatalogIfNeeded(LOGO_API_URL, logosFile)
        try {
            downloadCatalogIfNeeded(CHANNEL_API_URL, channelsFile)
        } catch (e: Exception) {
            // Exact tvg-id matching still works from logos.json if the name catalogue is unavailable.
            logErr("Channel-name catalogue unavailable: ${e.message ?: e.javaClass.simpleName}")
        }

        val logosByChannel = HashMap<String, Pair<Int, String>>()
        val logosJson = org.json.JSONArray(logosFile.readText(Charsets.UTF_8))
        for (i in 0 until logosJson.length()) {
            val item = logosJson.optJSONObject(i) ?: continue
            val channelId = item.optString("channel").trim()
            val url = item.optString("url").trim()
            if (channelId.isEmpty() || !url.startsWith("https://", true)) continue

            val declaredFormat = item.optString("format").takeUnless { it == "null" }.orEmpty().uppercase(Locale.ROOT)
            val extension = url.substringBefore('?').substringAfterLast('.', "").uppercase(Locale.ROOT)
            val format = declaredFormat.ifBlank {
                when (extension) { "JPG" -> "JPEG"; "SVG" -> "SVG"; "PNG" -> "PNG"; "WEBP" -> "WEBP"; "GIF" -> "GIF"; "APNG" -> "APNG"; else -> "" }
            }
            // Android's BitmapFactory handles raster formats; SVG is decoded with AndroidSVG.
            if (format !in setOf("PNG", "JPEG", "JPG", "WEBP", "GIF", "APNG", "SVG")) continue

            val inUse = item.optBoolean("in_use", false)
            val feed = item.optString("feed").isNotBlank() && item.optString("feed") != "null"
            val score = (if (inUse) 100 else 0) +
                (if (format == "PNG" || format == "JPEG" || format == "JPG" || format == "WEBP") 15 else if (format == "SVG") 10 else 0) +
                (if (!feed) 3 else 0)
            val key = normalizeLogoKey(channelId)
            val old = logosByChannel[key]
            if (old == null || score > old.first) logosByChannel[key] = score to url
        }

        val idToLogo = logosByChannel.mapValues { it.value.second }
        val aliasOwners = HashMap<String, MutableSet<String>>()

        fun addAlias(alias: String, channelKey: String) {
            logoKeyVariants(alias).forEach { key ->
                if (key.isNotEmpty()) aliasOwners.getOrPut(key) { LinkedHashSet() }.add(channelKey)
            }
        }

        // IDs are reliable and are also used directly by many M3U tvg-id attributes.
        idToLogo.forEach { (id, _) -> addAlias(id, id) }

        val channelsJson = if (channelsFile.isFile && channelsFile.length() > 100L) {
            try { org.json.JSONArray(channelsFile.readText(Charsets.UTF_8)) } catch (ignored: Exception) { org.json.JSONArray("[]") }
        } else org.json.JSONArray("[]")
        for (i in 0 until channelsJson.length()) {
            val item = channelsJson.optJSONObject(i) ?: continue
            val id = normalizeLogoKey(item.optString("id"))
            if (id.isEmpty() || id !in idToLogo) continue

            addAlias(item.optString("name"), id)
            val alt = item.optJSONArray("alt_names")
            if (alt != null) for (j in 0 until alt.length()) addAlias(alt.optString(j), id)
        }

        // Ambiguous names are deliberately skipped rather than assigning a wrong station logo.
        val result = HashMap<String, String>()
        for ((alias, owners) in aliasOwners) {
            if (owners.size == 1) {
                val id = owners.first()
                idToLogo[id]?.let { result[alias] = it }
            }
        }
        idToLogo.forEach { (id, url) -> result[id] = url }

        LogoCatalogMemory.index = result
        LogoCatalogMemory.loadedAt = now
        return result
    }
}

private fun MainActivity.downloadCatalogIfNeeded(url: String, target: File) {
    if (target.isFile && target.length() > 100L &&
        System.currentTimeMillis() - target.lastModified() < CATALOG_TTL_MS) return

    val temp = File(target.parentFile, target.name + ".tmp")
    try {
        val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        connection.connectTimeout = 8000
        connection.readTimeout = 15000
        connection.setRequestProperty("User-Agent", "MifaTV/2.4.3 (Android)")
        try {
            connection.inputStream.use { input ->
                temp.outputStream().buffered().use { output -> input.copyTo(output) }
            }
        } finally {
            connection.disconnect()
        }
        if (temp.length() < 100L) throw IllegalStateException("Downloaded catalogue is empty")
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    } catch (e: Exception) {
        temp.delete()
        if (!target.isFile || target.length() < 100L) throw e
        // A previously downloaded catalogue remains usable while offline.
        logErr("Using cached logo catalogue: ${e.message ?: e.javaClass.simpleName}")
    }
}

private fun lookupLogo(index: Map<String, String>, tvgId: String, name: String): String? {
    val keys = (logoKeyVariants(tvgId) + logoKeyVariants(name)).distinct()
    return keys.firstNotNullOfOrNull { index[it] }
}

private fun logoKeyVariants(value: String): List<String> {
    val key = normalizeLogoKey(value)
    if (key.isEmpty()) return emptyList()
    val base = key.replace(Regex("(uhd|fhd|hd|sd|4k|1080p|720p|hevc)$"), "")
    return if (base.length >= 4 && base != key) listOf(key, base) else listOf(key)
}

private fun normalizeLogoKey(value: String): String {
    if (value.isBlank()) return ""
    val plain = Normalizer.normalize(value.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
    return plain.replace(Regex("[^\\p{L}\\p{N}]"), "")
}

/**
 * Decode both normal raster logos and SVG catalogue logos into a small bitmap
 * suitable for the TV channel list and the in-player channel information card.
 */
fun decodeChannelLogo(file: File): Bitmap? {
    if (!file.isFile || file.length() <= 0L) return null

    val prefix = try {
        file.inputStream().use { input ->
            val b = ByteArray(512)
            val n = input.read(b)
            if (n <= 0) "" else String(b, 0, n, Charsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        }
    } catch (ignored: Exception) { "" }

    if (prefix.contains("<svg", ignoreCase = true) || prefix.startsWith("<?xml", ignoreCase = true)) {
        return try {
            val picture: Picture = file.inputStream().use { SVG.getFromInputStream(it).renderToPicture(256, 256) }
            Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).also { bitmap ->
                Canvas(bitmap).drawPicture(picture)
            }
        } catch (ignored: Exception) { null }
    }

    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 256)
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, options)
    } catch (ignored: Exception) { null }
}

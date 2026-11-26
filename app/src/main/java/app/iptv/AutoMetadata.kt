package app.iptv

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** Automatic channel metadata: exact/alias name matching against iptv-org's public channel catalogue. */
private const val META_CHANNELS = "https://iptv-org.github.io/api/channels.json"
private const val META_LOGOS = "https://iptv-org.github.io/api/logos.json"
private const val META_GUIDES = "https://iptv-org.github.io/api/guides.json"

private fun metaName(s: String): String = s.lowercase(Locale.ROOT)
    .replace("ё", "е")
    .replace(Regex("\\b(hd|sd|fhd|uhd|4k|hevc|backup|east|west)\\b", RegexOption.IGNORE_CASE), " ")
    .replace(Regex("[^\\p{L}\\p{N}]"), "")

private fun downloadMeta(url: String, target: File, maxAge: Long = 7L * 86400_000L): String {
    if (target.isFile && System.currentTimeMillis() - target.lastModified() < maxAge) return target.readText(Charsets.UTF_8)
    val c = (URL(url).openConnection() as HttpURLConnection)
    c.connectTimeout = 12000; c.readTimeout = 25000
    c.setRequestProperty("User-Agent", "MifaTV/2.4 channel metadata")
    try {
        val text = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(text, Charsets.UTF_8)
        if (!tmp.renameTo(target)) { target.writeText(text, Charsets.UTF_8); tmp.delete() }
        return text
    } finally { c.disconnect() }
}

private data class MetaChannel(val id: String, val names: Set<String>, val logo: String)

fun MainActivity.enrichChannelsAutomatically(src: Src, input: List<Ch>): List<Ch> {
    if (input.isEmpty()) return input
    return try {
        val dir = File(cacheDir, "channel-meta").apply { mkdirs() }
        val channelsJson = JSONArray(downloadMeta(META_CHANNELS, File(dir, "channels.json")))
        val logosJson = JSONArray(downloadMeta(META_LOGOS, File(dir, "logos.json")))
        val guidesJson = JSONArray(downloadMeta(META_GUIDES, File(dir, "guides.json")))

        val logos = HashMap<String, String>()
        for (i in 0 until logosJson.length()) {
            val o = logosJson.optJSONObject(i) ?: continue
            val id = o.optString("channel")
            val url = o.optString("url")
            if (id.isNotBlank() && url.startsWith("https://") && o.optString("format").uppercase(Locale.ROOT) != "SVG" && (o.optBoolean("in_use", false) || id !in logos)) logos[id] = url
        }

        val guideUrlsById = HashMap<String, MutableSet<String>>()
        for (i in 0 until guidesJson.length()) {
            val o = guidesJson.optJSONObject(i) ?: continue
            val id = o.optString("channel")
            if (id.isBlank()) continue
            val sources = o.optJSONArray("sources") ?: continue
            for (j in 0 until sources.length()) {
                val u = sources.optJSONObject(j)?.optString("url").orEmpty()
                if (u.startsWith("https://") || u.startsWith("http://")) guideUrlsById.getOrPut(id) { linkedSetOf() }.add(u)
            }
        }

        val byNameCandidates = HashMap<String, MutableList<MetaChannel>>()
        val byId = HashMap<String, MetaChannel>()
        for (i in 0 until channelsJson.length()) {
            val o = channelsJson.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val nameSet = linkedSetOf<String>()
            metaName(o.optString("name")).takeIf { it.length >= 3 }?.let { nameSet.add(it) }
            val aliases = o.optJSONArray("alt_names") ?: JSONArray()
            for (j in 0 until aliases.length()) metaName(aliases.optString(j)).takeIf { it.length >= 3 }?.let { nameSet.add(it) }
            val m = MetaChannel(id, nameSet, logos[id].orEmpty())
            byId[metaName(id)] = m
            for (n in nameSet) byNameCandidates.getOrPut(n) { mutableListOf() }.add(m)
        }
        // Name-only matches are accepted only when unique, avoiding a logo/EPG from another country's same-named channel.
        val byName = byNameCandidates.filterValues { it.map(MetaChannel::id).distinct().size == 1 }
            .mapValues { it.value.first() }

        val autoGuideUrls = linkedSetOf<String>()
        val enriched = input.map { c ->
            // An explicit logo from the customer's M3U always wins. Otherwise use a catalogue logo.
            val exact = byId[metaName(c.id.substringBefore('@'))]
                ?: listOf(metaName(c.name), metaName(c.id.substringBefore('@')))
                    .firstNotNullOfOrNull { n -> if (n.length >= 3) byName[n] else null }
            if (exact != null) autoGuideUrls.addAll(guideUrlsById[exact.id].orEmpty())
            c.copy(
                logo = c.logo.ifBlank { exact?.logo.orEmpty() },
                guideId = c.guideId.ifBlank { exact?.id.orEmpty() }
            )
        }
        // Keep automatic sources per playlist, separate from manually configured EPG URLs.
        // Limit prevents a playlist with hundreds of unique channel feeds creating excessive downloads.
        val stored = autoGuideUrls.take(12).joinToString(" ")
        prefs.edit().putString("auto_api_epg_" + src.id, stored).apply()
        enriched
    } catch (e: Exception) {
        logErr("Automatic channel metadata unavailable: ${e.message ?: e.javaClass.simpleName}")
        input
    }
}

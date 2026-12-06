package com.streamchrome.android.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.security.MessageDigest
import java.util.Locale

internal fun JSONObject.str(key: String, fallback: String = ""): String {
    if (!has(key) || isNull(key)) return fallback
    val raw = opt(key)?.toString()?.trim().orEmpty()
    return if (raw.isEmpty() || raw.equals("null", ignoreCase = true)) fallback else raw
}

internal fun JSONArray?.toStringList(limit: Int = Int.MAX_VALUE): List<String> {
    if (this == null) return emptyList()
    val out = ArrayList<String>(minOf(length(), limit))
    for (i in 0 until length()) {
        if (out.size >= limit) break
        if (!isNull(i)) {
            val s = opt(i)?.toString()?.trim().orEmpty()
            if (s.isNotEmpty() && !s.equals("null", ignoreCase = true)) {
                out.add(s)
            }
        }
    }
    return out
}

object Parsers {

    private val IMDB_ID_REGEX = Regex("^tt\\d{7,10}$")
    private val RES_REGEX = Regex("\\b(2160p|4k|uhd|1080p|720p|480p)\\b", RegexOption.IGNORE_CASE)
    private val SIZE_REGEX = Regex("(\\d+(?:[.,]\\d+)?\\s*(?:GB|MB))", RegexOption.IGNORE_CASE)
    private val SUB_SPLIT_REGEX = Regex("\\bsub(?:titles|s)?\\s*:", RegexOption.IGNORE_CASE)
    private val EMOJI_STRIP_REGEX = Regex("[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}]+")

    private val LANG_RULES: List<Pair<String, Regex>> = listOf(
        "Português" to Regex("\\b(portuguese|portugu[eê]s|pt-?br|pob|por)\\b", RegexOption.IGNORE_CASE),
        "Inglês" to Regex("\\b(english|eng)\\b", RegexOption.IGNORE_CASE),
        "Espanhol" to Regex("\\b(spanish|espa[nñ]ol|latino|spa|esp)\\b", RegexOption.IGNORE_CASE),
        "Francês" to Regex("\\b(french|fran[cç]ais|fre|fra)\\b", RegexOption.IGNORE_CASE),
        "Alemão" to Regex("\\b(german|deutsch|ger|deu)\\b", RegexOption.IGNORE_CASE),
        "Italiano" to Regex("\\b(italian|italiano|ita)\\b", RegexOption.IGNORE_CASE),
        "Japonês" to Regex("\\b(japanese|jpn|jap)\\b", RegexOption.IGNORE_CASE),
        "Coreano" to Regex("\\b(korean|kor)\\b", RegexOption.IGNORE_CASE),
        "Dual Áudio" to Regex("\\b(dual\\s*audio|multi)\\b", RegexOption.IGNORE_CASE),
    )

    private val RES_RANK = mapOf(
        "4K" to 0,
        "1080p" to 1,
        "720p" to 2,
        "480p" to 3,
        "SD" to 4,
    )

    private val SUB_LANG_PRIORITY = mapOf(
        "pob" to 0,
        "pt-br" to 0,
        "por" to 1,
        "pt" to 1,
        "eng" to 2,
        "en" to 2,
        "spa" to 3,
        "es" to 3,
    )

    fun isValidImdbId(value: String): Boolean = IMDB_ID_REGEX.matches(value.trim())

    fun shouldResume(positionMs: Long, durationMs: Long): Boolean {
        if (durationMs <= 0L) return false
        val maxResumeMs = (durationMs * 0.95).toLong()
        return positionMs > 15_000L && positionMs < maxResumeMs
    }

    fun normalizeManifestUrl(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("stremio://", ignoreCase = true)) {
            text = "https://" + text.substring("stremio://".length)
        }
        val uri = try {
            URI(text)
        } catch (_: Exception) {
            throw IllegalArgumentException("URL de manifest inválida.")
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
        val host = uri.host?.trim().orEmpty()
        val path = uri.rawPath.orEmpty()
        if (scheme != "https" || host.isEmpty() || !uri.rawUserInfo.isNullOrEmpty() || !path.endsWith("/manifest.json")) {
            throw IllegalArgumentException("Cole uma URL HTTPS válida terminando em /manifest.json.")
        }
        return text
    }

    fun maskManifestUrl(url: String): String {
        return try {
            val uri = URI(url.trim())
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: "https"
            var host = uri.host.orEmpty()
            if (host.contains(':') && !host.startsWith('[')) {
                host = "[$host]"
            }
            val port = if (uri.port != -1) ":${uri.port}" else ""
            "$scheme://$host$port/••••/manifest.json"
        } catch (_: Exception) {
            "https://••••/manifest.json"
        }
    }

    fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    fun parseAddonManifest(manifestUrl: String, json: String): AddonConfig {
        val cleanUrl = normalizeManifestUrl(manifestUrl)
        val obj = JSONObject(json)
        val host = URI(cleanUrl).host.orEmpty()
        val key = sha256Short(cleanUrl)
        val name = obj.str("name", host).take(80)
        val rawId = obj.str("id", "addon-$key")
        val id = if (rawId.startsWith("http://") || rawId.startsWith("https://")) "addon-$key" else rawId
        val description = obj.str("description", "").take(160)
        val rawRes = obj.optJSONArray("resources")
        val resources = mutableListOf<String>()
        if (rawRes != null) {
            for (i in 0 until rawRes.length()) {
                val elem = rawRes.opt(i)
                when (elem) {
                    is JSONObject -> {
                        val resName = elem.str("name")
                        if (resName.isNotEmpty()) resources.add(resName)
                    }
                    is String -> if (elem.isNotBlank()) resources.add(elem.trim())
                }
            }
        }
        val baseUrl = cleanUrl.removeSuffix("/manifest.json")
        return AddonConfig(
            key = key,
            id = id,
            name = name,
            description = description,
            url = cleanUrl,
            baseUrl = baseUrl,
            maskedUrl = maskManifestUrl(cleanUrl),
            resources = resources.distinct(),
        )
    }

    fun parseGenresFromManifest(json: String, kind: String): List<String> {
        val obj = JSONObject(json)
        val catalogs = obj.optJSONArray("catalogs") ?: return emptyList()
        for (i in 0 until catalogs.length()) {
            val cat = catalogs.optJSONObject(i) ?: continue
            if (cat.str("type") == kind && cat.str("id") == "top") {
                val extra = cat.optJSONArray("extra") ?: continue
                for (j in 0 until extra.length()) {
                    val ex = extra.optJSONObject(j) ?: continue
                    if (ex.str("name") == "genre") {
                        return ex.optJSONArray("options").toStringList().distinct()
                    }
                }
            }
        }
        return emptyList()
    }

    fun parseCinemetaCatalog(json: String, fallbackKind: String, limit: Int = 48): List<MediaItem> {
        val obj = JSONObject(json)
        val metas = obj.optJSONArray("metas") ?: return emptyList()
        val out = ArrayList<MediaItem>(minOf(metas.length(), limit))
        val seen = HashSet<String>()
        for (i in 0 until metas.length()) {
            if (out.size >= limit) break
            val item = metas.optJSONObject(i) ?: continue
            val imdbId = item.str("imdb_id").ifEmpty { item.str("id") }
            if (!isValidImdbId(imdbId) || !seen.add(imdbId)) continue
            var kind = item.str("type", fallbackKind)
            if (kind != "movie" && kind != "series") kind = fallbackKind
            val title = item.str("name").ifEmpty { item.str("title", imdbId) }
            val year = item.str("releaseInfo").ifEmpty { item.str("year") }.take(9)
            out.add(
                MediaItem(
                    imdbId = imdbId,
                    kind = kind,
                    title = title,
                    year = year,
                    imdbRating = item.str("imdbRating"),
                    poster = item.str("poster"),
                    genres = item.optJSONArray("genres").toStringList(limit = 3),
                )
            )
        }
        return out
    }

    fun parseImdbSuggest(json: String, kind: String): List<MediaItem> {
        val obj = JSONObject(json)
        val entries = obj.optJSONArray("d") ?: return emptyList()
        val allowedQids = if (kind == "movie") setOf("movie", "tvMovie") else setOf("tvSeries", "tvMiniSeries")
        val out = ArrayList<MediaItem>()
        val seen = HashSet<String>()
        for (i in 0 until entries.length()) {
            val entry = entries.optJSONObject(i) ?: continue
            val imdbId = entry.str("id")
            if (!isValidImdbId(imdbId) || !seen.add(imdbId)) continue
            val qid = entry.str("qid")
            if (qid.isNotEmpty() && qid !in allowedQids) continue
            var poster = entry.optJSONObject("i")?.str("imageUrl").orEmpty()
            if (poster.startsWith("https://")) {
                poster = poster.replace(Regex("\\._V1_.*\\.jpg$"), "._V1_UX500_.jpg")
            }
            out.add(
                MediaItem(
                    imdbId = imdbId,
                    kind = kind,
                    title = entry.str("l", imdbId),
                    year = entry.str("y").take(9),
                    imdbRating = "",
                    poster = poster,
                    genres = emptyList(),
                )
            )
        }
        return out
    }

    fun parseCinemetaMeta(json: String, kind: String, imdbId: String): MediaMeta {
        val root = JSONObject(json)
        val meta = root.optJSONObject("meta")
            ?: throw IllegalStateException("Título não encontrado no catálogo.")
        val seasonsMap = linkedMapOf<Int, MutableList<EpisodeItem>>()
        val videos = meta.optJSONArray("videos")
        if (videos != null) {
            for (i in 0 until videos.length()) {
                val vid = videos.optJSONObject(i) ?: continue
                val season = vid.optInt("season", 0)
                val episode = vid.optInt("episode", 0)
                if (season <= 0 && episode <= 0) continue
                val epId = vid.str("id", "$imdbId:$season:$episode")
                val epTitle = vid.str("name").ifEmpty { vid.str("title", "Episódio $episode") }
                seasonsMap.getOrPut(season) { mutableListOf() }.add(
                    EpisodeItem(
                        id = epId,
                        season = season,
                        episode = episode,
                        title = epTitle,
                        overview = vid.str("overview"),
                        thumbnail = vid.str("thumbnail"),
                        released = vid.str("released").take(10),
                    )
                )
            }
        }
        val seasons = seasonsMap.entries
            .sortedBy { it.key }
            .map { (seasonNum, eps) ->
                SeasonGroup(season = seasonNum, episodes = eps.sortedBy { it.episode })
            }

        return MediaMeta(
            imdbId = imdbId,
            kind = kind,
            title = meta.str("name", imdbId),
            year = meta.str("releaseInfo").ifEmpty { meta.str("year") },
            runtime = meta.str("runtime"),
            imdbRating = meta.str("imdbRating"),
            description = meta.str("description"),
            genres = meta.optJSONArray("genres").toStringList(limit = 5),
            cast = meta.optJSONArray("cast").toStringList(limit = 8),
            director = meta.optJSONArray("director").toStringList(limit = 3),
            poster = meta.str("poster"),
            background = meta.str("background"),
            seasons = seasons,
        )
    }

    fun formatSizeBytes(sizeBytes: Long): String {
        if (sizeBytes <= 0L) return ""
        val gb = sizeBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        if (gb >= 1.0) {
            return String.format(Locale.US, "%.2f GB", gb)
        }
        val mb = maxOf(1L, Math.round(sizeBytes.toDouble() / (1024.0 * 1024.0)))
        return "$mb MB"
    }

    private fun cleanAddonText(raw: String): String {
        var text = raw
            .replace("⚡", " Instant ")
            .replace("🌎", "")
            .replace("📝", "Sub: ")
        text = EMOJI_STRIP_REGEX.replace(text, "")
        return text.replace(Regex("[ \\t]+"), " ").trim()
    }

    private fun detectAudioLanguages(combinedText: String): List<String> {
        val audioPart = combinedText.split(SUB_SPLIT_REGEX, limit = 2).firstOrNull().orEmpty()
        return LANG_RULES.mapNotNull { (label, pattern) ->
            if (pattern.containsMatchIn(audioPart)) label else null
        }
    }

    fun parseAddonStreams(json: String, addonName: String): List<StreamSource> {
        val obj = JSONObject(json)
        val arr = obj.optJSONArray("streams") ?: return emptyList()
        val limit = minOf(arr.length(), 60)
        val out = ArrayList<StreamSource>(limit)

        for (i in 0 until limit) {
            val item = arr.optJSONObject(i) ?: continue
            val url = item.str("url")
            val infoHash = item.str("infoHash")
            if (url.isEmpty() && infoHash.isEmpty()) continue

            val hints = item.optJSONObject("behaviorHints")
            val rawName = item.str("name", addonName)
            val rawDesc = item.str("description").ifEmpty { item.str("title") }
            val filename = cleanAddonText(hints?.str("filename").orEmpty()).take(180)
            val cleanName = cleanAddonText(rawName).replace("[TB Instant ]", "[TB Instant]").take(90)

            val descLines = rawDesc.lines()
                .map { cleanAddonText(it) }
                .filter { it.isNotEmpty() && (filename.isEmpty() || !it.contains(filename)) }
            val summary = descLines.joinToString(" · ").take(220).ifEmpty { cleanName }

            val combined = "$rawName $rawDesc $filename"
            val resRaw = RES_REGEX.find(combined)?.groupValues?.get(1)?.uppercase(Locale.ROOT) ?: "SD"
            val resolution = when (resRaw) {
                "4K", "2160P", "UHD" -> "4K"
                "1080P", "720P", "480P" -> resRaw.lowercase(Locale.ROOT)
                else -> "SD"
            }

            val videoSize = hints?.optLong("videoSize", 0L)?.coerceAtLeast(0L) ?: 0L
            var sizeLabel = formatSizeBytes(videoSize)
            if (sizeLabel.isEmpty()) {
                sizeLabel = SIZE_REGEX.find(combined)?.groupValues?.get(1)?.uppercase(Locale.ROOT).orEmpty()
            }

            val languages = detectAudioLanguages(combined)
            val isDirectHttp = url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)
            val isCached = isDirectHttp && (
                rawName.contains("⚡") ||
                    rawName.contains("TB") ||
                    rawName.contains("RD") ||
                    rawName.contains("AD") ||
                    combined.contains("instant", ignoreCase = true)
                )

            val proxyHeaders = linkedMapOf<String, String>()
            val reqHeaders = hints?.optJSONObject("proxyHeaders")?.optJSONObject("request")
            if (reqHeaders != null) {
                val keys = reqHeaders.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val v = reqHeaders.str(key)
                    if (key.lowercase(Locale.ROOT) in setOf("user-agent", "referer", "origin") &&
                        !v.contains('\r') && !v.contains('\n') && v.isNotEmpty()
                    ) {
                        proxyHeaders[key] = v
                    }
                }
            }

            out.add(
                StreamSource(
                    addonName = addonName,
                    name = cleanName,
                    summary = summary,
                    filename = filename,
                    url = url,
                    infoHash = infoHash,
                    resolution = resolution,
                    sizeLabel = sizeLabel,
                    sizeBytes = videoSize,
                    languages = languages,
                    isCached = isCached,
                    proxyHeaders = proxyHeaders,
                )
            )
        }
        return out
    }

    fun sortStreams(streams: List<StreamSource>): List<StreamSource> {
        return streams.sortedWith(
            compareBy<StreamSource>(
                { !it.isPlayable },
                { !it.isCached },
                { RES_RANK[it.resolution] ?: 5 },
                { "Português" !in it.languages && "Dual Áudio" !in it.languages },
            )
        )
    }

    fun parseAddonSubtitles(json: String, addonName: String): List<SubtitleItem> {
        val obj = JSONObject(json)
        val arr = obj.optJSONArray("subtitles") ?: return emptyList()
        val limit = minOf(arr.length(), 40)
        val out = ArrayList<SubtitleItem>(limit)
        for (i in 0 until limit) {
            val item = arr.optJSONObject(i) ?: continue
            val url = item.str("url")
            if (!url.startsWith("https://", ignoreCase = true)) continue
            val lang = item.str("lang", "und").lowercase(Locale.ROOT)
            val rel = item.str("id").take(60)
            val label = buildString {
                append(lang.uppercase(Locale.ROOT))
                if (rel.isNotEmpty()) append(" · $rel")
            }
            out.add(SubtitleItem(url = url, lang = lang, label = label, addonName = addonName))
        }
        return out
    }

    fun sortSubtitles(subs: List<SubtitleItem>): List<SubtitleItem> {
        return subs
            .distinctBy { it.url }
            .sortedBy { SUB_LANG_PRIORITY[it.lang] ?: 9 }
            .take(40)
    }
}

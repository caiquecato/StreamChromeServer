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
            val s = Parsers.decodeHtmlEntities(opt(i)?.toString()?.trim().orEmpty())
            if (s.isNotEmpty() && !s.equals("null", ignoreCase = true)) {
                out.add(s)
            }
        }
    }
    return out
}

object Parsers {

    private val IMDB_ID_REGEX = Regex("^tt\\d{7,10}$")
    private val SIZE_REGEX = Regex("(\\d+(?:[.,]\\d+)?\\s*(?:GB|MB))", RegexOption.IGNORE_CASE)
    private val SUB_SPLIT_REGEX = Regex("(?:\\bsub(?:titles|s)?\\s*:|📝)", RegexOption.IGNORE_CASE)
    private val SUB_STOP_REGEX = Regex("\\r?\\n|[📦📊📡🔍⚡💾🌱👤🎬🎥🎞🎧🗣]")
    private val CACHED_TAG_REGEX = Regex("(?<!-)\\b(?:TB|RD|AD|PM)\\b|(?<!WEB-)\\bDL\\b")
    private val CACHED_WORD_REGEX = Regex("\\b(?:instant|ready)\\b", RegexOption.IGNORE_CASE)
    private val NUMERIC_DEC_ENTITY = Regex("&#(\\d+);")
    private val NUMERIC_HEX_ENTITY = Regex("&#x([0-9a-fA-F]+);")

    private val RES_RULES: List<Pair<String, Regex>> = listOf(
        "4K" to Regex("\\b(?:2160p|4k|uhd|ultra\\s*hd)\\b", RegexOption.IGNORE_CASE),
        "1440p" to Regex("\\b(?:1440p|qhd)\\b", RegexOption.IGNORE_CASE),
        "1080p" to Regex("\\b(?:1080p|fhd|full\\s*hd)\\b", RegexOption.IGNORE_CASE),
        "720p" to Regex("(?<![A-Za-z0-9-])(?:720p|hd)\\b", RegexOption.IGNORE_CASE),
        "480p" to Regex("\\b480p\\b", RegexOption.IGNORE_CASE),
    )

    private val LANG_RULES: List<Pair<String, Regex>> = listOf(
        "pt" to Regex("\\b(?:portuguese|portugu[eê]s|pt-?br|dublad[oa]|nacional|pob|por)\\b|🇧🇷|🇵🇹", RegexOption.IGNORE_CASE),
        "en" to Regex("\\b(?:english|eng)\\b|🇬🇧|🇺🇸|🇦🇺|🇨🇦", RegexOption.IGNORE_CASE),
        "es" to Regex("\\b(?:spanish|espa[nñ]ol|latino|spa|esp)\\b|🇪🇸|🇲🇽|🇦🇷|🇨🇴|💃🏻?", RegexOption.IGNORE_CASE),
        "fr" to Regex("\\b(?:french|fran[cç]ais|fre|fra)\\b|🇫🇷", RegexOption.IGNORE_CASE),
        "de" to Regex("\\b(?:german|deutsch|ger|deu)\\b|🇩🇪", RegexOption.IGNORE_CASE),
        "it" to Regex("\\b(?:italian|italiano|ita)\\b|🇮🇹", RegexOption.IGNORE_CASE),
        "ja" to Regex("\\b(?:japanese|jpn|jap)\\b|🇯🇵", RegexOption.IGNORE_CASE),
        "ko" to Regex("\\b(?:korean|kor)\\b|🇰🇷", RegexOption.IGNORE_CASE),
        "ru" to Regex("\\b(?:russian|rus)\\b|🇷🇺", RegexOption.IGNORE_CASE),
        "uk" to Regex("\\b(?:ukrainian|ukr)\\b|🇺🇦", RegexOption.IGNORE_CASE),
        "tr" to Regex("\\b(?:turkish|t[uü]rk[cç]e)\\b|🇹🇷", RegexOption.IGNORE_CASE),
        "hi" to Regex("\\b(?:hindi|hin)\\b|🇮🇳", RegexOption.IGNORE_CASE),
        "zh" to Regex("\\b(?:chinese|mandarin|cantonese|zho)\\b|🇨🇳|🇹🇼|🇭🇰", RegexOption.IGNORE_CASE),
        "ar" to Regex("\\barabic\\b|🇸🇦|🇦🇪|🇪🇬", RegexOption.IGNORE_CASE),
        "pl" to Regex("\\b(?:polish|polski)\\b|🇵🇱", RegexOption.IGNORE_CASE),
        "cs" to Regex("\\b(?:czech|cze)\\b|🇨🇿", RegexOption.IGNORE_CASE),
        "nl" to Regex("\\b(?:dutch|nld|dut)\\b|🇳🇱", RegexOption.IGNORE_CASE),
        "sv" to Regex("\\b(?:swedish|svenska|swe)\\b|🇸🇪", RegexOption.IGNORE_CASE),
        "da" to Regex("\\b(?:danish|dansk)\\b|🇩🇰", RegexOption.IGNORE_CASE),
        "fi" to Regex("\\b(?:finnish|suomi)\\b|🇫🇮", RegexOption.IGNORE_CASE),
        "no" to Regex("\\b(?:norwegian|norsk)\\b|🇳🇴", RegexOption.IGNORE_CASE),
        "ro" to Regex("\\b(?:romanian|rom[aâ]n[aă])\\b|🇷🇴", RegexOption.IGNORE_CASE),
        "hu" to Regex("\\b(?:hungarian|magyar)\\b|🇭🇺", RegexOption.IGNORE_CASE),
        "el" to Regex("\\bgreek\\b|🇬🇷", RegexOption.IGNORE_CASE),
        "he" to Regex("\\b(?:hebrew|heb)\\b|🇮🇱", RegexOption.IGNORE_CASE),
        "th" to Regex("\\bthai\\b|🇹🇭", RegexOption.IGNORE_CASE),
        "id" to Regex("\\bindonesian\\b|🇮🇩", RegexOption.IGNORE_CASE),
        "ms" to Regex("\\b(?:malay|bahasa\\s+melayu|msa)\\b|🇲🇾", RegexOption.IGNORE_CASE),
        "vi" to Regex("\\bvietnamese\\b|🇻🇳", RegexOption.IGNORE_CASE),
        "bg" to Regex("\\b(?:bulgarian|bul)\\b|🇧🇬", RegexOption.IGNORE_CASE),
        "sk" to Regex("\\b(?:slovak|slk)\\b|🇸🇰", RegexOption.IGNORE_CASE),
        "hr" to Regex("\\b(?:croatian|hrv)\\b|🇭🇷", RegexOption.IGNORE_CASE),
        "sr" to Regex("\\b(?:serbian|srp)\\b|🇷🇸", RegexOption.IGNORE_CASE),
        "sl" to Regex("\\b(?:slovenian|slv)\\b|🇸🇮", RegexOption.IGNORE_CASE),
        "dual" to Regex("\\b(?:dual\\s*audio|multi|dual)\\b", RegexOption.IGNORE_CASE),
    )

    private val RES_RANK = mapOf(
        "4K" to 0,
        "1440p" to 1,
        "1080p" to 2,
        "720p" to 3,
        "480p" to 4,
        "SD" to 5,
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

    fun decodeHtmlEntities(raw: String): String {
        if (!raw.contains('&')) return raw
        var text = raw
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&#039;", "'")
            .replace("&#x27;", "'")
            .replace("&quot;", "\"")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
        text = NUMERIC_DEC_ENTITY.replace(text) { m ->
            val code = m.groupValues[1].toIntOrNull()
            if (code != null && code in 32..0x10FFFF) String(Character.toChars(code)) else m.value
        }
        text = NUMERIC_HEX_ENTITY.replace(text) { m ->
            val code = m.groupValues[1].toIntOrNull(16)
            if (code != null && code in 32..0x10FFFF) String(Character.toChars(code)) else m.value
        }
        return text.replace("&amp;", "&")
    }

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
            throw IllegalArgumentException("Invalid manifest URL.")
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
        val host = uri.host?.trim().orEmpty()
        val path = uri.rawPath.orEmpty()
        if (scheme != "https" || host.isEmpty() || !uri.rawUserInfo.isNullOrEmpty() || !path.endsWith("/manifest.json")) {
            throw IllegalArgumentException("Paste a valid HTTPS URL ending in /manifest.json.")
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
        val name = decodeHtmlEntities(obj.str("name", host)).take(80)
        val rawId = obj.str("id", "addon-$key")
        val id = if (rawId.startsWith("http://") || rawId.startsWith("https://")) "addon-$key" else rawId
        val description = decodeHtmlEntities(obj.str("description", "")).take(160)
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
        val baseUrl = cleanUrl.substringBefore('?').removeSuffix("/manifest.json")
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
            val title = decodeHtmlEntities(item.str("name").ifEmpty { item.str("title", imdbId) })
            val year = decodeHtmlEntities(item.str("releaseInfo").ifEmpty { item.str("year") }).take(9)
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
                    title = decodeHtmlEntities(entry.str("l", imdbId)),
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
            ?: throw IllegalStateException("Title not found.")
        val seasonsMap = linkedMapOf<Int, MutableList<EpisodeItem>>()
        val videos = meta.optJSONArray("videos")
        if (videos != null) {
            for (i in 0 until videos.length()) {
                val vid = videos.optJSONObject(i) ?: continue
                val season = vid.optInt("season", 0)
                val episode = vid.optInt("episode", 0)
                if (season <= 0 && episode <= 0) continue
                val epId = vid.str("id", "$imdbId:$season:$episode")
                val epTitle = decodeHtmlEntities(vid.str("name").ifEmpty { vid.str("title", "Episode $episode") })
                seasonsMap.getOrPut(season) { mutableListOf() }.add(
                    EpisodeItem(
                        id = epId,
                        season = season,
                        episode = episode,
                        title = epTitle,
                        overview = decodeHtmlEntities(vid.str("overview")),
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
            title = decodeHtmlEntities(meta.str("name", imdbId)),
            year = decodeHtmlEntities(meta.str("releaseInfo").ifEmpty { meta.str("year") }),
            runtime = decodeHtmlEntities(meta.str("runtime")),
            imdbRating = meta.str("imdbRating"),
            description = decodeHtmlEntities(meta.str("description")),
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
        return decodeHtmlEntities(raw).replace(Regex("[ \\t]+"), " ").trim()
    }

    private fun extractAudioAndSubDesc(rawDesc: String): Pair<String, String> {
        val parts = rawDesc.split(SUB_SPLIT_REGEX, limit = 2)
        val descAudio = parts.firstOrNull().orEmpty()
        if (parts.size < 2) return descAudio to ""
        var tail = parts[1].trimStart(' ', '\t')
        tail = when {
            tail.startsWith("\r\n") -> tail.substring(2)
            tail.startsWith('\n') || tail.startsWith('\r') -> tail.substring(1)
            else -> tail
        }
        val descSub = tail.split(SUB_STOP_REGEX, limit = 2).firstOrNull().orEmpty()
        return descAudio to descSub
    }

    private fun detectLanguagesIn(text: String, includeDual: Boolean): List<String> {
        if (text.isBlank()) return emptyList()
        return LANG_RULES.mapNotNull { (code, pattern) ->
            if ((includeDual || code != "dual") && pattern.containsMatchIn(text)) code else null
        }
    }

    private fun truncatePreservingSurrogates(text: String, maxChars: Int): String {
        if (text.length <= maxChars) return text
        val cut = if (Character.isHighSurrogate(text[maxChars - 1])) maxChars - 1 else maxChars
        return text.substring(0, cut)
    }

    fun parseAddonStreams(json: String, addonName: String): List<StreamSource> {
        val obj = JSONObject(json)
        val arr = obj.optJSONArray("streams") ?: return emptyList()
        val limit = minOf(arr.length(), 500)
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
            val cleanName = cleanAddonText(rawName).take(90)

            val descLines = rawDesc.lines()
                .map { cleanAddonText(it) }
                .filter { it.isNotEmpty() && (filename.isEmpty() || !it.contains(filename)) }
            val summary = truncatePreservingSurrogates(descLines.joinToString(" · "), 500).ifEmpty { cleanName }

            val combined = "$rawName $rawDesc $filename"
            val resolution = RES_RULES.firstOrNull { (_, pattern) -> pattern.containsMatchIn(combined) }?.first ?: "SD"

            val videoSize = hints?.optLong("videoSize", 0L)?.coerceAtLeast(0L) ?: 0L
            var sizeLabel = formatSizeBytes(videoSize)
            if (sizeLabel.isEmpty()) {
                sizeLabel = SIZE_REGEX.find(combined)?.groupValues?.get(1)?.uppercase(Locale.ROOT).orEmpty()
            }

            val (descAudio, descSub) = extractAudioAndSubDesc(rawDesc)
            val languages = detectLanguagesIn("$rawName $descAudio $filename", includeDual = true)
            val subtitleLanguages = detectLanguagesIn(descSub, includeDual = false)
            val isDirectHttp = url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)
            val isCached = isDirectHttp && (
                combined.contains("⚡") ||
                    CACHED_WORD_REGEX.containsMatchIn(combined) ||
                    CACHED_TAG_REGEX.containsMatchIn(combined)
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
                    subtitleLanguages = subtitleLanguages,
                )
            )
        }
        return out
    }

    fun sortStreams(streams: List<StreamSource>, preferredLangCode: String = "pt"): List<StreamSource> {
        return streams.sortedWith(
            compareBy<StreamSource>(
                { !it.isPlayable },
                { !it.isCached },
                { RES_RANK[it.resolution] ?: 5 },
                { preferredLangCode !in it.languages && "dual" !in it.languages },
            )
        )
    }

    fun filterStreams(
        streams: List<StreamSource>,
        resolution: String = "",
        langCode: String = "",
    ): List<StreamSource> {
        val subFilter = if (langCode.startsWith("sub:")) langCode.removePrefix("sub:") else ""
        return streams.filter { stream ->
            val resOk = resolution.isBlank() || stream.resolution.equals(resolution, ignoreCase = true)
            val langOk = when {
                langCode.isBlank() -> true
                subFilter.isNotEmpty() -> subFilter in stream.subtitleLanguages
                else -> langCode in stream.languages
            }
            resOk && langOk
        }
    }

    fun normalizeSubtitleLang(rawLang: String): String {
        return when (val clean = rawLang.trim().lowercase(Locale.ROOT)) {
            "portuguese (br)", "portuguese (brazil)", "pt-br", "pt_br", "pob" -> "pt-br"
            "portuguese" -> "por"
            "english" -> "eng"
            "spanish" -> "spa"
            "" -> "und"
            else -> clean
        }
    }

    fun cleanSubtitleRelease(rawId: String): String {
        return decodeHtmlEntities(rawId)
            .replace(Regex("^v3\\+\\d+\\|", RegexOption.IGNORE_CASE), "")
            .trim()
            .take(60)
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
            val lang = normalizeSubtitleLang(item.str("lang", "und"))
            val rel = cleanSubtitleRelease(item.str("id"))
            val label = rel.ifEmpty { addonName }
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

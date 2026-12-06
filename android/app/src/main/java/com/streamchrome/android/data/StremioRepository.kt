package com.streamchrome.android.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object StremioRepository {

    private const val CINEMETA_BASE = "https://v3-cinemeta.strem.io"
    private const val IMDB_SUGGEST_BASE = "https://v3.sg.media-imdb.com/suggestion"
    private const val USER_AGENT = "StreamChromeAndroid/1.2"

    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val translateCache = ConcurrentHashMap<String, String>()
    private val genresCache = ConcurrentHashMap<String, List<String>>()

    private suspend fun getString(url: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("HTTP ${resp.code}")
            }
            resp.body?.string().orEmpty()
        }
    }

    private fun encodeUrlPart(value: String): String {
        return URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }

    suspend fun fetchGenres(kind: String): List<String> {
        genresCache[kind]?.let { return it }
        return try {
            val json = getString("$CINEMETA_BASE/manifest.json")
            val genres = Parsers.parseGenresFromManifest(json, kind)
            if (genres.isNotEmpty()) {
                genresCache[kind] = genres
            }
            genres
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun discover(
        kind: String,
        catalog: String = "top",
        search: String = "",
        genre: String = "",
    ): List<MediaItem> = coroutineScope {
        val safeKind = if (kind == "series") "series" else "movie"
        val query = search.trim()

        if (query.isNotEmpty()) {
            if (Parsers.isValidImdbId(query)) {
                try {
                    val meta = fetchMeta(safeKind, query, translateLang = null)
                    return@coroutineScope listOf(
                        MediaItem(
                            imdbId = meta.imdbId,
                            kind = meta.kind,
                            title = meta.title,
                            year = meta.year,
                            imdbRating = meta.imdbRating,
                            poster = meta.poster,
                            genres = meta.genres.take(3),
                        )
                    )
                } catch (_: Exception) {
                    // Fallback to text search
                }
            }

            val firstChar = query.firstOrNull { it.isLetterOrDigit() }?.lowercaseChar() ?: 'x'
            val encodedQ = encodeUrlPart(query)

            val cinemetaDeferred = async {
                runCatching {
                    val raw = getString("$CINEMETA_BASE/catalog/$safeKind/top/search=$encodedQ.json")
                    Parsers.parseCinemetaCatalog(raw, safeKind, limit = 40)
                }.getOrDefault(emptyList())
            }
            val suggestDeferred = async {
                runCatching {
                    val raw = getString("$IMDB_SUGGEST_BASE/$firstChar/$encodedQ.json")
                    Parsers.parseImdbSuggest(raw, safeKind)
                }.getOrDefault(emptyList())
            }

            val merged = LinkedHashMap<String, MediaItem>()
            for (item in cinemetaDeferred.await() + suggestDeferred.await()) {
                merged.putIfAbsent(item.imdbId, item)
            }
            var list = merged.values.toList()
            if (genre.isNotBlank()) {
                list = list.filter { genre in it.genres }
            }
            return@coroutineScope list.take(40)
        }

        val safeCatalog = if (catalog == "imdbRating") "imdbRating" else "top"
        val extra = if (genre.isNotBlank()) "/genre=${encodeUrlPart(genre.trim())}" else ""
        val raw = getString("$CINEMETA_BASE/catalog/$safeKind/$safeCatalog$extra.json")
        Parsers.parseCinemetaCatalog(raw, safeKind, limit = 48)
    }

    suspend fun fetchMeta(kind: String, imdbId: String, translateLang: String? = null): MediaMeta {
        val safeKind = if (kind == "series") "series" else "movie"
        if (!Parsers.isValidImdbId(imdbId)) {
            throw IllegalArgumentException("Invalid IMDb ID.")
        }
        val raw = getString("$CINEMETA_BASE/meta/$safeKind/$imdbId.json")
        val meta = Parsers.parseCinemetaMeta(raw, safeKind, imdbId)
        val desc = if (!translateLang.isNullOrBlank() && translateLang != "en" && meta.description.isNotBlank()) {
            translateText(meta.description, translateLang)
        } else {
            meta.description
        }
        return meta.copy(description = desc)
    }

    suspend fun translateText(text: String, targetLang: String): String {
        val clean = text.trim()
        val lang = targetLang.trim().lowercase().take(2)
        if (clean.isEmpty() || lang !in setOf("pt", "es")) return clean
        val cacheKey = "$lang:$clean"
        translateCache[cacheKey]?.let { return it }
        return try {
            val encoded = encodeUrlPart(clean)
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$lang&dt=t&q=$encoded"
            val body = getString(url)
            val outer = JSONArray(body)
            val segments = outer.optJSONArray(0) ?: return clean
            val sb = StringBuilder()
            for (i in 0 until segments.length()) {
                val seg = segments.optJSONArray(i) ?: continue
                val piece = seg.optString(0, "")
                if (piece.isNotEmpty() && piece != "null") sb.append(piece)
            }
            val translated = sb.toString().trim().ifEmpty { clean }
            if (translateCache.size > 500) translateCache.clear()
            translateCache[cacheKey] = translated
            translated
        } catch (_: Exception) {
            clean
        }
    }

    suspend fun validateAddon(manifestUrl: String): AddonConfig {
        val normalized = Parsers.normalizeManifestUrl(manifestUrl)
        val raw = getString(normalized)
        return Parsers.parseAddonManifest(normalized, raw)
    }

    suspend fun fetchStreams(
        addons: List<AddonConfig>,
        kind: String,
        videoId: String,
        preferredLangCode: String = "pt",
    ): List<StreamSource> = coroutineScope {
        if (addons.isEmpty()) return@coroutineScope emptyList()
        val safeKind = if (kind == "series") "series" else "movie"
        val encodedId = encodeUrlPart(videoId).replace("%3A", ":")
        val jobs = addons.map { addon ->
            async {
                runCatching {
                    val endpoint = "${addon.baseUrl}/stream/$safeKind/$encodedId.json"
                    val raw = getString(endpoint)
                    Parsers.parseAddonStreams(raw, addon.name)
                }.getOrDefault(emptyList())
            }
        }
        Parsers.sortStreams(jobs.awaitAll().flatten(), preferredLangCode)
    }

    suspend fun fetchSubtitles(addons: List<AddonConfig>, kind: String, videoId: String): List<SubtitleItem> =
        coroutineScope {
            val subAddons = addons.filter { it.resources.isEmpty() || "subtitles" in it.resources }
            if (subAddons.isEmpty()) return@coroutineScope emptyList()
            val safeKind = if (kind == "series") "series" else "movie"
            val encodedId = encodeUrlPart(videoId).replace("%3A", ":")
            val jobs = subAddons.map { addon ->
                async {
                    runCatching {
                        val endpoint = "${addon.baseUrl}/subtitles/$safeKind/$encodedId.json"
                        val raw = getString(endpoint)
                        Parsers.parseAddonSubtitles(raw, addon.name)
                    }.getOrDefault(emptyList())
                }
            }
            Parsers.sortSubtitles(jobs.awaitAll().flatten())
        }
}

package com.streamchrome.android.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class AppStorage(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getAddons(): List<AddonConfig> {
        val raw = prefs.getString(KEY_ADDONS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<AddonConfig>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val url = obj.str("url")
                if (url.isEmpty()) continue
                val key = obj.str("key", Parsers.sha256Short(url))
                out.add(
                    AddonConfig(
                        key = key,
                        id = obj.str("id", "addon-$key"),
                        name = obj.str("name", "Addon"),
                        description = obj.str("description"),
                        url = url,
                        baseUrl = obj.str("baseUrl", url.removeSuffix("/manifest.json")),
                        maskedUrl = obj.str("maskedUrl", Parsers.maskManifestUrl(url)),
                        resources = obj.optJSONArray("resources").toStringList(),
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveAddon(addon: AddonConfig): List<AddonConfig> {
        val next = (getAddons().filterNot { it.url == addon.url } + addon).takeLast(20)
        writeAddons(next)
        return next
    }

    fun removeAddon(keyOrUrl: String): List<AddonConfig> {
        val next = getAddons().filterNot { it.key == keyOrUrl || it.url == keyOrUrl }
        writeAddons(next)
        return next
    }

    private fun writeAddons(addons: List<AddonConfig>) {
        val arr = JSONArray()
        for (a in addons) {
            arr.put(
                JSONObject().apply {
                    put("key", a.key)
                    put("id", a.id)
                    put("name", a.name)
                    put("description", a.description)
                    put("url", a.url)
                    put("baseUrl", a.baseUrl)
                    put("maskedUrl", a.maskedUrl)
                    put("resources", JSONArray(a.resources))
                }
            )
        }
        prefs.edit().putString(KEY_ADDONS, arr.toString()).apply()
    }

    fun getWatchProgressList(): List<WatchProgress> {
        val raw = prefs.getString(KEY_PROGRESS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<WatchProgress>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val videoId = obj.str("videoId")
                val imdbId = obj.str("imdbId")
                if (videoId.isEmpty() || imdbId.isEmpty()) continue
                val positionMs = obj.optLong("positionMs", 0L)
                val durationMs = obj.optLong("durationMs", 0L)
                if (!Parsers.shouldResume(positionMs, durationMs)) continue
                out.add(
                    WatchProgress(
                        videoId = videoId,
                        imdbId = imdbId,
                        kind = obj.str("kind", "movie"),
                        title = obj.str("title", imdbId),
                        subtitle = obj.str("subtitle"),
                        poster = obj.str("poster"),
                        positionMs = positionMs,
                        durationMs = durationMs,
                        updatedAtMs = obj.optLong("updatedAtMs", 0L),
                    )
                )
            }
            out.sortedByDescending { it.updatedAtMs }.take(30)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getProgress(videoId: String): WatchProgress? {
        return getWatchProgressList().firstOrNull { it.videoId == videoId }
    }

    fun upsertProgress(entry: WatchProgress) {
        val current = getWatchProgressList().filterNot { it.videoId == entry.videoId }
        val next = if (Parsers.shouldResume(entry.positionMs, entry.durationMs)) {
            (listOf(entry) + current).take(30)
        } else {
            current
        }
        val arr = JSONArray()
        for (p in next) {
            arr.put(
                JSONObject().apply {
                    put("videoId", p.videoId)
                    put("imdbId", p.imdbId)
                    put("kind", p.kind)
                    put("title", p.title)
                    put("subtitle", p.subtitle)
                    put("poster", p.poster)
                    put("positionMs", p.positionMs)
                    put("durationMs", p.durationMs)
                    put("updatedAtMs", p.updatedAtMs)
                }
            )
        }
        prefs.edit().putString(KEY_PROGRESS, arr.toString()).apply()
    }

    fun clearWatchProgress() {
        prefs.edit().remove(KEY_PROGRESS).apply()
    }

    fun getFavorites(): List<FavoriteItem> {
        val raw = prefs.getString(KEY_FAVORITES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<FavoriteItem>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val imdbId = obj.str("imdbId")
                if (imdbId.isEmpty()) continue
                out.add(
                    FavoriteItem(
                        imdbId = imdbId,
                        kind = obj.str("kind", "movie"),
                        title = obj.str("title", imdbId),
                        year = obj.str("year"),
                        imdbRating = obj.str("imdbRating"),
                        poster = obj.str("poster"),
                        updatedAtMs = obj.optLong("updatedAtMs", 0L),
                    )
                )
            }
            out.sortedByDescending { it.updatedAtMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun toggleFavorite(item: FavoriteItem): List<FavoriteItem> {
        val current = getFavorites()
        val exists = current.any { it.imdbId == item.imdbId && it.kind == item.kind }
        val next = if (exists) {
            current.filterNot { it.imdbId == item.imdbId && it.kind == item.kind }
        } else {
            listOf(item.copy(updatedAtMs = System.currentTimeMillis())) + current
        }
        val arr = JSONArray()
        for (f in next) {
            arr.put(
                JSONObject().apply {
                    put("imdbId", f.imdbId)
                    put("kind", f.kind)
                    put("title", f.title)
                    put("year", f.year)
                    put("imdbRating", f.imdbRating)
                    put("poster", f.poster)
                    put("updatedAtMs", f.updatedAtMs)
                }
            )
        }
        prefs.edit().putString(KEY_FAVORITES, arr.toString()).apply()
        return next
    }

    fun getWatchedIds(): Set<String> {
        return prefs.getStringSet(KEY_WATCHED, emptySet())?.toSet().orEmpty()
    }

    fun toggleWatched(id: String): Set<String> {
        val clean = id.trim()
        if (clean.isEmpty()) return getWatchedIds()
        val next = getWatchedIds().toMutableSet()
        if (!next.add(clean)) next.remove(clean)
        prefs.edit().putStringSet(KEY_WATCHED, next).apply()
        return next
    }

    fun markWatched(id: String): Set<String> {
        val clean = id.trim()
        if (clean.isEmpty()) return getWatchedIds()
        val next = getWatchedIds().toMutableSet()
        if (next.add(clean)) {
            prefs.edit().putStringSet(KEY_WATCHED, next).apply()
        }
        return next
    }

    fun getPreferences(): AppPreferences {
        val savedLang = AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, null))
            ?: AppLanguage.fromSystem()
        val style = AppearanceStyle.fromId(prefs.getString(KEY_STYLE, null))
        val theme = ThemeMode.fromId(prefs.getString(KEY_THEME, null))
        val density = PosterDensity.fromId(prefs.getString(KEY_POSTER_DENSITY, null))
        val legacyPt = prefs.getBoolean(KEY_TRANSLATE_PT_LEGACY, true)
        val translateSynopses = if (prefs.contains(KEY_TRANSLATE_SYNOPSES)) {
            prefs.getBoolean(KEY_TRANSLATE_SYNOPSES, true)
        } else {
            legacyPt
        }
        val autoResume = prefs.getBoolean(KEY_AUTO_RESUME, true)
        val seekStepSec = prefs.getInt(KEY_SEEK_STEP, 10).takeIf { it in setOf(10, 15, 30) } ?: 10
        return AppPreferences(
            language = savedLang,
            style = style,
            themeMode = theme,
            posterDensity = density,
            translateSynopses = translateSynopses,
            autoResume = autoResume,
            seekStepSec = seekStepSec,
        )
    }

    fun savePreferences(appPrefs: AppPreferences) {
        prefs.edit()
            .putString(KEY_LANGUAGE, appPrefs.language.code)
            .putString(KEY_STYLE, appPrefs.style.id)
            .putString(KEY_THEME, appPrefs.themeMode.id)
            .putString(KEY_POSTER_DENSITY, appPrefs.posterDensity.id)
            .putBoolean(KEY_TRANSLATE_SYNOPSES, appPrefs.translateSynopses)
            .putBoolean(KEY_AUTO_RESUME, appPrefs.autoResume)
            .putInt(KEY_SEEK_STEP, appPrefs.seekStepSec)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "streamchrome_android_prefs"
        private const val KEY_ADDONS = "stremio_addons_v1"
        private const val KEY_PROGRESS = "watch_progress_v1"
        private const val KEY_FAVORITES = "favorites_v1"
        private const val KEY_WATCHED = "watched_ids_v1"
        private const val KEY_TRANSLATE_PT_LEGACY = "translate_synopsis_pt_v1"
        private const val KEY_LANGUAGE = "app_language_v1"
        private const val KEY_STYLE = "appearance_style_v1"
        private const val KEY_THEME = "theme_mode_v1"
        private const val KEY_POSTER_DENSITY = "poster_density_v1"
        private const val KEY_TRANSLATE_SYNOPSES = "translate_synopses_v1"
        private const val KEY_AUTO_RESUME = "auto_resume_v1"
        private const val KEY_SEEK_STEP = "seek_step_sec_v1"
    }
}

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

    fun getTranslateSynopsisPt(): Boolean {
        return prefs.getBoolean(KEY_TRANSLATE_PT, true)
    }

    fun setTranslateSynopsisPt(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TRANSLATE_PT, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "streamchrome_android_prefs"
        private const val KEY_ADDONS = "stremio_addons_v1"
        private const val KEY_PROGRESS = "watch_progress_v1"
        private const val KEY_TRANSLATE_PT = "translate_synopsis_pt_v1"
    }
}

package com.streamchrome.android.data

import java.util.Locale

enum class AppLanguage(val code: String, val label: String) {
    EN("en", "English"),
    PT("pt", "Português"),
    ES("es", "Español");

    companion object {
        fun fromCode(code: String?): AppLanguage? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }

        fun fromSystem(): AppLanguage {
            val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
            return when {
                lang.startsWith("pt") -> PT
                lang.startsWith("es") -> ES
                else -> EN
            }
        }
    }
}

enum class AppearanceStyle(val id: String, val displayName: String) {
    PRIME("prime", "Obsidian Prime"),
    NOIR("noir", "Editorial Noir"),
    AMBER("amber", "Studio Amber"),
    GLASS("glass", "Glass Horizon"),
    DAYLIGHT("daylight", "Daylight Gallery");

    companion object {
        fun fromId(id: String?): AppearanceStyle = when (id) {
            "prime", "cinema" -> PRIME
            "noir", "classic" -> NOIR
            "amber", "studio" -> AMBER
            "glass" -> GLASS
            "daylight", "library" -> DAYLIGHT
            else -> GLASS
        }
    }
}

enum class ThemeMode(val id: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromId(id: String?): ThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class PosterDensity(val id: String) {
    COMPACT("compact"),
    STANDARD("standard"),
    COMFORTABLE("comfortable");

    companion object {
        fun fromId(id: String?): PosterDensity =
            entries.firstOrNull { it.id == id } ?: COMPACT
    }
}

data class AppPreferences(
    val language: AppLanguage = AppLanguage.fromSystem(),
    val style: AppearanceStyle = AppearanceStyle.GLASS,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val posterDensity: PosterDensity = PosterDensity.COMPACT,
    val translateSynopses: Boolean = true,
    val autoResume: Boolean = true,
    val seekStepSec: Int = 10,
)

data class MediaItem(
    val imdbId: String,
    val kind: String,
    val title: String,
    val year: String = "",
    val imdbRating: String = "",
    val poster: String = "",
    val genres: List<String> = emptyList(),
)

data class FavoriteItem(
    val imdbId: String,
    val kind: String,
    val title: String,
    val year: String = "",
    val imdbRating: String = "",
    val poster: String = "",
    val updatedAtMs: Long = 0L,
)

data class EpisodeItem(
    val id: String,
    val season: Int,
    val episode: Int,
    val title: String,
    val overview: String = "",
    val thumbnail: String = "",
    val released: String = "",
)

data class SeasonGroup(
    val season: Int,
    val episodes: List<EpisodeItem>,
)

data class MediaMeta(
    val imdbId: String,
    val kind: String,
    val title: String,
    val year: String = "",
    val runtime: String = "",
    val imdbRating: String = "",
    val description: String = "",
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: List<String> = emptyList(),
    val poster: String = "",
    val background: String = "",
    val seasons: List<SeasonGroup> = emptyList(),
)

data class AddonConfig(
    val key: String,
    val id: String,
    val name: String,
    val description: String,
    val url: String,
    val baseUrl: String,
    val maskedUrl: String,
    val resources: List<String> = emptyList(),
)

data class StreamSource(
    val addonName: String,
    val name: String,
    val summary: String,
    val filename: String,
    val url: String,
    val infoHash: String,
    val resolution: String,
    val sizeLabel: String,
    val sizeBytes: Long,
    val languages: List<String>,
    val isCached: Boolean,
    val proxyHeaders: Map<String, String> = emptyMap(),
) {
    val isPlayable: Boolean
        get() = url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)
}

data class SubtitleItem(
    val url: String,
    val lang: String,
    val label: String,
    val addonName: String,
)

data class WatchProgress(
    val videoId: String,
    val imdbId: String,
    val kind: String,
    val title: String,
    val subtitle: String = "",
    val poster: String = "",
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

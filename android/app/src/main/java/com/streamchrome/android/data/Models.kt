package com.streamchrome.android.data

data class MediaItem(
    val imdbId: String,
    val kind: String,
    val title: String,
    val year: String = "",
    val imdbRating: String = "",
    val poster: String = "",
    val genres: List<String> = emptyList(),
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

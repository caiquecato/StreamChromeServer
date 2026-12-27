package com.streamchrome.android.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.streamchrome.android.cast.DlnaDevice
import com.streamchrome.android.data.AddonConfig
import com.streamchrome.android.data.AppLanguage
import com.streamchrome.android.data.AppPreferences
import com.streamchrome.android.data.AppStorage
import com.streamchrome.android.data.AppStrings
import com.streamchrome.android.data.AppUpdateInfo
import com.streamchrome.android.data.AppUpdater
import com.streamchrome.android.data.AppearanceStyle
import com.streamchrome.android.data.EpisodeItem
import com.streamchrome.android.data.FavoriteItem
import com.streamchrome.android.data.MediaItem
import com.streamchrome.android.data.MediaMeta
import com.streamchrome.android.data.PosterDensity
import com.streamchrome.android.data.StreamSource
import com.streamchrome.android.data.StremioRepository
import com.streamchrome.android.data.SubtitleItem
import com.streamchrome.android.data.ThemeMode
import com.streamchrome.android.data.WatchProgress
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val kind: String = "movie",
    val catalog: String = "top",
    val genre: String = "",
    val searchInput: String = "",
    val appliedSearch: String = "",
    val genres: List<String> = emptyList(),
    val items: List<MediaItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

data class DetailUiState(
    val meta: MediaMeta? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val selectedSeason: Int = 1,
    val selectedEpisode: EpisodeItem? = null,
    val streams: List<StreamSource> = emptyList(),
    val streamsLoading: Boolean = false,
    val streamsError: String? = null,
    val subtitles: List<SubtitleItem> = emptyList(),
)

data class SettingsUiState(
    val manifestInput: String = "",
    val isValidating: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
)

data class UpdateUiState(
    val currentVersion: String = "1.0.0",
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val progressPct: Int = 0,
    val info: AppUpdateInfo? = null,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val downloadedApkPath: String? = null,
)

data class ConnectedCastTarget(
    val name: String,
    val isChromecast: Boolean,
    val routeId: String? = null,
    val dlnaDevice: DlnaDevice? = null,
)

data class PlaybackLaunchRequest(
    val videoId: String,
    val imdbId: String,
    val kind: String,
    val title: String,
    val subtitle: String,
    val poster: String,
    val stream: StreamSource,
    val subtitles: List<SubtitleItem>,
    val resumePositionMs: Long,
    val nextEpisode: EpisodeItem? = null,
)

class StreamChromeViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = AppStorage(application)

    private val _preferences = MutableStateFlow(storage.getPreferences())
    val preferences: StateFlow<AppPreferences> = _preferences.asStateFlow()

    private val _addons = MutableStateFlow(storage.getAddons())
    val addons: StateFlow<List<AddonConfig>> = _addons.asStateFlow()

    private val _watchProgressList = MutableStateFlow(storage.getWatchProgressList())
    val watchProgressList: StateFlow<List<WatchProgress>> = _watchProgressList.asStateFlow()

    private val _favorites = MutableStateFlow(storage.getFavorites())
    val favorites: StateFlow<List<FavoriteItem>> = _favorites.asStateFlow()

    private val _watchedIds = MutableStateFlow(storage.getWatchedIds())
    val watchedIds: StateFlow<Set<String>> = _watchedIds.asStateFlow()

    fun toggleFavorite(item: FavoriteItem) {
        _favorites.value = storage.toggleFavorite(item)
    }

    fun toggleWatched(id: String) {
        _watchedIds.value = storage.toggleWatched(id)
    }

    private val _homeState = MutableStateFlow(HomeUiState(isLoading = true))
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _detailState = MutableStateFlow(DetailUiState())
    val detailState: StateFlow<DetailUiState> = _detailState.asStateFlow()

    private val _settingsState = MutableStateFlow(SettingsUiState())
    val settingsState: StateFlow<SettingsUiState> = _settingsState.asStateFlow()

    private val _updateState = MutableStateFlow(
        UpdateUiState(currentVersion = AppUpdater.installedVersionName(application))
    )
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _activePlayback = MutableStateFlow<PlaybackLaunchRequest?>(null)
    val activePlayback: StateFlow<PlaybackLaunchRequest?> = _activePlayback.asStateFlow()

    private val _castTarget = MutableStateFlow<ConnectedCastTarget?>(null)
    val castTarget: StateFlow<ConnectedCastTarget?> = _castTarget.asStateFlow()

    private val _isLoadingNextEpisode = MutableStateFlow(false)
    val isLoadingNextEpisode: StateFlow<Boolean> = _isLoadingNextEpisode.asStateFlow()

    private var homeJob: Job? = null
    private var detailJob: Job? = null
    private var streamsJob: Job? = null
    private var nextEpJob: Job? = null

    init {
        loadHome()
        checkForUpdates(silent = true)
    }

    private fun strings() = AppStrings.forLang(_preferences.value.language)

    private fun updatePrefs(transform: (AppPreferences) -> AppPreferences) {
        val next = transform(_preferences.value)
        _preferences.value = next
        storage.savePreferences(next)
    }

    fun setCastTarget(target: ConnectedCastTarget?) {
        _castTarget.value = target
    }

    fun setLanguage(language: AppLanguage) {
        val prev = _preferences.value.language
        if (prev == language) return
        updatePrefs { it.copy(language = language) }
        val activeMeta = _detailState.value.meta
        if (activeMeta != null) {
            loadDetail(activeMeta.kind, activeMeta.imdbId, _detailState.value.selectedEpisode?.id, forceReload = true)
        }
    }

    fun setStyle(style: AppearanceStyle) = updatePrefs { it.copy(style = style) }
    fun setThemeMode(themeMode: ThemeMode) = updatePrefs { it.copy(themeMode = themeMode) }
    fun setPosterDensity(density: PosterDensity) = updatePrefs { it.copy(posterDensity = density) }

    fun setTranslateSynopses(enabled: Boolean) {
        updatePrefs { it.copy(translateSynopses = enabled) }
        val activeMeta = _detailState.value.meta
        if (activeMeta != null) {
            loadDetail(activeMeta.kind, activeMeta.imdbId, _detailState.value.selectedEpisode?.id, forceReload = true)
        }
    }

    fun setAutoResume(enabled: Boolean) = updatePrefs { it.copy(autoResume = enabled) }
    fun setSeekStepSec(sec: Int) = updatePrefs { it.copy(seekStepSec = sec) }

    fun selectKind(kind: String) {
        if (_homeState.value.kind == kind) return
        _homeState.update { it.copy(kind = kind, genre = "", appliedSearch = "", searchInput = "") }
        loadHome()
    }

    fun selectCatalog(catalog: String) {
        if (_homeState.value.catalog == catalog && _homeState.value.appliedSearch.isEmpty()) return
        _homeState.update { it.copy(catalog = catalog, appliedSearch = "", searchInput = "") }
        loadHome()
    }

    fun selectGenre(genre: String) {
        val next = if (_homeState.value.genre == genre) "" else genre
        _homeState.update { it.copy(genre = next, appliedSearch = "") }
        loadHome()
    }

    fun updateSearchInput(text: String) {
        _homeState.update { it.copy(searchInput = text) }
    }

    fun submitSearch() {
        val q = _homeState.value.searchInput.trim()
        _homeState.update { it.copy(appliedSearch = q) }
        loadHome()
    }

    fun clearSearch() {
        _homeState.update { it.copy(searchInput = "", appliedSearch = "") }
        loadHome()
    }

    fun loadHome() {
        val snap = _homeState.value
        homeJob?.cancel()
        homeJob = viewModelScope.launch {
            _homeState.update { it.copy(isLoading = true, error = null) }
            try {
                val genresDeferred = async { StremioRepository.fetchGenres(snap.kind) }
                val itemsDeferred = async {
                    StremioRepository.discover(
                        kind = snap.kind,
                        catalog = snap.catalog,
                        search = snap.appliedSearch,
                        genre = snap.genre,
                    )
                }
                val genres = genresDeferred.await()
                val items = itemsDeferred.await()
                _homeState.update {
                    it.copy(
                        genres = genres,
                        items = items,
                        isLoading = false,
                        error = null,
                    )
                }
            } catch (_: Exception) {
                _homeState.update {
                    it.copy(
                        isLoading = false,
                        error = strings().catalogLoadError,
                    )
                }
            }
        }
    }

    fun loadDetail(kind: String, imdbId: String, preferredVideoId: String? = null, forceReload: Boolean = false) {
        val existingMeta = _detailState.value.meta
        if (!forceReload && existingMeta != null && existingMeta.kind == kind && existingMeta.imdbId == imdbId) {
            // Preserve selected season, episode, and loaded streams when returning from the player.
            if (!preferredVideoId.isNullOrBlank() &&
                existingMeta.kind == "series" &&
                _detailState.value.selectedEpisode?.id != preferredVideoId
            ) {
                val matchedEp = existingMeta.seasons.asSequence()
                    .flatMap { it.episodes.asSequence() }
                    .firstOrNull { it.id == preferredVideoId }
                if (matchedEp != null) {
                    _detailState.update { it.copy(selectedSeason = matchedEp.season, selectedEpisode = matchedEp) }
                    loadStreamsForVideoId("series", matchedEp.id)
                }
            }
            return
        }
        detailJob?.cancel()
        streamsJob?.cancel()
        _detailState.value = DetailUiState(isLoading = true)

        detailJob = viewModelScope.launch {
            try {
                val prefs = _preferences.value
                val translateLang = if (prefs.translateSynopses && prefs.language != AppLanguage.EN) {
                    prefs.language.code
                } else {
                    null
                }
                val meta = StremioRepository.fetchMeta(
                    kind = kind,
                    imdbId = imdbId,
                    translateLang = translateLang,
                )
                if (meta.kind == "series" && meta.seasons.isNotEmpty()) {
                    val matchedEp = if (!preferredVideoId.isNullOrBlank()) {
                        meta.seasons.asSequence().flatMap { it.episodes.asSequence() }
                            .firstOrNull { it.id == preferredVideoId }
                    } else {
                        null
                    }
                    val targetSeason = matchedEp?.season
                        ?: (meta.seasons.firstOrNull { it.season >= 1 } ?: meta.seasons.first()).season
                    val seasonEpisodes = meta.seasons.firstOrNull { it.season == targetSeason }?.episodes.orEmpty()
                    val targetEp = matchedEp ?: seasonEpisodes.firstOrNull()
                    _detailState.update {
                        it.copy(
                            meta = meta,
                            isLoading = false,
                            selectedSeason = targetSeason,
                            selectedEpisode = targetEp,
                        )
                    }
                    if (targetEp != null) {
                        loadStreamsForVideoId("series", targetEp.id)
                    }
                } else {
                    _detailState.update { it.copy(meta = meta, isLoading = false) }
                    loadStreamsForVideoId(meta.kind, meta.imdbId)
                }
            } catch (_: Exception) {
                _detailState.update {
                    it.copy(
                        isLoading = false,
                        error = strings().titleUnavailable,
                    )
                }
            }
        }
    }

    fun selectSeason(season: Int) {
        val meta = _detailState.value.meta ?: return
        val episodes = meta.seasons.firstOrNull { it.season == season }?.episodes.orEmpty()
        val firstEp = episodes.firstOrNull()
        _detailState.update {
            it.copy(selectedSeason = season, selectedEpisode = firstEp)
        }
        if (firstEp != null) {
            loadStreamsForVideoId("series", firstEp.id)
        }
    }

    fun selectEpisode(episode: EpisodeItem) {
        _detailState.update { it.copy(selectedEpisode = episode) }
        loadStreamsForVideoId("series", episode.id)
    }

    fun reloadStreams() {
        val detail = _detailState.value
        val meta = detail.meta ?: return
        val videoId = if (meta.kind == "series") detail.selectedEpisode?.id ?: return else meta.imdbId
        loadStreamsForVideoId(meta.kind, videoId)
    }

    private fun loadStreamsForVideoId(kind: String, videoId: String) {
        streamsJob?.cancel()
        val configuredAddons = _addons.value
        val s = strings()
        if (configuredAddons.isEmpty()) {
            _detailState.update {
                it.copy(
                    streams = emptyList(),
                    streamsLoading = false,
                    streamsError = s.noAddonsConfiguredError,
                    subtitles = emptyList(),
                )
            }
            return
        }

        _detailState.update {
            it.copy(streams = emptyList(), streamsLoading = true, streamsError = null, subtitles = emptyList())
        }

        val preferredLang = _preferences.value.language.code
        streamsJob = viewModelScope.launch {
            try {
                val streamsDeferred = async {
                    StremioRepository.fetchStreamsDetailed(configuredAddons, kind, videoId, preferredLang)
                }
                val subsDeferred = async {
                    StremioRepository.fetchSubtitles(configuredAddons, kind, videoId)
                }
                val result = streamsDeferred.await()
                val subs = subsDeferred.await()
                _detailState.update {
                    it.copy(
                        streams = result.streams,
                        subtitles = subs,
                        streamsLoading = false,
                        streamsError = when {
                            result.streams.isNotEmpty() -> null
                            result.errors.isNotEmpty() -> result.errors.joinToString(" · ")
                            else -> strings().noSourcesFoundError
                        },
                    )
                }
            } catch (_: Exception) {
                _detailState.update {
                    it.copy(
                        streamsLoading = false,
                        streamsError = strings().streamsFetchError,
                    )
                }
            }
        }
    }

    fun findNextEpisode(meta: MediaMeta?, currentVideoId: String?): EpisodeItem? {
        if (meta == null || meta.kind != "series" || currentVideoId.isNullOrBlank()) return null
        val ordered = meta.seasons
            .filter { it.season >= 1 }
            .sortedBy { it.season }
            .flatMap { season -> season.episodes.sortedBy { it.episode } }
        val idx = ordered.indexOfFirst { it.id == currentVideoId }
        return if (idx >= 0 && idx + 1 < ordered.size) ordered[idx + 1] else null
    }

    fun preparePlayback(stream: StreamSource): Boolean {
        if (!stream.isPlayable) return false
        val detail = _detailState.value
        val meta = detail.meta ?: return false
        val ep = if (meta.kind == "series") detail.selectedEpisode else null
        val videoId = ep?.id ?: meta.imdbId
        val subtitleLabel = if (ep != null) {
            "S%02dE%02d · %s".format(ep.season, ep.episode, ep.title)
        } else {
            meta.year
        }
        val resumeMs = if (_preferences.value.autoResume) {
            storage.getProgress(videoId)?.positionMs ?: 0L
        } else {
            0L
        }
        val nextEp = if (ep != null) findNextEpisode(meta, ep.id) else null
        _activePlayback.value = PlaybackLaunchRequest(
            videoId = videoId,
            imdbId = meta.imdbId,
            kind = meta.kind,
            title = meta.title,
            subtitle = subtitleLabel,
            poster = meta.poster,
            stream = stream,
            subtitles = detail.subtitles,
            resumePositionMs = resumeMs,
            nextEpisode = nextEp,
        )
        return true
    }

    fun playNextEpisode() {
        val current = _activePlayback.value ?: return
        val nextEp = current.nextEpisode ?: return
        val meta = _detailState.value.meta ?: return
        if (_isLoadingNextEpisode.value) return
        val configuredAddons = _addons.value
        if (configuredAddons.isEmpty()) return

        val preferredLang = _preferences.value.language.code
        nextEpJob?.cancel()
        nextEpJob = viewModelScope.launch {
            _isLoadingNextEpisode.value = true
            try {
                val streamsDeferred = async {
                    StremioRepository.fetchStreamsDetailed(configuredAddons, "series", nextEp.id, preferredLang)
                }
                val subsDeferred = async {
                    StremioRepository.fetchSubtitles(configuredAddons, "series", nextEp.id)
                }
                val result = streamsDeferred.await()
                val subs = subsDeferred.await()
                val playable = result.streams.filter { it.isPlayable }
                val chosen = playable.firstOrNull {
                    it.isCached && it.resolution == current.stream.resolution && it.addonName == current.stream.addonName
                } ?: playable.firstOrNull {
                    it.isCached && it.resolution == current.stream.resolution
                } ?: playable.firstOrNull {
                    it.isCached
                } ?: playable.firstOrNull()

                if (chosen != null) {
                    _detailState.update {
                        it.copy(
                            selectedSeason = nextEp.season,
                            selectedEpisode = nextEp,
                            streams = result.streams,
                            subtitles = subs,
                            streamsLoading = false,
                            streamsError = null,
                        )
                    }
                    val resumeMs = if (_preferences.value.autoResume) {
                        storage.getProgress(nextEp.id)?.positionMs ?: 0L
                    } else {
                        0L
                    }
                    _activePlayback.value = PlaybackLaunchRequest(
                        videoId = nextEp.id,
                        imdbId = meta.imdbId,
                        kind = "series",
                        title = meta.title,
                        subtitle = "S%02dE%02d · %s".format(nextEp.season, nextEp.episode, nextEp.title),
                        poster = meta.poster,
                        stream = chosen,
                        subtitles = subs,
                        resumePositionMs = resumeMs,
                        nextEpisode = findNextEpisode(meta, nextEp.id),
                    )
                }
            } catch (_: Exception) {
                // Keep current playback open on transient fetch failure.
            } finally {
                _isLoadingNextEpisode.value = false
            }
        }
    }

    fun savePlaybackProgress(positionMs: Long, durationMs: Long) {
        val req = _activePlayback.value ?: return
        if (durationMs <= 0L) return
        storage.upsertProgress(
            WatchProgress(
                videoId = req.videoId,
                imdbId = req.imdbId,
                kind = req.kind,
                title = req.title,
                subtitle = req.subtitle,
                poster = req.poster,
                positionMs = positionMs,
                durationMs = durationMs,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
        if (durationMs > 0L && positionMs >= (durationMs * 0.90).toLong()) {
            _watchedIds.value = storage.markWatched(req.videoId)
            if (req.kind == "movie") {
                _watchedIds.value = storage.markWatched(req.imdbId)
            }
        }
        _watchProgressList.value = storage.getWatchProgressList()
    }

    fun updateManifestInput(value: String) {
        _settingsState.update { it.copy(manifestInput = value, message = null, isError = false) }
    }

    fun addAddon() {
        val raw = _settingsState.value.manifestInput.trim()
        val s = strings()
        if (raw.isEmpty()) {
            _settingsState.update { it.copy(message = s.pasteManifestError, isError = true) }
            return
        }
        viewModelScope.launch {
            _settingsState.update { it.copy(isValidating = true, message = null, isError = false) }
            try {
                val cfg = StremioRepository.validateAddon(raw)
                val next = storage.saveAddon(cfg)
                _addons.value = next
                _settingsState.update {
                    it.copy(
                        manifestInput = "",
                        isValidating = false,
                        message = strings().addonAddedMessage(cfg.name),
                        isError = false,
                    )
                }
            } catch (_: Exception) {
                _settingsState.update {
                    it.copy(
                        isValidating = false,
                        message = strings().addonValidateError,
                        isError = true,
                    )
                }
            }
        }
    }

    fun removeAddon(key: String) {
        _addons.value = storage.removeAddon(key)
        _settingsState.update { it.copy(message = strings().addonRemovedMessage, isError = false) }
    }

    fun clearWatchHistory() {
        storage.clearWatchProgress()
        _watchProgressList.value = emptyList()
        _settingsState.update { it.copy(message = strings().historyClearedMessage, isError = false) }
    }

    fun checkForUpdates(silent: Boolean = false) {
        val curState = _updateState.value
        if (curState.checking || curState.downloading) return
        val currentVersion = AppUpdater.installedVersionName(getApplication())
        viewModelScope.launch {
            _updateState.update {
                it.copy(
                    currentVersion = currentVersion,
                    checking = true,
                    statusMessage = if (silent) it.statusMessage else null,
                    isError = false,
                )
            }
            try {
                val info = AppUpdater.checkLatest(currentVersion)
                val msg = when {
                    info.available -> strings().updateAvailable(info.latestVersion)
                    !silent -> strings().upToDate
                    else -> null
                }
                _updateState.update {
                    it.copy(
                        currentVersion = currentVersion,
                        checking = false,
                        info = info,
                        statusMessage = msg,
                        isError = false,
                    )
                }
            } catch (_: Exception) {
                _updateState.update {
                    it.copy(
                        currentVersion = currentVersion,
                        checking = false,
                        statusMessage = if (silent) it.statusMessage else strings().updateFailed,
                        isError = !silent,
                    )
                }
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val state = _updateState.value
        val info = state.info
        if (state.downloading || info == null || !info.available) return
        val context = getApplication<Application>()
        val existingPath = state.downloadedApkPath
        if (!existingPath.isNullOrBlank()) {
            val cachedFile = java.io.File(existingPath)
            if (cachedFile.isFile && cachedFile.length() > 0L) {
                try {
                    val launched = AppUpdater.installApk(context, cachedFile)
                    _updateState.update {
                        it.copy(
                            statusMessage = if (launched) strings().updateAvailable(info.latestVersion) else strings().installPermissionHint,
                            isError = false,
                        )
                    }
                    return
                } catch (_: Exception) {
                    // Fall through to fresh download
                }
            }
        }
        viewModelScope.launch {
            _updateState.update {
                it.copy(
                    downloading = true,
                    progressPct = 0,
                    statusMessage = strings().downloadingUpdate(0),
                    isError = false,
                )
            }
            try {
                val file = AppUpdater.downloadApk(context, info) { pct ->
                    _updateState.update {
                        it.copy(
                            progressPct = pct,
                            statusMessage = strings().downloadingUpdate(pct),
                        )
                    }
                }
                val launched = AppUpdater.installApk(context, file)
                _updateState.update {
                    it.copy(
                        downloading = false,
                        progressPct = 100,
                        downloadedApkPath = file.absolutePath,
                        statusMessage = if (launched) strings().updateAvailable(info.latestVersion) else strings().installPermissionHint,
                        isError = false,
                    )
                }
            } catch (_: Exception) {
                _updateState.update {
                    it.copy(
                        downloading = false,
                        statusMessage = strings().updateFailed,
                        isError = true,
                    )
                }
            }
        }
    }
}

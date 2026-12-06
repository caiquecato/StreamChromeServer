package com.streamchrome.android.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.streamchrome.android.data.AddonConfig
import com.streamchrome.android.data.AppStorage
import com.streamchrome.android.data.EpisodeItem
import com.streamchrome.android.data.MediaItem
import com.streamchrome.android.data.MediaMeta
import com.streamchrome.android.data.StreamSource
import com.streamchrome.android.data.StremioRepository
import com.streamchrome.android.data.SubtitleItem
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
)

class StreamChromeViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = AppStorage(application)

    private val _addons = MutableStateFlow(storage.getAddons())
    val addons: StateFlow<List<AddonConfig>> = _addons.asStateFlow()

    private val _translateSynopsisPt = MutableStateFlow(storage.getTranslateSynopsisPt())
    val translateSynopsisPt: StateFlow<Boolean> = _translateSynopsisPt.asStateFlow()

    private val _watchProgressList = MutableStateFlow(storage.getWatchProgressList())
    val watchProgressList: StateFlow<List<WatchProgress>> = _watchProgressList.asStateFlow()

    private val _homeState = MutableStateFlow(HomeUiState(isLoading = true))
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _detailState = MutableStateFlow(DetailUiState())
    val detailState: StateFlow<DetailUiState> = _detailState.asStateFlow()

    private val _settingsState = MutableStateFlow(SettingsUiState())
    val settingsState: StateFlow<SettingsUiState> = _settingsState.asStateFlow()

    private val _activePlayback = MutableStateFlow<PlaybackLaunchRequest?>(null)
    val activePlayback: StateFlow<PlaybackLaunchRequest?> = _activePlayback.asStateFlow()

    private var homeJob: Job? = null
    private var detailJob: Job? = null
    private var streamsJob: Job? = null

    init {
        loadHome()
    }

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
            } catch (err: Exception) {
                _homeState.update {
                    it.copy(
                        isLoading = false,
                        error = err.message ?: "Não foi possível carregar o catálogo.",
                    )
                }
            }
        }
    }

    fun loadDetail(kind: String, imdbId: String, preferredVideoId: String? = null) {
        detailJob?.cancel()
        streamsJob?.cancel()
        _detailState.value = DetailUiState(isLoading = true)

        detailJob = viewModelScope.launch {
            try {
                val meta = StremioRepository.fetchMeta(
                    kind = kind,
                    imdbId = imdbId,
                    translateToPt = _translateSynopsisPt.value,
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
            } catch (err: Exception) {
                _detailState.update {
                    it.copy(
                        isLoading = false,
                        error = err.message ?: "Não foi possível carregar detalhes do título.",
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
        if (configuredAddons.isEmpty()) {
            _detailState.update {
                it.copy(
                    streams = emptyList(),
                    streamsLoading = false,
                    streamsError = "Nenhum addon Stremio/AIOStreams configurado. Adicione um nas Configurações.",
                    subtitles = emptyList(),
                )
            }
            return
        }

        _detailState.update {
            it.copy(streams = emptyList(), streamsLoading = true, streamsError = null, subtitles = emptyList())
        }

        streamsJob = viewModelScope.launch {
            try {
                val streamsDeferred = async { StremioRepository.fetchStreams(configuredAddons, kind, videoId) }
                val subsDeferred = async { StremioRepository.fetchSubtitles(configuredAddons, kind, videoId) }
                val streams = streamsDeferred.await()
                val subs = subsDeferred.await()
                _detailState.update {
                    it.copy(
                        streams = streams,
                        subtitles = subs,
                        streamsLoading = false,
                        streamsError = if (streams.isEmpty()) "Nenhuma fonte encontrada para este título nos addons configurados." else null,
                    )
                }
            } catch (err: Exception) {
                _detailState.update {
                    it.copy(
                        streamsLoading = false,
                        streamsError = err.message ?: "Falha ao consultar fontes no AIOStreams.",
                    )
                }
            }
        }
    }

    fun preparePlayback(stream: StreamSource): Boolean {
        if (!stream.isPlayable) return false
        val detail = _detailState.value
        val meta = detail.meta ?: return false
        val ep = if (meta.kind == "series") detail.selectedEpisode else null
        val videoId = ep?.id ?: meta.imdbId
        val subtitleLabel = if (ep != null) {
            "T%02dE%02d · %s".format(ep.season, ep.episode, ep.title)
        } else {
            meta.year
        }
        val resumeMs = storage.getProgress(videoId)?.positionMs ?: 0L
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
        )
        return true
    }

    fun getSavedResumePosition(videoId: String): Long {
        return storage.getProgress(videoId)?.positionMs ?: 0L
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
        _watchProgressList.value = storage.getWatchProgressList()
    }

    fun updateManifestInput(value: String) {
        _settingsState.update { it.copy(manifestInput = value, message = null, isError = false) }
    }

    fun addAddon() {
        val raw = _settingsState.value.manifestInput.trim()
        if (raw.isEmpty()) {
            _settingsState.update { it.copy(message = "Cole a URL /manifest.json do AIOStreams.", isError = true) }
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
                        message = "Addon \"${cfg.name}\" adicionado com sucesso.",
                        isError = false,
                    )
                }
            } catch (err: Exception) {
                _settingsState.update {
                    it.copy(
                        isValidating = false,
                        message = err.message ?: "Não foi possível validar o addon.",
                        isError = true,
                    )
                }
            }
        }
    }

    fun removeAddon(key: String) {
        _addons.value = storage.removeAddon(key)
        _settingsState.update { it.copy(message = "Addon removido.", isError = false) }
    }

    fun setTranslateSynopsisPt(enabled: Boolean) {
        storage.setTranslateSynopsisPt(enabled)
        _translateSynopsisPt.value = enabled
    }

    fun clearWatchHistory() {
        storage.clearWatchProgress()
        _watchProgressList.value = emptyList()
        _settingsState.update { it.copy(message = "Histórico de Continuar Assistindo limpo.", isError = false) }
    }
}

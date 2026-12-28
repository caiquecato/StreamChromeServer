package com.streamchrome.android.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.streamchrome.android.data.AddonConfig
import com.streamchrome.android.data.AppLanguage
import com.streamchrome.android.data.AppStrings
import com.streamchrome.android.data.EpisodeItem
import com.streamchrome.android.data.FavoriteItem
import com.streamchrome.android.data.MediaMeta
import com.streamchrome.android.data.Parsers
import com.streamchrome.android.data.StreamSource
import com.streamchrome.android.data.WatchProgress
import com.streamchrome.android.ui.ConnectedCastTarget
import com.streamchrome.android.ui.DetailUiState
import com.streamchrome.android.ui.components.BadgePill
import com.streamchrome.android.ui.components.CastDialog
import com.streamchrome.android.ui.components.FocusableCard
import com.streamchrome.android.ui.components.FocusableChip
import com.streamchrome.android.ui.theme.LocalAppPalette
import com.streamchrome.android.ui.theme.LocalStrings

@Composable
fun DetailScreen(
    state: DetailUiState,
    appLanguage: AppLanguage,
    addons: List<AddonConfig>,
    watchProgressList: List<WatchProgress>,
    favorites: List<FavoriteItem> = emptyList(),
    onToggleFavorite: (FavoriteItem) -> Unit = {},
    watchedIds: Set<String> = emptySet(),
    onToggleWatched: (String) -> Unit = {},
    connectedCast: ConnectedCastTarget? = null,
    onCastTargetChange: (ConnectedCastTarget?) -> Unit = {},
    onBack: () -> Unit,
    onSelectSeason: (Int) -> Unit,
    onSelectEpisode: (EpisodeItem) -> Unit,
    onReloadStreams: () -> Unit,
    onPlayStream: (StreamSource) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current
    val isTv = isTvDevice(LocalContext.current)
    val horizontalPad = if (isTv) 36.dp else 16.dp
    var showAppCastDialog by remember { mutableStateOf(false) }
    var pendingCastStream by remember { mutableStateOf<StreamSource?>(null) }
    var selectedResolution by remember(state.streams) { mutableStateOf("") }
    var selectedLang by remember(state.streams) { mutableStateOf("") }
    var showLangFilterDialog by remember { mutableStateOf(false) }

    val resolutionCounts = remember(state.streams) {
        listOf("4K", "1440p", "1080p", "720p", "480p", "SD").mapNotNull { res ->
            val count = state.streams.count { it.resolution.equals(res, ignoreCase = true) }
            if (count > 0) res to count else null
        }
    }
    val languageCounts = remember(state.streams, appLanguage) {
        sortLanguageCounts(state.streams.flatMap { it.languages }, state.streams.map { it.languages }, appLanguage)
    }
    val filteredStreams = remember(state.streams, selectedResolution, selectedLang) {
        Parsers.filterStreams(state.streams, selectedResolution, selectedLang)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .navigationBarsPadding()
    ) {
        when {
            state.isLoading -> {
                CircularProgressIndicator(
                    color = palette.accent,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            state.error != null || state.meta == null -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = state.error ?: strings.titleUnavailable,
                        color = palette.danger,
                        fontSize = 15.sp,
                    )
                    FocusableCard(
                        onClick = onBack,
                        cornerRadius = 10.dp,
                        containerColor = palette.card,
                    ) {
                        Text(
                            text = strings.backToCatalog,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            else -> {
                val meta = state.meta
                val progressMap = watchProgressList.associateBy { it.videoId }
                val ambientBg = meta.background.ifBlank {
                    if (meta.imdbId.isNotBlank()) "https://images.metahub.space/background/large/${meta.imdbId}/img" else meta.poster
                }

                if (ambientBg.isNotBlank()) {
                    AsyncImage(
                        model = ambientBg,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.58f,
                        modifier = Modifier
                            .fillMaxSize()
                            .let { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) it.blur(55.dp) else it },
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x880B0E14),
                                        Color(0xBA0B0E14),
                                        Color(0xDE0B0E14),
                                    )
                                )
                            ),
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    contentPadding = PaddingValues(bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    item {
                        val isFav = favorites.any { it.imdbId == meta.imdbId && it.kind == meta.kind }
                        val isMetaWatched = meta.imdbId in watchedIds
                        DetailHeroSection(
                            meta = meta,
                            appLanguage = appLanguage,
                            isTv = isTv,
                            horizontalPad = horizontalPad,
                            isFavorite = isFav,
                            onToggleFavorite = {
                                onToggleFavorite(
                                    FavoriteItem(
                                        imdbId = meta.imdbId,
                                        kind = meta.kind,
                                        title = meta.title,
                                        year = meta.year,
                                        imdbRating = meta.imdbRating,
                                        poster = meta.poster,
                                    )
                                )
                            },
                            isWatched = isMetaWatched,
                            onToggleWatched = { onToggleWatched(meta.imdbId) },
                            connectedCast = connectedCast,
                            onOpenCast = { showAppCastDialog = true },
                            onBack = onBack,
                        )
                    }

                    // Synopsis + Cast/Director
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = horizontalPad),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (meta.description.isNotBlank()) {
                                Text(
                                    text = meta.description,
                                    color = palette.textPrimary,
                                    fontSize = if (isTv) 15.sp else 14.sp,
                                    lineHeight = 21.sp,
                                )
                            }
                            if (meta.cast.isNotEmpty()) {
                                Text(
                                    text = "${strings.castLabel}: ${meta.cast.joinToString(", ")}",
                                    color = palette.textMuted,
                                    fontSize = 12.sp,
                                )
                            }
                            if (meta.director.isNotEmpty()) {
                                Text(
                                    text = "${strings.directorLabel}: ${meta.director.joinToString(", ")}",
                                    color = palette.textMuted,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }

                    // Seasons & Uniform-Height Episode Cards
                    if (meta.kind == "series" && meta.seasons.isNotEmpty()) {
                        val episodes = meta.seasons.firstOrNull { it.season == state.selectedSeason }?.episodes.orEmpty()
                        item {
                            val seasonListState = rememberLazyListState()
                            LaunchedEffect(state.selectedSeason, meta.seasons) {
                                val targetIdx = meta.seasons.indexOfFirst { it.season == state.selectedSeason }
                                if (targetIdx >= 0) {
                                    seasonListState.animateScrollToItem(targetIdx)
                                }
                            }
                            Column(
                                modifier = Modifier.padding(horizontal = horizontalPad),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = strings.seasonsAndEpisodes,
                                    color = palette.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                LazyRow(
                                    state = seasonListState,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(meta.seasons, key = { it.season }) { seasonGroup ->
                                        FocusableChip(
                                            label = if (seasonGroup.season == 0) {
                                                strings.specials
                                            } else {
                                                strings.seasonShort(seasonGroup.season)
                                            },
                                            selected = seasonGroup.season == state.selectedSeason,
                                            onClick = { onSelectSeason(seasonGroup.season) },
                                        )
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(episodes, key = { it.id }) { ep ->
                                        EpisodeCard(
                                            episode = ep,
                                            selected = state.selectedEpisode?.id == ep.id,
                                            hasProgress = progressMap.containsKey(ep.id),
                                            watched = ep.id in watchedIds,
                                            onToggleWatched = { onToggleWatched(ep.id) },
                                            isTv = isTv,
                                            onClick = { onSelectEpisode(ep) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Streams Section Header
                    item {
                        val activeLabel = if (meta.kind == "series" && state.selectedEpisode != null) {
                            strings.episodeSources(state.selectedEpisode.season, state.selectedEpisode.episode)
                        } else {
                            strings.sources
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPad),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = activeLabel,
                                color = palette.textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            FocusableCard(
                                onClick = onReloadStreams,
                                cornerRadius = 999.dp,
                                containerColor = palette.card,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = strings.refresh,
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(strings.refresh, color = palette.textPrimary, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Stream Resolution + Audio Language Filter Bar (Desktop parity)
                    if (state.streams.isNotEmpty() && !state.streamsLoading) {
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = horizontalPad),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                item {
                                    FocusableChip(
                                        label = strings.allSources(state.streams.size),
                                        selected = selectedResolution.isEmpty(),
                                        onClick = { selectedResolution = "" },
                                        fontSize = 12.sp,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                                items(resolutionCounts, key = { it.first }) { (res, count) ->
                                    FocusableChip(
                                        label = "$res ($count)",
                                        selected = selectedResolution == res,
                                        onClick = {
                                            selectedResolution = if (selectedResolution == res) "" else res
                                        },
                                        fontSize = 12.sp,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                                if (languageCounts.isNotEmpty()) {
                                    item {
                                        val langLabel = if (selectedLang.isEmpty()) {
                                            strings.allLanguages
                                        } else {
                                            val cnt = languageCounts.firstOrNull { it.first == selectedLang }?.second ?: 0
                                            "${AppStrings.audioLangLabel(selectedLang, appLanguage)} ($cnt)"
                                        }
                                        FocusableCard(
                                            onClick = { showLangFilterDialog = true },
                                            cornerRadius = 999.dp,
                                            selected = selectedLang.isNotEmpty(),
                                            containerColor = if (selectedLang.isNotEmpty()) palette.accent else palette.card,
                                            showRestBorder = selectedLang.isEmpty(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = langLabel,
                                                    color = if (selectedLang.isNotEmpty()) palette.onAccent else palette.textPrimary,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.ArrowDropDown,
                                                    contentDescription = strings.filterByLanguage,
                                                    tint = if (selectedLang.isNotEmpty()) palette.onAccent else palette.textPrimary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    when {
                        state.streamsLoading -> {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = horizontalPad, vertical = 20.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CircularProgressIndicator(
                                        color = palette.accent,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = strings.loadingSources,
                                        color = palette.textMuted,
                                        fontSize = 14.sp,
                                    )
                                }
                            }
                        }

                        state.streamsError != null -> {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = horizontalPad),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = state.streamsError,
                                        color = palette.warning,
                                        fontSize = 14.sp,
                                    )
                                    if (addons.isEmpty()) {
                                        FocusableCard(
                                            onClick = onOpenSettings,
                                            containerColor = palette.accent,
                                            focusedColor = palette.accent,
                                            cornerRadius = 10.dp,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Settings,
                                                    contentDescription = null,
                                                    tint = palette.onAccent,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Text(
                                                    text = strings.configureAddonsButton,
                                                    color = palette.onAccent,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        filteredStreams.isEmpty() -> {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = horizontalPad, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = strings.noSourcesMatchFilter,
                                        color = palette.textMuted,
                                        fontSize = 13.sp,
                                    )
                                    FocusableCard(
                                        onClick = {
                                            selectedResolution = ""
                                            selectedLang = ""
                                        },
                                        containerColor = palette.card,
                                        cornerRadius = 8.dp,
                                    ) {
                                        Text(
                                            text = strings.clearFilters,
                                            color = palette.focusBorder,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            itemsIndexed(
                                items = filteredStreams,
                                key = { idx, it -> "${idx}_${it.addonName}_${it.url}_${it.infoHash}" },
                            ) { _, stream ->
                                StreamSourceRow(
                                    stream = stream,
                                    appLanguage = appLanguage,
                                    onClick = {
                                        if (connectedCast != null) {
                                            pendingCastStream = stream
                                        } else {
                                            onPlayStream(stream)
                                        }
                                    },
                                    modifier = Modifier.padding(horizontal = horizontalPad),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLangFilterDialog) {
        LanguageFilterDialog(
            appLanguage = appLanguage,
            selectedLang = selectedLang,
            languageCounts = languageCounts,
            onSelect = { code ->
                selectedLang = code
                showLangFilterDialog = false
            },
            onDismiss = { showLangFilterDialog = false },
        )
    }

    val activeCastStream = pendingCastStream
    val meta = state.meta
    if (showAppCastDialog || activeCastStream != null) {
        val subtitleLabel = if (meta != null && meta.kind == "series" && state.selectedEpisode != null) {
            "S%02dE%02d · %s".format(state.selectedEpisode.season, state.selectedEpisode.episode, state.selectedEpisode.title)
        } else {
            meta?.year.orEmpty()
        }
        val defaultSub = if (activeCastStream != null) {
            state.subtitles.firstOrNull { it.lang.equals(appLanguage.code, ignoreCase = true) }
                ?: state.subtitles.firstOrNull()
        } else null
        CastDialog(
            stream = activeCastStream,
            title = meta?.title.orEmpty(),
            subtitle = subtitleLabel,
            posterUrl = meta?.poster.orEmpty(),
            subtitleUrl = defaultSub?.url,
            subtitleLanguage = defaultSub?.lang,
            subtitleLabel = defaultSub?.label,
            externalSubtitles = if (activeCastStream != null) state.subtitles else emptyList(),
            preferredAudioLanguage = appLanguage.code,
            positionMs = 0L,
            connectedTarget = connectedCast,
            autoCastStream = activeCastStream != null && connectedCast != null,
            onTargetConnected = onCastTargetChange,
            onDismiss = {
                showAppCastDialog = false
                pendingCastStream = null
            },
        )
    }
}

@Composable
private fun DetailHeroSection(
    meta: MediaMeta,
    appLanguage: AppLanguage,
    isTv: Boolean,
    horizontalPad: Dp,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    isWatched: Boolean = false,
    onToggleWatched: () -> Unit = {},
    connectedCast: ConnectedCastTarget? = null,
    onOpenCast: () -> Unit = {},
    onBack: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current
    val bgImage = meta.background.ifBlank { meta.poster }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent),
    ) {
        if (bgImage.isNotBlank()) {
            AsyncImage(
                model = bgImage,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x550B0E14),
                            Color(0x990B0E14),
                            Color(0xCC0B0E14),
                        ),
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad, vertical = if (isTv) 20.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FocusableCard(
                    onClick = onBack,
                    cornerRadius = 999.dp,
                    containerColor = palette.surface.copy(alpha = 0.85f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.back,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(strings.back, color = palette.textPrimary, fontSize = 13.sp)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FocusableCard(
                        onClick = onToggleWatched,
                        cornerRadius = 999.dp,
                        containerColor = if (isWatched) palette.success.copy(alpha = 0.22f) else palette.surface.copy(alpha = 0.85f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = if (isWatched) strings.markUnwatched else strings.markWatched,
                            tint = if (isWatched) palette.success else palette.textPrimary,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(20.dp),
                        )
                    }

                    FocusableCard(
                        onClick = onToggleFavorite,
                        cornerRadius = 999.dp,
                        containerColor = if (isFavorite) palette.accent.copy(alpha = 0.22f) else palette.surface.copy(alpha = 0.85f),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (isFavorite) strings.removeFromFavorites else strings.addToFavorites,
                            tint = if (isFavorite) palette.accent else palette.textPrimary,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(20.dp),
                        )
                    }

                    FocusableCard(
                        onClick = onOpenCast,
                        cornerRadius = 999.dp,
                        containerColor = if (connectedCast != null) palette.accent.copy(alpha = 0.22f) else palette.surface.copy(alpha = 0.85f),
                    ) {
                        Icon(
                            imageVector = if (connectedCast != null) Icons.Default.CastConnected else Icons.Default.Cast,
                            contentDescription = strings.castToTv,
                            tint = if (connectedCast != null) palette.accent else palette.textPrimary,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(20.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Box(
                    modifier = Modifier
                        .width(if (isTv) 136.dp else 104.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.card),
                ) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier
                            .size(30.dp)
                            .align(Alignment.Center),
                    )
                    if (meta.poster.isNotBlank()) {
                        AsyncImage(
                            model = meta.poster,
                            contentDescription = meta.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = meta.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary,
                        fontSize = if (isTv) 26.sp else 21.sp,
                        fontWeight = FontWeight.Bold,
                    )

                    // Single clean typographic metadata line (no badge clutter)
                    val metaParts = buildList {
                        if (meta.year.isNotBlank()) add(meta.year.trim().trimEnd('-', '–').trim())
                        if (meta.runtime.isNotBlank()) add(meta.runtime)
                        if (meta.imdbRating.isNotBlank()) add("★ ${meta.imdbRating}")
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString("  ·  "),
                            color = if (meta.imdbRating.isNotBlank()) palette.textSecondary else palette.textMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    if (meta.genres.isNotEmpty()) {
                        Text(
                            text = meta.genres.take(3)
                                .joinToString(" · ") { AppStrings.genreLabel(it, appLanguage) },
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeCard(
    episode: EpisodeItem,
    selected: Boolean,
    hasProgress: Boolean,
    watched: Boolean = false,
    onToggleWatched: () -> Unit = {},
    isTv: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current
    val cardWidth = if (isTv) 244.dp else 206.dp

    FocusableCard(
        onClick = onClick,
        selected = selected,
        cornerRadius = 10.dp,
        containerColor = palette.surface,
        modifier = Modifier.width(cardWidth),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(palette.card),
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier
                        .size(28.dp)
                        .align(Alignment.Center),
                )
                if (episode.thumbnail.isNotBlank()) {
                    AsyncImage(
                        model = episode.thumbnail,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xCC000000)),
                            )
                        )
                )
                BadgePill(
                    text = "E%02d".format(episode.episode),
                    backgroundColor = if (selected) palette.accent else Color(0xCC0D0E10),
                    textColor = if (selected) palette.onAccent else Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp),
                )
                if (watched) {
                    BadgePill(
                        text = "✓ ${strings.watched}",
                        backgroundColor = palette.success.copy(alpha = 0.26f),
                        textColor = palette.success,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                    )
                } else if (hasProgress) {
                    BadgePill(
                        text = strings.inProgress,
                        backgroundColor = palette.success.copy(alpha = 0.22f),
                        textColor = palette.success,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                    )
                }
            }

            // Fixed height enforces uniform card height across short & long episode titles
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = episode.title,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = episode.released,
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                    FocusableCard(
                        onClick = onToggleWatched,
                        cornerRadius = 999.dp,
                        containerColor = if (watched) palette.success.copy(alpha = 0.22f) else palette.card,
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = if (watched) strings.markUnwatched else strings.markWatched,
                            tint = if (watched) palette.success else palette.textMuted,
                            modifier = Modifier
                                .padding(3.dp)
                                .size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamSourceRow(
    stream: StreamSource,
    appLanguage: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FocusableCard(
            onClick = onClick,
            enabled = stream.isPlayable,
            cornerRadius = 12.dp,
            containerColor = if (stream.isPlayable) palette.surface else palette.background,
            showRestBorder = true,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Left quality + size monolith
                Column(
                    modifier = Modifier.width(64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = stream.resolution,
                        color = if (stream.resolution == "4K") palette.accent else palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    if (stream.sizeLabel.isNotBlank()) {
                        Text(
                            text = stream.sizeLabel,
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                }

                VerticalDivider(
                    color = palette.border,
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 2.dp),
                )

                // Clean stream info stack
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stream.name,
                            color = if (stream.isPlayable) palette.textPrimary else palette.textMuted,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (stream.isCached) {
                            Text(
                                text = strings.instant,
                                color = palette.success,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else if (!stream.isPlayable) {
                            Text(
                                text = strings.requiresDebridHttp,
                                color = palette.warning,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    Text(
                        text = stream.summary,
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (stream.languages.isNotEmpty()) {
                        val orderedAudio = prioritizePreferredLang(stream.languages, appLanguage.code)
                            .take(6)
                            .joinToString(" · ") { AppStrings.audioLangLabel(it, appLanguage) }
                        Text(
                            text = orderedAudio,
                            color = palette.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageFilterDialog(
    appLanguage: AppLanguage,
    selectedLang: String,
    languageCounts: List<Pair<String, Int>>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface, RoundedCornerShape(16.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = strings.filterByLanguage,
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    LanguageFilterRow(
                        label = strings.allLanguages,
                        selected = selectedLang.isEmpty(),
                        onClick = { onSelect("") },
                    )
                }
                items(languageCounts, key = { it.first }) { (code, count) ->
                    LanguageFilterRow(
                        label = "${AppStrings.audioLangLabel(code, appLanguage)} ($count)",
                        selected = selectedLang == code,
                        onClick = { onSelect(code) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                FocusableCard(
                    onClick = onDismiss,
                    cornerRadius = 8.dp,
                    containerColor = palette.card,
                ) {
                    Text(
                        text = strings.close,
                        color = palette.focusBorder,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageFilterRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    FocusableCard(
        onClick = onClick,
        selected = selected,
        cornerRadius = 10.dp,
        containerColor = palette.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                color = palette.textPrimary,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = palette.success,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun sortLanguageCounts(
    flatCodes: List<String>,
    perStreamCodes: List<List<String>>,
    appLanguage: AppLanguage,
): List<Pair<String, Int>> {
    return flatCodes
        .distinct()
        .map { code -> code to perStreamCodes.count { code in it } }
        .sortedWith(
            compareBy<Pair<String, Int>>(
                { it.first != appLanguage.code },
                { -it.second },
                { AppStrings.audioLangLabel(it.first, appLanguage).lowercase() },
            )
        )
}

private fun prioritizePreferredLang(codes: List<String>, preferredCode: String): List<String> {
    if (preferredCode !in codes) return codes
    return listOf(preferredCode) + codes.filter { it != preferredCode }
}

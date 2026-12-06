package com.streamchrome.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.streamchrome.android.data.AddonConfig
import com.streamchrome.android.data.EpisodeItem
import com.streamchrome.android.data.MediaMeta
import com.streamchrome.android.data.StreamSource
import com.streamchrome.android.data.WatchProgress
import com.streamchrome.android.ui.DetailUiState
import com.streamchrome.android.ui.components.BadgePill
import com.streamchrome.android.ui.components.FocusableCard
import com.streamchrome.android.ui.components.FocusableChip
import com.streamchrome.android.ui.theme.AppColors

@Composable
fun DetailScreen(
    state: DetailUiState,
    addons: List<AddonConfig>,
    watchProgressList: List<WatchProgress>,
    onBack: () -> Unit,
    onSelectSeason: (Int) -> Unit,
    onSelectEpisode: (EpisodeItem) -> Unit,
    onReloadStreams: () -> Unit,
    onPlayStream: (StreamSource) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val isTv = isTvDevice(LocalContext.current)
    val horizontalPad = if (isTv) 36.dp else 16.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        when {
            state.isLoading -> {
                CircularProgressIndicator(
                    color = AppColors.Accent,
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
                        text = state.error ?: "Título indisponível.",
                        color = AppColors.Danger,
                        fontSize = 15.sp,
                    )
                    FocusableCard(onClick = onBack, cornerRadius = 10.dp) {
                        Text(
                            text = "Voltar ao catálogo",
                            color = AppColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            else -> {
                val meta = state.meta
                val progressMap = watchProgressList.associateBy { it.videoId }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Hero / Backdrop Header
                    item {
                        DetailHeroSection(
                            meta = meta,
                            isTv = isTv,
                            horizontalPad = horizontalPad,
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
                                    color = AppColors.TextPrimary,
                                    fontSize = if (isTv) 15.sp else 14.sp,
                                    lineHeight = 20.sp,
                                )
                            }
                            if (meta.cast.isNotEmpty()) {
                                Text(
                                    text = "Elenco: ${meta.cast.joinToString(", ")}",
                                    color = AppColors.TextMuted,
                                    fontSize = 12.sp,
                                )
                            }
                            if (meta.director.isNotEmpty()) {
                                Text(
                                    text = "Direção: ${meta.director.joinToString(", ")}",
                                    color = AppColors.TextMuted,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }

                    // Seasons & Episodes (for Series)
                    if (meta.kind == "series" && meta.seasons.isNotEmpty()) {
                        val episodes = meta.seasons.firstOrNull { it.season == state.selectedSeason }?.episodes.orEmpty()
                        item {
                            Column(
                                modifier = Modifier.padding(horizontal = horizontalPad),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Temporadas e Episódios",
                                    color = AppColors.TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(meta.seasons, key = { it.season }) { seasonGroup ->
                                        FocusableChip(
                                            label = if (seasonGroup.season == 0) "Especiais" else "Temp ${seasonGroup.season}",
                                            selected = seasonGroup.season == state.selectedSeason,
                                            onClick = { onSelectSeason(seasonGroup.season) },
                                        )
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(episodes, key = { it.id }) { ep ->
                                        val selected = state.selectedEpisode?.id == ep.id
                                        val hasProgress = progressMap.containsKey(ep.id)
                                        EpisodeCard(
                                            episode = ep,
                                            selected = selected,
                                            hasProgress = hasProgress,
                                            isTv = isTv,
                                            onClick = { onSelectEpisode(ep) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Streams Header
                    item {
                        val activeLabel = if (meta.kind == "series" && state.selectedEpisode != null) {
                            "Fontes · T%02dE%02d".format(
                                state.selectedEpisode.season,
                                state.selectedEpisode.episode,
                            )
                        } else {
                            "Fontes disponíveis"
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
                                color = AppColors.TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            FocusableCard(
                                onClick = onReloadStreams,
                                cornerRadius = 999.dp,
                                containerColor = AppColors.CardElevated,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Atualizar fontes",
                                        tint = AppColors.TextPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text("Atualizar", color = AppColors.TextPrimary, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Streams Status / List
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
                                        color = AppColors.Accent,
                                        modifier = Modifier.size(26.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = "Consultando AIOStreams...",
                                        color = AppColors.TextMuted,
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
                                        color = AppColors.Warning,
                                        fontSize = 14.sp,
                                    )
                                    if (addons.isEmpty()) {
                                        FocusableCard(
                                            onClick = onOpenSettings,
                                            containerColor = AppColors.Accent,
                                            focusedColor = AppColors.FocusBorder,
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
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Text(
                                                    text = "Configurar AIOStreams",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            items(
                                items = state.streams,
                                key = { "${it.addonName}_${it.url}_${it.infoHash}_${it.name}_${it.summary}" },
                            ) { stream ->
                                StreamSourceCard(
                                    stream = stream,
                                    onClick = { onPlayStream(stream) },
                                    modifier = Modifier.padding(horizontal = horizontalPad),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailHeroSection(
    meta: MediaMeta,
    isTv: Boolean,
    horizontalPad: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
) {
    val bgImage = meta.background.ifBlank { meta.poster }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppColors.Surface),
    ) {
        if (bgImage.isNotBlank()) {
            AsyncImage(
                model = bgImage,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize(),
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xAA0B0F17), Color(0xE60B0F17), AppColors.Background),
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad, vertical = if (isTv) 20.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FocusableCard(
                onClick = onBack,
                cornerRadius = 999.dp,
                containerColor = Color(0xCC141B29),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        tint = AppColors.TextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text("Voltar", color = AppColors.TextPrimary, fontSize = 13.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Box(
                    modifier = Modifier
                        .width(if (isTv) 130.dp else 102.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppColors.CardElevated),
                ) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        tint = AppColors.TextMuted,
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
                        color = AppColors.TextPrimary,
                        fontSize = if (isTv) 24.sp else 20.sp,
                        fontWeight = FontWeight.Bold,
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (meta.year.isNotBlank()) {
                            BadgePill(text = meta.year)
                        }
                        if (meta.runtime.isNotBlank()) {
                            BadgePill(text = meta.runtime)
                        }
                        if (meta.imdbRating.isNotBlank()) {
                            BadgePill(
                                text = "★ ${meta.imdbRating}",
                                backgroundColor = Color(0xFF282012),
                                textColor = AppColors.Warning,
                            )
                        }
                    }

                    if (meta.genres.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            meta.genres.take(3).forEach { g ->
                                BadgePill(
                                    text = genreLabelPt(g),
                                    backgroundColor = Color(0xAA1E293B),
                                    textColor = AppColors.TextMuted,
                                )
                            }
                        }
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
    isTv: Boolean,
    onClick: () -> Unit,
) {
    FocusableCard(
        onClick = onClick,
        selected = selected,
        modifier = Modifier.width(if (isTv) 220.dp else 185.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BadgePill(
                    text = "T%02dE%02d".format(episode.season, episode.episode),
                    backgroundColor = if (selected) AppColors.Accent else AppColors.CardElevated,
                    textColor = if (selected) Color.White else AppColors.TextPrimary,
                )
                if (hasProgress) {
                    BadgePill(
                        text = "Em andamento",
                        backgroundColor = Color(0xFF132A1C),
                        textColor = AppColors.Success,
                    )
                }
            }
            Text(
                text = episode.title,
                color = AppColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (episode.released.isNotBlank()) {
                Text(
                    text = episode.released,
                    color = AppColors.TextMuted,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun StreamSourceCard(
    stream: StreamSource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusableCard(
        onClick = onClick,
        enabled = stream.isPlayable,
        containerColor = if (stream.isPlayable) AppColors.Surface else Color(0xFF10141D),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (stream.isPlayable) AppColors.Accent else AppColors.CardElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = if (stream.isPlayable) "Reproduzir" else "Indisponível",
                    tint = if (stream.isPlayable) Color.White else AppColors.TextMuted,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BadgePill(
                        text = stream.resolution,
                        backgroundColor = if (stream.resolution == "4K") AppColors.Accent else AppColors.CardElevated,
                        textColor = Color.White,
                    )
                    if (stream.isCached) {
                        BadgePill(
                            text = "Instantâneo",
                            backgroundColor = Color(0xFF132A1C),
                            textColor = AppColors.Success,
                        )
                    }
                    if (stream.sizeLabel.isNotBlank()) {
                        BadgePill(text = stream.sizeLabel)
                    }
                    if (!stream.isPlayable) {
                        BadgePill(
                            text = "Requer Debrid / HTTP",
                            backgroundColor = Color(0xFF281915),
                            textColor = AppColors.Warning,
                        )
                    }
                }

                Text(
                    text = stream.name,
                    color = if (stream.isPlayable) AppColors.TextPrimary else AppColors.TextMuted,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = stream.summary,
                    color = AppColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (stream.languages.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        stream.languages.take(4).forEach { lang ->
                            BadgePill(
                                text = lang,
                                backgroundColor = Color(0xFF182438),
                                textColor = AppColors.FocusBorder,
                            )
                        }
                    }
                }
            }
        }
    }
}

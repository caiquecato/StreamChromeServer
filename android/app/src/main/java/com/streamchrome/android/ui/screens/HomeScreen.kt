package com.streamchrome.android.ui.screens

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.streamchrome.android.data.AddonConfig
import com.streamchrome.android.data.MediaItem
import com.streamchrome.android.data.WatchProgress
import com.streamchrome.android.ui.HomeUiState
import com.streamchrome.android.ui.components.BadgePill
import com.streamchrome.android.ui.components.FocusableCard
import com.streamchrome.android.ui.components.FocusableChip
import com.streamchrome.android.ui.theme.AppColors

internal fun isTvDevice(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}

internal fun genreLabelPt(raw: String): String = when (raw.lowercase()) {
    "action" -> "Ação"
    "adventure" -> "Aventura"
    "animation" -> "Animação"
    "biography" -> "Biografia"
    "comedy" -> "Comédia"
    "crime" -> "Crime"
    "documentary" -> "Documentário"
    "drama" -> "Drama"
    "family" -> "Família"
    "fantasy" -> "Fantasia"
    "history" -> "História"
    "horror" -> "Terror"
    "music" -> "Música"
    "mystery" -> "Mistério"
    "romance" -> "Romance"
    "sci-fi" -> "Ficção Científica"
    "sport" -> "Esporte"
    "thriller" -> "Suspense"
    "war" -> "Guerra"
    "western" -> "Faroeste"
    else -> raw
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    addons: List<AddonConfig>,
    continueWatching: List<WatchProgress>,
    onSelectKind: (String) -> Unit,
    onSelectCatalog: (String) -> Unit,
    onSelectGenre: (String) -> Unit,
    onSearchInputChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSearchClear: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTitle: (kind: String, imdbId: String, videoId: String?) -> Unit,
) {
    val context = LocalContext.current
    val isTv = isTvDevice(context)
    val isWide = LocalConfiguration.current.screenWidthDp >= 720
    val horizontalPad = if (isTv) 32.dp else 14.dp
    val gridMinWidth = if (isTv) 165.dp else 128.dp

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = gridMinWidth),
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background),
        contentPadding = PaddingValues(
            start = horizontalPad,
            end = horizontalPad,
            top = if (isTv) 20.dp else 12.dp,
            bottom = 28.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(if (isTv) 16.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 12.dp),
    ) {
        // Top Header + Search
        item(span = { GridItemSpan(maxLineSpan) }) {
            HomeTopBar(
                isWide = isWide,
                kind = state.kind,
                searchInput = state.searchInput,
                appliedSearch = state.appliedSearch,
                onSelectKind = onSelectKind,
                onSearchInputChange = onSearchInputChange,
                onSearchSubmit = onSearchSubmit,
                onSearchClear = onSearchClear,
                onOpenSettings = onOpenSettings,
            )
        }

        // Addon setup banner when empty
        if (addons.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                FocusableCard(
                    onClick = onOpenSettings,
                    containerColor = Color(0xFF1F1910),
                    focusedColor = Color(0xFF2E2414),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = AppColors.Warning,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Configure seu AIOStreams / Stremio addon",
                                color = AppColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                            Text(
                                text = "Sem nenhum addon configurado, você navega no catálogo mas ainda não há fontes de vídeo. Toque aqui para adicionar.",
                                color = AppColors.TextMuted,
                                fontSize = 12.sp,
                            )
                        }
                        BadgePill(
                            text = "Configurar",
                            backgroundColor = AppColors.Accent,
                            textColor = Color.White,
                        )
                    }
                }
            }
        }

        // Continue Watching row
        if (continueWatching.isNotEmpty() && state.appliedSearch.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Continuar Assistindo",
                        color = AppColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(continueWatching, key = { it.videoId }) { entry ->
                            ContinueWatchingCard(
                                entry = entry,
                                isTv = isTv,
                                onClick = { onOpenTitle(entry.kind, entry.imdbId, entry.videoId) },
                            )
                        }
                    }
                }
            }
        }

        // Catalog filter (Populares / Top IMDb) + Genres
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FocusableChip(
                        label = "Populares",
                        selected = state.catalog == "top" && state.appliedSearch.isEmpty(),
                        onClick = { onSelectCatalog("top") },
                    )
                    FocusableChip(
                        label = "Top IMDb",
                        selected = state.catalog == "imdbRating" && state.appliedSearch.isEmpty(),
                        onClick = { onSelectCatalog("imdbRating") },
                    )
                    if (state.appliedSearch.isNotEmpty()) {
                        BadgePill(
                            text = "Busca: ${state.appliedSearch}",
                            backgroundColor = AppColors.CardElevated,
                            textColor = AppColors.FocusBorder,
                        )
                    }
                }

                if (state.genres.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FocusableChip(
                                label = "Todos",
                                selected = state.genre.isEmpty(),
                                onClick = { if (state.genre.isNotEmpty()) onSelectGenre(state.genre) },
                                fontSize = 12.sp,
                            )
                        }
                        items(state.genres, key = { it }) { g ->
                            FocusableChip(
                                label = genreLabelPt(g),
                                selected = state.genre == g,
                                onClick = { onSelectGenre(g) },
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }

        // Loading / Error / Empty / Poster Grid
        when {
            state.isLoading -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = AppColors.Accent)
                    }
                }
            }

            state.error != null -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    FocusableCard(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = state.error,
                                color = AppColors.Danger,
                                fontSize = 14.sp,
                            )
                            BadgePill(
                                text = "Tentar novamente",
                                backgroundColor = AppColors.Accent,
                                textColor = Color.White,
                            )
                        }
                    }
                }
            }

            state.items.isEmpty() -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Nenhum título encontrado.",
                            color = AppColors.TextMuted,
                            fontSize = 14.sp,
                        )
                    }
                }
            }

            else -> {
                items(state.items, key = { "${it.kind}_${it.imdbId}" }) { item ->
                    PosterGridCard(
                        item = item,
                        onClick = { onOpenTitle(item.kind, item.imdbId, null) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    isWide: Boolean,
    kind: String,
    searchInput: String,
    appliedSearch: String,
    onSelectKind: (String) -> Unit,
    onSearchInputChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSearchClear: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AppColors.Accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
                Text(
                    text = "StreamChrome",
                    color = AppColors.TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (isWide) {
                FocusableChip(
                    label = "Filmes",
                    selected = kind == "movie",
                    onClick = { onSelectKind("movie") },
                )
                FocusableChip(
                    label = "Séries",
                    selected = kind == "series",
                    onClick = { onSelectKind("series") },
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            if (isWide) {
                SearchControls(
                    searchInput = searchInput,
                    appliedSearch = appliedSearch,
                    onSearchInputChange = onSearchInputChange,
                    onSearchSubmit = {
                        keyboard?.hide()
                        onSearchSubmit()
                    },
                    onSearchClear = {
                        keyboard?.hide()
                        onSearchClear()
                    },
                    modifier = Modifier.width(340.dp),
                )
            }

            FocusableCard(
                onClick = onOpenSettings,
                cornerRadius = 999.dp,
                containerColor = AppColors.CardElevated,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Configurações",
                        tint = AppColors.TextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    if (isWide) {
                        Text(
                            text = "Configurações",
                            color = AppColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        if (!isWide) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusableChip(
                    label = "Filmes",
                    selected = kind == "movie",
                    onClick = { onSelectKind("movie") },
                )
                FocusableChip(
                    label = "Séries",
                    selected = kind == "series",
                    onClick = { onSelectKind("series") },
                )
            }
            SearchControls(
                searchInput = searchInput,
                appliedSearch = appliedSearch,
                onSearchInputChange = onSearchInputChange,
                onSearchSubmit = {
                    keyboard?.hide()
                    onSearchSubmit()
                },
                onSearchClear = {
                    keyboard?.hide()
                    onSearchClear()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SearchControls(
    searchInput: String,
    appliedSearch: String,
    onSearchInputChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSearchClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = searchInput,
            onValueChange = onSearchInputChange,
            singleLine = true,
            placeholder = {
                Text("Buscar título ou tt...", color = AppColors.TextMuted, fontSize = 13.sp)
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = AppColors.TextPrimary,
                unfocusedTextColor = AppColors.TextPrimary,
                focusedContainerColor = AppColors.Surface,
                unfocusedContainerColor = AppColors.Surface,
                focusedBorderColor = AppColors.FocusBorder,
                unfocusedBorderColor = AppColors.BorderSubtle,
                cursorColor = AppColors.Accent,
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f),
        )

        FocusableCard(
            onClick = onSearchSubmit,
            cornerRadius = 10.dp,
            containerColor = AppColors.Accent,
            focusedColor = AppColors.FocusBorder,
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Buscar",
                tint = Color.White,
                modifier = Modifier.padding(12.dp),
            )
        }

        if (searchInput.isNotEmpty() || appliedSearch.isNotEmpty()) {
            FocusableCard(
                onClick = onSearchClear,
                cornerRadius = 10.dp,
                containerColor = AppColors.CardElevated,
            ) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = "Limpar busca",
                    tint = AppColors.TextPrimary,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    entry: WatchProgress,
    isTv: Boolean,
    onClick: () -> Unit,
) {
    FocusableCard(
        onClick = onClick,
        modifier = Modifier.width(if (isTv) 230.dp else 190.dp),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isTv) 118.dp else 100.dp)
                    .background(AppColors.CardElevated),
            ) {
                if (entry.poster.isNotBlank()) {
                    AsyncImage(
                        model = entry.poster,
                        contentDescription = entry.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        tint = AppColors.TextMuted,
                        modifier = Modifier
                            .size(34.dp)
                            .align(Alignment.Center),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xCC0B0F17)),
                            )
                        )
                )
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(32.dp)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x99000000))
                        .padding(4.dp),
                )
            }
            LinearProgressIndicator(
                progress = { entry.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = AppColors.Accent,
                trackColor = AppColors.BorderSubtle,
            )
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(
                    text = entry.title,
                    color = AppColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.subtitle.isNotBlank()) {
                    Text(
                        text = entry.subtitle,
                        color = AppColors.TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PosterGridCard(
    item: MediaItem,
    onClick: () -> Unit,
) {
    FocusableCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(AppColors.CardElevated),
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        tint = AppColors.TextMuted,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.title,
                        color = AppColors.TextMuted,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (item.poster.isNotBlank()) {
                    AsyncImage(
                        model = item.poster,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (item.imdbRating.isNotBlank()) {
                    BadgePill(
                        text = "★ ${item.imdbRating}",
                        backgroundColor = Color(0xCC0B0F17),
                        textColor = AppColors.Warning,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.title,
                    color = AppColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.year.isNotBlank()) {
                    Text(
                        text = item.year,
                        color = AppColors.TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

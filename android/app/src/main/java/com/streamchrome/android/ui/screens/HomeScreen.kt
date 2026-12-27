package com.streamchrome.android.ui.screens

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.streamchrome.android.R
import com.streamchrome.android.data.AddonConfig
import com.streamchrome.android.data.AppLanguage
import com.streamchrome.android.data.AppPreferences
import com.streamchrome.android.data.AppStrings
import com.streamchrome.android.data.AppearanceStyle
import com.streamchrome.android.data.FavoriteItem
import com.streamchrome.android.data.MediaItem
import com.streamchrome.android.data.PosterDensity
import com.streamchrome.android.data.WatchProgress
import com.streamchrome.android.ui.ConnectedCastTarget
import com.streamchrome.android.ui.HomeUiState
import com.streamchrome.android.ui.components.BadgePill
import com.streamchrome.android.ui.components.CastDialog
import com.streamchrome.android.ui.components.FocusableCard
import com.streamchrome.android.ui.components.FocusableChip
import com.streamchrome.android.ui.components.SegmentedToggle
import com.streamchrome.android.ui.theme.LocalAppPalette
import com.streamchrome.android.ui.theme.LocalStrings
import kotlinx.coroutines.delay

internal fun isTvDevice(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    preferences: AppPreferences,
    addons: List<AddonConfig>,
    continueWatching: List<WatchProgress>,
    favorites: List<FavoriteItem> = emptyList(),
    watchedIds: Set<String> = emptySet(),
    connectedCast: ConnectedCastTarget? = null,
    onCastTargetChange: (ConnectedCastTarget?) -> Unit = {},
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
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current
    val isTv = isTvDevice(context)
    val isWide = LocalConfiguration.current.screenWidthDp >= 720
    val horizontalPad = if (isTv) 32.dp else 14.dp

    val gridMinWidth = when (preferences.posterDensity) {
        PosterDensity.COMPACT -> if (isTv) 142.dp else 108.dp
        PosterDensity.STANDARD -> if (isTv) 168.dp else 132.dp
        PosterDensity.COMFORTABLE -> if (isTv) 196.dp else 158.dp
    }

    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var showCastDialog by rememberSaveable { mutableStateOf(false) }
    var showFavoritesTab by rememberSaveable { mutableStateOf(false) }
    var heroIndex by rememberSaveable { mutableIntStateOf(0) }
    val heroPool = if (!showFavoritesTab && state.appliedSearch.isEmpty()) state.items.take(8) else emptyList()
    LaunchedEffect(heroPool.size) {
        if (heroPool.size > 1) {
            while (true) {
                delay(7000L)
                heroIndex = (heroIndex + 1) % heroPool.size
            }
        }
    }
    val heroItem = if (heroPool.isNotEmpty()) heroPool[heroIndex.coerceIn(0, heroPool.lastIndex) % heroPool.size] else null
    val heroBgUrl = heroItem?.let {
        if (it.imdbId.isNotBlank()) "https://images.metahub.space/background/large/${it.imdbId}/img" else it.poster
    }
    val showSearchField = isWide || searchExpanded || state.searchInput.isNotEmpty() || state.appliedSearch.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        if (preferences.style == AppearanceStyle.GLASS && !heroBgUrl.isNullOrBlank()) {
            AsyncImage(
                model = heroBgUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.62f,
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
                                Color(0x990B0E14),
                                Color(0xBA0B0E14),
                                Color(0xD80B0E14),
                            )
                        )
                    ),
            )
        }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = gridMinWidth),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = horizontalPad,
            end = horizontalPad,
            top = if (isTv) 20.dp else 10.dp,
            bottom = 28.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (isTv) 20.dp else 16.dp),
    ) {
        // Header + Search
        item(span = { GridItemSpan(maxLineSpan) }) {
            HomeTopBar(
                isWide = isWide,
                showSearchField = showSearchField,
                kind = if (showFavoritesTab) "favorites" else state.kind,
                searchInput = state.searchInput,
                appliedSearch = state.appliedSearch,
                onToggleSearch = { searchExpanded = !searchExpanded },
                onSelectKind = { next ->
                    if (next == "favorites") {
                        showFavoritesTab = true
                    } else {
                        showFavoritesTab = false
                        onSelectKind(next)
                    }
                },
                onSearchInputChange = onSearchInputChange,
                onSearchSubmit = onSearchSubmit,
                onSearchClear = {
                    searchExpanded = false
                    onSearchClear()
                },
                connectedCast = connectedCast,
                onOpenCast = { showCastDialog = true },
                onOpenSettings = onOpenSettings,
            )
        }

        // Sleek Stremio Addon setup strip
        if (addons.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                FocusableCard(
                    onClick = onOpenSettings,
                    containerColor = palette.surface,
                    showRestBorder = true,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = strings.setupAddonBannerTitle,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = strings.setupAddonBannerBody,
                                color = palette.textMuted,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BadgePill(
                            text = strings.configure,
                            backgroundColor = palette.accent,
                            textColor = palette.onAccent,
                        )
                    }
                }
            }
        }

        // Featured Cinematic Hero Carousel (rotates every 7s + manual prev/next)
        if (heroItem != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                FeaturedHeroBanner(
                    item = heroItem,
                    style = preferences.style,
                    isTv = isTv,
                    isWatched = heroItem.imdbId in watchedIds,
                    heroIndex = heroIndex % heroPool.size,
                    heroCount = heroPool.size,
                    onPrev = { heroIndex = (heroIndex - 1 + heroPool.size) % heroPool.size },
                    onNext = { heroIndex = (heroIndex + 1) % heroPool.size },
                    onClick = { onOpenTitle(heroItem.kind, heroItem.imdbId, null) },
                )
            }
        }

        // Favorites Tab Grid
        if (showFavoritesTab) {
            if (favorites.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = strings.favorites,
                            color = palette.textMuted,
                            fontSize = 15.sp,
                        )
                    }
                }
            } else {
                items(favorites, key = { "favtab_${it.kind}_${it.imdbId}" }) { fav ->
                    PosterGridItem(
                        item = MediaItem(
                            imdbId = fav.imdbId,
                            kind = fav.kind,
                            title = fav.title,
                            year = fav.year,
                            imdbRating = fav.imdbRating,
                            poster = fav.poster,
                        ),
                        watched = fav.imdbId in watchedIds,
                        onClick = { onOpenTitle(fav.kind, fav.imdbId, null) },
                    )
                }
            }
        } else {

        // Continue Watching row
        if (continueWatching.isNotEmpty() && state.appliedSearch.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.continueWatching,
                        color = palette.textPrimary,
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
                                watched = entry.videoId in watchedIds || entry.imdbId in watchedIds,
                                onClick = { onOpenTitle(entry.kind, entry.imdbId, entry.videoId) },
                            )
                        }
                    }
                }
            }
        }

        // Catalog Toggle + Genre Strip (Favorites now live in their dedicated top tab)
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SegmentedToggle(
                        options = listOf("top" to strings.popular, "imdbRating" to strings.topImdb),
                        selected = state.catalog,
                        onSelect = onSelectCatalog,
                    )
                    if (state.appliedSearch.isNotEmpty()) {
                        BadgePill(
                            text = "\"${state.appliedSearch}\"",
                            backgroundColor = palette.card,
                            textColor = palette.focusBorder,
                        )
                    }
                }

                if (state.genres.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FocusableChip(
                                label = strings.allGenres,
                                selected = state.genre.isEmpty(),
                                onClick = { if (state.genre.isNotEmpty()) onSelectGenre(state.genre) },
                                fontSize = 12.sp,
                            )
                        }
                        items(state.genres, key = { it }) { g ->
                            FocusableChip(
                                label = AppStrings.genreLabel(g, preferences.language),
                                selected = state.genre == g,
                                onClick = { onSelectGenre(g) },
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }

        // Catalog Grid
        when {
            state.isLoading -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = palette.accent)
                    }
                }
            }

            state.error != null -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    FocusableCard(
                        onClick = onRetry,
                        showRestBorder = true,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = state.error,
                                color = palette.danger,
                                fontSize = 14.sp,
                            )
                            BadgePill(
                                text = strings.retry,
                                backgroundColor = palette.accent,
                                textColor = palette.onAccent,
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
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = strings.emptyCatalog,
                            color = palette.textMuted,
                            fontSize = 14.sp,
                        )
                    }
                }
            }

            else -> {
                items(state.items, key = { "${it.kind}_${it.imdbId}" }) { item ->
                    PosterGridItem(
                        item = item,
                        watched = item.imdbId in watchedIds,
                        onClick = { onOpenTitle(item.kind, item.imdbId, null) },
                    )
                }
            }
        }
        }
    }

    if (showCastDialog) {
        CastDialog(
            connectedTarget = connectedCast,
            onTargetConnected = onCastTargetChange,
            onDismiss = { showCastDialog = false },
        )
    }
    }
}

@Composable
private fun HomeTopBar(
    isWide: Boolean,
    showSearchField: Boolean,
    kind: String,
    searchInput: String,
    appliedSearch: String,
    onToggleSearch: () -> Unit,
    onSelectKind: (String) -> Unit,
    onSearchInputChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSearchClear: () -> Unit,
    connectedCast: ConnectedCastTarget? = null,
    onOpenCast: () -> Unit = {},
    onOpenSettings: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current
    val keyboard = LocalSoftwareKeyboardController.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_brand_logo),
                    contentDescription = strings.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
                Text(
                    text = strings.appName,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (isWide) {
                SegmentedToggle(
                    options = listOf("movie" to strings.movies, "series" to strings.series, "favorites" to strings.favorites),
                    selected = kind,
                    onSelect = onSelectKind,
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            if (isWide) {
                EmbeddedSearchField(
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
                    modifier = Modifier.width(320.dp),
                )
            } else {
                FocusableCard(
                    onClick = onToggleSearch,
                    cornerRadius = 999.dp,
                    containerColor = if (showSearchField) palette.accent else palette.surface,
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = strings.searchAction,
                        tint = if (showSearchField) palette.onAccent else palette.textPrimary,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(20.dp),
                    )
                }
            }

            FocusableCard(
                onClick = onOpenCast,
                cornerRadius = 999.dp,
                containerColor = if (connectedCast != null) palette.accent.copy(alpha = 0.2f) else palette.surface,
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

            FocusableCard(
                onClick = onOpenSettings,
                cornerRadius = 999.dp,
                containerColor = palette.surface,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = if (isWide) 13.dp else 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = strings.settings,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    if (isWide) {
                        Text(
                            text = strings.settings,
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        if (!isWide) {
            AnimatedVisibility(visible = showSearchField) {
                EmbeddedSearchField(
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

            SegmentedToggle(
                options = listOf("movie" to strings.movies, "series" to strings.series, "favorites" to strings.favorites),
                selected = kind,
                onSelect = onSelectKind,
                fillWidth = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun EmbeddedSearchField(
    searchInput: String,
    appliedSearch: String,
    onSearchInputChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSearchClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current

    OutlinedTextField(
        value = searchInput,
        onValueChange = onSearchInputChange,
        singleLine = true,
        placeholder = {
            Text(strings.searchPlaceholder, color = palette.textMuted, fontSize = 13.sp)
        },
        leadingIcon = {
            IconButton(onClick = onSearchSubmit) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = strings.searchAction,
                    tint = palette.textMuted,
                    modifier = Modifier.size(19.dp),
                )
            }
        },
        trailingIcon = if (searchInput.isNotEmpty() || appliedSearch.isNotEmpty()) {
            {
                IconButton(onClick = onSearchClear) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = strings.clearSearch,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else null,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedContainerColor = palette.surface,
            unfocusedContainerColor = palette.surface,
            focusedBorderColor = palette.focusBorder,
            unfocusedBorderColor = palette.border,
            cursorColor = palette.accent,
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    )
}

@Composable
private fun FeaturedHeroBanner(
    item: MediaItem,
    style: AppearanceStyle,
    isTv: Boolean,
    isWatched: Boolean,
    heroIndex: Int = 0,
    heroCount: Int = 1,
    onPrev: () -> Unit = {},
    onNext: () -> Unit = {},
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current
    val bgUrl = if (item.imdbId.isNotBlank()) {
        "https://images.metahub.space/background/large/${item.imdbId}/img"
    } else {
        item.poster
    }
    val heroHeight = if (isTv) 252.dp else 196.dp
    val cornerDp = when (style) {
        AppearanceStyle.GLASS -> 20.dp
        AppearanceStyle.DAYLIGHT -> 16.dp
        AppearanceStyle.NOIR -> 14.dp
        AppearanceStyle.AMBER -> 10.dp
        AppearanceStyle.PRIME -> 14.dp
    }
    val isDarkHero = true
    val heroBg = when (style) {
        AppearanceStyle.DAYLIGHT -> Color(0xFF141518)
        AppearanceStyle.AMBER -> Color(0xFF1A1916)
        else -> palette.surface
    }
    val ctaBg = when (style) {
        AppearanceStyle.PRIME -> Color(0xFFF5F7FA)
        AppearanceStyle.NOIR -> Color(0x44E5A93C)
        AppearanceStyle.AMBER -> Color(0xFFF5AB24)
        AppearanceStyle.GLASS -> Color(0xFF60A5FA)
        AppearanceStyle.DAYLIGHT -> Color(0xFFD98A00)
    }
    val ctaText = when (style) {
        AppearanceStyle.PRIME -> Color(0xFF050A12)
        AppearanceStyle.NOIR -> Color(0xFFF4F4F5)
        AppearanceStyle.AMBER -> Color(0xFF141311)
        AppearanceStyle.GLASS -> Color(0xFF0B0E14)
        AppearanceStyle.DAYLIGHT -> Color.White
    }

    FocusableCard(
        onClick = onClick,
        cornerRadius = cornerDp,
        containerColor = heroBg,
        showRestBorder = style == AppearanceStyle.GLASS || style == AppearanceStyle.AMBER,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (style == AppearanceStyle.AMBER && isTv) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight),
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color(0xFFF6F4EE),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = listOfNotNull(
                            item.year.takeIf { it.isNotBlank() },
                            item.imdbRating.takeIf { it.isNotBlank() }?.let { "IMDb $it" },
                        ).joinToString(" · "),
                        color = Color(0xFFA19A8D),
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(ctaBg)
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                        ) {
                            Text(strings.play, color = ctaText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        if (isWatched) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = strings.watched,
                                tint = palette.accent,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
                AsyncImage(
                    model = bgUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxSize(),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight),
            ) {
                if (bgUrl.isNotBlank()) {
                    AsyncImage(
                        model = bgUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    heroBg.copy(alpha = if (style == AppearanceStyle.GLASS) 0.88f else 0.94f),
                                    heroBg.copy(alpha = if (style == AppearanceStyle.NOIR) 0.62f else 0.50f),
                                    Color.Transparent,
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = if (isTv) 26.dp else 16.dp, vertical = if (isTv) 22.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (isDarkHero) Color.White else palette.textPrimary,
                        fontSize = if (isTv) 28.sp else 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        item.year.takeIf { it.isNotBlank() },
                        item.imdbRating.takeIf { it.isNotBlank() }?.let { "IMDb $it" },
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            color = Color(0xFFD1D5DB),
                            fontSize = 12.sp,
                        )
                    }
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(ctaBg)
                                .padding(horizontal = 13.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = ctaText,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = strings.play,
                                color = ctaText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                        if (isWatched) {
                            BadgePill(
                                text = "✓ ${strings.watched}",
                                backgroundColor = Color(0xCC0D1B12),
                                textColor = Color(0xFF4ADE80),
                            )
                        }
                    }
                }
                if (heroCount > 1) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x99000000))
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = onPrev,
                            modifier = Modifier.size(20.dp),
                        ) {
                            Text("‹", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "${heroIndex + 1}/$heroCount",
                            color = Color(0xFFE5E7EB),
                            fontSize = 10.sp,
                        )
                        IconButton(
                            onClick = onNext,
                            modifier = Modifier.size(20.dp),
                        ) {
                            Text("›", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    entry: WatchProgress,
    isTv: Boolean,
    watched: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current
    Column(
        modifier = Modifier.width(if (isTv) 228.dp else 184.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FocusableCard(
            onClick = onClick,
            cornerRadius = 10.dp,
            containerColor = palette.card,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f),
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
                        tint = palette.textMuted,
                        modifier = Modifier
                            .size(30.dp)
                            .align(Alignment.Center),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0x99000000)),
                            )
                        )
                )
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(30.dp)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x99000000))
                        .padding(5.dp),
                )
                if (watched) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = strings.watched,
                        tint = palette.success,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(20.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xCC0D0E10)),
                    )
                }
                LinearProgressIndicator(
                    progress = { entry.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter),
                    color = palette.accent,
                    trackColor = Color(0x55FFFFFF),
                )
            }
        }
        Column(modifier = Modifier.padding(horizontal = 2.dp)) {
            Text(
                text = entry.title,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry.subtitle.isNotBlank()) {
                Text(
                    text = entry.subtitle,
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PosterGridItem(
    item: MediaItem,
    watched: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FocusableCard(
            onClick = onClick,
            cornerRadius = 10.dp,
            containerColor = palette.card,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f),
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
                        tint = palette.textMuted,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.title,
                        color = palette.textMuted,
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

                if (watched) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = strings.watched,
                        tint = palette.success,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .size(20.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xCC0D0E10)),
                    )
                }

                if (item.imdbRating.isNotBlank()) {
                    BadgePill(
                        text = "★ ${item.imdbRating}",
                        backgroundColor = Color(0xCC0D0E10),
                        textColor = palette.warning,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = item.title,
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.year.isNotBlank()) {
                Text(
                    text = item.year,
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

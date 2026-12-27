package com.streamchrome.android

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.streamchrome.android.ui.StreamChromeViewModel
import com.streamchrome.android.ui.screens.DetailScreen
import com.streamchrome.android.ui.screens.HomeScreen
import com.streamchrome.android.ui.screens.PlayerScreen
import com.streamchrome.android.ui.screens.SettingsScreen
import com.streamchrome.android.ui.theme.StreamChromeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: StreamChromeViewModel = viewModel()
            val preferences by vm.preferences.collectAsState()

            StreamChromeTheme(preferences = preferences) {
                val navController = rememberNavController()

                val addons by vm.addons.collectAsState()
                val progressList by vm.watchProgressList.collectAsState()
                val favorites by vm.favorites.collectAsState()
                val watchedIds by vm.watchedIds.collectAsState()
                val homeState by vm.homeState.collectAsState()
                val detailState by vm.detailState.collectAsState()
                val settingsState by vm.settingsState.collectAsState()
                val updateState by vm.updateState.collectAsState()
                val activePlayback by vm.activePlayback.collectAsState()
                val castTarget by vm.castTarget.collectAsState()
                val isLoadingNextEpisode by vm.isLoadingNextEpisode.collectAsState()

                NavHost(
                    navController = navController,
                    startDestination = "home",
                ) {
                    composable("home") {
                        HomeScreen(
                            state = homeState,
                            preferences = preferences,
                            addons = addons,
                            continueWatching = progressList,
                            favorites = favorites,
                            watchedIds = watchedIds,
                            connectedCast = castTarget,
                            onCastTargetChange = vm::setCastTarget,
                            onSelectKind = vm::selectKind,
                            onSelectCatalog = vm::selectCatalog,
                            onSelectGenre = vm::selectGenre,
                            onSearchInputChange = vm::updateSearchInput,
                            onSearchSubmit = vm::submitSearch,
                            onSearchClear = vm::clearSearch,
                            onRetry = vm::loadHome,
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenTitle = { kind, imdbId, videoId ->
                                val vidParam = Uri.encode(videoId.orEmpty())
                                navController.navigate("detail/$kind/$imdbId?vid=$vidParam")
                            },
                        )
                    }

                    composable(
                        route = "detail/{kind}/{imdbId}?vid={vid}",
                        arguments = listOf(
                            navArgument("kind") { type = NavType.StringType },
                            navArgument("imdbId") { type = NavType.StringType },
                            navArgument("vid") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                        ),
                    ) { backStackEntry ->
                        val kind = backStackEntry.arguments?.getString("kind") ?: "movie"
                        val imdbId = backStackEntry.arguments?.getString("imdbId").orEmpty()
                        val vid = backStackEntry.arguments?.getString("vid").orEmpty()

                        LaunchedEffect(kind, imdbId, vid) {
                            vm.loadDetail(kind, imdbId, vid.ifBlank { null })
                        }

                        DetailScreen(
                            state = detailState,
                            appLanguage = preferences.language,
                            addons = addons,
                            watchProgressList = progressList,
                            favorites = favorites,
                            onToggleFavorite = vm::toggleFavorite,
                            watchedIds = watchedIds,
                            onToggleWatched = vm::toggleWatched,
                            connectedCast = castTarget,
                            onCastTargetChange = vm::setCastTarget,
                            onBack = { navController.popBackStack() },
                            onSelectSeason = vm::selectSeason,
                            onSelectEpisode = vm::selectEpisode,
                            onReloadStreams = vm::reloadStreams,
                            onPlayStream = { stream ->
                                if (vm.preparePlayback(stream)) {
                                    navController.navigate("player")
                                }
                            },
                            onOpenSettings = { navController.navigate("settings") },
                        )
                    }

                    composable("player") {
                        PlayerScreen(
                            playback = activePlayback,
                            appLanguage = preferences.language,
                            seekStepSec = preferences.seekStepSec,
                            connectedTarget = castTarget,
                            onTargetConnected = vm::setCastTarget,
                            isLoadingNextEpisode = isLoadingNextEpisode,
                            onNextEpisode = vm::playNextEpisode,
                            onSaveProgress = vm::savePlaybackProgress,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable("settings") {
                        SettingsScreen(
                            state = settingsState,
                            updateState = updateState,
                            preferences = preferences,
                            addons = addons,
                            onSelectStyle = vm::setStyle,
                            onSelectThemeMode = vm::setThemeMode,
                            onSelectPosterDensity = vm::setPosterDensity,
                            onSelectLanguage = vm::setLanguage,
                            onToggleTranslateSynopses = vm::setTranslateSynopses,
                            onToggleAutoResume = vm::setAutoResume,
                            onSelectSeekStepSec = vm::setSeekStepSec,
                            onManifestInputChange = vm::updateManifestInput,
                            onAddAddon = vm::addAddon,
                            onRemoveAddon = vm::removeAddon,
                            onClearHistory = vm::clearWatchHistory,
                            onCheckUpdates = { vm.checkForUpdates(silent = false) },
                            onDownloadAndInstallUpdate = vm::downloadAndInstallUpdate,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}

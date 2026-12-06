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
            StreamChromeTheme {
                val vm: StreamChromeViewModel = viewModel()
                val navController = rememberNavController()

                val addons by vm.addons.collectAsState()
                val translatePt by vm.translateSynopsisPt.collectAsState()
                val progressList by vm.watchProgressList.collectAsState()
                val homeState by vm.homeState.collectAsState()
                val detailState by vm.detailState.collectAsState()
                val settingsState by vm.settingsState.collectAsState()
                val activePlayback by vm.activePlayback.collectAsState()

                NavHost(
                    navController = navController,
                    startDestination = "home",
                ) {
                    composable("home") {
                        HomeScreen(
                            state = homeState,
                            addons = addons,
                            continueWatching = progressList,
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
                            addons = addons,
                            watchProgressList = progressList,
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
                            onSaveProgress = vm::savePlaybackProgress,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable("settings") {
                        SettingsScreen(
                            state = settingsState,
                            addons = addons,
                            translateSynopsisPt = translatePt,
                            onManifestInputChange = vm::updateManifestInput,
                            onAddAddon = vm::addAddon,
                            onRemoveAddon = vm::removeAddon,
                            onToggleTranslateSynopsis = vm::setTranslateSynopsisPt,
                            onClearHistory = vm::clearWatchHistory,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}

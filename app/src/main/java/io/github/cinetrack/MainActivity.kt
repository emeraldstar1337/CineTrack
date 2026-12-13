package io.github.cinetrack

import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.cinetrack.domain.ThemeMode
import io.github.cinetrack.domain.UserPreferences
import io.github.cinetrack.ui.navigation.AdaptiveAppScaffold
import io.github.cinetrack.ui.navigation.DetailRoute
import io.github.cinetrack.ui.navigation.DiscoverRoute
import io.github.cinetrack.ui.navigation.HomeRoute
import io.github.cinetrack.ui.navigation.LibraryRoute
import io.github.cinetrack.ui.navigation.ListDetailRoute
import io.github.cinetrack.ui.navigation.SettingsRoute
import io.github.cinetrack.ui.navigation.StatsRoute
import io.github.cinetrack.ui.navigation.TopLevelDestination
import io.github.cinetrack.ui.screens.detail.DetailScreen
import io.github.cinetrack.ui.screens.detail.DetailViewModel
import io.github.cinetrack.ui.screens.discover.DiscoverScreen
import io.github.cinetrack.ui.screens.discover.DiscoverViewModel
import io.github.cinetrack.ui.screens.home.HomeScreen
import io.github.cinetrack.ui.screens.home.HomeViewModel
import io.github.cinetrack.ui.screens.library.LibraryScreen
import io.github.cinetrack.ui.screens.library.LibraryViewModel
import io.github.cinetrack.ui.screens.lists.ListDetailScreen
import io.github.cinetrack.ui.screens.lists.ListDetailViewModel
import io.github.cinetrack.ui.screens.settings.SettingsScreen
import io.github.cinetrack.ui.screens.settings.SettingsViewModel
import io.github.cinetrack.ui.screens.stats.StatsScreen
import io.github.cinetrack.ui.screens.stats.StatsViewModel
import io.github.cinetrack.ui.theme.CineTrackTheme
import io.github.cinetrack.ui.theme.prewarmMediaSeedColor

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestHighestRefreshRate()
        val container = (application as CineTrackApp).container

        setContent {
            val prefs by container.preferencesStore.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserPreferences(),
            )
            val isDark = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            CineTrackTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColorEnabled,
            ) {
                CineTrackRoot(container = container)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun requestHighestRefreshRate() {
        val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            windowManager.defaultDisplay
        } ?: return

        val activeMode = currentDisplay.mode ?: return
        val bestMode = currentDisplay.supportedModes
            .filter {
                it.physicalWidth == activeMode.physicalWidth &&
                    it.physicalHeight == activeMode.physicalHeight
            }
            .maxByOrNull { it.refreshRate }
            ?: return

        if (bestMode.modeId != activeMode.modeId) {
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = bestMode.modeId
            }
        }
    }
}

@Composable
private fun CineTrackRoot(container: AppContainer) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val appContext = LocalContext.current.applicationContext
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentNavDestination = backStackEntry?.destination

    val currentTopLevel = when {
        currentNavDestination == null -> TopLevelDestination.HOME
        currentNavDestination.hasRoute<HomeRoute>() -> TopLevelDestination.HOME
        currentNavDestination.hasRoute<DiscoverRoute>() -> TopLevelDestination.DISCOVER
        currentNavDestination.hasRoute<LibraryRoute>() -> TopLevelDestination.LIBRARY
        currentNavDestination.hasRoute<SettingsRoute>() -> TopLevelDestination.SETTINGS
        else -> null
    }
    val showNavigation = currentTopLevel != null

    val navigateTopLevel = remember(navController) {
        { dest: TopLevelDestination ->
            val target: Any = when (dest) {
                TopLevelDestination.HOME -> HomeRoute
                TopLevelDestination.DISCOVER -> DiscoverRoute
                TopLevelDestination.LIBRARY -> LibraryRoute()
                TopLevelDestination.SETTINGS -> SettingsRoute
            }
            navController.navigate(target) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val openDetail = remember(navController, appContext) {
        { mediaId: String, mediaType: String, tmdbId: Int?, kinopoiskId: Int?, titleHint: String, posterUrlHint: String? ->
            prewarmMediaSeedColor(appContext, posterUrlHint)
            navController.navigate(
                DetailRoute(
                    mediaId = mediaId,
                    mediaType = mediaType,
                    tmdbId = tmdbId,
                    kinopoiskId = kinopoiskId,
                    titleHint = titleHint,
                    posterUrlHint = posterUrlHint,
                ),
            )
        }
    }

    val detailEasing = remember { CubicBezierEasing(0.2f, 0f, 0f, 1f) }
    val detailSlideInSpec = remember(detailEasing) { tween<IntOffset>(durationMillis = 280, easing = detailEasing) }
    val detailSlideOutSpec = remember(detailEasing) { tween<IntOffset>(durationMillis = 240, easing = detailEasing) }

    val isSecondaryRoute = { dest: androidx.navigation.NavDestination ->
        dest.hasRoute<DetailRoute>() || dest.hasRoute<StatsRoute>() || dest.hasRoute<ListDetailRoute>()
    }

    AdaptiveAppScaffold(
        currentDestination = currentTopLevel,
        showNavigation = showNavigation,
        snackbarHostState = snackbarHostState,
        onSelectDestination = navigateTopLevel,
    ) { contentPadding ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            enterTransition = { fadeIn(animationSpec = tween(140)) },
            exitTransition = {
                if (isSecondaryRoute(targetState.destination)) {
                    slideOutHorizontally(
                        targetOffsetX = { -(it * 0.20f).toInt() },
                        animationSpec = detailSlideInSpec,
                    ) + fadeOut(targetAlpha = 0.85f, animationSpec = tween(280, easing = detailEasing))
                } else {
                    fadeOut(animationSpec = tween(110))
                }
            },
            popEnterTransition = {
                if (isSecondaryRoute(initialState.destination)) {
                    slideInHorizontally(
                        initialOffsetX = { -(it * 0.20f).toInt() },
                        animationSpec = detailSlideOutSpec,
                    ) + fadeIn(initialAlpha = 0.85f, animationSpec = tween(240, easing = detailEasing))
                } else {
                    fadeIn(animationSpec = tween(140))
                }
            },
            popExitTransition = { fadeOut(animationSpec = tween(120)) },
        ) {
            composable<HomeRoute> {
                val vm: HomeViewModel = viewModel(
                    factory = simpleFactory {
                        HomeViewModel(
                            libraryRepository = container.libraryRepository,
                            preferencesStore = container.preferencesStore,
                        )
                    },
                )
                HomeScreen(
                    viewModel = vm,
                    contentPadding = contentPadding,
                    snackbarHostState = snackbarHostState,
                    onOpenDetail = { item ->
                        openDetail(item.id, item.mediaType.name, item.tmdbId, item.kinopoiskId, item.title, item.posterUrl)
                    },
                    onExploreClick = { navigateTopLevel(TopLevelDestination.DISCOVER) },
                    onRatingBarClick = { rating ->
                        navController.navigate(LibraryRoute(initialRatingFilter = rating)) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                        }
                    },
                    onOpenStats = { navController.navigate(StatsRoute) },
                )
            }

            composable<DiscoverRoute> {
                val vm: DiscoverViewModel = viewModel(
                    factory = simpleFactory {
                        DiscoverViewModel(
                            catalogRepository = container.catalogRepository,
                            libraryRepository = container.libraryRepository,
                            preferencesStore = container.preferencesStore,
                        )
                    },
                )
                DiscoverScreen(
                    viewModel = vm,
                    contentPadding = contentPadding,
                    onOpenRemoteDetail = { item ->
                        openDetail(item.id, item.mediaType.name, item.tmdbId, item.kinopoiskId, item.title, item.posterUrl)
                    },
                )
            }

            composable<LibraryRoute> { entry ->
                val route = entry.toRoute<LibraryRoute>()
                val vm: LibraryViewModel = viewModel(
                    factory = simpleFactory {
                        LibraryViewModel(
                            libraryRepository = container.libraryRepository,
                            initialRatingFilter = route.initialRatingFilter,
                        )
                    },
                )
                LibraryScreen(
                    viewModel = vm,
                    contentPadding = contentPadding,
                    onOpenDetail = { item ->
                        openDetail(item.id, item.mediaType.name, item.tmdbId, item.kinopoiskId, item.title, item.posterUrl)
                    },
                    onOpenListDetail = { listId ->
                        navController.navigate(ListDetailRoute(listId = listId))
                    },
                )
            }

            composable<SettingsRoute> {
                val vm: SettingsViewModel = viewModel(
                    factory = simpleFactory {
                        SettingsViewModel(
                            preferencesStore = container.preferencesStore,
                            libraryRepository = container.libraryRepository,
                            catalogRepository = container.catalogRepository,
                            backupManager = container.backupManager,
                            letterboxdCsvImporter = container.letterboxdCsvImporter,
                        )
                    },
                )
                SettingsScreen(
                    viewModel = vm,
                    contentPadding = contentPadding,
                    snackbarHostState = snackbarHostState,
                )
            }

            composable<StatsRoute>(
                enterTransition = {
                    slideInHorizontally(initialOffsetX = { it }, animationSpec = detailSlideInSpec)
                },
                popExitTransition = {
                    slideOutHorizontally(targetOffsetX = { it }, animationSpec = detailSlideOutSpec)
                },
            ) {
                val vm: StatsViewModel = viewModel(
                    factory = simpleFactory {
                        StatsViewModel(libraryRepository = container.libraryRepository)
                    },
                )
                StatsScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                )
            }

            composable<ListDetailRoute>(
                enterTransition = {
                    slideInHorizontally(initialOffsetX = { it }, animationSpec = detailSlideInSpec)
                },
                popExitTransition = {
                    slideOutHorizontally(targetOffsetX = { it }, animationSpec = detailSlideOutSpec)
                },
            ) { entry ->
                val route = entry.toRoute<ListDetailRoute>()
                val vm: ListDetailViewModel = viewModel(
                    key = "list_${route.listId}",
                    factory = simpleFactory {
                        ListDetailViewModel(
                            listId = route.listId,
                            libraryRepository = container.libraryRepository,
                        )
                    },
                )
                ListDetailScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { item ->
                        openDetail(item.id, item.mediaType.name, item.tmdbId, item.kinopoiskId, item.title, item.posterUrl)
                    },
                )
            }

            composable<DetailRoute>(
                enterTransition = {
                    slideInHorizontally(
                        initialOffsetX = { it },
                        animationSpec = detailSlideInSpec,
                    )
                },
                exitTransition = {
                    fadeOut(animationSpec = tween(140))
                },
                popEnterTransition = {
                    fadeIn(animationSpec = tween(150))
                },
                popExitTransition = {
                    slideOutHorizontally(
                        targetOffsetX = { it },
                        animationSpec = detailSlideOutSpec,
                    )
                },
            ) { entry ->
                val route = entry.toRoute<DetailRoute>()
                val vm: DetailViewModel = viewModel(
                    key = "detail_${route.mediaId}_${route.mediaType}",
                    factory = simpleFactory {
                        DetailViewModel(
                            mediaId = route.mediaId,
                            mediaType = route.resolvedMediaType(),
                            tmdbIdHint = route.tmdbId,
                            kinopoiskIdHint = route.kinopoiskId,
                            titleHint = route.titleHint,
                            posterUrlHint = route.posterUrlHint,
                            libraryRepository = container.libraryRepository,
                            catalogRepository = container.catalogRepository,
                            preferredLanguageProvider = { container.resolveActiveLanguageCode() },
                            preferencesStore = container.preferencesStore,
                        )
                    },
                )
                DetailScreen(
                    viewModel = vm,
                    snackbarHostState = snackbarHostState,
                    onBack = { navController.popBackStack() },
                    onOpenRemoteDetail = { item ->
                        openDetail(item.id, item.mediaType.name, item.tmdbId, item.kinopoiskId, item.title, item.posterUrl)
                    },
                )
            }
        }
    }
}

private inline fun <reified VM : ViewModel> simpleFactory(
    crossinline create: () -> VM,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
}

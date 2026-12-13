package io.github.cinetrack.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.cinetrack.R
import io.github.cinetrack.domain.MediaType
import kotlinx.serialization.Serializable

enum class TopLevelDestination(
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
    ),
    DISCOVER(
        labelRes = R.string.nav_discover,
        selectedIcon = Icons.Filled.Explore,
        unselectedIcon = Icons.Outlined.Explore,
    ),
    LIBRARY(
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Filled.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks,
    ),
    SETTINGS(
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
}

@Serializable
data object HomeRoute

@Serializable
data object DiscoverRoute

@Serializable
data class LibraryRoute(
    val initialRatingFilter: Float? = null,
)

@Serializable
data object SettingsRoute

@Serializable
data object StatsRoute

@Serializable
data class ListDetailRoute(
    val listId: Long,
)

@Serializable
data class DetailRoute(
    val mediaId: String,
    val mediaType: String,
    val tmdbId: Int? = null,
    val kinopoiskId: Int? = null,
    val titleHint: String = "",
    val posterUrlHint: String? = null,
) {
    fun resolvedMediaType(): MediaType =
        runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.MOVIE)
}

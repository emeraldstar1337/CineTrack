package io.github.cinetrack.ui.screens.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cinetrack.R
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteCatalogItem
import io.github.cinetrack.domain.WatchStatus
import io.github.cinetrack.ui.components.ConnectedOptionGroup
import io.github.cinetrack.ui.components.ExpressiveLoadingSpinner
import io.github.cinetrack.ui.components.PosterArtwork
import io.github.cinetrack.ui.theme.CineTrackEmphasizedType
import io.github.cinetrack.ui.theme.CineTrackShapeTokens
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DiscoverScreen(
    viewModel: DiscoverViewModel,
    contentPadding: PaddingValues,
    onOpenRemoteDetail: (RemoteCatalogItem) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val pullState = rememberPullToRefreshState()

    val allLabel = stringResource(R.string.filter_all)
    val moviesLabel = stringResource(R.string.filter_movies)
    val seriesLabel = stringResource(R.string.filter_series)
    val typeOptions = remember(allLabel, moviesLabel, seriesLabel) {
        listOf(
            null to allLabel,
            MediaType.MOVIE to moviesLabel,
            MediaType.SERIES to seriesLabel,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding(),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .height(56.dp),
        ) {
            TextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.discover_search_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = viewModel::clearQuery) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_clear),
                            )
                        }
                    }
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        viewModel.submitSearch()
                        focusManager.clearFocus()
                    },
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxSize(),
            )
        }

        ConnectedOptionGroup(
            options = typeOptions,
            selected = state.typeFilter,
            onSelect = viewModel::onTypeFilterChange,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        if (state.usedFallback) {
            Text(
                text = stringResource(R.string.discover_fallback_notice),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refreshPopular,
            state = pullState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullState,
                    isRefreshing = state.isRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
        ) {
            val isSearchingQuery = state.query.trim().isNotEmpty()
            val hasVisiblePopular = when (state.typeFilter) {
                MediaType.MOVIE -> state.popularMovies.isNotEmpty()
                MediaType.SERIES -> state.popularSeries.isNotEmpty()
                null -> state.popularMovies.isNotEmpty() || state.popularSeries.isNotEmpty()
            }

            when {
                isSearchingQuery && state.isSearching -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ExpressiveLoadingSpinner(contained = false)
                    }
                }
                !isSearchingQuery && state.isLoadingPopular -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ExpressiveLoadingSpinner(contained = false)
                    }
                }
                state.errorMessage != null && (isSearchingQuery || !hasVisiblePopular) -> {
                    DiscoverStateMessage(
                        icon = Icons.Rounded.CloudOff,
                        title = stringResource(R.string.discover_offline_title),
                        subtitle = stringResource(R.string.discover_offline_hint),
                        showRetry = true,
                        onRetry = {
                            if (isSearchingQuery) viewModel.submitSearch() else viewModel.refreshPopular()
                        },
                    )
                }
                isSearchingQuery && state.searchResults.isEmpty() -> {
                    DiscoverStateMessage(
                        icon = Icons.Rounded.SearchOff,
                        title = stringResource(R.string.discover_no_results, state.query.trim()),
                        subtitle = stringResource(R.string.discover_no_results_hint),
                        showRetry = false,
                        onRetry = {},
                    )
                }
                isSearchingQuery -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = contentPadding.calculateBottomPadding() + 24.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(
                            items = state.searchResults,
                            key = { "sr_${it.mediaType.name}_${it.id}" },
                            contentType = { "remote_tile" },
                        ) { item ->
                            RemotePosterCard(
                                item = item,
                                trackedStatus = state.trackedStatusFor(item),
                                onClick = { onOpenRemoteDetail(item) },
                            )
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = contentPadding.calculateBottomPadding() + 24.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (state.recentSearches.isNotEmpty()) {
                            item(key = "recent_chips", contentType = "recent", span = { GridItemSpan(maxLineSpan) }) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    items(
                                        items = state.recentSearches,
                                        key = { "rec_$it" },
                                    ) { recent ->
                                        InputChip(
                                            selected = false,
                                            onClick = { viewModel.selectRecentSearch(recent) },
                                            label = { Text(recent, maxLines = 1) },
                                            trailingIcon = {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .clickable { viewModel.removeRecentSearch(recent) }
                                                        .padding(4.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = stringResource(R.string.action_delete),
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        when (state.typeFilter) {
                            MediaType.MOVIE -> {
                                if (state.popularMovies.isNotEmpty()) {
                                    item(key = "pop_movies_hdr", contentType = "header", span = { GridItemSpan(maxLineSpan) }) {
                                        SectionHeaderWithRefresh(
                                            title = stringResource(R.string.discover_popular_movies),
                                            onRefresh = viewModel::refreshPopular,
                                        )
                                    }
                                    items(
                                        items = state.popularMovies.take(30),
                                        key = { "pm_grid_${it.id}" },
                                        contentType = { "remote_tile" },
                                    ) { item ->
                                        RemotePosterCard(
                                            item = item,
                                            trackedStatus = state.trackedStatusFor(item),
                                            onClick = { onOpenRemoteDetail(item) },
                                        )
                                    }
                                }
                            }
                            MediaType.SERIES -> {
                                if (state.popularSeries.isNotEmpty()) {
                                    item(key = "pop_series_hdr", contentType = "header", span = { GridItemSpan(maxLineSpan) }) {
                                        SectionHeaderWithRefresh(
                                            title = stringResource(R.string.discover_popular_series),
                                            onRefresh = viewModel::refreshPopular,
                                        )
                                    }
                                    items(
                                        items = state.popularSeries.take(30),
                                        key = { "ps_grid_${it.id}" },
                                        contentType = { "remote_tile" },
                                    ) { item ->
                                        RemotePosterCard(
                                            item = item,
                                            trackedStatus = state.trackedStatusFor(item),
                                            onClick = { onOpenRemoteDetail(item) },
                                        )
                                    }
                                }
                            }
                            null -> {
                                if (state.popularMovies.isNotEmpty()) {
                                    item(key = "pop_movies_hdr", contentType = "header", span = { GridItemSpan(maxLineSpan) }) {
                                        SectionHeaderWithRefresh(
                                            title = stringResource(R.string.discover_popular_movies),
                                            onRefresh = viewModel::refreshPopular,
                                            actionLabel = stringResource(R.string.discover_see_all),
                                            onActionClick = { viewModel.onTypeFilterChange(MediaType.MOVIE) },
                                        )
                                    }
                                    item(key = "pop_movies_row", contentType = "row", span = { GridItemSpan(maxLineSpan) }) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            items(
                                                items = state.popularMovies.take(20),
                                                key = { "pm_${it.id}" },
                                                contentType = { "remote_strip_tile" },
                                            ) { item ->
                                                RemotePosterCard(
                                                    item = item,
                                                    trackedStatus = state.trackedStatusFor(item),
                                                    onClick = { onOpenRemoteDetail(item) },
                                                    modifier = Modifier.width(120.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                if (state.popularSeries.isNotEmpty()) {
                                    item(key = "pop_series_hdr", contentType = "header", span = { GridItemSpan(maxLineSpan) }) {
                                        Text(
                                            text = stringResource(R.string.discover_popular_series),
                                            style = CineTrackEmphasizedType.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(top = 6.dp),
                                        )
                                    }
                                    items(
                                        items = state.popularSeries.take(24),
                                        key = { "ps_${it.id}" },
                                        contentType = { "remote_tile" },
                                    ) { item ->
                                        RemotePosterCard(
                                            item = item,
                                            trackedStatus = state.trackedStatusFor(item),
                                            onClick = { onOpenRemoteDetail(item) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderWithRefresh(
    title: String,
    onRefresh: () -> Unit,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = CineTrackEmphasizedType.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (actionLabel != null && onActionClick != null) {
                TextButton(
                    onClick = onActionClick,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        text = actionLabel,
                        style = CineTrackEmphasizedType.labelMedium,
                    )
                }
            }
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.action_refresh),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RemotePosterCard(
    item: RemoteCatalogItem,
    trackedStatus: WatchStatus?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(CineTrackShapeTokens.PosterTileTouch)
            .clickable(onClick = onClick)
            .padding(bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            PosterArtwork(
                posterUrl = item.posterUrl,
                title = item.title,
                mediaType = item.mediaType,
                modifier = Modifier.fillMaxWidth(),
            )
            if (item.mediaType == MediaType.SERIES) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.badge_series),
                        style = CineTrackEmphasizedType.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            if (trackedStatus != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = when (trackedStatus) {
                            WatchStatus.WATCHED -> Icons.Rounded.CheckCircle
                            WatchStatus.WATCHING -> Icons.Rounded.PlayCircle
                            WatchStatus.WATCHLIST, WatchStatus.DROPPED -> Icons.Rounded.Bookmark
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
        Text(
            text = item.title,
            style = CineTrackEmphasizedType.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.year?.toString().orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            item.externalRating?.let { rating ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f", rating),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverStateMessage(
    icon: ImageVector,
    title: String,
    subtitle: String,
    showRetry: Boolean,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = CineTrackEmphasizedType.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (showRetry) {
            Spacer(modifier = Modifier.height(16.dp))
            FilledTonalButton(onClick = onRetry) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_retry))
            }
        }
    }
}

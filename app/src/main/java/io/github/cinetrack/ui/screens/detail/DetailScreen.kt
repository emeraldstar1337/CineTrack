package io.github.cinetrack.ui.screens.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistAddCheck
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButtonShapes
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cinetrack.R
import io.github.cinetrack.domain.CreditPerson
import io.github.cinetrack.domain.CustomListWithItems
import io.github.cinetrack.domain.DiaryEntry
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteCatalogItem
import io.github.cinetrack.domain.WatchStatus
import io.github.cinetrack.ui.components.BackdropHeroArtwork
import io.github.cinetrack.ui.components.CompactStarStrip
import io.github.cinetrack.ui.components.ExpressiveLoadingSpinner
import io.github.cinetrack.ui.components.HalfStarRatingBar
import io.github.cinetrack.ui.components.PosterArtwork
import io.github.cinetrack.ui.components.WavyEpisodeProgress
import io.github.cinetrack.ui.components.formatHalfStar
import io.github.cinetrack.ui.screens.library.ListEditorDialog
import io.github.cinetrack.ui.share.ShareCardGenerator
import io.github.cinetrack.ui.share.ShareCardPayload
import io.github.cinetrack.ui.theme.CineTrackEmphasizedType
import io.github.cinetrack.ui.theme.CineTrackRadii
import io.github.cinetrack.ui.theme.CineTrackShapeTokens
import io.github.cinetrack.ui.theme.favoriteColorsFor
import io.github.cinetrack.ui.theme.rememberMediaColorScheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.launch

private data class LogEditorTarget(
    val entryId: Long?,
    val initialDateEpochDay: Long,
    val initialRating: Float?,
    val initialIsRewatch: Boolean,
    val initialIsLiked: Boolean,
    val initialNote: String,
    val initialTags: List<String>,
    val isRewatchFlow: Boolean,
)

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onOpenRemoteDetail: (RemoteCatalogItem) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val platformLocale = LocalLocale.current.platformLocale
    val scope = rememberCoroutineScope()

    val filmColorScheme = rememberMediaColorScheme(
        primaryArtworkUrl = state.detail?.posterUrl,
        fallbackArtworkUrl = state.detail?.backdropUrl,
        baseScheme = MaterialTheme.colorScheme,
    )

    var statusMenuExpanded by remember { mutableStateOf(false) }
    var showRemoveConfirm by remember { mutableStateOf(false) }
    var logEditorTarget by remember { mutableStateOf<LogEditorTarget?>(null) }
    var showSeasonPicker by remember { mutableStateOf(false) }
    var showEpisodePicker by remember { mutableStateOf(false) }
    var showListsSheet by remember { mutableStateOf(false) }
    var showCreateListDialog by remember { mutableStateOf(false) }
    var synopsisExpanded by rememberSaveable { mutableStateOf(false) }
    var isSharingCard by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel, resources) {
        viewModel.events.collect { event ->
            when (event) {
                is DetailEvent.ItemRemoved -> {
                    val res = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.snackbar_removed_from_library, event.title),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = SnackbarDuration.Long,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.restoreRemovedItem(event.snapshot)
                    }
                }
                is DetailEvent.EpisodeCompleted -> {
                    val res = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.snackbar_series_completed, event.title),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = SnackbarDuration.Long,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.undoEpisodeAdvance(event.previousSnapshot, event.createdDiaryEntryId)
                    }
                }
            }
        }
    }

    MaterialTheme(colorScheme = filmColorScheme) {
        val favoriteColors = favoriteColorsFor(MaterialTheme.colorScheme.surface.luminance() < 0.5f)
        val detail = state.detail

        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (state.isLoading && detail == null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    ExpressiveLoadingSpinner(modifier = Modifier.align(Alignment.Center))
                    FloatingBackButton(onBack = onBack, modifier = Modifier.align(Alignment.TopStart))
                }
                return@Surface
            }

            if (detail == null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.discover_offline_title),
                            style = CineTrackEmphasizedType.titleMedium,
                        )
                        FilledTonalButton(onClick = viewModel::retryLoad) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                    FloatingBackButton(onBack = onBack, modifier = Modifier.align(Alignment.TopStart))
                }
                return@Surface
            }

            val tracked = state.trackedItem
            val dateFormatter = remember(platformLocale) {
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(platformLocale)
            }
            val latestEntry = state.diaryEntries.firstOrNull()

            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(bottom = 32.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp),
                    ) {
                        BackdropHeroArtwork(
                            backdropUrl = detail.backdropUrl,
                            fallbackPosterUrl = detail.posterUrl,
                            title = detail.title,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        PosterArtwork(
                            posterUrl = detail.posterUrl,
                            title = detail.title,
                            mediaType = detail.mediaType,
                            shape = CineTrackShapeTokens.PosterDetail,
                            modifier = Modifier.width(114.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (detail.mediaType == MediaType.SERIES) R.string.badge_series else R.string.badge_movie,
                                        ),
                                        style = CineTrackEmphasizedType.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                                detail.year?.let { year ->
                                    Text(
                                        text = year.toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                detail.externalRating?.let { ext ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.1f", ext),
                                            style = CineTrackEmphasizedType.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }

                            Text(
                                text = detail.title,
                                style = CineTrackEmphasizedType.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )

                            if (!detail.originalTitle.isNullOrBlank() && !detail.originalTitle.equals(detail.title, ignoreCase = true)) {
                                Text(
                                    text = detail.originalTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            detail.runtimeMinutes?.let { mins ->
                                Text(
                                    text = stringResource(R.string.detail_runtime_min, mins),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            val activeStatus = tracked?.watchStatus
                            val primaryLabel = when (activeStatus) {
                                null -> stringResource(
                                    if (detail.mediaType == MediaType.SERIES) R.string.action_start_watching else R.string.action_mark_watched,
                                )
                                WatchStatus.WATCHED -> stringResource(R.string.status_watched)
                                WatchStatus.WATCHING -> stringResource(R.string.status_watching)
                                WatchStatus.WATCHLIST -> stringResource(R.string.status_watchlist)
                                WatchStatus.DROPPED -> stringResource(R.string.status_dropped)
                            }
                            val primaryIcon = when (activeStatus) {
                                null -> if (detail.mediaType == MediaType.SERIES) Icons.Rounded.PlayArrow else Icons.Rounded.Check
                                WatchStatus.WATCHED -> Icons.Rounded.Check
                                WatchStatus.WATCHING -> Icons.Rounded.PlayArrow
                                WatchStatus.WATCHLIST, WatchStatus.DROPPED -> Icons.Rounded.Bookmark
                            }
                            val chevronRotation by animateFloatAsState(
                                targetValue = if (statusMenuExpanded) 180f else 0f,
                                animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
                                label = "splitChevron",
                            )

                            SplitButtonLayout(
                                leadingButton = {
                                    SplitButtonDefaults.LeadingButton(
                                        onClick = {
                                            if (activeStatus == null) {
                                                viewModel.setWatchStatus(
                                                    if (detail.mediaType == MediaType.SERIES) WatchStatus.WATCHING else WatchStatus.WATCHED,
                                                )
                                            } else {
                                                statusMenuExpanded = true
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = primaryIcon,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = primaryLabel,
                                            style = CineTrackEmphasizedType.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                trailingButton = {
                                    SplitButtonDefaults.TrailingButton(
                                        checked = statusMenuExpanded,
                                        onCheckedChange = { statusMenuExpanded = it },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = stringResource(R.string.action_more_status_options),
                                            modifier = Modifier
                                                .size(22.dp)
                                                .graphicsLayer { rotationZ = chevronRotation },
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )

                            DropdownMenu(
                                expanded = statusMenuExpanded,
                                onDismissRequest = { statusMenuExpanded = false },
                            ) {
                                val statusOptions = listOf(
                                    WatchStatus.WATCHLIST to R.string.status_watchlist,
                                    WatchStatus.WATCHING to R.string.status_watching,
                                    WatchStatus.WATCHED to R.string.status_watched,
                                    WatchStatus.DROPPED to R.string.status_dropped,
                                )
                                statusOptions.forEach { (status, labelRes) ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(labelRes)) },
                                        trailingIcon = if (activeStatus == status) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            statusMenuExpanded = false
                                            viewModel.setWatchStatus(status)
                                        },
                                    )
                                }
                                if (tracked != null) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(R.string.action_remove_library),
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        },
                                        onClick = {
                                            statusMenuExpanded = false
                                            val hasLogs = state.diaryEntries.isNotEmpty() ||
                                                tracked.personalRating != null ||
                                                !tracked.reviewText.isNullOrBlank()
                                            if (hasLogs) {
                                                showRemoveConfirm = true
                                            } else {
                                                viewModel.removeFromLibrary()
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        val isFavorite = tracked?.isFavorite == true
                        FilledTonalIconToggleButton(
                            checked = isFavorite,
                            onCheckedChange = { viewModel.toggleFavorite() },
                            colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                checkedContainerColor = favoriteColors.container,
                                checkedContentColor = favoriteColors.content,
                            ),
                            shapes = IconToggleButtonShapes(
                                shape = CircleShape,
                                pressedShape = RoundedCornerShape(CineTrackRadii.Small),
                                checkedShape = RoundedCornerShape(CineTrackRadii.Large),
                            ),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = stringResource(
                                    if (isFavorite) R.string.detail_favorite_remove else R.string.detail_favorite_add,
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Surface(
                        shape = CineTrackShapeTokens.CardContainer,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val rating = tracked?.personalRating
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.detail_personal_log),
                                        style = CineTrackEmphasizedType.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (rating == null) {
                                        Text(
                                            text = stringResource(R.string.detail_your_rating),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (rating != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = stringResource(R.string.detail_rating_value, formatHalfStar(rating)),
                                            style = CineTrackEmphasizedType.labelLarge,
                                            color = MaterialTheme.colorScheme.tertiary,
                                        )
                                        TextButton(
                                            onClick = { viewModel.setPersonalRating(null) },
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                        ) {
                                            Text(stringResource(R.string.action_clear))
                                        }
                                    }
                                }
                            }

                            HalfStarRatingBar(
                                rating = rating,
                                onRatingChange = viewModel::setPersonalRating,
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            )

                            if (!tracked?.reviewText.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(CineTrackRadii.opticalInner(CineTrackRadii.LargeIncreased, 8.dp)),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = tracked.reviewText.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        logEditorTarget = LogEditorTarget(
                                            entryId = latestEntry?.id,
                                            initialDateEpochDay = latestEntry?.watchedDateEpochDay
                                                ?: tracked?.watchedDateEpochDay
                                                ?: LocalDate.now().toEpochDay(),
                                            initialRating = latestEntry?.rating ?: tracked?.personalRating,
                                            initialIsRewatch = latestEntry?.isRewatch ?: false,
                                            initialIsLiked = tracked?.isFavorite ?: (latestEntry?.isLiked == true),
                                            initialNote = latestEntry?.note ?: tracked?.reviewText.orEmpty(),
                                            initialTags = latestEntry?.tags.orEmpty(),
                                            isRewatchFlow = false,
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(
                                            if (latestEntry != null) R.string.detail_edit_log else R.string.detail_write_review,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                if (state.diaryEntries.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = {
                                            logEditorTarget = LogEditorTarget(
                                                entryId = null,
                                                initialDateEpochDay = LocalDate.now().toEpochDay(),
                                                initialRating = tracked?.personalRating,
                                                initialIsRewatch = true,
                                                initialIsLiked = tracked?.isFavorite == true,
                                                initialNote = "",
                                                initialTags = emptyList(),
                                                isRewatchFlow = true,
                                            )
                                        },
                                    ) {
                                        Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.detail_log_rewatch), maxLines = 1)
                                    }
                                }
                            }

                            if (state.diaryEntries.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = stringResource(R.string.detail_watch_history),
                                    style = CineTrackEmphasizedType.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    state.diaryEntries.forEach { entry: DiaryEntry ->
                                        val dateText = LocalDate.ofEpochDay(entry.watchedDateEpochDay).format(dateFormatter)
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    logEditorTarget = LogEditorTarget(
                                                        entryId = entry.id,
                                                        initialDateEpochDay = entry.watchedDateEpochDay,
                                                        initialRating = entry.rating,
                                                        initialIsRewatch = entry.isRewatch,
                                                        initialIsLiked = entry.isLiked,
                                                        initialNote = entry.note.orEmpty(),
                                                        initialTags = entry.tags,
                                                        isRewatchFlow = false,
                                                    )
                                                },
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        Text(
                                                            text = stringResource(R.string.detail_watched_on, dateText),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                        )
                                                        if (entry.isRewatch) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Repeat,
                                                                contentDescription = stringResource(R.string.library_rewatch_badge),
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(14.dp),
                                                            )
                                                        }
                                                    }
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        entry.rating?.let { CompactStarStrip(rating = it) }
                                                        if (entry.isLiked) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Favorite,
                                                                contentDescription = null,
                                                                tint = favoriteColors.iconTint,
                                                                modifier = Modifier.size(13.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                                if (!entry.note.isNullOrBlank()) {
                                                    Text(
                                                        text = entry.note,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 3,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                if (entry.tags.isNotEmpty()) {
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        entry.tags.forEach { tag ->
                                                            Surface(
                                                                shape = RoundedCornerShape(6.dp),
                                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                            ) {
                                                                Text(
                                                                    text = "#$tag",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.primary,
                                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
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
                    }

                    if (detail.mediaType == MediaType.SERIES) {
                        Spacer(modifier = Modifier.height(14.dp))
                        EpisodeProgressCard(
                            state = state,
                            onPickSeason = { showSeasonPicker = true },
                            onPickEpisode = { showEpisodePicker = true },
                            onAdvance = viewModel::advanceEpisode,
                            onResumeWatching = { viewModel.setWatchStatus(WatchStatus.WATCHING) },
                            onLoadSeasonEpisodes = viewModel::loadSeasonEpisodesIfNeeded,
                            onToggleEpisodeWatched = viewModel::toggleEpisodeWatched,
                            onMarkSeasonWatched = viewModel::markSeasonWatched,
                        )
                    }

                    if (!detail.overview.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.detail_about),
                                style = CineTrackEmphasizedType.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = detail.overview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (synopsisExpanded) Int.MAX_VALUE else 4,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { synopsisExpanded = !synopsisExpanded },
                            )
                            if (detail.overview.length > 180) {
                                TextButton(
                                    onClick = { synopsisExpanded = !synopsisExpanded },
                                    contentPadding = PaddingValues(0.dp),
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (synopsisExpanded) R.string.detail_show_less else R.string.detail_show_more,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    if (detail.genres.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            detail.genres.forEach { genre ->
                                SuggestionChip(
                                    onClick = { viewModel.openGenreLookup(genre) },
                                    label = { Text(genre) },
                                )
                            }
                        }
                    }

                    val directorPeople = detail.directorPeople.ifEmpty {
                        detail.director?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
                            ?.map { CreditPerson(name = it, role = "DIRECTOR", provider = detail.metadataProvider) }
                            .orEmpty()
                    }
                    val castPeople = detail.castPeople.ifEmpty {
                        detail.cast.map { CreditPerson(name = it, provider = detail.metadataProvider) }
                    }

                    if (directorPeople.isNotEmpty() || castPeople.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = CineTrackShapeTokens.CardContainer,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (directorPeople.isNotEmpty()) {
                                    Text(
                                        text = stringResource(R.string.detail_director),
                                        style = CineTrackEmphasizedType.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        directorPeople.forEach { person ->
                                            SuggestionChip(
                                                onClick = { viewModel.openPersonLookup(person) },
                                                label = { Text(person.name) },
                                            )
                                        }
                                    }
                                }
                                if (castPeople.isNotEmpty()) {
                                    Text(
                                        text = stringResource(R.string.detail_cast),
                                        style = CineTrackEmphasizedType.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        castPeople.forEach { person ->
                                            SuggestionChip(
                                                onClick = { viewModel.openPersonLookup(person) },
                                                label = { Text(person.name) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (detail.similarItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = stringResource(R.string.detail_similar_titles),
                            style = CineTrackEmphasizedType.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = detail.similarItems,
                                key = { "sim_${it.id}" },
                            ) { similar ->
                                SimilarPosterTile(
                                    item = similar,
                                    onClick = { onOpenRemoteDetail(similar) },
                                )
                            }
                        }
                    }
                }

                // Floating top bar controls
                FloatingBackButton(onBack = onBack, modifier = Modifier.align(Alignment.TopStart))

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val inAnyList = state.memberListIds.isNotEmpty()
                    FilledTonalIconButton(
                        onClick = { showListsSheet = true },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (inAnyList) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)
                            },
                            contentColor = if (inAnyList) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        ),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = if (inAnyList) {
                                Icons.AutoMirrored.Rounded.PlaylistAddCheck
                            } else {
                                Icons.AutoMirrored.Rounded.PlaylistAdd
                            },
                            contentDescription = stringResource(R.string.detail_add_to_list),
                        )
                    }

                    FilledTonalIconButton(
                        onClick = {
                            if (isSharingCard) return@FilledTonalIconButton
                            isSharingCard = true
                            val statusText = when (tracked?.watchStatus) {
                                WatchStatus.WATCHED -> resources.getString(R.string.status_watched)
                                WatchStatus.WATCHING -> resources.getString(R.string.status_watching)
                                WatchStatus.WATCHLIST -> resources.getString(R.string.status_watchlist)
                                WatchStatus.DROPPED -> resources.getString(R.string.status_dropped)
                                null -> null
                            }
                            val payload = ShareCardPayload(
                                title = detail.title,
                                year = detail.year,
                                director = detail.director,
                                posterUrl = detail.posterUrl,
                                personalRating = tracked?.personalRating,
                                isFavorite = tracked?.isFavorite == true,
                                reviewText = tracked?.reviewText ?: latestEntry?.note,
                                watchedDateEpochDay = tracked?.watchedDateEpochDay ?: latestEntry?.watchedDateEpochDay,
                                tags = latestEntry?.tags.orEmpty(),
                                statusLabel = statusText,
                                profileName = state.profileName.ifBlank { null },
                            )
                            val chooserTitle = resources.getString(R.string.detail_share_chooser)
                            scope.launch {
                                val result = runCatching {
                                    ShareCardGenerator.createShareUri(
                                        context = context,
                                        payload = payload,
                                        colorScheme = filmColorScheme,
                                    )
                                }
                                isSharingCard = false
                                result.fold(
                                    onSuccess = { uri ->
                                        val caption = buildString {
                                            append(detail.title)
                                            detail.year?.let { append(" ($it)") }
                                            tracked?.personalRating?.let { append(" · ${formatHalfStar(it)}/5 ★") }
                                        }
                                        ShareCardGenerator.launchShareSheet(
                                            context = context,
                                            imageUri = uri,
                                            chooserTitle = chooserTitle,
                                            caption = caption,
                                        )
                                    },
                                    onFailure = {
                                        snackbarHostState.showSnackbar(resources.getString(R.string.detail_share_error))
                                    },
                                )
                            }
                        },
                        enabled = !isSharingCard,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.size(44.dp),
                    ) {
                        if (isSharingCard) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.detail_share_card),
                            )
                        }
                    }
                }
            }

            logEditorTarget?.let { target ->
                LogEditorBottomSheet(
                    target = target,
                    favoriteIconTint = favoriteColors.iconTint,
                    onDismiss = { logEditorTarget = null },
                    onSave = { dateDay, rating, isRewatch, isLiked, note, tags ->
                        viewModel.saveLog(
                            entryId = target.entryId,
                            watchedDateEpochDay = dateDay,
                            rating = rating,
                            isRewatch = isRewatch,
                            isLiked = isLiked,
                            note = note,
                            tags = tags,
                        )
                        logEditorTarget = null
                    },
                    onDelete = target.entryId?.let { id ->
                        {
                            viewModel.deleteDiaryEntry(id)
                            logEditorTarget = null
                        }
                    },
                )
            }

            if (showListsSheet) {
                AddToListsBottomSheet(
                    lists = state.allCustomLists,
                    memberIds = state.memberListIds,
                    onToggleList = viewModel::toggleInList,
                    onCreateNew = {
                        showListsSheet = false
                        showCreateListDialog = true
                    },
                    onDismiss = { showListsSheet = false },
                )
            }

            if (showCreateListDialog) {
                ListEditorDialog(
                    title = stringResource(R.string.list_editor_create_title),
                    initialName = "",
                    initialDescription = "",
                    initialIsRanked = false,
                    onDismiss = { showCreateListDialog = false },
                    onSave = { name, desc, ranked ->
                        viewModel.createListAndAddCurrent(name, desc, ranked)
                        showCreateListDialog = false
                    },
                )
            }

            state.relatedLookup?.let { lookup ->
                RelatedTitlesBottomSheet(
                    lookup = lookup,
                    onSelect = { item ->
                        viewModel.dismissRelatedLookup()
                        onOpenRemoteDetail(item)
                    },
                    onDismiss = viewModel::dismissRelatedLookup,
                )
            }

            if (showSeasonPicker) {
                val seasonMap = state.seasonEpisodeMap
                val maxSeason = maxOf(
                    seasonMap.keys.maxOrNull() ?: 1,
                    detail.totalSeasons,
                    tracked?.currentSeason ?: 1,
                ).coerceAtLeast(1)
                val seasons = (1..maxSeason).toList()
                ModalBottomSheet(
                    onDismissRequest = { showSeasonPicker = false },
                    shape = CineTrackShapeTokens.SheetTop,
                ) {
                    Text(
                        text = stringResource(R.string.detail_pick_season),
                        style = CineTrackEmphasizedType.titleLarge,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                        items(seasons, key = { it }) { season ->
                            val epCount = seasonMap[season]
                            val selected = (tracked?.currentSeason ?: 1) == season
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = stringResource(R.string.detail_season_label, season),
                                        style = if (selected) CineTrackEmphasizedType.titleSmall else MaterialTheme.typography.bodyLarge,
                                    )
                                },
                                supportingContent = epCount?.let { count ->
                                    { Text(stringResource(R.string.detail_season_episodes_count, count)) }
                                },
                                trailingContent = if (selected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                } else {
                                    null
                                },
                                modifier = Modifier.clickable {
                                    showSeasonPicker = false
                                    val nextEp = if (season == tracked?.currentSeason) tracked.currentEpisode else 1
                                    viewModel.setSeasonEpisode(season, nextEp)
                                },
                            )
                        }
                    }
                }
            }

            if (showEpisodePicker) {
                val currentSeason = tracked?.currentSeason ?: 1
                val maxEp = (state.seasonEpisodeMap[currentSeason] ?: 24).coerceAtLeast(tracked?.currentEpisode ?: 1)
                val episodes = (0..maxEp).toList()
                ModalBottomSheet(
                    onDismissRequest = { showEpisodePicker = false },
                    shape = CineTrackShapeTokens.SheetTop,
                ) {
                    Text(
                        text = stringResource(R.string.detail_pick_episode),
                        style = CineTrackEmphasizedType.titleLarge,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                        items(episodes, key = { it }) { ep ->
                            val selected = (tracked?.currentEpisode ?: 0) == ep
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = stringResource(R.string.detail_episode_label, ep),
                                        style = if (selected) CineTrackEmphasizedType.titleSmall else MaterialTheme.typography.bodyLarge,
                                    )
                                },
                                trailingContent = if (selected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                } else {
                                    null
                                },
                                modifier = Modifier.clickable {
                                    showEpisodePicker = false
                                    viewModel.setSeasonEpisode(currentSeason, ep)
                                },
                            )
                        }
                    }
                }
            }

            if (showRemoveConfirm && tracked != null) {
                AlertDialog(
                    onDismissRequest = { showRemoveConfirm = false },
                    title = { Text(stringResource(R.string.detail_remove_confirm_title)) },
                    text = { Text(stringResource(R.string.detail_remove_confirm_body, tracked.title)) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showRemoveConfirm = false
                                viewModel.removeFromLibrary()
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.action_delete),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showRemoveConfirm = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun SimilarPosterTile(
    item: RemoteCatalogItem,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(108.dp)
            .clip(CineTrackShapeTokens.PosterTileTouch)
            .clickable(onClick = onClick)
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        PosterArtwork(
            posterUrl = item.posterUrl,
            title = item.title,
            mediaType = item.mediaType,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = item.title,
            style = CineTrackEmphasizedType.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToListsBottomSheet(
    lists: List<CustomListWithItems>,
    memberIds: Set<Long>,
    onToggleList: (Long) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = CineTrackShapeTokens.SheetTop,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.detail_lists_sheet_title),
                    style = CineTrackEmphasizedType.titleLarge,
                )
                TextButton(onClick = onCreateNew) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.lists_new))
                }
            }

            if (lists.isEmpty()) {
                Text(
                    text = stringResource(R.string.lists_empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(lists, key = { it.list.id }) { entry ->
                        val checked = entry.list.id in memberIds
                        ListItem(
                            headlineContent = { Text(entry.list.name) },
                            supportingContent = {
                                Text(stringResource(R.string.lists_count_items, entry.items.size))
                            },
                            trailingContent = {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { onToggleList(entry.list.id) },
                                )
                            },
                            modifier = Modifier.clickable { onToggleList(entry.list.id) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RelatedTitlesBottomSheet(
    lookup: RelatedLookupState,
    onSelect: (RemoteCatalogItem) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = CineTrackShapeTokens.SheetTop,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = stringResource(
                    if (lookup.isGenre) R.string.detail_related_genre_title else R.string.detail_related_person_title,
                    lookup.title,
                ),
                style = CineTrackEmphasizedType.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )

            when {
                lookup.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ExpressiveLoadingSpinner()
                    }
                }
                lookup.items.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.detail_related_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        items(lookup.items, key = { "rel_${it.id}" }) { item ->
                            ListItem(
                                leadingContent = {
                                    PosterArtwork(
                                        posterUrl = item.posterUrl,
                                        title = item.title,
                                        mediaType = item.mediaType,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.width(42.dp),
                                    )
                                },
                                headlineContent = {
                                    Text(
                                        text = item.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                supportingContent = {
                                    val meta = buildList {
                                        item.year?.let { add(it.toString()) }
                                        item.externalRating?.let { add("★ ${String.format(Locale.US, "%.1f", it)}") }
                                    }.joinToString("  ·  ")
                                    if (meta.isNotEmpty()) {
                                        Text(meta)
                                    }
                                },
                                modifier = Modifier.clickable { onSelect(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingBackButton(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalIconButton(
        onClick = onBack,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = modifier
            .statusBarsPadding()
            .padding(12.dp)
            .size(44.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.action_back),
        )
    }
}

@Composable
private fun EpisodeProgressCard(
    state: DetailUiState,
    onPickSeason: () -> Unit,
    onPickEpisode: () -> Unit,
    onAdvance: () -> Unit,
    onResumeWatching: () -> Unit,
    onLoadSeasonEpisodes: (Int) -> Unit,
    onToggleEpisodeWatched: (Int, Int) -> Unit,
    onMarkSeasonWatched: (Int, Boolean) -> Unit,
) {
    val tracked = state.trackedItem
    val currentSeason = tracked?.currentSeason ?: 1
    val currentEpisode = tracked?.currentEpisode ?: 0
    val watchedCount = state.watchedEpisodesCount
    val totalEpisodes = state.totalEpisodes
    val pct = (state.progressFraction * 100f).toInt()

    var checklistExpanded by rememberSaveable { mutableStateOf(false) }
    var activeChecklistSeason by rememberSaveable(currentSeason) { mutableIntStateOf(currentSeason) }
    val seasonNumbers = remember(state.seasonEpisodeMap, state.detail?.totalSeasons) {
        val fromMap = state.seasonEpisodeMap.keys.filter { it > 0 }.sorted()
        if (fromMap.isNotEmpty()) {
            fromMap
        } else {
            val count = (state.detail?.totalSeasons ?: 0).coerceAtLeast(1)
            (1..count).toList()
        }
    }

    LaunchedEffect(checklistExpanded, activeChecklistSeason) {
        if (checklistExpanded) {
            onLoadSeasonEpisodes(activeChecklistSeason)
        }
    }

    Surface(
        shape = CineTrackShapeTokens.CardContainer,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.detail_episode_progress),
                    style = CineTrackEmphasizedType.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (totalEpisodes > 0) {
                    Text(
                        text = stringResource(R.string.detail_progress_summary, watchedCount, totalEpisodes, pct),
                        style = CineTrackEmphasizedType.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (state.hasNewEpisodesAvailable) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.detail_new_episodes_badge),
                            style = CineTrackEmphasizedType.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        TextButton(onClick = onResumeWatching) {
                            Text(
                                text = stringResource(R.string.detail_resume_watching),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onPickSeason,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.detail_season_label, currentSeason),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                }

                OutlinedButton(
                    onClick = onPickEpisode,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.detail_episode_label, currentEpisode),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                }

                FilledIconButton(
                    onClick = onAdvance,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.home_episode_plus_one),
                    )
                }
            }

            if (totalEpisodes > 0) {
                WavyEpisodeProgress(progress = state.progressFraction)
            }

            if (totalEpisodes > 0 || state.seasonEpisodeMap.isNotEmpty()) {
                TextButton(
                    onClick = { checklistExpanded = !checklistExpanded },
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Checklist,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (checklistExpanded) R.string.detail_episodes_list_hide else R.string.detail_episodes_list_show,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = if (checklistExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                    )
                }

                AnimatedVisibility(visible = checklistExpanded) {
                    val watchedKeys = state.effectiveWatchedEpisodeKeys
                    val seasonEpisodes = state.episodesForSeason(activeChecklistSeason)
                    val allSeasonWatched = seasonEpisodes.isNotEmpty() &&
                        seasonEpisodes.all { MediaItem.episodeKey(activeChecklistSeason, it.episodeNumber) in watchedKeys }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (seasonNumbers.size > 1) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(seasonNumbers, key = { "chk_s_$it" }) { season ->
                                    FilterChip(
                                        selected = activeChecklistSeason == season,
                                        onClick = { activeChecklistSeason = season },
                                        label = { Text(stringResource(R.string.detail_season_label, season)) },
                                    )
                                }
                            }
                        }

                        if (seasonEpisodes.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(
                                    onClick = {
                                        onMarkSeasonWatched(activeChecklistSeason, !allSeasonWatched)
                                    },
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (allSeasonWatched) {
                                                R.string.detail_clear_season_watched
                                            } else {
                                                R.string.detail_mark_season_watched
                                            },
                                        ),
                                    )
                                }
                            }
                        }

                        if (activeChecklistSeason in state.loadingSeasons && seasonEpisodes.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                seasonEpisodes.forEach { ep ->
                                    val checked = MediaItem.episodeKey(activeChecklistSeason, ep.episodeNumber) in watchedKeys
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (checked) {
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                onToggleEpisodeWatched(activeChecklistSeason, ep.episodeNumber)
                                            },
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = {
                                                    onToggleEpisodeWatched(activeChecklistSeason, ep.episodeNumber)
                                                },
                                            )
                                            Text(
                                                text = stringResource(R.string.detail_episode_number_short, ep.episodeNumber),
                                                style = CineTrackEmphasizedType.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = ep.title ?: stringResource(R.string.detail_episode_label, ep.episodeNumber),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (!ep.releaseDate.isNullOrBlank()) {
                                                    Text(
                                                        text = ep.releaseDate,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LogEditorBottomSheet(
    target: LogEditorTarget,
    favoriteIconTint: androidx.compose.ui.graphics.Color,
    onDismiss: () -> Unit,
    onSave: (
        watchedDateEpochDay: Long,
        rating: Float?,
        isRewatch: Boolean,
        isLiked: Boolean,
        note: String?,
        tags: List<String>,
    ) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val platformLocale = LocalLocale.current.platformLocale
    var dateEpochDay by remember(target) { mutableLongStateOf(target.initialDateEpochDay) }
    var rating by remember(target) { mutableStateOf(target.initialRating) }
    var isRewatch by remember(target) { mutableStateOf(target.initialIsRewatch) }
    var isLiked by remember(target) { mutableStateOf(target.initialIsLiked) }
    var note by remember(target) { mutableStateOf(target.initialNote) }
    var tagsInput by remember(target) { mutableStateOf(target.initialTags.joinToString(", ")) }
    var showDatePicker by remember { mutableStateOf(false) }

    val dateFormatter = remember(platformLocale) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(platformLocale)
    }

    val presetTags = listOf(
        stringResource(R.string.tag_preset_imax),
        stringResource(R.string.tag_preset_cinema),
        stringResource(R.string.tag_preset_friends),
        stringResource(R.string.tag_preset_original),
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = CineTrackShapeTokens.SheetTop,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(
                    when {
                        target.isRewatchFlow -> R.string.log_sheet_title_rewatch
                        target.entryId != null -> R.string.log_sheet_title_edit
                        else -> R.string.log_sheet_title_new
                    },
                ),
                style = CineTrackEmphasizedType.headlineSmall,
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showDatePicker = true },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.log_sheet_date),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Text(
                        text = LocalDate.ofEpochDay(dateEpochDay).format(dateFormatter),
                        style = CineTrackEmphasizedType.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            HalfStarRatingBar(
                rating = rating,
                onRatingChange = { rating = it },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = isRewatch,
                    onClick = { isRewatch = !isRewatch },
                    label = { Text(stringResource(R.string.log_sheet_rewatch)) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                )
                FilterChip(
                    selected = isLiked,
                    onClick = { isLiked = !isLiked },
                    label = { Text(stringResource(R.string.log_sheet_like)) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            tint = if (isLiked) favoriteIconTint else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }

            OutlinedTextField(
                value = tagsInput,
                onValueChange = { tagsInput = it },
                singleLine = true,
                label = { Text(stringResource(R.string.log_sheet_tags_label)) },
                placeholder = { Text(stringResource(R.string.log_sheet_tags_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )

            val parsedTags = remember(tagsInput) {
                tagsInput.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                presetTags.forEach { preset ->
                    val active = parsedTags.any { it.equals(preset, ignoreCase = true) }
                    FilterChip(
                        selected = active,
                        onClick = {
                            val updated = if (active) {
                                parsedTags.filterNot { it.equals(preset, ignoreCase = true) }
                            } else {
                                parsedTags + preset
                            }
                            tagsInput = updated.joinToString(", ")
                        },
                        label = { Text("#$preset") },
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.log_sheet_review_label)) },
                placeholder = { Text(stringResource(R.string.log_sheet_review_hint)) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.log_sheet_delete_entry),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                Button(
                    onClick = {
                        onSave(dateEpochDay, rating, isRewatch, isLiked, note, parsedTags)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.log_sheet_save),
                        style = CineTrackEmphasizedType.labelLarge,
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = LocalDate.ofEpochDay(dateEpochDay)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            dateEpochDay = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toEpochDay()
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

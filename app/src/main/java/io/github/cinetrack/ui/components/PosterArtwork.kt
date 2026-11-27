package io.github.cinetrack.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.ui.theme.CineTrackEmphasizedType
import io.github.cinetrack.ui.theme.CineTrackShapeTokens

@Composable
fun PosterArtwork(
    posterUrl: String?,
    title: String,
    mediaType: MediaType,
    modifier: Modifier = Modifier,
    shape: Shape = CineTrackShapeTokens.PosterGrid,
) {
    val context = LocalContext.current
    val hasUrl = !posterUrl.isNullOrBlank()
    var isLoaded by remember(posterUrl) { mutableStateOf(false) }
    var loadFailed by remember(posterUrl) { mutableStateOf(false) }

    val request = remember(context, posterUrl) {
        if (hasUrl) {
            ImageRequest.Builder(context)
                .data(posterUrl)
                .crossfade(160)
                .build()
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(2f / 3f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (!isLoaded) {
            PosterFallback(
                title = title,
                mediaType = mediaType,
                showTitle = !hasUrl || loadFailed,
            )
        }
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                onSuccess = {
                    isLoaded = true
                    loadFailed = false
                },
                onError = {
                    isLoaded = false
                    loadFailed = true
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun PosterFallback(
    title: String,
    mediaType: MediaType,
    showTitle: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val fallbackBrush = remember(colors.surfaceContainerHighest, colors.surfaceContainerLow) {
        Brush.verticalGradient(
            listOf(
                colors.surfaceContainerHighest,
                colors.surfaceContainerLow,
            ),
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(fallbackBrush)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (showTitle) {
            Text(
                text = title,
                style = CineTrackEmphasizedType.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        } else {
            Icon(
                imageVector = if (mediaType == MediaType.SERIES) Icons.Rounded.Tv else Icons.Rounded.Movie,
                contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.45f),
            )
        }
    }
}

@Composable
fun BackdropHeroArtwork(
    backdropUrl: String?,
    fallbackPosterUrl: String?,
    title: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val surface = MaterialTheme.colorScheme.surface
    val url = backdropUrl?.takeIf { it.isNotBlank() } ?: fallbackPosterUrl
    val request = remember(context, url) {
        if (!url.isNullOrBlank()) {
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(200)
                .build()
        } else {
            null
        }
    }
    val scrimBrush = remember(surface) {
        Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.35f),
            0.45f to Color.Transparent,
            0.82f to surface.copy(alpha = 0.85f),
            1.0f to surface,
        )
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimBrush),
        )
    }
}

package io.github.cinetrack.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StarHalf
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

@Composable
fun HalfStarRatingBar(
    rating: Float?,
    onRatingChange: (Float?) -> Unit,
    modifier: Modifier = Modifier,
    starSize: Dp = 36.dp,
) {
    val haptic = LocalHapticFeedback.current
    val currentOnRatingChange by rememberUpdatedState(onRatingChange)
    var rowWidthPx by remember { mutableIntStateOf(1) }
    var lastHapticValue by remember { mutableFloatStateOf(rating ?: 0f) }

    LaunchedEffect(rating) {
        lastHapticValue = rating ?: 0f
    }

    fun positionToHalfStar(xPx: Float): Float {
        val fraction = (xPx / rowWidthPx.coerceAtLeast(1)).coerceIn(0f, 1f)
        val steps = ceil((fraction * 10f).toDouble()).toInt().coerceIn(1, 10)
        return steps * 0.5f
    }

    val currentValue = rating ?: 0f
    val description = if (currentValue > 0f) {
        "${formatHalfStar(currentValue)} / 5"
    } else {
        "0 / 5"
    }

    Row(
        modifier = modifier
            .height(48.dp)
            .onSizeChanged { rowWidthPx = it.width }
            .semantics(mergeDescendants = true) { contentDescription = description }
            .pointerInput(rating) {
                detectTapGestures { offset ->
                    val tapped = positionToHalfStar(offset.x)
                    val next = if (rating == tapped) null else tapped
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    lastHapticValue = next ?: 0f
                    currentOnRatingChange(next)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val dragged = positionToHalfStar(change.position.x)
                    if (dragged != lastHapticValue) {
                        lastHapticValue = dragged
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnRatingChange(dragged)
                    }
                }
            },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 1..5) {
            val isFull = currentValue >= index
            val isHalf = !isFull && currentValue >= (index - 0.5f)
            val targetScale = if (isFull || isHalf) 1.06f else 1.0f
            val scale by animateFloatAsState(
                targetValue = targetScale,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 800f),
                label = "starScale_$index",
            )
            Box(
                modifier = Modifier
                    .size(starSize)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when {
                        isFull -> Icons.Rounded.Star
                        isHalf -> Icons.AutoMirrored.Rounded.StarHalf
                        else -> Icons.Rounded.StarOutline
                    },
                    contentDescription = null,
                    modifier = Modifier.size(starSize),
                    tint = if (isFull || isHalf) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    },
                )
            }
        }
    }
}

@Composable
fun CompactStarStrip(
    rating: Float,
    modifier: Modifier = Modifier,
    starSize: Dp = 13.dp,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fullCount = rating.toInt().coerceIn(0, 5)
        val hasHalf = (rating - fullCount) >= 0.45f
        repeat(fullCount) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                modifier = Modifier.size(starSize),
                tint = MaterialTheme.colorScheme.tertiary,
            )
        }
        if (hasHalf) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.StarHalf,
                contentDescription = null,
                modifier = Modifier.size(starSize),
                tint = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}

fun formatHalfStar(value: Float): String =
    if (value % 1f == 0f) value.toInt().toString() else String.format(java.util.Locale.US, "%.1f", value)

package io.github.cinetrack.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object CineTrackRadii {
    val None: Dp = 0.dp
    val ExtraSmall: Dp = 4.dp
    val Small: Dp = 8.dp
    val Medium: Dp = 12.dp
    val Large: Dp = 16.dp
    val LargeIncreased: Dp = 20.dp
    val ExtraLarge: Dp = 28.dp
    val ExtraLargeIncreased: Dp = 32.dp
    val ExtraExtraLarge: Dp = 48.dp

    fun opticalInner(outer: Dp, padding: Dp): Dp = (outer - padding).coerceAtLeast(ExtraSmall)
}

object CineTrackShapeTokens {
    val CardContainer = RoundedCornerShape(CineTrackRadii.LargeIncreased)
    val PosterGrid = RoundedCornerShape(CineTrackRadii.Medium)
    val PosterTileTouch = RoundedCornerShape(
        topStart = CineTrackRadii.Medium,
        topEnd = CineTrackRadii.Medium,
        bottomStart = CineTrackRadii.ExtraSmall,
        bottomEnd = CineTrackRadii.ExtraSmall,
    )
    val PosterDetail = RoundedCornerShape(CineTrackRadii.Large)
    val Pill = CircleShape
    val SheetTop = RoundedCornerShape(
        topStart = CineTrackRadii.ExtraLarge,
        topEnd = CineTrackRadii.ExtraLarge,
    )
    val SegmentedTop = RoundedCornerShape(
        topStart = CineTrackRadii.Large,
        topEnd = CineTrackRadii.Large,
        bottomStart = CineTrackRadii.ExtraSmall,
        bottomEnd = CineTrackRadii.ExtraSmall,
    )
    val SegmentedMiddle = RoundedCornerShape(CineTrackRadii.ExtraSmall)
    val SegmentedBottom = RoundedCornerShape(
        topStart = CineTrackRadii.ExtraSmall,
        topEnd = CineTrackRadii.ExtraSmall,
        bottomStart = CineTrackRadii.Large,
        bottomEnd = CineTrackRadii.Large,
    )
    val SegmentedSingle = RoundedCornerShape(CineTrackRadii.Large)
}

val CineTrackShapes = Shapes(
    extraSmall = RoundedCornerShape(CineTrackRadii.ExtraSmall),
    small = RoundedCornerShape(CineTrackRadii.Small),
    medium = RoundedCornerShape(CineTrackRadii.Medium),
    large = RoundedCornerShape(CineTrackRadii.Large),
    extraLarge = RoundedCornerShape(CineTrackRadii.ExtraLarge),
)

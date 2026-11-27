package io.github.cinetrack.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class FavoriteColors(
    val container: Color,
    val content: Color,
    val iconTint: Color,
)

fun favoriteColorsFor(isDark: Boolean): FavoriteColors = if (isDark) {
    FavoriteColors(
        container = Color(0xFF4A1023),
        content = Color(0xFFFF8BA7),
        iconTint = Color(0xFFFF7597),
    )
} else {
    FavoriteColors(
        container = Color(0xFFFFD9E2),
        content = Color(0xFFA8103D),
        iconTint = Color(0xFFC21849),
    )
}

val CinemaDarkColorScheme = darkColorScheme(
    primary = Color(0xFF7ADBA9),
    onPrimary = Color(0xFF003822),
    primaryContainer = Color(0xFF005234),
    onPrimaryContainer = Color(0xFF97F8C4),

    secondary = Color(0xFFB3CCC0),
    onSecondary = Color(0xFF1F352C),
    secondaryContainer = Color(0xFF354B42),
    onSecondaryContainer = Color(0xFFCFE9DC),

    tertiary = Color(0xFFF6C26B),
    onTertiary = Color(0xFF432B00),
    tertiaryContainer = Color(0xFF604000),
    onTertiaryContainer = Color(0xFFFFDFAA),

    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    background = Color(0xFF0F1512),
    onBackground = Color(0xFFDFE4DF),
    surface = Color(0xFF0F1512),
    onSurface = Color(0xFFDFE4DF),
    surfaceVariant = Color(0xFF404944),
    onSurfaceVariant = Color(0xFFC0C9C2),

    outline = Color(0xFF8A938D),
    outlineVariant = Color(0xFF404944),
    scrim = Color(0xFF000000),

    inverseSurface = Color(0xFFDFE4DF),
    inverseOnSurface = Color(0xFF2C322E),
    inversePrimary = Color(0xFF006C47),

    surfaceDim = Color(0xFF0F1512),
    surfaceBright = Color(0xFF353B37),
    surfaceContainerLowest = Color(0xFF0A0F0D),
    surfaceContainerLow = Color(0xFF171D1A),
    surfaceContainer = Color(0xFF1B211E),
    surfaceContainerHigh = Color(0xFF262C28),
    surfaceContainerHighest = Color(0xFF313733),
)

val CinemaLightColorScheme = lightColorScheme(
    primary = Color(0xFF006C47),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF97F8C4),
    onPrimaryContainer = Color(0xFF002113),

    secondary = Color(0xFF4C6358),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFE9DC),
    onSecondaryContainer = Color(0xFF092017),

    tertiary = Color(0xFF7D5700),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDFAA),
    onTertiaryContainer = Color(0xFF271900),

    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    background = Color(0xFFF6FBF6),
    onBackground = Color(0xFF171D1A),
    surface = Color(0xFFF6FBF6),
    onSurface = Color(0xFF171D1A),
    surfaceVariant = Color(0xFFDCE5DE),
    onSurfaceVariant = Color(0xFF404944),

    outline = Color(0xFF707973),
    outlineVariant = Color(0xFFC0C9C2),
    scrim = Color(0xFF000000),

    inverseSurface = Color(0xFF2C322E),
    inverseOnSurface = Color(0xFFEDF2ED),
    inversePrimary = Color(0xFF7ADBA9),

    surfaceDim = Color(0xFFD6DBD6),
    surfaceBright = Color(0xFFF6FBF6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F5F0),
    surfaceContainer = Color(0xFFEAEFEA),
    surfaceContainerHigh = Color(0xFFE4E9E4),
    surfaceContainerHighest = Color(0xFFDFE4DF),
)

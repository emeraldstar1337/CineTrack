package io.github.cinetrack.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val seedColorCache = LruCache<String, Int>(96)
private val prewarmScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

fun prewarmMediaSeedColor(context: Context, artworkUrl: String?) {
    val url = artworkUrl?.takeIf { it.isNotBlank() } ?: return
    if (seedColorCache.get(url) != null) return
    val appContext = context.applicationContext
    prewarmScope.launch {
        val extracted = extractSeedColor(appContext, url)
        if (extracted != null) {
            seedColorCache.put(url, extracted)
        }
    }
}

@Composable
fun rememberMediaColorScheme(
    primaryArtworkUrl: String?,
    fallbackArtworkUrl: String?,
    baseScheme: ColorScheme,
): ColorScheme {
    val context = LocalContext.current
    val isDark = baseScheme.surface.luminance() < 0.5f
    val resolvedUrl = primaryArtworkUrl?.takeIf { it.isNotBlank() }
        ?: fallbackArtworkUrl?.takeIf { it.isNotBlank() }

    var seedColor by remember(resolvedUrl) {
        mutableStateOf(resolvedUrl?.let { seedColorCache.get(it) }?.let(::Color))
    }

    LaunchedEffect(resolvedUrl, fallbackArtworkUrl) {
        if (seedColor != null) return@LaunchedEffect
        val candidates = listOfNotNull(
            primaryArtworkUrl?.takeIf { it.isNotBlank() },
            fallbackArtworkUrl?.takeIf { it.isNotBlank() },
        ).distinct()

        for (url in candidates) {
            seedColorCache.get(url)?.let { cached ->
                seedColor = Color(cached)
                return@LaunchedEffect
            }
            val extracted = extractSeedColor(context.applicationContext, url)
            if (extracted != null) {
                seedColorCache.put(url, extracted)
                seedColor = Color(extracted)
                return@LaunchedEffect
            }
        }
    }

    return remember(seedColor, baseScheme, isDark) {
        val seed = seedColor ?: return@remember baseScheme
        buildMediaColorScheme(seedColor = seed, baseScheme = baseScheme, isDark = isDark)
    }
}

private suspend fun extractSeedColor(
    context: Context,
    url: String,
): Int? = withContext(Dispatchers.Default) {
    val loader = SingletonImageLoader.get(context)
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(48, 72)
        .scale(Scale.FIT)
        .allowHardware(false)
        .build()

    val result = runCatching { loader.execute(request) }.getOrNull() as? SuccessResult ?: return@withContext null
    val bitmap = runCatching {
        result.image.toBitmap(
            width = result.image.width.coerceIn(1, 72),
            height = result.image.height.coerceIn(1, 72),
            config = Bitmap.Config.ARGB_8888,
        )
    }.getOrNull() ?: return@withContext null

    val palette = Palette.from(bitmap)
        .maximumColorCount(8)
        .generate()

    pickExpressiveSwatchRgb(palette)
}

private fun pickExpressiveSwatchRgb(palette: Palette): Int? {
    fun Palette.Swatch?.isChromatic(minSat: Float): Boolean {
        if (this == null) return false
        val hsl = this.hsl
        return hsl[1] >= minSat && hsl[2] in 0.12f..0.86f
    }

    val candidates = listOf(
        palette.vibrantSwatch to 0.24f,
        palette.darkVibrantSwatch to 0.24f,
        palette.lightVibrantSwatch to 0.22f,
        palette.mutedSwatch to 0.16f,
        palette.darkMutedSwatch to 0.16f,
        palette.dominantSwatch to 0.12f,
    )
    for ((swatch, minSat) in candidates) {
        if (swatch.isChromatic(minSat)) {
            return swatch!!.rgb
        }
    }
    return null
}

internal fun buildMediaColorScheme(
    seedColor: Color,
    baseScheme: ColorScheme,
    isDark: Boolean,
): ColorScheme {
    val (hue, rawSat, _) = rgbToHsl(seedColor.red, seedColor.green, seedColor.blue)
    if (rawSat < 0.08f) {
        return baseScheme
    }

    val primarySat = rawSat.coerceIn(0.40f, 0.74f)
    val secondarySat = (rawSat * 0.48f).coerceIn(0.18f, 0.36f)
    val surfaceSat = (rawSat * 0.38f).coerceIn(0.14f, 0.28f)
    val tertiaryHue = (hue + 44f) % 360f
    val tertiarySat = rawSat.coerceIn(0.42f, 0.72f)

    return if (isDark) {
        val surface = hslToColor(hue, surfaceSat, 0.075f)
        val surfaceLowest = hslToColor(hue, surfaceSat, 0.050f)
        val surfaceLow = hslToColor(hue, surfaceSat, 0.115f)
        val surfaceDefault = hslToColor(hue, surfaceSat, 0.145f)
        val surfaceHigh = hslToColor(hue, surfaceSat, 0.185f)
        val surfaceHighest = hslToColor(hue, surfaceSat, 0.235f)
        val surfaceBright = hslToColor(hue, surfaceSat * 0.85f, 0.27f)

        val onSurface = ensureContrast(hue, 0.08f, 0.92f, surfaceHigh, minRatio = 7.0f, lighten = true)
        val onSurfaceVariant = ensureContrast(hue, 0.12f, 0.74f, surfaceLow, minRatio = 4.8f, lighten = true)

        val primary = ensureContrast(hue, primarySat, 0.77f, surfaceLow, minRatio = 4.8f, lighten = true)
        val onPrimary = ensureContrast(hue, primarySat * 0.85f, 0.15f, primary, minRatio = 5.2f, lighten = false)
        val primaryContainer = hslToColor(hue, primarySat * 0.78f, 0.26f)
        val onPrimaryContainer = ensureContrast(hue, primarySat * 0.9f, 0.92f, primaryContainer, minRatio = 5.5f, lighten = true)

        val secondary = ensureContrast(hue, secondarySat, 0.78f, surfaceLow, minRatio = 4.8f, lighten = true)
        val onSecondary = ensureContrast(hue, secondarySat, 0.16f, secondary, minRatio = 5.0f, lighten = false)
        val secondaryContainer = hslToColor(hue, secondarySat * 0.95f, 0.25f)
        val onSecondaryContainer = ensureContrast(hue, secondarySat * 0.85f, 0.90f, secondaryContainer, minRatio = 5.5f, lighten = true)

        val tertiary = ensureContrast(tertiaryHue, tertiarySat, 0.76f, surfaceLow, minRatio = 4.8f, lighten = true)
        val onTertiary = ensureContrast(tertiaryHue, tertiarySat * 0.85f, 0.15f, tertiary, minRatio = 5.0f, lighten = false)
        val tertiaryContainer = hslToColor(tertiaryHue, tertiarySat * 0.75f, 0.27f)
        val onTertiaryContainer = ensureContrast(tertiaryHue, tertiarySat * 0.9f, 0.92f, tertiaryContainer, minRatio = 5.5f, lighten = true)

        baseScheme.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = surface,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = hslToColor(hue, surfaceSat * 0.9f, 0.26f),
            onSurfaceVariant = onSurfaceVariant,
            outline = hslToColor(hue, surfaceSat * 0.75f, 0.54f),
            outlineVariant = hslToColor(hue, surfaceSat * 0.85f, 0.28f),
            surfaceDim = surface,
            surfaceBright = surfaceBright,
            surfaceContainerLowest = surfaceLowest,
            surfaceContainerLow = surfaceLow,
            surfaceContainer = surfaceDefault,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHighest,
        )
    } else {
        val surface = hslToColor(hue, surfaceSat * 0.95f, 0.965f)
        val surfaceLowest = Color.White
        val surfaceLow = hslToColor(hue, surfaceSat, 0.935f)
        val surfaceDefault = hslToColor(hue, surfaceSat, 0.910f)
        val surfaceHigh = hslToColor(hue, surfaceSat, 0.880f)
        val surfaceHighest = hslToColor(hue, surfaceSat, 0.845f)

        val onSurface = ensureContrast(hue, 0.14f, 0.12f, surfaceHigh, minRatio = 7.0f, lighten = false)
        val onSurfaceVariant = ensureContrast(hue, 0.14f, 0.30f, surfaceLow, minRatio = 4.8f, lighten = false)

        val primary = ensureContrast(hue, primarySat, 0.36f, surfaceLow, minRatio = 4.8f, lighten = false)
        val onPrimary = ensureContrast(hue, 0.12f, 0.98f, primary, minRatio = 4.8f, lighten = true)
        val primaryContainer = hslToColor(hue, primarySat * 0.85f, 0.88f)
        val onPrimaryContainer = ensureContrast(hue, primarySat * 0.85f, 0.16f, primaryContainer, minRatio = 5.5f, lighten = false)

        val secondary = ensureContrast(hue, secondarySat, 0.38f, surfaceLow, minRatio = 4.6f, lighten = false)
        val onSecondary = ensureContrast(hue, 0.10f, 0.98f, secondary, minRatio = 4.8f, lighten = true)
        val secondaryContainer = hslToColor(hue, secondarySat * 0.95f, 0.86f)
        val onSecondaryContainer = ensureContrast(hue, secondarySat, 0.16f, secondaryContainer, minRatio = 5.5f, lighten = false)

        val tertiary = ensureContrast(tertiaryHue, tertiarySat, 0.37f, surfaceLow, minRatio = 4.6f, lighten = false)
        val onTertiary = ensureContrast(tertiaryHue, 0.12f, 0.98f, tertiary, minRatio = 4.8f, lighten = true)
        val tertiaryContainer = hslToColor(tertiaryHue, tertiarySat * 0.85f, 0.88f)
        val onTertiaryContainer = ensureContrast(tertiaryHue, tertiarySat * 0.85f, 0.16f, tertiaryContainer, minRatio = 5.5f, lighten = false)

        baseScheme.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = surface,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = hslToColor(hue, surfaceSat * 0.9f, 0.86f),
            onSurfaceVariant = onSurfaceVariant,
            outline = hslToColor(hue, surfaceSat * 0.85f, 0.48f),
            outlineVariant = hslToColor(hue, surfaceSat * 0.85f, 0.78f),
            surfaceDim = hslToColor(hue, surfaceSat * 0.9f, 0.86f),
            surfaceBright = surface,
            surfaceContainerLowest = surfaceLowest,
            surfaceContainerLow = surfaceLow,
            surfaceContainer = surfaceDefault,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHighest,
        )
    }
}

internal fun contrastRatio(a: Color, b: Color): Float {
    val l1 = a.luminance()
    val l2 = b.luminance()
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

private fun ensureContrast(
    hue: Float,
    saturation: Float,
    initialLightness: Float,
    background: Color,
    minRatio: Float,
    lighten: Boolean,
): Color {
    var l = initialLightness.coerceIn(0.02f, 0.99f)
    repeat(28) {
        val candidate = hslToColor(hue, saturation, l)
        if (contrastRatio(candidate, background) >= minRatio) {
            return candidate
        }
        l = if (lighten) {
            (l + 0.03f).coerceAtMost(0.99f)
        } else {
            (l - 0.03f).coerceAtLeast(0.02f)
        }
    }
    return if (lighten) Color(0xFFFDFDFD) else Color(0xFF0A0A0A)
}

internal fun rgbToHsl(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
    val maxVal = max(r, max(g, b))
    val minVal = min(r, min(g, b))
    val l = (maxVal + minVal) / 2f
    val delta = maxVal - minVal
    if (delta < 1e-5f) {
        return Triple(0f, 0f, l)
    }
    val s = delta / (1f - abs(2f * l - 1f))
    val rawHue = when (maxVal) {
        r -> ((g - b) / delta) % 6f
        g -> ((b - r) / delta) + 2f
        else -> ((r - g) / delta) + 4f
    }
    val h = ((rawHue * 60f) + 360f) % 360f
    return Triple(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

internal fun hslToColor(h: Float, s: Float, l: Float): Color {
    val sat = s.coerceIn(0f, 1f)
    val light = l.coerceIn(0f, 1f)
    val c = (1f - abs(2f * light - 1f)) * sat
    val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
    val m = light - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
    )
}

package io.github.cinetrack.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaDynamicThemeTest {

    @Test
    fun darkAndLightGeneratedSchemes_meetContrastRatiosAcrossAllHues() {
        val sampleHues = (0 until 360 step 30).map { it.toFloat() }
        for (hue in sampleHues) {
            val seed = hslToColor(hue, 0.75f, 0.48f)

            val dark = buildMediaColorScheme(seed, CinemaDarkColorScheme, isDark = true)
            assertTrue("Dark onSurface contrast failed for hue $hue", contrastRatio(dark.onSurface, dark.surfaceContainerHigh) >= 7.0f)
            assertTrue("Dark onSurfaceVariant contrast failed for hue $hue", contrastRatio(dark.onSurfaceVariant, dark.surfaceContainerLow) >= 4.5f)
            assertTrue("Dark primary/onPrimary contrast failed for hue $hue", contrastRatio(dark.onPrimary, dark.primary) >= 4.5f)
            assertTrue("Dark primaryContainer contrast failed for hue $hue", contrastRatio(dark.onPrimaryContainer, dark.primaryContainer) >= 4.5f)
            assertTrue("Dark secondaryContainer contrast failed for hue $hue", contrastRatio(dark.onSecondaryContainer, dark.secondaryContainer) >= 4.5f)
            assertTrue("Dark tertiary/onTertiary contrast failed for hue $hue", contrastRatio(dark.onTertiary, dark.tertiary) >= 4.5f)

            val light = buildMediaColorScheme(seed, CinemaLightColorScheme, isDark = false)
            assertTrue("Light onSurface contrast failed for hue $hue", contrastRatio(light.onSurface, light.surfaceContainerHigh) >= 7.0f)
            assertTrue("Light onSurfaceVariant contrast failed for hue $hue", contrastRatio(light.onSurfaceVariant, light.surfaceContainerLow) >= 4.5f)
            assertTrue("Light primary/onPrimary contrast failed for hue $hue", contrastRatio(light.onPrimary, light.primary) >= 4.5f)
            assertTrue("Light primaryContainer contrast failed for hue $hue", contrastRatio(light.onPrimaryContainer, light.primaryContainer) >= 4.5f)
            assertTrue("Light secondaryContainer contrast failed for hue $hue", contrastRatio(light.onSecondaryContainer, light.secondaryContainer) >= 4.5f)
            assertTrue("Light tertiary/onTertiary contrast failed for hue $hue", contrastRatio(light.onTertiary, light.tertiary) >= 4.5f)
        }
    }

    @Test
    fun redAndBlueSeeds_tintSurfaceTowardsFilmColor() {
        val crimsonDark = buildMediaColorScheme(Color(0xFFD32F2F), CinemaDarkColorScheme, isDark = true)
        assertTrue("Red film should produce warm red-tinted dark surface", crimsonDark.surface.red > crimsonDark.surface.blue)

        val oceanDark = buildMediaColorScheme(Color(0xFF1E6CEB), CinemaDarkColorScheme, isDark = true)
        assertTrue("Blue film should produce cool blue-tinted dark surface", oceanDark.surface.blue > oceanDark.surface.red)
    }

    @Test
    fun grayscaleSeed_fallsBackToBaseScheme() {
        val result = buildMediaColorScheme(Color(0xFF707070), CinemaDarkColorScheme, isDark = true)
        assertEquals(CinemaDarkColorScheme, result)
    }

    @Test
    fun favoriteColorPairs_meetContrastInDarkAndLight() {
        val dark = favoriteColorsFor(isDark = true)
        val light = favoriteColorsFor(isDark = false)
        assertTrue("Dark favorite button contrast must be >= 4.5", contrastRatio(dark.content, dark.container) >= 4.5f)
        assertTrue("Light favorite button contrast must be >= 4.5", contrastRatio(light.content, light.container) >= 4.5f)
    }
}

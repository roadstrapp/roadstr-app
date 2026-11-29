package app.roadstr.feature.navigation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import app.roadstr.core.ui.theme.RoadstrThemeTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationHudMetricsTest {
    @Test
    fun `numeric distance labels split value and unit cleanly`() {
        assertEquals(
            NavigationHudMetrics.DistanceLabelParts("600", "m"),
            NavigationHudMetrics.splitDistanceLabel("600 m"),
        )
        assertEquals(
            NavigationHudMetrics.DistanceLabelParts("1.3", "km"),
            NavigationHudMetrics.splitDistanceLabel("1.3 km"),
        )
        assertEquals(
            NavigationHudMetrics.DistanceLabelParts("2,5", "km"),
            NavigationHudMetrics.splitDistanceLabel("2,5 km"),
        )
        assertEquals(
            NavigationHudMetrics.DistanceLabelParts("400", "ft"),
            NavigationHudMetrics.splitDistanceLabel("  400 ft  "),
        )
    }

    @Test
    fun `non-numeric labels such as Now stay intact`() {
        val now = NavigationHudMetrics.splitDistanceLabel("Now")
        assertEquals("Now", now.primary)
        assertNull(now.unit)

        val ora = NavigationHudMetrics.splitDistanceLabel("Ora")
        assertEquals("Ora", ora.primary)
        assertNull(ora.unit)

        val empty = NavigationHudMetrics.splitDistanceLabel("")
        assertEquals("", empty.primary)
        assertNull(empty.unit)
    }

    @Test
    fun `onAccentColor picks white on Nostr purple and dark ink on Bitcoin orange`() {
        val purple = Color(RoadstrThemeTokens.NOSTR_PURPLE_ARGB)
        val orange = Color(RoadstrThemeTokens.BITCOIN_ORANGE_ARGB)

        assertEquals(Color.White, NavigationHudMetrics.onAccentColor(purple))
        assertEquals(Color(0xFF1A_1A2E), NavigationHudMetrics.onAccentColor(orange))
    }

    @Test
    fun `highContrastAccent deepens bright Bitcoin orange on light surfaces only`() {
        val purple = Color(RoadstrThemeTokens.NOSTR_PURPLE_ARGB)
        val orange = Color(RoadstrThemeTokens.BITCOIN_ORANGE_ARGB)

        assertEquals(purple, NavigationHudMetrics.highContrastAccent(purple, darkSurface = false))
        assertEquals(purple, NavigationHudMetrics.highContrastAccent(purple, darkSurface = true))
        assertEquals(orange, NavigationHudMetrics.highContrastAccent(orange, darkSurface = true))

        val lightOrange = NavigationHudMetrics.highContrastAccent(orange, darkSurface = false)
        assertTrue(lightOrange.luminance() < orange.luminance())
    }

    @Test
    fun `maneuver tile glyph and exit number stay legible on every accent`() {
        fun contrast(a: Color, b: Color): Float {
            val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
            return (hi + 0.05f) / (lo + 0.05f)
        }
        listOf(RoadstrThemeTokens.NOSTR_PURPLE_ARGB, RoadstrThemeTokens.BITCOIN_ORANGE_ARGB).forEach { argb ->
            val accent = Color(argb)
            val ink = NavigationHudMetrics.onAccentColor(accent)
            // The glyph is a bold graphic, so WCAG's 3:1 for non-text applies across the tile,
            // which runs from the accent to the accent darkened by 18%.
            listOf(accent, lerp(accent, Color.Black, 0.18f)).forEach { stop ->
                val ratio = contrast(ink, stop)
                assertTrue("glyph contrast on ${stop.value} was $ratio", ratio >= 3f)
            }
            // The exit number is small text on its chip, so it needs 4.5:1.
            val chipRatio = contrast(ink, NavigationHudMetrics.maneuverExitChipColor(accent))
            assertTrue("exit chip contrast on $argb was $chipRatio", chipRatio >= 4.5f)
        }
    }

    @Test
    fun `isDarkSurface splits on mid luminance`() {
        assertTrue(NavigationHudMetrics.isDarkSurface(Color(0xFF12_1212)))
        assertFalse(NavigationHudMetrics.isDarkSurface(Color.White))
    }
}

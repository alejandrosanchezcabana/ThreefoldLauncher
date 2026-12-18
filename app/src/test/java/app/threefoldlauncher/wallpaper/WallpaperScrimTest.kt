package app.threefoldlauncher.wallpaper

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import app.threefoldlauncher.ui.theme.Brand
import org.junit.Assert.assertTrue
import org.junit.Test

/** #184: with cross-window blur off, the News scrim alone keeps headlines readable. */
class WallpaperScrimTest {
    /** [color] under the no-blur scrim: black behind light text, white behind dark text. */
    private fun scrimmed(color: Color, light: Boolean) =
        (if (light) Color.White else Color.Black).copy(alpha = SCRIM_WITHOUT_BLUR).compositeOver(color)

    @Test
    fun `headlines are readable over any picture`() {
        // The worst pixel for each ink: white under light text, black under dark text.
        val onDark = contrast(Brand.Paper, scrimmed(Color.White, light = false))
        val onLight = contrast(Brand.Navy, scrimmed(Color.Black, light = true))
        assertTrue("light text: $onDark", onDark >= 4.5)
        assertTrue("dark text: $onLight", onLight >= 4.5)
    }

    @Test
    fun `line art barely shows`() {
        // Dial's major ticks, the strongest line art that reaches the headlines, at full strength.
        for (light in listOf(false, true)) {
            val palette = DesignWallpaper.Dial.let { if (light) it.light else it.dark }
            val ground = Color(palette.ground)
            val tick = Color(palette.ink).copy(alpha = .7f).compositeOver(ground)
            val ratio = contrast(scrimmed(tick, light), scrimmed(ground, light))
            assertTrue("light=$light: $ratio", ratio < 1.5)
        }
    }

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + .05) / (lo + .05)
    }
}

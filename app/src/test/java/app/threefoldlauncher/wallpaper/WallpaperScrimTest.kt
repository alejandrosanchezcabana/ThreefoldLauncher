package app.threefoldlauncher.wallpaper

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import app.threefoldlauncher.news.META_ALPHA
import app.threefoldlauncher.ui.theme.Brand
import org.junit.Assert.assertTrue
import org.junit.Test

/** #184: with cross-window blur off, the News scrim alone keeps headlines and their sources readable. */
class WallpaperScrimTest {
    /** [color] under the no-blur scrim: black behind light text, white behind dark text. */
    private fun scrimmed(color: Color, light: Boolean) =
        (if (light) Color.White else Color.Black).copy(alpha = SCRIM_WITHOUT_BLUR).compositeOver(color)

    @Test
    fun `headlines and their sources are readable over any picture`() {
        // The worst pixel for each ink: white under light text, black under dark text.
        for (light in listOf(false, true)) {
            val ink = if (light) Brand.Navy else Brand.Paper
            val behind = scrimmed(if (light) Color.Black else Color.White, light)
            for (alpha in listOf(1f, META_ALPHA)) {
                val ratio = contrast(ink.copy(alpha = alpha).compositeOver(behind), behind)
                assertTrue("light=$light, ink at $alpha: $ratio", ratio >= 4.5)
            }
        }
    }

    @Test
    fun `line art barely shows`() {
        // The strongest lines headlines cross: Scope's trace, in full ink, and Dial's major ticks, at 70%.
        for ((design, alpha) in listOf(DesignWallpaper.Scope to 1f, DesignWallpaper.Dial to .7f)) {
            for (light in listOf(false, true)) {
                val palette = if (light) design.light else design.dark
                val ground = Color(palette.ground)
                val line = Color(palette.ink).copy(alpha = alpha).compositeOver(ground)
                val ratio = contrast(scrimmed(line, light), scrimmed(ground, light))
                assertTrue("$design, light=$light: $ratio", ratio < 1.5)
            }
        }
    }

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + .05) / (lo + .05)
    }
}

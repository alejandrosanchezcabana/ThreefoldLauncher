package app.threefoldlauncher.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusBarFadeTest {

    private val white = 0xFFFFFFFF.toInt()
    private val peach = YobiDay.Tuesday.light.ground

    private fun fade(primary: Int?, topLuminance: Double? = null) = StatusBarFade.of("samsung", darkIcons = true, primary, topLuminance)

    private fun atIcons(ground: Int, fade: StatusBarFade) =
        StatusBarFade.mix(ground, fade.color, fade.alpha * StatusBarFade.strength(StatusBarFade.ICONS))

    @Test
    fun onlyWhereDarkIconsCanBeIgnored() {
        assertNotNull(StatusBarFade.of("samsung", darkIcons = true, peach, null))
        assertNotNull(StatusBarFade.of("Samsung", darkIcons = true, peach, null))
        assertNull(StatusBarFade.of("Google", darkIcons = true, peach, null))
        assertNull(StatusBarFade.of("samsung", darkIcons = false, peach, null))
    }

    @Test
    fun bothIconColoursReadOnEveryLightDesign() {
        val grounds = DesignWallpaper.entries.map { it.light.ground } + YobiDay.entries.map { it.light.ground } + white
        for (ground in grounds) {
            val behind = atIcons(ground, fade(ground)!!)
            val name = "#%06X".format(ground and 0xFFFFFF)
            val whiteIcons = StatusBarFade.whiteContrast(behind)
            assertTrue("$name: white icons at $whiteIcons", whiteIcons >= StatusBarFade.WHITE_CONTRAST)
            assertTrue("$name: no stronger than it needs to be, $whiteIcons", whiteIcons < 2.35)
            // One UI's dark icons are a dark grey, not black.
            val darkIcons = WallpaperBands.contrast(WallpaperBands.luminance(behind), WallpaperBands.luminance(0xFF444444.toInt()))
            assertTrue("$name: dark icons at $darkIcons", darkIcons >= 4)
        }
    }

    @Test
    fun keepsTheWallpapersHue() {
        fun rgb(argb: Int) = listOf(16, 8, 0).map { argb shr it and 0xFF }
        val (r, g, b) = rgb(fade(peach)!!.color)
        assertTrue("warm on peach", r > g && g > b)
        val (r2, g2, b2) = rgb(fade(YobiDay.Wednesday.light.ground)!!.color)
        assertTrue("blue on Wednesday", b2 > g2 && g2 > r2)
        assertEquals("grey on white", 1, rgb(fade(white)!!.color).distinct().size)
        assertEquals("grey with no colours reported", 1, rgb(fade(null)!!.color).distinct().size)
    }

    @Test
    fun followsTheMeasuredPictureBehindTheBar() {
        val bright = fade(peach, topLuminance = 1.0)!!
        val dimmer = fade(peach, topLuminance = .6)!!
        assertTrue("weaker on a dimmer top", dimmer.alpha < bright.alpha)
        assertNull("none where white already reads", fade(peach, topLuminance = .3))
    }

    @Test
    fun assumesALightPictureWhenTheMainColourIsDark() {
        val dark = 0xFF203040.toInt()
        assertTrue(StatusBarFade.whiteContrast(atIcons(white, fade(dark)!!)) >= StatusBarFade.WHITE_CONTRAST)
    }

    @Test
    fun fadesOutBelowTheBar() {
        assertEquals(1f, StatusBarFade.strength(0f), 0f)
        assertEquals(0f, StatusBarFade.strength(StatusBarFade.END), 0f)
        val steps = (0..20).map { StatusBarFade.strength(it / 20f * StatusBarFade.END) }
        assertEquals("only ever weaker", steps.sortedDescending(), steps)
    }
}

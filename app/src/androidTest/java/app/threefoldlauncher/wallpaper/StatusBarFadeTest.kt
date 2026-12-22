package app.threefoldlauncher.wallpaper

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #270: the fade behind the status bar, over a white wallpaper. */
@RunWith(AndroidJUnit4::class)
class StatusBarFadeTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** The colour down the middle of the screen, at a number of status bar heights from the top. */
    private fun colours(fade: StatusBarFade?, lightWallpaper: Boolean = true, news: Float = 0f): (Float) -> Color {
        var bar = 0
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent {
            bar = WindowInsets.statusBars.getTop(LocalDensity.current)
            ThreefoldTheme(lightWallpaper = lightWallpaper, statusBarFade = fade) {
                Box(Modifier.fillMaxSize().background(Color.White).testTag("screen")) { StatusBarFadeLayer(newsAmount = { news }) }
            }
        }
        compose.waitUntil("the status bar has a height", 5_000) { bar > 0 }
        compose.waitForIdle()
        val pixels = compose.onNodeWithTag("screen").captureToImage().toPixelMap()
        return { at -> pixels[pixels.width / 2, (at * bar).toInt()] }
    }

    @Test
    fun darkensBehindTheIconsAndEndsBelowTheBar() {
        val fade = StatusBarFade.of("samsung", darkIcons = true, primary = StatusBarFade.WHITE)!!
        val colour = colours(fade)
        val contrast = 1.05 / (colour(StatusBarFade.ICONS).luminance() + .05)
        assertEquals("white icons' contrast", StatusBarFade.WHITE_CONTRAST, contrast, .1)
        assertTrue("weaker further down", colour(1f).luminance() > colour(StatusBarFade.ICONS).luminance())
        assertEquals("nothing below it", Color.White, colour(StatusBarFade.END + .1f))
    }

    /** Its scrim is black under light text and white under dark text, so only the first replaces the fade. */
    @Test
    fun leavesOnNewsUnderLightText() {
        assertEquals(Color.White, colours(StatusBarFade.of("samsung", true, StatusBarFade.WHITE), lightWallpaper = false, news = 1f)(0f))
    }

    @Test
    fun staysOnNewsUnderDarkText() {
        assertTrue(colours(StatusBarFade.of("samsung", true, StatusBarFade.WHITE), news = 1f)(0f).luminance() < .5f)
    }

    @Test
    fun drawsNothingWithoutAFade() {
        assertEquals(Color.White, colours(null)(0f))
    }

    /** News's no-blur scrim changes the fade halfway through a swipe, so it mustn't jump. */
    @Test
    fun easesToANewStrength() {
        val full = StatusBarFade.of("samsung", true, StatusBarFade.WHITE)!!
        var fade by mutableStateOf<StatusBarFade?>(null)
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent {
            ThreefoldTheme(lightWallpaper = true, statusBarFade = fade) {
                Box(Modifier.fillMaxSize().background(Color.White).testTag("screen")) { StatusBarFadeLayer(newsAmount = { 0f }) }
            }
        }
        compose.waitForIdle()
        fun top() = compose.onNodeWithTag("screen").captureToImage().toPixelMap().let { it[it.width / 2, 0].luminance() }
        compose.mainClock.autoAdvance = false
        for (target in listOf(full, null)) {
            val before = top()
            compose.runOnUiThread { fade = target }
            repeat(4) { compose.mainClock.advanceTimeByFrame() }
            val midway = top()
            compose.mainClock.advanceTimeBy(2_000)
            val after = top()
            assertTrue("$before, $midway, $after", midway in minOf(before, after) + .01f..maxOf(before, after) - .01f)
        }
        assertEquals("gone at the end", 1f, top(), 0f)
    }
}

package app.threefoldlauncher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #185: the launcher's switch, in place of Material's red pill. */
@RunWith(AndroidJUnit4::class)
class IndustrialSwitchTest {
    @get:Rule
    val compose = createComposeRule()

    /** Whether the node tagged [tag] draws any clearly red pixel (the brand red, antialiased or not). */
    private fun drawsRed(tag: String): Boolean {
        val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
        for (x in 0 until pixels.width) {
            for (y in 0 until pixels.height) {
                val c = pixels[x, y]
                if (c.red > .6f && c.green < .35f && c.blue < .35f) return true
            }
        }
        return false
    }

    @Test
    fun onlyAnOnSwitchShowsRedAndOnlyItsDot() {
        var light by mutableStateOf(false)
        compose.setContent {
            ThreefoldTheme(lightWallpaper = light) {
                Column {
                    IndustrialSwitch(checked = true, onCheckedChange = null, Modifier.testTag("on"))
                    IndustrialSwitch(checked = false, onCheckedChange = null, Modifier.testTag("off"))
                }
            }
        }
        for (scheme in listOf(false, true)) {
            light = scheme
            compose.waitForIdle()
            assertTrue("on, light=$light", drawsRed("on"))
            assertFalse("off, light=$light", drawsRed("off"))
            // One small mark, not a filled red track: well under a tenth of the switch is red.
            val pixels = compose.onNodeWithTag("on").captureToImage().toPixelMap()
            var red = 0
            for (x in 0 until pixels.width) for (y in 0 until pixels.height) {
                val c = pixels[x, y]
                if (c.red > .6f && c.green < .35f && c.blue < .35f) red++
            }
            assertTrue("red share, light=$light", red < pixels.width * pixels.height / 10)
        }
    }

    @Test
    fun aSwitchOfItsOwnIsA48dpToggle() {
        var on by mutableStateOf(false)
        compose.setContent {
            ThreefoldTheme { IndustrialSwitch(checked = on, onCheckedChange = { on = it }, Modifier.testTag("switch")) }
        }
        compose.onNodeWithTag("switch")
            .assertWidthIsAtLeast(MIN_TARGET)
            .assertHeightIsAtLeast(MIN_TARGET)
            .assertIsOff()
            .performClick()
            .assertIsOn()
            .performClick()
            .assertIsOff()
    }
}

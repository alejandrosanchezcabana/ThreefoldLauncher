package app.threefoldlauncher.widgets

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.style.LookStyle
import app.threefoldlauncher.style.LookTheme
import app.threefoldlauncher.ui.TestTags
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #199: a stack's red dot moves with the swipe between its widgets, rather than jumping at the end. */
@RunWith(AndroidJUnit4::class)
class StackDotsTest {
    @get:Rule
    val compose = createComposeRule()

    private var position by mutableFloatStateOf(0f)
    private var direction by mutableStateOf(LayoutDirection.Ltr)

    /** The middle of the red pixels, from the middle of the dots. */
    private fun redOffset(): Float {
        compose.waitForIdle()
        val pixels = compose.onNodeWithTag(TestTags.STACK_DOTS).captureToImage().toPixelMap()
        val red = (0 until pixels.width).filter { x ->
            (0 until pixels.height).any { y -> pixels[x, y].let { it.red > .6f && it.green < .35f && it.blue < .35f } }
        }
        return (red.first() + red.last() + 1) / 2f - pixels.width / 2f
    }

    @Test
    fun theRedDotFollowsTheSwipe() {
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                ThreefoldTheme { LookTheme(LookStyle.Industrial.look) { Dots(count = 3, position = { position }) } }
            }
        }
        val step = with(compose.density) { 11.dp.toPx() }
        for ((at, steps) in listOf(0f to -1f, .5f to -.5f, 1f to 0f, 2f to 1f)) {
            position = at
            assertEquals("at $at", steps * step, redOffset(), 1.5f)
        }
        // Mirrored, like the pages.
        direction = LayoutDirection.Rtl
        assertEquals("right to left", -step, redOffset(), 1.5f)
    }
}

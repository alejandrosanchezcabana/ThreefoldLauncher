package app.threefoldlauncher.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.about.Link
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #198: small actions get a 48dp touch target. */
@RunWith(AndroidJUnit4::class)
class TouchTargetTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theMoreHandleIsA48dpButtonNamedForTalkBack() {
        var clicks = 0
        compose.setContent { ThreefoldTheme { MoreButton(onClick = { clicks++ }) } }
        compose.onNodeWithContentDescription("More options")
            .assertWidthIsAtLeast(MIN_TARGET)
            .assertHeightIsAtLeast(MIN_TARGET)
            .performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun aLinkRowIsAtLeast48dpTallAtTheSmallestFontSize() {
        compose.setContent {
            // At 0.85 a link's text and padding alone come to about 44dp. Set on the row itself:
            // a bottom sheet opens its own window, with the device's density.
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 0.85f)) {
                ThreefoldTheme { Link("Privacy policy", onClick = {}) }
            }
        }
        compose.onNodeWithText("›", substring = true).assertHeightIsAtLeast(MIN_TARGET)
    }
}

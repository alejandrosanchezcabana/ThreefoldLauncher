package app.threefoldlauncher.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.about.AboutSheet
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun aboutsLinksAreAtLeast48dpTall() {
        compose.setContent {
            ThreefoldTheme {
                AboutSheet(
                    newsLoadedAt = null,
                    weatherLoadedAt = null,
                    isDefaultHome = true,
                    onSetDefaultHome = {},
                    onHomeSettings = {},
                    onDismiss = {},
                )
            }
        }
        // The › rows: Export, Import, the credits and the links.
        val links = compose.onAllNodesWithText("›", substring = true).fetchSemanticsNodes()
        assertTrue("About shows › rows", links.size >= 4)
        for (i in links.indices) {
            compose.onAllNodesWithText("›", substring = true)[i].assertHeightIsAtLeast(MIN_TARGET)
        }
    }
}

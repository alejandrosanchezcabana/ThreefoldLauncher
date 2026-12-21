package app.threefoldlauncher.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.threefoldlauncher.R
import app.threefoldlauncher.news.FeedCategory
import app.threefoldlauncher.news.FeedRow
import app.threefoldlauncher.news.FeedSettings
import app.threefoldlauncher.scenes.AddPlaceDialog
import app.threefoldlauncher.style.LookStyle
import app.threefoldlauncher.style.LookTheme
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Regression test for #220: inline error messages were red, which is kept for live, selected and actionable things. */
@RunWith(AndroidJUnit4::class)
class ErrorInkTest {
    @get:Rule
    val compose = createComposeRule()

    private var light by mutableStateOf(false)
    private lateinit var scheme: ColorScheme

    private fun string(id: Int, vararg args: Any): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)

    private fun setContent(content: @Composable () -> Unit) = compose.setContent {
        ThreefoldTheme(lightWallpaper = light) {
            scheme = MaterialTheme.colorScheme
            LookTheme(LookStyle.Industrial.look, content = content)
        }
    }

    /** The colour [text] is laid out in. Unmerged, since a feed's row merges its title and address. */
    private fun colorOf(text: String): Color {
        val node = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single().layoutInput.style.color
    }

    private fun inBothSchemes(check: () -> Unit) {
        for (value in listOf(false, true)) {
            light = value
            compose.waitForIdle()
            check()
        }
    }

    private fun addPlace(locationOn: Boolean) {
        setContent { AddPlaceDialog(currentFix = { null }, locationOn = { locationOn }, onDismiss = {}, onAdd = {}) }
        compose.onNode(hasSetTextAction()).performTextInput("Gym")
        compose.onNode(hasText(string(R.string.scenes_save), ignoreCase = true)).performClick()
    }

    @Test
    fun locationOffIsInk() {
        addPlace(locationOn = false)
        inBothSchemes {
            assertEquals("light=$light", scheme.onSurfaceVariant, colorOf(string(R.string.scenes_location_off)))
        }
    }

    @Test
    fun noLocationFixIsInk() {
        addPlace(locationOn = true)
        inBothSchemes {
            assertEquals("light=$light", scheme.onSurfaceVariant, colorOf(string(R.string.scenes_no_fix)))
        }
    }

    @Test
    fun failedFeedIsInk() {
        val failed = "https://failed.example/feed"
        val working = "https://working.example/feed"
        setContent {
            FeedSettings(
                feeds = listOf(
                    FeedRow(failed, "Failed", failed = true, enabled = true, category = FeedCategory.Other),
                    FeedRow(working, "Working", failed = false, enabled = true, category = FeedCategory.Other),
                ),
                onAdd = { true },
                onRemove = {},
                onMove = { _, _ -> },
                onEnabled = { _, _ -> },
                onDismiss = {},
            )
        }
        inBothSchemes {
            assertEquals("failed, light=$light", scheme.onSurface, colorOf(string(R.string.news_feed_failed, failed)))
            assertEquals("working, light=$light", scheme.onSurface.copy(alpha = 0.6f), colorOf(working))
        }
    }
}

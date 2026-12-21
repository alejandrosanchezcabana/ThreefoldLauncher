package app.threefoldlauncher.widgets

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.threefoldlauncher.apps.IconCache
import app.threefoldlauncher.style.LookStyle
import app.threefoldlauncher.style.LookTheme
import app.threefoldlauncher.ui.TestTags
import app.threefoldlauncher.ui.theme.Brand
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #196: the picker lists apps, folded, and an open one shows its widgets with their sizes under a header that stays. */
@RunWith(AndroidJUnit4::class)
class WidgetPickerTest {
    @get:Rule
    val compose = createComposeRule()

    private val picked = mutableListOf<AppWidgetProviderInfo>()

    private val header = hasText("Widget sampler", ignoreCase = true)
    private val folded = header and SemanticsMatcher.keyIsDefined(SemanticsActions.Expand)
    private val unfolded = header and SemanticsMatcher.keyIsDefined(SemanticsActions.Collapse)
    private val list = hasScrollToIndexAction()

    /** The sample widget called [name], with its size as the picker writes it. */
    private fun widget(name: String, size: String) = hasText("Sampler $name  $size", ignoreCase = true) and hasClickAction()

    @Before
    fun open() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // The test APK's own widgets first, then whatever the emulator has, so there's something to scroll under them.
        val options = WidgetRepository(context).options().sortedBy { it.app.label != "Widget sampler" }
        val icons = IconCache(context) { 96 }
        compose.setContent {
            ThreefoldTheme {
                LookTheme(LookStyle.Industrial.look) {
                    WidgetPicker(loadOptions = { options }, icons = icons, onPick = { picked += it }, onDismiss = {})
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun anAppUnfoldsToItsWidgetsWithTheirSizes() {
        compose.onNode(list).performScrollToNode(folded)
        compose.onNode(widget("one", "3×2")).assertDoesNotExist()

        compose.onNode(folded).performClick()
        compose.onNode(unfolded).assertIsDisplayed()
        compose.onNode(list).performScrollToNode(widget("one", "3×2"))
        // This one doesn't say how many cells it takes.
        compose.onNode(list).performScrollToNode(widget("two", "4×1"))
        compose.onNode(widget("two", "4×1")).performClick()
        assertEquals(listOf(SampleWidgets.Two::class.java.name), picked.map { it.provider.className })
    }

    @Test
    fun theHeaderStaysOverItsWidgetsAndFoldsThemFromThere() {
        compose.onNode(list).performScrollToNode(folded)
        compose.onNode(folded).performClick()
        // By name, so the first in the group is five and the last two.
        compose.onNode(list).performScrollToNode(widget("two", "4×1"))

        val top = compose.onNode(list).fetchSemanticsNode().boundsInRoot.top
        assertEquals("top of the header", top, compose.onNode(unfolded).fetchSemanticsNode().boundsInRoot.top, 1f)
        // Along its top edge, clear of the text, where a preview passing under it would show through.
        val image = compose.onNode(unfolded).captureToImage().toPixelMap()
        for (x in 0 until image.width) assertEquals("pixel $x", Brand.Navy, image[x, 2])

        compose.onNode(unfolded).performClick()
        compose.onNode(folded).assertIsDisplayed()
        compose.onNode(widget("two", "4×1")).assertDoesNotExist()
    }

    @Test
    fun foldingFromAPartlyScrolledHeaderKeepsItWhole() {
        compose.onNode(folded).performClick()
        val whole = compose.onNode(unfolded).fetchSemanticsNode().boundsInRoot
        // Less than the header's height, so its own place in the list is still partly in view.
        val nudge = whole.height * .8f
        compose.onNode(list).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, nudge) }
        compose.waitForIdle()

        compose.onNode(unfolded).performClick()
        assertEquals(whole, compose.onNode(folded).fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun searchShowsMatchesUnfolded() {
        compose.onNode(hasTestTag(TestTags.SEARCH_FIELD) and hasSetTextAction()).performTextInput("sampler three")
        compose.onNode(widget("three", "4×1")).assertIsDisplayed()
        compose.onNode(widget("one", "3×2")).assertDoesNotExist()
        // Nothing to fold while searching.
        compose.onNode(folded).assertDoesNotExist()
        compose.onNode(unfolded).assertDoesNotExist()
        compose.onNode(header).assertIsDisplayed()
    }

    @Test
    fun aTapOnTheHeaderDoesNotReachTheWidgetUnderItWhileSearching() {
        compose.onNode(hasTestTag(TestTags.SEARCH_FIELD) and hasSetTextAction()).performTextInput("sampler")
        compose.waitForIdle()
        // Far enough that the first widget's preview is under the header.
        val nudge = compose.onNode(header).fetchSemanticsNode().size.height * 1.5f
        compose.onNode(list).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, nudge) }
        compose.waitForIdle()

        compose.onNode(header).performTouchInput { click() }
        compose.waitForIdle()
        assertEquals(emptyList<AppWidgetProviderInfo>(), picked)
    }
}

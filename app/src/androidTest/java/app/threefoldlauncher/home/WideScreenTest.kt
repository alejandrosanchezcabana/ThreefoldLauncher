package app.threefoldlauncher.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.MainActivity
import app.threefoldlauncher.R
import app.threefoldlauncher.ScreenSizeRule
import app.threefoldlauncher.apps.AppIndex
import app.threefoldlauncher.ui.TestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** The home screen on an unfolded foldable (841×701dp), and turned upright (#192). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class WideScreenTest {

    private val screen = ScreenSizeRule(LONG, SHORT, dpi = 320)
    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(screen).around(WallpaperOfferTakenRule()).around(compose)

    private val pane = hasTestTag(TestTags.HOME_START_PANE)
    private val rail = hasTestTag(TestTags.ALPHABET_RAIL)
    private val search = hasTestTag(TestTags.SEARCH_FIELD)
    private val addWidget get() = text(R.string.widget_add_tile)
    private val checklist get() = text(R.string.first_run_favorite)

    private fun text(id: Int) = hasText(compose.activity.getString(id), ignoreCase = true)

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, TIMEOUT_MS)

    /** The one match on the screen: the Widgets page, waiting off to the side with empty bounds, has an add tile too. */
    private fun bounds(matcher: SemanticsMatcher): Rect =
        compose.onAllNodes(matcher).fetchSemanticsNodes().map { it.boundsInRoot }.single { !it.isEmpty }

    private val root: Rect get() = compose.onRoot().fetchSemanticsNode().boundsInRoot

    private fun px(dp: Int) = with(compose.density) { dp.dp.toPx() }

    @Test
    fun anOpenFoldableShowsTwoPanesAndKeepsTheClockWhileTheListIsOpen() {
        waitFor(pane)
        waitFor(checklist)
        val middle = root.width / 2
        val start = bounds(pane)
        assertEquals("the start pane ends in the middle", middle, start.right, 2f)
        assertTrue("widgets are in the start pane", bounds(addWidget).right <= middle)
        assertTrue("the first-run checklist is in the end pane", bounds(checklist).left >= middle)
        assertTrue("search is in the end pane", bounds(search).left >= middle)
        assertTrue("the rail is in the end pane", bounds(rail).left >= middle)

        val widgets = bounds(addWidget)
        compose.onNode(rail).performTouchInput {
            val slot = height.toFloat() / AppIndex.RAIL.size
            click(Offset(centerX, slot * (AppIndex.RAIL.indexOf('S') + 0.5f)))
        }
        val settings = hasText("Settings", ignoreCase = true) and hasClickAction()
        waitFor(settings)
        assertTrue("the list is in the end pane", bounds(settings).left >= middle)
        assertEquals("the start pane doesn't move", widgets, bounds(addWidget))
    }

    @Test
    fun turnedUprightTheColumnIsCentredWithItsRail() {
        waitFor(pane)
        waitFor(checklist)
        screen.set(SHORT, LONG)
        compose.waitUntil("the launcher is upright with one column", TIMEOUT_MS) {
            try {
                root.height > root.width && compose.onAllNodes(pane).fetchSemanticsNodes().isEmpty() &&
                    compose.onAllNodes(checklist).fetchSemanticsNodes().isNotEmpty()
            } catch (e: IllegalStateException) {
                // The activity is being recreated: no hierarchy for a moment.
                false
            }
        }
        val margin = (root.width - px(560)) / 2
        assertEquals("the rail is at the column's edge", root.width - margin, bounds(rail).right, 2f)
        // The field sits 16dp inside the column, and no wider.
        assertTrue("search starts in the column", bounds(search).left >= margin - 2f)
        assertTrue("search ends in the column", bounds(search).right <= root.width - margin + 2f)
        assertEquals("the column is centred", bounds(addWidget).center.x, root.center.x, 2f)
    }

    private companion object {
        const val LONG = 1682
        const val SHORT = 1402
        const val TIMEOUT_MS = 10_000L
    }
}

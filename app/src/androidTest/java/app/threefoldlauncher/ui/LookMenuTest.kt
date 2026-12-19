package app.threefoldlauncher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #188: menus group their entries, keep the destructive one last and apart, and open at the row they belong to. */
@RunWith(AndroidJUnit4::class)
class LookMenuTest {
    @get:Rule
    val compose = createComposeRule()

    private var open by mutableStateOf(true)
    private var picked: String? = null

    private fun entry(label: String) = MenuEntry(label) { picked = label }

    private fun show() = compose.setContent {
        ThreefoldTheme(lightWallpaper = false) {
            Box(Modifier.fillMaxSize().padding(top = 100.dp)) {
                Box(Modifier.fillMaxWidth().height(48.dp).testTag(ROW)) {
                    LookMenu(open, onDismissRequest = { open = false }, offset = ROW_MENU_OFFSET) {
                        MenuContent(listOf(listOf(entry("Up"), entry("Down")), emptyList(), listOf(entry("Info"))), entry("Remove"))
                    }
                }
            }
        }
    }

    /** Bounds on the screen: a menu is a window of its own, so bounds in its root don't compare with the row's. */
    private val SemanticsNode.onScreen get() = Rect(positionOnScreen, Size(size.width.toFloat(), size.height.toFloat()))

    private fun text(label: String) = compose.onNodeWithText(label, ignoreCase = true)

    @Test
    fun aHairlineSeparatesEachGroupAndTheDestructiveEntryIsLast() {
        show()
        val dividers = compose.onAllNodesWithTag(TestTags.MENU_DIVIDER, useUnmergedTree = true)
        dividers.assertCountEquals(2)
        val (first, last) = dividers.fetchSemanticsNodes().map { it.onScreen.center.y }.sorted()
        fun y(label: String) = text(label).fetchSemanticsNode().onScreen.center.y
        val order = listOf(y("Up"), y("Down"), first, y("Info"), last, y("Remove"))
        assertEquals(order.sorted(), order)
    }

    @Test
    fun itOpensUnderItsRowInLineWithTheRowsContent() {
        show()
        val row = compose.onNodeWithTag(ROW).fetchSemanticsNode().onScreen
        val menu = compose.onNodeWithTag(TestTags.MENU).fetchSemanticsNode().onScreen
        val inset = with(compose.density) { 24.dp.toPx() }
        assertEquals(row.left + inset, menu.left, 2f)
        // The menu's content starts a few dp inside its edge, never over the row.
        assertTrue("menu at ${menu.top}, row ends at ${row.bottom}", menu.top - row.bottom in -1f..inset)
    }

    @Test
    fun pickingAnEntryRunsItAndClosesTheMenu() {
        show()
        text("Info").performClick()
        compose.waitForIdle()
        assertEquals("Info", picked)
        compose.onAllNodesWithTag(TestTags.MENU).assertCountEquals(0)
    }

    private companion object {
        const val ROW = "row"
    }
}

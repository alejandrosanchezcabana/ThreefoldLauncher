package app.threefoldlauncher.ui

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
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
import androidx.compose.ui.platform.LocalView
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
    private var dismissals = 0
    private val gesture = BackGesture(compose)
    private lateinit var popup: View

    private fun entry(label: String) = MenuEntry(label, icon = {
        if (label == "Up") {
            gesture.Attach()
            popup = LocalView.current.rootView
        }
    }) { picked = label }

    private fun show() = compose.setContent {
        ThreefoldTheme(lightWallpaper = false) {
            Box(Modifier.fillMaxSize().padding(top = 100.dp)) {
                Box(Modifier.fillMaxWidth().height(48.dp).testTag(ROW)) {
                    LookMenu(open, onDismissRequest = { dismissals++; open = false }, offset = ROW_MENU_OFFSET) {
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

    private val menuWidth get() = compose.onNodeWithTag(TestTags.MENU).fetchSemanticsNode().boundsInRoot.width

    /** #199: the menu shrinks under the back gesture, comes back when it's called off, and closes once on release. */
    @Test
    fun itFollowsTheBackGesture() {
        show()
        val full = menuWidth
        gesture.dragTo(.5f)
        assertTrue("$menuWidth wide mid-gesture, $full before", menuWidth < full * .97f)
        gesture.cancel()
        assertEquals(full, menuWidth, 1f)
        assertEquals(0, dismissals)

        gesture.dragTo(.5f)
        gesture.release()
        assertEquals(1, dismissals)
        compose.onAllNodesWithTag(TestTags.MENU).assertCountEquals(0)

        // Opened again, it's back to full size.
        open = true
        compose.waitForIdle()
        assertEquals(full, menuWidth, 1f)
    }

    /** Touches the menu's window just outside the menu, where a finger lands when it starts the back gesture. */
    private fun touchOutside(vararg actions: Int) {
        compose.runOnIdle {
            val time = SystemClock.uptimeMillis()
            for (action in actions) {
                val event = MotionEvent.obtain(time, time, action, -10f, -10f, 0)
                popup.dispatchTouchEvent(event)
                event.recycle()
            }
        }
        compose.waitForIdle()
    }

    /**
     * #199: the back gesture starts with a finger landing outside the menu, and the system takes the touch away
     * (a cancel) once it sees the swipe. That mustn't close the menu, or it can't follow the gesture. A tap outside still does.
     */
    @Test
    fun aTouchOutsideClosesItOnlyWhenTheFingerLifts() {
        show()
        touchOutside(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE)
        assertEquals(0, dismissals)
        touchOutside(MotionEvent.ACTION_CANCEL)
        assertEquals(0, dismissals)
        compose.onNodeWithTag(TestTags.MENU).assertExists()

        touchOutside(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)
        assertEquals(1, dismissals)
    }

    private companion object {
        const val ROW = "row"
    }
}

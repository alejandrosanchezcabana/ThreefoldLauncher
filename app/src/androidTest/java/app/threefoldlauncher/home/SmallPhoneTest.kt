package app.threefoldlauncher.home

import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.MainActivity
import app.threefoldlauncher.R
import app.threefoldlauncher.ScreenSizeRule
import app.threefoldlauncher.apps.AppKeys
import app.threefoldlauncher.scenes.SceneStore
import app.threefoldlauncher.scenes.Scenes
import app.threefoldlauncher.ui.TestTags
import app.threefoldlauncher.widgets.AddTarget
import app.threefoldlauncher.widgets.WidgetRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** #195: search on a small phone (360×640dp), where the lists don't fit and the keyboard leaves little room. */
@RunWith(AndroidJUnit4::class)
class SmallPhoneTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ScreenSizeRule(720, 1280, dpi = 320)).around(compose)

    private val search = hasTestTag(TestTags.SEARCH_FIELD)

    private fun row(label: String) = hasText(label, ignoreCase = true) and hasClickAction()

    private fun bounds(matcher: SemanticsMatcher): Rect = compose.onNode(matcher).fetchSemanticsNode().boundsInRoot

    private fun shown(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun keyboardShown(): Boolean = compose.runOnUiThread {
        ViewCompat.getRootWindowInsets(compose.activity.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) == true
    }

    private fun openKeyboard() {
        compose.waitUntil("search shows", TIMEOUT_MS) { shown(search) }
        compose.onNode(search).performClick()
        compose.waitUntil("the keyboard is up", TIMEOUT_MS) { keyboardShown() }
        compose.waitForIdle()
    }

    private fun closeKeyboard() {
        compose.runOnUiThread { compose.activity.currentFocus?.clearFocus() }
        compose.waitUntil("the keyboard is down", TIMEOUT_MS) { !keyboardShown() }
        compose.waitForIdle()
    }

    /** The row's own list can stay on the last query's best match, with the new one out of view below it. */
    @Test
    fun theRowEnterOpensIsInViewAfterTheQueryChanges() {
        openKeyboard()
        val marked = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, compose.activity.getString(R.string.search_enter))
        for ((query, shorter) in listOf("se" to "s", "ca" to "a", "me" to "m")) {
            compose.onNode(search).performTextReplacement(query)
            compose.waitForIdle()
            compose.onNode(search).performTextReplacement(shorter)
            compose.waitForIdle()
            compose.waitUntil("a row is marked for \"$shorter\"", TIMEOUT_MS) { shown(marked) }
            val row = compose.onNode(marked).fetchSemanticsNode()
            assertEquals("the whole marked row shows for \"$shorter\"", row.size.height.toFloat(), row.boundsInRoot.height, 1f)
        }
    }

    @Test
    fun aWidgetStackStaysOnItsWidgetWhileTheKeyboardIsUp() {
        // Ids no widget has: each shows as unavailable, which is enough to swipe through.
        val widgets = WidgetRepository(compose.activity)
        runBlocking {
            widgets.add(AddTarget.RowNewCell(null), 9001)
            widgets.add(AddTarget.RowCell(9001), 9002)
        }
        val stack = SemanticsMatcher("is a widget stack") {
            it.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange) != null
        } and !hasTestTag(TestTags.HOME_PAGER) and hasAnyDescendant(hasText(compose.activity.getString(R.string.widget_unavailable), ignoreCase = true))
        fun position() = compose.onNode(stack).fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange].value()
        compose.waitUntil("the stack shows", TIMEOUT_MS) { shown(stack) }
        compose.onNode(stack).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        val second = position()
        assertTrue("on the second widget", second > 0f)

        openKeyboard()
        compose.waitUntil("the widgets make way", TIMEOUT_MS) { !shown(stack) }
        closeKeyboard()
        compose.waitUntil("the stack is back", TIMEOUT_MS) { shown(stack) }
        assertEquals("still on the second widget", second, position(), 1f)
    }

    /** Every app but the launcher itself, so there are more than fit. */
    private fun makeEveryAppAFavorite(): List<LauncherActivityInfo> {
        val context = compose.activity
        val user = Process.myUserHandle()
        val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(user)
        val apps = context.getSystemService(LauncherApps::class.java).getActivityList(null, user)
            .filter { it.componentName.packageName != context.packageName }
            .distinctBy { it.label.toString().lowercase() }
        runBlocking {
            SceneStore(context).edit { config ->
                apps.fold(config) { acc, app -> Scenes.setAlways(acc, AppKeys.of(serial, app.componentName), true) }
            }
        }
        return apps
    }

    @Test
    fun theLastFavoriteStaysInViewAndTheListGoesBackToWhereItWas() {
        val apps = makeEveryAppAFavorite()
        val first = row(apps.first().label.toString())
        val last = row(apps.last().label.toString())
        // By where it is, not what it holds, since that changes as it scrolls: News, beside Main, has a list too.
        val list = hasScrollToIndexAction() and !hasTestTag(TestTags.HOME_PAGER) and SemanticsMatcher("is on screen") {
            it.positionInRoot.x >= 0f && it.positionInRoot.x < compose.activity.window.decorView.width
        }
        compose.waitUntil("the favorites show", TIMEOUT_MS) { shown(first) }
        compose.onNode(list).performScrollToNode(last)
        compose.waitForIdle()
        check(!shown(first)) { "Only ${apps.size} favorites, and they all fit: nothing to test" }
        val rest = bounds(last)

        openKeyboard()
        val lifted = bounds(last)
        assertEquals("the whole row shows", rest.height, lifted.height, 1f)
        assertTrue("it's above the search field", lifted.bottom <= bounds(search).top + 1f)

        closeKeyboard()
        assertEquals("back where it was", rest, bounds(last))
    }

    /** Its menu takes focus, which puts the keyboard down: going back to the old position would take the row, and the menu, away. */
    @Test
    fun aFavoriteReachedWithTheKeyboardUpKeepsItsMenu() {
        val apps = makeEveryAppAFavorite()
        val last = row(apps.last().label.toString())
        compose.waitUntil("the favorites show", TIMEOUT_MS) { shown(row(apps.first().label.toString())) }
        check(!shown(last)) { "Only ${apps.size} favorites, and they all fit: nothing to test" }

        openKeyboard()
        compose.waitUntil("the last favorite is in view", TIMEOUT_MS) { shown(last) }
        compose.onNode(last).performTouchInput { longClick() }
        compose.waitUntil("its menu opens", TIMEOUT_MS) { shown(hasTestTag(TestTags.MENU)) }
        closeKeyboard()
        assertTrue("the menu is still open", shown(hasTestTag(TestTags.MENU)))
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}

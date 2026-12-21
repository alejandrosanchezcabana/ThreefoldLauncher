package app.threefoldlauncher.home

import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.MainActivity
import app.threefoldlauncher.ScreenSizeRule
import app.threefoldlauncher.apps.AppKeys
import app.threefoldlauncher.scenes.SceneStore
import app.threefoldlauncher.scenes.Scenes
import app.threefoldlauncher.ui.TestTags
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** #195: more favorites than fit, on a small phone (360×640dp), as the keyboard comes and goes. */
@RunWith(AndroidJUnit4::class)
class FavoritesKeyboardTest {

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

    @Test
    fun theLastFavoriteStaysInViewAndTheListGoesBackToWhereItWas() {
        val context = compose.activity
        val user = Process.myUserHandle()
        val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(user)
        // Every app but the launcher itself, so there are more than fit.
        val apps = context.getSystemService(LauncherApps::class.java).getActivityList(null, user)
            .filter { it.componentName.packageName != context.packageName }
            .distinctBy { it.label.toString().lowercase() }
        runBlocking {
            SceneStore(context).edit { config ->
                apps.fold(config) { acc, app -> Scenes.setAlways(acc, AppKeys.of(serial, app.componentName), true) }
            }
        }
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

        compose.onNode(search).performClick()
        compose.waitUntil("the keyboard is up", TIMEOUT_MS) { keyboardShown() && bounds(search).top < rest.top }
        compose.waitForIdle()
        val lifted = bounds(last)
        assertEquals("the whole row shows", rest.height, lifted.height, 1f)
        assertTrue("it's above the search field", lifted.bottom <= bounds(search).top + 1f)

        compose.runOnUiThread { compose.activity.currentFocus?.clearFocus() }
        compose.waitUntil("the keyboard is down", TIMEOUT_MS) { !keyboardShown() }
        compose.waitForIdle()
        assertEquals("back where it was", rest, bounds(last))
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}

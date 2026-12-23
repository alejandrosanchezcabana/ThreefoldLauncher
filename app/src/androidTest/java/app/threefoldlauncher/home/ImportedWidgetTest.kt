package app.threefoldlauncher.home

import android.app.Activity
import android.app.Instrumentation
import android.appwidget.AppWidgetManager
import android.content.IntentFilter
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.UserManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.threefoldlauncher.MainActivity
import app.threefoldlauncher.R
import app.threefoldlauncher.apps.AppKeys
import app.threefoldlauncher.widgets.CellWidth
import app.threefoldlauncher.widgets.LauncherWidgetHost
import app.threefoldlauncher.widgets.SavedCell
import app.threefoldlauncher.widgets.SavedWidget
import app.threefoldlauncher.widgets.SavedWidgets
import app.threefoldlauncher.widgets.WidgetLayout
import app.threefoldlauncher.widgets.WidgetRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** #297: an imported widget Android has to ask about keeps its place, and a tap there finishes it. */
@RunWith(AndroidJUnit4::class)
class ImportedWidgetTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(WallpaperOfferTakenRule()).around(compose)

    private fun allowWidgets(allow: Boolean) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val command = "appwidget ${if (allow) "grantbind" else "revokebind"} --package ${instrumentation.targetContext.packageName} --user 0"
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
    }

    /** Clearing the app's data leaves its widget ids with Android. */
    @After
    fun forgetWidgets() {
        allowWidgets(false)
        LauncherWidgetHost.get(InstrumentationRegistry.getInstrumentation().targetContext).deleteHost()
    }

    @Test
    fun aTapSetsItUpInPlace() = tapSetsItUp(idLost = false)

    /** Its app was reinstalled, or the layout came from Android's own backup: Android doesn't know the id. */
    @Test
    fun aTapSetsItUpWhenAndroidForgotItsId() = tapSetsItUp(idLost = true)

    @Test
    fun aDoubleTapAsksAndroidOnce() {
        val (widgets, waiting, card) = importSample()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // Stands in for Android's dialog, and answers no.
        val dialog = instrumentation.addMonitor(
            IntentFilter(AppWidgetManager.ACTION_APPWIDGET_BIND),
            Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null),
            true,
        )
        try {
            tapTwice(card)
            compose.waitForIdle()
            assertEquals(1, dialog.hits)
            assertEquals("it can still be set up", waiting, runBlocking { widgets.layout.first() })
            tapTwice(card)
            compose.waitForIdle()
            assertEquals("asked again", 2, dialog.hits)
        } finally {
            instrumentation.removeMonitor(dialog)
        }
    }

    /** Both taps before anything the first one starts is in front. */
    private fun tapTwice(card: SemanticsMatcher) {
        val setUp = compose.onNode(card).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread { repeat(2) { setUp() } }
    }

    /** An imported sample widget, waiting on Main, with its card. */
    private fun importSample(): Triple<WidgetRepository, WidgetLayout, SemanticsMatcher> {
        val widgets = WidgetRepository(compose.activity)
        val serial = compose.activity.getSystemService(UserManager::class.java).getSerialNumberForUser(Process.myUserHandle())
        val sample = widgets.options().first { it.label == "Sampler one" }
        runBlocking {
            val provider = AppKeys.of(serial, sample.info.provider)
            widgets.restore(SavedWidgets(row = listOf(SavedCell(CellWidth.Half, listOf(SavedWidget(1, provider))))))
        }
        val waiting = runBlocking { widgets.layout.first() }
        assertEquals(setOf(waiting.row.single().single()), waiting.toSetUp.keys)
        val card = hasText(compose.activity.getString(R.string.widget_set_up_named, "Sampler one"), ignoreCase = true) and hasClickAction()
        compose.waitUntil("its card shows", TIMEOUT_MS) { compose.onAllNodes(card).fetchSemanticsNodes().isNotEmpty() }
        return Triple(widgets, waiting, card)
    }

    private fun tapSetsItUp(idLost: Boolean) {
        val (widgets, waiting, card) = importSample()
        val waitingId = waiting.row.single().single()
        if (idLost) widgets.host.deleteAppWidgetId(waitingId)

        // As if Android's dialog had been answered with "Always allow", so it doesn't open here.
        allowWidgets(true)
        if (idLost) {
            // Twice before the layout catches up: still one widget.
            tapTwice(card)
        } else {
            compose.onNode(card).performClick()
        }
        compose.waitUntil("the widget takes its place", TIMEOUT_MS) { compose.onAllNodes(card).fetchSemanticsNodes().isEmpty() }
        val done = runBlocking { widgets.layout.first() }
        assertEquals(emptyMap<Int, String>(), done.toSetUp)
        assertEquals("the same id", !idLost, done.row.single().single() == waitingId)
        assertEquals("Sampler one", widgets.label(done.row.single().single()))
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}

package app.threefoldlauncher.home

import android.Manifest
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Intent
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowInsets
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.findViewTreeCompositionContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.threefoldlauncher.MainActivity
import app.threefoldlauncher.R
import app.threefoldlauncher.apps.AppIndex
import app.threefoldlauncher.ui.MIN_TARGET
import app.threefoldlauncher.ui.TestTags
import app.threefoldlauncher.ui.performScrollToInColumn
import app.threefoldlauncher.wallpaper.DesignWallpaper
import app.threefoldlauncher.wallpaper.WallpaperBands
import app.threefoldlauncher.wallpaper.WallpaperStore
import app.threefoldlauncher.widgets.RowHeight
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/**
 * The home screen as a user drives it, on a fresh install (the orchestrator clears the app's data
 * before each test). Uses the Settings app, which every emulator image has. Text is matched
 * ignoring case, since the default Industrial look shows it in capitals.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class HomeScreenTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(WallpaperOfferTakenRule()).around(compose)

    private fun string(@StringRes id: Int): String = compose.activity.getString(id)

    /** A tappable row or menu item showing [text]; leaves out the search field showing the same text. */
    private fun item(text: String) = hasText(text, ignoreCase = true) and hasClickAction() and !hasSetTextAction()

    /**
     * How many nodes match, or null while the launcher isn't resumed. Compose only looks in resumed
     * activities: when the launcher pauses, it drops its hierarchy and every lookup throws "No compose
     * hierarchies found". The launcher pauses for a moment whenever an intent reaches it while it's
     * open (pause, onNewIntent, resume), and on a busy, freshly booted emulator a lookup can land in
     * that moment (#157).
     */
    private fun count(matcher: SemanticsMatcher): Int? =
        try {
            compose.onAllNodes(matcher).fetchSemanticsNodes().size
        } catch (e: IllegalStateException) {
            if (e.isNoHierarchies()) null else throw e
        }

    private fun waitFor(matcher: SemanticsMatcher) = waitForCount(matcher, "exists", TIMEOUT_MS) { it > 0 }

    /** Waits until no node matches; a moment with no hierarchy at all doesn't count as gone. */
    private fun waitGone(matcher: SemanticsMatcher, timeoutMillis: Long = TIMEOUT_MS) =
        waitForCount(matcher, "is gone", timeoutMillis) { it == 0 }

    /**
     * Waits until [done] holds for the number of nodes matching [matcher]. If it times out while the
     * launcher isn't resumed, the failure says so: then another app or dialog is in front, which
     * would otherwise read as the node simply not showing up.
     */
    private fun waitForCount(matcher: SemanticsMatcher, what: String, timeoutMillis: Long, done: (Int) -> Boolean) {
        var paused = false
        try {
            compose.waitUntil("${matcher.description} $what", timeoutMillis) {
                val found = count(matcher)
                paused = found == null
                found != null && done(found)
            }
        } catch (e: ComposeTimeoutException) {
            if (!paused) throw e
            throw AssertionError("${e.message}, and the launcher wasn't resumed at the end: something else is in front", e)
        }
    }

    private fun tap(matcher: SemanticsMatcher, first: Boolean = false) {
        waitFor(matcher)
        val node = if (first) compose.onAllNodes(matcher).onFirst() else compose.onNode(matcher)
        node.performClick()
    }

    private val search: SemanticsNodeInteraction get() = compose.onNode(hasTestTag(TestTags.SEARCH_FIELD))

    /** A line of the first-run checklist, whole and in sentence case: it's prose. */
    private fun step(step: FirstRunStep) = hasText(string(step.label))

    private fun step(step: FirstRunStep, @StringRes state: Int) =
        step(step) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, string(state))

    /** On the resting main page until every step is done, which only the checklist's own test does. */
    private val checklist get() = step(FirstRunStep.Favorite)

    /** Types [query] into the search field, which keeps focus and the keyboard, as a user's typing does. */
    private fun typeInSearch(query: String) {
        search.performTextClearance()
        search.performTextInput(query)
    }

    /**
     * Types [query] into the search field, then takes focus off it (see [leaveSearchField]), for a
     * test that goes on to press a result.
     */
    private fun searchFor(query: String) {
        typeInSearch(query)
        leaveSearchField()
    }

    /**
     * Takes focus off the search field, as the launcher itself does when a tag or a rail letter is
     * picked, and waits until the keyboard is down. Results sit just above the keyboard, and on a
     * busy, freshly booted emulator it can show up a second or more after typing: the results then
     * move up under a press already in progress, which cancels it, so a long-press opens no menu
     * (#157). Hiding the keyboard isn't enough, since one still on its way would come up later; with
     * no text field focused, nothing is left to show one.
     */
    private fun leaveSearchField() {
        compose.runOnUiThread { compose.activity.currentFocus?.clearFocus() }
        compose.waitUntil("the search field lets go of focus and the keyboard is down", TIMEOUT_MS) {
            count(hasTestTag(TestTags.SEARCH_FIELD) and isFocused()) == 0 && !keyboardShown()
        }
    }

    private fun keyboardShown(): Boolean {
        val view = compose.activity.window.decorView
        return compose.runOnUiThread { ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) == true }
    }

    private fun longPress(matcher: SemanticsMatcher) {
        waitFor(matcher)
        compose.onAllNodes(matcher).onFirst().performTouchInput { longClick() }
    }

    /** The clock header, which opens the style sheet. */
    private val changeStyle
        get() = SemanticsMatcher("long-click label is Change style") {
            it.config.getOrElseNullable(SemanticsActions.OnLongClick) { null }?.label == string(R.string.style_change)
        }

    private val rail = hasTestTag(TestTags.ALPHABET_RAIL)

    /** The search result, or the web row, that Enter opens. */
    private val opensWithEnter
        get() = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, string(R.string.search_enter))

    private fun touchRail(letter: Char) {
        compose.onNode(rail).performTouchInput {
            // Middle of the letter's slot; letters share the rail's height equally.
            val slot = height.toFloat() / AppIndex.RAIL.size
            click(Offset(centerX, slot * (AppIndex.RAIL.indexOf(letter) + 0.5f)))
        }
    }

    /** A real Back key: it goes to the focused window, so it also closes bottom sheets (their own dialogs). */
    private fun back() {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
    }

    /**
     * Presses Back until [inSheet], a node only the open sheet has, is gone. The first press may only
     * hide the keyboard, after typing into the sheet.
     */
    private fun closeSheet(inSheet: SemanticsMatcher) {
        repeat(SHEET_BACK_PRESSES) {
            back()
            if (runCatching { waitGone(inSheet, timeoutMillis = 2_000) }.isSuccess) return
        }
        waitGone(inSheet)
    }

    @Test
    fun freshInstallShowsTheChecklistASlimWidgetRowAndSearch() {
        waitFor(checklist)
        search.assertIsDisplayed()
        compose.onNode(rail).assertIsDisplayed()
        FirstRunStep.entries.forEach { waitFor(step(it, R.string.first_run_to_do)) }
        // #191: one line at the height of a touch target, not a box the size of the row it stands in for.
        // The Widgets page, composed next door, has an add tile too, so this takes the one on screen.
        val height = compose.onAllNodes(item(string(R.string.widget_add_tile))).filterToOne(isOnScreen())
            .fetchSemanticsNode().size.height
        // In whole pixels: bounds in dp can round to just under 48.
        val (target, shortRow) = with(compose.density) { MIN_TARGET.roundToPx() to RowHeight.Short.dp.dp.roundToPx() }
        assertTrue("the empty widget row is $height px tall", height in target until shortRow)
    }

    /** Whether the node's left edge is within the window, unlike those on the pages beside Main. */
    private fun isOnScreen() = SemanticsMatcher("is on screen") {
        it.positionInRoot.x >= 0f && it.positionInRoot.x < compose.activity.window.decorView.width
    }

    @Test
    fun checklistTicksOffEachStepThenGoesAway() {
        waitFor(checklist)
        touchRail('S')
        waitFor(item(SETTINGS))
        back()
        waitFor(step(FirstRunStep.AllApps, R.string.first_run_done))
        waitFor(step(FirstRunStep.Favorite, R.string.first_run_to_do))

        longPress(changeStyle)
        val serif = item(string(R.string.look_serif))
        waitFor(serif)
        closeSheet(serif)
        waitFor(step(FirstRunStep.Style, R.string.first_run_done))

        searchFor("sett")
        longPress(item(SETTINGS))
        tap(item(string(R.string.menu_favorites)))
        val always = item(string(R.string.scenes_always)) and isToggleable()
        tap(always)
        waitFor(always and isOn())
        closeSheet(always)
        search.performTextClearance()
        waitFor(item(SETTINGS))
        FirstRunStep.entries.forEach { waitGone(step(it)) }

        // It stays away when the activity is recreated; that it's saved is StoresTest's to check.
        compose.activityRule.scenario.recreate()
        waitFor(item(SETTINGS))
        FirstRunStep.entries.forEach { waitGone(step(it)) }
    }

    @Test
    fun weatherIsASwitchInTheStyleSheetNotAPromptInTheHeader() {
        waitFor(checklist)
        val showWeather = hasText(string(R.string.weather_enable), ignoreCase = true)
        waitGone(showWeather)
        val switch = showWeather and isToggleable()
        longPress(changeStyle)
        waitFor(switch and isOff())
        closeSheet(switch)
        waitFor(step(FirstRunStep.Weather, R.string.first_run_to_do))

        // Granted from outside, since the permission dialog is the system's. The launcher rechecks as it resumes.
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .grantRuntimePermission(compose.activity.packageName, Manifest.permission.ACCESS_COARSE_LOCATION)
        compose.activityRule.scenario.recreate()
        waitFor(step(FirstRunStep.Weather, R.string.first_run_done))

        longPress(changeStyle)
        waitFor(switch and isOn())
        compose.onNode(switch).performScrollTo().performClick()
        waitFor(switch and isOff())
        // Off stays off with the permission still granted.
        compose.activityRule.scenario.recreate()
        waitFor(switch and isOff())
        compose.onNode(switch).performScrollTo().performClick()
        waitFor(switch and isOn())
    }

    /**
     * Regression test for #160: under the test rule, the launcher's coroutines come back to the main
     * thread after work elsewhere, as they do in the app. The old rule resumed them on the worker
     * thread instead, so an icon that finished loading could lay out the screen there while the main
     * thread drew it, and the launcher crashed with "performMeasureAndLayout called during measure
     * layout". That race itself can't be triggered on demand; this pins down the thread it needs.
     */
    @Test
    fun launcherCoroutinesComeBackToTheMainThread() {
        waitFor(checklist)
        val composition = compose.runOnUiThread {
            compose.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0).findViewTreeCompositionContext()
        }
        checkNotNull(composition) { "the launcher's content has no composition" }
        val resumedOn = AtomicReference<Thread>()
        compose.runOnUiThread {
            CoroutineScope(composition.effectCoroutineContext).launch(start = CoroutineStart.UNDISPATCHED) {
                // Long enough that this coroutine has suspended first: an instant block would let it carry on
                // where it is without resuming at all.
                withContext(Dispatchers.Default) { Thread.sleep(WORKER_MS) }
                resumedOn.set(Thread.currentThread())
            }
        }
        // Started undispatched, the coroutine is on the worker by now. Let it come back while the test
        // drives no frames, like an icon finishing on its own: the old rule only steered a coroutine
        // back to the main thread when it resumed during a test frame, so a wait that runs frames
        // meanwhile (waitUntil) could hide the bug. The new rule holds it until the wait below.
        SystemClock.sleep(WORKER_MS * 10)
        compose.waitUntil("the coroutine is back from the worker thread", TIMEOUT_MS) { resumedOn.get() != null }
        assertEquals(Looper.getMainLooper().thread, resumedOn.get())
    }

    /**
     * Regression test for #157: a wait that runs while the launcher is paused keeps waiting for it to
     * resume, instead of failing at once with "No compose hierarchies found".
     */
    @Test
    fun waitingCarriesOnWhileTheLauncherIsPaused() {
        waitFor(checklist)
        val scenario = compose.activityRule.scenario
        scenario.moveToState(Lifecycle.State.STARTED)
        check(count(checklist) == null) { "Compose still finds the launcher's hierarchy while it's paused" }

        // An exception on this thread would crash the instrumentation, so it's rethrown here instead.
        var resumeFailure: Throwable? = null
        val resume = thread {
            try {
                SystemClock.sleep(PAUSE_MS)
                scenario.moveToState(Lifecycle.State.RESUMED)
            } catch (e: Throwable) {
                resumeFailure = e
            }
        }
        try {
            waitFor(checklist)
        } finally {
            resume.join()
            resumeFailure?.let { throw it }
        }
    }

    /**
     * Regression test for #157: [searchFor] leaves no keyboard up or on its way, so nothing moves the
     * results under a later press. It pins down what the helper promises; the race itself depends on
     * how slowly the keyboard starts and can't be reproduced on demand.
     */
    @Test
    fun searchLeavesNoKeyboardToMoveTheResults() {
        waitFor(checklist)
        searchFor("sett")
        waitFor(item(SETTINGS))
        val settings = compose.onAllNodes(item(SETTINGS)).onFirst()
        val before = settings.fetchSemanticsNode().boundsInRoot

        // A fixed wait on purpose: time for a keyboard still on its way to show up and move the row.
        SystemClock.sleep(KEYBOARD_GRACE_MS)
        compose.waitForIdle()
        check(!keyboardShown()) { "The keyboard came up after typing" }
        check(settings.fetchSemanticsNode().boundsInRoot == before) { "The result moved after typing" }
    }

    @Test
    fun searchFindsAnAppAndClearingGoesBackToFavorites() {
        waitFor(checklist)
        typeInSearch("sett")
        waitFor(item(SETTINGS))
        waitGone(checklist)
        // #195: the rail does nothing for a search, and only the row Enter opens is marked.
        waitGone(rail)
        waitFor(opensWithEnter and hasText(SETTINGS, ignoreCase = true))
        assertEquals("rows marked for Enter", 1, count(opensWithEnter))

        typeInSearch("zzqqxx")
        val noResults = hasText(string(R.string.no_results), ignoreCase = true)
        waitFor(noResults)
        val left = compose.onNode(noResults).fetchSemanticsNode().positionInRoot.x
        assertEquals("left edge of the empty state", with(compose.density) { 24.dp.toPx() }, left, 1f)
        // With no app to open, Enter searches the web.
        waitFor(opensWithEnter and hasText("zzqqxx", substring = true, ignoreCase = true))
        assertEquals("rows marked for Enter", 1, count(opensWithEnter))

        leaveSearchField()
        waitGone(rail)
        // Clearing the text focuses the field, which brings the keyboard back.
        search.performTextClearance()
        waitFor(checklist)
        leaveSearchField()
        waitFor(rail)
    }

    /** #195: the keyboard takes the room of the clock and widgets, not of the favorites. */
    @Test
    fun focusingSearchKeepsTheLastFavoriteInView() {
        waitFor(checklist)
        searchFor("sett")
        longPress(item(SETTINGS))
        tap(item(string(R.string.menu_favorites)))
        val always = item(string(R.string.scenes_always)) and isToggleable()
        tap(always)
        waitFor(always and isOn())
        closeSheet(always)
        search.performTextClearance()
        leaveSearchField()
        waitFor(changeStyle)
        waitFor(rail)

        search.performClick()
        compose.waitUntil("the keyboard is up", TIMEOUT_MS) { keyboardShown() }
        waitGone(changeStyle)
        waitGone(rail)
        compose.waitForIdle()
        val favorite = compose.onNode(item(SETTINGS)).assertIsDisplayed().fetchSemanticsNode()
        val field = search.fetchSemanticsNode()
        assertEquals("the whole row shows", favorite.size.height.toFloat(), favorite.boundsInRoot.height, 1f)
        assertTrue("it's above the search field", favorite.boundsInRoot.bottom <= field.boundsInRoot.top + 1f)

        leaveSearchField()
        waitFor(changeStyle)
        waitFor(rail)
        compose.onNode(item(SETTINGS)).assertIsDisplayed()
    }

    @Test
    fun railOpensAllAppsAtTheLetterAndBackReturns() {
        waitFor(checklist)
        touchRail('S')
        waitFor(item(SETTINGS))
        compose.onAllNodes(item(SETTINGS)).onFirst().assertIsDisplayed()
        waitGone(checklist)

        back()
        waitFor(checklist)
    }

    @Test
    fun homeIntentResetsToFavorites() {
        waitFor(checklist)
        typeInSearch("sett")
        waitFor(item(SETTINGS))

        val home = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .setClass(compose.activity, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        compose.activity.startActivity(home)
        waitFor(checklist)
    }

    @Test
    fun pagesSwipeToNewsAndWidgetsAndBackReturnsToMain() {
        waitFor(checklist)
        val pager = compose.onNode(hasTestTag(TestTags.HOME_PAGER))
        val newsTitle = hasText(string(R.string.news_title), ignoreCase = true)

        pager.performTouchInput { swipeRight() }
        compose.waitForIdle()
        compose.onAllNodes(newsTitle).onFirst().assertIsDisplayed()
        search.assertIsNotDisplayed()
        back()
        search.assertIsDisplayed()

        // Not from the right edge: that's the A-Z rail, which keeps the touch.
        pager.performTouchInput { swipeLeft(startX = width * 0.7f, endX = 0f) }
        compose.waitForIdle()
        search.assertIsNotDisplayed()
        compose.onAllNodes(newsTitle).onFirst().assertIsNotDisplayed()
        // No title over the widgets: the tile's outline starts 24dp under the status bar, the page's 16dp and its own 8dp.
        val tile = compose.onAllNodes(item(string(R.string.widget_add_tile))).filterToOne(isOnScreen()).fetchSemanticsNode()
        val statusBar = compose.activity.window.decorView.rootWindowInsets.getInsets(WindowInsets.Type.systemBars()).top
        val gap = with(compose.density) { 24.dp.toPx() }
        assertEquals("the tile starts at the top of the page", statusBar + gap, tile.boundsInRoot.top, 1f)
        back()
        search.assertIsDisplayed()
    }

    /**
     * Presses [key] as on a physical keyboard, with the screen last touched by a finger. Enter and Tab end
     * touch mode, and then Android gives every window's content the focus, not only the window in front.
     */
    private fun pressKeyAfterTouch(key: Int) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.setInTouchMode(true)
        compose.waitForIdle()
        instrumentation.sendKeyDownUpSync(key)
        compose.waitForIdle()
    }

    /** #309: the focus went to the first page, News, and the pager followed it. */
    @Test
    fun enterInASheetLeavesThePageBehindAlone() {
        waitFor(checklist)
        longPress(changeStyle)
        val scenes = item(string(R.string.scenes_title) + "  ›")
        waitFor(scenes)
        compose.onNode(scenes).performScrollTo()
        tap(scenes)
        val newScene = hasSetTextAction() and !hasTestTag(TestTags.SEARCH_FIELD)
        waitFor(newScene)
        compose.onNode(newScene).performTextInput(SCENE)
        pressKeyAfterTouch(KeyEvent.KEYCODE_ENTER)
        waitFor(item(SCENE))
        search.assertIsDisplayed()
    }

    @Test
    fun firstTabStaysOnThePageShown() {
        waitFor(checklist)
        leaveSearchField()
        pressKeyAfterTouch(KeyEvent.KEYCODE_TAB)
        search.assertIsDisplayed()
        waitFor(isFocused())
        compose.onNode(isFocused()).assertIsDisplayed()
    }

    /** Runs [command] as the shell and waits for it to finish. */
    private fun shell(command: String) {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    /**
     * Regression test for #248: without cross-window blur, News's scrim covers the picture behind the bars, but
     * their icons still followed the picture, so dark icons for a bright sky ended up on a dark scrim. On News
     * they follow the screen-wide ink, which the scrim contrasts with; on Main, the picture.
     */
    @Test
    fun barIconsFollowTheTextOnNewsWithoutBlur() {
        waitFor(checklist)
        val activity = compose.activity
        val wallpaper = WallpaperManager.getInstance(activity)
        val darkText = wallpaper.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            ?.let { it.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0 } ?: false
        // A plain picture that wants the opposite of the screen-wide ink.
        val luminance = if (darkText) 0f else 1f
        val bands = WallpaperBands(FloatArray(WallpaperBands.BANDS) { luminance }, FloatArray(WallpaperBands.BANDS) { luminance })
        fun waitForIcons(where: String, dark: Boolean) = compose.waitUntil("both bars' icons are ${if (dark) "dark" else "light"} on $where", TIMEOUT_MS) {
            compose.runOnUiThread {
                val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                bars.isAppearanceLightStatusBars == dark && bars.isAppearanceLightNavigationBars == dark
            }
        }
        shell("settings put global disable_window_blurs 1")
        try {
            compose.waitUntil("blur is off", TIMEOUT_MS) { !activity.windowManager.isCrossWindowBlurEnabled }
            runBlocking { WallpaperStore(activity).setStillBands(wallpaper.getWallpaperId(WallpaperManager.FLAG_SYSTEM), bands) }
            waitForIcons("Main", dark = !darkText)

            compose.onNode(hasTestTag(TestTags.HOME_PAGER)).performTouchInput { swipeRight() }
            waitForIcons("News", dark = darkText)

            back()
            waitForIcons("Main again", dark = !darkText)
        } finally {
            shell("settings delete global disable_window_blurs")
        }
    }

    @Test
    fun addingAFavoriteShowsItAndKeepsItAfterRecreation() {
        waitFor(checklist)
        searchFor("sett")
        longPress(item(SETTINGS))
        tap(item(string(R.string.menu_favorites)))
        val always = item(string(R.string.scenes_always)) and isToggleable()
        tap(always)
        waitFor(always and isOn())
        closeSheet(always)
        search.performTextClearance()

        // The checklist stays above the favorites until its other steps are done.
        waitFor(item(SETTINGS))
        waitFor(step(FirstRunStep.Favorite, R.string.first_run_done))

        compose.activityRule.scenario.recreate()
        waitFor(item(SETTINGS))
        waitFor(step(FirstRunStep.Favorite, R.string.first_run_done))
    }

    @Test
    fun scenesExplainThemselvesAndOneCanBePaused() {
        waitFor(checklist)
        searchFor("sett")
        longPress(item(SETTINGS))
        tap(item(string(R.string.menu_favorites)))
        // #194: the sheet asks where the app shows, and says what Default and a scene mean.
        waitFor(hasText(compose.activity.getString(R.string.scenes_show_in, SETTINGS), ignoreCase = true))
        waitFor(hasText(string(R.string.scenes_show_in_note)))
        val newScene = hasSetTextAction() and !hasTestTag(TestTags.SEARCH_FIELD)
        waitFor(newScene)
        compose.onNode(newScene).performTextInput(SCENE)
        tap(item(string(R.string.scenes_add)))
        val sceneRow = item(SCENE) and isToggleable()
        waitFor(sceneRow and isOn())
        closeSheet(sceneRow)
        search.performTextClearance()
        // Clearing focuses the search field; a keyboard still coming up would move the line under the tap.
        leaveSearchField()

        // No scene is on, so the scene line names Default; it opens the picker, then the settings.
        // #194: it's a button that says it's about scenes, at least 48dp tall.
        val sceneLine = item(compose.activity.getString(R.string.scenes_line, string(R.string.scenes_always))) and
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        waitFor(sceneLine)
        compose.onNode(sceneLine).assertHeightIsAtLeast(48.dp)
        tap(sceneLine)
        waitFor(hasText(string(R.string.scenes_manual_note)))
        tap(item(string(R.string.scenes_edit)))
        waitFor(hasText(string(R.string.scenes_intro)))
        waitFor(hasText(string(R.string.scenes_always_note), ignoreCase = true))
        tap(item(SCENE))
        waitFor(hasText(string(R.string.scenes_rules_note)))
        // #183: the weekday chips are labels, so the Industrial look sets them in capitals.
        tap(item(string(R.string.scenes_add_time)))
        val monday = DayOfWeek.MONDAY.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        waitFor(hasText(monday.uppercase(Locale.getDefault())))
        tap(item(string(R.string.scenes_cancel)))
        waitGone(hasText(monday.uppercase(Locale.getDefault())))
        val paused = item(string(R.string.scenes_paused)) and isToggleable()
        tap(paused)
        waitFor(paused and isOn())
        waitFor(hasText(string(R.string.scenes_paused_note)))
        // Until turned off at first; the picker starts a week from today, so Save pauses it for a week.
        val noEnd = item(string(R.string.scenes_paused_no_end))
        waitFor(noEnd and isSelected())
        tap(item(string(R.string.scenes_paused_until_date)))
        tap(hasTestTag(TestTags.PAUSE_DATE_SAVE))
        waitGone(item(string(R.string.scenes_paused_until_date)))
        waitFor(noEnd and !isSelected())
        closeSheet(paused)

        // Saved: still paused after the activity is recreated.
        compose.activityRule.scenario.recreate()
        // The line shows once the stored scenes are read; the new activity may focus search again.
        waitFor(sceneLine)
        leaveSearchField()
        tap(sceneLine)
        tap(item(string(R.string.scenes_edit)))
        tap(item(SCENE))
        waitFor(paused and isOn())
        waitFor(noEnd and !isSelected())
    }

    @Test
    fun aTagFindsItsAppsFromSearch() {
        waitFor(checklist)
        searchFor("sett")
        longPress(item(SETTINGS))
        tap(item(string(R.string.menu_tags)))
        val newTag = hasSetTextAction() and !hasTestTag(TestTags.SEARCH_FIELD)
        waitFor(newTag)
        // Add shows only once there's a name; the keyboard's Done submits it too.
        val add = item(string(R.string.tags_add))
        waitGone(add)
        compose.onNode(newTag).performTextInput(TAG)
        waitFor(add)
        compose.onNode(newTag).performImeAction()
        // The new tag is listed, ticked, in the sheet.
        val sheetRow = item(TAG) and isToggleable()
        waitFor(sheetRow and isOn())
        closeSheet(sheetRow)

        searchFor(TAG.lowercase())
        // The tag is a result (and a chip on the app's row); either opens it, listing its apps.
        tap(item(TAG), first = true)
        val header = hasText("# $TAG", ignoreCase = true)
        waitFor(header)
        waitFor(item(SETTINGS))

        back() // Closes the tag, back to the results.
        waitGone(header)
        waitFor(item(TAG))
    }

    @Test
    fun styleChangesApplyAndSurviveRecreation() {
        waitFor(checklist)
        longPress(changeStyle)
        val serif = item(string(R.string.look_serif))
        waitFor(serif)
        // A preview off to the side of its row, and below the fold on a small screen.
        compose.onNode(serif).performScrollToInColumn().performClick()
        // Saved, then read back from storage.
        waitFor(serif and isSelected())
        closeSheet(serif)

        compose.activityRule.scenario.recreate()
        longPress(changeStyle)
        waitFor(serif and isSelected())
    }

    @Test
    fun boldWallpapersOnlyFollowTheTheme() {
        waitFor(checklist)
        longPress(changeStyle)
        val followTheme = item(string(R.string.wallpaper_follow_theme))
        val homeScreen = item(string(R.string.wallpaper_target_home))

        // A quiet design can also be set as a still picture...
        openTargets(DesignWallpaper.Horizon, followTheme)
        waitFor(homeScreen)
        back()
        waitGone(followTheme)

        // ...but a bold one needs the live wallpaper to know where the favorites end.
        val dailyLock = item(string(R.string.wallpaper_daily_lock))
        openTargets(DesignWallpaper.Signal, followTheme)
        waitForCount(homeScreen, "is absent", MENU_WAIT_MS) { it == 0 }
        waitForCount(dailyLock, "is absent", MENU_WAIT_MS) { it == 0 }
        back()
        waitGone(followTheme)

        // A daily one can also go on the lock screen, redrawn each day.
        openTargets(DesignWallpaper.Yobi, followTheme)
        waitFor(dailyLock)
        waitForCount(homeScreen, "is absent", MENU_WAIT_MS) { it == 0 }
    }

    /**
     * Scrolls the sheet to the wallpaper row and the row to [design]: on a small screen the row is below the
     * fold, and a tile off to the side isn't composed. Then taps it until its dialog, recognised by [shows],
     * opens: a tap while the sheet still moves can miss.
     */
    private fun openTargets(design: DesignWallpaper, shows: SemanticsMatcher) {
        val row = hasTestTag(TestTags.WALLPAPER_ROW)
        waitFor(row)
        compose.onNode(row).performScrollTo().performScrollToKey(design.name)
        val tile = item(string(design.label))
        waitFor(tile)
        repeat(MENU_TRIES) {
            compose.onAllNodes(tile).onFirst().performScrollTo().performClick()
            if (runCatching { waitForCount(shows, "exists", MENU_WAIT_MS) { it > 0 } }.isSuccess) return
        }
        waitFor(shows)
    }

    private companion object {
        fun Throwable.isNoHierarchies(): Boolean =
            generateSequence(this) { it.cause }.any { it.message?.startsWith(NO_HIERARCHIES) == true }

        const val NO_HIERARCHIES = "No compose hierarchies found"
        const val TIMEOUT_MS = 10_000L
        const val SHEET_BACK_PRESSES = 3
        const val MENU_TRIES = 3
        const val MENU_WAIT_MS = 3_000L
        /** How long the regression test keeps the launcher paused: well within [TIMEOUT_MS]. */
        const val PAUSE_MS = 1_000L
        /** How long the regression test gives a late keyboard to show up. */
        const val KEYBOARD_GRACE_MS = 3_000L
        const val WORKER_MS = 50L
        const val SETTINGS = "Settings"
        const val TAG = "Tools"
        const val SCENE = "Trip"
    }
}

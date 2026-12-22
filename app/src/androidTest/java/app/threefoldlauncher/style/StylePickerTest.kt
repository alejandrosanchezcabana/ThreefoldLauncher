package app.threefoldlauncher.style

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.R
import app.threefoldlauncher.apps.IconCache
import app.threefoldlauncher.clock.WeatherUi
import app.threefoldlauncher.ui.MIN_TARGET
import app.threefoldlauncher.ui.TestTags
import app.threefoldlauncher.ui.performScrollToInColumn
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import app.threefoldlauncher.wallpaper.WallpaperActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #187: the style sheet shows clocks and looks as previews, and leaves the top half to the home screen. */
@RunWith(AndroidJUnit4::class)
class StylePickerTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var settings by mutableStateOf(StyleSettings())

    private var weatherOn by mutableStateOf(false)

    private var statusBarFade by mutableStateOf<Boolean?>(true)

    private val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

    /** A choice by its whole name: some names are in two groups (Industrial is a clock and a look). */
    private fun choices(label: Int) = compose.onAllNodes(radio and hasText(compose.activity.getString(label), ignoreCase = true))

    @Before
    fun open() {
        val wallpapers = WallpaperActions({ _, _, _ -> ImageBitmap(1, 1) }, .46f, { _, _ -> }, {}, {}, { _, _ -> }, {})
        val icons = IconCache(compose.activity) { 96 }
        compose.setContent {
            ThreefoldTheme {
                LookTheme(settings.look.look.copy(icons = settings.icons)) {
                    StylePicker(
                        settings = settings,
                        weather = WeatherUi.Hidden,
                        sample = null,
                        icons = icons,
                        onClock = { settings = settings.copy(clock = it) },
                        onLook = { settings = settings.copy(look = it) },
                        onIcons = { settings = settings.copy(icons = it) },
                        weatherOn = weatherOn,
                        onWeather = { weatherOn = it },
                        dotsOn = false,
                        onDots = {},
                        statusBarFade = statusBarFade,
                        onStatusBarFade = { statusBarFade = it },
                        wallpapers = wallpapers,
                        onScenes = {},
                        onAbout = {},
                        onDismiss = {},
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun clocksAndLooksArePickedFromTheirPreviews() {
        choices(R.string.clock_style_board)[0].performScrollToInColumn().performClick()
        assertEquals(ClockStyle.Board, settings.clock)
        choices(R.string.clock_style_board)[0].assertIsSelected()

        choices(R.string.look_serif)[0].performScrollToInColumn().performClick()
        assertEquals(LookStyle.Serif, settings.look)
        choices(R.string.look_serif)[0].assertIsSelected()
        // One clock, one look, one icon mode.
        assertEquals(3, compose.onAllNodes(radio and isSelected()).fetchSemanticsNodes().size)
    }

    @Test
    fun aMiniatureClockOnlyPicksItsStyle() {
        // The header's own taps (clock app, calendar, weather, long-press) aren't offered inside the previews.
        // Matched by label: Material's drag handle has a long-press of its own.
        val label = compose.activity.getString(R.string.style_change)
        val longPress = SemanticsMatcher("long-click label is $label") {
            it.config.getOrNull(SemanticsActions.OnLongClick)?.label == label
        }
        assertEquals(0, compose.onAllNodes(longPress, useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun iconModesAreJoinedButtons() {
        choices(R.string.icons_off)[0].performScrollTo().assertHeightIsAtLeast(MIN_TARGET).performClick()
        assertEquals(IconStyle.Off, settings.icons)
        choices(R.string.icons_off)[0].assertIsSelected()
    }

    @Test
    fun weatherIsASwitch() {
        val weather = compose.onNode(hasText(compose.activity.getString(R.string.weather_enable), ignoreCase = true) and isToggleable())
        weather.performScrollTo().assertHeightIsAtLeast(MIN_TARGET).assertIsOff().performClick()
        assertTrue(weatherOn)
        weather.assertIsOn().performClick()
        assertFalse(weatherOn)
    }

    @Test
    fun statusBarFadeIsASwitchOnlyWhereItsNeeded() {
        val fade = compose.onNode(hasText(compose.activity.getString(R.string.status_bar_fade), ignoreCase = true) and isToggleable())
        fade.performScrollTo().assertHeightIsAtLeast(MIN_TARGET).assertIsOn().performClick()
        assertEquals(false, statusBarFade)
        fade.assertIsOff()
        val note = compose.onNodeWithText(compose.activity.getString(R.string.status_bar_fade_note))
        note.performScrollTo().assertIsDisplayed()

        statusBarFade = null
        fade.assertDoesNotExist()
        note.assertDoesNotExist()
    }

    @Test
    fun theSheetLeavesTheTopHalfToTheHomeScreen() {
        // Material merges the handle into its own node, so look in the unmerged tree.
        val handle = compose.onNodeWithTag(TestTags.SHEET_HANDLE, useUnmergedTree = true).assertIsDisplayed()
        val screen = compose.activity.windowManager.currentWindowMetrics.bounds.height()
        val top = handle.fetchSemanticsNode().positionOnScreen.y
        assertTrue("the sheet starts at $top of $screen", top >= screen / 2 - ROUNDING_PX)
    }

    private companion object {
        const val ROUNDING_PX = 4f
    }
}

package app.threefoldlauncher.scenes

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.threefoldlauncher.R
import app.threefoldlauncher.style.LookStyle
import app.threefoldlauncher.style.LookTheme
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Regression test for #261: Add place's note, location messages and "Turn on location" started at different left edges. */
@RunWith(AndroidJUnit4::class)
class AddPlaceDialogTest {
    @get:Rule
    val compose = createComposeRule()

    private fun string(id: Int, vararg args: Any): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)

    /** Opens the dialog and saves a named place, which shows the state under the note. */
    private fun save(locationOn: Boolean, currentFix: suspend () -> Fix?) {
        compose.setContent {
            ThreefoldTheme {
                LookTheme(LookStyle.Industrial.look) {
                    AddPlaceDialog(currentFix = currentFix, locationOn = { locationOn }, onDismiss = {}, onAdd = {})
                }
            }
        }
        compose.onNode(hasSetTextAction()).performTextInput("Gym")
        compose.onNode(hasText(string(R.string.scenes_save), ignoreCase = true)).performClick()
    }

    /** Unclipped, since on a small screen the keyboard can leave the last lines no room. */
    private fun left(text: String): Float =
        compose.onNodeWithText(text, ignoreCase = true, useUnmergedTree = true).getUnclippedBoundsInRoot().left.value

    private fun assertLinesUp(message: Int) {
        val margin = left(string(R.string.scenes_radius, "1 km"))
        assertEquals("left edge of \"${string(message)}\"", margin, left(string(message)), 1f)
    }

    @Test
    fun noteLinesUp() {
        save(locationOn = true) { null }
        assertLinesUp(R.string.scenes_no_fix)
        assertLinesUp(R.string.scenes_place_here)
    }

    @Test
    fun locatingLinesUp() {
        save(locationOn = true) { awaitCancellation() }
        assertLinesUp(R.string.scenes_locating)
    }

    @Test
    fun locationOffLinesUp() {
        save(locationOn = false) { null }
        assertLinesUp(R.string.scenes_location_off)
        assertLinesUp(R.string.scenes_turn_on_location)
    }
}

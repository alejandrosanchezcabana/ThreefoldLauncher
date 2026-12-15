package app.threefoldlauncher.ui

import android.view.KeyEvent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #181: a sheet shows the hairline handle, and one Back closes it expanded rather than stepping it down to half height. */
@RunWith(AndroidJUnit4::class)
class BrandSheetTest {
    @get:Rule
    val compose = createComposeRule()

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun oneBackClosesATallSheet() {
        var open by mutableStateOf(true)
        var dismissals = 0
        compose.setContent {
            ThreefoldTheme {
                if (open) {
                    BrandSheet(onDismissRequest = { dismissals++; open = false }) {
                        // Taller than the screen, so Material would offer a half-height stop.
                        val tall = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } * 2
                        Column(Modifier.fillMaxWidth().height(tall).testTag("content")) {
                            SheetTitle("Title")
                            Text("Body")
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        // Material merges the handle into its own node (with the Dismiss action), so look in the unmerged tree.
        compose.onNodeWithTag(TestTags.SHEET_HANDLE, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("content").assertExists()
        // Drag it all the way up, as a user would to reach the bottom of a long sheet. (It already is: no-op.)
        compose.onNodeWithTag(TestTags.SHEET_HANDLE, useUnmergedTree = true).performTouchInput {
            swipe(center, Offset(centerX, centerY - 3000f), durationMillis = 400)
        }
        compose.waitForIdle()

        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()

        assertEquals(1, dismissals)
        compose.onNodeWithTag("content").assertDoesNotExist()
    }
}

package app.threefoldlauncher.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.threefoldlauncher.R
import app.threefoldlauncher.style.LookStyle
import app.threefoldlauncher.style.LookTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Regression test for #218: the placeholder's title and hint were centred, and the hint was in capitals at 45%. */
@RunWith(AndroidJUnit4::class)
class UnavailableWidgetTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun titleAndHintAreLeftAlignedAndReadable() {
        compose.setContent {
            LookTheme(LookStyle.Industrial.look) {
                CompositionLocalProvider(LocalContentColor provides Color.White) {
                    Box(Modifier.size(300.dp, 200.dp)) { UnavailableWidget(onMenu = {}) }
                }
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val margin = with(compose.density) { 12.dp.toPx() }
        val title = context.getString(R.string.widget_unavailable)
        val hint = context.getString(R.string.widget_unavailable_hint)

        // The hint is matched with its case, so capitals fail here. The title is a status line, so it's cased.
        for ((text, ignoreCase) in listOf(title to true, hint to false)) {
            // Unmerged: the card is clickable, which merges both texts into one node.
            val node = compose.onNodeWithText(text, ignoreCase = ignoreCase, useUnmergedTree = true).fetchSemanticsNode()
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val layout = layouts.single()
            for (line in 0 until layout.lineCount) {
                assertEquals("left edge of line $line of \"$text\"", margin, node.positionInRoot.x + layout.getLineLeft(line), 1f)
            }
            val alpha = layout.layoutInput.style.color.alpha
            assertTrue("\"$text\" is at $alpha of the content colour", alpha in 0.6f..0.85f)
            if (text == hint) assertEquals("typeface of the hint", FontFamily.SansSerif, layout.layoutInput.style.fontFamily)
        }
    }
}

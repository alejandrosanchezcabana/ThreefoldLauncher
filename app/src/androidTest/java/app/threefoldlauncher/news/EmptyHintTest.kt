package app.threefoldlauncher.news

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Regression test for #219: News's empty hints were centred and in capitals, though they're two lines of prose. */
@RunWith(AndroidJUnit4::class)
class EmptyHintTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun hintsAreLeftAlignedProse() {
        val hints = listOf(R.string.news_empty, R.string.news_no_feeds)
        compose.setContent {
            LookTheme(LookStyle.Industrial.look) {
                Column { hints.forEach { Box(Modifier.height(200.dp)) { EmptyHint(it) } } }
            }
        }
        val margin = with(compose.density) { 24.dp.toPx() }
        for (hint in hints) {
            // Matched with its case, so capitals fail here.
            val text = InstrumentationRegistry.getInstrumentation().targetContext.getString(hint)
            val node = compose.onNodeWithText(text).fetchSemanticsNode()
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val layout = layouts.single()
            assertEquals("typeface of \"$text\"", FontFamily.SansSerif, layout.layoutInput.style.fontFamily)
            for (line in 0 until layout.lineCount) {
                assertEquals("left edge of line $line of \"$text\"", margin, node.positionInRoot.x + layout.getLineLeft(line), 1f)
            }
        }
    }
}

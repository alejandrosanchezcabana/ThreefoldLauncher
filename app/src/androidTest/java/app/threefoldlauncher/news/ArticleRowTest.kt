package app.threefoldlauncher.news

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.style.LookStyle
import app.threefoldlauncher.style.LookTheme
import app.threefoldlauncher.ui.LookTextField
import app.threefoldlauncher.ui.Note
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #184: the Industrial look sets long reading in a proportional face, and keeps monospace for labels and figures. */
@RunWith(AndroidJUnit4::class)
class ArticleRowTest {
    @get:Rule
    val compose = createComposeRule()

    /** The typeface the text containing [text] was laid out in. */
    private fun family(text: String): FontFamily? {
        val layouts = mutableListOf<TextLayoutResult>()
        // Unmerged: the row is one click target, which merges the headline and its source.
        compose.onNodeWithText(text, substring = true, ignoreCase = true, useUnmergedTree = true)
            .fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single().layoutInput.style.fontFamily
    }

    @Test
    fun proseIsProportionalAndLabelsAreMonospace() {
        val now = 1_000_000_000_000L
        val article = Article("https://example.com/feed", "Example Source", "A headline to read", "https://example.com/1", now)
        compose.setContent {
            LookTheme(LookStyle.Industrial.look) {
                Column {
                    ArticleRow(article, now, onClick = {})
                    Note("An explanation to read")
                    Note("No places", status = true)
                    LookTextField(TextFieldState(), onSubmit = null, error = "What went wrong")
                }
            }
        }
        assertEquals("headline", FontFamily.SansSerif, family("A headline to read"))
        assertEquals("source and age", FontFamily.Monospace, family("Example Source"))
        assertEquals("note", FontFamily.SansSerif, family("An explanation to read"))
        assertEquals("field error", FontFamily.SansSerif, family("What went wrong"))
        assertEquals("status note", FontFamily.Monospace, family("No places"))
    }
}

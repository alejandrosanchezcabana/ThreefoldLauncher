package app.threefoldlauncher.style

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.R
import app.threefoldlauncher.clock.ClockHeader
import app.threefoldlauncher.clock.HeaderActions
import app.threefoldlauncher.clock.WeatherUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * #197: at the largest system font size (200%) the date wraps between words instead of losing its end,
 * and icons grow.
 */
@RunWith(AndroidJUnit4::class)
class FontScaleTest {
    @get:Rule
    val compose = createComposeRule()

    private val actions = HeaderActions({}, {}, {}, {})

    /** The header's date texts: every text naming today's month or weekday, with its layout. */
    private fun dates(): List<Pair<String, TextLayoutResult>> {
        val today = LocalDate.now()
        val names = listOf(TextStyle.FULL, TextStyle.SHORT).flatMap { style ->
            listOf(today.month.getDisplayName(style, Locale.getDefault()), today.dayOfWeek.getDisplayName(style, Locale.getDefault()))
        }.map { it.uppercase() }
        return buildList {
            fun walk(node: SemanticsNode) {
                val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
                if (text != null && names.any { it in text.uppercase() }) {
                    val layouts = mutableListOf<TextLayoutResult>()
                    node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                    layouts.forEach { add(text to it) }
                }
                node.children.forEach(::walk)
            }
            // Unmerged: the readout's weekday and date lines share one click target, which merges them.
            walk(compose.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        }
    }

    @Test
    fun dateWrapsInsteadOfTruncatingAtTwiceTheFontSize() {
        var style by mutableStateOf(ClockStyle.Classic)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                LookTheme(LookStyle.Industrial.look) {
                    // A narrow phone: 360dp wide.
                    Box(Modifier.width(360.dp)) {
                        ClockHeader(style, WeatherUi.Ready(21, R.string.weather_partly_cloudy), actions)
                    }
                }
            }
        }
        for (clock in ClockStyle.entries) {
            style = clock
            compose.waitForIdle()
            val dates = dates()
            assertTrue("$clock shows a date", dates.isNotEmpty())
            for ((text, layout) in dates) {
                assertFalse("$clock: \"$text\" is cut off", layout.isLineEllipsized(layout.lineCount - 1))
                // Wrapped between words, never inside one ("WEDNESD" / "AY").
                val shown = layout.layoutInput.text.text
                for (line in 0 until layout.lineCount - 1) {
                    val end = layout.getLineEnd(line)
                    assertTrue("$clock: \"$shown\" breaks inside a word at $end", shown[end - 1].isWhitespace() || shown[end - 1] == ',' || shown[end].isWhitespace())
                }
            }
        }
    }

    @Test
    fun iconsGrowWithTheFontSizeUpToALimit() {
        val base = LookStyle.Industrial.look.iconSize
        var fontScale by mutableStateOf(1f)
        var shown: Dp = 0.dp
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                LookTheme(LookStyle.Industrial.look) { shown = LocalLook.current.iconSize }
            }
        }
        for ((scale, expected) in listOf(.85f to base, 1f to base, 1.15f to base * 1.15f, 2f to base * Look.MAX_ICON_SCALE)) {
            fontScale = scale
            compose.waitForIdle()
            assertEquals("at font scale $scale", expected.value, shown.value, .01f)
        }
    }
}

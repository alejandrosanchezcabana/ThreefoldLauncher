package app.threefoldlauncher.clock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.R
import app.threefoldlauncher.style.ClockStyle
import app.threefoldlauncher.style.LookStyle
import app.threefoldlauncher.style.LookTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #183: the plain clocks' date and weather follow the look's casing, like every other label. */
@RunWith(AndroidJUnit4::class)
class HeaderCasingTest {
    @get:Rule
    val compose = createComposeRule()

    private val actions = HeaderActions({}, {}, {}, {})

    /** Every piece of text the header shows. */
    private fun texts(): List<String> =
        compose.onNode(isRoot()).fetchSemanticsNode().let { root ->
            buildList {
                fun walk(node: SemanticsNode) {
                    node.config.getOrNull(SemanticsProperties.Text)?.forEach { add(it.text) }
                    node.children.forEach(::walk)
                }
                walk(root)
            }
        }

    @Test
    fun plainClocksFollowTheLooksCasing() {
        var style by mutableStateOf(ClockStyle.Classic)
        var look by mutableStateOf(LookStyle.Industrial)
        compose.setContent {
            LookTheme(look.look) {
                ClockHeader(style, WeatherUi.Ready(21, R.string.weather_partly_cloudy), actions)
            }
        }
        for (clock in listOf(ClockStyle.Classic, ClockStyle.Centered, ClockStyle.Compact)) {
            style = clock
            look = LookStyle.Industrial
            compose.waitForIdle()
            val shown = texts()
            assertTrue("$clock shows text", shown.any { it.any(Char::isLetter) })
            shown.forEach { assertEquals("$clock in Industrial", it.uppercase(), it) }

            // A look without capitals leaves the date and weather in sentence case.
            look = LookStyle.Serif
            compose.waitForIdle()
            assertTrue("$clock in Serif", texts().any { it != it.uppercase() })
        }
    }
}

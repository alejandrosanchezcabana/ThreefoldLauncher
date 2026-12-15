package app.threefoldlauncher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import app.threefoldlauncher.ui.theme.Brand
import app.threefoldlauncher.ui.theme.brandColorScheme
import org.junit.Assert.assertTrue
import org.junit.Test

/** #198: a disabled button's label stays readable, at least 3:1, on every surface a button sits on. */
class ButtonContrastTest {
    @Test
    fun disabledLabelsAreReadable() {
        for (light in listOf(true, false)) {
            val scheme = brandColorScheme(light)
            val surfaces = listOf(Brand.sheet(light), scheme.surfaceContainerHigh, scheme.surfaceContainer)
            for (surface in surfaces) {
                val label = scheme.onSurface.copy(alpha = DISABLED_ALPHA).compositeOver(surface)
                val ratio = contrast(label, surface)
                assertTrue("light=$light on $surface: $ratio", ratio >= 3.0)
            }
        }
    }

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + .05) / (lo + .05)
    }
}

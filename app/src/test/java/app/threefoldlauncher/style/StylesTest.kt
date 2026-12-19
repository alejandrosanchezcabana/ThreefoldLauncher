package app.threefoldlauncher.style

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StylesTest {

    @Test
    fun `stored names parse, unknown or missing fall back`() {
        assertEquals(ClockStyle.Centered, enumOrDefault("Centered", ClockStyle.Classic))
        // Bold and Stacked were removed: a stored one falls back.
        assertEquals(ClockStyle.Classic, enumOrDefault("Stacked", ClockStyle.Classic))
        assertEquals(ClockStyle.Classic, enumOrDefault("Retired", ClockStyle.Classic))
        assertEquals(LookStyle.Default, enumOrDefault(null, LookStyle.Default))
    }

    @Test
    fun `every look has an icon size, never larger than the cache size`() {
        LookStyle.entries.forEach {
            assertTrue(it.name, it.look.iconSize > 0.dp && it.look.iconSize <= Look.MAX_ICON_SIZE)
        }
    }

    @Test
    fun `icons follow the setting, not the look`() {
        val look = LookStyle.Industrial.look
        assertTrue(look.copy(icons = IconStyle.Mono).showIcons)
        assertTrue(!look.copy(icons = IconStyle.Off).showIcons)
        assertEquals(IconStyle.Mono, enumOrDefault("Mono", IconStyle.Colour))
    }

    @Test
    fun `icons default to Mono in Industrial and Colour in every other look`() {
        assertEquals(IconStyle.Mono, StyleSettings().icons)
        assertEquals(IconStyle.Mono, IconStyle.defaultFor(LookStyle.Industrial))
        LookStyle.entries.filter { it != LookStyle.Industrial }.forEach {
            assertEquals(it.name, IconStyle.Colour, StyleSettings(look = it).icons)
        }
        // A picked mode stays, whatever the look.
        assertEquals(IconStyle.Off, StyleSettings(look = LookStyle.Serif, icons = IconStyle.Off).icons)
    }

    @Test
    fun `a look's preview shows the icons picking it would give`() {
        // Nothing picked: each look brings its own default.
        assertEquals(IconStyle.Colour, StyleSettings().iconsFor(LookStyle.Serif))
        assertEquals(IconStyle.Mono, StyleSettings(look = LookStyle.Serif).iconsFor(LookStyle.Industrial))
        // Picked, even when it's the look's own default: it stays in every look.
        val picked = StyleSettings(icons = IconStyle.Mono, iconsPicked = true)
        LookStyle.entries.forEach { assertEquals(it.name, IconStyle.Mono, picked.iconsFor(it)) }
    }
}

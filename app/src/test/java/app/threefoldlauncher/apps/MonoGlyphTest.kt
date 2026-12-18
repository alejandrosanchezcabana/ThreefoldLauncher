package app.threefoldlauncher.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonoGlyphTest {

    private val size = 40
    private val clear = 0x00000000
    private val blue = 0xFF1A73E8.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val yellow = 0xFFFFEB3B.toInt()

    /** A [size]² icon: [ground] in a circle filling the square, [mark] in a centred square of side 12, clear outside. */
    private fun icon(ground: Int, mark: Int): IntArray = IntArray(size * size) { i ->
        val x = i % size - size / 2 + 0.5f
        val y = i / size - size / 2 + 0.5f
        when {
            x * x + y * y > (size / 2f) * (size / 2f) -> clear
            x in -6f..6f && y in -6f..6f -> mark
            else -> ground
        }
    }

    private fun alphaAt(mask: IntArray, x: Int, y: Int) = mask[y * size + x] ushr 24

    private fun assertGlyphIsTheMark(mask: IntArray?) {
        checkNotNull(mask)
        assertEquals(255, alphaAt(mask, size / 2, size / 2))
        assertEquals(0, alphaAt(mask, size / 2, 4))
        assertEquals(0, alphaAt(mask, 0, 0))
        // A mask: white, for the caller to tint.
        assertTrue(mask.all { it and 0xFFFFFF == 0xFFFFFF })
    }

    @Test
    fun `a mark lighter than a filled disc becomes the glyph, the disc doesn't`() {
        assertGlyphIsTheMark(MonoGlyph.derive(icon(blue, white)))
    }

    @Test
    fun `a mark darker than a light disc becomes the glyph too`() {
        assertGlyphIsTheMark(MonoGlyph.derive(icon(white, 0xFF202124.toInt())))
    }

    @Test
    fun `a small foreground is used as a silhouette, even in a brightness close to its ground`() {
        // White on yellow is too close in brightness for the luminance test; the layer's outline still shows.
        assertNull(MonoGlyph.derive(icon(yellow, white)))
        assertGlyphIsTheMark(MonoGlyph.derive(icon(yellow, white), foreground = icon(clear, white)))
    }

    @Test
    fun `a foreground covering the whole shape falls back to brightness`() {
        val full = icon(blue, white)
        assertGlyphIsTheMark(MonoGlyph.derive(full, foreground = full))
    }

    @Test
    fun `a flat disc has no glyph`() {
        assertNull(MonoGlyph.derive(icon(blue, blue)))
    }

    @Test
    fun `a mark the same brightness as its ground has no glyph`() {
        // Pure red and a green of the same luma: colour only, nothing to see in one colour.
        assertNull(MonoGlyph.derive(icon(0xFFFF0000.toInt(), 0xFF004C00.toInt())))
    }

    @Test
    fun `a smooth gradient has no glyph`() {
        // No brightness dominates, so most of the icon would stand out: not a mark.
        val ramp = IntArray(size * size) { val v = (it % size) * 255 / (size - 1); (0xFF shl 24) or (v shl 16) or (v shl 8) or v }
        assertNull(MonoGlyph.derive(ramp))
    }

    @Test
    fun `nothing to read gives nothing`() {
        assertNull(MonoGlyph.derive(IntArray(size * size)))
    }
}

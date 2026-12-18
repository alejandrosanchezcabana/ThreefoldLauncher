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

    /** A foreground: a disc of radius 13 in [ground] (or per quadrant, [quadrants]) with [mark] in the middle square, clear around it. */
    private fun plate(ground: Int, mark: Int, quadrants: IntArray? = null): IntArray = IntArray(size * size) { i ->
        val x = i % size - size / 2 + 0.5f
        val y = i / size - size / 2 + 0.5f
        when {
            x * x + y * y > 13f * 13f -> clear
            quadrants == null && x in -6f..6f && y in -6f..6f -> mark
            quadrants != null -> quadrants[(if (x < 0) 0 else 1) + (if (y < 0) 0 else 2)]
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
    fun `a foreground plate with a mark of another brightness gives the mark, not the plate`() {
        val red = 0xFFD93025.toInt()
        assertGlyphIsTheMark(MonoGlyph.derive(icon(white, white), foreground = plate(red, white)))
    }

    @Test
    fun `a many-coloured foreground keeps its outline rather than a fragment`() {
        val greys = intArrayOf(0xFF1E1E1E.toInt(), 0xFF646464.toInt(), 0xFFAAAAAA.toInt(), 0xFFF0F0F0.toInt())
        val mask = checkNotNull(MonoGlyph.derive(icon(white, white), foreground = plate(0, 0, greys)))
        // Every quadrant of the plate is in the glyph, and nothing outside it.
        listOf(14 to 14, 25 to 14, 14 to 25, 25 to 25).forEach { (x, y) -> assertEquals(255, alphaAt(mask, x, y)) }
        assertEquals(0, alphaAt(mask, size / 2, 4))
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
    fun `a full icon of equal blocks in different brightnesses has no glyph, not a fragment`() {
        val blocks = intArrayOf(0xFFF25022.toInt(), 0xFF7FBA00.toInt(), 0xFF00A4EF.toInt(), 0xFFFFB900.toInt())
        val full = IntArray(size * size) { blocks[(if (it % size < size / 2) 0 else 1) + (if (it / size < size / 2) 0 else 2)] }
        assertNull(MonoGlyph.derive(full))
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

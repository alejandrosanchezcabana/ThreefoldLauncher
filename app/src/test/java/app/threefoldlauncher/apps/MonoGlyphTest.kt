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

    /** Whether (x, y), from the centre, is on a plus 12 wide with arms 4 thick: a mark, not a plate. */
    private fun onPlus(x: Float, y: Float) = (x in -6f..6f && y in -2f..2f) || (x in -2f..2f && y in -6f..6f)

    /** A [size]² icon: [ground] in a circle of [radius] (filling the square by default), [mark] on a centred plus, clear outside. */
    private fun icon(ground: Int, mark: Int, radius: Float = size / 2f): IntArray = IntArray(size * size) { i ->
        val x = i % size - size / 2 + 0.5f
        val y = i / size - size / 2 + 0.5f
        when {
            x * x + y * y > radius * radius -> clear
            onPlus(x, y) -> mark
            else -> ground
        }
    }

    /** A plus in a different colour per quadrant, clear around it. */
    private fun colouredPlus(quadrants: IntArray): IntArray = IntArray(size * size) { i ->
        val x = i % size - size / 2 + 0.5f
        val y = i / size - size / 2 + 0.5f
        if (onPlus(x, y)) quadrants[(if (x < 0) 0 else 1) + (if (y < 0) 0 else 2)] else clear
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
        assertGlyphIsTheMark(MonoGlyph.derive(icon(white, white), foreground = icon(red, white, radius = 13f)))
    }

    @Test
    fun `a many-coloured foreground keeps its outline rather than a fragment`() {
        val greys = intArrayOf(0xFF1E1E1E.toInt(), 0xFF646464.toInt(), 0xFFAAAAAA.toInt(), 0xFFF0F0F0.toInt())
        val mask = checkNotNull(MonoGlyph.derive(icon(white, white), foreground = colouredPlus(greys)))
        // Every arm of the plus is in the glyph, and nothing off it.
        listOf(15 to 20, 24 to 19, 20 to 15, 19 to 24).forEach { (x, y) -> assertEquals(255, alphaAt(mask, x, y)) }
        assertEquals(0, alphaAt(mask, 15, 15))
        assertEquals(0, alphaAt(mask, size / 2, 4))
    }

    @Test
    fun `a foreground mark mostly in one brightness keeps its outline, not just the part that differs`() {
        // No plate behind it: the main brightness is the mark itself, not a background to drop.
        val parts = intArrayOf(white, white, white, 0xFF202124.toInt())
        val mask = checkNotNull(MonoGlyph.derive(icon(blue, blue), foreground = colouredPlus(parts)))
        listOf(15 to 20, 24 to 19, 20 to 15, 19 to 24).forEach { (x, y) -> assertEquals(255, alphaAt(mask, x, y)) }
        assertEquals(0, alphaAt(mask, 15, 15))
    }

    @Test
    fun `a legacy logo on nothing keeps its outline too`() {
        val parts = intArrayOf(white, white, white, 0xFF202124.toInt())
        val mask = checkNotNull(MonoGlyph.derive(colouredPlus(parts)))
        listOf(15 to 20, 24 to 19, 20 to 15, 19 to 24).forEach { (x, y) -> assertEquals(255, alphaAt(mask, x, y)) }
        assertEquals(0, alphaAt(mask, 15, 15))
    }

    @Test
    fun `a square icon's corners around its plate aren't part of the glyph`() {
        // A blue disc with a white plus, on a white square rather than on nothing.
        val square = icon(blue, white).map { if (it == clear) white else it }.toIntArray()
        assertGlyphIsTheMark(MonoGlyph.derive(square))
    }

    @Test
    fun `a plate's soft shadow isn't part of the glyph`() {
        val shadow = 0x3C000000
        val plate = icon(blue, white, radius = 16f)
        val shadowed = icon(shadow, shadow, radius = 18f).mapIndexed { i, it -> if (plate[i] != clear) plate[i] else it }
        val mask = checkNotNull(MonoGlyph.derive(shadowed.toIntArray()))
        assertGlyphIsTheMark(mask)
        assertEquals(0, alphaAt(mask, size / 2, 3))
    }

    @Test
    fun `a bare mark's soft shadow isn't part of its outline, but its smooth edge is`() {
        val shadow = 0x3C000000
        val mark = icon(clear, white)
        val shadowed = icon(shadow, shadow, radius = 12f).mapIndexed { i, it -> if (mark[i] != clear) mark[i] else it }.toIntArray()
        listOf(MonoGlyph.derive(shadowed), MonoGlyph.derive(icon(blue, white), foreground = shadowed)).forEach { mask ->
            checkNotNull(mask)
            assertEquals(255, alphaAt(mask, size / 2, size / 2))
            // Away from the plus, then right against the end of its arm.
            assertEquals(0, alphaAt(mask, 13, 13))
            assertEquals(0x3C, alphaAt(mask, size / 2, 13))
        }
    }

    @Test
    fun `a mark joined to a square icon's corners gives no glyph, not what's left of it`() {
        // A white bar across the disc runs into the white around it; the separate L below would be left alone.
        val disc = icon(blue, blue, radius = 19f)
        val full = IntArray(size * size) { i ->
            val x = i % size
            val y = i / size
            val ground = disc[i]
            if (ground == clear || y in 18..21 || (x in 16..18 && y in 25..32) || (x in 16..23 && y in 30..32)) white else ground
        }
        assertNull(MonoGlyph.derive(full))
    }

    @Test
    fun `a mark reaching the edge of a round icon stays in the glyph`() {
        // Outside the disc is clear, not a corner to drop with what touches it.
        val cross = icon(blue, blue).mapIndexed { i, it -> if (it != clear && (i / size in 18..21 || i % size in 18..21)) white else it }
        val mask = checkNotNull(MonoGlyph.derive(cross.toIntArray()))
        assertEquals(255, alphaAt(mask, 1, size / 2))
        assertEquals(255, alphaAt(mask, size / 2, size / 2))
    }

    @Test
    fun `a foreground plate with no readable mark gives no glyph, not a filled disc`() {
        // Same brightness mark, or none: the outline would be a plain disc, which reads as disabled.
        val sameLuma = icon(0xFFFF0000.toInt(), 0xFF004C00.toInt(), radius = 13f)
        assertNull(MonoGlyph.derive(icon(white, white), foreground = sameLuma))
        assertNull(MonoGlyph.derive(icon(white, white), foreground = icon(blue, blue, radius = 13f)))
    }

    @Test
    fun `a disc that stands out from its ground is a plate, not a glyph`() {
        // A light disc on a dark square: clear contrast, but a filled disc all the same.
        val full = IntArray(size * size) { i ->
            val x = i % size - size / 2 + 0.5f
            val y = i / size - size / 2 + 0.5f
            if (x * x + y * y <= 8f * 8f) white else 0xFF202124.toInt()
        }
        assertNull(MonoGlyph.derive(full))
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

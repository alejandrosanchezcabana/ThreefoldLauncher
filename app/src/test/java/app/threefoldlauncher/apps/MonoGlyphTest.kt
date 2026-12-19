package app.threefoldlauncher.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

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
    fun `a small foreground is used as a silhouette, even in a colour close to its ground`() {
        // Cream on white is too close for contrast to tell them apart; the layer's outline still shows.
        val cream = 0xFFFFF8E1.toInt()
        assertNull(MonoGlyph.derive(icon(white, cream)))
        assertGlyphIsTheMark(MonoGlyph.derive(icon(white, cream), foreground = icon(clear, cream)))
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
        // A mark in nearly the same colour, or none: the outline would be a plain disc, which reads as disabled.
        val faint = icon(blue, 0xFF1A6BD8.toInt(), radius = 13f)
        assertNull(MonoGlyph.derive(icon(white, white), foreground = faint))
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
    fun `a mark that differs from its ground only in hue becomes the glyph`() {
        // Pure red and a green of the same luma, as a whole icon and as a foreground plate.
        val red = 0xFFFF0000.toInt()
        val green = 0xFF004C00.toInt()
        assertGlyphIsTheMark(MonoGlyph.derive(icon(red, green)))
        assertGlyphIsTheMark(MonoGlyph.derive(icon(white, white), foreground = icon(red, green, radius = 13f)))
        assertGlyphIsTheMark(MonoGlyph.derive(icon(yellow, white)))
    }

    @Test
    fun `a solid letter keeps its outline though it fills its box like a plate`() {
        // An N, as bold as Netflix's: two stems and a wide diagonal, over 75% of its 12 × 20 box.
        val red = 0xFFE50914.toInt()
        val letter = IntArray(size * size) { i ->
            val x = i % size - 14
            val y = i / size - 10
            val diagonal = x - (y * 8 / 19)
            if (x in 0..11 && y in 0..19 && (x < 4 || x > 7 || diagonal in 0..3)) red else clear
        }
        assertTrue(letter.count { it == red } >= 0.75 * 12 * 20)
        val black = 0xFF000000.toInt()
        val full = icon(black, black).mapIndexed { i, it -> if (letter[i] == red) red else it }.toIntArray()
        val mask = checkNotNull(MonoGlyph.derive(full, foreground = letter))
        letter.indices.forEach { assertEquals(if (letter[it] == red) 255 else 0, mask[it] ushr 24) }
    }

    @Test
    fun `a mark split between the two layers is kept whole`() {
        // A frame on the background layer around a plus on the foreground, like a shield behind a tick.
        val ground = framed(blue, white)
        val front = icon(clear, white)
        val mask = checkNotNull(MonoGlyph.derive(over(ground, front), front, ground))
        assertGlyphIsTheMark(mask)
        assertEquals(255, alphaAt(mask, 10, 20))
        assertEquals(0, alphaAt(mask, 13, 13))
    }

    /** [front]'s opaque pixels over [ground]. */
    private fun over(ground: IntArray, front: IntArray) = ground.mapIndexed { i, it -> if (front[i] != clear) front[i] else it }.toIntArray()

    /** A [ground] disc with a frame on it, around where the plus goes. */
    private fun framed(ground: Int, frame: Int) = icon(ground, ground).mapIndexed { i, it ->
        val x = i % size
        val y = i / size
        if (x in 10..29 && y in 10..29 && (x !in 12..27 || y !in 12..27)) frame else it
    }.toIntArray()

    @Test
    fun `a mark the whole icon doesn't show clearly comes from the foreground`() {
        // The plus is nearly its ground's blue: read from the whole icon, only the frame would show.
        val ground = framed(blue, white)
        val front = icon(clear, 0xFF2A7DE8.toInt())
        val mask = checkNotNull(MonoGlyph.derive(over(ground, front), front, ground))
        assertGlyphIsTheMark(mask)
        assertEquals(0, alphaAt(mask, 10, 20))
    }

    @Test
    fun `a mark in front of a solid shape isn't lost in it`() {
        // A black plus on a bigger, thicker blue one, on white: both stand out from the white, as one blob.
        val ground = icon(white, white).mapIndexed { i, it ->
            val x = i % size
            val y = i / size
            if ((x in 6..33 && y in 14..25) || (x in 14..25 && y in 6..33)) blue else it
        }.toIntArray()
        val front = icon(clear, 0xFF000000.toInt())
        val mask = checkNotNull(MonoGlyph.derive(over(ground, front), front, ground))
        assertGlyphIsTheMark(mask)
        assertEquals(0, alphaAt(mask, 8, 20))
    }

    @Test
    fun `an accent in front of the background layer's mark doesn't replace it`() {
        // Inside the frame: a small dot that shows on the ground or hardly does, tiny or not, and a tiny star.
        val ground = framed(white, 0xFF000000.toInt())
        val shapes = listOf<(Int, Int) -> Boolean>(
            { x, y -> x in 20..23 && y in 20..23 },
            { x, y -> x in 20..25 && y in 20..25 },
            { x, y -> (x in 19..23 && y == 21) || (x == 21 && y in 19..23) },
        )
        listOf(0xFFD93025.toInt(), yellow).forEach { accent ->
            shapes.forEach { inside ->
                val front = IntArray(size * size) { i -> if (inside(i % size, i / size)) accent else clear }
                val mask = checkNotNull(MonoGlyph.derive(over(ground, front), front, ground))
                assertEquals(255, alphaAt(mask, 10, 20))
                assertEquals(0, alphaAt(mask, 15, 15))
            }
        }
    }

    @Test
    fun `an accent in front of a picture that reaches the icon's edge doesn't replace it`() {
        // Hills along the bottom of the background layer, with a tiny sun or star in front.
        val ground = icon(white, white).mapIndexed { i, it -> if (it != clear && i / size > 20 + abs(i % size - 20) / 2) 0xFF202124.toInt() else it }.toIntArray()
        val shapes = listOf<(Int, Int) -> Boolean>(
            { x, y -> x in 26..29 && y in 8..11 },
            { x, y -> (x in 25..29 && y == 10) || (x == 27 && y in 8..12) },
        )
        shapes.forEach { inside ->
            val front = IntArray(size * size) { i -> if (inside(i % size, i / size)) 0xFFD93025.toInt() else clear }
            val mask = checkNotNull(MonoGlyph.derive(over(ground, front), front, ground))
            assertEquals(255, alphaAt(mask, 20, 30))
            assertEquals(0, alphaAt(mask, 15, 10))
        }
    }

    @Test
    fun `a glow on the background layer isn't part of the mark in front of it`() {
        // Light fading out beside the plus, on a dark ground: clear of the edge, but with no edge of its own.
        val ground = icon(clear, clear).indices.map { i ->
            val x = i % size - size / 2 + 0.5f
            val y = i / size - size / 2 + 0.5f
            val light = 16 + (88 - 7 * (abs(x - 8.5f) + abs(y + 8.5f))).toInt().coerceAtLeast(0)
            if (x * x + y * y > size * size / 4) clear else (0xFF shl 24) or (light shl 16) or (light shl 8) or light
        }.toIntArray()
        val front = icon(clear, white)
        val mask = checkNotNull(MonoGlyph.derive(over(ground, front), front, ground))
        assertGlyphIsTheMark(mask)
        assertEquals(0, alphaAt(mask, 28, 11))
    }

    @Test
    fun `a thin foreground mark is still the glyph`() {
        // A hairline plus, under 2% of the icon.
        val thin = IntArray(size * size) { i ->
            val x = i % size
            val y = i / size
            if ((y == 20 && x in 15..25) || (x == 20 && y in 15..25)) white else clear
        }
        val mask = checkNotNull(MonoGlyph.derive(icon(blue, blue), foreground = thin))
        thin.indices.forEach { assertEquals(if (thin[it] == white) 255 else 0, mask[it] ushr 24) }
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

    /** A disc shaded from [top] to [bottom], with [mark] (if any) on a centred plus. */
    private fun shaded(top: Int, bottom: Int, mark: Int? = null): IntArray = icon(white, mark ?: white).mapIndexed { i, it ->
        val x = i % size - size / 2 + 0.5f
        val y = i / size - size / 2 + 0.5f
        fun channel(shift: Int): Int {
            val from = top shr shift and 0xFF
            val to = bottom shr shift and 0xFF
            return (from + (to - from) * (i / size) / (size - 1)) shl shift
        }
        if (it == clear || (mark != null && onPlus(x, y))) it else (0xFF shl 24) or channel(16) or channel(8) or channel(0)
    }.toIntArray()

    @Test
    fun `one end of a coloured gradient isn't a mark, alone or beside one`() {
        // Gradients mild enough that over half of each is near one colour.
        val gradients = listOf(0xFFFC466B.toInt() to 0xFF3F5EFB.toInt(), 0xFF42A5F5.toInt() to 0xFF0D47A1.toInt(), 0xFFBA68C8.toInt() to 0xFF4A148C.toInt())
        gradients.forEach { (top, bottom) ->
            assertNull(MonoGlyph.derive(shaded(top, bottom)))
            // Over it, a foreground mark comes through alone.
            assertGlyphIsTheMark(MonoGlyph.derive(shaded(top, bottom, mark = white), icon(clear, white), shaded(top, bottom)))
        }
        // On one layer the mark can't be told from a band that wide: no glyph rather than both.
        assertNull(MonoGlyph.derive(shaded(0xFFBA68C8.toInt(), 0xFF4A148C.toInt(), mark = white)))
    }

    @Test
    fun `a two-tone background isn't part of the mark in front of it`() {
        // Split along a diagonal, the darker part the smaller one.
        val ground = icon(blue, blue).mapIndexed { i, it -> if (it != clear && i % size + i / size > 44) 0xFF0D2F6B.toInt() else it }.toIntArray()
        val front = icon(clear, white)
        val mask = checkNotNull(MonoGlyph.derive(over(ground, front), front, ground))
        assertGlyphIsTheMark(mask)
        assertEquals(0, alphaAt(mask, 30, 30))
    }

    @Test
    fun `a themed layer left as a solid block is blank, a drawing isn't`() {
        val shape = icon(white, white)
        fun square(width: Int) = IntArray(size * size) { i -> if (abs(i % size - 19.5f) < width / 2f && abs(i / size - 19.5f) < width / 2f) white else clear }
        assertTrue(MonoGlyph.isBlank(shape, shape))
        assertTrue(MonoGlyph.isBlank(square(20), shape))
        assertFalse(MonoGlyph.isBlank(icon(clear, white), shape))
        // A solid disc can be the mark itself, and so can a block with something cut out of it.
        assertFalse(MonoGlyph.isBlank(icon(white, white, radius = 10f), shape))
        assertFalse(MonoGlyph.isBlank(icon(white, clear), shape))
    }

    @Test
    fun `a solid themed layer is blank with smoothed edges or see-through, and so is an empty one`() {
        val shape = icon(white, white)
        fun white(alpha: Int) = (alpha shl 24) or 0xFFFFFF
        // A square of [alpha], 20 wide, with a border of [edge] around it.
        fun square(alpha: Int, edge: Int) = IntArray(size * size) { i ->
            val out = maxOf(abs(i % size - 19.5f), abs(i / size - 19.5f))
            if (out < 10) white(alpha) else if (out < 11) white(edge) else clear
        }
        assertTrue(MonoGlyph.isBlank(square(alpha = 255, edge = 130), shape))
        assertTrue(MonoGlyph.isBlank(square(alpha = 255, edge = 120), shape))
        assertTrue(MonoGlyph.isBlank(square(alpha = 150, edge = 0), shape))
        assertTrue(MonoGlyph.isBlank(square(alpha = 100, edge = 0), shape))
        assertTrue(MonoGlyph.isBlank(square(alpha = 60, edge = 0), shape))
        assertTrue(MonoGlyph.isBlank(IntArray(size * size), shape))
        // Rounded corners, 7 of its 28 wide.
        val rounded = IntArray(size * size) { i ->
            val x = maxOf(abs(i % size - 19.5f) - 7f, 0f)
            val y = maxOf(abs(i / size - 19.5f) - 7f, 0f)
            if (hypot(x, y) < 7f) white else clear
        }
        assertTrue(MonoGlyph.isBlank(rounded, shape))
        // A drawing in shades of one block, as Samsung's own icons do.
        listOf(150, 100, 76).forEach { pale ->
            val shaded = square(alpha = pale, edge = 0).mapIndexed { i, it -> if (i % size < 20 && it != clear) white else it }.toIntArray()
            assertFalse("$pale", MonoGlyph.isBlank(shaded, shape))
        }
        // A thin ring cut out of a full plate, its smoothed sides half there.
        val ring = shape.mapIndexed { i, it ->
            val off = abs(hypot(i % size - 19.5f, i / size - 19.5f) - 5f)
            if (off < 0.5f) clear else if (off < 1.2f) white(120) else it
        }.toIntArray()
        assertFalse(MonoGlyph.isBlank(ring, shape))
    }

    @Test
    fun `a shaded mark that brightness only sees in parts is found by colour`() {
        // A purple cross on black, shaded in soft stripes: brightness shows only the lighter ones.
        val black = 0xFF000000.toInt()
        val full = icon(black, black).mapIndexed { i, it ->
            val x = i % size
            val y = i / size
            val shade = 100 + 8 * abs((x + y) % 24 - 12)
            if (it != clear && ((x in 16..23 && y in 5..34) || (y in 16..23 && x in 5..34))) (0xFF shl 24) or (shade shl 16) or shade else it
        }.toIntArray()
        val mask = checkNotNull(MonoGlyph.derive(full, foreground = full))
        listOf(20 to 7, 20 to 20, 20 to 32, 7 to 20, 32 to 20).forEach { (x, y) -> assertEquals("$x, $y", 255, alphaAt(mask, x, y)) }
        assertEquals(0, alphaAt(mask, 10, 10))
    }

    @Test
    fun `nothing to read gives nothing`() {
        assertNull(MonoGlyph.derive(IntArray(size * size)))
    }
}

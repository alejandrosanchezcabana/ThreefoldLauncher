package app.threefoldlauncher.apps

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Derives a one-colour glyph for an app icon that has no monochrome layer (#189), so Mono can draw
 * it like a themed icon instead of greying out the whole icon, which reads as a disabled grey disc.
 *
 * Works on unpremultiplied ARGB pixels, as `Bitmap.getPixels` returns them, and returns a mask: white
 * pixels whose alpha is the glyph, for the caller to tint. Two ways, tried in order:
 *
 * 1. **Foreground.** An adaptive icon's [foreground] that covers well under the icon's shape is
 *    drawn apart from its background. When the background layer carries part of the mark too (a
 *    shield behind a tick), the glyph is read from the whole icon, as in 2, so no part is lost,
 *    unless the foreground would be lost in it.
 *    When the foreground is a filled shape carrying a mark, like a coloured disc with a letter on it,
 *    that mark is the glyph. Otherwise the foreground's own outline is, as a themed icon's would be,
 *    even when its parts differ in colour.
 * 2. **Contrast.** Otherwise (a legacy icon, or a foreground that is a full picture), when one
 *    brightness holds most of the [full] icon, it is the background, and pixels clearly lighter or
 *    darker than it are the glyph, less the corners around a plate that doesn't fill its square. When
 *    brightness shows no crisp mark, the same goes for colour, for a mark that is only a change of hue,
 *    as long as it has a crisp edge: one end of a gradient isn't a mark.
 *    A legacy icon that is no plate, such as a bare logo on nothing, gives its outline, as in 1.
 *
 * Returns null when neither shows a clear glyph (nothing stands out, most of the icon does, or what
 * stands out is a plain plate such as a filled disc, which would read as a disabled icon), so the
 * caller draws its fallback ([Monogram]).
 */
object MonoGlyph {

    /** [full] and an adaptive icon's two layers are the same size; [full]'s opaque pixels are the icon's shape. */
    fun derive(full: IntArray, foreground: IntArray? = null, background: IntArray? = null): IntArray? {
        val shapeArea = full.count(::covered)
        if (shapeArea == 0) return null
        if (foreground != null) {
            val cover = foreground.count(::covered).toFloat() / shapeArea
            if (cover > MAX_GLYPH) return markOn(full)
            // One this small may be an accent on the background's picture, so the whole icon comes first.
            if (cover < MIN_GLYPH) return markOn(full) ?: if (cover >= MIN_FOREGROUND) markOrOutline(foreground) else null
            val mark = markOrOutline(foreground)
            if (background != null && carriesMark(background)) {
                val whole = markOn(full)
                if (whole != null && (mark == null || shows(whole, mark))) return whole
            }
            return mark
        }
        return markOrOutline(full)
    }

    /**
     * Whether a themed-icon [layer] has no drawing on it: nothing but faint pixels, or a solid block
     * that fills its own box, or as much of it as the icon's [shape] leaves, where the app left its
     * background in. A block with a second shade, or a line cut out of it, is a drawing.
     */
    fun isBlank(layer: IntArray, shape: IntArray): Boolean {
        val side = size(layer)
        val seen = layer.indices.filter { alpha(layer[it]) >= PALE }
        if (seen.isEmpty()) return true
        // Inside the box and the shape, clear of their smoothed edges and the box's corners, which may be
        // rounded, a solid block is all one alpha.
        val columns = seen.minOf { it % side } + 1 until seen.maxOf { it % side }
        val rows = seen.minOf { it / side } + 1 until seen.maxOf { it / side }
        fun IntRange.nearEnd(i: Int) = minOf(i - first, last - i) < CORNER * (last - first)
        val inner = rows.flatMap { y -> columns.filterNot { x -> rows.nearEnd(y) && columns.nearEnd(x) }.map { x -> y * side + x } }.filter { i ->
            (-1..1).all { dy -> (-1..1).all { dx -> covered(shape[i + dy * side + dx]) } }
        }.map { alpha(layer[it]) }
        val solid = inner.maxOrNull() ?: return false
        return inner.count { it > solid - SHADE } >= BLANK_FILL * inner.size
    }

    /**
     * The mark on [layer] when it is filled like a plate and carries one, otherwise its own outline:
     * only a filled shape's main colour is a background, a mark's is the mark itself. Null for a plate
     * with no mark on it.
     */
    private fun markOrOutline(layer: IntArray): IntArray? {
        val side = size(layer)
        val outline = outline(layer)
        if (!isFilled(outline, side)) return outline
        return markOn(layer) ?: outline.takeUnless { isPlate(it, side) }
    }

    /**
     * Whether an icon's [background] layer carries part of its mark, not just decoration: a shape of
     * its own, clear of the icon's edge (which a two-tone split or a band reaches) and crisp (which a
     * gradient or a glow isn't).
     */
    private fun carriesMark(background: IntArray): Boolean {
        val mark = markOn(background) ?: return false
        val side = size(background)
        fun inside(x: Int, y: Int) = x in 0 until side && y in 0 until side && covered(background[y * side + x])
        val reachesEdge = mark.indices.any { i ->
            val x = i % side
            val y = i / side
            alpha(mark[i]) > 0 && !(inside(x - 1, y) && inside(x + 1, y) && inside(x, y - 1) && inside(x, y + 1))
        }
        return !reachesEdge && isCrisp(mark, background)
    }

    /**
     * Whether [mark] ends in a clear step of colour in [picture] along most of its edge, as a drawn
     * shape does. Faint parts count, so a gradient's haze beside a mark shows too. The end of a smooth
     * gradient stands out from its middle too, but with no step.
     */
    private fun isCrisp(mark: IntArray, picture: IntArray): Boolean {
        val side = size(mark)
        var edge = 0
        var crisp = 0
        // Each pair of neighbours with the edge between them, compared one pixel further out on each
        // side, past the smoothing, where the icon reaches that far.
        fun compare(position: Int, i: Int, step: Int) {
            if (position == side - 1 || (alpha(mark[i]) > 0) == (alpha(mark[i + step]) > 0)) return
            if (!covered(picture[i]) || !covered(picture[i + step])) return
            val before = if (position > 0 && covered(picture[i - step])) i - step else i
            val after = if (position < side - 2 && covered(picture[i + 2 * step])) i + 2 * step else i + step
            edge++
            if (distance(picture[before], picture[after]) >= CRISP_STEP) crisp++
        }
        mark.indices.forEach { i ->
            compare(i % side, i, 1)
            compare(i / side, i, side)
        }
        return edge > 0 && crisp >= CRISP_EDGE * edge
    }

    private fun distance(a: Int, b: Int): Float =
        distance((red(a) - red(b)).toFloat(), (green(a) - green(b)).toFloat(), (blue(a) - blue(b)).toFloat())

    /** How far apart two colours are, from their channels' differences; two greys are as far apart as their brightnesses. */
    private fun distance(red: Float, green: Float, blue: Float): Float = sqrt((red * red + green * green + blue * blue) / 3)

    /**
     * Whether [part] can be seen in [glyph]: nearly all of it is there, and most of its edge is an edge
     * of [glyph] too, so it isn't lost in a solid shape behind it.
     */
    private fun shows(glyph: IntArray, part: IntArray): Boolean {
        val side = size(part)
        var ink = 0
        var kept = 0
        var edge = 0
        var seen = 0
        part.indices.forEach { i ->
            if (!covered(part[i])) return@forEach
            ink++
            if (covered(glyph[i])) kept++
            fun look(position: Int, step: Int, direction: Int) {
                // The next pixel out, and the one after it, past the smoothing.
                val next = position + direction
                if (next !in 0 until side || covered(part[i + direction * step])) return
                val past = if (next + direction in 0 until side) i + 2 * direction * step else i + direction * step
                edge++
                if (!covered(glyph[i + direction * step]) || !covered(glyph[past])) seen++
            }
            look(i % side, 1, 1)
            look(i % side, 1, -1)
            look(i / side, side, 1)
            look(i / side, side, -1)
        }
        return kept >= MOST * ink && seen >= EDGE_SEEN * edge
    }

    /** [layer]'s shape, without faint pixels such as a soft shadow's, except at its edge, where they smooth it. */
    private fun outline(layer: IntArray): IntArray {
        val side = size(layer)
        fun atEdge(i: Int): Boolean {
            val rows = maxOf(i / side - 1, 0)..minOf(i / side + 1, side - 1)
            val columns = maxOf(i % side - 1, 0)..minOf(i % side + 1, side - 1)
            return rows.any { y -> columns.any { x -> covered(layer[y * side + x]) } }
        }
        return IntArray(layer.size) { mask(if (covered(layer[it]) || atEdge(it)) alpha(layer[it]) else 0) }
    }

    /** The side of a square icon of [pixels]. */
    private fun size(pixels: IntArray): Int = sqrt(pixels.size.toDouble()).toInt()

    /** Whether [mask] fills most of its bounding box: a disc fills about 79%; letters, gears and other marks far less. */
    private fun isFilled(mask: IntArray, side: Int): Boolean {
        val box = boxArea(edges(mask, side))
        return box > 0 && ink(mask) >= PLATE_FILL * box
    }

    /** The area of the box around [edges]; 0 when there are none. */
    private fun boxArea(edges: List<Pair<Int, Int>>): Int {
        if (edges.isEmpty()) return 0
        val width = edges.maxOf { it.first } - edges.minOf { it.first }
        return width * (edges.maxOf { it.second } - edges.minOf { it.second })
    }

    /**
     * Whether [mask] is a plate, not a mark: filled, and with no notches, like a disc or a rounded
     * square. A solid mark such as a bold N can fill its bounding box too, but not its convex hull.
     */
    private fun isPlate(mask: IntArray, side: Int): Boolean =
        isFilled(mask, side) && ink(mask) >= PLATE_HULL_FILL * hullArea(edges(mask, side))

    private fun ink(mask: IntArray): Double = mask.sumOf { alpha(it) / 255.0 }

    /** The outer corners of the first and last covered pixels in each row of [mask]. */
    private fun edges(mask: IntArray, side: Int): List<Pair<Int, Int>> = (0 until side).flatMap { y ->
        val columns = (0 until side).filter { x -> covered(mask[y * side + x]) }
        if (columns.isEmpty()) return@flatMap emptyList()
        listOf(columns.first() to y, columns.first() to y + 1, columns.last() + 1 to y, columns.last() + 1 to y + 1)
    }

    /** The area of the convex hull of [points] (Andrew's monotone chain). */
    private fun hullArea(points: List<Pair<Int, Int>>): Double {
        val sorted = points.distinct().sortedWith(compareBy({ it.first }, { it.second }))
        fun cross(o: Pair<Int, Int>, a: Pair<Int, Int>, b: Pair<Int, Int>) =
            (a.first - o.first) * (b.second - o.second) - (a.second - o.second) * (b.first - o.first)
        fun chain(ordered: List<Pair<Int, Int>>): List<Pair<Int, Int>> {
            val chain = ArrayList<Pair<Int, Int>>()
            ordered.forEach { point ->
                while (chain.size >= 2 && cross(chain[chain.size - 2], chain.last(), point) <= 0) chain.removeAt(chain.lastIndex)
                chain.add(point)
            }
            return chain.dropLast(1)
        }
        val hull = chain(sorted) + chain(sorted.asReversed())
        return abs(hull.indices.sumOf { i ->
            val next = hull[(i + 1) % hull.size]
            hull[i].first * next.second - next.first * hull[i].second
        }) / 2.0
    }

    /**
     * The mark on [picture]'s background: by brightness, or when that shows none, or only shaded parts
     * of one, by colour.
     */
    private fun markOn(picture: IntArray): IntArray? {
        val mark = byBrightness(picture)
        if (mark != null && isCrisp(mark, picture)) return mark
        return byColour(picture) ?: mark
    }

    /** The pixels of [picture] clearly lighter or darker than its most common brightness. */
    private fun byBrightness(picture: IntArray): IntArray? {
        val opaque = picture.filter(::covered)
        if (opaque.isEmpty()) return null
        // The background is the brightness band most pixels fall in; its mean is the reference.
        val background = opaque.groupBy(::band).values.maxBy { it.size }
        if (background.size < BACKGROUND_MIN * opaque.size) return null
        val reference = background.map(::luminance).average().toFloat()
        return standingOut(picture) { abs(luminance(it) - reference) }
    }

    /** The pixels of [picture] clearly apart from its most common colour, so a change of hue alone shows too. */
    private fun byColour(picture: IntArray): IntArray? {
        val opaque = picture.filter(::covered)
        if (opaque.isEmpty()) return null
        // The background is the block of similar colours most pixels fall in; its mean is the reference.
        val background = opaque.groupBy(::block).values.maxBy { it.size }
        val red = background.map(::red).average().toFloat()
        val green = background.map(::green).average().toFloat()
        val blue = background.map(::blue).average().toFloat()
        fun fromBackground(argb: Int) = distance(red(argb) - red, green(argb) - green, blue(argb) - blue)
        if (opaque.count { fromBackground(it) < SOFT_FROM } < BACKGROUND_MIN * opaque.size) return null
        return standingOut(picture, ::fromBackground)?.takeIf { isCrisp(it, picture) }
    }

    /** The pixels of [picture] at a clear [distance] from its background, or null when they aren't a clear mark. */
    private fun standingOut(picture: IntArray, distance: (Int) -> Float): IntArray? {
        val side = size(picture)
        // Faint pixels, such as a plate's soft shadow, aren't part of the mark.
        val strength = FloatArray(picture.size) { if (covered(picture[it])) strength(distance(picture[it])) else 0f }
        if (!clearCorners(strength, side)) return null
        val glyph = strength.sumOf { it.toDouble() } / picture.count(::covered)
        if (glyph < MIN_GLYPH || glyph > MAX_GLYPH) return null
        return IntArray(picture.size) { mask((alpha(picture[it]) * strength[it]).toInt()) }.takeUnless { isPlate(it, side) }
    }

    /**
     * When all four corners of the square stand out from the background, they are what shows around a
     * plate (a rounded square on white, say), not part of its mark: clears them and all they touch.
     * False when that reaches the middle half of the square: the mark itself runs into the corners, and
     * whatever is left would be a fragment of it.
     */
    private fun clearCorners(strength: FloatArray, side: Int): Boolean {
        val corners = listOf(0, side - 1, side * (side - 1), side * side - 1)
        if (corners.any { strength[it] == 0f }) return true
        val middle = side / 4 until side - side / 4
        val pending = ArrayDeque<Int>()
        fun clear(i: Int) {
            if (strength[i] > 0f) {
                strength[i] = 0f
                pending.add(i)
            }
        }
        corners.forEach(::clear)
        while (pending.isNotEmpty()) {
            val i = pending.removeLast()
            if (i % side in middle && i / side in middle) return false
            if (i % side > 0) clear(i - 1)
            if (i % side < side - 1) clear(i + 1)
            if (i >= side) clear(i - side)
            if (i < side * (side - 1)) clear(i + side)
        }
        return true
    }

    /** 0 for a pixel near the background, 1 for one clearly apart, smooth between so edges stay anti-aliased. */
    private fun strength(distance: Float): Float =
        ((distance - SOFT_FROM) / (SOFT_TO - SOFT_FROM)).coerceIn(0f, 1f)

    /** Rec. 709 luma on the 0–255 channel values. */
    private fun luminance(argb: Int): Float = 0.2126f * red(argb) + 0.7152f * green(argb) + 0.0722f * blue(argb)

    private fun band(argb: Int): Int = (luminance(argb) * BANDS / 256f).toInt().coerceIn(0, BANDS - 1)

    private fun red(argb: Int): Int = argb shr 16 and 0xFF

    private fun green(argb: Int): Int = argb shr 8 and 0xFF

    private fun blue(argb: Int): Int = argb and 0xFF

    /** The block of similar colours [argb] falls in: its channels, cut to their top 3 bits. */
    private fun block(argb: Int): Int = argb and 0xE0E0E0

    private fun alpha(argb: Int): Int = argb ushr 24

    private fun covered(argb: Int): Boolean = alpha(argb) >= HALF

    private fun mask(alpha: Int): Int = (alpha.coerceIn(0, 255) shl 24) or 0xFFFFFF

    private const val HALF = 128
    private const val BANDS = 16

    /**
     * One brightness or colour must hold this much of a picture for it to count as a background carrying a
     * mark; otherwise a many-coloured logo would give a fragment of itself (a foreground keeps its
     * outline instead, a full icon gets the fallback).
     */
    private const val BACKGROUND_MIN = 0.5f

    /** The glyph's share of the icon (or a foreground's of the shape) must fall between these, or it isn't a clear mark. */
    private const val MIN_GLYPH = 0.02f
    private const val MAX_GLYPH = 0.6f

    /** When the whole icon shows no mark, a foreground may be this thin one, such as a name in fine script. */
    private const val MIN_FOREGROUND = 0.005f

    /** The colour step (0–255) across a drawn shape's edge, and how much of its edge must have it. */
    private const val CRISP_STEP = 24f
    private const val CRISP_EDGE = 0.8f

    /** How much of a foreground's mark the whole icon's glyph must have to stand in for it. */
    private const val MOST = 0.9f

    /** How much of that mark's edge must still be an edge in the whole icon's glyph. */
    private const val EDGE_SEEN = 0.75f

    /** A glyph filling this much of its bounding box, and this much of its convex hull, is a plate (a disc fills 79% and all). */
    private const val PLATE_FILL = 0.75
    private const val PLATE_HULL_FILL = 0.9

    /** A themed-icon layer with one alpha over this much of its box, less its corners, is a solid block. */
    private const val BLANK_FILL = 0.99

    /** How much of each side of that box is left out at each corner; a disc's gaps reach well past it. */
    private const val CORNER = 0.15

    /** Below this alpha (0–255), a themed-icon layer's pixels are too faint to count. */
    private const val PALE = 64

    /** Alphas (0–255) this far apart are two shades of a themed-icon layer. */
    private const val SHADE = 24

    /** Distances in brightness or colour (0–255) over which a pixel goes from background to glyph. */
    private const val SOFT_FROM = 40f
    private const val SOFT_TO = 72f
}

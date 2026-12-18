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
 *    drawn apart from its background. If it is a plate (a filled shape, see [isPlate]), like a
 *    coloured disc with a letter on it, the mark on it is the glyph. Otherwise its own outline is, as
 *    a themed icon's would be, even when parts of it differ in brightness.
 * 2. **Luminance.** Otherwise (a legacy icon, or a foreground that is a full picture), when one
 *    brightness holds most of the [full] icon, it is the background, and pixels clearly lighter or
 *    darker than it are the glyph, less the corners around a plate that doesn't fill its square.
 *    A legacy icon that is no plate, such as a bare logo on nothing, gives its outline, as in 1.
 *
 * Returns null when neither shows a clear glyph (nothing stands out, most of the icon does, or what
 * stands out is a plain plate such as a filled disc, which would read as a disabled icon), so the
 * caller keeps its fallback.
 */
object MonoGlyph {

    /** [full] and [foreground] are the same size; [full]'s opaque pixels are the icon's shape. */
    fun derive(full: IntArray, foreground: IntArray? = null): IntArray? {
        val shapeArea = full.count(::covered)
        if (shapeArea == 0) return null
        if (foreground != null) {
            val cover = foreground.count(::covered).toFloat() / shapeArea
            if (cover >= MIN_GLYPH && cover <= MAX_GLYPH) {
                return markOrOutline(foreground)
            }
            return byLuminance(full)
        }
        return markOrOutline(full)
    }

    /**
     * The mark on [layer] when it is a plate, otherwise its own outline: only a plate's main
     * brightness is a background, a mark's is the mark itself.
     */
    private fun markOrOutline(layer: IntArray): IntArray? {
        val outline = outline(layer)
        return if (isPlate(outline, size(layer))) byLuminance(layer) else outline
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

    /**
     * Whether [mask] fills most of its own bounding box, like a filled disc or rounded square: a
     * plate, not a mark. A disc fills about 79% of its box; letters, gears and other marks far less.
     */
    private fun isPlate(mask: IntArray, side: Int): Boolean {
        var left = side
        var top = side
        var right = -1
        var bottom = -1
        var ink = 0.0
        mask.forEachIndexed { i, argb ->
            ink += alpha(argb) / 255.0
            if (covered(argb)) {
                val x = i % side
                val y = i / side
                left = minOf(left, x); right = maxOf(right, x)
                top = minOf(top, y); bottom = maxOf(bottom, y)
            }
        }
        if (right < 0) return false
        return ink / ((right - left + 1) * (bottom - top + 1)) >= PLATE_FILL
    }

    /**
     * The pixels of [full] clearly lighter or darker than its most common brightness. Null when that
     * brightness holds under [BACKGROUND_MIN] of the opaque pixels, or the glyph isn't a clear mark.
     */
    private fun byLuminance(full: IntArray): IntArray? {
        val opaque = full.filter(::covered)
        if (opaque.isEmpty()) return null
        // The background is the brightness band most pixels fall in; its mean is the reference.
        val bands = IntArray(BANDS)
        opaque.forEach { bands[band(it)]++ }
        val background = bands.indices.maxBy { bands[it] }
        if (bands[background] < BACKGROUND_MIN * opaque.size) return null
        val reference = opaque.filter { band(it) == background }.map(::luminance).average().toFloat()
        // Faint pixels, such as a plate's soft shadow, aren't part of the mark.
        val strength = FloatArray(full.size) { if (covered(full[it])) strength(abs(luminance(full[it]) - reference)) else 0f }
        if (!clearCorners(strength, size(full))) return null
        val glyph = full.indices.filter { covered(full[it]) }.sumOf { strength[it].toDouble() } / opaque.size
        if (glyph < MIN_GLYPH || glyph > MAX_GLYPH) return null
        return IntArray(full.size) { mask((alpha(full[it]) * strength[it]).toInt()) }.takeUnless { isPlate(it, size(full)) }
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

    /** 0 for a pixel near the background's brightness, 1 for one clearly apart, smooth between so edges stay anti-aliased. */
    private fun strength(difference: Float): Float =
        ((difference - SOFT_FROM) / (SOFT_TO - SOFT_FROM)).coerceIn(0f, 1f)

    /** Rec. 709 luma on the 0–255 channel values. */
    private fun luminance(argb: Int): Float =
        0.2126f * (argb shr 16 and 0xFF) + 0.7152f * (argb shr 8 and 0xFF) + 0.0722f * (argb and 0xFF)

    private fun band(argb: Int): Int = (luminance(argb) * BANDS / 256f).toInt().coerceIn(0, BANDS - 1)

    private fun alpha(argb: Int): Int = argb ushr 24

    private fun covered(argb: Int): Boolean = alpha(argb) >= HALF

    private fun mask(alpha: Int): Int = (alpha.coerceIn(0, 255) shl 24) or 0xFFFFFF

    private const val HALF = 128
    private const val BANDS = 16

    /**
     * One brightness must hold this much of a picture for it to count as a background carrying a
     * mark; otherwise a many-coloured logo would give a fragment of itself (a foreground keeps its
     * outline instead, a full icon its greyed fallback).
     */
    private const val BACKGROUND_MIN = 0.5f

    /** The glyph's share of the icon (or a foreground's of the shape) must fall between these, or it isn't a clear mark. */
    private const val MIN_GLYPH = 0.02f
    private const val MAX_GLYPH = 0.6f

    /** A glyph filling this much of its bounding box or more is a plate (a disc fills 79%). */
    private const val PLATE_FILL = 0.75

    /** Brightness differences (0–255) over which a pixel goes from background to glyph. */
    private const val SOFT_FROM = 40f
    private const val SOFT_TO = 72f
}

package app.threefoldlauncher.apps

import kotlin.math.abs

/**
 * Derives a one-colour glyph for an app icon that has no monochrome layer (#189), so Mono can draw
 * it like a themed icon instead of greying out the whole icon, which reads as a disabled grey disc.
 *
 * Works on unpremultiplied ARGB pixels, as `Bitmap.getPixels` returns them, and returns a mask: white
 * pixels whose alpha is the glyph, for the caller to tint. Two ways, tried in order:
 *
 * 1. **Silhouette.** An adaptive icon's [foreground] that covers well under the icon's shape is
 *    drawn apart from its background, so its own outline is the glyph, as a themed icon's would be.
 * 2. **Luminance.** Otherwise (a legacy icon, or a foreground that is a full picture), the [full]
 *    icon's most common brightness is taken as its background, and pixels clearly lighter or darker
 *    than it are the glyph.
 *
 * Returns null when neither shows a clear glyph (nothing stands out, or most of the icon does), so
 * the caller keeps its fallback.
 */
object MonoGlyph {

    /** [full] and [foreground] are the same size; [full]'s opaque pixels are the icon's shape. */
    fun derive(full: IntArray, foreground: IntArray? = null): IntArray? {
        val shapeArea = full.count(::covered)
        if (shapeArea == 0) return null
        if (foreground != null) {
            val cover = foreground.count(::covered).toFloat() / shapeArea
            if (cover >= MIN_GLYPH && cover < SILHOUETTE_MAX) return IntArray(foreground.size) { mask(alpha(foreground[it])) }
        }
        return byLuminance(full)
    }

    private fun byLuminance(full: IntArray): IntArray? {
        val opaque = full.filter(::covered)
        if (opaque.isEmpty()) return null
        // The background is the brightness band most pixels fall in; its mean is the reference.
        val bands = IntArray(BANDS)
        opaque.forEach { bands[band(it)]++ }
        val background = bands.indices.maxBy { bands[it] }
        val reference = opaque.filter { band(it) == background }.map(::luminance).average().toFloat()
        val strength = FloatArray(full.size) { strength(abs(luminance(full[it]) - reference)) }
        val glyph = full.indices.filter { covered(full[it]) }.sumOf { strength[it].toDouble() } / opaque.size
        if (glyph < MIN_GLYPH || glyph > MAX_GLYPH) return null
        return IntArray(full.size) { mask((alpha(full[it]) * strength[it]).toInt()) }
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

    /** A layer covering this much of the shape or more is a full picture, not a glyph. */
    internal const val SILHOUETTE_MAX = 0.7f

    /** The glyph's share of the icon must fall between these, or it isn't a clear mark. */
    internal const val MIN_GLYPH = 0.02f
    internal const val MAX_GLYPH = 0.6f

    /** Brightness differences (0–255) over which a pixel goes from background to glyph. */
    private const val SOFT_FROM = 40f
    private const val SOFT_TO = 72f
}

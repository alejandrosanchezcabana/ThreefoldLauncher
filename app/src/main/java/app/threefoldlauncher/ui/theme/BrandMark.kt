package app.threefoldlauncher.ui.theme

/**
 * The three-panel mark's geometry (docs/DESIGN.md § Name and mark), in dp of the app icon's 108dp
 * canvas: the original mark's shape (8dp panels, 5dp gaps, 20dp and 30dp tall, 3dp corners, a 2dp
 * dot 4dp below) scaled by 1.25 (#190, #235). The icon's vector drawables and docs/icon.svg are
 * written from it (`BrandMarkTest` checks they match), and the Signal wallpaper (at poster
 * size) and About draw it with [layout].
 */
object BrandMark {
    const val PANEL_WIDTH = 10f
    const val CENTRE_HEIGHT = 37.5f
    const val SIDE_HEIGHT = 25f
    const val PANEL_GAP = 6.25f
    const val CORNER = 3.75f
    const val DOT_RADIUS = 2.5f
    const val DOT_GAP = 5f
    const val SIDE_ALPHA = .55f

    /** Panels side to side: 42.5dp. */
    const val WIDTH = 3 * PANEL_WIDTH + 2 * PANEL_GAP

    /** The centre panel's top to the dot's bottom: 47.5dp. */
    const val HEIGHT = CENTRE_HEIGHT + DOT_GAP + 2 * DOT_RADIUS

    data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float)

    /** The mark's shapes: the panels (sides empty when left out), their [corner] radius, and the dot. */
    data class Shapes(
        val centre: Box,
        val sides: List<Box>,
        val corner: Float,
        val dotX: Float,
        val dotY: Float,
        val dotRadius: Float,
    )

    /** The mark centred on ([cx], [cy]) at [scale] pixels per icon dp, with or without its side panels. */
    fun layout(cx: Float, cy: Float, scale: Float, withSides: Boolean = true): Shapes {
        val top = cy - HEIGHT * scale / 2
        val half = PANEL_WIDTH * scale / 2
        val centre = Box(cx - half, top, cx + half, top + CENTRE_HEIGHT * scale)
        val sideTop = top + (CENTRE_HEIGHT - SIDE_HEIGHT) / 2 * scale
        val step = (PANEL_WIDTH + PANEL_GAP) * scale
        val sides = if (!withSides) emptyList() else listOf(-1, 1).map { dir ->
            val x = cx + dir * step
            Box(x - half, sideTop, x + half, sideTop + SIDE_HEIGHT * scale)
        }
        return Shapes(centre, sides, CORNER * scale, cx, centre.bottom + (DOT_GAP + DOT_RADIUS) * scale, DOT_RADIUS * scale)
    }
}

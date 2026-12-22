package app.threefoldlauncher.wallpaper

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import app.threefoldlauncher.ui.theme.LocalLightWallpaper
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * A subtle fade behind the status bar, in a deeper shade of the wallpaper's own colour (#270). [color] is
 * opaque ARGB, and [alpha] its strength at the very top of the screen.
 *
 * On Samsung phones the status bar can keep white icons over a light wallpaper after a swipe home, though the
 * launcher's window asks for dark ones, and the launcher can't tell when that happens. So there it draws this
 * whenever it asks for dark icons: white ones then get [WHITE_CONTRAST], unless that would cost the dark ones
 * their [DARK_CONTRAST].
 */
data class StatusBarFade(val color: Int, val alpha: Float) {

    companion object {
        /** White icons' contrast on the fade. Under 3:1 on purpose: more would show as a band across the wallpaper. */
        const val WHITE_CONTRAST = 2.2

        /** The least the fade leaves One UI's dark icons, which come first: they're what shows when nothing goes wrong. */
        const val DARK_CONTRAST = 3.0
        const val DARK_ICONS = 0xFF444444.toInt()

        /** Where the fade starts to weaken, where it ends, and the middle of the icons, in status bar heights. */
        private const val START = .13f
        const val END = 1.54f
        const val ICONS = .57f

        /** Pale wallpapers have little chroma, so the shade's saturation is a multiple of theirs. */
        private const val SATURATION_GAIN = 8f
        private const val MAX_SATURATION = .85f
        private const val SHADE_VALUE = .45f

        const val WHITE = 0xFFFFFFFF.toInt()

        /** Only One UI is known to draw white icons where dark ones were asked for. */
        fun neededOn(manufacturer: String): Boolean = manufacturer.equals("samsung", ignoreCase = true)

        /**
         * The fade to draw, or null when none is needed: another maker's phone, light icons ([darkIcons] false),
         * or a picture that's dark enough for white icons already, or has a part too dark to darken further.
         * - [primary]: the wallpaper's main colour as Android reports it, if it does. It gives the hue.
         * - [lightest] and [darkest]: what's behind the bar, as far as the launcher knows; white when it doesn't,
         *   so an unknown picture gets enough.
         */
        fun of(manufacturer: String, darkIcons: Boolean, primary: Int?, lightest: Int = WHITE, darkest: Int = lightest): StatusBarFade? {
            if (!darkIcons || !neededOn(manufacturer)) return null
            val shade = shade(primary ?: WHITE)
            val atIcons = strength(ICONS)
            val steps = (0..100).map { it / 100f }
            val enough = steps.firstOrNull { whiteContrast(mix(lightest, shade, it * atIcons)) >= WHITE_CONTRAST } ?: 1f
            val most = steps.lastOrNull { darkContrast(mix(darkest, shade, it * atIcons)) >= DARK_CONTRAST } ?: 0f
            val alpha = min(enough, most)
            return if (alpha == 0f) null else StatusBarFade(shade, alpha)
        }

        /** How strong the fade is, from 1 to 0, at [y] status bar heights from the top: a smooth curve, with no edge. */
        fun strength(y: Float): Float {
            val t = ((y - START) / (END - START)).coerceIn(0f, 1f)
            return 1 - t * t * (3 - 2 * t)
        }

        fun whiteContrast(argb: Int): Double = WallpaperBands.contrast(1.0, WallpaperBands.luminance(argb))

        fun darkContrast(argb: Int): Double = WallpaperBands.contrast(WallpaperBands.luminance(argb), WallpaperBands.luminance(DARK_ICONS))

        /** [over] on top of [ground] at [alpha], as the screen blends them. */
        fun mix(ground: Int, over: Int, alpha: Float): Int {
            fun channel(shift: Int): Int {
                val a = ground shr shift and 0xFF
                val b = over shr shift and 0xFF
                return (a + (b - a) * alpha).roundToInt() shl shift
            }
            return (0xFF shl 24) or channel(16) or channel(8) or channel(0)
        }

        /** A deep, richer shade with [argb]'s hue; a neutral one for a grey or white wallpaper. */
        private fun shade(argb: Int): Int {
            val rgb = listOf(16, 8, 0).map { (argb shr it and 0xFF) / 255f }
            val high = max(rgb[0], max(rgb[1], rgb[2]))
            val chroma = high - min(rgb[0], min(rgb[1], rgb[2]))
            val saturation = if (high == 0f) 0f else min(MAX_SATURATION, chroma / high * SATURATION_GAIN)
            // Each channel keeps its place between the lowest and the highest, which is what holds the hue.
            val (r, g, b) = rgb.map { c ->
                val below = if (chroma == 0f) 0f else (high - c) / chroma
                (SHADE_VALUE * (1 - saturation * below) * 255).roundToInt()
            }
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        /** The grey with this relative luminance. */
        fun grey(luminance: Float): Int {
            val l = luminance.toDouble().coerceIn(0.0, 1.0)
            val c = if (l <= .0031308) l * 12.92 else 1.055 * l.pow(1 / 2.4) - .055
            val v = (c * 255).roundToInt().coerceIn(0, 255)
            return (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
    }
}

/** The fade behind the status bar, when it needs one ([StatusBarFade]). Not static: it can change mid-swipe, and only the layer reads it. */
val LocalStatusBarFade = compositionLocalOf<StatusBarFade?> { null }

/**
 * Draws [LocalStatusBarFade], if any, over the wallpaper. It goes behind the pages, so it never covers their text.
 * [newsAmount] is how far News is in (0 = none, 1 = full): under light text its scrim is black ([WallpaperBlur]),
 * which does the fade's job, so the fade leaves as that comes in. Both together would be too dark for dark icons.
 * A new strength eases in: News's no-blur scrim changes what's behind the bar halfway through a swipe.
 */
@Composable
fun StatusBarFadeLayer(newsAmount: () -> Float, modifier: Modifier = Modifier) {
    val fade = LocalStatusBarFade.current
    val strength = animateFloatAsState(fade?.alpha ?: 0f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "status bar fade")
    // The last colour stays while a fade that's no longer needed eases out.
    val lastColor = remember { mutableIntStateOf(StatusBarFade.WHITE) }
    SideEffect { if (fade != null) lastColor.intValue = fade.color }
    val statusBars = WindowInsets.statusBars
    val darkScrim = !LocalLightWallpaper.current
    Canvas(modifier.fillMaxSize()) {
        // None in a window away from the top of the screen, such as the lower half of a split one.
        val height = statusBars.getTop(this) * StatusBarFade.END
        if (height <= 0f) return@Canvas
        val alpha = strength.value * if (darkScrim) 1 - newsAmount().coerceIn(0f, 1f) else 1f
        if (alpha <= 0f) return@Canvas
        val color = Color(fade?.color ?: lastColor.intValue)
        val stops = Array(STOPS + 1) {
            val at = it / STOPS.toFloat()
            at to color.copy(alpha = alpha * StatusBarFade.strength(at * StatusBarFade.END))
        }
        drawRect(Brush.verticalGradient(*stops, endY = height), size = Size(size.width, height))
    }
}

/** Enough straight pieces for the curve to look smooth. */
private const val STOPS = 12

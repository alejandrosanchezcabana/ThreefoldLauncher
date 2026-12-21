package app.threefoldlauncher.apps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

/**
 * An icon ready to draw. A [mask] is a one-colour shape for the caller to tint; otherwise it's the full icon.
 * A mask's work-profile [badge], if any, is kept apart so it can be drawn on top untinted.
 */
class AppIcon(val bitmap: ImageBitmap, val mask: Boolean, val badge: ImageBitmap? = null)

/**
 * Loads app icons off the main thread and keeps the recent ones in memory, in colour or mono, at
 * [sizePx] (read for each icon, so a new font size gets icons rendered at its size).
 */
class IconCache(context: Context, private val sizePx: () -> Int) {

    private val densityDpi = context.resources.displayMetrics.densityDpi
    private val packageManager = context.applicationContext.packageManager
    private val resources = context.applicationContext.resources
    private val cache = LruCache<String, AppIcon>(MAX_ICONS)

    /** Bumped on every eviction so a load that started before it doesn't re-cache a stale icon. */
    private val generation = AtomicInteger()

    fun peek(app: IconSource, mono: Boolean): AppIcon? = cache.get(cacheKey(app, mono, sizePx()))

    suspend fun load(app: IconSource, mono: Boolean): AppIcon {
        val size = sizePx()
        val key = cacheKey(app, mono, size)
        return cache.get(key) ?: withContext(Dispatchers.Default) {
            val startedAt = generation.get()
            render(app, mono, size).also { if (generation.get() == startedAt) cache.put(key, it) }
        }
    }

    /** Drops cached icons of [packageName] so an updated app shows its new icon. */
    fun evict(packageName: String) {
        generation.incrementAndGet()
        cache.snapshot().keys
            .filter { it.substringAfter('|').substringAfter('/').startsWith("$packageName/") }
            .forEach { cache.remove(it) }
    }

    /**
     * Mono uses the app's themed-icon layer (the monochrome layer of its adaptive icon), shaped like
     * the other icons and kept as a mask. Apps without one, or whose layer is empty or a solid block, get a glyph derived from their icon
     * ([MonoGlyph], #189), and when none can be derived, their initial in an outline of the icon
     * shape (#252): never a greyed-out icon, which reads as disabled.
     */
    private fun render(app: IconSource, mono: Boolean, sizePx: Int): AppIcon {
        if (mono) {
            val icon = app.icon(packageManager, densityDpi)
            val adaptive = icon as? AdaptiveIconDrawable
            val monochrome = adaptive?.monochrome
            val themed = monochrome?.let { themedMask(adaptive, it, sizePx) }
            val mask = themed ?: derivedMonoMask(icon, sizePx) ?: monogramMask(app.label, sizePx)
            return AppIcon(mask.asImageBitmap(), mask = true, badge = badge(app, sizePx))
        }
        return AppIcon(app.badgedIcon(packageManager, densityDpi).toBitmap(sizePx, sizePx).asImageBitmap(), mask = false)
    }

    /** The work-profile (or Private Space) badge alone, on a transparent icon-sized square; null for personal apps. */
    private fun badge(app: IconSource, sizePx: Int): ImageBitmap? {
        // Immutable, so a badge can't be drawn into it in place: a badged user always gets a new drawable
        // back, and the same one back reliably means no badge.
        val blank = BitmapDrawable(resources, createBitmap(sizePx, sizePx).copy(Bitmap.Config.ARGB_8888, false))
        val badged = packageManager.getUserBadgedIcon(blank, app.user)
        return if (badged === blank) null else badged.toBitmap(sizePx, sizePx).asImageBitmap()
    }

    // The size leads the key, so evict() still finds the package after the first '|'.
    private fun cacheKey(app: IconSource, mono: Boolean, size: Int) = "$size/" + (if (mono) "mono|" else "colour|") + app.key +
        // Its initial may be drawn, and the label changes with the phone's language.
        (if (mono) "|${app.label}" else "")

    private companion object {
        const val MAX_ICONS = 300
    }
}

/** [adaptive]'s [monochrome] layer as a mask, or null when it is empty or a solid block, with no drawing on it. */
internal fun themedMask(adaptive: AdaptiveIconDrawable, monochrome: Drawable, sizePx: Int): Bitmap? {
    val shape = layerOnly(adaptive, ColorDrawable(Color.BLACK), sizePx).pixels()
    return layerOnly(adaptive, monochrome, sizePx).takeUnless { MonoGlyph.isBlank(it.pixels(), shape) }
}

/**
 * A Mono mask for an icon with no usable monochrome layer: [MonoGlyph] run on its pixels, or null when no
 * clear glyph shows (or the pixels can't be read).
 */
internal fun derivedMonoMask(icon: Drawable, sizePx: Int): Bitmap? = runCatching {
    val full = icon.toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).pixels()
    val adaptive = icon as? AdaptiveIconDrawable
    val foreground = adaptive?.foreground?.let { layerOnly(adaptive, it, sizePx).pixels() }
    val background = adaptive?.background?.let { layerOnly(adaptive, it, sizePx).pixels() }
    MonoGlyph.derive(full, foreground, background)
        ?.let { Bitmap.createBitmap(it, sizePx, sizePx, Bitmap.Config.ARGB_8888) }
}.getOrNull()

/**
 * The Mono mask for an icon that gives no glyph: the [label]'s initial ([Monogram]) inside an outline
 * of the system's icon shape, a line drawing like the glyphs around it.
 */
internal fun monogramMask(label: String, sizePx: Int): Bitmap {
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = sizePx * MONOGRAM_STROKE
    }
    // As large as the marks in themed icons, not the full plate, so it doesn't outweigh its neighbours.
    val inset = (sizePx * MONOGRAM_INSET).roundToInt()
    val shape = AdaptiveIconDrawable(null, null).apply { setBounds(inset, inset, sizePx - inset, sizePx - inset) }
    canvas.drawPath(shape.iconMask, paint)

    val letter = Monogram.of(label)
    paint.style = Paint.Style.FILL
    paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    paint.textSize = sizePx * MONOGRAM_TEXT
    // Centred on its ink, not its line, and kept inside the outline in scripts with wide letters.
    val ink = Rect()
    paint.getTextBounds(letter, 0, letter.length, ink)
    val room = sizePx * MONOGRAM_ROOM
    val longest = maxOf(ink.width(), ink.height())
    if (longest > room) {
        paint.textSize *= room / longest
        paint.getTextBounds(letter, 0, letter.length, ink)
    }
    canvas.drawText(letter, sizePx / 2f - ink.exactCenterX(), sizePx / 2f - ink.exactCenterY(), paint)
    return bitmap
}

/** The monogram's measures, as shares of the icon's size. */
private const val MONOGRAM_INSET = 0.14f
private const val MONOGRAM_STROKE = 0.055f
private const val MONOGRAM_TEXT = 0.5f
private const val MONOGRAM_ROOM = 0.44f

/**
 * Draws one [layer] of [adaptive] the way an adaptive icon draws its layers (a quarter of the size
 * beyond each edge, clipped to the icon shape), but on a transparent bitmap. Wrapping it in a new
 * AdaptiveIconDrawable instead would paint its layers over black, leaving an opaque square.
 */
private fun layerOnly(adaptive: AdaptiveIconDrawable, layer: Drawable, sizePx: Int): Bitmap {
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    // Once bounds are set, the icon mask path is in their space (and stays there even after they're
    // reset to empty, as toBitmap does), so set them here rather than scale the 100 × 100 path.
    adaptive.setBounds(0, 0, sizePx, sizePx)
    canvas.clipPath(adaptive.iconMask)
    val inset = sizePx / 4
    layer.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
    layer.draw(canvas)
    return bitmap
}

private fun Bitmap.pixels(): IntArray = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }


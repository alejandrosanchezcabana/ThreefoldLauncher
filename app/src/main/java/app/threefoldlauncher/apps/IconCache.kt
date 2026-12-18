package app.threefoldlauncher.apps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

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

    fun peek(app: AppInfo, mono: Boolean): AppIcon? = cache.get(cacheKey(app, mono, sizePx()))

    suspend fun load(app: AppInfo, mono: Boolean): AppIcon {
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
     * the other icons and kept as a mask. Apps without one get a glyph derived from their icon
     * ([MonoGlyph], #189); only when none can be derived do they fall back to their full icon, which
     * the caller greys out.
     */
    private fun render(app: AppInfo, mono: Boolean, sizePx: Int): AppIcon {
        if (mono) {
            val icon = app.info.getIcon(densityDpi)
            val adaptive = icon as? AdaptiveIconDrawable
            val monochrome = adaptive?.monochrome
            val mask = if (monochrome != null) layerOnly(adaptive, monochrome, sizePx) else derivedMonoMask(icon, sizePx)
            if (mask != null) return AppIcon(mask.asImageBitmap(), mask = true, badge = badge(app, sizePx))
        }
        return AppIcon(app.info.getBadgedIcon(densityDpi).toBitmap(sizePx, sizePx).asImageBitmap(), mask = false)
    }

    /** The work-profile (or Private Space) badge alone, on a transparent icon-sized square; null for personal apps. */
    private fun badge(app: AppInfo, sizePx: Int): ImageBitmap? {
        // Immutable, so a badge can't be drawn into it in place: a badged user always gets a new drawable
        // back, and the same one back reliably means no badge.
        val blank = BitmapDrawable(resources, createBitmap(sizePx, sizePx).copy(Bitmap.Config.ARGB_8888, false))
        val badged = packageManager.getUserBadgedIcon(blank, app.user)
        return if (badged === blank) null else badged.toBitmap(sizePx, sizePx).asImageBitmap()
    }

    // The size leads the key, so evict() still finds the package after the first '|'.
    private fun cacheKey(app: AppInfo, mono: Boolean, size: Int) = "$size/" + (if (mono) "mono|" else "colour|") + app.key

    private companion object {
        const val MAX_ICONS = 300
    }
}

/**
 * A Mono mask for an icon with no monochrome layer: [MonoGlyph] run on its pixels, or null when no
 * clear glyph shows (or the pixels can't be read).
 */
internal fun derivedMonoMask(icon: Drawable, sizePx: Int): Bitmap? = runCatching {
    val full = icon.toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).pixels()
    val foreground = (icon as? AdaptiveIconDrawable)?.let { adaptive ->
        adaptive.foreground?.let { layerOnly(adaptive, it, sizePx).pixels() }
    }
    MonoGlyph.derive(full, foreground)
        ?.let { Bitmap.createBitmap(it, sizePx, sizePx, Bitmap.Config.ARGB_8888) }
}.getOrNull()

/**
 * Draws one [layer] of [adaptive] the way an adaptive icon draws its layers (a quarter of the size
 * beyond each edge, clipped to the icon shape), but on a transparent bitmap. Wrapping it in a new
 * AdaptiveIconDrawable instead would paint its layers over black, leaving an opaque square.
 */
private fun layerOnly(adaptive: AdaptiveIconDrawable, layer: Drawable, sizePx: Int): Bitmap {
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    // The icon mask path is in a 100 × 100 space.
    val shape = Path(adaptive.iconMask).apply {
        transform(Matrix().apply { setScale(sizePx / MASK_SIZE, sizePx / MASK_SIZE) })
    }
    canvas.clipPath(shape)
    val inset = sizePx / 4
    layer.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
    layer.draw(canvas)
    return bitmap
}

private fun Bitmap.pixels(): IntArray = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

private const val MASK_SIZE = 100f

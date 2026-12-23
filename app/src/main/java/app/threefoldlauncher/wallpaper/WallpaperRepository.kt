package app.threefoldlauncher.wallpaper

import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.net.Uri
import android.util.Log
import android.view.Display
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import app.threefoldlauncher.R
import app.threefoldlauncher.wallpaper.ShownWallpaper.Choice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

/** Where a wallpaper goes: [WallpaperManager.FLAG_SYSTEM], [WallpaperManager.FLAG_LOCK] or both. */
enum class WallpaperTarget(val flags: Int) {
    Home(WallpaperManager.FLAG_SYSTEM),
    Lock(WallpaperManager.FLAG_LOCK),
    Both(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
}

/** Renders and applies wallpapers: the bundled designs, or a picture the user picked. */
class WallpaperRepository(context: Context) {

    private val appContext = context.applicationContext
    private val manager = WallpaperManager.getInstance(appContext)
    private val store = WallpaperStore(appContext)

    /** A small rendering of [design] for the picker, [width] pixels wide in the screen's proportions. */
    suspend fun thumbnail(design: DesignWallpaper, width: Int, night: Boolean): Bitmap = withContext(Dispatchers.Default) {
        val (screenWidth, screenHeight) = screenSize()
        render(design, width, width * screenHeight / screenWidth, night, density() * width / screenWidth)
    }

    /**
     * Sets [design] as a still picture, drawn at the screen's full resolution in the version for the
     * theme that's on now. Returns whether it worked.
     */
    suspend fun apply(design: DesignWallpaper, target: WallpaperTarget): Boolean = told(setStill(design, target, isNight()))

    /** Sets [design] as a still picture in its [night] or day version. Returns whether it worked. */
    private suspend fun setStill(design: DesignWallpaper, target: WallpaperTarget, night: Boolean): Boolean {
        val bitmap = withContext(Dispatchers.Default) {
            val (width, height) = screenSize()
            render(design, width, height, night, density())
        }
        return stillMutex.withLock { setLocked(bitmap, target, design, night) }
    }

    /** Which of the launcher's designs are on the home and lock screens now, for a settings export. */
    suspend fun shown(): ShownWallpaper {
        val (homeId, lockId) = try {
            manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM) to manager.getWallpaperId(WallpaperManager.FLAG_LOCK)
        } catch (e: SecurityException) {
            Log.w(TAG, "Can't read the wallpaper ids", e)
            return ShownWallpaper()
        }
        val home = if (themeWallpaperOn()) {
            Choice.FollowTheme(store.themeDesign.first())
        } else {
            store.stillDesign.first()?.takeIf { it.id == homeId }?.let { Choice.Still(it.design, it.night) }
        }
        val lock = if (lockId < 0) {
            // No picture of its own: it shows the home one.
            Choice.SameAsHome.takeIf { home is Choice.Still }
        } else {
            store.dailyLock.first()?.takeIf { it.drawn?.id == lockId }?.let { Choice.Daily(it.design) }
                ?: store.lockStill.first()?.takeIf { it.id == lockId }?.let { Choice.Still(it.design, it.night) }
        }
        return ShownWallpaper(home, lock)
    }

    /**
     * Puts [shown], from a settings file, on the home and lock screens, and leaves a screen it says nothing about
     * alone. The live wallpaper opens Android's preview, as in [followTheme], unless it's already on. Returns
     * whether it all worked; the caller says so.
     */
    suspend fun show(shown: ShownWallpaper): Boolean {
        // The lock screen first, so the preview comes last.
        val lockDone = when (val lock = shown.lock) {
            is Choice.Daily -> startDailyLock(lock.design)
            is Choice.Still -> setStill(lock.design, WallpaperTarget.Lock, lock.night)
            else -> true
        }
        val homeDone = when (val home = shown.home) {
            is Choice.FollowTheme -> store.setThemeDesign(home.design) && (themeWallpaperOn() || openThemePreview())
            is Choice.Still -> {
                val target = if (shown.lock == Choice.SameAsHome) WallpaperTarget.Both else WallpaperTarget.Home
                setStill(home.design, target, home.night)
            }
            else -> true
        }
        return lockDone && homeDone
    }

    /**
     * Draws the home screen's still design again when the screen has another shape than it was drawn for (a
     * foldable opened or closed), in the version it was set in. A photo keeps Android's own crop, since the
     * launcher doesn't keep the picture. Cheap when there's nothing to do.
     */
    suspend fun redrawStill() {
        stillMutex.withLock {
            val still = store.stillDesign.first() ?: return
            if (screenSize() == still.width to still.height) return
            // While a foldable opens or closes, the screen's size and its resolution can disagree for a moment.
            delay(SCREEN_SETTLE_MS)
            val (width, height) = screenSize()
            if (width == still.width && height == still.height) return
            if (redrawTarget(still) == null) {
                // Another wallpaper has taken its place.
                store.setStillDesign(null)
                return
            }
            val bitmap = withContext(Dispatchers.Default) { render(still.design, width, height, still.night, density()) }
            // Not cancellable: once the picture is set, an unrecorded id would read as someone else's.
            withContext(NonCancellable) { setLocked(bitmap, WallpaperTarget.Home, still.design, still.night, redraws = still) }
        }
    }

    /**
     * Where a redraw of [still] goes, or null when it's no longer the home wallpaper. A lock screen with no
     * picture of its own shows the home one, and keeps doing so.
     */
    private suspend fun redrawTarget(still: StillDesign): WallpaperTarget? = try {
        when {
            manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM) != still.id -> null
            manager.getWallpaperId(WallpaperManager.FLAG_LOCK) < 0 && store.dailyLock.first() == null -> WallpaperTarget.Both
            else -> WallpaperTarget.Home
        }
    } catch (e: SecurityException) {
        Log.w(TAG, "Can't read the wallpaper ids", e)
        null
    }

    /**
     * Shows [design] on the home screen through [ThemeWallpaperService], so it follows dark and light mode.
     * If that live wallpaper is already on, it just switches design. Otherwise Android's own preview opens,
     * since only the user can turn a live wallpaper on.
     */
    suspend fun followTheme(design: DesignWallpaper) {
        if (!store.setThemeDesign(design)) {
            toast(appContext.getString(R.string.wallpaper_failed))
            return
        }
        if (themeWallpaperOn()) {
            toast(appContext.getString(R.string.wallpaper_set))
            return
        }
        if (!openThemePreview()) toast(appContext.getString(R.string.wallpaper_failed))
    }

    /**
     * Offers [design] to a new install, in the same preview as [followTheme]. Nobody asked for it, so nothing
     * is said when it can't open, or when the live wallpaper is already on (the app's data was cleared) and just
     * switches design.
     */
    suspend fun offer(design: DesignWallpaper) {
        if (store.setThemeDesign(design) && !themeWallpaperOn()) openThemePreview()
    }

    private val themeService get() = ComponentName(appContext, ThemeWallpaperService::class.java)

    private fun themeWallpaperOn(): Boolean = manager.wallpaperInfo?.component == themeService

    /** Opens Android's preview of [ThemeWallpaperService]. Returns whether it opened. */
    private fun openThemePreview(): Boolean =
        try {
            appContext.startActivity(
                Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                    .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, themeService)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No live wallpaper preview", e)
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to open the live wallpaper preview", e)
            false
        }

    /**
     * Keeps [design], a daily one, on the lock screen as a still picture of the day ([DailyLock]):
     * draws it now and sets the alarm for midnight. Returns whether it worked.
     */
    suspend fun dailyLock(design: DesignWallpaper): Boolean = told(startDailyLock(design))

    // Under the lock, so a refresh that's about to stop the old choice can't wipe this one.
    private suspend fun startDailyLock(design: DesignWallpaper): Boolean = dailyLockMutex.withLock {
        store.setDailyLock(design) && store.dailyLock.first() != null && refreshDailyLockLocked()
    }

    /**
     * Brings the daily lock picture up to date, if it's on: draws the day again when the date, the theme or
     * the language has changed, turns it off when another picture has taken the lock screen, and sets the
     * next alarm. Cheap when there's nothing to do. Returns false only when drawing or setting the picture
     * failed.
     */
    suspend fun refreshDailyLock(): Boolean = dailyLockMutex.withLock { refreshDailyLockLocked() }

    /** [refreshDailyLock], with [dailyLockMutex] held. */
    private suspend fun refreshDailyLockLocked(): Boolean {
        val state = store.dailyLock.first()
        if (state == null) {
            DailyLockReceiver.cancel(appContext)
            return true
        }
        val lockId = try {
            manager.getWallpaperId(WallpaperManager.FLAG_LOCK)
        } catch (e: SecurityException) {
            Log.w(TAG, "Can't read the lock wallpaper id", e)
            return firstDrawFailed(state)
        }
        val today = LocalDate.now()
        val night = isNight()
        val locale = appContext.resources.configuration.locales[0].toLanguageTag()
        return when (DailyLock.next(state, lockId, today, night, locale)) {
            DailyLock.Action.Stop -> {
                store.setDailyLock(null)
                DailyLockReceiver.cancel(appContext)
                true
            }
            DailyLock.Action.Keep -> {
                DailyLockReceiver.schedule(appContext)
                true
            }
            DailyLock.Action.Draw -> {
                val bitmap = withContext(Dispatchers.Default) {
                    val (width, height) = screenSize()
                    renderLock(state.design, width, height, night, today)
                }
                // Not cancellable: once the picture is set, an unrecorded id would read as another picture
                // taking the lock screen next time and turn it off.
                withContext(NonCancellable) {
                    val id = withContext(Dispatchers.IO) {
                        try {
                            manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK)
                        } catch (e: IOException) {
                            Log.w(TAG, "Couldn't set the lock wallpaper", e)
                            0
                        } catch (e: SecurityException) {
                            Log.w(TAG, "Not allowed to set the lock wallpaper", e)
                            0
                        } finally {
                            bitmap.recycle()
                        }
                    }
                    if (id == 0) return@withContext firstDrawFailed(state)
                    // Unsaved, the old id would turn it off the same way; forgetting what's drawn makes the next
                    // run draw it again instead.
                    if (!store.setDailyLockDrawn(DailyLock.Drawn(id, today, night, locale))) store.setDailyLock(state.design)
                    DailyLockReceiver.schedule(appContext)
                    true
                }
            }
        }
    }

    /**
     * A failed run. If the picture was never set, the choice is undone, so it can't land on the lock screen
     * later over a picture set elsewhere in the meantime; otherwise the next run tries again. Returns false.
     */
    private suspend fun firstDrawFailed(state: DailyLock.State): Boolean {
        if (state.drawn == null) {
            store.setDailyLock(null)
            DailyLockReceiver.cancel(appContext)
        } else {
            DailyLockReceiver.schedule(appContext)
        }
        return false
    }

    /** Sets the picture at [uri], scaled to cover the screen and centre-cropped. Returns whether it worked. */
    suspend fun apply(uri: Uri, target: WallpaperTarget): Boolean {
        val bitmap = withContext(Dispatchers.IO) {
            val (width, height) = screenSize()
            try {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(appContext.contentResolver, uri)) { decoder, info, _ ->
                    val crop = CoverCrop.of(info.size.width, info.size.height, width, height)
                    decoder.setTargetSize(crop.scaledWidth, crop.scaledHeight)
                    decoder.crop = Rect(crop.left, crop.top, crop.left + width, crop.top + height)
                    // WallpaperManager compresses the bitmap, which hardware bitmaps don't allow.
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } catch (e: IOException) {
                Log.w(TAG, "Couldn't read the picture", e)
                null
            } catch (e: SecurityException) {
                Log.w(TAG, "No longer allowed to read the picture", e)
                null
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Unusable picture", e)
                null
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Unusable picture", e)
                null
            }
        }
        if (bitmap == null) {
            toast(appContext.getString(R.string.wallpaper_failed))
            return false
        }
        return told(stillMutex.withLock { setLocked(bitmap, target, design = null, night = false) })
    }

    /** Opens the system's own wallpaper screen, for other live wallpapers and manual cropping. */
    fun openSystemPicker() {
        try {
            appContext.startActivity(Intent(Intent.ACTION_SET_WALLPAPER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No wallpaper picker", e)
            toast(appContext.getString(R.string.cant_open, appContext.getString(R.string.wallpaper_system_picker)))
        } catch (e: SecurityException) {
            Log.w(TAG, "Wallpaper picker not allowed", e)
            toast(appContext.getString(R.string.cant_open, appContext.getString(R.string.wallpaper_system_picker)))
        }
    }

    /** Says in a toast whether setting a wallpaper the user picked worked ([done]), which it returns. */
    private fun told(done: Boolean): Boolean {
        toast(appContext.getString(if (done) R.string.wallpaper_set else R.string.wallpaper_failed))
        return done
    }

    /**
     * Sets [bitmap] for [target], with [stillMutex] held. When it goes on the home screen, it also measures it
     * and stores its bands ([WallpaperStore.stillBands]), holding off the header plate meanwhile
     * ([WallpaperBands.measuring]), and remembers which [design] it is, if any, in its [night] or day version
     * ([WallpaperStore.stillDesign], [WallpaperStore.lightStillId]); on the lock screen, it remembers the design
     * too ([WallpaperStore.lockStill]). When it [redraws] a still, [redrawTarget]
     * decides the target at the last moment, so it can't replace a picture set meanwhile. Returns whether it worked.
     */
    private suspend fun setLocked(
        bitmap: Bitmap,
        target: WallpaperTarget,
        design: DesignWallpaper?,
        night: Boolean,
        redraws: StillDesign? = null,
    ): Boolean {
        val width = bitmap.width
        val height = bitmap.height
        val home = target.flags and WallpaperManager.FLAG_SYSTEM != 0
        val lock = target.flags and WallpaperManager.FLAG_LOCK != 0
        val bands = if (home) withContext(Dispatchers.Default) { measure(bitmap) } else null
        var onLock = lock
        if (home) WallpaperBands.measuring.update { it + 1 }
        return try {
            val setBitmap: suspend (Int) -> Int = { flags ->
                withContext(Dispatchers.IO) {
                    try {
                        manager.setBitmap(bitmap, null, true, flags)
                    } catch (e: IOException) {
                        Log.w(TAG, "Couldn't set the wallpaper", e)
                        0
                    } catch (e: SecurityException) {
                        Log.w(TAG, "Not allowed to set the wallpaper", e)
                        0
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
            // A picture for the lock screen replaces the daily one there. Under the daily lock's mutex, so a
            // refresh drawing at the same moment can't land on top of it; and only once it's set, so a
            // failure leaves the daily picture changing.
            val id = if (redraws != null) {
                dailyLockMutex.withLock {
                    redrawTarget(redraws)?.let {
                        onLock = it == WallpaperTarget.Both
                        setBitmap(it.flags)
                    } ?: 0
                }
            } else if (!lock) {
                setBitmap(target.flags)
            } else {
                dailyLockMutex.withLock {
                    setBitmap(target.flags).also { id ->
                        if (id != 0 && store.dailyLock.first() != null) {
                            store.setDailyLock(null)
                            DailyLockReceiver.cancel(appContext)
                        }
                    }
                }
            }
            if (id != 0 && home) {
                store.setLightStillId(if (design != null && !night) id else null)
                store.setStillDesign(design?.let { StillDesign(id, it, night, width, height) })
                store.setStillBands(id, bands)
            }
            if (id != 0 && onLock) store.setLockStill(design?.let { LockStill(id, it, night) })
            id != 0
        } finally {
            // Also on cancellation or an unexpected error, so the plate is never held off for good.
            if (home) WallpaperBands.measuring.update { it - 1 }
        }
    }

    /** How light [bitmap] (screen-sized) is down its text column, from a small copy. */
    private fun measure(bitmap: Bitmap): WallpaperBands {
        val width = BANDS_WIDTH
        val height = (bitmap.height.toLong() * width / bitmap.width).toInt().coerceAtLeast(1)
        val small = bitmap.scale(width, height)
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        if (small !== bitmap) small.recycle()
        val rtl = appContext.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        return WallpaperBands.measure(pixels, width, height, density() * width / bitmap.width, rtl)
    }

    private fun toast(text: String) {
        Toast.makeText(appContext, text, Toast.LENGTH_SHORT).show()
    }

    /** [design] for the lock screen on [date], drawn in the middle band ([FreeBand.lock]) at full resolution. */
    private fun renderLock(design: DesignWallpaper, width: Int, height: Int, night: Boolean, date: LocalDate): Bitmap {
        val bitmap = createBitmap(width, height)
        val rtl = appContext.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val w = width.toFloat()
        val h = height.toFloat()
        design.draw(Canvas(bitmap), w, h, night, density(), Day.of(appContext, date, rtl), FreeBand.lock(w, h))
        return bitmap
    }

    private fun render(design: DesignWallpaper, width: Int, height: Int, night: Boolean, dp: Float): Bitmap {
        val bitmap = createBitmap(width, height)
        val rtl = appContext.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        design.draw(Canvas(bitmap), width.toFloat(), height.toFloat(), night, dp, Day.of(appContext, rtl = rtl))
        return bitmap
    }

    /**
     * Pixels per dp at the panel's full resolution: the current density, scaled up if the screen
     * runs below that resolution now, since designs are drawn at full resolution. From the display's
     * modes, not the window's size, so split screen and the taskbar don't skew it.
     */
    private fun density(): Float {
        val mode = display().mode
        val current = min(mode.physicalWidth, mode.physicalHeight).coerceAtLeast(1)
        val (width, height) = screenSize()
        return appContext.resources.displayMetrics.density * min(width, height) / current
    }

    private fun isNight(): Boolean =
        appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    /** The screen's width / height held its natural way, the shape the thumbnails and wallpapers are drawn in. */
    fun screenAspect(): Float = screenSize().let { (width, height) -> width.toFloat() / height }

    /**
     * The panel's full resolution, held its natural way (upright for a phone, on its side for many tablets
     * and open foldables), so it doesn't change as the screen turns, only when a foldable opens or closes.
     * The largest supported mode, not the current one, so a design stays sharp if the screen resolution
     * setting is raised later. Which way is natural comes from the screen, not the mode, as a panel can be
     * mounted sideways.
     */
    private fun screenSize(): Pair<Int, Int> {
        val display = display()
        val mode = display.supportedModes.maxByOrNull { it.physicalWidth.toLong() * it.physicalHeight } ?: display.mode
        val bounds = appContext.createWindowContext(display, WindowManager.LayoutParams.TYPE_APPLICATION, null)
            .getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        val turned = display.rotation == Surface.ROTATION_90 || display.rotation == Surface.ROTATION_270
        val short = min(mode.physicalWidth, mode.physicalHeight)
        val long = max(mode.physicalWidth, mode.physicalHeight)
        return if ((bounds.width() > bounds.height()) != turned) long to short else short to long
    }

    private fun display(): Display =
        appContext.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)

    private companion object {
        const val TAG = "WallpaperRepository"
        const val SCREEN_SETTLE_MS = 1_000L

        /** The launcher and the midnight alarm can refresh at once; one draws, the other then keeps it. */
        val dailyLockMutex = Mutex()

        /** A redraw for a new screen shape must not land on top of a wallpaper picked meanwhile. Taken before [dailyLockMutex]. */
        val stillMutex = Mutex()

        /** Width of the copy a wallpaper's bands are measured on: plenty for 32 bands, and fast. */
        const val BANDS_WIDTH = 108
    }
}

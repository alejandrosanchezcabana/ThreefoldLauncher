package app.threefoldlauncher.wallpaper

import android.app.WallpaperManager
import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.threefoldlauncher.MainActivity
import app.threefoldlauncher.ScreenSizeRule
import app.threefoldlauncher.home.WallpaperOfferTakenRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A still design on the home screen follows a foldable's screen as it opens (#192). */
@RunWith(AndroidJUnit4::class)
class RedrawStillTest {

    /** A folded phone; the test opens it. */
    @get:Rule
    val screen = ScreenSizeRule(822, 1594, dpi = 320)

    @get:Rule
    val offerTaken = WallpaperOfferTakenRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val manager = WallpaperManager.getInstance(context)
    private val store = WallpaperStore(context)
    private val repository = WallpaperRepository(context)

    private fun homeId() = manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)

    /** Waits until the app sees the screen at its new shape. */
    private suspend fun waitForShape(wide: Boolean) = withTimeout(10_000) {
        while (repository.screenAspect() > 1 != wide) delay(50)
    }

    @Test
    fun aStillDesignIsDrawnAgainWhenTheScreenOpens() = runBlocking {
        waitForShape(wide = false)
        // On the main thread, like the view model: it shows a toast.
        withContext(Dispatchers.Main) { assertTrue(repository.apply(DesignWallpaper.Ruler, WallpaperTarget.Home)) }
        val folded = store.stillDesign.first()!!
        assertEquals(homeId(), folded.id)
        assertTrue(folded.height > folded.width)

        repository.redrawStill()
        assertEquals("same shape: left alone", folded, store.stillDesign.first())

        screen.set(1682, 1402)
        waitForShape(wide = true)
        repository.redrawStill()
        val open = store.stillDesign.first()!!
        assertTrue(open.width > open.height)
        assertEquals(folded.design, open.design)
        assertEquals(folded.night, open.night)
        assertNotEquals(folded.id, open.id)
        assertEquals(homeId(), open.id)
        assertTrue("the bands were measured again", store.stillBands.first()!!.let { (id, bands) -> id == open.id && bands.aspect!! > 1 })
    }

    /**
     * Both screens upright at one density: Android keeps the activity, so only its configuration callback sees the
     * change. `wm size` leaves the panel's own resolution alone, which is what a still is drawn at, so the record
     * says it was drawn for another panel.
     */
    @Test
    fun theLauncherRedrawsWhenTheScreenOpensInFrontOfIt() = runBlocking {
        waitForShape(wide = false)
        withContext(Dispatchers.Main) { assertTrue(repository.apply(DesignWallpaper.Ruler, WallpaperTarget.Home)) }
        val panel = store.stillDesign.first()!!
        ActivityScenario.launch(MainActivity::class.java).use {
            store.setStillDesign(panel.copy(width = panel.width / 2))
            screen.set(1402, 1682)
            val redrawn = withTimeout(15_000) { store.stillDesign.first { it != null && it.id != panel.id } }!!
            assertEquals(panel.copy(id = homeId()), redrawn)
        }
    }

    @Test
    fun anotherWallpaperIsNeverReplaced() = runBlocking {
        waitForShape(wide = false)
        withContext(Dispatchers.Main) { assertTrue(repository.apply(DesignWallpaper.Ruler, WallpaperTarget.Home)) }
        assertNotNull(store.stillDesign.first())
        // Set elsewhere, so the launcher's record no longer matches.
        InstrumentationRegistry.getInstrumentation().targetContext.resources.openRawResource(android.R.drawable.ic_menu_gallery)
            .use { manager.setStream(it, null, true, WallpaperManager.FLAG_SYSTEM) }
        val other = homeId()

        screen.set(1682, 1402)
        waitForShape(wide = true)
        repository.redrawStill()
        assertEquals(other, homeId())
        assertNull(store.stillDesign.first())
    }
}

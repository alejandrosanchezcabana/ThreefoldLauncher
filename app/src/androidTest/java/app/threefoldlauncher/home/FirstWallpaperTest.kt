package app.threefoldlauncher.home

import android.app.Activity
import android.app.Instrumentation
import android.app.WallpaperManager
import android.content.Context
import android.content.IntentFilter
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.threefoldlauncher.MainActivity
import app.threefoldlauncher.wallpaper.DesignWallpaper
import app.threefoldlauncher.wallpaper.WallpaperStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** A new install opens Android's live wallpaper preview with Yōbi, once (#293). The preview itself is kept from opening. */
@RunWith(AndroidJUnit4::class)
class FirstWallpaperTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val preview = Instrumentation.ActivityMonitor(
        IntentFilter(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER),
        Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null),
        true,
    )

    @Before
    fun watch() = instrumentation.addMonitor(preview)

    @After
    fun unwatch() = instrumentation.removeMonitor(preview)

    @Test
    fun aNewInstallIsOfferedYobiOnce() {
        ActivityScenario.launch(MainActivity::class.java).use { launcher ->
            val deadline = SystemClock.uptimeMillis() + 15_000
            while (preview.hits == 0 && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50)
            assertEquals(1, preview.hits)
            assertEquals(DesignWallpaper.Yobi, runBlocking { WallpaperStore(context).themeDesign.first() })

            launcher.recreate()
            SystemClock.sleep(SETTLE_MS)
        }
        ActivityScenario.launch(MainActivity::class.java).use { SystemClock.sleep(SETTLE_MS) }
        assertEquals("offered once", 1, preview.hits)
    }

    @Test
    fun anUpdateKeepsItsWallpaper() {
        // Favorites from before the checklist: not a new install.
        runBlocking { FirstRunStore(context).sync(hasFavorites = true) }
        ActivityScenario.launch(MainActivity::class.java).use { SystemClock.sleep(SETTLE_MS) }
        assertEquals(0, preview.hits)
        assertEquals(DesignWallpaper.Horizon, runBlocking { WallpaperStore(context).themeDesign.first() })
    }

    private companion object {
        /** Long enough for the offer to have opened, had it been due. */
        const val SETTLE_MS = 2_000L
    }
}

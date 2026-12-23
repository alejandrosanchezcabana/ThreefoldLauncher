package app.threefoldlauncher.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.home.FirstRunStep
import app.threefoldlauncher.home.FirstRunStore
import app.threefoldlauncher.news.FeedList
import app.threefoldlauncher.news.FeedStore
import app.threefoldlauncher.scenes.SceneOverride
import app.threefoldlauncher.scenes.SceneState
import app.threefoldlauncher.scenes.SceneStore
import app.threefoldlauncher.scenes.Scenes
import app.threefoldlauncher.style.ClockStyle
import app.threefoldlauncher.style.IconStyle
import app.threefoldlauncher.style.LookStyle
import app.threefoldlauncher.style.StyleSettings
import app.threefoldlauncher.style.StyleStore
import app.threefoldlauncher.tags.AppTags
import app.threefoldlauncher.tags.TagStore
import app.threefoldlauncher.wallpaper.DailyLock
import app.threefoldlauncher.wallpaper.DesignWallpaper
import app.threefoldlauncher.wallpaper.StillDesign
import app.threefoldlauncher.wallpaper.WallpaperBands
import app.threefoldlauncher.wallpaper.WallpaperStore
import app.threefoldlauncher.widgets.AddTarget
import app.threefoldlauncher.widgets.CellWidth
import app.threefoldlauncher.widgets.RowHeight
import app.threefoldlauncher.widgets.WidgetLayout
import app.threefoldlauncher.widgets.WidgetRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Each store on the device: fresh-install defaults, and that every edit is saved and read back the
 * way the pure logic (tested on the JVM) says. A new store instance shares the process's DataStore,
 * so reading through one checks the store's own encoding and decoding, not a read from the file
 * after a restart. The orchestrator clears the app's data before each test, so each one starts
 * from a fresh install.
 */
@RunWith(AndroidJUnit4::class)
class StoresTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun styleDefaultsToIndustrialAndKeepsChanges() = runTest {
        val store = StyleStore(context)
        assertEquals(StyleSettings(ClockStyle.Industrial, LookStyle.Industrial, IconStyle.Mono), store.settings.first())

        store.setClock(ClockStyle.Classic)
        store.setLook(LookStyle.Serif)
        // No mode picked yet, so it follows the look (#189).
        assertEquals(IconStyle.defaultFor(LookStyle.Serif), store.settings.first().icons)
        store.setIcons(IconStyle.Mono)

        // Read back through a new instance, which decodes the saved values afresh.
        assertEquals(StyleSettings(ClockStyle.Classic, LookStyle.Serif, IconStyle.Mono), StyleStore(context).settings.first())
    }

    @Test
    fun weatherIsUnsetUntilTheSwitchIsUsed() = runTest {
        val store = StyleStore(context)
        assertNull(store.weather.first())
        store.setWeather(false)
        assertEquals(false, StyleStore(context).weather.first())
        store.setWeather(true)
        assertEquals(true, StyleStore(context).weather.first())
    }

    @Test
    fun statusBarFadeIsOnUntilTurnedOff() = runTest {
        val store = StyleStore(context)
        assertEquals(true, store.statusBarFade.first())
        store.setStatusBarFade(false)
        assertEquals(false, StyleStore(context).statusBarFade.first())
    }

    @Test
    fun tagsAreAddedRemovedAndDeleted() = runTest {
        val store = TagStore(context)
        assertEquals(emptyMap<String, List<String>>(), store.tags.first())

        store.add("0/a", "Work")
        store.add("0/b", "work") // Same tag, other spelling.
        store.add("0/b", "Money")
        var expected = AppTags.add(AppTags.add(AppTags.add(emptyMap(), "0/a", "Work"), "0/b", "work"), "0/b", "Money")
        assertEquals(expected, store.tags.first())

        store.remove("0/b", "Money")
        expected = AppTags.remove(expected, "0/b", "Money")
        assertEquals(expected, store.tags.first())

        store.delete("Work")
        assertEquals(emptyMap<String, List<String>>(), TagStore(context).tags.first())
    }

    @Test
    fun feedsStartFromTheCatalogAndKeepEdits() = runTest {
        val store = FeedStore(context)
        val fresh = FeedList.resolve(saved = null, disabled = emptySet(), savedVersion = 0)
        assertEquals(fresh, store.feeds.first())

        val url = "https://example.com/feed.xml"
        store.add(url)
        var expected = FeedList.add(fresh, url)
        assertEquals(expected, store.feeds.first())

        store.setEnabled(url, false)
        expected = FeedList.setEnabled(expected, url, false)
        assertEquals(expected, store.feeds.first())

        val first = fresh.first().url
        store.remove(first)
        expected = FeedList.remove(expected, first)
        // Read back through a new instance: removals and on/off state are saved.
        assertEquals(expected, FeedStore(context).feeds.first())
    }

    @Test
    fun scenesAndOverrideRoundTrip() = runTest {
        val store = SceneStore(context)
        val empty = Scenes.migrate(emptyList())
        assertEquals(empty, store.stored.first().config)
        assertNull(store.stored.first().override)
        assertTrue(store.isEmpty())

        store.edit { Scenes.addScene(Scenes.setAlways(it, "0/a", true), "s1", "Work", firstApp = "0/b") }
        assertEquals(false, store.isEmpty())
        val config = Scenes.addScene(Scenes.setAlways(empty, "0/a", true), "s1", "Work", firstApp = "0/b")
        assertEquals(config, store.stored.first().config)
        store.edit { Scenes.setPaused(it, "s1", paused = true) }
        assertEquals(Scenes.setPaused(config, "s1", paused = true), SceneStore(context).stored.first().config)
        val until = LocalDate.of(2030, 1, 7)
        store.edit { Scenes.setPaused(it, "s1", paused = true, until = until) }
        assertEquals(until, SceneStore(context).stored.first().config.scene("s1")!!.pausedUntil)
        store.edit { Scenes.setPaused(it, "s1", paused = false) }
        assertEquals(config, store.stored.first().config)

        val override = SceneOverride("s1", setAt = 1_000L, snapshot = mapOf("s1" to SceneState.Off))
        store.setOverride(override)
        assertEquals(override, SceneStore(context).stored.first().override)

        // A stale expectation leaves a newer pick alone; the right one replaces it.
        store.replaceOverride(override.copy(setAt = 2_000L), null)
        assertEquals(override, store.stored.first().override)
        store.replaceOverride(override, null)
        assertNull(store.stored.first().override)
        assertEquals(config, store.stored.first().config)
    }

    @Test
    fun wallpaperDesignLightIdAndBandsRoundTrip() = runTest {
        val store = WallpaperStore(context)
        assertEquals(DesignWallpaper.Horizon, store.themeDesign.first())
        assertNull(store.lightStillId.first())

        val other = DesignWallpaper.entries.first { it != DesignWallpaper.Horizon }
        assertEquals(true, store.setThemeDesign(other))
        store.setLightStillId(42)
        assertEquals(other, WallpaperStore(context).themeDesign.first())
        assertEquals(42, store.lightStillId.first())

        store.setLightStillId(null)
        assertNull(store.lightStillId.first())

        assertNull(store.stillBands.first())
        val pixels = IntArray(54 * 120) { if (it / 54 < 60) 0xFFFFFFFF.toInt() else 0xFF101010.toInt() }
        val bands = WallpaperBands.measure(pixels, 54, 120, 54f / 411)
        store.setStillBands(7, bands)
        val saved = WallpaperStore(context).stillBands.first()
        assertEquals(7, saved?.first)
        assertEquals(bands.encode(), saved?.second?.encode())
        store.setStillBands(8, null)
        assertNull(store.stillBands.first())

        assertNull(store.stillDesign.first())
        val still = StillDesign(id = 9, design = other, night = true, width = 2208, height = 1840)
        store.setStillDesign(still)
        assertEquals(still, WallpaperStore(context).stillDesign.first())
        store.setStillDesign(null)
        assertNull(store.stillDesign.first())
    }

    @Test
    fun dailyLockRoundTrips() = runTest {
        val store = WallpaperStore(context)
        assertNull(store.dailyLock.first())
        // Only a daily design can go on the lock screen this way.
        assertEquals(true, store.setDailyLock(DesignWallpaper.Signal))
        assertNull(WallpaperStore(context).dailyLock.first())

        assertEquals(true, store.setDailyLock(DesignWallpaper.Yobi))
        assertEquals(DailyLock.State(DesignWallpaper.Yobi, null), WallpaperStore(context).dailyLock.first())
        val drawn = DailyLock.Drawn(id = 12, date = LocalDate.of(2026, 12, 14), night = true, locale = "fi-FI")
        assertTrue(store.setDailyLockDrawn(drawn))
        assertEquals(DailyLock.State(DesignWallpaper.Yobi, drawn), WallpaperStore(context).dailyLock.first())

        // Choosing it again starts afresh; turning it off forgets the picture too.
        store.setDailyLock(DesignWallpaper.Yobi)
        assertNull(store.dailyLock.first()?.drawn)
        store.setDailyLock(null)
        assertNull(store.dailyLock.first())
    }

    @Test
    fun firstRunStepsStayDone() = runTest {
        val store = FirstRunStore(context)
        assertNull(store.done.first())
        // Not before it's known whether this is a first run.
        store.complete(FirstRunStep.Style)
        assertNull(store.done.first())
        store.sync(hasFavorites = false)
        assertEquals(emptySet<FirstRunStep>(), store.done.first())

        store.complete(FirstRunStep.Style)
        store.sync(hasFavorites = true)
        store.sync(hasFavorites = false)
        assertEquals(setOf(FirstRunStep.Style, FirstRunStep.Favorite), FirstRunStore(context).done.first())
    }

    @Test
    fun theFirstWallpaperIsOfferedOnceOnANewInstallOnly() = runTest {
        val store = FirstRunStore(context)
        assertEquals(false, store.wallpaperOfferDue.first())
        store.sync(hasFavorites = false)
        assertEquals(true, FirstRunStore(context).wallpaperOfferDue.first())
        assertTrue(store.takeWallpaperOffer())
        assertEquals(false, store.takeWallpaperOffer())
        store.sync(hasFavorites = false)
        assertEquals(false, FirstRunStore(context).wallpaperOfferDue.first())
    }

    @Test
    fun widgetLayoutKeepsEveryEdit() = runTest {
        // Made-up ids: the layout only stores numbers, nothing here binds a real widget.
        val repository = WidgetRepository(context)
        assertEquals(WidgetLayout(), repository.layout.first())

        repository.add(AddTarget.RowNewCell(null), 101)
        repository.add(AddTarget.RowCell(101), 102)
        repository.add(AddTarget.RowNewCell(101), 103)
        repository.add(AddTarget.Page, 201)
        repository.addPage()
        repository.add(AddTarget.ExtraPage(0), 301)
        repository.setCellWidth(103, CellWidth.Wide)
        repository.setRowHeight(RowHeight.Short)
        repository.moveCell(1, -1)

        val expected = WidgetLayout(
            row = listOf(listOf(103), listOf(101, 102)),
            page = listOf(201),
            widths = mapOf(103 to CellWidth.Wide),
            height = RowHeight.Short,
            extraPages = listOf(listOf(301)),
        )
        assertEquals(expected, WidgetRepository(context).layout.first())

        repository.remove(301)
        repository.removeEmptyPage(index = 0, pageCount = 1)
        assertEquals(expected.copy(extraPages = emptyList()), repository.layout.first())
    }
}

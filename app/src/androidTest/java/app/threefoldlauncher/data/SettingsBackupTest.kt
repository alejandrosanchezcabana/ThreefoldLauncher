package app.threefoldlauncher.data

import android.app.WallpaperManager
import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.threefoldlauncher.news.FeedStore
import app.threefoldlauncher.scenes.SceneOverride
import app.threefoldlauncher.scenes.SceneStore
import app.threefoldlauncher.scenes.Scenes
import app.threefoldlauncher.style.ClockStyle
import app.threefoldlauncher.style.LookStyle
import app.threefoldlauncher.style.StyleStore
import app.threefoldlauncher.tags.TagStore
import app.threefoldlauncher.wallpaper.DesignWallpaper
import app.threefoldlauncher.wallpaper.ShownWallpaper
import app.threefoldlauncher.wallpaper.ShownWallpaper.Choice
import app.threefoldlauncher.wallpaper.WallpaperRepository
import app.threefoldlauncher.wallpaper.WallpaperStore
import app.threefoldlauncher.widgets.AddTarget
import app.threefoldlauncher.widgets.CellWidth
import app.threefoldlauncher.widgets.LauncherWidgetHost
import app.threefoldlauncher.widgets.RowHeight
import app.threefoldlauncher.widgets.WidgetRepository
import java.io.ByteArrayInputStream
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Export, change everything, import: every carried setting comes back, carried keys the file
 * doesn't have are removed, and what isn't carried (the light wallpaper id, stores missing from the
 * file) is left as it is. The orchestrator clears the app's data before each test.
 */
@RunWith(AndroidJUnit4::class)
class SettingsBackupTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun importBringsBackWhatWasExported() = runTest {
        val scenes = SceneStore(context)
        val tags = TagStore(context)
        val feeds = FeedStore(context)
        val style = StyleStore(context)
        val wallpaper = WallpaperStore(context)

        scenes.edit {
            Scenes.setPaused(Scenes.addScene(Scenes.setAlways(it, "0/a", true), "s1", "Work", firstApp = "0/b"), "s1", true, LocalDate.of(2030, 1, 7))
        }
        tags.add("0/a", "Work")
        feeds.add("https://example.com/feed.xml")
        style.setClock(ClockStyle.Classic)
        style.setLook(LookStyle.Serif)
        style.setStatusBarFade(false)
        val design = DesignWallpaper.entries.first { it != DesignWallpaper.Horizon }
        wallpaper.setThemeDesign(design)

        val savedScenes = scenes.stored.first().config
        val savedTags = tags.tags.first()
        val savedFeeds = feeds.feeds.first()
        val savedStyle = style.settings.first()

        val backup = SettingsBackup(context)
        val file = backup.exportText().toByteArray(Charsets.UTF_8)

        // Change every store, including a key the file must not touch.
        scenes.edit { Scenes.setAlways(it, "0/c", true) }
        tags.delete("Work")
        feeds.remove("https://example.com/feed.xml")
        style.setClock(ClockStyle.Industrial)
        style.setStatusBarFade(true)
        wallpaper.setThemeDesign(DesignWallpaper.Horizon)
        wallpaper.setLightStillId(42)

        val read = backup.read(ByteArrayInputStream(file))
        assertTrue(read is BackupRead.Ok)
        backup.restore(read as BackupRead.Ok)

        assertEquals(savedScenes, SceneStore(context).stored.first().config)
        assertEquals(savedTags, TagStore(context).tags.first())
        assertEquals(savedFeeds, FeedStore(context).feeds.first())
        assertEquals(savedStyle, StyleStore(context).settings.first())
        assertEquals(false, StyleStore(context).statusBarFade.first())
        assertEquals(design, WallpaperStore(context).themeDesign.first())
        assertEquals(42, WallpaperStore(context).lightStillId.first())
    }

    @Test
    fun carriedKeysMissingFromTheFileAreRemoved() = runTest {
        val scenes = SceneStore(context)
        val backup = SettingsBackup(context)
        val file = backup.exportText().toByteArray(Charsets.UTF_8)

        // Saved after the export, so the file has no override: "replace" drops it.
        scenes.setOverride(SceneOverride("s1", setAt = 1_000L, snapshot = emptyMap()))
        backup.restore(backup.read(ByteArrayInputStream(file)) as BackupRead.Ok)

        assertNull(SceneStore(context).stored.first().override)
    }

    @Test
    fun storesMissingFromTheFileAreLeftAlone() = runTest {
        val feeds = FeedStore(context)
        val style = StyleStore(context)
        feeds.add("https://example.com/feed.xml")
        val savedFeeds = feeds.feeds.first()

        val onlyStyle = BackupRead.Ok(mapOf("style" to mapOf("clock" to ClockStyle.Classic.name)))
        SettingsBackup(context).restore(onlyStyle)

        assertEquals(ClockStyle.Classic, StyleStore(context).settings.first().clock)
        assertEquals(LookStyle.Industrial, style.settings.first().look)
        assertEquals(savedFeeds, FeedStore(context).feeds.first())
    }

    /** `appwidget` lets the launcher bind widgets, as "Always allow" in Android's dialog does. */
    private fun allowWidgets(allow: Boolean) {
        val command = "appwidget ${if (allow) "grantbind" else "revokebind"} --package ${context.packageName} --user 0"
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    /** Clearing the app's data leaves its widget ids with Android. */
    @After
    fun forgetWidgets() {
        allowWidgets(false)
        LauncherWidgetHost.get(context).deleteHost()
    }

    private suspend fun addSample(widgets: WidgetRepository, name: String, target: AddTarget): Int {
        val info = widgets.options().first { it.label == name }.info
        val id = widgets.allocateId()
        assertTrue(widgets.bindIfAllowed(id, info))
        widgets.add(target, id)
        return id
    }

    @Test
    fun widgetsComeBackWhereTheyWere() = runTest {
        allowWidgets(true)
        val widgets = WidgetRepository(context)
        val one = addSample(widgets, "Sampler one", AddTarget.RowNewCell(null))
        val two = addSample(widgets, "Sampler two", AddTarget.RowNewCell(one))
        widgets.setCellWidth(one, CellWidth.Wide)
        widgets.setRowHeight(RowHeight.Short)
        widgets.addPage()
        val three = addSample(widgets, "Sampler three", AddTarget.ExtraPage(0))
        val backup = SettingsBackup(context)
        val file = backup.read(ByteArrayInputStream(backup.exportText().toByteArray())) as BackupRead.Ok

        // One stays, two and three go, and four isn't in the file.
        widgets.remove(two)
        widgets.remove(three)
        val four = addSample(widgets, "Sampler four", AddTarget.Page)
        assertTrue(backup.restore(file))

        val layout = widgets.layout.first()
        val (first, second) = layout.row.map { it.single() }
        assertEquals("the same widget, with its settings", one, first)
        assertEquals("Sampler two", widgets.label(second))
        assertEquals("Sampler three", widgets.label(layout.extraPages.single().single()))
        assertEquals(emptyList<Int>(), layout.page)
        assertEquals(CellWidth.Wide, layout.widthOf(layout.row[0]))
        assertEquals(RowHeight.Short, layout.height)
        assertEquals(emptyMap<Int, String>(), layout.toSetUp)
        assertNull("the one not in the file is freed", widgets.info(four))
        assertEquals(layout.allIds.flatten().toSet(), widgets.host.appWidgetIds.toSet())
    }

    @Test
    fun aWidgetAndroidMustAskAboutWaitsToBeSetUp() = runTest {
        allowWidgets(true)
        val widgets = WidgetRepository(context)
        addSample(widgets, "Sampler one", AddTarget.Page)
        val backup = SettingsBackup(context)
        val file = backup.read(ByteArrayInputStream(backup.exportText().toByteArray())) as BackupRead.Ok
        widgets.remove(widgets.layout.first().page.single())
        allowWidgets(false)
        backup.restore(file)

        val waiting = widgets.layout.first()
        val id = waiting.page.single()
        assertNull(widgets.info(id))
        assertEquals("Sampler one", widgets.label(waiting.toSetUp.getValue(id)))
        // Exported again before it's set up, it's still in the file.
        val again = backup.read(ByteArrayInputStream(backup.exportText().toByteArray())) as BackupRead.Ok
        assertEquals(file.widgets!!.page.map { it.provider }, again.widgets!!.page.map { it.provider })

        widgets.add(AddTarget.InPlace, id)
        assertEquals(waiting.copy(toSetUp = emptyMap()), widgets.layout.first())
    }

    @Test
    fun theLaunchersOwnWallpaperComesBackAndAnotherIsLeftOut() = runTest {
        val manager = WallpaperManager.getInstance(context)
        val wallpapers = WallpaperRepository(context)
        val backup = SettingsBackup(context)
        val shown = ShownWallpaper(home = Choice.Still(DesignWallpaper.Ruler, night = true), lock = Choice.Still(DesignWallpaper.Dial, night = false))
        assertTrue(wallpapers.show(shown))
        assertEquals(shown, wallpapers.shown())
        val file = backup.read(ByteArrayInputStream(backup.exportText().toByteArray())) as BackupRead.Ok

        // A picture from elsewhere on both screens: nothing to export, and nothing for that file to change.
        context.resources.openRawResource(android.R.drawable.ic_menu_gallery)
            .use { manager.setStream(it, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK) }
        assertEquals(ShownWallpaper(), wallpapers.shown())
        val other = manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
        val without = backup.read(ByteArrayInputStream(backup.exportText().toByteArray())) as BackupRead.Ok
        assertTrue(backup.restore(without))
        assertEquals(other, manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM))

        assertTrue(backup.restore(file))
        assertEquals(shown, wallpapers.shown())

        val shared = ShownWallpaper(home = Choice.Still(DesignWallpaper.Horizon, night = false), lock = Choice.SameAsHome)
        assertTrue(wallpapers.show(shared))
        assertEquals(shared, wallpapers.shown())
    }

    @Test
    fun aDeeplyNestedFileIsNotABackup() = runTest {
        // Android's org.json has no depth limit and recurses per level, so this overflows the stack
        // on the device (the JVM's org.json refuses it earlier, so BackupTest can't show this).
        val depth = Backup.MAX_BYTES / 2 - 8
        val text = "{\"a\":" + "[".repeat(depth) + "]".repeat(depth) + "}"
        assertEquals(BackupRead.NotABackup, SettingsBackup(context).read(ByteArrayInputStream(text.toByteArray())))
    }
}

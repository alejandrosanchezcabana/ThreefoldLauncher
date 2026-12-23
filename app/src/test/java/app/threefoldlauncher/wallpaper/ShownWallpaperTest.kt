package app.threefoldlauncher.wallpaper

import app.threefoldlauncher.wallpaper.ShownWallpaper.Choice
import org.junit.Assert.assertEquals
import org.junit.Test

class ShownWallpaperTest {

    @Test
    fun everyChoiceRoundTrips() {
        val ruler = Choice.Still(DesignWallpaper.Ruler, night = true)
        for (shown in listOf(
            ShownWallpaper(),
            ShownWallpaper(home = Choice.FollowTheme(DesignWallpaper.Signal), lock = Choice.Daily(DesignWallpaper.Yobi)),
            ShownWallpaper(home = ruler, lock = Choice.SameAsHome),
            ShownWallpaper(home = ruler, lock = Choice.Still(DesignWallpaper.Dial, night = false)),
            ShownWallpaper(lock = Choice.Still(DesignWallpaper.Dial, night = false)),
        )) assertEquals(shown, ShownWallpaper.decode(shown.encode()))
    }

    @Test
    fun whatCantBeShownThereIsIgnored() {
        fun home(value: String) = ShownWallpaper.decode(mapOf("home" to value)).home
        fun lock(value: String) = ShownWallpaper.decode(mapOf("lock" to value)).lock
        assertEquals("unknown design", null, home("follow_theme:Gone"))
        assertEquals("a bold still", null, home("still:Signal:day"))
        assertEquals("daily on the home screen", null, home("daily:Yobi"))
        assertEquals("not a daily design", null, lock("daily:Ruler"))
        assertEquals("a live lock screen", null, lock("follow_theme:Ruler"))
        assertEquals("nothing to share", null, lock("same_as_home"))
        assertEquals("nonsense", null, home("x"))
    }
}

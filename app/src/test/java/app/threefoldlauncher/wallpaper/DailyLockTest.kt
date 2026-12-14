package app.threefoldlauncher.wallpaper

import app.threefoldlauncher.wallpaper.DailyLock.Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DailyLockTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val drawn = DailyLock.Drawn(id = 7, date = monday, night = true, locale = "en-GB")
    private val state = DailyLock.State(DesignWallpaper.Yobi, drawn)

    @Test
    fun drawsTheFirstTime() {
        assertEquals(Action.Draw, DailyLock.next(state.copy(drawn = null), lockId = 3, today = monday, night = false, locale = "en-GB"))
    }

    @Test
    fun keepsTodaysPicture() {
        assertEquals(Action.Keep, DailyLock.next(state, lockId = 7, today = monday, night = true, locale = "en-GB"))
    }

    @Test
    fun drawsAgainOnANewDayOrTheme() {
        assertEquals(Action.Draw, DailyLock.next(state, lockId = 7, today = monday.plusDays(1), night = true, locale = "en-GB"))
        assertEquals(Action.Draw, DailyLock.next(state, lockId = 7, today = monday, night = false, locale = "en-GB"))
    }

    @Test
    fun drawsAgainInAnotherLanguage() {
        assertEquals(Action.Draw, DailyLock.next(state, lockId = 7, today = monday, night = true, locale = "fi-FI"))
    }

    /** Another picture on the lock screen, set here or anywhere else, gets a new id: the daily one stops. */
    @Test
    fun stopsWhenAnotherPictureTookTheLockScreen() {
        assertEquals(Action.Stop, DailyLock.next(state, lockId = 8, today = monday, night = true, locale = "en-GB"))
        assertEquals(Action.Stop, DailyLock.next(state, lockId = 8, today = monday.plusDays(1), night = false, locale = "en-GB"))
    }

    @Test
    fun runsJustAfterTheComingMidnight() {
        val madrid = ZoneId.of("Europe/Madrid")
        assertEquals(
            ZonedDateTime.of(2026, 12, 15, 0, 1, 0, 0, madrid),
            DailyLock.nextRun(ZonedDateTime.of(2026, 12, 14, 23, 59, 0, 0, madrid)),
        )
        // Just after midnight already: the next one, not this one.
        assertEquals(
            ZonedDateTime.of(2026, 12, 15, 0, 1, 0, 0, madrid),
            DailyLock.nextRun(ZonedDateTime.of(2026, 12, 14, 0, 2, 0, 0, madrid)),
        )
        // Across the year.
        assertEquals(
            ZonedDateTime.of(2027, 1, 1, 0, 1, 0, 0, madrid),
            DailyLock.nextRun(ZonedDateTime.of(2026, 12, 31, 12, 0, 0, 0, madrid)),
        )
    }

    @Test
    fun lockBandLeavesRoomForTheShape() {
        // A 9:20 phone: the middle band is roomy enough for Yōbi with its text.
        val stage = FreeBand.lock(1080f, 2400f).stage(1080f, 2400f)
        assertNotNull(stage)
        val parts = YobiParts.on(stage!!, 1080f, 2.625f, dateGlyphs = 6)
        assertNotNull(parts.name)
    }
}

package app.threefoldlauncher.wallpaper

import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * A daily design (Yōbi) as the lock-screen picture. A live wallpaper can't go on every phone's lock screen,
 * so the launcher draws the day as a still, sets it on the lock screen, and draws it again shortly after
 * midnight ([DailyLockReceiver]), when the theme flips, and whenever the launcher comes to the front on a
 * new day. Setting any other lock-screen picture turns it off.
 */
object DailyLock {

    /** The lock picture the launcher last set: Android's [id] for it, and the [date] and version it shows. */
    data class Drawn(val id: Int, val date: LocalDate, val night: Boolean)

    /** The design chosen for the lock screen, and what's on it now; [drawn] is null until it's first set. */
    data class State(val design: DesignWallpaper, val drawn: Drawn?)

    enum class Action {
        /** Draw today's picture and set it. */
        Draw,

        /** The picture on the lock screen is today's, in the right version. */
        Keep,

        /** Another picture took the lock screen: stop changing it. */
        Stop,
    }

    /**
     * What to do with [state], given the id of the picture on the lock screen now ([lockId], from
     * `WallpaperManager.getWallpaperId(FLAG_LOCK)`), [today] and whether the theme is dark ([night]).
     */
    fun next(state: State, lockId: Int, today: LocalDate, night: Boolean): Action {
        val drawn = state.drawn ?: return Action.Draw
        return when {
            drawn.id != lockId -> Action.Stop
            drawn.date != today || drawn.night != night -> Action.Draw
            else -> Action.Keep
        }
    }

    /**
     * When to draw the next day: a minute after the coming midnight in [now]'s zone, so the date has
     * surely turned. From the start of the next day, so a daylight-saving change doesn't move it.
     */
    fun nextRun(now: ZonedDateTime): ZonedDateTime =
        now.toLocalDate().plusDays(1).atStartOfDay(now.zone).plusMinutes(1)
}

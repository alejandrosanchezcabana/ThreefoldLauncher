package app.threefoldlauncher.wallpaper

/**
 * Which of the launcher's designs are on the home and lock screens, as a settings file carries them. Null is
 * anything else, a photo or another app's wallpaper, which the launcher can't put in the file.
 */
data class ShownWallpaper(val home: Choice? = null, val lock: Choice? = null) {

    sealed interface Choice {
        /** The live wallpaper, following the theme. Home screen only. */
        data class FollowTheme(val design: DesignWallpaper) : Choice

        /** A still picture, in its [night] or day version. */
        data class Still(val design: DesignWallpaper, val night: Boolean) : Choice

        /** A daily design, redrawn each day ([DailyLock]). Lock screen only. */
        data class Daily(val design: DesignWallpaper) : Choice

        /** The home screen's still, on the lock screen too. */
        data object SameAsHome : Choice
    }

    /** By key, for the settings file. */
    fun encode(): Map<String, String> = buildMap {
        home?.let { put(HOME, encode(it)) }
        lock?.let { put(LOCK, encode(it)) }
    }

    private fun encode(choice: Choice): String = when (choice) {
        is Choice.FollowTheme -> "$FOLLOW_THEME:${choice.design.name}"
        is Choice.Still -> "$STILL:${choice.design.name}:${if (choice.night) NIGHT else DAY}"
        is Choice.Daily -> "$DAILY:${choice.design.name}"
        Choice.SameAsHome -> SAME_AS_HOME
    }

    companion object {
        const val HOME = "home"
        const val LOCK = "lock"
        private const val FOLLOW_THEME = "follow_theme"
        private const val STILL = "still"
        private const val DAILY = "daily"
        private const val SAME_AS_HOME = "same_as_home"
        private const val NIGHT = "night"
        private const val DAY = "day"

        /** Reads what [encode] wrote. A design this build doesn't have, or can't show there, reads as null. */
        fun decode(values: Map<String, Any>): ShownWallpaper {
            val home = parse(values[HOME]).takeIf { it is Choice.FollowTheme || it is Choice.Still }
            val lock = parse(values[LOCK]).takeIf { it is Choice.Daily || it is Choice.Still || (it is Choice.SameAsHome && home is Choice.Still) }
            return ShownWallpaper(home, lock)
        }

        private fun parse(value: Any?): Choice? {
            val parts = (value as? String)?.split(':') ?: return null
            if (parts == listOf(SAME_AS_HOME)) return Choice.SameAsHome
            val design = DesignWallpaper.entries.firstOrNull { it.name == parts.getOrNull(1) } ?: return null
            return when (parts[0]) {
                FOLLOW_THEME -> Choice.FollowTheme(design)
                // A bold design is never a still: it needs the live wallpaper to fit it to the screen.
                STILL -> if (design.bold) null else Choice.Still(design, night = parts.getOrNull(2) == NIGHT)
                DAILY -> if (design.daily) Choice.Daily(design) else null
                else -> null
            }
        }
    }
}

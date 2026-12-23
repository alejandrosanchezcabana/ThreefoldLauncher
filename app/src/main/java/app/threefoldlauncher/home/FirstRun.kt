package app.threefoldlauncher.home

import androidx.annotation.StringRes
import app.threefoldlauncher.R

/** The first-run checklist's lines, in the order they show. Stored by name, so don't rename them. */
enum class FirstRunStep(@param:StringRes val label: Int) {
    AllApps(R.string.first_run_all_apps),
    Favorite(R.string.first_run_favorite),
    Style(R.string.first_run_style),

    /** An offer, not something to learn: the checklist goes away without it (#200). */
    Weather(R.string.first_run_weather),
}

/** The first-run checklist's rules (#191). What's done stays done, even when it's undone later. */
object FirstRun {
    private val ALL = FirstRunStep.entries.toSet()

    /** What the checklist waits for: everything but the weather, which not everyone wants. */
    private val NEEDED = ALL - FirstRunStep.Weather

    /**
     * What's done once the favorites are known. [done] is null the first time the launcher looks: with
     * favorites already there it isn't a first run (an update from a version without the checklist), so
     * everything counts as done. Later, having favorites ticks [FirstRunStep.Favorite].
     */
    fun sync(done: Set<FirstRunStep>?, hasFavorites: Boolean): Set<FirstRunStep> = when {
        done == null -> if (hasFavorites) ALL else emptySet()
        hasFavorites -> done + FirstRunStep.Favorite
        else -> done
    }

    /** Whether a [sync] from [before] to [done] is the one that finds a new install. */
    fun starts(before: Set<FirstRunStep>?, done: Set<FirstRunStep>): Boolean = before == null && done.isEmpty()

    /** Whether the checklist shows: not before [done] is known, nor once every step but the weather is. */
    fun shows(done: Set<FirstRunStep>?): Boolean = done != null && !done.containsAll(NEEDED)

    /** Stored names back to steps, skipping any this build doesn't know. */
    fun parse(names: Set<String>): Set<FirstRunStep> = FirstRunStep.entries.filterTo(LinkedHashSet()) { it.name in names }
}

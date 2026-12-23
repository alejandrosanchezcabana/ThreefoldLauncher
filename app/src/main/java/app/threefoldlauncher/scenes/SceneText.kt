package app.threefoldlauncher.scenes

import java.text.NumberFormat
import java.time.DayOfWeek
import java.util.Locale

/** Plain-text pieces of a scene's summary. */
object SceneText {

    /** [meters] in kilometres, to one decimal and without a trailing zero, as [locale] writes it: 1.5, 1,5 or 2. */
    fun kilometers(meters: Int, locale: Locale): String =
        NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }.format(meters / 1000.0)

    /**
     * Days as runs of consecutive days, Monday first: Mon–Fri, or Mon, Wed, Fri. Runs of two
     * stay separate (Sat, Sun). [name] gives a day's short name.
     */
    fun days(days: Set<DayOfWeek>, name: (DayOfWeek) -> String): String {
        val sorted = days.sorted()
        val runs = ArrayList<List<DayOfWeek>>()
        for (day in sorted) {
            val last = runs.lastOrNull()
            if (last != null && last.last().value + 1 == day.value) runs[runs.lastIndex] = last + day else runs.add(listOf(day))
        }
        return runs.joinToString(", ") { run ->
            if (run.size >= 3) "${name(run.first())}–${name(run.last())}" else run.joinToString(", ") { name(it) }
        }
    }
}

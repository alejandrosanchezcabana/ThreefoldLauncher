package app.threefoldlauncher.apps

import java.text.BreakIterator
import java.util.Locale

/** The letter that stands in for an app's icon in Mono when no glyph can be derived from it (#252). */
object Monogram {

    /** The first letter or digit of [label], in capitals, with its accents; [AppIndex.OTHER] when it has none. */
    fun of(label: String, locale: Locale = Locale.getDefault()): String {
        var start = 0
        while (start < label.length && !Character.isLetterOrDigit(label.codePointAt(start))) {
            start += Character.charCount(label.codePointAt(start))
        }
        if (start == label.length) return AppIndex.OTHER.toString()
        // Again after the capital, which can be longer: "ß" gives "SS".
        return firstCharacter(firstCharacter(label.substring(start), locale).uppercase(locale), locale)
    }

    /** The first character as a reader sees it, with any combining marks. */
    private fun firstCharacter(text: String, locale: Locale): String {
        val characters = BreakIterator.getCharacterInstance(locale).apply { setText(text) }
        return text.substring(0, characters.next())
    }
}

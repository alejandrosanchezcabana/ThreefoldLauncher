package app.threefoldlauncher.apps

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class MonogramTest {

    private fun of(label: String, locale: Locale = Locale.ENGLISH) = Monogram.of(label, locale)

    @Test
    fun `the first letter, in capitals`() {
        assertEquals("B", of("balatro"))
        assertEquals("1", of("1Password"))
    }

    @Test
    fun `accents stay, however they are written`() {
        assertEquals("Ñ", of("ñandú"))
        assertEquals("E\u0301", of("e\u0301poca"))
    }

    @Test
    fun `spaces, signs, emoji and invisible marks before the name are skipped`() {
        assertEquals("M", of(" \u200E(my) app"))
        assertEquals("R", of("\uD83D\uDE80 Rocket"))
    }

    @Test
    fun `other scripts keep their own character, beyond the basic plane too`() {
        assertEquals("設", of("設定"))
        assertEquals("\uD842\uDFB7", of("\uD842\uDFB7野家"))
    }

    @Test
    fun `capitals follow the language, and stay one letter`() {
        assertEquals("\u0130", of("izmir", Locale.forLanguageTag("tr")))
        assertEquals("S", of("ßeta"))
    }

    @Test
    fun `a name with no letter gets the list's sign for it`() {
        assertEquals("#", of("\uD83D\uDE80"))
        assertEquals("#", of(""))
    }
}

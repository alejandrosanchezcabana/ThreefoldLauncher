package app.threefoldlauncher.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class YobiTest {
    @Test
    fun eachDayHasItsKanji() {
        val kanji = DayOfWeek.entries.associateWith { day -> YobiDay.entries.single { it.day == day }.kanji }
        assertEquals("月火水木金土日", DayOfWeek.entries.joinToString("") { kanji.getValue(it) })
        // 13 December 2026 is a Sunday.
        assertEquals(YobiDay.Sunday, YobiDay.of(LocalDate.of(2026, 12, 13)))
        assertEquals(YobiDay.Tuesday, YobiDay.of(LocalDate.of(2026, 12, 15)))
    }

    @Test
    fun numbersAreWrittenAsInDates() {
        assertEquals("一", YobiDay.kanjiNumber(1))
        assertEquals("九", YobiDay.kanjiNumber(9))
        assertEquals("十", YobiDay.kanjiNumber(10))
        assertEquals("十三", YobiDay.kanjiNumber(13))
        assertEquals("二十", YobiDay.kanjiNumber(20))
        assertEquals("三十一", YobiDay.kanjiNumber(31))
    }

    @Test
    fun datesAreMonthThenDay() {
        assertEquals("十二月十三日", YobiDay.kanjiDate(LocalDate.of(2026, 12, 13)))
        assertEquals("一月一日", YobiDay.kanjiDate(LocalDate.of(2027, 1, 1)))
        assertEquals("十二月三十一日", YobiDay.kanjiDate(LocalDate.of(2026, 12, 31)))
    }

    /** Only the kanji of the bundled font subset are ever written, so no date falls back to another font. */
    @Test
    fun everyDateUsesTheBundledGlyphs() {
        val bundled = "日月火水木金土一二三四五六七八九十".toSet()
        var date = LocalDate.of(2028, 1, 1)
        while (date.year == 2028) {
            assertTrue(YobiDay.kanjiDate(date), YobiDay.kanjiDate(date).all { it in bundled })
            date = date.plusDays(1)
        }
        assertTrue(YobiDay.entries.all { it.kanji.single() in bundled })
    }

    @Test
    fun partsStayOnTheStage() {
        // Stages from roomy to the smallest that still shows a shape, on a 1080 × 2400 phone at 2.625 px/dp.
        val side = 1080f
        val dp = 2.625f
        val stages = listOf(
            Stage(30f, 700f, 950f, 1500f),
            Stage(30f, 700f, 950f, 1000f),
            Stage(30f, 700f, 400f, 1300f),
            Stage(30f, 700f, 30f + side * FreeBand.MIN_SIDE, 700f + side * FreeBand.MIN_SIDE),
        )
        for (stage in stages) {
            val parts = YobiParts.on(stage, side, dp, dateGlyphs = 7)
            for (part in listOfNotNull(parts.kanji, parts.disc, parts.name, parts.reading, parts.date)) {
                assertTrue("$part is off $stage", part.left >= stage.left - .01f && part.right <= stage.right + .01f)
                assertTrue("$part is off $stage", part.top >= stage.top - .01f && part.bottom <= stage.bottom + .01f)
            }
            parts.date?.let { assertTrue("the date crosses the kanji", it.right < parts.kanji.left) }
            parts.date?.let { assertTrue("the date crosses the name", it.right <= parts.name!!.left) }
        }
    }

    @Test
    fun textLeavesBeforeTheKanjiGetsTooSmall() {
        val side = 1080f
        val dp = 2.625f
        val roomy = YobiParts.on(Stage(30f, 700f, 950f, 1500f), side, dp, dateGlyphs = 6)
        assertNotNull(roomy.name)
        assertNotNull(roomy.reading)
        assertNotNull(roomy.date)
        assertTrue(roomy.kanji.width <= side * YobiParts.MAX_K + .01f)
        // A short stage keeps the kanji and the disc, and drops the text.
        val short = YobiParts.on(Stage(30f, 700f, 950f, 700f + side * FreeBand.MIN_SIDE), side, dp, dateGlyphs = 6)
        assertNull(short.name)
        assertNull(short.reading)
        assertNull(short.date)
        assertTrue(short.kanji.width > 0f)
        // A narrow stage shrinks the kanji so the disc fits; the name stays, but the date gets too small and leaves.
        val narrow = YobiParts.on(Stage(30f, 700f, 450f, 1500f), side, dp, dateGlyphs = 6)
        assertNotNull(narrow.name)
        assertNull(narrow.date)
    }
}

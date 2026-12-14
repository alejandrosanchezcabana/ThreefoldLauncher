package app.threefoldlauncher.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class YobiTest {
    @Test
    fun eachDayHasItsKanji() {
        val kanji = DayOfWeek.entries.associateWith { day -> YobiDay.entries.single { it.day == day }.kanji }
        assertEquals("月火水木金土日", DayOfWeek.entries.joinToString("") { kanji.getValue(it) })
        // 13 December 2026 is a Sunday.
        assertEquals(YobiDay.Sunday, YobiDay.of(LocalDate.of(2026, 12, 13)))
        assertEquals(YobiDay.Tuesday, YobiDay.of(LocalDate.of(2026, 12, 15)))
    }

    /**
     * The kanji, name, reading and date are all drawn in the full ink (no alpha) and read on the ground,
     * so the ink keeps 4.5:1 in both versions.
     */
    @Test
    fun inkReadsOnItsGround() {
        for (day in YobiDay.entries) {
            for (night in listOf(true, false)) {
                val p = day.palette(night)
                val ratio = contrast(p.ink, p.ground)
                assertTrue("$day night=$night: ink on ground is only $ratio:1", ratio >= 4.5)
            }
        }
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
            parts.date?.let { assertTrue("the date runs past the reading", it.bottom <= parts.reading!!.bottom) }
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
        // A narrow stage shrinks the kanji so the disc stays on it.
        val narrowStage = Stage(30f, 700f, 530f, 1500f)
        val narrow = YobiParts.on(narrowStage, side, dp, dateGlyphs = 6)
        assertEquals(narrowStage.width * YobiParts.WIDE_K, narrow.kanji.width, .01f)
        assertTrue(narrow.disc.right <= narrowStage.right)
        assertNotNull(narrow.name)
    }

    /** Regression: the name alone decided, so a 6dp reading stayed on a stage just big enough for an 11dp name. */
    @Test
    fun textLeavesTogetherOnceTheReadingIsTooSmall() {
        val side = 1080f
        val dp = 2.625f
        // k ≈ 100dp: the name (13dp) would fit, the reading (7dp) wouldn't.
        val k = 100f * dp
        val stage = Stage(0f, 0f, side, k * YobiParts.TALL_WITH_TEXT)
        val parts = YobiParts.on(stage, side, dp, dateGlyphs = 6)
        assertNull(parts.name)
        assertNull(parts.reading)
        assertNull(parts.date)
        // Every text that does show is at least its minimum.
        val roomy = YobiParts.on(Stage(0f, 0f, side, 800f), side, dp, dateGlyphs = 6)
        assertTrue(roomy.reading!!.height >= YobiParts.MIN_READING_DP * dp)
        assertTrue(roomy.name!!.height >= YobiParts.MIN_NAME_DP * dp)
    }

    private fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + .05) / (min(la, lb) + .05)
    }

    /** WCAG relative luminance of an ARGB colour. */
    private fun luminance(argb: Int): Double {
        fun channel(shift: Int): Double {
            val c = (argb shr shift and 0xFF) / 255.0
            return if (c <= .04045) c / 12.92 else ((c + .055) / 1.055).pow(2.4)
        }
        return .2126 * channel(16) + .7152 * channel(8) + .0722 * channel(0)
    }
}

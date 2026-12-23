package app.threefoldlauncher.wallpaper

import android.graphics.Canvas
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.threefoldlauncher.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Yōbi draws each day in its own colours, with the bundled kanji font, on a real canvas. */
@RunWith(AndroidJUnit4::class)
class YobiDrawTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun eachDayHasItsGroundAndItsKanji() {
        val width = 540
        val height = 1200
        // A week starting on Monday 14 December 2026, both versions.
        for (offset in 0L until 7L) {
            val date = LocalDate.of(2026, 12, 14).plusDays(offset)
            val yobi = YobiDay.of(date)
            for (night in listOf(true, false)) {
                val bitmap = createBitmap(width, height)
                val band = FreeBand(top = height * .3f, bottom = height * .65f, left = 0f, right = width * .9f)
                DesignWallpaper.Yobi.draw(Canvas(bitmap), width.toFloat(), height.toFloat(), night, 1.3f, Day.of(context, date), band)
                val palette = yobi.palette(night)
                assertEquals("$yobi ground", palette.ground, bitmap[2, 2])
                assertEquals("$yobi ground by the rail", palette.ground, bitmap[width - 2, height / 2])
                // The kanji's box holds ink: the glyph is drawn (bundledKanjiFontLoads checks which font).
                val parts = YobiParts.on(band.stage(width.toFloat(), height.toFloat())!!, width.toFloat(), 1.3f, YobiDay.kanjiDate(date).length)
                val k = parts.kanji
                var inked = 0
                for (x in k.left.toInt() until k.right.toInt() step 3) {
                    for (y in k.top.toInt() until k.bottom.toInt() step 3) {
                        if (bitmap[x, y] == palette.ink) inked++
                    }
                }
                assertTrue("$yobi night=$night: no kanji drawn", inked > 50)
                bitmap.recycle()
            }
        }
    }

    /** The bundled subset is packaged and readable; without it Yōbi would fall back to the system's sans. */
    @Test
    fun bundledKanjiFontLoads() {
        context.resources.getFont(R.font.yobi_kanji)
    }

    @Test
    fun dayTextFollowsTheDate() {
        val day = Day.of(context, LocalDate.of(2026, 12, 13))
        assertTrue(day.reading, day.reading.startsWith("NICHI · "))
        assertTrue(day.weekday.isNotBlank())
    }

    /** Regression: the weekday is a label, so Finnish gets "Sunnuntai", not the in-a-date "sunnuntaina". */
    @Test
    fun weekdayIsTheStandaloneName() {
        val config = android.content.res.Configuration(context.resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("fi"))
        }
        val finnish = context.createConfigurationContext(config)
        assertEquals("Sunnuntai", Day.of(finnish, LocalDate.of(2026, 12, 13)).weekday)
    }

    /** Regression: on a Turkish phone the English meaning and the romaji were capitalised with a dotted İ. */
    @Test
    fun readingHasNoTurkishCapitals() {
        val config = android.content.res.Configuration(context.resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("tr"))
        }
        val turkish = context.createConfigurationContext(config)
        assertEquals("NICHI · SUN", Day.of(turkish, LocalDate.of(2026, 12, 13)).reading)
        assertEquals("KA · FIRE", Day.of(turkish, LocalDate.of(2026, 12, 15)).reading)
    }

    @Test
    fun meaningIsTranslated() {
        val config = android.content.res.Configuration(context.resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("es"))
        }
        val spanish = context.createConfigurationContext(config)
        assertEquals("NICHI · SOL", Day.of(spanish, LocalDate.of(2026, 12, 13)).reading)
    }
}

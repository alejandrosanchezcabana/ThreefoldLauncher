package app.threefoldlauncher.wallpaper

import androidx.annotation.StringRes
import app.threefoldlauncher.R
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.min

/**
 * The seven days of the Yōbi wallpaper (曜日, "day of the week"): the kanji Japanese uses for each day,
 * its reading, what it means, and its colours.
 *
 * - [dark] and [light] follow the readability rule like every design's palette (`DesignWallpaperTest`).
 *   Their ink is the kanji and its text, which stay on the stage, away from launcher text, and read at
 *   4.5:1 or better on the ground (`YobiTest`).
 * - [darkDisc] and [lightDisc] are the one accent mark, the disc beside the kanji.
 */
enum class YobiDay(
    val day: DayOfWeek,
    val kanji: String,
    val reading: String,
    @param:StringRes val meaning: Int,
    val dark: Palette,
    val light: Palette,
    val darkDisc: Int,
    val lightDisc: Int,
) {
    Monday(DayOfWeek.MONDAY, "月", "Getsu", R.string.yobi_moon, Palette(0xFF23222B.toInt(), 0xFFEEEEF2.toInt()), Palette(0xFFEEECFA.toInt(), 0xFF1B1830.toInt()), 0xFF8B76F2.toInt(), 0xFF7A63E8.toInt()),
    Tuesday(DayOfWeek.TUESDAY, "火", "Ka", R.string.yobi_fire, Palette(0xFF17110E.toInt(), 0xFFF1E6D2.toInt()), Palette(0xFFFDEBDD.toInt(), 0xFF1C120C.toInt()), ORANGE, ORANGE),
    Wednesday(DayOfWeek.WEDNESDAY, "水", "Sui", R.string.yobi_water, Palette(0xFF123A57.toInt(), 0xFFDDEFF8.toInt()), Palette(0xFFE4F2FA.toInt(), 0xFF10222F.toInt()), RED, RED),
    Thursday(DayOfWeek.THURSDAY, "木", "Moku", R.string.yobi_wood, Palette(0xFF1F5233.toInt(), 0xFFE6F2E8.toInt()), Palette(0xFFE5F4EA.toInt(), 0xFF0F1A13.toInt()), RED, RED),
    Friday(DayOfWeek.FRIDAY, "金", "Kin", R.string.yobi_gold, Palette(0xFF6E5310.toInt(), 0xFFF8EFCF.toInt()), Palette(0xFFFBF2D2.toInt(), 0xFF1A1608.toInt()), 0xFFE0B92E.toInt(), 0xFFE0B92E.toInt()),
    Saturday(DayOfWeek.SATURDAY, "土", "Do", R.string.yobi_earth, Palette(0xFF7A3C22.toInt(), 0xFFF6E6D6.toInt()), Palette(0xFFF8EADF.toInt(), 0xFF1A110C.toInt()), 0xFFE8875A.toInt(), 0xFFC8643C.toInt()),
    Sunday(DayOfWeek.SUNDAY, "日", "Nichi", R.string.yobi_sun, Palette(0xFFA8331F.toInt(), 0xFFF1E6D2.toInt()), Palette(0xFFFBE7E2.toInt(), 0xFF1A1210.toInt()), 0xFFF7A58A.toInt(), 0xFFD8402B.toInt());

    fun palette(night: Boolean): Palette = if (night) dark else light

    fun disc(night: Boolean): Int = if (night) darkDisc else lightDisc

    companion object {
        fun of(date: LocalDate): YobiDay = entries.first { it.day == date.dayOfWeek }

        /** A number from 1 to 99 in kanji, as dates are written: 十三, 二十, 三十一. */
        fun kanjiNumber(n: Int): String {
            require(n in 1..99) { "$n is out of range" }
            val tens = n / 10
            val ones = n % 10
            return buildString {
                if (tens > 1) append(DIGITS[tens])
                if (tens > 0) append('十')
                if (ones > 0) append(DIGITS[ones])
            }
        }

        /** [date]'s month and day in kanji, such as 十二月十三日 for 13 December. */
        fun kanjiDate(date: LocalDate): String = kanjiNumber(date.monthValue) + "月" + kanjiNumber(date.dayOfMonth) + "日"

        private const val DIGITS = " 一二三四五六七八九"
    }
}

/**
 * Where Yōbi's parts go on a [Stage]: the kanji in a square box, the disc at its top right, and under it
 * the weekday's name and its reading, with the date in kanji running down the left, the side away from
 * the disc, in every language (vertical Japanese doesn't follow the layout's direction). Text sizes are
 * the boxes' heights. The parts that don't fit leave, date first, then the name and reading, and the
 * kanji and disc shrink with the stage. Everything stays inside the stage.
 */
data class YobiParts(val kanji: Stage, val disc: Stage, val name: Stage?, val reading: Stage?, val date: Stage?) {
    companion object {
        /**
         * The parts on [stage], on a wallpaper whose short side is [side], with [dp] pixels per dp and a
         * date of [dateGlyphs] kanji.
         */
        fun on(stage: Stage, side: Float, dp: Float, dateGlyphs: Int): YobiParts {
            fun size(tall: Float) = min(min(side * MAX_K, stage.height / tall), stage.width * WIDE_K)
            val textK = size(TALL_WITH_TEXT)
            val text = textK * NAME >= MIN_NAME_DP * dp && textK * READING >= MIN_READING_DP * dp
            val k = if (text) textK else size(TALL_BARE)
            val top = stage.centerY - k * (if (text) TALL_WITH_TEXT else TALL_BARE) / 2
            val kTop = top + k * DISC_RISE
            val kanji = Stage(stage.centerX - k / 2, kTop, stage.centerX + k / 2, kTop + k)
            val r = k * DISC_R
            val cx = kanji.right + k * DISC_DX
            val cy = kTop + k * DISC_DY
            val disc = Stage(cx - r, cy - r, cx + r, cy + r)
            if (!text) return YobiParts(kanji, disc, null, null, null)
            val readingBottom = kanji.bottom + k * (GAP_NAME + NAME + GAP_READING + READING)
            val dateSize = k * DATE
            val dateRoom = (stage.width - k) / 2 >= dateSize + k * DATE_GAP
            val dateTall = dateGlyphs * dateSize * DATE_PITCH
            val date = if (dateSize >= MIN_DATE_DP * dp && dateRoom && dateTall <= readingBottom - kTop) {
                Stage(stage.left, kTop, stage.left + dateSize, kTop + dateTall)
            } else {
                null
            }
            // The name and reading are centred under the kanji, kept clear of the date on both sides.
            val inset = if (date != null) dateSize + k * DATE_GAP else 0f
            val nameTop = kanji.bottom + k * GAP_NAME
            val name = Stage(stage.left + inset, nameTop, stage.right - inset, nameTop + k * NAME)
            val readingTop = name.bottom + k * GAP_READING
            val reading = Stage(stage.left + inset, readingTop, stage.right - inset, readingTop + k * READING)
            return YobiParts(kanji, disc, name, reading, date)
        }

        /** The kanji's size [k] at most, as a share of the short side. */
        const val MAX_K = .45f

        /** Kanji sizes per stage width: the disc, centred [DISC_DX] past the kanji's right edge, stays in. */
        const val WIDE_K = .65f

        /** The disc's radius, and its centre past the kanji box's right edge and below its top, in k. */
        const val DISC_R = .156f
        const val DISC_DX = .11f
        const val DISC_DY = .01f

        /** How far the disc rises above the kanji box, in k. */
        const val DISC_RISE = .15f

        /** Text under the kanji, in k: a gap, the name, a gap, the reading. */
        const val GAP_NAME = .1f
        const val NAME = .13f
        const val GAP_READING = .06f
        const val READING = .07f

        /** The vertical date: glyph size and pitch, and its gap to the kanji, in k. */
        const val DATE = .075f
        const val DATE_PITCH = 1.12f
        const val DATE_GAP = .06f

        /** Below these sizes the text would be too small to read, so it leaves. */
        const val MIN_NAME_DP = 11f
        const val MIN_READING_DP = 8f
        const val MIN_DATE_DP = 8f

        /** The whole group's height, in k, with and without the text. */
        const val TALL_BARE = DISC_RISE + 1f
        const val TALL_WITH_TEXT = TALL_BARE + GAP_NAME + NAME + GAP_READING + READING
    }
}

private val RED = 0xFFE5322D.toInt()
private val ORANGE = 0xFFF26B1D.toInt()

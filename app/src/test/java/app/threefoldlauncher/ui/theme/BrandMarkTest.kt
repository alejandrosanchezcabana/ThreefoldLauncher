package app.threefoldlauncher.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

/** #190: the icon files draw BrandMark's geometry, so the icon and the Signal wallpaper stay one mark. */
class BrandMarkTest {
    private val mark = BrandMark.layout(54f, 54f, 1f)
    private val sides = mark.sides.joinToString("") { roundRect(it, mark.corner) }
    private val centre = roundRect(mark.centre, mark.corner)
    private val dot = dot(mark.dotX, mark.dotY, mark.dotRadius)

    @Test
    fun iconFilesDrawTheMark() {
        for (path in listOf("src/main/res/drawable/ic_launcher_foreground.xml", "../docs/icon.svg")) {
            val text = File(path).readText()
            for (shape in listOf(sides, centre, dot)) assertTrue("$path doesn't draw $shape", shape in text)
        }
        // The monochrome layer draws the centre panel and the dot as one path.
        val mono = File("src/main/res/drawable/ic_launcher_monochrome.xml").readText()
        for (shape in listOf(sides, centre + dot)) assertTrue("monochrome doesn't draw $shape", shape in mono)
    }

    /** #235: the icon grew by scaling the original mark as a whole, so its shape didn't change. */
    @Test
    fun markIsTheOriginalShapeScaled() {
        val original = listOf(8f, 30f, 20f, 5f, 3f, 2f, 4f)
        val now = with(BrandMark) { listOf(PANEL_WIDTH, CENTRE_HEIGHT, SIDE_HEIGHT, PANEL_GAP, CORNER, DOT_RADIUS, DOT_GAP) }
        for ((was, isNow) in original.zip(now)) assertEquals(1.25f, isNow / was, 1e-6f)
    }

    @Test
    fun markFitsTheSafeZone() {
        assertEquals(42.5f, BrandMark.WIDTH)
        assertEquals(47.5f, BrandMark.HEIGHT)
        // Every corner of every panel, and the dot's bottom, inside the 66dp safe-zone circle.
        val boxes = mark.sides + mark.centre
        val points = boxes.flatMap { listOf(it.left to it.top, it.right to it.top, it.left to it.bottom, it.right to it.bottom) } +
            (mark.dotX to mark.dotY + mark.dotRadius)
        for ((x, y) in points) {
            val d = hypot((x - 54).toDouble(), (y - 54).toDouble())
            assertTrue("($x, $y) is ${d}dp from the centre", d <= 33)
        }
    }

    private fun roundRect(b: BrandMark.Box, c: Float): String {
        val w = n(b.right - b.left - 2 * c)
        val h = n(b.bottom - b.top - 2 * c)
        val r = n(c)
        return "M${n(b.left + c)},${n(b.top)}h${w}a$r,$r 0,0 1,$r,${r}v${h}a$r,$r 0,0 1,-$r,${r}h-${w}" +
            "a$r,$r 0,0 1,-$r,-${r}v-${h}a$r,$r 0,0 1,$r,-${r}z"
    }

    private fun dot(x: Float, y: Float, r: Float) = "M${n(x - r)},${n(y)}a${n(r)},${n(r)} 0,1 0,${n(2 * r)},0a${n(r)},${n(r)} 0,1 0,-${n(2 * r)},0z"

    /** 7 for 7.0, 1.5 for 1.5: how the paths are written. */
    private fun n(v: Float): String = if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString()
}

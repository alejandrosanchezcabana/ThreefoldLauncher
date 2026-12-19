package app.threefoldlauncher.apps

import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.OvalShape
import android.os.Process
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

/**
 * #189, #252: Mono derives a glyph for icons with no monochrome layer, or draws a monogram, drawn through real drawables and
 * bitmaps. The derivation itself is tested on the JVM (`MonoGlyphTest`).
 */
@RunWith(AndroidJUnit4::class)
class DerivedMonoMaskTest {

    private val blue = 0xFF1A73E8.toInt()
    private val yellow = 0xFFFFEB3B.toInt()

    /**
     * A white plus centred at [centre] (a fraction of the drawable's width and height), its arms
     * reaching [arm] each way and [thickness] each side of the middle: a mark, not a plate.
     */
    private fun plus(centre: Float = 0.5f, arm: Float = 0.1f, thickness: Float = 0.03f): Drawable {
        fun bar(halfWidth: Float, halfHeight: Float) = InsetDrawable(
            ColorDrawable(Color.WHITE),
            centre - halfWidth, centre - halfHeight, 1 - centre - halfWidth, 1 - centre - halfHeight,
        )
        return LayerDrawable(arrayOf(bar(arm, thickness), bar(thickness, arm)))
    }

    private fun alpha(mask: Bitmap, x: Float, y: Float) = mask.getPixel((x * mask.width).roundToInt(), (y * mask.height).roundToInt()) ushr 24

    private fun assertPlusOnly(mask: Bitmap?, at: Float = 0.5f) {
        checkNotNull(mask)
        assertEquals(255, alpha(mask, at, at))
        // Inside the icon's shape but off the plus, and in a corner outside the shape.
        assertEquals(0, alpha(mask, 0.5f, 0.15f))
        assertEquals(0, alpha(mask, 0f, 0f))
    }

    @Test
    fun adaptiveIconsForegroundBecomesTheGlyph() {
        // White on yellow: too close in brightness to tell apart, but the foreground layer shows the shape.
        assertPlusOnly(derivedMonoMask(AdaptiveIconDrawable(ColorDrawable(yellow), plus()), 96))
    }

    @Test
    fun foregroundLandsWhereItIsDrawnAtEverySize() {
        // An off-centre mark, small and large: the foreground and the icon shape must line up at any size.
        // Layers reach a quarter beyond each edge, so 0.627 of the layer is 0.69 of the icon.
        listOf(64, 160).forEach { size ->
            val icon = AdaptiveIconDrawable(ColorDrawable(yellow), plus(centre = 0.627f))
            assertPlusOnly(derivedMonoMask(icon, size), at = 0.69f)
        }
    }

    @Test
    fun legacyIconsLightMarkBecomesTheGlyph() {
        val disc = ShapeDrawable(OvalShape()).apply { paint.color = blue }
        // No layers here to scale it up, so a larger plus to stand well clear of the 2% minimum.
        assertPlusOnly(derivedMonoMask(LayerDrawable(arrayOf(disc, plus(arm = 0.15f, thickness = 0.05f))), 96))
    }

    @Test
    fun aFlatIconHasNoGlyph() {
        assertNull(derivedMonoMask(AdaptiveIconDrawable(ColorDrawable(blue), ColorDrawable(blue)), 96))
    }

    @Test
    fun aPlainDiscForegroundHasNoGlyph() {
        // Its outline would be a filled disc, which reads as disabled.
        val disc = InsetDrawable(ShapeDrawable(OvalShape()).apply { paint.color = Color.WHITE }, 0.3f)
        assertNull(derivedMonoMask(AdaptiveIconDrawable(ColorDrawable(yellow), disc), 96))
    }

    @Test
    fun aMarkOnTheBackgroundLayerIsKept() {
        // The shield of a "shield and tick" icon can be on the background layer, the tick alone in front.
        val ground = LayerDrawable(arrayOf(ColorDrawable(blue), plus(centre = 0.35f, arm = 0.08f)))
        val mask = checkNotNull(derivedMonoMask(AdaptiveIconDrawable(ground, plus(centre = 0.6f)), 96))
        // Layers reach a quarter beyond each edge: 0.35 and 0.6 of the layer are 0.275 and 0.65 of the icon.
        assertEquals(255, alpha(mask, 0.275f, 0.275f))
        assertEquals(255, alpha(mask, 0.65f, 0.65f))
        assertEquals(0, alpha(mask, 0.5f, 0.15f))
    }

    @Test
    fun aThemedLayerLeftSolidOrEmptyIsNotUsed() {
        fun themed(monochrome: Drawable): Bitmap? {
            val icon = AdaptiveIconDrawable(ColorDrawable(blue), plus(), monochrome)
            return themedMask(icon, monochrome, 96)
        }
        // The whole layer filled, or a square in the middle of it: a solid block in Mono.
        assertNull(themed(ColorDrawable(Color.BLACK)))
        assertNull(themed(InsetDrawable(ColorDrawable(Color.BLACK), 0.3f)))
        assertNull(themed(ColorDrawable(Color.TRANSPARENT)))
        assertPlusOnly(themed(plus()))
    }

    @Test
    fun aMonogramIsALineDrawingInsideTheIcon() {
        // Latin, accented, wide and full-width letters, at a small and a large size.
        listOf("Balatro", "Ñandú", "Wallet", "Щука", "設定", "").forEach { label ->
            listOf(64, 160).forEach { size ->
                val mask = monogramMask(label, size)
                val pixels = IntArray(size * size).also { mask.getPixels(it, 0, size, 0, 0, size, size) }
                val ink = pixels.count { it ushr 24 >= 128 }.toFloat() / pixels.size
                assertTrue("$label at $size: $ink", ink in 0.08f..0.4f)
                // Nothing at the edges, and a gap all round between the letter and the outline.
                assertTrue(label, (0 until size).all { i -> listOf(i, i * size, i * size + size - 1, (size - 1) * size + i).all { pixels[it] ushr 24 == 0 } })
                assertEquals(label, 0, alpha(mask, 0.5f, 0.23f))
                assertEquals(label, 0, alpha(mask, 0.5f, 0.77f))
                assertEquals(label, 0, alpha(mask, 0.23f, 0.5f))
                assertEquals(label, 0, alpha(mask, 0.77f, 0.5f))
            }
        }
    }

    @Test
    fun everyAppGetsAOneColourIconInMono() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val icons = IconCache(context) { 96 }
        val apps = checkNotNull(context.getSystemService(LauncherApps::class.java)).getActivityList(null, Process.myUserHandle())
        assertTrue(apps.isNotEmpty())
        apps.forEach { info ->
            val app = AppInfo("0/${info.componentName.flattenToString()}", info.label.toString(), info)
            assertTrue(app.key, icons.load(app, mono = true).mask)
        }
    }
}

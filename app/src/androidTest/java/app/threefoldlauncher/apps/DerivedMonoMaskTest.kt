package app.threefoldlauncher.apps

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.OvalShape
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * #189: Mono derives a glyph for icons with no monochrome layer, drawn through real drawables and
 * bitmaps. The derivation itself is tested on the JVM (`MonoGlyphTest`).
 */
@RunWith(AndroidJUnit4::class)
class DerivedMonoMaskTest {

    private val size = 96
    private val blue = 0xFF1A73E8.toInt()
    private val yellow = 0xFFFFEB3B.toInt()

    /** A white dot in the middle of an otherwise clear layer. */
    private fun dot(colour: Int = Color.WHITE): Drawable =
        InsetDrawable(ShapeDrawable(OvalShape()).apply { paint.color = colour }, 0.35f)

    private fun alpha(mask: Bitmap, x: Int, y: Int) = mask.getPixel(x, y) ushr 24

    private fun assertDotOnly(mask: Bitmap?) {
        checkNotNull(mask)
        assertEquals(255, alpha(mask, size / 2, size / 2))
        // Inside the icon's shape but off the dot, and in a corner outside the shape.
        assertEquals(0, alpha(mask, size / 2, size / 8))
        assertEquals(0, alpha(mask, 0, 0))
    }

    @Test
    fun adaptiveIconsForegroundBecomesTheGlyph() {
        // White on yellow: too close in brightness to tell apart, but the foreground layer shows the shape.
        assertDotOnly(derivedMonoMask(AdaptiveIconDrawable(ColorDrawable(yellow), dot()), size))
    }

    @Test
    fun legacyIconsLightMarkBecomesTheGlyph() {
        val disc = ShapeDrawable(OvalShape()).apply { paint.color = blue }
        assertDotOnly(derivedMonoMask(LayerDrawable(arrayOf(disc, dot())), size))
    }

    @Test
    fun aFlatIconHasNoGlyph() {
        assertNull(derivedMonoMask(AdaptiveIconDrawable(ColorDrawable(blue), ColorDrawable(blue)), size))
    }
}

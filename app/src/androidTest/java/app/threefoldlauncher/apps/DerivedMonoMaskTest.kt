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
import kotlin.math.roundToInt

/**
 * #189: Mono derives a glyph for icons with no monochrome layer, drawn through real drawables and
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
}

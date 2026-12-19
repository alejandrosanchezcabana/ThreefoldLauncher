package app.threefoldlauncher.home

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLayoutTest {
    @Test
    fun phonesUprightGetOneColumn() {
        assertEquals(HomeLayout.Compact, HomeLayout.of(360.dp, 900.dp))
        assertEquals(HomeLayout.Compact, HomeLayout.of(599.dp, 900.dp))
    }

    @Test
    fun foldablesAndTabletsUprightGetACentredColumn() {
        assertEquals(HomeLayout.Medium, HomeLayout.of(600.dp, 900.dp))
        // A 2208×1840 foldable at 420dpi, turned upright.
        assertEquals(HomeLayout.Medium, HomeLayout.of(701.dp, 900.dp))
        assertEquals(HomeLayout.Medium, HomeLayout.of(839.dp, 900.dp))
    }

    @Test
    fun wideWindowsGetTwoPanes() {
        assertEquals(HomeLayout.Expanded, HomeLayout.of(840.dp, 900.dp))
        // The same foldable as it opens.
        assertEquals(HomeLayout.Expanded, HomeLayout.of(841.dp, 900.dp))
        assertEquals(HomeLayout.Expanded, HomeLayout.of(1280.dp, 900.dp))
    }

    /** A folded foldable, or a small phone, on its side: one column would be all clock and widgets. */
    @Test
    fun shortWindowsGetTwoPanesFromAMediumWidth() {
        assertEquals(HomeLayout.Expanded, HomeLayout.of(797.dp, 411.dp))
        assertEquals(HomeLayout.Expanded, HomeLayout.of(600.dp, 479.dp))
        assertEquals(HomeLayout.Medium, HomeLayout.of(600.dp, 480.dp))
        assertEquals(HomeLayout.Compact, HomeLayout.of(411.dp, 400.dp))
    }
}

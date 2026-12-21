package app.threefoldlauncher.widgets

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSizeTest {

    @Test
    fun `the size a widget asks for wins over its smallest size`() {
        assertEquals("4×2", WidgetSize.of(4, 2, minWidthDp = 40f, minHeightDp = 40f).toString())
    }

    @Test
    fun `a widget that names no cells gets the ones its smallest size takes`() {
        assertEquals(WidgetSize(1, 1), WidgetSize.of(0, 0, 40f, 40f))
        assertEquals(WidgetSize(2, 1), WidgetSize.of(0, 0, 41f, 40f))
        assertEquals(WidgetSize(4, 2), WidgetSize.of(0, 0, 250f, 110f))
    }

    @Test
    fun `a size rounded up to a whole pixel takes no extra cell`() {
        // 110dp and 40dp at 420 and 450dpi.
        assertEquals(WidgetSize(2, 1), WidgetSize.of(0, 0, 110.1f, 40.18f))
    }

    @Test
    fun `half an answer counts as none`() {
        assertEquals(WidgetSize(2, 2), WidgetSize.of(4, 0, 110f, 110f))
    }

    @Test
    fun `a widget with no size at all still takes a cell`() {
        assertEquals(WidgetSize(1, 1), WidgetSize.of(0, 0, 0f, 0f))
    }
}

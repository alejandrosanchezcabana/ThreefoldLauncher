package app.threefoldlauncher.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetsBackupTest {

    private val clock = "0/com.clock/com.clock.Widget"
    private val mail = "0/com.mail/com.mail.Inbox"

    private val layout = WidgetLayout(
        row = listOf(listOf(1, 2), listOf(3)),
        page = listOf(4),
        widths = mapOf(2 to CellWidth.Wide),
        height = RowHeight.Short,
        extraPages = listOf(emptyList(), listOf(5)),
    )
    private val providers = mapOf(1 to clock, 2 to mail, 3 to clock, 4 to mail, 5 to clock)

    @Test
    fun aLayoutComesBackWithNewIds() {
        val saved = SavedWidgets.decode(SavedWidgets.of(layout, providers).encode())!!
        assertEquals(SavedWidgets.of(layout, providers), saved)
        assertEquals(
            WidgetLayout(
                row = listOf(listOf(11, 12), listOf(13)),
                page = listOf(14),
                widths = mapOf(11 to CellWidth.Wide, 13 to CellWidth.Half),
                height = RowHeight.Short,
                extraPages = listOf(emptyList(), listOf(15)),
            ),
            saved.toLayout(listOf(11, 12, 13, 14, 15)),
        )
    }

    @Test
    fun widgetsWhoseAppIsGoneAreLeftOut() {
        val saved = SavedWidgets.of(layout, mapOf(1 to clock, 4 to mail))
        assertEquals(listOf(SavedCell(CellWidth.Wide, listOf(SavedWidget(1, clock)))), saved.row)
        assertEquals(listOf(SavedWidget(4, mail)), saved.page)
        // An added page stays, even with nothing left on it.
        assertEquals(listOf(emptyList<SavedWidget>(), emptyList()), saved.extraPages)
    }

    @Test
    fun aPlacedWidgetStandsForTheSameOneThenForItsProvider() {
        val saved = SavedWidgets(page = listOf(SavedWidget(9, clock), SavedWidget(3, clock), SavedWidget(4, clock), SavedWidget(5, mail)))
        // 3 is the very same widget, so it isn't given to 9; 4 is another app's here, so it doesn't match.
        assertEquals(listOf(7, 3, null, 4), saved.reuse(mapOf(3 to clock, 4 to mail, 7 to clock)))
        assertEquals(listOf(null, null, null, null), saved.reuse(emptyMap()))
    }

    @Test
    fun otherTextIsNotWidgets() {
        assertNull(SavedWidgets.decode(""))
        assertNull(SavedWidgets.decode("{}"))
        assertNull(SavedWidgets.decode("""{"row":[],"page":[{"id":1}],"extraPages":[]}"""))
        assertNull(SavedWidgets.decode("""{"row":[],"page":[{"id":1,"provider":"0/a/b;2=0/c/d"}],"extraPages":[]}"""))
    }

    @Test
    fun moreThanAnyoneWouldPlaceIsRefused() {
        fun widgets(count: Int) = SavedWidgets(page = List(count) { SavedWidget(it, clock) })
        fun pages(count: Int) = SavedWidgets(extraPages = List(count) { emptyList() })
        for (saved in listOf(widgets(SavedWidgets.MAX_WIDGETS), pages(SavedWidgets.MAX_PAGES))) assertEquals(saved, SavedWidgets.decode(saved.encode()))
        assertNull(SavedWidgets.decode(widgets(SavedWidgets.MAX_WIDGETS + 1).encode()))
        assertNull(SavedWidgets.decode(pages(SavedWidgets.MAX_PAGES + 1).encode()))
        assertNull(SavedWidgets.decode(SavedWidgets(page = listOf(SavedWidget(1, "0/" + "a".repeat(2_000)))).encode()))
    }

    @Test
    fun widgetsToSetUpRoundTrip() {
        val toSetUp = mapOf(12 to clock, 20 to "0/a/a.B\$C")
        assertEquals(toSetUp, WidgetIds.parseToSetUp(WidgetIds.formatToSetUp(toSetUp)))
        assertEquals(emptyMap<Int, String>(), WidgetIds.parseToSetUp(null))
        assertEquals(emptyMap<Int, String>(), WidgetIds.parseToSetUp(WidgetIds.formatToSetUp(emptyMap())))
    }
}

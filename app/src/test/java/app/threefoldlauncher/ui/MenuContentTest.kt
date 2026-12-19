package app.threefoldlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class MenuContentTest {
    private fun entry(label: String) = MenuEntry(label) {}

    private fun MenuContent.labels() = groups.map { group -> group.map { it.label } }

    @Test
    fun theDestructiveEntryIsAGroupOfItsOwnAtTheEnd() {
        val menu = MenuContent(listOf(listOf(entry("a"), entry("b")), listOf(entry("c"))), destructive = entry("remove"))
        assertEquals(listOf(listOf("a", "b"), listOf("c"), listOf("remove")), menu.labels())
    }

    @Test
    fun emptyGroupsAreLeftOut() {
        val menu = MenuContent(listOf(emptyList(), listOf(entry("a")), emptyList()))
        assertEquals(listOf(listOf("a")), menu.labels())
        assertEquals(listOf(listOf("remove")), MenuContent(listOf(emptyList()), destructive = entry("remove")).labels())
    }
}

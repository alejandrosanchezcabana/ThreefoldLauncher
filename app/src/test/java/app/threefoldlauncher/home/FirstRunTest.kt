package app.threefoldlauncher.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstRunTest {

    private val all = FirstRunStep.entries.toSet()

    @Test
    fun `a fresh install starts with nothing done`() {
        assertEquals(emptySet<FirstRunStep>(), FirstRun.sync(null, hasFavorites = false))
    }

    @Test
    fun `an update with favorites skips the checklist`() {
        assertEquals(all, FirstRun.sync(null, hasFavorites = true))
    }

    @Test
    fun `only the first sync without favorites starts a first run`() {
        assertTrue(FirstRun.starts(null, FirstRun.sync(null, hasFavorites = false)))
        assertFalse(FirstRun.starts(null, FirstRun.sync(null, hasFavorites = true)))
        assertFalse(FirstRun.starts(emptySet(), FirstRun.sync(emptySet(), hasFavorites = false)))
    }

    @Test
    fun `the first favorite ticks its step, and removing it doesn't untick it`() {
        val added = FirstRun.sync(setOf(FirstRunStep.Style), hasFavorites = true)
        assertEquals(setOf(FirstRunStep.Style, FirstRunStep.Favorite), added)
        assertEquals(added, FirstRun.sync(added, hasFavorites = false))
    }

    @Test
    fun `it shows from when it's known until every step but the weather is done`() {
        assertFalse(FirstRun.shows(null))
        assertTrue(FirstRun.shows(emptySet()))
        assertTrue(FirstRun.shows(all - FirstRunStep.Style))
        assertFalse(FirstRun.shows(all - FirstRunStep.Weather))
        assertFalse(FirstRun.shows(all))
    }

    @Test
    fun `steps this build doesn't know are skipped`() {
        assertEquals(setOf(FirstRunStep.Favorite), FirstRun.parse(setOf("Favorite", "Unknown")))
    }
}

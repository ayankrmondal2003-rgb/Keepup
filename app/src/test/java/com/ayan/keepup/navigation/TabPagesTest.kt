package com.ayan.keepup.navigation

import androidx.lifecycle.Lifecycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The tab pages kept built (bar smoothness): only the page on screen runs, never past the screen itself. */
@RunWith(RobolectricTestRunner::class)
class TabPagesTest {

    @Test
    fun aPageRunsOnlyWhileOnScreenAndNeverPastTheScreen() {
        val page = PageLifecycleOwner()
        page.parentState = Lifecycle.State.RESUMED
        assertEquals("built but hidden", Lifecycle.State.CREATED, page.lifecycle.currentState)
        page.active = true
        assertEquals("on screen", Lifecycle.State.RESUMED, page.lifecycle.currentState)
        page.parentState = Lifecycle.State.CREATED
        assertEquals("Stoic went to the background", Lifecycle.State.CREATED, page.lifecycle.currentState)
        page.parentState = Lifecycle.State.STARTED
        assertEquals("back, not yet resumed", Lifecycle.State.STARTED, page.lifecycle.currentState)
        page.active = false
        assertEquals("another tab opened", Lifecycle.State.CREATED, page.lifecycle.currentState)
    }

    @Test
    fun aPageEndsWithTheScreenAndStaysEnded() {
        val page = PageLifecycleOwner()
        page.parentState = Lifecycle.State.RESUMED
        page.active = true
        page.parentState = Lifecycle.State.DESTROYED
        assertEquals("the screen's end is not mirrored by itself", Lifecycle.State.RESUMED, page.lifecycle.currentState)
        page.destroy()
        assertEquals(Lifecycle.State.DESTROYED, page.lifecycle.currentState)
        page.parentState = Lifecycle.State.RESUMED
        assertEquals("an ended page never comes back", Lifecycle.State.DESTROYED, page.lifecycle.currentState)
    }

    @Test
    fun theTabStateOpensTabPagesOnlyAndSurvivesBeingSaved() {
        val tabs = TabState(StoicTab.Progress)
        tabs.select(StoicTab.Studio)
        assertEquals(StoicTab.Studio, tabs.selected)
        assertThrows(IllegalArgumentException::class.java) { tabs.select(StoicTab.Record) }
        assertEquals(listOf(StoicTab.Progress, StoicTab.Ranks, StoicTab.Studio, StoicTab.Profile), TabPageOrder)
        val saved = with(TabState.Saver) { androidx.compose.runtime.saveable.SaverScope { true }.save(tabs) }
        assertEquals(StoicTab.Studio, TabState.Saver.restore(saved!!)!!.selected)
    }
}

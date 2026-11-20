package com.kayumars.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * addToDock must evict the last dock icon onto the real page capacity
 * (columns * 6), not a hardcoded 24, otherwise icons are pushed to a new page
 * while the current page still has free cells (5/6-column layouts).
 */
class IosLayoutStateDockTest {

    @Test
    fun bumpedDockIconUsesRealPageCapacity() {
        val state = IosLayoutState()
        state.dock.addAll(listOf("a", "b"))
        state.pages.add((0 until 29).map { IosLayoutState.HomeSlot.app("p$it") }.toMutableList())

        state.addToDock("c", maxDock = 2, pageCapacity = 30)

        assertEquals(listOf("a", "c"), state.dock)
        assertEquals(1, state.pages.size)
        assertEquals(30, state.pages[0].size)
        assertEquals("b", state.pages[0].last().pkg)
    }

    @Test
    fun fullPageStillGrowsToANewPage() {
        val state = IosLayoutState()
        state.dock.addAll(listOf("a", "b"))
        state.pages.add((0 until 30).map { IosLayoutState.HomeSlot.app("p$it") }.toMutableList())

        state.addToDock("c", maxDock = 2, pageCapacity = 30)

        assertEquals(2, state.pages.size)
        assertEquals("b", state.pages[1].single().pkg)
    }
}

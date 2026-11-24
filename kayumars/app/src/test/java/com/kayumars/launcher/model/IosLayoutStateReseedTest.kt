package com.kayumars.launcher.model

import com.kayumars.launcher.bridge.AppEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * B9: an `initialized=true` state with no slots anywhere must reseed instead of
 * leaving a permanently empty home; a populated layout must never be reseeded.
 */
class IosLayoutStateReseedTest {

    private fun app(pkg: String, label: String = pkg) = AppEntry(pkg = pkg, label = label)

    private val installed = listOf(
        app("com.android.dialer", "Phone"),
        app("com.android.chrome", "Chrome"),
        app("com.example.notes", "Notes"),
        app("com.example.maps", "Maps"),
        app("com.example.mail", "Mail"),
        app("com.example.photos", "Photos"),
        app("com.example.music", "Music"),
        app("com.example.files", "Files")
    )

    @Test
    fun initializedButEmpty_reseedsHome() {
        val state = IosLayoutState()
        state.initialized = true
        state.pages.add(mutableListOf())

        state.seedIfNeeded(installed, pageCapacity = 24, dockCapacity = 4)

        assertTrue("home must be repopulated", state.pages.any { it.isNotEmpty() })
        assertTrue("dock must be repopulated", state.dock.isNotEmpty())
    }

    @Test
    fun initializedWithContent_isNotReseeded() {
        val state = IosLayoutState()
        state.initialized = true
        state.pages.add(mutableListOf(IosLayoutState.HomeSlot.app("com.example.maps")))

        state.seedIfNeeded(installed, pageCapacity = 24, dockCapacity = 4)

        assertEquals(1, state.pages.size)
        assertEquals(listOf("com.example.maps"), state.pages[0].map { it.pkg })
        assertTrue(state.dock.isEmpty())
    }

    @Test
    fun emptyScan_neverWipesSavedLayout() {
        val state = IosLayoutState()
        state.initialized = true
        state.pages.add(mutableListOf(IosLayoutState.HomeSlot.app("com.example.maps")))

        state.seedIfNeeded(emptyList(), pageCapacity = 24, dockCapacity = 4)

        assertEquals(listOf("com.example.maps"), state.pages[0].map { it.pkg })
    }
}
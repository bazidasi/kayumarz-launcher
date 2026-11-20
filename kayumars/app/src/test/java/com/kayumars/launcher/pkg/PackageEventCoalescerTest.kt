package com.kayumars.launcher.pkg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageEventCoalescerTest {

    @Test
    fun burstYieldsOneScanBatchWithUniquePackages() {
        val c = PackageEventCoalescer()
        c.record("com.a")
        c.record("com.b")
        c.record("com.a") // e.g. replace + added for the same package
        c.record(null)
        c.record("")

        assertEquals(setOf("com.a", "com.b"), c.drain())
    }

    @Test
    fun drainClearsPending() {
        val c = PackageEventCoalescer()
        c.record("com.a")
        c.drain()
        assertTrue(c.drain().isEmpty())
    }

    @Test
    fun windowStartsEmptyAndClosesWhenDrained() {
        val c = PackageEventCoalescer()
        assertTrue(c.isEmpty())
        c.record("com.a")
        assertTrue(!c.isEmpty())
        c.record("com.b")
        assertTrue(!c.isEmpty())
        c.drain()
        assertTrue(c.isEmpty())
    }
}

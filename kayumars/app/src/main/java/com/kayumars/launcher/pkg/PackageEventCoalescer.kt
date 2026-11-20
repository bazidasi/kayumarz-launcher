package com.kayumars.launcher.pkg

/**
 * Coalesces package broadcasts (install/update/uninstall bursts, e.g. a Play
 * Store update of N apps) into one batch. The caller debounces [drain] so a
 * single rescan and one icon-invalidation pass cover the burst.
 */
internal class PackageEventCoalescer {
    private val pending = LinkedHashSet<String>()

    fun record(pkg: String?) {
        if (pkg.isNullOrEmpty()) return
        synchronized(pending) { pending.add(pkg) }
    }

    fun isEmpty(): Boolean = synchronized(pending) { pending.isEmpty() }

    /** Returns the packages collected since the last drain and clears them. */
    fun drain(): Set<String> = synchronized(pending) {
        val out = pending.toSet()
        pending.clear()
        out
    }
}

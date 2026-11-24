package com.kayumars.launcher.pkg

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * B11: candidates arrive personal-profile-first, so de-duplication must keep the
 * personal copy of a package and still list work-only apps.
 */
class AppIndexerDedupeTest {

    private fun candidate(pkg: String, label: String = pkg, serial: Int = 0) =
        AppIndexer.Candidate(pkg = pkg, label = label, flags = 0, category = -1, userSerial = serial)

    @Test
    fun keepsFirstCandidatePerPackage() {
        val out = AppIndexer.dedupeByPackage(
            listOf(
                candidate("com.example.mail", "Mail", 0),
                candidate("com.example.mail", "Work Mail", 1234),
                candidate("com.example.chat", "Chat", 0)
            )
        )

        assertEquals(listOf("com.example.mail", "com.example.chat"), out.map { it.pkg })
        assertEquals(listOf(0, 0), out.map { it.userSerial })
    }

    @Test
    fun keepsWorkOnlyApps() {
        val out = AppIndexer.dedupeByPackage(
            listOf(
                candidate("com.example.calendar", "Calendar", 0),
                candidate("com.example.workdocs", "Work Docs", 1234)
            )
        )

        assertEquals(listOf("com.example.calendar", "com.example.workdocs"), out.map { it.pkg })
        assertEquals(1234, out[1].userSerial)
    }
}
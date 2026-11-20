package com.kayumars.launcher.pkg

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The Kotlin fallback must mirror the Rust rule order so a native-core failure
 * produces the same buckets the user expects.
 */
class AppClassifierTest {

    @Test
    fun gameHintWinsOverKeywords() {
        assertEquals("GAMES", AppClassifier.classify("com.example.cards", "Cards", 0))
    }

    @Test
    fun messagingIsSocial() {
        assertEquals("SOCIAL", AppClassifier.classify("org.telegram.messenger", "Telegram", -1))
        assertEquals("SOCIAL", AppClassifier.classify("com.whatsapp", "WhatsApp", -1))
    }

    @Test
    fun officeAndFinanceAreProductivity() {
        assertEquals("PRODUCTIVITY", AppClassifier.classify("notion.id", "Notion", -1))
        assertEquals("PRODUCTIVITY", AppClassifier.classify("com.google.android.gm", "Gmail", -1))
        assertEquals("PRODUCTIVITY", AppClassifier.classify("com.example.bank", "Bank", -1))
    }

    @Test
    fun mediaIsCreativity() {
        assertEquals("CREATIVITY", AppClassifier.classify("com.google.android.apps.photos", "Photos", -1))
        assertEquals("CREATIVITY", AppClassifier.classify("com.spotify.music", "Spotify", -1))
    }

    @Test
    fun browsersAndSettingsAreUtilities() {
        assertEquals("UTILITIES", AppClassifier.classify("com.android.chrome", "Chrome", -1))
        assertEquals("UTILITIES", AppClassifier.classify("com.android.settings", "Settings", -1))
    }

    @Test
    fun unknownPackageIsOther() {
        assertEquals("OTHER", AppClassifier.classify("com.acme.zzz", "Zzz", -1))
    }
}

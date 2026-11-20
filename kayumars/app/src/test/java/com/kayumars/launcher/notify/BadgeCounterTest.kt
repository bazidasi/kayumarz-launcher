package com.kayumars.launcher.notify

import org.junit.Assert.assertEquals
import org.junit.Test

class BadgeCounterTest {

    @Test
    fun prefersNotificationNumber() {
        val counts = computeBadgeCounts(listOf(BadgeNotification("com.chat", number = 3)))
        assertEquals(3, counts["com.chat"])
    }

    @Test
    fun fallsBackToCountingNotifications() {
        val counts = computeBadgeCounts(
            listOf(
                BadgeNotification("com.chat"),
                BadgeNotification("com.chat"),
                BadgeNotification("com.mail", number = 2)
            )
        )
        assertEquals(2, counts["com.chat"])
        assertEquals(2, counts["com.mail"])
    }

    @Test
    fun mixesNumberAndPlainNotifications() {
        val counts = computeBadgeCounts(
            listOf(BadgeNotification("com.chat", number = 2), BadgeNotification("com.chat"))
        )
        assertEquals(3, counts["com.chat"])
    }

    @Test
    fun skipsOngoingAndGroupSummary() {
        val counts = computeBadgeCounts(
            listOf(
                BadgeNotification("com.chat", number = 5, groupSummary = true),
                BadgeNotification("com.chat"),
                BadgeNotification("com.music", ongoing = true)
            )
        )
        assertEquals(1, counts["com.chat"])
        assertEquals(null, counts["com.music"])
    }

    @Test
    fun ignoresBlankPackages() {
        val counts = computeBadgeCounts(listOf(BadgeNotification(null), BadgeNotification("")))
        assertEquals(0, counts.size)
    }
}

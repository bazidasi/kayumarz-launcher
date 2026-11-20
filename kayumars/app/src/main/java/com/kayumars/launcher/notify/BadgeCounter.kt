package com.kayumars.launcher.notify

/**
 * One notification reduced to the fields that matter for badge counts.
 * Kept dependency-free so the counting rules are unit-testable on the JVM.
 */
internal data class BadgeNotification(
    val pkg: String?,
    val number: Int = 0,
    val ongoing: Boolean = false,
    val groupSummary: Boolean = false
)

/**
 * Badge value per package:
 * - skip ongoing notifications and group summaries (the summary is not a new item);
 * - prefer `Notification.number` when it is > 0 (one chat thread with 3 unread);
 * - otherwise each notification counts as one.
 */
internal fun computeBadgeCounts(notifications: Iterable<BadgeNotification>): Map<String, Int> {
    val out = HashMap<String, Int>()
    for (n in notifications) {
        if (n.ongoing || n.groupSummary) continue
        val pkg = n.pkg?.takeIf { it.isNotEmpty() } ?: continue
        out[pkg] = (out[pkg] ?: 0) + if (n.number > 0) n.number else 1
    }
    return out
}

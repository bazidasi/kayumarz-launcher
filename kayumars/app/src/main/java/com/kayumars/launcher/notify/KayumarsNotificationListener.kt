package com.kayumars.launcher.notify

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.ConcurrentHashMap

class KayumarsNotificationListener : NotificationListenerService() {

    fun interface BadgeUpdateListener {
        fun onBadgesUpdated()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        rebuildCounts()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        rebuildCounts()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        rebuildCounts()
    }

    private fun rebuildCounts() {
        try {
            val active = activeNotifications
            val samples = ArrayList<BadgeNotification>(active?.size ?: 0)
            if (active != null) {
                for (sbn in active) {
                    if (sbn == null) continue
                    val n = sbn.notification
                    samples.add(
                        BadgeNotification(
                            pkg = sbn.packageName,
                            number = n?.number ?: 0,
                            ongoing = sbn.isOngoing,
                            groupSummary = n?.let {
                                it.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0
                            } ?: false
                        )
                    )
                }
            }
            val next = computeBadgeCounts(samples)
            counts.clear()
            counts.putAll(next)
            listener?.onBadgesUpdated()
        } catch (_: Exception) {}
    }

    companion object {
        private val counts = ConcurrentHashMap<String, Int>()
        @Volatile
        private var listener: BadgeUpdateListener? = null

        @JvmStatic
        fun setBadgeUpdateListener(l: BadgeUpdateListener?) {
            listener = l
        }

        @JvmStatic
        fun getBadgeCount(pkg: String?, badgesEnabled: Boolean, mutedPkgs: Set<String>?): Int {
            if (!badgesEnabled || pkg == null) return 0
            if (mutedPkgs != null && mutedPkgs.contains(pkg)) return 0
            return (counts[pkg] ?: 0).coerceAtLeast(0)
        }

        @JvmStatic
        fun isNotificationAccessGranted(context: Context): Boolean {
            return try {
                val flat = Settings.Secure.getString(
                    context.contentResolver,
                    "enabled_notification_listeners"
                ) ?: return false
                val cn = ComponentName(context, KayumarsNotificationListener::class.java)
                flat.contains(cn.flattenToString()) || flat.contains(context.packageName)
            } catch (_: Exception) {
                false
            }
        }
    }
}

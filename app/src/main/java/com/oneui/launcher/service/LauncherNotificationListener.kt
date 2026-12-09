package com.oneui.launcher.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.ConcurrentHashMap

class LauncherNotificationListener : NotificationListenerService() {

    companion object {
        private val badgeCounts = ConcurrentHashMap<String, Int>()
        var onBadgesUpdated: (() -> Unit)? = null

        fun getCount(packageName: String): Int = badgeCounts[packageName] ?: 0
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        recount()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        recount()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        recount()
    }

    private fun recount() {
        try {
            val active = activeNotifications ?: return
            val map = HashMap<String, Int>()
            for (sbn in active) {
                if (sbn.isOngoing) continue
                map[sbn.packageName] = (map[sbn.packageName] ?: 0) + 1
            }
            badgeCounts.clear()
            badgeCounts.putAll(map)
            onBadgesUpdated?.invoke()
        } catch (_: Exception) {
        }
    }
}

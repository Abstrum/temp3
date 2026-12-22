package com.nethelper.dnsguard

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Removes the Android system's "Private DNS server cannot be accessed" message.
 * Notifications from every other app are never opened or read.
 */
class NotifBlocker : NotificationListenerService() {

    private val systemPackages = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.networkstack",
        "com.google.android.networkstack"
    )

    override fun onListenerConnected() {
        try {
            activeNotifications?.forEach { check(it) }
        } catch (_: Exception) {
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn != null) check(sbn)
    }

    private fun check(sbn: StatusBarNotification) {
        if (DnsEnforcer.host(this).isBlank()) return
        if (sbn.packageName !in systemPackages) return
        val extras = sbn.notification?.extras ?: return
        val text = listOf(
            extras.getCharSequence(Notification.EXTRA_TITLE),
            extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
        ).joinToString(" ") { it?.toString() ?: "" }
        if (text.contains("private dns", true)) {
            try {
                cancelNotification(sbn.key)
            } catch (_: Exception) {
            }
        }
    }
}

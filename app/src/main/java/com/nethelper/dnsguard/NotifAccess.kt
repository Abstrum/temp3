package com.nethelper.dnsguard

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

/** Turns the notification listener on/off using the same WRITE_SECURE_SETTINGS permission. */
object NotifAccess {
    private const val KEY = "enabled_notification_listeners"

    private fun me(ctx: Context) = ComponentName(ctx, NotifBlocker::class.java)

    private fun entries(ctx: Context): MutableList<String> {
        val cur = Settings.Secure.getString(ctx.contentResolver, KEY) ?: ""
        return cur.split(':').filter { it.isNotBlank() }.toMutableList()
    }

    private fun isMe(ctx: Context, entry: String): Boolean =
        ComponentName.unflattenFromString(entry) == me(ctx)

    fun isEnabled(ctx: Context): Boolean = entries(ctx).any { isMe(ctx, it) }

    fun enable(ctx: Context) {
        if (!DnsEnforcer.granted(ctx) || isEnabled(ctx)) return
        try {
            val list = entries(ctx)
            list.add(me(ctx).flattenToString())
            Settings.Secure.putString(ctx.contentResolver, KEY, list.joinToString(":"))
        } catch (_: Exception) {
        }
    }

    fun disable(ctx: Context) {
        if (!DnsEnforcer.granted(ctx)) return
        try {
            val list = entries(ctx)
            list.removeAll { isMe(ctx, it) }
            Settings.Secure.putString(ctx.contentResolver, KEY, list.joinToString(":"))
        } catch (_: Exception) {
        }
    }
}

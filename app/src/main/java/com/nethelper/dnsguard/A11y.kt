package com.nethelper.dnsguard

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

object A11y {
    private fun me(ctx: Context) = ComponentName(ctx, GuardService::class.java)

    private fun entries(ctx: Context): MutableList<String> {
        val cur = Settings.Secure.getString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: ""
        return cur.split(':').filter { it.isNotBlank() }.toMutableList()
    }

    private fun isMe(ctx: Context, entry: String): Boolean =
        ComponentName.unflattenFromString(entry) == me(ctx)

    fun isEnabled(ctx: Context): Boolean {
        val on = Settings.Secure.getInt(
            ctx.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0
        ) == 1
        return on && entries(ctx).any { isMe(ctx, it) }
    }

    /** Turns on the guard service and the notification block. */
    fun enable(ctx: Context) {
        if (!DnsEnforcer.granted(ctx)) return
        NotifAccess.enable(ctx)
        if (isEnabled(ctx)) return
        try {
            val list = entries(ctx)
            if (list.none { isMe(ctx, it) }) list.add(me(ctx).flattenToString())
            Settings.Secure.putString(
                ctx.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                list.joinToString(":")
            )
            Settings.Secure.putInt(ctx.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        } catch (_: Exception) {
        }
    }

    /** Turns off the guard service and the notification block. */
    fun disable(ctx: Context) {
        if (!DnsEnforcer.granted(ctx)) return
        NotifAccess.disable(ctx)
        try {
            val list = entries(ctx)
            list.removeAll { isMe(ctx, it) }
            Settings.Secure.putString(
                ctx.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                list.joinToString(":")
            )
        } catch (_: Exception) {
        }
    }
}

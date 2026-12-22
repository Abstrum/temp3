package com.nethelper.dnsguard

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

object DnsEnforcer {
    private const val PREFS = "guard"
    private const val KEY_HOST = "host"
    private const val KEY_PAUSE = "pause_until"

    const val MODE_KEY = "private_dns_mode"
    const val SPEC_KEY = "private_dns_specifier"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun host(ctx: Context): String = prefs(ctx).getString(KEY_HOST, "") ?: ""

    fun setHost(ctx: Context, host: String) {
        prefs(ctx).edit().putString(KEY_HOST, host).apply()
    }

    fun pausedUntil(ctx: Context): Long = prefs(ctx).getLong(KEY_PAUSE, 0L)

    fun setPausedUntil(ctx: Context, t: Long) {
        prefs(ctx).edit().putLong(KEY_PAUSE, t).apply()
    }

    fun isPaused(ctx: Context): Boolean = System.currentTimeMillis() < pausedUntil(ctx)

    fun granted(ctx: Context): Boolean =
        ctx.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    fun validHost(h: String): Boolean =
        Regex("^[A-Za-z0-9]([A-Za-z0-9.-]*[A-Za-z0-9])?\\.[A-Za-z]{2,}$").matches(h)

    /** Puts Private DNS back to the saved hostname if anything changed it. */
    fun enforce(ctx: Context) {
        val host = host(ctx)
        if (host.isBlank() || !granted(ctx)) return
        try {
            val r = ctx.contentResolver
            val mode = Settings.Global.getString(r, MODE_KEY)
            val spec = Settings.Global.getString(r, SPEC_KEY)
            if (mode != "hostname") Settings.Global.putString(r, MODE_KEY, "hostname")
            if (spec != host) Settings.Global.putString(r, SPEC_KEY, host)
        } catch (_: Exception) {
        }
    }
}

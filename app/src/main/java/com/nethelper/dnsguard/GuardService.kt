package com.nethelper.dnsguard

import android.accessibilityservice.AccessibilityService
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class GuardService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastScan = 0L
    private var lastBounce = 0L

    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            DnsEnforcer.enforce(this@GuardService)
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            DnsEnforcer.enforce(this@GuardService)
            handler.postDelayed(this, 5_000)
        }
    }

    private val watched = listOf(
        "com.android.settings",
        "packageinstaller",
        "com.samsung.android.lool",
        "com.google.android.permissioncontroller"
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        val r = contentResolver
        r.registerContentObserver(Settings.Global.getUriFor(DnsEnforcer.MODE_KEY), false, observer)
        r.registerContentObserver(Settings.Global.getUriFor(DnsEnforcer.SPEC_KEY), false, observer)
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (DnsEnforcer.host(this).isBlank() || DnsEnforcer.isPaused(this)) return

        val isWindowChange = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        val now = System.currentTimeMillis()
        if (!isWindowChange && now - lastScan < 200) return
        lastScan = now

        val root = rootInActiveWindow ?: event.source ?: return
        val pkg = root.packageName?.toString() ?: return
        if (watched.none { pkg.contains(it) }) return

        // Private DNS settings always bounce unconditionally.
        if (hasText(root, "provider hostname", 0)) {
            bounce()
            return
        }

        if (hasText(root, "Network Helper", 0)) {
            if (pkg.contains("com.android.settings") && isPlainSettingsList(root)) {
                return
            }
            bounce()
        }
    }

    private fun isPlainSettingsList(root: AccessibilityNodeInfo): Boolean {
        // Detail screens (App Info, Accessibility service toggle) contain a Switch, Button, or action bar ID.
        // Plain list screens (Apps list, Accessibility > Installed apps) have a RecyclerView without those controls.
        val hasActionControls = hasNodeMatching(root, 0) { node ->
            val cls = node.className?.toString() ?: ""
            val id = node.viewIdResourceName ?: ""
            cls.contains("Switch", ignoreCase = true) ||
                cls.contains("CompoundButton", ignoreCase = true) ||
                cls.endsWith(".Button") ||
                id.endsWith(":id/button1") ||
                id.endsWith(":id/button2") ||
                id.endsWith(":id/button3")
        }
        if (hasActionControls) return false

        return hasNodeMatching(root, 0) { node ->
            val cls = node.className?.toString() ?: ""
            cls.contains("RecyclerView", ignoreCase = true)
        }
    }

    private fun hasNodeMatching(
        n: AccessibilityNodeInfo?,
        depth: Int,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): Boolean {
        if (n == null || depth > 40) return false
        if (predicate(n)) return true
        for (i in 0 until n.childCount) {
            if (hasNodeMatching(n.getChild(i), depth + 1, predicate)) return true
        }
        return false
    }

    private fun bounce() {
        val now = System.currentTimeMillis()
        if (now - lastBounce < 600) return
        lastBounce = now
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun hasText(n: AccessibilityNodeInfo?, needle: String, depth: Int): Boolean {
        if (n == null || depth > 40) return false
        if (n.text?.contains(needle, true) == true) return true
        if (n.contentDescription?.contains(needle, true) == true) return true
        for (i in 0 until n.childCount) {
            if (hasText(n.getChild(i), needle, depth + 1)) return true
        }
        return false
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        try {
            contentResolver.unregisterContentObserver(observer)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }
}

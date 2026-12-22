package com.nethelper.dnsguard

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class GuardService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastScan = 0L
    private var lastBounce = 0L
    private var lockView: View? = null
    private var failCount = 0
    private var lockedUntil = 0L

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

    // "Network Helper" works in any language. The rest are English-only, best effort.
    private val triggers = listOf(
        "Network Helper",
        "provider hostname",
        "Device admin apps",
        "Installed apps",
        "Installed services",
        "Downloaded apps"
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
        if (lockView != null) return
        if (DnsEnforcer.host(this).isBlank() || DnsEnforcer.isPaused(this)) return

        val now = System.currentTimeMillis()
        if (now - lastScan < 300) return
        lastScan = now

        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString() ?: return
        if (watched.none { pkg.contains(it) }) return

        if (matchesAny(root, 0)) {
            if (Totp.enabled()) showLock() else bounce()
        }
    }

    private fun bounce() {
        val now = System.currentTimeMillis()
        if (now - lastBounce < 600) return
        lastBounce = now
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun matchesAny(n: AccessibilityNodeInfo?, depth: Int): Boolean {
        if (n == null || depth > 40) return false
        for (t in triggers) {
            if (n.text?.contains(t, true) == true) return true
            if (n.contentDescription?.contains(t, true) == true) return true
        }
        for (i in 0 until n.childCount) {
            if (matchesAny(n.getChild(i), depth + 1)) return true
        }
        return false
    }

    private fun showLock() {
        if (lockView != null) return
        val dp = resources.displayMetrics.density
        val pad = (24 * dp).toInt()

        val title = TextView(this).apply {
            text = "Parent code required"
            textSize = 22f
            setTextColor(0xFFFFFFFF.toInt())
        }
        val msg = TextView(this).apply {
            text = "Enter the current 6-digit code from the authenticator app."
            textSize = 15f
            setTextColor(0xFFBBBBBB.toInt())
            setPadding(0, pad / 2, 0, pad / 2)
        }
        val code = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(6))
            hint = "000000"
            textSize = 24f
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF777777.toInt())
        }
        val err = TextView(this).apply { setTextColor(0xFFFF8A80.toInt()) }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF101418.toInt())
            setPadding(pad, pad * 3, pad, pad)
            isFocusableInTouchMode = true
        }

        fun cancel() {
            hideLock()
            performGlobalAction(GLOBAL_ACTION_HOME)
        }

        fun submit() {
            val now = System.currentTimeMillis()
            if (now < lockedUntil) {
                err.text = "Too many attempts. Try again later."
                return
            }
            if (Totp.verify(code.text.toString())) {
                failCount = 0
                DnsEnforcer.setPausedUntil(this@GuardService, now + 10 * 60 * 1000L)
                hideLock()
            } else {
                failCount++
                code.setText("")
                if (failCount >= 5) {
                    failCount = 0
                    lockedUntil = now + 5 * 60 * 1000L
                    err.text = "Too many attempts. Locked for 5 minutes."
                } else {
                    err.text = "Wrong code"
                }
            }
        }

        val back = View.OnKeyListener { _, keyCode, ev ->
            if (keyCode == KeyEvent.KEYCODE_BACK && ev.action == KeyEvent.ACTION_UP) {
                cancel()
                true
            } else {
                false
            }
        }
        code.setOnKeyListener(back)
        root.setOnKeyListener(back)

        val unlock = Button(this).apply {
            text = "Unlock"
            setOnClickListener { submit() }
        }
        val cancelBtn = Button(this).apply {
            text = "Cancel"
            setOnClickListener { cancel() }
        }

        root.addView(title)
        root.addView(msg)
        root.addView(code)
        root.addView(err)
        root.addView(unlock)
        root.addView(cancelBtn)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE
        )
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE

        try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm.addView(root, lp)
            lockView = root
            root.post {
                code.requestFocus()
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(code, InputMethodManager.SHOW_IMPLICIT)
            }
        } catch (_: Exception) {
            lockView = null
            bounce()
        }
    }

    private fun hideLock() {
        val v = lockView ?: return
        lockView = null
        try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm.removeView(v)
        } catch (_: Exception) {
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        // Switched off while the guard is meant to be running: switch it back on at once.
        if (DnsEnforcer.host(this).isNotBlank()) A11y.enable(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        hideLock()
        handler.removeCallbacks(tick)
        try {
            contentResolver.unregisterContentObserver(observer)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }
}

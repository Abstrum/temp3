package com.nethelper.dnsguard

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.security.MessageDigest
import java.text.DateFormat
import java.util.Date

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var input: EditText
    private lateinit var controls: LinearLayout
    private lateinit var passInput: EditText
    private lateinit var unlockBtn: Button

    private val passHash =
        "ee2f91e326a3cb3686385e7ccb80bd5ee54210cd1c6bd69e987feb98814b462fe32bb8bbb38423b8ac9ad734928f5c934f9a8804837bb9fad297c8c7f5b6cc64"

    private val adbCmd: String
        get() = "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }

        val notice = TextView(this).apply {
            textSize = 14f
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(0xFFFFF3CD.toInt())
            setTextColor(0xFF3D3000.toInt())
            text = "NOTICE - PARENTAL CONTROL\n\n" +
                "This app is a parental control tool installed by the phone's owner (a parent). " +
                "Its purpose is to keep the Private DNS filter (NextDNS) switched on so that " +
                "online games and other blocked sites stay blocked for a child using this phone.\n\n" +
                "It does two things only: it puts the Private DNS setting back if it is changed, " +
                "and it uses an accessibility service to check whether the Settings or uninstall " +
                "screens, or the Accessibility screens, are showing this app's name. If they are, it " +
                "asks for a parent code (a code that changes every minute, from the parent's " +
                "authenticator app) so the filter cannot be switched off.\n\n" +
                "It also has notification access, used only to remove the Android system's " +
                "\"Private DNS cannot be accessed\" message. It looks only at notifications posted " +
                "by the Android system itself and never opens or stores any other app's notifications.\n\n" +
                "Apart from that, it does not read messages, photos, location, passwords or any personal data, " +
                "it stores nothing, and it has no internet permission so it cannot send anything.\n\n" +
                "To remove it: open this app, enter the parent password, tap Stop, then uninstall it " +
                "from Settings > Apps."
        }
        root.addView(notice)
        root.addView(TextView(this).apply { height = pad })

        status = TextView(this).apply { textSize = 15f }
        root.addView(status)

        controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        passInput = EditText(this).apply {
            hint = "Parent password"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }
        unlockBtn = Button(this).apply {
            text = "Unlock settings"
            setOnClickListener { tryUnlock() }
        }
        root.addView(passInput)
        root.addView(unlockBtn)
        root.addView(controls)

        input = EditText(this).apply {
            hint = "Hostname"
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
            setText(DnsEnforcer.host(this@MainActivity))
        }
        controls.addView(input)

        fun button(label: String, action: () -> Unit) {
            controls.addView(Button(this).apply {
                text = label
                setOnClickListener { action() }
            })
        }

        button("Save and start") { saveAndStart() }
        button("Pause protection 10 min") { pause(true) }
        button("Resume protection") { pause(false) }
        button("Battery: allow background") { batteryExempt() }
        button("Copy ADB grant command") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("adb", adbCmd))
            toast("Copied")
        }
        button("Stop (turn guard off)") { stopGuard() }

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        if (DnsEnforcer.host(this).isNotBlank() && DnsEnforcer.granted(this)) startGuard()
        refresh()
    }

    override fun onStop() {
        super.onStop()
        lock()
    }

    private fun sha512Hex(text: String): String =
        MessageDigest.getInstance("SHA-512").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun tryUnlock() {
        val entered = sha512Hex(passInput.text.toString())
        val ok = MessageDigest.isEqual(entered.toByteArray(), passHash.lowercase().toByteArray())
        passInput.setText("")
        if (ok) {
            controls.visibility = View.VISIBLE
            passInput.visibility = View.GONE
            unlockBtn.visibility = View.GONE
        } else {
            toast("Wrong password")
        }
    }

    private fun lock() {
        controls.visibility = View.GONE
        passInput.visibility = View.VISIBLE
        unlockBtn.visibility = View.VISIBLE
        passInput.setText("")
    }

    private fun refresh() {
        val granted = DnsEnforcer.granted(this)
        val host = DnsEnforcer.host(this)
        val r = contentResolver
        val mode = Settings.Global.getString(r, DnsEnforcer.MODE_KEY)
        val spec = Settings.Global.getString(r, DnsEnforcer.SPEC_KEY)
        status.text = buildString {
            append("Permission: ").append(if (granted) "granted" else "MISSING").append('\n')
            if (!granted) append("Run on PC:\n").append(adbCmd).append("\n\n")
            append("Saved host: ").append(if (host.isBlank()) "none" else host).append('\n')
            append("Guard service: ").append(if (A11y.isEnabled(this@MainActivity)) "on" else "off").append('\n')
            append("Code lock: ").append(if (Totp.enabled()) "on" else "off (no secret built in)").append('\n')
            append("Notification block: ").append(if (NotifAccess.isEnabled(this@MainActivity)) "on" else "off").append('\n')
            if (DnsEnforcer.isPaused(this@MainActivity)) {
                append("Screen protection paused until ")
                    .append(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(DnsEnforcer.pausedUntil(this@MainActivity))))
                    .append('\n')
            }
            append("Current DNS mode: ").append(mode).append('\n')
            append("Current DNS host: ").append(spec).append("\n")
        }
    }

    private fun saveAndStart() {
        val h = input.text.toString().trim().lowercase()
        if (!DnsEnforcer.validHost(h)) {
            toast("Enter a valid hostname like abc123.dns.nextdns.io")
            return
        }
        if (!DnsEnforcer.granted(this)) {
            toast("Grant the permission over ADB first")
            return
        }
        DnsEnforcer.setHost(this, h)
        DnsEnforcer.enforce(this)
        startGuard()
        refresh()
        toast("Running")
    }

    private fun startGuard() {
        A11y.enable(this)
        KeepAliveJob.schedule(this)
    }

    private fun pause(on: Boolean) {
        DnsEnforcer.setPausedUntil(this, if (on) System.currentTimeMillis() + 10 * 60 * 1000L else 0L)
        refresh()
        toast(if (on) "Paused for 10 minutes" else "Resumed")
    }

    private fun stopGuard() {
        DnsEnforcer.setHost(this, "")
        DnsEnforcer.setPausedUntil(this, 0L)
        A11y.disable(this)
        KeepAliveJob.cancel(this)
        refresh()
        toast("Stopped")
    }

    private fun batteryExempt() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            toast("Already allowed")
            return
        }
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$packageName"))
            )
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}

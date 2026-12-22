package com.nethelper.dnsguard

import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Standard TOTP (RFC 6238): HMAC-SHA1, 6 digits, 60 second step. */
object Totp {
    private const val STEP_SECONDS = 60L
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun enabled(): Boolean = BuildConfig.TOTP_SECRET.isNotBlank()

    private fun decode(s: String): ByteArray {
        val out = ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (c in s.uppercase()) {
            val v = ALPHABET.indexOf(c)
            if (v < 0) continue
            buffer = ((buffer shl 5) or v) and 0xFFFF
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out.write((buffer shr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    private fun codeFor(key: ByteArray, counter: Long): String {
        val msg = ByteArray(8) { i -> ((counter shr (8 * (7 - i))) and 0xFF).toByte() }
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key, "HmacSHA1"))
        val h = mac.doFinal(msg)
        val o = h[h.size - 1].toInt() and 0x0F
        val bin = ((h[o].toInt() and 0x7F) shl 24) or
            ((h[o + 1].toInt() and 0xFF) shl 16) or
            ((h[o + 2].toInt() and 0xFF) shl 8) or
            (h[o + 3].toInt() and 0xFF)
        return "%06d".format(bin % 1_000_000)
    }

    /** Accepts the current code and the ones one step either side (clock drift). */
    fun verify(input: String): Boolean {
        val typed = input.trim()
        if (typed.length != 6) return false
        val key = decode(BuildConfig.TOTP_SECRET)
        if (key.isEmpty()) return false
        val now = System.currentTimeMillis() / 1000 / STEP_SECONDS
        var ok = false
        for (d in -1L..1L) {
            if (MessageDigest.isEqual(codeFor(key, now + d).toByteArray(), typed.toByteArray())) ok = true
        }
        return ok
    }
}

package com.shvnnty.tapsocial

import android.content.Context
import android.nfc.cardemulation.HostApduService
import android.os.Bundle

/**
 * Makes this phone act like an NFC Forum Type 4 tag holding one URL.
 * Any NFC phone that taps it reads the link and opens it.
 */
class NfcLinkService : HostApduService() {

    companion object {
        const val PREFS = "tapsocial"
        private val AID = byteArrayOf(
            0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01
        )
        private val SW_OK = byteArrayOf(0x90.toByte(), 0x00)
        private val SW_NOT_FOUND = byteArrayOf(0x6A, 0x82.toByte())
        private val SW_ERROR = byteArrayOf(0x6F, 0x00)

        // Capability Container: points to NDEF file E104
        private val CC_FILE = byteArrayOf(
            0x00, 0x0F, 0x20, 0x00, 0x3B, 0x00, 0x34,
            0x04, 0x06, 0xE1.toByte(), 0x04, 0x00, 0xFF.toByte(), 0x00, 0xFF.toByte()
        )
    }

    private var selected = 0          // 0 = none, 1 = CC file, 2 = NDEF file
    private var ndefFile = ByteArray(0)

    override fun processCommandApdu(c: ByteArray, extras: Bundle?): ByteArray {
        if (c.size < 4) return SW_ERROR
        val ins = c[1].toInt() and 0xFF
        val p1 = c[2].toInt() and 0xFF
        val p2 = c[3].toInt() and 0xFF
        return when (ins) {
            0xA4 -> select(c, p1)
            0xB0 -> read(c, p1, p2)
            else -> SW_ERROR
        }
    }

    private fun select(c: ByteArray, p1: Int): ByteArray {
        if (p1 == 0x04) { // select application by AID
            if (c.size >= 12 && c.copyOfRange(5, 12).contentEquals(AID)) {
                selected = 0
                return SW_OK
            }
            return SW_NOT_FOUND
        }
        if (p1 == 0x00 && c.size >= 7) { // select file by ID
            val id = ((c[5].toInt() and 0xFF) shl 8) or (c[6].toInt() and 0xFF)
            return when (id) {
                0xE103 -> { selected = 1; SW_OK }
                0xE104 -> { ndefFile = buildNdefFile(currentUrl()); selected = 2; SW_OK }
                else -> SW_NOT_FOUND
            }
        }
        return SW_ERROR
    }

    private fun read(c: ByteArray, p1: Int, p2: Int): ByteArray {
        val file = when (selected) {
            1 -> CC_FILE
            2 -> ndefFile
            else -> return SW_ERROR
        }
        val offset = (p1 shl 8) or p2
        var le = if (c.size > 4) c[4].toInt() and 0xFF else 0
        if (le == 0) le = 256
        if (offset > file.size) return SW_ERROR
        val len = minOf(le, file.size - offset)
        return file.copyOfRange(offset, offset + len) + SW_OK
    }

    /** Builds the 2-byte length + NDEF URI record (https://). */
    private fun buildNdefFile(urlWithoutScheme: String): ByteArray {
        val body = urlWithoutScheme.toByteArray(Charsets.UTF_8)
        val payload = byteArrayOf(0x04) + body            // 0x04 = "https://"
        val record = byteArrayOf(
            0xD1.toByte(),                                  // MB, ME, SR, TNF=well-known
            0x01,                                           // type length
            payload.size.toByte(),                          // payload length
            0x55                                            // type 'U' (URI)
        ) + payload
        return byteArrayOf(
            (record.size shr 8).toByte(), record.size.toByte()
        ) + record
    }

    private fun currentUrl(): String {
        val p = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ig = p.getString("ig", "shvnnty").orEmpty()
        val fb = p.getString("fb", "").orEmpty()
        val useFb = when (p.getInt("mode", 0)) {
            1 -> true
            2 -> p.getInt("next", 0) == 1
            else -> false
        }
        return if (useFb && fb.isNotEmpty()) "facebook.com/$fb" else "instagram.com/$ig"
    }

    // Called once when the other phone moves away: flip IG/FB in alternate mode
    override fun onDeactivated(reason: Int) {
        selected = 0
        val p = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (p.getInt("mode", 0) == 2) {
            p.edit().putInt("next", 1 - p.getInt("next", 0)).apply()
        }
    }
}

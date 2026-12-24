package com.example.androidinfo.tests

/** Turns what was stored on an NFC card into text. Pure, so it is unit tested. */
object Ndef {
    private const val TNF_WELL_KNOWN = 1
    private const val TNF_MIME = 2
    private const val UTF16_FLAG = 0x80
    private const val LANGUAGE_LENGTH = 0x3F

    /** One NDEF record. [uri] is the link Android found in it, if any. */
    fun describe(tnf: Int, type: ByteArray, payload: ByteArray, uri: String?): String {
        val name = String(type, Charsets.US_ASCII)
        return when {
            uri != null -> uri
            tnf == TNF_WELL_KNOWN && name == "T" -> text(payload) ?: "Text record that cannot be read"
            tnf == TNF_MIME && name.startsWith("text/") -> String(payload, Charsets.UTF_8)
            else -> "${name.ifEmpty { "Untyped" }} record, ${payload.size} bytes"
        }
    }

    /** A text record: a status byte (encoding, and length of the language code), the code, the text. */
    private fun text(payload: ByteArray): String? {
        val status = payload.firstOrNull()?.toInt() ?: return null
        val start = 1 + (status and LANGUAGE_LENGTH)
        if (start > payload.size) return null
        val encoding = if (status and UTF16_FLAG != 0) Charsets.UTF_16 else Charsets.UTF_8
        return String(payload, start, payload.size - start, encoding)
    }

    /** "04:A2:1B". */
    fun hex(bytes: ByteArray): String = bytes.joinToString(":") { "%02X".format(it) }
}

package com.example.androidinfo.tests

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.NfcA
import android.os.Build
import com.example.androidinfo.data.guarded

/** What a card said about itself, as label and value. Shown on screen only: never logged or shared. */
data class NfcCardResult(val rows: List<Pair<String, String>>)

/**
 * Reads whichever NFC card is held to the device, while the test is open. It uses only what
 * Android learns on finding a card, plus stored NDEF text and links. It sends nothing to payment
 * applications, and tries no keys on protected memory.
 */
object NfcCardTest {
    private const val FLAGS = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
        NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V or NfcAdapter.FLAG_READER_NFC_BARCODE

    /** A card that is still there when the test closes would otherwise open some other app. */
    private const val IGNORE_MS = 1_000

    @Volatile private var lastTag: Tag? = null

    fun available(activity: Activity): Boolean = guarded { NfcAdapter.getDefaultAdapter(activity)?.isEnabled } == true

    /** [onCard] is called on a background thread. */
    fun start(activity: Activity, onCard: (NfcCardResult) -> Unit) {
        guarded {
            NfcAdapter.getDefaultAdapter(activity)?.enableReaderMode(activity, { tag ->
                lastTag = tag
                onCard(read(tag))
            }, FLAGS, null)
        }
    }

    /** [forAnother]: another read follows at once, possibly of the same card, so it must stay readable. */
    fun stop(activity: Activity, forAnother: Boolean) {
        val adapter = guarded { NfcAdapter.getDefaultAdapter(activity) } ?: return
        val tag = lastTag
        lastTag = null
        if (!forAnother && tag != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) guarded { adapter.ignore(tag, IGNORE_MS, null, null) }
        guarded { adapter.disableReaderMode(activity) }
    }

    private fun read(tag: Tag): NfcCardResult = NfcCardResult(
        buildList {
            add("Technologies" to tag.techList.joinToString(", ") { technology(it.substringAfterLast('.')) })
            add("Card ID" to (guarded { tag.id }?.takeIf { it.isNotEmpty() }?.let(Ndef::hex) ?: "None"))
            guarded { NfcA.get(tag) }?.let { a ->
                // ATQA arrives low byte first and is written high byte first.
                add("ATQA / SAK" to "${Ndef.hex(a.atqa.reversedArray())} / %02X".format(a.sak))
            }
            guarded { MifareClassic.get(tag) }?.let { card ->
                val type = when (card.type) {
                    MifareClassic.TYPE_CLASSIC -> "Classic"
                    MifareClassic.TYPE_PLUS -> "Plus"
                    MifareClassic.TYPE_PRO -> "Pro"
                    else -> "Unknown"
                }
                add("MIFARE type" to type)
                add("Memory" to "${card.size} bytes in ${card.sectorCount} sectors")
            }
            guarded { MifareUltralight.get(tag) }?.let { card ->
                val type = when (card.type) {
                    MifareUltralight.TYPE_ULTRALIGHT -> "Ultralight"
                    MifareUltralight.TYPE_ULTRALIGHT_C -> "Ultralight C"
                    else -> "Ultralight family"
                }
                add("MIFARE type" to type)
            }
            add("Contents" to contents(tag))
        },
    )

    private fun contents(tag: Tag): String {
        val ndef = guarded { android.nfc.tech.Ndef.get(tag) } ?: return "No NDEF data"
        // Read by Android when it found the card, so the card is not contacted again.
        val records = guarded { ndef.cachedNdefMessage?.records }.orEmpty()
        return records.filter { it.tnf.toInt() != 0 }.joinToString("\n") { record ->
            Ndef.describe(record.tnf.toInt(), record.type, record.payload, guarded { record.toUri()?.toString() })
        }.ifEmpty { "Empty" }
    }

    private fun technology(name: String): String = when (name) {
        "NfcA" -> "NFC-A"
        "NfcB" -> "NFC-B"
        "NfcF" -> "NFC-F (FeliCa)"
        "NfcV" -> "NFC-V"
        "NfcBarcode" -> "NFC barcode"
        "IsoDep" -> "ISO-DEP"
        "MifareClassic" -> "MIFARE Classic"
        "MifareUltralight" -> "MIFARE Ultralight"
        "Ndef" -> "NDEF"
        "NdefFormatable" -> "NDEF-formattable"
        else -> name
    }
}

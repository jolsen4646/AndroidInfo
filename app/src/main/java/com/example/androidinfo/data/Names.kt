package com.example.androidinfo.data

import java.util.Calendar
import java.util.GregorianCalendar

/** Pure lookups that turn raw platform values into names. No system access, so all unit tested. */
object Names {
    private val gnssBands = listOf(
        1575.42 to "L1",
        1227.60 to "L2",
        1176.45 to "L5",
        1207.14 to "E5b",
        1191.795 to "E5",
        1278.75 to "E6",
        1561.098 to "B1",
        1268.52 to "B3",
        2492.028 to "S",
    )

    /** The GNSS band a carrier frequency falls in, e.g. 1176.45 -> "L5"; null if unrecognized. */
    fun gnssBand(mhz: Double): String? = when (mhz) {
        in 1598.0..1606.0 -> "G1" // GLONASS uses a different frequency per satellite.
        in 1242.0..1249.5 -> "G2"
        else -> gnssBands.firstOrNull { [centre, _] -> kotlin.math.abs(centre - mhz) < 0.6 }?.second
    }

    /** `GnssStatus.CONSTELLATION_*` to a name. */
    fun gnssConstellation(type: Int): String = when (type) {
        1 -> "GPS"
        2 -> "SBAS"
        3 -> "GLONASS"
        4 -> "QZSS"
        5 -> "BeiDou"
        6 -> "Galileo"
        7 -> "NavIC"
        else -> "Unknown"
    }

    private val codecNames = mapOf(
        "video/avc" to "H.264",
        "video/hevc" to "HEVC (H.265)",
        "video/av01" to "AV1",
        "video/x-vnd.on2.vp8" to "VP8",
        "video/x-vnd.on2.vp9" to "VP9",
        "video/mp4v-es" to "MPEG-4",
        "video/3gpp" to "H.263",
        "video/mpeg2" to "MPEG-2",
        "video/dolby-vision" to "Dolby Vision",
        "video/apv" to "APV",
        "video/vvc" to "VVC (H.266)",
        "audio/mp4a-latm" to "AAC",
        "audio/mpeg" to "MP3",
        "audio/opus" to "Opus",
        "audio/vorbis" to "Vorbis",
        "audio/flac" to "FLAC",
        "audio/raw" to "PCM",
        "audio/3gpp" to "AMR-NB",
        "audio/amr-wb" to "AMR-WB",
        "audio/g711-alaw" to "G.711 A-law",
        "audio/g711-mlaw" to "G.711 µ-law",
        "audio/ac3" to "Dolby Digital (AC-3)",
        "audio/eac3" to "Dolby Digital Plus (E-AC-3)",
        "audio/eac3-joc" to "Dolby Atmos (E-AC-3 JOC)",
        "audio/ac4" to "Dolby AC-4",
        "audio/mpegh-mha1" to "MPEG-H",
        "audio/mpegh-mhm1" to "MPEG-H",
        "audio/gsm" to "GSM",
        "audio/iamf" to "IAMF",
    )

    /** A media type's common name, e.g. "video/hevc" -> "HEVC (H.265)"; the bare subtype if unknown. */
    fun codec(mimeType: String): String =
        codecNames[mimeType.lowercase()] ?: mimeType.substringAfter('/')

    /** What a standard USB class code (usb.org) stands for; the bare code if unknown. */
    fun usbClass(code: Int, subclass: Int, protocol: Int): String = when (code) {
        0x01 -> "Audio"
        0x02 -> when (subclass) {
            0x02 -> if (protocol == 0xFF) "Network adapter" else "Serial port" // 0xFF: RNDIS, networking to a computer.
            0x06, 0x0C, 0x0D, 0x0E -> "Network adapter"
            else -> "Communications"
        }
        0x03 -> "Input device (HID)"
        0x05 -> "Physical feedback"
        0x06 -> "Camera or photo transfer"
        0x07 -> "Printer"
        0x08 -> "Storage"
        0x09 -> "Hub"
        0x0A -> "Data"
        0x0B -> "Smart card reader"
        0x0D -> "Content security"
        0x0E -> "Video"
        0x0F -> "Personal healthcare"
        0x10 -> "Audio / video"
        0x11 -> "Billboard (USB-C)"
        0xDC -> "Diagnostic"
        0xE0 -> when {
            subclass == 0x01 && protocol == 0x01 -> "Bluetooth adapter"
            subclass == 0x01 && protocol == 0x03 -> "Network adapter" // RNDIS again.
            else -> "Wireless controller"
        }
        0xEF -> "Miscellaneous"
        0xFE -> "Application-specific"
        0xFF -> "Vendor-specific"
        else -> "Class 0x%02x".format(code)
    }

    // InputDevice.SOURCE_* values; each includes its class bit, so they are matched whole.
    private val inputKinds = listOf(
        0x00001002 to "Touchscreen",
        0x00004002 to "Stylus",
        0x0000c002 to "Bluetooth stylus",
        0x00002002 to "Mouse",
        0x00100008 to "Touchpad",
        0x00010004 to "Trackball",
        0x00000101 to "Keyboard",
        0x00000201 to "D-pad",
        0x00000401 to "Gamepad",
        0x01000010 to "Joystick",
        0x00400000 to "Rotary encoder",
        0x00200000 to "Touch navigation",
        0x02000001 to "HDMI",
        0x04000000 to "Sensor",
    )

    /** The kinds of input an `InputDevice.getSources()` bitmask covers. */
    fun inputKinds(sources: Int): List<String> {
        val kinds = inputKinds.filter { [mask, _] -> sources and mask == mask }.map { it.second }
        // A Bluetooth stylus's bits include the plain stylus's; name it once.
        return if ("Bluetooth stylus" in kinds) kinds - "Stylus" else kinds
    }

    private val barcodeFeature = Regex("""(?:^|\.)(?:barcode|scanner)\.(.+)$""", RegexOption.IGNORE_CASE)
    private val otherScanner = Regex("finger|face|iris|wifi|bluetooth|document", RegexOption.IGNORE_CASE)

    /**
     * Built-in barcode scanners, from the names of the declared system features. Android has no
     * standard feature or API for them, so this looks for any manufacturer's feature naming a
     * scanner and its model: "vendor.hardware.scanner.zebra.se4710" gives "Zebra SE4710".
     * Returns model to feature name.
     */
    fun barcodeScanners(features: Collection<String>): List<Pair<String, String>> =
        features.filterNot { otherScanner.containsMatchIn(it) }.mapNotNull { feature ->
            val model = barcodeFeature.find(feature)?.groupValues?.get(1) ?: return@mapNotNull null
            val name = model.split('.', '_').filter { it.isNotEmpty() }.joinToString(" ") { word ->
                if (word.any(Char::isDigit)) word.uppercase() else word.replaceFirstChar(Char::uppercaseChar)
            }
            name to feature
        }

    /**
     * Whole months from a security patch date ("2026-11-05") to [nowMs]; null if the date
     * cannot be parsed or lies in the future.
     */
    fun patchAgeMonths(patch: String?, nowMs: Long): Int? {
        val parts = patch?.trim()?.split('-')?.map { it.toIntOrNull() ?: return null } ?: return null
        if (parts.size != 3 || parts[1] !in 1..12 || parts[2] !in 1..31) return null
        val now = GregorianCalendar().apply { timeInMillis = nowMs }
        var months = (now.get(Calendar.YEAR) - parts[0]) * 12 + (now.get(Calendar.MONTH) + 1 - parts[1])
        if (now.get(Calendar.DAY_OF_MONTH) < parts[2]) months--
        return months.takeIf { it >= 0 }
    }

    fun patchAge(months: Int): String = when {
        months == 0 -> "less than a month old"
        months == 1 -> "1 month old"
        months < 24 -> "$months months old"
        else -> "${months / 12} years old"
    }
}

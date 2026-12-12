package com.example.androidinfo.data.cards

import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.Names
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.CodecSnapshot

object CodecCard {
    fun section(codecs: List<CodecSnapshot>): InfoSection {
        val videoDecoders = codecs.filter { it.video && !it.encoder }
        return InfoSection(
            id = "codecs",
            title = "Media codecs",
            groups = listOf(
                group {
                    row("Codecs") { codecs.map { it.name }.distinct().size }
                    row("Hardware AV1 decode") { hardware(videoDecoders, "video/av01") }
                    row("Hardware HEVC decode") { hardware(videoDecoders, "video/hevc") }
                    row("Largest video decode") {
                        videoDecoders.filter { it.maxWidth != null && it.maxHeight != null }
                            .maxByOrNull { it.maxWidth!!.toLong() * it.maxHeight!! }
                            ?.let { "${it.maxWidth} × ${it.maxHeight} (${Names.codec(it.mimeType)})" }
                            ?: "None reported"
                    }
                },
                codecGroup("Video decoders", videoDecoders),
                codecGroup("Video encoders", codecs.filter { it.video && it.encoder }),
                codecGroup("Audio decoders", codecs.filter { it.audio && !it.encoder }),
                codecGroup("Audio encoders", codecs.filter { it.audio && it.encoder }),
            ),
        )
    }

    private fun hardware(decoders: List<CodecSnapshot>, mimeType: String): String {
        val matching = decoders.filter { it.mimeType == mimeType }
        return when {
            matching.isEmpty() -> "No decoder"
            matching.all { it.hardware == null } -> "Decoder present (hardware not reported before Android 10)"
            matching.any { it.hardware == true } -> "Yes"
            else -> "No (software only)"
        }
    }

    private fun codecGroup(title: String, codecs: List<CodecSnapshot>): InfoGroup = group("$title (${codecs.size})") {
        if (codecs.isEmpty()) row(title) { "None reported" }
        // Hardware first, then by format, so the codecs that matter lead each list.
        for (codec in codecs.sortedWith(compareBy({ it.hardware != true }, { Names.codec(it.mimeType) }, { it.name }))) {
            val details = listOfNotNull(
                when (codec.hardware) {
                    true -> "Hardware"
                    false -> "Software"
                    null -> null
                },
                if (codec.maxWidth != null && codec.maxHeight != null) "up to ${codec.maxWidth} × ${codec.maxHeight}" else null,
                codec.maxFrameRate?.let { "$it fps" },
                codec.maxChannels?.let { if (it == 1) "1 channel" else "$it channels" },
                codec.maxSampleRate?.let { "${it / 1000.0} kHz".replace(".0 kHz", " kHz") },
            )
            item(InfoItem(Names.codec(codec.mimeType), "${codec.name}\n${details.joinToString(" · ")}".trim()))
        }
    }
}

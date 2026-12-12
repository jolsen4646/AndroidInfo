package com.example.androidinfo.data.readers

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import com.example.androidinfo.data.guarded

/** One media type handled by one codec. Video fields are null for audio and the reverse. */
data class CodecSnapshot(
    val name: String,
    val mimeType: String,
    val encoder: Boolean,
    /** Null before API 29, where a codec does not say. */
    val hardware: Boolean?,
    val maxWidth: Int?,
    val maxHeight: Int?,
    val maxFrameRate: Int?,
    val maxChannels: Int?,
    val maxSampleRate: Int?,
) {
    val video: Boolean get() = mimeType.startsWith("video/")
    val audio: Boolean get() = mimeType.startsWith("audio/")
}

object CodecReader {
    /** The codec list is fixed for the life of the process, and slow to build, so it is read once. */
    private val codecs: List<CodecSnapshot> by lazy { load() }

    fun read(): List<CodecSnapshot> = codecs

    private fun load(): List<CodecSnapshot> =
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.flatMap { info ->
            info.supportedTypes.mapNotNull { type -> guarded { codec(info, type) } }
        }

    private fun codec(info: MediaCodecInfo, type: String): CodecSnapshot {
        val capabilities = info.getCapabilitiesForType(type)
        val video = guarded { capabilities.videoCapabilities }
        val audio = guarded { capabilities.audioCapabilities }
        val maxWidth = guarded { video?.supportedWidths?.upper }
        return CodecSnapshot(
            name = info.name,
            mimeType = type.lowercase(),
            encoder = info.isEncoder,
            hardware = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) info.isHardwareAccelerated else null,
            maxWidth = maxWidth,
            // The tallest frame at the widest width; the two overall maxima may not be reachable together.
            maxHeight = guarded { maxWidth?.let { video?.getSupportedHeightsFor(it)?.upper } }
                ?: guarded { video?.supportedHeights?.upper },
            maxFrameRate = guarded { video?.supportedFrameRates?.upper },
            maxChannels = guarded { audio?.maxInputChannelCount },
            maxSampleRate = guarded { audio?.supportedSampleRateRanges?.maxOfOrNull { it.upper } },
        )
    }
}

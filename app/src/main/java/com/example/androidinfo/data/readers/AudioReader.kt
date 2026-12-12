package com.example.androidinfo.data.readers

import android.content.Context
import android.media.AudioManager
import android.os.Build
import com.example.androidinfo.data.guarded

data class AudioDeviceSnapshot(
    /** An `AudioDeviceInfo.TYPE_*` value. */
    val type: Int,
    val name: String,
    val output: Boolean,
    val sampleRates: List<Int>,
    val channelCounts: List<Int>,
)

data class MicrophoneSnapshot(
    val description: String,
    /** `MicrophoneInfo.LOCATION_*` and `DIRECTIONALITY_*` values. */
    val location: Int,
    val directionality: Int,
)

data class StreamVolumeSnapshot(val stream: Int, val current: Int, val max: Int)

data class AudioSnapshot(
    val devices: List<AudioDeviceSnapshot>,
    /** Null before API 28, or when the list could not be read. */
    val microphones: List<MicrophoneSnapshot>?,
    val nativeSampleRate: String?,
    val framesPerBuffer: String?,
    /** A `Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_*` value; null before API 32. */
    val spatialLevel: Int?,
    val spatialAvailable: Boolean?,
    val volumeFixed: Boolean?,
    val ringerMode: Int?,
    val volumes: List<StreamVolumeSnapshot>,
)

object AudioReader {
    private val streams = listOf(
        AudioManager.STREAM_MUSIC,
        AudioManager.STREAM_RING,
        AudioManager.STREAM_NOTIFICATION,
        AudioManager.STREAM_ALARM,
        AudioManager.STREAM_VOICE_CALL,
    )

    fun read(context: Context): AudioSnapshot {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val spatializer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) guarded { manager.spatializer } else null
        return AudioSnapshot(
            devices = guarded { manager.getDevices(AudioManager.GET_DEVICES_INPUTS or AudioManager.GET_DEVICES_OUTPUTS) }.orEmpty().map {
                AudioDeviceSnapshot(
                    type = it.type,
                    name = it.productName?.toString().orEmpty(),
                    output = it.isSink,
                    sampleRates = it.sampleRates.sorted(),
                    channelCounts = it.channelCounts.sorted(),
                )
            },
            microphones = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                guarded { manager.microphones.map { MicrophoneSnapshot(it.description, it.location, it.directionality) } }
            } else {
                null
            },
            nativeSampleRate = guarded { manager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE) },
            framesPerBuffer = guarded { manager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER) },
            spatialLevel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) guarded { spatializer?.immersiveAudioLevel } else null,
            spatialAvailable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) guarded { spatializer?.isAvailable } else null,
            volumeFixed = guarded { manager.isVolumeFixed },
            ringerMode = guarded { manager.ringerMode },
            volumes = streams.mapNotNull { stream ->
                guarded { StreamVolumeSnapshot(stream, manager.getStreamVolume(stream), manager.getStreamMaxVolume(stream)) }
            },
        )
    }
}

package com.example.androidinfo.data.cards

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MicrophoneInfo
import com.example.androidinfo.data.Api
import com.example.androidinfo.data.Gate
import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.AudioDeviceSnapshot
import com.example.androidinfo.data.readers.AudioSnapshot
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.yesNo

/** InlinedApi: newer feature names are plain strings, safe to look up on platforms that do not declare them. */
@SuppressLint("InlinedApi")
object AudioCard {
    /** `AudioDeviceInfo.TYPE_ECHO_REFERENCE`, which apps are given but the public SDK does not name. */
    private const val TYPE_ECHO_REFERENCE = 28

    fun section(audio: AudioSnapshot, features: FeaturesSnapshot?, build: BuildInfo, gates: Gates): InfoSection {
        val outputs = audio.devices.filter { it.output }
        val inputs = audio.devices.filterNot { it.output }
        return InfoSection(
            id = "audio",
            title = "Audio",
            groups = listOfNotNull(
                group {
                    row("Native sample rate") { audio.nativeSampleRate?.let { "$it Hz" } }
                    row("Native buffer size") { audio.framesPerBuffer?.let { "$it frames" } }
                    row("Low-latency audio") { features?.has(PackageManager.FEATURE_AUDIO_LOW_LATENCY)?.let(::yesNo) }
                    row("Pro audio") { features?.has(PackageManager.FEATURE_AUDIO_PRO)?.let(::yesNo) }
                    row("Microphone") { features?.has(PackageManager.FEATURE_MICROPHONE)?.let(::yesNo) }
                    if (build.apiLevel >= Api.S_V2) {
                        row("Spatial audio") { spatial(audio) }
                    }
                    row("Fixed volume") { audio.volumeFixed?.let(::yesNo) }
                },
                group("Outputs") {
                    if (outputs.isEmpty()) row("Outputs") { "None reported" }
                    for (device in outputs) item(deviceItem(device))
                },
                group("Inputs") {
                    if (inputs.isEmpty()) row("Inputs") { "None reported" }
                    for (device in inputs) item(deviceItem(device))
                },
                audio.microphones?.takeIf { it.isNotEmpty() }?.let { microphones ->
                    group("Microphones") {
                        for (microphone in microphones) {
                            row(microphone.description.ifBlank { "Microphone" }) {
                                "${micLocation(microphone.location)} · ${directionality(microphone.directionality)}"
                            }
                        }
                    }
                },
                group("Volume") {
                    row("Ringer mode") {
                        when (audio.ringerMode) {
                            null -> null
                            AudioManager.RINGER_MODE_SILENT -> "Silent"
                            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
                            AudioManager.RINGER_MODE_NORMAL -> "Normal"
                            else -> "Unknown"
                        }
                    }
                    for (volume in audio.volumes) {
                        val fraction = if (volume.max > 0) volume.current.toFloat() / volume.max else null
                        item(InfoItem(streamName(volume.stream), "${volume.current} of ${volume.max}", fraction?.coerceIn(0f, 1f)))
                    }
                },
                testRows(audio.devices, gates.of(PermissionGroup.MICROPHONE)).ifEmpty { null }?.let { InfoGroup("Tests", it) },
            ),
        )
    }

    fun testRows(devices: List<AudioDeviceSnapshot>, access: Gate): List<InfoItem> = listOfNotNull(
        InfoItem("Speaker test", "Plays a tone on the left, the right or both", action = InfoAction.TestSpeaker)
            .takeIf { devices.any { it.output } },
        InfoItem("Microphone test", if (access.open) "Shows how loud it is. Nothing is recorded" else access.prompt, action = InfoAction.TestMicrophone)
            .takeIf { devices.any { !it.output && it.type in MICROPHONE_TYPES } },
    )

    /** The other inputs, such as a phone call or the radio, are not microphones. */
    private val MICROPHONE_TYPES = setOf(
        AudioDeviceInfo.TYPE_BUILTIN_MIC, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET,
    )

    private fun spatial(audio: AudioSnapshot): String? = when (audio.spatialLevel) {
        null -> null
        0 -> "Not supported" // Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE
        else -> if (audio.spatialAvailable == true) "Supported, available now" else "Supported"
    }

    private fun deviceItem(device: AudioDeviceSnapshot): InfoItem {
        val details = listOfNotNull(
            device.name.takeIf { it.isNotBlank() },
            device.sampleRates.takeIf { it.isNotEmpty() }?.let { rates ->
                if (rates.size > 4) "${rates.first()} – ${rates.last()} Hz" else rates.joinToString(", ") + " Hz"
            },
            device.channelCounts.takeIf { it.isNotEmpty() }?.let { "channels: ${it.joinToString(", ")}" },
        )
        return InfoItem(deviceType(device.type), details.joinToString("\n"))
    }

    /** Shared with the speaker test, so that both name an output alike. */
    fun deviceType(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE -> "Speaker (safe)"
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Built-in microphone"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired headset"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired headphones"
        AudioDeviceInfo.TYPE_LINE_ANALOG -> "Line (analogue)"
        AudioDeviceInfo.TYPE_LINE_DIGITAL -> "Line (digital)"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth (calls)"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth (media)"
        AudioDeviceInfo.TYPE_BLE_HEADSET -> "Bluetooth LE headset"
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth LE speaker"
        AudioDeviceInfo.TYPE_BLE_BROADCAST -> "Bluetooth LE broadcast"
        AudioDeviceInfo.TYPE_HEARING_AID -> "Hearing aid"
        AudioDeviceInfo.TYPE_HDMI -> "HDMI"
        AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI ARC"
        AudioDeviceInfo.TYPE_HDMI_EARC -> "HDMI eARC"
        AudioDeviceInfo.TYPE_USB_DEVICE -> "USB device"
        AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB accessory"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB headset"
        AudioDeviceInfo.TYPE_DOCK -> "Dock"
        AudioDeviceInfo.TYPE_FM -> "FM"
        AudioDeviceInfo.TYPE_FM_TUNER -> "FM tuner"
        AudioDeviceInfo.TYPE_TV_TUNER -> "TV tuner"
        AudioDeviceInfo.TYPE_TELEPHONY -> "Telephony"
        AudioDeviceInfo.TYPE_AUX_LINE -> "Aux line"
        AudioDeviceInfo.TYPE_IP -> "Network (IP)"
        AudioDeviceInfo.TYPE_BUS -> "Bus"
        AudioDeviceInfo.TYPE_REMOTE_SUBMIX -> "Remote submix"
        TYPE_ECHO_REFERENCE -> "Echo reference"
        else -> "Other (type $type)"
    }

    private fun micLocation(location: Int): String = when (location) {
        MicrophoneInfo.LOCATION_MAINBODY -> "On the body"
        MicrophoneInfo.LOCATION_MAINBODY_MOVABLE -> "On a movable part"
        MicrophoneInfo.LOCATION_PERIPHERAL -> "Peripheral"
        else -> "Position unknown"
    }

    private fun directionality(directionality: Int): String = when (directionality) {
        MicrophoneInfo.DIRECTIONALITY_OMNI -> "omnidirectional"
        MicrophoneInfo.DIRECTIONALITY_BI_DIRECTIONAL -> "bidirectional"
        MicrophoneInfo.DIRECTIONALITY_CARDIOID -> "cardioid"
        MicrophoneInfo.DIRECTIONALITY_HYPER_CARDIOID -> "hypercardioid"
        MicrophoneInfo.DIRECTIONALITY_SUPER_CARDIOID -> "supercardioid"
        else -> "direction unknown"
    }

    private fun streamName(stream: Int): String = when (stream) {
        AudioManager.STREAM_MUSIC -> "Media"
        AudioManager.STREAM_RING -> "Ring"
        AudioManager.STREAM_NOTIFICATION -> "Notification"
        AudioManager.STREAM_ALARM -> "Alarm"
        AudioManager.STREAM_VOICE_CALL -> "Call"
        else -> "Stream $stream"
    }
}

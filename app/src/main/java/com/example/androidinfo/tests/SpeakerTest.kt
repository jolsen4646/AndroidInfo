package com.example.androidinfo.tests

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.guarded
import com.example.androidinfo.data.readers.StreamVolumeSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SpeakerState(
    val playing: Boolean = false,
    val setting: ToneSetting = ToneSetting.CENTER,
    /** The media volume, or null where Android does not tell. */
    val volume: StreamVolumeSnapshot? = null,
    /** The device has no volume to set, as with some that leave it to the amplifier. */
    val volumeFixed: Boolean = false,
    val volumeRefused: Boolean = false,
    /** `AudioDeviceInfo.TYPE_*` of the output in use, known once sound is on its way (Android 7 and later). */
    val output: Int? = null,
    val failed: Boolean = false,
)

/**
 * Plays a tone that can be changed while it sounds, through the output Android has chosen for media.
 *
 * Its volume is the device's media volume: an app can make its own sound quieter than that, but not
 * louder. [close] puts the volume back.
 */
class SpeakerTest(context: Context) {
    private val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val _state = MutableStateFlow(SpeakerState(volumeFixed = guarded { manager.isVolumeFixed } == true))
    val state: StateFlow<SpeakerState> = _state.asStateFlow()
    private var player: Player? = null

    /**
     * The volume found first, by the outputs connected then. Android keeps one volume for each output,
     * so a level found on the speaker must not be put back on headphones plugged in meanwhile.
     */
    private val before = mutableMapOf<Set<Int>, Int>()

    init {
        checkVolume()
    }

    fun start() {
        if (player != null) return
        _state.update { it.copy(playing = true, failed = false) }
        player = Player().also { it.start() }
        AppLog.info("Speaker test: started")
    }

    fun stop() {
        val running = player ?: return
        player = null
        running.fadeOut()
        _state.update { it.copy(playing = false) }
        AppLog.info("Speaker test: stopped")
    }

    fun move(setting: ToneSetting) = _state.update { it.copy(setting = setting) }

    /** To be called now and then, since the volume keys change it too. */
    fun checkVolume() {
        val volume = guarded {
            StreamVolumeSnapshot(
                AudioManager.STREAM_MUSIC,
                manager.getStreamVolume(AudioManager.STREAM_MUSIC),
                manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
            )
        }
        if (volume != null) outputs()?.let { if (it !in before) before[it] = volume.current }
        _state.update { it.copy(volume = volume) }
    }

    fun setVolume(level: Int) {
        checkVolume()
        if (level == state.value.volume?.current) return
        val done = change(level)
        _state.update { it.copy(volumeRefused = !done) }
        checkVolume()
    }

    /** Silent at once, and only then the volume goes back, which may be louder. */
    fun close() {
        player?.cut()
        player = null
        _state.update { it.copy(playing = false) }
        val level = outputs()?.let(before::get) ?: return
        if (guarded { manager.getStreamVolume(AudioManager.STREAM_MUSIC) } != level) change(level)
    }

    /** Android refuses it in some states, such as Do Not Disturb. */
    private fun change(level: Int): Boolean = guarded {
        manager.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
        true
    } ?: false

    private fun outputs(): Set<Int>? = guarded { manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.id }.toSet() }

    /** A thread of its own, because writing waits until there is room for more sound. */
    private inner class Player : Thread("speaker-test") {
        @Volatile private var ending = false
        @Volatile private var silenced = false
        @Volatile private var track: AudioTrack? = null

        fun fadeOut() {
            ending = true
        }

        fun cut() {
            silenced = true
            ending = true
            // Pausing also ends a write that is waiting. The thread may have released it already.
            guarded {
                track?.setVolume(0f)
                track?.pause()
            }
        }

        override fun run() {
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
                val minBytes = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
                check(minBytes > 0) { "No buffer size" }
                val track = newTrack(minBytes * 2).also { this.track = it }
                // As little sound ahead as the device allows, so that it follows the finger closely.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) track.setBufferSizeInFrames(minBytes / BYTES_PER_FRAME)
                val tone = ToneGenerator(SAMPLE_RATE)
                val samples = ShortArray(BUFFER_FRAMES * 2)
                var gaps = 0
                var count = 0
                track.play()
                while (!ending) {
                    tone.fill(samples, _state.value.setting)
                    write(track, samples)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && count++ % BUFFERS_PER_CHECK == 0) {
                        track.routedDevice?.type?.let { type -> _state.update { it.copy(output = type) } }
                        // The sound ran out in between, so this device needs more of it ahead.
                        if (track.underrunCount > gaps) track.setBufferSizeInFrames(track.bufferSizeInFrames + BUFFER_FRAMES)
                        gaps = track.underrunCount
                    }
                }
                if (!silenced) {
                    tone.fill(samples, null)
                    write(track, samples)
                    track.stop() // Plays what has been written, unless it is released before that.
                    sleep(TAIL_MS)
                }
            } catch (e: Exception) {
                if (!ending) {
                    AppLog.info("Speaker test: failed, ${e.javaClass.simpleName}")
                    _state.update { it.copy(playing = false, failed = true) }
                }
            } finally {
                track?.release()
            }
        }

        private fun write(track: AudioTrack, samples: ShortArray) {
            check(track.write(samples, 0, samples.size) >= 0) { "Sound not accepted" }
        }

        private fun newTrack(bytes: Int): AudioTrack {
            val builder = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build(),
                )
                .setBufferSizeInBytes(bytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            return builder.build()
        }
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
        const val BYTES_PER_FRAME = 4

        /** 10 ms: how often the tone takes up a new setting, and how long it glides there. */
        const val BUFFER_FRAMES = 480
        const val BUFFERS_PER_CHECK = 20

        /** Time for the last of the sound to leave a slow output, such as Bluetooth. */
        const val TAIL_MS = 300L
    }
}

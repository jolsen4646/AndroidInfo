package com.example.androidinfo.tests

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.guarded
import com.example.androidinfo.data.readers.StreamVolumeSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Plays a short tone through the output Android has chosen for media, at the volume the user has set. */
object SpeakerTest {
    enum class Side(val title: String, val left: Boolean, val right: Boolean) {
        LEFT("Left", true, false),
        RIGHT("Right", false, true),
        BOTH("Both", true, true),
    }

    private const val SAMPLE_RATE = 48_000
    private const val LENGTH_MS = 1_000

    /** Which output is in use is known only once sound is on its way. */
    private const val ROUTING_MS = 200L

    /** Time for the last of the sound to leave a slow output, such as Bluetooth. */
    private const val TAIL_MS = 300L

    fun volume(context: Context): StreamVolumeSnapshot? = guarded {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        StreamVolumeSnapshot(
            AudioManager.STREAM_MUSIC,
            manager.getStreamVolume(AudioManager.STREAM_MUSIC),
            manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
        )
    }

    /**
     * Returns when the tone has ended; cancelling stops it at once. [onOutput] is given the
     * `AudioDeviceInfo.TYPE_*` in use, where Android tells. False when it could not be played.
     */
    suspend fun play(side: Side, onOutput: (Int) -> Unit): Boolean {
        var track: AudioTrack? = null
        return try {
            val samples = withContext(Dispatchers.Default) { Tone.samples(SAMPLE_RATE, LENGTH_MS, side.left, side.right) }
            track = AudioTrack(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build(),
                samples.size * Short.SIZE_BYTES,
                AudioTrack.MODE_STATIC,
                AudioManager.AUDIO_SESSION_ID_GENERATE,
            )
            check(track.write(samples, 0, samples.size) == samples.size) { "Tone not accepted" }
            track.play()
            delay(ROUTING_MS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) track.routedDevice?.let { onOutput(it.type) }
            delay(LENGTH_MS - ROUTING_MS + TAIL_MS)
            AppLog.info("Speaker test: tone played")
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.info("Speaker test: failed, ${e.javaClass.simpleName}")
            false
        } finally {
            track?.release()
        }
    }
}

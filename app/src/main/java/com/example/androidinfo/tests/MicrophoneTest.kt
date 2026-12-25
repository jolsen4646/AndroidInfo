package com.example.androidinfo.tests

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.guarded
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/** Measures how loud the microphone's sound is. Each piece of sound is overwritten by the next: nothing is kept. */
object MicrophoneTest {
    sealed interface State {
        /** [decibels] is null for complete silence. [input] is an `AudioDeviceInfo.TYPE_*`, where Android tells. */
        data class Level(val decibels: Float?, val input: Int?) : State
        data object Failed : State
    }

    /** Every device has to support this one. */
    private const val SAMPLE_RATE = 44_100

    /** A twentieth of a second. */
    private const val PIECE = SAMPLE_RATE / 20

    /** Listens for as long as it is collected. */
    @SuppressLint("MissingPermission") // The test opens only once the microphone is allowed; a refusal is caught.
    fun levels(): Flow<State> = flow {
        var record: AudioRecord? = null
        try {
            val smallest = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            record = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(smallest, PIECE * 2 * Short.SIZE_BYTES),
            )
            record.startRecording()
            check(record.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "Not listening" }
            AppLog.info("Microphone test: listening")
            val samples = ShortArray(PIECE)
            while (true) {
                val count = record.read(samples, 0, PIECE)
                check(count > 0) { "Nothing read" }
                val input = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) record.routedDevice?.type else null
                emit(State.Level(SoundLevel.decibels(samples, count), input))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.info("Microphone test: failed, ${e.javaClass.simpleName}")
            emit(State.Failed)
        } finally {
            record?.let {
                if (it.state == AudioRecord.STATE_INITIALIZED) guarded { it.stop() }
                it.release()
                AppLog.info("Microphone test: stopped")
            }
        }
    }.flowOn(Dispatchers.IO)
}

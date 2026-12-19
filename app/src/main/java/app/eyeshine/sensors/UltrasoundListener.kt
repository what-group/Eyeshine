package app.eyeshine.sensors

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import app.eyeshine.capability.Perms
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlin.math.max

/**
 * Listens to the microphone and runs a [ToneDetector] on it. Audio is analysed in memory
 * block by block and dropped: nothing is recorded or saved.
 */
class UltrasoundListener(private val context: Context) {

    sealed interface Event {
        data class Started(val detector: ToneDetector) : Event
        class Block(val frame: ToneDetector.Frame) : Event
        data object NoPermission : Event
        data object Failed : Event
    }

    /** Emits [Event.Started] once, then a [Event.Block] for every block until collection stops. */
    @SuppressLint("MissingPermission")
    fun listen(): Flow<Event> = flow {
        if (!Perms.mic(context)) {
            emit(Event.NoPermission)
            return@flow
        }
        val record = open()
        if (record == null) {
            emit(Event.Failed)
            return@flow
        }
        try {
            val detector = ToneDetector(record.sampleRate)
            val pcm = ShortArray(detector.fftSize)
            val block = FloatArray(detector.fftSize)
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                emit(Event.Failed)
                return@flow
            }
            emit(Event.Started(detector))
            while (currentCoroutineContext().isActive) {
                var filled = 0
                while (filled < pcm.size) {
                    val n = record.read(pcm, filled, pcm.size - filled)
                    if (n <= 0) {
                        emit(Event.Failed)
                        return@flow
                    }
                    filled += n
                }
                for (i in pcm.indices) block[i] = pcm[i] / 32768f
                emit(Event.Block(detector.process(block)))
            }
        } finally {
            runCatching { record.stop() }
            record.release()
        }
    }.flowOn(Dispatchers.IO)

    @SuppressLint("MissingPermission")
    private fun open(): AudioRecord? {
        // UNPROCESSED skips the noise filters that cut high frequencies; not every phone has it.
        val unprocessed = context.getSystemService(AudioManager::class.java)
            ?.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
        val source = if (unprocessed) MediaRecorder.AudioSource.UNPROCESSED else MediaRecorder.AudioSource.VOICE_RECOGNITION
        for (rate in intArrayOf(48_000, 44_100)) {
            val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (min <= 0) continue
            val r = runCatching {
                AudioRecord(source, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(min, 4096 * 2 * 4))
            }.getOrNull() ?: continue
            if (r.state == AudioRecord.STATE_INITIALIZED) return r
            r.release()
        }
        return null
    }
}

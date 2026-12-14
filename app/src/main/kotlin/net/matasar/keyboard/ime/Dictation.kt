package net.matasar.keyboard.ime

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal object GigaAm {
    init { System.loadLibrary("hcvoice") }
    external fun decode(path: String, samples: FloatArray, count: Int): ByteArray?
}

internal val Context.voiceModel get() = File(noBackupFilesDir, "GigaAM-Dev-Q8_0.gguf")
internal val Context.micGranted get() =
    checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

enum class DictationState { IDLE, LISTENING, DECODING }

private const val RATE = 16000
private const val LIMIT = RATE * 30

/** Each job belongs to one editor. Cancellation discards even a pending native result. */
internal class Dictation(
    private val context: Context,
    private val scope: CoroutineScope,
    private val state: (DictationState) -> Unit,
    private val result: (String?) -> Unit,
) {
    private var job: Job? = null
    private var stop = CompletableDeferred<Unit>()

    fun cancel() {
        job?.cancel()
        job = null
        state(DictationState.IDLE)
    }

    fun toggle() {
        if (job != null) {
            stop.complete(Unit)
            return
        }
        val end = CompletableDeferred<Unit>()
        stop = end
        job = scope.launch {
            val text = try {
                val audio = FloatArray(LIMIT)
                val size = withContext(Dispatchers.IO) { capture(audio, end) }
                state(DictationState.DECODING)
                if (size < RATE / 4) null else withContext(Dispatchers.Default) {
                    // A cancelled native call may still be finishing on another thread.
                    engine.withLock {
                        GigaAm.decode(context.voiceModel.path, audio, size)?.decodeToString()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            } catch (_: LinkageError) {
                null
            }
            ensureActive()
            job = null
            state(DictationState.IDLE)
            result(text?.takeIf { it.isNotBlank() }?.let(::spokenPunctuation))
        }
    }

    private suspend fun capture(audio: FloatArray, end: Deferred<Unit>): Int {
        check(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        val channel = AudioFormat.CHANNEL_IN_MONO
        val format = AudioFormat.ENCODING_PCM_FLOAT
        val minimum = AudioRecord.getMinBufferSize(RATE, channel, format)
        check(minimum > 0)
        val recorder = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,
            RATE, channel, format, maxOf(minimum, RATE))
        try {
            currentCoroutineContext().ensureActive()
            recorder.startRecording()
            check(recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            withContext(Dispatchers.Main) { state(DictationState.LISTENING) }
            var count = 0
            while (count < LIMIT && !end.isCompleted) {
                currentCoroutineContext().ensureActive()
                val n = recorder.read(audio, count, minOf(640, LIMIT - count), AudioRecord.READ_BLOCKING)
                check(n > 0)
                count += n
            }
            return count
        } finally {
            recorder.release()
        }
    }

    private companion object { val engine = Mutex() }
}

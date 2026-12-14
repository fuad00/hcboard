package net.matasar.keyboard.ime

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal object GigaAm {
    init { System.loadLibrary("hcvoice") }
    external fun open(path: String): Boolean
    external fun decode(samples: FloatArray): ByteArray?
    external fun close()
}

internal val Context.voiceModel get() = File(noBackupFilesDir, "GigaAM-Dev-Q8_0.gguf")
internal val Context.micGranted get() =
    checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

enum class DictationState { IDLE, LISTENING, DECODING }

/** Each job belongs to one editor. Cancellation discards even a pending native result. */
internal class Dictation(
    private val context: Context,
    private val scope: CoroutineScope,
    private val state: (DictationState) -> Unit,
    private val preview: (String) -> Unit,
    private val result: (String?) -> Unit,
) {
    private var job: Job? = null
    private var stop = CompletableDeferred<Unit>()

    fun cancel() {
        job?.cancel()
        job = null
        state(DictationState.IDLE)
    }

    fun toggle(live: Boolean) {
        if (job != null) {
            state(DictationState.DECODING)
            stop.complete(Unit)
            return
        }
        val end = CompletableDeferred<Unit>()
        stop = end
        job = scope.launch {
            val text = try {
                recognize(end, live)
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
            result(text?.takeIf { it.isNotBlank() })
        }
    }

    private suspend fun recognize(end: Deferred<Unit>, live: Boolean): String = coroutineScope {
        val queue = Channel<SpeechWindow>(4)
        val pending = AtomicBoolean()
        launch(Dispatchers.IO) {
            try {
                capture(end, queue, pending, live)
            } finally {
                queue.close()
            }
        }
        withContext(Dispatchers.Default) {
            engine.withLock {
                val transcript = SpeechTranscript()
                try {
                    check(GigaAm.open(context.voiceModel.path))
                    for (window in queue) {
                        ensureActive()
                        if (!window.final && end.isCompleted) continue
                        val samples = window.audio
                        val decoded = if (samples.size < AUDIO_RATE / 5 || samples.all { it == 0f }) ""
                            else GigaAm.decode(samples)?.decodeToString() ?: error("Speech decoder failed")
                        val text = transcript.update(decoded, window.final)
                        if (!window.final) pending.set(false)
                        if (live && text.isNotBlank() && !end.isCompleted) {
                            withContext(Dispatchers.Main) { if (!end.isCompleted) preview(text) }
                        }
                    }
                    transcript.result()
                } finally {
                    GigaAm.close()
                }
            }
        }
    }

    private suspend fun capture(
        end: Deferred<Unit>,
        queue: Channel<SpeechWindow>,
        pending: AtomicBoolean,
        live: Boolean,
    ) {
        check(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        val channel = AudioFormat.CHANNEL_IN_MONO
        val format = AudioFormat.ENCODING_PCM_FLOAT
        val minimum = AudioRecord.getMinBufferSize(AUDIO_RATE, channel, format)
        check(minimum > 0)
        val recorder = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,
            AUDIO_RATE, channel, format, maxOf(minimum, AUDIO_RATE * 4))
        try {
            currentCoroutineContext().ensureActive()
            recorder.startRecording()
            check(recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            withContext(Dispatchers.Main) { if (!end.isCompleted) state(DictationState.LISTENING) }
            val windows = SpeechWindows()
            val frame = FloatArray(FRAME)
            while (!end.isCompleted) {
                currentCoroutineContext().ensureActive()
                val n = recorder.read(frame, 0, FRAME, AudioRecord.READ_BLOCKING)
                check(n > 0)
                val window = windows.add(frame, n, live && !pending.get()) ?: continue
                if (window.final) {
                    queue.send(window)
                } else {
                    pending.set(true)
                    if (!queue.trySend(window).isSuccess) pending.set(false)
                }
            }
            recorder.stop()
            windows.finish()?.let { queue.send(it) }
        } finally {
            recorder.release()
        }
    }

    private companion object { val engine = Mutex() }
}

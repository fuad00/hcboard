package net.matasar.keyboard.ime

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal object SpeechEngine {
    init { System.loadLibrary("hcvoice") }
    external fun open(path: String): Boolean
    external fun decode(samples: FloatArray): ByteArray?
    external fun begin(terms: Array<ByteArray>, aliases: Array<ByteArray>, owners: IntArray): Boolean
    external fun feed(samples: FloatArray, finish: Boolean): ByteArray?
    external fun close()
}

internal data class VoiceRequest(
    val model: VoiceModel,
    val live: Boolean,
    val developer: Boolean,
    val vocabularyHelp: Boolean,
)

private class StreamBias(vocabulary: Vocabulary, enabled: Boolean) {
    private val entries = if (enabled) vocabulary.entries else emptyList()
    private val names = entries.map { it.term.encodeToByteArray() }.toTypedArray()
    private val spellings = entries.flatMap { it.aliases }.map { it.encodeToByteArray() }.toTypedArray()
    private val owners = entries.flatMapIndexed { i, term -> List(term.aliases.size) { i } }.toIntArray()

    fun begin() = check(SpeechEngine.begin(names, spellings, owners))
}

internal val Context.micGranted get() =
    checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

enum class DictationState { IDLE, PREPARING, LISTENING, DECODING }

/** Each job belongs to one editor. Cancellation discards even a pending native result. */
internal class Dictation(
    private val context: Context,
    private val scope: CoroutineScope,
    private val state: (DictationState) -> Unit,
    private val preview: (Int, String) -> Unit,
    private val result: (Boolean) -> Unit,
) {
    private var boundary = AtomicInteger()
    fun splitAt(index: Int) = boundary.set(index)

    private var job: Job? = null
    private var stop = CompletableDeferred<Unit>()

    fun cancel() {
        job?.cancel()
        job = null
        state(DictationState.IDLE)
    }

    fun stopRecording() {
        if (job != null) {
            state(DictationState.DECODING)
            stop.complete(Unit)
        }
    }

    fun start(request: VoiceRequest) {
        if (job != null) return
        val end = CompletableDeferred<Unit>()
        val cuts = AtomicInteger()
        boundary = cuts
        stop = end
        job = scope.launch {
            val success = try {
                recognize(end, request, cuts)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            } catch (_: LinkageError) {
                false
            }
            ensureActive()
            job = null
            state(DictationState.IDLE)
            result(success)
        }
    }

    private suspend fun recognize(end: Deferred<Unit>, request: VoiceRequest, cuts: AtomicInteger): Unit = coroutineScope {
        val streaming = request.model == VoiceModel.EN
        val live = request.live
        val queue = Channel<SpeechWindow>(if (streaming) 80 else 4)
        val pending = AtomicBoolean()
        launch(Dispatchers.IO) {
            try {
                capture(end, queue, pending, live, streaming, cuts)
            } finally {
                queue.close()
            }
        }
        withContext(Dispatchers.Default) {
            engine.withLock {
                var transcript = SpeechTranscript(russian = !streaming)
                var segment = 0
                val custom = try {
                    VoiceTerms.load(context.noBackupFilesDir)
                } catch (_: java.io.IOException) {
                    emptyList()
                } catch (_: IllegalArgumentException) {
                    emptyList()
                }
                val vocabulary = Vocabulary(custom, request.developer)
                val bias = StreamBias(vocabulary, request.vocabularyHelp)
                var needBegin = true
                var lastPreview = ""
                try {
                    check(SpeechEngine.open(request.model.file(context.noBackupFilesDir).path))
                    for (window in queue) {
                        ensureActive()
                        if (window.segment != segment) {
                            segment = window.segment
                            transcript = SpeechTranscript(russian = !streaming)
                            lastPreview = ""
                        }
                        val samples = window.audio
                        var explicitPeriod = false
                        val decoded = if (streaming) {
                            if (needBegin) bias.begin()
                            needBegin = window.final
                            val raw = checkNotNull(SpeechEngine.feed(samples, window.final))
                            if (!window.final && (!live || end.isCompleted)) continue
                            raw.decodeToString()
                        } else {
                            if (!window.final && end.isCompleted) continue
                            russianSpeech(samples)?.let { speech ->
                                val raw = checkNotNull(SpeechEngine.decode(speech)).decodeToString()
                                val phrase = cleanRussianWindow(raw)
                                ensureActive()
                                explicitPeriod = window.final && explicitlySpokenPeriod(phrase, speech) { tail ->
                                    SpeechEngine.decode(tail)?.decodeToString().orEmpty()
                                }
                                phrase
                            }.orEmpty()
                        }
                        if (!window.final && !streaming) pending.set(false)
                        if (!window.final && (decoded.isBlank() || decoded == lastPreview)) continue
                        lastPreview = if (window.final) "" else decoded
                        val text = transcript.update(vocabulary.correct(decoded), window.final, explicitPeriod)
                        if (window.final || (live && !end.isCompleted)) {
                            withContext(Dispatchers.Main) { preview(segment, text) }
                        }
                    }
                } finally {
                    SpeechEngine.close()
                }
            }
        }
    }

    private suspend fun capture(
        end: Deferred<Unit>,
        queue: Channel<SpeechWindow>,
        pending: AtomicBoolean,
        live: Boolean,
        streaming: Boolean,
        cuts: AtomicInteger,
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
            val windows = if (streaming) null else SpeechWindows()
            val blocks = if (streaming) StreamingBlocks() else null
            val frame = FloatArray(FRAME)
            var segment = 0
            suspend fun flush() {
                (blocks?.finish() ?: windows?.finish())?.let { queue.send(it.copy(segment = segment)) }
            }
            while (!end.isCompleted) {
                currentCoroutineContext().ensureActive()
                val n = recorder.read(frame, 0, FRAME, AudioRecord.READ_BLOCKING)
                check(n > 0)
                val next = cuts.get()
                if (next != segment) {
                    // The audio before the keystroke must be finalized before
                    // later speech, even if the decoder is several blocks behind.
                    flush()
                    segment = next
                }
                if (blocks != null) {
                    blocks.add(frame, n)?.let { queue.send(it.copy(segment = segment)) }
                    continue
                }
                val window = windows!!.add(frame, n, live && !pending.get()) ?: continue
                if (window.final) {
                    queue.send(window.copy(segment = segment))
                } else {
                    pending.set(true)
                    if (!queue.trySend(window.copy(segment = segment)).isSuccess) pending.set(false)
                }
            }
            recorder.stop()
            flush()
        } finally {
            recorder.release()
        }
    }

    private companion object { val engine = Mutex() }
}

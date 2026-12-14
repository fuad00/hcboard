package net.matasar.keyboard.ime

internal const val AUDIO_RATE = 16000
internal const val FRAME = AUDIO_RATE / 25

internal data class SpeechWindow(val audio: FloatArray, val final: Boolean, val segment: Int = 0)

/** Keep only the current phrase. Prefer a pause, otherwise split at the
 * quietest 40 ms frame in the last two seconds, retaining the entire tail. */
internal class SpeechWindows {
    private val buffer = FloatArray(AUDIO_RATE * 10)
    private var size = 0
    private var quiet = 0
    private var lastPreview = 0
    private var lowest = Float.MAX_VALUE
    private var split = 0

    fun add(frame: FloatArray, count: Int, preview: Boolean): SpeechWindow? {
        require(count in 1..FRAME)
        frame.copyInto(buffer, size, 0, count)
        size += count
        var power = 0f
        for (i in 0 until count) power += frame[i] * frame[i]
        power /= count
        quiet = if (power < 0.000025f) quiet + count else 0
        if (size >= AUDIO_RATE * 8 && power < lowest) {
            lowest = power
            split = size
        }
        if (size >= AUDIO_RATE * 4 && quiet >= AUDIO_RATE / 3) return cut(size)
        if (size + FRAME > buffer.size) return cut(split)
        if (!preview || size - lastPreview < AUDIO_RATE * 3 / 4 || quiet >= AUDIO_RATE) return null
        lastPreview = size
        return SpeechWindow(buffer.copyOf(size), false)
    }

    fun finish(): SpeechWindow? = if (size == 0) null else cut(size)

    private fun cut(end: Int): SpeechWindow {
        val audio = buffer.copyOf(end)
        buffer.copyInto(buffer, 0, end, size)
        size -= end
        lowest = Float.MAX_VALUE
        split = 0
        quiet = 0
        lastPreview = 0
        return SpeechWindow(audio, true)
    }
}

/** A provisional pass replaces the current phrase. Only final passes accumulate. */
internal class SpeechTranscript(private val russian: Boolean = false) {
    private val complete = StringBuilder()
    private var keepPeriod = false

    fun update(text: String, final: Boolean, explicitPeriod: Boolean = false): String {
        val phrase = text.trim()
        val separator = if (complete.isEmpty() || phrase.isEmpty()) "" else " "
        if (!final) return render("$complete$separator$phrase")
        if (phrase.isNotEmpty()) keepPeriod = explicitPeriod
        complete.append(separator).append(phrase)
        return result()
    }

    fun result(): String = render(complete.toString(), keepPeriod)

    // Keep punctuation between phrases. Remove an automatic period only
    // at the visible end, before turning the spoken word "точка" into ".".
    private fun render(raw: String, explicit: Boolean = false): String {
        val text = raw.trimEnd()
        val drop = russian && !explicit && text.endsWith('.') && !text.endsWith("..") &&
            !abbreviation.containsMatchIn(text)
        return spokenPunctuation(if (drop) text.dropLast(1) else text)
    }

    private companion object {
        val abbreviation = Regex("""(?<![\p{L}\p{N}])(?:\p{L}\. *){2,}$""")
    }
}

/** Unique PCM blocks for the native decoder. Bound rescoring history while
 * keeping the recording alive across stream boundaries. */
internal class StreamingBlocks {
    private val block = FloatArray(FRAME * 4)
    private var used = 0
    private var duration = 0
    private var quiet = 0

    fun add(frame: FloatArray, n: Int): SpeechWindow? {
        require(n in 1..FRAME)
        frame.copyInto(block, used, 0, n)
        used += n
        duration += n
        var power = 0f
        for (i in 0 until n) power += frame[i] * frame[i]
        quiet = if (power / n < 0.000025f) quiet + n else 0
        if (duration >= AUDIO_RATE * 60 || (duration >= AUDIO_RATE * 12 && quiet >= AUDIO_RATE / 2))
            return finish()
        if (used + FRAME <= block.size) return null
        return SpeechWindow(block.copyOf(used), false).also { used = 0 }
    }

    fun finish(): SpeechWindow? {
        if (duration == 0) return null
        val packet = SpeechWindow(block.copyOf(used), true)
        used = 0
        duration = 0
        quiet = 0
        return packet
    }
}

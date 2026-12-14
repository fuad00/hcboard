package net.matasar.keyboard.ime

internal const val AUDIO_RATE = 16000
internal const val FRAME = AUDIO_RATE / 25

internal data class SpeechWindow(val audio: FloatArray, val final: Boolean)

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
internal class SpeechTranscript {
    private val complete = StringBuilder()

    fun update(text: String, final: Boolean): String {
        val phrase = text.trim()
        val separator = if (complete.isEmpty() || phrase.isEmpty()) "" else " "
        if (!final) return spokenPunctuation("$complete$separator$phrase")
        complete.append(separator).append(phrase)
        return result()
    }

    fun result(): String = spokenPunctuation(complete.toString())
}

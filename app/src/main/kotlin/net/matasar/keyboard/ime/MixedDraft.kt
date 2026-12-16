package net.matasar.keyboard.ime

/** Main-thread draft. A recognizer revision can only replace its own speech,
 * never a manual edit. A run of taps shares one boundary until speech resumes. */
internal class MixedDraft {
    private data class Part(var speech: String = "", var deleted: Int = 0, var typed: String = "")
    private val parts = mutableListOf(Part())
    val boundary get() = parts.lastIndex
    val manual get() = parts.joinToString("") { it.typed }

    fun revise(index: Int, text: String) {
        parts[index].speech = text
    }

    fun edit(text: String, before: Int): Boolean {
        if (before > 0 && render().isEmpty()) return false
        if (parts.size == 1 || parts.last().speech.isNotEmpty()) parts.add(Part())
        var remove = before
        for (i in parts.lastIndex - 1 downTo 0) {
            val p = parts[i]
            if (remove <= 0) break
            val n = minOf(remove, p.typed.length)
            p.typed = p.typed.dropLast(n)
            remove -= n
            val count = minOf(remove, (p.speech.length - p.deleted).coerceAtLeast(0))
            p.deleted += count
            remove -= count
        }
        parts[parts.lastIndex - 1].typed += text
        return true
    }

    fun render(): String = buildString {
        for (p in parts) {
            val spoken = p.speech.dropLast(p.deleted).trimEnd { it.isHighSurrogate() }
            if (spoken.isNotEmpty() && isNotEmpty() && !last().isWhitespace() &&
                spoken.first().isLetterOrDigit() && last() !in "([{/") append(' ')
            append(spoken)
            if (p.typed.isNotEmpty() && p.typed.first() in "!?.," && endsWith(".") && !endsWith("..")) {
                setLength(length - 1)
            }
            append(p.typed)
        }
    }
}

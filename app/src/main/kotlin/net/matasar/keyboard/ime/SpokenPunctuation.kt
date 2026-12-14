package net.matasar.keyboard.ime

private val commands = mapOf(
    "запятая" to ",", "точка" to ".", "вопросительный знак" to "?",
    "восклицательный знак" to "!", "двоеточие" to ":", "точка с запятой" to ";",
    "новая строка" to "\n",
)

// The recognizer may already have put punctuation on either side of a spoken mark.
private val spoken = Regex(
    """[ \t.,!?;:]*(?<![\p{L}\p{N}_])(точка с запятой|вопросительный знак|восклицательный знак|новая строка|запятая|двоеточие|точка)(?![\p{L}\p{N}_])[.,!?;:]*""",
    RegexOption.IGNORE_CASE,
)

internal fun spokenPunctuation(text: String): String = spoken.replace(text.trim()) {
    commands.getValue(it.groupValues[1].lowercase())
}.replace("\n ", "\n")

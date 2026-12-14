package net.matasar.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenPunctuationTest {
    @Test fun spokenMarksReplaceAutomaticOnes() {
        assertEquals("Привет, мир.", spokenPunctuation("Привет. Запятая, мир точка."))
        assertEquals("Где GitHub Actions?", spokenPunctuation("Где GitHub Actions вопросительный знак."))
        assertEquals("Да; нет!\nКонец", spokenPunctuation("Да точка с запятой нет восклицательный знак новая строка Конец"))
    }

    @Test fun preservesTechnicalNamesAndWholeWords() {
        assertEquals("Карточка vLLM, Claude Code.", spokenPunctuation("Карточка vLLM, Claude Code."))
    }
}

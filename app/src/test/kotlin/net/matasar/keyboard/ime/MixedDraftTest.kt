package net.matasar.keyboard.ime

import kotlin.test.*

class MixedDraftTest {
    private val draft = MixedDraft()

    @Test fun lateRevisionPreservesPunctuationAndFollowingSpeech() {
        draft.revise(0, "Привет")
        repeat(3) { draft.edit("!", 0) }
        assertEquals("Привет!!!", draft.render())
        assertEquals(1, draft.boundary)
        draft.revise(0, "Привет, друг")
        draft.revise(1, "Как дела?")
        assertEquals("Привет, друг!!! Как дела?", draft.render())
        assertEquals("!!!", draft.manual)
    }

    @Test fun typingBeforeFirstPreviewOrDuringFinalization() {
        draft.edit("!!!", 0)
        draft.revise(0, "Hello, friend.")
        assertEquals("Hello, friend!!!", draft.render())
        draft.revise(1, "Good")
        draft.edit(" world", 0)
        draft.revise(1, "Goodbye")
        assertEquals("Hello, friend!!! Goodbye world", draft.render())
        assertEquals("!!! world", draft.manual)
    }

    @Test fun deletesAndEmojiSurviveUpdates() {
        assertFalse(draft.edit("", 1))
        draft.revise(0, "Тест")
        draft.edit("🙂", 0)
        draft.edit("", 2)
        draft.edit("", 1)
        draft.edit("ты", 0)
        assertEquals("Тесты", draft.render())
        assertEquals("ты", draft.manual)
    }

    @Test fun manualOnlyAndNoExtraSpaces() {
        draft.edit("Test ", 0)
        draft.revise(1, "one")
        draft.edit(" + ", 0)
        draft.revise(2, "two")
        assertEquals("Test one + two", draft.render())
        assertEquals("Test  + ", draft.manual)
    }
}

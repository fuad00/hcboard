package net.matasar.keyboard.ime

import kotlin.random.Random
import kotlin.test.*

class RussianAudioTest {
    private fun noise(seconds: Int, volume: Float): FloatArray {
        val random = Random(44)
        return FloatArray(AUDIO_RATE * seconds) { (random.nextFloat() - 0.5f) * volume }
    }

    @Test fun silenceAndConstantBackgroundDoNotReachDecoder() {
        assertNull(russianSpeech(FloatArray(AUDIO_RATE)))
        assertNull(russianSpeech(FloatArray(AUDIO_RATE) { 0.01f }))
        assertNull(russianSpeech(noise(2, 0.05f)))
        assertNull(russianSpeech(noise(4, 0.001f)))
        val click = FloatArray(AUDIO_RATE)
        click[42] = 1f
        assertNull(russianSpeech(click))
    }

    @Test fun quietSpeechAndInternalPausesSurvive() {
        val pcm = FloatArray(AUDIO_RATE * 4)
        for (i in AUDIO_RATE until AUDIO_RATE * 3) {
            if (i % AUDIO_RATE < AUDIO_RATE / 3) pcm[i] = if (i % 2 == 0) 0.001f else -0.001f
        }
        val kept = assertNotNull(russianSpeech(pcm))
        assertEquals(pcm.count { it != 0f }, kept.count { it != 0f })
        assertTrue(kept.size in AUDIO_RATE..AUDIO_RATE * 3)
    }

    @Test fun noiseAcknowledgementsAreFilteredBeforeMergingWindows() {
        val t = SpeechTranscript(russian = true)
        fun add(raw: String, final: Boolean = true) = t.update(cleanRussianWindow(raw), final)
        assertEquals("", add("Okay."))
        assertEquals("Привет", add("Привет. Okay.", false))
        assertEquals("Привет", add("Привет. Okay. Mm-hmm."))
        assertEquals("Привет", add("Okay!"))
        assertEquals("Привет. Проверь сборку", add("Okay, Проверь Okay сборку."))
        assertEquals("Привет. Проверь сборку", add("Mm-jmm."))
    }

    @Test fun preserveRussianWordsAndTechnicalNames() {
        for (s in listOf("Окей.", "OK", "OkayAPI", "isOkay", "Okay.kt", "Okay_1", "«Okay»", "https://example.org/Okay")) {
            assertEquals(s, cleanRussianWindow(s))
        }
        assertEquals("Okay.", SpeechTranscript().update("Okay.", true))
    }

    @Test fun transcriptPreservesVocabularyOutput() {
        val t = SpeechTranscript(russian = true)
        assertEquals("Okay", t.update("Okay.", false))
        assertEquals("Окей", t.update("Окей.", true))
        assertEquals("Окей", t.update("", true))
    }

    @Test fun onlyCurrentRussianEndingLosesAutomaticPeriod() {
        val t = SpeechTranscript(russian = true)
        assertEquals("Готово", t.update("Готово.", false))
        assertEquals("Готово", t.update("Готово.", true))
        assertEquals("Готово. Запуск в 10", t.update("Запуск в 10.", false))
        assertEquals("Готово. Запуск в 10.", t.update("Запуск в 10 точка.", true))
        assertEquals("Готово. Запуск в 10.", t.result())
        assertEquals("Done.", SpeechTranscript().update("Done.", true))
    }

    @Test fun preserveQuestionsExclamationsAndTechnicalPunctuation() {
        for (s in listOf("Да?", "Верно!", "Подожди...", "И т. д.", "Версия 1.2.3", "llama.cpp")) {
            assertEquals(s, SpeechTranscript(russian = true).update(s, true))
        }
        assertEquals("Как дела?", SpeechTranscript(true).update("Как дела вопросительный знак.", true))
        assertEquals("Тест.", SpeechTranscript(true).update("Тест. Точка.", true))
    }

    @Test fun normalizedPeriodIsRecheckedAndSurvivesASilentWindow() {
        val speech = FloatArray(AUDIO_RATE)
        val explicit = explicitlySpokenPeriod("Завтра в 10.", speech) {
            assertEquals(AUDIO_RATE * 4 / 5, it.size)
            "Десять точка."
        }
        assertTrue(explicit)
        assertFalse(explicitlySpokenPeriod("Завтра в 10.", speech) { "Карточка." })
        assertFalse(explicitlySpokenPeriod("Завтра точка.", speech) { fail("No second pass needed") })
        val t = SpeechTranscript(true)
        assertEquals("Завтра в 10.", t.update("Завтра в 10.", true, explicit))
        assertEquals("Завтра в 10.", t.update("", true))
        assertEquals("Завтра в 10. Пока", t.update("Пока.", true))
    }
}

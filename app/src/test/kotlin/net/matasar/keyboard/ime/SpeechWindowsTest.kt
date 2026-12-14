package net.matasar.keyboard.ime

import net.matasar.keyboard.settings.Settings
import kotlin.test.*

class SpeechWindowsTest {
    @Test fun longRecordingKeepsEverySampleExactlyOnce() {
        val windows = SpeechWindows()
        val frame = FloatArray(FRAME)
        var seen = 0
        var previews = 0
        fun consume(w: SpeechWindow) {
            assertTrue(w.audio.size <= AUDIO_RATE * 10)
            if (!w.final) {
                previews++
                return
            }
            for (sample in w.audio) {
                if (sample != (seen + 1).toFloat()) fail("Discontinuity at $seen")
                seen++
            }
        }
        repeat(25 * 125) { index ->
            for (i in frame.indices) frame[i] = (index * FRAME + i + 1).toFloat()
            windows.add(frame, FRAME, true)?.let(::consume)
        }
        windows.finish()?.let(::consume)
        assertTrue(previews > 125)
        assertEquals(125 * AUDIO_RATE, seen)
        assertNull(windows.finish())
    }

    @Test fun noPreviewStillSegmentsAtPauses() {
        assertTrue(Settings().liveDictation)
        assertFalse(Settings(liveDictation = false).liveDictation)
        val windows = SpeechWindows()
        val speech = FloatArray(FRAME) { 0.1f }
        repeat(100) { assertNull(windows.add(speech, FRAME, false)) }
        val pause = FloatArray(FRAME)
        repeat(8) { assertNull(windows.add(pause, FRAME, false)) }
        assertTrue(windows.add(pause, FRAME, false)!!.final)
        assertNull(windows.finish())
    }

    @Test fun provisionalWordsAreReplacedAndPunctuationCrossesBoundaries() {
        val t = SpeechTranscript()
        assertEquals("Используй кло", t.update("Используй кло", false))
        assertEquals("Используй Claude Code.", t.update("Используй Claude Code.", true))
        assertEquals("Используй Claude Code, затем", t.update("Запятая затем", false))
        t.update("Запятая затем GitHub Actions точка.", true)
        assertEquals("Используй Claude Code, затем GitHub Actions.", t.result())
    }
}

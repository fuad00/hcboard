package net.matasar.keyboard.ui

import net.matasar.keyboard.layout.*
import kotlin.test.*

class TapOrderTest {
    private val output = mutableListOf<String>()
    private val taps = TapOrder { output.add(it.label) }
    private val keys = LettersLayer.rows[0].keys
    private val a = keys[0]
    private val b = keys[1]
    private val c = keys[2]

    @Test fun rapidRussianAndEnglishTypingWithOverlappingThumbs() {
        val random = kotlin.random.Random(42)
        val pressed = mutableListOf<Key>()
        val expected = mutableListOf<String>()
        for (language in listOf(Languages.russian, Languages.english)) {
            val alphabet = language.lettersLayer(true).rows.flatMap { it.keys }
                .filter { it.action is KeyAction.Letter || it.action == KeyAction.Space }
            repeat(5_000) {
                val key = alphabet.random(random)
                // A second touch on the same button ends its previous tap first.
                if (pressed.remove(key)) taps.end(key, true)
                taps.down(key)
                expected.add(key.label)
                pressed.add(key)
                if (pressed.size == 2 || random.nextBoolean()) {
                    taps.end(pressed.removeAt(random.nextInt(pressed.size)), true)
                }
            }
            pressed.forEach { taps.end(it, true) }
            pressed.clear()
        }
        assertEquals(expected, output)
    }

    @Test fun allThreeFingerReleaseOrders() {
        for (x in 0..2) for (y in 0..2) {
            if (x == y) continue
            output.clear()
            keys.take(3).forEach(taps::down)
            for (i in listOf(x, y, 3 - x - y)) taps.end(keys[i], true)
            assertEquals(listOf("q", "w", "e"), output)
        }
    }

    @Test fun noDuplicateAfterEarlyReleaseOrLongHold() {
        taps.down(a)
        taps.down(b)
        taps.end(b, true)
        assertFalse(taps.canHold(a))
        taps.end(a, true)
        taps.down(a)
        taps.end(a, true)
        assertEquals(listOf("q", "w", "q"), output)
    }

    @Test fun cancelledFingerAndSpace() {
        val space = spaceKey()
        taps.down(a)
        taps.down(b)
        taps.end(a, false)
        taps.down(space)
        taps.end(space, true)
        taps.end(b, true)
        assertEquals(listOf("w", space.label), output)
    }

    @Test fun repeatDoesNotSendAnExtraDelete() {
        val delete = backspaceKey()
        taps.down(a)
        taps.down(delete)
        assertTrue(taps.startRepeat(delete))
        assertTrue(taps.startRepeat(delete))
        taps.down(c)
        taps.end(c, true)
        taps.end(a, true)
        taps.end(delete, false)
        assertEquals(listOf("q", "e"), output)
    }

    @Test fun heldModifierIsNeverFlushedByLetters() {
        val shift = shiftKey()
        taps.down(shift)
        taps.down(a)
        taps.end(a, true)
        taps.end(shift, false)
        assertEquals(listOf("q"), output)
    }
}

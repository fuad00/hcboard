package net.matasar.keyboard.ime

import net.matasar.keyboard.input.FakeEditorPort
import net.matasar.keyboard.input.InputDispatcher
import net.matasar.keyboard.layout.Languages
import net.matasar.keyboard.layout.LayerId
import net.matasar.keyboard.layout.LettersLayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SymbolSpaceTest {
    private val port = FakeEditorPort()
    private val controller = KeyboardController(InputDispatcher(port), clock = { 1000L })
    private val symbolsKey = LettersLayer.rows.last().keys.first()

    private fun tap(label: String) {
        val keys = controller.phoneLayout.layer(controller.layer).rows.flatMap { it.keys }
        controller.onKey(keys.first { it.label == label })
    }

    @Test
    fun `space after digits or punctuation inserts one space and returns to letters`() {
        for (text in listOf("123", "?", "!", ".", ",", "€", "#")) {
            controller.onKey(symbolsKey)
            if (text == "€" || text == "#") tap("#+=")
            for (c in text) tap(c.toString())
            assertTrue(controller.layer != LayerId.LETTERS)
            tap("English")
            assertEquals(LayerId.LETTERS, controller.layer)
        }
        assertEquals("123 ? ! . , € # ", port.committed.joinToString(""))
    }

    @Test
    fun `a space alone leaves either symbol page open`() {
        controller.onKey(symbolsKey)
        tap("English")
        assertEquals(LayerId.SYMBOLS, controller.layer)
        tap("#+=")
        tap("English")
        assertEquals(LayerId.CODE, controller.layer)
        assertEquals(listOf(" ", " "), port.committed)
    }

    @Test
    fun `a fresh page stays open but deleting a symbol arms the return`() {
        controller.onKey(symbolsKey)
        tap("?")
        tap("ABC")
        controller.onKey(symbolsKey)
        tap("English")
        assertEquals(LayerId.SYMBOLS, controller.layer)
        tap("7")
        tap("backspace")
        tap("English")
        assertEquals(LayerId.LETTERS, controller.layer)
    }

    @Test
    fun `deletion alone followed by a space returns from both symbol pages`() {
        for (second in listOf(false, true)) {
            tap("a")
            controller.onKey(symbolsKey)
            if (second) tap("#+=")
            tap("backspace")
            tap("English")
            assertEquals(LayerId.LETTERS, controller.layer)
            assertEquals(" ", port.committed.last())
        }
    }

    @Test
    fun `Russian stays selected after a digit and space`() {
        controller.switchLanguage(Languages.russian)
        controller.onKey(symbolsKey)
        tap("7")
        tap("Русский")
        assertEquals(LayerId.LETTERS, controller.layer)
        assertEquals(Languages.russian, controller.language)
        assertEquals(listOf("7", " "), port.committed)
    }
}

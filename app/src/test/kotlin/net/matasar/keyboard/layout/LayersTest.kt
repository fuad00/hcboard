package net.matasar.keyboard.layout

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LayersTest {

    @Test
    fun `every phone row adds up to ten units`() {
        for (layer in PhoneLayout.layers.values) {
            for ((index, row) in layer.rows.withIndex()) {
                assertEquals(10f, row.totalUnits, "${layer.id} row $index")
            }
        }
    }

    @Test
    fun `the number row tops the letters page, and its symbols key opens a page without digits`() {
        for (language in listOf(Languages.english, Languages.ukrainian)) {
            val plain = phoneLayout(language, withGlobe = true)
            val withDigits = phoneLayout(language, withGlobe = true, numberRow = true)
            val letters = withDigits.layers.getValue(LayerId.LETTERS)
            val digits = letters.rows[0]
            assertEquals((1..9).map { "$it" } + "0", digits.keys.map { it.label }, language.tag)
            assertTrue(digits.keys.all { it.action == KeyAction.Text(it.label) && it.style == KeyStyle.LETTER }, language.tag)
            assertEquals(letters.units, digits.totalUnits, 0.001f, language.tag)
            // The letter rows are the same; the page key says it opens symbols only.
            val plainRows = plain.layers.getValue(LayerId.LETTERS).rows
            assertEquals(plainRows.dropLast(1), letters.rows.drop(1).dropLast(1), language.tag)
            assertEquals("#+=", letters.rows.last().keys.first().label)
            assertEquals("123", plainRows.last().keys.first().label)
            assertEquals(symbolsBesideDigitsLayer(language.nativeName, withGlobe = true), withDigits.layers.getValue(LayerId.SYMBOLS))
            assertEquals(plain.layers.getValue(LayerId.CODE), withDigits.layers.getValue(LayerId.CODE))
        }
    }

    @Test
    fun `the page beside the digits has every symbol and mark, no digits, and the letters page's height`() {
        val page = symbolsBesideDigitsLayer("English", withGlobe = false)
        val labels = page.rows.flatMap { it.keys }.map { it.label }
        assertTrue(labels.none { it.length == 1 && it[0].isDigit() })
        for (symbol in "-/:;()$&@\"[]{}#%^*+=_\\|~<>$€£•.,?!'") assertTrue(symbol.toString() in labels, "missing $symbol")
        assertEquals(5, page.rows.size)
        assertEquals(phoneLayout(Languages.english, withGlobe = false, numberRow = true).layers.getValue(LayerId.LETTERS).rows.size, page.rows.size)
        for (row in page.rows) assertEquals(10f, row.totalUnits, 0.001f)
    }

    @Test
    fun `letters commit lower and upper case`() {
        val q = LettersLayer.rows[0].keys[0]
        assertEquals(KeyAction.Letter("q", "Q"), q.action)
    }

    @Test
    fun `vowels carry accents and consonants without them do not`() {
        val keys = LettersLayer.rows.flatMap { it.rows() }
        assertTrue(keys.first { it.label == "e" }.longPress.contains("é"))
        assertTrue(keys.first { it.label == "q" }.longPress.isEmpty())
    }

    @Test
    fun `layers link to each other the way the iPhone's do`() {
        assertEquals(KeyAction.SwitchLayer(LayerId.SYMBOLS), LettersLayer.rows[3].keys[0].action)
        assertEquals("123", LettersLayer.rows[3].keys[0].label)
        assertEquals(KeyAction.SwitchLayer(LayerId.CODE), SymbolsLayer.rows[2].keys[0].action)
        assertEquals("#+=", SymbolsLayer.rows[2].keys[0].label)
        assertEquals(KeyAction.SwitchLayer(LayerId.SYMBOLS), CodeLayer.rows[2].keys[0].action)
        assertEquals("123", CodeLayer.rows[2].keys[0].label)
        assertEquals(KeyAction.SwitchLayer(LayerId.LETTERS), CodeLayer.rows[3].keys[0].action)
        assertEquals("ABC", SymbolsLayer.rows[3].keys[0].label)
    }

    @Test
    fun `punctuation is centred and the currency follows the active language`() {
        for ((lang, currency) in listOf(Languages.russian to "₽", Languages.english to "$")) {
            val board = phoneLayout(lang, true)
            assertEquals(KeyAction.Text(currency), board.layer(LayerId.SYMBOLS).rows[1].keys[6].action)
            assertEquals(listOf("$", "€", "£"), board.layer(LayerId.CODE).rows[1].keys.slice(6..8).map { it.label })
            for (id in listOf(LayerId.SYMBOLS, LayerId.CODE)) {
                val row = board.layer(id).rows[2].keys
                assertEquals(listOf(".", ",", "?", "!", "'"), row.slice(1..5).map { it.label })
                assertEquals(5f, row.take(3).sumOf { it.width.toDouble() }.toFloat() + row[3].width / 2, 0.001f)
            }
        }
    }

    @Test
    fun `the symbol pages are the iPhone's 123 and #+= pages`() {
        fun labels(layer: Layer, index: Int) = layer.rows[index].keys.joinToString(" ") { it.label }
        assertEquals("1 2 3 4 5 6 7 8 9 0", labels(SymbolsLayer, 0))
        assertEquals("- / : ; ( ) $ & @ \"", labels(SymbolsLayer, 1))
        assertEquals("#+= . , ? ! ' backspace", labels(SymbolsLayer, 2))
        assertEquals("[ ] { } # % ^ * + =", labels(CodeLayer, 0))
        assertEquals("_ \\ | ~ < > $ € £ •", labels(CodeLayer, 1))
        assertEquals("123 . , ? ! ' backspace", labels(CodeLayer, 2))
        // What the two pages leave out is a long press away.
        val apostrophe = SymbolsLayer.rows[2].keys.first { it.label == "'" }
        assertEquals("`", apostrophe.longPress.first())
        assertEquals(listOf("–", "—"), SymbolsLayer.rows[1].keys.first { it.label == "-" }.longPress)
    }

    @Test
    fun `emoji replaces the globe and punctuation leaves room for space`() {
        for (layer in PhoneLayout.layers.values) {
            val keys = layer.rows.last().keys
            assertEquals(listOf(KeyAction.Emoji, KeyAction.Space, KeyAction.Enter), keys.drop(1).map { it.action })
            assertEquals(listOf(1.5f, 1f, 6f, 1.5f), keys.map { it.width })
        }
    }

    @Test
    fun `the bottom row is the same keys at the same shares of the width on every page and in every language`() {
        fun shares(layer: Layer) = layer.rows.last().let { row -> row.keys.map { it.action to it.width / layer.units } }
        for (withGlobe in listOf(false, true)) for (marks in FieldMarks.entries) for (side in GlobeSide.entries) {
            val reference = shares(phoneLayout(Languages.english, withGlobe, marks = marks, globeSide = side).layer(LayerId.LETTERS))
            for (language in Languages.all + Languages.bulgarianStandard) for (numberRow in listOf(false, true)) {
                val layout = phoneLayout(language, withGlobe, numberRow, marks, side)
                for (layer in layout.layers.values) {
                    val here = shares(layer)
                    val what = "${language.tag} ${layer.id} globe=$withGlobe $side digits=$numberRow $marks"
                    // The page key's target differs by page; everything else is the same key.
                    assertEquals(reference.drop(1).map { it.first }, here.drop(1).map { it.first }, what)
                    for ((a, b) in reference.zip(here)) assertEquals(a.second, b.second, 0.0001f, what)
                }
            }
        }
    }

    @Test
    fun `globe position never moves the emoji or space keys`() {
        assertEquals(phoneLayout(Languages.english, true), phoneLayout(Languages.english, true, globeSide = GlobeSide.RIGHT))
    }

    @Test
    fun `without a globe either side is the same row`() {
        assertEquals(
            phoneLayout(Languages.english, withGlobe = false),
            phoneLayout(Languages.english, withGlobe = false, globeSide = GlobeSide.RIGHT),
        )
    }

    @Test
    fun `an address field swaps the comma for what an address needs, on every page`() {
        fun labels(marks: FieldMarks) =
            phoneLayout(Languages.english, withGlobe = true, marks = marks).layers.getValue(LayerId.LETTERS).rows[3].keys.map { it.label }
        assertEquals(listOf("123", "emoji", "English", "enter"), labels(FieldMarks.NONE))
        assertEquals(listOf("123", "emoji", "@", "English", "enter"), labels(FieldMarks.EMAIL))
        assertEquals(listOf("123", "emoji", "/", "English", "enter"), labels(FieldMarks.URL))
        for (marks in FieldMarks.entries) {
            val layout = phoneLayout(Languages.ukrainian, withGlobe = false, marks = marks)
            for (layer in layout.layers.values) for (row in layer.rows) assertEquals(layer.units, row.totalUnits, 0.001f, "$marks ${layer.id}")
            assertEquals(symbolsLayer(Languages.ukrainian.nativeName, withGlobe = false, marks = marks), layout.layers.getValue(LayerId.SYMBOLS))
        }
    }

    private fun Row.rows() = keys
}

package net.matasar.keyboard.layout

/** Address fields keep a shortcut next to the space bar. */
enum class FieldMarks(val beforeSpace: String) { NONE(""), EMAIL("@"), URL("/") }

val languageKey = function("globe", KeyAction.SwitchLanguage, icon = KeyIcon.GLOBE)

/** Same proportions on both symbol pages and every alphabet. */
internal fun bottomRow(
    switchTo: LayerId,
    switchLabel: String,
    units: Float,
    spaceLabel: String,
    marks: FieldMarks,
): Row {
    val scale = units / 10f
    val keys = mutableListOf(function(switchLabel, KeyAction.SwitchLayer(switchTo), 1.5f * scale))
    keys += function("emoji", KeyAction.Emoji, scale, KeyIcon.EMOJI)
    if (marks != FieldMarks.NONE) keys += function(marks.beforeSpace, KeyAction.Text(marks.beforeSpace), scale)
    keys += spaceKey(units * (if (marks == FieldMarks.NONE) 6f else 5f) / 10f, spaceLabel)
    keys += enterKey(1.5f * scale)
    return Row(keys)
}

private fun punctuation() = symbols(".,?!'").map { it.copy(width = 1.4f) }.toTypedArray()

private fun commonSymbols(russian: Boolean) = symbols(if (russian) "-/:;()₽&@\"" else "-/:;()$&@\"")

/** Digits and common punctuation: the iPhone's 123 page. Currency follows the active language. */
fun symbolsLayer(spaceLabel: String, withGlobe: Boolean, marks: FieldMarks = FieldMarks.NONE, globeSide: GlobeSide = GlobeSide.LEFT, russian: Boolean = false) = Layer(
    id = LayerId.SYMBOLS,
    rows = listOf(
        row(*symbols("1234567890")),
        row(*commonSymbols(russian)),
        row(function("#+=", KeyAction.SwitchLayer(LayerId.CODE), 1.5f), *punctuation(), backspaceKey()),
        bottomRow(LayerId.LETTERS, "ABC", 10f, spaceLabel, marks),
    ),
)

/** Brackets, maths and the rest: the iPhone's #+= page. */
fun codeLayer(spaceLabel: String, withGlobe: Boolean, marks: FieldMarks = FieldMarks.NONE, globeSide: GlobeSide = GlobeSide.LEFT) = Layer(
    id = LayerId.CODE,
    rows = listOf(
        row(*symbols("[]{}#%^*+=")),
        row(*symbols("_\\|~<>$€£•")),
        row(function("123", KeyAction.SwitchLayer(LayerId.SYMBOLS), 1.5f), *punctuation(), backspaceKey()),
        bottomRow(LayerId.LETTERS, "ABC", 10f, spaceLabel, marks),
    ),
)

/**
 * The symbols page of a board whose letters page has the digits across the top already: no digit
 * row of its own, but the symbol rows of both iPhone pages and the common punctuation,
 * so it is one page, as tall as the letters page it replaces.
 */
fun symbolsBesideDigitsLayer(spaceLabel: String, withGlobe: Boolean, marks: FieldMarks = FieldMarks.NONE, globeSide: GlobeSide = GlobeSide.LEFT, russian: Boolean = false) = Layer(
    id = LayerId.SYMBOLS,
    rows = listOf(
        row(*commonSymbols(russian)),
        row(*symbols("[]{}#%^*+=")),
        row(*symbols("_\\|~<>$€£•")),
        row(*symbols(".,?!'").map { it.copy(width = 1.68f) }.toTypedArray(), backspaceKey(1.6f)),
        bottomRow(LayerId.LETTERS, "ABC", 10f, spaceLabel, marks),
    ),
)

/**
 * The digits across the top of the letters page, as on Gboard: ten keys that share the page's
 * width whatever its unit count, so a twelve-letter top row keeps them in line with it.
 */
internal fun numberRow(units: Float) = Row(symbols("1234567890").map { it.copy(width = units / 10f) })

/**
 * The phone layout for one language: its letters plus the shared symbols and code pages. With
 * [numberRow] the digits sit on the letters page, and its symbols key opens one page of symbols
 * with no digits of its own. An address field keeps its [marks] on every page’s
 * bottom row.
 */
fun phoneLayout(
    language: Language,
    withGlobe: Boolean,
    numberRow: Boolean = false,
    marks: FieldMarks = FieldMarks.NONE,
    globeSide: GlobeSide = GlobeSide.LEFT,
): KeyboardLayout = KeyboardLayout(
    layers = mapOf(
        LayerId.LETTERS to language.lettersLayer(withGlobe, numberRow, marks, globeSide),
        LayerId.SYMBOLS to
            if (numberRow) {
                symbolsBesideDigitsLayer(language.nativeName, withGlobe, marks, globeSide, language.tag == "ru")
            } else {
                symbolsLayer(language.nativeName, withGlobe, marks, globeSide, language.tag == "ru")
            },
        LayerId.CODE to codeLayer(language.nativeName, withGlobe, marks, globeSide),
    ),
)

/** QWERTY letters: English with no globe. */
val LettersLayer: Layer = Languages.english.lettersLayer(withGlobe = false)

val SymbolsLayer: Layer = symbolsLayer("English", withGlobe = false)

val CodeLayer: Layer = codeLayer("English", withGlobe = false)

val PhoneLayout: KeyboardLayout = phoneLayout(Languages.english, withGlobe = false)

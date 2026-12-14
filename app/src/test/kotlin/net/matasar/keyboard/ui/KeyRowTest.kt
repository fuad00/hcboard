package net.matasar.keyboard.ui

import net.matasar.keyboard.layout.Languages
import net.matasar.keyboard.layout.LettersLayer
import net.matasar.keyboard.layout.Row
import kotlin.test.Test
import kotlin.test.assertEquals

class KeyRowTest {

    private val unit = 36.6f
    private val gap = 5f

    /** Each key's right edge, the way a Compose Row shares out weights: what the gaps leave, by weight. */
    private fun rightEdges(row: Row, units: Float): List<Float> {
        val width = units * (unit + gap) - gap - (unit + gap) * (row.leadingUnits + row.trailingUnits)
        val spans = row.keys.map { keySpan(it.width, unit, gap) }
        val share = (width - gap * (row.keys.size - 1)) / spans.sum()
        var x = (unit + gap) * row.leadingUnits
        return spans.map { span -> (x + span * share).also { x = it + gap } }
    }

    @Test
    fun `space stays centered and the two left keys match the full action area`() {
        for (language in Languages.all) for (marks in net.matasar.keyboard.layout.FieldMarks.entries) {
            val layout = net.matasar.keyboard.layout.phoneLayout(language, true, marks = marks)
            for (layer in layout.layers.values) {
                val edges = rightEdges(layer.rows.last(), layer.units)
                val first = edges[0]
                val second = edges[1] - first - gap
                val spaceCenter = (edges[1] + gap + edges[2]) / 2
                assertEquals(first, second, 0.01f)
                assertEquals(edges[1], edges.last() - edges[2] - gap, 0.01f)
                assertEquals(edges.last() / 2, spaceCenter, 0.01f)
            }
        }
    }

    @Test
    fun `a key of one unit is one unit wide, and two units cover the gap between them`() {
        assertEquals(unit, keySpan(1f, unit, gap), 0.001f)
        assertEquals(2 * unit + gap, keySpan(2f, unit, gap), 0.001f)
        assertEquals(1.5f * unit + 0.5f * gap, keySpan(1.5f, unit, gap), 0.001f)
    }

    @Test
    fun `the home row still sits half a key in from the top row`() {
        val top = rightEdges(LettersLayer.rows[0], LettersLayer.units)
        val home = rightEdges(LettersLayer.rows[1], LettersLayer.units)
        assertEquals(top[0] + (unit + gap) / 2, home[0], 0.01f)
    }

    @Test
    fun `a span is never zero or less, before the board has a width`() {
        assertEquals(0.01f, keySpan(1f, 0f, gap))
    }
}

package net.matasar.keyboard.ui

import net.matasar.keyboard.layout.Key
import net.matasar.keyboard.layout.KeyAction

/**
 * Overlapping taps are ordered by contact, not by which thumb lifts first.
 * Flush older ordinary keys on release without waiting for a timer. Modifiers
 * stay held for chords, while cancelled gestures never dispatch a pending tap.
 * Each button passes its original key instance, even across recompositions.
 */
internal class TapOrder(private val dispatch: (Key) -> Unit) {
    private val pending = ArrayList<Key>(4)
    private var repeatingDelete: Key? = null

    private fun ordered(key: Key) = when (key.action) {
        is KeyAction.Letter, is KeyAction.Text, KeyAction.Space, KeyAction.Enter, KeyAction.Backspace -> true
        else -> false
    }

    fun down(key: Key) {
        if (ordered(key)) pending.add(key)
    }

    fun canHold(key: Key) = !ordered(key) || pending.any { it === key }

    fun startRepeat(key: Key): Boolean {
        if (key.action != KeyAction.Backspace || repeatingDelete === key) return true
        if (!canHold(key)) return false
        flushBefore(key)
        pending.removeAt(0)
        repeatingDelete = key
        return true
    }

    private fun flushBefore(key: Key) {
        while (pending.isNotEmpty() && pending.first() !== key) dispatch(pending.removeAt(0))
    }

    fun end(key: Key, tap: Boolean) {
        if (repeatingDelete === key) repeatingDelete = null
        if (!ordered(key)) {
            if (tap) dispatch(key)
            return
        }
        val index = pending.indexOfFirst { it === key }
        if (index < 0) return
        if (!tap) {
            pending.removeAt(index)
            return
        }
        flushBefore(key)
        dispatch(pending.removeAt(0))
    }
}

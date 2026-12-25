package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.ui.lobby.reorder
import kotlin.test.Test
import kotlin.test.assertEquals

class ReorderTest {
    private val order = listOf("a", "b", "c")

    private fun drop(id: String, top: Float) = reorder(order, id, top, gap = 2f) { 100f }.joinToString("")

    @Test
    fun movesPastHalfOfTheNeighbour() {
        assertEquals("abc", drop("a", 0f))
        assertEquals("abc", drop("a", 49f))
        assertEquals("bac", drop("a", 51f))
        assertEquals("bca", drop("a", 500f))
        assertEquals("cab", drop("c", -20f))
        assertEquals("acb", drop("c", 140f))
    }
}

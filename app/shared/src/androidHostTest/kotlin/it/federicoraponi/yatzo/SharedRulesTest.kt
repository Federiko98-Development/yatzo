package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.GameOptions
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Runs the cases shared with the Go server. */
class SharedRulesTest {
    @Serializable
    private data class Cases(val allowed: List<Allowed>, val games: List<Game>, val rejected: List<Rejected>, val dice: List<Dice>)

    @Serializable
    private data class Allowed(
        val name: String,
        val options: GameOptions = GameOptions(),
        val sheet: List<JsonArray>,
        val category: Category,
        val face: Int = 0,
        val expect: List<Int>,
    )

    @Serializable
    private data class Game(
        val name: String,
        val options: GameOptions = GameOptions(),
        val moves: List<JsonArray>,
        val expect: Expected,
    )

    @Serializable
    private data class Rejected(val name: String, val options: GameOptions = GameOptions(), val moves: List<JsonArray>)

    /** The boxes left out are not allowed. */
    @Serializable
    private data class Dice(
        val name: String,
        val options: GameOptions = GameOptions(),
        val sheet: List<JsonArray>,
        val dice: List<Int>,
        val expect: Map<Category, Int>,
    )

    @Serializable
    private data class Expected(
        val upper: Int,
        val upperBonus: Int,
        val lower: Int,
        val yahtzeeBonus: Int,
        val total: Int,
        val complete: Boolean,
    )

    private val cases = Json.decodeFromString<Cases>(File("../../rules-tests/cases.json").readText())

    private fun JsonArray.toMove() = Move(
        Json.decodeFromJsonElement(get(0)),
        get(1).jsonPrimitive.int,
        getOrNull(2)?.jsonPrimitive?.int ?: 0,
    )

    private fun play(name: String, options: GameOptions, moves: List<JsonArray>) =
        moves.fold(Sheet(options)) { sheet, move -> assertNotNull(sheet.play(move.toMove()), "$name: $move") }

    @Test
    fun allowedValues() {
        assertTrue(cases.allowed.isNotEmpty())
        for (c in cases.allowed) {
            assertEquals(c.expect, play(c.name, c.options, c.sheet).allowed(c.category, c.face), c.name)
        }
    }

    @Test
    fun scores() {
        assertTrue(cases.games.isNotEmpty())
        for (c in cases.games) {
            val s = play(c.name, c.options, c.moves).score
            assertEquals(
                c.expect,
                Expected(s.upper, s.upperBonus, s.lower, s.yahtzeeBonus, s.total, s.complete),
                c.name,
            )
        }
    }

    @Test
    fun movesForRealDice() {
        assertTrue(cases.dice.isNotEmpty())
        for (c in cases.dice) {
            val sheet = play(c.name, c.options, c.sheet)
            val moves = Category.entries.mapNotNull { sheet.moveFor(it, c.dice) }.associate { it.category to it.value }
            assertEquals(c.expect, moves, c.name)
        }
    }

    @Test
    fun rejectedMoves() {
        assertTrue(cases.rejected.isNotEmpty())
        for (c in cases.rejected) {
            assertNull(play(c.name, c.options, c.moves.dropLast(1)).play(c.moves.last().toMove()), c.name)
        }
    }
}

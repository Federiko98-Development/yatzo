package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.lobby.AwardKind
import it.federicoraponi.yatzo.lobby.LobbyPlayer
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.lobby.Phase
import it.federicoraponi.yatzo.lobby.awards
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.GameOptions
import it.federicoraponi.yatzo.rules.Move
import kotlin.test.Test
import kotlin.test.assertEquals

class AwardsTest {
    /** Values of the boxes in the order of the sheet, played from the first or from the last one. */
    private fun player(name: String, vararg values: Int, backwards: Boolean = false, removed: Boolean = false, quit: Boolean = false): LobbyPlayer {
        val moves = Category.entries.zip(values.toList()) { category, value -> Move(category, value) }
        return LobbyPlayer(
            name, name, 0, mine = false, host = false, online = true, removed = removed || quit, quit = quit,
            sheet = if (backwards) moves.reversed() else moves,
        )
    }

    private fun of(vararg players: LobbyPlayer) = awards(
        LobbyView("ABC234", Phase.Revealed, GameOptions(), host = false, turn = 0, round = 13, players = players.toList()),
    ).map { Triple(it.kind, it.player.name, it.number) }

    @Test
    fun aBonusThatWouldHaveWon() {
        // 206 with 61 above, against 210.
        val anna = player("Anna", 3, 6, 9, 12, 15, 16, 20, 20, 25, 30, 40, 0, 10)
        val bea = player("Bea", 1, 4, 9, 12, 15, 18, 22, 20, 25, 30, 40, 0, 20)
        assertEquals(listOf(Triple(AwardKind.LostByBonus, "Anna", 2), Triple(AwardKind.MissedBonus, "Bea", 4)), of(anna, bea))
    }

    @Test
    fun aComebackAndTheCollapseItCaused() {
        // The same boxes: Bea starts from the rich ones, Anna ends with them.
        val anna = player("Anna", 3, 6, 9, 12, 15, 18, 20, 20, 25, 30, 40, 50, 20)
        val bea = player("Bea", 2, 4, 6, 8, 10, 12, 20, 20, 25, 30, 40, 50, 20, backwards = true)
        assertEquals(listOf(AwardKind.Collapse to "Bea", AwardKind.Comeback to "Anna"), of(anna, bea).map { it.first to it.second })
    }

    @Test
    fun oneForEachPlayerAndThreeAtMost() {
        val anna = player("Anna", 3, 6, 9, 12, 15, 18, 20, 20, 25, 30, 40, 50, 20)
        val bea = player("Bea", 1, 2, 3, 4, 5, 6, 0, 0, 0, 0, 0, 50, 9)
        val ciro = player("Ciro", 2, 6, 6, 8, 10, 12, 0, 0, 25, 30, 0, 0, 22)
        val dora = player("Dora", 2, 6, 9, 12, 15, 18, 20, 20, 25, 30, 0, 0, 12)
        assertEquals(
            listOf(
                Triple(AwardKind.WastedYahtzee, "Bea", 0),
                Triple(AwardKind.MissedBonus, "Dora", 1),
                Triple(AwardKind.Monologue, "Anna", 0),
            ),
            of(anna, bea, ciro, dora),
        )
    }

    @Test
    fun beatenByWhoAbandoned() {
        val anna = player("Anna", 3, 6, 9, 12, 15, 18, 20, 20, 25, 30, 40, 50, 20)
        val bea = player("Bea", 1, 2, 3, 4, 5, 6, 0, 0, 0, 0, 0, 0, 9) // 30
        val ciro = player("Ciro", 3, 6, 9, 12, 15, quit = true) // 45
        assertEquals(Triple(AwardKind.BeatenByQuitter, "Bea", 15), of(anna, bea, ciro).first())
        assertEquals(listOf(Triple(AwardKind.WonByStaying, "Bea", 15)), of(bea, ciro)) // the only one left
        assertEquals(emptyList(), of(anna, ciro))
        // Who was ahead before leaving takes away the monologue.
        val dora = player("Dora", 5, 8, quit = true)
        assertEquals(listOf(AwardKind.Monologue), of(anna, bea).map { it.first }.filter { it == AwardKind.Monologue })
        assertEquals(emptyList(), of(anna, bea, dora).map { it.first }.filter { it == AwardKind.Monologue })
        // With the same points, or after the last box, there is nothing to say.
        assertEquals(emptyList(), of(bea, player("Ciro", 3, 6, 9, 12, quit = true)))
        assertEquals(emptyList(), of(bea, player("Ciro", 3, 6, 9, 12, 15, 18, 20, 20, 25, 30, 40, 50, 20, quit = true)))
    }

    @Test
    fun nothingWithoutAWholeGameBetweenTwo() {
        val anna = player("Anna", 3, 6, 9, 12, 15, 18, 20, 20, 25, 30, 40, 50, 20)
        assertEquals(emptyList(), of(anna))
        assertEquals(emptyList(), of(anna, player("Bea", 1, 2, 3, 4, 5, 6, 0, 0, 0, 0, 0, 50, 9, removed = true)))
        assertEquals(emptyList(), of(anna, player("Bea", 1, 2, 3)))
    }
}

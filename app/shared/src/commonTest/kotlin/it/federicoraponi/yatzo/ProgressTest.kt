package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.lobby.LobbyPlayer
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.lobby.Phase
import it.federicoraponi.yatzo.lobby.leaders
import it.federicoraponi.yatzo.lobby.progress
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.GameOptions
import it.federicoraponi.yatzo.rules.Move
import kotlin.test.Test
import kotlin.test.assertEquals

class ProgressTest {
    private fun player(name: String, vararg moves: Move, removed: Boolean = false) =
        LobbyPlayer(name, name, 0, mine = false, host = false, online = true, removed = removed, sheet = moves.toList())

    @Test
    fun totalsAndLeadersOfEachRound() {
        val view = LobbyView(
            "ABC234", Phase.Revealed, GameOptions(), host = false, turn = 0, round = 3,
            players = listOf(
                player("Anna", Move(Category.Yahtzee, 50), Move(Category.Fours, 20, 4), Move(Category.Chance, 7)),
                player("Bea", Move(Category.Sixes, 24), Move(Category.LargeStraight, 40), Move(Category.Chance, 30)),
                player("Ciro", Move(Category.Yahtzee, 50), Move(Category.Ones, 1), Move(Category.Twos, 2)),
                player("Dora", Move(Category.Yahtzee, 50), removed = true),
            ),
        )
        val lines = progress(view)
        assertEquals(listOf(listOf(50, 170, 177), listOf(24, 64, 94), listOf(50, 51, 53)), lines.map { it.totals })
        assertEquals(listOf("Anna", "Ciro"), lines.leaders(0).map { it.name })
        assertEquals(listOf("Anna"), lines.leaders(2).map { it.name })
    }
}

package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.account.GameResult
import it.federicoraponi.yatzo.account.PlayedGame
import it.federicoraponi.yatzo.account.Stats
import it.federicoraponi.yatzo.account.stats
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.GameOptions
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StatsTest {
    private fun sheet(vararg moves: Move) = Sheet(GameOptions(), moves.toList())

    @Test
    fun countsEveryGame() {
        val tie = listOf(GameResult("Anna", 0, 50, me = true), GameResult("Bruno", 1, 50, me = false))
        val lost = listOf(GameResult("Anna", 0, 20, me = true), GameResult("Bruno", 1, 30, me = false))
        val games = listOf(
            PlayedGame(3, sheet(Move(Category.Yahtzee, 50)), "AAAAAA", tie),
            PlayedGame(2, sheet(Move(Category.Chance, 20)), "BBBBBB", lost),
            PlayedGame(1, sheet(Move(Category.Yahtzee, 0), Move(Category.Chance, 25))),
        )
        assertEquals(Stats(3, average = 32, best = 50, yahtzees = 33, bonuses = 0, lobbies = 2, wins = 1), stats(games))
        assertEquals(2, games[1].position(lost[0]))
        assertNull(stats(emptyList()))
    }

    @Test
    fun whoAbandonsDoesNotTakeTheWin() {
        val anna = GameResult("Anna", 0, 50, me = true)
        val bruno = GameResult("Bruno", 1, 80, me = false)
        val game = PlayedGame(1, sheet(Move(Category.Yahtzee, 50)), "AAAAAA", listOf(anna), quitters = listOf(bruno))
        assertEquals(true, game.won)
        assertEquals(listOf(null to bruno, 1 to anna), game.standings)
    }
}

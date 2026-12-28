package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.account.GameResult
import it.federicoraponi.yatzo.account.PlayedGame
import it.federicoraponi.yatzo.account.Stats
import it.federicoraponi.yatzo.account.stats
import it.federicoraponi.yatzo.account.winStreak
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
    fun countsWinsInARow() {
        fun game(at: Long, mine: Int, vararg others: Int) = PlayedGame(
            at, sheet(Move(Category.Chance, mine)), "GAME$at",
            listOf(GameResult("Anna", 0, mine, me = true)) + others.map { GameResult("Bruno", 1, it, me = false) },
        )
        val solo = PlayedGame(9, sheet(Move(Category.Chance, 5)))
        val alone = game(8, 5)
        assertEquals(2, winStreak(listOf(game(1, 30, 20), solo, game(3, 20, 20), alone, game(2, 10, 20), game(4, 20, 10))))
        assertEquals(0, winStreak(listOf(game(1, 30, 20), game(2, 10, 20))))
    }
}

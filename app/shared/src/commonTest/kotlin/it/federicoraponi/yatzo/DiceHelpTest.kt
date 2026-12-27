package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.Category.*
import it.federicoraponi.yatzo.rules.GameOptions
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet
import it.federicoraponi.yatzo.rules.worth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class DiceHelpTest {
    private fun points(vararg dice: Int) = Category.entries.associateWith { worth(it, dice.toList()) }.filterValues { it > 0 }

    @Test
    fun pointsOfARoll() {
        assertEquals(mapOf(Threes to 9, Fives to 10, ThreeOfAKind to 19, FullHouse to 25, Chance to 19), points(3, 5, 3, 5, 3))
        assertEquals(mapOf(Twos to 8, Sixes to 6, ThreeOfAKind to 14, FourOfAKind to 14, Chance to 14), points(2, 2, 6, 2, 2))
        assertEquals(mapOf(Twos to 2, Threes to 3, Fours to 8, Fives to 5, SmallStraight to 30, Chance to 18), points(4, 2, 5, 3, 4))
        assertEquals(30, worth(SmallStraight, listOf(1, 2, 3, 4, 6)))
        assertEquals(40, worth(LargeStraight, listOf(5, 1, 4, 2, 3)))
        assertEquals(40, worth(LargeStraight, listOf(6, 5, 4, 3, 2)))
        assertEquals(0, worth(SmallStraight, listOf(1, 2, 3, 5, 6)))
        assertEquals(0, worth(ThreeOfAKind, listOf(1, 1, 2, 2, 3)))
        assertEquals(50, worth(Yahtzee, List(5) { 4 }))
    }

    @Test
    fun anotherYahtzeeFollowsTheJoker() {
        fun moves(sheet: Sheet) = Category.entries.mapNotNull { sheet.moveFor(it, List(5) { 4 }) }
        val first = Sheet(moves = listOf(Move(Yahtzee, 50)))
        assertEquals(listOf(Move(Fours, 20, 4)), moves(first)) // its own number comes first
        val taken = Sheet(moves = listOf(Move(Yahtzee, 50), Move(Fours, 12)))
        assertEquals(
            listOf(ThreeOfAKind to 20, FourOfAKind to 20, FullHouse to 25, SmallStraight to 30, LargeStraight to 40, Chance to 20),
            moves(taken).map { it.category to it.value },
        )
        val free = moves(first.copy(options = GameOptions(joker = false))).associate { it.category to it.value }
        assertEquals(12, free.size)
        assertEquals(0, free[FullHouse])
    }

    @Test
    fun yahtzeeCannotTakeAZeroBeforeTheEnd() {
        val sheet = Sheet(GameOptions(zeroYahtzeeLast = true))
        assertEquals(null, sheet.moveFor(Yahtzee, listOf(1, 2, 3, 4, 5)))
        assertEquals(Move(Yahtzee, 50), sheet.moveFor(Yahtzee, List(5) { 1 }))
    }

    /** Whole games with random dice: there is always a box to score, and the rules accept every proposal. */
    @Test
    fun everyProposalIsAllowed() {
        for (joker in listOf(true, false)) for (last in listOf(true, false)) repeat(300) {
            var sheet = Sheet(GameOptions(joker = joker, zeroYahtzeeLast = last))
            while (!sheet.score.complete) {
                val dice = if ((0..2).random() == 0) (1..6).random().let { face -> List(5) { face } } else List(5) { (1..6).random() }
                val moves = Category.entries.mapNotNull { sheet.moveFor(it, dice) }
                for (move in moves) assertEquals(move, assertNotNull(sheet.play(move), "$move after ${sheet.moves}").moves.last())
                sheet = assertNotNull(sheet.play(moves.random()))
            }
        }
    }
}

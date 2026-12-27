package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.designsystem.DiceSet
import it.federicoraponi.yatzo.game.Settings
import it.federicoraponi.yatzo.ui.DiceTable
import kotlin.test.Test
import kotlin.test.assertEquals

class DiceSetTest {
    private fun prize(vararg faces: Int, roll: Int = 1) = DiceTable(faces.toList(), roll = roll).prize

    @Test
    fun onlyTheRarestRollCounts() {
        assertEquals(DiceSet.Gold, prize(4, 4, 4, 4, 4))
        assertEquals(DiceSet.Night, prize(6, 2, 4, 3, 5))
        assertEquals(DiceSet.Rainbow, prize(3, 1, 4, 2, 6))
        assertEquals(DiceSet.Rainbow, prize(3, 3, 4, 5, 6))
        assertEquals(DiceSet.TwoTone, prize(5, 2, 5, 2, 5))
        assertEquals(null, prize(4, 4, 4, 4, 2))
        assertEquals(null, prize(1, 2, 3, 5, 6))
        assertEquals(null, prize(1, 2, 3, 4, 5, roll = 0)) // the dice before the first roll
    }

    @Test
    fun onlyTheWonDiceAreShown() {
        assertEquals(listOf(DiceSet.Classic), Settings().diceSets)
        val some = Settings(wonDice = DiceSet.Night.bit, premium = true, dice = DiceSet.Rainbow)
        assertEquals(listOf(DiceSet.Classic, DiceSet.Night, DiceSet.Gold), some.diceSets)
        assertEquals(DiceSet.Classic, some.activeDice)
        assertEquals(DiceSet.Night, some.copy(dice = DiceSet.Night).activeDice)
    }
}

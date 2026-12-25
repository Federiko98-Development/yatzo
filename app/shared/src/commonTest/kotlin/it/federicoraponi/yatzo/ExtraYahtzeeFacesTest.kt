package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.GameOptions
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet
import kotlin.test.Test
import kotlin.test.assertEquals

class ExtraYahtzeeFacesTest {
    private val noJoker = GameOptions(joker = false)

    private fun sheet(vararg used: Category, options: GameOptions = GameOptions(), yahtzee: Int = 50) =
        Sheet(options, listOf(Move(Category.Yahtzee, yahtzee)) + used.map { Move(it, 0) })

    @Test
    fun neverBeforeTheFirstYahtzee() {
        for (category in Category.entries) assertEquals(emptyList(), Sheet().extraYahtzeeFaces(category))
    }

    @Test
    fun upperBoxesTakeOnlyTheirNumber() {
        for (options in listOf(GameOptions(), noJoker)) {
            assertEquals(listOf(4), sheet(options = options).extraYahtzeeFaces(Category.Fours))
        }
    }

    @Test
    fun lowerBoxesWithJokerNeedAUsedUpperBox() {
        for (category in listOf(Category.Chance, Category.FullHouse, Category.LargeStraight)) {
            assertEquals(emptyList(), sheet().extraYahtzeeFaces(category))
            assertEquals(listOf(4, 6), sheet(Category.Fours, Category.Sixes).extraYahtzeeFaces(category))
        }
    }

    @Test
    fun withoutJokerStraightsNeverTakeIt() {
        val sheet = sheet(Category.Fours, options = noJoker)
        assertEquals(emptyList(), sheet.extraYahtzeeFaces(Category.LargeStraight))
        assertEquals(emptyList(), sheet.extraYahtzeeFaces(Category.FullHouse))
        assertEquals((1..6).toList(), sheet.extraYahtzeeFaces(Category.Chance))
    }

    @Test
    fun aForcedZeroStillEarnsTheBonus() {
        val used = (Category.entries - Category.Yahtzee - Category.LargeStraight).toTypedArray()
        val faces = { yahtzee: Int -> sheet(*used, options = noJoker, yahtzee = yahtzee).extraYahtzeeFaces(Category.LargeStraight) }
        assertEquals((1..6).toList(), faces(50))
        assertEquals(emptyList(), faces(0))
    }
}

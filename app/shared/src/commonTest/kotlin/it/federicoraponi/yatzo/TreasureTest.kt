package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.designsystem.CRYSTAL_AVATAR_BIT
import it.federicoraponi.yatzo.designsystem.DiceSet
import it.federicoraponi.yatzo.designsystem.Palette
import it.federicoraponi.yatzo.designsystem.Treasure
import it.federicoraponi.yatzo.game.Settings
import it.federicoraponi.yatzo.lobby.Table
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json

class TreasureTest {
    @Test
    fun eachPrizeBringsItsOwn() {
        assertEquals(emptyList(), Settings().wonAvatars)
        val lava = Settings(wonDice = Treasure.Lava.bit, dice = DiceSet.Lava, palette = Palette.Carbon)
        assertEquals(listOf(14), lava.wonAvatars)
        assertEquals(DiceSet.Lava, lava.activeDice)
        assertEquals(Palette.Mint, lava.activePalette)
        assertEquals(Palette.Carbon, lava.copy(wonDice = Treasure.Carbon.bit).activePalette)
    }

    @Test
    fun crystalIsWonTwice() {
        val dice = Settings(wonDice = Treasure.Crystal.bit)
        assertEquals(emptyList(), dice.wonAvatars)
        assertEquals(listOf(DiceSet.Classic, DiceSet.Crystal), dice.diceSets)
        val avatar = Settings(wonDice = CRYSTAL_AVATAR_BIT, golden = true)
        assertEquals(listOf(10, 12), avatar.wonAvatars)
        assertEquals(listOf(DiceSet.Classic), avatar.diceSets)
    }

    @Test
    fun aLookFromTheFutureBecomesAKnownOne() {
        fun set(more: String) = Json.decodeFromString<Table>("""{"number":0,"dice":[],"held":[]$more}""").set
        assertEquals(DiceSet.Classic, set(""))
        assertEquals(DiceSet.Gold, set(""","look":"Gold""""))
        assertEquals(DiceSet.Lava, set(""","look":"Classic","skin":"Lava""""))
        assertEquals(DiceSet.Night, set(""","look":"Night","skin":"Jade""""))
    }
}

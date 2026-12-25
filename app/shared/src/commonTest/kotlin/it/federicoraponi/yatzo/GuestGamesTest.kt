package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.game.GuestGames
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.GameOptions
import it.federicoraponi.yatzo.rules.Move
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GuestGamesTest {
    private class MemoryStore : LocalStore {
        val values = mutableMapOf<String, String>()
        override fun read(key: String) = values[key]
        override fun write(key: String, value: String) { values[key] = value }
    }

    private val store = MemoryStore()
    private val games = GuestGames(store)

    private fun playAll(chance: Int) {
        for (category in Category.entries) {
            assertNotNull(games.play(Move(category, if (category == Category.Chance) chance else 0)))
        }
    }

    @Test
    fun survivesARestart() {
        games.start(GameOptions(joker = false))
        games.play(Move(Category.Fours, 12))
        assertEquals(games.current, GuestGames(store).current)
        games.undo()
        assertEquals(emptyList(), GuestGames(store).current?.moves)
    }

    @Test
    fun finishedGamesBecomeTheRecord() {
        games.start(GameOptions())
        playAll(chance = 20)
        assertEquals(20, games.best)
        assertNull(games.previousBest)
        games.undo()
        assertNull(games.best)
        games.play(Move(Category.Chance, 25))
        games.start(GameOptions())
        assertEquals(25, GuestGames(store).previousBest)
    }

    @Test
    fun abandonedGamesAreNotKept() {
        games.start(GameOptions())
        games.play(Move(Category.Chance, 30))
        games.start(GameOptions())
        assertNull(games.best)
    }

    @Test
    fun unreadableDataStartsClean() {
        store.write("guest-games", "{broken")
        assertNull(GuestGames(store).current)
    }
}

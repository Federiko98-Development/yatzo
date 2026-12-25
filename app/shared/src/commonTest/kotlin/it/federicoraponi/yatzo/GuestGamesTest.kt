package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.game.GuestGames
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.GameOptions
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.game.Place
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
    fun olderScoresCanBeFixed() {
        games.start(GameOptions())
        games.play(Move(Category.Chance, 20))
        games.play(Move(Category.Yahtzee, 50))
        games.play(Move(Category.Sixes, 30, extraYahtzee = 6))
        assertTrue(games.fix(Category.Chance, Move(Category.Chance, 21)))
        assertEquals(21, GuestGames(store).current?.get(Category.Chance)?.value)
        assertFalse(games.fix(Category.Yahtzee, Move(Category.FullHouse, 25))) // the extra Yahtzee needs that box
        assertFalse(games.fix(Category.Chance, Move(Category.Sixes, 24))) // already used
    }

    @Test
    fun finishedGamesJoinTheHistory() {
        games.start(GameOptions())
        playAll(chance = 20)
        assertEquals(1, games.finished.size)
        games.undo()
        games.archive() // not finished any more
        assertEquals(0, games.finished.size)
        games.play(Move(Category.Chance, 25))
        assertEquals(0, games.pending.size) // it can still be undone
        games.archive()
        assertNull(games.current)
        assertEquals(25, GuestGames(store).pending.single().sheet.score.total)
    }

    @Test
    fun uploadedGamesLeaveWithTheAccount() {
        for (chance in listOf(10, 20)) {
            games.start(GameOptions())
            playAll(chance)
            games.archive()
            val now = Clock.System.now().toEpochMilliseconds()
            while (Clock.System.now().toEpochMilliseconds() == now) Unit // the time tells games apart
        }
        games.move(games.pending.take(1), Place.Account)
        assertEquals(1, games.pending.size)
        games.dropUploaded()
        assertEquals(20, games.finished.single().sheet.score.total)
    }

    @Test
    fun abandonedGamesAreNotKept() {
        games.start(GameOptions())
        games.play(Move(Category.Chance, 30))
        games.start(GameOptions())
        assertEquals(0, games.finished.size)
        games.play(Move(Category.Chance, 30))
        games.abandon()
        assertNull(GuestGames(store).current)
        assertEquals(0, games.finished.size)
    }

    @Test
    fun unreadableDataStartsClean() {
        store.write("guest-games", "{broken")
        assertNull(GuestGames(store).current)
    }
}

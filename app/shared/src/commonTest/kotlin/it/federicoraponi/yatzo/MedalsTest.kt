package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.account.Profile
import it.federicoraponi.yatzo.designsystem.Medal
import it.federicoraponi.yatzo.medal.MedalProgress
import it.federicoraponi.yatzo.medal.PlayerCard
import it.federicoraponi.yatzo.net.apiJson
import it.federicoraponi.yatzo.ui.EnglishStrings
import it.federicoraponi.yatzo.ui.ItalianStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MedalsTest {
    @Test
    fun levels() {
        val none = MedalProgress("wins", listOf(1, 10, 50), 0)
        assertEquals(0, none.level)
        assertEquals(1, none.next)
        val some = MedalProgress("wins", listOf(1, 10, 50), 12, listOf(1, 2))
        assertEquals(2, some.level)
        assertEquals(50, some.next)
        assertEquals(12, some.count)
        val all = MedalProgress("wins", listOf(1, 10, 50), 3, listOf(1, 2, 3)) // some games are no longer there
        assertNull(all.next)
        assertEquals(50, all.count)
    }

    @Test
    fun aMedalFromTheFutureIsNotShown() {
        assertNull(MedalProgress("moon", listOf(1), 1, listOf(1)).medal)
        for (medal in Medal.entries) assertEquals(medal, Medal.of(medal.kind))
    }

    @Test
    fun answersOfTheServer() {
        assertNull(apiJson.decodeFromString<Profile>("""{"email":"a@example.com"}""").medals)
        val card = apiJson.decodeFromString<PlayerCard>(
            """{"medal":{"kind":"photo","level":1,"of":1,"goal":1},"medals":[],"games":3,"wins":1,"best":250}""",
        )
        assertEquals(Medal.PhotoFinish, card.medal?.medal)
        assertEquals(0, card.streak)
    }

    @Test
    fun names() {
        assertEquals("Vincente, argento", ItalianStrings.nameAndLevel(Medal.Winner, 2, 3))
        assertEquals("Photo finish", EnglishStrings.nameAndLevel(Medal.PhotoFinish, 1, 1))
    }
}

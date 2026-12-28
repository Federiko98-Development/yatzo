package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.game.Settings
import it.federicoraponi.yatzo.net.apiJson
import it.federicoraponi.yatzo.rules.GameOptions
import kotlin.test.Test
import kotlin.test.assertEquals

class LobbyRulesTest {
    @Test
    fun aLobbyHasItsOwnRules() {
        val alone = GameOptions(joker = false)
        val lobby = GameOptions(maxContests = 1)
        assertEquals(alone, Settings(rules = alone).newLobbyRules) // settings from before
        assertEquals(lobby, Settings(rules = alone, lobbyRules = lobby).newLobbyRules)
    }

    @Test
    fun theLimitOfContestsReachesTheServer() {
        fun sent(limit: Int?) = apiJson.encodeToString(GameOptions(maxContests = limit)).substringAfter("\"diceHelp\":true")
        assertEquals("}", sent(null))
        assertEquals(",\"maxContests\":0}", sent(0))
        assertEquals(null, apiJson.decodeFromString<GameOptions>("{\"joker\":true}").maxContests)
    }
}

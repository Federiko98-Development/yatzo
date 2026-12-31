package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.lobby.LastMove
import it.federicoraponi.yatzo.lobby.LobbyAction
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.lobby.Phase
import it.federicoraponi.yatzo.net.apiJson
import it.federicoraponi.yatzo.lobby.ranking
import it.federicoraponi.yatzo.lobby.standings
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.Move
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LobbyViewTest {
    private fun view(phase: String, sheets: List<String?>) = apiJson.decodeFromString<LobbyView>(
        """{"type":"snapshot","code":"ABC234","phase":"$phase","options":{"yahtzeeBonus":true,"joker":true},"host":true,
        "players":[${sheets.mapIndexed { i, sheet ->
            """{"id":"p$i","name":"N$i","avatar":$i,"mine":${i == 0},"host":${i == 0},"online":true,"removed":false""" +
                (sheet?.let { ""","sheet":$it""" } ?: "") + "}"
        }.joinToString()}],"spectators":[],"current":"p0","turn":3,"round":2,"future":1}""",
    )

    @Test
    fun hiddenSheetsStayUnknown() {
        val view = view("playing", listOf("""[{"category":"ones","value":3}]""", null))
        assertEquals(Phase.Playing, view.phase)
        assertEquals(3, view.sheet(view.players[0]).score.total)
        assertNull(view.players[1].sheet)
    }

    @Test
    fun equalTotalsShareThePosition() {
        val sheets = listOf("ones" to 3, "chance" to 20, "chance" to 20)
            .map { (box, value) -> """[{"category":"$box","value":$value}]""" }
        assertEquals(listOf(1, 1, 3), ranking(view("revealed", sheets)).map { it.position })
    }

    @Test
    fun whoAbandonsHasNoPosition() {
        val sheets = listOf(10, 30, 20, 25).map { """[{"category":"chance","value":$it}]""" }
        val view = view("revealed", sheets).let { view ->
            // N1 has abandoned the game, N3 was removed by the host.
            view.copy(players = view.players.mapIndexed { i, it -> it.copy(removed = i % 2 == 1, quit = i == 1) })
        }
        assertEquals(listOf(null to "N1", 1 to "N2", 2 to "N0"), standings(view).map { it.position to it.player.name })
        assertEquals(listOf("N2", "N0"), ranking(view).map { it.player.name })
    }

    @Test
    fun actionsCarryOnlyTheirFields() {
        val json = apiJson.encodeToString(LobbyAction("move", turn = 0, move = Move(Category.Ones, 0)))
        assertTrue(""""turn":0""" in json && """"value":0""" in json && "player" !in json, json)
    }

    @Test
    fun aYahtzeeIsNewsForTheOthers() {
        fun news(player: Int, move: Move, before: Move? = null): String? {
            val view = view("playing", listOf("[]", null))
            val players = view.players.mapIndexed { index, it -> it.copy(mine = index == 0) }
            val last = LastMove(players[player].id, move, 1, standIn = false, canContest = true, canCorrect = false, before = before)
            return view.copy(players = players, last = last).yahtzeeOfOthers?.id
        }
        val yahtzee = Move(Category.Yahtzee, 50)
        assertEquals("p1", news(1, yahtzee))
        assertEquals("p1", news(1, Move(Category.Fours, 20, 4)))
        assertNull(news(0, yahtzee)) // celebrated where it was scored
        assertNull(news(1, Move(Category.Yahtzee, 0)))
        assertNull(news(1, Move(Category.Chance, 20)))
        assertNull(news(1, yahtzee, before = Move(Category.Yahtzee, 0)))
    }

    @Test
    fun codeInLinks() {
        assertEquals("ABC234", inviteCode("https://yatzo.example/j/abc234"))
        assertNull(inviteCode("https://yatzo.example/"))
        assertNull(inviteCode("https://yatzo.example/g/ABCDEFGH2345"))
        assertEquals("ABCDEFGH2345", groupInvite("https://yatzo.example/g/ABCDEFGH2345"))
        assertNull(groupInvite("https://yatzo.example/j/abc234"))
    }
}

package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.lobby.LobbyAction
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.lobby.Phase
import it.federicoraponi.yatzo.lobby.lobbyJson
import it.federicoraponi.yatzo.lobby.ranking
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.Move
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LobbyViewTest {
    private fun view(phase: String, sheets: List<String?>, last: String = "null") = lobbyJson.decodeFromString<LobbyView>(
        """{"type":"snapshot","code":"ABC234","phase":"$phase","options":{"yahtzeeBonus":true,"joker":true},"host":true,
        "players":[${sheets.mapIndexed { i, sheet ->
            """{"id":"p$i","name":"N$i","avatar":$i,"mine":${i == 0},"host":${i == 0},"online":true,"removed":false""" +
                (sheet?.let { ""","sheet":$it""" } ?: "") + "}"
        }.joinToString()}],"spectators":[],"current":"p0","turn":3,"round":2,"last":$last,"future":1}""",
    )

    @Test
    fun hiddenSheetsStayUnknown() {
        val view = view("playing", listOf("""[{"category":"ones","value":3}]""", null))
        assertEquals(Phase.Playing, view.phase)
        assertEquals(3, view.sheet(view.players[0]).score.total)
        assertNull(view.players[1].sheet)
    }

    @Test
    fun correctionReplacesTheLastMove() {
        val last = """{"player":"p0","move":{"category":"twos","value":4},"version":2,"standIn":false,"canContest":false,"canCorrect":true}"""
        val view = view("playing", listOf("""[{"category":"ones","value":3},{"category":"twos","value":4}]""", null), last)
        assertEquals(listOf(Move(Category.Ones, 3)), view.sheetBeforeLast()?.moves)
    }

    @Test
    fun equalTotalsShareThePosition() {
        val sheets = listOf("ones" to 3, "chance" to 20, "chance" to 20)
            .map { (box, value) -> """[{"category":"$box","value":$value}]""" }
        assertEquals(listOf(1, 1, 3), ranking(view("revealed", sheets)).map { it.position })
    }

    @Test
    fun actionsCarryOnlyTheirFields() {
        val json = lobbyJson.encodeToString(LobbyAction("move", turn = 0, move = Move(Category.Ones, 0)))
        assertTrue(""""turn":0""" in json && """"value":0""" in json && "player" !in json, json)
    }

    @Test
    fun codeInLinks() {
        assertEquals("ABC234", inviteCode("https://yatzo.example/j/abc234"))
        assertNull(inviteCode("https://yatzo.example/"))
    }
}

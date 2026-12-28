package it.federicoraponi.yatzo.account

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.http.HttpMethod
import it.federicoraponi.yatzo.LocalStore
import it.federicoraponi.yatzo.game.GuestGames
import it.federicoraponi.yatzo.game.load
import it.federicoraponi.yatzo.game.save
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.net.ApiException
import it.federicoraponi.yatzo.net.Server
import it.federicoraponi.yatzo.net.apiJson
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.Sheet
import kotlinx.serialization.Serializable

/** A finished game. Solo games have no [code] and no [results]. */
@Serializable
data class PlayedGame(
    val finishedAt: Long,
    /** Of the person who looks at the history. */
    val sheet: Sheet,
    val code: String? = null,
    val results: List<GameResult> = emptyList(),
) {
    val total get() = sheet.score.total

    /** Equal totals share the same position. */
    fun position(result: GameResult) = 1 + results.count { it.total > result.total }

    val won get() = results.any { it.me && position(it) == 1 }
}

@Serializable
data class GameResult(val name: String, val avatar: Int, val total: Int, val me: Boolean, val crown: Boolean = false)

data class Stats(
    val games: Int,
    val average: Int,
    val best: Int,
    val yahtzees: Int,
    val bonuses: Int,
    val lobbies: Int,
    val wins: Int,
)

/** Percentages count the games with at least one Yahtzee, or with the upper bonus. */
fun stats(games: List<PlayedGame>): Stats? {
    if (games.isEmpty()) return null
    fun percent(matches: (PlayedGame) -> Boolean) = (games.count(matches) * 100f / games.size + 0.5f).toInt()
    val lobbies = games.filter { it.code != null }
    return Stats(
        games = games.size,
        average = (games.sumOf { it.total }.toFloat() / games.size + 0.5f).toInt(),
        best = games.maxOf { it.total },
        yahtzees = percent { (it.sheet[Category.Yahtzee]?.value ?: 0) > 0 },
        bonuses = percent { it.sheet.score.upperBonus > 0 },
        lobbies = lobbies.size,
        wins = lobbies.count { it.won },
    )
}

/** Latest lobby games won in a row, counted like the server does: one that nobody else finished is skipped. */
fun winStreak(games: List<PlayedGame>) =
    games.filter { it.results.size > 1 }.sortedByDescending { it.finishedAt }.takeWhile { it.won }.size

/** Games known by the server, kept for when there is no network, plus those only on this device. */
class History(private val server: Server, private val store: LocalStore, private val games: GuestGames) {
    private var remote by mutableStateOf(store.load<List<PlayedGame>>(KEY).orEmpty())

    val all: List<PlayedGame> by derivedStateOf {
        val local = games.finished.map { PlayedGame(it.finishedAt, it.sheet) }
        (remote + local).distinctBy { it.code ?: it.finishedAt }.sortedByDescending { it.finishedAt }
    }

    val best: Int? get() = all.maxOfOrNull { it.total }

    /** Best total apart from the solo game on screen. */
    val previousBest: Int? get() = all.filterNot { it.code == null && it.finishedAt == games.currentFinishedAt }.maxOfOrNull { it.total }

    /** Lobby games that the server knows. */
    val lobbyGames get() = remote.count { it.code != null }

    suspend fun refresh() {
        try {
            update(apiJson.decodeFromString(server.call(HttpMethod.Get, "/games")))
        } catch (_: ApiException) {
            // the saved list is good enough
        }
    }

    /** Everyone's sheets of a lobby game. */
    suspend fun detail(code: String): LobbyView = apiJson.decodeFromString(server.call(HttpMethod.Get, "/games/$code"))

    fun clear() = update(emptyList())

    private fun update(list: List<PlayedGame>) {
        remote = list
        store.save(KEY, list)
    }

    private companion object {
        const val KEY = "history"
    }
}

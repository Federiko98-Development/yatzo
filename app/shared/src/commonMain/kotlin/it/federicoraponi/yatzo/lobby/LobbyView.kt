package it.federicoraponi.yatzo.lobby

import it.federicoraponi.yatzo.designsystem.DiceSet
import it.federicoraponi.yatzo.medal.NewMedal
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.GameOptions
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Phase {
    @SerialName("waiting") Waiting,
    @SerialName("playing") Playing,
    @SerialName("finished") Finished,
    @SerialName("revealed") Revealed,
}

/** What the server lets this device see of a lobby. */
@Serializable
data class LobbyView(
    val code: String,
    val phase: Phase,
    val options: GameOptions,
    val host: Boolean,
    val players: List<LobbyPlayer>,
    val spectators: List<String> = emptyList(),
    val current: String? = null,
    val turn: Int,
    val round: Int,
    val last: LastMove? = null,
    val contest: Contest? = null,
    /** Boxes already used by the absent player that this host may score for. */
    val standInUsed: List<Category>? = null,
    val contests: List<ContestRecord> = emptyList(),
    /** Code of the rematch, when someone has asked for it. */
    val next: String? = null,
    /** The server rolls the dice: nothing to contest or correct. */
    val digital: Boolean = false,
    /** Everyone here has found the dice, so a digital game can be proposed. */
    val digitalReady: Boolean = false,
    val proposal: Proposal? = null,
    /** The dice of the current turn of a digital game. */
    val table: Table? = null,
    /** Won by anyone with this game, once it is over. */
    val medals: List<NewMedal> = emptyList(),
) {
    val currentPlayer get() = players.find { it.id == current }

    /** Speaks for the host's phone, which may have more players. Null when the host only watches. */
    val hostPlayer get() = players.find { it.host && !it.removed }
    val mine get() = players.filter { it.mine && !it.removed }

    /** Who has just rolled a Yahtzee on another device. The correction of an older move is not news. */
    val yahtzeeOfOthers: LobbyPlayer? get() {
        val (id, move) = last?.takeIf { it.before == null } ?: return null
        val yahtzee = move.extraYahtzee != 0 || move.category == Category.Yahtzee && move.value > 0
        return if (yahtzee) player(id)?.takeUnless { it.mine } else null
    }

    fun player(id: String) = players.find { it.id == id }

    fun sheet(player: LobbyPlayer) = Sheet(options, player.sheet.orEmpty())
}

/** Knows which boxes are used, not their values: enough to tell which scores are allowed. */
fun blindSheet(options: GameOptions, used: List<Category>) = Sheet(options, used.map { Move(it, 0) })

@Serializable
data class LobbyPlayer(
    val id: String,
    val name: String,
    val avatar: Int,
    val mine: Boolean,
    val host: Boolean,
    val online: Boolean,
    val removed: Boolean,
    /** Removed for having abandoned the game while the others were playing. */
    val quit: Boolean = false,
    /** The person is an admin. */
    val crown: Boolean = false,
    /** Games won in a row. Guests have none. */
    val streak: Int = 0,
    /** The person has an account, and a card to open. */
    val card: Boolean = false,
    /** Null until the reveal, unless the player is on this device. */
    val sheet: List<Move>? = null,
)

@Serializable
data class LastMove(
    val player: String,
    val move: Move,
    val version: Int,
    val standIn: Boolean,
    val canContest: Boolean,
    /** How many more moves this device may contest, when there is a limit. */
    val contestsLeft: Int? = null,
    val canCorrect: Boolean,
    /** The other boxes of an absent player, when the host may correct. */
    val used: List<Category>? = null,
    /** Set when an older move has been corrected. */
    val before: Move? = null,
)

/** Someone would like a digital game. It starts when everyone has accepted. */
@Serializable
data class Proposal(val by: String, val mine: Boolean, val accepted: Boolean, val missing: List<String>)

/** [number] is 0 before the first roll. [held] are positions in [dice]. */
@Serializable
data class Table(
    val number: Int,
    val dice: List<Int>,
    val held: List<Int>,
    private val look: DiceSet = DiceSet.Classic,
    /** The name of the real look: when this version does not know it, [look] is one that it does. */
    private val skin: String = "",
) {
    val set get() = DiceSet.entries.find { it.name == skin } ?: look
}

@Serializable
data class Contest(val by: String, val canAnswer: Boolean)

@Serializable
data class ContestRecord(val by: String, val player: String, val before: Move, val after: Move? = null)

@Serializable
data class LobbyPreview(
    val code: String,
    val phase: Phase,
    val players: List<String>,
    val full: Boolean,
    val member: Boolean,
)

@Serializable
data class LobbyQr(val link: String, val rows: List<String>)

/** Sent to the server. Each type uses only some of the fields. */
@Serializable
data class LobbyAction(
    val type: String,
    val token: String? = null,
    val player: String? = null,
    val players: List<String>? = null,
    val name: String? = null,
    val avatar: Int? = null,
    val options: GameOptions? = null,
    val turn: Int? = null,
    val version: Int? = null,
    val box: Category? = null,
    val move: Move? = null,
    val held: List<Int>? = null,
    val dice: DiceSet? = null,
)

/** Final positions: equal totals share the same one. */
fun ranking(view: LobbyView): List<Ranked> {
    val totals = view.players.filterNot { it.removed }.map { it to view.sheet(it).score.total }
    return totals.sortedByDescending { it.second }
        .map { (player, total) -> Ranked(1 + totals.count { it.second > total }, player, total) }
}

/** The ranking with who abandoned the game too, by points but without a position. */
fun standings(view: LobbyView): List<Ranked> {
    val quitters = view.players.filter { it.quit }.map { Ranked(null, it, view.sheet(it).score.total) }
    return (ranking(view) + quitters).sortedByDescending { it.total }
}

data class Ranked(val position: Int?, val player: LobbyPlayer, val total: Int)

/** Total of a player after each round. */
data class Progress(val player: LobbyPlayer, val totals: List<Int>)

fun progress(view: LobbyView): List<Progress> = view.players.filterNot { it.removed }.map { progress(view, it) }

fun progress(view: LobbyView, player: LobbyPlayer): Progress {
    val sheet = view.sheet(player)
    return Progress(player, sheet.moves.indices.map { sheet.copy(moves = sheet.moves.take(it + 1)).score.total })
}

/** Who has most points after [round], from 0. More than one when they are equal. */
fun List<Progress>.leaders(round: Int): List<LobbyPlayer> {
    val most = maxOfOrNull { it.totals.getOrElse(round) { 0 } }
    return filter { it.totals.getOrNull(round) == most }.map { it.player }
}

package it.federicoraponi.yatzo.group

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.http.HttpMethod
import it.federicoraponi.yatzo.medal.PlayerCard
import it.federicoraponi.yatzo.net.ApiException
import it.federicoraponi.yatzo.net.Server
import it.federicoraponi.yatzo.net.apiJson
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

@Serializable
data class Person(
    val id: String,
    val name: String,
    val avatar: Int,
    val crown: Boolean = false,
    val me: Boolean = false,
)

/** A lobby opened for the group, not started yet. */
@Serializable
data class GroupLobby(val code: String, val players: List<String>)

@Serializable
data class GroupSummary(val id: String, val name: String, val members: List<Person>, val lobby: GroupLobby? = null)

@Serializable
data class GroupDetail(
    val id: String,
    val name: String,
    val members: List<Person>,
    val lobby: GroupLobby? = null,
    /** Who may rename the group and remove the others. */
    val owner: String,
    val link: String,
    val qr: List<String>,
    val stats: GroupStats,
    /** The same for one kind of game. Only when there are both. */
    val table: GroupStats? = null,
    val digital: GroupStats? = null,
) {
    val mine get() = members.any { it.me && it.id == owner }
}

/** The members against each other: who else was playing does not count. */
@Serializable
data class GroupStats(
    val games: Int,
    /** The best first, without who has never played. */
    val members: List<MemberStats>,
    val pairs: List<Pair>,
    val records: List<Record>,
) {
    /** Equal wins and average share the same position. */
    fun position(member: MemberStats) =
        1 + members.count { it.wins > member.wins || it.wins == member.wins && it.average > member.average }

    /** The games of a member against each of the others, seen from their side. */
    fun duels(id: String): List<Duel> = pairs.mapNotNull {
        when (id) {
            it.a -> Duel(it.b, it.games, it.winsA, it.winsB)
            it.b -> Duel(it.a, it.games, it.winsB, it.winsA)
            else -> null
        }
    }.sortedByDescending { it.games }
}

@Serializable
data class MemberStats(val id: String, val games: Int, val wins: Int, val average: Int, val best: Int, val yahtzees: Int)

@Serializable
data class Pair(val a: String, val b: String, val games: Int, val winsA: Int, val winsB: Int)

data class Duel(val other: String, val games: Int, val won: Int, val lost: Int)

/** [kind] is best, worst, gap, streak or yahtzees. [at] is there when it is of one game. */
@Serializable
data class Record(val kind: String, val member: String, val value: Int, val at: Long? = null)

@Serializable
data class GroupPreview(val name: String, val members: List<Face>)

@Serializable
data class Face(val name: String, val avatar: Int)

/** The groups of the account. Guests have none. */
class Groups(private val server: Server) {
    /** Null until they arrive. */
    var list by mutableStateOf<List<GroupSummary>?>(null)
        private set

    /** Someone is opening a game. */
    val gathering get() = list.orEmpty().any { it.lobby != null }

    private val reading = Mutex()
    private var owner = 0

    suspend fun refresh() = reading.withLock {
        val asked = owner
        val fresh = apiJson.decodeFromString<List<GroupSummary>>(call(HttpMethod.Get, ""))
        if (asked == owner) list = fresh
    }

    fun clear() {
        owner++
        list = null
    }

    suspend fun open(id: String): GroupDetail = detail(call(HttpMethod.Get, "/$id"))

    suspend fun create(name: String): GroupDetail = detail(call(HttpMethod.Post, "", apiJson.encodeToString(Change(name = name))))

    suspend fun rename(id: String, name: String): GroupDetail =
        detail(call(HttpMethod.Patch, "/$id", apiJson.encodeToString(Change(name = name))))

    suspend fun preview(invite: String): GroupPreview = apiJson.decodeFromString(call(HttpMethod.Get, "/invite/$invite"))

    suspend fun join(invite: String): GroupDetail = detail(call(HttpMethod.Post, "/join", apiJson.encodeToString(Change(invite = invite))))

    /** The card of a member, about all their games. */
    suspend fun card(id: String, member: String): PlayerCard = apiJson.decodeFromString(call(HttpMethod.Get, "/$id/members/$member"))

    suspend fun remove(id: String, member: String) {
        call(HttpMethod.Delete, "/$id/members/$member")
    }

    private fun detail(answer: String): GroupDetail = apiJson.decodeFromString(answer)

    private suspend fun call(verb: HttpMethod, path: String, body: String? = null): String = try {
        server.call(verb, "/groups$path", body)
    } catch (e: ApiException) {
        throw if (e.code == "not_found") ApiException("group_not_found") else e
    }

    @Serializable
    private data class Change(val name: String? = null, val invite: String? = null)
}

package it.federicoraponi.yatzo.lobby

import io.ktor.http.HttpMethod
import it.federicoraponi.yatzo.medal.PlayerCard
import it.federicoraponi.yatzo.net.Server
import it.federicoraponi.yatzo.net.apiJson
import it.federicoraponi.yatzo.rules.GameOptions
import kotlinx.serialization.Serializable

class LobbyApi(internal val server: Server) {
    suspend fun create(name: String, avatar: Int, options: GameOptions, group: String? = null): String =
        code(server.call(HttpMethod.Post, "/lobbies", apiJson.encodeToString(Entry(name, avatar, options = options, group = group))))

    suspend fun preview(code: String): LobbyPreview =
        apiJson.decodeFromString(server.call(HttpMethod.Get, "/lobbies/$code"))

    suspend fun join(code: String, name: String, avatar: Int, spectator: Boolean) {
        server.call(HttpMethod.Post, "/lobbies/$code/join", apiJson.encodeToString(Entry(name, avatar, spectator)))
    }

    suspend fun qr(code: String): LobbyQr = apiJson.decodeFromString(server.call(HttpMethod.Get, "/lobbies/$code/qr"))

    /** The card of a player with an account. */
    suspend fun card(code: String, player: String): PlayerCard =
        apiJson.decodeFromString(server.call(HttpMethod.Get, "/lobbies/$code/players/$player"))

    /** Enters the rematch of a finished game, creating it when nobody did. Returns its code. */
    suspend fun rematch(code: String): String = code(server.call(HttpMethod.Post, "/lobbies/$code/rematch"))

    private fun code(answer: String) = apiJson.decodeFromString<Code>(answer).code

    @Serializable
    private data class Entry(
        val name: String,
        val avatar: Int,
        val spectator: Boolean = false,
        val options: GameOptions? = null,
        val group: String? = null,
    )

    @Serializable
    private data class Code(val code: String)
}

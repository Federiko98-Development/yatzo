package it.federicoraponi.yatzo.lobby

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import it.federicoraponi.yatzo.LocalStore
import it.federicoraponi.yatzo.rules.GameOptions
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** A refusal of the server, or "network" when it did not answer. */
class LobbyException(val code: String) : Exception(code)

internal val lobbyJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

class LobbyApi(internal val baseUrl: String, store: LocalStore) {
    internal val http = HttpClient { install(WebSockets) }

    /** Secret that identifies this device: whoever has it plays in its place. */
    internal val token = store.read(TOKEN_KEY) ?: newToken().also { store.write(TOKEN_KEY, it) }

    suspend fun create(name: String, avatar: Int, options: GameOptions): String {
        val body = lobbyJson.encodeToString(Entry(name, avatar, options = options))
        return lobbyJson.decodeFromString<Code>(call(HttpMethod.Post, "", body)).code
    }

    suspend fun preview(code: String): LobbyPreview = lobbyJson.decodeFromString(call(HttpMethod.Get, "/$code"))

    suspend fun join(code: String, name: String, avatar: Int, spectator: Boolean) {
        call(HttpMethod.Post, "/$code/join", lobbyJson.encodeToString(Entry(name, avatar, spectator)))
    }

    suspend fun qr(code: String): LobbyQr = lobbyJson.decodeFromString(call(HttpMethod.Get, "/$code/qr"))

    private suspend fun call(verb: HttpMethod, path: String, body: String? = null): String {
        val (status, text) = try {
            val request: HttpRequestBuilder.() -> Unit = {
                method = verb
                header(HttpHeaders.Authorization, "Bearer $token")
                if (body != null) {
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
            }
            val response = http.request("$baseUrl/api/lobbies$path", request)
            response.status to response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) { // the web engines throw different types
            throw LobbyException("network")
        }
        if (status.isSuccess()) return text
        throw LobbyException(runCatching { lobbyJson.decodeFromString<Refusal>(text).error }.getOrDefault("server_error"))
    }

    @Serializable
    private data class Entry(
        val name: String,
        val avatar: Int,
        val spectator: Boolean = false,
        val options: GameOptions? = null,
    )

    @Serializable
    private data class Code(val code: String)

    @Serializable
    private data class Refusal(val error: String)

    private companion object {
        const val TOKEN_KEY = "device-token"

        @OptIn(ExperimentalUuidApi::class)
        fun newToken() = Uuid.random().toHexString() + Uuid.random().toHexString()
    }
}

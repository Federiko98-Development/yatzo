package it.federicoraponi.yatzo

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import io.ktor.websocket.WebSocketSession
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** Client of the temporary phase 0 endpoints. */
class SpikeApi(private val baseUrl: String, private val passkeys: PasskeyClient) {
    private val http = HttpClient { install(WebSockets) }

    suspend fun openEcho(): WebSocketSession = http.webSocketSession(webSocketUrl(baseUrl, "/ws/echo"))

    suspend fun registerPasskey() = ceremony("register", passkeys::create)

    suspend fun loginWithPasskey() = ceremony("login", passkeys::get)

    private suspend fun ceremony(name: String, prompt: suspend (String) -> String) {
        val begin = Json.decodeFromString<Ceremony>(post("$name/begin", "{}"))
        val answer = prompt(begin.options.toString())
        post("$name/finish?session=${begin.session.encodeURLParameter()}", answer)
    }

    private suspend fun post(path: String, body: String): String {
        val response: HttpResponse = http.post("$baseUrl/api/spike/passkey/$path") {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw PasskeyException("${response.status.value}: $text")
        return text
    }

    @Serializable
    private data class Ceremony(val session: String, val options: JsonObject)
}

internal fun webSocketUrl(baseUrl: String, path: String): String =
    baseUrl.replaceFirst("http", "ws") + path

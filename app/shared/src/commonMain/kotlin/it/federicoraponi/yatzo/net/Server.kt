package it.federicoraponi.yatzo.net

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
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
import io.ktor.websocket.WebSocketSession
import it.federicoraponi.yatzo.LocalStore
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** A refusal of the server, or "network" when it did not answer. */
class ApiException(val code: String) : Exception(code)

internal val apiJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

/**
 * Requests to our server. The browser keeps the session cookie by itself, out
 * of reach of the page; on Android it is saved in [secrets].
 */
class Server(internal val baseUrl: String, store: LocalStore, private val secrets: LocalStore, private val freshness: Freshness) {
    private val http = HttpClient { install(WebSockets) }

    /** Secret that identifies this device: whoever has it plays in its place. */
    internal val token = store.read(TOKEN_KEY) ?: newToken().also { store.write(TOKEN_KEY, it) }

    /** Returns the body of the answer. [path] starts after "/api". */
    suspend fun call(verb: HttpMethod, path: String, body: String? = null): String {
        val (status, text) = try {
            val response = http.request("$baseUrl/api$path") {
                method = verb
                header(HttpHeaders.Authorization, "Bearer $token")
                sendSession()
                if (body != null) {
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
            }
            response.headers.getAll(HttpHeaders.SetCookie)?.forEach(::keepSession)
            response.status to response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) { // the web engines throw different types
            throw ApiException("network")
        }
        if (status.isSuccess()) {
            freshness.changed(touched(verb, path))
            return text
        }
        throw ApiException(runCatching { apiJson.decodeFromString<Refusal>(text).error }.getOrDefault("server_error"))
    }

    internal suspend fun openSocket(path: String): WebSocketSession =
        http.webSocketSession(webSocketUrl(baseUrl, path)) { sendSession() }

    fun forgetSession() = secrets.write(COOKIE, "")

    private fun HttpRequestBuilder.sendSession() {
        val session = secrets.read(COOKIE)
        if (!session.isNullOrEmpty()) header(HttpHeaders.Cookie, "$COOKIE=$session")
    }

    // Browsers hide this header: there it never runs.
    private fun keepSession(cookie: String) {
        if (cookie.startsWith("$COOKIE=")) secrets.write(COOKIE, cookie.substringAfter('=').substringBefore(';'))
    }

    @Serializable
    private data class Refusal(val error: String)

    private companion object {
        const val TOKEN_KEY = "device-token"
        const val COOKIE = "yatzo_session"

        @OptIn(ExperimentalUuidApi::class)
        fun newToken() = Uuid.random().toHexString() + Uuid.random().toHexString()
    }
}

internal fun webSocketUrl(baseUrl: String, path: String): String = baseUrl.replaceFirst("http", "ws") + path

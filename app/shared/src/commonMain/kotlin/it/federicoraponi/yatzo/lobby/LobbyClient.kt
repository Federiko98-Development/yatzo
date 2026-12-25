package it.federicoraponi.yatzo.lobby

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readText
import it.federicoraponi.yatzo.net.apiJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Duration.Companion.seconds

/**
 * Live state of one lobby. Phones lock between turns, so losing the connection
 * is normal: [run] keeps reconnecting, and every time the server sends the
 * whole state again.
 */
class LobbyClient(private val api: LobbyApi, val code: String) {
    var view: LobbyView? by mutableStateOf(null)
        private set
    var connected by mutableStateOf(false)
        private set

    /** Why the lobby cannot be opened: the client has stopped. */
    var refusal: String? by mutableStateOf(null)
        private set

    private val errorChannel = Channel<String>(8, BufferOverflow.DROP_OLDEST)

    /** Refused actions, to tell the user. */
    val errors = errorChannel.receiveAsFlow()

    private val reactionChannel = Channel<Reaction>(8, BufferOverflow.DROP_OLDEST)

    /** Phrases sent by the people in the lobby, including this device. */
    val reactions = reactionChannel.receiveAsFlow()

    private val wake = Channel<Unit>(Channel.CONFLATED)
    private var session: WebSocketSession? = null

    /** Call when the app comes back to the foreground: checks the connection at once. */
    fun wake() {
        wake.trySend(Unit)
    }

    /** Returns false when offline: nothing is sent later, because the game may have moved on. */
    fun send(action: LobbyAction): Boolean {
        val open = session.takeIf { connected } ?: return false
        return open.outgoing.trySend(Frame.Text(apiJson.encodeToString(action))).isSuccess
    }

    suspend fun run() {
        var attempt = 0
        while (refusal == null) {
            try {
                connect()
            } catch (e: CancellationException) {
                currentCoroutineContext().ensureActive() // a timeout or a closed socket is not our end
            } catch (_: Throwable) {
                // no network: try again
            }
            if (connected) attempt = 0
            connected = false
            session = null
            if (refusal == null) withTimeoutOrNull(retryDelays[attempt].seconds) { wake.receive() }
            attempt = (attempt + 1).coerceAtMost(retryDelays.lastIndex)
        }
    }

    private suspend fun connect() {
        val socket = withTimeout(10.seconds) { api.server.openSocket("/ws/lobbies/$code") }
        try {
            socket.send(Frame.Text(apiJson.encodeToString(LobbyAction("hello", token = api.server.token))))
            coroutineScope {
                val pong = Channel<Unit>(Channel.CONFLATED)
                launch { watch(socket, pong) }
                for (frame in socket.incoming) if (frame is Frame.Text) receive(frame.readText(), socket, pong)
                coroutineContext.cancelChildren()
            }
        } finally {
            socket.cancel()
        }
    }

    private fun receive(text: String, socket: WebSocketSession, pong: Channel<Unit>) {
        val message = apiJson.parseToJsonElement(text).jsonObject
        when (message["type"]?.jsonPrimitive?.content) {
            "snapshot" -> {
                view = apiJson.decodeFromString<LobbyView>(text)
                session = socket
                connected = true
            }
            "reaction" -> reactionChannel.trySend(apiJson.decodeFromString<Reaction>(text))
            "pong" -> pong.trySend(Unit)
            "error" -> {
                val code = message["code"]?.jsonPrimitive?.content ?: "server_error"
                when {
                    connected -> errorChannel.trySend(code)
                    code != "server_error" -> refusal = code
                }
            }
        }
    }

    /** A dead connection can look alive for minutes: ask for an answer. */
    private suspend fun watch(socket: WebSocketSession, pong: Channel<Unit>) {
        while (true) {
            withTimeoutOrNull(20.seconds) { wake.receive() }
            if (!connected) continue
            socket.send(Frame.Text("""{"type":"ping"}"""))
            if (withTimeoutOrNull(5.seconds) { pong.receive() } == null) {
                socket.cancel()
                return
            }
        }
    }

    private companion object {
        val retryDelays = listOf(0.3, 1.0, 2.0, 4.0)
    }
}

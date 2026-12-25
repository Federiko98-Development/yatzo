package it.federicoraponi.yatzo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.YatzoTextField
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Temporary phase 0 screen: checks text input, WebSocket and passkeys on a device. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SpikeScreen(baseUrl: String, passkeys: PasskeyClient) {
    val api = remember(baseUrl) { SpikeApi(baseUrl, passkeys) }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LoadingIndicator()
            Text("Yatzo", style = MaterialTheme.typography.displayMediumEmphasized)
            Text("Prove tecniche, fase 0", style = MaterialTheme.typography.titleMedium)
            TextCheck()
            WebSocketCheck(api)
            PasskeyCheck(api)
        }
    }
}

@Composable
private fun TextCheck() = CheckCard("1. Tastiera") {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    YatzoTextField(name, { name = it }, "Nome", Modifier.fillMaxWidth())
    YatzoTextField(
        email, { email = it }, "Email", Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
    )
    YatzoTextField(
        code, { code = it }, "Codice", Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
    Text("Letto: $name | $email | $code")
}

@Composable
private fun WebSocketCheck(api: SpikeApi) = CheckCard("2. Tempo reale") {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("Collegamento…") }
    var last by remember { mutableStateOf("–") }
    var sent by remember { mutableIntStateOf(0) }
    var session by remember { mutableStateOf<WebSocketSession?>(null) }

    LaunchedEffect(api) {
        var connections = 0
        while (true) {
            try {
                val opened = api.openEcho()
                session = opened
                connections++
                status = "Collegato (connessione n. $connections)"
                for (frame in opened.incoming) if (frame is Frame.Text) last = frame.readText()
                status = "Connessione chiusa, riprovo…"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                status = "Errore: ${e.message}, riprovo…"
            }
            session = null
            delay(2_000)
        }
    }
    Text(status)
    Text("Ultima risposta: $last")
    FilledTonalButton(
        enabled = session != null,
        onClick = {
            sent++
            scope.launch {
                try {
                    session?.send(Frame.Text("messaggio $sent"))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    status = "Invio non riuscito"
                }
            }
        },
    ) { Text("Invia messaggio") }
}

@Composable
private fun PasskeyCheck(api: SpikeApi) = CheckCard("3. Passkey") {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("Non ancora provata") }
    var busy by remember { mutableStateOf(false) }

    fun run(success: String, action: suspend () -> Unit) {
        busy = true
        status = "In corso…"
        scope.launch {
            status = try {
                action()
                success
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                "Errore: ${e.message}"
            } finally {
                busy = false
            }
        }
    }
    Text(status)
    Button(enabled = !busy, onClick = { run("Passkey creata") { api.registerPasskey() } }) { Text("Crea passkey di prova") }
    FilledTonalButton(enabled = !busy, onClick = { run("Accesso riuscito") { api.loginWithPasskey() } }) {
        Text("Accedi con passkey")
    }
}

@Composable
private fun CheckCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.widthIn(max = 480.dp).fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

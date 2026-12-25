package it.federicoraponi.yatzo.ui.lobby

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import it.federicoraponi.yatzo.Platform
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.lobby.LobbyAction
import it.federicoraponi.yatzo.lobby.LobbyApi
import it.federicoraponi.yatzo.lobby.LobbyClient
import it.federicoraponi.yatzo.lobby.Phase
import it.federicoraponi.yatzo.ui.BackButton
import it.federicoraponi.yatzo.ui.Confirm
import it.federicoraponi.yatzo.ui.LocalStrings
import it.federicoraponi.yatzo.ui.Request
import kotlinx.coroutines.launch

/** Connects to a lobby and shows the screen of its phase. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LobbyScreen(
    platform: Platform,
    api: LobbyApi,
    settings: SettingsStore,
    code: String,
    onBack: () -> Unit,
    onLeft: () -> Unit,
    onEnter: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val client = remember(code) { LobbyClient(api, code) }
    val messages = remember { SnackbarHostState() }
    val texts by rememberUpdatedState(strings)
    LaunchedEffect(client) { client.run() }
    LaunchedEffect(client) { client.errors.collect { messages.showSnackbar(texts.error(it)) } }
    LifecycleResumeEffect(client) {
        client.wake()
        onPauseOrDispose {}
    }

    val scope = rememberCoroutineScope()
    val request = remember { Request() }
    LaunchedEffect(request.error) { request.error?.let { messages.showSnackbar(texts.error(it)) } }
    val qr = rememberQr(api, code)

    fun leave() {
        client.send(LobbyAction("leave"))
        onLeft()
    }

    Box(Modifier.fillMaxSize().keepScreenOn()) {
        val view = client.view
        val refusal = client.refusal
        val board = view != null && view.mine.isEmpty() && isLargeScreen()
        when {
            refusal != null -> AlertDialog(
                onDismissRequest = onLeft,
                confirmButton = { TextButton(onLeft) { Text(strings.done) } },
                text = { Text(strings.error(refusal)) },
            )
            view == null -> {
                Box(Modifier.safeDrawingPadding().padding(16.dp)) { BackButton(onBack) }
                LoadingIndicator(Modifier.align(Alignment.Center))
            }
            view.phase == Phase.Revealed -> {
                fun rematch() {
                    scope.launch { request.run { onEnter(api.rematch(code)) } }
                }
                if (board) ScaledForDistance { RevealScreen(view, !request.running, ::rematch, ::leave) }
                else RevealScreen(view, !request.running, ::rematch, ::leave)
            }
            board -> Board(view, qr, onBack)
            view.phase == Phase.Waiting -> WaitingRoom(platform, view, qr, settings, client::send, onBack, ::leave)
            else -> LobbyGame(view, client.connected, settings, client::send, onBack, ::leave)
        }

        AnimatedVisibility(
            view != null && !client.connected && refusal == null,
            Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(8.dp),
        ) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.inverseSurface) {
                Text(strings.reconnecting, Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
            }
        }
        if (view != null && view.phase != Phase.Waiting) {
            val corner = Modifier.safeDrawingPadding().padding(16.dp)
            if (board) {
                ScaledForDistance {
                    Box(Modifier.fillMaxSize()) { ReactionBubbles(client.reactions, corner.align(Alignment.BottomStart)) }
                }
            } else {
                ReactionBubbles(client.reactions, corner.align(Alignment.BottomStart))
                if (client.connected) {
                    ReactionButton(corner.align(Alignment.BottomEnd)) { client.send(LobbyAction("react", reaction = it)) }
                }
            }
        }
        SnackbarHost(messages, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
    }
}

/** Button that leaves the lobby after a confirmation. */
@Composable
internal fun LeaveButton(onLeave: () -> Unit, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    var asking by remember { mutableStateOf(false) }
    TextButton({ asking = true }, modifier) { Text(strings.leaveLobby, color = MaterialTheme.colorScheme.error) }
    if (asking) Confirm(strings.leaveQuestion, strings.leaveLobby, { asking = false }, onLeave)
}

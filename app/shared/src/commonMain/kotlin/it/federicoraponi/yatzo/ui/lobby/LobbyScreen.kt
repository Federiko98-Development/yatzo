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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import it.federicoraponi.yatzo.Platform
import it.federicoraponi.yatzo.designsystem.MIN_STREAK
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.lobby.LobbyAction
import it.federicoraponi.yatzo.lobby.LobbyApi
import it.federicoraponi.yatzo.lobby.LobbyClient
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.lobby.Phase
import it.federicoraponi.yatzo.net.Topic
import it.federicoraponi.yatzo.ui.BackButton
import it.federicoraponi.yatzo.ui.Confirm
import it.federicoraponi.yatzo.ui.LocalFreshness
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

    // Everyone must have found the dice for a digital game, and the others see how these look.
    val look = settings.value.activeDice.takeIf { settings.value.hasDice }
    LaunchedEffect(client, client.connected, look) {
        if (client.connected && look != null) client.send(LobbyAction("dice.found", dice = look))
    }
    // The results count for the record, the statistics, the medals and the groups. The new medals come just after.
    val freshness = LocalFreshness.current
    val phase = client.view?.phase
    LaunchedEffect(client, phase, client.view?.medals) {
        if (phase == Phase.Revealed) freshness.changed(Topic.entries) else if (phase != null) freshness.changed(setOf(Topic.Groups))
    }
    // It ends when someone refuses, or when the players change.
    var proposed by remember(client) { mutableStateOf(false) }
    LaunchedEffect(client.view?.proposal, client.view?.phase) {
        val view = client.view ?: return@LaunchedEffect
        val ended = proposed && view.proposal == null && view.phase == Phase.Waiting
        proposed = view.proposal != null
        if (ended) messages.showSnackbar(texts.digitalOff)
    }

    val scope = rememberCoroutineScope()
    val request = remember { Request() }
    LaunchedEffect(request.error) { request.error?.let { messages.showSnackbar(texts.error(it)) } }
    val qr = rememberQr(api, code)

    fun leave() {
        client.send(LobbyAction("leave"))
        onLeft()
    }

    suspend fun card(player: String) = api.card(code, player)

    Box(Modifier.fillMaxSize().keepScreenOn()) {
        val view = client.view
        val refusal = client.refusal
        val board = view != null && view.mine.isEmpty() && isLargeScreen()
        when {
            refusal != null -> AlertDialog(
                onDismissRequest = onLeft,
                confirmButton = { TextButton(onLeft) { Text(strings.done) } },
                text = { Text(if (view != null && refusal == "not_found") strings.lobbyClosed else strings.error(refusal)) },
            )
            view == null -> {
                Box(Modifier.safeDrawingPadding().padding(16.dp)) { BackButton(onBack) }
                LoadingIndicator(Modifier.align(Alignment.Center))
            }
            view.phase == Phase.Revealed -> {
                fun rematch() {
                    scope.launch { request.run { onEnter(api.rematch(code)) } }
                }
                if (board) ScaledForDistance { RevealScreen(platform, view, !request.running, ::rematch, ::leave) }
                else RevealScreen(platform, view, !request.running, ::rematch, ::leave)
            }
            board -> Board(view, qr, onBack)
            view.phase == Phase.Waiting -> WaitingRoom(platform, view, qr, settings, ::card, client::send, onBack, ::leave)
            else -> LobbyGame(view, client.connected, settings, ::card, client::send, onBack, ::leave)
        }

        AnimatedVisibility(
            view != null && !client.connected && refusal == null,
            Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(8.dp),
        ) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.inverseSurface) {
                Text(strings.reconnecting, Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
            }
        }
        SnackbarHost(messages, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
    }
}

/** Button that abandons a game after a warning. For who only watches it is a [LeaveButton]. */
@Composable
internal fun AbandonButton(view: LobbyView, connected: Boolean, onLeave: () -> Unit, modifier: Modifier = Modifier) {
    if (view.mine.isEmpty()) return LeaveButton(onLeave, modifier)
    val strings = LocalStrings.current
    val streak = view.mine.maxOf { it.streak }.takeIf { it >= MIN_STREAK && view.players.any { other -> !other.mine && !other.removed } }
    var asking by remember { mutableStateOf(false) }
    // Without network the others would never know.
    TextButton({ asking = true }, modifier, enabled = connected) {
        Text(strings.abandonGame, color = if (connected) MaterialTheme.colorScheme.error else Color.Unspecified)
    }
    if (asking) Confirm(strings.abandonQuestion(streak), strings.abandon, { asking = false }, onLeave)
}

/** Button that leaves the lobby after a confirmation. */
@Composable
internal fun LeaveButton(onLeave: () -> Unit, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    var asking by remember { mutableStateOf(false) }
    TextButton({ asking = true }, modifier) { Text(strings.leaveLobby, color = MaterialTheme.colorScheme.error) }
    if (asking) Confirm(strings.leaveQuestion, strings.leaveLobby, { asking = false }, onLeave)
}

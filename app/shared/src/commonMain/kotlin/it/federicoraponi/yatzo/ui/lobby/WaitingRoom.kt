package it.federicoraponi.yatzo.ui.lobby

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import it.federicoraponi.yatzo.Platform
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.lobby.LobbyAction
import it.federicoraponi.yatzo.lobby.LobbyApi
import it.federicoraponi.yatzo.lobby.LobbyException
import it.federicoraponi.yatzo.lobby.LobbyPlayer
import it.federicoraponi.yatzo.lobby.LobbyQr
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.ui.BigButton
import it.federicoraponi.yatzo.ui.FullSheet
import it.federicoraponi.yatzo.ui.LocalStrings
import it.federicoraponi.yatzo.ui.OptionSwitches
import it.federicoraponi.yatzo.ui.Page
import it.federicoraponi.yatzo.ui.SectionTitle
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun WaitingRoom(
    platform: Platform,
    api: LobbyApi,
    view: LobbyView,
    send: (LobbyAction) -> Boolean,
    onBack: () -> Unit,
    onLeave: () -> Unit,
) {
    val strings = LocalStrings.current
    var qr by remember(view.code) { mutableStateOf<LobbyQr?>(null) }
    var adding by remember { mutableStateOf(false) }
    LaunchedEffect(view.code) {
        while (qr == null) {
            try {
                qr = api.qr(view.code)
            } catch (_: LobbyException) {
                delay(3_000)
            }
        }
    }

    Page(strings.lobby(view.code), onBack) {
        InviteCard(view.code, qr) { platform.share(it) }

        SectionTitle(strings.players(view.players.size))
        val ids = view.players.map { it.id }
        view.players.forEachIndexed { index, player ->
            PlayerItem(view, player, index, view.players.size) {
                if (view.host && index > 0) {
                    IconButton({
                        val order = ids.toMutableList().apply { add(index - 1, removeAt(index)) }
                        send(LobbyAction("order.set", players = order))
                    }) { Icon(YatzoIcons.Up, strings.moveUp(player.name)) }
                }
                if (view.host || player.mine) {
                    IconButton({ send(LobbyAction("player.remove", player = player.id)) }) {
                        Icon(YatzoIcons.Close, strings.remove(player.name))
                    }
                }
            }
        }
        if (view.spectators.isNotEmpty()) {
            Text(strings.spectators(view.spectators.joinToString()), Modifier.padding(16.dp, 8.dp))
        }
        Row(Modifier.fillMaxWidth(), Arrangement.Center) {
            TextButton({ adding = true }) { Text(strings.addPlayer) }
        }

        SectionTitle(strings.rules)
        OptionSwitches(view.options, enabled = view.host) { send(LobbyAction("options.set", options = it)) }

        Spacer(Modifier.height(24.dp))
        if (view.host) {
            if (view.players.size > 1) {
                BigButton(strings.shuffle, main = false) { send(LobbyAction("order.shuffle")) }
                Spacer(Modifier.height(8.dp))
            }
            BigButton(if (view.players.size > 1) strings.startGame else strings.needPlayers, enabled = view.players.size > 1) {
                send(LobbyAction("start"))
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                Alignment.CenterVertically,
            ) {
                LoadingIndicator()
                Text(strings.waitingFor(view.hostPlayer?.name ?: strings.host))
            }
        }
        LeaveButton(onLeave, Modifier.align(Alignment.CenterHorizontally))
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        var avatar by remember { mutableIntStateOf(view.players.size) }
        FullSheet({ adding = false }) {
            ProfileFields(strings.playerName, name, avatar, { name = it }, { avatar = it })
            BigButton(strings.add, enabled = name.isNotBlank()) {
                if (send(LobbyAction("player.add", name = name, avatar = avatar))) adding = false
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InviteCard(code: String, qr: LobbyQr?, onShare: (String) -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        colors = CardDefaults.cardColors(colors.primaryContainer, colors.onPrimaryContainer),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(strings.scanToJoin, style = MaterialTheme.typography.titleMediumEmphasized)
            // Always dark on white: many cameras do not read inverted codes.
            Card(shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(Color.White)) {
                Box(Modifier.padding(20.dp).size(200.dp), contentAlignment = Alignment.Center) {
                    if (qr == null) LoadingIndicator() else QrCode(qr.rows, strings.scanToJoin)
                }
            }
            Text(
                code,
                Modifier.semantics { contentDescription = code.toList().joinToString(" ") },
                letterSpacing = 0.15.em,
                style = MaterialTheme.typography.displaySmallEmphasized,
            )
            BigButton(strings.shareLink, enabled = qr != null) { qr?.let { onShare(it.link) } }
        }
    }
}

@Composable
private fun QrCode(rows: List<String>, description: String) {
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = description }) {
        val cell = size.minDimension / rows.size
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, square ->
                // Slightly larger cells: no hairlines between them.
                if (square == '1') drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
            }
        }
    }
}

/** A player in a list, with optional buttons at the end. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayerItem(view: LobbyView, player: LobbyPlayer, index: Int, count: Int, actions: @Composable () -> Unit) {
    val strings = LocalStrings.current
    val notes = listOfNotNull(
        strings.you.takeIf { player.mine },
        strings.host.takeIf { player == view.hostPlayer },
        strings.offline.takeIf { !player.online },
    )
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index, count),
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
        leadingContent = { Avatar(player.avatar, player.name, dimmed = !player.online) },
        supportingContent = if (notes.isEmpty()) null else ({ Text(notes.joinToString(" · ")) }),
        trailingContent = { Row { actions() } },
    ) { Text(player.name, style = MaterialTheme.typography.titleMedium) }
}

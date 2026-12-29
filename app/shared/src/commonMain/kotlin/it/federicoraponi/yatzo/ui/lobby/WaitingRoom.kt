package it.federicoraponi.yatzo.ui.lobby

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import it.federicoraponi.yatzo.Platform
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.MIN_STREAK
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.lobby.LobbyAction
import it.federicoraponi.yatzo.lobby.LobbyApi
import it.federicoraponi.yatzo.lobby.LobbyPlayer
import it.federicoraponi.yatzo.lobby.LobbyQr
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.medal.PlayerCard
import it.federicoraponi.yatzo.net.ApiException
import it.federicoraponi.yatzo.ui.BigButton
import it.federicoraponi.yatzo.ui.Confirm
import it.federicoraponi.yatzo.ui.FullSheet
import it.federicoraponi.yatzo.ui.GuideButton
import it.federicoraponi.yatzo.ui.GuideSheet
import it.federicoraponi.yatzo.ui.LobbyRules
import it.federicoraponi.yatzo.ui.LocalStrings
import it.federicoraponi.yatzo.ui.Page
import it.federicoraponi.yatzo.ui.PlayerCardSheet
import it.federicoraponi.yatzo.ui.SectionTitle
import it.federicoraponi.yatzo.ui.SmallTile
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun WaitingRoom(
    platform: Platform,
    view: LobbyView,
    qr: LobbyQr?,
    settings: SettingsStore,
    card: suspend (String) -> PlayerCard,
    send: (LobbyAction) -> Boolean,
    onBack: () -> Unit,
    onLeave: () -> Unit,
) {
    val strings = LocalStrings.current
    var adding by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var opened by remember { mutableStateOf<String?>(null) }
    val scroll = rememberScrollState()
    // The answers to a proposal are at the top.
    LaunchedEffect(view.proposal != null) { if (view.proposal != null) scroll.animateScrollTo(0) }
    Page(strings.lobby(view.code), onBack, scroll, actions = { GuideButton { reading = true } }) {
        view.proposal?.let { ProposalNotice(it, send) }
        if (view.host) StartButton(view, send) else WaitingForHost(view)
        OrderAndDigital(view, send)
        Spacer(Modifier.height(12.dp))
        InviteCard(view.code, qr, open = view.host) { platform.share(it) }

        SectionTitle(strings.players(view.players.size))
        val sortable = view.host && view.players.size > 1
        if (sortable) {
            Text(
                strings.reorderHint,
                Modifier.padding(start = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        PlayerOrder(
            ids = view.players.map { it.id },
            enabled = sortable,
            scroll = scroll,
            vibration = settings.value.vibration,
            name = { view.player(it)?.name.orEmpty() },
            onOrder = { send(LobbyAction("order.set", players = it)) },
        ) { id, index ->
            // A player who has just left can still be in the old order for a frame.
            val player = view.player(id) ?: return@PlayerOrder
            PlayerItem(view, player, index, view.players.size, { opened = player.id }, handle = sortable) {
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

        LobbyRules(view.options, enabled = view.host) {
            if (send(LobbyAction("options.set", options = it))) settings.update { copy(lobbyRules = it) }
        }
        Spacer(Modifier.height(16.dp))
        LeaveButton(onLeave, Modifier.align(Alignment.CenterHorizontally))
    }

    opened?.let(view::player)?.let { PlayerSheet(it, card, { opened = null }) }
    if (reading) GuideSheet(view.options) { reading = false }
    if (adding) {
        var name by remember { mutableStateOf("") }
        var avatar by remember { mutableIntStateOf(view.players.size) }
        FullSheet({ adding = false }) {
            ProfileFields(strings.playerName, name, avatar, settings.value.wonAvatars, { name = it }, { avatar = it })
            BigButton(strings.add, YatzoIcons.AddPerson, enabled = name.isNotBlank()) {
                if (send(LobbyAction("player.add", name = name, avatar = avatar))) adding = false
            }
        }
    }
}

/** The invite to a lobby, asked again until it arrives. */
@Composable
internal fun rememberQr(api: LobbyApi, code: String): LobbyQr? {
    var qr by remember(code) { mutableStateOf<LobbyQr?>(null) }
    LaunchedEffect(code) {
        while (qr == null) {
            try {
                qr = api.qr(code)
            } catch (_: ApiException) {
                delay(3_000)
            }
        }
    }
    return qr
}

@Composable
private fun StartButton(view: LobbyView, send: (LobbyAction) -> Boolean) {
    val strings = LocalStrings.current
    val ready = view.players.size > 1
    BigButton(
        if (ready) strings.startGame else strings.needPlayers,
        YatzoIcons.Play.takeIf { ready },
        enabled = ready,
    ) {
        send(LobbyAction("start"))
    }
}

/** The host can shuffle the order. Anyone can propose a digital game, only when everyone has the dice. */
@Composable
private fun OrderAndDigital(view: LobbyView, send: (LobbyAction) -> Boolean) {
    val strings = LocalStrings.current
    val shuffles = view.host && view.players.size > 1
    val proposes = view.digitalReady && view.proposal == null
    var asking by remember { mutableStateOf(false) }
    fun shuffle() {
        send(LobbyAction("order.shuffle"))
    }
    if (shuffles || proposes) Spacer(Modifier.height(8.dp))
    if (shuffles && proposes) {
        Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
            val tonal = ButtonDefaults.filledTonalButtonColors()
            val half = Modifier.weight(1f).fillMaxHeight()
            SmallTile(strings.shuffle, YatzoIcons.Shuffle, tonal, half, ::shuffle)
            SmallTile(strings.digitalGame, YatzoIcons.Trophy, tonal, half) { asking = true }
        }
    } else if (shuffles) {
        BigButton(strings.shuffle, YatzoIcons.Shuffle, main = false, onClick = ::shuffle)
    } else if (proposes) {
        BigButton(strings.digitalGame, YatzoIcons.Trophy, main = false) { asking = true }
    }
    if (asking && proposes) {
        Confirm(strings.digitalAbout, strings.propose, { asking = false }) { send(LobbyAction("digital.propose")) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WaitingForHost(view: LobbyView) {
    val strings = LocalStrings.current
    Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        LoadingIndicator()
        Text(strings.waitingFor(view.hostPlayer?.name ?: strings.host))
    }
}

/** Code and link are always at hand; the QR code can be folded away. [open] is how it starts. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InviteCard(code: String, qr: LobbyQr?, open: Boolean, onShare: (String) -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    var expanded by rememberSaveable(code) { mutableStateOf(open) }
    val turn by animateFloatAsState(if (expanded) 180f else 0f, motion.defaultSpatialSpec())
    fun share() {
        qr?.let { onShare(it.link) }
    }
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        colors = CardDefaults.cardColors(colors.primaryContainer, colors.onPrimaryContainer),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (expanded) strings.hideQr else strings.showQr, role = Role.Button) { expanded = !expanded }
                .semantics { contentDescription = "${strings.invite}, ${code.toList().joinToString(" ")}" }
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).clearAndSetSemantics {}) {
                Text(strings.invite, style = MaterialTheme.typography.labelLarge)
                Text(code, letterSpacing = 0.15.em, style = MaterialTheme.typography.headlineMediumEmphasized)
            }
            if (!expanded) {
                FilledIconButton(::share, enabled = qr != null) { Icon(YatzoIcons.Share, strings.shareLink) }
            }
            Icon(YatzoIcons.Expand, null, Modifier.rotate(turn))
        }
        AnimatedVisibility(expanded) {
            Column(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Always dark on white: many cameras do not read inverted codes.
                Card(shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(Color.White)) {
                    Box(Modifier.padding(20.dp).size(200.dp), contentAlignment = Alignment.Center) {
                        if (qr == null) LoadingIndicator() else QrCode(qr.rows, strings.scanToJoin)
                    }
                }
                BigButton(strings.shareLink, YatzoIcons.Share, enabled = qr != null, onClick = ::share)
            }
        }
    }
}

@Composable
internal fun QrCode(rows: List<String>, description: String) {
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

/** The card of a player of the lobby. */
@Composable
internal fun PlayerSheet(
    player: LobbyPlayer,
    card: suspend (String) -> PlayerCard,
    onDismiss: () -> Unit,
    more: @Composable ColumnScope.() -> Unit = {},
) = PlayerCardSheet(player.name, player.avatar, player.crown, { card(player.id) }, onDismiss, more)

/** A player in a list, with optional buttons at the end. A tap opens the card of who has an account. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayerItem(
    view: LobbyView,
    player: LobbyPlayer,
    index: Int,
    count: Int,
    onOpen: () -> Unit,
    handle: Boolean = false,
    actions: @Composable () -> Unit,
) {
    val strings = LocalStrings.current
    val notes = listOfNotNull(
        strings.you.takeIf { player.mine },
        strings.host.takeIf { player == view.hostPlayer },
        strings.winsInARow(player.streak).takeIf { player.streak >= MIN_STREAK },
        strings.offline.takeIf { !player.online },
    )
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    SegmentedListItem(
        modifier = if (!player.card) Modifier else {
            Modifier.clip(shapes.shape).clickable(onClickLabel = strings.cardOf(player.name), role = Role.Button, onClick = onOpen)
        },
        shapes = shapes,
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
        leadingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (handle) {
                    Icon(YatzoIcons.Handle, null, Modifier.padding(end = 12.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Avatar(player.avatar, player.name, dimmed = !player.online, crown = player.crown, streak = player.streak)
            }
        },
        supportingContent = if (notes.isEmpty()) null else ({ Text(notes.joinToString(" · ")) }),
        trailingContent = { Row { actions() } },
    ) { Text(player.name, style = MaterialTheme.typography.titleMedium) }
}

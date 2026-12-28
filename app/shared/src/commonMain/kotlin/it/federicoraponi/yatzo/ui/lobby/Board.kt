package it.federicoraponi.yatzo.ui.lobby

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.lobby.LastMove
import it.federicoraponi.yatzo.lobby.LobbyPlayer
import it.federicoraponi.yatzo.lobby.LobbyQr
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.lobby.Phase
import it.federicoraponi.yatzo.ui.BackButton
import it.federicoraponi.yatzo.ui.CategoryBadge
import it.federicoraponi.yatzo.ui.Cheer
import it.federicoraponi.yatzo.ui.CheerOthers
import it.federicoraponi.yatzo.ui.CheerOverlay
import it.federicoraponi.yatzo.ui.LocalStrings

/** Screens large enough to be read from the table: tablets, computers, televisions. */
@Composable
internal fun isLargeScreen(): Boolean {
    val size = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) { size.width.toDp() >= 840.dp && size.height.toDp() >= 480.dp }
}

/** Shows the same content larger on larger windows. */
@Composable
internal fun ScaledForDistance(content: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val scale = minOf(maxWidth / 1100.dp, maxHeight / 700.dp).coerceIn(1f, 3f)
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale), content)
}

/** The scoreboard for everyone in the room: never a total, only what all already know. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Board(view: LobbyView, qr: LobbyQr?, onBack: () -> Unit) = ScaledForDistance {
    Row(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), Arrangement.spacedBy(24.dp)) {
        Column(Modifier.width(280.dp).fillMaxHeight(), Arrangement.spacedBy(16.dp)) {
            BackButton(onBack)
            BoardInvite(view, qr)
        }
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            when (view.phase) {
                Phase.Waiting -> BoardWaiting(view)
                Phase.Playing -> BoardTurn(view)
                else -> BoardFinished(view)
            }
            val last = view.last
            if (last != null) {
                AnimatedContent(last) { shown -> view.player(shown.player)?.let { BoardMove(view, it, shown) } }
            }
            BoardPlayers(view)
        }
    }
    var cheer by remember { mutableStateOf<Cheer?>(null) }
    CheerOthers(view) { cheer = it }
    CheerOverlay(cheer) { cheer = null }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoardInvite(view: LobbyView, qr: LobbyQr?) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Card(
        shape = MaterialTheme.shapes.extraLargeIncreased,
        colors = CardDefaults.cardColors(colors.primaryContainer, colors.onPrimaryContainer),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            Text(
                if (view.phase == Phase.Waiting) strings.scanToJoin else strings.scanToWatch,
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
            Card(shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(Color.White)) {
                Box(Modifier.padding(16.dp).size(200.dp), contentAlignment = Alignment.Center) {
                    if (qr == null) LoadingIndicator() else QrCode(qr.rows, strings.scanToJoin)
                }
            }
            Text(view.code, letterSpacing = 0.15.em, style = MaterialTheme.typography.displaySmallEmphasized)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoardWaiting(view: LobbyView) {
    val strings = LocalStrings.current
    Text(strings.players(view.players.size), style = MaterialTheme.typography.displayMediumEmphasized)
    Text(strings.waitingFor(view.hostPlayer?.name ?: strings.host), style = MaterialTheme.typography.headlineSmall)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoardTurn(view: LobbyView) {
    val strings = LocalStrings.current
    val current = view.currentPlayer ?: return
    Text(strings.round(view.round), style = MaterialTheme.typography.headlineSmall)
    AnimatedContent(current) { player ->
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(player.avatar, player.name, size = 120.dp, crown = player.crown, streak = player.streak, lively = true)
            Text(strings.turnOf(player.name), style = MaterialTheme.typography.displayLargeEmphasized)
        }
    }
    val table = view.table ?: return
    DiceRow(rememberLiveDice(view, table), table, 112.dp, Alignment.CenterStart)
    if (table.number > 0) Text(strings.rollNumber(table.number), style = MaterialTheme.typography.headlineSmall)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoardFinished(view: LobbyView) {
    val strings = LocalStrings.current
    Text(strings.allDone, style = MaterialTheme.typography.displayMediumEmphasized)
    Text(strings.waitingReveal(view.hostPlayer?.name ?: strings.host), style = MaterialTheme.typography.headlineSmall)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoardMove(view: LobbyView, player: LobbyPlayer, last: LastMove) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val contest = view.contest
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        colors = if (contest != null) CardDefaults.cardColors(colors.errorContainer, colors.onErrorContainer)
        else CardDefaults.cardColors(colors.surfaceBright, colors.onSurface),
    ) {
        Row(Modifier.padding(24.dp), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
            CategoryBadge(last.move.category, filled = true, size = 72.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    if (last.before == null) strings.scored(player.name) else strings.corrected(player.name),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(strings.name(last.move.category), style = MaterialTheme.typography.headlineLargeEmphasized)
                if (last.move.extraYahtzee != 0) Text(strings.extraBonus, style = MaterialTheme.typography.titleLarge)
                if (contest != null) Text(strings.contestedBy(contest.by), style = MaterialTheme.typography.titleLargeEmphasized)
            }
            Text("${last.move.value}", style = MaterialTheme.typography.displayLargeEmphasized)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoardPlayers(view: LobbyView) {
    val colors = MaterialTheme.colorScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (player in view.players.filterNot { it.removed }) {
            val active = player.id == view.current
            Row(
                Modifier
                    .background(if (active) colors.secondaryContainer else colors.surfaceBright, MaterialTheme.shapes.extraLarge)
                    .padding(start = 10.dp, top = 10.dp, end = 20.dp, bottom = 10.dp),
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                Avatar(player.avatar, player.name, size = 48.dp, dimmed = !player.online, crown = player.crown, streak = player.streak)
                Text(player.name, style = MaterialTheme.typography.titleLargeEmphasized)
            }
        }
    }
}

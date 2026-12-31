package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.Platform
import it.federicoraponi.yatzo.account.History
import it.federicoraponi.yatzo.account.PlayedGame
import it.federicoraponi.yatzo.account.Stats
import it.federicoraponi.yatzo.account.stats
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.formatDate
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.lobby.awards
import it.federicoraponi.yatzo.net.ApiException

private const val PAGE = 30

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HistoryScreen(platform: Platform, history: History, signedIn: Boolean, onProfile: () -> Unit, onBack: () -> Unit) {
    val strings = LocalStrings.current
    var digital by rememberSaveable { mutableStateOf<Boolean?>(null) }
    // Two kinds of game are told apart only by who has played both.
    val both = history.all.any { it.digital } && history.all.any { !it.digital }
    val games = if (both && digital != null) history.all.filter { it.digital == digital } else history.all
    val summary = remember(games) { stats(games) }
    var reading by remember { mutableStateOf<PlayedGame?>(null) }
    var shown by remember { mutableIntStateOf(PAGE) }

    Page(strings.history, onBack) {
        if (summary == null) {
            Text(strings.noGames, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
        } else {
            if (both) {
                ChoiceRow(listOf(null to strings.allGames, false to strings.tableGames, true to strings.digitalGames), digital) { digital = it }
                Spacer(Modifier.height(8.dp))
            }
            StatsGrid(summary)
            SectionTitle(strings.gamesTitle)
            val visible = games.take(shown)
            visible.forEachIndexed { index, game -> GameItem(game, index, visible.size) { reading = game } }
            if (games.size > shown) {
                Spacer(Modifier.height(8.dp))
                BigButton(strings.showMore, main = false) { shown += PAGE }
            }
        }
        if (!signedIn) {
            Text(
                strings.historyHint,
                Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            BigButton(strings.signIn, YatzoIcons.Person, main = false, onClick = onProfile)
        }
    }
    reading?.let { game -> GameDetail(platform, history, game) { reading = null } }
}

@Composable
private fun StatsGrid(stats: Stats) {
    val strings = LocalStrings.current
    val tiles = listOf(
        "${stats.best}" to strings.recordTile,
        "${stats.average}" to strings.averageTile,
        "${stats.games}" to strings.gamesTitle,
        "${stats.wins}/${stats.lobbies}" to strings.winsTile,
        "${stats.yahtzees}%" to strings.yahtzeeTile,
        "${stats.bonuses}%" to strings.bonusTile,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in tiles.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((value, label) in row) StatTile(value, label, main = label == strings.recordTile, Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun StatTile(value: String, label: String, main: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier.semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.extraLarge,
        colors = if (main) CardDefaults.cardColors(colors.tertiaryContainer, colors.onTertiaryContainer)
        else CardDefaults.cardColors(colors.surfaceBright, colors.onSurface),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp, 16.dp)) {
            Text(value, style = MaterialTheme.typography.headlineLargeEmphasized)
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GameItem(game: PlayedGame, index: Int, count: Int, onClick: () -> Unit) {
    val strings = LocalStrings.current
    val mine = game.results.find { it.me }
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
        leadingContent = {
            if (mine != null) Avatar(mine.avatar, mine.name, crown = mine.crown)
            else Icon(YatzoIcons.Die, null, Modifier.padding(10.dp), MaterialTheme.colorScheme.primary)
        },
        supportingContent = { Text(formatDate(game.finishedAt, strings.languageTag)) },
        trailingContent = { Text("${game.total}", style = MaterialTheme.typography.headlineSmallEmphasized) },
    ) {
        Text(
            when {
                mine == null -> strings.soloGame
                game.won -> strings.wonOf(game.results.size)
                else -> strings.placeOf(game.position(mine), game.results.size)
            },
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/** Ranking and sheets. Those of the others come from the server. */
@Composable
private fun GameDetail(platform: Platform, history: History, game: PlayedGame, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    var view by remember { mutableStateOf<LobbyView?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var sharing by remember { mutableStateOf(false) }
    val ranked = remember { game.standings }
    val awards = remember(view) { view?.let(::awards).orEmpty() }
    var chosen by remember { mutableIntStateOf(ranked.indexOfFirst { (_, result) -> result.me }) }
    LaunchedEffect(Unit) {
        try {
            view = game.code?.let { history.detail(it) }
        } catch (e: ApiException) {
            error = e.code
        }
    }
    FullSheet(onDismiss) {
        Text(formatDate(game.finishedAt, strings.languageTag), style = MaterialTheme.typography.headlineSmallEmphasized)
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            ranked.forEachIndexed { index, (position, result) ->
                RankItem(position, result.avatar, result.name, result.crown, result.total, index, ranked.size, index == chosen) {
                    chosen = index
                }
            }
        }
        Awards(awards)
        if (ranked.size > 1) BigButton(strings.shareRanking, YatzoIcons.Share, main = false) { sharing = true }
        val (position, result) = ranked.getOrNull(chosen) ?: (null to null)
        val sheet = if (result == null || result.me) game.sheet else {
            // Names are unique in a lobby.
            view?.let { seen -> seen.players.find { it.name == result.name && if (position == null) it.quit else !it.removed }?.let(seen::sheet) }
        }
        if (sheet != null) {
            SheetView(sheet, note = result?.let { strings.nameOrDeleted(it.name) })
        } else {
            ErrorText(error)
        }
        view?.let { seen ->
            ProgressChart(seen, seen.players.find { it.name == result?.name && !it.removed }?.id)
            Contests(seen)
        }
    }
    if (sharing) {
        val places = ranked.map { (position, it) -> Place(position, it.avatar, it.name, it.total, it.crown) }
        ShareRanking(platform, places, awards, game.finishedAt) { sharing = false }
    }
}

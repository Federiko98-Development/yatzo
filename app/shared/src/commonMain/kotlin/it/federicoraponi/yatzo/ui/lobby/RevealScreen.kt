package it.federicoraponi.yatzo.ui.lobby

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.Platform
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.TurningShape
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.lobby.LobbyPlayer
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.lobby.Ranked
import it.federicoraponi.yatzo.lobby.awards
import it.federicoraponi.yatzo.lobby.standings
import it.federicoraponi.yatzo.ui.Awards
import it.federicoraponi.yatzo.ui.BigButton
import it.federicoraponi.yatzo.ui.Contests
import it.federicoraponi.yatzo.ui.FullSheet
import it.federicoraponi.yatzo.ui.LocalStrings
import it.federicoraponi.yatzo.ui.NewMedals
import it.federicoraponi.yatzo.ui.Page
import it.federicoraponi.yatzo.ui.Place
import it.federicoraponi.yatzo.ui.ProgressChart
import it.federicoraponi.yatzo.ui.RankItem
import it.federicoraponi.yatzo.ui.ShareRanking
import it.federicoraponi.yatzo.ui.SheetView
import kotlin.time.Clock
import kotlinx.coroutines.delay

/** Ranking from the last place to the first, then the full sheets. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RevealScreen(platform: Platform, view: LobbyView, ready: Boolean, onRematch: () -> Unit, onDone: () -> Unit) {
    val strings = LocalStrings.current
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    val ranked = remember(view.players) { standings(view) }
    val awards = remember(view.players) { awards(view) }
    val places = ranked.mapNotNull { it.position }.distinct().sorted()
    var revealed by rememberSaveable { mutableIntStateOf(0) } // places shown so far, from the last one
    var sharing by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf<LobbyPlayer?>(null) }
    LaunchedEffect(Unit) {
        while (revealed < places.size) {
            // A little longer before the winner.
            delay(if (revealed == places.size - 1) 2_200 else 1_300)
            revealed++
        }
    }
    val firstShown = places.size - revealed // index of the best place shown so far
    val complete = revealed >= places.size

    Page(strings.ranking, onDone) {
        AnimatedVisibility(
            complete,
            enter = expandVertically(motion.slowSpatialSpec()) + scaleIn(motion.slowSpatialSpec()) + fadeIn(),
        ) {
            val winners = ranked.filter { it.position == 1 }
            Column(
                Modifier.fillMaxWidth().padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TurningShape(220.dp, colors.tertiaryContainer) {
                    Row { for (winner in winners.take(3)) Avatar(winner.player.avatar, winner.player.name, size = if (winners.size == 1) 112.dp else 60.dp, crown = winner.player.crown, streak = winner.player.streak, lively = true) }
                }
                val names = winners.joinToString { it.player.name }
                Text(
                    if (winners.size == 1) strings.wins(names) else strings.tie(names),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.displaySmallEmphasized,
                )
            }
        }
        ranked.forEachIndexed { index, place ->
            // Who abandoned the game appears with the next one who did not, or with the last place.
            val step = ranked.drop(index).firstNotNullOfOrNull { it.position } ?: places.lastOrNull()
            AnimatedVisibility(
                places.indexOf(step) >= firstShown,
                enter = expandVertically(motion.defaultSpatialSpec()) + scaleIn(motion.defaultSpatialSpec()) + fadeIn(),
            ) {
                val player = place.player
                RankItem(place.position, player.avatar, player.name, player.crown, place.total, index, ranked.size, place.position == 1, place.streak) {
                    reading = player
                }
            }
        }
        if (complete) {
            Awards(awards)
            NewMedals(view)
            Spacer(Modifier.height(8.dp))
            BigButton(strings.shareRanking, YatzoIcons.Share, main = false) { sharing = true }
            ProgressChart(view, view.mine.singleOrNull()?.id ?: ranked.firstOrNull { it.position == 1 }?.player?.id)
            Contests(view)
            Spacer(Modifier.height(24.dp))
            BigButton(
                if (view.next == null) strings.rematch else strings.joinRematch,
                YatzoIcons.Restart,
                enabled = ready,
                onClick = onRematch,
            )
            Spacer(Modifier.height(8.dp))
            BigButton(strings.done, YatzoIcons.Home, main = false, onClick = onDone)
        }
    }

    reading?.let { player ->
        FullSheet({ reading = null }) {
            val sheet = view.sheet(player)
            Text(strings.seeSheet(player.name), style = MaterialTheme.typography.headlineSmallEmphasized)
            SheetView(sheet)
        }
    }
    if (sharing) {
        val places = ranked.map { Place(it.position, it.player.avatar, it.player.name, it.total, it.player.crown, it.streak) }
        ShareRanking(platform, places, awards, remember { Clock.System.now().toEpochMilliseconds() }) { sharing = false }
    }
}

/** Abandoning the game has ended the streak. */
private val Ranked.streak get() = if (position == null) 0 else player.streak

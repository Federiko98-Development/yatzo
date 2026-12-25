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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.TurningShape
import it.federicoraponi.yatzo.lobby.LobbyPlayer
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.lobby.ranking
import it.federicoraponi.yatzo.ui.BigButton
import it.federicoraponi.yatzo.ui.FullSheet
import it.federicoraponi.yatzo.ui.LocalStrings
import it.federicoraponi.yatzo.ui.Page
import it.federicoraponi.yatzo.ui.SectionTitle
import it.federicoraponi.yatzo.ui.Sections
import it.federicoraponi.yatzo.ui.TotalCard
import kotlinx.coroutines.delay

/** Ranking from the last place to the first, then the full sheets. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RevealScreen(view: LobbyView, onDone: () -> Unit) {
    val strings = LocalStrings.current
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    val ranked = remember(view.players) { ranking(view) }
    val places = ranked.map { it.position }.distinct().sorted()
    var revealed by rememberSaveable { mutableIntStateOf(0) } // places shown so far, from the last one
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
                    Row { for (winner in winners.take(3)) Avatar(winner.player.avatar, winner.player.name, size = if (winners.size == 1) 112.dp else 60.dp) }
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
            AnimatedVisibility(
                places.indexOf(place.position) >= firstShown,
                enter = expandVertically(motion.defaultSpatialSpec()) + scaleIn(motion.defaultSpatialSpec()) + fadeIn(),
            ) {
                SegmentedListItem(
                    onClick = { reading = place.player },
                    shapes = ListItemDefaults.segmentedShapes(index, ranked.size),
                    verticalAlignment = Alignment.CenterVertically,
                    colors = ListItemDefaults.segmentedColors(
                        containerColor = if (place.position == 1) colors.tertiaryContainer else colors.surfaceBright,
                    ),
                    leadingContent = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${place.position}", style = MaterialTheme.typography.headlineSmallEmphasized)
                            Avatar(place.player.avatar, place.player.name)
                        }
                    },
                    trailingContent = {
                        Text("${place.total}", style = MaterialTheme.typography.headlineSmallEmphasized)
                    },
                ) { Text(place.player.name, style = MaterialTheme.typography.titleMedium) }
            }
        }
        if (complete) {
            if (view.contests.isNotEmpty()) {
                SectionTitle(strings.contests)
                view.contests.forEachIndexed { index, contest ->
                    val box = strings.name(contest.before.category)
                    val outcome = contest.after?.let { "${strings.name(it.category)} ${it.value}" } ?: strings.contestConfirmed
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index, view.contests.size),
                        colors = ListItemDefaults.segmentedColors(containerColor = colors.surfaceBright),
                        supportingContent = { Text("$box ${contest.before.value} → $outcome") },
                    ) { Text(strings.contestLine(contest.by, view.player(contest.player)?.name.orEmpty())) }
                }
            }
            Spacer(Modifier.height(24.dp))
            BigButton(strings.done, onClick = onDone)
        }
    }

    reading?.let { player ->
        FullSheet({ reading = null }) {
            val sheet = view.sheet(player)
            Text(strings.seeSheet(player.name), style = MaterialTheme.typography.headlineSmallEmphasized)
            TotalCard(sheet)
            Column { Sections(sheet, wide = false, onPick = null) }
        }
    }
}

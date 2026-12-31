package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.lobby.LobbyView

/** The avatar of who abandoned the game is faded. */
internal const val QUITTER_ALPHA = 0.5f

/** Who deletes the account leaves the points, not the name. */
internal fun Strings.nameOrDeleted(name: String) = name.ifEmpty { deletedPlayer }

/** A place in a ranking. Without a [position] for who abandoned the game. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RankItem(
    position: Int?,
    avatar: Int,
    name: String,
    crown: Boolean,
    total: Int,
    index: Int,
    count: Int,
    highlighted: Boolean,
    streak: Int = 0,
    onClick: () -> Unit,
) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val ink = if (position == null) colors.onSurfaceVariant else Color.Unspecified
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(
            containerColor = if (highlighted) colors.tertiaryContainer else colors.surfaceBright,
        ),
        leadingContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(position?.toString() ?: "–", color = ink, style = MaterialTheme.typography.headlineSmallEmphasized)
                Avatar(avatar, name, Modifier.alpha(if (position == null) QUITTER_ALPHA else 1f), crown = crown, streak = streak)
            }
        },
        supportingContent = if (position == null) ({ Text(strings.hasAbandoned) }) else null,
        trailingContent = { Text("$total", color = ink, style = MaterialTheme.typography.headlineSmallEmphasized) },
    ) { Text(strings.nameOrDeleted(name), color = ink, style = MaterialTheme.typography.titleMedium) }
}

/** Contests of a finished game, with how each one ended. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Contests(view: LobbyView) {
    if (view.contests.isEmpty()) return
    val strings = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SectionTitle(strings.contests)
        view.contests.forEachIndexed { index, contest ->
            val box = strings.name(contest.before.category)
            val outcome = contest.after?.let { "${strings.name(it.category)} ${it.value}" } ?: strings.contestConfirmed
            SegmentedListItem(
                shapes = ListItemDefaults.segmentedShapes(index, view.contests.size),
                colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
                supportingContent = { Text("$box ${contest.before.value} → $outcome") },
            ) {
                val player = strings.nameOrDeleted(view.player(contest.player)?.name.orEmpty())
                Text(strings.contestLine(strings.nameOrDeleted(contest.by), player))
            }
        }
    }
}

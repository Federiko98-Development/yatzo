package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.lobby.Award

/** Remarks on how the game went, under the ranking. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Awards(awards: List<Award>) {
    if (awards.isEmpty()) return
    val strings = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SectionTitle(strings.awards)
        awards.forEachIndexed { index, award ->
            val player = award.player
            SegmentedListItem(
                shapes = ListItemDefaults.segmentedShapes(index, awards.size),
                colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
                verticalAlignment = Alignment.CenterVertically,
                leadingContent = { Avatar(player.avatar, player.name, crown = player.crown, streak = player.streak) },
                overlineContent = { Text(strings.nameOrDeleted(player.name)) },
                supportingContent = { Text(strings.remark(award)) },
            ) { Text(strings.title(award.kind), style = MaterialTheme.typography.titleMediumEmphasized) }
        }
    }
}

/** The same remarks in the shared picture. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PictureAwards(awards: List<Award>) {
    if (awards.isEmpty()) return
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Column(Modifier.clip(RoundedCornerShape(20.dp)), Arrangement.spacedBy(2.dp)) {
        for (award in awards) {
            Row(
                Modifier.fillMaxWidth().background(colors.surfaceBright).padding(horizontal = 16.dp, vertical = 10.dp),
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                Avatar(award.player.avatar, award.player.name, size = 36.dp, crown = award.player.crown, streak = award.player.streak)
                Column {
                    Text(strings.title(award.kind), color = colors.onSurface, style = MaterialTheme.typography.titleSmallEmphasized)
                    Text(strings.remark(award), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

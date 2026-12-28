package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.DiceSet
import it.federicoraponi.yatzo.designsystem.SetDie
import it.federicoraponi.yatzo.designsystem.SmallDie
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet
import it.federicoraponi.yatzo.rules.YAHTZEE_BONUS


@Composable
fun DiceHelpButton(enabled: Boolean = true, onClick: () -> Unit) {
    FilledTonalButton(onClick, enabled = enabled) { Text(LocalStrings.current.whereToScore) }
}

/**
 * The person enters the dice on the table and sees what they are worth in every free box, the
 * highest first; a tap scores it. It does not say which one is best. [rolled] are the dice of the app, if used:
 * in a digital game they have a [look] and nobody can change them.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DiceHelp(sheet: Sheet, rolled: List<Int>, look: DiceSet? = null, onDismiss: () -> Unit, onPlay: (Move) -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    var dice by rememberSaveable { mutableStateOf(rolled) }
    var zero by remember { mutableStateOf<Move?>(null) }
    FullSheet(onDismiss) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(if (look == null) strings.whereToScore else strings.whereToScoreThese, style = MaterialTheme.typography.headlineSmallEmphasized)
            if (dice.isNotEmpty() && look == null) TextButton({ dice = emptyList() }) { Text(strings.clearDice) }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            val shape = RoundedCornerShape(14.dp)
            for (index in 0..<DICE) {
                val face = dice.getOrNull(index)
                if (face != null && look != null) {
                    SetDie(look, index, face, 52.dp, Modifier.semantics { contentDescription = strings.die(face, false) })
                } else if (face == null) {
                    Box(Modifier.size(52.dp).border(2.dp, colors.outlineVariant, shape))
                } else {
                    SmallDie(
                        face, 52.dp,
                        Modifier
                            .clip(shape)
                            .clickable(role = Role.Button) { dice = dice.filterIndexed { other, _ -> other != index } }
                            .semantics { contentDescription = strings.pickedDie(face) },
                    )
                }
            }
        }
        if (dice.size < DICE) {
            Text(strings.pickDice, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            for (row in listOf(1..3, 4..6)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (face in row) {
                        FilledTonalButton(
                            { if (dice.size < DICE) dice = dice + face },
                            Modifier.weight(1f).semantics { contentDescription = strings.face(face) },
                            shape = MaterialTheme.shapes.large,
                        ) { SmallDie(face, 48.dp) }
                    }
                }
            }
        } else {
            val moves = Category.entries.mapNotNull { sheet.moveFor(it, dice) }.sortedByDescending { it.value }
            val (useful, useless) = moves.partition { it.value > 0 }
            if (moves.any { it.extraYahtzee != 0 } && moves.size < Category.entries.count { !sheet.isUsed(it) }) {
                Text(strings.onlyJokerBoxes, style = MaterialTheme.typography.bodyLarge)
            }
            Moves(strings.worthPoints, sheet, useful, onPlay)
            Moves(strings.worthNothing, sheet, useless) { zero = it }
        }
    }
    zero?.let { move ->
        Confirm(strings.scoreZeroQuestion(strings.name(move.category)), strings.score(0), { zero = null }) { onPlay(move) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Moves(title: String, sheet: Sheet, moves: List<Move>, onPick: (Move) -> Unit) {
    if (moves.isEmpty()) return
    val strings = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SectionTitle(title)
        moves.forEachIndexed { index, move ->
            val bonus = move.extraYahtzee != 0 && sheet.earnsYahtzeeBonus
            SegmentedListItem(
                onClick = { onPick(move) },
                shapes = ListItemDefaults.segmentedShapes(index, moves.size),
                verticalAlignment = Alignment.CenterVertically,
                colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
                leadingContent = { CategoryBadge(move.category, filled = move.value > 0, size = 36.dp) },
                supportingContent = if (bonus) ({ Text("${strings.yahtzeeBonus} +$YAHTZEE_BONUS") }) else null,
                trailingContent = { Text("${move.value}", style = MaterialTheme.typography.headlineSmallEmphasized) },
            ) { Text(strings.name(move.category), style = MaterialTheme.typography.titleMedium) }
        }
    }
}

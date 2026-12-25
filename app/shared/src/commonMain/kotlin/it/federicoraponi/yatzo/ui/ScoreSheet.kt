package it.federicoraponi.yatzo.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.DicePips
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet

/** Panel to score one box: only the values that the rules allow. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScoreSheet(sheet: Sheet, category: Category, onDismiss: () -> Unit, onPlay: (Move) -> Unit) {
    val strings = LocalStrings.current
    val canDeclare = sheet.isUsed(Category.Yahtzee)
    var declared by remember { mutableStateOf(false) }
    var face by remember { mutableIntStateOf(category.face ?: 0) }
    var confirmingZero by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryBadge(category, filled = true)
                Column {
                    Text(strings.name(category), style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text(
                        strings.description(category),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (canDeclare && !confirmingZero) {
                SwitchItem(
                    strings.anotherYahtzee,
                    strings.anotherYahtzeeHint(sheet.earnsYahtzeeBonus),
                    declared,
                    index = 0,
                    count = 1,
                ) { declared = it }
            }
            when {
                confirmingZero -> ZeroConfirmation(
                    strings.name(category),
                    onCancel = { confirmingZero = false },
                    onConfirm = { onPlay(Move(category, 0)) },
                )
                declared -> {
                    FacePicker(face) { face = it }
                    if (face != 0) ExtraYahtzee(sheet, category, face, onPlay)
                }
                else -> Values(sheet.allowed(category)) { value ->
                    if (value == 0) confirmingZero = true else onPlay(Move(category, value))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Values(values: List<Int>, onPick: (Int) -> Unit) {
    val strings = LocalStrings.current
    val points = values.filter { it > 0 }
    val large = ButtonDefaults.LargeContainerHeight
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (points.size == 1) {
            Button(
                { onPick(points.single()) },
                ButtonDefaults.shapesFor(large),
                Modifier.fillMaxWidth().heightIn(large),
            ) { Text(strings.score(points.single()), style = ButtonDefaults.textStyleFor(large)) }
        } else {
            val compact = points.size > 6
            for (row in points.chunked(6)) {
                ValueRow(row, columns = if (compact) 6 else row.size, if (compact) 52.dp else 72.dp, onPick)
            }
        }
        if (0 in values) {
            val medium = ButtonDefaults.MediumContainerHeight
            OutlinedButton(
                { onPick(0) },
                ButtonDefaults.shapesFor(medium),
                Modifier.fillMaxWidth().heightIn(medium),
            ) { Text(strings.score(0), style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** A row where the pressed button grows and squeezes its neighbours. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ValueRow(values: List<Int>, columns: Int, height: Dp, onPick: (Int) -> Unit) {
    val strings = LocalStrings.current
    ButtonGroup(
        overflowIndicator = {},
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (value in values) {
            customItem(
                buttonGroupContent = {
                    val interaction = remember { MutableInteractionSource() }
                    FilledTonalButton(
                        onClick = { onPick(value) },
                        shapes = ButtonDefaults.shapes(MaterialTheme.shapes.large, MaterialTheme.shapes.small),
                        modifier = Modifier
                            .weight(1f)
                            .animateWidth(interaction)
                            .heightIn(height)
                            .semantics { contentDescription = strings.score(value) },
                        contentPadding = PaddingValues(0.dp),
                        interactionSource = interaction,
                    ) { Text("$value", maxLines = 1, style = MaterialTheme.typography.titleLargeEmphasized) }
                },
                menuContent = {},
            )
        }
        // Keeps the buttons of a short last row as wide as the others.
        if (values.size < columns) {
            customItem(
                buttonGroupContent = { Column(Modifier.weight((columns - values.size).toFloat())) {} },
                menuContent = {},
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FacePicker(selected: Int, onSelect: (Int) -> Unit) {
    val strings = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(strings.whichFace, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
            for (face in 1..6) {
                ToggleButton(
                    checked = face == selected,
                    onCheckedChange = { onSelect(face) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(56.dp)
                        .semantics { contentDescription = strings.face(face) },
                    shapes = when (face) {
                        1 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        6 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    contentPadding = PaddingValues(0.dp),
                ) { DicePips(face, 24.dp) }
            }
        }
    }
}

/** The only value of a declared extra Yahtzee, or where it must go instead. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExtraYahtzee(sheet: Sheet, category: Category, face: Int, onPlay: (Move) -> Unit) {
    val strings = LocalStrings.current
    val large = ButtonDefaults.LargeContainerHeight
    AnimatedContent(sheet.allowed(category, face).firstOrNull() to face) { (value, chosen) ->
        if (value != null) {
            Button(
                { onPlay(Move(category, value, chosen)) },
                ButtonDefaults.shapesFor(large),
                Modifier.fillMaxWidth().heightIn(large),
            ) { Text(strings.score(value), style = ButtonDefaults.textStyleFor(large)) }
        } else {
            val match = Category.upper[chosen - 1]
            Text(
                if (sheet.isUsed(match)) strings.jokerUseLower else strings.jokerUseBox(strings.name(match)),
                Modifier.fillMaxWidth().padding(8.dp),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ZeroConfirmation(box: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    val strings = LocalStrings.current
    val medium = ButtonDefaults.MediumContainerHeight
    Text(strings.scoreZeroQuestion(box), style = MaterialTheme.typography.bodyLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onCancel, ButtonDefaults.shapesFor(medium), Modifier.weight(1f).heightIn(medium)) {
            Text(strings.cancel)
        }
        Button(onConfirm, ButtonDefaults.shapesFor(medium), Modifier.weight(1f).heightIn(medium)) {
            Text(strings.score(0))
        }
    }
}

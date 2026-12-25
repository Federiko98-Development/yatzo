package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.key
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
import it.federicoraponi.yatzo.BackHandler
import it.federicoraponi.yatzo.designsystem.DicePips
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet
import it.federicoraponi.yatzo.rules.needsJoker

/** Panel to score one box: only the values that the rules allow. */
@Composable
fun ScoreSheet(sheet: Sheet, category: Category, onDismiss: () -> Unit, onPlay: (Move) -> Unit) {
    FullSheet(onDismiss) { ScoreEditor(sheet, category, onPlay) }
}

/** Bottom sheet that opens at full height and scrolls when needed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onDismiss) // the browser's back button closes the sheet, not the page
    ModalBottomSheet(
        onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ScoreEditor(sheet: Sheet, category: Category, onPlay: (Move) -> Unit) {
    val strings = LocalStrings.current
    val faces = sheet.extraYahtzeeFaces(category)
    var declared by remember { mutableStateOf(false) }
    var face by remember { mutableIntStateOf(faces.singleOrNull() ?: 0) }
    var confirmingZero by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
        if (faces.isNotEmpty() && !confirmingZero) {
            SwitchItem(
                if (category.needsJoker && sheet.options.joker) strings.useAsJoker else strings.anotherYahtzee,
                strings.extraYahtzeeHint(faces.singleOrNull(), sheet.earnsYahtzeeBonus),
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
                if (faces.size > 1) FacePicker(faces, face) { face = it }
                if (sheet.options.joker && category.face == null && faces.size < 6) {
                    Text(
                        strings.jokerOtherFaces,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (face != 0) {
                    val value = sheet.allowed(category, face).single()
                    ScoreButton(value) { onPlay(Move(category, value, face)) }
                }
            }
            else -> Values(sheet.allowed(category)) { value ->
                if (value == 0) confirmingZero = true else onPlay(Move(category, value))
            }
        }
        if (category == Category.Yahtzee && !sheet.canZeroYahtzee) {
            Text(
                strings.zeroYahtzeeRefused,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Values(values: List<Int>, onPick: (Int) -> Unit) {
    val strings = LocalStrings.current
    val points = values.filter { it > 0 }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (points.size == 1) {
            ScoreButton(points.single()) { onPick(points.single()) }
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
private fun FacePicker(faces: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    val strings = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(strings.whichFace, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
            for (face in faces) {
                ToggleButton(
                    checked = face == selected,
                    onCheckedChange = { onSelect(face) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(56.dp)
                        .semantics { contentDescription = strings.face(face) },
                    shapes = when (face) {
                        faces.first() -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        faces.last() -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    contentPadding = PaddingValues(0.dp),
                ) { DicePips(face, 24.dp) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScoreButton(value: Int, onClick: () -> Unit) {
    val large = ButtonDefaults.LargeContainerHeight
    Button(onClick, ButtonDefaults.shapesFor(large), Modifier.fillMaxWidth().heightIn(large)) {
        Text(LocalStrings.current.score(value), style = ButtonDefaults.textStyleFor(large))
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

/** Pick a box among [boxes], then its score. Used where there is no sheet to tap. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BoxPicker(title: String, sheet: Sheet, boxes: List<Category>, initial: Category?, onPlay: (Move) -> Unit) {
    val strings = LocalStrings.current
    var category by remember { mutableStateOf(initial) }
    Text(title, style = MaterialTheme.typography.headlineSmallEmphasized)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (option in boxes) {
            ToggleButton(option == category, { category = option }, contentPadding = PaddingValues(start = 8.dp, end = 16.dp)) {
                CategoryBadge(option, filled = false, size = 32.dp)
                Text(strings.name(option), Modifier.padding(start = 8.dp))
            }
        }
    }
    category?.let { key(it) { ScoreEditor(sheet, it, onPlay) } }
}

/** Corrects a box already scored: another value, or another free box. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FixSheet(sheet: Sheet, category: Category, onDismiss: () -> Unit, onFix: (Move) -> Unit) {
    val strings = LocalStrings.current
    var refused by remember { mutableStateOf(false) }
    FullSheet(onDismiss) {
        if (refused) Text(strings.fixRefused, color = MaterialTheme.colorScheme.error)
        BoxPicker(
            strings.fixTitle(strings.name(category), sheet[category]?.value ?: 0),
            sheet.before(category),
            Category.entries.filter { it == category || !sheet.isUsed(it) },
            category,
        ) { move -> if (sheet.replace(category, move) == null) refused = true else onFix(move) }
    }
}

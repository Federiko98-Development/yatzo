package it.federicoraponi.yatzo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.BackHandler
import it.federicoraponi.yatzo.designsystem.Confetti
import it.federicoraponi.yatzo.designsystem.DiceSet
import it.federicoraponi.yatzo.designsystem.GoldInk
import it.federicoraponi.yatzo.designsystem.Palette
import it.federicoraponi.yatzo.designsystem.SetDie
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.designsystem.goldPlate
import it.federicoraponi.yatzo.game.SettingsStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DICE = 5
private const val ROLLS = 3

private fun longestRun(faces: List<Int>) = faces.maxOf { first -> generateSequence(first) { it + 1 }.takeWhile { it in faces }.count() }

/** Five dice and the rolls of one turn. It outlives the screen, so closing it to check the sheet loses nothing. */
class DiceTable(faces: List<Int> = List(DICE) { it + 1 }, held: Set<Int> = emptySet(), roll: Int = 0) {
    var faces by mutableStateOf(faces)
        private set
    var held by mutableStateOf(held)
        private set
    var roll by mutableIntStateOf(roll)
        private set
    var rolling by mutableStateOf(false)
        private set
    var spins by mutableIntStateOf(0)
        private set

    val over get() = roll == ROLLS
    val canHold get() = !rolling && roll in 1..<ROLLS
    /** The dice on the table, or none before the first roll. */
    val result get() = if (roll > 0 && !rolling) faces else emptyList()
    val yahtzee get() = !rolling && faces.distinct().size == 1
    /** The dice won by these faces, the rarest only. */
    val prize get() = when {
        rolling || roll == 0 -> null
        faces.distinct().size == 1 -> DiceSet.Gold
        longestRun(faces) == 5 -> DiceSet.Night
        longestRun(faces) == 4 -> DiceSet.Rainbow
        faces.groupingBy { it }.eachCount().values.sorted() == listOf(2, 3) -> DiceSet.TwoTone
        else -> null
    }

    fun toggle(index: Int) {
        held = if (index in held) held - index else held + index
    }

    /** The result is decided at once: leaving during the animation does not give another chance. */
    suspend fun rollNext() {
        if (rolling) return
        if (over) held = emptySet()
        roll = if (over) 1 else roll + 1
        tumble(faces.mapIndexed { index, old -> if (index in held) old else (1..6).random() })
    }

    suspend fun showYahtzee() {
        val face = (1..6).random()
        tumble(List(DICE) { face })
    }

    private suspend fun tumble(result: List<Int>) {
        rolling = true
        spins++
        try {
            repeat(12) {
                faces = faces.mapIndexed { index, face -> if (index in held) face else ((1..6) - face).random() }
                delay(70)
            }
        } finally {
            faces = result
            rolling = false
        }
    }

    companion object {
        val Saver = listSaver<DiceTable, Any>(
            save = { listOf(it.faces, it.held.toList(), it.roll) },
            restore = {
                @Suppress("UNCHECKED_CAST")
                DiceTable(it[0] as List<Int>, (it[1] as List<Int>).toSet(), it[2] as Int)
            },
        )
    }
}

/** Dice for the current turn of a real game, once found: a button and their screen. New dice at every [turn]. */
@Composable
fun rememberDice(turn: Any?): DiceTable = rememberSaveable(turn, saver = DiceTable.Saver) { DiceTable() }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RollDiceButton(onClick: () -> Unit) {
    IconButton(onClick) { Icon(YatzoIcons.Die, LocalStrings.current.rollDice) }
}

/**
 * Five dice to roll. In a game the user still writes the score. From the [home] turns never end
 * and the best rolls win something, except the [sure] one that opens them the first time.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SecretDice(table: DiceTable, settings: SettingsStore, home: Boolean = false, sure: Boolean = false, onClose: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var burst by remember { mutableIntStateOf(0) }
    var won by rememberSaveable { mutableStateOf<DiceSet?>(null) }

    suspend fun tumble(action: suspend () -> Unit) {
        action()
        if (settings.value.vibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (table.yahtzee) burst++
    }

    suspend fun roll() {
        tumble(table::rollNext)
        val prize = table.prize
        if (home && prize != null && prize !in settings.value.diceSets) {
            settings.update { if (prize == DiceSet.Gold) copy(premium = true) else copy(wonDice = wonDice or prize.bit) }
            won = prize
            if (!table.yahtzee) burst++
        }
    }

    LaunchedEffect(Unit) { if (sure) tumble(table::showYahtzee) }
    BackHandler(onClose)

    Surface(Modifier.fillMaxSize(), color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(
                Modifier.align(Alignment.Center).verticalScroll(rememberScrollState()).padding(24.dp).widthIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.heightIn(min = 72.dp), contentAlignment = Alignment.Center) {
                    if (table.roll > 0 && !table.yahtzee) {
                        Text(strings.rollNumber(table.roll), style = MaterialTheme.typography.headlineMediumEmphasized)
                    }
                    YahtzeeTitle(table.yahtzee)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    maxItemsInEachRow = 3,
                ) {
                    table.faces.forEachIndexed { index, face ->
                        Die(settings.value.activeDice, index, face, index in table.held, table.canHold, table.spins) { table.toggle(index) }
                    }
                }
                Text(
                    if (table.roll in 1..<ROLLS) strings.holdHint else "",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (table.over && !home) {
                    BigButton(strings.backToSheet, YatzoIcons.Check, enabled = !table.rolling, onClick = onClose)
                } else {
                    BigButton(
                        if (table.over) strings.newTurn else strings.roll,
                        if (table.over) YatzoIcons.Restart else YatzoIcons.Die,
                        enabled = !table.rolling && (table.over || table.held.size < DICE),
                    ) { scope.launch { roll() } }
                }
                when (val prize = won) {
                    null -> {}
                    DiceSet.Gold -> GoldPrize(settings)
                    else -> DicePrize(prize, settings)
                }
                // Not a word about the dice still to win.
                if (settings.value.diceSets.size > 1) DicePicker(settings)
            }
            FilledTonalIconButton(onClose, Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                Icon(YatzoIcons.Close, strings.back)
            }
        }
        Confetti(burst)
    }
}

/** Tells about the new theme, with a button to wear it at once. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GoldPrize(settings: SettingsStore) {
    val strings = LocalStrings.current
    val shape = MaterialTheme.shapes.extraLarge
    Column(
        Modifier.fillMaxWidth().goldPlate(shape, Unit).padding(24.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterHorizontally,
    ) {
        Text(
            strings.goldWon,
            color = GoldInk,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
        if (settings.value.activePalette != Palette.Gold) {
            Button(
                { settings.update { copy(palette = Palette.Gold) } },
                colors = ButtonDefaults.buttonColors(GoldInk, Color.White),
            ) { Text(strings.useGold) }
        }
        if (settings.value.activeDice != DiceSet.Gold) {
            Button(
                { settings.update { copy(dice = DiceSet.Gold) } },
                colors = ButtonDefaults.buttonColors(GoldInk, Color.White),
            ) { Text(strings.useDice) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DicePrize(prize: DiceSet, settings: SettingsStore) {
    val strings = LocalStrings.current
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceBright) {
        Column(Modifier.padding(24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            Text(strings.diceWon(prize), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLargeEmphasized)
            if (settings.value.activeDice != prize) {
                Button({ settings.update { copy(dice = prize) } }) { Text(strings.useDice) }
            }
        }
    }
}

/** One die for each set won. */
@Composable
private fun DicePicker(settings: SettingsStore) {
    val strings = LocalStrings.current
    val ring = LocalContentColor.current
    Row(Modifier.selectableGroup(), Arrangement.spacedBy(4.dp)) {
        settings.value.diceSets.forEach { set ->
            val selected = set == settings.value.activeDice
            Box(
                Modifier
                    .size(56.dp)
                    .clip(MaterialTheme.shapes.large)
                    .selectable(selected, role = Role.RadioButton) { settings.update { copy(dice = set) } }
                    .border(3.dp, if (selected) ring else Color.Transparent, MaterialTheme.shapes.large)
                    .semantics { contentDescription = strings.name(set) },
                contentAlignment = Alignment.Center,
            ) { SetDie(set, 0, 5, 38.dp) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun YahtzeeTitle(visible: Boolean) {
    AnimatedVisibility(visible, enter = scaleIn(MaterialTheme.motionScheme.slowSpatialSpec()) + fadeIn()) {
        Text(LocalStrings.current.yahtzeeCheer, style = MaterialTheme.typography.displayMediumEmphasized)
    }
}

/** [spins] grows at every roll; a held die stays still and wears a ring. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Die(set: DiceSet, index: Int, face: Int, held: Boolean, enabled: Boolean, spins: Int, onClick: () -> Unit) {
    val strings = LocalStrings.current
    var turns by remember { mutableIntStateOf(spins) }
    var here by remember { mutableStateOf(false) }
    LaunchedEffect(spins) {
        here = true
        if (!held) turns = spins
    }
    val motion = MaterialTheme.motionScheme
    val angle by animateFloatAsState(turns * 360f, motion.slowSpatialSpec())
    val scale by animateFloatAsState(if (!here) 0f else if (held) 0.8f else 1f, motion.slowSpatialSpec())
    val shape = MaterialTheme.shapes.extraLarge
    Box(
        Modifier
            .size(88.dp)
            .clip(shape)
            .clickable(enabled, onClick = onClick)
            .border(4.dp, if (held) LocalContentColor.current else Color.Transparent, shape)
            .semantics { contentDescription = strings.die(face, held) },
        contentAlignment = Alignment.Center,
    ) {
        SetDie(
            set, index, face, 88.dp,
            Modifier.graphicsLayer {
                rotationZ = angle
                scaleX = scale
                scaleY = scale
            },
        )
    }
}

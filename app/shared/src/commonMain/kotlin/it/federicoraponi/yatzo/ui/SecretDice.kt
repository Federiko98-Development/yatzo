package it.federicoraponi.yatzo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.BackHandler
import it.federicoraponi.yatzo.designsystem.Confetti
import it.federicoraponi.yatzo.designsystem.DicePips
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.game.SettingsStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DICE = 5
private const val ROLLS = 3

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
    val yahtzee get() = !rolling && faces.distinct().size == 1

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
    FilledTonalButton(onClick) {
        Icon(YatzoIcons.Die, null, Modifier.size(20.dp))
        Text(LocalStrings.current.rollDice, Modifier.padding(start = 8.dp))
    }
}

/** Five dice to roll. The user still writes the score. [show] opens with a sure Yahtzee and has no end of turn. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SecretDice(table: DiceTable, settings: SettingsStore, show: Boolean, onClose: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var burst by remember { mutableIntStateOf(0) }

    suspend fun tumble(action: suspend () -> Unit) {
        action()
        if (settings.value.vibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (table.yahtzee) burst++
    }

    LaunchedEffect(Unit) { if (show) tumble(table::showYahtzee) }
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
                        Die(face, index in table.held, table.canHold, table.spins) { table.toggle(index) }
                    }
                }
                Text(
                    if (table.roll in 1..<ROLLS) strings.holdHint else "",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (table.over && !show) {
                    BigButton(strings.backToSheet, YatzoIcons.Check, enabled = !table.rolling, onClick = onClose)
                } else {
                    BigButton(
                        if (table.over) strings.newTurn else strings.roll,
                        if (table.over) YatzoIcons.Restart else YatzoIcons.Die,
                        enabled = !table.rolling && (table.over || table.held.size < DICE),
                    ) { scope.launch { tumble(table::rollNext) } }
                }
            }
            FilledTonalIconButton(onClose, Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                Icon(YatzoIcons.Close, strings.back)
            }
        }
        Confetti(burst)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun YahtzeeTitle(visible: Boolean) {
    AnimatedVisibility(visible, enter = scaleIn(MaterialTheme.motionScheme.slowSpatialSpec()) + fadeIn()) {
        Text(LocalStrings.current.yahtzeeCheer, style = MaterialTheme.typography.displayMediumEmphasized)
    }
}

/** [spins] grows at every roll; a held die stays still. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Die(face: Int, held: Boolean, enabled: Boolean, spins: Int, onClick: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    var turns by remember { mutableIntStateOf(spins) }
    var here by remember { mutableStateOf(false) }
    LaunchedEffect(spins) {
        here = true
        if (!held) turns = spins
    }
    val motion = MaterialTheme.motionScheme
    val angle by animateFloatAsState(turns * 360f, motion.slowSpatialSpec())
    val scale by animateFloatAsState(if (!here) 0f else if (held) 0.9f else 1f, motion.slowSpatialSpec())
    val shape = MaterialTheme.shapes.extraLarge
    Surface(
        onClick,
        Modifier
            .size(88.dp)
            .graphicsLayer {
                rotationZ = angle
                scaleX = scale
                scaleY = scale
            }
            .border(4.dp, if (held) colors.tertiary else colors.surfaceBright, shape)
            .semantics { contentDescription = strings.die(face, held) },
        enabled = enabled,
        shape = shape,
        color = if (held) colors.tertiaryContainer else colors.surfaceBright,
        contentColor = if (held) colors.onTertiaryContainer else colors.onSurface,
    ) {
        Box(contentAlignment = Alignment.Center) { DicePips(face, 48.dp) }
    }
}

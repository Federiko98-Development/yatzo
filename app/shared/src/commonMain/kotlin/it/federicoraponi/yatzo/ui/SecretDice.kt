package it.federicoraponi.yatzo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.federicoraponi.yatzo.BackHandler
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.Confetti
import it.federicoraponi.yatzo.designsystem.DiceSet
import it.federicoraponi.yatzo.designsystem.Palette
import it.federicoraponi.yatzo.designsystem.Plate
import it.federicoraponi.yatzo.designsystem.SetDie
import it.federicoraponi.yatzo.designsystem.Treasure
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.designsystem.plate
import it.federicoraponi.yatzo.game.Settings
import it.federicoraponi.yatzo.game.SettingsStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val DICE = 5
internal const val ROLLS = 3

/** Time to see the winning dice before the window that covers them. */
private const val PRIZE_DELAY = 900L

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
 * [footer] is for what else can be done with them.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SecretDice(table: DiceTable, settings: SettingsStore, home: Boolean = false, sure: Boolean = false, footer: @Composable () -> Unit = {}, onClose: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var burst by remember { mutableIntStateOf(0) }
    var won by rememberSaveable { mutableStateOf<DiceSet?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }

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
            delay(PRIZE_DELAY)
            won = prize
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
                        Die(settings.value.activeDice, index, face, index in table.held, table.canHold, table.spins, 88.dp) { table.toggle(index) }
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
                footer()
            }
            FilledTonalIconButton(onClose, Modifier.align(Alignment.TopStart).padding(12.dp)) {
                Icon(YatzoIcons.Close, strings.back)
            }
            // Not a word about the dice still to win.
            if (settings.value.diceSets.size > 1) {
                FilledTonalIconButton({ choosing = true }, Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                    Icon(YatzoIcons.Palette, strings.yourDice)
                }
            }
        }
        Confetti(burst)
    }
    if (choosing) DiceSheet(settings) { choosing = false }
    won?.let { prize -> PrizeDialog(prize, settings) { won = null } }
}

/** Tells about new dice above everything else, with the confetti, until the person decides. */
@Composable
private fun PrizeDialog(prize: DiceSet, settings: SettingsStore, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    val gold = prize == DiceSet.Gold
    val dice = Choice(strings.useGoldDice) { copy(dice = prize) }
    PrizeWindow(
        if (gold) strings.goldWon else strings.diceWon(prize),
        if (gold) Plate.Gold else null,
        if (gold) listOf(Choice(strings.useGoldAll) { copy(dice = prize, palette = Palette.Gold) }, dice)
        else listOf(Choice(strings.useNow, dice.change)),
        settings, onDismiss,
    ) { PrizeDice(prize) }
}

/** The same for what has been won in a digital game: the dice, their avatar and sometimes a theme. */
@Composable
fun TreasureDialog(prize: Treasure, settings: SettingsStore, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    val set = DiceSet.entries.first { it.treasure == prize }
    val dice = Choice(strings.useGoldDice) { copy(dice = set) }
    val all = Choice(strings.useAll) {
        copy(dice = set, avatar = prize.avatar, palette = if (prize == Treasure.Carbon) Palette.Carbon else palette)
    }
    // The avatar of crystal is won elsewhere, and is still a secret.
    val alone = prize == Treasure.Crystal
    PrizeWindow(
        strings.treasureWon(prize),
        if (prize == Treasure.Carbon) Plate.Carbon else null,
        if (alone) listOf(Choice(strings.useNow, dice.change)) else listOf(all, dice),
        settings, onDismiss,
    ) {
        if (!alone) Avatar(prize.avatar, settings.value.name, size = 96.dp, lively = true)
        PrizeDice(set)
    }
}

@Composable
fun CrystalAvatarDialog(settings: SettingsStore, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    PrizeWindow(
        strings.crystalAvatarWon, null, listOf(Choice(strings.useIt) { copy(avatar = Treasure.Crystal.avatar) }), settings, onDismiss,
    ) { Avatar(Treasure.Crystal.avatar, settings.value.name, size = 128.dp, lively = true) }
}

@Composable
private fun PrizeDice(set: DiceSet) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (index in 0..<DICE) SetDie(set, index, index + 1, 44.dp) }
}

/** A way to use a prize at once. */
private class Choice(val label: String, val change: Settings.() -> Settings)

/** [plate] is what the window is made of, when the prize has a theme. The first of the [choices] stands out. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PrizeWindow(
    title: String,
    plate: Plate?,
    choices: List<Choice>,
    settings: SettingsStore,
    onDismiss: () -> Unit,
    prize: @Composable ColumnScope.() -> Unit,
) {
    val strings = LocalStrings.current
    val shape = MaterialTheme.shapes.extraLargeIncreased
    val ink = plate?.ink ?: MaterialTheme.colorScheme.onSurface
    fun use(choice: Choice) {
        settings.update(choice.change)
        onDismiss()
    }
    // Only its buttons close it: a tap meant for the dice must not.
    Dialog(onDismiss, DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), Alignment.Center) {
            Column(
                Modifier
                    .padding(24.dp)
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .then(
                        if (plate != null) Modifier.plate(plate, shape, Unit)
                        else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, shape),
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                Arrangement.spacedBy(24.dp),
                Alignment.CenterHorizontally,
            ) {
                // On a plate of their own material the dice need another ground.
                Column(
                    Modifier
                        .clearAndSetSemantics {}
                        .then(if (plate != null) Modifier.background(ink, MaterialTheme.shapes.large).padding(10.dp) else Modifier),
                    Arrangement.spacedBy(16.dp),
                    Alignment.CenterHorizontally,
                    prize,
                )
                Text(title, color = ink, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineSmallEmphasized)
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
                    val main = when (plate) {
                        null -> ButtonDefaults.buttonColors()
                        Plate.Gold -> ButtonDefaults.buttonColors(ink, Color.White)
                        Plate.Carbon -> ButtonDefaults.buttonColors(ink, Color.Black)
                    }
                    val plain = if (plate != null) ButtonDefaults.textButtonColors(contentColor = ink) else ButtonDefaults.textButtonColors()
                    choices.forEachIndexed { index, choice ->
                        if (index == 0) {
                            Button({ use(choice) }, Modifier.fillMaxWidth().heightIn(min = 56.dp), colors = main) {
                                Text(choice.label, style = MaterialTheme.typography.titleMedium)
                            }
                        } else {
                            TextButton({ use(choice) }, colors = plain) { Text(choice.label) }
                        }
                    }
                    TextButton(onDismiss, colors = plain) { Text(strings.later) }
                }
            }
            Confetti(1)
        }
    }
}

/** The sets already won, whole, since in some of them the dice are different from each other. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiceSheet(settings: SettingsStore, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    FullSheet(onDismiss) {
        Text(strings.yourDice, style = MaterialTheme.typography.headlineSmallEmphasized)
        Text(strings.yourDiceHint, color = colors.onSurfaceVariant)
        Column(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
            for (set in settings.value.diceSets) {
                val selected = set == settings.value.activeDice
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.extraLarge)
                        // Not the bright surface: it is the color of the classic dice.
                        .background(if (selected) colors.primaryContainer else colors.secondaryContainer)
                        .selectable(selected, role = Role.RadioButton) { settings.update { copy(dice = set) } }
                        .padding(16.dp),
                    Arrangement.spacedBy(12.dp),
                ) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(
                            strings.name(set),
                            color = if (selected) colors.onPrimaryContainer else colors.onSecondaryContainer,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                        if (selected) Icon(YatzoIcons.Check, null, tint = colors.onPrimaryContainer)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (index in 0..<DICE) SetDie(set, index, index + 1, 44.dp, Modifier.clearAndSetSemantics {})
                    }
                }
            }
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
internal fun Die(
    set: DiceSet,
    index: Int,
    face: Int,
    held: Boolean,
    enabled: Boolean,
    spins: Int,
    size: Dp,
    onClick: () -> Unit,
) {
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
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .clickable(enabled, onClick = onClick)
            .border(size * 0.045f, if (held) LocalContentColor.current else Color.Transparent, shape)
            .semantics { contentDescription = strings.die(face, held) },
        contentAlignment = Alignment.Center,
    ) {
        SetDie(
            set, index, face, size,
            Modifier.graphicsLayer {
                rotationZ = angle
                scaleX = scale
                scaleY = scale
            },
        )
    }
}

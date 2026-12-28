package it.federicoraponi.yatzo.ui.lobby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.lobby.LobbyAction
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.lobby.Proposal
import it.federicoraponi.yatzo.lobby.Table
import it.federicoraponi.yatzo.ui.BigButton
import it.federicoraponi.yatzo.ui.Confirm
import it.federicoraponi.yatzo.ui.ContentWidth
import it.federicoraponi.yatzo.ui.DICE
import it.federicoraponi.yatzo.ui.Die
import it.federicoraponi.yatzo.ui.LocalStrings
import it.federicoraponi.yatzo.ui.ROLLS
import kotlinx.coroutines.delay

private const val TUMBLES = 12

/** The dice of the server as they move on this screen: the same roll tumbles for everyone. */
@Stable
internal class LiveDice(table: Table) {
    var faces by mutableStateOf(table.dice.ifEmpty { List(DICE) { it + 1 } })
        private set
    var held by mutableStateOf(table.held.toSet())
    var rolling by mutableStateOf(false)
        private set
    var spins by mutableIntStateOf(0)
        private set
    private var seen = table.number

    /** Shows a new state. True when it was a new roll. */
    suspend fun follow(table: Table, mine: Boolean): Boolean {
        if (table.number <= seen) {
            if (!mine) held = table.held.toSet() // one's own taps are already here
            return false
        }
        seen = table.number
        rolling = true
        spins++
        try {
            repeat(TUMBLES) {
                faces = faces.mapIndexed { index, face -> if (index in held) face else ((1..6) - face).random() }
                delay(70)
            }
        } finally {
            faces = table.dice
            held = table.held.toSet()
            rolling = false
        }
        return true
    }
}

/** [onRolled] runs after the dice have stopped, not for those that were already there. */
@Composable
internal fun rememberLiveDice(view: LobbyView, table: Table, onRolled: suspend () -> Unit = {}): LiveDice {
    val live = remember(view.code, view.turn) { LiveDice(table) }
    val rolled by rememberUpdatedState(onRolled)
    LaunchedEffect(live, table.number, table.held) {
        if (live.follow(table, mine = view.currentPlayer?.mine == true)) rolled()
    }
    return live
}

/** Five dice in a row, as large as they fit up to [max]. */
@Composable
internal fun DiceRow(live: LiveDice, table: Table, max: Dp, alignment: Alignment = Alignment.Center, onToggle: ((Int) -> Unit)? = null) {
    BoxWithConstraints(Modifier.fillMaxWidth(), alignment) {
        val gap = max * 0.14f
        val size = min(max, (maxWidth - gap * (DICE - 1)) / DICE)
        // Before the first roll they only wait.
        Row(Modifier.alpha(if (table.number == 0) 0.45f else 1f), Arrangement.spacedBy(gap)) {
            live.faces.forEachIndexed { index, face ->
                Die(table.look, index, face, index in live.held, onToggle != null, live.spins, size) { onToggle?.invoke(index) }
            }
        }
    }
}

/** Always in sight at the bottom of a digital game: the dice of whose turn it is, and what to do with one's own. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DiceDock(
    view: LobbyView,
    table: Table,
    connected: Boolean,
    vibration: Boolean,
    send: (LobbyAction) -> Boolean,
    modifier: Modifier = Modifier,
    onScore: () -> Unit,
) {
    val current = view.currentPlayer ?: return
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val mine = current.mine
    val live = rememberLiveDice(view, table) {
        if (mine) {
            if (vibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            if (table.number == ROLLS) {
                delay(700) // time to look at them
                onScore()
            }
        }
    }
    // Until the server answers. If it never does, one can try again.
    var asked by remember(view.turn, table.number) { mutableStateOf(false) }
    LaunchedEffect(asked) {
        if (asked) {
            delay(3000)
            asked = false
        }
    }
    val canTouch = mine && connected && !live.rolling && !asked
    val canHold = canTouch && table.number in 1..<ROLLS
    Surface(
        modifier.widthIn(max = ContentWidth).fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = if (mine) colors.primaryContainer else colors.secondaryContainer,
        contentColor = if (mine) colors.onPrimaryContainer else colors.onSecondaryContainer,
        shadowElevation = 6.dp,
    ) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Text(
                    when {
                        mine && view.mine.size == 1 -> strings.yourTurn
                        table.number == 0 || !current.online -> strings.aboutToRoll(current.name)
                        else -> strings.isRolling(current.name)
                    },
                    Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                if (table.number > 0) Text(strings.rollNumber(table.number), style = MaterialTheme.typography.labelLarge)
            }
            DiceRow(live, table, 60.dp, onToggle = if (canHold) ({ index ->
                live.held = if (index in live.held) live.held - index else live.held + index
                send(LobbyAction("hold", turn = view.turn, held = live.held.sorted()))
            }) else null)
            if (mine) {
                if (table.number in 1..<ROLLS) Text(strings.holdHint, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (table.number < ROLLS) {
                        Button(
                            { asked = send(LobbyAction("roll", turn = view.turn, held = live.held.sorted())) },
                            Modifier.weight(1f).heightIn(min = 52.dp),
                            enabled = canTouch && live.held.size < DICE,
                        ) { Text(if (table.number == 0) strings.roll else strings.rollAgain, style = MaterialTheme.typography.titleMedium) }
                    }
                    if (table.number == ROLLS) {
                        Button(onScore, Modifier.weight(1f).heightIn(min = 52.dp), enabled = canTouch) {
                            Text(strings.scoreDice, style = MaterialTheme.typography.titleMedium)
                        }
                    } else if (table.number > 0) {
                        FilledTonalButton(onScore, Modifier.weight(1f).heightIn(min = 52.dp), enabled = canTouch) {
                            Text(strings.scoreDice, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}

/** In the dice of the waiting room, only when everyone has them. */
@Composable
internal fun ProposeButton(onPropose: () -> Unit) {
    val strings = LocalStrings.current
    var asking by remember { mutableStateOf(false) }
    BigButton(strings.digitalGame, YatzoIcons.Trophy, main = false) { asking = true }
    if (asking) Confirm(strings.digitalAbout, strings.propose, { asking = false }, onPropose)
}

/** Asks who has not answered yet, and tells the others who is missing. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ProposalNotice(proposal: Proposal, send: (LobbyAction) -> Boolean) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    if (!proposal.accepted) {
        AlertDialog(
            onDismissRequest = {}, // the others are waiting for an answer
            confirmButton = { Button({ send(LobbyAction("digital.accept")) }) { Text(strings.accept) } },
            dismissButton = { TextButton({ send(LobbyAction("digital.refuse")) }) { Text(strings.noThanks) } },
            icon = { Icon(YatzoIcons.Die, null) },
            title = { Text(strings.proposes(proposal.by), textAlign = TextAlign.Center) },
            text = { Text(strings.digitalAbout, style = MaterialTheme.typography.bodyLarge) },
        )
        return
    }
    Card(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        colors = CardDefaults.cardColors(colors.tertiaryContainer, colors.onTertiaryContainer),
    ) {
        Row(Modifier.padding(start = 20.dp, top = 12.dp, end = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(strings.digitalGame, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(strings.waitingAnswers(proposal.missing.joinToString()))
            }
            TextButton(
                { send(LobbyAction("digital.refuse")) },
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onTertiaryContainer),
            ) { Text(strings.cancel) }
        }
    }
}

package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.game.GuestGames
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GameScreen(games: GuestGames, previousBest: Int?, settings: SettingsStore, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val haptics = LocalHapticFeedback.current
    // The game goes away while the screen is still closing: keep the last one in view.
    val latest = remember { mutableStateOf(Sheet()) }
    games.current?.let { latest.value = it }
    val sheet = latest.value
    var fixing by remember { mutableStateOf<Category?>(null) }
    var editing by remember { mutableStateOf<Category?>(null) }
    val dice = rememberDice(sheet.moves.size)
    var rolling by rememberSaveable { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var ending by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    var cheer by remember { mutableStateOf<Cheer?>(null) }
    val scroll = rememberScrollState()

    // The last box is often at the bottom: bring the result into view.
    LaunchedEffect(sheet.score.complete) { if (sheet.score.complete) scroll.animateScrollTo(0) }

    fun play(move: Move) {
        val next = games.play(move) ?: return
        editing = null
        asking = false
        if (settings.value.vibration) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        cheer = cheerFor(sheet, next, strings)
    }

    Box(Modifier.fillMaxSize().keepScreenOn()) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .verticalScroll(scroll)
                .navigationBarsPadding(),
        ) {
            val wide = maxWidth >= 720.dp
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = if (wide) 960.dp else ContentWidth)
                    .padding(horizontal = 16.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    BackButton(onBack)
                    Spacer(Modifier.weight(1f))
                    GuideButton { reading = true }
                    GridButton(settings, wide)
                    if (settings.value.hasDice && !sheet.score.complete) RollDiceButton { rolling = true }
                }
                if (!sheet.score.complete) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.Center) { DiceHelpButton { asking = true } }
                }
                val score = sheet.score
                val best = previousBest ?: 0
                SheetView(
                    sheet,
                    wide,
                    note = when {
                        !score.complete -> null
                        score.total > best -> strings.newRecord
                        else -> strings.record(best)
                    },
                    secret = !score.complete,
                    onPick = { editing = it },
                    onFix = { fixing = it },
                )
                if (!score.complete) {
                    TextButton(
                        { ending = true },
                        Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp),
                    ) { Text(strings.endGame, color = MaterialTheme.colorScheme.error) }
                }
                Spacer(Modifier.height(96.dp)) // room for the toolbar
            }
        }

        HorizontalFloatingToolbar(
            expanded = true,
            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
            modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 16.dp),
        ) {
            ToolbarButton(strings.undo, YatzoIcons.Undo, enabled = sheet.moves.isNotEmpty()) {
                cheer = null
                games.undo()
            }
            ToolbarButton(strings.newGame, YatzoIcons.Restart) { choosing = true }
        }

        if (rolling) SecretDice(dice, settings) { rolling = false }
        CheerOverlay(cheer) { cheer = null }
    }

    fixing?.let { box ->
        FixSheet(sheet, box, onDismiss = { fixing = null }) { move ->
            if (games.fix(box, move)) fixing = null
        }
    }
    editing?.let { ScoreSheet(sheet, it, onDismiss = { editing = null }, onPlay = ::play) }
    if (asking) DiceHelp(sheet, dice.result, onDismiss = { asking = false }, onPlay = ::play)
    if (reading) GuideSheet(sheet.options) { reading = false }
    if (ending) {
        Confirm(strings.endGameQuestion, strings.endGame, { ending = false }) {
            games.abandon()
            onBack()
        }
    }
    if (choosing) {
        NewGameSheet(games, settings, onDismiss = { choosing = false }) {
            choosing = false
            cheer = null
        }
    }
}

@Composable
private fun ToolbarButton(
    text: String,
    icon: ImageVector,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    TextButton(
        onClick,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
    ) {
        Icon(icon, contentDescription = null, Modifier.padding(end = 8.dp))
        Text(text, maxLines = 1)
    }
}

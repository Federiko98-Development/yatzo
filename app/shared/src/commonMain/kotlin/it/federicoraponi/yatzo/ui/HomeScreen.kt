package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.DicePips
import it.federicoraponi.yatzo.designsystem.TurningShape
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.game.GuestGames
import it.federicoraponi.yatzo.game.SettingsStore

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(games: GuestGames, settings: SettingsStore, onGame: () -> Unit, onSettings: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    var choosing by remember { mutableStateOf(false) }
    val current = games.current?.takeIf { it.moves.isNotEmpty() }
    val inProgress = current != null && !current.score.complete

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TurningShape(200.dp, colors.primaryContainer) {
                DicePips(5, 84.dp, color = colors.onPrimaryContainer)
            }
            Spacer(Modifier.heightIn(min = 24.dp))
            Text("Yatzo", style = MaterialTheme.typography.displayLargeEmphasized)
            Text(
                strings.tagline,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.heightIn(min = 40.dp))
            if (inProgress) {
                BigButton(strings.resume, main = true, onClick = onGame)
                Text(
                    strings.progress(current.moves.size, current.score.total),
                    Modifier.padding(top = 8.dp, bottom = 16.dp),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            BigButton(strings.quickGame, main = !inProgress) { choosing = true }
            if (current != null && !inProgress) {
                Spacer(Modifier.heightIn(min = 12.dp))
                BigButton(strings.lastGame, main = false, onClick = onGame)
            }
            games.best?.let {
                Text(
                    strings.best(it),
                    Modifier.padding(top = 24.dp),
                    color = colors.tertiary,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
            }
        }
        FilledTonalIconButton(onSettings, Modifier.align(Alignment.TopEnd).padding(12.dp)) {
            Icon(YatzoIcons.Settings, strings.settings)
        }
    }

    if (choosing) {
        NewGameSheet(games, settings, onDismiss = { choosing = false }) {
            choosing = false
            onGame()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BigButton(text: String, main: Boolean, onClick: () -> Unit) {
    val height = ButtonDefaults.MediumContainerHeight
    val modifier = Modifier.fillMaxWidth().heightIn(height)
    val label = @Composable { Text(text, style = ButtonDefaults.textStyleFor(height)) }
    if (main) Button(onClick, ButtonDefaults.shapesFor(height), modifier) { label() }
    else FilledTonalButton(onClick, ButtonDefaults.shapesFor(height), modifier) { label() }
}

/** Rules of the next game, then start. Used by the home and by a running game. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NewGameSheet(games: GuestGames, settings: SettingsStore, onDismiss: () -> Unit, onStarted: () -> Unit) {
    val strings = LocalStrings.current
    var options by remember { mutableStateOf(settings.value.lastOptions) }
    val replaces = games.current?.let { it.moves.isNotEmpty() && !it.score.complete } == true

    ModalBottomSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            Text(
                strings.newGame,
                Modifier.padding(start = 8.dp, bottom = 16.dp),
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
            OptionSwitches(options) { options = it }
            if (replaces) {
                Text(
                    strings.replaceWarning,
                    Modifier.padding(start = 8.dp, top = 16.dp),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.heightIn(min = 16.dp))
            BigButton(strings.start, main = true) {
                settings.update { copy(lastOptions = options) }
                games.start(options)
                onStarted()
            }
            Spacer(Modifier.heightIn(min = 16.dp))
        }
    }
}

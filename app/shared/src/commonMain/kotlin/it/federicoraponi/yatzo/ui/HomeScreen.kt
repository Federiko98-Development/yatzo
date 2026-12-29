package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.Confetti
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.game.GuestGames
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.net.Updater

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    games: GuestGames,
    best: Int?,
    settings: SettingsStore,
    updater: Updater,
    signedIn: Boolean,
    admin: Boolean,
    streak: Int,
    lobbyCode: String?,
    gathering: Boolean,
    onGame: () -> Unit,
    onLobby: () -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onProfile: () -> Unit,
    onHistory: () -> Unit,
    onGroups: () -> Unit,
    onGuide: () -> Unit,
    onSettings: () -> Unit,
) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    var secretDice by rememberSaveable { mutableStateOf(false) }
    var crystal by rememberSaveable { mutableStateOf(false) }
    var freeDice by rememberSaveable { mutableStateOf(false) }
    var gold by remember { mutableIntStateOf(0) }
    var choosing by remember { mutableStateOf(false) }
    val current = games.current?.takeIf { it.moves.isNotEmpty() }
    val inProgress = current != null && !current.score.complete

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        // Smaller on short screens, to keep the buttons in view.
        val die = (maxHeight - if (lobbyCode != null) 590.dp else 500.dp).coerceIn(112.dp, 220.dp)
        Column(
            Modifier
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                // Buttons near the thumb on phones, not at the far bottom of a large screen.
                .heightIn(min = maxHeight.coerceAtMost(960.dp))
                .padding(16.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LivingLogo(die, settings, onYahtzee = { secretDice = true }, onGold = { gold++ }) { crystal = true }
                Spacer(Modifier.height(16.dp))
                Text("Yatzo", style = MaterialTheme.typography.displayLargeEmphasized)
                best?.let {
                    Text(
                        strings.best(it),
                        Modifier.padding(top = 12.dp),
                        color = colors.tertiary,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }
            }
            Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                updater.newer?.takeIf { it != settings.value.skippedVersion || updater.progress != null }?.let { version ->
                    UpdateNotice(version, updater) { settings.update { copy(skippedVersion = version) } }
                }
                val primary = ButtonDefaults.buttonColors()
                val tonal = ButtonDefaults.filledTonalButtonColors()
                val plain = ButtonDefaults.buttonColors(colors.surfaceBright, colors.onSurface)
                if (lobbyCode != null) {
                    WideTile(strings.backToLobby(lobbyCode), YatzoIcons.Play, primary, onLobby)
                }
                // As tall as the taller one, when a label needs two lines.
                Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
                    val create = if (lobbyCode == null) primary else tonal
                    TallTile(strings.newLobby, YatzoIcons.AddPerson, create, Modifier.weight(1f).fillMaxHeight(), onCreate)
                    TallTile(strings.join, YatzoIcons.Enter, tonal, Modifier.weight(1f).fillMaxHeight(), onJoin)
                }
                // A new game can be started from the running one too.
                WideTile(
                    if (inProgress) strings.resume else strings.quickGame,
                    YatzoIcons.Play,
                    plain,
                ) { if (inProgress) onGame() else choosing = true }
                Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
                    val small = Modifier.weight(1f).fillMaxHeight()
                    SmallTile(strings.history, YatzoIcons.Chart, plain, small, onHistory)
                    // Someone of a group is waiting for the others.
                    val groups = if (gathering) ButtonDefaults.buttonColors(colors.tertiaryContainer, colors.onTertiaryContainer) else plain
                    SmallTile(if (gathering) strings.gatheringTile else strings.groups, YatzoIcons.Group, groups, small, onGroups)
                    if (settings.value.hasDice) SmallTile(strings.dice, YatzoIcons.Die, plain, small) { freeDice = true }
                }
            }
        }
        Box(Modifier.align(Alignment.TopStart).padding(12.dp)) {
            if (signedIn) {
                val value = settings.value
                Box(
                    Modifier.clip(MaterialTheme.shapes.extraSmall).clickable(onClickLabel = strings.profile, role = Role.Button, onClick = onProfile)
                        .semantics { contentDescription = strings.profile },
                ) { Avatar(value.avatar, value.name, size = 48.dp, crown = admin, streak = streak) }
            } else {
                FilledTonalIconButton(onProfile) { Icon(YatzoIcons.Person, strings.profile) }
            }
        }
        Row(Modifier.align(Alignment.TopEnd).padding(12.dp), Arrangement.spacedBy(4.dp)) {
            FilledTonalIconButton(onGuide) { Icon(YatzoIcons.Help, strings.guide) }
            FilledTonalIconButton(onSettings) { Icon(YatzoIcons.Settings, strings.settings) }
        }
    }

    Confetti(gold)
    if (crystal) CrystalAvatarDialog(settings) { crystal = false }
    if (secretDice) SecretDice(rememberDice(null), settings, home = true, sure = true) { secretDice = false }
    if (freeDice) SecretDice(rememberDice(null), settings, home = true) { freeDice = false }
    if (choosing) {
        NewGameSheet(games, settings, onDismiss = { choosing = false }) {
            choosing = false
            onGame()
        }
    }
}

/** Rounded corners that tighten while pressed. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun tileShapes() = ButtonDefaults.shapes(MaterialTheme.shapes.extraLarge, MaterialTheme.shapes.medium)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TallTile(text: String, icon: ImageVector, colors: ButtonColors, modifier: Modifier, onClick: () -> Unit) {
    Button(onClick, tileShapes(), modifier.heightIn(min = 128.dp), colors = colors, contentPadding = PaddingValues(20.dp)) {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
            Icon(icon, null, Modifier.size(36.dp))
            Text(text, style = MaterialTheme.typography.titleLargeEmphasized)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WideTile(text: String, icon: ImageVector, colors: ButtonColors, onClick: () -> Unit) {
    Button(
        onClick,
        tileShapes(),
        Modifier.fillMaxWidth().heightIn(min = 76.dp),
        colors = colors,
        contentPadding = PaddingValues(20.dp),
    ) {
        Icon(icon, null, Modifier.size(32.dp))
        Text(text, Modifier.weight(1f).padding(start = 16.dp), style = MaterialTheme.typography.titleMediumEmphasized)
    }
}

/** Icon over a short label, to put a few side by side. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SmallTile(text: String, icon: ImageVector, colors: ButtonColors, modifier: Modifier, onClick: () -> Unit) {
    Button(onClick, tileShapes(), modifier.heightIn(min = 72.dp), colors = colors, contentPadding = PaddingValues(8.dp, 12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(24.dp))
            Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLargeEmphasized)
        }
    }
}

/** Rules of the next game, then start. Used by the home and by a running game. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NewGameSheet(
    games: GuestGames,
    settings: SettingsStore,
    onDismiss: () -> Unit,
    onStarted: () -> Unit,
) {
    val strings = LocalStrings.current
    var options by remember { mutableStateOf(settings.value.rules) }
    val replaces = games.current?.let { it.moves.isNotEmpty() && !it.score.complete } == true

    FullSheet(onDismiss) {
        Text(strings.newGame, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.headlineSmallEmphasized)
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            OptionSwitches(options) { options = it }
        }
        if (replaces) {
            Text(
                strings.replaceWarning,
                Modifier.padding(start = 8.dp),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        BigButton(strings.start, YatzoIcons.Play) {
            settings.update { copy(rules = options) }
            games.start(options)
            onStarted()
        }
    }
}

package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.account.Account
import it.federicoraponi.yatzo.account.Profile
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.MIN_STREAK
import it.federicoraponi.yatzo.designsystem.MedalImage
import it.federicoraponi.yatzo.formatDate
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.medal.HeldMedal
import it.federicoraponi.yatzo.medal.MedalProgress
import it.federicoraponi.yatzo.medal.PlayerCard
import it.federicoraponi.yatzo.net.Topic

private const val COLUMNS = 3

/** The medals in the profile: the one that the others see, those won and those still to win. */
@Composable
internal fun MedalShelf(profile: Profile, request: Request, onShow: (String) -> Unit) {
    val strings = LocalStrings.current
    val all = profile.medals.orEmpty().filter { it.medal != null }
    if (all.isEmpty()) return // the server does not know them yet
    val (won, missing) = all.partition { it.level > 0 }
    var open by remember { mutableStateOf<String?>(null) }
    SectionTitle(strings.medals)
    val shown = won.find { it.kind == profile.medal }
    if (shown == null) {
        Text(
            strings.noMedals,
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    } else {
        Showcase(HeldMedal(shown.kind, shown.level, shown.goals.size, shown.goals[shown.level - 1]), strings.shownToOthers) { open = shown.kind }
        SectionTitle(strings.wonMedals(won.size))
        MedalGrid(won) { open = it }
    }
    if (missing.isNotEmpty()) {
        SectionTitle(strings.medalsToWin)
        MedalGrid(missing) { open = it }
    }
    ErrorText(request.error)
    all.find { it.kind == open }?.let { progress ->
        MedalSheet(progress, progress.kind == profile.medal, { open = null }) {
            open = null
            onShow(progress.kind)
        }
    }
}

/** The medal that a person has chosen, with a line about it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Showcase(held: HeldMedal, note: String, onClick: (() -> Unit)? = null) {
    val medal = held.medal ?: return
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLargeIncreased).then(
            if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier,
        ),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 14.dp).semantics(mergeDescendants = true) {},
            Arrangement.spacedBy(16.dp),
            Alignment.CenterVertically,
        ) {
            MedalImage(medal, held.level, held.of, 76.dp, lively = true)
            Column {
                Text(strings.nameAndLevel(medal, held.level, held.of), style = MaterialTheme.typography.titleLargeEmphasized)
                Text(note, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun MedalGrid(medals: List<MedalProgress>, onOpen: (String) -> Unit) {
    Column(Modifier.clip(MaterialTheme.shapes.extraLargeIncreased), Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        for (row in medals.chunked(COLUMNS)) {
            Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                for (progress in row) MedalCell(progress, Modifier.weight(1f).fillMaxHeight()) { onOpen(progress.kind) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MedalCell(progress: MedalProgress, modifier: Modifier, onClick: () -> Unit) {
    val medal = progress.medal ?: return
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val won = progress.level > 0
    val next = progress.next
    val note = when {
        progress.goals.size == 1 && won -> formatDate(progress.won[0], strings.languageTag)
        progress.goals.size == 1 -> strings.about(medal)
        next != null -> strings.valueOf(progress.value, next)
        else -> strings.goal(medal, progress.count)
    }
    Surface(onClick, modifier, shape = MaterialTheme.shapes.extraSmall, color = colors.surfaceBright) {
        Column(
            Modifier.padding(horizontal = 6.dp, vertical = 14.dp).semantics(mergeDescendants = true) {
                if (won && progress.goals.size > 1) stateDescription = strings.level(progress.level)
            },
            Arrangement.spacedBy(2.dp),
            Alignment.CenterHorizontally,
        ) {
            MedalImage(medal, progress.level, progress.goals.size, 72.dp, Modifier.padding(bottom = 6.dp))
            Text(
                strings.name(medal),
                color = if (won) colors.onSurface else colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
            Text(note, color = colors.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** One medal with all its levels. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MedalSheet(progress: MedalProgress, shown: Boolean, onDismiss: () -> Unit, onShow: () -> Unit) {
    val medal = progress.medal ?: return
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val levels = progress.goals.size
    FullSheet(onDismiss) {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
            MedalImage(medal, progress.level, levels, 160.dp, lively = true)
            Spacer(Modifier.height(8.dp))
            Text(strings.name(medal), textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMediumEmphasized)
            Text(strings.about(medal), color = colors.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
            if (levels == 1 && progress.level > 0) {
                Text(formatDate(progress.won[0], strings.languageTag), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (levels > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                progress.goals.forEachIndexed { index, goal ->
                    val won = progress.won.getOrNull(index)
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index, levels),
                        colors = ListItemDefaults.segmentedColors(containerColor = colors.surfaceBright),
                        verticalAlignment = Alignment.CenterVertically,
                        leadingContent = { MedalImage(medal, if (won != null) index + 1 else 0, levels, 48.dp) },
                        overlineContent = { Text(strings.level(index + 1)) },
                        supportingContent = when {
                            won != null -> ({ Text(formatDate(won, strings.languageTag)) })
                            index == progress.level -> ({ Missing(progress.value, goal) })
                            else -> null
                        },
                    ) { Text(strings.goal(medal, goal), style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
        if (progress.level > 0) BigButton(if (shown) strings.shownToOthers else strings.showMedal, enabled = !shown, onClick = onShow)
    }
}

@Composable
private fun Missing(value: Int, goal: Int) {
    val strings = LocalStrings.current
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        Text(strings.valueOf(value, goal))
        LinearProgressIndicator({ value.toFloat() / goal }, Modifier.fillMaxWidth().clearAndSetSemantics {}, drawStopIndicator = {})
    }
}

/** What everyone has won with the game that has just ended. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NewMedals(view: LobbyView) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val won = view.medals.mapNotNull { new -> new.medal?.let { medal -> view.player(new.player)?.let { Triple(new, medal, it) } } }
    if (won.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SectionTitle(strings.newMedals)
        won.forEachIndexed { index, (new, medal, player) ->
            SegmentedListItem(
                shapes = ListItemDefaults.segmentedShapes(index, won.size),
                colors = ListItemDefaults.segmentedColors(containerColor = colors.surfaceBright),
                verticalAlignment = Alignment.CenterVertically,
                leadingContent = { MedalImage(medal, new.level, new.of, 72.dp, lively = true) },
                supportingContent = { Text(strings.wonBy(medal, strings.nameOrDeleted(player.name), new.goal)) },
            ) { Text(strings.nameAndLevel(medal, new.level, new.of), style = MaterialTheme.typography.titleMediumEmphasized) }
        }
    }
}

/** The card of a player with an account, which [load] asks to the server. */
@Composable
internal fun PlayerCardSheet(
    name: String,
    avatar: Int,
    crown: Boolean,
    load: suspend () -> PlayerCard,
    onDismiss: () -> Unit,
    more: @Composable ColumnScope.() -> Unit = {},
) {
    FullSheet(onDismiss) {
        PlayerCardContent(name, avatar, crown, load)
        more()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ColumnScope.PlayerCardContent(name: String, avatar: Int, crown: Boolean, load: suspend () -> PlayerCard) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val request = remember { Request() }
    var card by remember { mutableStateOf<PlayerCard?>(null) }
    KeepFresh(topics = Topic.entries.toSet(), onError = { request.error = it }) { card = load() }
    val shown = card
    val streak = shown?.streak ?: 0
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(avatar, name, size = 72.dp, crown = crown, streak = streak, lively = true)
        Column {
            Text(strings.nameOrNone(name), style = MaterialTheme.typography.headlineMediumEmphasized)
            if (streak >= MIN_STREAK) Text(strings.winsInARow(streak), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        }
    }
    if (shown == null) {
        Box(Modifier.fillMaxWidth().heightIn(min = 200.dp), Alignment.Center) {
            if (request.error == null) LoadingIndicator() else ErrorText(request.error)
        }
        return
    }
    shown.medal?.let { held ->
        val medal = held.medal ?: return@let
        Showcase(held, strings.feat(medal, held.goal))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile("${shown.games}", strings.gamesTitle, main = false, Modifier.weight(1f))
        StatTile("${shown.wins}", strings.winsInGroup, main = false, Modifier.weight(1f))
        StatTile("${shown.best}", strings.recordTile, main = false, Modifier.weight(1f))
    }
    val medals = shown.medals.filter { it.medal != null }
    if (medals.isEmpty()) return
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (held in medals) {
            val medal = held.medal ?: continue
            MedalImage(
                medal, held.level, held.of, 48.dp,
                Modifier.semantics { contentDescription = strings.nameAndLevel(medal, held.level, held.of) },
            )
        }
    }
    Text(
        strings.medalCount(medals.size),
        Modifier.align(Alignment.CenterHorizontally),
        color = colors.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** Only once, for the medals won with the games from before they existed. */
@Composable
internal fun MedalsDialog(account: Account, onOpen: () -> Unit) {
    val strings = LocalStrings.current
    val best = account.profile?.let { profile -> profile.medals.orEmpty().find { it.kind == profile.medal && it.level > 0 } }
    AlertDialog(
        onDismissRequest = account::medalsAnnounced,
        confirmButton = {
            TextButton({
                account.medalsAnnounced()
                onOpen()
            }) { Text(strings.seeMedals) }
        },
        dismissButton = { TextButton(account::medalsAnnounced) { Text(strings.later) } },
        icon = best?.medal?.let { medal -> ({ MedalImage(medal, best.level, best.goals.size, 112.dp, lively = true) }) },
        title = { Text(strings.medalsAlready(account.medalNews), textAlign = TextAlign.Center) },
        text = { Text(strings.medalsAlreadyHint) },
    )
}

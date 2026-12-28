package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import it.federicoraponi.yatzo.Platform
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.designsystem.YatzoTextField
import it.federicoraponi.yatzo.formatDate
import it.federicoraponi.yatzo.group.GroupDetail
import it.federicoraponi.yatzo.group.GroupLobby
import it.federicoraponi.yatzo.group.GroupPreview
import it.federicoraponi.yatzo.group.GroupStats
import it.federicoraponi.yatzo.group.Groups
import it.federicoraponi.yatzo.group.Person
import it.federicoraponi.yatzo.ui.lobby.QrCode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MAX_GROUP_NAME = 30

/** While the page is in sight it stays up to date: someone may open a game. */
@Composable
private fun KeepFresh(vararg keys: Any?, refresh: suspend () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(lifecycle, *keys) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                refresh()
                delay(10_000)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GroupsScreen(
    groups: Groups,
    signedIn: Boolean,
    onProfile: () -> Unit,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val creation = remember { Request() }
    val loading = remember { Request() }
    var creating by remember { mutableStateOf(false) }
    if (signedIn) KeepFresh { loading.run { groups.refresh() } }

    Page(strings.groups, onBack) {
        val list = groups.list
        if (!signedIn || list?.isEmpty() == true) {
            Text(strings.groupsAbout, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyLarge)
        }
        if (!signedIn) {
            Text(
                strings.groupsSignIn,
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BigButton(strings.signIn, YatzoIcons.Person, onClick = onProfile)
            return@Page
        }
        if (list == null) {
            if (loading.error == null) LoadingIndicator(Modifier.align(Alignment.CenterHorizontally).padding(24.dp))
            ErrorText(loading.error)
            return@Page
        }
        list.forEachIndexed { index, group ->
            SegmentedListItem(
                onClick = { onOpen(group.id) },
                shapes = ListItemDefaults.segmentedShapes(index, list.size),
                verticalAlignment = Alignment.CenterVertically,
                colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
                supportingContent = {
                    Column {
                        Text(strings.membersCount(group.members.size))
                        Faces(group.members.map { it.name to it.avatar }, 32.dp, Modifier.padding(top = 8.dp))
                    }
                },
                trailingContent = if (group.lobby == null) null else ({
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer) {
                        Text(strings.gathering, Modifier.padding(12.dp, 6.dp), style = MaterialTheme.typography.labelLargeEmphasized)
                    }
                }),
            ) { Text(group.name, style = MaterialTheme.typography.titleLargeEmphasized) }
        }
        Spacer(Modifier.height(16.dp))
        BigButton(strings.createGroup, YatzoIcons.Group, main = list.isEmpty()) { creating = true }
    }

    if (creating) {
        NameSheet(strings.createGroup, "", strings.create, creation, { creating = false }) { name ->
            scope.launch {
                creation.run {
                    val group = groups.create(name)
                    creating = false
                    onOpen(group.id)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NameSheet(title: String, name: String, action: String, request: Request, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    val strings = LocalStrings.current
    var typed by remember { mutableStateOf(name) }
    FullSheet(onDismiss) {
        Text(title, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.headlineSmallEmphasized)
        YatzoTextField(
            value = typed,
            onValueChange = { typed = it.take(MAX_GROUP_NAME) },
            label = strings.groupName,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        ErrorText(request.error)
        BigButton(action, enabled = typed.isNotBlank() && !request.running) { onDone(typed) }
    }
}

/** Some faces, one over the other. */
@Composable
private fun Faces(people: List<kotlin.Pair<String, Int>>, size: Dp, modifier: Modifier = Modifier) {
    Row(modifier.clearAndSetSemantics {}, Arrangement.spacedBy(-size * 0.15f), Alignment.CenterVertically) {
        for ((name, avatar) in people.take(FACES)) Avatar(avatar, name, size = size)
        if (people.size > FACES) Text("+${people.size - FACES}", Modifier.padding(start = 12.dp), style = MaterialTheme.typography.labelLarge)
    }
}

private const val FACES = 6

private enum class Kind { All, Table, Digital }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GroupScreen(
    platform: Platform,
    groups: Groups,
    id: String,
    onPlay: () -> Unit,
    onEnter: (String) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val loading = remember { Request() }
    val change = remember { Request() }
    var group by remember(id) { mutableStateOf<GroupDetail?>(null) }
    var kind by rememberSaveable { mutableStateOf(Kind.All) }
    var inviting by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf<String?>(null) }
    KeepFresh(id) { loading.run { group = groups.open(id) } }

    val shown = group
    Page(shown?.name ?: strings.groups, onBack) {
        if (shown == null) {
            if (loading.error == null) LoadingIndicator(Modifier.align(Alignment.CenterHorizontally).padding(24.dp))
            ErrorText(loading.error)
            return@Page
        }
        val lobby = shown.lobby
        if (lobby != null) GatheringCard(lobby) { onEnter(lobby.code) } else BigButton(strings.playWithGroup, YatzoIcons.Play, onClick = onPlay)
        Spacer(Modifier.height(4.dp))
        BigButton(strings.inviteToGroup, YatzoIcons.AddPerson, main = false) { inviting = true }

        if (shown.table != null && shown.digital != null) {
            Spacer(Modifier.height(16.dp))
            ChoiceRow(kinds(strings), kind) { kind = it }
        }
        val stats = when (kind) {
            Kind.All -> null
            Kind.Table -> shown.table
            Kind.Digital -> shown.digital
        } ?: shown.stats
        Ranking(shown, stats) { reading = it }
        Records(shown, stats)

        Spacer(Modifier.height(24.dp))
        ErrorText(change.error)
        if (shown.mine) BigButton(strings.renameGroup, main = false) { renaming = true }
        TextButton(
            { leaving = true },
            Modifier.align(Alignment.CenterHorizontally),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text(strings.leaveGroup) }
    }

    if (shown == null) return
    fun remove(member: String, then: () -> Unit) {
        scope.launch {
            change.run {
                groups.remove(id, member)
                then()
            }
        }
    }
    if (inviting) InviteSheet(shown, { inviting = false }) { platform.share(shown.link) }
    if (renaming) {
        NameSheet(strings.renameGroup, shown.name, strings.save, change, { renaming = false }) { name ->
            scope.launch {
                change.run {
                    group = groups.rename(id, name)
                    renaming = false
                }
            }
        }
    }
    if (leaving) {
        Confirm(if (shown.members.size > 1) strings.leaveGroupQuestion else strings.lastLeavesQuestion, strings.leaveGroup, { leaving = false }) {
            shown.members.find { it.me }?.let { remove(it.id, onBack) }
        }
    }
    val member = shown.members.find { it.id == reading }
    if (member != null) {
        val stats = when (kind) {
            Kind.All -> null
            Kind.Table -> shown.table
            Kind.Digital -> shown.digital
        } ?: shown.stats
        MemberSheet(
            shown, stats, member,
            onDismiss = { reading = null },
            onRemove = {
                reading = null
                remove(member.id) { scope.launch { loading.run { group = groups.open(id) } } }
            }.takeIf { shown.mine && !member.me },
        )
    }
}

private fun kinds(strings: Strings) = listOf(Kind.All to strings.allGames, Kind.Table to strings.tableGames, Kind.Digital to strings.digitalGames)

/** Someone is waiting for the others. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GatheringCard(lobby: GroupLobby, onEnter: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        colors = CardDefaults.cardColors(colors.tertiaryContainer, colors.onTertiaryContainer),
    ) {
        Column(Modifier.padding(20.dp).semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(12.dp)) {
            Text(strings.gathering, style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(strings.inLobby(lobby.players.joinToString()))
            BigButton(strings.join, YatzoIcons.Enter, onClick = onEnter)
        }
    }
}

@Composable
private fun InviteSheet(group: GroupDetail, onDismiss: () -> Unit, onShare: () -> Unit) {
    val strings = LocalStrings.current
    FullSheet(onDismiss) {
        Text(strings.groupInviteHint, Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodyLarge)
        // Always dark on white: many cameras do not read inverted codes.
        Card(
            Modifier.align(Alignment.CenterHorizontally),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(Color.White),
        ) {
            Box(Modifier.padding(20.dp).size(220.dp)) { QrCode(group.qr, strings.scanToJoin) }
        }
        BigButton(strings.shareLink, YatzoIcons.Share, onClick = onShare)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Ranking(group: GroupDetail, stats: GroupStats, onOpen: (String) -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val ranked = stats.members.mapNotNull { played -> group.members.find { it.id == played.id }?.let { played to it } }
    val rest = group.members.filter { person -> stats.members.none { it.id == person.id } }
    SectionTitle(if (stats.games > 0) strings.rankingOf(stats.games) else strings.membersTitle)
    val count = ranked.size + rest.size
    ranked.forEachIndexed { index, (played, person) ->
        val position = stats.position(played)
        SegmentedListItem(
            onClick = { onOpen(person.id) },
            shapes = ListItemDefaults.segmentedShapes(index, count),
            verticalAlignment = Alignment.CenterVertically,
            colors = ListItemDefaults.segmentedColors(
                containerColor = if (position == 1 && played.wins > 0) colors.tertiaryContainer else colors.surfaceBright,
            ),
            leadingContent = {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("$position", style = MaterialTheme.typography.headlineSmallEmphasized)
                    Avatar(person.avatar, person.name, crown = person.crown)
                }
            },
            supportingContent = { Text(strings.gamesAndAverage(played.games, played.average)) },
            trailingContent = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${played.wins}", style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text(strings.wins(played.wins), style = MaterialTheme.typography.labelSmall)
                }
            },
        ) { Text(strings.nameOrNone(person.name), style = MaterialTheme.typography.titleMedium) }
    }
    rest.forEachIndexed { index, person ->
        SegmentedListItem(
            onClick = { onOpen(person.id) },
            shapes = ListItemDefaults.segmentedShapes(ranked.size + index, count),
            verticalAlignment = Alignment.CenterVertically,
            colors = ListItemDefaults.segmentedColors(containerColor = colors.surfaceBright),
            leadingContent = { Avatar(person.avatar, person.name, crown = person.crown) },
            supportingContent = { Text(strings.neverTogether) },
        ) { Text(strings.nameOrNone(person.name), style = MaterialTheme.typography.titleMedium) }
    }
    Text(
        strings.groupStatsHint,
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        color = colors.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Records(group: GroupDetail, stats: GroupStats) {
    if (stats.records.isEmpty()) return
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    SectionTitle(strings.records)
    val known = stats.records.mapNotNull { record ->
        val title = strings.record(record.kind)
        val person = group.members.find { it.id == record.member }
        if (title == null || person == null) null else Triple(record, title, person)
    }
    known.forEachIndexed { index, (record, title, person) ->
        Surface(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            shape = ListItemDefaults.segmentedShapes(index, known.size).shape,
            color = colors.surfaceBright,
        ) {
            Row(Modifier.padding(16.dp, 12.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Avatar(person.avatar, person.name, crown = person.crown)
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    val date = record.at?.let { ", " + formatDate(it, strings.languageTag) }.orEmpty()
                    Text(
                        strings.nameOrNone(person.name) + date,
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text("${record.value}", style = MaterialTheme.typography.headlineSmallEmphasized)
            }
        }
    }
}

/** One member against each of the others. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MemberSheet(group: GroupDetail, stats: GroupStats, person: Person, onDismiss: () -> Unit, onRemove: (() -> Unit)?) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    var removing by remember { mutableStateOf(false) }
    FullSheet(onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(person.avatar, person.name, size = 64.dp, crown = person.crown)
            Text(strings.nameOrNone(person.name), style = MaterialTheme.typography.headlineMediumEmphasized)
        }
        val played = stats.members.find { it.id == person.id }
        if (played == null) {
            Text(strings.neverTogether, style = MaterialTheme.typography.bodyLarge)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("${played.wins}/${played.games}", strings.winsInGroup, main = true, Modifier.weight(1f))
                    StatTile("${played.average}", strings.averageTile, main = false, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("${played.best}", strings.recordTile, main = false, Modifier.weight(1f))
                    StatTile("${played.yahtzees}", "Yahtzee", main = false, Modifier.weight(1f))
                }
            }
            val duels = stats.duels(person.id).mapNotNull { duel -> group.members.find { it.id == duel.other }?.let { duel to it } }
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                SectionTitle(strings.headToHead)
                duels.forEachIndexed { index, (duel, other) ->
                    Surface(
                        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                        shape = ListItemDefaults.segmentedShapes(index, duels.size).shape,
                        color = colors.surfaceBright,
                    ) {
                        Row(Modifier.padding(16.dp, 12.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                            Avatar(other.avatar, other.name, crown = other.crown)
                            Column(Modifier.weight(1f)) {
                                Text(strings.against(strings.nameOrNone(other.name)), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    strings.duel(duel.games, duel.games - duel.won - duel.lost),
                                    color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            Text(
                                "${duel.won} – ${duel.lost}",
                                color = if (duel.won > duel.lost) colors.tertiary else colors.onSurface,
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                            )
                        }
                    }
                }
            }
        }
        if (onRemove != null) BigButton(strings.removeFromGroup, danger = true) { removing = true }
    }
    if (removing && onRemove != null) {
        Confirm(strings.removeFromGroupQuestion(strings.nameOrNone(person.name)), strings.removeFromGroup, { removing = false }, onRemove)
    }
}

/** Opened by the link of a group. Who has no account signs in first, then comes back here. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun JoinGroupScreen(
    groups: Groups,
    invite: String,
    signedIn: Boolean,
    onProfile: () -> Unit,
    onJoined: (String) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val request = remember { Request() }
    var preview by remember(invite) { mutableStateOf<GroupPreview?>(null) }
    LaunchedEffect(invite) { request.run { preview = groups.preview(invite) } }

    Page(preview?.name ?: strings.groupInvite, onBack) {
        val found = preview
        if (found == null) {
            if (request.error == null) LoadingIndicator(Modifier.align(Alignment.CenterHorizontally).padding(24.dp))
            ErrorText(request.error)
            return@Page
        }
        Column(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(16.dp)) {
            Text(strings.invitedBy(found.members.map { it.name }.filter { it.isNotEmpty() }), style = MaterialTheme.typography.bodyLarge)
            Faces(found.members.map { it.name to it.avatar }, 48.dp)
            Text(strings.joinGroupHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))
        ErrorText(request.error)
        if (signedIn) {
            BigButton(strings.joinGroup, YatzoIcons.Group, enabled = !request.running) {
                scope.launch { request.run { onJoined(groups.join(invite).id) } }
            }
        } else {
            Text(strings.groupsSignIn, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp))
            BigButton(strings.signIn, YatzoIcons.Person, onClick = onProfile)
        }
    }
}

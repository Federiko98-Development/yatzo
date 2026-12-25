package it.federicoraponi.yatzo.ui.lobby

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.TurningShape
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.lobby.LobbyAction
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.lobby.Phase
import it.federicoraponi.yatzo.lobby.blindSheet
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet
import it.federicoraponi.yatzo.ui.BackButton
import it.federicoraponi.yatzo.ui.BigButton
import it.federicoraponi.yatzo.ui.BoxPicker
import it.federicoraponi.yatzo.ui.CategoryBadge
import it.federicoraponi.yatzo.ui.Cheer
import it.federicoraponi.yatzo.ui.CheerOverlay
import it.federicoraponi.yatzo.ui.Confirm
import it.federicoraponi.yatzo.ui.ContentWidth
import it.federicoraponi.yatzo.ui.FixSheet
import it.federicoraponi.yatzo.ui.FullSheet
import it.federicoraponi.yatzo.ui.LocalStrings
import it.federicoraponi.yatzo.ui.RollDiceButton
import it.federicoraponi.yatzo.ui.ScoreSheet
import it.federicoraponi.yatzo.ui.SecretDice
import it.federicoraponi.yatzo.ui.Sections
import it.federicoraponi.yatzo.ui.TotalCard
import it.federicoraponi.yatzo.ui.cheerFor
import it.federicoraponi.yatzo.ui.rememberDice
import kotlinx.coroutines.delay

/** How long the last move stays on screen, announcement included. */
private const val LAST_MOVE_TIME = 12_000L

/** Someone else's move, shown over the whole screen for a moment. */
private data class Announcement(val name: String, val avatar: Int, val move: Move, val correction: Boolean)

@Composable
internal fun LobbyGame(
    view: LobbyView,
    connected: Boolean,
    settings: SettingsStore,
    send: (LobbyAction) -> Boolean,
    onBack: () -> Unit,
    onLeave: () -> Unit,
) {
    val strings = LocalStrings.current
    val haptics = LocalHapticFeedback.current
    val scroll = rememberScrollState()
    val current = view.currentPlayer
    val mine = view.mine
    val myTurn = current?.mine == true

    /** Player and box being scored, and whether the host is standing in. */
    var editing by remember(view.turn) { mutableStateOf<Category?>(null) }
    var standingIn by remember(view.turn) { mutableStateOf(false) }
    var fixing by remember { mutableStateOf<Category?>(null) }
    var showLast by remember { mutableStateOf(true) }
    var reopened by remember { mutableIntStateOf(0) }
    var correcting by remember(view.last?.version) { mutableStateOf(false) }
    val dice = rememberDice(view.turn)
    var rolling by rememberSaveable { mutableStateOf(false) }
    var managing by remember { mutableStateOf(false) }
    var cheer by remember { mutableStateOf<Cheer?>(null) }
    var announcement by remember { mutableStateOf<Announcement?>(null) }
    // With more players on this phone, the sheet that its owner chose to open.
    var openSheet by remember(view.turn) { mutableStateOf(mine.singleOrNull()?.id) }

    // Tell apart what is new from what was already there when the screen opened.
    var seenVersion by remember { mutableIntStateOf(view.last?.version ?: 0) }
    var seenTurn by remember { mutableIntStateOf(view.turn) }
    LaunchedEffect(view.last?.version) {
        val last = view.last ?: return@LaunchedEffect
        if (last.version <= seenVersion) return@LaunchedEffect
        val correction = view.turn == seenTurn || last.before != null
        seenVersion = last.version
        seenTurn = view.turn
        val scorer = view.player(last.player) ?: return@LaunchedEffect
        // On my turn the card at the top is enough: do not cover the sheet.
        if (!last.canCorrect && (!myTurn || correction)) {
            announcement = Announcement(scorer.name, scorer.avatar, last.move, correction)
            scroll.animateScrollTo(0)
        }
    }
    // The last move goes away by itself: a badge on its player brings it back.
    LaunchedEffect(view.last?.version, view.contest != null, correcting, reopened) {
        showLast = true
        if (view.contest != null || correcting) return@LaunchedEffect
        delay(LAST_MOVE_TIME)
        showLast = false
    }
    // The game stops for a contest: show why, wherever the sheet was.
    LaunchedEffect(view.contest != null) {
        if (view.contest != null) scroll.animateScrollTo(0)
    }
    LaunchedEffect(view.turn, myTurn) {
        if (myTurn) {
            scroll.animateScrollTo(0)
            if (settings.value.vibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun play(sheet: Sheet, move: Move) {
        if (!send(LobbyAction("move", turn = view.turn, move = move))) return
        editing = null
        standingIn = false
        if (settings.value.vibration) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        sheet.play(move)?.let { cheer = cheerFor(sheet, it, strings) }
    }

    val canScore = connected && view.contest == null && view.phase == Phase.Playing
    Box(Modifier.fillMaxSize()) {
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BackButton(onBack)
                    Text(
                        if (view.phase == Phase.Playing) strings.round(view.round) else strings.lobby(view.code),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (settings.value.hasDice && view.phase == Phase.Playing && mine.isNotEmpty()) {
                        RollDiceButton { rolling = true }
                    }
                }
                PlayerStrip(view, badge = !showLast, onBadge = { reopened++ }) { managing = true }
                if (view.phase == Phase.Playing) {
                    TurnCard(view, connected, { standingIn = true }) { send(LobbyAction("skip", turn = view.turn)) }
                } else {
                    FinishedCard(view, connected) { send(LobbyAction("reveal")) }
                }
                AnimatedVisibility(showLast && view.last != null) {
                    LastMoveCard(view, connected, send) { correcting = true }
                }

                val shown = mine.find { it.id == openSheet }
                if (shown != null) {
                    val sheet = view.sheet(shown)
                    Column {
                        TotalCard(sheet, note = shown.name.takeIf { mine.size > 1 })
                        val pick: ((Category) -> Unit)? =
                            if (canScore && shown.id == view.current) ({ editing = it }) else null
                        val canFix = connected && view.contest == null
                        Sections(sheet, wide, pick, onFix = if (canFix) ({ fixing = it }) else null)
                    }
                    if (mine.size > 1) {
                        TextButton({ openSheet = null }, Modifier.align(Alignment.CenterHorizontally)) {
                            Text(strings.hideSheet)
                        }
                    }
                } else if (mine.isNotEmpty()) {
                    PassThePhone(view) { openSheet = it }
                }
                Spacer(Modifier.height(80.dp)) // room for the reactions
            }
        }
        if (rolling) SecretDice(dice, settings, show = false) { rolling = false }
        AnnouncementOverlay(announcement) { announcement = null }
        CheerOverlay(cheer) { cheer = null }
    }

    val box = editing
    if (current != null && box != null && canScore && !standingIn) {
        val sheet = view.sheet(current)
        ScoreSheet(sheet, box, onDismiss = { editing = null }) { play(sheet, it) }
    }
    val used = view.standInUsed
    if (current != null && used != null && standingIn && canScore) {
        FullSheet({ standingIn = false }) {
            BoxPicker(strings.standInHint(current.name), blindSheet(view.options, used), Category.entries - used.toSet(), null) { move ->
                if (send(LobbyAction("move", turn = view.turn, move = move))) standingIn = false
            }
        }
    }
    val last = view.last
    val scorer = last?.let { view.player(it.player) }
    if (correcting && last?.canCorrect == true && scorer != null) {
        fun correct(move: Move) {
            if (send(LobbyAction("correct", version = last.version, move = move))) correcting = false
        }
        val used = last.used
        if (used == null) {
            FixSheet(view.sheet(scorer), last.move.category, onDismiss = { correcting = false }, onFix = ::correct)
        } else {
            FullSheet({ correcting = false }) {
                BoxPicker(
                    strings.fixTitle(strings.name(last.move.category), last.move.value),
                    blindSheet(view.options, used),
                    Category.entries - used.toSet(),
                    last.move.category,
                    ::correct,
                )
            }
        }
    }
    val wrongBox = fixing
    val fixed = mine.find { it.id == openSheet }
    if (wrongBox != null && fixed != null && view.contest == null && view.sheet(fixed).isUsed(wrongBox)) {
        FixSheet(view.sheet(fixed), wrongBox, onDismiss = { fixing = null }) { move ->
            if (send(LobbyAction("fix", player = fixed.id, box = wrongBox, move = move))) fixing = null
        }
    }
    if (managing) ManageSheet(view, send, { managing = false }, onLeave)
}

/** Everyone in turn order: the current player stands out, who is away is dimmed. */
@Composable
private fun PlayerStrip(view: LobbyView, badge: Boolean, onBadge: () -> Unit, onClick: () -> Unit) {
    val strings = LocalStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = strings.players(view.players.size), onClick = onClick)
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (player in view.players.filterNot { it.removed }) {
            val active = player.id == view.current
            Column(
                Modifier
                    .background(
                        if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                        MaterialTheme.shapes.large,
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .widthIn(min = 52.dp, max = 88.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val last = view.last?.takeIf { badge && it.player == player.id }
                // No ripple: its bounds would cut the badge, and the card shows up anyway.
                val reopen = if (last == null) Modifier else Modifier.clickable(
                    interactionSource = null,
                    indication = null,
                    onClickLabel = strings.showMove,
                    role = Role.Button,
                    onClick = onBadge,
                )
                BadgedBox(
                    { if (last != null) MoveBadge(last.move) },
                    reopen.padding(horizontal = 6.dp, vertical = 2.dp),
                ) { Avatar(player.avatar, player.name, dimmed = !player.online) }
                Text(player.name, maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** Value of the last move, on the avatar of who made it. */
@Composable
private fun MoveBadge(move: Move) {
    val strings = LocalStrings.current
    Badge(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
        Text(
            "${move.value}",
            Modifier.padding(horizontal = 2.dp).semantics {
                contentDescription = "${strings.name(move.category)}, ${move.value}"
            },
            style = MaterialTheme.typography.labelLargeEmphasized,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatusCard(container: Color, content: Color, body: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(container, content),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp).semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = body,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TurnCard(view: LobbyView, connected: Boolean, onStandIn: () -> Unit, onSkip: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val current = view.currentPlayer ?: return
    val alone = current.mine && view.mine.size == 1
    var skipping by remember(view.turn) { mutableStateOf(false) }
    StatusCard(
        if (current.mine) colors.tertiaryContainer else colors.surfaceBright,
        if (current.mine) colors.onTertiaryContainer else colors.onSurface,
    ) {
        Text(
            if (alone) strings.yourTurn else strings.turnOf(current.name),
            style = MaterialTheme.typography.headlineSmallEmphasized,
        )
        if (!current.online) Text(strings.offline)
        if (view.host && !current.mine) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (view.standInUsed != null) {
                    Button(onStandIn, enabled = connected && view.contest == null) { Text(strings.scoreFor(current.name)) }
                }
                FilledTonalButton({ skipping = true }, enabled = connected && view.contest == null) {
                    Text(strings.skipTurn)
                }
            }
        }
    }
    if (skipping) Confirm(strings.skipQuestion(current.name), strings.skipTurn, { skipping = false }, onSkip)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FinishedCard(view: LobbyView, connected: Boolean, onReveal: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    StatusCard(colors.tertiaryContainer, colors.onTertiaryContainer) {
        Text(strings.allDone, style = MaterialTheme.typography.headlineSmallEmphasized)
        if (view.host) {
            BigButton(strings.reveal, YatzoIcons.Trophy, enabled = connected && view.contest == null, onClick = onReveal)
        } else {
            Text(strings.waitingReveal(view.hostPlayer?.name ?: strings.host))
        }
    }
}

/** The last move stays here, open to contests and corrections, until the next one. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LastMoveCard(view: LobbyView, connected: Boolean, send: (LobbyAction) -> Boolean, onCorrect: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val last = view.last ?: return
    val player = view.player(last.player) ?: return
    val contest = view.contest
    StatusCard(
        if (contest != null) colors.errorContainer else colors.surfaceBright,
        if (contest != null) colors.onErrorContainer else colors.onSurface,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(player.avatar, player.name)
            Column(Modifier.weight(1f)) {
                val before = last.before
                Text(
                    if (before == null) strings.scored(player.name) else strings.corrected(player.name),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(strings.name(last.move.category), style = MaterialTheme.typography.titleMediumEmphasized)
                if (last.move.extraYahtzee != 0) Text(strings.extraBonus, style = MaterialTheme.typography.labelLarge)
                if (before != null) {
                    Text(strings.wasBefore(strings.name(before.category), before.value), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text("${last.move.value}", style = MaterialTheme.typography.displaySmallEmphasized)
        }
        if (contest != null) {
            Text(strings.contestedBy(contest.by), style = MaterialTheme.typography.titleMediumEmphasized)
            Text(strings.contestPause)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (contest?.canAnswer == true) {
                Button({ send(LobbyAction("contest.confirm")) }, enabled = connected) { Text(strings.confirmMove) }
            }
            if (last.canCorrect) FilledTonalButton(onCorrect, enabled = connected) { Text(strings.correct) }
            if (last.canContest) {
                FilledTonalButton({ send(LobbyAction("contest", version = last.version)) }, enabled = connected) {
                    Text(strings.contest)
                }
            }
        }
    }
}

/** Several players share this phone: a sheet opens only when its owner asks. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PassThePhone(view: LobbyView, onOpen: (String) -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val current = view.currentPlayer?.takeIf { it.mine }
    if (current != null) {
        StatusCard(colors.primaryContainer, colors.onPrimaryContainer) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(current.avatar, current.name, size = 64.dp)
                Text(strings.passTo(current.name), style = MaterialTheme.typography.headlineSmallEmphasized)
            }
            BigButton(strings.iAm(current.name)) { onOpen(current.id) }
        }
    }
    for (player in view.mine) {
        if (player.id != current?.id) {
            BigButton(strings.seeSheet(player.name), main = false) { onOpen(player.id) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ManageSheet(view: LobbyView, send: (LobbyAction) -> Boolean, onDismiss: () -> Unit, onLeave: () -> Unit) {
    val strings = LocalStrings.current
    val players = view.players.filterNot { it.removed }
    var removing by remember { mutableStateOf<String?>(null) }
    FullSheet(onDismiss) {
        Text(strings.players(players.size), style = MaterialTheme.typography.headlineSmallEmphasized)
        Text(strings.turnOrderHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            players.forEachIndexed { index, player ->
                PlayerItem(view, player, index, players.size) {
                    if (view.host && !player.mine) {
                        IconButton({ removing = player.id }) { Icon(YatzoIcons.Close, strings.remove(player.name)) }
                    }
                }
            }
        }
        if (view.spectators.isNotEmpty()) Text(strings.spectators(view.spectators.joinToString()))
        LeaveButton(onLeave, Modifier.align(Alignment.CenterHorizontally))
    }
    removing?.let { id ->
        val name = view.player(id)?.name ?: return@let
        Confirm(strings.removeQuestion(name), strings.remove(name), { removing = null }) {
            send(LobbyAction("player.remove", player = id))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnnouncementOverlay(announcement: Announcement?, onDone: () -> Unit) {
    val strings = LocalStrings.current
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    var shown by remember { mutableStateOf(announcement) }
    LaunchedEffect(announcement) {
        if (announcement == null) return@LaunchedEffect
        shown = announcement
        delay(4_000)
        onDone()
    }
    AnimatedVisibility(
        announcement != null,
        enter = scaleIn(motion.slowSpatialSpec(), initialScale = 0.8f) + fadeIn(motion.fastEffectsSpec()),
        exit = scaleOut(motion.defaultSpatialSpec(), targetScale = 0.9f) + fadeOut(motion.fastEffectsSpec()),
    ) {
        val item = announcement ?: shown ?: return@AnimatedVisibility
        Column(
            Modifier
                .fillMaxSize()
                .background(colors.primaryContainer)
                .clickable(onClick = onDone)
                .padding(24.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Avatar(item.avatar, item.name, size = 88.dp)
            Text(
                if (item.correction) strings.corrected(item.name) else strings.scored(item.name),
                color = colors.onPrimaryContainer,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineMedium,
            )
            TurningShape(240.dp, colors.primary) {
                Text(
                    "${item.move.value}",
                    color = colors.onPrimary,
                    style = MaterialTheme.typography.displayLargeEmphasized,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                CategoryBadge(item.move.category, filled = true)
                Text(
                    strings.name(item.move.category),
                    color = colors.onPrimaryContainer,
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                )
            }
            if (item.move.extraYahtzee != 0) {
                Text(strings.extraBonus, color = colors.onPrimaryContainer, style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

package it.federicoraponi.yatzo.ui.lobby

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.lobby.LastMove
import it.federicoraponi.yatzo.lobby.LobbyAction
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.lobby.Phase
import it.federicoraponi.yatzo.lobby.blindSheet
import it.federicoraponi.yatzo.medal.PlayerCard
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet
import it.federicoraponi.yatzo.ui.BackButton
import it.federicoraponi.yatzo.ui.BigButton
import it.federicoraponi.yatzo.ui.BoxPicker
import it.federicoraponi.yatzo.ui.Cheer
import it.federicoraponi.yatzo.ui.CheerOthers
import it.federicoraponi.yatzo.ui.CheerOverlay
import it.federicoraponi.yatzo.ui.Confirm
import it.federicoraponi.yatzo.ui.ContentWidth
import it.federicoraponi.yatzo.ui.DiceHelp
import it.federicoraponi.yatzo.ui.DiceHelpButton
import it.federicoraponi.yatzo.ui.FixSheet
import it.federicoraponi.yatzo.ui.FullSheet
import it.federicoraponi.yatzo.ui.GridButton
import it.federicoraponi.yatzo.ui.GuideButton
import it.federicoraponi.yatzo.ui.GuideSheet
import it.federicoraponi.yatzo.ui.LocalStrings
import it.federicoraponi.yatzo.ui.RollDiceButton
import it.federicoraponi.yatzo.ui.ScoreSheet
import it.federicoraponi.yatzo.ui.SecretDice
import it.federicoraponi.yatzo.ui.SheetView
import it.federicoraponi.yatzo.ui.cheerFor
import it.federicoraponi.yatzo.ui.rememberDice
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long the toast with someone else's move stays, unless accessibility settings ask for more. */
private const val TOAST_TIME = 5_000L

@Composable
internal fun LobbyGame(
    view: LobbyView,
    connected: Boolean,
    settings: SettingsStore,
    card: suspend (String) -> PlayerCard,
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
    var toast by remember { mutableStateOf(false) }
    // A newer move closes it, so that nobody contests the wrong one.
    var reviewing by remember(view.last?.version) { mutableStateOf(false) }
    var correcting by remember(view.last?.version) { mutableStateOf(false) }
    val dice = rememberDice(view.turn)
    var rolling by rememberSaveable { mutableStateOf(false) }
    var managing by remember { mutableStateOf(false) }
    var dock by remember { mutableIntStateOf(0) }
    var reading by remember { mutableStateOf(false) }
    /** The player whose card is open. */
    var opened by remember { mutableStateOf<String?>(null) }
    var asking by remember(view.turn) { mutableStateOf(false) }
    var cheer by remember { mutableStateOf<Cheer?>(null) }
    // With more players on this phone, the sheet that its owner chose to open.
    var openSheet by remember(view.turn) { mutableStateOf(mine.singleOrNull()?.id) }

    // Only what is new gets a toast, not what was already there when the screen opened.
    var seenVersion by remember { mutableIntStateOf(view.last?.version ?: 0) }
    var seenTurn by remember { mutableIntStateOf(view.turn) }
    var correction by remember { mutableStateOf(false) }
    val accessibility = LocalAccessibilityManager.current
    suspend fun toastTime() = delay(
        accessibility?.calculateRecommendedTimeoutMillis(TOAST_TIME, containsText = true, containsControls = true)
            ?: TOAST_TIME,
    )
    LaunchedEffect(view.last?.version) {
        toast = false
        val last = view.last ?: return@LaunchedEffect
        if (last.version <= seenVersion) return@LaunchedEffect
        seenVersion = last.version
        correction = view.turn == seenTurn || last.before != null // a correction does not pass the turn
        seenTurn = view.turn
        if (last.canCorrect) return@LaunchedEffect // it was made here
        toast = true
        toastTime()
        toast = false
    }
    // The game stops for a contest: show why, wherever the sheet was.
    LaunchedEffect(view.contest != null) {
        if (view.contest != null) scroll.animateScrollTo(0)
    }
    // The page stays where it is: the toast says it wherever the sheet was.
    var turnToast by remember { mutableStateOf(false) }
    var turnText by remember { mutableStateOf("") }
    LaunchedEffect(view.turn, myTurn) {
        turnToast = false
        if (!myTurn) return@LaunchedEffect
        if (settings.value.vibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        turnText = if (mine.size == 1) strings.yourTurn else strings.turnOf(current.name)
        turnToast = true
        toastTime()
        turnToast = false
    }
    val scope = rememberCoroutineScope()
    // The card of the turn changes height: below it the page must not jump.
    val keepSheetStill = remember {
        var height = 0
        { size: IntSize ->
            if (height > 0 && scroll.value > size.height) scroll.dispatchRawDelta((size.height - height).toFloat())
            height = size.height
        }
    }

    fun play(sheet: Sheet, move: Move) {
        if (!send(LobbyAction("move", turn = view.turn, move = move))) return
        editing = null
        asking = false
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
                    GuideButton { reading = true }
                    if (mine.isNotEmpty()) GridButton(settings, wide)
                    if (settings.value.hasDice && !view.digital && view.phase == Phase.Playing && mine.isNotEmpty()) {
                        RollDiceButton { rolling = true }
                    }
                }
                PlayerStrip(view, onReview = { reviewing = true }, onOpen = { opened = it }) { managing = true }
                Box(Modifier.onSizeChanged(keepSheetStill)) {
                    if (view.phase == Phase.Playing) {
                        AbsentCard(view, connected, { standingIn = true }, send)
                    } else {
                        FinishedCard(view, connected) { send(LobbyAction("reveal")) }
                    }
                }
                AnimatedVisibility(view.contest != null) {
                    ContestCard(view, connected, send) { correcting = true }
                }

                val shown = mine.find { it.id == openSheet }
                if (shown != null) {
                    // Always there, so that the sheet does not move when the turn passes.
                    if (view.options.diceHelp && !view.digital && view.phase == Phase.Playing) {
                        Row(Modifier.fillMaxWidth(), Arrangement.Center) {
                            DiceHelpButton(enabled = canScore && shown.id == view.current) { asking = true }
                        }
                    }
                    val sheet = view.sheet(shown)
                    val pick: ((Category) -> Unit)? =
                        when {
                            !canScore || shown.id != view.current -> null
                            !view.digital -> ({ editing = it })
                            (view.table?.number ?: 0) > 0 -> ({ asking = true })
                            else -> null
                        }
                    val fix: ((Category) -> Unit)? =
                        if (connected && view.contest == null && !view.digital) ({ fixing = it }) else null
                    SheetView(sheet, wide, note = shown.name.takeIf { mine.size > 1 }, secret = true, pick, fix)
                    if (mine.size > 1) {
                        TextButton({ openSheet = null }, Modifier.align(Alignment.CenterHorizontally)) {
                            Text(strings.hideSheet)
                        }
                    }
                } else if (mine.isNotEmpty()) {
                    PassThePhone(view) { openSheet = it }
                }
                AbandonButton(view, connected, onLeave, Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(24.dp + with(LocalDensity.current) { dock.toDp() }))
            }
        }
        if (rolling) SecretDice(dice, settings) { rolling = false }
        Column(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(horizontal = 12.dp)) {
            // In a digital game the dice already say whose turn it is.
            TurnToast(turnText, view.turn, turnToast && view.contest == null && !view.digital, { turnToast = false }) {
                turnToast = false
                scope.launch { scroll.animateScrollTo(0) }
            }
            MoveToast(view, toast && view.contest == null, correction, connected, send) { toast = false }
            val table = view.table
            if (table != null) {
                DiceDock(
                    view, table, connected, settings.value.vibration, send,
                    Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp).onSizeChanged { dock = it.height },
                ) { asking = true }
            } else {
                dock = 0
            }
        }
        CheerOthers(view) { cheer = it }
        CheerOverlay(cheer) { cheer = null }
    }

    val box = editing
    if (current != null && box != null && canScore && !standingIn) {
        val sheet = view.sheet(current)
        ScoreSheet(sheet, box, onDismiss = { editing = null }) { play(sheet, it) }
    }
    if (current != null && asking && canScore) {
        val sheet = view.sheet(current)
        val table = view.table
        if (table == null) {
            DiceHelp(sheet, dice.result, onDismiss = { asking = false }) { play(sheet, it) }
        } else if (table.number > 0) {
            DiceHelp(sheet, table.dice, table.set, { asking = false }) { play(sheet, it) }
        }
    }
    if (reading) GuideSheet(view.options) { reading = false }
    val used = view.standInUsed
    if (current != null && used != null && standingIn && canScore) {
        FullSheet({ standingIn = false }) {
            BoxPicker(strings.standInHint(current.name), blindSheet(view.options, used), Category.entries - used.toSet(), null) { move ->
                if (send(LobbyAction("move", turn = view.turn, move = move))) standingIn = false
            }
        }
    }
    if (reviewing && view.contest == null) {
        ReviewSheet(view, connected, send, { reviewing = false }, { reviewing = false; opened = it }) {
            reviewing = false
            correcting = true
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
    if (managing) ManageSheet(view, connected, send, { managing = false }, { opened = it }, onLeave)
    opened?.let(view::player)?.let { player ->
        PlayerSheet(player, card, { opened = null }) {
            if (!managing) {
                BigButton(strings.allPlayers, main = false) {
                    opened = null
                    managing = true
                }
            }
        }
    }
}

/**
 * Everyone in turn order: the current player stands out, who is away is dimmed.
 * Who made the last move has a badge, and a tap there opens it. On the others
 * it opens their card, or the list of the players for who has none.
 */
@Composable
private fun PlayerStrip(view: LobbyView, onReview: () -> Unit, onOpen: (String) -> Unit, onClick: () -> Unit) {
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
            val last = view.last?.takeIf { it.player == player.id }
            val tap = when {
                last == null && !player.card -> Modifier
                last == null -> Modifier.clickable(onClickLabel = strings.cardOf(player.name), role = Role.Button) { onOpen(player.id) }
                else -> Modifier
                    .clickable(onClickLabel = strings.showMove, role = Role.Button, onClick = onReview)
                    .semantics { contentDescription = "${player.name}, ${strings.name(last.move.category)}, ${last.move.value}" }
            }
            Column(
                Modifier
                    .clip(MaterialTheme.shapes.large)
                    .background(if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                    .semantics { if (active) stateDescription = strings.turnOf(player.name) }
                    .then(tap)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .widthIn(min = 72.dp, max = 100.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // The badge stays inside: the rounded tile would cut what sticks out.
                Box(Modifier.width(72.dp), Alignment.BottomCenter) {
                    Avatar(player.avatar, player.name, Modifier.padding(top = 6.dp, bottom = 2.dp), dimmed = !player.online, crown = player.crown, streak = player.streak, lively = active)
                    if (last != null) MoveBadge(last.move, Modifier.align(Alignment.TopEnd))
                }
                Text(player.name, maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** Value of the last move, on the avatar of who made it, which also says it aloud. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MoveBadge(move: Move, modifier: Modifier = Modifier) {
    Badge(
        modifier.clearAndSetSemantics {},
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Text("${move.value}", Modifier.padding(horizontal = 2.dp), style = MaterialTheme.typography.labelLargeEmphasized)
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

/** The game waits for someone who is not connected: only then the turn needs more than the strip of the players. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AbsentCard(view: LobbyView, connected: Boolean, onStandIn: () -> Unit, send: (LobbyAction) -> Boolean) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val current = view.currentPlayer?.takeUnless { it.mine || it.online } ?: return
    StatusCard(colors.surfaceBright, colors.onSurface) {
        Text(strings.turnOf(current.name), style = MaterialTheme.typography.headlineSmallEmphasized)
        Text(strings.offline)
        if (view.host) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (view.standInUsed != null) {
                    Button(onStandIn, enabled = connected && view.contest == null) { Text(strings.scoreFor(current.name)) }
                }
                SkipButton(view, connected, send)
            }
        }
    }
}

/** For the host, when the turn is of someone on another device. */
@Composable
private fun SkipButton(view: LobbyView, connected: Boolean, send: (LobbyAction) -> Boolean) {
    val strings = LocalStrings.current
    val current = view.currentPlayer?.takeUnless { it.mine } ?: return
    var skipping by remember(view.turn) { mutableStateOf(false) }
    FilledTonalButton({ skipping = true }, enabled = connected && view.contest == null) { Text(strings.skipTurn) }
    if (skipping) {
        Confirm(strings.skipQuestion(current.name), strings.skipTurn, { skipping = false }) {
            send(LobbyAction("skip", turn = view.turn))
        }
    }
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

/** A message for a moment over the bottom of the screen. A swipe takes it away. A new [id] is a new message. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Toast(
    shown: Boolean,
    id: Int,
    color: Color,
    content: Color,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    row: @Composable RowScope.() -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        shown,
        Modifier.widthIn(max = ContentWidth),
        enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.fastEffectsSpec()),
        exit = slideOutVertically(motion.fastSpatialSpec()) { it } + fadeOut(motion.fastEffectsSpec()),
    ) {
        key(id) {
            SwipeToDismissBox(
                rememberSwipeToDismissBoxState(),
                backgroundContent = {},
                Modifier.padding(bottom = 12.dp),
                onDismiss = { onDismiss() },
            ) {
                Surface(
                    Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                    shape = MaterialTheme.shapes.extraLarge,
                    color = color,
                    contentColor = content,
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = row,
                    )
                }
            }
        }
    }
}

/** It is the turn of someone on this phone. A tap goes to the top of the page. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TurnToast(text: String, turn: Int, shown: Boolean, onDismiss: () -> Unit, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Toast(shown, turn, colors.tertiaryContainer, colors.onTertiaryContainer, onDismiss, Modifier.clickable(onClick = onClick)) {
        Icon(YatzoIcons.Die, null)
        Text(text, style = MaterialTheme.typography.titleLargeEmphasized)
    }
}

/** Someone else's move. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MoveToast(
    view: LobbyView,
    shown: Boolean,
    correction: Boolean,
    connected: Boolean,
    send: (LobbyAction) -> Boolean,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val last = view.last ?: return
    val player = view.player(last.player) ?: return
    Toast(shown, last.version, colors.inverseSurface, colors.inverseOnSurface, onDismiss) {
        Avatar(player.avatar, player.name, crown = player.crown, streak = player.streak)
        MoveText(player.name, last, Modifier.weight(1f), correction)
        Text("${last.move.value}", style = MaterialTheme.typography.headlineMediumEmphasized)
        if (last.canContest) {
            TextButton(
                { send(LobbyAction("contest", version = last.version)) },
                enabled = connected,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.inversePrimary),
            ) { Text(strings.contest(last.contestsLeft)) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MoveText(name: String, last: LastMove, modifier: Modifier, correction: Boolean = last.before != null) {
    val strings = LocalStrings.current
    val before = last.before
    Column(modifier) {
        Text(if (correction) strings.corrected(name) else strings.scored(name), style = MaterialTheme.typography.bodyMedium)
        Text(strings.name(last.move.category), style = MaterialTheme.typography.titleMediumEmphasized)
        if (last.move.extraYahtzee != 0) Text(strings.extraBonus, style = MaterialTheme.typography.labelLarge)
        if (before != null) {
            Text(strings.wasBefore(strings.name(before.category), before.value), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MoveRow(view: LobbyView, last: LastMove) {
    val player = view.player(last.player) ?: return
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(player.avatar, player.name, crown = player.crown, streak = player.streak)
        MoveText(player.name, last, Modifier.weight(1f))
        Text("${last.move.value}", style = MaterialTheme.typography.displaySmallEmphasized)
    }
}

/** The last move, opened from its player: to contest it, or to correct it when it is one's own. */
@Composable
private fun ReviewSheet(
    view: LobbyView,
    connected: Boolean,
    send: (LobbyAction) -> Boolean,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
    onCorrect: () -> Unit,
) {
    val strings = LocalStrings.current
    val last = view.last ?: return
    val player = view.player(last.player)
    FullSheet(onDismiss) {
        MoveRow(view, last)
        if (last.canCorrect) BigButton(strings.correct, enabled = connected, onClick = onCorrect)
        if (last.canContest) {
            BigButton(strings.contest(last.contestsLeft), enabled = connected) {
                if (send(LobbyAction("contest", version = last.version))) onDismiss()
            }
        }
        if (player?.card == true) BigButton(strings.cardOf(player.name), YatzoIcons.Person, main = false) { onOpen(player.id) }
    }
}

/** The game is paused until the contested move is confirmed or corrected. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ContestCard(view: LobbyView, connected: Boolean, send: (LobbyAction) -> Boolean, onCorrect: () -> Unit) {
    val strings = LocalStrings.current
    val last = view.last ?: return
    val contest = view.contest ?: return
    StatusCard(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer) {
        MoveRow(view, last)
        Text(strings.contestedBy(contest.by), style = MaterialTheme.typography.titleMediumEmphasized)
        Text(strings.contestPause)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (contest.canAnswer) {
                Button({ send(LobbyAction("contest.confirm")) }, enabled = connected) { Text(strings.confirmMove) }
            }
            if (last.canCorrect) FilledTonalButton(onCorrect, enabled = connected) { Text(strings.correct) }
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
                Avatar(current.avatar, current.name, size = 64.dp, crown = current.crown, streak = current.streak, lively = true)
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
private fun ManageSheet(
    view: LobbyView,
    connected: Boolean,
    send: (LobbyAction) -> Boolean,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
    onLeave: () -> Unit,
) {
    val strings = LocalStrings.current
    val players = view.players.filterNot { it.removed }
    var removing by remember { mutableStateOf<String?>(null) }
    FullSheet(onDismiss) {
        Text(strings.players(players.size), style = MaterialTheme.typography.headlineSmallEmphasized)
        Text(strings.turnOrderHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            players.forEachIndexed { index, player ->
                PlayerItem(view, player, index, players.size, { onOpen(player.id) }) {
                    if (view.host && !player.mine) {
                        IconButton({ removing = player.id }) { Icon(YatzoIcons.Close, strings.remove(player.name)) }
                    }
                }
            }
        }
        if (view.spectators.isNotEmpty()) Text(strings.spectators(view.spectators.joinToString()))
        if (view.host && view.phase == Phase.Playing) {
            view.currentPlayer?.takeUnless { it.mine }?.let { current ->
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(strings.turnOf(current.name), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    SkipButton(view, connected, send)
                }
            }
        }
        AbandonButton(view, connected, onLeave, Modifier.align(Alignment.CenterHorizontally))
    }
    removing?.let { id ->
        val name = view.player(id)?.name ?: return@let
        Confirm(strings.removeQuestion(name), strings.remove(name), { removing = null }) {
            send(LobbyAction("player.remove", player = id))
        }
    }
}

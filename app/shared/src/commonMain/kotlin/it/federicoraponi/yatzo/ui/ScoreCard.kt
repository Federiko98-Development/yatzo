package it.federicoraponi.yatzo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.BoxBadge
import it.federicoraponi.yatzo.designsystem.Confetti
import it.federicoraponi.yatzo.designsystem.GoldInk
import it.federicoraponi.yatzo.designsystem.LocalGoldTheme
import it.federicoraponi.yatzo.designsystem.TurningShape
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.designsystem.goldPlate
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.lobby.LobbyPlayer
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.Sheet
import it.federicoraponi.yatzo.rules.UPPER_BONUS
import it.federicoraponi.yatzo.rules.UPPER_BONUS_THRESHOLD
import it.federicoraponi.yatzo.rules.YAHTZEE_BONUS
import it.federicoraponi.yatzo.rules.YAHTZEE_VALUE
import kotlinx.coroutines.delay

/** [player] is set when someone else made the move: the others see who, not the points. */
data class Cheer(val title: String, val points: Int, val player: LobbyPlayer? = null)

/** What to celebrate after a move, if anything. */
fun cheerFor(before: Sheet, after: Sheet, strings: Strings): Cheer? {
    val scored = after.moves.last()
    return when {
        scored.category == Category.Yahtzee && scored.value > 0 -> Cheer(strings.yahtzeeCheer, YAHTZEE_VALUE)
        scored.extraYahtzee != 0 && after.earnsYahtzeeBonus -> Cheer(strings.yahtzeeCheer, YAHTZEE_BONUS)
        after.score.upperBonus > before.score.upperBonus -> Cheer(strings.bonusCheer, UPPER_BONUS)
        else -> null
    }
}

/** True when the person prefers the sheet as a grid. */
val LocalGridSheet = staticCompositionLocalOf { false }

/** Very large texts do not fit in half a screen: the list stays. */
@Composable
private fun gridFits() = LocalDensity.current.fontScale <= 1.3f

/** Switches between the list and the grid, where both are possible. */
@Composable
fun GridButton(settings: SettingsStore, wide: Boolean) {
    if (wide || !gridFits()) return
    val strings = LocalStrings.current
    val grid = settings.value.grid
    IconButton({ settings.update { copy(grid = !grid) } }) {
        Icon(if (grid) YatzoIcons.List else YatzoIcons.Grid, if (grid) strings.showList else strings.showGrid)
    }
}

/**
 * The total and all the boxes. [onPick] scores a free box, [onFix] corrects a used one. With [secret]
 * the total shows only while the eye is held down: the phone may lie on the table.
 */
@Composable
fun SheetView(
    sheet: Sheet,
    wide: Boolean = false,
    note: String? = null,
    secret: Boolean = false,
    onPick: ((Category) -> Unit)? = null,
    onFix: ((Category) -> Unit)? = null,
) {
    var peeking by remember { mutableStateOf(false) }
    val hidden = secret && !peeking
    val eye: (@Composable () -> Unit)? = if (secret) ({ PeekButton(peeking) { peeking = it } }) else null
    if (!wide && LocalGridSheet.current && gridFits()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SmallTotalCard(sheet, note, hidden, eye)
            Grid(sheet, hidden, onPick, onFix)
        }
    } else {
        Column {
            TotalCard(sheet, note, hidden, eye)
            Sections(sheet, wide, onPick, onFix)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TotalSurface(sheet: Sheet, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val gold = LocalGoldTheme.current
    val shape = MaterialTheme.shapes.extraLargeIncreased
    Card(
        Modifier.fillMaxWidth().then(if (gold) Modifier.goldPlate(shape, sheet.moves.size) else Modifier),
        shape = shape,
        colors = when {
            gold -> CardDefaults.cardColors(Color.Transparent, GoldInk)
            sheet.score.complete -> CardDefaults.cardColors(colors.tertiaryContainer, colors.onTertiaryContainer)
            else -> CardDefaults.cardColors(colors.primaryContainer, colors.onPrimaryContainer)
        },
        content = content,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TotalText(sheet: Sheet, hidden: Boolean, style: TextStyle) {
    val strings = LocalStrings.current
    val total by animateIntAsState(sheet.score.total, MaterialTheme.motionScheme.slowEffectsSpec())
    Text(
        if (hidden) HIDDEN else "$total",
        Modifier.semantics { contentDescription = if (hidden) strings.scoreHidden else "${sheet.score.total}" },
        style = style,
    )
}

/** The total in one line, above the grid: the upper bonus has its own box there. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SmallTotalCard(sheet: Sheet, note: String?, hidden: Boolean, eye: (@Composable () -> Unit)?) {
    val strings = LocalStrings.current
    val score = sheet.score
    TotalSurface(sheet) {
        Row(
            Modifier.padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp).heightIn(min = 64.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (score.complete) strings.gameOver else strings.total,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium)
                if (score.yahtzeeBonus > 0) {
                    Text(
                        "${strings.yahtzeeBonus} ${if (hidden) HIDDEN else "+${score.yahtzeeBonus}"}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            TotalText(sheet, hidden, MaterialTheme.typography.displaySmallEmphasized)
            eye?.invoke()
        }
    }
}

/** The boxes as on the paper sheet: upper section on the left, lower on the right. */
@Composable
private fun Grid(sheet: Sheet, hidden: Boolean, onPick: ((Category) -> Unit)?, onFix: ((Category) -> Unit)?) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (column in listOf(Category.upper, Category.lower)) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                column.forEachIndexed { index, category ->
                    // Seven rows on both sides: the last one on the left is the bonus.
                    GridBox(sheet, category, gridShape(index), onPick, onFix)
                }
                if (column == Category.upper) BonusBox(sheet, hidden, gridShape(GRID_ROWS - 1))
            }
        }
    }
}

private val GRID_ROWS = Category.lower.size
private val GridBoxHeight = 54.dp

private fun gridShape(row: Int): Shape {
    val top = if (row == 0) 20.dp else 4.dp
    val bottom = if (row == GRID_ROWS - 1) 20.dp else 4.dp
    return RoundedCornerShape(top, top, bottom, bottom)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GridBox(
    sheet: Sheet,
    category: Category,
    shape: Shape,
    onPick: ((Category) -> Unit)?,
    onFix: ((Category) -> Unit)?,
) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val move = sheet[category]
    val onClick = if (move == null) onPick else onFix
    Surface(
        onClick = { onClick?.invoke(category) },
        modifier = Modifier.semantics {
            contentDescription = "${strings.name(category)}, ${move?.value ?: strings.free}"
            if (move != null && onFix != null) stateDescription = strings.tapToFix
        },
        enabled = onClick != null,
        shape = shape,
        color = if (move == null) colors.surfaceBright else colors.surfaceContainerHighest,
        contentColor = colors.onSurface,
    ) {
        Row(
            Modifier.fillMaxWidth().height(GridBoxHeight).padding(start = 8.dp, end = 12.dp).clearAndSetSemantics {},
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            CategoryBadge(category, filled = move != null, size = 36.dp)
            Text(
                strings.name(category),
                Modifier.weight(1f),
                overflow = TextOverflow.Ellipsis,
                maxLines = 2,
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                move?.value?.toString() ?: "–",
                color = if (move == null) colors.onSurfaceVariant else colors.primary,
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BonusBox(sheet: Sheet, hidden: Boolean, shape: Shape) {
    val strings = LocalStrings.current
    val upper = sheet.score.upper
    val progress = if (hidden) 0f else (upper.toFloat() / UPPER_BONUS_THRESHOLD).coerceAtMost(1f)
    Column(
        Modifier
            .fillMaxWidth()
            .height(GridBoxHeight)
            .background(MaterialTheme.colorScheme.secondaryContainer, shape)
            .padding(horizontal = 12.dp)
            .semantics(mergeDescendants = true) {},
        Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSecondaryContainer) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(strings.shortBonus, style = MaterialTheme.typography.labelMedium)
                Text(
                    if (!hidden && progress == 1f) "+$UPPER_BONUS" else "${if (hidden) HIDDEN else upper}/$UPPER_BONUS_THRESHOLD",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
            LinearProgressIndicator(
                { progress },
                Modifier.fillMaxWidth(),
                color = LocalContentColor.current,
                trackColor = LocalContentColor.current.copy(alpha = 0.2f),
                drawStopIndicator = {},
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TotalCard(sheet: Sheet, note: String?, hidden: Boolean, eye: (@Composable () -> Unit)?) {
    val strings = LocalStrings.current
    val score = sheet.score
    TotalSurface(sheet) {
        Column(Modifier.padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (score.complete) strings.gameOver else strings.total,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    TotalText(sheet, hidden, MaterialTheme.typography.displayLargeEmphasized)
                }
                eye?.invoke()
            }
            if (note != null) Text(note, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            UpperBonus(sheet, hidden)
            if (score.yahtzeeBonus > 0) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.SpaceBetween) {
                    Text(strings.yahtzeeBonus, style = MaterialTheme.typography.labelLargeEmphasized)
                    Text(if (hidden) HIDDEN else "+${score.yahtzeeBonus}", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UpperBonus(sheet: Sheet, hidden: Boolean) {
    val strings = LocalStrings.current
    val score = sheet.score
    val open = Category.upper.filterNot(sheet::isUsed)
    val missing = UPPER_BONUS_THRESHOLD - score.upper
    val progress by animateFloatAsState(
        if (hidden) 0f else (score.upper.toFloat() / UPPER_BONUS_THRESHOLD).coerceAtMost(1f),
        MaterialTheme.motionScheme.slowSpatialSpec(),
    )
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(strings.upperBonus, style = MaterialTheme.typography.labelLargeEmphasized)
        Text("${if (hidden) HIDDEN else score.upper}/$UPPER_BONUS_THRESHOLD", style = MaterialTheme.typography.labelLargeEmphasized)
    }
    LinearWavyProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        color = LocalContentColor.current,
        trackColor = LocalContentColor.current.copy(alpha = 0.2f),
    )
    Text(
        when {
            hidden -> strings.holdToPeek
            missing <= 0 -> strings.upperBonusReached
            open.sumOf { 5 * it.face!! } < missing -> strings.upperBonusLost
            else -> strings.upperBonusMissing(missing, open.size)
        },
        style = MaterialTheme.typography.bodyMedium,
    )
}

private const val HIDDEN = "•••"

/** Shows the points while a finger is on it. Screen readers cannot hold, so for them it is a switch. */
@Composable
private fun PeekButton(peeking: Boolean, onPeek: (Boolean) -> Unit) {
    val strings = LocalStrings.current
    val latest by rememberUpdatedState(onPeek)
    val content = LocalContentColor.current
    Box(
        Modifier
            .size(64.dp)
            .background(content.copy(alpha = if (peeking) 0.24f else 0.12f), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    latest(true)
                    try {
                        // Consumed until the end, or a moving finger would scroll the page and hide the points.
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        latest(false)
                    }
                }
            }
            .semantics {
                role = Role.Switch
                contentDescription = strings.showScore
                toggleableState = ToggleableState(peeking)
                onClick {
                    latest(!peeking)
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) { Icon(YatzoIcons.Watch, null, Modifier.size(32.dp)) }
}

/** The two halves of the sheet, side by side when [wide]. */
@Composable
private fun Sections(sheet: Sheet, wide: Boolean, onPick: ((Category) -> Unit)?, onFix: ((Category) -> Unit)?) {
    val strings = LocalStrings.current
    if (wide) {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Section(strings.upperSection, Category.upper, sheet, Modifier.weight(1f), onPick, onFix)
            Section(strings.lowerSection, Category.lower, sheet, Modifier.weight(1f), onPick, onFix)
        }
    } else {
        Section(strings.upperSection, Category.upper, sheet, onPick = onPick, onFix = onFix)
        Section(strings.lowerSection, Category.lower, sheet, onPick = onPick, onFix = onFix)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Section(
    title: String,
    categories: List<Category>,
    sheet: Sheet,
    modifier: Modifier = Modifier,
    onPick: ((Category) -> Unit)?,
    onFix: ((Category) -> Unit)?,
) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SectionTitle(title)
        categories.forEachIndexed { index, category ->
            val move = sheet[category]
            val onClick = if (move == null) onPick else onFix
            val container = if (move == null) colors.surfaceBright else colors.surfaceContainerHighest
            val trailing = if (move == null) colors.onSurfaceVariant else colors.primary
            SegmentedListItem(
                onClick = { onClick?.invoke(category) },
                modifier = Modifier.semantics {
                    contentDescription = "${strings.name(category)}, ${move?.value ?: strings.free}"
                    if (move != null && onFix != null) stateDescription = strings.tapToFix
                },
                enabled = onClick != null,
                shapes = ListItemDefaults.segmentedShapes(index, categories.size),
                verticalAlignment = Alignment.CenterVertically,
                colors = ListItemDefaults.segmentedColors(
                    containerColor = container,
                    trailingContentColor = trailing,
                    disabledContainerColor = container,
                    disabledContentColor = colors.onSurface,
                    disabledTrailingContentColor = trailing,
                ),
                leadingContent = { CategoryBadge(category, filled = move != null) },
                trailingContent = {
                    Text(
                        move?.value?.toString() ?: "–",
                        Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                },
            ) {
                Text(
                    strings.name(category),
                    Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
internal fun CategoryBadge(category: Category, filled: Boolean, size: Dp = 44.dp) {
    val symbol = when (category) {
        Category.ThreeOfAKind -> "3×"
        Category.FourOfAKind -> "4×"
        Category.FullHouse -> "3+2"
        Category.SmallStraight -> "1–4"
        Category.LargeStraight -> "1–5"
        Category.Yahtzee -> "5×"
        else -> "?"
    }
    BoxBadge(category.face, symbol, filled, size = size)
}

/** Celebrates a new Yahtzee made on another device. What was already there when the screen opened is not new. */
@Composable
internal fun CheerOthers(view: LobbyView, onCheer: (Cheer) -> Unit) {
    val strings = LocalStrings.current
    var seen by remember { mutableIntStateOf(view.last?.version ?: 0) }
    LaunchedEffect(view.last?.version) {
        val version = view.last?.version ?: return@LaunchedEffect
        if (version <= seen) return@LaunchedEffect
        seen = version
        view.yahtzeeOfOthers?.let { onCheer(Cheer(strings.yahtzeeCheer, YAHTZEE_VALUE, it)) }
    }
}

/** Short celebration on the whole screen, closed by a tap anywhere or after a moment. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CheerOverlay(cheer: Cheer?, onDone: () -> Unit) {
    var shown by remember { mutableStateOf(cheer) }
    var burst by remember { mutableIntStateOf(0) }
    LaunchedEffect(cheer) {
        if (cheer == null) return@LaunchedEffect
        shown = cheer
        burst++
        delay(2_200)
        onDone()
    }
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    val gold = LocalGoldTheme.current
    AnimatedVisibility(cheer != null, enter = fadeIn(motion.fastEffectsSpec()), exit = fadeOut(motion.fastEffectsSpec())) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (gold) Modifier.goldPlate(RectangleShape, burst) else Modifier.background(colors.primaryContainer))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDone),
            contentAlignment = Alignment.Center,
        ) {
            val now = cheer ?: shown
            val player = now?.player
            val ink = if (gold) GoldInk else colors.onPrimaryContainer
            Confetti(burst)
            Column(
                Modifier
                    .animateEnterExit(scaleIn(motion.slowSpatialSpec(), initialScale = 0.3f), ExitTransition.None)
                    .padding(24.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TurningShape(220.dp, colors.tertiaryContainer) {
                    if (player != null) {
                        Avatar(player.avatar, player.name, size = 112.dp, crown = player.crown, streak = player.streak)
                    } else {
                        Text("+${now?.points}", color = colors.onTertiaryContainer, style = MaterialTheme.typography.displayLargeEmphasized)
                    }
                }
                if (player != null) {
                    Text(
                        LocalStrings.current.rolled(player.name),
                        Modifier.padding(top = 20.dp),
                        color = ink,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
                Text(
                    now?.title.orEmpty(),
                    Modifier.padding(top = if (player == null) 20.dp else 0.dp),
                    color = ink,
                    style = MaterialTheme.typography.displayLargeEmphasized,
                )
            }
        }
    }
}

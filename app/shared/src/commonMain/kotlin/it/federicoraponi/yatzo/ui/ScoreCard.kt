package it.federicoraponi.yatzo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.BoxBadge
import it.federicoraponi.yatzo.designsystem.GoldInk
import it.federicoraponi.yatzo.designsystem.LocalGoldTheme
import it.federicoraponi.yatzo.designsystem.TurningShape
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.designsystem.goldPlate
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.Sheet
import it.federicoraponi.yatzo.rules.UPPER_BONUS
import it.federicoraponi.yatzo.rules.UPPER_BONUS_THRESHOLD
import it.federicoraponi.yatzo.rules.YAHTZEE_BONUS
import it.federicoraponi.yatzo.rules.YAHTZEE_VALUE
import kotlinx.coroutines.delay

data class Cheer(val title: String, val points: Int)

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

/** With [secret] the points show only while the eye is held down: the phone may lie on the table. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TotalCard(sheet: Sheet, note: String? = null, secret: Boolean = false) {
    val strings = LocalStrings.current
    val score = sheet.score
    val total by animateIntAsState(score.total, MaterialTheme.motionScheme.slowEffectsSpec())
    val colors = MaterialTheme.colorScheme
    val gold = LocalGoldTheme.current
    val shape = MaterialTheme.shapes.extraLargeIncreased
    var peeking by remember { mutableStateOf(false) }
    val hidden = secret && !peeking
    Card(
        Modifier.fillMaxWidth().then(if (gold) Modifier.goldPlate(shape, sheet.moves.size) else Modifier),
        shape = shape,
        colors = when {
            gold -> CardDefaults.cardColors(Color.Transparent, GoldInk)
            score.complete -> CardDefaults.cardColors(colors.tertiaryContainer, colors.onTertiaryContainer)
            else -> CardDefaults.cardColors(colors.primaryContainer, colors.onPrimaryContainer)
        },
    ) {
        Column(Modifier.padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (score.complete) strings.gameOver else strings.total,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    Text(
                        if (hidden) HIDDEN else "$total",
                        Modifier.semantics { contentDescription = if (hidden) strings.scoreHidden else "${score.total}" },
                        style = MaterialTheme.typography.displayLargeEmphasized,
                    )
                }
                if (secret) PeekButton(peeking) { peeking = it }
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

/** The two halves of the sheet, side by side when [wide]. [onPick] scores a free box, [onFix] corrects a used one. */
@Composable
fun Sections(sheet: Sheet, wide: Boolean, onPick: ((Category) -> Unit)?, onFix: ((Category) -> Unit)? = null) {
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

/** Short celebration, closed by a tap or after a moment. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CheerOverlay(cheer: Cheer?, onDone: () -> Unit) {
    var shown by remember { mutableStateOf(cheer) }
    LaunchedEffect(cheer) {
        if (cheer == null) return@LaunchedEffect
        shown = cheer
        delay(2_200)
        onDone()
    }
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = cheer != null,
        enter = scaleIn(motion.slowSpatialSpec(), initialScale = 0.3f) + fadeIn(motion.fastEffectsSpec()),
        exit = scaleOut(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) {
        Box(
            Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDone),
            contentAlignment = Alignment.Center,
        ) {
            val colors = MaterialTheme.colorScheme
            TurningShape(320.dp, colors.tertiary) {
                Column(
                    Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        (cheer ?: shown)?.title.orEmpty(),
                        color = colors.onTertiary,
                        style = MaterialTheme.typography.displaySmallEmphasized,
                    )
                    Text(
                        "+${(cheer ?: shown)?.points}",
                        color = colors.onTertiary,
                        style = MaterialTheme.typography.displayMediumEmphasized,
                    )
                }
            }
        }
    }
}

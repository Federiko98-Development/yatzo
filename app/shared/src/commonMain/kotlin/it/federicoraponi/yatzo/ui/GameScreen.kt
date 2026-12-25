package it.federicoraponi.yatzo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.BoxBadge
import it.federicoraponi.yatzo.designsystem.TurningShape
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.game.GuestGames
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet
import it.federicoraponi.yatzo.rules.UPPER_BONUS
import it.federicoraponi.yatzo.rules.UPPER_BONUS_THRESHOLD
import it.federicoraponi.yatzo.rules.YAHTZEE_BONUS
import it.federicoraponi.yatzo.rules.YAHTZEE_VALUE
import kotlinx.coroutines.delay

private data class Cheer(val title: String, val points: Int)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GameScreen(games: GuestGames, settings: SettingsStore, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val haptics = LocalHapticFeedback.current
    val sheet = games.current ?: Sheet()
    var editing by remember { mutableStateOf<Category?>(null) }
    var choosing by remember { mutableStateOf(false) }
    var cheer by remember { mutableStateOf<Cheer?>(null) }
    val scroll = rememberScrollState()

    // The last box is often at the bottom: bring the result into view.
    LaunchedEffect(sheet.score.complete) { if (sheet.score.complete) scroll.animateScrollTo(0) }

    fun play(move: Move) {
        val next = games.play(move) ?: return
        editing = null
        if (settings.value.vibration) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        val scored = next.moves.last()
        cheer = when {
            scored.category == Category.Yahtzee && scored.value > 0 -> Cheer(strings.yahtzeeCheer, YAHTZEE_VALUE)
            scored.extraYahtzee != 0 && next.earnsYahtzeeBonus -> Cheer(strings.yahtzeeCheer, YAHTZEE_BONUS)
            next.score.upperBonus > sheet.score.upperBonus -> Cheer(strings.bonusCheer, UPPER_BONUS)
            else -> null
        }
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
                BackButton(onBack)
                TotalCard(sheet, games.previousBest)
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Section(strings.upperSection, Category.upper, sheet, Modifier.weight(1f)) { editing = it }
                        Section(strings.lowerSection, Category.lower, sheet, Modifier.weight(1f)) { editing = it }
                    }
                } else {
                    Section(strings.upperSection, Category.upper, sheet) { editing = it }
                    Section(strings.lowerSection, Category.lower, sheet) { editing = it }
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

        CheerOverlay(cheer) { cheer = null }
    }

    editing?.let { ScoreSheet(sheet, it, onDismiss = { editing = null }, onPlay = ::play) }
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TotalCard(sheet: Sheet, previousBest: Int?) {
    val strings = LocalStrings.current
    val score = sheet.score
    val total by animateIntAsState(score.total, MaterialTheme.motionScheme.slowEffectsSpec())
    val record = score.complete && score.total > (previousBest ?: 0)
    val colors = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        colors = CardDefaults.cardColors(
            containerColor = if (score.complete) colors.tertiaryContainer else colors.primaryContainer,
            contentColor = if (score.complete) colors.onTertiaryContainer else colors.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.padding(24.dp)) {
            Text(
                if (score.complete) strings.gameOver else strings.total,
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Text(
                "$total",
                Modifier.semantics { contentDescription = "${score.total}" },
                style = MaterialTheme.typography.displayLargeEmphasized,
            )
            if (score.complete) {
                Text(
                    if (record) strings.newRecord else strings.record(previousBest ?: 0),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(Modifier.height(16.dp))
            UpperBonus(sheet)
            if (score.yahtzeeBonus > 0) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.SpaceBetween) {
                    Text(strings.yahtzeeBonus, style = MaterialTheme.typography.labelLargeEmphasized)
                    Text("+${score.yahtzeeBonus}", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UpperBonus(sheet: Sheet) {
    val strings = LocalStrings.current
    val score = sheet.score
    val open = Category.upper.filterNot(sheet::isUsed)
    val missing = UPPER_BONUS_THRESHOLD - score.upper
    val progress by animateFloatAsState(
        (score.upper.toFloat() / UPPER_BONUS_THRESHOLD).coerceAtMost(1f),
        MaterialTheme.motionScheme.slowSpatialSpec(),
    )
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(strings.upperBonus, style = MaterialTheme.typography.labelLargeEmphasized)
        Text("${score.upper}/$UPPER_BONUS_THRESHOLD", style = MaterialTheme.typography.labelLargeEmphasized)
    }
    LinearWavyProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        color = LocalContentColor.current,
        trackColor = LocalContentColor.current.copy(alpha = 0.2f),
    )
    Text(
        when {
            missing <= 0 -> strings.upperBonusReached
            open.sumOf { 5 * it.face!! } < missing -> strings.upperBonusLost
            else -> strings.upperBonusMissing(missing, open.size)
        },
        style = MaterialTheme.typography.bodyMedium,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Section(
    title: String,
    categories: List<Category>,
    sheet: Sheet,
    modifier: Modifier = Modifier,
    onPick: (Category) -> Unit,
) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SectionTitle(title)
        categories.forEachIndexed { index, category ->
            val move = sheet[category]
            SegmentedListItem(
                onClick = { onPick(category) },
                modifier = Modifier.semantics {
                    contentDescription = "${strings.name(category)}, ${move?.value ?: strings.free}"
                },
                enabled = move == null,
                shapes = ListItemDefaults.segmentedShapes(index, categories.size),
                verticalAlignment = Alignment.CenterVertically,
                colors = ListItemDefaults.segmentedColors(
                    containerColor = colors.surfaceBright,
                    disabledContainerColor = colors.surfaceContainerHighest,
                    disabledContentColor = colors.onSurface,
                    disabledTrailingContentColor = colors.primary,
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
internal fun CategoryBadge(category: Category, filled: Boolean) {
    val symbol = when (category) {
        Category.ThreeOfAKind -> "3×"
        Category.FourOfAKind -> "4×"
        Category.FullHouse -> "3+2"
        Category.SmallStraight -> "1–4"
        Category.LargeStraight -> "1–5"
        Category.Yahtzee -> "5×"
        else -> "?"
    }
    BoxBadge(category.face, symbol, filled)
}

/** Short celebration, closed by a tap or after a moment. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CheerOverlay(cheer: Cheer?, onDone: () -> Unit) {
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

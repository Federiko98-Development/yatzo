package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.SmallDie
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.GameOptions
import it.federicoraponi.yatzo.rules.worth

@Composable
fun GuideScreen(onBack: () -> Unit) {
    Page(LocalStrings.current.guide, onBack) { Guide(null) }
}

@Composable
fun GuideButton(onClick: () -> Unit) {
    IconButton(onClick) { Icon(YatzoIcons.Help, LocalStrings.current.guide) }
}

/** The guide over a game, which tells the rules of that game. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GuideSheet(options: GameOptions, onDismiss: () -> Unit) {
    FullSheet(onDismiss) {
        Text(LocalStrings.current.guide, style = MaterialTheme.typography.headlineSmallEmphasized)
        Guide(options)
    }
}

/** A roll for each box of the lower section. */
private val examples = listOf(
    Category.ThreeOfAKind to listOf(5, 5, 5, 2, 4),
    Category.FourOfAKind to listOf(2, 2, 2, 2, 6),
    Category.FullHouse to listOf(3, 3, 3, 5, 5),
    Category.SmallStraight to listOf(2, 3, 4, 5, 5),
    Category.LargeStraight to listOf(2, 3, 4, 5, 6),
    Category.Yahtzee to listOf(6, 6, 6, 6, 6),
    Category.Chance to listOf(1, 3, 4, 6, 6),
)

/** How each box is scored. The points of the examples come from the rules themselves. */
@Composable
private fun Guide(options: GameOptions?) {
    val strings = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(strings.guideTurn, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyLarge)

        SectionTitle(strings.upperSection)
        Text(strings.upperGuide, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyLarge)
        Item(strings.name(Category.Fours), strings.description(Category.Fours), { CategoryBadge(Category.Fours, filled = false) }) { Example(Category.Fours, listOf(4, 4, 4, 2, 6)) { it == 4 } }
        Item(strings.upperBonus, strings.upperBonusGuide)

        SectionTitle(strings.lowerSection)
        for ((category, dice) in examples) {
            Item(strings.name(category), strings.description(category), { CategoryBadge(category, filled = false) }) {
                Example(category, dice)
            }
        }

        SectionTitle(strings.specialCases)
        Item(strings.zeroTitle, strings.zeroGuide)
        Item(strings.extraYahtzeeTitle, strings.extraYahtzeeGuide, on = options?.yahtzeeBonus)
        Item(strings.jokerOption, strings.jokerGuide, on = options?.joker)
        Item(strings.zeroYahtzeeOption, strings.zeroYahtzeeGuide, on = options?.zeroYahtzeeLast)
    }
}

/** [on] tells whether the game in progress has this rule. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Item(
    title: String,
    text: String,
    badge: (@Composable () -> Unit)? = null,
    on: Boolean? = null,
    example: (@Composable () -> Unit)? = null,
) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.extraLarge, colors.surfaceBright) {
        Column(Modifier.padding(16.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                badge?.invoke()
                Column {
                    Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                    if (on != null) {
                        Text(
                            if (on) strings.ruleOn else strings.ruleOff,
                            color = if (on) colors.primary else colors.error,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Text(text, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
            example?.invoke()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Example(category: Category, dice: List<Int>, counts: (Int) -> Boolean = { true }) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        for (face in dice) SmallDie(face, 32.dp, dimmed = !counts(face))
        Text(
            "= ${worth(category, dice)}",
            Modifier.padding(start = 6.dp),
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
    }
}

package it.federicoraponi.yatzo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.rules.GameOptions

/** Comfortable width for text and controls on large screens. */
val ContentWidth: Dp = 560.dp

@Composable
fun BackButton(onClick: () -> Unit) {
    IconButton(onClick) { Icon(YatzoIcons.Back, LocalStrings.current.back) }
}

/** A page with a large title and a scrolling column. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Page(
    title: String,
    onBack: () -> Unit,
    scroll: ScrollState = rememberScrollState(),
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val background = MaterialTheme.colorScheme.surfaceContainer
    Scaffold(
        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title) },
                navigationIcon = { BackButton(onBack) },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(background, scrolledContainerColor = background),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(scroll).padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.widthIn(max = ContentWidth).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                content = content,
            )
        }
    }
}

/** Large button across the page. [danger] is for what cannot be undone. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BigButton(
    text: String,
    icon: ImageVector? = null,
    main: Boolean = true,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val height = ButtonDefaults.MediumContainerHeight
    val modifier = Modifier.fillMaxWidth().heightIn(height)
    val label = @Composable {
        if (icon != null) {
            Icon(icon, null, Modifier.size(ButtonDefaults.iconSizeFor(height)))
            Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
        }
        Text(text, style = ButtonDefaults.textStyleFor(height))
    }
    val colors = when {
        danger -> ButtonDefaults.buttonColors(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        main -> ButtonDefaults.buttonColors()
        else -> ButtonDefaults.filledTonalButtonColors()
    }
    Button(onClick, ButtonDefaults.shapesFor(height), modifier, enabled, colors) { label() }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmall,
    )
}

/** A switch as an item of a segmented list. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SwitchItem(
    title: String,
    hint: String?,
    checked: Boolean,
    index: Int,
    count: Int,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    SegmentedListItem(
        checked = checked,
        onCheckedChange = onChange,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = Modifier.semantics { role = Role.Switch },
        enabled = enabled,
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceBright,
            selectedContainerColor = MaterialTheme.colorScheme.surfaceBright,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceBright,
            disabledContentColor = MaterialTheme.colorScheme.onSurface,
            disabledSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContentColor = MaterialTheme.colorScheme.onSurface,
            selectedSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        trailingContent = { Switch(checked, onCheckedChange = null) },
        supportingContent = hint?.let { { Text(it) } },
    ) { Text(title) }
}

/** One item of a list that leads somewhere. [danger] is for what cannot be undone. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ActionItem(
    title: String,
    icon: ImageVector,
    index: Int,
    count: Int,
    hint: String? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    opens: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val content = if (danger) colors.error else colors.onSurface
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        enabled = enabled,
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(
            containerColor = colors.surfaceBright,
            contentColor = content,
            leadingContentColor = if (danger) content else colors.onSurfaceVariant,
            disabledContainerColor = colors.surfaceBright,
        ),
        leadingContent = { Icon(icon, null) },
        trailingContent = if (opens) ({ Icon(YatzoIcons.Expand, null, Modifier.rotate(-90f)) }) else null,
        supportingContent = hint?.let { { Text(it) } },
    ) { Text(title) }
}

/** The rules of a lobby in one item, which opens the switches. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LobbyRules(options: GameOptions, enabled: Boolean = true, onChange: (GameOptions) -> Unit) {
    val strings = LocalStrings.current
    var open by rememberSaveable { mutableStateOf(false) }
    val limit = options.maxContests
    val active = listOfNotNull(
        strings.yahtzeeBonusOption.takeIf { options.yahtzeeBonus },
        strings.jokerOption.takeIf { options.joker },
        strings.zeroYahtzeeOption.takeIf { options.zeroYahtzeeLast },
        strings.diceHelpOption.takeIf { options.diceHelp },
        if (limit == null) strings.contestOption else strings.contestsEach(limit).takeIf { limit > 0 },
    )
    ActionItem(strings.rules, YatzoIcons.List, 0, 1, active.joinToString(" · ").ifEmpty { strings.noRules }, opens = true) { open = true }
    if (open) {
        FullSheet({ open = false }) {
            Text(strings.rules, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.headlineSmallEmphasized)
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                OptionSwitches(options, enabled, lobby = true, onChange)
            }
        }
    }
}

@Composable
fun OptionSwitches(options: GameOptions, enabled: Boolean = true, lobby: Boolean = false, onChange: (GameOptions) -> Unit) {
    val strings = LocalStrings.current
    val count = if (lobby) 5 else 3
    SwitchItem(strings.yahtzeeBonusOption, strings.yahtzeeBonusHint, options.yahtzeeBonus, 0, count, enabled) {
        onChange(options.copy(yahtzeeBonus = it))
    }
    SwitchItem(strings.jokerOption, strings.jokerHint, options.joker, 1, count, enabled) {
        onChange(options.copy(joker = it))
    }
    SwitchItem(strings.zeroYahtzeeOption, strings.zeroYahtzeeHint, options.zeroYahtzeeLast, 2, count, enabled) {
        onChange(options.copy(zeroYahtzeeLast = it))
    }
    if (lobby) {
        SwitchItem(strings.diceHelpOption, strings.diceHelpHint, options.diceHelp, 3, count, enabled) {
            onChange(options.copy(diceHelp = it))
        }
        val contests = options.maxContests != 0
        SwitchItem(strings.contestOption, strings.contestHint, contests, 4, count, enabled) {
            onChange(options.copy(maxContests = if (it) null else 0))
        }
        AnimatedVisibility(contests) {
            Column {
                SectionTitle(strings.contestLimit)
                ChoiceRow(listOf(1 to "1", 3 to "3", null to strings.noLimit), options.maxContests, enabled) {
                    onChange(options.copy(maxContests = it))
                }
            }
        }
    }
}

/** Connected buttons to pick one of a few choices. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ChoiceRow(choices: List<Pair<T, String>>, selected: T, enabled: Boolean = true, onSelect: (T) -> Unit) {
    Row(
        Modifier.widthIn(max = ContentWidth).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        choices.forEachIndexed { index, (value, label) ->
            ToggleButton(
                checked = value == selected,
                onCheckedChange = { onSelect(value) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                enabled = enabled,
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    choices.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceBright,
                    // Who cannot change it must still read the choice.
                    disabledContainerColor =
                        if (value == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceBright,
                    disabledContentColor =
                        if (value == selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) { Text(label, maxLines = 1) }
        }
    }
}

/** Asks before an action that cannot be undone. */
@Composable
fun Confirm(question: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({
                onDismiss()
                onConfirm()
            }) { Text(action) }
        },
        dismissButton = { TextButton(onDismiss) { Text(LocalStrings.current.cancel) } },
        text = { Text(question, style = MaterialTheme.typography.bodyLarge) },
    )
}

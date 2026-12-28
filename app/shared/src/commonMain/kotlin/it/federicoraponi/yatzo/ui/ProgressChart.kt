package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.lobby.LobbyView
import it.federicoraponi.yatzo.lobby.leaders
import it.federicoraponi.yatzo.lobby.progress

/**
 * How the totals grew, and who was ahead after each round. Up to ten lines could not be told apart by
 * color: one player at a time stands out, chosen by avatar. A finger on the chart reads the points of a round.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ProgressChart(view: LobbyView, first: String?) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val lines = remember(view.players) { progress(view) }
    val rounds = lines.maxOfOrNull { it.totals.size } ?: 0
    if (lines.size < 2 || rounds < 2) return
    var chosen by remember { mutableStateOf(first) }
    var round by remember { mutableIntStateOf(rounds - 1) }
    val main = lines.find { it.player.id == chosen } ?: lines.first()
    fun name(name: String) = strings.nameOrDeleted(name)

    Column {
        SectionTitle(strings.progress)
        Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.surfaceBright) {
            Column(Modifier.padding(vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
                Row(Modifier.selectableGroup().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
                    for ((player) in lines) {
                        val selected = player.id == main.player.id
                        Column(
                            Modifier
                                .clip(MaterialTheme.shapes.large)
                                .selectable(selected, role = Role.RadioButton) { chosen = player.id }
                                .background(if (selected) colors.secondaryContainer else Color.Transparent)
                                .padding(8.dp)
                                .widthIn(min = 44.dp, max = 72.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Avatar(player.avatar, player.name, size = 32.dp, crown = player.crown, streak = player.streak)
                            Text(
                                name(player.name),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
                val leaders = lines.leaders(round)
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        "${strings.round(round + 1)} · ${name(main.player.name)} ${main.totals.getOrElse(round) { main.totals.last() }}",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    Text(
                        strings.ahead(leaders.joinToString { name(it.name) }, lines.maxOf { it.totals.getOrElse(round) { 0 } }),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Lines(lines.map { it.totals }, lines.indexOf(main), round, rounds) { round = it }
                Row(
                    Modifier.padding(horizontal = 12.dp).fillMaxWidth().semantics(mergeDescendants = true) {
                        contentDescription = (0..<rounds).joinToString { index ->
                            "${strings.round(index + 1)}: ${lines.leaders(index).joinToString { name(it.name) }}"
                        }
                    },
                ) {
                    for (index in 0..<rounds) {
                        val leader = lines.leaders(index).firstOrNull() ?: continue
                        Box(Modifier.weight(1f), Alignment.Center) { Avatar(leader.avatar, leader.name, size = 20.dp) }
                    }
                }
                Text(
                    strings.aheadHint,
                    Modifier.padding(horizontal = 16.dp),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun Lines(lines: List<List<Int>>, main: Int, round: Int, rounds: Int, onRound: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    val most = lines.maxOf { it.max() }.coerceAtLeast(1)
    val step = listOf(25, 50, 100, 200, 500).first { most / it <= 4 }
    Canvas(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .height(160.dp)
            .pointerInput(rounds) {
                fun at(x: Float) = (x / size.width * rounds).toInt().coerceIn(0, rounds - 1)
                detectTapGestures(onPress = { onRound(at(it.x)) })
            }
            .pointerInput(rounds) {
                fun at(x: Float) = (x / size.width * rounds).toInt().coerceIn(0, rounds - 1)
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onRound(at(change.position.x))
                }
            },
    ) {
        val top = 14.dp.toPx() // room for the highest label
        val bottom = size.height - 6.dp.toPx()
        fun x(index: Int) = (index + 0.5f) * size.width / rounds // above the avatar of the round
        fun y(total: Int) = bottom - (bottom - top) * total / most

        for (value in 0..most step step) {
            drawLine(colors.outlineVariant, Offset(0f, y(value)), Offset(size.width, y(value)), 1.dp.toPx())
        }
        drawLine(colors.outline, Offset(x(round), 0f), Offset(x(round), size.height), 1.dp.toPx())
        fun line(totals: List<Int>, color: Color, width: Float) {
            val path = Path()
            totals.forEachIndexed { index, total ->
                if (index == 0) path.moveTo(x(0), y(total)) else path.lineTo(x(index), y(total))
            }
            drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        lines.forEachIndexed { index, totals -> if (index != main) line(totals, colors.outline.copy(alpha = 0.6f), 1.5.dp.toPx()) }
        line(lines[main], colors.primary, 3.dp.toPx())
        lines[main].getOrNull(round)?.let { total ->
            drawCircle(colors.surfaceBright, 7.dp.toPx(), Offset(x(round), y(total)))
            drawCircle(colors.primary, 5.dp.toPx(), Offset(x(round), y(total)))
        }
        for (value in step..most step step) {
            val text = measurer.measure("$value", label)
            drawText(text, topLeft = Offset(0f, y(value) - text.size.height))
        }
    }
}

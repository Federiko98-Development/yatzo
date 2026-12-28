package it.federicoraponi.yatzo.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Pips of each face on a 3x3 grid, as column to row. */
private val pips = listOf(
    listOf(1 to 1),
    listOf(0 to 0, 2 to 2),
    listOf(0 to 0, 1 to 1, 2 to 2),
    listOf(0 to 0, 2 to 0, 0 to 2, 2 to 2),
    listOf(0 to 0, 2 to 0, 1 to 1, 0 to 2, 2 to 2),
    listOf(0 to 0, 2 to 0, 0 to 1, 2 to 1, 0 to 2, 2 to 2),
)

/** The pips of a die, without the die itself. */
@Composable
fun DicePips(
    face: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    engraved: Boolean = false,
) {
    Canvas(modifier.size(size)) {
        val radius = this.size.minDimension * 0.12f
        val step = (this.size.minDimension - 2 * radius) / 2
        for ((column, row) in pips[face - 1]) {
            val center = Offset(radius + column * step, radius + row * step)
            if (engraved) engravedPip(center, radius) else drawCircle(color, radius, center)
        }
    }
}

/** A die lying on the table. A [dimmed] one does not count. */
@Composable
fun SmallDie(face: Int, size: Dp, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .size(size)
            .background(if (dimmed) colors.surfaceContainerHighest else colors.primary, RoundedCornerShape(size * 0.26f)),
        contentAlignment = Alignment.Center,
    ) { DicePips(face, size * 0.58f, color = if (dimmed) colors.onSurfaceVariant.copy(alpha = 0.6f) else colors.onPrimary) }
}

/** Where each of six pips goes on every face: spare pips hide under the others, so they split and merge. */
private val sixPips = listOf(
    List(6) { 1 to 1 },
    List(3) { 0 to 0 } + List(3) { 2 to 2 },
    listOf(0 to 0, 0 to 0, 1 to 1, 1 to 1, 2 to 2, 2 to 2),
    listOf(0 to 0, 2 to 0, 0 to 2, 2 to 0, 0 to 2, 2 to 2),
    listOf(0 to 0, 2 to 0, 1 to 1, 1 to 1, 0 to 2, 2 to 2),
    listOf(0 to 0, 2 to 0, 0 to 1, 2 to 1, 0 to 2, 2 to 2),
)

/** Pips that keep morphing into another random face, and do it at once when [rolls] changes. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RollingPips(
    size: Dp,
    rolls: Int,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    engraved: Boolean = false,
) {
    var face by remember { mutableIntStateOf(5) }
    LaunchedEffect(rolls) {
        if (rolls > 0) face = ((1..6) - face).random()
        while (true) {
            delay(2_200)
            face = ((1..6) - face).random()
        }
    }
    val motion = MaterialTheme.motionScheme.slowSpatialSpec<Offset>()
    val places = List(6) { index ->
        val (column, row) = sixPips[face - 1][index]
        animateOffsetAsState(Offset(column.toFloat(), row.toFloat()), motion)
    }
    Canvas(modifier.size(size)) {
        val radius = this.size.minDimension * 0.12f
        val step = (this.size.minDimension - 2 * radius) / 2
        for (place in places) {
            val center = Offset(radius, radius) + place.value * step
            if (engraved) engravedPip(center, radius) else drawCircle(color, radius, center)
        }
    }
}

/** Symbol of a box of the score sheet: a die face, or a short text. Decorative for screen readers. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoxBadge(face: Int?, text: String, filled: Boolean, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val colors = MaterialTheme.colorScheme
    val content = if (filled) colors.onPrimary else colors.onSecondaryContainer
    Box(
        modifier
            .size(size)
            .background(
                if (filled) colors.primary else colors.secondaryContainer,
                if (face != null) MaterialTheme.shapes.medium else MaterialShapes.Cookie7Sided.toShape(),
            )
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        if (face != null) DicePips(face, size * 0.55f, color = content)
        else {
            val style = MaterialTheme.typography.labelMediumEmphasized
            Text(text, color = content, softWrap = false, style = style.copy(fontSize = style.fontSize * (size / 44.dp)))
        }
    }
}

/** A slowly turning Expressive shape behind still content. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TurningShape(size: Dp, color: Color, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val turn by rememberInfiniteTransition().animateFloat(
        0f, 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
    )
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { rotationZ = turn }
                .background(color, MaterialShapes.Cookie12Sided.toShape()),
        )
        content()
    }
}

/** The logo die plated with gold, with engraved pips. Too many taps leave [cracks], from 0 to 1. */
@Composable
fun GoldenDie(size: Dp, rolls: Int, modifier: Modifier = Modifier, cracks: Float = 0f) {
    GoldPlate(size, modifier, cracks) { RollingPips(size * 0.42f, rolls, engraved = true) }
}

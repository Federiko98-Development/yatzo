package it.federicoraponi.yatzo.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
fun DicePips(face: Int, size: Dp, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier.size(size)) {
        val radius = this.size.minDimension * 0.12f
        val step = (this.size.minDimension - 2 * radius) / 2
        for ((column, row) in pips[face - 1]) {
            drawCircle(color, radius, Offset(radius + column * step, radius + row * step))
        }
    }
}

/** Symbol of a box of the score sheet: a die face, or a short text. Decorative for screen readers. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoxBadge(face: Int?, text: String, filled: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val content = if (filled) colors.onPrimary else colors.onSecondaryContainer
    Box(
        modifier
            .size(44.dp)
            .background(
                if (filled) colors.primary else colors.secondaryContainer,
                if (face != null) MaterialTheme.shapes.medium else MaterialShapes.Cookie7Sided.toShape(),
            )
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        if (face != null) DicePips(face, 24.dp, color = content)
        else Text(text, color = content, style = MaterialTheme.typography.labelMediumEmphasized)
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

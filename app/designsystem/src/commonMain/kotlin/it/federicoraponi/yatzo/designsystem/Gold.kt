package it.federicoraponi.yatzo.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp

/** Writes on gold. */
val GoldInk = Color(0xFF4A2E00)
internal val GoldShine = Color(0xFFFFF8D6)

/** Light and dark bands around the centre, like light on polished metal. */
private val reflections = arrayOf(
    0.00f to Color(0xFFE0A526),
    0.08f to Color(0xFF9A6408),
    0.17f to Color(0xFFD99B1C),
    0.24f to Color(0xFFFFF1B0),
    0.31f to Color(0xFFE3AB2E),
    0.42f to Color(0xFFA9720E),
    0.52f to Color(0xFFF0C04A),
    0.60f to Color(0xFFB57C12),
    0.70f to Color(0xFFF7D26A),
    0.76f to Color(0xFFFFF6C9),
    0.83f to Color(0xFFD6981B),
    0.92f to Color(0xFF8F5B05),
    1.00f to Color(0xFFE0A526),
)

/** Gold-plated version of the turning shape: the metal turns, the light stays where it is. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GoldPlate(size: Dp, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val time = rememberInfiniteTransition()
    val turn by time.animateFloat(0f, 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing)))
    val sheen by time.sheen()
    val shape = MaterialShapes.Cookie12Sided.toPath()
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val side = this.size.minDimension
            val edge = place(shape, side, 1f, turn)
            val face = place(shape, side, 0.88f, turn)

            metal(edge, face, sheen)
        }
        content()
    }
}

/** Polished gold: a raised [edge] around a [face], crossed by a light at [sheen], in sides. */
internal fun DrawScope.metal(edge: Path, face: Path, sheen: Float) {
    val side = size.minDimension
    // Raised rim: lit from the top left.
    drawPath(edge, diagonal(GoldShine, Color(0xFFE2A92B), Color(0xFF6E4300)))
    // The face sinks a little, so its own edge catches the opposite light.
    drawPath(face, Brush.sweepGradient(*reflections))
    drawPath(face, Brush.radialGradient(listOf(Color(0x66FFF3BE), Color.Transparent), center * 0.72f, side * 0.5f))
    drawPath(face, diagonal(Color(0xFF7A4C00), Color(0xFFD99B1C), GoldShine), style = Stroke(side * 0.018f))
    drawPath(edge, diagonal(Color.White, Color(0xFFB27A12), Color(0xFF4F3000)), style = Stroke(side * 0.012f))

    clipPath(edge) {
        val x = sheen * side
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, Color(0xB3FFFFFF), Color.Transparent),
                start = Offset(x, 0f),
                end = Offset(x + side * 0.32f, side * 0.16f),
            ),
        )
    }
}

/** Where the light that crosses the metal is. */
@Composable
internal fun InfiniteTransition.sheen() = animateFloat(-0.6f, 3.2f, infiniteRepeatable(tween(4_500, easing = LinearEasing)))

/** A sheet of gold in the background. A light crosses it at first and whenever [shine] changes. */
@Composable
fun Modifier.goldPlate(shape: Shape, shine: Any?): Modifier {
    val light = remember { Animatable(0f) }
    LaunchedEffect(shine) {
        light.snapTo(0f)
        light.animateTo(1f, tween(1_400, delayMillis = 150))
    }
    return clip(shape).drawBehind {
        val corner = Offset(size.width, size.height)
        drawRect(Brush.linearGradient(*plate, start = Offset.Zero, end = corner))
        val x = (light.value * 1.8f - 0.5f) * size.width
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, Color(0x99FFFFFF), Color.Transparent),
                start = Offset(x, 0f),
                end = Offset(x + size.width * 0.3f, size.width * 0.15f),
            ),
        )
    }
}

/** Never too dark, to keep [GoldInk] easy to read. */
private val plate = arrayOf(
    0.00f to Color(0xFFF3C64E),
    0.22f to Color(0xFFFFEDAE),
    0.45f to Color(0xFFE2AC34),
    0.68f to Color(0xFFFBDD85),
    1.00f to Color(0xFFD9A02A),
)

/** A hole in the metal: dark inside, with the light caught by the lower edge. */
internal fun DrawScope.engravedPip(center: Offset, radius: Float) {
    drawCircle(GoldShine, radius * 1.06f, center + Offset(radius, radius) * 0.12f)
    drawCircle(
        Brush.linearGradient(
            listOf(Color(0xFF2B1900), Color(0xFF8A5A08)),
            center - Offset(radius, radius),
            center + Offset(radius, radius),
        ),
        radius,
        center,
    )
}

private fun DrawScope.diagonal(from: Color, middle: Color, to: Color) =
    Brush.linearGradient(listOf(from, middle, to), Offset.Zero, Offset(size.width, size.height))

/** The shapes are one pixel wide: scale and turn one around the centre. */
private fun place(shape: Path, side: Float, scale: Float, degrees: Float) = Path().apply {
    addPath(shape)
    transform(
        Matrix().apply {
            translate(side / 2, side / 2)
            rotateZ(degrees)
            scale(side * scale, side * scale)
            translate(-0.5f, -0.5f)
        },
    )
}

/** Worn by the admins: the server decides who they are. */
@Composable
internal fun Crown(width: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width, width * 0.72f)) {
        val (w, h) = this.size
        val shape = Path().apply {
            moveTo(w * 0.14f, h * 0.92f)
            lineTo(w * 0.05f, h * 0.24f)
            lineTo(w * 0.30f, h * 0.50f)
            lineTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.70f, h * 0.50f)
            lineTo(w * 0.95f, h * 0.24f)
            lineTo(w * 0.86f, h * 0.92f)
            close()
        }
        // The dark edge keeps it apart from any shape and background.
        drawPath(shape, GoldInk, style = Stroke(w * 0.16f, join = StrokeJoin.Round))
        drawPath(shape, Brush.verticalGradient(listOf(Color(0xFFFFE89A), Color(0xFFE9AE2B))))
    }
}

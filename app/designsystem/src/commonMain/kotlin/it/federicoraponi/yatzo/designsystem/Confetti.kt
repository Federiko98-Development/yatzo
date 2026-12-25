package it.federicoraponi.yatzo.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.random.Random

private class Piece(val x: Float, val delay: Float, val speed: Float, val spin: Float, val size: Float, val look: Int)

/** Expressive shapes that fall once over the whole space each time [burst] changes. Zero shows nothing. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Confetti(burst: Int, modifier: Modifier = Modifier) {
    if (burst == 0) return
    val shapes = listOf(
        MaterialShapes.Flower.toPath() to Color(0xFFF7A8D0),
        MaterialShapes.Heart.toPath() to Color(0xFFFF8A80),
        MaterialShapes.Clover4Leaf.toPath() to Color(0xFF66D19E),
        MaterialShapes.Sunny.toPath() to Color(0xFFFFC94D),
        MaterialShapes.Gem.toPath() to Color(0xFF5CCBD1),
        MaterialShapes.Cookie6Sided.toPath() to Color(0xFFB39DFF),
    )
    val pieces = remember(burst) {
        List(48) {
            Piece(
                x = Random.nextFloat(),
                delay = Random.nextFloat() * 0.35f,
                speed = 1.7f + Random.nextFloat(),
                spin = Random.nextFloat() * 900 - 450,
                size = 14f + Random.nextFloat() * 18,
                look = it % shapes.size,
            )
        }
    }
    val time = remember(burst) { Animatable(0f) }
    LaunchedEffect(burst) { time.animateTo(1f, tween(4_000, easing = LinearEasing)) }
    Canvas(modifier.fillMaxSize()) {
        if (time.value == 1f) return@Canvas
        for (piece in pieces) {
            val age = time.value - piece.delay
            if (age <= 0) continue
            val (path, color) = shapes[piece.look]
            val side = piece.size.dp.toPx()
            val y = age * piece.speed * (size.height + side) - side
            withTransform({
                translate(piece.x * (size.width - side), y)
                rotate(piece.spin * age, Offset(side / 2, side / 2))
                scale(side, side, Offset.Zero) // the shapes are one pixel wide
            }) { drawPath(path, color) }
        }
    }
}

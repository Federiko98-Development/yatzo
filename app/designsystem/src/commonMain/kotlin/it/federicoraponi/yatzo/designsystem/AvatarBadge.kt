package it.federicoraponi.yatzo.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp

/**
 * In the corner of an avatar of [avatarSize]: a flame with the games won in a row, or the [crown] of an admin,
 * with or without them. The server decides who the admins are.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AvatarBadge(streak: Int?, crown: Boolean, avatarSize: Dp, modifier: Modifier = Modifier) {
    val width = avatarSize * if (crown) 0.5f else 0.42f
    val height = avatarSize * if (crown) 0.42f else 0.48f
    Box(modifier.size(width, height), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val shape = if (crown) crownPath(size.width, size.height) else flamePath(size.width, size.height)
            val colors = if (crown) listOf(Color(0xFFFFE89A), Color(0xFFE9AE2B)) else listOf(Color(0xFFFF8A3D), Color(0xFFFFC84A))
            // The dark edge keeps it apart from any shape and background.
            drawPath(shape, GoldInk, style = Stroke(size.width * 0.12f, join = StrokeJoin.Round))
            drawPath(shape, Brush.verticalGradient(colors))
        }
        if (streak == null) return@Box
        val fontSize = avatarSize * if (streak < 100) 0.24f else 0.17f
        Text(
            "$streak",
            Modifier.offset(y = height * if (crown) 0.17f else 0.13f),
            color = GoldInk,
            // It must fit the drawing, whatever the size of the text on the device.
            fontSize = with(LocalDensity.current) { fontSize.toSp() },
            lineHeight = with(LocalDensity.current) { fontSize.toSp() },
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelSmallEmphasized,
        )
    }
}

private fun crownPath(w: Float, h: Float) = Path().apply {
    moveTo(w * 0.12f, h * 0.94f)
    lineTo(w * 0.06f, h * 0.20f)
    lineTo(w * 0.29f, h * 0.40f)
    lineTo(w * 0.50f, h * 0.07f)
    lineTo(w * 0.71f, h * 0.40f)
    lineTo(w * 0.94f, h * 0.20f)
    lineTo(w * 0.88f, h * 0.94f)
    close()
}

private fun flamePath(w: Float, h: Float) = Path().apply {
    moveTo(w * 0.56f, h * 0.05f)
    cubicTo(w * 0.60f, h * 0.26f, w * 0.94f, h * 0.36f, w * 0.94f, h * 0.64f)
    cubicTo(w * 0.94f, h * 0.84f, w * 0.74f, h * 0.95f, w * 0.50f, h * 0.95f)
    cubicTo(w * 0.26f, h * 0.95f, w * 0.06f, h * 0.84f, w * 0.06f, h * 0.64f)
    cubicTo(w * 0.06f, h * 0.48f, w * 0.14f, h * 0.38f, w * 0.22f, h * 0.28f)
    cubicTo(w * 0.25f, h * 0.36f, w * 0.29f, h * 0.40f, w * 0.35f, h * 0.41f)
    cubicTo(w * 0.33f, h * 0.26f, w * 0.42f, h * 0.12f, w * 0.56f, h * 0.05f)
    close()
}

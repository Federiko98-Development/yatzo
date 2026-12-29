package it.federicoraponi.yatzo.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.cos

/**
 * What the accounts win with their games. [kind] is its name on the server. Each
 * one has an outline of its own, a wave around a circle: [lobes], [depth] and [turn].
 */
enum class Medal(val kind: String, internal val lobes: Int, internal val depth: Float, internal val turn: Float = 0f) {
    Winner("wins", 8, 0.055f, 0.39f),
    Regular("games", 12, 0.035f),
    Streak("streak", 7, 0.075f, 0.22f),
    Yahtzee("yahtzee", 4, 0.09f, 0.785f),
    Score("score", 5, 0.07f, -0.314f),
    Bonus("bonus", 6, 0.055f, 0.52f),
    Nemesis("nemesis", 10, 0.05f),
    Group("group", 9, 0.06f, 0.17f),
    Comeback("comeback", 16, 0.03f),
    PhotoFinish("photo", 11, 0.05f),

    /** Nobody is told about it before winning it. */
    Zeros("zeros", 3, 0.045f, 0.52f);

    companion object {
        /** Null for the medals of a newer server. */
        fun of(kind: String) = entries.find { it.kind == kind }
    }
}

/** Built like the gold: a raised rim, bands of light around the centre, an engraved figure. Colors go from the top left. */
private class Alloy(
    val rim: List<Color>,
    val lip: List<Color>,
    val line: List<Color>,
    val glow: Color,
    val ink: List<Color>,
    val shine: Color,
    val sheen: Float,
    val bands: List<Color>,
)

private fun colors(vararg rgb: Long) = rgb.map { Color(it or 0xFF000000) }

private val bronze = Alloy(
    colors(0xFFD9B8, 0xB8693A, 0x3F1A08), colors(0x4D210B, 0xB06232, 0xFFD2AB), colors(0xFFEEDD, 0x9A5328, 0x2C1003),
    Color(0x80FFD6B4), colors(0x1F0A02, 0x713613), Color(0xFFFFD0A8), 0.5f,
    colors(
        0xB0622F, 0x6B3212, 0xA85A2A, 0xF6BD90, 0xB96B38, 0x743A17, 0xC97C48, 0x7F421C, 0xD48A56, 0xFFCFA6, 0xA65828, 0x622C0E, 0xB0622F,
    ),
)

private val silver = Alloy(
    colors(0xFFFFFF, 0xA9B3BD, 0x3C4650), colors(0x46515C, 0xA5B0BA, 0xFFFFFF), colors(0xFFFFFF, 0x8B96A1, 0x2A323A),
    Color(0x80FFFFFF), colors(0x10161C, 0x5B6671), Color.White, 0.75f,
    colors(
        0xB4BEC7, 0x6D7883, 0xAAB4BE, 0xFFFFFF, 0xBCC6CF, 0x7A8590, 0xD0D8DF, 0x87929D, 0xDDE4EA, 0xFFFFFF, 0xA7B2BC, 0x636E79, 0xB4BEC7,
    ),
)

private val gold = Alloy(
    colors(0xFFEEB0, 0xE2A92B, 0x6E4300), colors(0x7A4C00, 0xD99B1C, 0xFFEEB0), colors(0xFFFFFF, 0xB27A12, 0x4F3000),
    Color(0x80FFF3BE), colors(0x2B1900, 0x8A5A08), Color(0xFFFFF0B4), 0.7f,
    colors(
        0xE0A526, 0x9A6408, 0xD99B1C, 0xFFF1B0, 0xE3AB2E, 0xA9720E, 0xF0C04A, 0xB57C12, 0xF7D26A, 0xFFF6C9, 0xD6981B, 0x8F5B05, 0xE0A526,
    ),
)

private val iron = Alloy(
    colors(0xA99A90, 0x5C4A42, 0x1C1210), colors(0x1E1310, 0x5D463B, 0xA88D7E), colors(0xC7B8AE, 0x4A3A33, 0x120B09),
    Color(0x80BE967D), colors(0x0B0605, 0x3A261E), Color(0xFFA58877), 0.14f,
    colors(
        0x6A5247, 0x3A2A24, 0x634A3E, 0x8D7365, 0x6E5447, 0x3F2D26, 0x7A5A49, 0x46322A, 0x80614F, 0x937867, 0x5F463A, 0x352520, 0x6A5247,
    ),
)

private val stops = floatArrayOf(0f, 0.08f, 0.17f, 0.24f, 0.31f, 0.42f, 0.52f, 0.60f, 0.70f, 0.76f, 0.83f, 0.92f, 1f)

private fun alloy(medal: Medal, level: Int, levels: Int) = when {
    medal == Medal.Zeros -> iron
    levels == 1 || level >= 3 -> gold
    level == 2 -> silver
    else -> bronze
}

/**
 * [level] goes from 1 to [levels], which are bronze, silver and gold; 0 is still
 * to be won. The light crosses it twice, or forever when [lively].
 */
@Composable
fun MedalImage(medal: Medal, level: Int, levels: Int, size: Dp, modifier: Modifier = Modifier, lively: Boolean = false) {
    val edge = remember(medal) { medal.outline(0.497f) }
    val off = MaterialTheme.colorScheme.surfaceVariant
    val faint = MaterialTheme.colorScheme.outline
    val time = rememberTime(if (level > 0) level else null, forever = lively)
    Canvas(modifier.size(size)) {
        val side = this.size.minDimension
        if (side < 1f) return@Canvas
        if (level == 0) {
            drawImage(Textures.of(listOf(medal, off, faint), side.toInt()) { blank(medal, edge, off, faint, side.toInt()) })
            return@Canvas
        }
        val alloy = alloy(medal, level, levels)
        val dots = if (levels > 1) level else 0
        drawImage(Textures.of(listOf(medal, level, levels), side.toInt()) { medal(medal, alloy, dots, edge, side.toInt()) })
        // One after the other on a shelf.
        val now = (time.floatValue - medal.ordinal * 200).coerceAtLeast(0f)
        scale(side, side, Offset.Zero) { sheen(edge, now, alloy.sheen) }
    }
}

private fun Medal.outline(radius: Float) = Path().apply {
    val points = 240
    for (i in 0..<points) {
        val angle = i * 2 * PI.toFloat() / points
        val at = polar(angle, radius * (1 - depth + depth * cos(lobes * (angle - turn))))
        if (i == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y)
    }
    close()
}

private fun diagonal(colors: List<Color>) = Brush.linearGradient(colors, Offset(0.1f, 0.1f), Offset(0.9f, 0.9f))

/** How large the figure is. */
private const val FIGURE = 0.55f

private fun DrawScope.blank(medal: Medal, edge: Path, off: Color, faint: Color, side: Int) {
    drawPath(edge, off)
    stamp(figure(medal, side, SolidColor(faint)))
}

private fun DrawScope.medal(medal: Medal, alloy: Alloy, dots: Int, edge: Path, side: Int) {
    val face = medal.outline(0.435f)
    val middle = Offset(0.5f, 0.5f)
    val calm = alloy.bands[4]
    drawPath(edge, diagonal(alloy.rim))
    drawPath(face, Brush.sweepGradient(*Array(stops.size) { stops[it] to alloy.bands[it] }, center = middle))
    // Fewer reflections behind the figure, so that it can be read.
    drawPath(
        face,
        Brush.radialGradient(
            0f to calm.copy(alpha = 0.82f), 0.7f to calm.copy(alpha = 0.5f), 1f to calm.copy(alpha = 0f), center = middle, radius = 0.36f,
        ),
    )
    drawPath(face, Brush.radialGradient(listOf(alloy.glow, alloy.glow.copy(alpha = 0f)), Offset(0.36f, 0.34f), 0.5f))
    if (alloy === iron) clipPath(face) { rust() }
    drawPath(face, diagonal(alloy.lip), style = Stroke(0.02f))
    clipPath(edge) { drawPath(edge, diagonal(alloy.line), style = Stroke(0.014f)) }

    // Engraved: dark, with the light caught by the lower edge.
    val up = if (dots > 0) -0.04f else 0f
    stamp(figure(medal, side, SolidColor(alloy.shine)), Offset(0.007f, up + 0.009f))
    stamp(figure(medal, side, diagonal(alloy.ink)), Offset(0f, up))
    for (i in 0..<dots) {
        val at = Offset(0.5f + (i - (dots - 1) / 2f) * 0.075f, 0.805f)
        drawCircle(alloy.shine, 0.021f, at + Offset(0.004f, 0.005f))
        drawCircle(alloy.ink[0], 0.02f, at)
    }
}

private fun DrawScope.rust() {
    val chance = Chance(77)
    repeat(260) {
        val color = if (chance.next() > 0.45f) Color(150, 72, 28).copy(alpha = 0.1f + chance.next() * 0.28f)
        else Color(10, 5, 3).copy(alpha = 0.1f + chance.next() * 0.25f)
        val at = Offset(chance.next(), chance.next())
        drawCircle(color, 0.003f + chance.next() * chance.next() * 0.03f, at)
    }
}

/** An image over the whole medal, moved by a part of it. */
private fun DrawScope.stamp(image: ImageBitmap, by: Offset = Offset.Zero) =
    translate(by.x, by.y) { drawImage(image, dstSize = IntSize(1, 1)) }

/** The figure alone, painted all together: its parts do not show where they meet. */
private fun figure(medal: Medal, side: Int, paint: Brush) = texture(side, side, side.toFloat()) {
    translate(0.5f - FIGURE / 2, 0.5f - FIGURE / 2) { scale(FIGURE / 24, FIGURE / 24, Offset.Zero) { figure(medal) } }
    drawRect(paint, Offset.Zero, Size(1f, 1f), blendMode = BlendMode.SrcIn)
}

private val ink = Color.Black

private fun DrawScope.fill(data: String, hollow: Boolean = false) {
    val path = PathParser().parsePathString(data).toPath()
    if (hollow) path.fillType = PathFillType.EvenOdd
    drawPath(path, ink)
}

private fun DrawScope.line(data: String, width: Float) =
    drawPath(PathParser().parsePathString(data).toPath(), ink, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

/** From an angle to another, in radians. */
private fun DrawScope.arc(x: Float, y: Float, radius: Float, from: Float, to: Float, width: Float) {
    val degrees = 180 / PI.toFloat()
    drawArc(
        ink, from * degrees, (to - from) * degrees, false, Offset(x - radius, y - radius), Size(radius * 2, radius * 2), style = Stroke(width),
    )
}

/** In a square of 24. */
private fun DrawScope.figure(medal: Medal) {
    when (medal) {
        Medal.Regular -> {
            fill("M4.5 8h11.5v7.5a4.5 4.5 0 0 1-4.5 4.5H9a4.5 4.5 0 0 1-4.5-4.5z")
            arc(16.3f, 12f, 3.1f, -1.5f, 1.5f, 2f)
            for (x in listOf(7.6f, 10.3f, 13f)) line("M$x 6q-1.4-1.3 0-2.4q1.2-.9 0-2", 1.5f)
        }
        Medal.Winner -> {
            fill("M7 3h10v7a5 5 0 0 1-10 0zM10.9 14h2.2v4h-2.2zM7.8 18h8.4v2.8H7.8z")
            arc(6.6f, 7.3f, 2.7f, 1.2f, 5f, 1.9f)
            arc(17.4f, 7.3f, 2.7f, -1.85f, 1.9f, 1.9f)
        }
        Medal.Streak -> fill(
            "M12.8 1.5c.4 3.7 5.7 5.8 5.7 11.7a6.5 6.5 0 0 1-13 0c0-2.6 1.3-4.6 2.9-6.1.1 1.8.7 2.9 1.7 3.4C9.9 7.3 10.5 3.8 12.8 1.5z" +
                "M12.2 12.5c-1.5 1.2-2.5 2.5-2.5 3.9a2.5 2.5 0 0 0 5 0c0-1.4-1-2.7-2.5-3.9z",
            hollow = true,
        )
        Medal.Yahtzee -> {
            val die = Path().apply {
                fillType = PathFillType.EvenOdd
                addRoundRect(RoundRect(3.5f, 3.5f, 20.5f, 20.5f, CornerRadius(4.5f)))
                for ((x, y) in listOf(8f to 8f, 16f to 8f, 12f to 12f, 8f to 16f, 16f to 16f)) addOval(Rect(Offset(x, y), 1.65f))
            }
            drawPath(die, ink)
        }
        Medal.Score -> fill("M9 9.5L1.8 20.5h20.4L16 11.6l-2.6 4zM8.2 1.5h1.5v7H8.2zM9.7 1.8l6.3 2.2-6.3 2.3z")
        Medal.Bonus -> fill(
            "M12 1.8l8 3v6c0 5.5-3.4 9.4-8 11.4-4.6-2-8-5.9-8-11.4v-6zM10.8 7.5v3.3H7.5v2.4h3.3v3.3h2.4v-3.3h3.3v-2.4h-3.3V7.5z",
            hollow = true,
        )
        Medal.Nemesis -> {
            drawPath(sword(42f), ink)
            // Room around the one in front.
            drawPath(sword(-42f), ink, style = Stroke(1.5f, join = StrokeJoin.Round), blendMode = BlendMode.Clear)
            drawPath(sword(-42f), ink)
        }
        Medal.Group -> {
            drawCircle(ink, 2.4f, Offset(4.7f, 9.2f))
            drawCircle(ink, 2.4f, Offset(19.3f, 9.2f))
            fill(
                "M.6 18.5c0-3.5 1.7-5.8 4.1-5.8.8 0 1.5.2 2.1.7-1.2 1.3-1.9 3-2 5.1z" +
                    "M23.4 18.5c0-3.5-1.7-5.8-4.1-5.8-.8 0-1.5.2-2.1.7 1.2 1.3 1.9 3 2 5.1z" +
                    "M6.2 20c0-4.5 2.4-7.5 5.8-7.5s5.8 3 5.8 7.5z",
            )
            drawCircle(ink, 3.3f, Offset(12f, 7.8f))
        }
        Medal.Comeback -> {
            line("M2.8 6.5L8.5 17.5L12.2 12.8L18 6.6", 3f)
            fill("M13.2 4.3l8.6-1.9-1.6 8.7z")
        }
        Medal.PhotoFinish -> {
            fill("M3.5 2h2v20h-2z")
            for (y in 0..<4) for (x in 0..<5) {
                if ((x + y) % 2 == 0) drawRect(ink, Offset(5.5f + x * 3.1f, 3 + y * 2.9f), Size(3.15f, 2.95f))
            }
            drawRect(ink, Offset(5.9f, 3.4f), Size(14.7f, 10.8f), style = Stroke(0.9f))
        }
        Medal.Zeros -> drawOval(ink, Offset(6.8f, 4f), Size(10.4f, 16f), style = Stroke(4.2f))
    }
}

private fun sword(degrees: Float) = PathParser()
    .parsePathString("M12 .6l1.5 2.2v10.7h-3V2.8zM7.8 13.5h8.4v2h-8.4zM11 15.5h2v3.8h-2zM12 19a1.7 1.7 0 1 0 .01 0z").toPath().apply {
        transform(
            Matrix().apply {
                translate(12f, 12f)
                rotateZ(degrees)
                translate(-12f, -11.5f)
            },
        )
    }

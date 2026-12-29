package it.federicoraponi.yatzo.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as BitmapCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin

/**
 * The materials of the rarest dice and avatars, built like the gold: a raised rim,
 * a face with its own texture, engraved pips and a light that crosses them.
 * [bit] and [avatar] are the same numbers as on the server.
 */
enum class Treasure(val bit: Int, val avatar: Int, internal val ink: Color, internal val glow: Color, internal val sheen: Float) {
    Carbon(8, 11, Color.White, Color.Black, 0.42f),
    Crystal(16, 12, Color(0xFF062B52), Color.White, 0.85f),
    Electric(32, 13, Color(0xFFEEFAFF), Color(0xFF020822), 0.4f),
    Lava(64, 14, Color(0xFFFFF3DC), Color(0xFF1A0500), 0.22f),
    Galaxy(128, 15, Color.White, Color(0xFF0D0630), 0.45f);

    companion object {
        fun ofAvatar(avatar: Int) = entries.find { it.avatar == avatar }
    }
}

/** The avatar of [Treasure.Crystal] is not won with its dice, so it has its own bit. */
const val CRYSTAL_AVATAR_BIT = 256

/** How long the light keeps moving after something has happened: two whole crossings. */
private const val AWAKE = 9_000f
private const val CROSSING = 4_500f

/** Die number [index]: each one is cut from another piece. The light wakes up when [face] changes. */
@Composable
internal fun TreasureDie(treasure: Treasure, index: Int, face: Int, size: Dp, modifier: Modifier) {
    val time = rememberTime(face)
    Box(modifier.size(size)) {
        TreasurePlate(treasure, index, avatar = false, time) {
            val side = size.toPx()
            val pip = Textures.of(listOf(treasure, PIPS_ONLY), side.toInt(), PIP_ROOM) { pip(treasure, Offset(PIP_ROOM / 2, PIP_ROOM / 2)) }
            for (seat in seats[face - 1]) {
                drawImage(pip, Offset(0.293f + seat % 3 * 0.207f, 0.293f + seat / 3 * 0.207f) * side - Offset(pip.width / 2f, pip.height / 2f))
            }
        }
    }
}

/** The shape of a player. It moves only when [lively]: many of them at once would be too much. */
@Composable
internal fun TreasureAvatar(treasure: Treasure, size: Dp, lively: Boolean, modifier: Modifier, letter: @Composable BoxScope.() -> Unit) {
    val time = rememberTime(if (lively) Unit else null, forever = true)
    Box(modifier.size(size), Alignment.Center) {
        TreasurePlate(treasure, 1, avatar = true, time) {
            // Behind the letter, so that it can always be read.
            if (treasure != Treasure.Crystal) {
                val halo = Brush.radialGradient(listOf(treasure.glow.copy(alpha = 0.6f), treasure.glow.copy(alpha = 0f)), center, this.size.minDimension * 0.3f)
                drawCircle(halo, this.size.minDimension * 0.3f)
            }
        }
        letter()
    }
}

/** Milliseconds, moving for a while after each new [cue]. Null, or animations turned off on the device: still. */
@Composable
internal fun rememberTime(cue: Any?, forever: Boolean = false): FloatState {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(cue) {
        if (cue == null || coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
            time.floatValue = 0f // never with the light halfway
            return@LaunchedEffect
        }
        val from = time.floatValue % CROSSING
        val until = if (forever) Float.MAX_VALUE else AWAKE
        val start = withFrameMillis { it }
        while (time.floatValue < until) withFrameMillis { time.floatValue = minOf(from + (it - start), until) }
    }
    return time
}

/** [marks] go between the texture and the light. Whatever does not move is drawn only once. */
@Composable
private fun BoxScope.TreasurePlate(treasure: Treasure, piece: Int, avatar: Boolean, time: FloatState, marks: DrawScope.() -> Unit) {
    val edge = remember(treasure, avatar) { if (avatar) treasure.shape(1f) else rounded(0.003f) }
    val face = remember(treasure, avatar) { if (avatar) treasure.shape(0.88f) else rounded(0.06f) }
    Canvas(Modifier.matchParentSize()) {
        val side = size.minDimension
        if (side < 1f) return@Canvas
        drawImage(Textures.of(listOf(treasure, piece, avatar), side.toInt()) { plate(treasure, edge, face, piece) })
        val now = time.floatValue
        // Only simple brushes from here on, at every frame: a radial one with four colors crashes the graphics of the Android emulator.
        if (treasure == Treasure.Electric) {
            scale(side, side, Offset.Zero) { bolts(piece, avatar, now) }
            drawImage(Textures.of(listOf(treasure, FRAME, avatar), side.toInt()) { frame(treasure, edge, face) })
        }
        scale(side, side, Offset.Zero) {
            if (treasure == Treasure.Lava) {
                val heat = 0.09f + 0.09f * sin(now / 900 + piece)
                drawPath(face, radial(Offset(0.5f, 0.55f), 0.6f, 0f to Color(1f, 0.47f, 0.08f, heat), 1f to Color(1f, 0.24f, 0f, 0f)))
            }
        }
        marks()
        scale(side, side, Offset.Zero) { sheen(edge, now, treasure.sheen) }
    }
}

/** The light that crosses a shape one unit wide, when it is over it. */
internal fun DrawScope.sheen(edge: Path, now: Float, strength: Float) {
    val x = -0.6f + 3.8f * (now % CROSSING / CROSSING)
    if (x <= -0.4f || x >= 1.1f) return
    val light = Color.White.copy(alpha = strength)
    val none = Color.White.copy(alpha = 0f)
    drawPath(edge, Brush.linearGradient(listOf(none, light, none), Offset(x, 0f), Offset(x + 0.32f, 0.16f)))
}

/** In place of the number of a piece, in [Textures]. */
private const val FRAME = -1
private const val PIPS_ONLY = -2

/** Drawn once for each size: they are made of hundreds of pieces. The oldest ones make room for the others. */
internal object Textures {
    private const val MOST = 90
    private val kept = LinkedHashMap<List<Any>, ImageBitmap>()

    fun of(what: List<Any>, side: Int, part: Float = 1f, draw: DrawScope.() -> Unit): ImageBitmap {
        val key = what + side
        val image = kept.remove(key) ?: ceil(side * part).toInt().let { texture(it, it, side.toFloat(), draw) }
        kept[key] = image
        if (kept.size > MOST) kept.remove(kept.keys.first())
        return image
    }
}

/** An image drawn with [unit] pixels as the measure. */
internal fun texture(width: Int, height: Int, unit: Float, draw: DrawScope.() -> Unit): ImageBitmap {
    val image = ImageBitmap(width, height)
    CanvasDrawScope().draw(
        Density(1f), LayoutDirection.Ltr, BitmapCanvas(image), Size(width.toFloat(), height.toFloat()),
    ) { scale(unit, unit, Offset.Zero) { draw() } }
    return image
}

// Light from the top left, as on the gold.
private class Metal(val rim: List<Color>, val line: List<Color>, val lip: List<Color>)

private fun colors(vararg argb: Long) = argb.map(::Color)

private val metals = mapOf(
    Treasure.Carbon to Metal(
        colors(0xFFEEF1F4, 0xFF5B6168, 0xFF08090A), colors(0xFFFFFFFF, 0xFF4A5057, 0xFF000000), colors(0xFF000000, 0xFF3A3F45, 0xFFC3CAD1),
    ),
    Treasure.Crystal to Metal(
        colors(0xFFFFFFFF, 0xFFB4D6E8, 0xFF3A6F99), colors(0xFFFFFFFF, 0xFF7FBFE6, 0xFF1D5688), colors(0xFF3F86BD, 0xFFC4E8FB, 0xFFFFFFFF),
    ),
    Treasure.Electric to Metal(
        colors(0xFFDCECFF, 0xFF4C6C9C, 0xFF060C1E), colors(0xFFFFFFFF, 0xFF3D6AA8, 0xFF02040C), colors(0xFF01030A, 0xFF1B3F7E, 0xFF7FD4FF),
    ),
    Treasure.Lava to Metal(
        colors(0xFFA8948A, 0xFF3D2D27, 0xFF0A0504), colors(0xFFD8C4B8, 0xFF4A342C, 0xFF000000), colors(0xFF050201, 0xFF5A2412, 0xFFFF8A3A),
    ),
    Treasure.Galaxy to Metal(
        colors(0xFFF3E4FF, 0xFF8260B4, 0xFF140A2E), colors(0xFFFFFFFF, 0xFF8A62C4, 0xFF0A041C), colors(0xFF07031A, 0xFF4A2C86, 0xFFD9B4FF),
    ),
)

private fun diagonal(colors: List<Color>) = Brush.linearGradient(colors, Offset.Zero, Offset(1f, 1f))

private fun DrawScope.plate(treasure: Treasure, edge: Path, face: Path, piece: Int) {
    drawPath(edge, diagonal(metals.getValue(treasure).rim))
    clipPath(face) {
        when (treasure) {
            Treasure.Carbon -> forgedFace(piece)
            Treasure.Crystal -> crystalFace(piece)
            Treasure.Electric -> electricFace()
            Treasure.Lava -> lavaFace(piece)
            Treasure.Galaxy -> galaxyFace(piece)
        }
    }
    frame(treasure, edge, face)
}

/** The rim alone, with a hole where the face is. */
private fun DrawScope.frame(treasure: Treasure, edge: Path, face: Path) {
    val metal = metals.getValue(treasure)
    drawPath(Path.combine(PathOperation.Difference, edge, face), diagonal(metal.rim))
    drawPath(face, diagonal(metal.lip), style = Stroke(0.018f))
    clipPath(edge) { drawPath(edge, diagonal(metal.line), style = Stroke(0.012f)) }
}

/** The same numbers at every start: a texture never changes. */
internal class Chance(private var seed: Long) {
    fun next(): Float {
        seed = seed * 16807 % 2147483647
        return (seed / 2147483647.0).toFloat()
    }

    fun around() = next() - 0.5f
}

private const val TAU = 2 * PI.toFloat()

private fun center() = Offset(0.5f, 0.5f)

internal fun polar(angle: Float, radius: Float, from: Offset = center()) = Offset(from.x + radius * cos(angle), from.y + radius * sin(angle))

private fun ring(count: Int, degrees: Float, radius: (Int) -> Float) =
    List(count) { polar((degrees + 360f / count * it) * TAU / 360, radius(it)) }

private fun rounded(inset: Float) = Path().apply {
    addRoundRect(
        RoundRect(
            inset, inset, 1 - inset, 1 - inset, CornerRadius(0.32f - inset),
        ),
    )
}

/** A polygon with its corners rounded by [radius]. */
private fun polygon(points: List<Offset>, radius: Float = 0f) = Path().apply {
    points.forEachIndexed { index, corner ->
        fun towards(other: Offset): Offset {
            val length = (other - corner).getDistance().coerceAtLeast(1e-6f)
            return corner + (other - corner) * (minOf(radius, length / 2) / length)
        }
        val start = towards(points[(index + points.size - 1) % points.size])
        val end = towards(points[(index + 1) % points.size])
        if (index == 0) moveTo(start.x, start.y) else lineTo(start.x, start.y)
        if (radius > 0) quadraticTo(corner.x, corner.y, end.x, end.y)
    }
    close()
}

private val rock = floatArrayOf(0.49f, 0.46f, 0.5f, 0.455f, 0.485f, 0.47f, 0.5f, 0.46f, 0.48f)

private fun Treasure.shape(scale: Float): Path = when (this) {
    Treasure.Carbon -> polygon(ring(6, -90f) { 0.5f * scale }, 0.12f)
    Treasure.Crystal -> polygon(ring(8, 22.5f) { 0.5f * scale }, 0.03f)
    Treasure.Electric -> polygon(ring(20, -90f) { (if (it % 2 == 1) 0.41f else 0.5f) * scale }, 0.035f)
    Treasure.Lava -> polygon(ring(rock.size, -80f) { rock[it] * scale }, 0.15f)
    Treasure.Galaxy -> Path().apply { addOval(Rect(center(), 0.498f * scale)) }
}

private fun DrawScope.square(brush: Brush) = drawRect(brush, Offset.Zero, Size(1f, 1f))

private fun radial(center: Offset, radius: Float, vararg stops: Pair<Float, Color>) = Brush.radialGradient(*stops, center = center, radius = radius)

/** Soft reflections around the centre, where the gold has its own. */
private fun DrawScope.reflections(vararg colors: Long) {
    val at = floatArrayOf(0f, 0.08f, 0.17f, 0.24f, 0.31f, 0.42f, 0.52f, 0.60f, 0.70f, 0.76f, 0.83f, 0.92f, 1f)
    square(Brush.sweepGradient(*Array(at.size) { at[it] to Color(colors[it]) }, center = center()))
}

private fun DrawScope.forgedFace(piece: Int) {
    square(Brush.linearGradient(colors(0xFF141618, 0xFF141618)))
    chips(Chance(991L + piece * 77))
    reflections(
        0x10FFFFFF, 0x66000000, 0x22000000, 0x4DFFFFFF, 0x12FFFFFF, 0x55000000, 0x22FFFFFF, 0x55000000, 0x1CFFFFFF, 0x55FFFFFF,
        0x10000000, 0x70000000, 0x10FFFFFF,
    )
    square(radial(Offset(0.3f, 0.26f), 0.5f, 0f to Color(0x3DFFFFFF), 1f to Color(0x00FFFFFF)))
}

/** Forged carbon: flakes of fibres pressed together, each one shining when it lies across the light. */
internal fun DrawScope.chips(chance: Chance, width: Float = 1f, height: Float = 1f, brightness: Float = 1f) {
    val count = (210 * width * height).toInt()
    val edge = Path()
    repeat(count) { number ->
        val large = number < count * 0.57f
        val at = Offset(chance.next() * (width + 0.1f) - 0.05f, chance.next() * (height + 0.1f) - 0.05f)
        val angle = chance.next() * PI.toFloat()
        val length = (if (large) 0.15f else 0.085f) * (0.6f + chance.next() * 0.8f)
        val half = (if (large) 0.055f else 0.026f) * (0.6f + chance.next() * 0.8f)
        val across = abs(cos(angle - 0.75f + chance.around() * 0.5f))
        val shine = across * across * 0.8f + chance.next() * 0.12f
        fun grey(part: Float): Color {
            val level = (16 + minOf(1f, shine * part) * 150 * brightness).toInt()
            return Color(level, level + 3, level + 7)
        }
        fun torn() = chance.around() * half * 0.9f
        edge.reset()
        edge.moveTo(-length + torn(), -half)
        edge.lineTo(-length * 0.2f, -half + torn() * 0.35f)
        edge.lineTo(length + torn(), -half * 0.9f)
        edge.lineTo(length * 1.04f + torn(), half * 0.2f)
        edge.lineTo(length + torn(), half)
        edge.lineTo(0f, half + torn() * 0.35f)
        edge.lineTo(-length + torn(), half * 0.9f)
        edge.lineTo(-length * 1.05f + torn(), 0f)
        edge.close()
        drawContext.canvas.save()
        drawContext.transform.translate(at.x, at.y)
        drawContext.transform.rotate(angle * 360 / TAU, Offset.Zero)
        drawContext.transform.translate(0.004f, 0.006f)
        drawPath(edge, Color(0x99000000))
        drawContext.transform.translate(-0.004f, -0.006f)
        drawPath(
            edge,
            Brush.linearGradient(listOf(grey(0.45f), grey(1.15f), grey(0.6f), grey(0.95f), grey(0.3f)), Offset(-length, -half), Offset(length, half)),
        )
        for (fibre in -3..3) {
            val y = fibre * half / 3.6f
            drawLine(if (fibre % 2 == 0) Color(0x3C000000) else Color(0x16FFFFFF), Offset(-length * 0.94f, y), Offset(length * 0.94f, y + torn() * 0.1f), 0.0022f)
        }
        drawContext.canvas.restore()
    }
}

private val tones = listOf(
    colors(0xFFFFFFFF, 0xFFD6EEFA), colors(0xFFF2FBFF, 0xFFA9D3EA), colors(0xFFC3E2F2, 0xFF7FB4D6), colors(0xFFE6F6FD, 0xFFBCDFF0),
    colors(0xFF7EAFD0, 0xFF3F7AA8), colors(0xFFA4CCE4, 0xFF5D97C0), colors(0xFFFFFFFF, 0xFFEAF7FD), colors(0xFF3F739E, 0xFF173F68),
)

/** A brilliant cut: every facet takes the light in its own way. */
private fun DrawScope.crystalFace(piece: Int) {
    val chance = Chance(77L + piece * 13)
    square(Brush.linearGradient(colors(0xFFCFEAF8, 0xFFCFEAF8)))
    fun facet(contrast: Float, points: List<Offset>) {
        val middle = points.reduce(Offset::plus) / points.size.toFloat()
        val light = (1 - middle.x - middle.y) * 0.9f + chance.around() * 1.15f * contrast
        val some = when {
            light > 0.32f -> intArrayOf(0, 6, 1)
            light > 0.05f -> intArrayOf(1, 3, 0, 2)
            light > -0.25f -> intArrayOf(2, 3, 5, 1)
            else -> intArrayOf(4, 5, 7, 2)
        }
        val tone = tones[some[(chance.next() * some.size).toInt().coerceAtMost(some.lastIndex)]]
        val angle = chance.next() * TAU
        val shape = polygon(points)
        drawPath(shape, Brush.linearGradient(tone, polar(angle, -0.13f, middle), polar(angle, 0.13f, middle)))
        drawPath(shape, Color(0x8CFFFFFF), style = Stroke(0.0035f))
    }
    val girdle = ring(16, 11.25f) { 0.72f }
    val crown = ring(16, 11.25f) { if (it % 2 == 1) 0.40f else 0.355f }
    val bezel = ring(8, 0f) { 0.335f }
    val table = ring(8, 22.5f) { 0.245f }
    val heart = ring(8, 0f) { 0.12f }
    for (i in 0..<16) {
        val next = (i + 1) % 16
        facet(1f, listOf(girdle[i], girdle[next], crown[i]))
        facet(1f, listOf(girdle[next], crown[i], crown[next]))
    }
    for (i in 0..<16) facet(1f, listOf(crown[i], crown[(i + 1) % 16], bezel[(i + 2) / 2 % 8]))
    for (i in 0..<8) {
        val next = (i + 1) % 8
        facet(0.9f, listOf(crown[i * 2], crown[i * 2 + 1], bezel[next], bezel[i]))
        facet(0.8f, listOf(bezel[i], bezel[next], table[i]))
    }
    for (i in 0..<8) {
        val next = (i + 1) % 8
        facet(0.8f, listOf(table[i], table[next], heart[next]))
        facet(0.7f, listOf(table[i], heart[i], heart[next]))
        facet(0.6f, listOf(heart[i], heart[next], center()))
    }
    val top = polygon(table, 0.004f)
    drawPath(top, Color(0xB0E9F7FE))
    drawPath(top, Color(0xE0FFFFFF), style = Stroke(0.007f))
    // Light split into its colors.
    for ((at, half) in listOf(Offset(0.17f, 0.72f) to 0.16f, Offset(0.80f, 0.24f) to 0.15f, Offset(0.74f, 0.83f) to 0.12f)) {
        drawPath(
            polygon(listOf(at + Offset(-half, 0f), at + Offset(0f, -half * 0.7f), at + Offset(half, 0f), at + Offset(0f, half * 0.7f))),
            Brush.linearGradient(
                colors(0xFFFFFFFF, 0xFFFFB3D6, 0xFFFFE7A3, 0xFFB3FFD9, 0xFFB9C4FF, 0xFFFFFFFF),
                at + Offset(-half, half * 0.5f), at + Offset(half, -half * 0.5f),
            ),
            blendMode = BlendMode.Multiply,
        )
    }
    square(radial(Offset(0.27f, 0.24f), 0.27f, 0f to Color(0xE0FFFFFF), 1f to Color(0x00FFFFFF)))
    for ((at, long) in listOf(Offset(0.79f, 0.17f) to 0.075f, Offset(0.2f, 0.8f) to 0.052f)) {
        val thin = long * 0.09f
        drawPath(polygon(listOf(at + Offset(-long, 0f), at + Offset(0f, -thin), at + Offset(long, 0f), at + Offset(0f, thin))), Color(0xE8FFFFFF))
        drawPath(polygon(listOf(at + Offset(0f, -long), at + Offset(thin, 0f), at + Offset(0f, long), at + Offset(-thin, 0f))), Color(0xE8FFFFFF))
    }
}

private fun DrawScope.electricFace() {
    square(Brush.radialGradient(colors(0xFF1D4FAE, 0xFF0D2768, 0xFF050D2C, 0xFF02040F), center(), 0.6f))
    reflections(
        0x185AA9FF, 0x55000000, 0x105AA9FF, 0x509FDCFF, 0x145AA9FF, 0x50000000, 0x225AA9FF, 0x50000000, 0x185AA9FF, 0x4AB4E6FF,
        0x10000000, 0x60000000, 0x185AA9FF,
    )
}

/** The part of a square nearer to [seed] than to the others. */
private fun cell(seed: Offset, others: List<Offset>): List<Offset> {
    var shape = listOf(Offset(-0.1f, -0.1f), Offset(1.1f, -0.1f), Offset(1.1f, 1.1f), Offset(-0.1f, 1.1f))
    for (other in others) {
        if (other == seed) continue
        val way = other - seed
        val half = (seed + other) / 2f
        fun beyond(p: Offset) = (p.x - half.x) * way.x + (p.y - half.y) * way.y
        shape = buildList {
            shape.forEachIndexed { index, a ->
                val b = shape[(index + 1) % shape.size]
                val u = beyond(a)
                val v = beyond(b)
                if (u <= 0) add(a)
                if (u * v < 0) add(a + (b - a) * (u / (u - v)))
            }
        }
    }
    return shape
}

/** Slabs of rock floating on the magma. */
private fun DrawScope.lavaFace(piece: Int) {
    val chance = Chance(4242L + piece * 31)
    square(Brush.radialGradient(colors(0xFFFFB52E, 0xFFFF8A1C, 0xFFF2560A, 0xFFB02200), center(), 0.62f))
    val seeds = List(16) { Offset((it % 4 + 0.5f + chance.around() * 0.75f) / 4, (it / 4 + 0.5f + chance.around() * 0.75f) / 4) }
    for (seed in seeds) {
        val slab = cell(seed, seeds)
        if (slab.size < 3) continue
        val middle = slab.reduce(Offset::plus) / slab.size.toFloat()
        fun shrunk(by: Float) = slab.map { middle + (it - middle) * (1 - by / (it - middle).getDistance()).coerceAtLeast(0.2f) }
        drawPath(polygon(shrunk(0.007f), 0.02f), Color(0xFF5C1200))
        val top = polygon(shrunk(0.014f), 0.028f)
        val tint = chance.next() * 0.5f + 0.75f
        fun stone(r: Int, g: Int, b: Int) = Color((r * tint).toInt(), (g * tint).toInt(), (b * tint).toInt())
        val reach = Offset(0.13f, 0.13f)
        drawPath(top, Brush.linearGradient(listOf(stone(104, 96, 92), stone(52, 46, 44), stone(17, 14, 13)), middle - reach, middle + reach))
        clipPath(top) {
            repeat(46) {
                val at = middle + Offset(chance.around() * 0.36f, chance.around() * 0.36f)
                val radius = 0.003f + chance.next() * 0.011f
                drawCircle(Color(0x4A000000), radius, at + Offset(0.003f, 0.003f))
                drawCircle(if (chance.next() > 0.5f) Color(0x1CFFE6D5) else Color(0x551A0E0A), radius * 0.8f, at)
            }
        }
        drawPath(top, Brush.linearGradient(colors(0x7ACDB5A7, 0x206A4A3A, 0x88FF6A1A), middle - reach, middle + reach), style = Stroke(0.007f))
    }
    reflections(
        0x08FFFFFF, 0x55000000, 0x10000000, 0x3CFFE9D5, 0x08FFFFFF, 0x50000000, 0x12FFFFFF, 0x44000000, 0x0CFFFFFF, 0x36FFE9D5,
        0x10000000, 0x60000000, 0x08FFFFFF,
    )
}

/** A spiral of nebulas and stars, under glass. */
private fun DrawScope.galaxyFace(piece: Int) {
    val chance = Chance(313L + piece * 57)
    square(Brush.radialGradient(colors(0xFF3A1F78, 0xFF1C1050, 0xFF0A0628, 0xFF04020F), center(), 0.62f))
    drawContext.canvas.save()
    drawContext.transform.translate(0.5f, 0.5f)
    drawContext.transform.rotate((-0.5f + piece * 0.9f) * 360 / TAU, Offset.Zero)
    drawContext.transform.scale(1f, 0.72f, Offset.Zero)
    fun cloud(at: Offset, radius: Float, vararg stops: Pair<Float, Color>) = drawCircle(radial(at, radius, *stops), radius, at, blendMode = BlendMode.Plus)
    repeat(190) { number ->
        val along = chance.next()
        val radius = 0.05f + along * 0.50f
        val angle = number % 2 * PI.toFloat() + ln(radius + 0.05f) * 2.6f + chance.around() * 0.65f
        val color = if (along < 0.28f) Color(255, 176, 120) else if (along < 0.6f) Color(206, 84, 190) else Color(70, 104, 255)
        val spread = 0.035f + chance.next() * 0.06f
        cloud(polar(angle, radius, Offset.Zero), spread, 0f to color.copy(alpha = 0.20f + chance.next() * 0.12f), 1f to color.copy(alpha = 0f))
    }
    cloud(Offset.Zero, 0.17f, 0f to Color(0xF0FFF4DC), 0.5f to Color(0x88FFB98A), 1f to Color(0x00FF7AC8))
    drawContext.canvas.restore()
    val light = longArrayOf(0xFFFFFFFF, 0xFFCFE0FF, 0xFFFFE3C4)
    repeat(120) { number ->
        val drawn = chance.next()
        val bright = drawn * drawn * drawn * drawn
        val at = Offset(chance.next(), chance.next())
        drawCircle(Color(light[number % 3]).copy(alpha = if (bright > 0.3f) 1f else 0.63f), 0.0016f + bright * 0.0065f, at)
        if (bright > 0.6f) cloud(at, 0.022f, 0f to Color(0x70CFE0FF), 1f to Color(0x00CFE0FF))
    }
    reflections(
        0x08FFFFFF, 0x40000000, 0x10000000, 0x3CFFFFFF, 0x08FFFFFF, 0x40000000, 0x10FFFFFF, 0x38000000, 0x0CFFFFFF, 0x34FFFFFF,
        0x08000000, 0x48000000, 0x08FFFFFF,
    )
}

private val seats = listOf(
    intArrayOf(4), intArrayOf(0, 8), intArrayOf(0, 4, 8), intArrayOf(0, 2, 6, 8), intArrayOf(0, 2, 4, 6, 8), intArrayOf(0, 2, 3, 5, 6, 8),
)

private const val PIP = 0.068f

/** A pip with the dark around it. */
private const val PIP_ROOM = PIP * 4

private fun DrawScope.pip(treasure: Treasure, at: Offset) {
    val corner = Offset(PIP, PIP)
    fun slope(from: Long, to: Long) = Brush.linearGradient(colors(from, to), at - corner, at + corner)
    when (treasure) {
        // A steel stud, in the dark to stand out from the brightest flakes.
        Treasure.Carbon -> {
            val dark = Color(0xFF060708)
            drawCircle(radial(at, PIP * 1.8f, 0f to dark, 0.6f to dark.copy(alpha = 0.9f), 1f to dark.copy(alpha = 0f)), PIP * 1.8f, at)
            drawCircle(slope(0xFF000000, 0xFFAAB1B8), PIP * 1.16f, at)
            val steel = colors(0xFFDDE1E4, 0xFFA9AFB5, 0xFFE2E5E8, 0xFFFFFFFF, 0xFFAEB4BA, 0xFFF3F5F6, 0xFFFFFFFF, 0xFFA2A9AF, 0xFFDDE1E4)
            drawCircle(Brush.sweepGradient(steel, at), PIP, at)
        }
        Treasure.Crystal -> {
            drawCircle(Color.White, PIP * 1.06f, at + corner * 0.12f)
            drawCircle(slope(0xFF04203F, 0xFF1F6BB0), PIP, at)
            drawCircle(Color(0xB0FFFFFF), PIP * 0.2f, at - Offset(PIP * 0.35f, PIP * 0.38f))
        }
        Treasure.Electric -> {
            drawCircle(slope(0xFF000000, 0xFF5FC6FF), PIP * 1.14f, at)
            drawCircle(Brush.radialGradient(colors(0xFFFFFFFF, 0xFFD5F8FF, 0xFF5FD8FF, 0xFF1590E0), at, PIP), PIP, at)
        }
        // A pool of magma, in the dark to stand out from the cracks.
        Treasure.Lava -> {
            val dark = Color(0xFF0B0503)
            drawCircle(radial(at, PIP * 1.65f, 0f to dark, 0.8f to dark, 1f to dark.copy(alpha = 0f)), PIP * 1.65f, at)
            drawCircle(slope(0xFF000000, 0xFFFF9A4A), PIP * 1.12f, at)
            drawCircle(Brush.radialGradient(colors(0xFFFFFEF0, 0xFFFFF0A8, 0xFFFFC23C, 0xFFFF7A12), at + corner * 0.18f, PIP * 1.15f), PIP, at)
        }
        Treasure.Galaxy -> {
            val dark = Color(0xFF07031A)
            drawCircle(radial(at, PIP * 1.9f, 0f to dark.copy(alpha = 0.88f), 0.55f to dark.copy(alpha = 0.82f), 1f to dark.copy(alpha = 0f)), PIP * 1.9f, at)
            drawCircle(Color(0xFF5A3A9C), PIP * 1.06f, at + corner * 0.12f)
            drawCircle(slope(0xFFDCCBFF, 0xFFFFFFFF), PIP, at)
        }
    }
}

/** From the widest and faintest layer of the light to its white heart: width, color and strength. */
private val glow = listOf(
    Triple(0.075f, Color(0xFF1F7BFF), 0.10f), Triple(0.036f, Color(0xFF35B4FF), 0.22f),
    Triple(0.014f, Color(0xFF8FE6FF), 0.65f), Triple(0.006f, Color.White, 1f),
)

private const val FLASH = 170f

/** Lightning inside the glass: each one lives for a moment, then strikes elsewhere. */
private fun DrawScope.bolts(piece: Int, avatar: Boolean, now: Float) {
    // They end under the frame, which is narrower than the glow.
    val reach = if (avatar) 0.385f else 0.46f
    for (number in 0..<4) {
        val moment = (now / FLASH + number * 0.37f).toLong()
        val chance = Chance((moment * 7919 % 99991 + number * 613 + piece * 97 + 1))
        repeat(4) { chance.next() }
        val strength = chance.next()
        if (strength < 0.35f) continue
        val from = chance.next() * TAU
        val to = from + 1.6f + chance.next() * 2.6f
        val way = jagged(chance, polar(from, reach), if (avatar && number < 2) center() else polar(to, reach), 5).map { it.within(reach) }
        flash(way, 1f, 0.45f + strength * 0.55f)
        val start = way[6 + (chance.next() * 16).toInt()]
        flash(jagged(chance, start, polar(chance.next() * TAU, 0.2f, start), 3).map { it.within(reach) }, 0.55f, 0.6f)
    }
}

private fun Offset.within(radius: Float): Offset {
    val way = this - center()
    val length = way.getDistance()
    return if (length <= radius) this else center() + way * (radius / length)
}

private fun DrawScope.flash(points: List<Offset>, width: Float, strength: Float) {
    val line = Path().apply { points.forEachIndexed { index, p -> if (index == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
    for ((thick, color, alpha) in glow) {
        drawPath(line, color, alpha * strength, Stroke(thick * width, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.Plus)
    }
}

/** A line broken in two again and again. */
private fun jagged(chance: Chance, from: Offset, to: Offset, times: Int): List<Offset> {
    var points = listOf(from, to)
    var swing = 0.16f
    repeat(times) {
        points = buildList {
            add(points.first())
            points.zipWithNext { a, b ->
                val length = hypot(b.x - a.x, b.y - a.y)
                val aside = chance.around() * swing * 2 * minOf(1f, length * 2.2f) / length.coerceAtLeast(1e-6f)
                add(Offset((a.x + b.x) / 2 - (b.y - a.y) * aside, (a.y + b.y) / 2 + (b.x - a.x) * aside))
                add(b)
            }
        }
        swing *= 0.55f
    }
    return points
}

/** The gold breaks from the centre, more and more as [progress] goes from 0 to 1, and something bright is underneath. */
internal fun DrawScope.cracks(progress: Float) {
    val chance = Chance(2718)
    val count = 1 + (progress * 8).toInt()
    for (number in 0..<count) {
        val angle = number * 2.4f + chance.around() * 0.5f
        val way = jagged(chance, polar(angle, 0.05f), polar(angle + chance.around() * 0.4f, 0.24f + 0.24f * progress), 4)
        val line = Path().apply { way.forEachIndexed { index, p -> if (index == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        drawPath(line, Color(0xFF3A2200), style = Stroke(0.016f, join = StrokeJoin.Round))
        drawPath(line, Color(0xFFD9F3FF), style = Stroke(0.007f, join = StrokeJoin.Round))
    }
}

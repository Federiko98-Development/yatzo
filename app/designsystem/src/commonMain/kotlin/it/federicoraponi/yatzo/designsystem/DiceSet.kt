package it.federicoraponi.yatzo.designsystem

import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp

/** How the five dice look. [bit] tells the won ones apart in the settings and in the account. */
enum class DiceSet(val bit: Int = 0, val treasure: Treasure? = null) {
    Classic, Rainbow(1), TwoTone(2), Night(4), Gold,
    Carbon(Treasure.Carbon), Crystal(Treasure.Crystal), Electric(Treasure.Electric), Lava(Treasure.Lava), Galaxy(Treasure.Galaxy);

    constructor(treasure: Treasure) : this(treasure.bit, treasure)
}

private const val CORNER = 0.32f
private const val PIPS = 0.545f

private val deep = longArrayOf(0xFFB3261E, 0xFFB05600, 0xFF2E6B2E, 0xFF1F5FA8, 0xFF6D3FA0).map(::Color)
private val pastel = longArrayOf(0xFFFFB4AB, 0xFFFFD27A, 0xFFA5D99B, 0xFFA3C9FF, 0xFFD9BAFF).map(::Color)

/** Stars of [DiceSet.Night], away from the pips: x, y and radius, in sides. */
private val stars = listOf(
    Triple(0.38f, 0.10f, 0.012f), Triple(0.88f, 0.36f, 0.016f), Triple(0.11f, 0.62f, 0.014f), Triple(0.64f, 0.90f, 0.012f),
)

/**
 * Die number [index] of a [set]. Its colors follow the theme, or change between
 * light and dark, so that it stands out on every primary container.
 */
@Composable
fun SetDie(set: DiceSet, index: Int, face: Int, size: Dp, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    when (set) {
        // The edge shows it on bright surfaces too.
        DiceSet.Classic -> PlainDie(
            face, size, colors.surfaceBright, colors.onSurface,
            modifier.border(size * 0.028f, colors.outlineVariant, RoundedCornerShape(size * CORNER)),
        )
        DiceSet.Rainbow ->
            if (dark) PlainDie(face, size, pastel[index], Color(0xFF1C1B1F), modifier)
            else PlainDie(face, size, deep[index], Color.White, modifier)
        DiceSet.TwoTone ->
            if (index < 3) PlainDie(face, size, colors.primary, colors.onPrimary, modifier)
            else PlainDie(face, size, colors.tertiary, colors.onTertiary, modifier)
        DiceSet.Night -> NightDie(face, size, if (dark) colors.primary else colors.inversePrimary, modifier)
        DiceSet.Gold -> GoldDie(face, size, modifier)
        else -> TreasureDie(set.treasure!!, index, face, size, modifier)
    }
}

@Composable
private fun PlainDie(face: Int, size: Dp, color: Color, ink: Color, modifier: Modifier) {
    Box(modifier.size(size).background(color, RoundedCornerShape(size * CORNER)), contentAlignment = Alignment.Center) {
        DicePips(face, size * PIPS, color = ink)
    }
}

/** Very dark, with the rim and the pips lit by the theme: the rim shows it on dark themes too. */
@Composable
private fun NightDie(face: Int, size: Dp, light: Color, modifier: Modifier) {
    val shape = RoundedCornerShape(size * CORNER)
    Box(
        modifier.size(size).background(lerp(Color.Black, light, 0.24f), shape).border(size * 0.028f, light, shape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val side = this.size.minDimension
            for ((x, y, radius) in stars) drawCircle(Color.White, radius * side, Offset(x, y) * side)
        }
        DicePips(face, size * PIPS, color = light)
    }
}

/** The metal and the engraved pips of the die of the home. */
@Composable
private fun GoldDie(face: Int, size: Dp, modifier: Modifier) {
    val sheen by rememberInfiniteTransition().sheen()
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val side = this.size.minDimension
            metal(rounded(side, 0f), rounded(side, side * 0.06f), sheen)
        }
        DicePips(face, size * PIPS, engraved = true)
    }
}

private fun rounded(side: Float, inset: Float) = Path().apply {
    addRoundRect(RoundRect(Rect(inset, inset, side - inset, side - inset), CornerRadius(side * CORNER - inset)))
}

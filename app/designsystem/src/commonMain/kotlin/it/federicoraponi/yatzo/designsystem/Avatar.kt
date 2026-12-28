package it.federicoraponi.yatzo.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Each avatar has its own shape and color, so nobody depends on colors alone. Same count on the server. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val avatars = listOf(
    MaterialShapes.Cookie4Sided to Color(0xFF8BD5A8),
    MaterialShapes.Sunny to Color(0xFFFFD166),
    MaterialShapes.Clover4Leaf to Color(0xFFFF9E80),
    MaterialShapes.Pentagon to Color(0xFF9CC9FF),
    MaterialShapes.Flower to Color(0xFFF7A8D0),
    MaterialShapes.Cookie9Sided to Color(0xFFC9B6FF),
    MaterialShapes.Gem to Color(0xFF7FDDE0),
    MaterialShapes.Clover8Leaf to Color(0xFFD9E27A),
    MaterialShapes.Arch to Color(0xFFE8BE96),
    MaterialShapes.Heart to Color(0xFFFFA3A3),
)

/** Avatars that everyone can pick. */
val avatarCount = avatars.size

/** A single win is not a streak yet. */
const val MIN_STREAK = 2

/** Extra avatar for who finds the golden die. Same number on the server. */
const val GOLDEN_AVATAR = 10

/**
 * Shape of a player with the first letter of the name, the [crown] of an admin
 * and the [streak] of games won in a row, from [MIN_STREAK]. The won ones move when [lively].
 * Decorative for screen readers.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Avatar(
    avatar: Int,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    dimmed: Boolean = false,
    crown: Boolean = false,
    streak: Int = 0,
    lively: Boolean = false,
) {
    val wins = streak.takeIf { it >= MIN_STREAK }
    if (crown || wins != null) {
        // The shape makes room for the badge, so nothing leaves the usual square.
        Box(modifier.size(size)) {
            Avatar(avatar, name, size = size * 0.92f, dimmed = dimmed, lively = lively)
            AvatarBadge(wins, crown, size, Modifier.align(Alignment.BottomEnd).alpha(if (dimmed) 0.4f else 1f))
        }
        return
    }
    val letter = @Composable { ink: Color, shadow: Shadow? ->
        Text(
            name.trim().take(1).uppercase(),
            color = ink,
            fontSize = (size.value * 0.42f).sp,
            style = MaterialTheme.typography.titleMediumEmphasized.copy(shadow = shadow),
        )
    }
    val base = modifier.alpha(if (dimmed) 0.4f else 1f).clearAndSetSemantics {}
    if (avatar == GOLDEN_AVATAR) {
        val drop = with(LocalDensity.current) { (size * 0.02f).toPx() }
        GoldPlate(size, base) { letter(GoldInk, Shadow(GoldShine, Offset(drop, drop), drop / 2)) }
        return
    }
    Treasure.ofAvatar(avatar)?.let { treasure ->
        val blur = with(LocalDensity.current) { (size * 0.07f).toPx() }
        TreasureAvatar(treasure, size, lively, base) { letter(treasure.ink, Shadow(treasure.glow, blurRadius = blur)) }
        return
    }
    val (shape, color) = avatars[avatar.mod(avatars.size)]
    Box(base.size(size).background(color, shape.toShape()), contentAlignment = Alignment.Center) {
        letter(Color(0xFF1D1B20), null)
    }
}

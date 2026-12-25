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
import androidx.compose.ui.graphics.Color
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

val avatarCount = avatars.size

/** Shape of a player with the first letter of the name. Decorative for screen readers. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Avatar(avatar: Int, name: String, modifier: Modifier = Modifier, size: Dp = 44.dp, dimmed: Boolean = false) {
    val (shape, color) = avatars[avatar.mod(avatars.size)]
    Box(
        modifier
            .size(size)
            .alpha(if (dimmed) 0.4f else 1f)
            .background(color, shape.toShape())
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().take(1).uppercase(),
            color = Color(0xFF1D1B20),
            fontSize = (size.value * 0.42f).sp,
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
    }
}

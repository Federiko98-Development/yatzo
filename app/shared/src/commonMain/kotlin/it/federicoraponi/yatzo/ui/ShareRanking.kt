package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.Platform
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.formatDate
import it.federicoraponi.yatzo.lobby.Award
import it.federicoraponi.yatzo.toPng
import kotlinx.coroutines.delay

/** A line of the shared ranking. Without a [position] for who abandoned the game. */
internal data class Place(val position: Int?, val avatar: Int, val name: String, val total: Int, val crown: Boolean, val streak: Int = 0)

private const val IMAGE_WIDTH = 1080f

/** Shows the picture of a ranking before it is shared. */
@Composable
internal fun ShareRanking(platform: Platform, places: List<Place>, awards: List<Award>, time: Long, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    val layer = rememberGraphicsLayer()
    var png by remember { mutableStateOf<ByteArray?>(null) }
    // Ready before the tap: browsers open the share menu only right after one.
    LaunchedEffect(Unit) {
        delay(400) // the sheet is still opening, and must draw it first
        png = layer.toImageBitmap().toPng()
    }
    FullSheet(onDismiss) {
        Box(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).drawWithContent {
                drawContent()
                // The same drawing again, larger: always sharp, whatever the screen.
                val zoom = IMAGE_WIDTH / size.width
                layer.record(size = IntSize(IMAGE_WIDTH.toInt(), (size.height * zoom).toInt())) {
                    scale(zoom, zoom, Offset.Zero) { this@drawWithContent.drawContent() }
                }
            },
        ) { RankingPicture(places, awards, formatDate(time, strings.languageTag), platform.baseUrl.substringAfter("://")) }
        BigButton(strings.shareImage, YatzoIcons.Share, enabled = png != null) {
            png?.let { platform.shareImage(it, "yatzo.png") }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RankingPicture(places: List<Place>, awards: List<Award>, date: String, site: String) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val winners = places.filter { it.position == 1 }
    Column(
        Modifier.fillMaxWidth().background(colors.primaryContainer).padding(20.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Yatzo", color = colors.onPrimaryContainer, style = MaterialTheme.typography.titleLargeEmphasized)
            Text(date, color = colors.onPrimaryContainer, style = MaterialTheme.typography.bodyMedium)
        }
        Box(
            Modifier.size(148.dp).background(colors.tertiaryContainer, MaterialShapes.Cookie12Sided.toShape()),
            Alignment.Center,
        ) {
            Row {
                for (winner in winners.take(3)) {
                    Avatar(winner.avatar, winner.name, size = if (winners.size == 1) 84.dp else 40.dp, crown = winner.crown, streak = winner.streak)
                }
            }
        }
        val names = winners.joinToString { strings.nameOrDeleted(it.name) }
        Text(
            if (winners.size == 1) strings.wins(names) else strings.tie(names),
            color = colors.onPrimaryContainer,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.headlineMediumEmphasized,
        )
        Column(Modifier.clip(RoundedCornerShape(20.dp)), Arrangement.spacedBy(2.dp)) {
            for (place in places) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (place.position == 1) colors.tertiaryContainer else colors.surfaceBright)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    Arrangement.spacedBy(12.dp),
                    Alignment.CenterVertically,
                ) {
                    val ink = when (place.position) {
                        1 -> colors.onTertiaryContainer
                        null -> colors.onSurfaceVariant
                        else -> colors.onSurface
                    }
                    Text(place.position?.toString() ?: "–", Modifier.widthIn(min = 24.dp), ink, style = MaterialTheme.typography.titleLargeEmphasized)
                    Avatar(place.avatar, place.name, Modifier.alpha(if (place.position == null) QUITTER_ALPHA else 1f), size = 36.dp, crown = place.crown, streak = place.streak)
                    Column(Modifier.weight(1f)) {
                        Text(
                            strings.nameOrDeleted(place.name),
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (place.position == null) Text(strings.hasAbandoned, color = ink, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("${place.total}", color = ink, style = MaterialTheme.typography.titleLargeEmphasized)
                }
            }
        }
        PictureAwards(awards)
        Text(site, color = colors.onPrimaryContainer, style = MaterialTheme.typography.labelMedium)
    }
}

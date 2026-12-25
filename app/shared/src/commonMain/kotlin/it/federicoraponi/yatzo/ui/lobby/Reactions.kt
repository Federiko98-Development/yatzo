package it.federicoraponi.yatzo.ui.lobby

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.lobby.Reaction
import it.federicoraponi.yatzo.ui.LocalStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

private const val SHOWN_FOR = 4_000L
private const val MAX_SHOWN = 4

private class Bubble(val id: Int, val reaction: Reaction) {
    val visible = MutableTransitionState(false).apply { targetState = true }
}

/** Phrases as they arrive, the newest at the bottom. They let taps through. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ReactionBubbles(reactions: Flow<Reaction>, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val bubbles = remember { mutableStateListOf<Bubble>() }
    LaunchedEffect(reactions) {
        var next = 0
        reactions.collect { reaction ->
            if (reaction.reaction !in strings.reactions.indices) return@collect // from a newer server
            val bubble = Bubble(next++, reaction)
            bubbles += bubble
            if (bubbles.size > MAX_SHOWN) bubbles.removeAt(0)
            launch {
                delay(SHOWN_FOR)
                bubble.visible.targetState = false
                delay(600)
                bubbles -= bubble
            }
        }
    }
    val corner = TransformOrigin(0f, 1f)
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        for (bubble in bubbles) key(bubble.id) {
            val phrase = strings.reactions[bubble.reaction.reaction]
            AnimatedVisibility(
                bubble.visible,
                enter = scaleIn(motion.fastSpatialSpec(), transformOrigin = corner) + fadeIn(),
                exit = scaleOut(transformOrigin = corner) + fadeOut(),
            ) {
                Row(
                    Modifier
                        .background(colors.inverseSurface, MaterialTheme.shapes.extraLarge)
                        .padding(start = 8.dp, top = 8.dp, end = 20.dp, bottom = 8.dp)
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    Arrangement.spacedBy(12.dp),
                    Alignment.CenterVertically,
                ) {
                    val name = bubble.reaction.name
                    if (bubble.reaction.avatar >= 0) Avatar(bubble.reaction.avatar, name, size = 40.dp)
                    else Icon(YatzoIcons.Watch, null, Modifier.padding(8.dp), colors.inverseOnSurface)
                    Column {
                        Text(name, color = colors.inverseOnSurface, style = MaterialTheme.typography.labelMedium)
                        Text(phrase, color = colors.inverseOnSurface, style = MaterialTheme.typography.titleMediumEmphasized)
                    }
                }
            }
        }
    }
}

/** Opens the phrases above itself. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ReactionButton(modifier: Modifier = Modifier, onReact: (Int) -> Unit) {
    val strings = LocalStrings.current
    var open by remember { mutableStateOf(false) }
    Column(modifier, Arrangement.spacedBy(8.dp), Alignment.End) {
        AnimatedVisibility(
            open,
            enter = scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), transformOrigin = TransformOrigin(1f, 1f)) + fadeIn(),
            exit = scaleOut(transformOrigin = TransformOrigin(1f, 1f)) + fadeOut(),
        ) {
            Column(horizontalAlignment = Alignment.End) {
                strings.reactions.forEachIndexed { index, phrase ->
                    FilledTonalButton(
                        {
                            open = false
                            onReact(index)
                        },
                        Modifier.widthIn(min = 96.dp),
                    ) { Text(phrase) }
                }
            }
        }
        SmallFloatingActionButton({ open = !open }) {
            Icon(if (open) YatzoIcons.Close else YatzoIcons.Chat, strings.react)
        }
    }
}

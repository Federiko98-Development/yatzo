package it.federicoraponi.yatzo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.CRYSTAL_AVATAR_BIT
import it.federicoraponi.yatzo.designsystem.GoldenDie
import it.federicoraponi.yatzo.designsystem.RollingPips
import it.federicoraponi.yatzo.designsystem.TurningShape
import it.federicoraponi.yatzo.game.CRYSTAL_TAPS
import it.federicoraponi.yatzo.game.DICE_TAPS
import it.federicoraponi.yatzo.game.GOLD_TAPS
import it.federicoraponi.yatzo.game.SettingsStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ESCAPE_TAPS = 24
private const val CRACK_TAPS = 499

/**
 * The die of the home. Tapping it many times is a small secret: it complains,
 * runs away, opens the dice at [DICE_TAPS] taps and turns to gold at [GOLD_TAPS].
 * Then a tap only changes the face, but the gold cracks and breaks at [CRYSTAL_TAPS].
 * It has no semantics on purpose: a screen reader would announce a useless button.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LivingLogo(size: Dp, settings: SettingsStore, onYahtzee: () -> Unit, onGold: () -> Unit, onCrystal: () -> Unit) {
    val strings by rememberUpdatedState(LocalStrings.current)
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val gold = settings.value.golden
    var rolls by remember { mutableIntStateOf(0) }
    val taps = settings.value.logoTaps
    var words by remember { mutableStateOf<String?>(null) }
    var lastWords by remember { mutableStateOf("") }
    val shake = remember { Animatable(0f) }
    val run = remember { Animatable(0f) } // sideways, in die sizes

    LaunchedEffect(words) {
        if (words == null) return@LaunchedEffect
        delay(3_000)
        words = null
    }

    fun say(text: String) {
        lastWords = text
        words = text
    }

    fun tap() {
        rolls++
        if (settings.value.golden) {
            if (settings.value.hasCrystalAvatar) return
            // The gold may come from the account, on a device where nobody has tapped.
            val count = maxOf(settings.value.logoTaps, GOLD_TAPS) + 1
            val broken = count >= CRYSTAL_TAPS
            settings.update { copy(logoTaps = count, wonDice = if (broken) wonDice or CRYSTAL_AVATAR_BIT else wonDice) }
            strings.logoComplaints[count]?.let(::say)
            if (broken) {
                if (settings.value.vibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onCrystal()
            }
            return
        }
        val count = settings.value.logoTaps + 1
        settings.update { copy(logoTaps = count, golden = count >= GOLD_TAPS) }
        if (settings.value.vibration) {
            haptics.performHapticFeedback(if (count % 5 == 0) HapticFeedbackType.LongPress else HapticFeedbackType.Confirm)
        }
        strings.logoComplaints[count]?.let(::say)
        scope.launch {
            shake.snapTo(if (count % 2 == 0) 14f else -14f)
            shake.animateTo(0f, spring(dampingRatio = 0.25f, stiffness = 500f))
        }
        when (count) {
            ESCAPE_TAPS -> scope.launch {
                delay(700)
                run.animateTo(3f, tween(450))
                run.snapTo(-3f)
                delay(900)
                run.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 120f))
            }
            DICE_TAPS -> onYahtzee()
            GOLD_TAPS -> {
                say(strings.goldenFound)
                onGold()
            }
        }
    }

    Box(contentAlignment = Alignment.BottomCenter) {
        val moving = Modifier
            .graphicsLayer {
                translationX = run.value * this.size.width
                rotationZ = shake.value + run.value * 180
            }
            .pointerInput(Unit) { detectTapGestures { tap() } }
        if (gold) {
            val broken = (taps - CRACK_TAPS).toFloat() / (CRYSTAL_TAPS - CRACK_TAPS)
            GoldenDie(size, rolls, moving, cracks = if (settings.value.hasCrystalAvatar) 0f else broken.coerceIn(0f, 1f))
        } else {
            // It gets redder and redder until the dice come out.
            val anger = if (taps < DICE_TAPS) taps.toFloat() / DICE_TAPS else 0f
            TurningShape(size, lerp(colors.primaryContainer, colors.errorContainer, anger), moving) {
                RollingPips(size * 0.42f, rolls, color = lerp(colors.onPrimaryContainer, colors.onErrorContainer, anger))
            }
        }
        AnimatedVisibility(
            words != null,
            Modifier.offset(y = 28.dp),
            enter = scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeIn(),
            exit = scaleOut() + fadeOut(),
        ) {
            // Not a Surface: that one would swallow the taps meant for the die.
            Text(
                lastWords,
                Modifier
                    .background(colors.inverseSurface, MaterialTheme.shapes.extraLarge)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                color = colors.inverseOnSurface,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
        }
    }
}

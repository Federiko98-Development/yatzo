package it.federicoraponi.yatzo.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable

/** Colors taken from the wallpaper, or null where the system has none. */
@Composable
internal expect fun systemColorScheme(dark: Boolean): ColorScheme?

/** True when the device can take the app colors from the wallpaper. */
expect val supportsDynamicColor: Boolean

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YatzoTheme(dark: Boolean, dynamicColor: Boolean, content: @Composable () -> Unit) {
    val own = if (dark) YatzoDarkColors else YatzoLightColors
    MaterialExpressiveTheme(
        colorScheme = if (dynamicColor) systemColorScheme(dark) ?: own else own,
        motionScheme = MotionScheme.expressive(),
        typography = yatzoTypography(),
        content = content,
    )
}

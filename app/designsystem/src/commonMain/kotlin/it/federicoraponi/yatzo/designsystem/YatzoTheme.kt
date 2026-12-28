package it.federicoraponi.yatzo.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Colors taken from the wallpaper, or null where the system has none. */
@Composable
internal expect fun systemColorScheme(dark: Boolean): ColorScheme?

/** True when the device can take the app colors from the wallpaper. */
expect val supportsDynamicColor: Boolean

/** The colors to choose from. [Wallpaper] only where [supportsDynamicColor], [Gold] and [Carbon] only for who has won them. */
enum class Palette { Mint, Ocean, Sunset, Plum, Cherry, Graphite, Wallpaper, Gold, Carbon }

/** What the important cards are made of, with the palettes that are prizes. */
val LocalPlate = staticCompositionLocalOf<Plate?> { null }

private val Palette.plate get() = when (this) {
    Palette.Gold -> Plate.Gold
    Palette.Carbon -> Plate.Carbon
    else -> null
}

@Composable
fun paletteColors(palette: Palette, dark: Boolean): ColorScheme {
    val own = if (dark) YatzoDarkColors else YatzoLightColors
    return when (palette) {
        Palette.Mint -> own
        Palette.Ocean -> OceanTones.scheme(dark)
        Palette.Sunset -> SunsetTones.scheme(dark)
        Palette.Plum -> PlumTones.scheme(dark)
        Palette.Cherry -> CherryTones.scheme(dark)
        Palette.Graphite -> GraphiteTones.scheme(dark)
        Palette.Wallpaper -> systemColorScheme(dark) ?: own
        Palette.Gold -> GoldTones.scheme(dark)
        Palette.Carbon -> CarbonTones.scheme(dark)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YatzoTheme(dark: Boolean, palette: Palette, content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = paletteColors(palette, dark),
        motionScheme = MotionScheme.expressive(),
        typography = yatzoTypography(),
    ) { CompositionLocalProvider(LocalPlate provides palette.plate, content = content) }
}

/**
 * The shades of a theme, from dark to light. Primary, secondary and tertiary: tones 20, 30,
 * 40, 80, 90. Neutral: 4, 6, 10, 12, 17, 20, 22, 24, 87, 90, 92, 94, 95, 96, 98.
 * Variant: 30, 50, 60, 80, 90.
 */
internal class Tones(
    private val primary: LongArray,
    private val secondary: LongArray,
    private val tertiary: LongArray,
    private val neutral: LongArray,
    private val variant: LongArray,
) {
    private val light by lazy {
        lightColorScheme(
            primary = Color(primary[2]),
            onPrimary = Color.White,
            primaryContainer = Color(primary[4]),
            onPrimaryContainer = Color(primary[1]),
            inversePrimary = Color(primary[3]),
            secondary = Color(secondary[2]),
            onSecondary = Color.White,
            secondaryContainer = Color(secondary[4]),
            onSecondaryContainer = Color(secondary[1]),
            tertiary = Color(tertiary[2]),
            onTertiary = Color.White,
            tertiaryContainer = Color(tertiary[4]),
            onTertiaryContainer = Color(tertiary[1]),
            background = Color(neutral[14]),
            onBackground = Color(neutral[2]),
            surface = Color(neutral[14]),
            onSurface = Color(neutral[2]),
            surfaceVariant = Color(variant[4]),
            onSurfaceVariant = Color(variant[0]),
            surfaceTint = Color(primary[2]),
            inverseSurface = Color(neutral[5]),
            inverseOnSurface = Color(neutral[12]),
            error = YatzoLightColors.error,
            onError = YatzoLightColors.onError,
            errorContainer = YatzoLightColors.errorContainer,
            onErrorContainer = YatzoLightColors.onErrorContainer,
            outline = Color(variant[1]),
            outlineVariant = Color(variant[3]),
            surfaceBright = Color(neutral[14]),
            surfaceContainer = Color(neutral[11]),
            surfaceContainerHigh = Color(neutral[10]),
            surfaceContainerHighest = Color(neutral[9]),
            surfaceContainerLow = Color(neutral[13]),
            surfaceContainerLowest = Color.White,
            surfaceDim = Color(neutral[8]),
        )
    }

    private val dark by lazy {
        darkColorScheme(
            primary = Color(primary[3]),
            onPrimary = Color(primary[0]),
            primaryContainer = Color(primary[1]),
            onPrimaryContainer = Color(primary[4]),
            inversePrimary = Color(primary[2]),
            secondary = Color(secondary[3]),
            onSecondary = Color(secondary[0]),
            secondaryContainer = Color(secondary[1]),
            onSecondaryContainer = Color(secondary[4]),
            tertiary = Color(tertiary[3]),
            onTertiary = Color(tertiary[0]),
            tertiaryContainer = Color(tertiary[1]),
            onTertiaryContainer = Color(tertiary[4]),
            background = Color(neutral[1]),
            onBackground = Color(neutral[9]),
            surface = Color(neutral[1]),
            onSurface = Color(neutral[9]),
            surfaceVariant = Color(variant[0]),
            onSurfaceVariant = Color(variant[3]),
            surfaceTint = Color(primary[3]),
            inverseSurface = Color(neutral[9]),
            inverseOnSurface = Color(neutral[5]),
            error = YatzoDarkColors.error,
            onError = YatzoDarkColors.onError,
            errorContainer = YatzoDarkColors.errorContainer,
            onErrorContainer = YatzoDarkColors.onErrorContainer,
            outline = Color(variant[2]),
            outlineVariant = Color(variant[0]),
            surfaceBright = Color(neutral[7]),
            surfaceContainer = Color(neutral[3]),
            surfaceContainerHigh = Color(neutral[4]),
            surfaceContainerHighest = Color(neutral[6]),
            surfaceContainerLow = Color(neutral[2]),
            surfaceContainerLowest = Color(neutral[0]),
            surfaceDim = Color(neutral[1]),
        )
    }

    fun scheme(isDark: Boolean) = if (isDark) dark else light
}

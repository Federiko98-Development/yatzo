package it.federicoraponi.yatzo

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.intl.Locale
import it.federicoraponi.yatzo.designsystem.YatzoTheme
import it.federicoraponi.yatzo.game.GuestGames
import it.federicoraponi.yatzo.game.LanguageChoice
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.game.ThemeChoice
import it.federicoraponi.yatzo.ui.EnglishStrings
import it.federicoraponi.yatzo.ui.GameScreen
import it.federicoraponi.yatzo.ui.HomeScreen
import it.federicoraponi.yatzo.ui.ItalianStrings
import it.federicoraponi.yatzo.ui.LocalStrings
import it.federicoraponi.yatzo.ui.SettingsScreen

private enum class Screen { Home, Game, Settings, TechnicalTests }

/** [onDarkTheme] tells the platform which theme is in use, to match the system bars. */
@Composable
fun App(baseUrl: String, passkeys: PasskeyClient, store: LocalStore, onDarkTheme: (Boolean) -> Unit = {}) {
    val settings = remember { SettingsStore(store) }
    val games = remember { GuestGames(store) }
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }

    val dark = when (settings.value.theme) {
        ThemeChoice.System -> isSystemInDarkTheme()
        ThemeChoice.Light -> false
        ThemeChoice.Dark -> true
    }
    LaunchedEffect(dark) { onDarkTheme(dark) }
    val strings = when (settings.value.language) {
        LanguageChoice.System -> if (Locale.current.language == "it") ItalianStrings else EnglishStrings
        LanguageChoice.Italian -> ItalianStrings
        LanguageChoice.English -> EnglishStrings
    }

    CompositionLocalProvider(LocalStrings provides strings) {
        YatzoTheme(dark, settings.value.dynamicColor) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                if (screen != Screen.Home) BackHandler { screen = Screen.Home }
                val home = { screen = Screen.Home }
                AnimatedContent(screen) { target ->
                    when (target) {
                        Screen.Home -> HomeScreen(
                            games = games,
                            settings = settings,
                            onGame = { screen = Screen.Game },
                            onSettings = { screen = Screen.Settings },
                        )
                        Screen.Game -> GameScreen(games, settings, onBack = home)
                        Screen.Settings -> SettingsScreen(
                            settings,
                            onBack = home,
                            onTechnicalTests = { screen = Screen.TechnicalTests },
                        )
                        Screen.TechnicalTests -> SpikeScreen(baseUrl, passkeys)
                    }
                }
            }
        }
    }
}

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
import it.federicoraponi.yatzo.lobby.ActiveLobby
import it.federicoraponi.yatzo.lobby.LobbyApi
import it.federicoraponi.yatzo.ui.EnglishStrings
import it.federicoraponi.yatzo.ui.GameScreen
import it.federicoraponi.yatzo.ui.HomeScreen
import it.federicoraponi.yatzo.ui.ItalianStrings
import it.federicoraponi.yatzo.ui.LocalStrings
import it.federicoraponi.yatzo.ui.SettingsScreen
import it.federicoraponi.yatzo.ui.lobby.CreateLobbyScreen
import it.federicoraponi.yatzo.ui.lobby.JoinLobbyScreen
import it.federicoraponi.yatzo.ui.lobby.LobbyScreen

private enum class Screen { Home, Game, CreateLobby, JoinLobby, Lobby, Settings, TechnicalTests }

@Composable
fun App(platform: Platform) {
    val store = platform.store
    val settings = remember { SettingsStore(store) }
    val games = remember { GuestGames(store) }
    val api = remember { LobbyApi(platform.baseUrl, store) }
    val lobby = remember { ActiveLobby(store) }
    var screen by rememberSaveable { mutableStateOf(if (lobby.open) Screen.Lobby else Screen.Home) }
    var invite by rememberSaveable { mutableStateOf<String?>(null) }

    val dark = when (settings.value.theme) {
        ThemeChoice.System -> isSystemInDarkTheme()
        ThemeChoice.Light -> false
        ThemeChoice.Dark -> true
    }
    LaunchedEffect(dark) { platform.onDarkTheme(dark) }
    LaunchedEffect(platform.invite) {
        val code = platform.invite ?: return@LaunchedEffect
        platform.invite = null
        invite = code
        screen = Screen.JoinLobby
    }
    val strings = when (settings.value.language) {
        LanguageChoice.System -> if (Locale.current.language == "it") ItalianStrings else EnglishStrings
        LanguageChoice.Italian -> ItalianStrings
        LanguageChoice.English -> EnglishStrings
    }

    fun home() {
        lobby.close()
        screen = Screen.Home
    }

    fun enter(code: String) {
        lobby.enter(code)
        screen = Screen.Lobby
    }

    CompositionLocalProvider(LocalStrings provides strings) {
        YatzoTheme(dark, settings.value.dynamicColor) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                if (screen != Screen.Home) BackHandler(::home)
                AnimatedContent(screen) { target ->
                    when (target) {
                        Screen.Home -> HomeScreen(
                            games = games,
                            settings = settings,
                            lobbyCode = lobby.code,
                            onGame = { screen = Screen.Game },
                            onLobby = { lobby.code?.let(::enter) },
                            onCreate = { screen = Screen.CreateLobby },
                            onJoin = {
                                invite = null
                                screen = Screen.JoinLobby
                            },
                            onSettings = { screen = Screen.Settings },
                        )
                        Screen.Game -> GameScreen(games, settings, ::home)
                        Screen.CreateLobby -> CreateLobbyScreen(api, settings, ::home, ::enter)
                        Screen.JoinLobby -> JoinLobbyScreen(platform, api, settings, invite, ::home, ::enter)
                        Screen.Lobby -> lobby.code?.let { code ->
                            LobbyScreen(platform, api, settings, code, ::home) {
                                lobby.forget()
                                screen = Screen.Home
                            }
                        }
                        Screen.Settings -> SettingsScreen(settings, ::home) { screen = Screen.TechnicalTests }
                        Screen.TechnicalTests -> SpikeScreen(platform.baseUrl, platform.passkeys)
                    }
                }
            }
        }
    }
}

package it.federicoraponi.yatzo

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.intl.Locale
import it.federicoraponi.yatzo.account.Account
import it.federicoraponi.yatzo.account.History
import it.federicoraponi.yatzo.designsystem.YatzoTheme
import it.federicoraponi.yatzo.game.GuestGames
import it.federicoraponi.yatzo.game.LanguageChoice
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.game.ThemeChoice
import it.federicoraponi.yatzo.group.Groups
import it.federicoraponi.yatzo.lobby.ActiveLobby
import it.federicoraponi.yatzo.lobby.LobbyApi
import it.federicoraponi.yatzo.net.Freshness
import it.federicoraponi.yatzo.net.Server
import it.federicoraponi.yatzo.net.Topic
import it.federicoraponi.yatzo.net.Updater
import it.federicoraponi.yatzo.ui.Confirm
import it.federicoraponi.yatzo.ui.EnglishStrings
import it.federicoraponi.yatzo.ui.GameScreen
import it.federicoraponi.yatzo.ui.GroupScreen
import it.federicoraponi.yatzo.ui.GroupsScreen
import it.federicoraponi.yatzo.ui.GuideScreen
import it.federicoraponi.yatzo.ui.HistoryScreen
import it.federicoraponi.yatzo.ui.HomeScreen
import it.federicoraponi.yatzo.ui.ItalianStrings
import it.federicoraponi.yatzo.ui.JoinGroupScreen
import it.federicoraponi.yatzo.ui.KeepFresh
import it.federicoraponi.yatzo.ui.LocalFreshness
import it.federicoraponi.yatzo.ui.LocalGridSheet
import it.federicoraponi.yatzo.ui.LocalStrings
import it.federicoraponi.yatzo.ui.MedalsDialog
import it.federicoraponi.yatzo.ui.ProfileScreen
import it.federicoraponi.yatzo.ui.SettingsScreen
import it.federicoraponi.yatzo.ui.TreasureDialog
import it.federicoraponi.yatzo.ui.lobby.CreateLobbyScreen
import it.federicoraponi.yatzo.ui.lobby.JoinLobbyScreen
import it.federicoraponi.yatzo.ui.lobby.LobbyScreen
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Screen { Home, Game, CreateLobby, JoinLobby, Lobby, Settings, Profile, History, Guide, Groups, Group, JoinGroup }

/** How often to look for what the others do. */
private val OTHERS = 30.seconds

@Composable
fun App(platform: Platform) {
    val store = platform.store
    val settings = remember { SettingsStore(store) }
    val games = remember { GuestGames(store) }
    val freshness = remember { Freshness() }
    val server = remember { Server(platform.baseUrl, store, platform.secrets, freshness) }
    val api = remember { LobbyApi(server) }
    val history = remember { History(server, store, games) }
    val account = remember { Account(server, platform.passkeys, store, settings, games, history) }
    val lobby = remember { ActiveLobby(store) }
    val scope = rememberCoroutineScope()
    val updater = remember { Updater(platform, scope) }
    var screen by rememberSaveable { mutableStateOf(if (lobby.open) Screen.Lobby else Screen.Home) }
    var invite by rememberSaveable { mutableStateOf<String?>(null) }
    val groups = remember { Groups(server) }
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    var groupInvite by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { updater.check() }
    val profile = account.profile
    KeepFresh(profile, settings.value, freshness = freshness) {
        delay(800) // while the name is being typed
        account.push()
    }
    KeepFresh(profile?.email, account.settled, games.pending.size, freshness = freshness) { account.sync() }

    // The pages about the person start from the latest data, also when it changed elsewhere.
    val personal = screen == Screen.Home || screen == Screen.Profile || screen == Screen.History
    var visited by remember { mutableStateOf(screen) }
    LaunchedEffect(screen) {
        if (screen != visited && personal) freshness.changed(Topic.entries)
        visited = screen
    }
    // The lobby left open can end without this device.
    val meanwhile = OTHERS.takeIf { personal && lobby.code != null }
    KeepFresh(profile?.email, topics = setOf(Topic.Profile), every = meanwhile, freshness = freshness) { account.refresh() }
    KeepFresh(profile?.email, topics = setOf(Topic.Games), every = meanwhile, freshness = freshness) { history.refresh() }
    KeepFresh(
        profile?.email,
        topics = setOf(Topic.Groups),
        every = OTHERS.takeIf { profile != null && screen == Screen.Home },
        freshness = freshness,
    ) { if (profile == null) groups.clear() else groups.refresh() }
    // Who had to sign in for an invite goes back to it.
    LaunchedEffect(profile != null, account.creatingPasskey) {
        if (profile != null && !account.creatingPasskey && groupInvite != null && screen == Screen.Profile) screen = Screen.JoinGroup
    }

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
    LaunchedEffect(platform.groupInvite) {
        groupInvite = platform.groupInvite ?: return@LaunchedEffect
        platform.groupInvite = null
        screen = Screen.JoinGroup
    }
    val strings = when (settings.value.language) {
        LanguageChoice.System -> if (Locale.current.language == "it") ItalianStrings else EnglishStrings
        LanguageChoice.Italian -> ItalianStrings
        LanguageChoice.English -> EnglishStrings
    }

    /** Who abandons a game loses the wins in a row, but the server must hear it first. */
    fun afterLeaving() {
        scope.launch {
            delay(1000)
            freshness.changed(Topic.entries)
        }
    }

    fun home() {
        lobby.close()
        games.archive()
        group = null
        groupInvite = null
        screen = Screen.Home
    }

    /** A lobby found in a group: the name can still be changed. */
    fun meet(code: String) {
        invite = code
        screen = Screen.JoinLobby
    }

    fun openGroup(id: String) {
        group = id
        groupInvite = null
        screen = Screen.Group
    }

    fun back() = when {
        screen == Screen.Group -> {
            group = null
            screen = Screen.Groups
        }
        screen == Screen.CreateLobby && group != null -> screen = Screen.Group
        else -> home()
    }

    fun enter(code: String) {
        lobby.enter(code)
        screen = Screen.Lobby
    }

    CompositionLocalProvider(LocalStrings provides strings, LocalGridSheet provides settings.value.grid, LocalFreshness provides freshness) {
        YatzoTheme(dark, settings.value.activePalette) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                // One for each page on the way back: the browser needs a step for each.
                val depth = when {
                    screen == Screen.Home -> 0
                    screen == Screen.Group -> 2
                    screen == Screen.CreateLobby && group != null -> 3
                    else -> 1
                }
                repeat(depth) { key(it) { BackHandler(::back) } }
                if (updater.asking) Confirm(strings.allowInstall, strings.goOn, { updater.answer(false) }) { updater.answer(true) }
                val news = account.news
                if (news != null && screen == Screen.Home) TreasureDialog(news, settings) { account.announced(news) }
                else if (account.medalNews > 0 && screen == Screen.Home) MedalsDialog(account) { screen = Screen.Profile }
                AnimatedContent(screen) { target ->
                    when (target) {
                        Screen.Home -> HomeScreen(
                            games = games,
                            best = history.best,
                            settings = settings,
                            updater = updater,
                            signedIn = profile != null,
                            admin = profile?.admin == true,
                            streak = profile?.streak ?: 0,
                            lobbyCode = lobby.code,
                            gathering = groups.gathering,
                            onGame = { screen = Screen.Game },
                            onLobby = { lobby.code?.let(::enter) },
                            onCreate = { screen = Screen.CreateLobby },
                            onJoin = {
                                invite = null
                                screen = Screen.JoinLobby
                            },
                            onProfile = { screen = Screen.Profile },
                            onHistory = { screen = Screen.History },
                            onGroups = { screen = Screen.Groups },
                            onGuide = { screen = Screen.Guide },
                            onSettings = { screen = Screen.Settings },
                        )
                        Screen.Game -> GameScreen(games, history.previousBest, settings, ::home)
                        Screen.CreateLobby -> CreateLobbyScreen(api, settings, group, ::back, ::enter)
                        Screen.JoinLobby -> JoinLobbyScreen(platform, api, settings, invite, ::home, ::enter)
                        Screen.Lobby -> lobby.code?.let { code ->
                            LobbyScreen(
                                platform, api, settings, code,
                                onBack = ::home,
                                onLeft = {
                                    afterLeaving()
                                    lobby.forget()
                                    screen = Screen.Home
                                },
                                onEnter = ::enter,
                            )
                        }
                        Screen.Groups -> GroupsScreen(
                            groups, profile != null, { screen = Screen.Profile }, ::openGroup, ::home,
                        )
                        Screen.Group -> group?.let { id ->
                            GroupScreen(platform, groups, id, { screen = Screen.CreateLobby }, ::meet, ::back)
                        }
                        Screen.JoinGroup -> groupInvite?.let { link ->
                            JoinGroupScreen(groups, link, profile != null, { screen = Screen.Profile }, ::openGroup, ::home)
                        }
                        Screen.Guide -> GuideScreen(::home)
                        Screen.Settings -> SettingsScreen(platform, updater, settings, ::home)
                        Screen.Profile -> ProfileScreen(account, settings, ::home)
                        Screen.History -> HistoryScreen(platform, history, profile != null, { screen = Screen.Profile }, ::home)
                    }
                }
            }
        }
    }
}

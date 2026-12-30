package it.federicoraponi.yatzo.ui.lobby

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.Platform
import it.federicoraponi.yatzo.designsystem.Avatar
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.designsystem.YatzoTextField
import it.federicoraponi.yatzo.designsystem.avatarCount
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.inviteCode
import it.federicoraponi.yatzo.lobby.LobbyApi
import it.federicoraponi.yatzo.lobby.LobbyPreview
import it.federicoraponi.yatzo.lobby.Phase
import it.federicoraponi.yatzo.net.ApiException
import it.federicoraponi.yatzo.ui.BigButton
import it.federicoraponi.yatzo.ui.ErrorText
import it.federicoraponi.yatzo.ui.KeepFresh
import it.federicoraponi.yatzo.ui.LobbyRules
import it.federicoraponi.yatzo.ui.LocalStrings
import it.federicoraponi.yatzo.ui.Page
import it.federicoraponi.yatzo.ui.Request
import it.federicoraponi.yatzo.ui.SectionTitle
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.launch

private const val CODE_LENGTH = 6
private const val MAX_NAME = 20

/** Name and avatar of a player. [won] are the avatars that not everyone has. */
@Composable
internal fun ProfileFields(
    label: String,
    name: String,
    avatar: Int,
    won: List<Int>,
    onName: (String) -> Unit,
    onAvatar: (Int) -> Unit,
) {
    val strings = LocalStrings.current
    YatzoTextField(
        value = name,
        onValueChange = { onName(it.take(MAX_NAME)) },
        label = label,
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
    )
    SectionTitle(strings.avatarTitle)
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, maxItemsInEachRow = 5) {
        for (index in (0..<avatarCount) + won) {
            val selected = index == avatar
            Box(
                Modifier
                    .padding(4.dp)
                    .clip(CircleShape)
                    .selectable(selected, role = Role.RadioButton) { onAvatar(index) }
                    .border(3.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                    .padding(8.dp)
                    .semantics { contentDescription = strings.avatarName(index) },
            ) { Avatar(index, name, size = 40.dp, lively = selected) }
        }
    }
}

@Composable
fun CreateLobbyScreen(api: LobbyApi, settings: SettingsStore, group: String?, onBack: () -> Unit, onEntered: (String) -> Unit) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val request = remember { Request() }
    var name by rememberSaveable { mutableStateOf(settings.value.name) }
    var avatar by rememberSaveable { mutableIntStateOf(settings.value.avatar) }
    var options by remember { mutableStateOf(settings.value.newLobbyRules) }

    Page(strings.createLobby, onBack) {
        ProfileFields(strings.yourName, name, avatar, settings.value.wonAvatars, { name = it }, { avatar = it })
        Spacer(Modifier.height(16.dp))
        LobbyRules(options) { options = it }
        Spacer(Modifier.height(16.dp))
        ErrorText(request.error)
        BigButton(strings.create, YatzoIcons.AddPerson, enabled = name.isNotBlank() && !request.running) {
            settings.update { copy(name = name.trim(), avatar = avatar, lobbyRules = options) }
            scope.launch { request.run { onEntered(api.create(name, avatar, options, group)) } }
        }
    }
}

@Composable
fun JoinLobbyScreen(
    platform: Platform,
    api: LobbyApi,
    settings: SettingsStore,
    invite: String?,
    onBack: () -> Unit,
    onEntered: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val request = remember { Request() }
    var code by rememberSaveable(invite) { mutableStateOf(invite.orEmpty()) }
    var preview by remember(invite) { mutableStateOf<LobbyPreview?>(null) }
    var name by rememberSaveable { mutableStateOf(settings.value.name) }
    var avatar by rememberSaveable { mutableIntStateOf(settings.value.avatar) }

    suspend fun search() = request.run {
        val found = api.preview(code)
        if (found.member) onEntered(found.code) else preview = found
    }
    LaunchedEffect(invite) { if (invite != null) search() }
    // The others keep coming in, and the game may start.
    if (preview != null) {
        KeepFresh(code, every = 5.seconds) {
            try {
                val found = api.preview(code)
                if (!found.member) preview = found
            } catch (e: ApiException) {
                if (e.code != "not_found") throw e
                preview = null
                request.error = e.code
            }
        }
    }

    fun join(spectator: Boolean, boardName: String? = null) {
        if (boardName == null) settings.update { copy(name = name.trim(), avatar = avatar) }
        scope.launch {
            request.run {
                api.join(code, boardName ?: name, avatar, spectator)
                onEntered(code)
            }
        }
    }

    Page(strings.joinLobby, onBack) {
        val found = preview
        if (found == null) {
            YatzoTextField(
                value = code,
                onValueChange = { typed ->
                    // A pasted link works too.
                    code = inviteCode(typed.trim()) ?: typed.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(CODE_LENGTH)
                },
                label = strings.lobbyCode,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Characters, autoCorrectEnabled = false),
            )
            Spacer(Modifier.height(16.dp))
            ErrorText(request.error)
            BigButton(strings.next, enabled = code.length == CODE_LENGTH && !request.running) { scope.launch { search() } }
            if (platform.canScan) {
                Spacer(Modifier.height(8.dp))
                BigButton(strings.scan, YatzoIcons.Scan, main = false, enabled = !request.running) {
                    scope.launch {
                        val text = platform.scanCode() ?: return@launch
                        code = inviteCode(text) ?: return@launch request.run { throw ApiException("not_found") }
                        search()
                    }
                }
            }
            return@Page
        }

        val canPlay = found.phase == Phase.Waiting && !found.full
        Text(
            when {
                canPlay -> strings.inLobby(found.players.joinToString())
                found.full && found.phase == Phase.Waiting -> strings.lobbyFull
                else -> strings.gameStarted
            },
            Modifier.padding(start = 16.dp, bottom = 16.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (isLargeScreen()) {
            BigButton(strings.useAsBoard, YatzoIcons.Screen, main = false, enabled = !request.running) {
                join(spectator = true, boardName = strings.board)
            }
            Spacer(Modifier.height(16.dp))
        }
        ProfileFields(strings.yourName, name, avatar, settings.value.wonAvatars, { name = it }, { avatar = it })
        Spacer(Modifier.height(16.dp))
        ErrorText(request.error)
        val ready = name.isNotBlank() && !request.running
        if (canPlay) {
            BigButton(strings.join, YatzoIcons.Enter, enabled = ready) { join(spectator = false) }
            Spacer(Modifier.height(8.dp))
        }
        BigButton(strings.watch, YatzoIcons.Watch, main = !canPlay, enabled = ready) { join(spectator = true) }
    }
}
